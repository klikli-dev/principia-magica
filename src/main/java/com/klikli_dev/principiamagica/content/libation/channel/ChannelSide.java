// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.channel;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * The state of one horizontal side of a {@link ChannelBlock}.
 * <ul>
 *     <li>{@link #NONE}: nothing connectable is there, the side is closed.</li>
 *     <li>{@link #CONNECTED}: the neighbour is connectable and the side is open, libation flows through it.</li>
 *     <li>{@link #SEALED}: the neighbour is there, but the player sealed the side. The side is closed by a clay plug, and the
 *     liquid stops at the plug.</li>
 * </ul>
 */
public enum ChannelSide implements StringRepresentable {
    NONE,
    CONNECTED,
    SEALED;

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
