// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.vessel;

import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.chain.Settling;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.LibationFlow;
import com.klikli_dev.principiamagica.content.libation.LibationTank;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Nemset Jar builds chains. Libation poured into it stays in a pending pour while it keeps arriving. The pour ends when nothing has
 * arrived for {@link #POUR_END_TICKS}, and is then joined to the stored chain at its end, see {@link Settling#pour}. Two separate pours of
 * the same chain stack (Sap, then Sap, is Sap × 2), and a continuous stream is one addition.
 * <p>
 * Two modes:
 * <ul>
 *     <li>{@link Mode#COLLECTING}: takes pours. Nothing flows out, even through an open spout.</li>
 *     <li>{@link Mode#RELEASING}: takes no pours. The stored chain drains through an open spout, and once it is empty the jar collects
 *     again. The release is started by an empty-hand use or a rising redstone edge, and joins the pending pour first.</li>
 * </ul>
 * A pour that the limits refuse stays pending with its reason, and the jar takes no more input until the release.
 * <p>
 * The comparator shows the number of links of the stored chain.
 */
public class NemsetJarBlockEntity extends VesselBlockEntity {

    /**
     * Ticks without an arrival after which a pour ends, two drain intervals.
     */
    public static final int POUR_END_TICKS = 2 * LibationFlow.DRAIN_INTERVAL;

    private static final String MODE_KEY = "mode";
    private static final String POUR_KEY = "pour";
    private static final String POUR_IDLE_KEY = "pour_idle";
    private static final String POWERED_KEY = "powered";

    /**
     * The mode of the jar.
     */
    public enum Mode {
        COLLECTING,
        RELEASING
    }

    private Mode mode = Mode.COLLECTING;
    /**
     * Ticks since the last arrival of a pour, only counted while a pour is pending.
     */
    private int pourIdle;
    /**
     * The redstone signal seen on the last tick, for the rising edge that starts a release.
     */
    private boolean powered;

    public NemsetJarBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.NEMSET_JAR.get(), pos, state, VesselProperties.NEMSET_JAR);
    }

    @Override
    protected LibationTank createTank() {
        return new NemsetTank(this.sync, () -> {}, this::pourOpen, this::onPourChanged, this::releasesLibation);
    }

    /**
     * The stored chain leaves the jar only while it releases: a collecting jar holds it back from pipes, sponges and clay phials.
     */
    @Override
    public boolean releasesLibation() {
        return this.mode == Mode.RELEASING;
    }

    private NemsetTank nemsetTank() {
        return (NemsetTank) this.libationTank();
    }

    /**
     * @return the mode of the jar.
     */
    public Mode mode() {
        return this.mode;
    }

    /**
     * @return the libation of the pour that is pending, empty if none.
     */
    public Libation pendingPour() {
        return this.nemsetTank().pour().libation();
    }

    /**
     * @return the number of links of the stored chain, 0 to 4. This is the comparator signal.
     */
    @Override
    public int comparatorSignal() {
        Libation stored = this.libationTank().libation();
        return stored.isEmpty() ? 0 : stored.chain().length();
    }

    /**
     * Starts the release: the pending pour is joined first, then the stored chain drains. Does nothing while releasing.
     */
    public void startRelease() {
        if (this.mode == Mode.RELEASING) {
            return;
        }
        this.mode = Mode.RELEASING;
        this.joinPour();
        this.sync.syncNow();
    }

    /**
     * An empty-hand use starts the release.
     */
    @Override
    public InteractionResult useWithoutItem(Player player) {
        if (this.level == null || this.level.isClientSide() || this.mode == Mode.RELEASING) {
            return InteractionResult.PASS;
        }
        this.startRelease();
        return InteractionResult.SUCCESS;
    }

    /**
     * The jar takes a pour while it collects, and no pour that the limits have refused, and only while the stored chain and the pour
     * together stay within the volume.
     */
    private boolean pourOpen() {
        if (this.mode != Mode.COLLECTING || this.blockedReason() != null) {
            return false;
        }
        LibationTank stored = this.libationTank();
        return stored.volume() + this.pendingPour().volume() < stored.capacity();
    }

    /**
     * Every arrival restarts the idle count, so a continuous stream stays one pour.
     */
    private void onPourChanged() {
        if (!this.pendingPour().isEmpty()) {
            this.pourIdle = 0;
        }
    }

    @Override
    protected void serverTick(Level level, BlockPos pos, BlockState state) {
        boolean signal = level.hasNeighborSignal(pos);
        if (signal && !this.powered) {
            this.startRelease();
        }
        this.powered = signal;

        if (this.mode == Mode.COLLECTING) {
            if (!this.pendingPour().isEmpty() && ++this.pourIdle >= POUR_END_TICKS && this.blockedReason() == null) {
                this.joinPour();
            }
        } else if (this.libationTank().isEmpty()) {
            // The stored chain is drained: the pending pour takes the empty jar, then the jar collects again
            this.joinPour();
            if (this.libationTank().isEmpty()) {
                this.mode = Mode.COLLECTING;
                this.sync.syncNow();
            }
        }

        super.serverTick(level, pos, state);
    }

    /**
     * The jar drains only while it releases.
     */
    @Override
    protected boolean canDrain() {
        return this.mode == Mode.RELEASING;
    }

    /**
     * Joins the pending pour to the stored chain. If the limits refuse the join, the pour stays pending with the reason.
     */
    private void joinPour() {
        Libation pour = this.pendingPour();
        if (pour.isEmpty()) {
            return;
        }
        Outcome<Settling.Settled> joined = Settling.pour(this.libationTank().libation(), pour, VesselLimits.T1);
        if (joined instanceof Outcome.Blocked<Settling.Settled> blocked) {
            this.setBlocked(blocked.reason());
            return;
        }
        if (joined instanceof Outcome.Ok<Settling.Settled> ok) {
            this.libationTank().set(ok.value().libation());
            this.nemsetTank().pour().set(Libation.EMPTY);
            this.pourIdle = 0;
            this.setBlocked(null);
            this.sync.syncNow();
        }
    }

    /**
     * A broken jar keeps its pending pour as its own component, next to the stored libation. The pour is not joined, so it is not
     * checked against the limits when it is broken, and it waits as pending when the item is placed again.
     */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        Libation pour = this.pendingPour();
        if (!pour.isEmpty()) {
            components.set(DataComponentRegistry.STORED_POUR.get(), pour);
        }
    }

    /**
     * A placed item restores its pending pour as pending. The pour timer starts over, so the pour is joined by the normal path.
     */
    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        Libation pour = components.getOrDefault(DataComponentRegistry.STORED_POUR.get(), Libation.EMPTY);
        if (!pour.isEmpty()) {
            this.nemsetTank().pour().set(pour);
        }
    }

    /**
     * The pour is loaded before the idle count, because loading the pour resets the count.
     */
    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.nemsetTank().pour().deserialize(input.childOrEmpty(POUR_KEY));
        this.mode = Mode.RELEASING.name().equals(input.getStringOr(MODE_KEY, "")) ? Mode.RELEASING : Mode.COLLECTING;
        this.pourIdle = input.getIntOr(POUR_IDLE_KEY, 0);
        this.powered = input.getBooleanOr(POWERED_KEY, false);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.nemsetTank().pour().serialize(output.child(POUR_KEY));
        output.putString(MODE_KEY, this.mode.name());
        output.putInt(POUR_IDLE_KEY, this.pourIdle);
        output.putBoolean(POWERED_KEY, this.powered);
    }
}
