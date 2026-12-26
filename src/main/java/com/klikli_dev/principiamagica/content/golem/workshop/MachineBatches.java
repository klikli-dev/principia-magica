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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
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
 * The rules of machine batches: how much a workshop's batches claim for an order or for a stock target, and how the golems and the poll work the
 * machines. A batch's claim is counted with the golems' claims, and only there: the golem that handed its crafts to the machine no longer claims
 * them, so {@link OrderAccounting} and the stock planning count each result once.
 * <p>
 * A machine is read and fed through its sides, see {@link MachineSide}: ingredients go in through the sides with the {@link MachineSide#INPUT} role,
 * results come out through the sides with the {@link MachineSide#OUTPUT} role. A role with no side uses the sides that are {@link MachineSide#ANY}.
 * Every side of the role is tried, and a handler that two sides share is used once. The machine's item capability is read per side, so a machine is
 * never a storage container, see {@link ContainerAccess}.
 * <p>
 * A golem that works on a machine reserves it, see {@link #reserve}: one golem at a time walks to a machine, and a machine is only chosen if it
 * takes a craft now, see {@link #freeMachine}. The poll runs once per server tick, and looks at a machine once every {@link #POLL_TICKS} ticks,
 * staggered per machine, while its chunk is loaded. It never loads a chunk.
 */
public final class MachineBatches {

    /**
     * The ticks between two looks at a machine while its batch runs: about once a second.
     */
    public static final int POLL_TICKS = 20;

    /**
     * The ticks a golem may wait for a free machine with its ingredients in the pouch, about 10 seconds, before it ends its run.
     */
    public static final long NO_MACHINE_TICKS = 200L;

    /**
     * The vanilla cooking time is multiplied by this to give a batch its time limit without new output.
     */
    public static final int VANILLA_TIME_FACTOR = 3;

    /**
     * The least time limit, in seconds, a vanilla cooking recipe gives a batch.
     */
    public static final int VANILLA_MIN_SECONDS = 30;

    /**
     * The machine each golem reserved. A reservation ends when the golem releases it, or when the golem is gone; see {@link #reservedByOther}.
     */
    private static final Map<GlobalPos, UUID> RESERVED = new HashMap<>();

    /**
     * The tick each golem started waiting for a free machine, see {@link #waitedTooLong}.
     */
    private static final Map<UUID, Long> WAITING_SINCE = new HashMap<>();

    private MachineBatches() {
    }

    /**
     * @return how many results of the order the batches of the workshop still owe: the claims of the batches made for the order
     */
    public static int claimedForOrder(ServerLevel level, UUID workshop, UUID order) {
        int total = 0;
        for (MachineBatch batch : Workshops.of(level).batchesOf(workshop)) {
            if (batch.purpose() instanceof CraftPurpose.Order owned && owned.order().equals(order) && standing(level, Workshops.of(level), batch)) {
                total += batch.claim();
            }
        }
        return total;
    }

    /**
     * @return the standing batches of the workshop that were made for the order, see {@link #standing}
     */
    public static List<MachineBatch> batchesForOrder(ServerLevel level, UUID workshop, UUID order) {
        List<MachineBatch> found = new ArrayList<>();
        for (MachineBatch batch : Workshops.of(level).batchesOf(workshop)) {
            if (batch.purpose() instanceof CraftPurpose.Order owned && owned.order().equals(order) && standing(level, Workshops.of(level), batch)) {
                found.add(batch);
            }
        }
        return found;
    }

    /**
     * @return the position of the marked machine of the recipe's kind that the workshop may feed, if one is marked: its block is the machine's, the tied
     * one if the recipe names one, and it stands or is not loaded now. Empty if none is marked.
     */
    public static Optional<BlockPos> markedFor(ServerLevel level, Workshop workshop, MachineRecipe recipe) {
        return markedAll(level, workshop, recipe).stream().findFirst();
    }

    /**
     * @return the positions of all marked machines of the recipe's kind that the workshop may feed, in part order, see {@link #markedFor}
     */
    public static List<BlockPos> markedAll(ServerLevel level, Workshop workshop, MachineRecipe recipe) {
        List<BlockPos> marked = new ArrayList<>();
        for (WorkshopPart part : workshop.parts()) {
            if (part.kind() != PartKind.MACHINE || part.machine().isEmpty() || !part.machine().get().block().equals(recipe.block())) {
                continue;
            }

            if (recipe.tied().isPresent() && !recipe.tied().get().equals(part.pos())) {
                continue;
            }

            if (!level.isLoaded(part.pos()) || blockStands(level, part.pos(), part.machine().get())) {
                marked.add(part.pos().immutable());
            }
        }
        return marked;
    }

    /**
     * @return how many of the kind the batches of the workshop still owe to the container's stock target: the claims of the batches made for the
     * container, of the kind
     */
    public static int claimedForStock(ServerLevel level, UUID workshop, BlockPos container, ItemStack kind) {
        int total = 0;
        for (MachineBatch batch : Workshops.of(level).batchesOf(workshop)) {
            if (batch.purpose() instanceof CraftPurpose.Stock stock && stock.container().equals(container)
                    && StorageItems.sameKind(batch.recipe().result(), kind) && standing(level, Workshops.of(level), batch)) {
                total += batch.claim();
            }
        }
        return total;
    }

    /**
     * The machine of the workshop that the golem may feed a batch of the recipe into now: a marked machine of the recipe's block, the tied one if the
     * recipe names one, that is loaded, runs no batch, has an empty output, is not reserved by another golem, and takes one craft of the recipe now.
     * Empty if there is none.
     *
     * @param golem the golem that asks; its own reservation does not count against a machine
     */
    public static Optional<BlockPos> freeMachine(ServerLevel level, Workshop workshop, MachineRecipe recipe, UUID golem) {
        return freeMachines(level, workshop, recipe, golem).stream().findFirst();
    }

    /**
     * @return all machines of the workshop that are free for the golem and the recipe, in part order, see {@link #freeMachine}. A machine that another
     * golem claimed for a step of a production is not free either, see {@link ProductionMachines}.
     */
    public static List<BlockPos> freeMachines(ServerLevel level, Workshop workshop, MachineRecipe recipe, UUID golem) {
        List<BlockPos> free = new ArrayList<>();
        for (WorkshopPart part : workshop.parts()) {
            if (part.kind() != PartKind.MACHINE || part.machine().isEmpty() || !part.machine().get().block().equals(recipe.block())) {
                continue;
            }

            if (recipe.tied().isPresent() && !recipe.tied().get().equals(part.pos())) {
                continue;
            }

            BlockPos pos = part.pos();
            GlobalPos key = GlobalPos.of(level.dimension(), pos);
            if (!level.isLoaded(pos) || Workshops.of(level).batchAt(key).isPresent() || reservedByOther(level, key, golem)
                    || ProductionMachines.claimedByOther(level, pos, golem)) {
                continue;
            }

            Machine machine = part.machine().get();
            if (!blockStands(level, pos, machine)) {
                continue;
            }

            if (outputCount(level, pos, machine) == 0 && acceptsOneCraft(level, pos, machine, recipe)) {
                free.add(pos.immutable());
            }
        }
        return free;
    }

    /**
     * Reserves the machine for the golem: until the golem releases it, no other golem walks to it.
     */
    public static void reserve(ServerLevel level, BlockPos machine, UUID golem) {
        RESERVED.put(GlobalPos.of(level.dimension(), machine), golem);
    }

    /**
     * Drops the reservation of the machine, whoever holds it. Used when a machine is gone, see the tests that reuse their areas.
     */
    public static void unreserve(GlobalPos machine) {
        RESERVED.remove(machine);
    }

    /**
     * @return true if another golem holds a reservation on the machine, and that golem is still in the level. A reservation of a golem that is gone is
     * dropped here.
     */
    public static boolean reservedByOther(ServerLevel level, GlobalPos machine, UUID golem) {
        UUID holder = RESERVED.get(machine);
        if (holder == null || holder.equals(golem)) {
            return false;
        }

        Entity entity = level.getEntity(holder);
        if (entity != null && entity.isAlive()) {
            return true;
        }

        RESERVED.remove(machine);
        return false;
    }

    /**
     * Releases every reservation of the golem, and its wait: when its run ends, or it is removed.
     */
    public static void release(UUID golem) {
        releaseReservations(golem);
        WAITING_SINCE.remove(golem);
    }

    /**
     * Releases the reservations of the golem only, and keeps its wait: a golem that collects holds no machine for a feed, and its wait for one goes on.
     */
    public static void releaseReservations(UUID golem) {
        RESERVED.values().removeIf(golem::equals);
    }

    /**
     * Records that the golem waits for a free machine now, and tells whether it has waited the {@link #NO_MACHINE_TICKS} or more. A golem that waited
     * too long ends its run, see {@link #clearWait}.
     */
    public static boolean waitedTooLong(ServerLevel level, UUID golem) {
        long now = level.getGameTime();
        long since = WAITING_SINCE.computeIfAbsent(golem, found -> now);
        return now - since >= NO_MACHINE_TICKS;
    }

    /**
     * Ends the golem's wait: it found a machine, or it has no run to wait with.
     */
    public static void clearWait(UUID golem) {
        WAITING_SINCE.remove(golem);
    }

    /**
     * Forgets all reservations and waits, when the server stops.
     */
    public static void forgetAll() {
        RESERVED.clear();
        WAITING_SINCE.clear();
        MachineFuel.forgetAll();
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
     * @return how many items the output side lets out of the slot right now: a furnace's bottom side shows its fuel slot, but lets no coal out of it,
     * so the fuel is not the machine's output. Nothing is taken: the extract is simulated and rolled back.
     */
    private static int extractable(ResourceHandler<ItemResource> output, int slot) {
        ItemResource resource = output.getResource(slot);
        if (resource.isEmpty()) {
            return 0;
        }

        try (Transaction transaction = Transaction.openRoot()) {
            return output.extract(slot, resource, output.getAmountAsInt(slot), transaction);
        }
    }

    /**
     * @return how many items the machine's output lets out, of any kind
     */
    public static int outputCount(ServerLevel level, BlockPos machine, Machine data) {
        int count = 0;
        for (ResourceHandler<ItemResource> output : handlersOf(level, machine, data, MachineSide.OUTPUT)) {
            for (int slot = 0; slot < output.size(); slot++) {
                count += extractable(output, slot);
            }
        }
        return count;
    }

    /**
     * @return true if one of the machine's output slots holds as many items as the item's stack can: the output has no room for another item of it
     */
    public static boolean outputFull(ServerLevel level, BlockPos machine, Machine data) {
        for (ResourceHandler<ItemResource> output : handlersOf(level, machine, data, MachineSide.OUTPUT)) {
            for (int slot = 0; slot < output.size(); slot++) {
                ItemResource resource = output.getResource(slot);
                if (!resource.isEmpty() && extractable(output, slot) >= resource.toStack().getMaxStackSize()) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * @return how many results of the kind the machine's output lets out, over the output handlers, see {@link #handlersOf}
     */
    public static int outputOf(ServerLevel level, BlockPos machine, Machine data, ItemStack result) {
        int count = 0;
        for (ResourceHandler<ItemResource> output : handlersOf(level, machine, data, MachineSide.OUTPUT)) {
            for (int slot = 0; slot < output.size(); slot++) {
                if (ItemStack.isSameItemSameComponents(output.getResource(slot).toStack(), result)) {
                    count += extractable(output, slot);
                }
            }
        }
        return count;
    }

    /**
     * @return true if one craft of the recipe goes into one of the machine's input sides now. Nothing is kept: the insert is rolled back.
     */
    static boolean acceptsOneCraft(ServerLevel level, BlockPos machine, Machine data, MachineRecipe recipe) {
        return capacity(level, machine, data, recipe, 1) == 1;
    }

    /**
     * @return the most crafts of the recipe, up to {@code most}, that go into one of the machine's input sides now. Nothing is kept: the inserts are
     * rolled back.
     */
    static int capacity(ServerLevel level, BlockPos machine, Machine data, MachineRecipe recipe, int most) {
        List<ResourceHandler<ItemResource>> inputs = handlersOf(level, machine, data, MachineSide.INPUT);
        for (int crafts = most; crafts >= 1; crafts--) {
            List<Need> needs = needsOf(recipe, crafts);
            for (ResourceHandler<ItemResource> input : inputs) {
                try (Transaction transaction = Transaction.openRoot()) {
                    if (needs.stream().allMatch(need -> input.insert(ItemResource.of(need.kind()), need.amount(), transaction) == need.amount())) {
                        return crafts;
                    }
                }
            }
        }
        return 0;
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
     * What emptying a machine's output moved: the results of the batch, which count against its claim, and the other items, which go to storage and
     * never count.
     *
     * @param results how many results of the batch went into the pouch
     * @param others  how many other items went into the pouch
     */
    public record Emptied(int results, int others) {
    }

    /**
     * Takes the output of the machine into the pouch, as far as the pouch has room: the results of the batch up to {@code resultLimit}, which is what
     * the batch still owes, and every other item, by-products and any results beyond the limit. An item the pouch has no room for stays in the machine,
     * and the machine is not free until it is gone.
     *
     * @param result      the batch's result, or empty for an idle machine, whose output is emptied with no results counted
     * @param resultLimit how many results of the batch may be taken and counted
     */
    public static Emptied empty(ServerLevel level, BlockPos machine, Machine data, Optional<ItemStack> result, int resultLimit, CraftPouch pouch) {
        int resultsLeft = Math.max(0, resultLimit);
        int results = 0;
        int others = 0;
        for (ResourceHandler<ItemResource> output : handlersOf(level, machine, data, MachineSide.OUTPUT)) {
            for (int slot = 0; slot < output.size(); slot++) {
                ItemResource resource = output.getResource(slot);
                if (resource.isEmpty()) {
                    continue;
                }

                ItemStack stack = resource.toStack();
                boolean counted = result.isPresent() && resultsLeft > 0 && ItemStack.isSameItemSameComponents(stack, result.get());
                int take = Math.min(output.getAmountAsInt(slot), pouch.room(stack));
                if (counted) {
                    take = Math.min(take, resultsLeft);
                }
                if (take <= 0) {
                    continue;
                }

                try (Transaction transaction = Transaction.openRoot()) {
                    int extracted = output.extract(slot, resource, take, transaction);
                    int inserted = extracted > 0 ? pouch.insert(stack.copyWithCount(extracted)) : 0;
                    if (inserted == extracted && extracted > 0) {
                        transaction.commit();
                        if (counted) {
                            results += extracted;
                            resultsLeft -= extracted;
                        } else {
                            others += extracted;
                        }
                    } else if (inserted > 0) {
                        pouch.removeKind(stack, inserted);
                    }
                }
            }
        }
        return new Emptied(results, others);
    }

    /**
     * The result of clearing a batch: how many of the batch's inputs were taken out and given to the player, how many results of the batch were taken
     * out, and how many items stay in the machine's output.
     *
     * @param inputsTaken   the inputs taken out of the machine
     * @param resultsTaken  the results of the batch taken out, up to what it owed
     * @param staysInside   the items the machine's output still holds
     */
    public record Cleared(int inputsTaken, int resultsTaken, int staysInside) {
    }

    /**
     * Clears the batch of the machine: it ends, its claim is freed at once. The inputs it put in, up to what the crafts need, and the results it still
     * owes are taken out and given to the player, the rest of the inventory's overflow is dropped at the player. By-products stay in the machine and are
     * reported. The caller checks the player's rights, see {@code WorkshopBoardActions}.
     *
     * @return the outcome, or empty if no batch runs there
     */
    public static Optional<Cleared> clear(ServerLevel level, BlockPos machine, Player player) {
        Workshops data = Workshops.of(level);
        GlobalPos key = GlobalPos.of(level.dimension(), machine);
        Optional<MachineBatch> batch = data.batchAt(key);
        if (batch.isEmpty()) {
            return Optional.empty();
        }

        data.removeBatch(key);
        // A production that ran the batch ends in this step: what the player takes is no longer its
        ProductionMachines.batchRemoved(level, batch.get());
        Optional<Machine> marked = data.get(batch.get().workshop()).flatMap(workshop -> workshop.partAt(machine)).flatMap(WorkshopPart::machine);
        if (marked.isEmpty()) {
            return Optional.of(new Cleared(0, 0, 0));
        }

        int inputs = 0;
        for (Need need : needsOf(batch.get().recipe(), batch.get().crafts())) {
            inputs += takeFrom(level, machine, marked.get(), MachineSide.INPUT, need.kind(), need.amount(), player);
        }
        int results = takeFrom(level, machine, marked.get(), MachineSide.OUTPUT, batch.get().recipe().result(), batch.get().claim(), player);
        return Optional.of(new Cleared(inputs, results, outputCount(level, machine, marked.get())));
    }

    /**
     * Takes up to the amount of the kind out of the machine's sides with the role, and gives it to the player.
     *
     * @return how many were taken
     */
    private static int takeFrom(ServerLevel level, BlockPos machine, Machine data, MachineSide role, ItemStack kind, int amount, Player player) {
        int left = amount;
        for (ResourceHandler<ItemResource> handler : handlersOf(level, machine, data, role)) {
            for (int slot = 0; slot < handler.size() && left > 0; slot++) {
                ItemResource resource = handler.getResource(slot);
                if (resource.isEmpty() || !ItemStack.isSameItemSameComponents(resource.toStack(), kind)) {
                    continue;
                }

                int take = Math.min(handler.getAmountAsInt(slot), left);
                try (Transaction transaction = Transaction.openRoot()) {
                    int extracted = handler.extract(slot, resource, take, transaction);
                    transaction.commit();
                    left -= extracted;
                    giveTo(player, resource.toStack().copyWithCount(extracted));
                }
            }
        }
        return amount - left;
    }

    /**
     * Gives the stack to the player's inventory, and drops what does not fit at the player.
     */
    private static void giveTo(Player player, ItemStack stack) {
        ItemStack rest = stack.copy();
        player.getInventory().add(rest);
        if (!rest.isEmpty()) {
            player.drop(rest, false);
        }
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
     * The output a vanilla cooker gives for the recipe's first input: the result of smelting in a furnace, blasting in a blast furnace, or smoking in
     * a smoker. The tablet screen fills the output in from it, and shows a hint if the output differs. Empty for any other block, or if the input has
     * no such recipe.
     *
     * @param level  the level the recipes are read from, a server or a client level
     * @param recipe the machine form, see {@link MachineRecipe#inputs}
     * @return a copy of the recipe's result, with its count
     */
    public static Optional<ItemStack> vanillaResult(Level level, MachineRecipe recipe) {
        if (recipe.inputs().isEmpty()) {
            return Optional.empty();
        }

        SingleRecipeInput input = new SingleRecipeInput(recipe.inputs().get(0).item().copyWithCount(1));
        Optional<RecipeHolder<?>> holder = cookingOf(level, recipe.block(), input);
        if (holder.isEmpty() || !(holder.get().value() instanceof AbstractCookingRecipe cooking)) {
            return Optional.empty();
        }

        return Optional.of(cooking.assemble(input).copy());
    }

    /**
     * @return the vanilla cooking recipe of the block's kind for the input: smelting in a furnace, blasting in a blast furnace, smoking in a smoker.
     * Empty for any other block, or if the input has no such recipe.
     */
    private static Optional<RecipeHolder<?>> cookingOf(Level level, Identifier block, SingleRecipeInput input) {
        if (!(level.recipeAccess() instanceof RecipeManager manager)) {
            return Optional.empty();
        }

        if (block.equals(Identifier.fromNamespaceAndPath("minecraft", "furnace"))) {
            return manager.getRecipeFor(RecipeType.SMELTING, input, level).map(holder -> holder);
        }
        if (block.equals(Identifier.fromNamespaceAndPath("minecraft", "blast_furnace"))) {
            return manager.getRecipeFor(RecipeType.BLASTING, input, level).map(holder -> holder);
        }
        if (block.equals(Identifier.fromNamespaceAndPath("minecraft", "smoker"))) {
            return manager.getRecipeFor(RecipeType.SMOKING, input, level).map(holder -> holder);
        }
        return Optional.empty();
    }

    /**
     * @return true if the batch's machine still stands where the workshop marks it: its position is in a loaded chunk, and the block there is the
     * machine's block. An unloaded position never counts as broken, and a block that changes only its state (lit) is still the same block. A batch of
     * another dimension than the level's is taken as standing.
     */
    public static boolean standing(ServerLevel level, Workshops data, MachineBatch batch) {
        if (!batch.machine().dimension().equals(level.dimension())) {
            return true;
        }

        BlockPos pos = batch.machine().pos();
        if (!level.isLoaded(pos)) {
            return true;
        }

        Optional<Machine> marked = data.get(batch.workshop()).flatMap(workshop -> workshop.partAt(pos)).flatMap(WorkshopPart::machine);
        return marked.isPresent() && blockStands(level, pos, marked.get());
    }

    /**
     * @return true if the block at the position is the block of the machine
     */
    public static boolean blockStands(ServerLevel level, BlockPos pos, Machine machine) {
        return BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).equals(machine.block());
    }

    /**
     * The server tick: every batch whose machine is due for a look is polled. A machine's look is due once every {@link #POLL_TICKS} ticks, at a
     * phase of its own, so the machines of the workshops do not all look on the same tick.
     */
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        long now = server.getTickCount();
        Workshops data = Workshops.of(server.overworld());
        // A machine that went away frees its claim in the tick it went: its batch ends and its reservation is released, see standing
        for (MachineBatch batch : List.copyOf(data.allBatches())) {
            ServerLevel gone = server.getLevel(batch.machine().dimension());
            if (gone != null && !standing(gone, data, batch)) {
                data.removeBatch(batch.machine());
                unreserve(batch.machine());
                ProductionMachines.batchRemoved(gone, batch);
            }
        }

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
        MachineBatch polled = batch.polled(batch.loadedTicks() + POLL_TICKS, output, OrderAccounting.waitsForFuel(level, batch));
        data.putBatch(polled);
        if (output > batch.seen()) {
            data.wake(batch.workshop());
        }
    }
}
