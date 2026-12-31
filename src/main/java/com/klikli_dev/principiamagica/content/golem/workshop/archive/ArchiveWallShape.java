// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.archive;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * The size of a formed wall and the position of its index inside it: x counts columns from the viewer's left, y counts rows from the
 * bottom. Width and height keep the rules of {@link ArchiveStructure}.
 */
public record ArchiveWallShape(int width, int height, int indexX, int indexY) {

    public static final Codec<ArchiveWallShape> CODEC = RecordCodecBuilder.<Fields>create(instance -> instance.group(
            Codec.intRange(ArchiveStructure.MIN_WIDTH, ArchiveStructure.MAX_WIDTH).fieldOf("width").forGetter(Fields::width),
            Codec.intRange(ArchiveStructure.MIN_HEIGHT, ArchiveStructure.MAX_HEIGHT).fieldOf("height").forGetter(Fields::height),
            Codec.intRange(0, ArchiveStructure.MAX_WIDTH - 1).fieldOf("index_x").forGetter(Fields::indexX),
            Codec.intRange(0, ArchiveStructure.MAX_HEIGHT - 1).fieldOf("index_y").forGetter(Fields::indexY)
    ).apply(instance, Fields::new)).flatXmap(ArchiveWallShape::fromFields,
            shape -> DataResult.success(new Fields(shape.width(), shape.height(), shape.indexX(), shape.indexY())));

    private record Fields(int width, int height, int indexX, int indexY) {
    }

    /**
     * Validates the index position against the size as a decode error, so inconsistent saved data degrades to an unformed wall rather than
     * throwing.
     */
    private static DataResult<ArchiveWallShape> fromFields(Fields fields) {
        if (fields.indexX() < 0 || fields.indexX() >= fields.width() || fields.indexY() < 0 || fields.indexY() >= fields.height()) {
            return DataResult.error(() -> "Archive index " + fields.indexX() + "," + fields.indexY() + " lies outside "
                    + fields.width() + "x" + fields.height());
        }
        return DataResult.success(new ArchiveWallShape(fields.width(), fields.height(), fields.indexX(), fields.indexY()));
    }

    public ArchiveWallShape {
        if (width < ArchiveStructure.MIN_WIDTH || width > ArchiveStructure.MAX_WIDTH
                || height < ArchiveStructure.MIN_HEIGHT || height > ArchiveStructure.MAX_HEIGHT) {
            throw new IllegalArgumentException("Invalid archive wall size " + width + "x" + height);
        }
        if (indexX < 0 || indexX >= width || indexY < 0 || indexY >= height) {
            throw new IllegalArgumentException("Archive index " + indexX + "," + indexY + " lies outside " + width + "x" + height);
        }
    }

    public int columns() {
        return this.width;
    }

    public int rows() {
        return this.height;
    }

    /**
     * @return the number of slate blocks in a wall of this shape: every wall block but the index
     */
    public int slateCount() {
        return this.width * this.height - 1;
    }

    /**
     * @return the number of slots the slates of a wall of this shape hold together
     */
    public int slots() {
        return this.slateCount() * ArchiveSlateBlockEntity.SLOTS;
    }
}
