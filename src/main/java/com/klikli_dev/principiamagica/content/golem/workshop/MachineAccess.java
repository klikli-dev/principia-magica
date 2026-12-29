// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * The one way the golem system reads and feeds a machine: only through the item capability of the machine's faces and the side roles of
 * {@link MachineSide}. A face marked {@link MachineSide#INPUT} is used for inserting and a face marked {@link MachineSide#OUTPUT} for extracting,
 * and only those marked faces are used for that role; several marked faces are all tried. Without a mark for the role, the faces that are
 * {@link MachineSide#ANY} are tried in a fixed order like a hopper: input through the top first, then the horizontal faces, the bottom last; output through
 * the bottom first, then the horizontal faces, the top last.
 * <p>
 * For input without marks, each ingredient kind chooses one face by what its capability accepts in principle: the first face in the input order with
 * a slot its handler says is valid for that kind. Different ingredients may therefore use different faces. The chosen face is used alone for that
 * ingredient: a face that is full now or holds another item is not skipped for another face, so an ingredient that is also a fuel never spills into
 * a face that only holds fuel. For output without marks, one face is chosen the same way without looking at what the slots hold: the first face in
 * the output order that has an item handler with a slot. The chosen face is used alone: if it does not offer the result now, there is no result
 * now, and no other face is tried, so an item on another face such as a fuel slot is never taken for the result. A machine that gives its results on
 * a face that is not first in the output order needs an OUTPUT mark from the Stylus. What a marked face accepts or gives is the capability's rule,
 * and so the player's choice.
 * <p>
 * No machine kind is known here: a machine without a top or bottom face simply has no capability there and the next face of the order is tried.
 */
public final class MachineAccess {

    /**
     * The order the faces of a machine without an input mark are tried in: top first, then the horizontal faces, bottom last.
     */
    static final List<Direction> INPUT_ORDER = List.of(Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST,
            Direction.DOWN);

    /**
     * The order the faces of a machine without an output mark are tried in: bottom first, then the horizontal faces, top last.
     */
    static final List<Direction> OUTPUT_ORDER = List.of(Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST,
            Direction.UP);

    private MachineAccess() {
    }

    /**
     * The handlers the kind goes in through: the faces marked {@link MachineSide#INPUT}, or else the one {@link MachineSide#ANY} face in the input
     * order whose capability has a slot valid for the kind in principle. Empty if neither exists. A face that is full now still has a valid slot, so
     * it is chosen and its handler refuses the insert; no other face is tried.
     */
    public static List<ResourceHandler<ItemResource>> inputHandlers(ServerLevel level, BlockPos machine, Machine data, ItemStack kind) {
        return inputHandlers(side -> level.getCapability(Capabilities.Item.BLOCK, machine, side), data, kind);
    }

    /**
     * @see #inputHandlers(ServerLevel, BlockPos, Machine, ItemStack)
     */
    public static List<ResourceHandler<ItemResource>> inputHandlers(Function<Direction, ResourceHandler<ItemResource>> capabilities, Machine data,
                                                                     ItemStack kind) {
        List<Direction> marked = sidesWith(data, MachineSide.INPUT);
        if (!marked.isEmpty()) {
            return handlers(capabilities, marked);
        }

        for (Direction side : INPUT_ORDER) {
            if (data.sideOf(side) != MachineSide.ANY) {
                continue;
            }
            ResourceHandler<ItemResource> handler = capabilities.apply(side);
            if (handler != null && isValidInPrinciple(handler, kind)) {
                return List.of(handler);
            }
        }
        return List.of();
    }

    /**
     * The handlers the recipe's result comes out through: the faces marked {@link MachineSide#OUTPUT}, or else the first {@link MachineSide#ANY} face
     * in the output order with an item handler of at least one slot, used alone whatever it holds now. Empty if neither exists.
     */
    public static List<ResourceHandler<ItemResource>> outputHandlers(ServerLevel level, BlockPos machine, Machine data, ItemStack result) {
        return outputHandlers(side -> level.getCapability(Capabilities.Item.BLOCK, machine, side), data, result);
    }

    /**
     * @see #outputHandlers(ServerLevel, BlockPos, Machine, ItemStack)
     */
    public static List<ResourceHandler<ItemResource>> outputHandlers(Function<Direction, ResourceHandler<ItemResource>> capabilities, Machine data,
                                                                      ItemStack result) {
        List<Direction> marked = sidesWith(data, MachineSide.OUTPUT);
        if (!marked.isEmpty()) {
            return handlers(capabilities, marked);
        }

        for (Direction side : OUTPUT_ORDER) {
            if (data.sideOf(side) != MachineSide.ANY) {
                continue;
            }
            ResourceHandler<ItemResource> handler = capabilities.apply(side);
            if (handler != null && handler.size() > 0) {
                return List.of(handler);
            }
        }
        return List.of();
    }

    /**
     * @return whether at least one slot of the handler says it is valid for the kind, whatever the slots hold now
     */
    static boolean isValidInPrinciple(ResourceHandler<ItemResource> handler, ItemStack kind) {
        if (kind.isEmpty()) {
            return false;
        }
        ItemResource resource = ItemResource.of(kind);
        for (int slot = 0; slot < handler.size(); slot++) {
            if (handler.isValid(slot, resource)) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return how many items the slot lets out right now. Nothing is taken: the extract is simulated and rolled back.
     */
    static int extractable(ResourceHandler<ItemResource> handler, int slot) {
        ItemResource resource = handler.getResource(slot);
        if (resource.isEmpty()) {
            return 0;
        }

        try (Transaction transaction = Transaction.openRoot()) {
            return handler.extract(slot, resource, handler.getAmountAsInt(slot), transaction);
        }
    }

    private static List<Direction> sidesWith(Machine data, MachineSide role) {
        List<Direction> sides = new ArrayList<>();
        for (Direction direction : Direction.values()) {
            if (data.sideOf(direction) == role) {
                sides.add(direction);
            }
        }
        return sides;
    }

    private static List<ResourceHandler<ItemResource>> handlers(Function<Direction, ResourceHandler<ItemResource>> capabilities,
                                                                 List<Direction> sides) {
        List<ResourceHandler<ItemResource>> handlers = new ArrayList<>();
        for (Direction side : sides) {
            ResourceHandler<ItemResource> handler = capabilities.apply(side);
            if (handler != null && handlers.stream().noneMatch(found -> found == handler)) {
                handlers.add(handler);
            }
        }
        return handlers;
    }
}
