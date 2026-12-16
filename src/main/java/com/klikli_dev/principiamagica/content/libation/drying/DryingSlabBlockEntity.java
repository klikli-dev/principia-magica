// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.drying;

import com.klikli_dev.principiamagica.content.chain.Outcome.Reason;
import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.libation.ProgressTracker;
import com.klikli_dev.principiamagica.content.libation.RecipeCache;
import com.klikli_dev.principiamagica.content.libation.SyncThrottle;
import com.klikli_dev.principiamagica.content.libation.lamp.GlazedLampBlockEntity;
import com.klikli_dev.principiamagica.content.principle.recipe.DryingRecipe;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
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
 * The Drying Slab holds one stack of items to process and one stack of the results. It dries the input item in the light: the item
 * becomes its drying result, see {@link DryingRecipe}. Drying keeps the imbuement of the item. It holds no libation: the crystallisation of
 * the libation is done by the Imbuing Trough.
 * <p>
 * The progress advances by a rate that depends on the light, so it is only synced when the rate changes. Clients interpolate the progress
 * between syncs, see {@link #getDisplayProgress}.
 */
public class DryingSlabBlockEntity extends LibationBlockEntity {

    /**
     * The light at which the slab dries at full speed. A torch set beside the slab reads 12 above it, so torchlight dries as fast as daylight.
     * Dimmer light dries in proportion to it, and no light waits, see {@link #tickDrying}.
     */
    public static final int DRYING_FULL_LIGHT = 12;

    private static final String BLOCKED_KEY = "blocked";

    /**
     * Ticks between two scans for kiln lamps, see {@link #refreshKilnBoost}. The scan is a 9x9x9 block-entity lookup,
     * repeated at most every 100 ticks per slab, so it stays cheap next to the per-tick drying.
     */
    private static final int KILN_SCAN_INTERVAL = 100;
    /**
     * The radius around the slab in which a glazed lamp's kiln light applies.
     */
    private static final int KILN_RADIUS = 4;

    private final SyncThrottle sync = new SyncThrottle(this);
    private final ItemStacksResourceHandler items = new ItemHandler();
    private final ResourceHandler<ItemResource> itemCapability = new DryingSlabItemHandler(this.items);
    /**
     * The progress of the input item. Its rate is the light divided by {@link #DRYING_FULL_LIGHT}, capped at full speed.
     */
    private final ProgressTracker drying = new ProgressTracker(this.sync);
    /**
     * The drying recipe of the input item.
     */
    private final RecipeCache<DryingRecipe> dryingRecipe = new RecipeCache<>();
    /**
     * Why the process waits, or null if it runs or there is nothing to process.
     */
    private @Nullable Reason blocked;
    /**
     * The Ash strength of the kiln lamps within {@link #KILN_RADIUS} found by the last scan, summed over all of them.
     * Not saved: the scan runs again soon after loading.
     */
    private int kilnAsh;
    private long nextKilnScan;

    public DryingSlabBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.DRYING_SLAB.get(), pos, state);
    }

    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Item.BLOCK, BlockEntityTypeRegistry.DRYING_SLAB.get(), (slab, side) -> slab.itemCapability);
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
     * @return the drying rate of the light: the light over {@link #DRYING_FULL_LIGHT}, capped at full speed. Zero light dries nothing.
     */
    public static float rate(int light) {
        return Math.min(Math.max(light, 0), DRYING_FULL_LIGHT) / (float) DRYING_FULL_LIGHT;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, DryingSlabBlockEntity blockEntity) {
        if (level.isClientSide()) {
            return;
        }
        blockEntity.tickDrying(level, pos);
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
     * Dries the input item if a drying recipe takes it, in the light. Otherwise the input waits, with the reason.
     * <p>
     * The light is {@link Level#getMaxLocalRawBrightness}: the brighter of the block light and the sky light, where the sky light is already
     * darkened by the time of day. So daylight dries, a torch beside the slab dries, and at night the sky alone dries only slowly.
     */
    private void tickDrying(Level level, BlockPos pos) {
        RecipeHolder<DryingRecipe> holder = this.dryingRecipe(level);
        if (holder == null) {
            this.drying.stop();
            this.setBlocked(this.getInput().isEmpty() ? null : Reason.NO_RECIPE);
            return;
        }

        DryingRecipe dry = holder.value();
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

        this.refreshKilnBoost(level, pos);
        this.setBlocked(null);
        float rate = rate(light) * kilnBoost();
        this.drying.advance(rate, dry.time(), () -> {
            try (Transaction transaction = Transaction.open(null)) {
                this.items.extract(INPUT, ItemResource.of(input), 1, transaction);
                this.items.insert(OUTPUT, ItemResource.of(result), result.getCount(), transaction);
                transaction.commit();
            }
            level.playSound(null, pos, SoundRegistry.DRYING_SLAB_DRIED.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        });
    }

    /**
     * Re-scans for kiln lamps at most every {@link #KILN_SCAN_INTERVAL} ticks, so lamps placed or broken nearby take
     * effect within that window without a per-tick block scan. Ash in a lit glazed lamp within {@link #KILN_RADIUS} makes
     * its light a kiln light: the drying runs faster, see {@link #kilnBoost}.
     */
    private void refreshKilnBoost(Level level, BlockPos pos) {
        long gameTime = level.getGameTime();
        if (gameTime < this.nextKilnScan) {
            return;
        }
        this.nextKilnScan = gameTime + KILN_SCAN_INTERVAL;
        int ash = 0;
        for (BlockPos lampPos : BlockPos.betweenClosed(pos.offset(-KILN_RADIUS, -KILN_RADIUS, -KILN_RADIUS), pos.offset(KILN_RADIUS, KILN_RADIUS, KILN_RADIUS))) {
            if (level.getBlockEntity(lampPos) instanceof GlazedLampBlockEntity lamp && level.getBlockState(lampPos).getValue(BlockStateProperties.LIT)) {
                ash += lamp.ashStrength();
            }
        }
        this.kilnAsh = ash;
    }

    /**
     * @return the kiln multiplier of the drying rate: 1 plus 25% per Ash of nearby kiln lamps, capped at twice the rate.
     */
    public float kilnBoost() {
        return 1.0F + Math.min(this.kilnAsh, 4) * 0.25F;
    }

    /**
     * @return the Ash strength found by the last kiln scan.
     */
    public int kilnAsh() {
        return this.kilnAsh;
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

    private void setBlocked(@Nullable Reason reason) {
        if (this.blocked != reason) {
            this.blocked = reason;
            this.sync.syncNow();
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        this.dropItems(this.getInput(), this.getOutput());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items.deserialize(input.childOrEmpty("items"));
        this.dryingRecipe.invalidate();
        this.drying.load(input);
        this.blocked = Reason.byName(input.getStringOr(BLOCKED_KEY, ""));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.items.serialize(output.child("items"));
        this.drying.save(output, this.level != null ? this.level.getGameTime() : 0L);
        if (this.blocked != null) {
            output.putString(BLOCKED_KEY, this.blocked.name());
        }
    }

    /**
     * Holds the input and the output. Changes sync to the clients at once, as the items are visible. Only drying inputs are valid in the input slot.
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
            return DryingSlabBlockEntity.this.level != null && LibationUtils.drying(DryingSlabBlockEntity.this.level, resource.toStack()).isPresent();
        }

        /**
         * Changing the input item restarts its process, whether a pipe, a hand or the process itself changed it. Merging more of
         * the same item into the input does not restart it.
         */
        @Override
        protected void onContentsChanged(int index, ItemStack previousContents) {
            if (index == INPUT) {
                DryingSlabBlockEntity.this.dryingRecipe.invalidate();
                if (!ItemStack.isSameItemSameComponents(previousContents, DryingSlabBlockEntity.this.getInput())) {
                    DryingSlabBlockEntity.this.drying.restart();
                }
            }
            DryingSlabBlockEntity.this.sync.syncNow();
        }
    }
}
