// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.slab;

import com.klikli_dev.principiamagica.content.libation.Offerings;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * The queue of a {@link LibationSlabBlockEntity}: an ordered list of {@link QueuedOffering} entries, front first, with no gaps.
 * <p>
 * Order is the insertion order. An insert appends: it merges into the last entry only when the item is the same and the owner is equal,
 * otherwise it takes the next entry. Taking from the queue removes the entry when it empties, so the rest keeps its order. The front entry
 * dissolves first.
 * <p>
 * The queue is a {@link ResourceHandler} for hoppers and pipes (owner null), and offers {@link #insertFrom} for a player's hand. Every change
 * goes through a transaction, and a rollback restores the whole list.
 */
public final class OfferingQueue implements ResourceHandler<ItemResource> {

    private static final String KEY = "queue";

    private final int capacity;
    private final Runnable onChanged;
    private final Journal journal = new Journal();
    private List<QueuedOffering> entries = new ArrayList<>();

    /**
     * @param capacity  the most entries the queue holds.
     * @param onChanged called once a change of the queue is committed.
     */
    public OfferingQueue(int capacity, Runnable onChanged) {
        this.capacity = capacity;
        this.onChanged = onChanged;
    }

    /**
     * @return the entries, front first. A copy, the queue is not changed by it.
     */
    public List<QueuedOffering> entries() {
        return List.copyOf(this.entries);
    }

    /**
     * @return the front entry, which dissolves next, or null if the queue is empty.
     */
    public @Nullable QueuedOffering front() {
        return this.entries.isEmpty() ? null : this.entries.getFirst();
    }

    /**
     * @return the index of the last entry, or -1 if the queue is empty.
     */
    public int lastIndex() {
        return this.entries.size() - 1;
    }

    /**
     * @return the number of items in the queue, counting every item of every entry.
     */
    public int totalItems() {
        int total = 0;
        for (QueuedOffering entry : this.entries) {
            total += entry.stack().getCount();
        }
        return total;
    }

    /**
     * Inserts the resource for a player's hand, or any other owner. Null is the owner of a hopper or pipe insert.
     *
     * @return the amount that was inserted.
     */
    public int insertFrom(@Nullable UUID owner, ItemResource resource, int amount, TransactionContext transaction) {
        if (resource.isEmpty() || amount <= 0 || !this.isValid(0, resource)) {
            return 0;
        }
        int last = this.lastIndex();
        if (last >= 0 && this.mergesInto(this.entries.get(last), resource, owner)) {
            int inserted = Math.min(amount, this.getCapacityAsInt(last, resource) - this.entries.get(last).stack().getCount());
            if (inserted > 0) {
                this.journal.updateSnapshots(transaction);
                QueuedOffering entry = this.entries.get(last);
                this.entries.set(last, new QueuedOffering(entry.stack().copyWithCount(entry.stack().getCount() + inserted), owner));
                return inserted;
            }
        }
        if (this.entries.size() < this.capacity) {
            int inserted = Math.min(amount, this.getCapacityAsInt(this.entries.size(), resource));
            if (inserted > 0) {
                this.journal.updateSnapshots(transaction);
                this.entries.add(new QueuedOffering(resource.toStack(inserted), owner));
                return inserted;
            }
        }
        return 0;
    }

    /**
     * Restores saved entries without a transaction, for loading a save or placing a broken slab. Entries that the queue cannot hold are dropped.
     */
    public void restore(List<QueuedOffering> saved) {
        List<QueuedOffering> restored = new ArrayList<>();
        for (QueuedOffering entry : saved) {
            if (restored.size() < this.capacity && !entry.stack().isEmpty() && this.isValid(0, ItemResource.of(entry.stack()))) {
                restored.add(entry);
            }
        }
        this.entries = restored;
    }

    /**
     * Saves the entries under the {@code queue} key of the value output.
     */
    public void serialize(ValueOutput output) {
        output.store(KEY, QueuedOffering.CODEC.listOf(), this.entries);
    }

    /**
     * Loads the entries saved by {@link #serialize}.
     */
    public void deserialize(ValueInput input) {
        this.restore(input.read(KEY, QueuedOffering.CODEC.listOf()).orElse(List.of()));
    }

    @Override
    public int size() {
        return this.capacity;
    }

    @Override
    public ItemResource getResource(int index) {
        return index < this.entries.size() ? ItemResource.of(this.entries.get(index).stack()) : ItemResource.EMPTY;
    }

    @Override
    public long getAmountAsLong(int index) {
        return index < this.entries.size() ? this.entries.get(index).stack().getCount() : 0;
    }

    @Override
    public long getCapacityAsLong(int index, ItemResource resource) {
        return resource.isEmpty() ? Item.ABSOLUTE_MAX_STACK_SIZE : Math.min(resource.getMaxStackSize(), Item.ABSOLUTE_MAX_STACK_SIZE);
    }

    @Override
    public boolean isValid(int index, ItemResource resource) {
        return Offerings.get(resource.getItem()).isPresent();
    }

    /**
     * Only the append position takes an indexed insert: the last entry if the resource merges into it, otherwise the next entry. Any other
     * index would leave a gap or reorder the queue, so it takes nothing.
     */
    @Override
    public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
        int append = this.mergesIntoLast(resource, null) ? this.lastIndex() : this.entries.size();
        return index == append ? this.insertFrom(null, resource, amount, transaction) : 0;
    }

    @Override
    public int insert(ItemResource resource, int amount, TransactionContext transaction) {
        return this.insertFrom(null, resource, amount, transaction);
    }

    /**
     * Takes from the entry at the index. The entry is removed when it empties, the entries behind it keep their order.
     */
    @Override
    public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
        if (index < 0 || index >= this.entries.size() || resource.isEmpty() || amount <= 0) {
            return 0;
        }
        QueuedOffering entry = this.entries.get(index);
        if (!resource.equals(ItemResource.of(entry.stack()))) {
            return 0;
        }
        int count = entry.stack().getCount();
        int extracted = Math.min(amount, count);
        this.journal.updateSnapshots(transaction);
        if (extracted == count) {
            this.entries.remove(index);
        } else {
            this.entries.set(index, new QueuedOffering(entry.stack().copyWithCount(count - extracted), entry.owner()));
        }
        return extracted;
    }

    private boolean mergesIntoLast(ItemResource resource, @Nullable UUID owner) {
        return this.lastIndex() >= 0 && this.mergesInto(this.entries.get(this.lastIndex()), resource, owner);
    }

    /**
     * A resource merges into an entry only when the item is the same, with the same components, and the owner is equal.
     */
    private boolean mergesInto(QueuedOffering entry, ItemResource resource, @Nullable UUID owner) {
        return ItemResource.of(entry.stack()).equals(resource) && Objects.equals(entry.owner(), owner);
    }

    /**
     * Journals the whole list: a rollback puts back the entries as they were before the transaction changed them.
     */
    private final class Journal extends SnapshotJournal<List<QueuedOffering>> {
        @Override
        protected List<QueuedOffering> createSnapshot() {
            return List.copyOf(OfferingQueue.this.entries);
        }

        @Override
        protected void revertToSnapshot(List<QueuedOffering> snapshot) {
            OfferingQueue.this.entries = new ArrayList<>(snapshot);
        }

        @Override
        protected void onRootCommit(List<QueuedOffering> originalState) {
            OfferingQueue.this.onChanged.run();
        }
    }
}
