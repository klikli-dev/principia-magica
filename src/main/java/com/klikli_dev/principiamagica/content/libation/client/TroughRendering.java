// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.libation.LiquidArea;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Draws the liquid of the troughs of a riser outlet or a fire lift inlet. A trough mirrors the channel beside it: it shows the channel's
 * liquid, at the channel's surface and in its colour, so the two line up at the cell edge. Only the direct neighbour is read.
 */
public final class TroughRendering {

    private TroughRendering() {
    }

    /**
     * Adds the liquid of the channel at the neighbour position to the state, in the given sections. Nothing is added if there is no channel
     * there, or it holds no libation.
     *
     * @param state     the state the liquid is added to.
     * @param level     the level of the trough.
     * @param neighbour the position of the channel beside the trough.
     * @param sections  the liquid sections of the trough.
     */
    public static void addChannel(TroughRenderState state, Level level, BlockPos neighbour, List<LiquidArea> sections, float partialTicks) {
        if (!(level.getBlockEntity(neighbour) instanceof ChannelBlockEntity channel)) {
            return;
        }
        float amount = channel.getDisplayedVolume(level.getGameTime(), partialTicks);
        int tint = ChainColors.colorAt(channel.getLibation().chain(), level, partialTicks);
        for (LiquidArea section : sections) {
            LiquidRenderState trough = new LiquidRenderState();
            LiquidRenderer.extract(trough, section, amount, tint);
            state.troughs.add(trough);
        }
    }

    /**
     * Submits the liquid of the troughs in the state.
     */
    public static void submit(TroughRenderState state, PoseStack poseStack, SubmitNodeCollector collector, SpriteGetter sprites) {
        for (LiquidRenderState trough : state.troughs) {
            trough.lightCoords = state.lightCoords;
            LiquidRenderer.submit(trough, poseStack, collector, sprites);
        }
    }
}
