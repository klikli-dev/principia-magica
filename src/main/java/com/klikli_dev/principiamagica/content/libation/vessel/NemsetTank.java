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

    /**
     * @param sync            the throttle of the owning block entity, shared with the pour.
     * @param onStoredChanged runs whenever the stored chain changes.
     * @param pourOpen        whether the pour takes input right now.
     * @param onPourChanged   runs whenever the pending pour changes.
     */
    public NemsetTank(SyncThrottle sync, Runnable onStoredChanged, BooleanSupplier pourOpen, Runnable onPourChanged) {
        super(VesselLimits.T1, sync, onStoredChanged);
        this.pour = new LibationTank(VesselLimits.T1, sync, onPourChanged);
        this.pour.setInputOpen(pourOpen);
    }

    /**
     * @return the tank of the pending pour, which holds the libation that arrived and has not been joined yet.
     */
    public LibationTank pour() {
        return this.pour;
    }

    @Override
    public Libation accepting(Libation offered) {
        return this.pour.accepting(offered);
    }

    @Override
    public void receive(Libation portion) {
        this.pour.receive(portion);
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        return this.pour.isValid(index, resource);
    }

    @Override
    public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
        return this.pour.insert(index, resource, amount, transaction);
    }
}
