// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.spout;

import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.redstone.Orientation;
import org.jspecify.annotations.Nullable;

/**
 * The stone spout of a libation host: the libation slab, the imbuing trough and the drying slab. Tilts up when closed and down when open.
 * Not to be confused with the libation channel, which carries libation down a staircase.
 * <p>
 * The {@link #HOST} says which host the spout sits on, so its model fits that host. It is set when the spout is placed, and again when its
 * neighbour changes, so a host of another kind takes the model of its own kind.
 */
public class LibationSpoutBlock extends SpoutBlock {
    public static final MapCodec<LibationSpoutBlock> CODEC = simpleCodec(LibationSpoutBlock::new);

    public static final EnumProperty<SpoutHostKind> HOST = EnumProperty.create("host", SpoutHostKind.class);

    public LibationSpoutBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(HOST, SpoutHostKind.SLAB));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HOST);
    }

    /**
     * The channel from the mouth at the cell edge to the tip above the centre, covering the closed pose as well as the open one.
     */
    @Override
    protected double[] northBounds() {
        return new double[]{6, 5, 7, 10, 16, 16};
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LibationSpoutBlockEntity(pos, state);
    }

    @Override
    protected BlockEntityType<? extends SpoutBlockEntity> blockEntityType() {
        return BlockEntityTypeRegistry.LIBATION_SPOUT.get();
    }

    @Override
    protected boolean acceptsHost(@Nullable BlockEntity host) {
        return host instanceof LibationSpoutHost;
    }

    /**
     * The spout takes the kind of its host as it is placed, so the model is right from the first frame.
     */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null) {
            return null;
        }
        BlockPos host = context.getClickedPos().relative(state.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite());
        return state.setValue(HOST, SpoutHostKind.of(context.getLevel().getBlockEntity(host)));
    }

    /**
     * Takes the kind of the host again after a neighbour changed, since the host may have been replaced by one of another kind.
     */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, @Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, orientation, movedByPiston);
        if (level.isClientSide() || !level.getBlockState(pos).is(this)) {
            return;
        }
        BlockState current = level.getBlockState(pos);
        BlockPos host = pos.relative(current.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite());
        SpoutHostKind kind = SpoutHostKind.of(level.getBlockEntity(host));
        if (current.getValue(HOST) != kind) {
            level.setBlock(pos, current.setValue(HOST, kind), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void playToggleSound(Level level, BlockPos pos, boolean open) {
        level.playSound(null, pos, open ? SoundRegistry.LIBATION_SPOUT_OPEN.get() : SoundRegistry.LIBATION_SPOUT_CLOSE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
    }
}
