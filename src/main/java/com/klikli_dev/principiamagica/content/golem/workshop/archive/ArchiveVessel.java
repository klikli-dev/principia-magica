// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.archive;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * One order's slates in one formed wall, acting as one combined vessel. A kind merges into its partial stack across the slates and
 * extracts from its partial stack first, so there is at most one partial stack per kind for the whole vessel, not one per block. The
 * fragmentation allowance is therefore per additional wall, not per block.
 */
public final class ArchiveVessel {

    private final List<ArchiveSlateBlockEntity> slates;

    public ArchiveVessel(List<ArchiveSlateBlockEntity> slates) {
        this.slates = List.copyOf(slates);
    }

    public List<ArchiveSlateBlockEntity> slates() {
        return this.slates;
    }

    public boolean isEmpty() {
        return this.slates.isEmpty();
    }

    public int slots() {
        int slots = 0;
        for (ArchiveSlateBlockEntity slate : this.slates) {
            slots += slate.slots();
        }
        return slots;
    }

    public int usedSlots() {
        int used = 0;
        for (ArchiveSlateBlockEntity slate : this.slates) {
            used += slate.usedSlots();
        }
        return used;
    }

    public int used() {
        int used = 0;
        for (ArchiveSlateBlockEntity slate : this.slates) {
            used += slate.used();
        }
        return used;
    }

    public boolean hasOverflow() {
        for (ArchiveSlateBlockEntity slate : this.slates) {
            if (slate.hasOverflow()) {
                return true;
            }
        }
        return false;
    }

    public int count(ItemStack like) {
        int count = 0;
        for (ArchiveSlateBlockEntity slate : this.slates) {
            count += slate.count(like);
        }
        return count;
    }

    /**
     * @return how many of the kind this vessel can take right now, over all its slates, counting partial stacks and free slots
     */
    public int room(ItemStack stack) {
        if (stack.isEmpty() || this.hasOverflow()) {
            return 0;
        }
        long room = 0;
        for (ArchiveSlateBlockEntity slate : this.slates) {
            room += slate.contents().room(stack);
        }
        return (int) Math.min(Integer.MAX_VALUE, room);
    }

    /**
     * @return the kinds the vessel holds, each once, in the order the slates hold them
     */
    public List<ArchiveContents.Entry> entries() {
        List<ArchiveContents.Entry> entries = new ArrayList<>();
        for (ArchiveSlateBlockEntity slate : this.slates) {
            for (ArchiveContents.Entry entry : slate.entries()) {
                add(entries, entry.item(), entry.count());
            }
        }
        return List.copyOf(entries);
    }

    private static void add(List<ArchiveContents.Entry> entries, ItemStack item, int count) {
        for (int index = 0; index < entries.size(); index++) {
            ArchiveContents.Entry existing = entries.get(index);
            if (ItemStack.isSameItemSameComponents(existing.item(), item)) {
                entries.set(index, new ArchiveContents.Entry(existing.item(), existing.count() + count));
                return;
            }
        }
        entries.add(new ArchiveContents.Entry(item.copyWithCount(1), count));
    }

    /**
     * Puts items into the vessel, as many as fit, up to the amount. Existing partial stacks of the kind are filled across all slates
     * first, then empty slots take full stacks, so at most one partial stack per kind exists in the vessel. Refused while any slate has
     * overflow.
     */
    public int insert(ItemStack stack, int amount) {
        if (stack.isEmpty() || amount <= 0 || this.hasOverflow()) {
            return 0;
        }
        int remaining = amount;
        for (ArchiveSlateBlockEntity slate : this.slates) {
            if (remaining <= 0) {
                break;
            }
            int room = slate.contents().partialRoom(stack);
            if (room > 0) {
                remaining -= slate.contents().insert(stack, Math.min(remaining, room));
            }
        }
        for (ArchiveSlateBlockEntity slate : this.slates) {
            if (remaining <= 0) {
                break;
            }
            int room = slate.contents().room(stack);
            if (room > 0) {
                remaining -= slate.contents().insert(stack, Math.min(remaining, room));
            }
        }
        int accepted = amount - remaining;
        if (accepted > 0) {
            this.changed();
        }
        return accepted;
    }

    /**
     * Takes items of the kind out of the vessel, as many as there are, up to the amount. Partial stacks of the kind are taken first
     * across the slates, then full stacks, so at most one partial stack remains.
     */
    public int extract(ItemStack like, int amount) {
        if (like.isEmpty() || amount <= 0) {
            return 0;
        }
        int remaining = amount;
        int taken = 0;
        for (ArchiveSlateBlockEntity slate : this.slates) {
            if (remaining <= 0) {
                break;
            }
            int partial = slate.contents().partialCount(like);
            if (partial > 0) {
                int moved = slate.contents().extract(like, Math.min(remaining, partial));
                remaining -= moved;
                taken += moved;
            }
        }
        for (ArchiveSlateBlockEntity slate : this.slates) {
            if (remaining <= 0) {
                break;
            }
            if (slate.count(like) > 0) {
                int moved = slate.contents().extract(like, remaining);
                remaining -= moved;
                taken += moved;
            }
        }
        if (taken > 0) {
            this.changed();
        }
        return taken;
    }

    private void changed() {
        for (ArchiveSlateBlockEntity slate : this.slates) {
            slate.changed();
        }
    }

    /**
     * Starts a transaction over all slates of the vessel. Committing keeps the changes; closing without a commit puts every slate back
     * as it was.
     */
    public Transaction begin() {
        List<ArchiveContents.Transaction> inner = new ArrayList<>(this.slates.size());
        for (ArchiveSlateBlockEntity slate : this.slates) {
            inner.add(slate.contents().begin());
        }
        return new Transaction(this, inner);
    }

    public static final class Transaction implements AutoCloseable {

        private final ArchiveVessel vessel;
        private final List<ArchiveContents.Transaction> inner;

        private Transaction(ArchiveVessel vessel, List<ArchiveContents.Transaction> inner) {
            this.vessel = vessel;
            this.inner = inner;
        }

        public void commit() {
            for (ArchiveContents.Transaction transaction : this.inner) {
                transaction.commit();
            }
        }

        @Override
        public void close() {
            for (ArchiveContents.Transaction transaction : this.inner) {
                transaction.close();
            }
            this.vessel.changed();
        }
    }
}
