// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.spout;

import com.klikli_dev.principiamagica.content.KeyCombo;
import com.klikli_dev.principiamagica.content.StylusConfigurable;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselProperties;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * The bronze tap that drains a vessel. Its valve is open when the tap is open.
 * <p>
 * The tap has a {@link TapMode} while its host runs a pass: on a storage vessel, a pool or the Sema Table it has none, and drains the same
 * whatever its mode. The mode is kept in the block state, so breaking the tap resets it to {@link TapMode#RESULTS}.
 */
public class VesselTapBlock extends SpoutBlock implements StylusConfigurable {
    public static final MapCodec<VesselTapBlock> CODEC = simpleCodec(VesselTapBlock::new);

    public static final EnumProperty<TapMode> MODE = EnumProperty.create("mode", TapMode.class);

    public VesselTapBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(MODE, TapMode.RESULTS));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MODE);
    }

    /**
     * The nozzle, pipe and valve, the part of the tap inside its own cell.
     */
    @Override
    protected double[] northBounds() {
        return new double[]{5.5, 1, 7, 10.5, 9, 16};
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VesselTapBlockEntity(pos, state);
    }

    @Override
    protected BlockEntityType<? extends SpoutBlockEntity> blockEntityType() {
        return BlockEntityTypeRegistry.VESSEL_TAP.get();
    }

    @Override
    protected boolean acceptsHost(@Nullable BlockEntity host) {
        return host instanceof VesselBlockEntity;
    }

    @Override
    protected void playToggleSound(Level level, BlockPos pos, boolean open) {
        level.playSound(null, pos, open ? SoundRegistry.VESSEL_TAP_OPEN.get() : SoundRegistry.VESSEL_TAP_CLOSE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    /**
     * @return true if the tap has a mode at this position: its host is a vessel that runs a pass. The client and the server agree, the host
     * and its operation are read from the level.
     */
    public static boolean hasMode(BlockGetter level, BlockPos pos, BlockState state) {
        BlockPos host = pos.relative(state.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite());
        return level.getBlockEntity(host) instanceof VesselBlockEntity vessel && vessel.properties().operation() != VesselProperties.Operation.NONE;
    }

    /**
     * The sneak-click switches the mode, on a tap that has one. Other taps have no setting, so the click keeps its other meaning.
     */
    @Override
    public @Nullable Component cycleStylusSetting(ServerLevel level, BlockPos pos, BlockState state) {
        if (!hasMode(level, pos, state)) {
            return null;
        }
        TapMode next = state.getValue(MODE).next();
        level.setBlock(pos, state.setValue(MODE, next), Block.UPDATE_ALL);
        return Component.translatable("message.principiamagica.stylus.tap_mode", modeName(next));
    }

    @Override
    public List<Component> stylusSettingHints(Level level, BlockPos pos, BlockState state) {
        if (!hasMode(level, pos, state)) {
            return List.of();
        }
        TapMode mode = state.getValue(MODE);
        return List.of(Component.translatable("hud.principiamagica.stylus.mode.tap", KeyCombo.CROUCH_RIGHT_CLICK.component(),
                modeName(mode), modeName(mode.next())));
    }

    private static Component modeName(TapMode mode) {
        return Component.translatable("hud.principiamagica.tap.mode." + mode.key());
    }
}
