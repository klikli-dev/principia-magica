// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.slab;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Offering;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.chain.Outcome.Reason;
import com.klikli_dev.principiamagica.content.chain.Settling;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.AmountSmoother;
import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationDrain;
import com.klikli_dev.principiamagica.content.libation.LibationFlow;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.LibationTank;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.content.libation.ProgressTracker;
import com.klikli_dev.principiamagica.content.libation.SyncThrottle;
import com.klikli_dev.principiamagica.content.libation.spout.LibationSpoutHost;
import com.klikli_dev.principiamagica.content.libation.item.ClayPhialItem;
import com.klikli_dev.principiamagica.content.libation.item.NatronSpongeItem;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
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
import java.util.function.Predicate;

/**
 * Holds water, a queue of offerings and an internal {@link LibationTank}.
 * <p>
 * The queue is ordered and holds up to {@link #QUEUE_SIZE} stacks. Insertion appends to the queue: a stack merges only into the
 * last stack, when it holds the same item and components. The front of the queue dissolves one item at a time: each item
 * dissolves into a {@link Libation} (its {@link Offering}) that joins the internal tank, which needs water for the dissolved volume.
 * The tank takes the libation only when it is empty or holds the identical chain, then the Ka adds up. Only the volume is limited. The
 * slab waits, with a reason, while the water or the tank cannot take the next item. Chains are built in the Nemset Jar, not here.
 * The libation drains through an open spout into the drain target below the spout.
 * <p>
 * Pipes and hoppers insert through the block capabilities. Only libation can be extracted by them, from the tank through the fluid
 * capability: the water and the queued items are insert-only. Players take the last stack of the queue back.
 */
public class LibationSlabBlockEntity extends LibationBlockEntity implements LibationContainer, LibationSpoutHost {
    public static final int WATER_CAPACITY = LibationFlow.CAPACITY;
    public static final int DISSOLVE_TIME = 40;
    public static final int QUEUE_SIZE = 8;
    public static final int NO_SLOT = -1;

    private static final String BLOCKED_KEY = "blocked";

    private final SyncThrottle sync = new SyncThrottle(this);
    private final QueueHandler queue = new QueueHandler();
    private final FluidStacksResourceHandler water = new WaterHandler();
    private final ResourceHandler<FluidResource> waterInput = new InsertOnlyResourceHandler<>(this.water);
    /**
     * The hand's top-off: fills the slab and voids the rest of the container, see {@link #topOffFromHand}.
     */
    private final ResourceHandler<FluidResource> waterTopOff = new TopOffResourceHandler<>(this.water);
    private final ResourceHandler<ItemResource> itemInput = new InsertOnlyResourceHandler<>(this.queue);
    private int dissolveSlot = NO_SLOT;
    private final ProgressTracker dissolve = new ProgressTracker(this.sync);
    private int dissolveColor = Libation.EMPTY.chain().representativeColor();
    private final LibationTank tank = new LibationTank(VesselLimits.T1, this.sync);
    private final ResourceHandler<FluidResource> fluidCapability = new CombinedResourceHandler<>(this.waterInput, this.tank);
    private final LibationDrain drain = new LibationDrain(this.tank, this.sync);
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
    @Override
    public Chain getDrainChain() {
        return this.drain.chain();
    }

    /**
     * The slab drains freely through its open spout, whatever the spout is.
     */
    @Override
    public void tickDrain() {
        this.drain.tick(this, this::mayDrain);
    }

    /**
     * The slab holds no libation back: its whole tank drains through an open spout.
     */
    @Override
    public boolean mayDrain(BlockState spout) {
        return true;
    }

    @Override
    public Libation getLibation() {
        return this.tank.libation();
    }

    @Override
    public LibationTank libationTank() {
        return this.tank;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, LibationSlabBlockEntity blockEntity) {
        if (level.isClientSide()) {
            return;
        }
        blockEntity.tickDrain();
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
        // The copper stylus is used on the slab by StylusItem, e.g. to select or link
        if (held.getItem() instanceof StylusItem) {
            return InteractionResult.PASS;
        }
        if (this.level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        if (held.is(Items.BUCKET)) {
            return this.useEmptyBucket(player, hand);
        }
        if (this.topOffFromHand(player, hand)) {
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
     * A container of water in hand tops the slab off: the slab fills up to its capacity and the rest of the water is voided, so the
     * container empties the way a bucket does. A full slab takes nothing. Survival gets the empty container back, a creative player keeps
     * the container as it was, like vanilla buckets. Pipes and hoppers insert exactly, through {@link #waterInput}, and never void fluid.
     *
     * @return true if the container was used.
     */
    private boolean topOffFromHand(Player player, InteractionHand hand) {
        if (this.getWater() >= WATER_CAPACITY) {
            return false;
        }
        int waterBefore = this.getWater();
        ItemStack before = player.getItemInHand(hand).copy();
        if (!FluidUtil.interactWithFluidHandler(player, hand, this.worldPosition, this.waterTopOff, null)) {
            return false;
        }
        if (player.hasInfiniteMaterials()) {
            player.setItemInHand(hand, before);
        }
        if (this.getWater() > waterBefore) {
            this.level.playSound(null, this.worldPosition, SoundRegistry.LIBATION_SLAB_POUR.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        this.sync.syncNow();
        return true;
    }

    /**
     * An empty bucket takes the water of a full slab as a water bucket. A partly filled slab has its water poured out instead, and the
     * bucket stays empty, so no full bucket is made from a partial amount. Survival swaps the empty bucket for the water bucket, creative
     * keeps the empty one and gets the water bucket in its inventory.
     * <p>
     * Only the water changes here: the libation and the queue stay. Water poured out during a dissolution stops it while the water is
     * short, the item stays at the front of the queue and dissolves once water is back.
     */
    private InteractionResult useEmptyBucket(Player player, InteractionHand hand) {
        int water = this.getWater();
        if (water <= 0) {
            LibationUtils.message(player, "message.principiamagica.libation_slab.no_water");
            return InteractionResult.SUCCESS;
        }
        if (water < WATER_CAPACITY) {
            try (Transaction transaction = Transaction.open(null)) {
                this.water.extract(0, FluidResource.of(Fluids.WATER), water, transaction);
                transaction.commit();
            }
            this.level.playSound(null, this.worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
            this.sync.syncNow();
            return InteractionResult.SUCCESS;
        }

        try (Transaction transaction = Transaction.open(null)) {
            int taken = this.water.extract(0, FluidResource.of(Fluids.WATER), WATER_CAPACITY, transaction);
            if (taken != WATER_CAPACITY) {
                return InteractionResult.SUCCESS;
            }
            if (!player.hasInfiniteMaterials()) {
                player.getItemInHand(hand).shrink(1);
            }
            PlayerInventoryWrapper.of(player).placeItemBackInInventory(ItemResource.of(new ItemStack(Items.WATER_BUCKET)), 1, transaction);
            transaction.commit();
        }
        this.level.playSound(null, this.worldPosition, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
        this.sync.syncNow();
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
        Outcome<Libation> joined = this.joinDissolved(dissolved);
        if (joined instanceof Outcome.Blocked<Libation> blockedOutcome) {
            this.setBlocked(blockedOutcome.reason());
            return;
        }

        this.setBlocked(null);
        this.dissolveSlot = 0;
        this.dissolve.restart();
        this.dissolveColor = dissolved.chain().representativeColor();
        this.sync.syncNow();
    }

    /**
     * Joins a dissolved libation into the internal tank. The slab does no settling between libations: the offering may only dissolve into
     * an empty tank or one that holds the identical chain, and then its Ka adds up. Only the volume is limited. The offering's own unsettled
     * parts (e.g. rotten flesh) are settled on their own first, and what they annul is lost.
     *
     * @return the libation the tank holds after the join, or the reason the join is refused.
     */
    private Outcome<Libation> joinDissolved(Libation dissolved) {
        Libation held = this.tank.libation();
        Libation offering = Settling.selfSettle(dissolved).libation();
        if (offering.isEmpty()) {
            return new Outcome.Ok<>(held);
        }
        if (!held.isEmpty() && !held.chain().equals(offering.chain())) {
            return new Outcome.Blocked<>(Reason.DIFFERENT_LIBATION);
        }
        Libation joined = Libation.fromKa(offering.chain(), held.ka() + offering.ka());
        if (joined.volume() > VesselLimits.T1.maxVolume()) {
            return new Outcome.Blocked<>(Reason.TOO_MUCH_VOLUME);
        }
        return new Outcome.Ok<>(joined);
    }

    /**
     * Completes the dissolving item: it is joined into the internal tank, from where the libation drains through a spout.
     * Runs as the completion of the dissolve progress.
     */
    private void finishDissolve() {
        Libation dissolved = this.dissolving();
        if (this.queue.getResource(0).isEmpty() || dissolved == null) {
            this.dissolveSlot = NO_SLOT;
            return;
        }
        Outcome<Libation> joined = this.joinDissolved(dissolved);
        if (!(joined instanceof Outcome.Ok<Libation> ok) || this.getWater() < waterCost(dissolved)) {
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
        this.tank.set(ok.value());
        this.dissolveColor = dissolved.chain().representativeColor();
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

    /**
     * Restores the water, the libation and the queue that a broken slab kept in its item.
     */
    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        this.tank.set(components.getOrDefault(DataComponentRegistry.STORED_LIBATION.get(), Libation.EMPTY));
        int water = components.getOrDefault(DataComponentRegistry.STORED_WATER.get(), 0);
        if (water > 0) {
            try (Transaction transaction = Transaction.open(null)) {
                this.water.insert(0, FluidResource.of(Fluids.WATER), water, transaction);
                transaction.commit();
            }
        }
        List<ItemStack> queued = components.getOrDefault(DataComponentRegistry.STORED_QUEUE.get(), List.of());
        for (int index = 0; index < Math.min(queued.size(), QUEUE_SIZE); index++) {
            ItemStack stack = queued.get(index);
            this.queue.set(index, ItemResource.of(stack), stack.getCount());
        }
    }

    /**
     * Keeps the water, the libation and the queue, so a broken slab does not lose them. Empty parts are left out of the item.
     */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        if (!this.tank.isEmpty()) {
            components.set(DataComponentRegistry.STORED_LIBATION.get(), this.tank.libation());
        }
        if (this.getWater() > 0) {
            components.set(DataComponentRegistry.STORED_WATER.get(), this.getWater());
        }
        List<ItemStack> queued = this.getQueue();
        if (!queued.isEmpty()) {
            components.set(DataComponentRegistry.STORED_QUEUE.get(), queued);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.queue.deserialize(input.childOrEmpty("items"));
        this.water.deserialize(input.childOrEmpty("water"));
        this.dissolveSlot = input.getIntOr("dissolve_slot", NO_SLOT);
        this.dissolve.load(input);
        this.dissolveColor = input.getIntOr("dissolve_color", Libation.EMPTY.chain().representativeColor());
        this.tank.deserialize(input.childOrEmpty("libation"));
        this.drain.load(input);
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
        this.drain.save(output);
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
