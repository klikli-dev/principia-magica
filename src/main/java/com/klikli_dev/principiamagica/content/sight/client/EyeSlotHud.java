// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight.client;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.sight.ClientSight;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.GuiLayer;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * Draws the eye slot next to the hotbar, and the hotbar with the eye selected.
 * <p>
 * The vanilla hotbar layer draws the selection highlight at the vanilla selected slot. The eye takes the highlight while it is selected, and the
 * vanilla slot must not show it. The layer cannot skip just that sprite, so while the eye is selected the hotbar is drawn here again, with the same
 * positions as vanilla and without the highlight. Otherwise the vanilla layer draws as it always does and the eye frame is drawn after it.
 * <p>
 * The eye sits on the side opposite the offhand slot, which is where the vanilla hotbar draws the attack indicator, so the indicator moves out of the
 * way of the eye when it is shown in the hotbar.
 */
public final class EyeSlotHud {

    private static final Identifier HOTBAR = Identifier.withDefaultNamespace("hud/hotbar");
    private static final Identifier HOTBAR_SELECTION = Identifier.withDefaultNamespace("hud/hotbar_selection");
    private static final Identifier HOTBAR_OFFHAND_LEFT = Identifier.withDefaultNamespace("hud/hotbar_offhand_left");
    private static final Identifier HOTBAR_OFFHAND_RIGHT = Identifier.withDefaultNamespace("hud/hotbar_offhand_right");
    private static final Identifier ATTACK_BACKGROUND = Identifier.withDefaultNamespace("hud/hotbar_attack_indicator_background");
    private static final Identifier ATTACK_PROGRESS = Identifier.withDefaultNamespace("hud/hotbar_attack_indicator_progress");

    public static final Identifier EYE_SLOT = PrincipiaMagica.loc("sight/eye_slot");

    /**
     * Width of the hotbar, and half of it, the vanilla layout around the center of the screen.
     */
    private static final int HOTBAR_HALF = 91;

    /**
     * The eye frame is 22 pixels, with the 16 pixel item slot inside it at (3, 3).
     */
    private static final int FRAME_SIZE = 22;

    /**
     * The eye frame, from the center of the screen. Mirrors the frame of the offhand slot on the other side. The attack indicator pushes it out by its
     * own width when it is drawn in the hotbar.
     */
    private static final int FRAME_RIGHT = HOTBAR_HALF + 7;
    private static final int FRAME_LEFT = -HOTBAR_HALF - 29;
    private static final int ATTACK_INDICATOR_SIZE = 18;
    private static final int ATTACK_INDICATOR_RIGHT = HOTBAR_HALF + 6;
    private static final int ATTACK_INDICATOR_LEFT = -HOTBAR_HALF - 22;
    private static final int GAP = 1;

    private EyeSlotHud() {
    }

    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.wrapLayer(VanillaGuiLayers.HOTBAR, EyeSlotHud::wrapHotbar);
        event.wrapLayer(VanillaGuiLayers.SELECTED_ITEM_NAME, EyeSlotHud::wrapSelectedItemName);
        event.wrapLayer(VanillaGuiLayers.CROSSHAIR, EyeSlotHud::wrapCrosshair);
        event.registerAboveAll(PrincipiaMagica.loc("eye_cursor"), EyeSlotHud::renderWorldCursor);
    }

    /**
     * The eye replaces the crosshair while it is selected.
     */
    private static GuiLayer wrapCrosshair(GuiLayer vanilla) {
        return (graphics, deltaTracker) -> {
            if (!EyeSlot.isSelected()) {
                vanilla.render(graphics, deltaTracker);
            }
        };
    }

    /**
     * The eye cursor at the center of the screen, where the crosshair was.
     */
    private static void renderWorldCursor(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!EyeSlot.isSelected() || minecraft.screen != null || minecraft.options.hideGui) {
            return;
        }
        EyeCursor.draw(graphics, minecraft.font, EyeCursor.worldCentreX(graphics.guiWidth()), EyeCursor.worldCentreY(graphics.guiHeight()), 1.0F, EyeReader.progress(), EyeReader.label());
    }

    private static GuiLayer wrapHotbar(GuiLayer vanilla) {
        return (graphics, deltaTracker) -> {
            Minecraft minecraft = Minecraft.getInstance();
            Player player = minecraft.player;
            boolean inSurvival = minecraft.gameMode != null && minecraft.gameMode.getPlayerMode() != GameType.SPECTATOR;
            if (!ClientSight.isActive() || player == null || !inSurvival) {
                vanilla.render(graphics, deltaTracker);
            } else if (EyeSlot.isSelected()) {
                renderHotbarWithEye(graphics, player);
            } else {
                vanilla.render(graphics, deltaTracker);
                renderEyeFrame(graphics, player, false);
            }
        };
    }

    /**
     * The name of the held item is only for the vanilla selection. While the eye is selected it would name an item the eye does not show.
     */
    private static GuiLayer wrapSelectedItemName(GuiLayer vanilla) {
        return (graphics, deltaTracker) -> {
            if (!EyeSlot.isSelected()) {
                vanilla.render(graphics, deltaTracker);
            }
        };
    }

    /**
     * The hotbar as vanilla draws it, without the selection highlight, and with the eye framed and highlighted.
     */
    private static void renderHotbarWithEye(GuiGraphicsExtractor graphics, Player player) {
        Font font = Minecraft.getInstance().font;
        ItemStack offhand = player.getOffhandItem();
        HumanoidArm offhandArm = player.getMainArm().getOpposite();
        int center = graphics.guiWidth() / 2;
        int bottom = graphics.guiHeight();

        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HOTBAR, center - HOTBAR_HALF, bottom - 22, 182, 22);
        if (!offhand.isEmpty()) {
            if (offhandArm == HumanoidArm.LEFT) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HOTBAR_OFFHAND_LEFT, center - HOTBAR_HALF - 29, bottom - 23, 29, 24);
            } else {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HOTBAR_OFFHAND_RIGHT, center + HOTBAR_HALF, bottom - 23, 29, 24);
            }
        }

        int seed = 1;
        for (int i = 0; i < 9; i++) {
            drawStack(graphics, font, player, player.getInventory().getItem(i), center - 90 + i * 20 + 2, bottom - 19, seed++);
        }
        if (!offhand.isEmpty()) {
            int x = offhandArm == HumanoidArm.LEFT ? center - HOTBAR_HALF - 26 : center + HOTBAR_HALF + 10;
            drawStack(graphics, font, player, offhand, x, bottom - 19, seed);
        }

        renderEyeFrame(graphics, player, true);
        renderAttackIndicator(graphics, player, offhandArm, center, bottom);
    }

    private static void drawStack(GuiGraphicsExtractor graphics, Font font, Player player, ItemStack stack, int x, int y, int seed) {
        if (stack.isEmpty()) {
            return;
        }
        graphics.item(player, stack, x, y, seed);
        graphics.itemDecorations(font, stack, x, y);
    }

    /**
     * The attack indicator of the hotbar, which vanilla draws beside the hotbar on the side opposite the offhand, the eye's side.
     */
    private static void renderAttackIndicator(GuiGraphicsExtractor graphics, Player player, HumanoidArm offhandArm, int center, int bottom) {
        if (Minecraft.getInstance().options.attackIndicator().get() != AttackIndicatorStatus.HOTBAR) {
            return;
        }
        float strength = player.getAttackStrengthScale(0.0F);
        if (strength >= 1.0F) {
            return;
        }

        int x = offhandArm == HumanoidArm.RIGHT ? center + ATTACK_INDICATOR_LEFT : center + ATTACK_INDICATOR_RIGHT;
        int y = bottom - 20;
        int progress = (int) (strength * 19.0F);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, ATTACK_BACKGROUND, x, y, ATTACK_INDICATOR_SIZE, ATTACK_INDICATOR_SIZE);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, ATTACK_PROGRESS, ATTACK_INDICATOR_SIZE, ATTACK_INDICATOR_SIZE, 0, ATTACK_INDICATOR_SIZE - progress, x, y + ATTACK_INDICATOR_SIZE - progress, ATTACK_INDICATOR_SIZE, progress);
    }

    /**
     * Draws the eye frame beside the hotbar, and the selection highlight around it while the eye is selected. The frame lines up with the hotbar
     * slots, its interior is the item slot of the eye, and the highlight is one pixel out, like the vanilla highlight of the hotbar slots.
     */
    static void renderEyeFrame(GuiGraphicsExtractor graphics, Player player, boolean selected) {
        int frameX = frameX(graphics.guiWidth() / 2, player);
        int frameY = graphics.guiHeight() - FRAME_SIZE;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, EYE_SLOT, frameX, frameY, FRAME_SIZE, FRAME_SIZE);
        if (selected) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HOTBAR_SELECTION, frameX - GAP, frameY - GAP, 24, 23);
        }
    }

    /**
     * @return the left edge of the eye frame. The eye is on the side opposite the offhand, which is the right side for a right-handed player.
     */
    static int frameX(int center, Player player) {
        boolean eyeOnRight = player.getMainArm() == HumanoidArm.RIGHT;
        boolean attackInHotbar = Minecraft.getInstance().options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR;
        if (eyeOnRight) {
            return center + FRAME_RIGHT + (attackInHotbar ? ATTACK_INDICATOR_SIZE : 0);
        }
        return center + FRAME_LEFT - (attackInHotbar ? 16 : 0);
    }
}
