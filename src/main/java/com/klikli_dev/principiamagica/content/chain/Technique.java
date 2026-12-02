// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.chain;

import java.util.List;
import java.util.Locale;

/**
 * A technique is a variant of a machine's operation. A machine runs one technique at a time, cycled with the copper stylus. Only the
 * machines with more than one technique in their properties can change it.
 * <ul>
 *     <li>{@link #STANDARD}: the basic operation of the machine (distillation, union, purification, storage)</li>
 *     <li>{@link #BALANCED}: Wabet Basin and Steeping Jar, the remnant is drawn off as a separate Libation</li>
 * </ul>
 */
public enum Technique {
    STANDARD,
    BALANCED;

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
     * @return the key of the technique in the language file, e.g. {@code technique.principiamagica.balanced}.
     */
    public String key() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    /**
     * Reads a stored technique by its name. A name that is no longer a technique, like the techniques removed from the game, reads as
     * {@link #STANDARD}, so old saves still load.
     *
     * @return the technique with the name, or {@link #STANDARD} if there is none.
     */
    public static Technique parse(String name) {
        for (Technique technique : values()) {
            if (technique.name().equals(name)) {
                return technique;
            }
        }
        return STANDARD;
    }
}
