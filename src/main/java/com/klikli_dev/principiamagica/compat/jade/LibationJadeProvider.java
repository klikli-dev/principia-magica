// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jade;

import com.klikli_dev.principiamagica.ClientConfig;
import com.klikli_dev.principiamagica.content.libation.client.LibationInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * Shows the rows of a libation block in Jade, the same rows the crosshair HUD draws, see {@link LibationInfo}.
 */
public class LibationJadeProvider implements IBlockComponentProvider {

    @Override
    public Identifier getUid() {
        return JadeUids.LIBATION;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        if (!ClientConfig.JADE_INFO.get()) {
            return;
        }
        float partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        JadeRows.add(tooltip, LibationInfo.rows(accessor.getLevel(), accessor.getPosition(), accessor.getBlockState(),
                accessor.getBlockEntity(), partialTick, accessor.getHitResult().getLocation(), accessor.getPlayer().getMainHandItem()));
    }
}
