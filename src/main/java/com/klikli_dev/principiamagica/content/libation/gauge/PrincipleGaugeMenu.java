// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.gauge;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageSyncGaugeFilter;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.MenuRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Slotless menu for the Principle Gauge chain picker dialog. Edits either a placed {@link PrincipleGaugeBlockEntity}
 * or the {@link DataComponentRegistry#GAUGE_FILTER} component on a held gauge item.
 */
public class PrincipleGaugeMenu extends AbstractContainerMenu {

    private static final double MAX_DISTANCE_SQR = 8.0 * 8.0;

    private final GaugeTarget target;
    private final @Nullable PrincipleGaugeBlockEntity gauge;
    private Chain filter;

    public PrincipleGaugeMenu(int containerId, GaugeTarget target, Chain filter, @Nullable PrincipleGaugeBlockEntity gauge) {
        super(MenuRegistry.PRINCIPLE_GAUGE.get(), containerId);
        this.target = target;
        this.filter = filter;
        this.gauge = gauge;
    }

    public static PrincipleGaugeMenu fromNetwork(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buf) {
        GaugeTarget target = GaugeTarget.STREAM_CODEC.decode(buf);
        Chain filter = Chain.STREAM_CODEC.decode(buf);
        PrincipleGaugeBlockEntity gauge = target instanceof GaugeTarget.Placed placed
                && playerInventory.player.level().getBlockEntity(placed.pos()) instanceof PrincipleGaugeBlockEntity found ? found : null;
        return new PrincipleGaugeMenu(containerId, target, filter, gauge);
    }

    public static void openPlaced(ServerPlayer player, PrincipleGaugeBlockEntity gauge) {
        GaugeTarget target = new GaugeTarget.Placed(gauge.getBlockPos());
        Chain filter = gauge.getFilter();
        player.openMenu(new GaugeMenuProvider(target, filter, gauge), buf -> {
            GaugeTarget.STREAM_CODEC.encode(buf, target);
            Chain.STREAM_CODEC.encode(buf, filter);
        });
    }

    public static void openHeld(ServerPlayer player, int slot) {
        ItemStack stack = player.getInventory().getItem(slot);
        if (!stack.is(ItemRegistry.PRINCIPLE_GAUGE.get())) {
            return;
        }
        GaugeTarget target = new GaugeTarget.Held(slot);
        Chain stored = stack.get(DataComponentRegistry.GAUGE_FILTER.get());
        Chain filter = stored == null ? Chain.EMPTY : stored;
        player.openMenu(new GaugeMenuProvider(target, filter, null), buf -> {
            GaugeTarget.STREAM_CODEC.encode(buf, target);
            Chain.STREAM_CODEC.encode(buf, filter);
        });
    }

    private record GaugeMenuProvider(GaugeTarget target, Chain filter,
                                     @Nullable PrincipleGaugeBlockEntity gauge) implements MenuProvider {
        @Override
        public Component getDisplayName() {
            return Component.translatable("block.principiamagica.principle_gauge");
        }

        @Override
        public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
            return new PrincipleGaugeMenu(containerId, this.target, this.filter, this.gauge);
        }
    }

    public GaugeTarget target() {
        return this.target;
    }

    public Chain filter() {
        return this.filter;
    }

    public void setClientFilter(Chain filter) {
        this.filter = filter;
    }

    public @Nullable PrincipleGaugeBlockEntity gauge() {
        return this.gauge;
    }

    @Override
    public boolean stillValid(Player player) {
        if (this.target instanceof GaugeTarget.Held held) {
            return player.getInventory().getItem(held.slot()).is(ItemRegistry.PRINCIPLE_GAUGE.get());
        }
        if (this.gauge == null) {
            return true;
        }
        GaugeTarget.Placed placed = (GaugeTarget.Placed) this.target;
        return player.level().getBlockEntity(placed.pos()) == this.gauge
                && player.distanceToSqr(Vec3.atCenterOf(placed.pos())) <= MAX_DISTANCE_SQR;
    }

    /**
     * Validates, normalizes, and applies a chain filter requested by the client, then echoes it back.
     */
    public void applyFilter(ServerPlayer player, Chain requested) {
        if (!this.stillValid(player)) {
            return;
        }
        Chain normalized = PrincipleGaugeChain.normalize(requested.links());
        if (!PrincipleGaugeChain.isValid(normalized)) {
            return;
        }

        if (this.target instanceof GaugeTarget.Placed) {
            if (this.gauge == null) {
                return;
            }
            this.gauge.setFilterFromMenu(normalized);
        } else if (this.target instanceof GaugeTarget.Held held) {
            ItemStack stack = player.getInventory().getItem(held.slot());
            if (!stack.is(ItemRegistry.PRINCIPLE_GAUGE.get())) {
                return;
            }
            if (normalized.isEmpty()) {
                stack.remove(DataComponentRegistry.GAUGE_FILTER.get());
            } else {
                stack.set(DataComponentRegistry.GAUGE_FILTER.get(), normalized);
            }
            player.getInventory().setChanged();
            player.level().playSound(null, player.blockPosition(), SoundRegistry.PRINCIPLE_SELECT.get(),
                    SoundSource.PLAYERS, 1.0F, !normalized.isEmpty() ? 1.0F : 0.8F);
        }

        this.filter = normalized;
        Networking.sendTo(player, new MessageSyncGaugeFilter(normalized));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
