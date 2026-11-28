@file:Suppress("UnstableApiUsage")

plugins {
    id("dev.architectury.loom")
    id("architectury-plugin")
    id("com.gradleup.shadow")
    id("me.modmuss50.mod-publish-plugin")
}

val loader = prop("loom.platform")!!
val minecraft: String = stonecutter.current.version
val common: Project = requireNotNull(stonecutter.node.sibling("")?.project) {
    "No common project for $project"
}

version = "${mod.version}+$minecraft"
base {
    archivesName.set("${mod.id}-$loader")
}
architectury {
    platformSetupLoomIde()
    forge()
}

val commonBundle: Configuration by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
}

val shadowBundle: Configuration by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
}

configurations {
    compileClasspath.get().extendsFrom(commonBundle)
    runtimeClasspath.get().extendsFrom(commonBundle)
    get("developmentForge").extendsFrom(commonBundle)
}

repositories {
    maven("https://maven.minecraftforge.net")
}

dependencies {
    minecraft("com.mojang:minecraft:$minecraft")
    mappings(loom.officialMojangMappings())
    "forge"("net.minecraftforge:forge:$minecraft-${common.mod.dep("forge_loader")}")
    "io.github.llamalad7:mixinextras-forge:${mod.dep("mixin_extras")}".let {
        implementation(it)
        include(it)
    }

    commonBundle(project(common.path, "namedElements")) { isTransitive = false }
    shadowBundle(project(common.path, "transformProductionForge")) { isTransitive = false }
}

loom {
    forge {
        convertAccessWideners = true
    }

    decompilers {
        get("vineflower").apply {
            options.put("mark-corresponding-synthetics", "1")
        }
    }

    runConfigs.all {
        isIdeConfigGenerated = true
        runDir = "../../run"
        vmArgs("-Dmixin.debug.export=true")
    }
}

java {
    withSourcesJar()
    val java = if (stonecutter.eval(minecraft, ">=1.20.5"))
        JavaVersion.VERSION_21 else JavaVersion.VERSION_17
    targetCompatibility = java
    sourceCompatibility = java
}

tasks.jar {
    archiveClassifier = "dev"
}

tasks.shadowJar {
    configurations = listOf(shadowBundle)
    archiveClassifier = "dev-shadow"
    exclude("fabric.mod.json", "architectury.common.json")
}

tasks.remapJar {
    injectAccessWidener = true
    input = tasks.shadowJar.get().archiveFile
    archiveClassifier = null
    dependsOn(tasks.shadowJar)
}

// The verification-only screenshot mixin is registered only in verify builds, via the same
// armorhud.verify flag that compiles the mixin CLASS in. Templated through the manifest rather than
// Stonecutter-guarded because Stonecutter does not toggle this .toml. Release: empty, no mixin.
val verifyMixins = if (providers.gradleProperty("armorhud.verify").isPresent)
    "[[mixins]]\nconfig = \"armor_hud-verify.mixins.json\"" else ""

tasks.processResources {
    properties(listOf("META-INF/mods.toml", "pack.mcmeta"),
        "id" to mod.id,
        "name" to mod.name,
        "version" to mod.version,
        "minecraft" to common.mod.prop("mc_dep_forgelike"),
        "verify_mixins" to verifyMixins
    )
}

tasks.build {
    group = "versioned"
    description = "Must run through 'chiseledBuild'"
}

tasks.register<Copy>("buildAndCollect") {
    group = "versioned"
    description = "Must run through 'chiseledBuild'"
    from(tasks.remapJar.get().archiveFile, tasks.remapSourcesJar.get().archiveFile)
    into(rootProject.layout.buildDirectory.dir("libs/${mod.version}"))
    dependsOn("build")
}

// Modrinth + CurseForge publishing. Dry-run unless MODRINTH_TOKEN or CURSEFORGE_TOKEN is set.
publishMods {
    // Dry-run unless a token is bound. Jenkins binds one platform's token per stage and runs only
    // that platform's task (publishModrinth / publishCurseforge, via -Ppublish.task), so a bare
    // publishMods with neither token set still exercises both uploads end to end, uploading nothing.
    val hasToken = providers.environmentVariable("MODRINTH_TOKEN").isPresent ||
        providers.environmentVariable("CURSEFORGE_TOKEN").isPresent
    dryRun = !hasToken
    file = tasks.remapJar.get().archiveFile
    type = STABLE
    displayName = "Armor HUD ${mod.version} - ${common.mod.prop("mc_title")} ($loader)"
    version = "${mod.version}+$minecraft-$loader"
    // Supplied at release time (Jenkins prompts for it and passes -Pchangelog=...), so one
    // entry covers every upload in the matrix instead of being pasted into ~37 version pages.
    changelog = providers.gradleProperty("changelog")
        .orElse("See https://github.com/SaolGhra/Armor-Hud/releases").get()
    modLoaders.add(loader)
    modrinth {
        // mod-publish-plugin 0.8.4 validates this as a raw Modrinth project ID, not a slug — see
        // fabric/build.gradle.kts's identical modrinth {} block for the full explanation.
        projectId = "AghHBZC5"
        accessToken = providers.environmentVariable("MODRINTH_TOKEN").orElse("")
        minecraftVersions.addAll(common.mod.prop("mc_targets").split(" "))
    }
    curseforge {
        projectId = "1838443"
        accessToken = providers.environmentVariable("CURSEFORGE_TOKEN").orElse("")
        minecraftVersions.addAll(common.mod.prop("mc_targets").split(" "))
        javaVersions.add(java.targetCompatibility)
        // Client-side only: the HUD draws on the client and does nothing on a dedicated server.
        clientRequired = true
        serverRequired = false
    }
}
