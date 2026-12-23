package com.saolghra.armor_hud.client;

import com.saolghra.armor_hud.ArmorHudMath;
import com.saolghra.armor_hud.config.ArmorHudConfig;

import net.minecraft.client.Minecraft;
// 26.1 renamed GuiGraphics -> GuiGraphicsExtractor (same package) as part of splitting HUD/Screen
// rendering into an "extract render state, then submit" pipeline. The method surface we use
// (fill/blit/pose) carries over unchanged; only renderItem->item and drawString->text were renamed.
//? if >=26.1 {
/*import net.minecraft.client.gui.GuiGraphicsExtractor;
*///?} else {
import net.minecraft.client.gui.GuiGraphics;
//?}
import net.minecraft.network.chat.Component;
// 1.21.11 renamed ResourceLocation -> Identifier (same package) as part of Mojang's 26.x
// unobfuscation prep. Only the name changed; `parse` still exists.
//? if >=1.21.11 {
/*import net.minecraft.resources.Identifier;
*///?} else {
import net.minecraft.resources.ResourceLocation;
//?}
import net.minecraft.world.item.ItemStack;
//? if >=26.4 {
/*import net.minecraft.client.gui.GuiPipeline;
*///?} elif >=1.21.6 {
/*import net.minecraft.client.renderer.RenderPipelines;
*///?} elif >=1.21.2 {
/*import net.minecraft.client.renderer.RenderType;
*///?}

/**
 * Renders the armor HUD (four armor slots with durability bars/points and a low-durability warning)
 * near the hotbar. This class is loader-agnostic: each loader module registers its native HUD hook
 * and calls {@link #render(GuiGraphics)}.
 *
 * <p>Version-sensitive Minecraft API is confined to this file so Stonecutter guards can be added
 * here as the {@code blit}/render APIs change across Minecraft versions.
 */
public class ArmorHudOverlay {
    private final ArmorHudConfig config = ArmorHudConfig.getInstance();

    /**
     * Slot background. The vanilla GUI sprite {@code hud/hotbar_offhand_left} only exists from
     * **1.20.5** (the GUI sprite-atlas rework); older versions still ship the single
     * {@code gui/widgets.png} atlas, so blitting the sprite path there renders a missing texture.
     * {@code <1.20.5} therefore falls back to our own bundled 24x24 slot texture.
     */
    //? if >=1.21.11 {
    /*private static final Identifier SLOT_BACKGROUND =
            id("minecraft:textures/gui/sprites/hud/hotbar_offhand_left.png");
    private static final Identifier EXCLAMATION_MARKS_TEXTURE =
            id("armor_hud:textures/gui/exclamation_marks_flash.png");
    *///?} elif >=1.20.5 {
    /*private static final ResourceLocation SLOT_BACKGROUND =
            id("minecraft:textures/gui/sprites/hud/hotbar_offhand_left.png");
    private static final ResourceLocation EXCLAMATION_MARKS_TEXTURE =
            id("armor_hud:textures/gui/exclamation_marks_flash.png");
    *///?} else {
    private static final ResourceLocation SLOT_BACKGROUND =
            id("armor_hud:textures/gui/hotbar_texture.png");
    private static final ResourceLocation EXCLAMATION_MARKS_TEXTURE =
            id("armor_hud:textures/gui/exclamation_marks_flash.png");
    //?}

    /**
     * Builds a texture id. {@code parse} was added in 1.21 (older versions use the constructor), and
     * the type itself was renamed {@code ResourceLocation} -> {@code Identifier} in 1.21.11.
     */
    //? if >=1.21.11 {
    /*private static Identifier id(String s) {
        return Identifier.parse(s);
    }
    *///?} else {
    private static ResourceLocation id(String s) {
        //? if >=1.21 {
        /*return ResourceLocation.parse(s);
        *///?} else {
        return new ResourceLocation(s);
        //?}
    }
    //?}

    //? if >=1.20.5 {
    /*// hotbar_offhand_left.png is 29x24; we trim 6px off the right so the slot reads square-ish.
    private static final int SPRITE_TEX_WIDTH = 29;
    private static final int SPRITE_TEX_HEIGHT = 24;
    private static final int SPRITE_DRAW_WIDTH = 23;
    private static final int SPRITE_DRAW_HEIGHT = 24;
    *///?} else {
    // The bundled fallback is already a square 24x24 slot; draw it whole.
    private static final int SPRITE_TEX_WIDTH = 24;
    private static final int SPRITE_TEX_HEIGHT = 24;
    private static final int SPRITE_DRAW_WIDTH = 24;
    private static final int SPRITE_DRAW_HEIGHT = 24;
    //?}

    //? if >=26.1 {
    /*public void render(GuiGraphicsExtractor graphics) {
    *///?} else {
    public void render(GuiGraphics graphics) {
    //?}
        Minecraft client = Minecraft.getInstance();

        //? if verify {
        /*ArmorHudVerifyHook.onFrame();
        *///?}

        if (!config.isVisible() || isHudHidden(client) || client.player == null || client.level == null) {
            return;
        }

        ItemStack[] armorItems = new ItemStack[4];
        for (int i = 0; i < 4; i++) {
            armorItems[i] = client.player.getInventory().getItem(36 + i);
        }

        int screenWidth = client.getWindow().getGuiScaledWidth();
        int screenHeight = client.getWindow().getGuiScaledHeight();

        boolean vertical = config.isVertical();
        int boxSize = config.getBoxSize();
        int spacing = config.getSpacing();
        int slotStride = boxSize + spacing;
        int xOffset = screenWidth / 2 + config.getXOffset();
        int yOffset = screenHeight + config.getYOffset();

        // Keep the whole HUD on screen: on a narrow GUI-scaled window the default offset pushed the
        // helmet (leftmost slot) past the left edge. Vertical hangs upward from yOffset.
        int hudWidth = vertical ? boxSize : (armorItems.length - 1) * slotStride + boxSize;
        int hudHeight = vertical ? (armorItems.length - 1) * slotStride + boxSize : boxSize;
        xOffset = ArmorHudMath.clampToScreen(xOffset, hudWidth, screenWidth);
        int hudTop = ArmorHudMath.clampToScreen(vertical ? yOffset - hudHeight : yOffset, hudHeight, screenHeight);
        yOffset = vertical ? hudTop + hudHeight : hudTop;

        // Pass 1: slot backgrounds + armor icons (boots -> helmet).
        for (int slot = 0; slot < armorItems.length; slot++) {
            ItemStack armorItem = armorItems[slot];
            if (armorItem.isEmpty()) continue;

            int drawX = ArmorHudMath.slotX(vertical, xOffset, slot, armorItems.length, slotStride);
            int drawY = ArmorHudMath.slotY(vertical, yOffset, boxSize, slot, slotStride);

            drawSlotBackground(graphics, drawX, drawY, boxSize, boxSize);
            // 26.1 renamed GuiGraphics#renderItem -> GuiGraphicsExtractor#item.
            //? if >=26.1 {
            /*graphics.item(armorItem, drawX + (boxSize - 16) / 2, drawY + (boxSize - 16) / 2);
            *///?} else {
            graphics.renderItem(armorItem, drawX + (boxSize - 16) / 2, drawY + (boxSize - 16) / 2);
            //?}
        }

        // Pass 2: durability (bar or numeric) + low-durability warning.
        //
        // Item models render with real depth (vanilla places them around z=150), so flat decorations
        // drawn at z=0 land *behind* the armour icon — drawing them in a later pass is not enough.
        // Vanilla hits the same problem and solves it the same way, translating +200 before its own
        // renderItemDecorations. From 1.21.6 the GUI draws through a 2D matrix stack ordered purely by
        // submission, so there is no z to translate and pass order alone already puts these on top.
        //? if <1.21.6 {
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 200.0F);
        //?}
        for (int slot = 0; slot < armorItems.length; slot++) {
            ItemStack armorItem = armorItems[slot];
            if (armorItem.isEmpty()) continue;

            int drawX = ArmorHudMath.slotX(vertical, xOffset, slot, armorItems.length, slotStride);
            int drawY = ArmorHudMath.slotY(vertical, yOffset, boxSize, slot, slotStride);

            if (config.isShowDurabilityPoints()) {
                drawDurabilityPoints(graphics, drawX, drawY, boxSize, armorItem);
            } else {
                drawDurabilityBar(graphics, drawX, drawY + boxSize - 6, boxSize, armorItem);
            }

            if (config.isShowExclamationMarks() && isDurabilityLow(armorItem)) {
                drawExclamationMark(graphics, drawX, drawY);
            }
        }
        //? if <1.21.6 {
        graphics.pose().popPose();
        //?}
    }

    //? if >=26.1 {
    /*private void drawDurabilityPoints(GuiGraphicsExtractor graphics, int boxX, int boxY, int boxSize, ItemStack item) {
    *///?} else {
    private void drawDurabilityPoints(GuiGraphics graphics, int boxX, int boxY, int boxSize, ItemStack item) {
    //?}
        int maxDamage = item.getMaxDamage();
        if (maxDamage <= 0) return;

        Minecraft client = Minecraft.getInstance();
        String display = String.valueOf(maxDamage - item.getDamageValue());
        int textWidth = client.font.width(display);
        int textX = boxX + boxSize - 2 - textWidth;
        int textY = boxY + 2;
        // 26.1 renamed GuiGraphics#drawString -> GuiGraphicsExtractor#text (same parameters).
        //? if >=26.1 {
        /*graphics.text(client.font, Component.literal(display), textX, textY, 0x88FFFFFF, true);
        *///?} else {
        graphics.drawString(client.font, Component.literal(display), textX, textY, 0x88FFFFFF, true);
        //?}
    }

    private boolean isDurabilityLow(ItemStack item) {
        return ArmorHudMath.isLowDurability(item.getMaxDamage(), item.getDamageValue(),
                config.getDurabilityWarningThreshold());
    }

    //? if >=26.1 {
    /*private void drawExclamationMark(GuiGraphicsExtractor graphics, int boxX, int boxY) {
    *///?} else {
    private void drawExclamationMark(GuiGraphics graphics, int boxX, int boxY) {
    //?}
        float bobbingOffset = (float) Math.sin(System.currentTimeMillis() / 200.0) * 2;
        int iconSize = 11;
        int drawX = boxX - 1;
        int drawY = boxY - 2 + (int) bobbingOffset;
        blitTexture(graphics, EXCLAMATION_MARKS_TEXTURE, drawX, drawY, iconSize, iconSize, iconSize, iconSize);
    }

    //? if >=26.1 {
    /*private void drawSlotBackground(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
    *///?} else {
    private void drawSlotBackground(GuiGraphics graphics, int x, int y, int width, int height) {
    //?}
        int spriteX = x + (width - SPRITE_DRAW_WIDTH) / 2;
        int spriteY = y + (height - SPRITE_DRAW_HEIGHT) / 2;
        blitTexture(graphics, SLOT_BACKGROUND, spriteX, spriteY,
                SPRITE_DRAW_WIDTH, SPRITE_DRAW_HEIGHT, SPRITE_TEX_WIDTH, SPRITE_TEX_HEIGHT);
    }

    /**
     * Version-guarded texture blit. The first argument of {@code GuiGraphics.blit} changed twice:
     * <ul>
     *   <li>{@code <=1.21.1} — no extra argument, just the {@link ResourceLocation}.</li>
     *   <li>{@code 1.21.2–1.21.5} — a {@code Function<ResourceLocation, RenderType>}.</li>
     *   <li>{@code >=1.21.6} — a {@code RenderPipeline} ({@code RenderPipelines.GUI_TEXTURED}).</li>
     * </ul>
     * The receiver type changed once more at 26.1 ({@code GuiGraphics} -&gt; {@code GuiGraphicsExtractor}),
     * independently of the id-type ({@code ResourceLocation}/{@code Identifier}) boundary at 1.21.11.
     */
    //? if >=26.1 {
    /*private void blitTexture(GuiGraphicsExtractor graphics, Identifier texture,
                             int x, int y, int width, int height, int texWidth, int texHeight) {
    *///?} elif >=1.21.11 {
    /*private void blitTexture(GuiGraphics graphics, Identifier texture,
                             int x, int y, int width, int height, int texWidth, int texHeight) {
    *///?} else {
    private void blitTexture(GuiGraphics graphics, ResourceLocation texture,
                             int x, int y, int width, int height, int texWidth, int texHeight) {
    //?}
        //? if >=26.4 {
        /*graphics.blit(GuiPipeline.TEXTURED, texture, x, y, 0.0F, 0.0F, width, height, texWidth, texHeight);
        *///?} elif >=1.21.6 {
        /*graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0.0F, 0.0F, width, height, texWidth, texHeight);
        *///?} elif >=1.21.2 {
        /*graphics.blit(RenderType::guiTextured, texture, x, y, 0.0F, 0.0F, width, height, texWidth, texHeight);
        *///?} else {
        graphics.blit(texture, x, y, 0.0F, 0.0F, width, height, texWidth, texHeight);
        //?}
    }

    //? if >=26.1 {
    /*private void drawDurabilityBar(GuiGraphicsExtractor graphics, int x, int y, int width, ItemStack item) {
    *///?} else {
    private void drawDurabilityBar(GuiGraphics graphics, int x, int y, int width, ItemStack item) {
    //?}
        int maxDamage = item.getMaxDamage();
        int damage = item.getDamageValue();
        if (maxDamage <= 0 || damage <= 0) return;

        int barWidth = 13;
        int barX = x + (width / 2) - (barWidth / 2);

        float durabilityRatio = ArmorHudMath.durabilityRatio(maxDamage, damage);
        int remainingWidth = Math.max(0, Math.min(barWidth, Math.round(durabilityRatio * barWidth)));
        int barColor = ArmorHudMath.durabilityColor(durabilityRatio);

        // Vanilla-style bar: 2px black background, 1px colored foreground.
        graphics.fill(barX, y, barX + barWidth, y + 2, 0xFF000000);
        if (remainingWidth > 0) {
            graphics.fill(barX, y, barX + remainingWidth, y + 1, 0xFF000000 | (barColor & 0x00FFFFFF));
        }
    }

    // 26.2 removed Options.hideGui with no single direct replacement (it moved into a new Hud
    // class, reached a different way at 26.2 than 26.1/26.1.1/26.1.2 still expose it). Rather than
    // pin down and guard every sub-version boundary precisely, this matches Armor HUD's own
    // previously-shipped 26.2 Fabric build (from before this monorepo), which reads it via
    // defensive reflection over a few candidate field/method names on Options — this works
    // uniformly across the whole 26.x range with no version split, and degrades gracefully to
    // "not hidden" instead of an uncaught exception if no candidate name resolves.
    private boolean isHudHidden(Minecraft client) {
        //? if >=26.1 {
        /*if (client == null || client.options == null) {
            return true;
        }
        Object options = client.options;
        for (String fieldName : new String[] {"hideGui", "hideHud"}) {
            try {
                java.lang.reflect.Field field = options.getClass().getField(fieldName);
                Object value = field.get(options);
                if (value instanceof Boolean) {
                    return (Boolean) value;
                }
            } catch (ReflectiveOperationException ignored) {
            }
        }
        for (String methodName : new String[] {"hideGui", "hideHud", "isHudHidden"}) {
            try {
                java.lang.reflect.Method method = options.getClass().getMethod(methodName);
                Object value = method.invoke(options);
                if (value instanceof Boolean) {
                    return (Boolean) value;
                }
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return false;
        *///?} else {
        return client == null || client.options == null || client.options.hideGui;
        //?}
    }
}
