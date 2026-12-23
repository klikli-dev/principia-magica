// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.ClientConfig;
import com.klikli_dev.principiamagica.client.hud.InfoRow;
import com.klikli_dev.principiamagica.content.libation.lamp.GlazedLampBlockEntity;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.List;

/**
 * The block panel of the crosshair HUD: the rows of the block under the crosshair, see {@link LibationInfo}. Drawn by
 * {@link com.klikli_dev.principiamagica.client.hud.CrosshairHud}.
 */
public final class LibationHud {

    private LibationHud() {
    }

    /**
     * @return the rows of the block the crosshair is on, empty if it shows nothing or no block is targeted.
     */
    public static List<InfoRow> rows(Minecraft minecraft, DeltaTracker deltaTracker) {
        ClientLevel level = minecraft.level;
        if (!ClientConfig.BLOCK_HUD.get() || level == null || !(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return List.of();
        }

        BlockPos pos = hit.getBlockPos();
        BlockEntity blockEntity = level.getBlockEntity(pos);
        BlockState state = level.getBlockState(pos);
        var held = minecraft.player == null ? null : minecraft.player.getMainHandItem();
        List<InfoRow> rows = new ArrayList<>();
        // The title of a lamp is its type, the name its item and Jade show. Jade titles every block itself, so the shared rows have none.
        if (blockEntity instanceof GlazedLampBlockEntity lamp) {
            rows.add(InfoRow.plain(lamp.type().title()));
        }
        rows.addAll(LibationInfo.rows(level, pos, state, blockEntity, deltaTracker.getGameTimeDeltaPartialTick(false), hit.getLocation(), held));
        return rows;
    }
}
