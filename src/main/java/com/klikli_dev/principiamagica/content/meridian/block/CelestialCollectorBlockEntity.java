// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.block;

import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.libation.lamp.GlazedLampBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticAim;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticHelper;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticNode;
import com.klikli_dev.principiamagica.content.meridian.optics.SkyLightKind;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Captures Sunlight by day or Moonlight by night (or indoor rays from a lit Sunfire / Moonveil Lamp within 3 blocks)
 * and emits an aimed celestial ray along {@link #aim()}.
 */
public class CelestialCollectorBlockEntity extends LibationBlockEntity implements OpticNode {

    private static final int LAMP_SCAN_RADIUS = 3;
    private OpticAim aim = OpticAim.DEFAULT;
    private boolean slipped;

    public CelestialCollectorBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.CELESTIAL_COLLECTOR.get(), pos, state);
    }

    public SkyLightKind currentSkyLight(Level level) {
        if (level.canSeeSky(this.worldPosition.above())) {
            long timeOfDay = Math.floorMod(level.getOverworldClockTime(), 24000L);
            return timeOfDay < 12500L ? SkyLightKind.SOLAR : SkyLightKind.LUNAR;
        }
        // Indoor emitter fallback: Sunfire Lamp (T2 Ash Glazed Lamp) or Moonveil Lamp within 3 blocks.
        for (int dx = -LAMP_SCAN_RADIUS; dx <= LAMP_SCAN_RADIUS; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -LAMP_SCAN_RADIUS; dz <= LAMP_SCAN_RADIUS; dz++) {
                    BlockPos p = this.worldPosition.offset(dx, dy, dz);
                    if (!level.hasChunkAt(p)) {
                        continue;
                    }
                    BlockState state = level.getBlockState(p);
                    if (state.getBlock() instanceof MoonveilLampBlock && state.getValue(BlockStateProperties.LIT)) {
                        return SkyLightKind.LUNAR;
                    }
                    if (level.getBlockEntity(p) instanceof GlazedLampBlockEntity lamp
                            && state.getValue(BlockStateProperties.LIT) && lamp.burnsUndead()) {
                        return SkyLightKind.SOLAR;
                    }
                }
            }
        }
        return SkyLightKind.NONE;
    }

    public float currentIntensity(Level level, SkyLightKind kind) {
        if (kind == SkyLightKind.NONE) {
            return 0.0F;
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
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.aim = input.read("aim", OpticAim.CODEC).orElse(OpticAim.DEFAULT);
        this.slipped = input.getBooleanOr("slipped", false);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("aim", OpticAim.CODEC, this.aim);
        if (this.slipped) {
            output.putBoolean("slipped", true);
        }
    }
}
