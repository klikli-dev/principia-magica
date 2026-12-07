// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workplace;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * A work area: a box on the XZ plane spanning {@code minY} to {@code maxY}.
 * <p>
 * The 8 corners of the box are the handles the stylus picks up, lifts and erases by. Each corner block belongs to one footprint only.
 * A <b>flat</b> footprint ({@code minY == maxY}) has no height of its own. A <b>volume</b> footprint ({@code minY < maxY}) spans
 * its corners. Both get the job's reach around their box, see {@link #zone}.
 * <p>
 * The dimension is empty for a footprint of a relative workplace (the imprint clipboard), which takes the dimension of the place it is
 * pasted in, see {@code StylusActions.stampDimension}.
 *
 * @param minX      smallest X of the rectangle, inclusive
 * @param minZ      smallest Z of the rectangle, inclusive
 * @param maxX      largest X of the rectangle, inclusive
 * @param maxZ      largest Z of the rectangle, inclusive
 * @param minY      lowest Y of the box, inclusive
 * @param maxY      highest Y of the box, inclusive
 * @param dimension the dimension the footprint is in, or empty for a relative footprint
 */
public record WorkFootprint(
        int minX,
        int minZ,
        int maxX,
        int maxZ,
        int minY,
        int maxY,
        Optional<ResourceKey<Level>> dimension
) {

    public static final int MAX_SIZE = 64;

    /**
     * The Y range a footprint or corner can be moved within, the build limits of the overworld.
     */
    public static final int MIN_Y = -64;
    public static final int MAX_Y = 320;

    /**
     * The vertical reach used for golems without a job, e.g. when erasing: the widest reach of any job.
     */
    public static final int DEFAULT_BELOW = 0;
    public static final int DEFAULT_ABOVE = 3;

    public static final Codec<WorkFootprint> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("min_x").forGetter(WorkFootprint::minX),
            Codec.INT.fieldOf("min_z").forGetter(WorkFootprint::minZ),
            Codec.INT.fieldOf("max_x").forGetter(WorkFootprint::maxX),
            Codec.INT.fieldOf("max_z").forGetter(WorkFootprint::maxZ),
            Codec.INT.fieldOf("min_y").forGetter(WorkFootprint::minY),
            Codec.INT.fieldOf("max_y").forGetter(WorkFootprint::maxY),
            Level.RESOURCE_KEY_CODEC.optionalFieldOf("dimension").forGetter(WorkFootprint::dimension)
    ).apply(instance, WorkFootprint::new));

    private static final StreamCodec<ByteBuf, Optional<ResourceKey<Level>>> DIMENSION_STREAM_CODEC = ByteBufCodecs.optional(ResourceKey.streamCodec(Registries.DIMENSION));

    public static final StreamCodec<ByteBuf, WorkFootprint> STREAM_CODEC = StreamCodec.of(
            (buf, footprint) -> {
                ByteBufCodecs.VAR_INT.encode(buf, footprint.minX());
                ByteBufCodecs.VAR_INT.encode(buf, footprint.minZ());
                ByteBufCodecs.VAR_INT.encode(buf, footprint.maxX());
                ByteBufCodecs.VAR_INT.encode(buf, footprint.maxZ());
                ByteBufCodecs.VAR_INT.encode(buf, footprint.minY());
                ByteBufCodecs.VAR_INT.encode(buf, footprint.maxY());
                DIMENSION_STREAM_CODEC.encode(buf, footprint.dimension());
            },
            buf -> new WorkFootprint(
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    DIMENSION_STREAM_CODEC.decode(buf)
            )
    );

    /**
     * A box footprint without a dimension, spanned between two corners.
     */
    public static WorkFootprint ofBox(BlockPos a, BlockPos b) {
        return new WorkFootprint(
                Math.min(a.getX(), b.getX()),
                Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()),
                Math.max(a.getZ(), b.getZ()),
                Math.min(a.getY(), b.getY()),
                Math.max(a.getY(), b.getY()),
                Optional.empty()
        );
    }

    public static WorkFootprint ofBox(BlockPos a, BlockPos b, ResourceKey<Level> dimension) {
        return ofBox(a, b).withDimension(dimension);
    }

    /**
     * A default flat footprint centred on the column of the anchor, with no dimension.
     */
    public static WorkFootprint centered(BlockPos anchor, int radius, int groundY) {
        return new WorkFootprint(
                anchor.getX() - radius, anchor.getZ() - radius,
                anchor.getX() + radius, anchor.getZ() + radius,
                groundY, groundY, Optional.empty()
        );
    }

    public boolean isInDimension(ResourceKey<Level> levelDimension) {
        return this.dimension.isEmpty() || this.dimension.get().equals(levelDimension);
    }

    public WorkFootprint withDimension(ResourceKey<Level> levelDimension) {
        return new WorkFootprint(this.minX, this.minZ, this.maxX, this.maxZ, this.minY, this.maxY, Optional.of(levelDimension));
    }

    public int width() {
        return this.maxX - this.minX + 1;
    }

    public int depth() {
        return this.maxZ - this.minZ + 1;
    }

    public int height() {
        return this.maxY - this.minY + 1;
    }

    /**
     * @return whether both corners are at the same height. Flat footprints get the job's reach, see {@link #zone}.
     */
    public boolean isFlat() {
        return this.minY == this.maxY;
    }

    public boolean isTooLarge() {
        return this.width() > MAX_SIZE || this.depth() > MAX_SIZE || this.height() > MAX_SIZE;
    }

    public boolean isOutOfBounds() {
        return this.minY < MIN_Y || this.maxY > MAX_Y;
    }

    /**
     * @return whether the column of pos is inside the rectangle, regardless of height
     */
    public boolean containsColumn(BlockPos pos) {
        return pos.getX() >= this.minX && pos.getX() <= this.maxX && pos.getZ() >= this.minZ && pos.getZ() <= this.maxZ;
    }

    /**
     * The effective box of the footprint for a job that reaches {@code below} blocks below and {@code above} blocks above
     * the footprint. This is the only place where the footprint is converted to a box. The box spans from
     * {@code minY - below} to {@code maxY + above}, so a flat footprint (height 1) is the special case where both corners
     * share a level. A volume is padded the same way, so the job's reach still covers the crops above its top layer.
     */
    public WorkZone zone(int below, int above) {
        return WorkZone.of(
                new BlockPos(this.minX, this.minY - below, this.minZ),
                new BlockPos(this.maxX, this.maxY + above, this.maxZ)
        );
    }

    /**
     * Moves the whole footprint up or down. The move is clamped to {@link #MIN_Y}..{@link #MAX_Y}.
     *
     * @return the moved footprint
     */
    public WorkFootprint moved(int delta) {
        int shift = this.clampShift(delta);
        return new WorkFootprint(this.minX, this.minZ, this.maxX, this.maxZ, this.minY + shift, this.maxY + shift, this.dimension);
    }

    private int clampShift(int delta) {
        int low = MIN_Y - this.minY;
        int high = MAX_Y - this.maxY;
        return low > high ? 0 : Math.clamp(delta, low, high);
    }

    public static boolean isValidCorner(int cornerIndex) {
        return cornerIndex >= 0 && cornerIndex < 8;
    }

    public static boolean isTopCorner(int cornerIndex) {
        return (cornerIndex & 2) != 0;
    }

    public static int oppositeCorner(int cornerIndex) {
        return cornerIndex ^ 7;
    }

    /**
     * @return the inclusive block coordinate of one of the 8 box corners (bit 0 = X, bit 1 = Y, bit 2 = Z)
     */
    public BlockPos cornerBlock(int cornerIndex) {
        return new BlockPos(
                (cornerIndex & 1) == 0 ? this.minX : this.maxX,
                (cornerIndex & 2) == 0 ? this.minY : this.maxY,
                (cornerIndex & 4) == 0 ? this.minZ : this.maxZ
        );
    }

    /**
     * @return the blocks of the 8 box corners. A flat footprint has fewer distinct blocks, since its corners share a level. Two corners of different
     * footprints must never share a block, see {@link Workplace#cornerBlockCollides}.
     */
    public Set<BlockPos> cornerBlocks() {
        Set<BlockPos> corners = new HashSet<>();
        for (int i = 0; i < 8; i++) {
            corners.add(this.cornerBlock(i));
        }
        return corners;
    }

    /**
     * Moves the Y level of the face containing {@code cornerIndex} by {@code delta}.
     * If moving a top corner below {@code minY} or a bottom corner above {@code maxY}, the bounds cross over cleanly
     * so the moved face becomes the new opposite face.
     */
    public WorkFootprint resizeCornerY(int cornerIndex, int delta) {
        if (delta == 0 || !isValidCorner(cornerIndex)) {
            return this;
        }

        int movingY = isTopCorner(cornerIndex) ? this.maxY : this.minY;
        int fixedY = isTopCorner(cornerIndex) ? this.minY : this.maxY;
        int newMovingY = movingY + delta;
        int newMinY = Math.min(newMovingY, fixedY);
        int newMaxY = Math.max(newMovingY, fixedY);

        return new WorkFootprint(this.minX, this.minZ, this.maxX, this.maxZ, newMinY, newMaxY, this.dimension);
    }

    public WorkFootprint offset(int dx, int dy, int dz) {
        return new WorkFootprint(
                this.minX + dx, this.minZ + dz, this.maxX + dx, this.maxZ + dz,
                this.minY + dy, this.maxY + dy,
                this.dimension
        );
    }
}
