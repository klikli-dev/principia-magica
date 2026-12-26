// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.lift;

import com.klikli_dev.principiamagica.content.libation.LibationDrain;
import com.klikli_dev.principiamagica.content.pathing.PathingShapes;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlock;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelConnectable;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelSide;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The riser: a vertical pipe stacked on a {@link FireLiftBlock}. It holds no libation, it is only the path the lift pumps along.
 * <ul>
 *     <li>A side with a connected channel is an outlet: the lift delivers into that channel. The riser never takes libation from a
 *     channel, the flow is riser to channel only.</li>
 *     <li>The topmost riser shows its cap when nothing is above it, and no insert target, so the pipe is closed. With an insert
 *     target above it, the top is open and the lift delivers into the target.</li>
 * </ul>
 * The outlets and the cap are block states, kept up to date by {@link #refresh} on a scheduled tick, as the channel does.
 */
public class FireRiserBlock extends BaseEntityBlock implements ChannelConnectable {
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return !PathingShapes.isTallerThanStep(state) && super.isPathfindable(state, type);
    }

    public static final MapCodec<FireRiserBlock> CODEC = simpleCodec(FireRiserBlock::new);

    public static final BooleanProperty OUTLET_NORTH = BooleanProperty.create("outlet_north");
    public static final BooleanProperty OUTLET_EAST = BooleanProperty.create("outlet_east");
    public static final BooleanProperty OUTLET_SOUTH = BooleanProperty.create("outlet_south");
    public static final BooleanProperty OUTLET_WEST = BooleanProperty.create("outlet_west");
    public static final BooleanProperty CAP = BooleanProperty.create("cap");

    /**
     * The pipe of the riser, and its band. Each box is x1, y1, z1, x2, y2, z2 in pixels, in the model for north.
     */
    private static final double[][] PIPE_BOXES = {
            {5, 0, 5, 11, 16, 11},
            {4, 8, 4, 12, 10, 12}
    };
    /**
     * The trough of an outlet, from the model of the outlet for north: the floor and walls of the trough, and the nozzle with its roof.
     */
    private static final double[][] OUTLET_BOXES = {
            {3, 0, 0, 13, 2, 3},
            {3, 2, 0, 5, 5, 3},
            {11, 2, 0, 13, 5, 3},
            {5, 0, 3, 11, 2, 5},
            {5, 2, 3, 6, 5, 5},
            {10, 2, 3, 11, 5, 5},
            {5, 5, 3, 11, 6, 5},
            {6, 2, 4, 10, 5, 5}
    };

    /**
     * One shape per combination of outlets, bit i for the i-th of {@link Direction.Plane#HORIZONTAL}.
     */
    private static final VoxelShape[] SHAPES = buildShapes();

    public FireRiserBlock(BlockBehaviour.Properties properties) {
        super(properties);
        // Boolean properties take true from any() unless set, so every boolean is set here: no outlets and no cap
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(OUTLET_NORTH, false)
                .setValue(OUTLET_EAST, false)
                .setValue(OUTLET_SOUTH, false)
                .setValue(OUTLET_WEST, false)
                .setValue(CAP, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FireRiserBlockEntity(pos, state);
    }

    /**
     * The riser takes its outlets and its cap from the neighbours at once, see {@link #connect}.
     */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return connect(context.getLevel(), context.getClickedPos(), this.defaultBlockState());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OUTLET_NORTH, OUTLET_EAST, OUTLET_SOUTH, OUTLET_WEST, CAP);
    }

    /**
     * @return the property of the outlet on the side, the side is the horizontal direction from the riser to the channel.
     */
    public static BooleanProperty outletProperty(Direction side) {
        return switch (side) {
            case NORTH -> OUTLET_NORTH;
            case EAST -> OUTLET_EAST;
            case SOUTH -> OUTLET_SOUTH;
            case WEST -> OUTLET_WEST;
            default -> throw new IllegalArgumentException("Not a horizontal side: " + side);
        };
    }

    /**
     * A riser takes a channel on every side.
     */
    @Override
    public boolean connectsSide(BlockState state, Direction towardsChannel) {
        return true;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int mask = 0;
        int bit = 1;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (state.getValue(outletProperty(side))) {
                mask |= bit;
            }
            bit <<= 1;
        }
        return SHAPES[mask];
    }

    private static VoxelShape[] buildShapes() {
        VoxelShape[] shapes = new VoxelShape[16];
        for (int mask = 0; mask < shapes.length; mask++) {
            VoxelShape shape = addBoxes(Shapes.empty(), PIPE_BOXES, Direction.NORTH);
            int bit = 1;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if ((mask & bit) != 0) {
                    shape = addBoxes(shape, OUTLET_BOXES, side);
                }
                bit <<= 1;
            }
            shapes[mask] = shape;
        }
        return shapes;
    }

    private static VoxelShape addBoxes(VoxelShape shape, double[][] boxes, Direction side) {
        VoxelShape result = shape;
        for (double[] box : boxes) {
            double[] r = rotate(box, side);
            result = Shapes.or(result, Block.box(r[0], r[1], r[2], r[3], r[4], r[5]));
        }
        return result;
    }

    /**
     * Turns a box of the north model to the side, a quarter turn clockwise per step as seen from above, the same turn as the blockstate.
     */
    private static double[] rotate(double[] box, Direction side) {
        double x1 = box[0], y1 = box[1], z1 = box[2], x2 = box[3], y2 = box[4], z2 = box[5];
        return switch (side) {
            case EAST -> new double[]{16 - z2, y1, x1, 16 - z1, y2, x2};
            case SOUTH -> new double[]{16 - x2, y1, 16 - z2, 16 - x1, y2, 16 - z1};
            case WEST -> new double[]{z1, y1, 16 - x2, z2, y2, 16 - x1};
            default -> box.clone();
        };
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!level.isClientSide()) {
            level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, @Nullable Orientation orientation, boolean movedByPiston) {
        if (!level.isClientSide()) {
            level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        refresh(level, pos, state);
    }

    /**
     * The state the riser at pos takes from its neighbours: an outlet on each side with a connected channel, and the cap when nothing
     * is above and no insert target is. The placement and the refresh both use it, so the riser is right from the first frame.
     */
    public static BlockState connect(Level level, BlockPos pos, BlockState state) {
        BlockState connected = state;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockState neighbour = level.getBlockState(pos.relative(side));
            boolean outlet = neighbour.getBlock() instanceof ChannelBlock
                    && neighbour.getValue(ChannelBlock.sideProperty(side.getOpposite())) == ChannelSide.CONNECTED;
            connected = connected.setValue(outletProperty(side), outlet);
        }
        BlockPos above = pos.above();
        boolean cap = !(level.getBlockState(above).getBlock() instanceof FireRiserBlock) && !LibationDrain.canReceive(level, above, Direction.DOWN);
        return connected.setValue(CAP, cap);
    }

    /**
     * Brings the outlets and the cap up to date, then tells the lift below that its column changed.
     */
    private static void refresh(Level level, BlockPos pos, BlockState state) {
        BlockState updated = connect(level, pos, state);
        if (!updated.equals(state)) {
            level.setBlock(pos, updated, Block.UPDATE_ALL);
        }
        FireLiftBlockEntity.invalidateColumn(level, pos);
    }
}
