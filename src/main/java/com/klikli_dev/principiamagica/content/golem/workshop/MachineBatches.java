// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPouch;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * The rules of machine batches: how much a workshop's batches claim for an order or for a stock target, and how the golems and the poll work the
 * machines. A batch's claim is counted with the golems' claims, and only there: the golem that handed its crafts to the machine no longer claims
 * them, so {@link OrderAccounting} and the stock planning count each result once.
 * <p>
 * A machine is read and fed through its sides, see {@link MachineSide}: ingredients go in through an {@link MachineSide#INPUT} side, results come out
 * through an {@link MachineSide#OUTPUT} side, and a side that is {@link MachineSide#ANY} is used only where the machine has no side of the role. The
 * machine's item capability is read for each side, so a machine is never a storage container, see {@link ContainerAccess}.
 * <p>
 * The poll runs once per server tick, and looks at a machine once every {@link #POLL_TICKS} ticks, staggered per machine, while its chunk is loaded.
 * It never loads a chunk.
 */
public final class MachineBatches {

    /**
     * The ticks between two looks at a machine while its batch runs: about once a second.
     */
    public static final int POLL_TICKS = 20;

    private MachineBatches() {
    }

    /**
     * @return how many results of the order the batches of the workshop still owe: the claims of the batches made for the order
     */
    public static int claimedForOrder(ServerLevel level, UUID workshop, UUID order) {
        int total = 0;
        for (MachineBatch batch : Workshops.of(level).batchesOf(workshop)) {
            if (batch.purpose() instanceof CraftPurpose.Order owned && owned.order().equals(order)) {
                total += batch.claim();
            }
        }
        return total;
    }

    /**
     * @return how many of the kind the batches of the workshop still owe to the container's stock target: the claims of the batches made for the
     * container, of the kind
     */
    public static int claimedForStock(ServerLevel level, UUID workshop, BlockPos container, ItemStack kind) {
        int total = 0;
        for (MachineBatch batch : Workshops.of(level).batchesOf(workshop)) {
            if (batch.purpose() instanceof CraftPurpose.Stock stock && stock.container().equals(container)
                    && StorageItems.sameKind(batch.recipe().result(), kind)) {
                total += batch.claim();
            }
        }
        return total;
    }

    /**
     * @return the machine of the workshop that a golem may feed a batch of the recipe into now: a marked machine of the recipe's block, the tied one
     * if the recipe names one, that is loaded and runs no batch. Empty if there is none.
     */
    public static Optional<BlockPos> freeMachine(ServerLevel level, Workshop workshop, MachineRecipe recipe) {
        for (WorkshopPart part : workshop.parts()) {
            if (part.kind() != PartKind.MACHINE || part.machine().isEmpty() || !part.machine().get().block().equals(recipe.block())) {
                continue;
            }

            if (recipe.tied().isPresent() && !recipe.tied().get().equals(part.pos())) {
                continue;
            }

            if (level.isLoaded(part.pos()) && Workshops.of(level).batchAt(GlobalPos.of(level.dimension(), part.pos())).isEmpty()) {
                return Optional.of(part.pos().immutable());
            }
        }
        return Optional.empty();
    }

    /**
     * The item capability of a machine side: the side with the role, or with {@link MachineSide#ANY} if the machine has no side of the role. Empty if
     * the machine exposes no such side, or the block has no item capability there.
     */
    public static @Nullable ResourceHandler<ItemResource> handlerOf(ServerLevel level, BlockPos machine, Machine data, MachineSide role) {
        Optional<Direction> side = sideWith(data, role);
        if (side.isEmpty()) {
            side = sideWith(data, MachineSide.ANY);
        }
        return side.map(direction -> level.getCapability(Capabilities.Item.BLOCK, machine, direction)).orElse(null);
    }

    private static Optional<Direction> sideWith(Machine data, MachineSide role) {
        for (Direction direction : Direction.values()) {
            if (data.sideOf(direction) == role) {
                return Optional.of(direction);
            }
        }
        return Optional.empty();
    }

    /**
     * @return how many results of the kind the machine's output holds, see {@link #handlerOf} with {@link MachineSide#OUTPUT}
     */
    public static int outputOf(ServerLevel level, BlockPos machine, Machine data, ItemStack result) {
        ResourceHandler<ItemResource> output = handlerOf(level, machine, data, MachineSide.OUTPUT);
        if (output == null) {
            return 0;
        }

        int count = 0;
        for (int slot = 0; slot < output.size(); slot++) {
            if (ItemStack.isSameItemSameComponents(output.getResource(slot).toStack(), result)) {
                count += output.getAmountAsInt(slot);
            }
        }
        return count;
    }

    /**
     * Feeds whole crafts of the recipe into the machine's input, from the pouch: as many crafts as the pouch holds ingredients for, up to the wanted
     * crafts, and only the largest number of crafts that all go in. The insert is one transaction, so a craft that does not fit goes back to the pouch
     * and nothing is half put in.
     *
     * @return the crafts that went into the machine, zero if none fits
     */
    public static int feed(ServerLevel level, BlockPos machine, Machine data, MachineRecipe recipe, CraftPouch pouch, int wanted) {
        ResourceHandler<ItemResource> input = handlerOf(level, machine, data, MachineSide.INPUT);
        if (input == null) {
            return 0;
        }

        for (int crafts = wanted; crafts >= 1; crafts--) {
            if (!holdsCrafts(pouch, recipe, crafts)) {
                continue;
            }

            try (Transaction transaction = Transaction.openRoot()) {
                boolean all = true;
                for (MachineRecipe.Input ingredient : recipe.inputs()) {
                    int needed = ingredient.count() * crafts;
                    if (input.insert(ItemResource.of(ingredient.item()), needed, transaction) < needed) {
                        all = false;
                        break;
                    }
                }

                if (all) {
                    transaction.commit();
                    for (MachineRecipe.Input ingredient : recipe.inputs()) {
                        pouch.removeKind(ingredient.item(), ingredient.count() * crafts);
                    }
                    return crafts;
                }
            }
        }
        return 0;
    }

    private static boolean holdsCrafts(CraftPouch pouch, MachineRecipe recipe, int crafts) {
        for (MachineRecipe.Input ingredient : recipe.inputs()) {
            if (pouch.count(stack -> ItemStack.isSameItemSameComponents(stack, ingredient.item())) < ingredient.count() * crafts) {
                return false;
            }
        }
        return true;
    }

    /**
     * Takes the results of the batch out of the machine's output into the pouch: as many as the batch still owes, as the pouch has room for. Other
     * items stay where they are.
     *
     * @param limit how many results the batch still owes
     * @return how many results went into the pouch
     */
    public static int collect(ServerLevel level, BlockPos machine, Machine data, ItemStack result, int limit, CraftPouch pouch) {
        ResourceHandler<ItemResource> output = handlerOf(level, machine, data, MachineSide.OUTPUT);
        if (output == null) {
            return 0;
        }

        int want = Math.min(limit, pouch.room(result));
        int moved = 0;
        try (Transaction transaction = Transaction.openRoot()) {
            for (int slot = 0; slot < output.size() && moved < want; slot++) {
                ItemResource resource = output.getResource(slot);
                if (!ItemStack.isSameItemSameComponents(resource.toStack(), result)) {
                    continue;
                }

                int take = Math.min(output.getAmountAsInt(slot), want - moved);
                moved += output.extract(slot, resource, take, transaction);
            }
            transaction.commit();
        }

        if (moved > 0) {
            pouch.insert(result.copyWithCount(moved));
        }
        return moved;
    }

    /**
     * The result of clearing a batch: how many of the batch's inputs the machine gave back, which were dropped at the machine, and how many results of
     * the batch stay in the machine's output.
     *
     * @param inputsTaken   the inputs taken out of the machine
     * @param resultsInside the results of the batch that stay in the machine
     */
    public record Cleared(int inputsTaken, int resultsInside) {
    }

    /**
     * Clears the batch of the machine: it ends, its claim is freed at once, and the inputs the machine gives back are taken out and dropped at the
     * machine. The results that stay inside are reported, not taken. Does nothing if no batch runs there.
     */
    public static Optional<Cleared> clear(ServerLevel level, BlockPos machine) {
        Workshops data = Workshops.of(level);
        GlobalPos key = GlobalPos.of(level.dimension(), machine);
        Optional<MachineBatch> batch = data.batchAt(key);
        if (batch.isEmpty()) {
            return Optional.empty();
        }

        data.removeBatch(key);
        Optional<Machine> marked = data.get(batch.get().workshop()).flatMap(workshop -> workshop.partAt(machine)).flatMap(WorkshopPart::machine);
        if (marked.isEmpty()) {
            return Optional.of(new Cleared(0, 0));
        }

        int taken = 0;
        ResourceHandler<ItemResource> input = handlerOf(level, machine, marked.get(), MachineSide.INPUT);
        if (input != null) {
            for (int slot = 0; slot < input.size(); slot++) {
                ItemResource resource = input.getResource(slot);
                if (resource.toStack().isEmpty()) {
                    continue;
                }

                int amount = input.getAmountAsInt(slot);
                try (Transaction transaction = Transaction.openRoot()) {
                    int extracted = input.extract(slot, resource, amount, transaction);
                    transaction.commit();
                    if (extracted > 0) {
                        Containers.dropItemStack(level, machine.getX() + 0.5, machine.getY() + 1.0, machine.getZ() + 0.5,
                                resource.toStack().copyWithCount(extracted));
                        taken += extracted;
                    }
                }
            }
        }

        int inside = outputOf(level, machine, marked.get(), batch.get().recipe().result());
        return Optional.of(new Cleared(taken, inside));
    }

    /**
     * The server tick: every batch whose machine is due for a look is polled. A machine's look is due once every {@link #POLL_TICKS} ticks, at a
     * phase of its own, so the machines of the workshops do not all look on the same tick.
     */
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        long now = server.getTickCount();
        Workshops data = Workshops.of(server.overworld());
        for (MachineBatch batch : data.allBatches()) {
            if (Math.floorMod(now + Math.floorMod(batch.machine().pos().hashCode(), POLL_TICKS), POLL_TICKS) != 0) {
                continue;
            }

            ServerLevel level = server.getLevel(batch.machine().dimension());
            if (level != null && level.isLoaded(batch.machine().pos())) {
                poll(level, data, batch);
            }
        }
    }

    /**
     * Looks at the machine of the batch: its loaded time moves on by one look, and its output is counted. New output wakes the workshop, so a
     * golem can collect it. A batch whose machine is no longer marked in its workshop is dropped with its claim, so no claim hangs.
     */
    static void poll(ServerLevel level, Workshops data, MachineBatch batch) {
        Optional<Machine> marked = data.get(batch.workshop()).flatMap(workshop -> workshop.partAt(batch.machine().pos())).flatMap(WorkshopPart::machine);
        if (marked.isEmpty()) {
            data.removeBatch(batch.machine());
            return;
        }

        int output = outputOf(level, batch.machine().pos(), marked.get(), batch.recipe().result());
        MachineBatch polled = batch.polled(batch.loadedTicks() + POLL_TICKS, output);
        data.putBatch(polled);
        if (output > batch.seen()) {
            data.wake(batch.workshop());
        }
    }
}
