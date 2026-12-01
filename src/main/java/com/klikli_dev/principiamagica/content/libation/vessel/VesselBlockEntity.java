// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.vessel;

import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Operations;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.chain.Outcome.Reason;
import com.klikli_dev.principiamagica.content.chain.Technique;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.AmountSmoother;
import com.klikli_dev.principiamagica.content.libation.ExtractOnlyResourceHandler;
import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.LibationDrain;
import com.klikli_dev.principiamagica.content.libation.LibationTank;
import com.klikli_dev.principiamagica.content.libation.ProgressTracker;
import com.klikli_dev.principiamagica.content.libation.SyncThrottle;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * A vessel holds one libation and runs its {@link VesselProperties.Operation} once per pass, then keeps the result as
 * processed. What the vessel is, is defined by its {@link VesselProperties}. Plain storage vessels run no pass at all.
 * <p>
 * A pass runs on the contents of the tank. Its progress advances at a rate of one per tick, or at the light rate for
 * light driven vessels, and completes after {@link #passTime} ticks. The result replaces the contents, and the vessel is
 * processed: it takes no input until both its tank and its byproduct tank are empty. While unprocessed the tank takes
 * identical chains only (see {@link LibationTank}), and any increase of the volume restarts the pass.
 * <p>
 * The Natron Bed also holds a byproduct, which is exposed to the fluid capability from below and only gives out once the
 * main tank is empty.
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
    private static final String TECHNIQUE_KEY = "technique";
    private static final String FILTER_KEY = "filter";
    private static final Codec<Holder<Principle>> PRINCIPLE_CODEC = PrincipiaMagicaRegistries.PRINCIPLE.holderByNameCodec();

    private final SyncThrottle sync = new SyncThrottle(this);
    private final VesselProperties vessel;
    private final LibationTank tank;
    private final LibationTank byproduct;
    private final ResourceHandler<FluidResource> byproductOutput;
    private final LibationDrain drain;
    private final LibationDrain byproductDrain;
    private final ProgressTracker pass = new ProgressTracker(this.sync);
    /**
     * Client-only: the volume shown, eased towards the synced volume, see {@link #getDisplayedVolume}.
     */
    private final AmountSmoother displayedVolume = new AmountSmoother();
    private boolean processed;
    private @Nullable Reason blocked;
    private int lastVolume;
    /**
     * The technique the pass runs, cycled with the copper stylus. Always one of {@link VesselProperties#techniques()}.
     */
    private Technique technique = Technique.STANDARD;
    /**
     * The filter principle of the Directed technique, set from an item in the off hand. Null if none is set.
     */
    private @Nullable Holder<Principle> filter;

    public VesselBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, VesselProperties vessel) {
        super(type, pos, state);
        this.vessel = vessel;
        this.tank = new LibationTank(VesselLimits.T1, this.sync, this::onTankChanged);
        this.tank.setInputOpen(() -> !this.processed);
        this.byproduct = new LibationTank(VesselLimits.T1, this.sync);
        this.byproductOutput = new ByproductOutput(this.byproduct, this.tank);
        this.drain = new LibationDrain(this.tank, this.sync);
        this.byproductDrain = new LibationDrain(this.byproduct, this.sync, true, this::byproductOpen);
    }

    /**
     * @return the technique the pass runs.
     */
    public Technique technique() {
        return this.technique;
    }

    /**
     * @return the filter principle of the Directed technique, empty if none is set.
     */
    public Optional<Holder<Principle>> filter() {
        return Optional.ofNullable(this.filter);
    }

    /**
     * Sets the technique. A change restarts the pass progress; the processed flag stays.
     *
     * @return whether the technique changed.
     */
    public boolean setTechnique(Technique technique) {
        if (this.technique == technique || !this.vessel.techniques().contains(technique)) {
            return false;
        }
        this.technique = technique;
        this.pass.restart();
        this.sync.syncNow();
        return true;
    }

    /**
     * Cycles to the next technique of the vessel, see {@link Technique#next}.
     *
     * @return the technique after the change.
     */
    public Technique cycleTechnique() {
        this.setTechnique(this.technique.next(this.vessel.techniques()));
        return this.technique;
    }

    /**
     * Sets the filter of the Directed technique. The pass restarts, as the filter changes what it unites.
     *
     * @param principle the principle to filter for, or null to clear it.
     */
    public void setFilter(@Nullable Holder<Principle> principle) {
        this.filter = principle;
        this.pass.restart();
        this.sync.syncNow();
    }

    /**
     * The byproduct leaves through a byproduct tap, and a Natron Bed releases it only once its main tank is empty.
     */
    private boolean byproductOpen() {
        return this.vessel.operation() != VesselProperties.Operation.PURIFICATION || this.tank.isEmpty();
    }

    /**
     * The duration of a pass in ticks: {@code (BASE + volume / 10) * factor}. Light driven passes scale this by their light rate.
     *
     * @param volume the volume of the libation in mB.
     * @param factor the time factor of the vessel.
     */
    public static int passTime(int volume, int factor) {
        return (BASE_PASS_TIME + volume / VOLUME_PER_PASS_TICK) * factor;
    }

    public VesselProperties properties() {
        return this.vessel;
    }

    @Override
    public Libation getLibation() {
        return this.tank.libation();
    }

    @Override
    public LibationTank libationTank() {
        return this.tank;
    }

    /**
     * @return the libation of the byproduct tank, only used by the Natron Bed. {@link Libation#EMPTY} for other vessels.
     */
    public Libation getByproduct() {
        return this.byproduct.libation();
    }

    /**
     * Empties both tanks, for the Natron Sponge, which discards the whole Natron Bed. Used from any face, as the bottom face only
     * exposes the byproduct and cannot pour out the main tank.
     */
    public void discardBed() {
        this.tank.set(Libation.EMPTY);
        this.byproduct.set(Libation.EMPTY);
        this.sync.syncNow();
    }

    /**
     * @return true once the pass ran on the contents, until both tanks are empty.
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
     * @return the colour of the chain drained last, see {@link LibationDrain#color()}.
     */
    public int getDrainColor() {
        return this.drain.color();
    }

    /**
     * @return the colour of the byproduct drained last through a byproduct tap, kept after the byproduct tank empties.
     */
    public int getByproductDrainColor() {
        return this.byproductDrain.color();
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
    }

    private static void registerVessel(RegisterCapabilitiesEvent event, BlockEntityType<VesselBlockEntity> type) {
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, type, (vessel, side) -> vessel.fluidFor(side));
    }

    /**
     * The main tank is exposed on every side. The byproduct of a Natron Bed is exposed from below only.
     */
    private ResourceHandler<FluidResource> fluidFor(@Nullable Direction side) {
        if (this.byproductFace(side)) {
            return this.byproductOutput;
        }
        return this.tank;
    }

    private boolean byproductFace(@Nullable Direction side) {
        return side == Direction.DOWN && this.vessel.operation() == VesselProperties.Operation.PURIFICATION;
    }

    /**
     * The main tank on every face, except the byproduct face of a Natron Bed, which exposes no tank: its byproduct goes through the capability.
     */
    @Override
    public @Nullable LibationTank tankFor(@Nullable Direction side) {
        return this.byproductFace(side) ? null : this.tank;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, VesselBlockEntity blockEntity) {
        if (level.isClientSide()) {
            return;
        }
        blockEntity.drain.tick(blockEntity);
        blockEntity.byproductDrain.tick(blockEntity);
        blockEntity.tickPass();
        blockEntity.updateLid(level, pos, state);
        blockEntity.sync.tick();
    }

    /**
     * Runs the pass on the contents, or waits with a reason. A processed vessel waits for it to empty.
     */
    private void tickPass() {
        if (this.vessel.operation() == VesselProperties.Operation.NONE) {
            return;
        }
        if (this.processed) {
            this.pass.stop();
            this.setBlocked(null);
            if (this.tank.isEmpty() && this.byproduct.isEmpty()) {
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
        if (this.vessel.lightDriven()) {
            int light = this.light();
            if (light < VesselProperties.MIN_LIGHT) {
                this.pass.pause();
                this.setBlocked(Outcome.Reason.TOO_DARK);
                return;
            }
            this.setBlocked(null);
            this.pass.advance(light / (float) VesselProperties.FULL_LIGHT, time, this::completePass);
            return;
        }

        this.setBlocked(null);
        this.pass.advance(1.0F, time, this::completePass);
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
        this.byproduct.set(ok.value().byproduct());
        this.processed = true;
        this.level.playSound(null, this.worldPosition, SoundRegistry.VESSEL_CURE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        this.sync.syncNow();
    }

    /**
     * Evaluates the operation of the vessel on the libation without changing anything.
     */
    private Outcome<PassResult> evaluate(Libation input) {
        VesselLimits limits = this.tank.limits();
        return switch (this.vessel.operation()) {
            case NONE -> new Outcome.Blocked<PassResult>(Outcome.Reason.EMPTY);
            case UNION_LIGHT -> union(input, Principle.Polarity.LIGHT, limits);
            case UNION_DARK -> union(input, Principle.Polarity.DARK, limits);
            case DISTILLATION -> single(this.technique == Technique.REVERSE
                    ? Operations.reverse(input, limits)
                    : Operations.distill(input, limits));
            case PURIFICATION -> split(Operations.purify(input, limits));
        };
    }

    /**
     * The union of the Wabet Basin and the Steeping Jar, run as its technique: standard, directed by the filter or balanced.
     */
    private Outcome<PassResult> union(Libation input, Principle.Polarity polarity, VesselLimits limits) {
        return switch (this.technique) {
            case DIRECTED -> single(Operations.directed(input, polarity, this.filter, limits));
            case BALANCED -> split(Operations.balanced(input, polarity, limits));
            default -> single(Operations.union(input, polarity, limits));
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
     * The libation left in the main tank and in the byproduct tank after a pass.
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

    private void setBlocked(@Nullable Reason reason) {
        if (this.blocked != reason) {
            this.blocked = reason;
            this.sync.syncNow();
        }
    }

    /**
     * A committed change of the main tank. A rise of the volume restarts the pass, the pass runs on the new volume.
     */
    private void onTankChanged() {
        int volume = this.tank.libation().volume();
        if (volume > this.lastVolume) {
            this.pass.restart();
        }
        this.lastVolume = volume;
    }

    /**
     * Restores the libation, and the pass state (processed, byproduct) that a broken vessel kept in its item.
     */
    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        this.tank.set(components.getOrDefault(DataComponentRegistry.STORED_LIBATION.get(), Libation.EMPTY));
        VesselPass pass = components.get(DataComponentRegistry.STORED_PASS.get());
        if (pass != null) {
            this.byproduct.set(pass.byproduct());
            this.processed = pass.processed();
            this.technique = pass.technique();
            this.filter = pass.filter().orElse(null);
            this.lastVolume = this.tank.libation().volume();
        }
    }

    /**
     * Keeps the libation, and the pass state, the technique and the filter when they are not the defaults, so a broken vessel does
     * not lose them.
     */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        if (!this.tank.isEmpty()) {
            components.set(DataComponentRegistry.STORED_LIBATION.get(), this.tank.libation());
        }
        VesselPass pass = new VesselPass(this.processed, this.byproduct.libation(), this.technique, this.filter());
        if (!pass.isDefault()) {
            components.set(DataComponentRegistry.STORED_PASS.get(), pass);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.tank.deserialize(input.childOrEmpty("libation"));
        this.byproduct.deserialize(input.childOrEmpty("byproduct"));
        this.drain.load(input);
        this.byproductDrain.load(input);
        this.pass.load(input);
        this.processed = input.getBooleanOr(PROCESSED_KEY, false);
        this.blocked = reasonOf(input.getStringOr(BLOCKED_KEY, ""));
        this.technique = techniqueOf(input.getStringOr(TECHNIQUE_KEY, ""));
        this.filter = input.read(FILTER_KEY, PRINCIPLE_CODEC).orElse(null);
        this.lastVolume = this.tank.libation().volume();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.tank.serialize(output.child("libation"));
        this.byproduct.serialize(output.child("byproduct"));
        this.drain.save(output);
        this.byproductDrain.save(output);
        this.pass.save(output, this.level != null ? this.level.getGameTime() : 0L);
        output.putBoolean(PROCESSED_KEY, this.processed);
        output.putString(TECHNIQUE_KEY, this.technique.name());
        if (this.filter != null) {
            output.store(FILTER_KEY, PRINCIPLE_CODEC, this.filter);
        }
        if (this.blocked != null) {
            output.putString(BLOCKED_KEY, this.blocked.name());
        }
    }

    /**
     * @return the technique with the given name, the standard technique if the name is unknown.
     */
    private static Technique techniqueOf(String name) {
        for (Technique technique : Technique.values()) {
            if (technique.name().equals(name)) {
                return technique;
            }
        }
        return Technique.STANDARD;
    }

    private static @Nullable Reason reasonOf(String name) {
        for (Outcome.Reason reason : Outcome.Reason.values()) {
            if (reason.name().equals(name)) {
                return reason;
            }
        }
        return null;
    }

    /**
     * The fluid view of the byproduct of a Natron Bed: it gives out only once the main tank is empty, and takes no input.
     */
    private static final class ByproductOutput extends ExtractOnlyResourceHandler<FluidResource> {

        private final LibationTank main;

        private ByproductOutput(LibationTank byproduct, LibationTank main) {
            super(byproduct);
            this.main = main;
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return this.main.isEmpty() ? super.extract(index, resource, amount, transaction) : 0;
        }

        @Override
        public int extract(FluidResource resource, int amount, TransactionContext transaction) {
            return this.main.isEmpty() ? super.extract(resource, amount, transaction) : 0;
        }
    }
}
