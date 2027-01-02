// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.item;

import com.klikli_dev.principiamagica.content.meridian.block.CelestialLampBlockEntity;
import com.klikli_dev.principiamagica.content.stylus.lens.StylusLensItem;
import com.klikli_dev.principiamagica.content.stylus.lens.StylusLensKind;
import com.klikli_dev.principiamagica.content.stylus.pouch.LensPouchItem;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.TriState;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Block interaction suppression and item pickup hooks of the Casting Stylus. Kept in the stylus package so the mundane
 * Copper Stylus is not affected.
 */
public final class CastingStylusEvents {

    private CastingStylusEvents() {
    }

    /**
     * Suppresses the targeted block's own use when the Casting Stylus is casting (a lens is equipped), recharging from a
     * lamp buffer, or sipping from a valid source. Exception: plain right-click on a Travel Anchor opens its edit menu
     * unless the Warding Lens in Lunar mode is active to seal/unseal it.
     */
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof CastingStylusItem)) {
            return;
        }
        boolean isTravelAnchor = event.getLevel().getBlockState(event.getPos()).is(BlockRegistry.TRAVEL_ANCHOR.get());
        boolean wardingLunar = CastingStylusData.activeLens(stack).orElse(null) == StylusLensKind.WARDING
                && CastingStylusData.activeMode(stack) == StylusLightMode.LUNAR;
        if (isTravelAnchor && !event.getEntity().isShiftKeyDown() && !wardingLunar) {
            return;
        }
        boolean suppress = CastingStylusData.activeLens(stack).isPresent()
                || (event.getEntity().isShiftKeyDown()
                        && (event.getLevel().getBlockEntity(event.getPos()) instanceof CelestialLampBlockEntity
                        || CastingStylusRecharge.hasValidSipSource(event.getEntity(), stack, event.getPos())));
        if (suppress) {
            event.setUseBlock(TriState.FALSE);
        }
    }

    /**
     * Picked-up lenses slip into an Auto-Slip Lens Pouch with a free slot instead of taking an inventory slot.
     */
    public static void onItemPickup(ItemEntityPickupEvent.Pre event) {
        if (event.canPickup() == TriState.FALSE || !(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        if (!(event.getItemEntity().getItem().getItem() instanceof StylusLensItem)) {
            return;
        }
        if (LensPouchItem.tryAutoSlip(player, event.getItemEntity())) {
            event.setCanPickup(TriState.FALSE);
        }
    }
}
