// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.vessel;

import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The dregs jar catches the byproduct of a separating machine set above it, see {@link VesselBlockEntity}. Otherwise it is a plain
 * storage vessel: it holds a libation unchanged and runs no operation.
 * <p>
 * The jar shows a support under the block above it, see {@link #UP}. The support is visual only, the collision and outline stay the jar.
 */
public class DregsJarBlock extends VesselBlock {
    public static final MapCodec<DregsJarBlock> CODEC = simpleCodec(DregsJarBlock::new);

    /**
     * True while a block rests on the jar, see {@link #supports}. The model shows the support under that block.
     */
    public static final BooleanProperty UP = BooleanProperty.create("up");

    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 11, 15);

    public DregsJarBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(UP, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(UP);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(UP, supports(context.getLevel(), context.getClickedPos().above()));
    }

    /**
     * The block above changed: the support follows it.
     */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        if (direction != Direction.UP) {
            return state;
        }
        return state.setValue(UP, supports(neighbourState, level, neighbourPos));
    }

    /**
     * @return true if the block at the position rests on the jar: it is not air, it has a collision shape, and that shape does not fill
     * the bottom face. A block with a full bottom, such as a stone block, sits flush and gets no support.
     */
    private static boolean supports(BlockGetter level, BlockPos abovePos) {
        return supports(level.getBlockState(abovePos), level, abovePos);
    }

    private static boolean supports(BlockState above, BlockGetter level, BlockPos abovePos) {
        if (above.isAir()) {
            return false;
        }
        VoxelShape shape = above.getCollisionShape(level, abovePos);
        return !shape.isEmpty() && !Block.isFaceFull(shape, Direction.DOWN);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected BlockEntityType<VesselBlockEntity> blockEntityType() {
        return BlockEntityTypeRegistry.DREGS_JAR.get();
    }

    @Override
    protected VesselProperties vesselProperties() {
        return VesselProperties.DREGS_JAR;
    }
}
