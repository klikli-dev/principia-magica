// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.scarab;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import com.klikli_dev.magicparticleslib.premade.particle.glow.GlowParticleOptions;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Spectral golden scarab released by the {@link SeekingScarabItem}. Flies 15-20 blocks toward the
 * nearest unvisited matching ruin, or dives straight down into the ground/ocean surface when close.
 */
public class SeekingScarabEntity extends Entity implements GeoEntity {

    private static final EntityDataAccessor<Integer> DATA_TARGET = SynchedEntityData.defineId(SeekingScarabEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_CLOSE = SynchedEntityData.defineId(SeekingScarabEntity.class, EntityDataSerializers.BOOLEAN);

    private static final RawAnimation FLY_ANIM = RawAnimation.begin().thenLoop("animation.seeking_scarab.fly");
    private static final byte DISSOLVE_EVENT = 10;

    private static final int FAR_MAX_LIFE = 54;
    private static final int CLOSE_MAX_LIFE = 60;
    private static final double FAR_FLIGHT_DISTANCE = 18.0;
    private static final double CLOSE_DIRECT_THRESHOLD = 22.0;
    private static final int GLEAM_COLOR = 0xEEC348;

    private final AnimatableInstanceCache animatableInstanceCache = GeckoLibUtil.createInstanceCache(this);

    private Vec3 startPos = Vec3.ZERO;
    private Vec3 targetPos = Vec3.ZERO;
    private boolean directDive;
    private int life;
    private int maxLife = FAR_MAX_LIFE;

    public SeekingScarabEntity(EntityType<? extends SeekingScarabEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public SeekingScarabEntity(Level level, double x, double y, double z) {
        this(EntityTypeRegistry.SEEKING_SCARAB.get(), level);
        this.setPos(x, y, z);
    }

    public void launch(Vec3 origin, Vec3 destination, ScarabTarget target, boolean close) {
        this.setPos(origin);
        this.startPos = origin;
        this.entityData.set(DATA_TARGET, target.ordinal());
        this.entityData.set(DATA_CLOSE, close);
        this.life = 0;

        Vec3 delta = destination.subtract(origin);
        double horizDist = Math.hypot(delta.x, delta.z);
        Vec3 dir = horizDist > 1.0E-4
                ? new Vec3(delta.x / horizDist, 0.0, delta.z / horizDist)
                : new Vec3(0.0, 0.0, 1.0);

        if (close && horizDist <= CLOSE_DIRECT_THRESHOLD) {
            this.directDive = true;
            this.targetPos = destination;
            this.maxLife = CLOSE_MAX_LIFE;
        } else if (close) {
            this.directDive = false;
            double dist = Math.min(FAR_FLIGHT_DISTANCE, horizDist);
            this.targetPos = new Vec3(origin.x + dir.x * dist, destination.y, origin.z + dir.z * dist);
            this.maxLife = CLOSE_MAX_LIFE;
        } else {
            this.directDive = false;
            this.targetPos = new Vec3(origin.x + dir.x * FAR_FLIGHT_DISTANCE, origin.y + 3.2, origin.z + dir.z * FAR_FLIGHT_DISTANCE);
            this.maxLife = FAR_MAX_LIFE;
        }

        float yaw = (float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG);
        this.setYRot(yaw);
        this.yRotO = yaw;
    }

    public ScarabTarget getTarget() {
        return ScarabTarget.byOrdinal(this.entityData.get(DATA_TARGET));
    }

    public boolean isCloseMode() {
        return this.entityData.get(DATA_CLOSE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
        entityData.define(DATA_TARGET, ScarabTarget.DESERT.ordinal());
        entityData.define(DATA_CLOSE, false);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 prevPos = this.position();

        if (!this.level().isClientSide()) {
            this.life++;
            Vec3 nextPos = this.computePosition(this.life);
            Vec3 velocity = nextPos.subtract(prevPos);
            this.setDeltaMovement(velocity);
            this.updateRotationFromVelocity(velocity);
            this.setPos(nextPos);

            if (this.life >= this.maxLife) {
                this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundRegistry.SCARAB_DISSOLVE.get(), SoundSource.NEUTRAL, 0.7F, 1.0F);
                this.level().broadcastEntityEvent(this, DISSOLVE_EVENT);
                this.discard();
            }
        } else {
            this.spawnTrailParticles(prevPos, this.position());
        }
    }

    private Vec3 computePosition(int tick) {
        float t = Mth.clamp(tick / (float) this.maxLife, 0.0F, 1.0F);

        if (this.isCloseMode()) {
            if (this.directDive) {
                if (t < 0.65F) {
                    float f = t / 0.65F;
                    float ease = 1.0F - (1.0F - f) * (1.0F - f);
                    double x = Mth.lerp(ease, this.startPos.x, this.targetPos.x);
                    double z = Mth.lerp(ease, this.startPos.z, this.targetPos.z);
                    double hoverY = this.targetPos.y + 3.0;
                    double arc = Math.sin(f * Math.PI) * 1.4;
                    double y = Mth.lerp(ease, this.startPos.y, hoverY) + arc;
                    return new Vec3(x, y, z);
                } else {
                    float f = (t - 0.65F) / 0.35F;
                    float dive = f * f;
                    double y = Mth.lerp(dive, this.targetPos.y + 3.0, this.targetPos.y);
                    return new Vec3(this.targetPos.x, y, this.targetPos.z);
                }
            } else {
                if (t < 0.72F) {
                    float f = t / 0.72F;
                    float ease = 1.0F - (1.0F - f) * (1.0F - f);
                    double x = Mth.lerp(ease, this.startPos.x, this.targetPos.x);
                    double z = Mth.lerp(ease, this.startPos.z, this.targetPos.z);
                    double y = Mth.lerp(ease, this.startPos.y, this.startPos.y + 1.5) + Math.sin(tick * 0.25) * 0.1;
                    return new Vec3(x, y, z);
                } else {
                    float f = (t - 0.72F) / 0.28F;
                    float dive = f * f;
                    double y = Mth.lerp(dive, this.startPos.y + 1.5, Math.min(this.startPos.y - 4.0, this.targetPos.y));
                    return new Vec3(this.targetPos.x, y, this.targetPos.z);
                }
            }
        }

        // Far mode: rise off palm in first 10 ticks, then cruise high and level toward the horizon
        float ease = 1.0F - (1.0F - t) * (1.0F - t) * 0.35F;
        double x = Mth.lerp(ease, this.startPos.x, this.targetPos.x);
        double z = Mth.lerp(ease, this.startPos.z, this.targetPos.z);
        float riseT = Mth.clamp(tick / 12.0F, 0.0F, 1.0F);
        float riseEase = 1.0F - (1.0F - riseT) * (1.0F - riseT);
        double y = Mth.lerp(riseEase, this.startPos.y, this.targetPos.y) + Math.sin(tick * 0.25) * 0.12;
        return new Vec3(x, y, z);
    }

    private void updateRotationFromVelocity(Vec3 velocity) {
        double horiz = Math.hypot(velocity.x, velocity.z);
        if (horiz > 1.0E-4 || Math.abs(velocity.y) > 1.0E-4) {
            if (horiz > 1.0E-4) {
                this.setYRot((float) (Mth.atan2(-velocity.x, velocity.z) * Mth.RAD_TO_DEG));
            }
            this.setXRot((float) (-Mth.atan2(velocity.y, Math.max(1.0E-4, horiz)) * Mth.RAD_TO_DEG));
        }
    }

    private void spawnTrailParticles(Vec3 prevPos, Vec3 curPos) {
        int color = blendRibbonColor(this.getTarget().tintColor());
        RandomSource random = this.random;
        for (int i = 0; i < 2; i++) {
            double f = i == 0 ? 0.25 : 0.75;
            double px = Mth.lerp(f, prevPos.x, curPos.x) + (random.nextDouble() - 0.5) * 0.05;
            double py = Mth.lerp(f, prevPos.y, curPos.y) + 0.06 + (random.nextDouble() - 0.5) * 0.05;
            double pz = Mth.lerp(f, prevPos.z, curPos.z) + (random.nextDouble() - 0.5) * 0.05;
            this.level().addParticle(
                    GlowParticleOptions.of(0xFF000000 | color).size(0.055F).age(22),
                    px, py, pz,
                    (random.nextDouble() - 0.5) * 0.006,
                    0.004,
                    (random.nextDouble() - 0.5) * 0.006
            );
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == DISSOLVE_EVENT && this.level().isClientSide()) {
            int color = blendRibbonColor(this.getTarget().tintColor());
            RandomSource random = this.random;
            for (int i = 0; i < 14; i++) {
                double angle = (Math.PI * 2.0 * i) / 14.0 + random.nextDouble() * 0.3;
                double speed = 0.03 + random.nextDouble() * 0.03;
                this.level().addParticle(
                        GlowParticleOptions.of(0xFF000000 | color).size(0.065F).age(18),
                        this.getX(), this.getY() + 0.08, this.getZ(),
                        Math.cos(angle) * speed,
                        0.02 + random.nextDouble() * 0.02,
                        Math.sin(angle) * speed
                );
            }
            return;
        }
        super.handleEntityEvent(id);
    }

    private static int blendRibbonColor(int targetTint) {
        int r = (int) Mth.lerp(0.25F, (GLEAM_COLOR >> 16) & 0xFF, (targetTint >> 16) & 0xFF);
        int g = (int) Mth.lerp(0.25F, (GLEAM_COLOR >> 8) & 0xFF, (targetTint >> 8) & 0xFF);
        int b = (int) Mth.lerp(0.25F, GLEAM_COLOR & 0xFF, targetTint & 0xFF);
        return (r << 16) | (g << 8) | b;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
    }

    @Override
    public boolean isNoGravity() {
        return true;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(DATA_TARGET, input.getIntOr("Target", 0));
        this.entityData.set(DATA_CLOSE, input.getBooleanOr("Close", false));
        this.directDive = input.getBooleanOr("DirectDive", false);
        this.life = input.getIntOr("Life", 0);
        this.maxLife = input.getIntOr("MaxLife", FAR_MAX_LIFE);
        this.startPos = new Vec3(input.getDoubleOr("StartX", this.getX()), input.getDoubleOr("StartY", this.getY()), input.getDoubleOr("StartZ", this.getZ()));
        this.targetPos = new Vec3(input.getDoubleOr("TargetX", this.getX()), input.getDoubleOr("TargetY", this.getY()), input.getDoubleOr("TargetZ", this.getZ()));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("Target", this.entityData.get(DATA_TARGET));
        output.putBoolean("Close", this.entityData.get(DATA_CLOSE));
        output.putBoolean("DirectDive", this.directDive);
        output.putInt("Life", this.life);
        output.putInt("MaxLife", this.maxLife);
        output.putDouble("StartX", this.startPos.x);
        output.putDouble("StartY", this.startPos.y);
        output.putDouble("StartZ", this.startPos.z);
        output.putDouble("TargetX", this.targetPos.x);
        output.putDouble("TargetY", this.targetPos.y);
        output.putDouble("TargetZ", this.targetPos.z);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<SeekingScarabEntity>("fly", 0, test -> test.setAndContinue(FLY_ANIM)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animatableInstanceCache;
    }
}
