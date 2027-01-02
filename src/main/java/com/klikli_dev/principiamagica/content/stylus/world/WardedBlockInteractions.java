// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.HoneycombItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.PumpkinBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.entity.player.BonemealEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.level.AlterGroundEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Stops players from changing a warded block with a right-click. Tools, bone meal, waxing, buckets that change the
 * block and placement into a warded replaceable block are covered by their NeoForge events; normal block use that
 * keeps the same block (doors, buttons, levers, chests, machines, composters, eating cake) is untouched.
 */
public final class WardedBlockInteractions {

    private WardedBlockInteractions() {
    }

    /**
     * Whether dispensing {@code stack} from a dispenser facing {@code facing} would modify the warded block at
     * {@code targetPos}. Non-modifying dispenses (projectiles, dropping items against a warded wall) return
     * {@code false} so they keep vanilla behavior.
     */
    public static boolean shouldBlockDispense(ServerLevel level, BlockPos targetPos, Direction facing,
                                              ItemStack stack) {
        if (!WardedBlocksData.isWarded(level, targetPos)) {
            return false;
        }
        BlockState state = level.getBlockState(targetPos);
        Item item = stack.getItem();

        if (item == Items.POTION && state.is(BlockTags.CONVERTABLE_TO_MUD)) {
            PotionContents potion = stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
            return potion.is(Potions.WATER);
        }
        if (item instanceof HoneycombItem && HoneycombItem.getWaxed(state).isPresent()) {
            return true;
        }
        if (item == Items.FLINT_AND_STEEL) {
            return state.getBlock() instanceof TntBlock
                    || CampfireBlock.canLight(state)
                    || CandleBlock.canLight(state)
                    || CandleCakeBlock.canLight(state)
                    || BaseFireBlock.canBePlacedAt(level, targetPos, facing)
                    || state.isFlammable(level, targetPos, facing.getOpposite());
        }
        if (item == Items.FIRE_CHARGE) {
            return state.getBlock() instanceof TntBlock
                    || CampfireBlock.canLight(state)
                    || CandleBlock.canLight(state)
                    || CandleCakeBlock.canLight(state);
        }
        if (item == Items.SHEARS || item == Items.GLASS_BOTTLE) {
            return state.is(BlockTags.BEEHIVES, s -> s.hasProperty(BeehiveBlock.HONEY_LEVEL)
                    && s.getBlock() instanceof BeehiveBlock)
                    && state.getValue(BeehiveBlock.HONEY_LEVEL) >= 5;
        }
        if (item == Items.GLOWSTONE && state.is(Blocks.RESPAWN_ANCHOR)
                && state.getValue(RespawnAnchorBlock.CHARGE) != 4) {
            return true;
        }
        if (item == Items.BONE_MEAL) {
            return state.getBlock() instanceof BonemealableBlock bonemealable
                    && bonemealable.isValidBonemealTarget(level, targetPos, state);
        }
        if (item == Items.POWDER_SNOW_BUCKET) {
            return state.getBlock() instanceof AbstractCauldronBlock || state.canBeReplaced();
        }
        if (item instanceof BucketItem bucket) {
            if (bucket.content == Fluids.EMPTY) {
                return (state.getBlock() instanceof BucketPickup && !state.getFluidState().isEmpty())
                        || (state.getBlock() instanceof AbstractCauldronBlock && state.getBlock() != Blocks.CAULDRON);
            }
            if (state.getBlock() instanceof AbstractCauldronBlock) {
                return true;
            }
            if (state.canBeReplaced(bucket.content)) {
                return true;
            }
            return state.getBlock() instanceof LiquidBlockContainer container
                    && container.canPlaceLiquid(null, level, targetPos, state, bucket.content);
        }
        return false;
    }

    /**
     * Shows the ward hit effect on the blocked face.
     */
    public static void showBlocked(Level level, BlockPos pos, @Nullable Direction face, @Nullable Vec3 hitPoint,
                                   @Nullable Entity source) {
        if (!(level instanceof ServerLevel serverLevel) || !WardedBlocksData.isWarded(serverLevel, pos)) {
            return;
        }
        Direction direction = face != null
                ? face
                : source != null ? WardedBlocksData.faceFromEntity(source, pos) : Direction.UP;
        Vec3 point = hitPoint != null ? hitPoint : WardedBlocksData.faceCenter(pos, direction);
        WardedBlocksData.tryWardHitBroadcast(serverLevel, pos, direction, point, null);
    }

    public static void onBlockToolModification(BlockEvent.BlockToolModificationEvent event) {
        UseOnContext context = event.getContext();
        Level level = context.getLevel();
        BlockPos pos = event.getPos();
        if (!WardedBlocksData.isWarded(level, pos)) {
            return;
        }
        event.setCanceled(true);
        if (!event.isSimulated()) {
            showBlocked(level, pos, context.getClickedFace(), context.getClickLocation(), event.getPlayer());
        }
    }

    public static void onBonemeal(BonemealEvent event) {
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        if (!WardedBlocksData.isWarded(level, pos)) {
            return;
        }
        event.setSuccessful(false);
        Player player = event.getPlayer();
        Direction face = player != null ? WardedBlocksData.faceFromEntity(player, pos) : Direction.UP;
        showBlocked(level, pos, face, null, player);
    }

    public static void onUseItemOnBlock(UseItemOnBlockEvent event) {
        Player player = event.getPlayer();
        if (player == null) {
            return;
        }
        UseItemOnBlockEvent.UsePhase phase = event.getUsePhase();
        if (phase == UseItemOnBlockEvent.UsePhase.ITEM_BEFORE_BLOCK) {
            return;
        }
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        boolean warded = WardedBlocksData.isWarded(level, pos);
        UseOnContext context = event.getUseOnContext();
        ItemStack stack = event.getItemStack();
        BlockPos showPos = pos;
        Direction showFace = event.getFace();
        Vec3 showHit = context.getClickLocation();
        boolean cancel = false;
        if (phase == UseItemOnBlockEvent.UsePhase.BLOCK) {
            if (!warded) {
                return;
            }
            cancel = shouldBlockBlockUse(level, level.getBlockState(pos), stack, context, pos);
        } else {
            if (warded && shouldBlockItemUse(level.getBlockState(pos), stack)) {
                cancel = true;
            } else {
                BlockPos placementTarget = wardedPlacementTarget(level, stack, context);
                if (placementTarget != null) {
                    cancel = true;
                    showPos = placementTarget;
                    showFace = context.getClickedFace().getOpposite();
                    showHit = WardedBlocksData.faceCenter(placementTarget, showFace);
                }
            }
        }
        if (!cancel) {
            return;
        }
        // A consumed result in the block phase stops the item use that would otherwise follow; the item phase is
        // last, so failing there already stops the interaction.
        event.cancelWithResult(phase == UseItemOnBlockEvent.UsePhase.BLOCK
                ? InteractionResult.SUCCESS
                : InteractionResult.FAIL);
        showBlocked(level, showPos, showFace, showHit, player);
    }

    private static boolean shouldBlockBlockUse(Level level, BlockState state, ItemStack stack, UseOnContext context,
                                                 BlockPos pos) {
        if (state.getBlock() instanceof BedBlock) {
            BedRule bedRule = level.environmentAttributes().getValue(EnvironmentAttributes.BED_RULE, pos);
            return bedRule.explodes();
        }
        if (state.getBlock() instanceof RespawnAnchorBlock
                && state.getValue(RespawnAnchorBlock.CHARGE) > 0
                && level instanceof ServerLevel serverLevel
                && !RespawnAnchorBlock.canSetSpawn(serverLevel, pos)) {
            // Charging with glowstone still works when charge < max; anything else would detonate the anchor.
            boolean charging = stack.is(Items.GLOWSTONE)
                    && state.getValue(RespawnAnchorBlock.CHARGE) < RespawnAnchorBlock.MAX_CHARGES;
            return !charging;
        }
        if (state.getBlock() instanceof CakeBlock) {
            if (stack.is(ItemTags.CANDLES) && state.getValue(CakeBlock.BITES) == 0
                    && Block.byItem(stack.getItem()) instanceof CandleBlock) {
                return true;
            }
            // Eating keeps the same block until the last bite, which removes it.
            return state.getValue(CakeBlock.BITES) == CakeBlock.MAX_BITES;
        }
        if (state.getBlock() instanceof CandleCakeBlock) {
            if (stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE)) {
                return false;
            }
            boolean candleHit = context.getClickLocation().y - pos.getY() > 0.5;
            if (stack.isEmpty() && candleHit && state.getValue(AbstractCandleBlock.LIT)) {
                return false;
            }
            // Eating a candle cake turns it back into a cake.
            return true;
        }
        if (state.getBlock() instanceof FlowerPotBlock pot) {
            boolean filled = pot.getEmptyPot() != pot;
            boolean holdsPlant = false;
            if (stack.getItem() instanceof BlockItem blockItem) {
                Identifier id = BuiltInRegistries.BLOCK.getKey(blockItem.getBlock());
                holdsPlant = pot.getEmptyPot().getFullPotsView().containsKey(id);
            }
            if (filled) {
                // A plant item on a filled pot is consumed without changing the block; anything else empties the pot.
                return !holdsPlant;
            }
            return holdsPlant;
        }
        if (state.getBlock() instanceof AbstractCauldronBlock) {
            if (stack.is(Items.GLASS_BOTTLE) || stack.getItem() instanceof PotionItem) {
                return true;
            }
            if (stack.is(Items.WATER_BUCKET) || stack.is(Items.LAVA_BUCKET) || stack.is(Items.POWDER_SNOW_BUCKET)) {
                return true;
            }
            // An empty cauldron does nothing with an empty bucket.
            return stack.is(Items.BUCKET) && state.getBlock() != Blocks.CAULDRON;
        }
        if (state.getBlock() instanceof PumpkinBlock && stack.canPerformAction(ItemAbilities.SHEARS_CARVE)) {
            return true;
        }
        if (state.getBlock() instanceof TntBlock
                && (stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE))) {
            return true;
        }
        if (state.getBlock() instanceof BeehiveBlock && state.getValue(BeehiveBlock.HONEY_LEVEL) >= 5
                && (stack.canPerformAction(ItemAbilities.SHEARS_HARVEST) || stack.is(Items.GLASS_BOTTLE))) {
            return true;
        }
        return false;
    }

    private static boolean shouldBlockItemUse(BlockState state, ItemStack stack) {
        if (stack.getItem() instanceof HoneycombItem && HoneycombItem.getWaxed(state).isPresent()) {
            return true;
        }
        if (stack.is(Items.ENDER_EYE) && state.is(Blocks.END_PORTAL_FRAME)
                && !state.getValue(EndPortalFrameBlock.HAS_EYE)) {
            return true;
        }
        return stack.canPerformAction(ItemAbilities.FIRESTARTER_LIGHT)
                && (CampfireBlock.canLight(state) || CandleBlock.canLight(state) || CandleCakeBlock.canLight(state));
    }

    /**
     * @return the warded replaceable position a held block item would be placed into, or null
     */
    private static @Nullable BlockPos wardedPlacementTarget(Level level, ItemStack stack, UseOnContext context) {
        if (!(stack.getItem() instanceof BlockItem)) {
            return null;
        }
        BlockPlaceContext placeContext = new BlockPlaceContext(context);
        BlockPos target = placeContext.getClickedPos();
        if (WardedBlocksData.isWarded(level, target) && level.getBlockState(target).canBeReplaced(placeContext)) {
            return target;
        }
        return null;
    }

    public static void onEntityPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof Level level)) {
            return;
        }
        List<BlockPos> blocked = new ArrayList<>();
        if (event instanceof BlockEvent.EntityMultiPlaceEvent multi) {
            for (BlockSnapshot snapshot : multi.getReplacedBlockSnapshots()) {
                if (WardedBlocksData.isWarded(level, snapshot.getPos())) {
                    blocked.add(snapshot.getPos());
                }
            }
        } else if (WardedBlocksData.isWarded(level, event.getPos())) {
            blocked.add(event.getPos());
        }
        if (blocked.isEmpty()) {
            return;
        }
        event.setCanceled(true);
        Entity entity = event.getEntity();
        for (BlockPos pos : blocked) {
            Direction face = entity != null ? WardedBlocksData.faceFromEntity(entity, pos) : Direction.UP;
            showBlocked(level, pos, face, WardedBlocksData.faceCenter(pos, face), entity);
        }
    }

    public static void onAlterGround(AlterGroundEvent event) {
        // World generation runs on worker threads with a WorldGenRegion, never a ServerLevel.
        if (!(event.getContext().level() instanceof ServerLevel serverLevel)
                || !WardedBlocksData.hasWards(serverLevel)) {
            return;
        }
        AlterGroundEvent.StateProvider delegate = event.getStateProvider();
        event.setStateProvider((level, random, pos) -> {
            if (WardedBlocksData.isWarded(serverLevel, pos)) {
                WardedBlocksData.onWardStopped(serverLevel, pos, Direction.UP, null);
                return null;
            }
            return delegate.getState(level, random, pos);
        });
    }

    public static void onFluidPlaceBlock(BlockEvent.FluidPlaceBlockEvent event) {
        if (event.getLevel() instanceof Level level && WardedBlocksData.isWarded(level, event.getPos())) {
            event.setCanceled(true);
        }
    }

    public static void onFarmlandTrample(BlockEvent.FarmlandTrampleEvent event) {
        if (!(event.getLevel() instanceof Level level) || !WardedBlocksData.isWarded(level, event.getPos())) {
            return;
        }
        event.setCanceled(true);
        BlockPos pos = event.getPos();
        showBlocked(level, pos, Direction.UP, WardedBlocksData.faceCenter(pos, Direction.UP), event.getEntity());
    }

    private record BucketBlocked(BlockPos pos, Direction face, Vec3 hitPoint) {
    }

    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getItemStack().getItem() instanceof BucketItem bucket)) {
            return;
        }
        Player player = event.getEntity();
        Level level = player.level();
        if (level instanceof ServerLevel serverLevel && !WardedBlocksData.hasWards(serverLevel)) {
            return;
        }
        BucketBlocked blocked = findBlockedBucketTarget(level, player, bucket);
        if (blocked == null) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        showBlocked(level, blocked.pos(), blocked.face(), blocked.hitPoint(), player);
    }

    private static @Nullable BucketBlocked findBlockedBucketTarget(Level level, Player player, BucketItem bucket) {
        BlockHitResult hitResult = Item.getPlayerPOVHitResult(level, player,
                bucket.content == Fluids.EMPTY ? ClipContext.Fluid.SOURCE_ONLY : ClipContext.Fluid.NONE);
        if (hitResult.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        BlockPos pos = hitResult.getBlockPos();
        Direction face = hitResult.getDirection();
        if (bucket.content == Fluids.EMPTY) {
            if (!WardedBlocksData.isWarded(level, pos)) {
                return null;
            }
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof BucketPickup && !state.getFluidState().isEmpty()) {
                return new BucketBlocked(pos, face, hitResult.getLocation());
            }
            return null;
        }
        BlockState clicked = level.getBlockState(pos);
        boolean canContain = clicked.getBlock() instanceof LiquidBlockContainer container
                && container.canPlaceLiquid(player, level, pos, clicked, bucket.content);
        BlockPos placePos = canContain && bucket.content == Fluids.WATER ? pos : pos.relative(face);
        if (!WardedBlocksData.isWarded(level, placePos)) {
            return null;
        }
        BlockState target = level.getBlockState(placePos);
        boolean changesBlock = target.canBeReplaced(bucket.content)
                || target.getBlock() instanceof LiquidBlockContainer container
                && container.canPlaceLiquid(player, level, placePos, target, bucket.content);
        if (!changesBlock) {
            return null;
        }
        return new BucketBlocked(placePos, placePos.equals(pos) ? face : face.getOpposite(), hitResult.getLocation());
    }
}
