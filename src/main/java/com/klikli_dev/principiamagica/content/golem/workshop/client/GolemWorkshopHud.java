// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.client;

import com.klikli_dev.principiamagica.ClientConfig;
import com.klikli_dev.principiamagica.client.hud.CrosshairHud;
import com.klikli_dev.principiamagica.client.hud.InfoRow;
import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceTargeting;
import com.klikli_dev.principiamagica.content.golem.workshop.info.WorkshopInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.List;
import java.util.Optional;

/**
 * The block panel of the crosshair HUD for the golem automation blocks: the rows of the server's snapshot of the block under the
 * crosshair, see {@link WorkshopInfo#rows}. Drawn by {@link CrosshairHud}, at the same place
 * as the libation panel. Client side only.
 */
public final class GolemWorkshopHud {

    private GolemWorkshopHud() {
    }

    /**
     * @return the rows of the block the crosshair is on, empty if it shows nothing or the server has not answered yet.
     */
    public static List<InfoRow> rows(Minecraft minecraft) {
        if (!ClientConfig.BLOCK_HUD.get() || minecraft.level == null || !(minecraft.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) {
            return List.of();
        }
        BlockPos pos = hit.getBlockPos();
        Optional<WorkshopInfo> snapshot = WorkshopInfoCache.snapshotAt(pos);
        if (snapshot.isEmpty()) {
            return List.of();
        }
        boolean holdingStylus = minecraft.player != null && WorkplaceTargeting.heldStylus(minecraft.player) != null;
        return WorkshopInfo.rows(snapshot.get(), holdingStylus);
    }
}
