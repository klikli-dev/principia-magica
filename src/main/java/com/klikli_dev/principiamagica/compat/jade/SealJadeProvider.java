// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jade;

import com.klikli_dev.principiamagica.content.seal.SealKind;
import com.klikli_dev.principiamagica.content.seal.SealText;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import java.util.List;

/**
 * Shows a seal's mode and a short summary in Jade, with the same text as the item tooltip. The values come from the server, see
 * {@link SealJadeDataProvider}.
 */
public class SealJadeProvider implements IBlockComponentProvider {

    @Override
    public Identifier getUid() {
        return JadeUids.SEAL;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (!data.contains(SealJadeDataProvider.KIND)) {
            return;
        }

        SealKind kind = SealKind.valueOf(data.getStringOr(SealJadeDataProvider.KIND, SealKind.ITEMS.name()));
        List<Component> lines = SealText.lines(data.getBooleanOr(SealJadeDataProvider.FILTERS, false), kind,
                data.getIntOr(SealJadeDataProvider.COUNT, 0), data.getBooleanOr(SealJadeDataProvider.DENY, false),
                data.getBooleanOr(SealJadeDataProvider.RESPECT_DATA, false), true);
        for (Component line : lines) {
            tooltip.add(line);
        }
    }
}
