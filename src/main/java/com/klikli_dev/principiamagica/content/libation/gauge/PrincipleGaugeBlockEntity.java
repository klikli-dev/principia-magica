// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.gauge;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.LibationTank;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.libation.SyncThrottle;
import com.klikli_dev.principiamagica.content.libation.item.ClayPhialItem;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.principle.Principles;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jspecify.annotations.Nullable;

/**
 * A gauge on the side of a {@link LibationContainer}. Without a filter ({@link Chain#EMPTY}), its comparator signal is the fill
 * level of the container, see {@link LibationUtils#comparatorSignal(int, int)}. With a single-principle filter (one link of
 * multiplicity 1), the signal is 0 when absent or {@code 1 + 14 x} that principle's share of the chain weight. With a multi-link
 * or higher-multiplicity chain filter, the signal is 15 when the container's chain matches exactly and 0 otherwise.
 * <p>
 * The container's contents change without the gauge knowing, so the gauge recomputes its signal on a slow tick and
 * notifies its neighbours when it changes, like the Sema Table does for its vases.
 */
public class PrincipleGaugeBlockEntity extends LibationBlockEntity {

    private final SyncThrottle sync = new SyncThrottle(this);
    private Chain filter = Chain.EMPTY;
    /**
     * The comparator signal last sent to the neighbours. Not saved, the signal is sent again after loading.
     */
    private int lastSignal = -1;

    public PrincipleGaugeBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.PRINCIPLE_GAUGE.get(), pos, state);
    }

    /**
     * @return the chain the gauge is filtered to, or {@link Chain#EMPTY} if it reads the fill level.
     */
    public Chain getFilter() {
        return this.filter;
    }

    /**
     * @return true if a filter is configured on this gauge.
     */
    public boolean hasFilter() {
        return !this.filter.isEmpty();
    }

    /**
     * @return the container this gauge is attached to: the block entity behind its facing, or null if there is none.
     */
    public @Nullable LibationContainer host() {
        if (this.level == null) {
            return null;
        }
        BlockPos hostPos = this.worldPosition.relative(this.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite());
        return this.level.getBlockEntity(hostPos) instanceof LibationContainer container ? container : null;
    }

    /**
     * @return the comparator signal: the fill level without a filter, share formula for a single-unit principle, or 15/0 exact match for a chain.
     */
    @Override
    public int comparatorSignal() {
        LibationContainer container = this.host();
        if (container == null) {
            return 0;
        }
        LibationTank tank = container.libationTank();
        if (this.filter.isEmpty()) {
            return LibationUtils.comparatorSignal(tank.volume(), tank.capacity());
        }
        Libation libation = container.getLibation();
        if (libation.isEmpty()) {
            return 0;
        }
        Chain chain = libation.chain();
        int total = chain.weight();
        if (total <= 0) {
            return 0;
        }
        if (this.filter.length() == 1 && this.filter.links().getFirst().multiplicity() == 1) {
            Holder<Principle> target = this.filter.links().getFirst().principle();
            int share = 0;
            for (Link link : chain.links()) {
                if (Principles.isSame(link.principle(), target)) {
                    share += link.weight();
                }
            }
            return share == 0 ? 0 : 1 + 14 * share / total;
        }
        return PrincipleGaugeChain.sameChain(chain, this.filter) ? 15 : 0;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, PrincipleGaugeBlockEntity blockEntity) {
        if (level.isClientSide()) {
            return;
        }
        int signal = blockEntity.comparatorSignal();
        if (signal != blockEntity.lastSignal) {
            blockEntity.lastSignal = signal;
            level.updateNeighbourForOutputSignal(pos, state.getBlock());
        }
        blockEntity.sync.tick();
    }

    @Override
    public InteractionResult useItemOn(ItemStack held, Player player, InteractionHand hand) {
        // An empty hand must fall through to useWithoutItem, like every other libation block entity: returning PASS
        // here would swallow the click, because vanilla only calls useWithoutItem after TRY_WITH_EMPTY_HAND.
        if (held.isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!held.is(ItemRegistry.CLAY_PHIAL.get())) {
            return InteractionResult.PASS;
        }
        Libation libation = ClayPhialItem.getStored(held);
        if (libation.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (this.level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        this.filter = libation.chain();
        this.lastSignal = this.comparatorSignal();
        this.level.updateNeighbourForOutputSignal(this.worldPosition, this.getBlockState().getBlock());
        this.level.playSound(null, this.worldPosition, SoundRegistry.PRINCIPLE_SELECT.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendOverlayMessage(Component.translatable("message.principiamagica.principle_gauge.filter_set", this.filter.text()));
        }
        this.sync.syncNow();
        return InteractionResult.SUCCESS;
    }

    /**
     * Sneak-right-click with an empty hand clears the filter; a plain empty-hand click opens the filter picker dialog.
     */
    @Override
    public InteractionResult useWithoutItem(Player player) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (this.level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown()) {
            if (!this.clearFilter(player)) {
                LibationUtils.message(player, "message.principiamagica.principle_gauge.no_filter");
            }
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            PrincipleGaugeMenu.openPlaced(serverPlayer, this);
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Sets or clears the filter from the gauge picker menu, notifying comparators and syncing immediately.
     */
    public void setFilterFromMenu(Chain next) {
        if (this.level == null || this.level.isClientSide()) {
            return;
        }
        this.filter = next;
        this.lastSignal = this.comparatorSignal();
        this.level.updateNeighbourForOutputSignal(this.worldPosition, this.getBlockState().getBlock());
        this.level.playSound(null, this.worldPosition, SoundRegistry.PRINCIPLE_SELECT.get(),
                SoundSource.BLOCKS, 1.0F, !next.isEmpty() ? 1.0F : 0.8F);
        this.sync.syncNow();
    }

    /**
     * Clears the filter with feedback: the filter_cleared message, a principle-select sound below its set pitch, and a sync.
     *
     * @return whether a filter was set and cleared.
     */
    private boolean clearFilter(Player player) {
        if (this.filter.isEmpty()) {
            return false;
        }
        this.filter = Chain.EMPTY;
        this.lastSignal = this.comparatorSignal();
        this.level.updateNeighbourForOutputSignal(this.worldPosition, this.getBlockState().getBlock());
        this.level.playSound(null, this.worldPosition, SoundRegistry.PRINCIPLE_SELECT.get(), SoundSource.BLOCKS, 1.0F, 0.8F);
        LibationUtils.message(player, "message.principiamagica.principle_gauge.filter_cleared");
        this.sync.syncNow();
        return true;
    }

    /**
     * A sneak-click with an empty main hand clears the filter even while the offhand holds an item.
     */
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        Player player = event.getEntity();
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) {
            return;
        }
        if (!(player.level().getBlockEntity(event.getPos()) instanceof PrincipleGaugeBlockEntity gauge) || gauge.filter.isEmpty()) {
            return;
        }
        if (!player.level().isClientSide()) {
            gauge.clearFilter(player);
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    /**
     * Restores the filter that a broken gauge kept in its item.
     */
    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        Chain stored = components.get(DataComponentRegistry.GAUGE_FILTER.get());
        this.filter = stored == null ? Chain.EMPTY : stored;
    }

    /**
     * Keeps the filter, so a broken gauge does not lose it.
     */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        if (!this.filter.isEmpty()) {
            components.set(DataComponentRegistry.GAUGE_FILTER.get(), this.filter);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.filter = input.read("filter", PrincipleGaugeChain.FILTER_CODEC).orElse(Chain.EMPTY);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!this.filter.isEmpty()) {
            output.store("filter", PrincipleGaugeChain.FILTER_CODEC, this.filter);
        }
    }
}
