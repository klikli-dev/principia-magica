// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.silo;

/**
 * The three tiers of silo. Each tier is a block of its own, and holds a number of items: the items of all kinds together never exceed the
 * capacity, see {@link SiloContents}. The block id is the tier's id.
 *
 * @param id       the block and item id, also the texture and model name.
 * @param capacity the number of items the silo holds.
 */
public enum SiloTier {
    CLAY("clay_silo", 256),
    PITCH_LINED("pitch_silo", 1024),
    GLAZED("glazed_silo", 4096);

    private final String id;
    private final int capacity;

    SiloTier(String id, int capacity) {
        this.id = id;
        this.capacity = capacity;
    }

    public String id() {
        return this.id;
    }

    /**
     * @return the number of items the silo holds, counted over all kinds.
     */
    public int capacity() {
        return this.capacity;
    }
}
