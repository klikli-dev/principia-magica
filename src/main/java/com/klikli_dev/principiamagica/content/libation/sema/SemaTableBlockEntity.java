// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.sema;

import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.chain.Outcome.Reason;
import com.klikli_dev.principiamagica.content.chain.Settling;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.LibationFlow;
import com.klikli_dev.principiamagica.content.libation.LibationTank;
import com.klikli_dev.principiamagica.content.libation.ProgressTracker;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselProperties;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * The Sema Table joins the libation of a Lotus Vase, the base, and a Papyrus Vase, the addition. Both are beside the table, in the
 * horizontal neighbours, and the table takes no input itself. Its output holds the joined libation, which spouts, taps and pipes drain.
 * <p>
 * Each tick the table looks at its vases, see {@link #vasesOf}. It needs exactly one of each. Zero or more than one of either is invalid,
 * with a reason. Vases may be shared by several tables.
 * <p>
 * A cycle runs for {@link #CYCLE_TICKS} ticks while the table is not powered, both vases hold at least one measure
 * ({@link Libation#MEASURE}), and the join fits the limits and the output. At the end the cycle checks again, takes one measure from each
 * vase and puts the join into the output. A redstone signal pauses the cycle.
 * <p>
 * The comparator shows the number of cycles that are ready: the measures of the weaker vase, capped at 15, or 0 when invalid.
 */
public class SemaTableBlockEntity extends VesselBlockEntity {

    /**
     * The ticks of one cycle.
     */
    public static final int CYCLE_TICKS = 40;

    /**
     * The ticks between two pours while a cycle runs. Each pour draws the next gap from this range.
     */
    private static final int POUR_MIN_TICKS = 20;
    private static final int POUR_MAX_TICKS = 40;

    private static final String CYCLE_KEY = "cycle";

    private final ProgressTracker cycle = new ProgressTracker(this.sync);
    /**
     * The comparator signal last sent to the neighbours. Not saved, the signal is sent again after loading.
     */
    private int lastSignal = -1;
    /**
     * The ticks until the next pour sound. Not saved, a pour is due again soon after loading.
     */
    private int pourCountdown;

    /**
     * The vases beside a table. {@code invalid} is the reason the table cannot run with them, or null if they are one base and one addition.
     *
     * @param base     the Lotus Vase beside the table, null if none.
     * @param addition the Papyrus Vase beside the table, null if none.
     * @param invalid  the reason the vases are not one base and one addition, null if they are.
     */
    public record Vases(@Nullable VesselBlockEntity base, @Nullable VesselBlockEntity addition, @Nullable Reason invalid) {
    }

    /**
     * What the table would join now.
     *
     * @param vases   the vases beside the table.
     * @param base    the libation of the base vase, empty if none.
     * @param addition the libation of the addition vase, empty if none.
     * @param result  the joined measure, empty if nothing would be made.
     * @param blocked the reason the cycle cannot run, null if it can.
     */
    public record Plan(Vases vases, Libation base, Libation addition, Libation result, @Nullable Reason blocked) {

        /**
         * @return true if the cycle can run now.
         */
        public boolean ready() {
            return this.blocked == null;
        }
    }

    public SemaTableBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.SEMA_TABLE.get(), pos, state, VesselProperties.SEMA_TABLE);
    }

    /**
     * The table takes no input: its output only fills from its own joins.
     */
    @Override
    protected boolean acceptsInput() {
        return false;
    }

    /**
     * @return the vases beside the table at the position: one base and one addition, or the reason they are not.
     */
    public static Vases vasesOf(BlockGetter level, BlockPos pos) {
        VesselBlockEntity base = null;
        VesselBlockEntity addition = null;
        int bases = 0;
        int additions = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (!(level.getBlockEntity(pos.relative(side)) instanceof VesselBlockEntity vase)) {
                continue;
            }
            BlockEntityType<?> type = vase.getType();
            if (isLotusVase(type)) {
                base = vase;
                bases++;
            } else if (isPapyrusVase(type)) {
                addition = vase;
                additions++;
            }
        }

        Reason invalid = null;
        if (bases == 0) {
            invalid = Reason.NO_BASE_VASE;
        } else if (bases > 1) {
            invalid = Reason.TOO_MANY_BASE_VASES;
        } else if (additions == 0) {
            invalid = Reason.NO_ADDITION_VASE;
        } else if (additions > 1) {
            invalid = Reason.TOO_MANY_ADDITION_VASES;
        }
        return new Vases(base, addition, invalid);
    }

    private static boolean isLotusVase(BlockEntityType<?> type) {
        return type == BlockEntityTypeRegistry.LOTUS_VASE.get()
                || type == BlockEntityTypeRegistry.ALABASTER_LOTUS_VASE.get();
    }

    private static boolean isPapyrusVase(BlockEntityType<?> type) {
        return type == BlockEntityTypeRegistry.PAPYRUS_VASE.get()
                || type == BlockEntityTypeRegistry.ALABASTER_PAPYRUS_VASE.get();
    }

    /**
     * Plans the join of the vases beside the table, without changing anything. Client and server plan alike, so the HUD shows what the
     * server does.
     *
     * @param level the level of the table.
     * @return the plan with the reason the cycle cannot run, if any.
     */
    public Plan plan(BlockGetter level) {
        Vases vases = vasesOf(level, this.worldPosition);
        Libation base = libationOf(vases.base());
        Libation addition = libationOf(vases.addition());
        if (vases.invalid() != null) {
            return new Plan(vases, base, addition, Libation.EMPTY, vases.invalid());
        }
        if (base.volume() < Libation.MEASURE || addition.volume() < Libation.MEASURE) {
            return new Plan(vases, base, addition, Libation.EMPTY, Reason.NO_MEASURE);
        }

        Outcome<Settling.Settled> joined = Settling.combine(base.portion(Libation.MEASURE), addition.portion(Libation.MEASURE), this.libationTank().limits());
        return switch (joined) {
            case Outcome.Blocked<Settling.Settled> blocked -> new Plan(vases, base, addition, Libation.EMPTY, blocked.reason());
            case Outcome.Ok<Settling.Settled> ok -> withOutput(vases, base, addition, ok.value().libation());
        };
    }

    /**
     * The join must fit the output: an empty output or one with the same chain, within its capacity.
     */
    private Plan withOutput(Vases vases, Libation base, Libation addition, Libation result) {
        Reason blocked = null;
        if (!result.isEmpty()) {
            LibationTank output = this.libationTank();
            if (!Libation.accepted(output.libation(), result, output.capacity()).equals(result)) {
                blocked = !output.isEmpty() && !output.libation().chain().equals(result.chain()) ? Reason.OUTPUT_OTHER_CHAIN : Reason.OUTPUT_FULL;
            }
        }
        return new Plan(vases, base, addition, result, blocked);
    }

    private static Libation libationOf(@Nullable VesselBlockEntity vase) {
        return vase == null ? Libation.EMPTY : vase.libationTank().libation();
    }

    /**
     * @return the number of cycles that are ready: the measures of the weaker vase, capped at the maximum signal. 0 when invalid.
     */
    @Override
    public int comparatorSignal() {
        if (this.level == null) {
            return 0;
        }
        Vases vases = vasesOf(this.level, this.worldPosition);
        if (vases.invalid() != null) {
            return 0;
        }
        int volume = Math.min(libationOf(vases.base()).volume(), libationOf(vases.addition()).volume());
        return Math.min(volume / Libation.MEASURE, LibationFlow.MAX_SIGNAL);
    }

    /**
     * @return the progress of the cycle in ticks, interpolated for the clients, see {@link ProgressTracker#display}.
     */
    public float getCycleProgress(long gameTime, float partialTick) {
        return this.cycle.display(gameTime, partialTick);
    }

    /**
     * @return true while the cycle advances. Synced to the clients with the progress.
     */
    public boolean isCycling() {
        return this.cycle.running();
    }

    @Override
    protected void serverTick(Level level, BlockPos pos, BlockState state) {
        this.tickCycle(level, pos);
        super.serverTick(level, pos, state);

        // The comparator reads the vases too, so its neighbours are told when the cycles ready change
        int signal = this.comparatorSignal();
        if (signal != this.lastSignal) {
            this.lastSignal = signal;
            level.updateNeighbourForOutputSignal(pos, state.getBlock());
        }
    }

    /**
     * Advances the cycle, or waits with a reason. An invalid table or dry vases restart the cycle, a join that does not fit or a redstone
     * signal keep its progress.
     */
    private void tickCycle(Level level, BlockPos pos) {
        Plan plan = this.plan(level);
        if (plan.vases().invalid() != null || plan.blocked() == Reason.NO_MEASURE) {
            this.cycle.stop();
            this.setBlocked(plan.blocked());
            return;
        }
        if (plan.blocked() != null) {
            this.cycle.pause();
            this.setBlocked(plan.blocked());
            return;
        }
        if (level.hasNeighborSignal(pos)) {
            this.cycle.pause();
            this.setBlocked(Reason.PAUSED_BY_REDSTONE);
            return;
        }

        this.setBlocked(null);
        if (--this.pourCountdown <= 0) {
            this.pourCountdown = level.getRandom().nextIntBetweenInclusive(POUR_MIN_TICKS, POUR_MAX_TICKS);
            level.playSound(null, pos, SoundRegistry.SEMA_TABLE_POUR.get(), SoundSource.BLOCKS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        }
        this.cycle.advance(1.0F, CYCLE_TICKS, () -> this.complete(level, pos));
    }

    /**
     * Completes the cycle: checks the plan again, takes one measure from each vase and puts the join into the output. Nothing happens if the
     * plan no longer runs.
     */
    private void complete(Level level, BlockPos pos) {
        Plan plan = this.plan(level);
        Vases vases = plan.vases();
        if (!plan.ready() || vases.base() == null || vases.addition() == null) {
            return;
        }
        vases.base().libationTank().release(plan.base().portion(Libation.MEASURE));
        vases.addition().libationTank().release(plan.addition().portion(Libation.MEASURE));
        if (!plan.result().isEmpty()) {
            this.libationTank().receive(plan.result());
        }
        this.setBlocked(null);
        level.playSound(null, pos, SoundRegistry.SEMA_TABLE_JOIN.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        this.sync.syncNow();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.cycle.load(input.childOrEmpty(CYCLE_KEY));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.cycle.save(output.child(CYCLE_KEY), this.level != null ? this.level.getGameTime() : 0L);
    }
}
