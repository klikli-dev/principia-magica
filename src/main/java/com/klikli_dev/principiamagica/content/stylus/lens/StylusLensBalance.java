// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.lens;

import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.item.StylusCollet;
import com.klikli_dev.principiamagica.content.stylus.item.StylusHandle;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;

/**
 * Client-safe tuning of the Casting Stylus lenses: ranges, costs, pulse rates and channel/ray classification.
 * Shared by the server channel logic and the client ray renderer so both agree on what is visible and how far it reaches.
 */
public final class StylusLensBalance {

    public static final double CLEAVING_BASE_RANGE = 8.0;
    public static final double LANCE_BASE_RANGE = 20.0;
    public static final double CRESCENT_BASE_RANGE = 16.0;
    public static final double MENDING_BASE_RANGE = 10.0;

    /**
     * Vanilla mining progress per tick for a block of destroy speed 1 with a correct unenchanted netherite tool
     * ({@code toolSpeed / destroySpeed / 30} from {@code BlockBehaviour.getDestroyProgress}).
     */
    public static final float CLEAVING_BASE_SPEED = ToolMaterial.NETHERITE.speed() / 30.0F;
    public static final int CLEAVING_TICK_COST = 2;
    public static final int CLEAVING_TICK_COST_INTERVAL = 1;
    public static final int CLEAVING_BREAK_COST = 3;

    public static final float LANCE_BASE_DAMAGE = 8.0F;
    public static final int LANCE_BASE_COST = 20;
    public static final int LANCE_BASE_INTERVAL = 16;

    public static final float CRESCENT_BASE_DAMAGE = 5.0F;
    public static final int CRESCENT_BASE_COST = 25;
    public static final int CRESCENT_BASE_INTERVAL = 20;

    public static final int MENDING_VITAL_COST = 6;
    public static final int MENDING_WITHER_COST = 8;
    public static final int MENDING_SELF_HEAL_COST = 8;
    public static final int MENDING_SELF_HEAL_COOLDOWN = 10;
    public static final int MENDING_PULSE_BASE = 8;

    public static final float WITHER_LIVING_DAMAGE = 2.0F;
    public static final float WITHER_UNDEAD_DAMAGE = 4.0F;
    public static final float WITHER_DRAIN_HEAL = 1.0F;
    public static final float VITAL_ALLY_HEAL = 2.0F;
    public static final float VITAL_SELF_HEAL = 1.5F;
    public static final float SELF_HEAL_AMOUNT = 3.0F;

    private StylusLensBalance() {
    }

    /**
     * @return whether the lens holds an uninterrupted channel while right-click is held.
     */
    public static boolean isChanneled(StylusLensKind lens, StylusLightMode mode) {
        return switch (lens) {
            case CLEAVING, SEARING, MENDING -> true;
            default -> false;
        };
    }

    /**
     * @return whether the lens draws a continuous ray from the stylus while channelling. Searing's Lunar Crescent
     * fires projectiles and has no ray.
     */
    public static boolean usesRay(StylusLensKind lens, StylusLightMode mode) {
        return switch (lens) {
            case CLEAVING, MENDING -> true;
            case SEARING -> mode == StylusLightMode.SOLAR;
            default -> false;
        };
    }

    public static double range(ItemStack stylus, StylusLensKind lens, StylusLightMode mode) {
        return baseRange(lens, mode) * CastingStylusData.collet(stylus).rangeMultiplier();
    }

    public static double baseRange(StylusLensKind lens, StylusLightMode mode) {
        return switch (lens) {
            case CLEAVING -> CLEAVING_BASE_RANGE;
            case SEARING -> mode == StylusLightMode.SOLAR ? LANCE_BASE_RANGE : CRESCENT_BASE_RANGE;
            case MENDING -> MENDING_BASE_RANGE;
            default -> 0.0;
        };
    }

    public static double cleavingRange(ItemStack stylus) {
        return CLEAVING_BASE_RANGE * CastingStylusData.collet(stylus).rangeMultiplier();
    }

    public static double lanceRange(ItemStack stylus) {
        return LANCE_BASE_RANGE * CastingStylusData.collet(stylus).rangeMultiplier();
    }

    public static double crescentRange(ItemStack stylus) {
        return CRESCENT_BASE_RANGE * CastingStylusData.collet(stylus).rangeMultiplier();
    }

    public static double mendingRange(ItemStack stylus) {
        return MENDING_BASE_RANGE * CastingStylusData.collet(stylus).rangeMultiplier();
    }

    /**
     * @return the tick interval between two effect pulses of the lens. Searing Solar never fires faster than the
     * vanilla invulnerability window of 10 ticks so every pulse can land.
     */
    public static int pulseInterval(ItemStack stylus, StylusLensKind lens, StylusLightMode mode) {
        StylusCollet collet = CastingStylusData.collet(stylus);
        StylusHandle handle = CastingStylusData.handle(stylus);
        return switch (lens) {
            case CLEAVING -> 1;
            case SEARING -> mode == StylusLightMode.SOLAR
                    ? Math.max(10, handle.scaleCooldown(LANCE_BASE_INTERVAL))
                    : Math.max(1, handle.scaleCooldown(CRESCENT_BASE_INTERVAL));
            case MENDING -> Math.max(4, Math.round(MENDING_PULSE_BASE * handle.castCooldownMultiplier()));
            default -> 1;
        };
    }

    /**
     * Whole Ka required for the first Cleaving mining tick on a fresh channel (before any prepaid fraction exists).
     */
    public static int cleavingFirstTickCost(StylusCollet collet) {
        return (CLEAVING_TICK_COST * Math.round(collet.costMultiplier() * 100.0F) + 99) / 100;
    }

    /**
     * The smallest light amount a single effective action of the lens costs. Used by the renderer to show the weak
     * sputter once the active tank is below what any effect needs.
     */
    public static int minimumEffectCost(ItemStack stylus, StylusLensKind lens, StylusLightMode mode) {
        StylusCollet collet = CastingStylusData.collet(stylus);
        return switch (lens) {
            case CLEAVING -> cleavingFirstTickCost(collet);
            case SEARING -> collet.scaleCost(mode == StylusLightMode.SOLAR ? LANCE_BASE_COST : CRESCENT_BASE_COST);
            case MENDING -> collet.scaleCost(mode == StylusLightMode.SOLAR ? MENDING_VITAL_COST : MENDING_WITHER_COST);
            default -> 1;
        };
    }

    public static boolean isStarved(ItemStack stylus, StylusLensKind lens, StylusLightMode mode, boolean creative) {
        if (creative) {
            return false;
        }
        int light = CastingStylusData.getLight(stylus, mode);
        return light < minimumEffectCost(stylus, lens, mode);
    }

    /**
     * Client-safe check whether a Vital Ray target has anything to mend (missing health, harmful effect or fire).
     */
    public static boolean needsVital(LivingEntity target) {
        if (target.getHealth() < target.getMaxHealth() - 1.0E-4F) {
            return true;
        }
        if (target.isOnFire() || target.getRemainingFireTicks() > 0) {
            return true;
        }
        for (MobEffectInstance instance : target.getActiveEffects()) {
            if (!instance.getEffect().value().isBeneficial()) {
                return true;
            }
        }
        return false;
    }
}
