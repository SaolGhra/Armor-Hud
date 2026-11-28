package com.saolghra.armor_hud.fabric.gametest;

import com.saolghra.armor_hud.client.config.ArmorHudConfigScreen;
import com.saolghra.armor_hud.config.ArmorHudConfig;
import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Client GameTest that drives the real Minecraft client to visually verify the Armor HUD.
 * Runs via {@code ./gradlew :fabric:<version>:runClientGameTest} (Fabric 1.21.5+ only, where the
 * client-gametest API exists). Screenshots land in {@code build/run/clientGameTest/screenshots} and
 * can be reviewed or diffed against committed golden images.
 *
 * <p>The equipped armor uses a spread of damage values so a single frame exercises the durability
 * colour gradient (green -> yellow -> red) and the low-durability warning icon.
 */
@SuppressWarnings("UnstableApiUsage")
public class ArmorHudClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            // 26.1 renamed TestSingleplayerContext#getClientWorld -> #getClientLevel (same
            // TestClientLevelContext type, waitForChunksRender unchanged). 26.2 removed
            // getClientLevel() entirely in favour of #getConnection() (TestServerConnection),
            // which exposes the same waitForChunksRender(). Both confirmed against the real
            // resolved fabric-client-gametest-api-v1 jar for each pinned version.
            //? if >=26.2 {
            /*singleplayer.getConnection().waitForChunksRender();
            *///?} else {
            //? if >=26.1 {
            /*singleplayer.getClientLevel().waitForChunksRender();
            *///?} else {
            singleplayer.getClientWorld().waitForChunksRender();
            //?}
            //?}

            // Baseline: no armor -> HUD hides all four (empty) slots.
            context.takeScreenshot("armor_hud-empty");

            // Equip a full set with a spread of damage: helmet healthy (green), chest ~half
            // (yellow), leggings + boots low (red + bobbing warning icon).
            TestServerContext server = singleplayer.getServer();
            server.runCommand("item replace entity @p armor.head with minecraft:diamond_helmet[minecraft:damage=40]");
            server.runCommand("item replace entity @p armor.chest with minecraft:diamond_chestplate[minecraft:damage=260]");
            server.runCommand("item replace entity @p armor.legs with minecraft:diamond_leggings[minecraft:damage=470]");
            server.runCommand("item replace entity @p armor.feet with minecraft:diamond_boots[minecraft:damage=390]");
            context.waitTicks(20);

            // HUD visible with durability bars + low-durability warning.
            context.takeScreenshot("armor_hud-equipped");

            // Config screen (shared by both loaders): open it and capture the default layout.
            context.setScreen(() -> new ArmorHudConfigScreen(null));
            context.waitForScreen(ArmorHudConfigScreen.class);
            context.waitTicks(5);
            context.takeScreenshot("armor_hud-config");

            // Interactive positioning mode: shows the live drag preview + hint text.
            context.tryClickScreenButton("Interactive Positioning");
            context.waitTicks(5);
            context.takeScreenshot("armor_hud-config-interactive");

            // Issue #20: a real simulated drag must move the HUD, at a normal GUI scale and at the
            // reporter's large one (2560x1555, scale 6), where the default origin is off-screen.
            assertDragMovesHud(context, 2560, 1555, 6);
            assertDragMovesHud(context, 1920, 1080, 2);
            context.runOnClient(client -> ArmorHudConfig.getInstance().resetToDefaults());
        }
    }

    /**
     * Presses on the HUD's rightmost slot, drags 60 GUI px right/10 up, asserts the offsets moved.
     * Uses the version's own left-button code: 26.3 moved input to SDL, where left is 1, not 0.
     */
    private static void assertDragMovesHud(ClientGameTestContext context, int windowW, int windowH, int guiScale) {
        context.getInput().resizeWindow(windowW, windowH);
        context.runOnClient(client -> {
            client.options.guiScale().set(guiScale);
            //? if >=26.1 {
            /*client.resizeGui();
            *///?} else {
            client.resizeDisplay();
            //?}
            ArmorHudConfig.getInstance().resetToDefaults();
        });
        context.waitTicks(5);

        // GUI-space press point, the scale actually applied, and the starting offsets.
        double[] start = context.computeOnClient(client -> {
            ArmorHudConfig c = ArmorHudConfig.getInstance();
            int box = c.getBoxSize();
            double originX = client.getWindow().getGuiScaledWidth() / 2 + c.getXOffset();
            double originY = client.getWindow().getGuiScaledHeight() + c.getYOffset();
            return new double[] {originX + 3 * (box + c.getSpacing()) + box / 2.0, originY + box / 2.0,
                    client.getWindow().getGuiScale(), c.getXOffset(), c.getYOffset()};
        });
        double scale = start[2];
        int dx = 60, dy = -10;

        context.getInput().setCursorPos(start[0] * scale, start[1] * scale);
        context.waitTick();
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
        for (int i = 1; i <= 4; i++) {
            context.getInput().setCursorPos((start[0] + dx * i / 4.0) * scale, (start[1] + dy * i / 4.0) * scale);
            context.waitTick();
        }
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        context.takeScreenshot("armor_hud-config-dragged-scale" + guiScale);

        int[] end = context.computeOnClient(client ->
                new int[] {ArmorHudConfig.getInstance().getXOffset(), ArmorHudConfig.getInstance().getYOffset()});
        String result = "drag @" + windowW + "x" + windowH + " scale " + scale + ": offsets ("
                + (int) start[3] + "," + (int) start[4] + ") -> (" + end[0] + "," + end[1] + ")";
        System.out.println("[Armor HUD gametest] " + result);
        if (end[0] != (int) start[3] + dx || end[1] != (int) start[4] + dy) {
            throw new AssertionError("HUD did not follow the drag: " + result
                    + ", expected (" + ((int) start[3] + dx) + "," + ((int) start[4] + dy) + ")");
        }
    }
}
