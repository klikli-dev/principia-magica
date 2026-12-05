// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.channel;

import com.klikli_dev.principiamagica.content.libation.LibationClientEffects;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jspecify.annotations.Nullable;

/**
 * The stone trough that carries a libation, see {@link ChannelBlockEntity}. It connects sideways to the channels next to it, so the
 * libation flows along a line of channels, around corners and through junctions. Only a channel with a receiver below it, the exit, drains
 * out of the network, straight down.
 * <p>
 * Each horizontal side is a {@link ChannelSide}: connected to a connectable neighbour, closed when there is none, or sealed by the player
 * with sneak-use. A connection is open only from both sides. A sealed side that is part of a parallel run of channels is drawn as a
 * parting wall, see {@link ChannelSide#PARTED}. The exit is a block state too, so the models follow the block below.
 * <p>
 * The state is kept up to date by {@link #refresh}, which runs as a scheduled tick after any placement or neighbour change. The scheduled
 * tick is used because a block must not change itself from {@link #onPlace}: that runs in the middle of its own placement.
 */
public class ChannelBlock extends BaseEntityBlock implements ChannelConnectable {
    public static final MapCodec<ChannelBlock> CODEC = simpleCodec(ChannelBlock::new);

    public static final EnumProperty<ChannelSide> NORTH = EnumProperty.create("north", ChannelSide.class);
    public static final EnumProperty<ChannelSide> EAST = EnumProperty.create("east", ChannelSide.class);
    public static final EnumProperty<ChannelSide> SOUTH = EnumProperty.create("south", ChannelSide.class);
    public static final EnumProperty<ChannelSide> WEST = EnumProperty.create("west", ChannelSide.class);

    /**
     * True when a receiver is directly below: a container, a fluid capability from above, or another channel. Only exits drain.
     */
    public static final BooleanProperty EXIT = BooleanProperty.create("exit");

    /**
     * The collision of the model, see the model of the core and the side parts. The model is authored for north, the other sides are
     * rotated from it. Each box is x1, y1, z1, x2, y2, z2 in pixels.
     */
    private static final double[][] CORE_BOXES = {
            {3, 0, 3, 13, 2, 13},
            {3, 2, 3, 5, 5, 5},
            {11, 2, 3, 13, 5, 5},
            {3, 2, 11, 5, 5, 13},
            {11, 2, 11, 13, 5, 13}
    };
    /**
     * An open side: the floor of the arm and its two walls, reaching the north edge of the cell.
     */
    private static final double[][] ARM_BOXES = {
            {3, 0, 0, 13, 2, 3},
            {3, 2, 0, 5, 5, 3},
            {11, 2, 0, 13, 5, 3}
    };
    /**
     * A closed side: the end cap that closes the trough between the corner posts.
     */
    private static final double[][] CAP_BOXES = {
            {5, 2, 3, 11, 5, 5}
    };

    /**
     * The clay plug of a sealed side, and its cap: added to the arm of the side, from the model of the sealed side for north.
     */
    private static final double[][] SEAL_BOXES = {
            {5, 2, 0, 11, 5, 2},
            {4, 5, 0, 12, 6, 2}
    };

    /**
     * The fewest pairs of channels in a parallel run whose sealed seams are drawn as parting walls, see {@link #inParallelRun}.
     */
    private static final int PARTING_RUN = 3;

    /**
     * How many pairs a run is counted outwards from a pair, in each direction. Only whether a run reaches {@link #PARTING_RUN} matters, so
     * the count stops here.
     */
    private static final int MAX_EXTRA_PAIRS = 2;

    /**
     * One shape per combination of side states, see {@link #sideStates}: the core, and each side as an arm, a sealed arm, or a wall.
     */
    private static final VoxelShape[] SHAPES = buildShapes();

    public ChannelBlock(BlockBehaviour.Properties properties) {
        super(properties);
        // Boolean properties take true from any() unless set: an unconnected channel with no receiver below
        this.registerDefaultState(this.stateDefinition.any().setValue(EXIT, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, EXIT);
    }

    /**
     * @return the property of the side of a channel that faces the direction.
     */
    public static EnumProperty<ChannelSide> sideProperty(Direction side) {
        return switch (side) {
            case NORTH -> NORTH;
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            default -> throw new IllegalArgumentException("Not a horizontal side: " + side);
        };
    }

    /**
     * @return true if a channel at pos has a receiver below it, a container, a fluid capability from above or another channel.
     */
    public static boolean hasReceiver(Level level, BlockPos below) {
        return level.getBlockEntity(below) instanceof LibationContainer
                || level.getCapability(Capabilities.Fluid.BLOCK, below, Direction.UP) != null;
    }

    /**
     * The state a channel at pos gets from its neighbours. Each side takes its neighbour into account: no connectable neighbour closes
     * the side, a neighbour that is sealed towards pos seals it, and any other connectable neighbour opens it. A side that is already
     * open or sealed keeps its state, so the player's seals survive neighbour updates.
     * <p>
     * A sealed side is {@link ChannelSide#PARTED} when it is part of a parallel run of at least {@link #PARTING_RUN} pairs, see
     * {@link #inParallelRun}, and {@link ChannelSide#SEALED} otherwise.
     *
     * @param state the state of the channel, its open and sealed sides are kept.
     */
    public static BlockState connect(Level level, BlockPos pos, BlockState state) {
        BlockState connected = state;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            ChannelSide current = state.getValue(sideProperty(side));
            BlockState neighbour = level.getBlockState(pos.relative(side));
            connected = connected.setValue(sideProperty(side), sideFor(neighbour, side, current));
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (connected.getValue(sideProperty(side)).isSealed()) {
                ChannelSide sealed = inParallelRun(level, pos, connected, side) ? ChannelSide.PARTED : ChannelSide.SEALED;
                connected = connected.setValue(sideProperty(side), sealed);
            }
        }
        return connected.setValue(EXIT, hasReceiver(level, pos.below()));
    }

    private static ChannelSide sideFor(BlockState neighbour, Direction side, ChannelSide current) {
        if (!ChannelConnectable.connects(neighbour, side.getOpposite())) {
            return ChannelSide.NONE;
        }
        if (current != ChannelSide.NONE) {
            return current;
        }
        boolean sealedTowardsUs = neighbour.getBlock() instanceof ChannelBlock && neighbour.getValue(sideProperty(side.getOpposite())).isSealed();
        return sealedTowardsUs ? ChannelSide.SEALED : ChannelSide.CONNECTED;
    }

    /**
     * A sealed seam between two rows of channels is a pair: the channel at pos and the one on its side. The seam is part of a parallel run
     * when the rows continue along the seam, pair after pair, with the seam sealed and the channels of each row connected to the next one.
     * The run is counted from this pair outwards, in both directions, and stops at {@link #MAX_EXTRA_PAIRS} pairs in each direction. That
     * is enough to tell a run of {@link #PARTING_RUN} pairs or more, and every pair of a run counts the same run.
     * <p>
     * The pair counts the states it is given for itself, {@code self}, and the stored states of the other channels. Each channel is
     * refreshed whenever a neighbour changes, so a change of the run reaches every pair of it.
     *
     * @param self the state of the channel at pos, as it is being connected.
     * @param side the side of the channel at pos that is sealed.
     */
    private static boolean inParallelRun(Level level, BlockPos pos, BlockState self, Direction side) {
        BlockPos otherPos = pos.relative(side);
        BlockState other = level.getBlockState(otherPos);
        if (!(other.getBlock() instanceof ChannelBlock) || !other.getValue(sideProperty(side.getOpposite())).isSealed()) {
            return false;
        }
        int pairs = 1 + extraPairs(level, self, pos, other, otherPos, side, side.getClockWise())
                + extraPairs(level, self, pos, other, otherPos, side, side.getCounterClockWise());
        return pairs >= PARTING_RUN;
    }

    /**
     * @return the number of pairs that continue the run from the pair at pos and otherPos along the axis, at most {@link #MAX_EXTRA_PAIRS}.
     * A pair continues when its seam is sealed, and both rows are connected to the pair before it along the axis.
     */
    private static int extraPairs(Level level, BlockState self, BlockPos pos, BlockState other, BlockPos otherPos, Direction side, Direction axis) {
        EnumProperty<ChannelSide> seam = sideProperty(side);
        EnumProperty<ChannelSide> seamBack = sideProperty(side.getOpposite());
        EnumProperty<ChannelSide> along = sideProperty(axis);
        EnumProperty<ChannelSide> alongBack = sideProperty(axis.getOpposite());
        BlockState aState = self;
        BlockState bState = other;
        BlockPos aPos = pos;
        BlockPos bPos = otherPos;
        int pairs = 0;
        while (pairs < MAX_EXTRA_PAIRS) {
            BlockPos nextAPos = aPos.relative(axis);
            BlockPos nextBPos = bPos.relative(axis);
            BlockState nextA = level.getBlockState(nextAPos);
            BlockState nextB = level.getBlockState(nextBPos);
            boolean continues = nextA.getBlock() instanceof ChannelBlock && nextB.getBlock() instanceof ChannelBlock
                    && nextA.getValue(seam).isSealed() && nextB.getValue(seamBack).isSealed()
                    && aState.getValue(along) == ChannelSide.CONNECTED && nextA.getValue(alongBack) == ChannelSide.CONNECTED
                    && bState.getValue(along) == ChannelSide.CONNECTED && nextB.getValue(alongBack) == ChannelSide.CONNECTED;
            if (!continues) {
                break;
            }
            pairs++;
            aPos = nextAPos;
            aState = nextA;
            bPos = nextBPos;
            bState = nextB;
        }
        return pairs;
    }

    /**
     * The channel takes the state its neighbours give it, see {@link #connect}, when it is placed on a level.
     */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return connect(context.getLevel(), context.getClickedPos(), this.defaultBlockState());
    }

    /**
     * Refreshes the state after the placement. A block that is placed with a plain state, as in a structure, gets its sides right here.
     */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!level.isClientSide()) {
            level.scheduleTick(pos, this, 1);
        }
    }

    /**
     * A change of a neighbour may open or close a side, or change the receiver below. The refresh runs on the next tick.
     */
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
     * Sneak-use with an empty hand seals a connected side, or reconnects a sealed one. The side is the one the click is nearest to. The
     * neighbour's side is changed with it, so the seal holds from both channels. A side without a channel does nothing.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        Direction side = sideAt(pos, hitResult.getLocation());
        ChannelSide current = state.getValue(sideProperty(side));
        if (current == ChannelSide.NONE) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            // A parted side is sealed too, so it reconnects like a sealed one
            setSide(level, pos, side, current == ChannelSide.CONNECTED ? ChannelSide.SEALED : ChannelSide.CONNECTED);
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Sets the side of the channel at pos, and the side of the channel on that side that faces back to it. Both channels are refreshed
     * on their next tick, so that a seam that becomes a parallel run, or stops being one, updates its parting walls.
     */
    private void setSide(Level level, BlockPos pos, Direction side, ChannelSide value) {
        level.setBlock(pos, level.getBlockState(pos).setValue(sideProperty(side), value), Block.UPDATE_ALL);
        level.scheduleTick(pos, this, 1);
        ChannelTopology.changed();
        wake(level, pos);
        BlockPos neighbourPos = pos.relative(side);
        BlockState neighbour = level.getBlockState(neighbourPos);
        if (neighbour.getBlock() instanceof ChannelBlock) {
            level.setBlock(neighbourPos, neighbour.setValue(sideProperty(side.getOpposite()), value), Block.UPDATE_ALL);
            level.scheduleTick(neighbourPos, this, 1);
            wake(level, neighbourPos);
        }
    }

    /**
     * The side a click on the block targets, shared by the sneak-use and the crosshair hint so they always agree.
     *
     * @return the horizontal side of the block at pos that the location is nearest to, measured from the centre of the block.
     */
    public static Direction sideAt(BlockPos pos, Vec3 location) {
        double dx = location.x - (pos.getX() + 0.5);
        double dz = location.z - (pos.getZ() + 0.5);
        if (Math.abs(dx) >= Math.abs(dz)) {
            return dx >= 0 ? Direction.EAST : Direction.WEST;
        }
        return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
    }

    /**
     * Brings the state of the channel at pos up to date with its neighbours, and the neighbouring channels that are not yet connected
     * back to it.
     */
    private static void refresh(Level level, BlockPos pos, BlockState state) {
        BlockState connected = connect(level, pos, state);
        if (!connected.equals(state)) {
            level.setBlock(pos, connected, Block.UPDATE_ALL);
            ChannelTopology.changed();
            wake(level, pos);
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos neighbourPos = pos.relative(side);
            BlockState neighbour = level.getBlockState(neighbourPos);
            if (!(neighbour.getBlock() instanceof ChannelBlock)) {
                continue;
            }
            ChannelSide ours = connected.getValue(sideProperty(side));
            EnumProperty<ChannelSide> theirs = sideProperty(side.getOpposite());
            if (ours != ChannelSide.NONE && neighbour.getValue(theirs) == ChannelSide.NONE) {
                level.setBlock(neighbourPos, neighbour.setValue(theirs, ours), Block.UPDATE_ALL);
                ChannelTopology.changed();
                wake(level, neighbourPos);
            }
        }
    }

    /**
     * Wakes the channel at pos, if there is one, so that its flow is checked after its sides or receiver changed.
     */
    private static void wake(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof ChannelBlockEntity channel) {
            channel.wake();
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[sideStates(state)];
    }

    /**
     * @return the index of the states of the four sides, the state of the i-th of {@link Direction.Plane#HORIZONTAL} is the digit i in base four.
     */
    private static int sideStates(BlockState state) {
        int index = 0;
        int weight = 1;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            index += state.getValue(sideProperty(side)).ordinal() * weight;
            weight *= 4;
        }
        return index;
    }

    private static VoxelShape[] buildShapes() {
        VoxelShape[] shapes = new VoxelShape[256];
        for (int index = 0; index < shapes.length; index++) {
            VoxelShape shape = addBoxes(Shapes.empty(), CORE_BOXES, Direction.NORTH);
            int rest = index;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                ChannelSide sideState = ChannelSide.values()[rest % 4];
                rest /= 4;
                switch (sideState) {
                    case NONE, PARTED -> shape = addBoxes(shape, CAP_BOXES, side);
                    case CONNECTED -> shape = addBoxes(shape, ARM_BOXES, side);
                    case SEALED -> {
                        shape = addBoxes(shape, ARM_BOXES, side);
                        shape = addBoxes(shape, SEAL_BOXES, side);
                    }
                }
            }
            shapes[index] = shape;
        }
        return shapes;
    }

    private static VoxelShape addBoxes(VoxelShape shape, double[][] boxes, Direction side) {
        for (double[] box : boxes) {
            double[] r = rotate(box, side);
            shape = Shapes.or(shape, Block.box(r[0], r[1], r[2], r[3], r[4], r[5]));
        }
        return shape;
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
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ChannelBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return LibationUtils.ticker(level, type, BlockEntityTypeRegistry.LIBATION_CHANNEL.get(), ChannelBlockEntity::tick, LibationClientEffects.get()::tickChannel);
    }
}
