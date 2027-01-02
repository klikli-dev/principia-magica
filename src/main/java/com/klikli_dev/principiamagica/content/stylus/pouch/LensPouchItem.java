// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.pouch;

import com.klikli_dev.principiamagica.content.stylus.lens.StylusLensItem;
import com.klikli_dev.principiamagica.content.stylus.lens.StylusLensKind;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Compact leather-and-brass pouch storing up to {@value #SLOTS} Cut Lenses in a single inventory slot.
 * A Casting Stylus reads all lenses from any Lens Pouch (or loose lens item) in the player's inventory.
 * While Auto-Slip is on, picked-up lenses go into the first pouch that has a free slot.
 */
public class LensPouchItem extends Item {

    public static final int SLOTS = 9;

    public LensPouchItem(Properties properties) {
        super(properties);
    }

    /**
     * Reads the stored contents, tolerant of contents saved with another slot count (fewer slots are padded with
     * empty stacks, extra slots beyond {@link #SLOTS} are ignored).
     */
    public static NonNullList<ItemStack> getContents(ItemStack pouch) {
        NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        ItemContainerContents contents = pouch.get(DataComponentRegistry.LENS_POUCH_CONTENTS.get());
        if (contents != null) {
            Iterator<ItemStack> iterator = contents.allItemsCopyStream().iterator();
            int index = 0;
            while (iterator.hasNext() && index < SLOTS) {
                items.set(index++, iterator.next().copy());
            }
        }
        return items;
    }

    public static void setContents(ItemStack pouch, List<ItemStack> items) {
        NonNullList<ItemStack> normalized = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        for (int i = 0; i < Math.min(SLOTS, items.size()); i++) {
            normalized.set(i, items.get(i).copy());
        }
        pouch.set(DataComponentRegistry.LENS_POUCH_CONTENTS.get(), ItemContainerContents.fromItems(normalized));
    }

    public static boolean isAutoSlip(ItemStack pouch) {
        return pouch.getOrDefault(DataComponentRegistry.LENS_POUCH_AUTO_SLIP.get(), true);
    }

    public static void setAutoSlip(ItemStack pouch, boolean autoSlip) {
        pouch.set(DataComponentRegistry.LENS_POUCH_AUTO_SLIP.get(), autoSlip);
    }

    public static boolean hasFreeSlot(ItemStack pouch) {
        return !pouch.isEmpty() && pouch.getItem() instanceof LensPouchItem && getContents(pouch).stream().anyMatch(ItemStack::isEmpty);
    }

    /**
     * Adds one lens to the first free slot of the pouch's contents.
     *
     * @return true if the lens was stored.
     */
    public static boolean addLensToPouch(ItemStack pouch, ItemStack lens) {
        if (pouch.isEmpty() || !(pouch.getItem() instanceof LensPouchItem) || lens.isEmpty()
                || !(lens.getItem() instanceof StylusLensItem)) {
            return false;
        }
        NonNullList<ItemStack> contents = getContents(pouch);
        for (int i = 0; i < SLOTS; i++) {
            if (contents.get(i).isEmpty()) {
                contents.set(i, lens.copyWithCount(1));
                setContents(pouch, contents);
                return true;
            }
        }
        return false;
    }

    /**
     * Puts one lens from a picked-up item entity into the first Auto-Slip pouch with a free slot. Handles a currently
     * open {@link LensPouchMenu} by inserting into its live container, so closing the menu cannot overwrite or lose the
     * inserted lens.
     *
     * @return true if the lens was slipped into a pouch and removed from the item entity.
     */
    public static boolean tryAutoSlip(ServerPlayer player, ItemEntity itemEntity) {
        ItemStack lens = itemEntity.getItem();
        if (lens.isEmpty() || !(lens.getItem() instanceof StylusLensItem)) {
            return false;
        }
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack pouch = inventory.getItem(slot);
            if (!(pouch.getItem() instanceof LensPouchItem) || !isAutoSlip(pouch)) {
                continue;
            }
            boolean inserted;
            if (player.containerMenu instanceof LensPouchMenu menu && menu.pouchSlotIndex() == slot) {
                inserted = menu.insertLens(lens.copyWithCount(1));
            } else {
                inserted = addLensToPouch(pouch, lens.copyWithCount(1));
                if (inserted) {
                    inventory.setChanged();
                }
            }
            if (inserted) {
                ItemStack remaining = lens.copy();
                remaining.shrink(1);
                if (remaining.isEmpty()) {
                    itemEntity.discard();
                } else {
                    itemEntity.setItem(remaining);
                }
                player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS,
                        0.2F, (player.getRandom().nextFloat() - player.getRandom().nextFloat()) * 1.4F + 2.0F);
                return true;
            }
        }
        return false;
    }

    /**
     * Collects all unique lenses available to a player from any Lens Pouch or loose lens item in their inventory,
     * returned in deterministic {@link StylusLensKind} enum order.
     */
    public static List<StylusLensKind> collectAvailableLenses(Player player) {
        Set<StylusLensKind> found = EnumSet.noneOf(StylusLensKind.class);
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            collectFromStack(inventory.getItem(i), found);
        }
        return new ArrayList<>(found);
    }

    private static void collectFromStack(ItemStack stack, Set<StylusLensKind> out) {
        if (stack.isEmpty()) {
            return;
        }
        if (stack.getItem() instanceof StylusLensItem lens) {
            out.add(lens.kind());
            return;
        }
        if (stack.getItem() instanceof LensPouchItem) {
            ItemContainerContents contents = stack.get(DataComponentRegistry.LENS_POUCH_CONTENTS.get());
            if (contents != null) {
                contents.nonEmptyItemCopyStream().forEach(inner -> {
                    if (inner.getItem() instanceof StylusLensItem lens) {
                        out.add(lens.kind());
                    }
                });
            }
        }
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS;
        }
        int pouchSlot = hand == InteractionHand.OFF_HAND
                ? Inventory.SLOT_OFFHAND
                : player.getInventory().getSelectedSlot();
        ItemStack pouch = player.getItemInHand(hand);
        Component title = pouch.getHoverName();
        serverPlayer.openMenu(
                new SimpleMenuProvider((id, inv, p) -> new LensPouchMenu(id, inv, pouchSlot), title),
                buf -> buf.writeVarInt(pouchSlot));
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
                                Consumer<Component> adder, TooltipFlag flag) {
        int count = 0;
        ItemContainerContents contents = stack.get(DataComponentRegistry.LENS_POUCH_CONTENTS.get());
        if (contents != null) {
            count = (int) contents.nonEmptyItemCopyStream()
                    .filter(inner -> inner.getItem() instanceof StylusLensItem)
                    .count();
        }
        adder.accept(Component.translatable("tooltip.principiamagica.lens_pouch.count", count, SLOTS)
                .withStyle(ChatFormatting.GRAY));
        adder.accept(Component.translatable(isAutoSlip(stack)
                ? "tooltip.principiamagica.lens_pouch.auto_slip_on"
                : "tooltip.principiamagica.lens_pouch.auto_slip_off").withStyle(ChatFormatting.GRAY));
    }
}
