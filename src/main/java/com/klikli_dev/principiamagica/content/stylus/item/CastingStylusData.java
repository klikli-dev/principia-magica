// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.item;

import com.klikli_dev.principiamagica.content.stylus.lens.StylusLensKind;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * Helper for reading, mutating, and upgrading the data components of a Casting Stylus.
 */
public final class CastingStylusData {

    public static final Component NO_LENS = Component.translatable("stylus.principiamagica.no_lens");

    private CastingStylusData() {
    }

    public static ItemStack createStarter() {
        return create(StylusShaft.COPPER, StylusCollet.BRASS, StylusHandle.PITCH);
    }

    public static ItemStack create(StylusShaft shaft, StylusCollet collet, StylusHandle handle) {
        ItemStack stack = new ItemStack(ItemRegistry.CASTING_STYLUS.get());
        stack.set(DataComponentRegistry.STYLUS_SHAFT.get(), shaft);
        stack.set(DataComponentRegistry.STYLUS_COLLET.get(), collet);
        stack.set(DataComponentRegistry.STYLUS_HANDLE.get(), handle);
        stack.set(DataComponentRegistry.STYLUS_MODE.get(), StylusLightMode.SOLAR);
        stack.set(DataComponentRegistry.STYLUS_SOLAR_LIGHT.get(), 0);
        stack.set(DataComponentRegistry.STYLUS_LUNAR_LIGHT.get(), 0);
        return stack;
    }

    public static StylusShaft shaft(ItemStack stack) {
        return stack.getOrDefault(DataComponentRegistry.STYLUS_SHAFT.get(), StylusShaft.COPPER);
    }

    public static StylusCollet collet(ItemStack stack) {
        return stack.getOrDefault(DataComponentRegistry.STYLUS_COLLET.get(), StylusCollet.BRASS);
    }

    public static StylusHandle handle(ItemStack stack) {
        return stack.getOrDefault(DataComponentRegistry.STYLUS_HANDLE.get(), StylusHandle.PITCH);
    }

    public static StylusLightMode activeMode(ItemStack stack) {
        return stack.getOrDefault(DataComponentRegistry.STYLUS_MODE.get(), StylusLightMode.SOLAR);
    }

    public static void setActiveMode(ItemStack stack, StylusLightMode mode) {
        stack.set(DataComponentRegistry.STYLUS_MODE.get(), mode);
    }

    public static int maxLight(ItemStack stack, StylusLightMode mode) {
        return shaft(stack).maxLight(mode);
    }

    public static int solarLight(ItemStack stack) {
        return Math.clamp(stack.getOrDefault(DataComponentRegistry.STYLUS_SOLAR_LIGHT.get(), 0), 0, maxLight(stack, StylusLightMode.SOLAR));
    }

    public static int lunarLight(ItemStack stack) {
        return Math.clamp(stack.getOrDefault(DataComponentRegistry.STYLUS_LUNAR_LIGHT.get(), 0), 0, maxLight(stack, StylusLightMode.LUNAR));
    }

    public static int getLight(ItemStack stack, StylusLightMode mode) {
        return mode == StylusLightMode.SOLAR ? solarLight(stack) : lunarLight(stack);
    }

    public static void setLight(ItemStack stack, StylusLightMode mode, int amount) {
        int clamped = Math.clamp(amount, 0, maxLight(stack, mode));
        if (mode == StylusLightMode.SOLAR) {
            stack.set(DataComponentRegistry.STYLUS_SOLAR_LIGHT.get(), clamped);
        } else {
            stack.set(DataComponentRegistry.STYLUS_LUNAR_LIGHT.get(), clamped);
        }
    }

    public static Optional<StylusLensKind> activeLens(ItemStack stack) {
        return StylusLensKind.byId(stack.get(DataComponentRegistry.STYLUS_ACTIVE_LENS.get()));
    }

    public static void setActiveLens(ItemStack stack, @Nullable StylusLensKind lens) {
        if (lens == null) {
            stack.remove(DataComponentRegistry.STYLUS_ACTIVE_LENS.get());
            return;
        }
        stack.set(DataComponentRegistry.STYLUS_ACTIVE_LENS.get(), lens.id());
    }

    /**
     * Returns whether this stylus can accept additional light of the given kind.
     */
    public static boolean canAccept(ItemStack stack, StylusLightMode kind) {
        return getLight(stack, kind) < maxLight(stack, kind);
    }

    /**
     * Adds up to {@code amount} light of the given kind, returning the actual amount added.
     */
    public static int addLight(ItemStack stack, StylusLightMode kind, int amount) {
        if (amount <= 0 || !canAccept(stack, kind)) {
            return 0;
        }
        int current = getLight(stack, kind);
        int max = maxLight(stack, kind);
        int added = Math.min(amount, max - current);
        if (added <= 0) {
            return 0;
        }
        setLight(stack, kind, current + added);
        return added;
    }

    /**
     * Consumes {@code amount} light of the given kind if available.
     */
    public static boolean consumeLight(ItemStack stack, StylusLightMode kind, int amount) {
        if (amount <= 0) {
            return true;
        }
        int current = getLight(stack, kind);
        if (current < amount) {
            return false;
        }
        setLight(stack, kind, current - amount);
        return true;
    }

    /**
     * Toggles between Solar and Lunar mode.
     */
    public static void toggleMode(ItemStack stack) {
        setActiveMode(stack, activeMode(stack).opposite());
    }

    /**
     * Returns a copy of {@code stylus} with only the slot matching {@code part} replaced, preserving stored light
     * (clamped to the new caps), active mode, active lens, and custom name.
     */
    public static ItemStack applyPartUpgrade(ItemStack stylus, StylusPartItem part) {
        ItemStack copy = stylus.copyWithCount(1);
        StylusLightMode previousMode = activeMode(copy);
        int previousSolar = solarLight(copy);
        int previousLunar = lunarLight(copy);

        switch (part.slot()) {
            case SHAFT -> {
                StylusShaft next = part.shaft();
                if (next != null) {
                    copy.set(DataComponentRegistry.STYLUS_SHAFT.get(), next);
                    copy.set(DataComponentRegistry.STYLUS_SOLAR_LIGHT.get(), Math.min(previousSolar, next.maxLight(StylusLightMode.SOLAR)));
                    copy.set(DataComponentRegistry.STYLUS_LUNAR_LIGHT.get(), Math.min(previousLunar, next.maxLight(StylusLightMode.LUNAR)));
                }
            }
            case COLLET -> {
                StylusCollet next = part.collet();
                if (next != null) {
                    copy.set(DataComponentRegistry.STYLUS_COLLET.get(), next);
                }
            }
            case HANDLE -> {
                StylusHandle next = part.handle();
                if (next != null) {
                    copy.set(DataComponentRegistry.STYLUS_HANDLE.get(), next);
                }
            }
        }
        setActiveMode(copy, previousMode);
        return copy;
    }

    /**
     * @return the Casting Stylus held in either hand of the player, or null if none is held.
     */
    public static @Nullable ItemStack heldStylus(Player player) {
        if (player.getMainHandItem().getItem() instanceof CastingStylusItem) {
            return player.getMainHandItem();
        }
        if (player.getOffhandItem().getItem() instanceof CastingStylusItem) {
            return player.getOffhandItem();
        }
        return null;
    }
}
