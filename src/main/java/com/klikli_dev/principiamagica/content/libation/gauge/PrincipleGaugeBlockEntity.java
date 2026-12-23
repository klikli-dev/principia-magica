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
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import com.mojang.serialization.Codec;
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
 * A gauge on the side of a {@link LibationContainer}. Without a filter its comparator signal is the fill level of the
 * container, see {@link LibationUtils#comparatorSignal(int, int)}. With a filter, set by right-clicking a filled clay
 * phial, the signal is 0 when the container's chain holds no link of exactly that principle, and otherwise
 * {@code 1 + 14 x} that link's share of the chain weight. Sneak-right-clicking with an empty hand clears the filter,
 * and the filter is shown in the action bar when it is set or asked for.
 * <p>
 * The container's contents change without the gauge knowing, so the gauge recomputes its signal on a slow tick and
 * notifies its neighbours when it changes, like the Sema Table does for its vases.
 */
public class PrincipleGaugeBlockEntity extends LibationBlockEntity {

    private static final Codec<Holder<Principle>> FILTER_CODEC = PrincipiaMagicaRegistries.PRINCIPLE.holderByNameCodec();

    private final SyncThrottle sync = new SyncThrottle(this);
    private @Nullable Holder<Principle> filter;
    /**
     * The comparator signal last sent to the neighbours. Not saved, the signal is sent again after loading.
     */
    private int lastSignal = -1;

    public PrincipleGaugeBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.PRINCIPLE_GAUGE.get(), pos, state);
    }

    /**
     * @return the principle the gauge is filtered to, or null if it reads the fill level.
     */
    public @Nullable Holder<Principle> getFilter() {
        return this.filter;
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

    private static boolean samePrinciple(Holder<Principle> first, Holder<Principle> second) {
        return PrincipiaMagicaRegistries.PRINCIPLE.getKey(first.value()).equals(PrincipiaMagicaRegistries.PRINCIPLE.getKey(second.value()));
    }

    /**
     * @return the comparator signal: the fill level without a filter, or 0 / {@code 1 + 14 x share} with one, where the
     * share is the weight of the container chain's links of exactly the filtered principle over the chain weight.
     */
    @Override
    public int comparatorSignal() {
        LibationContainer container = this.host();
        if (container == null) {
            return 0;
        }
        LibationTank tank = container.libationTank();
        if (this.filter == null) {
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
        int share = 0;
        for (Link link : chain.links()) {
            if (samePrinciple(link.principle(), this.filter)) {
                share += link.weight();
            }
        }
        return share == 0 ? 0 : 1 + 14 * share / total;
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
        this.filter = libation.chain().links().getFirst().principle();
        this.lastSignal = this.comparatorSignal();
        this.level.playSound(null, this.worldPosition, SoundRegistry.PRINCIPLE_SELECT.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendOverlayMessage(Component.translatable("message.principiamagica.principle_gauge.filter_set", this.filter.value().name()));
        }
        this.sync.syncNow();
        return InteractionResult.SUCCESS;
    }

    /**
     * Sneak-right-click with an empty hand clears the filter; a plain empty-hand click shows it in the action bar.
     */
    @Override
    public InteractionResult useWithoutItem(Player player) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (this.level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown() && this.clearFilter(player)) {
            return InteractionResult.SUCCESS;
        }
        if (this.filter != null && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendOverlayMessage(Component.translatable("message.principiamagica.principle_gauge.filter_is", this.filter.value().name()));
        } else if (this.filter == null) {
            LibationUtils.message(player, "message.principiamagica.principle_gauge.no_filter");
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Clears the filter with feedback: the filter_cleared message, a principle-select sound below its set pitch, and a sync.
     *
     * @return whether a filter was set and cleared.
     */
    private boolean clearFilter(Player player) {
        if (this.filter == null) {
            return false;
        }
        this.filter = null;
        this.lastSignal = this.comparatorSignal();
        this.level.playSound(null, this.worldPosition, SoundRegistry.PRINCIPLE_SELECT.get(), SoundSource.BLOCKS, 1.0F, 0.8F);
        LibationUtils.message(player, "message.principiamagica.principle_gauge.filter_cleared");
        this.sync.syncNow();
        return true;
    }

    /**
     * A sneak-click with an empty main hand clears the filter even while the offhand holds an item. Vanilla suppresses the
     * block use entirely while sneaking with anything in either hand, so the click would otherwise be swallowed by the
     * offhand item's use and never reach {@link #useWithoutItem}. Only a gauge that has a filter to clear intercepts the
     * click; with no filter the offhand item keeps its vanilla sneak behaviour. The client cancels the event too, which
     * predicts the consumed click (the clear itself happens on the server and syncs back).
     */
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        Player player = event.getEntity();
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) {
            return;
        }
        if (!(player.level().getBlockEntity(event.getPos()) instanceof PrincipleGaugeBlockEntity gauge) || gauge.filter == null) {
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
        this.filter = components.get(DataComponentRegistry.GAUGE_FILTER.get());
    }

    /**
     * Keeps the filter, so a broken gauge does not lose it.
     */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        if (this.filter != null) {
            components.set(DataComponentRegistry.GAUGE_FILTER.get(), this.filter);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.filter = input.read("filter", FILTER_CODEC).orElse(null);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (this.filter != null) {
            output.store("filter", FILTER_CODEC, this.filter);
        }
    }
}
