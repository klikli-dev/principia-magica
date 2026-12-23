// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jade;

import com.klikli_dev.principiamagica.content.seal.SealBlockEntity;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealMode;
import com.klikli_dev.principiamagica.content.seal.SealText;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import java.util.List;

/**
 * Shows a seal's mode and a short summary in Jade. The config is not synced to clients, so the server sends the mode, the count and the
 * component option with the Jade data, and the client builds the lines from them with the same text as the item tooltip.
 */
public class SealJadeProvider implements IServerDataProvider<BlockAccessor>, IBlockComponentProvider {

    private static final String MODE = "mode";
    private static final String COUNT = "count";
    private static final String EXACT = "exact";

    @Override
    public Identifier getUid() {
        return JadeUids.SEAL;
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (!(accessor.getBlockEntity() instanceof SealBlockEntity seal)) {
            return;
        }

        SealConfig config = seal.config();
        data.putString(MODE, config.effectiveMode().name());
        data.putInt(COUNT, SealText.count(config));
        data.putBoolean(EXACT, config.respectComponents());
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (!data.contains(MODE)) {
            return;
        }

        SealMode mode = SealMode.valueOf(data.getStringOr(MODE, SealMode.CONTENTS.name()));
        List<Component> lines = SealText.lines(mode, data.getIntOr(COUNT, 0), data.getBooleanOr(EXACT, false));
        for (Component line : lines) {
            tooltip.add(line);
        }
    }
}
