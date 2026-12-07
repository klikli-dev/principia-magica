// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * The two halves of a {@link ScribesDeskBlock}, like the head and the foot of a bed. The scribe half is the one that was placed: it holds
 * the {@link ScribesDeskBlockEntity}, and it drops the desk item. The offering half is beside it, and has nothing of its own.
 */
public enum DeskPart implements StringRepresentable {
    SCRIBE,
    OFFERING;

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
