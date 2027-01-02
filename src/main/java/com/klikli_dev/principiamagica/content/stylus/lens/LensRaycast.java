// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.lens;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.function.Predicate;

/**
 * Shared raycast helpers for Casting Stylus lenses.
 */
public final class LensRaycast {

    private LensRaycast() {
    }

    public static BlockHitResult clipBlock(ServerLevel level, LivingEntity caster, double range) {
        Vec3 from = caster.getEyePosition();
        Vec3 to = from.add(caster.getLookAngle().scale(range));
        return level.clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, caster));
    }

    public record EntityRayHit(LivingEntity entity, Vec3 location) {
    }

    public static @Nullable EntityRayHit raycastEntity(ServerLevel level, LivingEntity caster, double range,
                                                       double inflate, Predicate<LivingEntity> filter) {
        Vec3 from = caster.getEyePosition();
        Vec3 look = caster.getLookAngle();
        Vec3 to = from.add(look.scale(range));
        BlockHitResult blockHit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        Vec3 clippedEnd = blockHit.getLocation();
        double maxDistSqr = from.distanceToSqr(clippedEnd);

        AABB searchBox = new AABB(from, clippedEnd).inflate(inflate + 0.5);
        LivingEntity best = null;
        Vec3 bestPos = null;
        double bestDistSqr = maxDistSqr;

        for (Entity candidate : level.getEntities(caster, searchBox, e -> e instanceof LivingEntity le && le.isAlive() && filter.test(le))) {
            LivingEntity living = (LivingEntity) candidate;
            AABB box = living.getBoundingBox().inflate(inflate);
            Optional<Vec3> hit = box.clip(from, clippedEnd);
            if (hit.isPresent()) {
                double d = from.distanceToSqr(hit.get());
                if (d < bestDistSqr) {
                    bestDistSqr = d;
                    best = living;
                    bestPos = hit.get();
                }
            }
        }
        return best != null ? new EntityRayHit(best, bestPos) : null;
    }
}
