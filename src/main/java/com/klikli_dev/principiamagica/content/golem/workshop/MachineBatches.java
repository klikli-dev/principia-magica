// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftContainer;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPouch;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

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
 * A machine is read and fed only through its item capabilities and the side roles of {@link MachineSide}, see {@link MachineAccess}: every
 * marked face is tried, and without a mark for the role one {@link MachineSide#ANY} face is chosen by the fixed face order without looking at what
 * the slots hold and used alone. A machine is never a storage container, see {@link ContainerAccess}. Collecting takes only the recipe's result,
 * never other items a face offers.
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
     * The loaded ticks a machine may hold some of a batch's results without giving more before a golem collects what is there: one minute. The batch
     * goes on waiting for the rest and keeps its claim; the time is the same for every machine and recipe.
     */
    public static final long PARTIAL_WAIT_TICKS = 60L * 20L;

    /**
     * The machine each golem reserved. A reservation ends when the golem releases it, or when the golem is gone; see {@link #reservedByOther}.
     */
    private static final Map<GlobalPos, UUID> RESERVED = new HashMap<>();

    /**
     * The tick each golem started waiting for a free machine, see {@link #waitedTooLong}.
     */
    private static final Map<UUID, Long> WAITING_SINCE = new HashMap<>();

    /**
     * The active lone-golem machine batch at each position, mapped to the owning golem's UUID.
     * Prevents two lone golems from feeding the same machine simultaneously.
     */
    private static final Map<GlobalPos, UUID> OWN_BATCHES = new HashMap<>();

    /**
     * The ticks a stock target or lone golem waits before the same recipe uses the same machine again after an interruption by its time limit. Other
     * machines may be used at once.
     */
    public static final long INTERRUPT_BACKOFF_TICKS = NO_MACHINE_TICKS;

    /**
     * The tick until which a recipe may not use a machine again after an interruption, per machine and recipe. Other machines are not affected.
     */
    private static final Map<CooldownKey, Long> COOLDOWNS = new HashMap<>();

    private record CooldownKey(GlobalPos machine, MachineRecipe recipe) {
    }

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
     * recipe names one, that is loaded, runs no batch, offers no extractable item that is a result of a machine recipe the workshop knows for its
     * block, is not reserved by another golem, and takes one craft of the recipe now. Empty if there is none.
     *
     * @param golem the golem that asks; its own reservation does not count against a machine
     */
    public static Optional<BlockPos> freeMachine(ServerLevel level, Workshop workshop, MachineRecipe recipe, UUID golem) {
        return freeMachines(level, workshop, recipe, golem).stream().findFirst();
    }

    /**
     * @return all machines of the workshop that are free for the golem and the recipe, in workshop part order. A machine that another golem claimed
     * for a step of a production is not free either, see {@link ProductionMachines}.
     */
    public static List<BlockPos> freeMachines(ServerLevel level, Workshop workshop, MachineRecipe recipe, UUID golem) {
        List<ItemStack> known = knownResults(level, workshop, recipe.block(), recipe);
        List<BlockPos> found = new ArrayList<>();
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
                    || ProductionMachines.claimedByOther(level, pos, golem) || coolingDown(level, key, recipe)) {
                continue;
            }

            Machine machine = part.machine().get();
            if (!blockStands(level, pos, machine)) {
                continue;
            }

            if (outputFree(level, pos, machine, recipe, known) && acceptsOneCraft(level, pos, machine, recipe)) {
                found.add(pos.immutable());
            }
        }
        return found;
    }

    /**
     * @return the block item for the given machine block id, for display names such as "Furnace"
     */
    public static ItemStack blockItem(Identifier block) {
        return new ItemStack(BuiltInRegistries.BLOCK.getValue(block).asItem());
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
        // A machine that is gone or freed by a clear no longer holds an interruption backoff either
        COOLDOWNS.keySet().removeIf(key -> key.machine().equals(machine));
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
     * Records that a lone golem owns an active machine batch at {@code machine}.
     */
    public static void registerOwnBatch(GlobalPos machine, UUID golem) {
        OWN_BATCHES.put(machine, golem);
    }

    /**
     * Removes {@code golem}'s ownership of a lone machine batch at {@code machine}, if it still holds it.
     */
    public static void unregisterOwnBatch(GlobalPos machine, UUID golem) {
        OWN_BATCHES.remove(machine, golem);
    }

    /**
     * @return true if another alive lone golem currently owns an active batch at {@code machine}
     */
    public static boolean ownBatchByOther(ServerLevel level, GlobalPos machine, UUID golem) {
        UUID holder = OWN_BATCHES.get(machine);
        if (holder == null || holder.equals(golem)) {
            return false;
        }
        Entity entity = level.getEntity(holder);
        if (entity instanceof GolemEntity other
                && other.isAlive()
                && other.getOwnBatch() != null
                && other.getOwnBatch().machine().equals(machine)) {
            return true;
        }
        OWN_BATCHES.remove(machine, holder);
        return false;
    }

    /**
     * @return true if {@code machine} is occupied by a workshop batch, another lone golem's batch, or another golem's reservation
     */
    public static boolean machineOccupied(ServerLevel level, GlobalPos machine, UUID golem) {
        return Workshops.of(level).batchAt(machine).isPresent()
                || ownBatchByOther(level, machine, golem)
                || reservedByOther(level, machine, golem);
    }

    /**
     * Forgets all reservations, waits and interruption backoffs, when the server stops.
     */
    public static void forgetAll() {
        RESERVED.clear();
        WAITING_SINCE.clear();
        OWN_BATCHES.clear();
        COOLDOWNS.clear();
    }

    /**
     * @return true if the same recipe may not use this machine yet after an interruption by its time limit; other machines are not affected
     */
    public static boolean coolingDown(ServerLevel level, BlockPos machine, MachineRecipe recipe) {
        return coolingDown(level, GlobalPos.of(level.dimension(), machine), recipe);
    }

    private static boolean coolingDown(ServerLevel level, GlobalPos machine, MachineRecipe recipe) {
        CooldownKey key = new CooldownKey(machine, recipe);
        Long until = COOLDOWNS.get(key);
        if (until == null) {
            return false;
        }
        if (until > level.getGameTime()) {
            return true;
        }
        COOLDOWNS.remove(key);
        return false;
    }

    private static void backOff(ServerLevel level, GlobalPos machine, MachineRecipe recipe) {
        COOLDOWNS.put(new CooldownKey(machine, recipe), level.getGameTime() + INTERRUPT_BACKOFF_TICKS);
    }

    /**
     * @return true if the batch's machine has gone without new output for {@link #PARTIAL_WAIT_TICKS} of its loaded time: results it holds now are
     * collected even if the batch still owes more
     */
    public static boolean partialWaitOver(MachineBatch batch) {
        return batch.loadedTicks() - batch.progressAt() >= PARTIAL_WAIT_TICKS;
    }

    /**
     * @return true if one of the machine's output slots holds a full stack of the recipe's result: the output has no room for another result of it
     */
    public static boolean outputFull(ServerLevel level, BlockPos machine, Machine data, ItemStack result) {
        for (ResourceHandler<ItemResource> output : MachineAccess.outputHandlers(level, machine, data, result)) {
            for (int slot = 0; slot < output.size(); slot++) {
                ItemResource resource = output.getResource(slot);
                if (ItemStack.isSameItemSameComponents(resource.toStack(), result) && MachineAccess.extractable(output, slot) >= resource.toStack().getMaxStackSize()) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * @return how many results of the kind the machine's output lets out, over the output handlers, see {@link MachineAccess#outputHandlers}
     */
    public static int outputOf(ServerLevel level, BlockPos machine, Machine data, ItemStack result) {
        int count = 0;
        for (ResourceHandler<ItemResource> output : MachineAccess.outputHandlers(level, machine, data, result)) {
            for (int slot = 0; slot < output.size(); slot++) {
                if (ItemStack.isSameItemSameComponents(output.getResource(slot).toStack(), result)) {
                    count += MachineAccess.extractable(output, slot);
                }
            }
        }
        return count;
    }

    /**
     * @return the items the golems of the workshop know as results of machine recipes for the block: the outputs of every machine recipe in the
     * workshop's pool for that block, and of the recipe about to be fed, if one is given. A machine recipe's outputs include its result and any
     * known byproducts and remainders it has.
     */
    public static List<ItemStack> knownResults(ServerLevel level, Workshop workshop, Identifier block, @Nullable MachineRecipe also) {
        return knownResults(WorkshopRecipes.pool(level, workshop), block, also);
    }

    /**
     * @return the items the golem knows as results of machine recipes for the block: for a golem on a board the workshop's pool, for a boardless
     * golem its own tablet, and the recipe about to be fed, if one is given.
     */
    public static List<ItemStack> knownResults(ServerLevel level, GolemEntity golem, Identifier block, @Nullable MachineRecipe also) {
        return knownResults(WorkshopRecipes.sourcesFor(level, golem), block, also);
    }

    private static List<ItemStack> knownResults(List<WorkshopRecipes.Source> sources, Identifier block, @Nullable MachineRecipe also) {
        List<ItemStack> results = new ArrayList<>();
        for (WorkshopRecipes.Source source : sources) {
            if (source.recipe() instanceof MachineRecipe recipe && recipe.block().equals(block)) {
                addOutputs(results, recipe);
            }
        }
        if (also != null && also.block().equals(block)) {
            addOutputs(results, also);
        }
        return results;
    }

    private static void addOutputs(List<ItemStack> results, MachineRecipe recipe) {
        for (ItemStack output : outputsOf(recipe)) {
            if (!output.isEmpty() && results.stream().noneMatch(found -> ItemStack.isSameItemSameComponents(found, output))) {
                results.add(output);
            }
        }
    }

    /**
     * @return every item one craft of the machine recipe gives out: its result, and any byproducts or remainders the recipe form carries with it
     */
    private static List<ItemStack> outputsOf(MachineRecipe recipe) {
        return recipe.result().isEmpty() ? List.of() : List.of(recipe.result());
    }

    /**
     * @return true if one of the machine's output faces offers an extractable item that is one of the known results, over every slot of the output
     * faces, see {@link MachineAccess#outputHandlers}
     */
    public static boolean outputHolds(ServerLevel level, BlockPos machine, Machine data, ItemStack result, List<ItemStack> knownResults) {
        if (knownResults.isEmpty()) {
            return false;
        }
        for (ResourceHandler<ItemResource> output : MachineAccess.outputHandlers(level, machine, data, result)) {
            for (int slot = 0; slot < output.size(); slot++) {
                ItemResource resource = output.getResource(slot);
                if (resource.isEmpty()) {
                    continue;
                }
                ItemStack stack = resource.toStack();
                if (knownResults.stream().anyMatch(known -> ItemStack.isSameItemSameComponents(stack, known))
                        && MachineAccess.extractable(output, slot) > 0) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * @return true if the machine's output faces offer no extractable item that is one of the known results: the machine is free for a new batch.
     * All slots of the output faces are looked at, so a machine whose result sits behind another slot, such as a drying slab or trough behind its
     * input slot, is seen. An item no recipe knows, such as a player's item or an empty bucket in a furnace's fuel slot, does not block the
     * machine: it may block the machine's own work until the player steps in, which is the accepted limit.
     */
    public static boolean outputFree(ServerLevel level, BlockPos machine, Machine data, MachineRecipe recipe, List<ItemStack> knownResults) {
        return !outputHolds(level, machine, data, recipe.result(), knownResults);
    }

    /**
     * @see #outputFree(ServerLevel, BlockPos, Machine, MachineRecipe, List)
     */
    public static boolean outputFree(ServerLevel level, BlockPos machine, Machine data, MachineRecipe recipe, GolemEntity golem) {
        return outputFree(level, machine, data, recipe, knownResults(level, golem, data.block(), recipe));
    }

    /**
     * @see #outputFree(ServerLevel, BlockPos, Machine, MachineRecipe, List)
     */
    public static boolean outputFree(ServerLevel level, BlockPos machine, Machine data, MachineRecipe recipe, Workshop workshop) {
        return outputFree(level, machine, data, recipe, knownResults(level, workshop, data.block(), recipe));
    }

    /**
     * @return true if one craft of the recipe goes into one of the machine's input sides now. Nothing is kept: the insert is rolled back.
     */
    public static boolean acceptsOneCraft(ServerLevel level, BlockPos machine, Machine data, MachineRecipe recipe) {
        return capacity(level, machine, data, recipe, 1) == 1;
    }

    /**
     * @return the most crafts of the recipe, up to {@code most}, that go into the machine's input then. Nothing is kept: the inserts are rolled back.
     */
    static int capacity(ServerLevel level, BlockPos machine, Machine data, MachineRecipe recipe, int most) {
        if (most <= 0) {
            return 0;
        }
        List<ResolvedHandlers> resolved = resolveInputHandlers(level, machine, data, recipe);
        for (int crafts = most; crafts >= 1; crafts--) {
            List<Need> needs = needsOf(recipe, crafts);
            try (Transaction transaction = Transaction.openRoot()) {
                if (insertNeeds(needs, resolved, transaction)) {
                    return crafts;
                }
            }
        }
        return 0;
    }

    /**
     * Feeds whole crafts of the recipe into the machine's input, from the pouch: as many crafts as the pouch holds ingredients for, up to the wanted
     * crafts, and only the largest number of crafts that all go in. Each ingredient kind goes in through its chosen input face, see
     * {@link MachineAccess#inputHandlers}: all marked input faces are tried, or without marks the one face chosen for that kind.
     *
     * @return the crafts that went into the machine, zero if none fits
     */
    public static int feed(ServerLevel level, BlockPos machine, Machine data, MachineRecipe recipe, CraftPouch pouch, int wanted) {
        if (wanted <= 0) {
            return 0;
        }
        List<ResolvedHandlers> resolved = resolveInputHandlers(level, machine, data, recipe);
        for (int crafts = wanted; crafts >= 1; crafts--) {
            List<Need> needs = needsOf(recipe, crafts);
            if (!pouchHolds(pouch, needs)) {
                continue;
            }

            if (insertAll(needs, resolved, pouch)) {
                return crafts;
            }
        }
        return 0;
    }

    /**
     * The input handlers chosen for each ingredient kind of the recipe, resolved once so a feed or capacity check of several crafts queries the
     * machine's capabilities once per kind, not once per craft.
     */
    private record ResolvedHandlers(ItemStack kind, List<ResourceHandler<ItemResource>> handlers) {
    }

    private static List<ResolvedHandlers> resolveInputHandlers(ServerLevel level, BlockPos machine, Machine data, MachineRecipe recipe) {
        List<ResolvedHandlers> resolved = new ArrayList<>();
        for (MachineRecipe.Input ingredient : recipe.inputs()) {
            if (resolved.stream().noneMatch(found -> ItemStack.isSameItemSameComponents(found.kind(), ingredient.item()))) {
                resolved.add(new ResolvedHandlers(ingredient.item(), MachineAccess.inputHandlers(level, machine, data, ingredient.item())));
            }
        }
        return resolved;
    }

    private static List<ResourceHandler<ItemResource>> handlersOf(List<ResolvedHandlers> resolved, ItemStack kind) {
        for (ResolvedHandlers found : resolved) {
            if (ItemStack.isSameItemSameComponents(found.kind(), kind)) {
                return found.handlers();
            }
        }
        return List.of();
    }

    /**
     * Puts every need into the machine's input through the faces chosen for its kind, in the given transaction.
     */
    private static boolean insertNeeds(List<Need> needs, List<ResolvedHandlers> resolved, TransactionContext transaction) {
        for (Need need : needs) {
            if (!insertNeed(need, resolved, transaction)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Inserts the amount of the kind through the handlers of the kind, one after the other for marked faces, and only the one chosen face without
     * marks. False if they do not take all of it; the caller's transaction rolls back what was taken.
     */
    private static boolean insertNeed(Need need, List<ResolvedHandlers> resolved, TransactionContext transaction) {
        int left = need.amount();
        ItemResource resource = ItemResource.of(need.kind());
        for (ResourceHandler<ItemResource> input : handlersOf(resolved, need.kind())) {
            left -= input.insert(resource, left, transaction);
            if (left <= 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * Inserts the amount of the kind through the handlers of the kind, for a single insert such as putting ingredients back.
     */
    private static boolean insertNeed(ServerLevel level, BlockPos machine, Machine data, ItemStack kind, int amount, TransactionContext transaction) {
        int left = amount;
        ItemResource resource = ItemResource.of(kind);
        for (ResourceHandler<ItemResource> input : MachineAccess.inputHandlers(level, machine, data, kind)) {
            left -= input.insert(resource, left, transaction);
            if (left <= 0) {
                return true;
            }
        }
        return false;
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
    private static boolean insertAll(List<Need> needs, List<ResolvedHandlers> resolved, CraftPouch pouch) {
        try (Transaction transaction = Transaction.openRoot()) {
            if (!insertNeeds(needs, resolved, transaction)) {
                return false;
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
     * What emptying a machine's output moved: the results of the batch, which count against its claim, and the surplus results of the same kind beyond
     * the claim, which go to storage and never count. Other items a face offers are left alone.
     *
     * @param results how many results of the batch went into the pouch
     * @param surplus how many results beyond the batch's claim went into the pouch
     */
    public record Emptied(int results, int surplus) {
    }

    /**
     * Takes the recipe's results out of the machine's output into the pouch, as far as the pouch has room: up to {@code resultLimit} count as the
     * batch's results, further results of the same kind are surplus. Nothing else is taken, so an empty bucket or a player's items stay where they
     * are. An item the pouch has no room for stays in the machine.
     *
     * @param result      the recipe's result
     * @param resultLimit how many results of the batch may be taken and counted, zero for an idle machine
     */
    public static Emptied empty(ServerLevel level, BlockPos machine, Machine data, ItemStack result, int resultLimit, CraftPouch pouch) {
        int resultsLeft = Math.max(0, resultLimit);
        int results = 0;
        int surplus = 0;
        for (ResourceHandler<ItemResource> output : MachineAccess.outputHandlers(level, machine, data, result)) {
            for (int slot = 0; slot < output.size(); slot++) {
                ItemResource resource = output.getResource(slot);
                if (resource.isEmpty()) {
                    continue;
                }

                ItemStack stack = resource.toStack();
                if (!ItemStack.isSameItemSameComponents(stack, result)) {
                    continue;
                }

                int take = Math.min(output.getAmountAsInt(slot), pouch.room(stack));
                if (take <= 0) {
                    continue;
                }

                try (Transaction transaction = Transaction.openRoot()) {
                    int extracted = output.extract(slot, resource, take, transaction);
                    int inserted = extracted > 0 ? pouch.insert(stack.copyWithCount(extracted)) : 0;
                    if (inserted == extracted && extracted > 0) {
                        transaction.commit();
                        int counted = Math.min(extracted, resultsLeft);
                        results += counted;
                        resultsLeft -= counted;
                        surplus += extracted - counted;
                    } else if (inserted > 0) {
                        pouch.removeKind(stack, inserted);
                    }
                }
            }
        }
        return new Emptied(results, surplus);
    }

    /**
     * The result of clearing a batch: how many of the batch's inputs were taken out and given to the player, how many results of the batch were taken
     * out, and how many results of the batch stay in the machine's output.
     *
     * @param inputsTaken   the inputs taken out of the machine
     * @param resultsTaken  the results of the batch taken out, up to what it owed
     * @param staysInside   the results of the batch the machine's output still holds
     */
    public record Cleared(int inputsTaken, int resultsTaken, int staysInside) {
    }

    /**
     * Clears the batch of the machine: it ends, its claim is freed at once. The inputs it put in, up to what the crafts need, and the results it still
     * owes are taken out and given to the player, the rest of the inventory's overflow is dropped at the player. Other items stay in the machine and
     * are not touched. The caller checks the player's rights, see {@code WorkshopBoardActions}.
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
        unreserve(key);
        // A production that ran the batch ends in this step: what the player takes is no longer its
        ProductionMachines.batchRemoved(level, batch.get());
        Optional<Machine> marked = data.get(batch.get().workshop()).flatMap(workshop -> workshop.partAt(machine)).flatMap(WorkshopPart::machine);
        if (marked.isEmpty()) {
            return Optional.of(new Cleared(0, 0, 0));
        }

        int inputs = 0;
        for (Need need : needsOf(batch.get().recipe(), batch.get().crafts())) {
            inputs += takeFrom(MachineAccess.inputHandlers(level, machine, marked.get(), need.kind()), need.kind(), need.amount(), player);
        }
        ItemStack result = batch.get().recipe().result();
        int results = takeFrom(MachineAccess.outputHandlers(level, machine, marked.get(), result), result, batch.get().claim(), player);
        return Optional.of(new Cleared(inputs, results, outputOf(level, machine, marked.get(), result)));
    }

    /**
     * Takes up to the amount of the kind out of the given handlers, and gives it to the player. Only items of the kind are taken.
     *
     * @return how many were taken
     */
    private static int takeFrom(List<ResourceHandler<ItemResource>> handlers, ItemStack kind, int amount, Player player) {
        int left = amount;
        for (ResourceHandler<ItemResource> handler : handlers) {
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
     * @return true if the batch's recipe has a time limit and the machine has gone without a new result for that many seconds of loaded time. Batches
     * of a production step are not limited here: productions keep their own loss rules.
     */
    public static boolean limitExceeded(MachineBatch batch) {
        if (batch.purpose() instanceof CraftPurpose.ProductionStep || batch.recipe().timeLimit().isEmpty()) {
            return false;
        }
        long limitTicks = batch.recipe().timeLimit().get() * 20L;
        return batch.loadedTicks() - batch.progressAt() >= limitTicks;
    }

    /**
     * Polls a lone golem's active batch: moves its loaded time on by one look while the machine is loaded, counts its output, and interrupts it if its
     * recipe's time limit is exceeded. The golem's tick calls this while its batch exists; an unloaded golem or machine does not count time.
     */
    public static void pollOwnBatch(ServerLevel level, GolemEntity golem) {
        MachineBatch batch = golem.getOwnBatch();
        if (batch == null || !batch.machine().dimension().equals(level.dimension()) || !level.isLoaded(batch.machine().pos())) {
            return;
        }
        Machine data = Machine.of(batch.recipe().block());
        int output = outputOf(level, batch.machine().pos(), data, batch.recipe().result());
        MachineBatch polled = batch.polled(batch.loadedTicks() + POLL_TICKS, output);
        if (limitExceeded(polled)) {
            interruptLone(level, golem, polled);
            return;
        }
        golem.setOwnBatch(polled);
    }

    /**
     * Interrupts a workshop batch: results already in the machine stay for the usual collection, the recipe's ingredients still in the input go back
     * to the storage through the machine's input handlers as far as the storage takes them, the batch ends and frees the machine, and a player's
     * order is cancelled with one notice. A stock batch backs off the same machine before trying again.
     */
    private static void interruptWorkshop(ServerLevel level, Workshops data, MachineBatch batch) {
        GlobalPos key = batch.machine();
        BlockPos pos = key.pos();
        Optional<Machine> marked = data.get(batch.workshop()).flatMap(workshop -> workshop.partAt(pos)).flatMap(WorkshopPart::machine);
        data.removeBatch(key);
        unreserve(key);
        if (marked.isPresent()) {
            List<CraftContainer> containers = data.get(batch.workshop()).isPresent()
                    ? Productions.linkedContainers(level, batch.workshop()) : List.of();
            returnIngredients(level, pos, marked.get(), batch, containers);
        }
        if (batch.purpose() instanceof CraftPurpose.Order owned) {
            Optional<Order> order = data.get(batch.workshop()).flatMap(workshop -> workshop.order(owned.order()));
            if (order.isPresent()) {
                int seconds = batch.recipe().timeLimit().orElse(0);
                OrderMessages.interrupted(level.getServer(), order.get(), blockItem(batch.recipe().block()), seconds);
                WorkshopOrders.cancel(level, batch.workshop(), order.get().id());
            }
        } else if (batch.purpose() instanceof CraftPurpose.Stock || batch.purpose() instanceof CraftPurpose.Self) {
            backOff(level, key, batch.recipe());
        }
    }

    /**
     * Interrupts a lone golem's batch: the batch is released, the ingredients go back to the golem's storage containers as far as they take them, and
     * the same recipe backs off the same machine before the standing instruction tries again. Results stay for the idle collection.
     */
    private static void interruptLone(ServerLevel level, GolemEntity golem, MachineBatch batch) {
        GlobalPos key = batch.machine();
        BlockPos pos = key.pos();
        Machine marked = Machine.of(batch.recipe().block());
        List<CraftContainer> containers = Productions.linkedContainers(level, golem);
        returnIngredients(level, pos, marked, batch, containers);
        golem.setOwnBatch(null);
        backOff(level, key, batch.recipe());
    }

    /**
     * Takes the ingredients of the batch still in the machine's input back out, only the recipe's ingredients and at most the batch's amounts, and
     * puts them back into the storage as far as it has room. What cannot be put back stays in the machine.
     */
    private static void returnIngredients(ServerLevel level, BlockPos machinePos, Machine data, MachineBatch batch, List<CraftContainer> containers) {
        for (Need need : needsOf(batch.recipe(), batch.crafts())) {
            int accepted = storageRoom(level, containers, need.kind(), need.amount());
            if (accepted <= 0) {
                continue;
            }
            int extracted = extractInput(level, machinePos, data, need.kind(), accepted);
            if (extracted <= 0) {
                continue;
            }
            int moved = CraftPlanning.returnToStorage(level, containers, need.kind().copyWithCount(extracted));
            int left = extracted - moved;
            if (left > 0 && !putBack(level, machinePos, data, need.kind(), left)) {
                Block.popResource(level, machinePos, need.kind().copyWithCount(left));
            }
        }
    }

    /**
     * @return how many of the kind the storage containers take right now, up to the amount, simulated without moving anything
     */
    private static int storageRoom(ServerLevel level, List<CraftContainer> containers, ItemStack kind, int amount) {
        int left = amount;
        ItemStack one = kind.copyWithCount(1);
        List<CraftContainer> ordered = new ArrayList<>(containers);
        ordered.sort((first, second) -> Integer.compare(CraftPlanning.returnTier(level, first, one), CraftPlanning.returnTier(level, second, one)));
        for (CraftContainer container : ordered) {
            if (left <= 0) {
                break;
            }
            if (CraftPlanning.returnTier(level, container, one) == CraftPlanning.NO_TIER) {
                continue;
            }
            left -= Math.min(left, StorageItems.simulateInsert(container.handler(), one, left));
        }
        return amount - left;
    }

    /**
     * @return how many of the kind were extracted from the machine's input handlers, up to the amount
     */
    private static int extractInput(ServerLevel level, BlockPos machinePos, Machine data, ItemStack kind, int amount) {
        int left = amount;
        for (ResourceHandler<ItemResource> handler : MachineAccess.inputHandlers(level, machinePos, data, kind)) {
            for (int slot = 0; slot < handler.size() && left > 0; slot++) {
                ItemResource resource = handler.getResource(slot);
                if (resource.isEmpty() || !ItemStack.isSameItemSameComponents(resource.toStack(), kind)) {
                    continue;
                }
                int take = Math.min(left, handler.getAmountAsInt(slot));
                try (Transaction transaction = Transaction.openRoot()) {
                    int extracted = handler.extract(slot, resource, take, transaction);
                    if (extracted > 0) {
                        transaction.commit();
                        left -= extracted;
                    }
                }
            }
        }
        return amount - left;
    }

    /**
     * @return true if all of the kind went back into the machine's input
     */
    private static boolean putBack(ServerLevel level, BlockPos machinePos, Machine data, ItemStack kind, int amount) {
        try (Transaction transaction = Transaction.openRoot()) {
            if (insertNeed(level, machinePos, data, kind, amount, transaction)) {
                transaction.commit();
                return true;
            }
        }
        return false;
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
     * @return whether a machine at the position is due for a look at the tick: only while the game elements tick, so a frozen game does not
     * advance a batch's loaded time, and at the machine's own phase once every {@link #POLL_TICKS} ticks. Stepping a frozen game counts as ticking.
     */
    public static boolean pollDue(TickRateManager tickRateManager, long now, BlockPos pos) {
        return tickRateManager.runsNormally()
                && Math.floorMod(now + Math.floorMod(pos.hashCode(), POLL_TICKS), POLL_TICKS) == 0;
    }

    /**
     * The server tick: every batch whose machine is due for a look is polled. A machine's look is due once every {@link #POLL_TICKS} ticks, at a
     * phase of its own, so the machines of the workshops do not all look on the same tick. Batches of machines that are gone are ended before
     * that, even while the game is frozen.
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
            if (!pollDue(server.tickRateManager(), now, batch.machine().pos())) {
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
            unreserve(batch.machine());
            ProductionMachines.batchRemoved(level, batch);
            return;
        }

        int output = outputOf(level, batch.machine().pos(), marked.get(), batch.recipe().result());
        if (batch.purpose() instanceof CraftPurpose.ProductionStep && !ProductionMachines.runs(level, batch) && output == 0) {
            // A production that ended without leaving a result in the machine: nothing more can be collected, so free the machine
            ProductionMachines.dropIfSpent(level, batch);
            if (data.batchAt(batch.machine()).isEmpty()) {
                return;
            }
        }
        MachineBatch polled = batch.polled(batch.loadedTicks() + POLL_TICKS, output);
        if (limitExceeded(polled)) {
            interruptWorkshop(level, data, polled);
            return;
        }
        data.putBatch(polled);
        if (output > batch.seen()) {
            data.wake(batch.workshop());
        }
    }
}
