// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import com.klikli_dev.principiamagica.content.seal.SealBlockEntity;
import org.jspecify.annotations.Nullable;

/**
 * A clay seal: a thin block mounted on a horizontal face of a block with an item handler, like a wall sign. Its facing is the direction it
 * faces out of the support, so the support is the block on the opposite side of the facing.
 * <p>
 * A seal is not a container. Clicking it is the click on the container behind it: the use calls are forwarded to the support, with the hit
 * on the support's face that the seal covers. A seal pops off when its support loses its item handler, so it never floats.
 */
public class SealBlock extends BaseEntityBlock {

    /**
     * Whether the seal shows the "more" mark: its display has more icons than the two shown. Set by the block entity with its display.
     */
    public static final BooleanProperty MORE = BooleanProperty.create("more");

    /**
     * Whether the seal shows the inverted badge: its items filter is a deny filter with entries, so it filters out what it lists. Set by the block
     * entity with its display, in the same update as {@link #MORE}.
     */
    public static final BooleanProperty INVERTED = BooleanProperty.create("inverted");

    private static final VoxelShape NORTH = Block.box(3, 3, 15, 13, 13, 16);
    private static final VoxelShape SOUTH = Block.box(3, 3, 0, 13, 13, 1);
    private static final VoxelShape EAST = Block.box(0, 3, 3, 1, 13, 13);
    private static final VoxelShape WEST = Block.box(15, 3, 3, 16, 13, 13);

    private final SealKind kind;

    /**
     * @param kind the kind of seal this block is, fixed for the block: the item seal and the attribute seal share this class
     */
    public SealBlock(SealKind kind, BlockBehaviour.Properties properties) {
        // The kind is set before the super constructor, which builds the state definition and asks for the kind's properties.
        this.kind = kind;
        super(properties);
        BlockState state = this.stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH).setValue(MORE, false);
        // Only the item seal has the inverted badge, so only its block has the property.
        this.registerDefaultState(kind == SealKind.ITEMS ? state.setValue(INVERTED, false) : state);
    }

    /**
     * @return the kind of seal this block is
     */
    public SealKind kind() {
        return this.kind;
    }

    /**
     * @return the kind of the seal in the state, which is the kind of its block
     */
    public static SealKind kindOf(BlockState state) {
        return ((SealBlock) state.getBlock()).kind();
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        SealKind kind = this.kind;
        return simpleCodec(properties -> new SealBlock(kind, properties));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SealBlockEntity(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, BlockEntityTypeRegistry.SEAL.get(), SealBlockEntity::serverTick);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        if (this.kind == SealKind.ITEMS) {
            builder.add(BlockStateProperties.HORIZONTAL_FACING, MORE, INVERTED);
        } else {
            builder.add(BlockStateProperties.HORIZONTAL_FACING, MORE);
        }
    }

    /**
     * @return the block the seal is mounted on, the one behind it.
     */
    public static BlockPos supportPos(BlockState state, BlockPos pos) {
        return pos.relative(state.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite());
    }

    /**
     * The seal is placed on a horizontal face that has an item handler behind it. Placed on the top or bottom, it has no place.
     */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        if (!face.getAxis().isHorizontal()) {
            return null;
        }

        BlockState state = this.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, face);
        return this.canSurvive(state, context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (!(level instanceof Level realLevel)) {
            return false;
        }

        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        return realLevel.getCapability(Capabilities.Item.BLOCK, supportPos(state, pos), facing) != null;
    }

    /**
     * Pops the seal off when its support no longer has an item handler. The seal drops as an item.
     */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        if (!this.canSurvive(state, level, pos)) {
            level.destroyBlock(pos, true);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(BlockStateProperties.HORIZONTAL_FACING)) {
            case SOUTH -> SOUTH;
            case EAST -> EAST;
            case WEST -> WEST;
            default -> NORTH;
        };
    }

    /**
     * The click on the seal is the click on its support, see {@link SealClicks}. It is checked like a click on the support itself, and a
     * denied click is consumed without effect, so the held item does not place a block on the seal's face.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        BlockHitResult containerHit = SealClicks.supportHit(pos, state.getValue(BlockStateProperties.HORIZONTAL_FACING), hit);
        if (!SealClicks.mayForward(level, player, hand, containerHit)) {
            return InteractionResult.CONSUME;
        }

        return level.getBlockState(containerHit.getBlockPos()).useItemOn(stack, level, player, hand, containerHit);
    }

    /**
     * A sneak-click with an empty main hand on a seal opens its settings while the offhand holds an item. Vanilla suppresses the seal's block use
     * while sneaking with an item in either hand, so the offhand item would take the click instead: a torch placed, a shield raised, food eaten.
     * <p>
     * The main hand's use comes first, on the client and on the server, and a use that succeeds there ends the click, so the offhand is never
     * tried. The event is cancelled on both sides for that reason: the client only predicts the click, and the server opens the settings once.
     * A denied click is consumed without effect, the same as a denied click on the seal's container.
     * <p>
     * Only this case is taken. Otherwise vanilla decides: a main hand item, no sneak, no offhand item, and spectators. The handler listens last,
     * so a protection that cancels the click first is seen, and it is not invoked for a cancelled click.
     */
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }

        Player player = event.getEntity();
        if (player.isSpectator() || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || player.getOffhandItem().isEmpty()) {
            return;
        }

        Level level = player.level();
        BlockPos pos = event.getPos();
        if (!(level.getBlockEntity(pos) instanceof SealBlockEntity seal)) {
            return;
        }

        if (player instanceof ServerPlayer serverPlayer) {
            Direction facing = level.getBlockState(pos).getValue(BlockStateProperties.HORIZONTAL_FACING);
            if (SealClicks.mayOpenSettingsAfterClick(level, player, InteractionHand.MAIN_HAND, pos, facing)) {
                seal.openSettings(serverPlayer);
                event.setCancellationResult(InteractionResult.SUCCESS);
            } else {
                event.setCancellationResult(InteractionResult.CONSUME);
            }
        } else {
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
        event.setCanceled(true);
    }

    /**
     * A use with an empty hand forwards to the container, except when the player is sneaking: then it opens the seal's settings. Vanilla only
     * calls this use when both hands are empty, so the sneak is only seen with an empty hand.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (player.isShiftKeyDown()) {
            if (!SealClicks.mayOpenSettings(level, player, InteractionHand.MAIN_HAND, pos, facing)) {
                return InteractionResult.CONSUME;
            }

            if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof SealBlockEntity seal) {
                seal.openSettings(serverPlayer);
            }
            return InteractionResult.SUCCESS;
        }

        BlockHitResult containerHit = SealClicks.supportHit(pos, facing, hit);
        if (!SealClicks.mayForward(level, player, InteractionHand.MAIN_HAND, containerHit)) {
            return InteractionResult.CONSUME;
        }

        return level.getBlockState(containerHit.getBlockPos()).useWithoutItem(level, player, containerHit);
    }
}