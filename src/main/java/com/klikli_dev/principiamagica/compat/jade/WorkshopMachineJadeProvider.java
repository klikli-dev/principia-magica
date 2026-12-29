// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jade;

import com.klikli_dev.principiamagica.ClientConfig;
import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceTargeting;
import com.klikli_dev.principiamagica.content.golem.workshop.client.WorkshopInfoCache;
import com.klikli_dev.principiamagica.content.golem.workshop.info.WorkshopInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * The Jade rows of a marked machine. Jade registers providers per block class and {@link Block} is the base of every block, so registering
 * this one for {@link Block} reaches marked machines of any kind; it shows rows only for a {@link WorkshopInfo.Machine} snapshot, and Jade
 * de-duplicates providers by UID, so a block with its own workshop provider is not shown twice.
 */
public class WorkshopMachineJadeProvider implements IBlockComponentProvider {

    @Override
    public Identifier getUid() {
        return JadeUids.WORKSHOP_MACHINE;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        if (!ClientConfig.JADE_INFO.get()) {
            return;
        }
        WorkshopInfoCache.snapshotAt(accessor.getPosition())
                .filter(WorkshopInfo.Machine.class::isInstance)
                .ifPresent(info -> JadeRows.add(tooltip, WorkshopInfo.rows(info,
                        WorkplaceTargeting.heldStylus(accessor.getPlayer()) != null)));
    }
}
