// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.vessel;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Operations;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.chain.Outcome.Reason;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.AmountSmoother;
import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.LibationDrain;
import com.klikli_dev.principiamagica.content.libation.LibationTank;
import com.klikli_dev.principiamagica.content.libation.PrincipleSplashOptions;
import com.klikli_dev.principiamagica.content.libation.ProgressTracker;
import com.klikli_dev.principiamagica.content.libation.SyncThrottle;
import com.klikli_dev.principiamagica.content.libation.lamp.KilnBoost;
import com.klikli_dev.principiamagica.content.libation.spout.VesselTapBlock;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * A vessel holds one libation and runs its {@link VesselProperties.Operation} once per pass, then keeps the result as
 * processed. What the vessel is, is defined by its {@link VesselProperties}. Plain storage vessels run no pass at all.
 * <p>
 * A pass runs on the contents of the tank. Its progress advances at a rate of one per tick, or at the light rate for
 * light driven vessels, and completes after {@link #passTime} ticks. The result replaces the contents, and the vessel is
 * processed: it takes no input until its tank is empty. While unprocessed the tank takes identical chains only (see
 * {@link LibationTank}), and any increase of the volume restarts the pass.
 * <p>
 * A separating vessel (Natron Bed) keeps one tank. The byproduct of a pass settles into a {@link DregsJarBlock}
 * directly below the vessel, if there is one, and is lost otherwise.
 */
public class VesselBlockEntity extends LibationBlockEntity implements LibationContainer {

    /**
     * The base pass time in ticks, see {@link #passTime}.
     */
    public static final int BASE_PASS_TIME = 100;
    /**
     * Volume in mB per tick of pass time, see {@link #passTime}.
     */
    public static final int VOLUME_PER_PASS_TICK = 10;

    private static final String BLOCKED_KEY = "blocked";
    private static final String PROCESSED_KEY = "processed";

    protected final SyncThrottle sync = new SyncThrottle(this);
    private final VesselProperties vessel;
    private final LibationTank tank;
    private final LibationDrain drain;
    private final ProgressTracker pass = new ProgressTracker(this.sync);
    /**
     * The kiln boost of the nearby Ash lamps, applied to the pass rate after the light check, see {@link KilnBoost}.
     */
    private final KilnBoost kiln = new KilnBoost();
    /**
     * Client-only: the volume shown, eased towards the synced volume, see {@link #getDisplayedVolume}.
     */
    private final AmountSmoother displayedVolume = new AmountSmoother();
    private boolean processed;
    private @Nullable Reason blocked;
    private int lastVolume;

    public VesselBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, VesselProperties vessel) {
        super(type, pos, state);
        this.vessel = vessel;
        this.tank = this.createTank();
        this.tank.setInputOpen(this::acceptsInput);
        this.tank.setOfferGate(offered -> this.vessel.refusal(offered).isEmpty());
        this.drain = new LibationDrain(this.tank, this.sync);
    }

    /**
     * Creates the tank of the vessel, with the limits of its properties. Called by the constructor, so it must not read the fields of
     * subclasses.
     *
     * @return the tank that holds the libation of the vessel.
     */
    protected LibationTank createTank() {
        return new LibationTank(this.vessel.limits(), this.sync, this::onTankChanged);
    }

    /**
     * Whether the tank takes input right now. A processed vessel takes none until its tank is empty.
     *
     * @return true if the tank takes input.
     */
    protected boolean acceptsInput() {
        return !this.processed;
    }

    /**
     * The duration of a pass in ticks: {@code (BASE + volume / 10) × percent / 100}, rounded up. Light driven passes scale this by their
     * light rate.
     *
     * @param volume  the volume of the libation in mB.
     * @param percent the time of the vessel as a percentage of the base pass time, see {@link VesselProperties#timeFactor()}.
     */
    public static int passTime(int volume, int percent) {
        return Math.ceilDiv((BASE_PASS_TIME + volume / VOLUME_PER_PASS_TICK) * percent, 100);
    }

    public VesselProperties properties() {
        return this.vessel;
    }

    @Override
    public Libation getLibation() {
        return this.tank.libation();
    }

    @Override
    public Optional<Outcome.Reason> refusal(Libation offered) {
        return this.vessel.refusal(offered);
    }

    @Override
    public LibationTank libationTank() {
        return this.tank;
    }

    /**
     * @return true once the pass ran on the contents, until the tank is empty.
     */
    public boolean isProcessed() {
        return this.processed;
    }

    /**
     * @return the reason the pass waits, or null if it runs or there is nothing to run.
     */
    public @Nullable Reason blockedReason() {
        return this.blocked;
    }

    /**
     * @return the progress of the pass in ticks, interpolated for the clients, see {@link ProgressTracker#display}.
     */
    public float getPassProgress(long gameTime, float partialTick) {
        return this.pass.display(gameTime, partialTick);
    }

    /**
     * @return the duration of the pass of the libation in the tank, in ticks.
     */
    public int currentPassTime() {
        return passTime(this.tank.libation().volume(), this.vessel.timeFactor());
    }

    /**
     * @return the light above the vessel, which drives light driven passes.
     */
    public int light() {
        return this.level == null ? 0 : this.level.getMaxLocalRawBrightness(this.worldPosition.above());
    }

    /**
     * Client-only. Eases the volume shown towards the synced volume, so that throttled syncs look smooth.
     *
     * @return the volume in mB to draw, see {@link AmountSmoother}.
     */
    public float getDisplayedVolume(long gameTime, float partialTick) {
        return this.displayedVolume.update(this.getLibation().volume(), gameTime, partialTick);
    }

    /**
     * @return the chain drained last, see {@link LibationDrain#chain()}.
     */
    public Chain getDrainChain() {
        return this.drain.chain();
    }

    @Override
    public int comparatorSignal() {
        return this.tank.comparatorSignal();
    }

    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        registerVessel(event, BlockEntityTypeRegistry.WABET_BASIN.get());
        registerVessel(event, BlockEntityTypeRegistry.STEEPING_JAR.get());
        registerVessel(event, BlockEntityTypeRegistry.ALEMBIC.get());
        registerVessel(event, BlockEntityTypeRegistry.NATRON_BED.get());
        registerVessel(event, BlockEntityTypeRegistry.STORAGE_JAR.get());
        registerVessel(event, BlockEntityTypeRegistry.DREGS_JAR.get());
        registerVessel(event, BlockEntityTypeRegistry.NEMSET_JAR.get());
        registerVessel(event, BlockEntityTypeRegistry.LOTUS_VASE.get());
        registerVessel(event, BlockEntityTypeRegistry.PAPYRUS_VASE.get());
        registerVessel(event, BlockEntityTypeRegistry.SEMA_TABLE.get());
        registerVessel(event, BlockEntityTypeRegistry.LUSTRAL_BASIN.get());
        registerVessel(event, BlockEntityTypeRegistry.ABZU_BASIN.get());
        registerVessel(event, BlockEntityTypeRegistry.FERMENTING_VAT.get());
        registerVessel(event, BlockEntityTypeRegistry.ALABASTER_AMPHORA.get());
        registerVessel(event, BlockEntityTypeRegistry.ALABASTER_LOTUS_VASE.get());
        registerVessel(event, BlockEntityTypeRegistry.ALABASTER_PAPYRUS_VASE.get());
    }

    private static void registerVessel(RegisterCapabilitiesEvent event, BlockEntityType<? extends VesselBlockEntity> type) {
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, type, (vessel, side) -> vessel.libationTank());
    }

    public static void tick(Level level, BlockPos pos, BlockState state, VesselBlockEntity blockEntity) {
        if (level.isClientSide()) {
            return;
        }
        blockEntity.serverTick(level, pos, state);
    }

    /**
     * The server tick of the vessel. Subclasses add their own behaviour before or after it.
     */
    protected void serverTick(Level level, BlockPos pos, BlockState state) {
        // The pass runs first, so the drain sees the reason the contents wait, see drainHold
        this.tickPass();
        this.drain.tick(this, spout -> this.drainHold() == null);
        this.updateLid(level, pos, state);
        this.sync.tick();
    }

    /**
     * Why an open spout holds the libation of the vessel back, see {@link #drainHold}.
     */
    public enum DrainHold {
        /** A pass runs on the contents, or waits with its progress kept. The contents stay until the pass completes. */
        PASS_IN_PROGRESS,
        /** The contents are raw input, not yet processed, and the spout only drains results. */
        AWAITING_RESULT
    }

    /**
     * The gate of the drain. A vessel that runs a pass does not drain while the pass is in progress. Before its result, a processing vessel
     * holds its contents. A finished result drains freely, and so does a vessel without a pass, like storage
     * or a pool. The client evaluates the same gate from the synced state, for the hint of the HUD.
     *
     * @return why the spouts and taps, and a clay phial, hold the libation back, or null if it drains. The natron sponge is also held back by
     * {@link DrainHold#PASS_IN_PROGRESS}, while still pouring out raw input.
     */
    public @Nullable DrainHold drainHold() {
        if (this.vessel.operation() == VesselProperties.Operation.NONE || this.processed) {
            return null;
        }
        if (this.pass.progress() > 0.0F) {
            return DrainHold.PASS_IN_PROGRESS;
        }
        // Contents that can never be processed drain, so no state leaves the vessel stuck
        if (this.blocked != null && VesselProperties.isStuck(this.blocked)) {
            return null;
        }
        return DrainHold.AWAITING_RESULT;
    }

    /**
     * Runs the pass on the contents, or waits with a reason. A processed vessel waits for its tank to empty.
     */
    private void tickPass() {
        if (this.vessel.operation() == VesselProperties.Operation.NONE) {
            return;
        }
        if (this.processed) {
            this.pass.stop();
            this.setBlocked(null);
            if (this.tank.isEmpty()) {
                this.processed = false;
                this.sync.syncNow();
            }
            return;
        }

        Libation input = this.tank.libation();
        if (input.isEmpty()) {
            this.pass.stop();
            this.setBlocked(null);
            return;
        }

        Outcome<PassResult> outcome = this.evaluate(input);
        if (outcome instanceof Outcome.Blocked<PassResult> blockedOutcome) {
            this.pass.stop();
            this.setBlocked(blockedOutcome.reason());
            return;
        }

        int time = passTime(input.volume(), this.vessel.timeFactor());
        float rate = this.passRate();
        if (rate <= 0.0F) {
            // The rate paused the pass and set the reason it waits
            return;
        }
        this.setBlocked(null);
        this.pass.advance(rate, time, this::completePass);
    }

    /**
     * The rate at which the pass advances right now, per tick. A rate of zero or less means the pass waits: the implementation then pauses
     * the pass and sets the reason, see {@link #pausePass}. The default follows the light above a light driven vessel, and the kiln boost.
     *
     * @return the rate of the pass.
     */
    protected float passRate() {
        if (this.vessel.lightDriven()) {
            int light = this.light();
            if (light < VesselProperties.MIN_LIGHT) {
                this.pausePass(Outcome.Reason.TOO_DARK);
                return 0.0F;
            }
            return light / (float) VesselProperties.FULL_LIGHT * this.kilnMultiplier();
        }
        return this.kilnMultiplier();
    }

    /**
     * @return the speed multiplier of the Ash lamps nearby, see {@link KilnBoost}.
     */
    protected float kilnMultiplier() {
        return this.kiln.multiplier(this.level, this.worldPosition);
    }

    /**
     * Pauses the pass with its progress kept, and says why it waits.
     */
    protected void pausePass(Outcome.Reason reason) {
        this.pass.pause();
        this.setBlocked(reason);
    }

    /**
     * @return true while a pass runs on contents that are not processed yet.
     */
    protected boolean isPassActive() {
        return this.pass.progress() > 0.0F && !this.processed;
    }

    /**
     * Called when a pass completed, with the libation that the vessel now holds. Does nothing by default.
     */
    protected void onPassCompleted(Libation result) {
    }

    /**
     * Completes the pass: the result replaces the contents and the vessel is processed. Runs as the completion of the progress.
     */
    private void completePass() {
        Outcome<PassResult> outcome = this.evaluate(this.tank.libation());
        if (!(outcome instanceof Outcome.Ok<PassResult> ok)) {
            return;
        }
        this.tank.set(ok.value().main());
        this.settleByproduct(ok.value().byproduct());
        this.processed = true;
        this.level.playSound(null, this.worldPosition, SoundRegistry.VESSEL_CURE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        this.sync.syncNow();
        this.onPassCompleted(ok.value().main());
    }

    /**
     * Hands the byproduct of a pass to the dregs jar below, if there is one. The jar takes it Ka-exact, like any libation poured into it:
     * into an empty jar or one with the identical chain, up to its capacity. What does not fit is lost, and dissipates with a small splash.
     */
    private void settleByproduct(Libation byproduct) {
        if (byproduct.isEmpty()) {
            return;
        }
        Libation settled = Libation.EMPTY;
        if (this.level.getBlockEntity(this.worldPosition.below()) instanceof VesselBlockEntity jar
                && jar.properties().equals(VesselProperties.DREGS_JAR)) {
            settled = jar.libationTank().fill(byproduct, false);
        }
        if (settled.ka() >= byproduct.ka() || !(this.level instanceof ServerLevel serverLevel)) {
            return;
        }
        serverLevel.playSound(null, this.worldPosition, SoundRegistry.NATRON_SPONGE_BLOT.get(), SoundSource.BLOCKS, 0.4F, 1.0F);
        serverLevel.sendParticles(new PrincipleSplashOptions(byproduct.chain().representativeColor()),
                this.worldPosition.getX() + 0.5, this.worldPosition.getY() + 0.85, this.worldPosition.getZ() + 0.5,
                4, 0.2, 0.1, 0.2, 0.05);
    }

    /**
     * Evaluates the operation of the vessel on the libation without changing anything.
     */
    private Outcome<PassResult> evaluate(Libation input) {
        VesselLimits limits = this.tank.limits();
        return switch (this.vessel.operation()) {
            case NONE -> new Outcome.Blocked<PassResult>(Outcome.Reason.EMPTY);
            case UNION_LIGHT -> single(Operations.union(input, Principle.Polarity.LIGHT, limits));
            case UNION_DARK -> single(Operations.union(input, Principle.Polarity.DARK, limits));
            case EXALTED_UNION_LIGHT -> single(Operations.exaltedUnion(input, Principle.Polarity.LIGHT, limits));
            case EXALTED_UNION_DARK -> single(Operations.exaltedUnion(input, Principle.Polarity.DARK, limits));
            case FERMENTATION -> single(Operations.ferment(input, limits));
            case DISTILLATION -> single(Operations.distill(input, limits));
            case PURIFICATION -> split(Operations.purify(input, limits));
        };
    }

    private static Outcome<PassResult> single(Outcome<Libation> outcome) {
        return switch (outcome) {
            case Outcome.Ok<Libation> ok -> new Outcome.Ok<PassResult>(new PassResult(ok.value(), Libation.EMPTY));
            case Outcome.Blocked<Libation> blocked -> new Outcome.Blocked<PassResult>(blocked.reason());
        };
    }

    private static Outcome<PassResult> split(Outcome<Operations.Split> outcome) {
        return switch (outcome) {
            case Outcome.Ok<Operations.Split> ok ->
                    new Outcome.Ok<PassResult>(new PassResult(ok.value().main(), ok.value().byproduct()));
            case Outcome.Blocked<Operations.Split> blocked -> new Outcome.Blocked<PassResult>(blocked.reason());
        };
    }

    /**
     * The libation left in the tank after a pass, and the byproduct that the pass split off.
     */
    private record PassResult(Libation main, Libation byproduct) {
    }

    /**
     * The steeping jar closes its lid while a pass runs, and opens it again when the pass waits or completes.
     */
    private void updateLid(Level level, BlockPos pos, BlockState state) {
        if (!state.hasProperty(SteepingJarBlock.LIDDED)) {
            return;
        }
        boolean lidded = this.pass.progress() > 0.0F && !this.processed;
        if (state.getValue(SteepingJarBlock.LIDDED) != lidded) {
            level.setBlock(pos, state.setValue(SteepingJarBlock.LIDDED, lidded), Block.UPDATE_ALL);
            level.playSound(null, pos, lidded ? SoundRegistry.STEEPING_JAR_LID_CLOSE.get() : SoundRegistry.STEEPING_JAR_LID_OPEN.get(),
                    SoundSource.BLOCKS, 1.0F, 1.0F);
        }
    }

    protected void setBlocked(@Nullable Reason reason) {
        if (this.blocked != reason) {
            this.blocked = reason;
            this.sync.syncNow();
        }
    }

    /**
     * A committed change of the tank. A rise of the volume restarts the pass, the pass runs on the new volume.
     */
    private void onTankChanged() {
        int volume = this.tank.libation().volume();
        if (volume > this.lastVolume) {
            this.pass.restart();
        }
        this.lastVolume = volume;
    }

    /**
     * Restores the libation, and whether the pass ran on it, that a broken vessel kept in its item.
     */
    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        this.tank.set(components.getOrDefault(DataComponentRegistry.STORED_LIBATION.get(), Libation.EMPTY));
        VesselPass pass = components.get(DataComponentRegistry.STORED_PASS.get());
        if (pass != null) {
            this.processed = pass.processed();
            this.lastVolume = this.tank.libation().volume();
        }
    }

    /**
     * Keeps the libation, and whether the pass ran on it, so a broken vessel does not lose them.
     */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        if (!this.tank.isEmpty()) {
            components.set(DataComponentRegistry.STORED_LIBATION.get(), this.tank.libation());
        }
        VesselPass pass = new VesselPass(this.processed);
        if (!pass.isDefault()) {
            components.set(DataComponentRegistry.STORED_PASS.get(), pass);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.tank.deserialize(input.childOrEmpty("libation"));
        this.drain.load(input);
        this.pass.load(input);
        this.processed = input.getBooleanOr(PROCESSED_KEY, false);
        this.blocked = reasonOf(input.getStringOr(BLOCKED_KEY, ""));
        this.lastVolume = this.tank.libation().volume();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.tank.serialize(output.child("libation"));
        this.drain.save(output);
        this.pass.save(output, this.level != null ? this.level.getGameTime() : 0L);
        output.putBoolean(PROCESSED_KEY, this.processed);
        if (this.blocked != null) {
            output.putString(BLOCKED_KEY, this.blocked.name());
        }
    }

    private static @Nullable Reason reasonOf(String name) {
        for (Outcome.Reason reason : Outcome.Reason.values()) {
            if (reason.name().equals(name)) {
                return reason;
            }
        }
        return null;
    }
}
