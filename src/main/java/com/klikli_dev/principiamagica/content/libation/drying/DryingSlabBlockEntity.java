// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.drying;

import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.chain.Outcome.Reason;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.AmountSmoother;
import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.LibationFlow;
import com.klikli_dev.principiamagica.content.libation.LibationTank;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.libation.ProgressTracker;
import com.klikli_dev.principiamagica.content.libation.RecipeCache;
import com.klikli_dev.principiamagica.content.libation.SyncThrottle;
import com.klikli_dev.principiamagica.content.principle.recipe.CrystallisationInput;
import com.klikli_dev.principiamagica.content.principle.recipe.CrystallisationRecipe;
import com.klikli_dev.principiamagica.content.principle.recipe.DryingRecipe;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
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
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.PlayerInventoryWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

import static com.klikli_dev.principiamagica.content.libation.drying.DryingSlabItemHandler.INPUT;
import static com.klikli_dev.principiamagica.content.libation.drying.DryingSlabItemHandler.OUTPUT;

/**
 * The Drying Slab holds one stack of items to process, one stack of the results, and a libation in a {@link LibationTank}.
 * <p>
 * Two processes run on it, both need light and advance faster in more light, and neither runs in darkness:
 * <ul>
 *     <li>Drying: the input item dries into the output, see {@link DryingRecipe}. Drying keeps the imbuement of the item.</li>
 *     <li>Crystallisation: the libation in the tank crystallises a result, using up the seed in the input slot (or nothing, for
 *     recipes without seed), see {@link CrystallisationRecipe}. It takes the Ka of the recipe from the tank.</li>
 * </ul>
 * Drying takes precedence over crystallisation for an item that dries. Only the first input item is processed at a time, the
 * result is merged into the output stack. The process pauses while the output cannot accept the result.
 * <p>
 * The stacks live in an item handler. Hoppers and pipes insert into it through {@link DryingSlabItemHandler}, which only
 * accepts drying inputs and crystallisation seeds into an empty input and only extracts the finished items.
 * <p>
 * The progress advances by a rate that depends on the light, so it is only synced when the rate changes. Clients interpolate the
 * progress between syncs, see {@link #getDisplayProgress}.
 */
public class DryingSlabBlockEntity extends LibationBlockEntity implements LibationContainer {

    private static final String BLOCKED_KEY = "blocked";

    private final SyncThrottle sync = new SyncThrottle(this);
    private final LibationTank tank = new LibationTank(VesselLimits.T1, this.sync, this::onTankChanged);
    private final ItemStacksResourceHandler items = new ItemHandler();
    private final ResourceHandler<ItemResource> itemCapability = new DryingSlabItemHandler(this.items);
    /**
     * The progress of the first input item, or of the crystallisation. Its rate is the light divided by {@link LibationFlow#FULL_LIGHT}.
     */
    private final ProgressTracker drying = new ProgressTracker(this.sync);
    /**
     * The drying recipe of the input item.
     */
    private final RecipeCache<DryingRecipe> dryingRecipe = new RecipeCache<>();
    /**
     * The crystallisation recipe of the libation and the input item.
     */
    private final RecipeCache<CrystallisationRecipe> crystallisationRecipe = new RecipeCache<>();
    /**
     * Client-only: the volume shown, eased towards the synced volume, see {@link #getDisplayedVolume}.
     */
    private final AmountSmoother displayedVolume = new AmountSmoother();
    /**
     * The recipe that runs now. A change of it restarts the progress, so that a new process does not inherit the progress of the old.
     */
    private @Nullable RecipeHolder<?> activeRecipe;
    /**
     * Why the process waits, or null if it runs or there is nothing to process.
     */
    private @Nullable Reason blocked;

    public DryingSlabBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.DRYING_SLAB.get(), pos, state);
    }

    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Item.BLOCK, BlockEntityTypeRegistry.DRYING_SLAB.get(), (slab, side) -> slab.itemCapability);
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, BlockEntityTypeRegistry.DRYING_SLAB.get(), (slab, side) -> slab.tank);
    }

    /**
     * @return the item in the input slot, may be empty.
     */
    public ItemStack getInput() {
        return this.stackOf(INPUT);
    }

    /**
     * @return the stack of processed items, may be empty.
     */
    public ItemStack getOutput() {
        return this.stackOf(OUTPUT);
    }

    private ItemStack stackOf(int slot) {
        ItemResource resource = this.items.getResource(slot);
        return resource.isEmpty() ? ItemStack.EMPTY : resource.toStack(this.items.getAmountAsInt(slot));
    }

    /**
     * @return the progress of the process in ticks at full light, interpolated from the synced progress and rate so that it is smooth on the client.
     */
    public float getDisplayProgress(long gameTime, float partialTick) {
        return this.drying.display(gameTime, partialTick);
    }

    /**
     * @return the progress of the process in ticks at full light. It belongs to the item being processed, so topping up the input
     * with the same item does not change it.
     */
    public float getProgress() {
        return this.drying.progress();
    }

    /**
     * @return the reason the process waits, or null.
     */
    public @Nullable Reason blockedReason() {
        return this.blocked;
    }

    /**
     * The leftover libation of the slab: its tank holds a libation that no crystallisation of the input item takes, because the seed needs
     * another chain. Drying needs no libation, so only the crystallisation can be blocked this way. The spout of the slab drains only this
     * leftover, see the spout of the slab.
     *
     * @return true if the input waits on a libation that does not match its seed.
     */
    public boolean holdsOtherLibation() {
        return this.blocked == Reason.WRONG_CHAIN && !this.tank.isEmpty();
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

    @Override
    public int comparatorSignal() {
        return this.tank.comparatorSignal();
    }

    public static void tick(Level level, BlockPos pos, BlockState state, DryingSlabBlockEntity blockEntity) {
        if (level.isClientSide()) {
            return;
        }
        blockEntity.tickProcessing(level, pos);
        blockEntity.sync.tick();
    }

    @Override
    public InteractionResult useItemOn(ItemStack held, Player player, InteractionHand hand) {
        if (held.isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (this.level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        // The same handler that pipes and hoppers insert into decides whether the item is taken. Its restart of the process
        // happens when the input changes, see ItemHandler.
        int moved;
        try (Transaction transaction = Transaction.open(null)) {
            ResourceHandler<ItemResource> handHandler = PlayerInventoryWrapper.of(player).getHandSlot(hand);
            moved = ResourceHandlerUtil.move(handHandler, this.itemCapability, resource -> true, held.getCount(), transaction);
            transaction.commit();
        }
        if (moved > 0) {
            this.level.playSound(null, this.worldPosition, SoundRegistry.DRYING_SLAB_PLACE_ITEM.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    /**
     * Takes the processed items first, then the input. Taking the input restarts its process, see ItemHandler.
     */
    @Override
    public InteractionResult useWithoutItem(Player player) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (this.level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        int slot = this.items.getResource(OUTPUT).isEmpty() ? INPUT : OUTPUT;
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
            this.level.playSound(null, this.worldPosition, SoundRegistry.DRYING_SLAB_TAKE_ITEM.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Runs drying if the input dries, otherwise crystallisation if the libation and the input match one, otherwise waits.
     */
    private void tickProcessing(Level level, BlockPos pos) {
        RecipeHolder<DryingRecipe> drying = this.dryingRecipe(level);
        if (drying != null) {
            this.activate(drying);
            this.tickDrying(level, pos, drying.value());
            return;
        }

        RecipeHolder<CrystallisationRecipe> crystallisation = this.crystallisationRecipe(level);
        if (crystallisation != null) {
            this.activate(crystallisation);
            this.tickCrystallisation(level, pos, crystallisation.value());
            return;
        }

        this.activate(null);
        this.drying.stop();
        this.setBlocked(this.unmatchedReason(level));
    }

    private void tickDrying(Level level, BlockPos pos, DryingRecipe dry) {
        ItemStack input = this.getInput();
        ItemStack result = dry.assemble(new SingleRecipeInput(input.copyWithCount(1)));
        int light = level.getMaxLocalRawBrightness(pos.above());
        if (light <= 0) {
            this.drying.pause();
            this.setBlocked(Reason.NO_LIGHT);
            return;
        }
        if (!this.canMergeOutput(result)) {
            this.drying.pause();
            this.setBlocked(Reason.OUTPUT_FULL);
            return;
        }

        this.setBlocked(null);
        float rate = light / (float) LibationFlow.FULL_LIGHT;
        this.drying.advance(rate, dry.time(), () -> {
            try (Transaction transaction = Transaction.open(null)) {
                this.items.extract(INPUT, ItemResource.of(input), 1, transaction);
                this.items.insert(OUTPUT, ItemResource.of(result), result.getCount(), transaction);
                transaction.commit();
            }
            level.playSound(null, pos, SoundRegistry.DRYING_SLAB_DRIED.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        });
    }

    private void tickCrystallisation(Level level, BlockPos pos, CrystallisationRecipe recipe) {
        Outcome<Integer> outcome = recipe.plan(this.tank.libation());
        if (!(outcome instanceof Outcome.Ok<Integer>)) {
            this.drying.stop();
            this.setBlocked(reasonOf(outcome));
            return;
        }

        ItemStack result = recipe.assemble(new CrystallisationInput(this.getInput(), this.tank.libation()));
        int light = level.getMaxLocalRawBrightness(pos.above());
        if (light <= 0) {
            this.drying.pause();
            this.setBlocked(Reason.NO_LIGHT);
            return;
        }
        if (!this.canMergeOutput(result)) {
            this.drying.pause();
            this.setBlocked(Reason.OUTPUT_FULL);
            return;
        }

        this.setBlocked(null);
        float rate = light / (float) LibationFlow.FULL_LIGHT;
        this.drying.advance(rate, recipe.time(), () -> this.completeCrystallisation(level, pos, recipe));
    }

    /**
     * Takes the Ka from the tank, uses up the seed, and puts the result into the output. Runs when the crystallisation completes.
     */
    private void completeCrystallisation(Level level, BlockPos pos, CrystallisationRecipe recipe) {
        Libation libation = this.tank.libation();
        if (!(recipe.plan(libation) instanceof Outcome.Ok<Integer> ok)) {
            return;
        }
        ItemStack seed = this.getInput();
        ItemStack result = recipe.assemble(new CrystallisationInput(seed, libation));
        try (Transaction transaction = Transaction.open(null)) {
            if (recipe.seed().isPresent()) {
                this.items.extract(INPUT, ItemResource.of(seed), 1, transaction);
            }
            this.items.insert(OUTPUT, ItemResource.of(result), result.getCount(), transaction);
            transaction.commit();
        }
        this.tank.set(libation.consumeKa(ok.value()));
        level.playSound(null, pos, SoundRegistry.DRYING_SLAB_DRIED.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    /**
     * @return the drying recipe of the input item, or null. Looked up only when the input item changed or the recipes reloaded,
     * see {@link RecipeCache}.
     */
    private @Nullable RecipeHolder<DryingRecipe> dryingRecipe(Level level) {
        ItemStack input = this.getInput();
        return this.dryingRecipe.get(level, () -> input.isEmpty()
                ? Optional.empty()
                : LibationUtils.drying(level, input));
    }

    /**
     * @return the crystallisation recipe of the libation and the input item, or null.
     */
    private @Nullable RecipeHolder<CrystallisationRecipe> crystallisationRecipe(Level level) {
        ItemStack seed = this.getInput();
        Libation libation = this.tank.libation();
        if (libation.isEmpty()) {
            return null;
        }
        return this.crystallisationRecipe.get(level, () -> LibationUtils.crystallisation(level, seed, libation));
    }

    /**
     * @return why nothing runs: the libation is empty, the chain does not match a seed, or no recipe takes the item at all.
     */
    private @Nullable Reason unmatchedReason(Level level) {
        ItemStack input = this.getInput();
        if (input.isEmpty()) {
            return null;
        }
        if (this.tank.isEmpty()) {
            return Reason.EMPTY;
        }
        return LibationUtils.crystallisationAccepts(level, input) ? Reason.WRONG_CHAIN : Reason.NO_RECIPE;
    }

    /**
     * @return true if the result fits into the output stack. The process stalls while it does not.
     */
    public boolean canMergeOutput(ItemStack result) {
        ItemStack output = this.getOutput();
        if (output.isEmpty()) {
            return true;
        }
        return ItemStack.isSameItemSameComponents(output, result)
                && output.getCount() + result.getCount() <= output.getMaxStackSize();
    }

    /**
     * Makes the recipe the active one. A change to a different recipe restarts the progress, the first recipe after nothing does not.
     */
    private void activate(@Nullable RecipeHolder<?> recipe) {
        if (recipe != null && this.activeRecipe != null && this.activeRecipe != recipe) {
            this.drying.restart();
        }
        this.activeRecipe = recipe;
    }

    private void setBlocked(@Nullable Reason reason) {
        if (this.blocked != reason) {
            this.blocked = reason;
            this.sync.syncNow();
        }
    }

    private static @Nullable Reason reasonOf(Outcome<?> outcome) {
        return outcome instanceof Outcome.Blocked<?> blockedOutcome ? blockedOutcome.reason() : null;
    }

    /**
     * A committed change of the libation invalidates the crystallisation recipe, as the chain it matches may have changed.
     */
    private void onTankChanged() {
        this.crystallisationRecipe.invalidate();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        this.dropItems(this.getInput(), this.getOutput());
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
        this.dryingRecipe.invalidate();
        this.crystallisationRecipe.invalidate();
        this.drying.load(input);
        this.blocked = Reason.byName(input.getStringOr(BLOCKED_KEY, ""));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.items.serialize(output.child("items"));
        this.tank.serialize(output.child("libation"));
        this.drying.save(output, this.level != null ? this.level.getGameTime() : 0L);
        if (this.blocked != null) {
            output.putString(BLOCKED_KEY, this.blocked.name());
        }
    }

    /**
     * Holds the input and the output. Changes sync to the clients at once, as the items are visible. Only drying inputs and
     * crystallisation seeds are valid in the input slot.
     */
    private final class ItemHandler extends ItemStacksResourceHandler {
        private ItemHandler() {
            super(2);
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            if (index == OUTPUT) {
                return true;
            }
            if (DryingSlabBlockEntity.this.level == null) {
                return false;
            }
            ItemStack stack = resource.toStack();
            return LibationUtils.drying(DryingSlabBlockEntity.this.level, stack).isPresent()
                    || LibationUtils.crystallisationAccepts(DryingSlabBlockEntity.this.level, stack);
        }

        /**
         * Changing the input item restarts its process, whether a pipe, a hand or the process itself changed it. Merging more of
         * the same item into the input does not restart it.
         */
        @Override
        protected void onContentsChanged(int index, ItemStack previousContents) {
            if (index == INPUT) {
                DryingSlabBlockEntity.this.dryingRecipe.invalidate();
                DryingSlabBlockEntity.this.crystallisationRecipe.invalidate();
                if (!ItemStack.isSameItemSameComponents(previousContents, DryingSlabBlockEntity.this.getInput())) {
                    DryingSlabBlockEntity.this.drying.restart();
                }
            }
            DryingSlabBlockEntity.this.sync.syncNow();
        }
    }
}
