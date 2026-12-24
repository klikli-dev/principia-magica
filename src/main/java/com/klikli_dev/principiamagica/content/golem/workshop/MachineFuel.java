// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPouch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The fuel of the machines: the fuel a machine keeps, the sides that take it, and the golem that brings it. A machine keeps its fuel target, see
 * {@link Machine#fuel()}; the golems fill it from the storage's surplus, and only while no other golem brings fuel to it, so a machine is never
 * overfilled.
 * <p>
 * Fuel goes in through the {@link MachineSide#FUEL} sides. A machine with no fuel side takes it through its {@link MachineSide#ANY} sides, but only if
 * no input side takes the fuel: the input slot never gets the fuel.
 */
public final class MachineFuel {

    /**
     * The machine each golem brings fuel to right now. One golem brings fuel to a machine at a time.
     */
    private static final Map<UUID, GlobalPos> CARRIED = new HashMap<>();

    /**
     * The contents of the fuel handlers when a golem last found the machine refusing its fuel, see {@link #refuse}.
     */
    private static final Map<GlobalPos, String> REFUSED = new HashMap<>();

    private MachineFuel() {
    }

    /**
     * @return true if the machine takes at least one of the fuel now: a fuel handler accepts it, simulated and rolled back. A machine whose fuel slot
     * holds other fuel, or a stack that is full, takes none, and no golem claims it.
     */
    public static boolean takes(ServerLevel level, BlockPos machine, Machine data, Machine.Fuel fuel) {
        Optional<ItemStack> kind = stackOf(fuel);
        return kind.isPresent() && fuelHandlers(level, machine, data, kind.get()).stream().anyMatch(handler -> acceptsOne(handler, kind.get()));
    }

    /**
     * Remembers that the machine refused the fuel the golem brought, while its contents were as they are now. The machine is not claimed for that fuel
     * again until its contents change, see {@link #refused}.
     */
    public static void refuse(ServerLevel level, BlockPos machine, Machine data, Machine.Fuel fuel) {
        REFUSED.put(GlobalPos.of(level.dimension(), machine), signature(level, machine, data, fuel));
    }

    /**
     * @return true if the machine refused the fuel while its contents are still as they were then
     */
    public static boolean refused(ServerLevel level, BlockPos machine, Machine data, Machine.Fuel fuel) {
        String known = REFUSED.get(GlobalPos.of(level.dimension(), machine));
        return known != null && known.equals(signature(level, machine, data, fuel));
    }

    /**
     * @return the contents of the fuel handlers, and the fuel's target: it changes with every change the machine's fuel can see
     */
    private static String signature(ServerLevel level, BlockPos machine, Machine data, Machine.Fuel fuel) {
        StringBuilder text = new StringBuilder(fuel.item() + "x" + fuel.amount());
        Optional<ItemStack> kind = stackOf(fuel);
        if (kind.isEmpty()) {
            return text.toString();
        }

        for (ResourceHandler<ItemResource> handler : fuelHandlers(level, machine, data, kind.get())) {
            for (int slot = 0; slot < handler.size(); slot++) {
                ItemStack stack = handler.getResource(slot).toStack();
                text.append('|').append(handler.getAmountAsInt(slot)).append(' ').append(stack.getItem()).append(stack.getComponents());
            }
        }
        return text.toString();
    }

    /**
     * @return the machine the golem brings fuel to, if it has a claim
     */
    public static Optional<GlobalPos> claimOf(UUID golem) {
        return Optional.ofNullable(CARRIED.get(golem));
    }

    /**
     * @return true if the golem brings fuel to a machine: it holds the claim, and must not start a run, see {@link #claimOf}
     */
    public static boolean carries(UUID golem) {
        return CARRIED.containsKey(golem);
    }

    /**
     * The golem claims the machine: until it releases the claim, no other golem brings fuel to the machine.
     */
    public static void claim(ServerLevel level, BlockPos machine, UUID golem) {
        CARRIED.put(golem, GlobalPos.of(level.dimension(), machine));
    }

    /**
     * Drops the claim of the golem, whatever the machine. The fuel it still holds is a leftover then, see {@link #claimOf}.
     */
    public static void release(UUID golem) {
        CARRIED.remove(golem);
    }

    /**
     * @return true if another golem that is still in the level claims the machine. A claim of a golem that is gone is dropped here.
     */
    public static boolean claimedByOther(ServerLevel level, GlobalPos machine, UUID golem) {
        for (Map.Entry<UUID, GlobalPos> entry : List.copyOf(CARRIED.entrySet())) {
            if (!entry.getValue().equals(machine) || entry.getKey().equals(golem)) {
                continue;
            }

            Entity holder = level.getEntity(entry.getKey());
            if (holder != null && holder.isAlive()) {
                return true;
            }
            CARRIED.remove(entry.getKey());
        }
        return false;
    }

    /**
     * Forgets all claims, when the server stops.
     */
    public static void forgetAll() {
        CARRIED.clear();
        REFUSED.clear();
    }

    /**
     * @return the item of the fuel, one of it
     */
    public static Optional<ItemStack> stackOf(Machine.Fuel fuel) {
        return BuiltInRegistries.ITEM.getOptional(fuel.item()).map(ItemStack::new);
    }

    /**
     * The handlers the fuel goes into: the handlers of the fuel sides. Without fuel sides, the handlers of the any sides, but only if no input side takes
     * the fuel. Empty if the machine takes no fuel.
     */
    public static List<ResourceHandler<ItemResource>> fuelHandlers(ServerLevel level, BlockPos machine, Machine data, ItemStack fuel) {
        List<ResourceHandler<ItemResource>> fuelSides = handlersOn(level, machine, sidesWith(data, MachineSide.FUEL));
        if (!fuelSides.isEmpty()) {
            return fuelSides;
        }

        List<Direction> inputs = sidesWith(data, MachineSide.INPUT);
        List<ResourceHandler<ItemResource>> inputHandlers = inputs.isEmpty()
                ? handlersOn(level, machine, sidesWith(data, MachineSide.ANY))
                : handlersOn(level, machine, inputs);
        for (ResourceHandler<ItemResource> input : inputHandlers) {
            if (acceptsOne(input, fuel)) {
                // The input takes the fuel: the fuel goes nowhere else but the fuel sides
                return List.of();
            }
        }
        return handlersOn(level, machine, sidesWith(data, MachineSide.ANY));
    }

    /**
     * How many of the fuel the machine holds. The fuel sides of a machine give its one fuel inventory, and each side's handler is a view of the same
     * slots, so the count is the largest total of the handlers, not their sum: a furnace with coal on four fuel sides holds the coal once.
     *
     * @return how many of the fuel the machine holds, in the handlers the fuel goes into
     */
    public static int fuelIn(ServerLevel level, BlockPos machine, Machine data, Machine.Fuel fuel) {
        Optional<ItemStack> kind = stackOf(fuel);
        if (kind.isEmpty()) {
            return 0;
        }

        int count = 0;
        for (ResourceHandler<ItemResource> handler : fuelHandlers(level, machine, data, kind.get())) {
            int inHandler = 0;
            for (int slot = 0; slot < handler.size(); slot++) {
                if (fuel.matches(handler.getResource(slot).toStack())) {
                    inHandler += handler.getAmountAsInt(slot);
                }
            }
            count = Math.max(count, inHandler);
        }
        return count;
    }

    /**
     * Puts the fuel from the pouch into the machine, as much as the wanted amount and the pouch allow, into the first fuel handler that takes it. The
     * pouch gives up exactly what the machine took.
     *
     * @return how much fuel went into the machine
     */
    public static int insert(ServerLevel level, BlockPos machine, Machine data, Machine.Fuel fuel, int wanted, CraftPouch pouch) {
        int inserted = 0;
        for (ItemStack kind : kindsIn(pouch, fuel)) {
            int left = wanted - inserted;
            if (left <= 0) {
                break;
            }
            int available = Math.min(left, pouch.count(stack -> ItemStack.isSameItemSameComponents(stack, kind)));
            inserted += insertKind(level, machine, data, kind, available, pouch);
        }
        return inserted;
    }

    /**
     * @return one stack of each kind of the fuel that the pouch holds, with the components the pouch's stacks have: a renamed coal is its own kind
     */
    private static List<ItemStack> kindsIn(CraftPouch pouch, Machine.Fuel fuel) {
        List<ItemStack> kinds = new ArrayList<>();
        for (ItemStack stack : pouch.stacks()) {
            if (fuel.matches(stack) && kinds.stream().noneMatch(kind -> ItemStack.isSameItemSameComponents(kind, stack))) {
                kinds.add(stack.copyWithCount(1));
            }
        }
        return kinds;
    }

    /**
     * Puts the kind into the first fuel handler that takes it. The pouch gives up exactly what the handler took, or the insert is rolled back: a
     * handler that took more than the pouch gave up is never committed.
     */
    private static int insertKind(ServerLevel level, BlockPos machine, Machine data, ItemStack kind, int available, CraftPouch pouch) {
        if (available <= 0) {
            return 0;
        }

        for (ResourceHandler<ItemResource> handler : fuelHandlers(level, machine, data, kind)) {
            try (Transaction transaction = Transaction.openRoot()) {
                int inserted = handler.insert(ItemResource.of(kind), available, transaction);
                if (inserted <= 0) {
                    continue;
                }

                int removed = pouch.removeKind(kind, inserted);
                if (removed == inserted) {
                    transaction.commit();
                    return inserted;
                }

                // The pouch gave up less than the handler took: the pouch gets back what it gave, and the transaction is not committed
                pouch.insert(kind.copyWithCount(removed));
            }
        }
        return 0;
    }

    /**
     * @return true if the handler takes one of the kind. Nothing is kept: the insert is rolled back.
     */
    private static boolean acceptsOne(ResourceHandler<ItemResource> handler, ItemStack kind) {
        try (Transaction transaction = Transaction.openRoot()) {
            return handler.insert(ItemResource.of(kind), 1, transaction) > 0;
        }
    }

    private static List<ResourceHandler<ItemResource>> handlersOn(ServerLevel level, BlockPos machine, List<Direction> sides) {
        List<ResourceHandler<ItemResource>> handlers = new ArrayList<>();
        for (Direction side : sides) {
            ResourceHandler<ItemResource> handler = level.getCapability(Capabilities.Item.BLOCK, machine, side);
            if (handler != null && handlers.stream().noneMatch(found -> found == handler)) {
                handlers.add(handler);
            }
        }
        return handlers;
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
}
