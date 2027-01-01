// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.block;

import com.klikli_dev.principiamagica.content.pathing.PathingShapes;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A stackable architectural obelisk placed in mirrored pairs around a Meridian Dais:
 * <ul>
 *     <li><b>Alabaster:</b> +2.0 Ma'at per mirrored pair.</li>
 *     <li><b>Brass:</b> +15% ritual step speed per mirrored pair (capped at +45%).</li>
 *     <li><b>Lapis:</b> -10% Ka cost per mirrored pair (capped at -30%).</li>
 * </ul>
 * A single block of the same kind stacks vertically. A run of fewer than three cells is a plain block; three or more
 * cells form an obelisk with a base, shaft and cap. A matched mirrored pair needs complete obelisks of the same kind and
 * the same height. An unmatched complete obelisk penalises Ma'at by -1.0; incomplete stacks have no effect.
 */
public class MeridianObeliskBlock extends Block {

    public enum Kind {
        ALABASTER,
        BRASS,
        LAPIS,
        ELECTRUM
    }

    public enum Form implements StringRepresentable {
        BLOCK,
        BASE,
        SHAFT,
        CAP;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public static final int COMPLETE_HEIGHT = 3;
    public static final EnumProperty<Form> FORM = EnumProperty.create("form", Form.class);

    private static final int FORM_UPDATE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE;

    private static final VoxelShape BLOCK_SHAPE = Shapes.block();
    private static final VoxelShape BASE_SHAPE = Shapes.or(
            Block.box(0, 0, 0, 16, 4, 16),
            Block.box(1, 4, 1, 15, 7, 15),
            Block.box(2, 7, 2, 14, 16, 14));
    private static final VoxelShape SHAFT_SHAPE = Block.box(2, 0, 2, 14, 16, 14);
    private static final VoxelShape CAP_SHAPE = Shapes.or(
            Block.box(2, 0, 2, 14, 5, 14),
            Block.box(4, 5, 4, 12, 10, 12),
            Block.box(6, 10, 6, 10, 16, 10));

    private final Kind kind;

    public MeridianObeliskBlock(BlockBehaviour.Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
        this.registerDefaultState(this.stateDefinition.any().setValue(FORM, Form.BLOCK));
    }

    public Kind kind() {
        return this.kind;
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(props -> new MeridianObeliskBlock(props, this.kind));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FORM);
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return context.getItemInHand().is(this.asItem());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FORM)) {
            case BLOCK -> BLOCK_SHAPE;
            case BASE -> BASE_SHAPE;
            case SHAFT -> SHAFT_SHAPE;
            case CAP -> CAP_SHAPE;
        };
    }

    /**
     * Only the plain block form occludes neighbouring faces. The base, shaft and cap are open shapes for culling and light.
     */
    @Override
    protected VoxelShape getOcclusionShape(BlockState state) {
        return state.getValue(FORM) == Form.BLOCK ? BLOCK_SHAPE : Shapes.empty();
    }

    /**
     * @return the height of the complete obelisk whose base cell is at {@code basePos}, or 0 if that cell is not the
     * base of a complete same-kind obelisk.
     */
    public int heightIfComplete(BlockGetter level, BlockPos basePos) {
        BlockState baseState = level.getBlockState(basePos);
        if (!baseState.is(this) || baseState.getValue(FORM) != Form.BASE) {
            return 0;
        }
        if (level.getBlockState(basePos.below()).is(this)) {
            return 0;
        }
        int height = 0;
        BlockPos.MutableBlockPos cursor = basePos.mutable();
        while (cursor.getY() < level.getMaxY() && level.getBlockState(cursor).is(this)) {
            height++;
            cursor.move(Direction.UP);
        }
        if (height < COMPLETE_HEIGHT) {
            return 0;
        }
        BlockState topState = level.getBlockState(basePos.above(height - 1));
        return topState.is(this) && topState.getValue(FORM) == Form.CAP ? height : 0;
    }

    private static Form formFor(int height, int index) {
        if (height < COMPLETE_HEIGHT) {
            return Form.BLOCK;
        }
        if (index == 0) {
            return Form.BASE;
        }
        return index == height - 1 ? Form.CAP : Form.SHAFT;
    }

    /**
     * Re-evaluates the whole vertical run of this block kind that contains {@code from}. Form changes use flags that
     * neither notify neighbours nor run onPlace again, so a single mutation does not cascade.
     */
    private void refreshRun(ServerLevel level, BlockPos from) {
        if (!level.getBlockState(from).is(this)) {
            return;
        }
        BlockPos.MutableBlockPos bottom = from.mutable();
        while (bottom.getY() > level.getMinY()) {
            BlockPos below = bottom.below();
            if (!level.getBlockState(below).is(this)) {
                break;
            }
            bottom.move(Direction.DOWN);
        }

        List<BlockPos> run = new ArrayList<>();
        BlockPos.MutableBlockPos cursor = bottom.mutable();
        while (cursor.getY() < level.getMaxY() && level.getBlockState(cursor).is(this)) {
            run.add(cursor.immutable());
            cursor.move(Direction.UP);
        }

        int height = run.size();
        for (int i = 0; i < height; i++) {
            BlockPos cell = run.get(i);
            BlockState current = level.getBlockState(cell);
            if (!current.is(this)) {
                continue;
            }
            Form form = formFor(height, i);
            if (current.getValue(FORM) != form) {
                level.setBlock(cell, current.setValue(FORM, form), FORM_UPDATE_FLAGS);
            }
        }
    }

    private void refreshAround(ServerLevel level, BlockPos pos) {
        BlockPos below = pos.below();
        if (level.getBlockState(below).is(this)) {
            this.refreshRun(level, below);
        }
        BlockPos above = pos.above();
        if (level.getBlockState(above).is(this)) {
            this.refreshRun(level, above);
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level instanceof ServerLevel serverLevel) {
            this.refreshRun(serverLevel, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        this.refreshAround(level, pos);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, @Nullable Orientation orientation, boolean movedByPiston) {
        if (level instanceof ServerLevel serverLevel && state.is(this)) {
            this.refreshRun(serverLevel, pos);
        }
        super.neighborChanged(state, level, pos, neighborBlock, orientation, movedByPiston);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        if (direction.getAxis() == Direction.Axis.Y && level instanceof ServerLevel serverLevel && state.is(this)) {
            this.refreshRun(serverLevel, pos);
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return !PathingShapes.isTallerThanStep(state) && super.isPathfindable(state, type);
    }
}
