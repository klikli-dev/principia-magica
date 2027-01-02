// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.lens;

import com.klikli_dev.magicparticleslib.premade.particle.glow.GlowParticleOptions;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusItem;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.klikli_dev.principiamagica.content.stylus.item.StylusVfxKind;
import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Piercing crescent projectile fired by the Lunar mode of the Lens of Searing.
 * Deals moderate AoE magic damage and applies Slowness and Weakness to every living entity it sweeps through.
 */
public class LunarCrescentProjectile extends Projectile {

    public static final float BLADE_RADIUS = 0.56F;
    public static final float ARC_HALF_ANGLE = 1.15F;
    public static final float MIN_SCALE = 0.16F;
    public static final float GROW_DISTANCE = 2.5F;

    private static final int LUNAR_COLOR = StylusLightMode.LUNAR.color();
    private static final int LUNAR_HIGHLIGHT = StylusLightMode.LUNAR.highlightColor();
    private static final double SPEED = 1.35;
    private static final int MAX_AGE_TICKS = 40;

    private float damage = 5.0F;
    private double maxDistance = 16.0;
    private double traveled = 0.0;
    private final Set<Integer> hitEntities = new HashSet<>();

    /**
     * Distance flown in blocks, used by the renderer to grow the blade from the stylus size to full size.
     */
    public double getTraveled() {
        return this.traveled;
    }

    /**
     * Relative blade scale over flight distance: starts small at the stylus ({@link #MIN_SCALE}) and reaches full
     * size ({@code 1.0}) after {@link #GROW_DISTANCE} blocks.
     */
    public static float bladeScale(float traveled) {
        float t = Math.clamp(traveled / GROW_DISTANCE, 0.0F, 1.0F);
        float grow = t * t * (3.0F - 2.0F * t);
        return MIN_SCALE + (1.0F - MIN_SCALE) * grow;
    }

    /**
     * Tip-to-tip width of the rendered crescent blade in blocks at the given flight distance.
     */
    public static float bladeWidth(float traveled) {
        return 2.0F * BLADE_RADIUS * (float) Math.sin(ARC_HALF_ANGLE) * bladeScale(traveled);
    }

    public LunarCrescentProjectile(EntityType<? extends LunarCrescentProjectile> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    public static LunarCrescentProjectile create(ServerLevel level, LivingEntity owner, Vec3 origin, Vec3 direction,
                                                 float damage, double maxDistance) {
        LunarCrescentProjectile projectile = new LunarCrescentProjectile(EntityTypeRegistry.LUNAR_CRESCENT.get(), level);
        projectile.setOwner(owner);
        projectile.setPos(origin);
        projectile.damage = damage;
        projectile.maxDistance = maxDistance;
        Vec3 velocity = direction.normalize().scale(SPEED);
        projectile.setDeltaMovement(velocity);
        projectile.updateRotation();
        return projectile;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 current = this.position();
        Vec3 delta = this.getDeltaMovement();
        Vec3 next = current.add(delta);

        if (this.level() instanceof ServerLevel serverLevel) {
            BlockHitResult blockHit = serverLevel.clip(new ClipContext(
                    current, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (blockHit.getType() == HitResult.Type.BLOCK) {
                if (WardedBlocksData.isWarded(serverLevel, blockHit.getBlockPos())) {
                    WardedBlocksData.onWardStopped(serverLevel, blockHit.getBlockPos(),
                            blockHit.getDirection(), blockHit.getLocation());
                }
                serverLevel.sendParticles(GlowParticleOptions.of(0xFF000000 | LUNAR_HIGHLIGHT).size(0.045F).age(12),
                        blockHit.getLocation().x, blockHit.getLocation().y, blockHit.getLocation().z,
                        10, 0.22, 0.22, 0.22, 0.02);
                serverLevel.sendParticles(GlowParticleOptions.of(0xFF000000 | LUNAR_COLOR).size(0.035F).age(10),
                        blockHit.getLocation().x, blockHit.getLocation().y, blockHit.getLocation().z,
                        8, 0.32, 0.32, 0.32, 0.035);
                this.sendSliceFlash(serverLevel, blockHit.getLocation());
                this.discard();
                return;
            }

            Entity owner = this.getOwner();
            AABB sweep = new AABB(current, next).inflate(1.25, 0.55, 1.25);
            List<LivingEntity> targets = serverLevel.getEntitiesOfClass(LivingEntity.class, sweep, entity -> {
                if (!entity.isAlive() || this.hitEntities.contains(entity.getId())) {
                    return false;
                }
                if (owner != null && entity.getUUID().equals(owner.getUUID())) {
                    return false;
                }
                if (entity instanceof GolemEntity golem && owner != null && owner.getUUID().equals(golem.getOwnerUUID())) {
                    return false;
                }
                return true;
            });

            for (LivingEntity target : targets) {
                this.hitEntities.add(target.getId());
                target.hurtServer(serverLevel, serverLevel.damageSources().indirectMagic(this, owner), this.damage);
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1));
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
                serverLevel.sendParticles(GlowParticleOptions.of(0xFF000000 | LUNAR_HIGHLIGHT).size(0.04F).age(11),
                        target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
                        6, 0.22, 0.28, 0.22, 0.02);
                serverLevel.sendParticles(GlowParticleOptions.of(0xFF000000 | LUNAR_COLOR).size(0.032F).age(9),
                        target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
                        4, 0.3, 0.3, 0.3, 0.03);
                this.sendSliceFlash(serverLevel, target.position().add(0, target.getBbHeight() * 0.5, 0));
            }
        } else if (this.traveled >= 1.2) {
            // Fine small motes shed along the flight line, interspersed with a few brighter glints. Skipping the
            // first block keeps them from filling the screen with large soft blobs right at the stylus lens.
            for (int i = 0; i < 2; i++) {
                double trail = 0.15 + this.random.nextDouble() * 0.45;
                this.level().addParticle(
                        GlowParticleOptions.of(0xFF000000 | (i == 0 ? LUNAR_COLOR : LUNAR_HIGHLIGHT))
                                .size(0.012F + this.random.nextFloat() * 0.012F)
                                .age(7 + this.random.nextInt(4)),
                        current.x - delta.x * trail + (this.random.nextDouble() - 0.5) * 0.28,
                        current.y - delta.y * trail + (this.random.nextDouble() - 0.5) * 0.20,
                        current.z - delta.z * trail + (this.random.nextDouble() - 0.5) * 0.28,
                        0.0, 0.0, 0.0);
            }
        }

        this.setPos(next);
        this.traveled += delta.length();
        this.updateRotation();

        if (this.traveled >= this.maxDistance || this.tickCount >= MAX_AGE_TICKS) {
            this.discard();
        }
    }

    private void sendSliceFlash(ServerLevel level, Vec3 at) {
        if (this.getOwner() instanceof ServerPlayer owner) {
            CastingStylusItem.sendPulse(owner, at, 0.85F, LUNAR_COLOR, 6, StylusVfxKind.SLICE);
        }
    }
}

