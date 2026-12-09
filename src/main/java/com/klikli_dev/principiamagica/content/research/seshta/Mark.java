// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.seshta;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * How close a probe principle is to a hidden gap principle, see {@link Marks#of}. Declared from weakest to strongest.
 */
public enum Mark implements StringRepresentable {
    /**
     * The probe shares no primal with the gap.
     */
    NONE,
    /**
     * The probe shares at least one primal with the gap.
     */
    KIN,
    /**
     * The probe is the light or dark twin of the gap: the same primals, the other aspect.
     */
    TWIN,
    /**
     * The probe is the gap principle.
     */
    EXACT;

    public static final Codec<Mark> CODEC = StringRepresentable.fromEnum(Mark::values);

    /**
     * @return true if this mark is stronger than the other one.
     */
    public boolean isStrongerThan(Mark other) {
        return this.compareTo(other) > 0;
    }

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
