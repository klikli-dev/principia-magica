// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.slab;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.chain.Offering;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.chain.Outcome.Reason;
import com.klikli_dev.principiamagica.content.chain.Settling;
import com.klikli_dev.principiamagica.content.chain.Technique;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.AmountSmoother;
import com.klikli_dev.principiamagica.content.libation.ExtractOnlyResourceHandler;
import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationDrain;
import com.klikli_dev.principiamagica.content.libation.LibationFlow;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.LibationTank;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.content.libation.ProgressTracker;
import com.klikli_dev.principiamagica.content.libation.SyncThrottle;
import com.klikli_dev.principiamagica.content.libation.item.ClayPhialItem;
import com.klikli_dev.principiamagica.content.libation.item.NatronSpongeItem;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.PlayerInventoryWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Holds water, a queue of offerings and an internal {@link LibationTank}.
 * <p>
 * The queue is ordered and holds up to {@link #QUEUE_SIZE} stacks. Insertion appends to the queue: a stack merges only into the
 * last stack, when it holds the same item and components. The front of the queue dissolves one item at a time: each item
 * dissolves into a {@link Libation} (its {@link Offering}) that is settled into the internal tank, which needs water for the
 * dissolved volume. The slab waits, with a reason, while the water or the tank cannot take the next item. The libation drains
 * through an open spout into the drain target below the spout.
 * <p>
 * Pipes and hoppers insert through the block capabilities and cannot extract. Players take the last stack of the queue back.
 */
public class LibationSlabBlockEntity extends LibationBlockEntity implements LibationContainer {
    public static final int WATER_CAPACITY = LibationFlow.CAPACITY;
    public static final int DISSOLVE_TIME = 40;
    public static final int QUEUE_SIZE = 8;
    public static final int NO_SLOT = -1;
    /**
     * The capacity of the Bitumen charge in mB.
     */
    public static final int BITUMEN_CAPACITY = 1000;

    /**
     * The techniques the slab cycles through, see {@link #cycleTechnique}.
     */
    private static final List<Technique> TECHNIQUES = List.of(Technique.STANDARD, Technique.SEALING);
    private static final Chain BITUMEN_CHAIN = Chain.of(new Link(PrincipleRegistry.BITUMEN, 1));
    private static final String BLOCKED_KEY = "blocked";
    private static final String TECHNIQUE_KEY = "technique";

    private final SyncThrottle sync = new SyncThrottle(this);
    private final QueueHandler queue = new QueueHandler();
    private final FluidStacksResourceHandler water = new WaterHandler();
    private final ResourceHandler<FluidResource> waterInput = new InsertOnlyResourceHandler<>(this.water);
    private final ResourceHandler<ItemResource> itemInput = new InsertOnlyResourceHandler<>(this.queue);
    private int dissolveSlot = NO_SLOT;
    private final ProgressTracker dissolve = new ProgressTracker(this.sync);
    private int dissolveColor = Libation.EMPTY.chain().color();
    private final LibationTank tank = new LibationTank(VesselLimits.T1, this.sync);
    /**
     * The Bitumen charge of the Sealing technique. Bitumen poured in while sealing goes here instead of into the tank.
     */
    private final LibationTank charge = new LibationTank(new VesselLimits(VesselLimits.T1.maxLinks(), VesselLimits.T1.maxMultiplicity(), BITUMEN_CAPACITY), this.sync);
    private final ResourceHandler<FluidResource> libationInput = new LibationInput();
    private final ResourceHandler<FluidResource> libationOutput = new ExtractOnlyResourceHandler<>(this.tank);
    private final ResourceHandler<FluidResource> fluidCapability = new CombinedResourceHandler<>(this.waterInput, this.libationInput, this.libationOutput);
    private final LibationDrain drain = new LibationDrain(this.tank, this.sync);
    /**
     * The technique of the slab, cycled with the copper stylus: normal dissolution, or sealing with Bitumen.
     */
    private Technique technique = Technique.STANDARD;
    private @Nullable Reason blocked;
    /**
     * Client-only: the water level shown, eased towards the synced water, see {@link #getDisplayedWater}.
     */
    private final AmountSmoother displayedWater = new AmountSmoother();

    public LibationSlabBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.LIBATION_SLAB.get(), pos, state);
    }

    /**
     * @return the queued stacks, front first. Each entry holds one item type.
     */
    public List<ItemStack> getQueue() {
        List<ItemStack> stacks = new ArrayList<>();
        for (int index = 0; index < this.queue.size(); index++) {
            ItemResource resource = this.queue.getResource(index);
            if (!resource.isEmpty()) {
                stacks.add(resource.toStack(this.queue.getAmountAsInt(index)));
            }
        }
        return stacks;
    }

    /**
     * @return the number of items in the queue, counting every item of every stack.
     */
    public int getQueuedItems() {
        int count = 0;
        for (int index = 0; index < this.queue.size(); index++) {
            count += this.queue.getAmountAsInt(index);
        }
        return count;
    }

    /**
     * @return the stored water in mB.
     */
    public int getWater() {
        return this.water.getAmountAsInt(0);
    }

    /**
     * @return the comparator signal of the stored water relative to its capacity.
     */
    @Override
    public int comparatorSignal() {
        return LibationUtils.comparatorSignal(this.getWater(), WATER_CAPACITY);
    }

    public int getDissolveSlot() {
        return this.dissolveSlot;
    }

    public boolean isDissolving() {
        return this.dissolveSlot != NO_SLOT;
    }

    /**
     * @return the reason the queue waits, or null if it runs or is empty.
     */
    public @Nullable Reason blockedReason() {
        return this.blocked;
    }

    /**
     * @return the progress of the dissolving item in ticks, interpolated from the synced progress so that it is smooth on the client.
     * @see ProgressTracker#display
     */
    public float getDissolveProgress(long gameTime, float partialTick) {
        return this.dissolve.display(gameTime, partialTick);
    }

    /**
     * Client-only. Eases the water level shown towards the synced water, so that throttled syncs look smooth.
     *
     * @return the water in mB to draw, see {@link AmountSmoother}.
     */
    public float getDisplayedWater(long gameTime, float partialTick) {
        return this.displayedWater.update(this.getWater(), gameTime, partialTick);
    }

    /**
     * @return the colour of the chain that dissolves, for the fizz visuals.
     */
    public int getDissolveColor() {
        return this.dissolveColor;
    }

    /**
     * @return the libation that dissolved and waits in the internal tank until an open spout drains it.
     */
    public Libation getStored() {
        return this.tank.libation();
    }

    /**
     * @return the colour of the chain drained last, for the drip visuals.
     */
    public int getDrainColor() {
        return this.drain.color();
    }

    /**
     * @return the technique of the slab: {@link Technique#STANDARD} or {@link Technique#SEALING}.
     */
    public Technique technique() {
        return this.technique;
    }

    /**
     * Sets the technique. A change keeps the queue and the tank; the dissolving item settles under the new technique.
     *
     * @return whether the technique changed.
     */
    public boolean setTechnique(Technique technique) {
        if (this.technique == technique || !TECHNIQUES.contains(technique)) {
            return false;
        }
        this.technique = technique;
        this.setBlocked(null);
        this.sync.syncNow();
        return true;
    }

    /**
     * Cycles the technique of the slab, see {@link Technique#next}.
     *
     * @return the technique after the change.
     */
    public Technique cycleTechnique() {
        this.setTechnique(this.technique.next(TECHNIQUES));
        return this.technique;
    }

    /**
     * @return the Bitumen charge of the Sealing technique, as a libation. {@link Libation#EMPTY} if there is none.
     */
    public Libation getBitumenCharge() {
        return this.charge.libation();
    }

    private boolean sealing() {
        return this.technique == Technique.SEALING;
    }

    /**
     * @return the Bitumen charge in Ka the settling may spend while sealing, empty when the slab annuls.
     */
    private Optional<Integer> sealingCharge() {
        return this.sealing() ? Optional.of(this.charge.libation().ka()) : Optional.empty();
    }

    @Override
    public Libation getLibation() {
        return this.tank.libation();
    }

    @Override
    public LibationTank libationTank() {
        return this.tank;
    }

    /**
     * While sealing, exact Bitumen flows into the Bitumen charge, everything else into the tank.
     */
    @Override
    public LibationTank intake(Chain chain) {
        return this.sealing() && BITUMEN_CHAIN.equals(chain) ? this.charge : this.tank;
    }

    /**
     * @return whether the resource is exactly Bitumen, the only libation that the Sealing charge takes.
     */
    private static boolean isBitumen(FluidResource resource) {
        return BITUMEN_CHAIN.equals(FluidRegistry.chainOf(resource));
    }

    public static void tick(Level level, BlockPos pos, BlockState state, LibationSlabBlockEntity blockEntity) {
        if (level.isClientSide()) {
            return;
        }
        blockEntity.drain.tick(blockEntity);
        blockEntity.tickDissolve();
        blockEntity.sync.tick();
    }

    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, BlockEntityTypeRegistry.LIBATION_SLAB.get(), (slab, side) -> slab.fluidCapability);
        event.registerBlockEntity(Capabilities.Item.BLOCK, BlockEntityTypeRegistry.LIBATION_SLAB.get(), (slab, side) -> slab.itemInput);
    }

    @Override
    public InteractionResult useItemOn(ItemStack held, Player player, InteractionHand hand) {
        if (held.isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        // The copper stylus cycles the technique of the slab, see StylusItem
        if (held.getItem() instanceof StylusItem) {
            return InteractionResult.PASS;
        }
        if (this.level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        int waterBefore = this.getWater();
        if (FluidUtil.interactWithFluidHandler(player, hand, this.worldPosition, this.waterInput, null)) {
            if (this.getWater() > waterBefore) {
                this.level.playSound(null, this.worldPosition, SoundRegistry.LIBATION_SLAB_POUR.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            this.sync.syncNow();
            return InteractionResult.SUCCESS;
        }
        // Phials and sponges act on the stored libation. They are left to their own use, which runs after this block.
        if (held.getItem() instanceof ClayPhialItem || held.getItem() instanceof NatronSpongeItem) {
            return InteractionResult.PASS;
        }
        if (!FluidUtil.getFirstStackContained(held).isEmpty()) {
            LibationUtils.message(player, this.getWater() >= WATER_CAPACITY
                    ? "message.principiamagica.libation_slab.water_full"
                    : "message.principiamagica.libation_slab.water_only");
            return InteractionResult.SUCCESS;
        }

        // The same handler that pipes and hoppers insert into decides whether the item is accepted.
        int moved;
        try (Transaction transaction = Transaction.open(null)) {
            ResourceHandler<ItemResource> handHandler = PlayerInventoryWrapper.of(player).getHandSlot(hand);
            moved = ResourceHandlerUtil.move(handHandler, this.itemInput, resource -> true, held.getCount(), transaction);
            transaction.commit();
        }
        if (moved > 0) {
            this.level.playSound(null, this.worldPosition, SoundRegistry.LIBATION_SLAB_PLACE_ITEM.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            return InteractionResult.SUCCESS;
        }

        // The handler refused the item, explain why. The rules themselves live in the queue handler.
        if (Offerings.get(held).isEmpty()) {
            LibationUtils.message(player, "message.principiamagica.libation_slab.not_washable");
            return InteractionResult.SUCCESS;
        }
        LibationUtils.message(player, "message.principiamagica.libation_slab.full");
        return InteractionResult.SUCCESS;
    }

    /**
     * Players take the last stack of the queue back. The stack that dissolves at the front cannot be taken while it dissolves.
     */
    @Override
    public InteractionResult useWithoutItem(Player player) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (this.level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        int last = this.queue.lastIndex();
        if (last < 0) {
            return InteractionResult.PASS;
        }
        if (this.isDissolving() && last == 0) {
            return InteractionResult.SUCCESS;
        }

        try (Transaction transaction = Transaction.open(null)) {
            ItemResource resource = this.queue.getResource(last);
            int taken = this.queue.extract(last, resource, this.queue.getAmountAsInt(last), transaction);
            if (taken <= 0) {
                return InteractionResult.PASS;
            }
            PlayerInventoryWrapper.of(player).placeItemBackInInventory(resource, taken, transaction);
            transaction.commit();
        }
        this.level.playSound(null, this.worldPosition, SoundRegistry.LIBATION_SLAB_TAKE_ITEM.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        return InteractionResult.SUCCESS;
    }

    /**
     * Advances the dissolving item, or starts dissolving the front item if the water and the tank can take its libation.
     */
    private void tickDissolve() {
        if (!this.isDissolving()) {
            this.tryStartDissolve();
            return;
        }

        this.dissolve.advance(1.0F, DISSOLVE_TIME, this::finishDissolve);
    }

    private void tryStartDissolve() {
        Libation dissolved = this.dissolving();
        if (dissolved == null) {
            this.setBlocked(null);
            return;
        }
        if (waterCost(dissolved) > this.getWater()) {
            this.setBlocked(Outcome.Reason.NOT_ENOUGH_WATER);
            return;
        }
        Outcome<Settling.Settled> settled = Settling.offer(this.tank.libation(), dissolved, VesselLimits.T1, this.sealingCharge());
        if (settled instanceof Outcome.Blocked<Settling.Settled> blockedOutcome) {
            this.setBlocked(blockedOutcome.reason());
            return;
        }

        this.setBlocked(null);
        this.dissolveSlot = 0;
        this.dissolve.restart();
        this.dissolveColor = dissolved.chain().color();
        this.sync.syncNow();
    }

    /**
     * Completes the dissolving item: it is settled into the internal tank, from where the libation drains through a spout.
     * Runs as the completion of the dissolve progress.
     */
    private void finishDissolve() {
        Libation dissolved = this.dissolving();
        if (this.queue.getResource(0).isEmpty() || dissolved == null) {
            this.dissolveSlot = NO_SLOT;
            return;
        }
        Outcome<Settling.Settled> settled = Settling.offer(this.tank.libation(), dissolved, VesselLimits.T1, this.sealingCharge());
        if (!(settled instanceof Outcome.Ok<Settling.Settled> ok) || this.getWater() < waterCost(dissolved)) {
            this.dissolveSlot = NO_SLOT;
            return;
        }

        try (Transaction transaction = Transaction.open(null)) {
            this.queue.extract(0, this.queue.getResource(0), 1, transaction);
            this.water.extract(0, FluidResource.of(Fluids.WATER), waterCost(dissolved), transaction);
            transaction.commit();
        }
        if (this.queue.getAmountAsInt(0) == 0) {
            this.queue.shiftForward();
        }
        if (ok.value().bitumenKa() > 0) {
            this.charge.set(this.charge.libation().consumeKa(ok.value().bitumenKa()));
        }
        this.tank.set(ok.value().libation());
        this.dissolveColor = dissolved.chain().color();
        this.dissolveSlot = NO_SLOT;
        this.sync.syncNow();

        this.level.playSound(null, this.worldPosition, SoundRegistry.LIBATION_SLAB_DISSOLVE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    /**
     * @return the libation the front item dissolves into, or null if the queue is empty or the item is profane.
     */
    private @Nullable Libation dissolving() {
        ItemResource front = this.queue.getResource(0);
        if (front.isEmpty()) {
            return null;
        }
        return Offerings.get(front.getItem()).map(Offering::dissolve).orElse(null);
    }

    private void setBlocked(@Nullable Reason reason) {
        if (this.blocked != reason) {
            this.blocked = reason;
            this.sync.syncNow();
        }
    }

    /**
     * @return the water in mB that dissolving costs: the dissolved volume, at least 1 mB.
     */
    public static int waterCost(Libation dissolved) {
        return Math.max(1, dissolved.volume());
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        this.dropItems(this.getQueue().toArray(new ItemStack[0]));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.queue.deserialize(input.childOrEmpty("items"));
        this.water.deserialize(input.childOrEmpty("water"));
        this.dissolveSlot = input.getIntOr("dissolve_slot", NO_SLOT);
        this.dissolve.load(input);
        this.dissolveColor = input.getIntOr("dissolve_color", Libation.EMPTY.chain().color());
        this.tank.deserialize(input.childOrEmpty("libation"));
        this.charge.deserialize(input.childOrEmpty("charge"));
        this.drain.load(input);
        this.technique = input.getStringOr(TECHNIQUE_KEY, "").equals(Technique.SEALING.name()) ? Technique.SEALING : Technique.STANDARD;
        this.blocked = reasonOf(input.getStringOr(BLOCKED_KEY, ""));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.queue.serialize(output.child("items"));
        this.water.serialize(output.child("water"));
        output.putInt("dissolve_slot", this.dissolveSlot);
        this.dissolve.save(output, this.level != null ? this.level.getGameTime() : 0L);
        output.putInt("dissolve_color", this.dissolveColor);
        this.tank.serialize(output.child("libation"));
        this.charge.serialize(output.child("charge"));
        this.drain.save(output);
        output.putString(TECHNIQUE_KEY, this.technique.name());
        if (this.blocked != null) {
            output.putString(BLOCKED_KEY, this.blocked.name());
        }
    }

    private static @Nullable Reason reasonOf(String name) {
        for (Outcome.Reason reason : Outcome.Reason.values()) {
            if (reason.name().equals(name)) {
                return reason;
            }
        }
        return null;
    }

    /**
     * Fits saved stacks to a handler of the given size. The handler takes its size from the saved list, so saves that held a different
     * number of slots (older saves held one) would otherwise change it. The non-empty stacks keep their order and move to the front,
     * the remaining slots are empty, and stacks beyond the size are dropped.
     */
    private static <S> NonNullList<S> fitToSize(List<S> saved, int size, S empty, Predicate<S> isEmpty) {
        NonNullList<S> fitted = NonNullList.withSize(size, empty);
        int next = 0;
        for (S stack : saved) {
            if (!isEmpty.test(stack) && next < size) {
                fitted.set(next++, stack);
            }
        }
        return fitted;
    }

    /**
     * Libation poured or inserted into the slab, e.g. from a phial, a spout or a tap above it. It goes into the tank, under the same rules as
     * any vessel: an empty tank or the identical chain. While sealing, exact Bitumen goes into the Bitumen charge instead.
     */
    private final class LibationInput extends InsertOnlyResourceHandler<FluidResource> {

        private LibationInput() {
            super(LibationSlabBlockEntity.this.tank);
        }

        private LibationTank target(FluidResource resource) {
            return LibationSlabBlockEntity.this.sealing() && isBitumen(resource)
                    ? LibationSlabBlockEntity.this.charge
                    : LibationSlabBlockEntity.this.tank;
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            return this.target(resource).isValid(0, resource);
        }

        @Override
        public int insert(FluidResource resource, int amount, TransactionContext transaction) {
            return this.target(resource).insert(resource, amount, transaction);
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return this.target(resource).insert(resource, amount, transaction);
        }
    }

    /**
     * The queue of offerings. Slot 0 is the front, the queue never has gaps. Only offerings are accepted, and a stack merges only
     * into the last stack of the queue.
     */
    private final class QueueHandler extends ItemStacksResourceHandler {
        private QueueHandler() {
            super(QUEUE_SIZE);
        }

        /**
         * Loads the saved stacks, then fits them to {@link #QUEUE_SIZE}, see {@link #fitToSize}.
         */
        @Override
        public void deserialize(ValueInput input) {
            super.deserialize(input);
            this.setStacks(fitToSize(this.copyToList(), QUEUE_SIZE, ItemStack.EMPTY, ItemStack::isEmpty));
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            return Offerings.get(resource.getItem()).isPresent();
        }

        @Override
        public int insert(ItemResource resource, int amount, TransactionContext transaction) {
            return this.append(resource, amount, transaction);
        }

        /**
         * Only the append positions accept an indexed insert: the last stack if the item merges into it, otherwise the next empty
         * slot. Any other index would leave a gap or reorder the queue, so it takes nothing. The insert writes only the requested
         * slot, it never spills into the next one: that is left to the unindexed overload.
         */
        @Override
        public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
            int last = this.lastIndex();
            boolean merges = last >= 0 && this.getResource(last).equals(resource);
            int appendIndex = merges ? last : last + 1;
            return index == appendIndex && index < QUEUE_SIZE ? super.insert(index, resource, amount, transaction) : 0;
        }

        /**
         * Appends to the queue: the last stack takes the item if it holds the same item, otherwise the next empty slot does.
         * Calls the superclass insert, so that it never routes back through the overrides.
         */
        private int append(ItemResource resource, int amount, TransactionContext transaction) {
            int last = this.lastIndex();
            int moved = 0;
            if (last >= 0 && this.getResource(last).equals(resource)) {
                moved = super.insert(last, resource, amount, transaction);
            }
            if (moved == 0 && last + 1 < QUEUE_SIZE) {
                moved = super.insert(last + 1, resource, amount, transaction);
            }
            return moved;
        }

        /**
         * @return the index of the last non-empty stack, or -1 if the queue is empty.
         */
        private int lastIndex() {
            for (int index = QUEUE_SIZE - 1; index >= 0; index--) {
                if (!this.getResource(index).isEmpty()) {
                    return index;
                }
            }
            return -1;
        }

        /**
         * Moves every stack behind the front one slot forward, once the front stack is used up.
         */
        private void shiftForward() {
            for (int index = 0; index + 1 < QUEUE_SIZE; index++) {
                this.set(index, this.getResource(index + 1), this.getAmountAsInt(index + 1));
            }
            this.set(QUEUE_SIZE - 1, ItemResource.EMPTY, 0);
        }

        @Override
        protected void onContentsChanged(int index, ItemStack previousContents) {
            LibationSlabBlockEntity.this.sync.syncNow();
        }
    }

    /**
     * Holds water in mB. Only water is accepted. Water that appears or runs out syncs at once, the level changes are requested.
     */
    private final class WaterHandler extends FluidStacksResourceHandler {
        private WaterHandler() {
            super(1, WATER_CAPACITY);
        }

        /**
         * Loads the saved stacks, then fits them to the single slot, see {@link #fitToSize}.
         */
        @Override
        public void deserialize(ValueInput input) {
            super.deserialize(input);
            this.setStacks(fitToSize(this.copyToList(), 1, FluidStack.EMPTY, FluidStack::isEmpty));
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            return resource.getFluid() == Fluids.WATER;
        }

        @Override
        protected void onContentsChanged(int index, FluidStack previousContents) {
            boolean emptinessChanged = previousContents.isEmpty() != (LibationSlabBlockEntity.this.getWater() == 0);
            if (emptinessChanged) {
                LibationSlabBlockEntity.this.sync.syncNow();
            } else {
                LibationSlabBlockEntity.this.sync.requestSync();
            }
        }
    }
}
