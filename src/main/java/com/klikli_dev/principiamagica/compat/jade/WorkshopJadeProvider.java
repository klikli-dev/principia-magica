// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jade;

import com.klikli_dev.principiamagica.ClientConfig;
import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceTargeting;
import com.klikli_dev.principiamagica.content.golem.workshop.client.WorkshopInfoCache;
import com.klikli_dev.principiamagica.content.golem.workshop.info.WorkshopInfo;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * Shows the rows of a golem automation block, or a clay seal, in Jade: the same rows the crosshair HUD draws, see {@link WorkshopInfo#rows}.
 * The rows come from the server's snapshot the client already holds for the crosshair, see {@link WorkshopInfoCache}; nothing is computed
 * here. Marked machines are shown by {@link WorkshopMachineJadeProvider}, registered for the base block class.
 */
public class WorkshopJadeProvider implements IBlockComponentProvider {

    @Override
    public Identifier getUid() {
        return JadeUids.WORKSHOP;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        if (!ClientConfig.JADE_INFO.get()) {
            return;
        }
        WorkshopInfoCache.snapshotAt(accessor.getPosition()).ifPresent(info -> {
            boolean holdingStylus = WorkplaceTargeting.heldStylus(accessor.getPlayer()) != null;
            JadeRows.add(tooltip, WorkshopInfo.rows(info, holdingStylus));
        });
    }
}
