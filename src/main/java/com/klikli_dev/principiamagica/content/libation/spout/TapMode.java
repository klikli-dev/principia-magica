// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.spout;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * What a vessel tap drains from a processing vessel, see {@link VesselTapBlock}.
 * <ul>
 *     <li>{@link #RESULTS}: only the finished result of the pass. Raw input, a blocked vessel and a pass in progress are held back.</li>
 *     <li>{@link #ALL}: anything that is not in the middle of a pass, so input the vessel cannot process passes through.</li>
 * </ul>
 */
public enum TapMode implements StringRepresentable {
    RESULTS,
    ALL;

    /**
     * @return the mode the stylus switches to from this one.
     */
    public TapMode next() {
        return this == RESULTS ? ALL : RESULTS;
    }

    /**
     * @return the key of the mode in the language file, e.g. {@code tap.mode.results}.
     */
    public String key() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public String getSerializedName() {
        return this.key();
    }
}
