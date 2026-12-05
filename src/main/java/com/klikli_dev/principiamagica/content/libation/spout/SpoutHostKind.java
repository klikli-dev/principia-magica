// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.spout;

import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlockEntity;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * The kind of host a libation spout sits on. The spout is modelled for each kind: the trough has its own colours, and the slab is the
 * default. The kind is kept in the block state, set when the spout is placed and when its host changes.
 */
public enum SpoutHostKind implements StringRepresentable {
    SLAB,
    TROUGH;

    /**
     * @return the kind of the host, the libation slab for any other host.
     */
    public static SpoutHostKind of(@Nullable BlockEntity host) {
        return host instanceof ImbuingTroughBlockEntity ? TROUGH : SLAB;
    }

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
