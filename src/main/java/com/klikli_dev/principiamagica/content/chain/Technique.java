// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.chain;

import java.util.List;
import java.util.Locale;

/**
 * A technique is a variant of a machine's operation. Each machine runs one technique at a time, cycled with the copper stylus.
 * <ul>
 *     <li>{@link #STANDARD}: the basic operation of the machine (distillation, union, dissolution, purification, storage)</li>
 *     <li>{@link #REVERSE}: Alembic, the last link moves to the front</li>
 *     <li>{@link #DIRECTED}: Wabet Basin and Steeping Jar, unites the pair that makes the filter Compound</li>
 *     <li>{@link #BALANCED}: Wabet Basin and Steeping Jar, the remnant is drawn off as a separate Libation</li>
 *     <li>{@link #SEALING}: Libation Slab, opposed Principles are kept apart by Bitumen instead of annulling</li>
 * </ul>
 */
public enum Technique {
    STANDARD,
    REVERSE,
    DIRECTED,
    BALANCED,
    SEALING;

    /**
     * @return the technique after this one in the given options, wrapping around. The first option if this one is not an option.
     */
    public Technique next(List<Technique> options) {
        int index = options.indexOf(this);
        if (index < 0) {
            return options.getFirst();
        }
        return options.get((index + 1) % options.size());
    }

    /**
     * @return the key of the technique in the language file, e.g. {@code technique.principiamagica.reverse}.
     */
    public String key() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
