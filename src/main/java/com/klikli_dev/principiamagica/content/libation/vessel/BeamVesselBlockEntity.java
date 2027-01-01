// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.vessel;

import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticAim;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticNode;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticalNetwork;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticalTrace;
import com.klikli_dev.principiamagica.content.meridian.optics.SkyLightKind;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * A T2 refinement vessel powered by a directed celestial beam from Meridian Optics (Lustral Basin for Solar,
 * Abzu Basin for Lunar). Open sky alone does not run the basin.
 */
public class BeamVesselBlockEntity extends VesselBlockEntity implements OpticNode {

    public static final float MIN_BEAM_INTENSITY = 0.15F;
    private static final int SURVEY_INTERVAL = 10;
    private static final String BEAM_INTENSITY_KEY = "beam_intensity";
    private static final String DETECTED_SKY_KEY = "detected_sky";
    private static final String BEAMS_KEY = "beams";

    private final SkyLightKind requiredSky;
    private float beamIntensity;
    private SkyLightKind detectedSky = SkyLightKind.NONE;
    private List<OpticalNetwork.BeamSegment> syncedBeams = List.of();
    private int surveyTick;

    public BeamVesselBlockEntity(BlockEntityType<? extends VesselBlockEntity> type, BlockPos pos, BlockState state,
                                 VesselProperties properties, SkyLightKind requiredSky) {
        super(type, pos, state, properties);
        this.requiredSky = requiredSky;
    }

    public SkyLightKind requiredSky() {
        return this.requiredSky;
    }

    public SkyLightKind detectedSky() {
        return this.detectedSky;
    }

    public float beamIntensity() {
        return this.beamIntensity;
    }

    public boolean isBeamPowered() {
        return this.detectedSky == this.requiredSky && this.beamIntensity >= MIN_BEAM_INTENSITY;
    }

    public List<OpticalNetwork.BeamSegment> syncedBeams() {
        return this.syncedBeams;
    }

    @Override
    public Vec3 opticalCenter() {
        return Vec3.atLowerCornerOf(this.worldPosition).add(0.5, 0.75, 0.5);
    }

    @Override
    public OpticAim aim() {
        return OpticAim.DEFAULT;
    }

    @Override
    public void setAim(OpticAim aim) {
    }

    @Override
    public boolean isAimable() {
        return false;
    }

    @Override
    public void onAimClicked(ServerPlayer player, boolean sneaking) {
    }

    public void surveyBeam(Level level) {
        OpticalTrace.BeamReception reception = OpticalTrace.surveyBeamReceiver(level, this.worldPosition, this.requiredSky);
        List<OpticalNetwork.BeamSegment> nextBeams = reception.nearbyDais() ? List.of() : reception.segments();
        boolean changed = reception.sky() != this.detectedSky
                || Math.abs(reception.intensity() - this.beamIntensity) > 1.0E-3F
                || !nextBeams.equals(this.syncedBeams);
        this.detectedSky = reception.sky();
        this.beamIntensity = reception.intensity();
        this.syncedBeams = nextBeams;
        if (changed) {
            this.sync.syncNow();
        }
    }

    @Override
    protected void serverTick(Level level, BlockPos pos, BlockState state) {
        if (++this.surveyTick % SURVEY_INTERVAL == 0) {
            this.surveyBeam(level);
        }
        super.serverTick(level, pos, state);
    }

    @Override
    protected float passRate() {
        if (!this.isBeamPowered()) {
            this.pausePass(this.requiredSky == SkyLightKind.SOLAR
                    ? Outcome.Reason.NO_SOLAR_BEAM
                    : Outcome.Reason.NO_LUNAR_BEAM);
            return 0.0F;
        }
        return Mth.clamp(this.beamIntensity, 0.5F, 1.5F) * this.kilnMultiplier();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.beamIntensity = input.getFloatOr(BEAM_INTENSITY_KEY, 0.0F);
        int skyOrdinal = Math.clamp(input.getIntOr(DETECTED_SKY_KEY, 0), 0, SkyLightKind.values().length - 1);
        this.detectedSky = SkyLightKind.values()[skyOrdinal];
        this.syncedBeams = input.read(BEAMS_KEY, OpticalNetwork.BeamSegment.CODEC.listOf()).orElse(List.of());
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putFloat(BEAM_INTENSITY_KEY, this.beamIntensity);
        output.putInt(DETECTED_SKY_KEY, this.detectedSky.ordinal());
        if (!this.syncedBeams.isEmpty()) {
            output.store(BEAMS_KEY, OpticalNetwork.BeamSegment.CODEC.listOf(), this.syncedBeams);
        }
    }
}
