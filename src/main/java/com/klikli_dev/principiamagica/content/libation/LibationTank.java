// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.function.BooleanSupplier;

/**
 * The single libation held by a vessel, exposed as a NeoForge {@link FluidStacksResourceHandler} with one slot.
 * <p>
 * The capacity is the maximum volume of the {@link VesselLimits}. The slot only accepts libations whose chain is within the
 * limits, and only into an empty slot or one with the identical chain (identity of the libation fluid resource). A libation that
 * would exceed the limits in volume is cut to the capacity by the builtin insert.
 * <p>
 * Changes are committed through the builtin snapshotting. A root commit notifies {@link #onContentsChanged}, which syncs the
 * owner through its {@link SyncThrottle}: at once when the tank becomes empty or non-empty, and requested otherwise. Rolled back
 * changes never reach the owner.
 */
public class LibationTank extends FluidStacksResourceHandler {

    private static final String SAVE_KEY = "libation";

    private final VesselLimits limits;
    private final SyncThrottle sync;
    private final Runnable onContentsChanged;
    /**
     * Whether the tank takes input at all right now. Vessels close their input while they hold a processed libation.
     */
    private BooleanSupplier inputOpen = () -> true;
    /**
     * True while {@link #set(Libation)} replaces the contents, which does not sync the owner.
     */
    private boolean replacing;
    /**
     * Whether the tank was empty at the last sync, so that emptiness changes are synced at once.
     */
    private boolean wasEmpty = true;

    /**
     * @param limits the limits of the vessel, the capacity is its maximum volume.
     * @param sync   the throttle of the owning block entity.
     */
    public LibationTank(VesselLimits limits, SyncThrottle sync) {
        this(limits, sync, () -> {});
    }

    /**
     * @param limits            the limits of the vessel, the capacity is its maximum volume.
     * @param sync              the throttle of the owning block entity.
     * @param onContentsChanged runs whenever the contents change, after a transaction commits or the contents are replaced.
     */
    public LibationTank(VesselLimits limits, SyncThrottle sync, Runnable onContentsChanged) {
        super(1, limits.maxVolume());
        this.limits = limits;
        this.sync = sync;
        this.onContentsChanged = onContentsChanged;
    }

    public VesselLimits limits() {
        return this.limits;
    }

    /**
     * Sets whether the tank takes input. Refused input leaves the contents as they are, outputs are not affected.
     *
     * @param inputOpen the check, run on every insertion.
     */
    public void setInputOpen(BooleanSupplier inputOpen) {
        this.inputOpen = inputOpen;
    }

    /**
     * @return the libation held, as a snapshot. {@link Libation#EMPTY} if the tank is empty.
     */
    public Libation libation() {
        FluidResource resource = this.getResource(0);
        Chain chain = FluidRegistry.chainOf(resource);
        if (chain == null) {
            return Libation.EMPTY;
        }
        return new Libation(chain, this.getAmountAsInt(0));
    }

    /**
     * Replaces the libation without syncing the owner, for loading and for moves the owner syncs itself. The content listener
     * still runs, as cached state depends on the contents. Libations that do not fit the limits are cut to the capacity.
     */
    public void set(Libation libation) {
        this.replacing = true;
        try {
            if (libation.isEmpty()) {
                this.set(0, FluidResource.EMPTY, 0);
            } else {
                this.set(0, FluidRegistry.resourceFor(libation.chain()), Math.min(libation.volume(), this.capacity));
            }
        } finally {
            this.replacing = false;
        }
        this.wasEmpty = this.isEmpty();
        this.onContentsChanged.run();
    }

    /**
     * Saves the libation, nothing for an empty tank.
     */
    @Override
    public void serialize(ValueOutput output) {
        Libation libation = this.libation();
        if (!libation.isEmpty()) {
            output.store(SAVE_KEY, Libation.CODEC, libation);
        }
    }

    /**
     * Loads the libation that {@link #serialize} saved. Loading does not sync the owner, the owner loads and syncs itself.
     */
    @Override
    public void deserialize(ValueInput input) {
        this.set(input.read(SAVE_KEY, Libation.CODEC).orElse(Libation.EMPTY));
    }

    public boolean isEmpty() {
        return this.getAmountAsInt(0) == 0;
    }

    /**
     * @return the comparator signal of the volume relative to the capacity.
     */
    public int comparatorSignal() {
        return LibationUtils.comparatorSignal(this.getAmountAsInt(0), this.capacity);
    }

    /**
     * Offers a libation to the tank. Accepts as much as the tank takes, only into an empty tank or one with the identical chain.
     *
     * @param offered  the libation to move in.
     * @param simulate if true, nothing is changed.
     * @return the volume that was accepted, in mB.
     */
    public int fill(Libation offered, boolean simulate) {
        if (offered.isEmpty()) {
            return 0;
        }
        int moved;
        try (Transaction tx = Transaction.open(null)) {
            moved = this.insert(FluidRegistry.resourceFor(offered.chain()), offered.volume(), tx);
            if (!simulate) {
                tx.commit();
            }
        }
        return moved;
    }

    /**
     * A slot accepts only libations within the limits of the vessel chain-wise, and only into an empty slot or the slot's own chain.
     */
    @Override
    public boolean isValid(int index, FluidResource resource) {
        Chain chain = FluidRegistry.chainOf(resource);
        if (chain == null || !this.limits.fits(new Libation(chain, 1)) || !this.inputOpen.getAsBoolean()) {
            return false;
        }
        return this.getResource(index).isEmpty() || this.getResource(index).equals(resource);
    }

    @Override
    protected int getCapacity(int index, FluidResource resource) {
        return this.capacity;
    }

    @Override
    public int insert(FluidResource resource, int amount, TransactionContext transaction) {
        TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
        return this.insert(0, resource, amount, transaction);
    }

    @Override
    public int extract(FluidResource resource, int amount, TransactionContext transaction) {
        TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
        return this.extract(0, resource, amount, transaction);
    }

    /**
     * Syncs the owner when the contents change in a committed transaction.
     */
    @Override
    protected void onContentsChanged(int index, FluidStack previousContents) {
        if (this.replacing) {
            return;
        }
        boolean empty = this.isEmpty();
        boolean emptinessChanged = empty != this.wasEmpty;
        this.wasEmpty = empty;
        if (emptinessChanged) {
            this.sync.syncNow();
        } else {
            this.sync.requestSync();
        }
        this.onContentsChanged.run();
    }
}
