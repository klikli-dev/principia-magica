// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.lift;

import com.klikli_dev.principiamagica.content.libation.LibationDrain;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlock;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelConnectable;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelSide;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.shapes.CollisionContext;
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
public class FireRiserBlock extends Block implements ChannelConnectable {
    public static final MapCodec<FireRiserBlock> CODEC = simpleCodec(FireRiserBlock::new);

    public static final BooleanProperty OUTLET_NORTH = BooleanProperty.create("outlet_north");
    public static final BooleanProperty OUTLET_EAST = BooleanProperty.create("outlet_east");
    public static final BooleanProperty OUTLET_SOUTH = BooleanProperty.create("outlet_south");
    public static final BooleanProperty OUTLET_WEST = BooleanProperty.create("outlet_west");
    public static final BooleanProperty CAP = BooleanProperty.create("cap");

    /**
     * The pipe of the riser, four pixels in from each side of the cell.
     */
    private static final VoxelShape PIPE = Block.box(4, 0, 4, 12, 16, 12);

    public FireRiserBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any());
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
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
        return PIPE;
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
     * Brings the outlets and the cap up to date, then tells the lift below that its column changed.
     */
    private static void refresh(Level level, BlockPos pos, BlockState state) {
        BlockState updated = state;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockState neighbour = level.getBlockState(pos.relative(side));
            boolean outlet = neighbour.getBlock() instanceof ChannelBlock
                    && neighbour.getValue(ChannelBlock.sideProperty(side.getOpposite())) == ChannelSide.CONNECTED;
            updated = updated.setValue(outletProperty(side), outlet);
        }
        BlockPos above = pos.above();
        boolean cap = !(level.getBlockState(above).getBlock() instanceof FireRiserBlock) && !LibationDrain.canReceive(level, above, Direction.DOWN);
        updated = updated.setValue(CAP, cap);
        if (!updated.equals(state)) {
            level.setBlock(pos, updated, Block.UPDATE_ALL);
        }
        FireLiftBlockEntity.invalidateColumn(level, pos);
    }
}
