// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.archive;

import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.Optional;

/**
 * The block entity of an {@link ArchiveIndexBlock}: the shape of the formed wall it is the index of, if it is formed. The index has no
 * slots; the wall's slates hold the items. The dial's angle is a client-only animation value, turning slowly while an order uses the wall.
 */
public class ArchiveIndexBlockEntity extends BlockEntity {

    private static final String WALL_KEY = "wall";

    private static final float DIAL_STEP_DEGREES = 0.5F;

    private Optional<ArchiveWallShape> shape = Optional.empty();
    private float dialAngle;
    private long dialTick = Long.MIN_VALUE;

    public ArchiveIndexBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.ARCHIVE_INDEX.get(), pos, state);
    }

    /**
     * @return the formed wall's shape, or empty while this index is not part of a formed wall
     */
    public Optional<ArchiveWallShape> shape() {
        return this.shape;
    }

    /**
     * Sets the formed wall's shape, or clears it when the wall is gone.
     */
    public void setShape(Optional<ArchiveWallShape> shape) {
        Optional<ArchiveWallShape> updated = shape == null ? Optional.empty() : shape;
        if (!this.shape.equals(updated)) {
            this.shape = updated;
            this.setChanged();
        }
    }

    /**
     * @return the dial angle for rendering, in degrees around the z axis through the block centre
     */
    public float dialAngle() {
        return this.dialAngle;
    }

    /**
     * Advances the client dial while the index is active. A slow turn that stops where it is when the wall becomes idle.
     */
    public static void clientTick(Level level, BlockPos pos, BlockState state, ArchiveIndexBlockEntity entity) {
        if (!level.isClientSide()) {
            return;
        }
        long now = level.getGameTime();
        if (entity.dialTick == now) {
            return;
        }
        entity.dialTick = now;
        if (state.getValue(ArchiveIndexBlock.ACTIVE)) {
            entity.dialAngle = (entity.dialAngle + DIAL_STEP_DEGREES) % 360.0F;
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel server) {
            BlockState state = this.getBlockState();
            if (this.shape.isPresent() && state.getBlock() instanceof ArchiveIndexBlock) {
                ArchiveWalls.reconcileOrQueue(server, new ArchiveWall(this.worldPosition,
                        state.getValue(BlockStateProperties.HORIZONTAL_FACING), this.shape.get()));
            }
            ArchiveWalls.refreshActive(server, this.worldPosition);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.shape = input.read(WALL_KEY, ArchiveWallShape.CODEC);
        if (this.shape == null) {
            this.shape = Optional.empty();
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.shape.ifPresent(shape -> output.store(WALL_KEY, ArchiveWallShape.CODEC, shape));
    }
}
