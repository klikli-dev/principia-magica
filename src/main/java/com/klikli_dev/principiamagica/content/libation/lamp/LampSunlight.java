// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.lamp;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * The sunlight of a tier 2 Glazed Lamp with Ash: undead in range burn as if in daylight, whatever the time of day. It follows the rules of
 * vanilla sun burning, see {@code Mob#burnUndead} and {@code Mob#isSunBurnTick}, except that the lamp is the sun and needs no sky access.
 * <ul>
 *     <li>Only the mobs of the {@code minecraft:burn_in_daylight} tag burn, as in vanilla.</li>
 *     <li>The clock and the dimension do not matter. Vanilla gates sun burning on the {@code monsters_burn} environment attribute, which
 *     the day timeline sets to false from night on, so the lamp does not use it.</li>
 *     <li>A mob in water, rain or powder snow does not burn, as in vanilla.</li>
 *     <li>The chance per tick is the one of full daylight, see {@link #DAYLIGHT_CHANCE_PER_TICK}.</li>
 *     <li>The mob's own sun protection slot takes the sun, see {@link Mob#sunProtectionSlot}: the helmet for most mobs. The protection
 *     takes wear instead of the fire, and breaks as in vanilla, with the break event that plays its sound and particles. Without it the
 *     mob burns for 8 seconds.</li>
 * </ul>
 * The fire is set without an attacker, so a burning mob does not credit a player with a kill, as in vanilla daylight.
 */
public final class LampSunlight {

    /**
     * The radius in blocks of the burning, the same as the kiln range of Ash.
     */
    public static final int RANGE = KilnBoost.RANGE;

    /**
     * The chance per tick that the sun sets a mob on fire in full daylight in vanilla: {@code (1 - 0.4) * 2 / 30}, see {@code Mob#isSunBurnTick}.
     */
    static final float DAYLIGHT_CHANCE_PER_TICK = (1.0F - 0.4F) * 2.0F / 30.0F;

    /**
     * The seconds a mob without a helmet burns for, as vanilla.
     */
    static final int BURN_SECONDS = 8;

    private LampSunlight() {
    }

    /**
     * Rolls the daylight burn of the undead in range, once for the given number of ticks since the last roll.
     *
     * @param interval the ticks since the last roll. The chance is that of the ticks together, so the scan can run less often.
     */
    public static void burn(Level level, BlockPos pos, int interval) {
        float chance = 1.0F - (float) Math.pow(1.0F - DAYLIGHT_CHANCE_PER_TICK, interval);
        RandomSource random = level.getRandom();
        AABB box = new AABB(pos).inflate(RANGE);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, box, mob -> mob.isAlive() && mob.is(EntityTypeTags.BURN_IN_DAYLIGHT))) {
            if (mob.isInWaterOrRain() || mob.isInPowderSnow || mob.wasInPowderSnow) {
                continue;
            }
            if (random.nextFloat() >= chance) {
                continue;
            }
            burn(mob, random);
        }
    }

    /**
     * The sun takes effect on a mob that the roll let burn: the same as {@code Mob#burnUndead} in vanilla.
     */
    private static void burn(Mob mob, RandomSource random) {
        EquipmentSlot slot = mob.sunProtectionSlot();
        ItemStack protection = mob.getItemBySlot(slot);
        if (protection.isEmpty()) {
            mob.igniteForSeconds(BURN_SECONDS);
            return;
        }
        if (!protection.isDamageableItem()) {
            return;
        }

        Item item = protection.getItem();
        protection.setDamageValue(protection.getDamageValue() + random.nextInt(2));
        if (protection.getDamageValue() >= protection.getMaxDamage()) {
            // The break event plays the sound and the particles of the break, the way vanilla does it
            mob.onEquippedItemBroken(item, slot);
            mob.setItemSlot(slot, ItemStack.EMPTY);
        }
    }
}
