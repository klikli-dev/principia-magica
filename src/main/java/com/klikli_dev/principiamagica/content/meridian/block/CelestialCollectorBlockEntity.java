// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.block;

import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticAim;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticHelper;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticNode;
import com.klikli_dev.principiamagica.content.meridian.optics.SkyLightKind;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Captures a ray from the nearest lit Sunfire or Moonveil Lamp within 3 blocks horizontally and 2 vertically
 * (taking priority over natural sky light), or otherwise Sunlight by day and Moonlight by night, and emits an
 * aimed celestial ray along {@link #aim()}.
 */
public class CelestialCollectorBlockEntity extends LibationBlockEntity implements OpticNode {

    private OpticAim aim = OpticAim.DEFAULT;
    private boolean slipped;
    private SkyLightKind cachedLampSky = SkyLightKind.NONE;
    private @Nullable BlockPos cachedLampPos;
    private boolean lampCacheDirty = true;

    public CelestialCollectorBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.CELESTIAL_COLLECTOR.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel serverLevel) {
            CelestialCollectorIndex.get(serverLevel).register(this.worldPosition);
            this.lampCacheDirty = true;
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this.level instanceof ServerLevel serverLevel) {
            CelestialCollectorIndex.get(serverLevel).unregister(this.worldPosition);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (this.level instanceof ServerLevel serverLevel) {
            CelestialCollectorIndex.get(serverLevel).unregister(this.worldPosition);
        }
    }

    public void invalidateLampCache() {
        this.lampCacheDirty = true;
    }

    public void refreshLampSky(ServerLevel level) {
        SkyLightKind previous = this.cachedLampSky;
        this.scanAndUpdateCache(level);
        if (this.cachedLampSky != previous) {
            LibationUtils.sync(this);
        }
    }

    private void scanAndUpdateCache(ServerLevel level) {
        int radius = CelestialCollectorIndex.LAMP_SCAN_RADIUS;
        int vertical = CelestialCollectorIndex.LAMP_SCAN_VERTICAL;
        int bestDistSq = Integer.MAX_VALUE;
        SkyLightKind bestKind = SkyLightKind.NONE;
        BlockPos bestPos = null;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int ox = this.worldPosition.getX();
        int oy = this.worldPosition.getY();
        int oz = this.worldPosition.getZ();

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -vertical; dy <= vertical; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    cursor.set(ox + dx, oy + dy, oz + dz);
                    if (!level.hasChunkAt(cursor)) {
                        continue;
                    }
                    SkyLightKind kind = lampKindAt(level.getBlockState(cursor));
                    if (kind == SkyLightKind.NONE) {
                        continue;
                    }
                    int distSq = dx * dx + dy * dy + dz * dz;
                    if (distSq < bestDistSq) {
                        bestDistSq = distSq;
                        bestKind = kind;
                        bestPos = cursor.immutable();
                    }
                }
            }
        }
        this.cachedLampSky = bestKind;
        this.cachedLampPos = bestPos;
        this.lampCacheDirty = false;
    }

    private static SkyLightKind lampKindAt(BlockState state) {
        if (state.getBlock() instanceof MoonveilLampBlock && state.getValue(BlockStateProperties.LIT)) {
            return SkyLightKind.LUNAR;
        }
        if (state.getBlock() instanceof SunfireLampBlock && state.getValue(BlockStateProperties.LIT)) {
            return SkyLightKind.SOLAR;
        }
        return SkyLightKind.NONE;
    }

    public SkyLightKind lampSkyLight(Level level) {
        if (level.isClientSide()) {
            return this.cachedLampSky;
        }
        if (level instanceof ServerLevel serverLevel) {
            if (this.lampCacheDirty) {
                this.refreshLampSky(serverLevel);
            } else if (this.cachedLampPos != null) {
                boolean valid = serverLevel.hasChunkAt(this.cachedLampPos)
                        && lampKindAt(serverLevel.getBlockState(this.cachedLampPos)) == this.cachedLampSky;
                if (!valid) {
                    this.refreshLampSky(serverLevel);
                }
            }
        }
        return this.cachedLampSky;
    }

    public SkyLightKind currentSkyLight(Level level) {
        SkyLightKind lamp = this.lampSkyLight(level);
        if (lamp != SkyLightKind.NONE) {
            return lamp;
        }
        if (level.canSeeSky(this.worldPosition.above())) {
            long timeOfDay = Math.floorMod(level.getOverworldClockTime(), 24000L);
            return timeOfDay < 12500L ? SkyLightKind.SOLAR : SkyLightKind.LUNAR;
        }
        return SkyLightKind.NONE;
    }

    public float currentIntensity(Level level, SkyLightKind kind) {
        if (kind == SkyLightKind.NONE) {
            return 0.0F;
        }
        if (this.lampSkyLight(level) != SkyLightKind.NONE) {
            return kind == SkyLightKind.SOLAR ? 0.80F : 0.65F;
        }
        if (level.canSeeSky(this.worldPosition.above())) {
            if (kind == SkyLightKind.SOLAR) {
                return level.isRaining() ? 0.70F : 1.0F;
            }
            long day = Math.floorDiv(level.getOverworldClockTime(), 24000L);
            boolean fullMoon = Math.floorMod(day, 8L) == 0L;
            return fullMoon ? 0.85F : 0.65F;
        }
        return kind == SkyLightKind.SOLAR ? 0.80F : 0.65F;
    }

    @Override
    public Vec3 opticalCenter() {
        return Vec3.atLowerCornerOf(this.worldPosition).add(0.5, 0.85, 0.5);
    }

    @Override
    public OpticAim aim() {
        return this.aim;
    }

    @Override
    public void setAim(OpticAim aim) {
        this.aim = aim;
        LibationUtils.sync(this);
    }

    @Override
    public boolean isSlipped() {
        return this.slipped;
    }

    @Override
    public void setSlipped(boolean slipped) {
        this.slipped = slipped;
        LibationUtils.sync(this);
    }

    @Override
    public void onAimClicked(ServerPlayer player, boolean sneaking) {
        if (this.level != null) {
            OpticHelper.handleAimClick(this.level, this.worldPosition, this, player, sneaking);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        if (this.level instanceof ServerLevel serverLevel && this.lampCacheDirty) {
            this.scanAndUpdateCache(serverLevel);
        }
        return super.getUpdateTag(registries);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.aim = input.read("aim", OpticAim.CODEC).orElse(OpticAim.DEFAULT);
        this.slipped = input.getBooleanOr("slipped", false);
        this.cachedLampSky = input.read("lamp_sky", SkyLightKind.CODEC).orElse(SkyLightKind.NONE);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("aim", OpticAim.CODEC, this.aim);
        if (this.slipped) {
            output.putBoolean("slipped", true);
        }
        if (this.cachedLampSky != SkyLightKind.NONE) {
            output.store("lamp_sky", SkyLightKind.CODEC, this.cachedLampSky);
        }
    }
}
