// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import com.klikli_dev.principiamagica.content.pathing.PathingShapes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * The Scribe's Desk: where seshta papyruses are solved. It is two blocks wide, like a bed. The scribe half is the one that was placed, and it
 * holds the {@link ScribesDeskBlockEntity}. The offering half lies beside it, on the side the facing turns clockwise, and both halves open
 * the same menu. The desk faces the player who placed it.
 * <p>
 * The two halves are modelled as one 32 pixel wide composition: the scribe half is the model's x 0 to 16, the offering half x 16 to 32, and the
 * front, where the player stands, is north. Each half is a normal block model, turned to the facing like any other block.
 */
public class ScribesDeskBlock extends BaseEntityBlock {
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return !PathingShapes.isTallerThanStep(state) && super.isPathfindable(state, type);
    }

    public static final MapCodec<ScribesDeskBlock> CODEC = simpleCodec(ScribesDeskBlock::new);

    public static final EnumProperty<DeskPart> PART = EnumProperty.create("part", DeskPart.class);

    /**
     * The collision of each half, modelled for north, from the art's boxes. Each half is a table with its own parts.
     */
    private static final VoxelShape SCRIBE_NORTH_SHAPE = Shapes.or(
            Block.box(1, 0, 1, 16, 12, 15),
            Block.box(3, 12, 3, 15, 14.5, 14));
    private static final VoxelShape OFFERING_NORTH_SHAPE = Shapes.or(
            Block.box(0, 0, 1, 15, 13, 15),
            Block.box(10, 12, 4, 14, 16, 8),
            Block.box(2, 12, 10, 9.5, 14, 13.5));

    /**
     * The collision of each half per facing, turned from the north shape.
     */
    private static final Map<Direction, VoxelShape> SCRIBE_SHAPES = Shapes.rotateHorizontal(SCRIBE_NORTH_SHAPE);
    private static final Map<Direction, VoxelShape> OFFERING_SHAPES = Shapes.rotateHorizontal(OFFERING_NORTH_SHAPE);

    public ScribesDeskBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(PART, DeskPart.SCRIBE));
    }

    /**
     * The side the other half of the desk lies on, seen from the half: the scribe half's partner is the offering half on the side the facing
     * turns clockwise. The model's +x is that side for a desk facing north.
     *
     * @return the horizontal direction from the given half to the other half.
     */
    public static Direction partnerSide(DeskPart part, Direction facing) {
        return part == DeskPart.SCRIBE ? facing.getClockWise() : facing.getCounterClockWise();
    }

    /**
     * @return the position of the scribe half, which holds the block entity, for the desk half at the given position.
     */
    public static BlockPos scribePos(BlockPos pos, BlockState state) {
        if (state.getValue(PART) == DeskPart.SCRIBE) {
            return pos;
        }
        return pos.relative(partnerSide(DeskPart.OFFERING, state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, PART);
    }

    /**
     * The scribe half is placed at the clicked position, facing the player. The offering half goes beside it, and the placement fails if that
     * position is outside the world border or cannot be replaced.
     */
    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockPos offeringPos = context.getClickedPos().relative(partnerSide(DeskPart.SCRIBE, facing));
        Level level = context.getLevel();
        if (!level.getWorldBorder().isWithinBounds(offeringPos) || !level.getBlockState(offeringPos).canBeReplaced(context)) {
            return null;
        }
        return this.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, facing)
                .setValue(PART, DeskPart.SCRIBE);
    }

    /**
     * Places the offering half once the scribe half is in the world.
     */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack itemStack) {
        super.setPlacedBy(level, pos, state, by, itemStack);
        if (!level.isClientSide()) {
            level.setBlock(pos.relative(partnerSide(DeskPart.SCRIBE, state.getValue(BlockStateProperties.HORIZONTAL_FACING))),
                    state.setValue(PART, DeskPart.OFFERING), 3);
            state.updateNeighbourShapes(level, pos, 3);
        }
    }

    /**
     * The half is removed with its partner: if the partner is gone, this half goes too.
     */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction directionToNeighbour, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        DeskPart part = state.getValue(PART);
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (directionToNeighbour == partnerSide(part, facing)) {
            boolean partner = neighbourState.is(this)
                    && neighbourState.getValue(PART) != part
                    && neighbourState.getValue(BlockStateProperties.HORIZONTAL_FACING) == facing;
            return partner ? state : Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, directionToNeighbour, neighbourPos, neighbourState, random);
    }

    /**
     * Breaking either half removes both. The loot is in the scribe half only, so it drops one desk item: when the offering half is broken
     * the scribe half's loot is dropped here, and the scribe half is removed without a second drop. The papyrus drops with the scribe half's
     * block entity. In creative nothing drops: the papyrus is cleared first.
     */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide()) {
            DeskPart part = state.getValue(PART);
            BlockPos scribePos = scribePos(pos, state);
            if (player.preventsBlockDrops()) {
                if (level.getBlockEntity(scribePos) instanceof ScribesDeskBlockEntity desk) {
                    desk.clearContent();
                }
            } else if (part == DeskPart.OFFERING) {
                BlockState scribeState = level.getBlockState(scribePos);
                if (scribeState.is(this)) {
                    Block.dropResources(scribeState, level, scribePos, level.getBlockEntity(scribePos), player, player.getMainHandItem());
                }
            }

            BlockPos partnerPos = pos.relative(partnerSide(part, state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
            BlockState partnerState = level.getBlockState(partnerPos);
            if (partnerState.is(this) && partnerState.getValue(PART) != part) {
                level.setBlock(partnerPos, Blocks.AIR.defaultBlockState(), 35);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Map<Direction, VoxelShape> shapes = state.getValue(PART) == DeskPart.SCRIBE ? SCRIBE_SHAPES : OFFERING_SHAPES;
        return shapes.get(state.getValue(BlockStateProperties.HORIZONTAL_FACING));
    }

    /**
     * @return the menu of the desk whose scribe half is at the given position. Its papyrus is the scribe half's block entity.
     */
    public static MenuProvider menuProvider(BlockPos scribePos) {
        return new SimpleMenuProvider((containerId, inventory, menuPlayer) -> new ScribesDeskMenu(containerId, inventory, scribePos),
                Component.translatable("block.principiamagica.scribes_desk"));
    }

    /**
     * Either half opens the menu of the scribe half, which holds the papyrus.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) {
            BlockPos scribePos = scribePos(pos, state);
            if (level.getBlockEntity(scribePos) instanceof ScribesDeskBlockEntity) {
                serverPlayer.openMenu(menuProvider(scribePos), buf -> buf.writeBlockPos(scribePos));
            }
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Only the scribe half holds a block entity, the offering half is plain.
     */
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == DeskPart.SCRIBE ? new ScribesDeskBlockEntity(pos, state) : null;
    }
}
