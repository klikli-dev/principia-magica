// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.drying.DryingSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlockEntity;
import com.klikli_dev.principiamagica.content.principle.recipe.DryingRecipe;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Crosshair panel for the libation blocks. Vessels, troughs and the slab show their libation with the chain, the volume and the
 * Ka, the slab also shows its water and whether it dissolves, the drying slab shows the drying progress of its input.
 * <p>
 * Hidden with F1 and while a screen is open.
 */
public class LibationHud {

    private static final int OFFSET_X = 10;
    private static final int OFFSET_Y = 6;
    private static final int PADDING = 3;
    private static final int LINE_HEIGHT = 9;
    private static final int BAR_GAP = 3;
    private static final int BAR_WIDTH = 60;
    private static final int BAR_HEIGHT = 3;
    private static final int BACKGROUND_COLOR = 0xA0000000;
    private static final int BAR_TRACK_COLOR = 0xFF303030;
    private static final int TEXT_COLOR = 0xFFFFFFFF;

    public void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(PrincipiaMagica.loc("libation_hud"), this::render);
    }

    private void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (minecraft.player == null || level == null || minecraft.options.hideGui || minecraft.screen != null) {
            return;
        }
        if (!(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }

        BlockPos pos = hit.getBlockPos();
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
        List<Component> lines = new ArrayList<>();
        float barFraction = -1.0F;
        int barColor = TEXT_COLOR;

        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof DryingSlabBlockEntity drying) {
            Optional<DryingRecipe> recipe = drying.getInput().isEmpty() ? Optional.empty() : LibationRecipes.drying(drying.getInput());
            if (recipe.isPresent()) {
                float progress = drying.getDisplayProgress(level.getGameTime(), partialTick) / recipe.get().time();
                lines.add(Component.translatable("hud.principiamagica.drying", (int) (Mth.clamp(progress, 0.0F, 1.0F) * 100)));
            }
        } else if (blockEntity instanceof LibationSlabBlockEntity slab) {
            Libation stored = slab.getStored();
            lines.add(libationLine(stored));
            barFraction = stored.volume() / (float) LibationSlabBlockEntity.WATER_CAPACITY;
            barColor = stored.chain().color();
            lines.add(Component.translatable("hud.principiamagica.water", slab.getWater()));
            if (slab.isDissolving()) {
                lines.add(Component.translatable("hud.principiamagica.slab.dissolving"));
            }
        } else if (blockEntity instanceof LibationContainer container) {
            Libation libation = container.getLibation();
            lines.add(libationLine(libation));
            barFraction = libation.volume() / (float) container.libationTank().limits().maxVolume();
            barColor = libation.chain().color();
        }

        if (lines.isEmpty()) {
            return;
        }
        this.renderPanel(graphics, minecraft.font, lines, barFraction, barColor, minecraft.getWindow().getGuiScaledWidth() / 2 + OFFSET_X,
                minecraft.getWindow().getGuiScaledHeight() / 2 + OFFSET_Y);
    }

    /**
     * @return the chain, the volume and the Ka of the libation, or the empty line.
     */
    private static Component libationLine(Libation libation) {
        if (libation.isEmpty()) {
            return Component.translatable("hud.principiamagica.libation.empty");
        }
        return Component.translatable("hud.principiamagica.libation", libation.chain().text(), libation.volume(), libation.ka());
    }

    private void renderPanel(GuiGraphicsExtractor graphics, Font font, List<Component> lines, float barFraction, int barColor, int x, int y) {
        int width = 0;
        for (Component line : lines) {
            width = Math.max(width, font.width(line));
        }
        if (barFraction >= 0.0F) {
            width = Math.max(width, BAR_WIDTH);
        }
        int height = lines.size() * LINE_HEIGHT + (barFraction >= 0.0F ? BAR_GAP + BAR_HEIGHT : 0);
        graphics.fill(x, y, x + width + 2 * PADDING, y + height + 2 * PADDING, BACKGROUND_COLOR);

        int textX = x + PADDING;
        int textY = y + PADDING;
        for (int index = 0; index < lines.size(); index++) {
            graphics.text(font, lines.get(index), textX, textY + index * LINE_HEIGHT, TEXT_COLOR, true);
        }
        if (barFraction >= 0.0F) {
            int barY = textY + lines.size() * LINE_HEIGHT + BAR_GAP;
            graphics.fill(textX, barY, textX + BAR_WIDTH, barY + BAR_HEIGHT, BAR_TRACK_COLOR);
            graphics.fill(textX, barY, textX + Math.round(BAR_WIDTH * Mth.clamp(barFraction, 0.0F, 1.0F)), barY + BAR_HEIGHT,
                    ARGB.opaque(barColor));
        }
    }
}
