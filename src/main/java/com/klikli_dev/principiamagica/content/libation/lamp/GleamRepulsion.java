// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.lamp;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The repulsion of a lit Glazed Lamp with Gleam, like an interdiction torch: hostile mobs in a sphere around the lamp are pushed away
 * from it, horizontally.
 * <p>
 * Hostile means {@link Enemy}, the marker vanilla uses for hostile mobs. It includes the neutral mobs that are hostile by type (endermen,
 * zombified piglins), and excludes mobs that are only angry at a player (wolves, bees, iron golems, piglins that are not {@link Enemy}).
 * Players, tamed pets, golems, villagers and projectiles are never pushed. Mobs with {@link #NOT_REPELLABLE} are immune. A mob that rides
 * a vehicle is not pushed, the vehicle is (if it is hostile itself), and its passengers come along.
 */
public final class GleamRepulsion {

    /**
     * The mobs that the repulsion does not move: bosses and mobs with a boss-like immunity. See the entity type tag of the same name.
     */
    public static final TagKey<EntityType<?>> NOT_REPELLABLE = TagKey.create(Registries.ENTITY_TYPE, PrincipiaMagica.loc("not_repellable"));

    /**
     * The range in blocks with one Gleam, the same as an interdiction torch.
     */
    public static final int RANGE_ONE_GLEAM = 8;
    /**
     * The range in blocks with two or more Gleam.
     */
    public static final int RANGE_TWO_GLEAM = 10;

    /**
     * The outward speed, in blocks per tick, that the lamp holds a hostile mob to across most of its range. Vanilla walking adds the speed
     * of the mob per tick: 0.23 for a zombie, 0.30 for a spider, 0.345 for a baby zombie (0.23 times 1.5, see {@code Zombie}). Pushing to
     * 0.5 beats all of them, and with a Speed I effect a baby zombie walks 0.41, still below it.
     * <p>
     * The push is a floor on the outward speed, so it is also the most the lamp ever gives a mob: nothing is flung faster than this.
     */
    static final double PUSH_SPEED = 0.5;
    /**
     * The width in blocks of the soft edge at the end of the range. Across the inner part the push is {@link #PUSH_SPEED}, and it falls
     * linearly to zero over this last distance, so a mob meets the field gently and settles just inside its edge.
     */
    static final double RAMP = 1.5;
    /**
     * Below this horizontal distance from the lamp the direction of the push is undefined, so a random direction is used.
     */
    private static final double MIN_HORIZONTAL = 1.0E-4;

    private GleamRepulsion() {
    }

    /**
     * @param gleam the Gleam strength of the lamp.
     * @return the range of the repulsion in blocks, 0 without Gleam.
     */
    public static int range(int gleam) {
        if (gleam <= 0) {
            return 0;
        }
        return gleam == 1 ? RANGE_ONE_GLEAM : RANGE_TWO_GLEAM;
    }

    /**
     * The outward speed the lamp holds a mob to, in blocks per tick, at the given distance from the lamp: {@link #PUSH_SPEED} across the
     * inner part of the range, falling linearly to zero over the last {@link #RAMP} blocks.
     *
     * @param distance the distance of the mob from the lamp, in blocks.
     * @param range    the range of the lamp, in blocks.
     */
    public static double targetSpeed(double distance, int range) {
        double edge = (range - distance) / RAMP;
        return PUSH_SPEED * Math.max(0.0, Math.min(1.0, edge));
    }

    /**
     * Holds the hostile mobs within the range of the lamp to the outward speed of {@link #targetSpeed}. A mob already moving outward at
     * least that fast is left alone, and a mob moving inward is turned around. The push is applied horizontally only.
     * <p>
     * Runs every tick while the lamp is lit with Gleam.
     *
     * @param range the range in blocks, from {@link #range}; must be positive.
     */
    public static void push(Level level, BlockPos pos, int range) {
        Vec3 center = Vec3.atCenterOf(pos);
        AABB box = new AABB(center, center).inflate(range);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, box, GleamRepulsion::isRepellable)) {
            Vec3 at = mob.getBoundingBox().getCenter();
            double dx = at.x - center.x;
            double dy = at.y - center.y;
            double dz = at.z - center.z;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (distance >= range) {
                continue;
            }

            double horizontal = Math.sqrt(dx * dx + dz * dz);
            double ux;
            double uz;
            if (horizontal < MIN_HORIZONTAL) {
                double angle = level.getRandom().nextDouble() * Math.PI * 2.0;
                ux = Math.cos(angle);
                uz = Math.sin(angle);
            } else {
                ux = dx / horizontal;
                uz = dz / horizontal;
            }

            double target = targetSpeed(distance, range);
            Vec3 motion = mob.getDeltaMovement();
            double outward = motion.x * ux + motion.z * uz;
            if (outward >= target) {
                continue;
            }
            double add = target - outward;
            // Horizontal only: the push never lifts a mob off the ground
            mob.push(ux * add, 0.0, uz * add);
        }
    }

    /**
     * @return true if the mob can be pushed by a Gleam lamp.
     */
    public static boolean isRepellable(Mob mob) {
        return mob instanceof Enemy && mob.isAlive() && !mob.isPassenger() && !mob.is(NOT_REPELLABLE);
    }
}
