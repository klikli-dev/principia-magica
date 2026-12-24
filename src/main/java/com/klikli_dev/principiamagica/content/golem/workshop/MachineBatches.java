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
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The rules of machine batches: how much a workshop's batches claim for an order or for a stock target, and how the golems and the poll work the
 * machines. A batch's claim is counted with the golems' claims, and only there: the golem that handed its crafts to the machine no longer claims
 * them, so {@link OrderAccounting} and the stock planning count each result once.
 * <p>
 * A machine is read and fed through its sides, see {@link MachineSide}: ingredients go in through the sides with the {@link MachineSide#INPUT} role,
 * results come out through the sides with the {@link MachineSide#OUTPUT} role. A role with no side uses the sides that are {@link MachineSide#ANY}.
 * Every side of the role is tried, and a handler that two sides share is used once. The machine's item capability is read per side, so a machine is
 * never a storage container, see {@link ContainerAccess}.
 * <p>
 * The poll runs once per server tick, and looks at a machine once every {@link #POLL_TICKS} ticks, staggered per machine, while its chunk is loaded.
 * It never loads a chunk.
 */
public final class MachineBatches {

    /**
     * The ticks between two looks at a machine while its batch runs: about once a second.
     */
    public static final int POLL_TICKS = 20;

    /**
     * The vanilla cooking time is multiplied by this to give a batch its time limit without new output.
     */
    public static final int VANILLA_TIME_FACTOR = 3;

    /**
     * The least time limit, in seconds, a vanilla cooking recipe gives a batch.
     */
    public static final int VANILLA_MIN_SECONDS = 30;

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
     * The item handlers of a machine's sides with the role: every side with the role, or, if the machine has no side with the role, every side that
     * is {@link MachineSide#ANY}. A handler that several sides share is listed once.
     */
    public static List<ResourceHandler<ItemResource>> handlersOf(ServerLevel level, BlockPos machine, Machine data, MachineSide role) {
        List<Direction> sides = sidesWith(data, role);
        if (sides.isEmpty()) {
            sides = sidesWith(data, MachineSide.ANY);
        }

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

    /**
     * @return how many results of the kind the machine's output holds, over the output handlers, see {@link #handlersOf}
     */
    public static int outputOf(ServerLevel level, BlockPos machine, Machine data, ItemStack result) {
        int count = 0;
        for (ResourceHandler<ItemResource> output : handlersOf(level, machine, data, MachineSide.OUTPUT)) {
            for (int slot = 0; slot < output.size(); slot++) {
                if (ItemStack.isSameItemSameComponents(output.getResource(slot).toStack(), result)) {
                    count += output.getAmountAsInt(slot);
                }
            }
        }
        return count;
    }

    /**
     * Feeds whole crafts of the recipe into the machine's input, from the pouch: as many crafts as the pouch holds ingredients for, up to the wanted
     * crafts, and only the largest number of crafts that all go in. Each side with the input role is tried for the crafts, see {@link #insertAll}.
     *
     * @return the crafts that went into the machine, zero if none fits
     */
    public static int feed(ServerLevel level, BlockPos machine, Machine data, MachineRecipe recipe, CraftPouch pouch, int wanted) {
        List<ResourceHandler<ItemResource>> inputs = handlersOf(level, machine, data, MachineSide.INPUT);
        for (int crafts = wanted; crafts >= 1; crafts--) {
            List<Need> needs = needsOf(recipe, crafts);
            if (!pouchHolds(pouch, needs)) {
                continue;
            }

            for (ResourceHandler<ItemResource> input : inputs) {
                if (insertAll(input, needs, pouch)) {
                    return crafts;
                }
            }
        }
        return 0;
    }

    /**
     * What one kind of ingredient the crafts need, summed over every entry of the recipe that names the kind.
     *
     * @param kind   the ingredient, a stack of the kind with its components
     * @param amount how many of the kind the crafts need
     */
    private record Need(ItemStack kind, int amount) {
    }

    /**
     * @return the needs of the crafts: one per kind, the entries of the recipe that name the same kind added up
     */
    static List<Need> needsOf(MachineRecipe recipe, int crafts) {
        List<Need> needs = new ArrayList<>();
        for (MachineRecipe.Input ingredient : recipe.inputs()) {
            int amount = ingredient.count() * crafts;
            int index = -1;
            for (int i = 0; i < needs.size() && index < 0; i++) {
                if (ItemStack.isSameItemSameComponents(needs.get(i).kind(), ingredient.item())) {
                    index = i;
                }
            }

            if (index < 0) {
                needs.add(new Need(ingredient.item(), amount));
            } else {
                needs.set(index, new Need(needs.get(index).kind(), needs.get(index).amount() + amount));
            }
        }
        return needs;
    }

    private static boolean pouchHolds(CraftPouch pouch, List<Need> needs) {
        for (Need need : needs) {
            if (pouch.count(stack -> ItemStack.isSameItemSameComponents(stack, need.kind())) < need.amount()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Puts every need into the input in one transaction, and takes the same amounts out of the pouch. Nothing is committed unless the machine takes
     * all of it and the pouch gives up exactly what the machine took; otherwise the insert is rolled back and the pouch keeps what it had.
     */
    private static boolean insertAll(ResourceHandler<ItemResource> input, List<Need> needs, CraftPouch pouch) {
        try (Transaction transaction = Transaction.openRoot()) {
            for (Need need : needs) {
                if (input.insert(ItemResource.of(need.kind()), need.amount(), transaction) < need.amount()) {
                    return false;
                }
            }

            List<Need> taken = new ArrayList<>();
            for (Need need : needs) {
                int removed = pouch.removeKind(need.kind(), need.amount());
                taken.add(new Need(need.kind(), removed));
                if (removed != need.amount()) {
                    for (Need back : taken) {
                        if (back.amount() > 0) {
                            pouch.insert(back.kind().copyWithCount(back.amount()));
                        }
                    }
                    return false;
                }
            }

            transaction.commit();
            return true;
        }
    }

    /**
     * Takes the results of the batch out of the machine's output into the pouch: as many as the batch still owes, as the pouch has room for. Other
     * items stay where they are.
     *
     * @param limit how many results the batch still owes
     * @return how many results went into the pouch
     */
    public static int collect(ServerLevel level, BlockPos machine, Machine data, ItemStack result, int limit, CraftPouch pouch) {
        int want = Math.min(limit, pouch.room(result));
        int moved = 0;
        for (ResourceHandler<ItemResource> output : handlersOf(level, machine, data, MachineSide.OUTPUT)) {
            try (Transaction transaction = Transaction.openRoot()) {
                int here = 0;
                for (int slot = 0; slot < output.size() && moved + here < want; slot++) {
                    ItemResource resource = output.getResource(slot);
                    if (!ItemStack.isSameItemSameComponents(resource.toStack(), result)) {
                        continue;
                    }

                    int take = Math.min(output.getAmountAsInt(slot), want - moved - here);
                    here += output.extract(slot, resource, take, transaction);
                }
                transaction.commit();
                moved += here;
            }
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
        for (ResourceHandler<ItemResource> input : handlersOf(level, machine, marked.get(), MachineSide.INPUT)) {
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
     * The recipe a batch runs with: the recipe as the tablet names it, with a time limit if it has none. A cooking recipe of the furnace kinds gets the
     * vanilla cooking time, see {@link #vanillaTimeLimit}.
     */
    public static MachineRecipe batchRecipe(ServerLevel level, MachineRecipe recipe) {
        if (recipe.timeLimit().isPresent()) {
            return recipe;
        }

        return vanillaTimeLimit(level, recipe)
                .map(seconds -> new MachineRecipe(recipe.block(), recipe.inputs(), recipe.result(), Optional.of(seconds), recipe.tied()))
                .orElse(recipe);
    }

    /**
     * The time limit in seconds that a vanilla cooking recipe gives a batch: its cooking time times {@link #VANILLA_TIME_FACTOR}, at least
     * {@link #VANILLA_MIN_SECONDS}. Empty if the machine is not a vanilla cooker, or no vanilla recipe of its first input is there.
     */
    public static Optional<Integer> vanillaTimeLimit(ServerLevel level, MachineRecipe recipe) {
        if (recipe.inputs().isEmpty()) {
            return Optional.empty();
        }

        SingleRecipeInput input = new SingleRecipeInput(recipe.inputs().get(0).item().copyWithCount(1));
        Optional<RecipeHolder<?>> holder = cookingOf(level, recipe.block(), input);
        if (holder.isEmpty() || !(holder.get().value() instanceof AbstractCookingRecipe cooking)) {
            return Optional.empty();
        }

        int ticks = cooking.cookingTime() * VANILLA_TIME_FACTOR;
        return Optional.of(Math.max(VANILLA_MIN_SECONDS, ticks / 20));
    }

    /**
     * @return the vanilla cooking recipe of the block's kind for the input: smelting in a furnace, blasting in a blast furnace, smoking in a smoker.
     * Empty for any other block, or if the input has no such recipe.
     */
    private static Optional<RecipeHolder<?>> cookingOf(ServerLevel level, Identifier block, SingleRecipeInput input) {
        if (block.equals(Identifier.fromNamespaceAndPath("minecraft", "furnace"))) {
            return level.recipeAccess().getRecipeFor(RecipeType.SMELTING, input, level).map(holder -> holder);
        }
        if (block.equals(Identifier.fromNamespaceAndPath("minecraft", "blast_furnace"))) {
            return level.recipeAccess().getRecipeFor(RecipeType.BLASTING, input, level).map(holder -> holder);
        }
        if (block.equals(Identifier.fromNamespaceAndPath("minecraft", "smoker"))) {
            return level.recipeAccess().getRecipeFor(RecipeType.SMOKING, input, level).map(holder -> holder);
        }
        return Optional.empty();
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
