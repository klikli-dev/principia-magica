// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveIndexBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.ScribalOrreryBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.mat.WorkMatBlock;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * The kinds of parts a workshop can link. A part is linked by its position, so its kind belongs to the linked position and not to the block class:
 * the same block is an ordinary container when it is not linked, and a part of its kind when it is. A part of a kind does what the kind is for, and
 * is never a container of the golems' storage. The ordinals are saved and synced: append only.
 */
public enum PartKind implements StringRepresentable {
    /**
     * A tablet shelf: nine Recipe Tablets whose recipes the workshop's golems may craft.
     */
    SHELF,
    /**
     * A machine: a block that takes items in and gives items out, for the crafts of a machine tablet, see {@link Machine}. Any block of the
     * machine tag that exposes an item capability can be marked, see {@link WorkshopParts#canMark}.
     */
    MACHINE,
    /**
     * A Slate Archive wall: the stock of the workshop, linked by its one index block. Clicking any block of a formed wall resolves to
     * the index, see {@link ArchiveIndexBlock}.
     */
    ARCHIVE,
    /**
     * A work mat: the seat of one golem at the workshop, see {@link WorkMatBlock}.
     */
    MAT,
    /**
     * A scribal orrery: the planning capacity of the workshop, see {@link ScribalOrreryBlock}.
     */
    ORRERY;

    public static final Codec<PartKind> CODEC = StringRepresentable.fromEnum(PartKind::values);

    public static final StreamCodec<ByteBuf, PartKind> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(index -> values()[index], PartKind::ordinal);

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
