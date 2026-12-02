// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.sema;

import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * The vase that feeds the Sema Table through the channel on one of its sides, or {@link #NONE}. Drives the channel parts of the table model,
 * see {@link SemaTableBlock}.
 */
public enum VaseFeed implements StringRepresentable {
    NONE,
    LOTUS,
    PAPYRUS;

    /**
     * @return the feed of a vase: {@link #LOTUS} for a Lotus Vase, {@link #PAPYRUS} for a Papyrus Vase, {@link #NONE} for anything else.
     */
    public static VaseFeed of(@Nullable BlockEntity vase) {
        if (vase == null) {
            return NONE;
        }
        BlockEntityType<?> type = vase.getType();
        if (type == BlockEntityTypeRegistry.LOTUS_VASE.get()) {
            return LOTUS;
        }
        if (type == BlockEntityTypeRegistry.PAPYRUS_VASE.get()) {
            return PAPYRUS;
        }
        return NONE;
    }

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
