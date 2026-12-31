// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.trough;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.chain.Outcome.Reason;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.AmountSmoother;
import com.klikli_dev.principiamagica.content.libation.FixedSizeItemStacksResourceHandler;
import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.LibationDrain;
import com.klikli_dev.principiamagica.content.kernel.OreKernels;
import com.klikli_dev.principiamagica.content.libation.spout.LibationSpoutHost;
import com.klikli_dev.principiamagica.content.libation.LibationTank;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.libation.LibationFlow;
import com.klikli_dev.principiamagica.content.libation.ProgressTracker;
import com.klikli_dev.principiamagica.content.libation.RecipeCache;
import com.klikli_dev.principiamagica.content.principle.recipe.CrystallisationInput;
import com.klikli_dev.principiamagica.content.principle.recipe.CrystallisationRecipe;
import com.klikli_dev.principiamagica.content.libation.SyncThrottle;
import com.klikli_dev.principiamagica.content.libation.lamp.KilnBoost;
import com.klikli_dev.principiamagica.content.principle.recipe.ImbuingInput;
import com.klikli_dev.principiamagica.content.principle.recipe.ImbuingRecipe;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.PlayerInventoryWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

import static com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughItemHandler.BYPRODUCT;
import static com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughItemHandler.INPUT;
import static com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughItemHandler.OUTPUT;

/**
 * The Imbuing Trough holds a single libation in a {@link LibationTank}, and one item in its input slot, which it imbues into its output
 * slot. Only one item is imbued at a time. The imbuing takes its Ka from the libation, see {@link ImbuingRecipe}.
 * <p>
 * An input without a matching recipe, or a libation that is not the exact chain of the recipe, waits with a reason, which the
 * HUD shows. The status is synced to the clients.
 */
public class ImbuingTroughBlockEntity extends LibationBlockEntity implements LibationContainer, LibationSpoutHost {

    private static final String BLOCKED_KEY = "blocked";

    private final SyncThrottle sync = new SyncThrottle(this);
    private final LibationTank tank = new LibationTank(VesselLimits.T1, this.sync, this::onTankChanged);
    private final LibationDrain drain = new LibationDrain(this.tank, this.sync);
    private final FixedSizeItemStacksResourceHandler items = new ItemHandler();
    private final ResourceHandler<ItemResource> itemCapability = new ImbuingTroughItemHandler(this.items);
    /**
     * The imbuing of the input item. Its rate is one per tick, it is not driven by the light.
     */
    private final ProgressTracker process = new ProgressTracker(this.sync);
    /**
     * The kiln boost of the nearby Ash lamps, applied to the rate of both the imbuing and the crystallisation, see {@link KilnBoost}.
     */
    private final KilnBoost kiln = new KilnBoost();
    /**
     * The imbuing recipe of the input item in the libation, see {@link LibationUtils#imbuing}.
     */
    private final RecipeCache<ImbuingRecipe> imbuingRecipe = new RecipeCache<>();
    /**
     * The crystallisation recipe of the seed and the libation, for the seeds that the imbuing does not take.
     */
    private final RecipeCache<CrystallisationRecipe> crystallisationRecipe = new RecipeCache<>();
    /**
     * Client-only: the volume shown, eased towards the synced volume, see {@link #getDisplayedVolume}.
     */
    private final AmountSmoother displayedVolume = new AmountSmoother();
    /**
     * Why the imbuing waits, or null if it runs or there is nothing to imbue.
     */
    private @Nullable Reason blocked;

    public ImbuingTroughBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.IMBUING_TROUGH.get(), pos, state);
    }

    /**
     * @return the item in the input slot, may be empty.
     */
    public ItemStack getInput() {
        return this.stackOf(INPUT);
    }

    /**
     * @return the imbued item in the output slot, may be empty.
     */
    public ItemStack getOutput() {
        return this.stackOf(OUTPUT);
    }

    /**
     * @return the byproduct of a crystallisation in the byproduct slot, may be empty.
     */
    public ItemStack getByproduct() {
        return this.stackOf(BYPRODUCT);
    }

    /**
     * @return the item to show: the input while there is one, otherwise the output.
     */
    public ItemStack getItem() {
        return this.getInput().isEmpty() ? this.getOutput() : this.getInput();
    }

    private ItemStack stackOf(int slot) {
        ItemResource resource = this.items.getResource(slot);
        return resource.isEmpty() ? ItemStack.EMPTY : resource.toStack(this.items.getAmountAsInt(slot));
    }

    /**
     * @return the reason the imbuing waits, or null.
     */
    public @Nullable Reason blockedReason() {
        return this.blocked;
    }

    /**
     * @return true if the trough holds an item and libation, and nothing blocks the process, so the process runs or is about to run. The
     * clients show the motes of the libation while this holds.
     */
    public boolean isProcessing() {
        return this.blocked == null && !this.getInput().isEmpty() && !this.tank.isEmpty();
    }

    /**
     * The leftover libation of the trough: its tank holds a libation that the item in the input cannot use, because the item's recipe needs
     * another chain. The trough holds no other libation, and its spout drains only this leftover, see the spout of the trough.
     *
     * @return true if the input waits on a libation that does not match its recipe.
     */
    public boolean holdsOtherLibation() {
        return this.blocked == Reason.WRONG_CHAIN && !this.tank.isEmpty() && !this.getInput().isEmpty();
    }

    /**
     * @return the progress of the imbuing in ticks, interpolated for the clients, see {@link ProgressTracker#display}.
     */
    public float getDisplayProgress(long gameTime, float partialTick) {
        return this.process.display(gameTime, partialTick);
    }

    /**
     * Client-only. Eases the volume shown towards the synced volume, so that throttled syncs look smooth.
     *
     * @return the volume in mB to draw, see {@link AmountSmoother}.
     */
    public float getDisplayedVolume(long gameTime, float partialTick) {
        return this.displayedVolume.update(this.tank.libation().volume(), gameTime, partialTick);
    }

    @Override
    public Libation getLibation() {
        return this.tank.libation();
    }

    @Override
    public LibationTank libationTank() {
        return this.tank;
    }

    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.Fluid.BLOCK, (level, pos, state, blockEntity, side) -> {
            BlockPos lower = ImbuingTroughBlock.lowerOf(state, pos);
            return level.getBlockEntity(lower) instanceof ImbuingTroughBlockEntity trough ? trough.tank : null;
        }, BlockRegistry.IMBUING_TROUGH.get());
        event.registerBlock(Capabilities.Item.BLOCK, (level, pos, state, blockEntity, side) -> {
            BlockPos lower = ImbuingTroughBlock.lowerOf(state, pos);
            return level.getBlockEntity(lower) instanceof ImbuingTroughBlockEntity trough ? trough.itemCapability : null;
        }, BlockRegistry.IMBUING_TROUGH.get());
    }

    @Override
    public int comparatorSignal() {
        return this.tank.comparatorSignal();
    }

    @Override
    public InteractionResult useItemOn(ItemStack held, Player player, InteractionHand hand) {
        if (held.isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (this.level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        int moved;
        try (Transaction transaction = Transaction.open(null)) {
            ResourceHandler<ItemResource> handHandler = PlayerInventoryWrapper.of(player).getHandSlot(hand);
            moved = ResourceHandlerUtil.move(handHandler, this.itemCapability, resource -> true, held.getCount(), transaction);
            transaction.commit();
        }
        if (moved > 0) {
            this.level.playSound(null, this.worldPosition, SoundRegistry.IMBUING_TROUGH_PLACE_ITEM.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    /**
     * Takes the imbued items first, then the input.
     */
    @Override
    public InteractionResult useWithoutItem(Player player) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (this.level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        int slot = !this.items.getResource(OUTPUT).isEmpty() ? OUTPUT : !this.items.getResource(BYPRODUCT).isEmpty() ? BYPRODUCT : INPUT;
        if (this.items.getResource(slot).isEmpty()) {
            return InteractionResult.PASS;
        }
        int extracted;
        try (Transaction transaction = Transaction.open(null)) {
            ItemResource resource = this.items.getResource(slot);
            extracted = this.items.extract(slot, resource, this.items.getAmountAsInt(slot), transaction);
            PlayerInventoryWrapper.of(player).placeItemBackInInventory(resource, extracted, transaction);
            transaction.commit();
        }
        if (extracted > 0) {
            this.level.playSound(null, this.worldPosition, SoundRegistry.IMBUING_TROUGH_TAKE_ITEM.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return InteractionResult.SUCCESS;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, ImbuingTroughBlockEntity blockEntity) {
        if (level.isClientSide()) {
            return;
        }
        blockEntity.tickImbuing(level, pos);
        blockEntity.tickDrain();
        blockEntity.sync.tick();
    }

    /**
     * Drains the leftover libation through an open spout, see {@link #mayDrain}. Runs after the imbuing, so the reason it waits is current.
     */
    @Override
    public void tickDrain() {
        this.drain.tick(this, this::mayDrain);
    }

    /**
     * The trough holds its libation for its item, and gives up only the leftover that the item cannot use.
     */
    @Override
    public boolean mayDrain(BlockState spout) {
        return this.holdsOtherLibation();
    }

    @Override
    public Chain getDrainChain() {
        return this.drain.chain();
    }

    /**
     * The trough takes a spout on each side, one notch per side.
     */
    @Override
    public boolean takesSeveralSpouts() {
        return true;
    }

    /**
     * Runs the imbuing of the input item, or waits with a reason.
     */
    private void tickImbuing(Level level, BlockPos pos) {
        ItemStack input = this.getInput();
        if (input.isEmpty()) {
            this.process.stop();
            this.setStatus(null);
            return;
        }

        Libation libation = this.tank.libation();
        if (libation.isEmpty()) {
            this.process.stop();
            this.setStatus(Reason.EMPTY);
            return;
        }

        RecipeHolder<ImbuingRecipe> holder = this.imbuingRecipe(level, input, libation);
        if (holder == null) {
            // Seeds that the imbuing does not take crystallise instead, see tickCrystallisation
            this.tickCrystallisation(level, pos, input, libation);
            return;
        }

        ImbuingRecipe recipe = holder.value();
        Outcome<ImbuingRecipe.Plan> outcome = recipe.plan(input, libation);
        if (!(outcome instanceof Outcome.Ok<ImbuingRecipe.Plan> ok)) {
            this.process.stop();
            this.setStatus(reasonOf(outcome));
            return;
        }

        ImbuingRecipe.Plan plan = ok.value();
        ItemStack result = recipe.assemble(new ImbuingInput(input, libation));
        if (!this.canMergeOutput(result)) {
            this.process.pause();
            this.setStatus(Reason.OUTPUT_FULL);
            return;
        }

        this.setStatus(null);
        this.process.advance(this.kiln.multiplier(level, pos), recipe.time(), () -> this.completeImbuing(level, pos, recipe));
    }

    /**
     * Moves one item from the input to the output and takes the Ka from the libation. Runs when the imbuing completes.
     * <p>
     * Nothing is consumed unless the whole result is delivered: if it does not fit, the transaction rolls back and the input and the
     * Ka stay. {@link #canMergeOutput} stops the imbuing before this point, this is the guard against a partial delivery.
     */
    private void completeImbuing(Level level, BlockPos pos, ImbuingRecipe recipe) {
        ItemStack input = this.getInput();
        Libation libation = this.tank.libation();
        if (!(recipe.plan(input, libation) instanceof Outcome.Ok<ImbuingRecipe.Plan> ok)) {
            return;
        }
        ItemStack result = recipe.assemble(new ImbuingInput(input, libation));
        if (result.isEmpty()) {
            return;
        }
        try (Transaction transaction = Transaction.open(null)) {
            int extracted = this.items.extract(INPUT, ItemResource.of(input), 1, transaction);
            int inserted = this.items.insert(OUTPUT, ItemResource.of(result), result.getCount(), transaction);
            if (extracted != 1 || inserted != result.getCount()) {
                return;
            }
            transaction.commit();
        }
        this.tank.set(libation.consumeKa(ok.value().consumedKa()));
        level.playSound(null, pos, SoundRegistry.IMBUING_TROUGH_IMBUE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    /**
     * Crystallises the seed in the input into its result, with the Ka of the recipe taken from the libation. The light above the trough sets
     * the speed, so crystallisation waits in the dark. Without a recipe the seed waits with the reason it is not taken.
     */
    private void tickCrystallisation(Level level, BlockPos pos, ItemStack seed, Libation libation) {
        RecipeHolder<CrystallisationRecipe> holder = this.crystallisationRecipe.get(level, () -> LibationUtils.crystallisation(level, seed, libation));
        if (holder == null) {
            this.process.stop();
            this.setStatus(unmatchedReason(level, seed));
            return;
        }

        CrystallisationRecipe recipe = holder.value();
        Outcome<Integer> outcome = recipe.plan(libation);
        if (!(outcome instanceof Outcome.Ok<Integer>)) {
            this.process.stop();
            this.setStatus(reasonOf(outcome));
            return;
        }

        ItemStack result = recipe.assemble(new CrystallisationInput(seed, libation));
        int light = Math.max(level.getMaxLocalRawBrightness(pos.above()), level.getBlockState(pos.above(2)).getLightEmission(level, pos.above(2)));
        if (light <= 0) {
            this.process.pause();
            this.setStatus(Reason.NO_LIGHT);
            return;
        }
        if (!this.canMergeOutput(result) || !this.canMergeByproduct(recipe)) {
            this.process.pause();
            this.setStatus(Reason.OUTPUT_FULL);
            return;
        }

        this.setStatus(null);
        this.process.advance(light / (float) LibationFlow.FULL_LIGHT * this.kiln.multiplier(level, pos), recipe.time(),
                () -> this.completeCrystallisation(level, pos, recipe));
    }

    /**
     * The byproduct slot must take the byproduct the recipe can make before the crystallisation starts, so that a completed crystallisation
     * that rolls the byproduct can always deliver it. The trough waits with {@link Reason#OUTPUT_FULL} until the slot is free. A recipe without
     * a byproduct, or with none available, needs no room.
     *
     * @return true if the byproduct slot takes the byproduct of the recipe, or the recipe makes none.
     */
    private boolean canMergeByproduct(CrystallisationRecipe recipe) {
        return recipe.byproductCandidate(OreKernels.Side.SERVER).map(candidate -> this.canMergeInto(BYPRODUCT, candidate.create())).orElse(true);
    }

    /**
     * Uses up the seed and takes the Ka from the libation, and puts the result into the output. The byproduct is rolled, and put into the
     * byproduct slot if the roll hits. Nothing is consumed unless the whole result and the byproduct are delivered, the same guard as the
     * imbuing. Runs when the crystallisation completes.
     */
    private void completeCrystallisation(Level level, BlockPos pos, CrystallisationRecipe recipe) {
        Libation libation = this.tank.libation();
        if (!(recipe.plan(libation) instanceof Outcome.Ok<Integer> ok)) {
            return;
        }
        ItemStack seed = this.getInput();
        ItemStack result = recipe.assemble(new CrystallisationInput(seed, libation));
        ItemStack byproduct = recipe.rollByproduct(level.getRandom(), OreKernels.Side.SERVER).map(ItemStackTemplate::create).orElse(ItemStack.EMPTY);
        boolean usesSeed = recipe.seed().isPresent();
        try (Transaction transaction = Transaction.open(null)) {
            int extracted = usesSeed ? this.items.extract(INPUT, ItemResource.of(seed), 1, transaction) : 1;
            int inserted = this.items.insert(OUTPUT, ItemResource.of(result), result.getCount(), transaction);
            if (extracted != 1 || inserted != result.getCount()) {
                return;
            }
            if (!byproduct.isEmpty()) {
                int insertedByproduct = this.items.insert(BYPRODUCT, ItemResource.of(byproduct), byproduct.getCount(), transaction);
                if (insertedByproduct != byproduct.getCount()) {
                    return;
                }
            }
            transaction.commit();
        }
        this.tank.set(libation.consumeKa(ok.value()));
        level.playSound(null, pos, SoundRegistry.IMBUING_TROUGH_IMBUE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    /**
     * @return why a seed waits in the trough: the imbuing or the seed needs another chain, or no recipe takes the item.
     */
    private static Reason unmatchedReason(Level level, ItemStack input) {
        if (LibationUtils.imbuingAccepts(level, input) || LibationUtils.crystallisationAccepts(level, input)) {
            return Reason.WRONG_CHAIN;
        }
        return Reason.NO_RECIPE;
    }

    /**
     * @return the imbuing recipe of the input item and the libation, or null. Looked up only when the input or the libation changed,
     * see {@link RecipeCache}.
     */
    private @Nullable RecipeHolder<ImbuingRecipe> imbuingRecipe(Level level, ItemStack input, Libation libation) {
        return this.imbuingRecipe.get(level, () -> LibationUtils.imbuing(level, input, libation));
    }

    /**
     * @return true if the whole result fits into the output slot. Imbuing stalls while it does not. A result that cannot be made, or
     * whose count exceeds its stack size, never fits, so the imbuing waits instead of consuming the input.
     */
    public boolean canMergeOutput(ItemStack result) {
        return this.canMergeInto(OUTPUT, result);
    }

    /**
     * @return true if the whole stack fits into the slot, merged with what the slot holds.
     */
    private boolean canMergeInto(int slot, ItemStack stack) {
        if (stack.isEmpty() || stack.getCount() > stack.getMaxStackSize()) {
            return false;
        }
        ItemStack current = this.stackOf(slot);
        if (current.isEmpty()) {
            return true;
        }
        return ItemStack.isSameItemSameComponents(current, stack)
                && current.getCount() + stack.getCount() <= current.getMaxStackSize();
    }

    private void setStatus(@Nullable Reason reason) {
        if (this.blocked != reason) {
            this.blocked = reason;
            this.sync.syncNow();
        }
    }

    private static @Nullable Reason reasonOf(Outcome<?> outcome) {
        return outcome instanceof Outcome.Blocked<?> blockedOutcome ? blockedOutcome.reason() : null;
    }

    /**
     * A committed change of the libation invalidates the recipe, as the chain it matches may have changed.
     */
    private void onTankChanged() {
        this.imbuingRecipe.invalidate();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        this.dropItems(this.getInput(), this.getOutput(), this.getByproduct());
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        this.tank.set(components.getOrDefault(DataComponentRegistry.STORED_LIBATION.get(), Libation.EMPTY));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        if (!this.tank.isEmpty()) {
            components.set(DataComponentRegistry.STORED_LIBATION.get(), this.tank.libation());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items.deserialize(input.childOrEmpty("items"));
        this.tank.deserialize(input.childOrEmpty("libation"));
        this.drain.load(input);
        this.process.load(input);
        this.imbuingRecipe.invalidate();
        this.blocked = Reason.byName(input.getStringOr(BLOCKED_KEY, ""));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.items.serialize(output.child("items"));
        this.tank.serialize(output.child("libation"));
        this.drain.save(output);
        this.process.save(output, this.level != null ? this.level.getGameTime() : 0L);
        if (this.blocked != null) {
            output.putString(BLOCKED_KEY, this.blocked.name());
        }
    }

    /**
     * Holds the input, the output and the byproduct. Changes sync to the clients at once, as the items are visible. Only items that an imbuing
     * or crystallisation recipe takes are valid in the input slot. The output and byproduct are filled by the trough only.
     */
    private final class ItemHandler extends FixedSizeItemStacksResourceHandler {
        private ItemHandler() {
            super(3);
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            return index == OUTPUT || index == BYPRODUCT || (ImbuingTroughBlockEntity.this.level != null
                    && (LibationUtils.imbuingAccepts(ImbuingTroughBlockEntity.this.level, resource.toStack())
                    || LibationUtils.crystallisationAccepts(ImbuingTroughBlockEntity.this.level, resource.toStack())));
        }

        /**
         * Changing the input item restarts its imbuing, whether a pipe, a hand or the imbuing itself changed it. Merging more of the
         * same item into the input does not restart it.
         */
        @Override
        protected void onContentsChanged(int index, ItemStack previousContents) {
            if (index == INPUT) {
                ImbuingTroughBlockEntity.this.imbuingRecipe.invalidate();
                if (!ItemStack.isSameItemSameComponents(previousContents, ImbuingTroughBlockEntity.this.getInput())) {
                    ImbuingTroughBlockEntity.this.process.restart();
                }
            }
            ImbuingTroughBlockEntity.this.sync.syncNow();
        }
    }
}
