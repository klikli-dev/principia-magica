// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.vessel;

import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.LibationTank;
import com.klikli_dev.principiamagica.content.libation.SyncThrottle;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.function.BooleanSupplier;

/**
 * The tank of the Nemset Jar. Two parts, both in one tank:
 * <ul>
 *     <li>The stored chain is the contents of this tank. Everything that reads the libation or takes it out reads the stored chain: the
 *     drain of a tap, the clay phial, the comparator, the HUD.</li>
 *     <li>Every input goes into the pending pour, see {@link #pour()}. A pour is joined to the stored chain only when it ends, see
 *     {@link NemsetJarBlockEntity}.</li>
 * </ul>
 * So the pending pour can never flow out of the jar, only the stored chain does.
 */
public final class NemsetTank extends LibationTank {

    private final LibationTank pour;
    private final BooleanSupplier outflowOpen;

    /**
     * @param sync            the throttle of the owning block entity, shared with the pour.
     * @param onStoredChanged runs whenever the stored chain changes.
     * @param pourOpen        whether the pour takes input right now.
     * @param onPourChanged   runs whenever the pending pour changes.
     * @param outflowOpen     whether the stored chain may leave through the fluid capability right now.
     */
    public NemsetTank(SyncThrottle sync, Runnable onStoredChanged, BooleanSupplier pourOpen, Runnable onPourChanged, BooleanSupplier outflowOpen) {
        super(VesselLimits.T1, sync, onStoredChanged);
        this.pour = new LibationTank(VesselLimits.T1, sync, onPourChanged);
        this.pour.setInputOpen(pourOpen);
        this.outflowOpen = outflowOpen;
    }

    /**
     * Only while the jar releases: pipes and sponges cannot take the stored chain while it collects. The drains of the jar are gated by the
     * block entity, see {@link NemsetJarBlockEntity}.
     */
    @Override
    public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
        return this.outflowOpen.getAsBoolean() ? super.extract(index, resource, amount, transaction) : 0;
    }

    /**
     * @return the tank of the pending pour, which holds the libation that arrived and has not been joined yet.
     */
    public LibationTank pour() {
        return this.pour;
    }

    /**
     * The volume the jar can still take: its capacity less the stored chain and the pending pour. The pour tank alone has the full capacity,
     * so every input path is clamped to this room.
     *
     * @return the room in mB, never negative.
     */
    private int room() {
        return Math.max(0, this.capacity() - this.volume() - this.pour.volume());
    }

    /**
     * Takes only what fits into the room, the rest stays at the source.
     */
    @Override
    public Libation accepting(Libation offered) {
        int room = this.room();
        if (room <= 0) {
            return Libation.EMPTY;
        }
        Libation accepted = this.pour.accepting(offered);
        return accepted.volume() > room ? accepted.portion(room) : accepted;
    }

    @Override
    public void receive(Libation portion) {
        this.pour.receive(portion);
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        return this.pour.isValid(index, resource);
    }

    /**
     * Inserts at most the room, the rest stays with the source.
     */
    @Override
    public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
        int room = this.room();
        if (room <= 0) {
            return 0;
        }
        return this.pour.insert(index, resource, Math.min(amount, room), transaction);
    }
}
