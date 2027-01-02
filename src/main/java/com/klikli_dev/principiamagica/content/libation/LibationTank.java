// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.common.util.ValueIOSerializable;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/**
 * The single libation held by a vessel. The contents are stored as Ka, the volume in mB is derived from the Ka ({@link Libation#volume()}).
 * <p>
 * Two views of the same contents:
 * <ul>
 *     <li>Our own transfers (drains, phials, slab top-ups, sponges) move the Ka directly: {@link #accepting}, {@link #receive},
 *     {@link #release}, {@link #move}. A full transfer moves all Ka including the sub-mB remainder.</li>
 *     <li>The NeoForge fluid capability (pipes, buckets, other mods) speaks mB: the amount is the derived volume, an insert of n mB
 *     adds {@code n × W} Ka, an extract of n mB removes {@code n × W} Ka, and all Ka if n is at least the volume.</li>
 * </ul>
 * The capacity is the maximum volume of the {@link VesselLimits}. The tank only accepts libations whose chain is within the limits,
 * into an empty tank or one with the identical chain (identity of the libation fluid resource).
 * <p>
 * Changes through the capability are committed through transactions (snapshots). A root commit notifies the owner through its
 * {@link SyncThrottle}: at once when the tank becomes empty or non-empty, and requested otherwise. Rolled back changes never reach
 * the owner. Our own transfers notify the owner the same way.
 */
public class LibationTank implements ResourceHandler<FluidResource>, ValueIOSerializable {

    private static final String SAVE_KEY = "libation";

    private final VesselLimits limits;
    private final SyncThrottle sync;
    private final Runnable onContentsChanged;
    /**
     * Whether the tank takes input at all right now. Vessels close their input while they hold a processed libation.
     */
    private BooleanSupplier inputOpen = () -> true;
    /**
     * Whether the tank takes the libation offered at all, whatever its volume: the owner refuses the chains it can never process.
     */
    private Predicate<Libation> offerGate = offered -> true;
    /**
     * Whether the tank was empty at the last sync, so that emptiness changes are synced at once.
     */
    private boolean wasEmpty = true;
    private Libation contents = Libation.EMPTY;
    private final ContentsJournal journal = new ContentsJournal();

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
        this.limits = limits;
        this.sync = sync;
        this.onContentsChanged = onContentsChanged;
    }

    public VesselLimits limits() {
        return this.limits;
    }

    /**
     * @return the capacity in mB of volume.
     */
    public int capacity() {
        return this.limits.maxVolume();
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
     * Sets the gate of the offers: an offer the gate refuses is refused whatever its volume, see {@link VesselProperties#refusal}.
     *
     * @param offerGate the check, run on every offer.
     */
    public void setOfferGate(Predicate<Libation> offerGate) {
        this.offerGate = offerGate;
    }

    /**
     * @return the libation held, as a snapshot. {@link Libation#EMPTY} if the tank is empty.
     */
    public Libation libation() {
        return this.contents;
    }

    /**
     * @return the volume in mB of the contents, derived from the Ka.
     */
    public int volume() {
        return this.contents.volume();
    }

    public boolean isEmpty() {
        return this.contents.isEmpty();
    }

    /**
     * Replaces the libation without syncing the owner, for loading and for moves the owner syncs itself. The content listener
     * still runs, as cached state depends on the contents. Libations that do not fit the capacity are cut to it.
     */
    public void set(Libation libation) {
        this.contents = libation.volume() > this.capacity() ? Libation.fromKa(libation.chain(), this.capacity() * libation.chain().weight()) : libation;
        this.wasEmpty = this.isEmpty();
        this.onContentsChanged.run();
    }

    /**
     * @return the comparator signal of the volume relative to the capacity.
     */
    public int comparatorSignal() {
        return LibationUtils.comparatorSignal(this.volume(), this.capacity());
    }

    /**
     * @param offered the libation offered to the tank.
     * @return the portion of the offer the tank takes right now, see {@link Libation#accepted}. Empty if the tank is closed for the
     * chain, the chain is outside the limits, or the tank holds another chain.
     */
    public Libation accepting(Libation offered) {
        if (offered.isEmpty() || !this.inputOpen.getAsBoolean() || !this.offerGate.test(offered) || !this.limits.fits(Libation.ofVolume(offered.chain(), 1))) {
            return Libation.EMPTY;
        }
        return Libation.accepted(this.contents, offered, this.capacity());
    }

    /**
     * Adds the Ka of a portion that {@link #accepting} returned. Notifies the owner.
     */
    public void receive(Libation portion) {
        this.contents = this.contents.plus(portion);
        this.changed();
    }

    /**
     * Removes the Ka of a portion that was taken from this tank. Notifies the owner.
     */
    public void release(Libation portion) {
        this.contents = this.contents.minus(portion);
        this.changed();
    }

    /**
     * Consumes exactly up to {@code ka} Ka of the contents, never below zero. Leaves the sub-mB remainder intact
     * unless the whole contents are consumed. Notifies the owner.
     *
     * @return the Ka actually consumed.
     */
    public int consumeKa(int ka) {
        if (ka <= 0 || this.isEmpty()) {
            return 0;
        }
        int before = this.contents.ka();
        this.contents = this.contents.consumeKa(ka);
        int consumed = before - this.contents.ka();
        if (consumed > 0) {
            this.changed();
        }
        return consumed;
    }

    /**
     * Offers a libation to the tank, accepting what {@link #accepting} takes.
     *
     * @param offered  the libation to move in.
     * @param simulate if true, nothing is changed.
     * @return the portion that was accepted.
     */
    public Libation fill(Libation offered, boolean simulate) {
        Libation accepted = this.accepting(offered);
        if (!simulate && !accepted.isEmpty()) {
            this.receive(accepted);
        }
        return accepted;
    }

    /**
     * Moves up to {@code volume} mB of the contents of {@code from} into {@code to}, Ka to Ka. A move of the whole volume moves all the
     * Ka, including the sub-mB remainder. The target may take less, then the source keeps the rest.
     *
     * @return the libation that moved. Empty if nothing moved.
     */
    public static Libation move(LibationTank from, LibationTank to, int volume) {
        Libation moved = to.accepting(from.libation().portion(volume));
        if (moved.isEmpty()) {
            return Libation.EMPTY;
        }
        from.release(moved);
        to.receive(moved);
        return moved;
    }

    /**
     * Saves the libation, nothing for an empty tank.
     */
    @Override
    public void serialize(ValueOutput output) {
        if (!this.isEmpty()) {
            output.store(SAVE_KEY, Libation.CODEC, this.contents);
        }
    }

    /**
     * Loads the libation that {@link #serialize} saved. Loading does not sync the owner, the owner loads and syncs itself.
     */
    @Override
    public void deserialize(ValueInput input) {
        this.set(input.read(SAVE_KEY, Libation.CODEC).orElse(Libation.EMPTY));
    }

    /**
     * Notifies the owner of a change of the contents: at once when the emptiness changed, otherwise requested.
     */
    private void changed() {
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

    @Override
    public int size() {
        return 1;
    }

    @Override
    public FluidResource getResource(int index) {
        Objects.checkIndex(index, 1);
        return this.contents.isEmpty() ? FluidResource.EMPTY : FluidRegistry.resourceFor(this.contents.chain());
    }

    /**
     * The fluid amount of the capability is the derived volume in mB.
     */
    @Override
    public long getAmountAsLong(int index) {
        Objects.checkIndex(index, 1);
        return this.volume();
    }

    @Override
    public long getCapacityAsLong(int index, FluidResource resource) {
        Objects.checkIndex(index, 1);
        return resource.isEmpty() || this.isValid(index, resource) ? this.capacity() : 0;
    }

    /**
     * A slot accepts only libations within the limits of the vessel chain-wise, and only into an empty slot or the slot's own chain.
     */
    @Override
    public boolean isValid(int index, FluidResource resource) {
        Objects.checkIndex(index, 1);
        Chain chain = FluidRegistry.chainOf(resource);
        if (chain == null || !this.inputOpen.getAsBoolean() || !this.offerGate.test(Libation.ofVolume(chain, 1)) || !this.limits.fits(Libation.ofVolume(chain, 1))) {
            return false;
        }
        return this.contents.isEmpty() || this.contents.chain().equals(chain);
    }

    /**
     * Inserts n mB through the capability: adds {@code accepted × W} Ka, where accepted is the volume that fits. The volume is
     * never cut in the middle of a mB, so the Ka added is exact.
     */
    @Override
    public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
        Objects.checkIndex(index, 1);
        TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
        Chain chain = FluidRegistry.chainOf(resource);
        if (chain == null || !this.isValid(index, resource)) {
            return 0;
        }
        int inserted = Math.min(amount, this.capacity() - this.volume());
        if (inserted <= 0) {
            return 0;
        }
        this.journal.updateSnapshots(transaction);
        this.contents = Libation.fromKa(chain, this.contents.ka() + inserted * chain.weight());
        return inserted;
    }

    /**
     * Extracts n mB through the capability: removes {@code n × W} Ka, or all Ka (including the remainder) if n is at least the volume.
     */
    @Override
    public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
        Objects.checkIndex(index, 1);
        TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
        if (this.contents.isEmpty() || !this.getResource(index).equals(resource)) {
            return 0;
        }
        int extracted = Math.min(amount, this.volume());
        if (extracted <= 0) {
            return 0;
        }
        this.journal.updateSnapshots(transaction);
        this.contents = this.contents.minus(this.contents.portion(extracted));
        return extracted;
    }

    /**
     * Reverts and commits the contents of transactions. A root commit notifies the owner.
     */
    private final class ContentsJournal extends SnapshotJournal<Libation> {

        @Override
        protected Libation createSnapshot() {
            return LibationTank.this.contents;
        }

        @Override
        protected void revertToSnapshot(Libation snapshot) {
            LibationTank.this.contents = snapshot;
        }

        @Override
        protected void onRootCommit(Libation originalState) {
            LibationTank.this.changed();
        }
    }
}
