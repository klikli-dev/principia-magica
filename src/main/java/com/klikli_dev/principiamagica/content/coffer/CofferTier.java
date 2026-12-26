// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.coffer;

/**
 * The three tiers of coffer. Each tier is one block, with its own size. The block id is the tier's id.
 *
 * @param id      the block and item id, also the texture and model name.
 * @param columns the slot columns of the coffer.
 * @param rows    the slot rows of the coffer.
 */
public enum CofferTier {
    CLAY("clay_coffer", 9, 4),
    PITCH_LINED("pitch_lined_coffer", 9, 6),
    GLAZED("glazed_coffer", 13, 6);

    private final String id;
    private final int columns;
    private final int rows;

    CofferTier(String id, int columns, int rows) {
        this.id = id;
        this.columns = columns;
        this.rows = rows;
    }

    public String id() {
        return this.id;
    }

    public int columns() {
        return this.columns;
    }

    public int rows() {
        return this.rows;
    }

    /**
     * @return the number of slots of the coffer.
     */
    public int slots() {
        return this.columns * this.rows;
    }
}
