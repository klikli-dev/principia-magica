// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jade;

import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardBlockEntity;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IServerDataProvider;

import java.util.Optional;

/**
 * The server half of the order board's Jade lines: whether the board has a workshop, its open orders, its loaded golems, and its marked machines with
 * how many make and how many are stuck. The client's {@link OrderBoardJadeProvider} draws them. Jade refuses a data provider that is also a component
 * provider, so the two are separate.
 */
public class OrderBoardJadeDataProvider implements IServerDataProvider<BlockAccessor> {
    static final String CONNECTED = "connected";
    static final String OPEN = "open";
    static final String GOLEMS = "golems";
    static final String MACHINES = "machines";
    static final String MAKING = "making";
    static final String STUCK = "stuck";

    @Override
    public Identifier getUid() {
        return JadeUids.ORDER_BOARD;
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (!(accessor.getBlockEntity() instanceof OrderBoardBlockEntity board) || !(accessor.getLevel() instanceof ServerLevel level)) {
            return;
        }

        Optional<Workshop> workshop = board.workshop().flatMap(id -> Workshops.of(level).get(id));
        data.putBoolean(CONNECTED, workshop.isPresent());
        workshop.ifPresent(found -> {
            data.putInt(OPEN, found.orders().size());
            data.putInt(GOLEMS, OrderAccounting.loadedGolems(level, found).size());
            int machines = 0;
            int making = 0;
            int stuck = 0;
            for (WorkshopPart part : found.parts()) {
                if (part.kind() != PartKind.MACHINE || part.machine().isEmpty()) {
                    continue;
                }
                machines++;
                Optional<MachineBatch> batch = Workshops.of(level).batchAt(GlobalPos.of(level.dimension(), part.pos()));
                if (batch.isPresent()) {
                    making++;
                    if (batch.get().state() == MachineBatch.State.STUCK) {
                        stuck++;
                    }
                }
            }
            data.putInt(MACHINES, machines);
            data.putInt(MAKING, making);
            data.putInt(STUCK, stuck);
        });
    }
}
