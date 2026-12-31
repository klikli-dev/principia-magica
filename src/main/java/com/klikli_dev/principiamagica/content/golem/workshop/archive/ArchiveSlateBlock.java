// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.archive;

import com.klikli_dev.principiamagica.content.pathing.PathingShapes;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * An archive slate: one of the blocks of a Slate Archive wall, holding nine slots of its own. A formed wall is a filled rectangle of
 * same-facing slates and one index; the slates the same order owns in one wall act as one merged vessel.
 * <p>
 * The used slots are the block entity's content: the blockstate carries no per-slot properties. The block entity syncs only a nine-bit used
 * mask, never the items, and the renderer draws the inscriptions from that mask. The inscription variant is derived from the block position
 * and slot index, see {@link #variant}. {@link #CLAIMED} is set while an order owns the slate.
 */
public class ArchiveSlateBlock extends ArchiveBlock {

    /**
     * Whether an order owns the slate.
     */
    public static final BooleanProperty CLAIMED = BooleanProperty.create("claimed");

    public ArchiveSlateBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(CLAIMED, false));
    }

    @Override
    protected MapCodec<? extends ArchiveBlock> codec() {
        return simpleCodec(ArchiveSlateBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CLAIMED);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ArchiveSlateBlockEntity(pos, state);
    }

    /**
     * The variant of the inscription in a slot: a deterministic hash of the block position and the slot index, 0 to 3.
     */
    public static int variant(BlockPos pos, int slot) {
        int hash = pos.getX() * 73856093 ^ pos.getY() * 19349663 ^ pos.getZ() * 83492791 ^ (slot + 1) * 83492791;
        return Math.floorMod(hash / 7, 4);
    }

    /**
     * Updates the slate's claimed overlay from its block entity; the used slots are drawn from the block entity's synced mask.
     */
    static void updateClaimed(Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof ArchiveSlateBlockEntity slate)) {
            return;
        }
        BlockState current = level.getBlockState(pos);
        if (!(current.getBlock() instanceof ArchiveSlateBlock)) {
            return;
        }
        BlockState updated = current.setValue(CLAIMED, slate.owner().isPresent());
        if (updated != current) {
            setVisualState(level, pos, updated);
        }
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return !PathingShapes.isTallerThanStep(state) && super.isPathfindable(state, type);
    }

    /**
     * Using the slate with an empty hand tells what it holds.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof ArchiveSlateBlockEntity slate) {
            for (Component line : slate.describe(server)) {
                serverPlayer.sendSystemMessage(line);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        return InteractionResult.PASS;
    }
}
