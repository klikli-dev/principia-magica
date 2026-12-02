// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.sema;

import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlock;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselProperties;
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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The Sema Table joins the Lotus Vase and the Papyrus Vase beside it, see {@link SemaTableBlockEntity}.
 * <p>
 * Each horizontal side has a feed property, see {@link #feed}. It names the vase that the side's channel carries libation from, or
 * {@link VaseFeed#NONE}. The feeds are set only while the vases beside the table are valid, see {@link #withFeeds}, so an invalid table
 * shows no channels.
 */
public class SemaTableBlock extends VesselBlock {
    public static final MapCodec<SemaTableBlock> CODEC = simpleCodec(SemaTableBlock::new);

    public static final EnumProperty<VaseFeed> NORTH_FEED = EnumProperty.create("north_feed", VaseFeed.class);
    public static final EnumProperty<VaseFeed> EAST_FEED = EnumProperty.create("east_feed", VaseFeed.class);
    public static final EnumProperty<VaseFeed> SOUTH_FEED = EnumProperty.create("south_feed", VaseFeed.class);
    public static final EnumProperty<VaseFeed> WEST_FEED = EnumProperty.create("west_feed", VaseFeed.class);

    /**
     * Plinth, core and the rim around the basin, approximating the model.
     */
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(1, 0, 1, 15, 2, 15),
            Block.box(2, 2, 2, 14, 10, 14),
            Block.box(1, 10, 1, 15, 12, 15));

    public SemaTableBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(NORTH_FEED, VaseFeed.NONE)
                .setValue(EAST_FEED, VaseFeed.NONE)
                .setValue(SOUTH_FEED, VaseFeed.NONE)
                .setValue(WEST_FEED, VaseFeed.NONE));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH_FEED, EAST_FEED, SOUTH_FEED, WEST_FEED);
    }

    /**
     * @return the feed property of a horizontal side of the table.
     */
    public static EnumProperty<VaseFeed> feed(Direction side) {
        return switch (side) {
            case NORTH -> NORTH_FEED;
            case EAST -> EAST_FEED;
            case SOUTH -> SOUTH_FEED;
            case WEST -> WEST_FEED;
            default -> throw new IllegalArgumentException("The feed of " + side + " is not horizontal");
        };
    }

    /**
     * Sets the feed of each side from the vases beside the table. The feeds are set only if the vases are one base and one addition,
     * otherwise every side is {@link VaseFeed#NONE}.
     *
     * @return the state with the feeds of the vases at the position.
     */
    public static BlockState withFeeds(BlockState state, BlockGetter level, BlockPos pos) {
        boolean valid = SemaTableBlockEntity.vasesOf(level, pos).invalid() == null;
        BlockState result = state;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            VaseFeed feed = valid ? VaseFeed.of(level.getBlockEntity(pos.relative(side))) : VaseFeed.NONE;
            result = result.setValue(feed(side), feed);
        }
        return result;
    }

    /**
     * The feeds follow the vases beside the table when it is placed.
     */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return withFeeds(this.defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    /**
     * The feeds follow the vases beside the table when a neighbour changes, placed or broken.
     */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction directionToNeighbour,
                                     BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return withFeeds(state, level, pos);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SemaTableBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected BlockEntityType<VesselBlockEntity> blockEntityType() {
        return BlockEntityTypeRegistry.SEMA_TABLE.get();
    }

    @Override
    protected VesselProperties vesselProperties() {
        return VesselProperties.SEMA_TABLE;
    }
}
