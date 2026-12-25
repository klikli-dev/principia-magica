// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jade;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * Shows the order board's workshop in Jade: whether it is connected, how many orders are open, and how many golems are loaded. The values come
 * from {@link OrderBoardJadeDataProvider}.
 */
public class OrderBoardJadeProvider implements IBlockComponentProvider {

    @Override
    public Identifier getUid() {
        return JadeUids.ORDER_BOARD;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (!data.contains(OrderBoardJadeDataProvider.CONNECTED)) {
            return;
        }

        if (!data.getBooleanOr(OrderBoardJadeDataProvider.CONNECTED, false)) {
            tooltip.add(Component.translatable("jade.principiamagica.order_board.unconnected"));
            return;
        }

        tooltip.add(Component.translatable("jade.principiamagica.order_board.open", data.getIntOr(OrderBoardJadeDataProvider.OPEN, 0)));
        tooltip.add(Component.translatable("jade.principiamagica.order_board.golems", data.getIntOr(OrderBoardJadeDataProvider.GOLEMS, 0)));
        int machines = data.getIntOr(OrderBoardJadeDataProvider.MACHINES, 0);
        if (machines > 0) {
            tooltip.add(Component.translatable("jade.principiamagica.order_board.machines", machines,
                    data.getIntOr(OrderBoardJadeDataProvider.MAKING, 0), data.getIntOr(OrderBoardJadeDataProvider.STUCK, 0)));
        }
    }
}
