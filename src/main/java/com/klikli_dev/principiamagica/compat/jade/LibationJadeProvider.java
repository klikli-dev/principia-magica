// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jade;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.client.LibationHud;
import com.klikli_dev.principiamagica.content.libation.sema.SemaTableBlockEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * Shows the libation of a libation host, with the same lines as the libation HUD. The client already holds the block entity state, which
 * the hosts sync with their normal block entity updates, so no server data is needed.
 */
public class LibationJadeProvider implements IBlockComponentProvider {

    @Override
    public Identifier getUid() {
        return PrincipiaMagica.loc("libation");
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        BlockEntity blockEntity = accessor.getBlockEntity();
        if (blockEntity instanceof SemaTableBlockEntity sema) {
            Level level = accessor.getLevel();
            tooltip.add(LibationHud.libationLine(sema.getLibation()));
            for (Component line : LibationHud.semaLines(sema, level, level.getGameTime(), 0.0F)) {
                tooltip.add(line);
            }
        } else if (blockEntity instanceof LibationContainer container) {
            tooltip.add(LibationHud.libationLine(container.getLibation()));
        }
    }
}
