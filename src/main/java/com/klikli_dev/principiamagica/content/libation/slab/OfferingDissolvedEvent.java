// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.slab;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.Event;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * Posted on the NeoForge event bus when an item finishes dissolving in a {@link LibationSlabBlockEntity}. The item has been joined into the
 * slab's tank by then. The readings service reads the item, seshta grant their papyruses on the first one.
 * <p>
 * The owner is the player who put the item on the slab by hand. Items fed by a hopper or a pipe have no owner, so they are null.
 */
public class OfferingDissolvedEvent extends Event {
    private final Level level;
    private final BlockPos pos;
    private final @Nullable UUID owner;
    private final ItemStack stack;

    /**
     * @param level the level of the slab.
     * @param pos   the position of the slab.
     * @param owner the player who put the item on the slab by hand, or null for an item fed by a hopper or a pipe.
     * @param stack a single item of the offering that dissolved.
     */
    public OfferingDissolvedEvent(Level level, BlockPos pos, @Nullable UUID owner, ItemStack stack) {
        this.level = level;
        this.pos = pos;
        this.owner = owner;
        this.stack = stack;
    }

    public Level getLevel() {
        return this.level;
    }

    public BlockPos getPos() {
        return this.pos;
    }

    /**
     * @return the player who put the item on the slab by hand, or null if it was fed by a hopper or a pipe.
     */
    public @Nullable UUID getOwner() {
        return this.owner;
    }

    /**
     * @return a single item of the offering that dissolved. Do not modify it.
     */
    public ItemStack getStack() {
        return this.stack;
    }
}
