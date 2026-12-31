// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.orrery;

import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * Server-authoritative placement of a water clock or astrolabe ring at a ghost target sent by the client. The payload carries only the target
 * position; the server finds the held item in the main or offhand, checks every rule again, including the sturdy floor a water clock needs, and then
 * goes through the normal {@link BlockItem#place} path, so NeoForge placement events, item consumption, sounds, stats and advancements behave as
 * usual. A refused placement touches neither the world nor the item stack.
 */
public final class OrreryPlacementServer {

    private OrreryPlacementServer() {
    }

    /**
     * @return true if the block was placed at the target, false if the placement was refused
     */
    public static boolean placeAt(ServerPlayer player, BlockPos target) {
        InteractionHand hand = heldHand(player);
        if (hand == null) {
            return false;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof BlockItem blockItem)) {
            return false;
        }
        Block block = blockItem.getBlock();
        OrreryCapacity.Part part = partOf(block);
        if (part == null || !(player.level() instanceof ServerLevel level)) {
            return false;
        }
        if (!stack.isItemEnabled(level.enabledFeatures())) {
            return false;
        }
        if (player.isSpectator() || !player.isAlive()) {
            return false;
        }
        if (!player.getAbilities().mayBuild || player.gameMode() == GameType.ADVENTURE) {
            return false;
        }
        BlockPos pos = target.immutable();
        if (!level.isInWorldBounds(pos) || !level.isLoaded(pos)) {
            return false;
        }
        if (OrreryPlacement.needsFloor(part) && !hasFloor(level, pos)) {
            return false;
        }
        if (!player.isWithinBlockInteractionRange(pos, OrreryPlacement.SERVER_REACH_MARGIN)) {
            return false;
        }
        if (level.getServer().isUnderSpawnProtection(level, pos, player)) {
            player.sendSpawnProtectionMessage(pos);
            return false;
        }
        if (!level.mayInteract(player, pos)) {
            return false;
        }
        Optional<BlockPos> orrery = OrreryPlacement.nearestOrrery(pos,
                candidate -> level.isInWorldBounds(candidate) && level.isLoaded(candidate)
                        && level.getBlockState(candidate).getBlock() instanceof ScribalOrreryBlock,
                OrreryCapacity.HORIZONTAL_RANGE, -OrreryCapacity.ABOVE_RANGE, OrreryCapacity.BELOW_RANGE, 10.0);
        OrreryCapacity.Scan scan = orrery.map(found -> OrreryCapacity.scan(level, found)).orElse(OrreryCapacity.Scan.EMPTY);
        Direction blockFacing = OrreryPlacement.facing(orrery.orElse(null), scan, pos, part, player.getDirection());
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        OrreryPlaceContext context = new OrreryPlaceContext(player, hand, stack, hit, blockFacing.getOpposite());
        if (!context.replacingClickedOnBlock()) {
            return false;
        }
        BlockState previewState = block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, blockFacing);
        CollisionContext collision = CollisionContext.placementContext(player);
        if (!level.isUnobstructed(previewState, pos, collision)) {
            return false;
        }
        VoxelShape outline = previewState.getShape(level, pos, collision);
        if (!level.isUnobstructed(null, outline.move(pos))) {
            return false;
        }
        ItemStack before = stack.copy();
        InteractionResult result = stack.useOn(context);
        if (!result.consumesAction()) {
            return false;
        }
        CriteriaTriggers.ITEM_USED_ON_BLOCK.trigger(player, pos, before);
        CriteriaTriggers.ANY_BLOCK_USE.trigger(player, pos, before);
        player.swing(hand, true);
        return true;
    }

    private static boolean hasFloor(ServerLevel level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.isLoaded(below) && level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    private static InteractionHand heldHand(ServerPlayer player) {
        for (InteractionHand hand : new InteractionHand[]{InteractionHand.MAIN_HAND, InteractionHand.OFF_HAND}) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getCount() > 0) {
                if (partOf(stack) != null) {
                    return hand;
                }
            }
        }
        return null;
    }

    private static OrreryCapacity.@Nullable Part partOf(ItemStack stack) {
        if (!(stack.getItem() instanceof BlockItem blockItem)) {
            return null;
        }
        return partOf(blockItem.getBlock());
    }

    private static OrreryCapacity.@Nullable Part partOf(Block block) {
        if (block instanceof WaterClockBlock) {
            return OrreryCapacity.Part.CLOCK;
        }
        if (block instanceof AstrolabeRingBlock) {
            return OrreryCapacity.Part.RING;
        }
        return null;
    }
}
