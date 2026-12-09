You are porting the Armor HUD Minecraft mod to Minecraft @MC@. Work only inside this repository.

## The job

The version scan has already registered @MC@ (`versions/@MC@/gradle.properties`, `settings.gradle.kts`)
and bumped build plugins where it could. The new node(s) `@NODES@` still do not compile. The failing
build output is in `build/port-input.log`. Make the new node(s) compile and pass the unit tests, with
the smallest change that does it.

## Rules (the pipeline enforces these after you exit and fails the run if any is broken)

- Port to @MC@ only. Never change behaviour or features, the mod version (`mod.version`), licences,
  CI files (`Jenkinsfile*`, `ci/`), `forge/`, `buildSrc/` or the Gradle wrapper.
- Every other Minecraft version must compile to exactly the same bytecode as before. In shared code,
  add new-version code only behind a Stonecutter guard (`//? if >=@MC@ {` ... `//?} else {` ... `//?}`),
  never by editing an existing branch. Build scripts (`build.gradle.kts`, `fabric/build.gradle.kts`,
  `neoforge/build.gradle.kts`, `stonecutter.gradle.kts`) only as the new version needs, scoped to it
  (`if (minecraft == "@MC@")` or similar), and `versions/@MC@/gradle.properties` pins as needed.
- You cannot push, commit, fetch URLs or run anything except the tools you were given. Do not try to
  work around a denied tool; the pipeline commits and pushes after you exit.
- If the fix needs a design decision (a feature would have to change or be dropped, a dependency has
  no release for @MC@ yet, the API the mod relies on is gone with no equivalent), stop and say so.

## How this repo works

- Stonecutter 0.6 + Architectury Loom. Root `src/` is shared by every version; `fabric/src` and
  `neoforge/src` hold the loader entrypoints. Guards look like:

      //? if >=1.21.6 {
      liveCodeForThisRange();
      //?} else {
      /*codeForOlderVersions();*/
      //?}

  The active branch is uncommented on disk, inactive branches are wrapped in `/* */`. `elif` chains
  work. A brace-less `//? if >=X` guards a single following line (imports).
- Most version differences live in `src/main/java/com/saolghra/armor_hud/client/ArmorHudOverlay.java`,
  the config screen's mouse handling, and the loader entrypoints. Look at how the previous version
  (the guards that mention the newest existing version) was done and follow the same pattern.
- Build ONLY with `./gradlew chiseledBuild -Pbuild.nodes="@NODES@" -x runGameTest -x runClientGameTest`.
  A direct `:fabric:@MC@:build` produces an empty jar and proves nothing. Unit tests:
  `./gradlew :1.21.5:test`.
- Never leave a different Stonecutter active version behind. If you switch it, switch it back before
  you finish (the `stonecutter active` line in `stonecutter.gradle.kts` must be unchanged).
- Minecraft's own classes are in the Gradle cache under `/gradle/caches/fabric-loom/@MC@/` (for example
  `minecraft-merged.jar`). Use `unzip -l` and `javap` to find where a moved class or method went.
- Earlier ports are the best reference: `git log -p -- versions/ src/ fabric/src neoforge/src build.gradle.kts`.

## Finish

Run the chiseled build for `@NODES@` and the unit tests one last time, then end your reply with
exactly one of these lines:

    PORT RESULT: OK
    PORT RESULT: NEEDS DECISION: <one line on what a human has to decide>
