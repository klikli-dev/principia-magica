// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.GolemBonemeal;
import com.klikli_dev.principiamagica.content.golem.job.GolemDrops;
import com.klikli_dev.principiamagica.content.golem.spec.GolemSpec;
import com.klikli_dev.principiamagica.content.stylus.client.WardFaceGeometry;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusItem;
import com.klikli_dev.principiamagica.content.stylus.item.StylusCollet;
import com.klikli_dev.principiamagica.content.stylus.item.StylusHandle;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.klikli_dev.principiamagica.content.stylus.item.StylusShaft;
import com.klikli_dev.principiamagica.content.stylus.lens.CleavingLens;
import com.klikli_dev.principiamagica.content.stylus.lens.StylusLensKind;
import com.klikli_dev.principiamagica.content.stylus.lens.VerdureLens;
import com.klikli_dev.principiamagica.content.stylus.lens.WardingLens;
import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import com.klikli_dev.principiamagica.network.messages.MessageWardHit;
import com.klikli_dev.principiamagica.network.messages.MessageWardHitRequest;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.GolemMaterialRegistry;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.SculkSpreader;
import net.minecraft.world.level.block.SculkVeinBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TurtleEggBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.PistonType;
import net.minecraft.world.level.levelgen.feature.RootSystemFeature;
import net.minecraft.world.level.levelgen.feature.configurations.RootSystemConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProviderType;
import net.minecraft.world.level.levelgen.feature.treedecorators.AlterGroundDecorator;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecorator;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.core.Holder;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import java.util.Set;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

import org.jspecify.annotations.Nullable;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

public class WardedBlocksGameTests {

    private static ServerPlayer playerAt(GameTestHelper helper, BlockPos relPos, GameType gameType) {
        ServerPlayer player = MockPlayers.serverPlayer(helper, gameType);
        player.getAbilities().instabuild = gameType == GameType.CREATIVE;
        Vec3 world = Vec3.atBottomCenterOf(helper.absolutePos(relPos));
        player.setPos(world.x, world.y, world.z);
        return player;
    }

    private static BlockPos placeStone(GameTestHelper helper, BlockPos rel) {
        helper.setBlock(rel, Blocks.STONE.defaultBlockState());
        return helper.absolutePos(rel);
    }

    private static InteractionResult useOnBlock(GameTestHelper helper, ServerPlayer player, ItemStack stack,
                                               BlockPos absPos, Direction face) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(WardedBlocksData.faceCenter(absPos, face), face, absPos, false);
        return player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND, hit);
    }

    private static void lookAt(ServerPlayer player, Vec3 target) {
        Vec3 eye = player.getEyePosition();
        double dx = target.x - eye.x;
        double dy = target.y - eye.y;
        double dz = target.z - eye.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        player.setXRot((float) -Math.toDegrees(Math.atan2(dy, horizontal)));
        player.setYRot((float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0));
    }

    private static ServerPlayer playerLookingAt(GameTestHelper helper, BlockPos relFrom, BlockPos absTarget) {
        ServerPlayer player = playerAt(helper, relFrom, GameType.SURVIVAL);
        lookAt(player, WardedBlocksData.faceCenter(absTarget, Direction.UP));
        return player;
    }

    public static void wardBreakPrevention(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        ServerPlayer stranger = playerAt(helper, new BlockPos(1, 2, 2), GameType.SURVIVAL);
        ServerPlayer creative = playerAt(helper, new BlockPos(1, 2, 3), GameType.CREATIVE);
        BlockPos pos = placeStone(helper, new BlockPos(4, 2, 2));
        WardedBlocksData data = WardedBlocksData.of(level);
        data.ward(level, pos, owner.getUUID());
        BlockState state = level.getBlockState(pos);
        helper.assertTrue(WardedBlocksData.isWarded(level, pos), "Stone should be warded");

        for (ServerPlayer player : List.of(owner, stranger)) {
            PlayerEvent.BreakSpeed speed = new PlayerEvent.BreakSpeed(player, state, 3.0F, pos);
            NeoForge.EVENT_BUS.post(speed);
            helper.assertTrue(speed.getNewSpeed() < 0.0F, "Break speed must be negative for " + player.getName().getString());

            BreakBlockEvent breakEvent = new BreakBlockEvent(level, pos, state, player);
            NeoForge.EVENT_BUS.post(breakEvent);
            helper.assertTrue(breakEvent.isCanceled(), "Break event must be cancelled for " + player.getName().getString());
            helper.assertTrue(breakEvent.shouldNotifyClient(), "Cancelled server break must notify the client");

            helper.assertFalse(player.gameMode.destroyBlock(pos), "Survival destroyBlock must fail");
            helper.assertTrue(level.getBlockState(pos).is(Blocks.STONE), "Warded block must remain");
            helper.assertTrue(data.isWarded(pos), "Ward must remain after blocked break");
        }

        PlayerEvent.BreakSpeed creativeSpeed = new PlayerEvent.BreakSpeed(creative, state, 3.0F, pos);
        NeoForge.EVENT_BUS.post(creativeSpeed);
        helper.assertTrue(creativeSpeed.getNewSpeed() > 0.0F, "Creative break speed must not be cancelled");

        helper.assertTrue(creative.gameMode.destroyBlock(pos), "Creative break must succeed");
        helper.assertTrue(level.getBlockState(pos).isAir(), "Creative break must remove the block");
        helper.assertFalse(data.isWarded(pos), "Creative break must clear the ward");
        helper.succeed();
    }

    public static void wardExplosionAndFire(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);

        BlockPos stone = placeStone(helper, new BlockPos(4, 2, 2));
        data.ward(level, stone, owner.getUUID());
        level.explode(null, stone.getX() + 0.5, stone.getY() + 0.5, stone.getZ() + 0.5, 2.0F,
                Level.ExplosionInteraction.BLOCK);
        helper.assertTrue(level.getBlockState(stone).is(Blocks.STONE), "Explosion must not destroy a warded block");
        helper.assertTrue(data.isWarded(stone), "Explosion must not clear the ward");

        BlockPos planks = placeStone(helper, new BlockPos(6, 2, 2));
        helper.setBlock(new BlockPos(6, 2, 2), Blocks.OAK_PLANKS.defaultBlockState());
        data.ward(level, planks, owner.getUUID());
        try {
            Method checkBurnOut = FireBlock.class.getDeclaredMethod("checkBurnOut", Level.class, BlockPos.class,
                    int.class, RandomSource.class, int.class, Direction.class);
            checkBurnOut.setAccessible(true);
            checkBurnOut.invoke(Blocks.FIRE, level, planks, 1, RandomSource.create(0L), 0, Direction.DOWN);
        } catch (ReflectiveOperationException exception) {
            helper.fail("FireBlock.checkBurnOut should be callable: " + exception);
        }
        helper.assertTrue(level.getBlockState(planks).is(Blocks.OAK_PLANKS), "Fire must not burn a warded block away");
        helper.assertTrue(data.isWarded(planks), "Fire must not clear the ward");
        helper.succeed();
    }

    public static void wardPistonPushAndDestroyReaction(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);

        BlockPos pushPiston = new BlockPos(2, 2, 2);
        BlockPos pushBlock = new BlockPos(3, 2, 2);
        BlockPos pushPower = new BlockPos(1, 2, 2);
        helper.setBlock(pushPiston, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
        BlockPos pushAbs = placeStone(helper, pushBlock);
        data.ward(level, pushAbs, owner.getUUID());

        BlockPos destroyPiston = new BlockPos(2, 2, 4);
        BlockPos destroyBlock = new BlockPos(3, 2, 4);
        BlockPos destroyPower = new BlockPos(1, 2, 4);
        helper.setBlock(destroyPiston, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
        helper.setBlock(destroyBlock, Blocks.TORCH.defaultBlockState());
        BlockPos destroyAbs = helper.absolutePos(destroyBlock);
        data.ward(level, destroyAbs, owner.getUUID());

        helper.setBlock(pushPower, Blocks.REDSTONE_BLOCK);
        helper.setBlock(destroyPower, Blocks.REDSTONE_BLOCK);

        helper.runAfterDelay(10, () -> {
            helper.assertTrue(level.getBlockState(pushAbs).is(Blocks.STONE), "Piston must not push a warded block");
            helper.assertFalse(level.getBlockState(helper.absolutePos(pushPiston)).getValue(PistonBaseBlock.EXTENDED),
                    "Blocked piston must not extend");
            helper.assertTrue(level.getBlockState(destroyAbs).is(Blocks.TORCH),
                    "Piston destroy reaction must not destroy a warded block");
            helper.assertFalse(level.getBlockState(helper.absolutePos(destroyPiston)).getValue(PistonBaseBlock.EXTENDED),
                    "Destroy-reaction piston must not extend");
            helper.assertTrue(data.isWarded(pushAbs) && data.isWarded(destroyAbs), "Piston must not clear wards");
            helper.succeed();
        });
    }

    public static void wardPistonStickyPull(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);

        BlockPos baseRel = new BlockPos(2, 2, 6);
        BlockPos headRel = new BlockPos(3, 2, 6);
        BlockPos blockRel = new BlockPos(4, 2, 6);
        BlockPos blockAbs = placeStone(helper, blockRel);
        data.ward(level, blockAbs, owner.getUUID());

        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ON_PLACE;
        level.setBlock(helper.absolutePos(headRel), Blocks.PISTON_HEAD.defaultBlockState()
                .setValue(PistonHeadBlock.FACING, Direction.EAST)
                .setValue(PistonHeadBlock.TYPE, PistonType.STICKY), flags);
        level.setBlock(helper.absolutePos(baseRel), Blocks.STICKY_PISTON.defaultBlockState()
                .setValue(PistonBaseBlock.FACING, Direction.EAST)
                .setValue(PistonBaseBlock.EXTENDED, true), flags);
        BlockPos baseAbs = helper.absolutePos(baseRel);
        level.blockEvent(baseAbs, Blocks.STICKY_PISTON, 1, Direction.EAST.get3DDataValue());

        helper.assertTrue(level.getBlockState(blockAbs).is(Blocks.STONE), "Sticky piston must not pull a warded block");
        helper.assertTrue(data.isWarded(blockAbs), "Sticky pull must not clear the ward");
        helper.succeed();
    }

    public static void wardMobsGolemsAndCleaving(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        ServerPlayer stranger = playerAt(helper, new BlockPos(1, 2, 2), GameType.SURVIVAL);
        ServerPlayer creative = playerAt(helper, new BlockPos(1, 2, 3), GameType.CREATIVE);
        WardedBlocksData data = WardedBlocksData.of(level);

        BlockPos golemBlock = placeStone(helper, new BlockPos(4, 2, 2));
        data.ward(level, golemBlock, owner.getUUID());
        GolemEntity golem = new GolemEntity(EntityTypeRegistry.GOLEM.get(), level);
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));
        golem.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 2, 2))));
        List<ItemStack> drops = GolemDrops.breakBlock(level, golem, golemBlock, level.getBlockState(golemBlock));
        helper.assertTrue(drops.isEmpty(), "Golem harvest must yield no drops from a warded block");
        helper.assertTrue(level.getBlockState(golemBlock).is(Blocks.STONE), "Golem must not break a warded block");
        helper.assertTrue(data.isWarded(golemBlock), "Golem path must not clear the ward");

        BlockPos mobBlock = placeStone(helper, new BlockPos(6, 2, 2));
        data.ward(level, mobBlock, owner.getUUID());
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(5, 2, 2));
        helper.assertFalse(level.destroyBlock(mobBlock, true, zombie, 512), "Mob destroyBlock must fail on a ward");
        helper.assertTrue(level.getBlockState(mobBlock).is(Blocks.STONE), "Mob must not destroy a warded block");
        LivingDestroyBlockEvent destroyEvent = new LivingDestroyBlockEvent(zombie, mobBlock, level.getBlockState(mobBlock));
        NeoForge.EVENT_BUS.post(destroyEvent);
        helper.assertTrue(destroyEvent.isCanceled(), "LivingDestroyBlockEvent must be cancelled for a ward");
        zombie.discard();

        BlockPos lensBlock = placeStone(helper, new BlockPos(8, 2, 2));
        data.ward(level, lensBlock, owner.getUUID());
        BlockState lensState = level.getBlockState(lensBlock);
        ItemStack tool = CleavingLens.createVirtualTool(level, StylusCollet.BRASS, false);
        for (ServerPlayer player : List.of(owner, stranger)) {
            helper.assertFalse(CleavingLens.breakWithMode(level, player, lensBlock, lensState, StylusLightMode.LUNAR, tool),
                    "Survival Cleaving Lens must not break a warded block");
            helper.assertTrue(level.getBlockState(lensBlock).is(Blocks.STONE), "Cleaving lens must not destroy the ward block");
        }
        helper.assertTrue(CleavingLens.breakWithMode(level, creative, lensBlock, lensState, StylusLightMode.LUNAR, tool),
                "Creative Cleaving Lens may break a warded block");
        helper.assertTrue(level.getBlockState(lensBlock).isAir(), "Creative Cleaving Lens removes the block");
        helper.assertFalse(data.isWarded(lensBlock), "Creative Cleaving Lens clears the ward");
        helper.succeed();
    }

    public static void wardMultipartAndStateChanges(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);

        // Door halves and state change.
        BlockPos doorLowerRel = new BlockPos(4, 2, 2);
        BlockState doorLowerState = Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER).setValue(DoorBlock.FACING, Direction.NORTH);
        BlockState doorUpperState = doorLowerState.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
        helper.setBlock(doorLowerRel, doorLowerState);
        helper.setBlock(doorLowerRel.above(), doorUpperState);
        BlockPos doorLower = helper.absolutePos(doorLowerRel);
        BlockPos doorUpper = helper.absolutePos(doorLowerRel.above());
        data.ward(level, doorLower, owner.getUUID());
        helper.assertTrue(data.isWarded(doorLower) && data.isWarded(doorUpper), "Door must ward both halves");

        level.setBlock(doorLower, level.getBlockState(doorLower).setValue(DoorBlock.OPEN, true), Block.UPDATE_CLIENTS);
        helper.assertTrue(data.isWarded(doorLower), "Opening a door keeps its ward");
        BreakBlockEvent upperBreak = new BreakBlockEvent(level, doorUpper, level.getBlockState(doorUpper), owner);
        NeoForge.EVENT_BUS.post(upperBreak);
        helper.assertTrue(upperBreak.isCanceled(), "Breaking the upper door half must be prevented");
        data.unward(level, doorLower);
        helper.assertFalse(data.isWarded(doorLower) || data.isWarded(doorUpper), "Unwarding a door clears both halves");

        // Bed halves.
        BlockPos bedFootRel = new BlockPos(6, 2, 2);
        BlockState bedFootState = Blocks.RED_BED.defaultBlockState()
                .setValue(BedBlock.PART, BedPart.FOOT).setValue(BedBlock.FACING, Direction.EAST);
        BlockState bedHeadState = bedFootState.setValue(BedBlock.PART, BedPart.HEAD);
        helper.setBlock(bedFootRel, bedFootState);
        helper.setBlock(bedFootRel.east(), bedHeadState);
        BlockPos bedFoot = helper.absolutePos(bedFootRel);
        BlockPos bedHeadAbs = helper.absolutePos(bedFootRel.east());
        data.ward(level, bedFoot, owner.getUUID());
        helper.assertTrue(data.isWarded(bedFoot) && data.isWarded(bedHeadAbs), "Bed must ward both halves");
        data.unward(level, bedHeadAbs);

        // Double chest halves.
        BlockPos chestLeftRel = new BlockPos(8, 2, 2);
        BlockState chestLeftState = Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT);
        BlockState chestRightState = chestLeftState.setValue(ChestBlock.TYPE, ChestType.RIGHT);
        helper.setBlock(chestLeftRel, chestLeftState);
        helper.setBlock(chestLeftRel.east(), chestRightState);
        BlockPos chestLeft = helper.absolutePos(chestLeftRel);
        BlockPos chestRightAbs = helper.absolutePos(chestLeftRel.east());
        data.ward(level, chestLeft, owner.getUUID());
        helper.assertTrue(data.isWarded(chestLeft) && data.isWarded(chestRightAbs), "Double chest must ward both halves");
        data.unward(level, chestLeft);

        // Tall flower halves.
        BlockPos tallLowerRel = new BlockPos(10, 2, 2);
        helper.setBlock(tallLowerRel.below(), Blocks.DIRT.defaultBlockState());
        BlockState tallLowerState = Blocks.SUNFLOWER.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER);
        helper.setBlock(tallLowerRel, tallLowerState);
        helper.setBlock(tallLowerRel.above(), tallLowerState.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER));
        BlockPos tallLower = helper.absolutePos(tallLowerRel);
        BlockPos tallUpper = helper.absolutePos(tallLowerRel.above());
        helper.assertTrue(WardedBlocksData.isValidWardTarget(level, tallLower), "Tall flowers are valid ward targets");
        data.ward(level, tallLower, owner.getUUID());
        helper.assertTrue(data.isWarded(tallLower) && data.isWarded(tallUpper), "Tall flower must ward both halves");
        data.unward(level, tallLower);

        // Invalid targets.
        BlockPos stone = placeStone(helper, new BlockPos(4, 2, 4));
        BlockPos air = helper.absolutePos(new BlockPos(5, 2, 4));
        helper.setBlock(new BlockPos(5, 2, 4), Blocks.SHORT_GRASS.defaultBlockState());
        BlockPos grass = helper.absolutePos(new BlockPos(5, 2, 4));
        helper.setBlock(new BlockPos(6, 2, 4), Blocks.BEDROCK.defaultBlockState());
        BlockPos bedrock = helper.absolutePos(new BlockPos(6, 2, 4));
        helper.assertTrue(WardedBlocksData.isValidWardTarget(level, stone), "Stone is a valid ward target");
        helper.assertFalse(WardedBlocksData.isValidWardTarget(level, air), "Air is not a valid ward target");
        helper.assertFalse(WardedBlocksData.isValidWardTarget(level, grass), "Replaceable plants are not valid ward targets");
        helper.assertFalse(WardedBlocksData.isValidWardTarget(level, bedrock), "Unbreakable blocks are not valid ward targets");

        // Rewriting the same block keeps its ward; a type change keeps it too, only air or fluid ends it.
        data.ward(level, stone, owner.getUUID());
        helper.assertTrue(data.isWarded(stone), "Stone is warded");
        level.setBlock(stone, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        helper.assertTrue(data.isWarded(stone), "Rewriting the same block keeps its ward");
        level.setBlock(stone, Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(data.isWarded(stone), "Replacing the block type keeps its ward");
        level.setBlock(stone, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertFalse(data.isWarded(stone), "Becoming air clears the ward");

        // Chunk load pruning clears a ward whose block is gone but keeps one whose block changed type.
        BlockPos stalePos = placeStone(helper, new BlockPos(12, 2, 4));
        WardedBlocksData stale = new WardedBlocksData();
        stale.ward(level, stalePos, owner.getUUID());
        helper.assertTrue(stale.isWarded(stalePos), "Detached ward exists before prune");
        level.setBlock(stalePos, Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
        stale.pruneChunk(level, ChunkPos.containing(stalePos));
        helper.assertTrue(stale.isWarded(stalePos), "Prune keeps a ward whose block changed type");
        helper.assertValueEqual(Blocks.DIRT, stale.blockAt(stalePos).orElse(null), "Prune updates the stored block type");
        level.setBlock(stalePos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        stale.pruneChunk(level, ChunkPos.containing(stalePos));
        helper.assertFalse(stale.isWarded(stalePos), "Prune clears a ward whose block is gone");
        helper.succeed();
    }

    public static void wardHitBroadcastThrottle(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);
        BlockPos pos = placeStone(helper, new BlockPos(4, 2, 2));
        data.ward(level, pos, owner.getUUID());

        helper.assertTrue(WardedBlocksData.tryWardHitBroadcast(level, pos, Direction.NORTH,
                WardedBlocksData.faceCenter(pos, Direction.NORTH), null),
                "First ward hit broadcast is sent");
        helper.assertFalse(WardedBlocksData.tryWardHitBroadcast(level, pos, Direction.NORTH,
                WardedBlocksData.faceCenter(pos, Direction.NORTH), null),
                "Immediate repeat within the throttle window is suppressed");

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        MessageWardHit hit = MessageWardHit.of(pos, Direction.WEST, WardedBlocksData.faceCenter(pos, Direction.WEST));
        MessageWardHit.STREAM_CODEC.encode(buf, hit);
        MessageWardHit decoded = MessageWardHit.STREAM_CODEC.decode(buf);
        helper.assertValueEqual(pos, decoded.pos(), "Ward hit payload position");
        helper.assertValueEqual(Direction.WEST, decoded.face(), "Ward hit payload face");
        helper.assertValueEqual(hit.localX(), decoded.localX(), "Ward hit payload local X");
        MessageWardHitRequest request = MessageWardHitRequest.of(pos, Direction.WEST, 0.5F, 0.5F, 0.5F);
        MessageWardHitRequest.STREAM_CODEC.encode(buf, request);
        MessageWardHitRequest decodedRequest = MessageWardHitRequest.STREAM_CODEC.decode(buf);
        buf.release();
        helper.assertValueEqual(pos, decodedRequest.pos(), "Ward hit request position");
        helper.assertValueEqual(Direction.WEST, decodedRequest.face(), "Ward hit request face");

        data.unward(level, pos);
        helper.assertFalse(WardedBlocksData.tryWardHitBroadcast(level, pos, Direction.NORTH,
                WardedBlocksData.faceCenter(pos, Direction.NORTH), null),
                "No hit broadcast for an unwarded block");
        helper.succeed();
    }

    public static void wardSilverfishDoesNotMerge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);
        BlockPos hostRel = new BlockPos(4, 2, 2);
        BlockPos hostAbs = placeStone(helper, hostRel);
        data.ward(level, hostAbs, owner.getUUID());
        Silverfish silverfish = helper.spawn(EntityType.SILVERFISH, new BlockPos(3, 2, 2));
        try {
            Class<?> goalClass = Class.forName("net.minecraft.world.entity.monster.Silverfish$SilverfishMergeWithStoneGoal");
            var constructor = goalClass.getDeclaredConstructor(Silverfish.class);
            constructor.setAccessible(true);
            Object goal = constructor.newInstance(silverfish);
            Field direction = goalClass.getDeclaredField("selectedDirection");
            direction.setAccessible(true);
            direction.set(goal, Direction.EAST);
            Field doMerge = goalClass.getDeclaredField("doMerge");
            doMerge.setAccessible(true);
            doMerge.set(goal, true);

            Method canUse = goalClass.getDeclaredMethod("canUse");
            canUse.setAccessible(true);
            boolean choseWardedHost = false;
            for (int attempt = 0; attempt < 200; attempt++) {
                doMerge.setBoolean(goal, true);
                boolean result = (Boolean) canUse.invoke(goal);
                if (result && doMerge.getBoolean(goal)) {
                    choseWardedHost = true;
                    break;
                }
            }
            helper.assertFalse(choseWardedHost, "A silverfish goal must not choose a warded host block");
            doMerge.setBoolean(goal, true);
            Method start = goalClass.getDeclaredMethod("start");
            start.setAccessible(true);
            start.invoke(goal);
            helper.assertFalse(silverfish.isRemoved(), "A silverfish must not vanish trying to merge into a warded block");
            helper.assertTrue(level.getBlockState(hostAbs).is(Blocks.STONE), "The warded host block remains");
            helper.assertTrue(data.isWarded(hostAbs), "The ward remains");
        } catch (ReflectiveOperationException exception) {
            helper.fail("Silverfish merge goal should be callable: " + exception);
        }
        helper.succeed();
    }

    public static void wardSealCostPerBlock(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);

        ItemStack stylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.addLight(stylus, StylusLightMode.LUNAR, 100);
        BlockPos stone = placeStone(helper, new BlockPos(4, 2, 2));
        helper.assertValueEqual(InteractionResult.SUCCESS, WardingLens.toggleSeal(player, stylus, level, stone),
                "Seal succeeds on stone");
        helper.assertTrue(data.isWarded(stone), "Stone is warded");
        helper.assertValueEqual(100 - 2, CastingStylusData.lunarLight(stylus), "Stone costs 2 Lunar light");
        CastingStylusItem.clearCooldown(player, stylus);
        helper.assertValueEqual(InteractionResult.SUCCESS, WardingLens.toggleSeal(player, stylus, level, stone),
                "Unseal succeeds");
        helper.assertValueEqual(98, CastingStylusData.lunarLight(stylus), "Unsealing costs nothing");
        helper.assertFalse(data.isWarded(stone), "Stone is unsealed");

        BlockPos doorLowerRel = new BlockPos(6, 2, 2);
        BlockState doorLowerState = Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER).setValue(DoorBlock.FACING, Direction.NORTH);
        helper.setBlock(doorLowerRel, doorLowerState);
        helper.setBlock(doorLowerRel.above(), doorLowerState.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        BlockPos doorLower = helper.absolutePos(doorLowerRel);
        BlockPos doorUpper = helper.absolutePos(doorLowerRel.above());
        CastingStylusItem.clearCooldown(player, stylus);
        helper.assertValueEqual(InteractionResult.SUCCESS, WardingLens.toggleSeal(player, stylus, level, doorLower),
                "Seal succeeds on door");
        helper.assertTrue(data.isWarded(doorLower) && data.isWarded(doorUpper), "Door wards both halves");
        helper.assertValueEqual(94, CastingStylusData.lunarLight(stylus), "Door costs 4 Lunar light");
        CastingStylusItem.clearCooldown(player, stylus);
        WardingLens.toggleSeal(player, stylus, level, doorLower);
        helper.assertValueEqual(94, CastingStylusData.lunarLight(stylus), "Unsealing a door costs nothing");
        helper.assertFalse(data.isWarded(doorLower) || data.isWarded(doorUpper), "Door unseals both halves");

        BlockPos chestLeftRel = new BlockPos(8, 2, 2);
        BlockState chestLeftState = Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT);
        helper.setBlock(chestLeftRel, chestLeftState);
        helper.setBlock(chestLeftRel.east(), chestLeftState.setValue(ChestBlock.TYPE, ChestType.RIGHT));
        BlockPos chestLeft = helper.absolutePos(chestLeftRel);
        BlockPos chestRight = helper.absolutePos(chestLeftRel.east());
        CastingStylusItem.clearCooldown(player, stylus);
        helper.assertValueEqual(InteractionResult.SUCCESS, WardingLens.toggleSeal(player, stylus, level, chestLeft),
                "Seal succeeds on double chest");
        helper.assertTrue(data.isWarded(chestLeft) && data.isWarded(chestRight), "Double chest wards both halves");
        helper.assertValueEqual(90, CastingStylusData.lunarLight(stylus), "Double chest costs 4 Lunar light");

        ItemStack lapis = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.LAPIS, StylusHandle.PITCH);
        CastingStylusData.addLight(lapis, StylusLightMode.LUNAR, 100);
        BlockPos lapisStone = placeStone(helper, new BlockPos(10, 2, 4));
        CastingStylusItem.clearCooldown(player, lapis);
        helper.assertValueEqual(InteractionResult.SUCCESS, WardingLens.toggleSeal(player, lapis, level, lapisStone),
                "Lapis collet seal succeeds");
        helper.assertValueEqual(99, CastingStylusData.lunarLight(lapis),
                "Lapis collet discounter keeps at least 1 light per block");
        helper.succeed();
    }

    public static void wardProtectsHoe(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);
        BlockPos dirtRel = new BlockPos(4, 2, 2);
        helper.setBlock(dirtRel, Blocks.DIRT.defaultBlockState());
        BlockPos dirt = helper.absolutePos(dirtRel);
        data.ward(level, dirt, player.getUUID());
        ItemStack hoe = new ItemStack(Items.IRON_HOE);
        useOnBlock(helper, player, hoe, dirt, Direction.UP);
        helper.assertTrue(level.getBlockState(dirt).is(Blocks.DIRT), "Hoe must not till a warded dirt block");
        helper.assertTrue(data.isWarded(dirt), "Hoe attempt keeps the ward");
        helper.assertValueEqual(0, player.getMainHandItem().getDamageValue(), "Blocked hoe does not damage the tool");
        helper.succeed();
    }

    public static void wardProtectsShovel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);
        BlockPos dirtRel = new BlockPos(4, 2, 2);
        helper.setBlock(dirtRel, Blocks.DIRT.defaultBlockState());
        BlockPos dirt = helper.absolutePos(dirtRel);
        data.ward(level, dirt, player.getUUID());
        ItemStack shovel = new ItemStack(Items.IRON_SHOVEL);
        useOnBlock(helper, player, shovel, dirt, Direction.UP);
        helper.assertTrue(level.getBlockState(dirt).is(Blocks.DIRT), "Shovel must not flatten a warded dirt block");
        helper.assertTrue(data.isWarded(dirt), "Shovel attempt keeps the ward");
        helper.assertValueEqual(0, player.getMainHandItem().getDamageValue(),
                "Blocked shovel does not damage the tool");
        helper.succeed();
    }

    public static void wardProtectsAxe(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);
        BlockPos logRel = new BlockPos(4, 2, 2);
        helper.setBlock(logRel, Blocks.OAK_LOG.defaultBlockState());
        BlockPos log = helper.absolutePos(logRel);
        data.ward(level, log, player.getUUID());
        ItemStack axe = new ItemStack(Items.IRON_AXE);
        useOnBlock(helper, player, axe, log, Direction.NORTH);
        helper.assertTrue(level.getBlockState(log).is(Blocks.OAK_LOG), "Axe must not strip a warded log");
        helper.assertTrue(data.isWarded(log), "Axe attempt keeps the ward");
        helper.assertValueEqual(0, player.getMainHandItem().getDamageValue(), "Blocked axe does not damage the tool");
        helper.succeed();
    }

    public static void wardProtectsBoneMeal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);
        BlockPos farmRel = new BlockPos(4, 2, 2);
        helper.setBlock(farmRel, Blocks.FARMLAND.defaultBlockState());
        helper.setBlock(farmRel.above(), Blocks.WHEAT.defaultBlockState());
        BlockPos crop = helper.absolutePos(farmRel.above());
        data.ward(level, crop, player.getUUID());
        ItemStack boneMeal = new ItemStack(Items.BONE_MEAL, 5);
        useOnBlock(helper, player, boneMeal, crop, Direction.UP);
        BlockState state = level.getBlockState(crop);
        helper.assertTrue(state.is(Blocks.WHEAT) && state.getValue(BlockStateProperties.AGE_7) == 0,
                "Bone meal must not grow a warded crop");
        helper.assertTrue(data.isWarded(crop), "Bone meal attempt keeps the ward");
        helper.assertValueEqual(5, player.getMainHandItem().getCount(), "Blocked bone meal is not consumed");
        helper.succeed();
    }

    public static void wardProtectsHoneycomb(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);
        BlockPos copperRel = new BlockPos(4, 2, 2);
        helper.setBlock(copperRel, Blocks.COPPER_BLOCK.defaultBlockState());
        BlockPos copper = helper.absolutePos(copperRel);
        data.ward(level, copper, player.getUUID());
        ItemStack honeycomb = new ItemStack(Items.HONEYCOMB, 3);
        useOnBlock(helper, player, honeycomb, copper, Direction.UP);
        helper.assertTrue(level.getBlockState(copper).is(Blocks.COPPER_BLOCK), "Honeycomb must not wax a warded block");
        helper.assertTrue(data.isWarded(copper), "Honeycomb attempt keeps the ward");
        helper.assertValueEqual(3, player.getMainHandItem().getCount(), "Blocked honeycomb is not consumed");
        helper.succeed();
    }

    public static void wardProtectsBucket(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos slabRel = new BlockPos(4, 2, 2);
        helper.setBlock(slabRel, Blocks.OAK_SLAB.defaultBlockState());
        BlockPos slab = helper.absolutePos(slabRel);
        ServerPlayer player = playerLookingAt(helper, new BlockPos(1, 2, 2), slab);
        WardedBlocksData data = WardedBlocksData.of(level);
        data.ward(level, slab, player.getUUID());

        ItemStack waterBucket = new ItemStack(Items.WATER_BUCKET);
        player.setItemInHand(InteractionHand.MAIN_HAND, waterBucket);
        BlockHitResult hit = new BlockHitResult(WardedBlocksData.faceCenter(slab, Direction.UP), Direction.UP, slab, false);
        player.gameMode.useItemOn(player, level, waterBucket, InteractionHand.MAIN_HAND, hit);
        player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
        helper.assertFalse(level.getBlockState(slab).getValue(BlockStateProperties.WATERLOGGED),
                "Water bucket must not waterlog a warded slab");
        helper.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET),
                "Blocked water bucket is not emptied");
        helper.assertTrue(data.isWarded(slab), "Water bucket attempt keeps the ward");

        BlockPos wetSlabRel = new BlockPos(6, 2, 2);
        helper.setBlock(wetSlabRel, Blocks.OAK_SLAB.defaultBlockState()
                .setValue(BlockStateProperties.WATERLOGGED, true));
        BlockPos wetSlab = helper.absolutePos(wetSlabRel);
        data.ward(level, wetSlab, player.getUUID());
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 3, 2))));
        lookAt(player, WardedBlocksData.faceCenter(wetSlab, Direction.UP));
        ItemStack emptyBucket = new ItemStack(Items.BUCKET);
        player.setItemInHand(InteractionHand.MAIN_HAND, emptyBucket);
        BlockHitResult wetHit = new BlockHitResult(WardedBlocksData.faceCenter(wetSlab, Direction.UP),
                Direction.UP, wetSlab, false);
        player.gameMode.useItemOn(player, level, emptyBucket, InteractionHand.MAIN_HAND, wetHit);
        player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
        helper.assertTrue(level.getBlockState(wetSlab).getValue(BlockStateProperties.WATERLOGGED),
                "Empty bucket must not take fluid from a warded waterlogged slab");
        helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "Blocked empty bucket stays empty");
        helper.assertTrue(data.isWarded(wetSlab), "Empty bucket attempt keeps the ward");
        helper.succeed();
    }

    public static void wardProtectsCreativeTools(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1), GameType.CREATIVE);
        WardedBlocksData data = WardedBlocksData.of(level);
        BlockPos dirtRel = new BlockPos(4, 2, 2);
        helper.setBlock(dirtRel, Blocks.DIRT.defaultBlockState());
        BlockPos dirt = helper.absolutePos(dirtRel);
        data.ward(level, dirt, player.getUUID());
        ItemStack hoe = new ItemStack(Items.IRON_HOE);
        useOnBlock(helper, player, hoe, dirt, Direction.UP);
        helper.assertTrue(level.getBlockState(dirt).is(Blocks.DIRT), "Creative hoe must not till a warded block");
        helper.assertTrue(data.isWarded(dirt), "Creative tool attempt keeps the ward");
        helper.succeed();
    }

    public static void wardAllowsDoorUse(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);
        BlockPos doorLowerRel = new BlockPos(4, 2, 2);
        BlockState doorLowerState = Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER).setValue(DoorBlock.FACING, Direction.NORTH);
        helper.setBlock(doorLowerRel, doorLowerState);
        helper.setBlock(doorLowerRel.above(), doorLowerState.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        BlockPos doorLower = helper.absolutePos(doorLowerRel);
        BlockPos doorUpper = helper.absolutePos(doorLowerRel.above());
        data.ward(level, doorLower, player.getUUID());
        useOnBlock(helper, player, ItemStack.EMPTY, doorLower, Direction.NORTH);
        helper.assertTrue(level.getBlockState(doorLower).getValue(DoorBlock.OPEN), "A warded door can still be opened");
        helper.assertTrue(level.getBlockState(doorUpper).getValue(DoorBlock.OPEN),
                "Opening a warded door opens its other half");
        helper.assertTrue(data.isWarded(doorLower) && data.isWarded(doorUpper), "Opening keeps the door wards");

        BlockPos leverRel = new BlockPos(6, 2, 2);
        helper.setBlock(leverRel, Blocks.LEVER.defaultBlockState());
        BlockPos lever = helper.absolutePos(leverRel);
        data.ward(level, lever, player.getUUID());
        useOnBlock(helper, player, ItemStack.EMPTY, lever, Direction.UP);
        helper.assertTrue(level.getBlockState(lever).getValue(BlockStateProperties.POWERED),
                "A warded lever can still be toggled");
        helper.assertTrue(data.isWarded(lever), "Toggling a lever keeps its ward");
        helper.succeed();
    }

    public static void wardSurvivesTypeChange(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);

        BlockPos dirtRel = new BlockPos(4, 2, 2);
        helper.setBlock(dirtRel, Blocks.DIRT.defaultBlockState());
        BlockPos dirt = helper.absolutePos(dirtRel);
        data.ward(level, dirt, player.getUUID());
        level.setBlock(dirt, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(level.getBlockState(dirt).is(Blocks.GRASS_BLOCK), "Dirt became grass");
        helper.assertTrue(data.isWarded(dirt), "Ward survives dirt turning to grass");

        BlockPos copperRel = new BlockPos(6, 2, 2);
        helper.setBlock(copperRel, Blocks.COPPER_BLOCK.defaultBlockState());
        BlockPos copper = helper.absolutePos(copperRel);
        data.ward(level, copper, player.getUUID());
        level.setBlock(copper, Blocks.EXPOSED_COPPER.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(level.getBlockState(copper).is(Blocks.EXPOSED_COPPER), "Copper oxidized");
        helper.assertTrue(data.isWarded(copper), "Ward survives copper oxidation");

        BlockPos doorLowerRel = new BlockPos(8, 2, 2);
        BlockState doorState = Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER).setValue(DoorBlock.FACING, Direction.NORTH);
        helper.setBlock(doorLowerRel, doorState);
        helper.setBlock(doorLowerRel.above(), doorState.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        BlockPos doorLower = helper.absolutePos(doorLowerRel);
        BlockPos doorUpper = helper.absolutePos(doorLowerRel.above());
        data.ward(level, doorLower, player.getUUID());
        level.setBlock(doorLower, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertFalse(data.isWarded(doorLower) || data.isWarded(doorUpper),
                "Removing one door half clears the ward on both halves");
        helper.succeed();
    }

    public static void wardRemovedOnAir(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);
        BlockPos stone = placeStone(helper, new BlockPos(4, 2, 2));
        data.ward(level, stone, player.getUUID());
        level.setBlock(stone, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(level.getBlockState(stone).isAir(), "Stone became air");
        helper.assertFalse(data.isWarded(stone), "Ward is gone when the block becomes air");

        BlockPos dirtRel = new BlockPos(6, 2, 2);
        helper.setBlock(dirtRel, Blocks.DIRT.defaultBlockState());
        BlockPos dirt = helper.absolutePos(dirtRel);
        data.ward(level, dirt, player.getUUID());
        level.setBlock(dirt, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(level.getBlockState(dirt).is(Blocks.WATER), "Dirt became water");
        helper.assertFalse(data.isWarded(dirt), "Ward is gone when the block becomes pure fluid");
        helper.succeed();
    }

    public static void wardProtectsOtherRightClicks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);

        BlockPos campfireRel = new BlockPos(4, 2, 2);
        helper.setBlock(campfireRel, Blocks.CAMPFIRE.defaultBlockState()
                .setValue(BlockStateProperties.LIT, false));
        BlockPos campfire = helper.absolutePos(campfireRel);
        data.ward(level, campfire, player.getUUID());
        ItemStack flint = new ItemStack(Items.FLINT_AND_STEEL);
        useOnBlock(helper, player, flint, campfire, Direction.UP);
        helper.assertFalse(level.getBlockState(campfire).getValue(BlockStateProperties.LIT),
                "Flint and steel must not light a warded campfire");
        helper.assertValueEqual(0, player.getMainHandItem().getDamageValue(),
                "Blocked flint and steel is not damaged");
        helper.assertTrue(data.isWarded(campfire), "Flint and steel keeps the ward");

        BlockPos pumpkinRel = new BlockPos(6, 2, 2);
        helper.setBlock(pumpkinRel, Blocks.PUMPKIN.defaultBlockState());
        BlockPos pumpkin = helper.absolutePos(pumpkinRel);
        data.ward(level, pumpkin, player.getUUID());
        ItemStack shears = new ItemStack(Items.SHEARS);
        useOnBlock(helper, player, shears, pumpkin, Direction.NORTH);
        helper.assertTrue(level.getBlockState(pumpkin).is(Blocks.PUMPKIN), "Shears must not carve a warded pumpkin");
        helper.assertValueEqual(0, player.getMainHandItem().getDamageValue(), "Blocked shears are not damaged");
        helper.assertTrue(data.isWarded(pumpkin), "Shears keep the ward");

        BlockPos cakeRel = new BlockPos(8, 2, 2);
        helper.setBlock(cakeRel, Blocks.CAKE.defaultBlockState());
        BlockPos cake = helper.absolutePos(cakeRel);
        data.ward(level, cake, player.getUUID());
        ItemStack candle = new ItemStack(Items.CANDLE);
        useOnBlock(helper, player, candle, cake, Direction.UP);
        helper.assertTrue(level.getBlockState(cake).is(Blocks.CAKE), "A candle must not turn a warded cake");
        helper.assertValueEqual(1, player.getMainHandItem().getCount(), "Blocked candle is not consumed");
        helper.assertTrue(data.isWarded(cake), "Cake stays warded");

        BlockPos potRel = new BlockPos(10, 2, 2);
        helper.setBlock(potRel, Blocks.FLOWER_POT.defaultBlockState());
        BlockPos pot = helper.absolutePos(potRel);
        data.ward(level, pot, player.getUUID());
        ItemStack poppy = new ItemStack(Items.POPPY);
        useOnBlock(helper, player, poppy, pot, Direction.UP);
        helper.assertTrue(level.getBlockState(pot).is(Blocks.FLOWER_POT), "A plant must not fill a warded flower pot");
        helper.assertValueEqual(1, player.getMainHandItem().getCount(), "Blocked plant is not consumed");
        helper.assertTrue(data.isWarded(pot), "Flower pot stays warded");

        BlockPos cauldronRel = new BlockPos(4, 2, 4);
        helper.setBlock(cauldronRel, Blocks.CAULDRON.defaultBlockState());
        BlockPos cauldron = helper.absolutePos(cauldronRel);
        data.ward(level, cauldron, player.getUUID());
        ItemStack waterBucket = new ItemStack(Items.WATER_BUCKET);
        useOnBlock(helper, player, waterBucket, cauldron, Direction.UP);
        helper.assertTrue(level.getBlockState(cauldron).is(Blocks.CAULDRON), "Water must not fill a warded cauldron");
        helper.assertValueEqual(1, player.getMainHandItem().getCount(), "Blocked water bucket is not emptied");
        helper.assertTrue(data.isWarded(cauldron), "Cauldron stays warded");

        BlockPos grassRel = new BlockPos(6, 2, 4);
        BlockPos grass = placeStone(helper, grassRel);
        data.ward(level, grass, player.getUUID());
        level.setBlock(grass, Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(data.isWarded(grass), "Ward stays on the replaceable grass");
        ItemStack dirtStack = new ItemStack(Items.DIRT, 2);
        useOnBlock(helper, player, dirtStack, grass, Direction.UP);
        helper.assertTrue(level.getBlockState(grass).is(Blocks.SHORT_GRASS),
                "A block must not be placed into a warded replaceable block");
        helper.assertValueEqual(2, player.getMainHandItem().getCount(), "Blocked placement is not consumed");
        helper.assertTrue(data.isWarded(grass), "Placement into the warded replaceable block keeps the ward");

        BlockPos stoneRel = new BlockPos(8, 2, 4);
        BlockPos stone = placeStone(helper, stoneRel);
        BlockPos sideGrassRel = new BlockPos(8, 2, 3);
        helper.setBlock(sideGrassRel, Blocks.SHORT_GRASS.defaultBlockState());
        BlockPos sideGrass = helper.absolutePos(sideGrassRel);
        data.ward(level, sideGrass, player.getUUID());
        level.setBlock(sideGrass, Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_ALL);
        ItemStack sideDirt = new ItemStack(Items.DIRT, 2);
        useOnBlock(helper, player, sideDirt, stone, Direction.NORTH);
        helper.assertTrue(level.getBlockState(sideGrass).is(Blocks.SHORT_GRASS),
                "A block must not be placed into an adjacent warded replaceable block");
        helper.assertValueEqual(2, player.getMainHandItem().getCount(),
                "Blocked adjacent placement is not consumed");

        BlockPos farmRel = new BlockPos(10, 2, 4);
        helper.setBlock(farmRel, Blocks.FARMLAND.defaultBlockState());
        BlockPos farm = helper.absolutePos(farmRel);
        data.ward(level, farm, player.getUUID());
        BlockEvent.FarmlandTrampleEvent trample = new BlockEvent.FarmlandTrampleEvent(level, farm,
                level.getBlockState(farm), 1.5, player);
        NeoForge.EVENT_BUS.post(trample);
        helper.assertTrue(trample.isCanceled(), "Farmland trampling a warded farmland is cancelled");
        helper.assertTrue(level.getBlockState(farm).is(Blocks.FARMLAND), "Warded farmland is not trampled");
        helper.assertTrue(data.isWarded(farm), "Trampling attempt keeps the ward");
        helper.succeed();
    }

    private static int countBlocksInRadius(ServerLevel level, BlockPos center, Block block, int rx, int ry, int rz) {
        int found = 0;
        for (BlockPos pos : BlockPos.betweenClosed(
                center.offset(-rx, -ry, -rz),
                center.offset(rx, ry, rz))) {
            if (level.getBlockState(pos).is(block)) {
                found++;
            }
        }
        return found;
    }

    private static DispenserBlockEntity setupDispenser(GameTestHelper helper, BlockPos dispenserRel, Direction facing,
                                                       ItemStack stack) {
        helper.setBlock(dispenserRel, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, facing));
        DispenserBlockEntity be = (DispenserBlockEntity) helper.getLevel()
                .getBlockEntity(helper.absolutePos(dispenserRel));
        be.setItem(0, stack);
        return be;
    }

    private static void triggerDispenser(ServerLevel level, BlockPos dispenserPos) {
        level.getBlockState(dispenserPos).tick(level, dispenserPos, level.getRandom());
    }

    private static int countNonEmptySlots(DispenserBlockEntity be) {
        int nonEmpty = 0;
        for (int i = 0; i < be.getContainerSize(); i++) {
            if (!be.getItem(i).isEmpty()) {
                nonEmpty++;
            }
        }
        return nonEmpty;
    }

    public static void wardProtectsDragonEgg(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer survival = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        ServerPlayer creative = playerAt(helper, new BlockPos(1, 2, 2), GameType.CREATIVE);
        WardedBlocksData data = WardedBlocksData.of(level);

        BlockPos eggRel = new BlockPos(4, 2, 2);
        helper.setBlock(eggRel, Blocks.DRAGON_EGG.defaultBlockState());
        BlockPos egg = helper.absolutePos(eggRel);
        data.ward(level, egg, survival.getUUID());

        // Survival right-click must not teleport or duplicate.
        useOnBlock(helper, survival, ItemStack.EMPTY, egg, Direction.UP);
        helper.assertTrue(level.getBlockState(egg).is(Blocks.DRAGON_EGG),
                "Survival right-click must not move a warded dragon egg");
        helper.assertValueEqual(1, countBlocksInRadius(level, egg, Blocks.DRAGON_EGG, 16, 8, 16),
                "Survival right-click must not duplicate a warded dragon egg");
        helper.assertTrue(data.isWarded(egg), "Survival right-click must keep the dragon egg ward");

        // Survival left-click (attack) must not teleport or drop the ward.
        BlockState eggState = level.getBlockState(egg);
        eggState.attack(level, egg, survival);
        helper.assertTrue(level.getBlockState(egg).is(Blocks.DRAGON_EGG),
                "Survival left-click must not move a warded dragon egg");
        helper.assertValueEqual(1, countBlocksInRadius(level, egg, Blocks.DRAGON_EGG, 16, 8, 16),
                "Survival left-click must not duplicate a warded dragon egg");
        helper.assertTrue(data.isWarded(egg), "Survival left-click must keep the dragon egg ward");

        // Creative right-click and left-click get the same teleport protection.
        useOnBlock(helper, creative, ItemStack.EMPTY, egg, Direction.UP);
        eggState.attack(level, egg, creative);
        helper.assertTrue(level.getBlockState(egg).is(Blocks.DRAGON_EGG),
                "Creative clicks must not move a warded dragon egg");
        helper.assertValueEqual(1, countBlocksInRadius(level, egg, Blocks.DRAGON_EGG, 16, 8, 16),
                "Creative clicks must not duplicate a warded dragon egg");
        helper.assertTrue(data.isWarded(egg), "Creative clicks must keep the dragon egg ward");

        // After unsealing, teleporting works normally again.
        data.unward(level, egg);
        useOnBlock(helper, survival, ItemStack.EMPTY, egg, Direction.UP);
        helper.assertFalse(level.getBlockState(egg).is(Blocks.DRAGON_EGG),
                "Unsealed dragon egg teleports on right-click");
        helper.assertValueEqual(1, countBlocksInRadius(level, egg, Blocks.DRAGON_EGG, 16, 8, 16),
                "Unsealed dragon egg moves without duplicating");
        helper.succeed();
    }

    public static void wardProtectsTnt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);

        // 1. Redstone neighborChanged.
        BlockPos tntRel = new BlockPos(4, 2, 2);
        helper.setBlock(tntRel, Blocks.TNT.defaultBlockState());
        BlockPos tnt = helper.absolutePos(tntRel);
        data.ward(level, tnt, owner.getUUID());
        helper.setBlock(tntRel.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        helper.assertTrue(level.getBlockState(tnt).is(Blocks.TNT),
                "Redstone neighborChanged must not prime warded TNT");
        helper.assertTrue(data.isWarded(tnt), "Redstone must keep the TNT ward");

        // 2. Redstone onPlace (ward the position before placing TNT next to a redstone block).
        BlockPos onPlaceRel = new BlockPos(4, 2, 5);
        BlockPos onPlace = helper.absolutePos(onPlaceRel);
        helper.setBlock(onPlaceRel.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        helper.setBlock(onPlaceRel, Blocks.STONE.defaultBlockState());
        data.ward(level, onPlace, owner.getUUID());
        helper.setBlock(onPlaceRel, Blocks.TNT.defaultBlockState());
        helper.assertTrue(level.getBlockState(onPlace).is(Blocks.TNT),
                "Redstone onPlace must not prime warded TNT");
        helper.assertTrue(data.isWarded(onPlace), "onPlace must keep the TNT ward");

        // 3. Burning arrow onProjectileHit.
        Arrow arrow = new Arrow(EntityType.ARROW, level);
        arrow.igniteForSeconds(5.0F);
        arrow.setPos(tnt.getX() + 0.5, tnt.getY() + 0.5, tnt.getZ() + 0.5);
        BlockHitResult hit = new BlockHitResult(WardedBlocksData.faceCenter(tnt, Direction.UP), Direction.UP, tnt, false);
        level.getBlockState(tnt).onProjectileHit(level, level.getBlockState(tnt), hit, arrow);
        arrow.discard();
        helper.assertTrue(level.getBlockState(tnt).is(Blocks.TNT),
                "Burning arrow must not prime warded TNT");
        helper.assertTrue(data.isWarded(tnt), "Burning arrow must keep the TNT ward");

        // 4. Dispenser with flint and steel.
        BlockPos dispenserRel = tntRel.west();
        DispenserBlockEntity dispenser = setupDispenser(helper, dispenserRel, Direction.EAST,
                new ItemStack(Items.FLINT_AND_STEEL));
        triggerDispenser(level, helper.absolutePos(dispenserRel));
        helper.assertTrue(level.getBlockState(tnt).is(Blocks.TNT),
                "Dispenser with flint and steel must not prime warded TNT");
        helper.assertValueEqual(0, dispenser.getItem(0).getDamageValue(),
                "Blocked dispenser flint and steel must not take damage");
        helper.assertTrue(data.isWarded(tnt), "Dispenser attempt must keep the TNT ward");

        // Confirm zero PrimedTnt entities were spawned from any of the above.
        AABB area = AABB.encapsulatingFullBlocks(helper.absolutePos(new BlockPos(0, 0, 0)),
                helper.absolutePos(new BlockPos(12, 8, 12)));
        helper.assertTrue(level.getEntitiesOfClass(PrimedTnt.class, area).isEmpty(),
                "No PrimedTnt may spawn from warded TNT");

        // After unsealing, TNT primes normally when powered.
        data.unward(level, tnt);
        level.updateNeighborsAt(tnt.east(), Blocks.REDSTONE_BLOCK);
        helper.assertFalse(level.getBlockState(tnt).is(Blocks.TNT),
                "Unsealed TNT must disappear when primed by redstone");
        helper.assertFalse(level.getEntitiesOfClass(PrimedTnt.class, area).isEmpty(),
                "Unsealed TNT must spawn a PrimedTnt entity");
        helper.succeed();
    }

    public static void wardProtectsDispenserActions(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);
        AABB dropArea = AABB.encapsulatingFullBlocks(helper.absolutePos(new BlockPos(0, 0, 0)),
                helper.absolutePos(new BlockPos(14, 8, 14)));

        // Water bottle on warded dirt (mud).
        BlockPos dirtRel = new BlockPos(4, 2, 2);
        helper.setBlock(dirtRel, Blocks.DIRT.defaultBlockState());
        BlockPos dirt = helper.absolutePos(dirtRel);
        data.ward(level, dirt, owner.getUUID());
        DispenserBlockEntity waterBottleDisp = setupDispenser(helper, dirtRel.west(), Direction.EAST,
                PotionContents.createItemStack(Items.POTION, Potions.WATER));
        triggerDispenser(level, helper.absolutePos(dirtRel.west()));
        helper.assertTrue(level.getBlockState(dirt).is(Blocks.DIRT), "Water bottle must not turn warded dirt to mud");
        helper.assertTrue(waterBottleDisp.getItem(0).is(Items.POTION), "Water bottle must stay a potion");
        helper.assertValueEqual(1, waterBottleDisp.getItem(0).getCount(), "Water bottle count unchanged");
        helper.assertValueEqual(1, countNonEmptySlots(waterBottleDisp), "No glass bottle remainder added");

        // Honeycomb on warded copper (waxing).
        BlockPos copperRel = new BlockPos(8, 2, 2);
        helper.setBlock(copperRel, Blocks.COPPER_BLOCK.defaultBlockState());
        BlockPos copper = helper.absolutePos(copperRel);
        data.ward(level, copper, owner.getUUID());
        DispenserBlockEntity honeycombDisp = setupDispenser(helper, copperRel.west(), Direction.EAST,
                new ItemStack(Items.HONEYCOMB, 3));
        triggerDispenser(level, helper.absolutePos(copperRel.west()));
        helper.assertTrue(level.getBlockState(copper).is(Blocks.COPPER_BLOCK), "Honeycomb must not wax warded copper");
        helper.assertValueEqual(3, honeycombDisp.getItem(0).getCount(), "Honeycomb count unchanged");

        // Water bucket on warded waterloggable slab.
        BlockPos slabRel = new BlockPos(4, 2, 4);
        helper.setBlock(slabRel, Blocks.OAK_SLAB.defaultBlockState());
        BlockPos slab = helper.absolutePos(slabRel);
        data.ward(level, slab, owner.getUUID());
        DispenserBlockEntity waterBucketDisp = setupDispenser(helper, slabRel.west(), Direction.EAST,
                new ItemStack(Items.WATER_BUCKET));
        triggerDispenser(level, helper.absolutePos(slabRel.west()));
        helper.assertFalse(level.getBlockState(slab).getValue(BlockStateProperties.WATERLOGGED),
                "Water bucket must not waterlog a warded slab");
        helper.assertTrue(waterBucketDisp.getItem(0).is(Items.WATER_BUCKET), "Water bucket stays full");
        helper.assertValueEqual(1, countNonEmptySlots(waterBucketDisp), "No empty bucket remainder added");

        // Empty bucket on warded waterlogged slab.
        BlockPos wetSlabRel = new BlockPos(8, 2, 4);
        helper.setBlock(wetSlabRel, Blocks.OAK_SLAB.defaultBlockState()
                .setValue(BlockStateProperties.WATERLOGGED, true));
        BlockPos wetSlab = helper.absolutePos(wetSlabRel);
        data.ward(level, wetSlab, owner.getUUID());
        DispenserBlockEntity emptyBucketDisp = setupDispenser(helper, wetSlabRel.west(), Direction.EAST,
                new ItemStack(Items.BUCKET));
        triggerDispenser(level, helper.absolutePos(wetSlabRel.west()));
        helper.assertTrue(level.getBlockState(wetSlab).getValue(BlockStateProperties.WATERLOGGED),
                "Empty bucket must not drain a warded waterlogged slab");
        helper.assertTrue(emptyBucketDisp.getItem(0).is(Items.BUCKET), "Empty bucket stays empty");
        helper.assertValueEqual(1, countNonEmptySlots(emptyBucketDisp), "No water bucket produced");

        // Water bucket on warded cauldron.
        BlockPos cauldronRel = new BlockPos(4, 2, 6);
        helper.setBlock(cauldronRel, Blocks.CAULDRON.defaultBlockState());
        BlockPos cauldron = helper.absolutePos(cauldronRel);
        data.ward(level, cauldron, owner.getUUID());
        DispenserBlockEntity cauldronDisp = setupDispenser(helper, cauldronRel.west(), Direction.EAST,
                new ItemStack(Items.WATER_BUCKET));
        triggerDispenser(level, helper.absolutePos(cauldronRel.west()));
        helper.assertTrue(level.getBlockState(cauldron).is(Blocks.CAULDRON),
                "Water bucket must not fill a warded cauldron");
        helper.assertTrue(cauldronDisp.getItem(0).is(Items.WATER_BUCKET), "Cauldron water bucket stays full");

        // Flint and steel on warded campfire and candle.
        BlockPos campfireRel = new BlockPos(8, 2, 6);
        helper.setBlock(campfireRel, Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, false));
        BlockPos campfire = helper.absolutePos(campfireRel);
        data.ward(level, campfire, owner.getUUID());
        DispenserBlockEntity flintCampfireDisp = setupDispenser(helper, campfireRel.west(), Direction.EAST,
                new ItemStack(Items.FLINT_AND_STEEL));
        triggerDispenser(level, helper.absolutePos(campfireRel.west()));
        helper.assertFalse(level.getBlockState(campfire).getValue(BlockStateProperties.LIT),
                "Flint and steel must not light a warded campfire");
        helper.assertValueEqual(0, flintCampfireDisp.getItem(0).getDamageValue(),
                "Blocked flint and steel on campfire is undamaged");

        BlockPos candleRel = new BlockPos(4, 2, 8);
        helper.setBlock(candleRel, Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.LIT, false));
        BlockPos candle = helper.absolutePos(candleRel);
        data.ward(level, candle, owner.getUUID());
        DispenserBlockEntity flintCandleDisp = setupDispenser(helper, candleRel.west(), Direction.EAST,
                new ItemStack(Items.FLINT_AND_STEEL));
        triggerDispenser(level, helper.absolutePos(candleRel.west()));
        helper.assertFalse(level.getBlockState(candle).getValue(BlockStateProperties.LIT),
                "Flint and steel must not light a warded candle");
        helper.assertValueEqual(0, flintCandleDisp.getItem(0).getDamageValue(),
                "Blocked flint and steel on candle is undamaged");

        // Fire charge on warded campfire, candle and TNT.
        DispenserBlockEntity fcCampfireDisp = setupDispenser(helper, campfireRel.west(), Direction.EAST,
                new ItemStack(Items.FIRE_CHARGE, 2));
        triggerDispenser(level, helper.absolutePos(campfireRel.west()));
        helper.assertFalse(level.getBlockState(campfire).getValue(BlockStateProperties.LIT),
                "Fire charge must not light a warded campfire");
        helper.assertValueEqual(2, fcCampfireDisp.getItem(0).getCount(),
                "Blocked fire charge on campfire is not consumed");

        DispenserBlockEntity fcCandleDisp = setupDispenser(helper, candleRel.west(), Direction.EAST,
                new ItemStack(Items.FIRE_CHARGE, 2));
        triggerDispenser(level, helper.absolutePos(candleRel.west()));
        helper.assertFalse(level.getBlockState(candle).getValue(BlockStateProperties.LIT),
                "Fire charge must not light a warded candle");
        helper.assertValueEqual(2, fcCandleDisp.getItem(0).getCount(),
                "Blocked fire charge on candle is not consumed");

        BlockPos tntRel = new BlockPos(8, 2, 8);
        helper.setBlock(tntRel, Blocks.TNT.defaultBlockState());
        BlockPos tnt = helper.absolutePos(tntRel);
        data.ward(level, tnt, owner.getUUID());
        DispenserBlockEntity fcTntDisp = setupDispenser(helper, tntRel.west(), Direction.EAST,
                new ItemStack(Items.FIRE_CHARGE, 2));
        triggerDispenser(level, helper.absolutePos(tntRel.west()));
        helper.assertTrue(level.getBlockState(tnt).is(Blocks.TNT),
                "Fire charge must not prime warded TNT");
        helper.assertValueEqual(2, fcTntDisp.getItem(0).getCount(),
                "Blocked fire charge on TNT is not consumed");

        // Shears and glass bottle on warded full beehive.
        BlockPos hiveRel = new BlockPos(4, 2, 10);
        helper.setBlock(hiveRel, Blocks.BEEHIVE.defaultBlockState().setValue(BeehiveBlock.HONEY_LEVEL, 5));
        BlockPos hive = helper.absolutePos(hiveRel);
        data.ward(level, hive, owner.getUUID());
        DispenserBlockEntity shearsDisp = setupDispenser(helper, hiveRel.west(), Direction.EAST,
                new ItemStack(Items.SHEARS));
        triggerDispenser(level, helper.absolutePos(hiveRel.west()));
        helper.assertValueEqual(5, level.getBlockState(hive).getValue(BeehiveBlock.HONEY_LEVEL),
                "Shears must not harvest a warded beehive");
        helper.assertValueEqual(0, shearsDisp.getItem(0).getDamageValue(),
                "Blocked shears on beehive are undamaged");

        DispenserBlockEntity bottleDisp = setupDispenser(helper, hiveRel.west(), Direction.EAST,
                new ItemStack(Items.GLASS_BOTTLE, 3));
        triggerDispenser(level, helper.absolutePos(hiveRel.west()));
        helper.assertValueEqual(5, level.getBlockState(hive).getValue(BeehiveBlock.HONEY_LEVEL),
                "Glass bottle must not harvest a warded beehive");
        helper.assertValueEqual(3, bottleDisp.getItem(0).getCount(),
                "Glass bottle count unchanged");
        helper.assertValueEqual(1, countNonEmptySlots(bottleDisp),
                "No honey bottle added to dispenser");

        // Bone meal on warded wheat.
        BlockPos farmRel = new BlockPos(8, 2, 10);
        helper.setBlock(farmRel.below(), Blocks.FARMLAND.defaultBlockState());
        helper.setBlock(farmRel, Blocks.WHEAT.defaultBlockState());
        BlockPos wheat = helper.absolutePos(farmRel);
        data.ward(level, wheat, owner.getUUID());
        DispenserBlockEntity boneMealDisp = setupDispenser(helper, farmRel.west(), Direction.EAST,
                new ItemStack(Items.BONE_MEAL, 4));
        triggerDispenser(level, helper.absolutePos(farmRel.west()));
        helper.assertValueEqual(0, level.getBlockState(wheat).getValue(BlockStateProperties.AGE_7),
                "Bone meal must not grow warded wheat");
        helper.assertValueEqual(4, boneMealDisp.getItem(0).getCount(),
                "Bone meal count unchanged");

        // No items should have been dropped (no honeycomb, honey bottle, glass bottle or bucket).
        helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, dropArea).isEmpty(),
                "Blocked dispenser actions must not drop any items");
        helper.succeed();
    }

    public static void wardAllowsHarmlessDispense(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);

        BlockPos wallRel = new BlockPos(4, 2, 2);
        BlockPos wall = placeStone(helper, wallRel);
        data.ward(level, wall, owner.getUUID());

        AABB area = AABB.encapsulatingFullBlocks(helper.absolutePos(new BlockPos(0, 0, 0)),
                helper.absolutePos(new BlockPos(8, 6, 8)));

        DispenserBlockEntity arrowDisp = setupDispenser(helper, wallRel.west(), Direction.EAST,
                new ItemStack(Items.ARROW, 2));
        triggerDispenser(level, helper.absolutePos(wallRel.west()));
        helper.assertValueEqual(1, arrowDisp.getItem(0).getCount(),
                "Arrow dispensing against a warded wall still works");
        helper.assertFalse(level.getEntitiesOfClass(Arrow.class, area).isEmpty(),
                "Dispensed arrow entity spawns");

        BlockPos dropWallRel = new BlockPos(4, 2, 4);
        BlockPos dropWall = placeStone(helper, dropWallRel);
        data.ward(level, dropWall, owner.getUUID());
        DispenserBlockEntity dropDisp = setupDispenser(helper, dropWallRel.west(), Direction.EAST,
                new ItemStack(Items.DIRT, 2));
        triggerDispenser(level, helper.absolutePos(dropWallRel.west()));
        helper.assertValueEqual(1, dropDisp.getItem(0).getCount(),
                "Dropping items against a warded wall still works");
        helper.assertFalse(level.getEntitiesOfClass(ItemEntity.class, area).isEmpty(),
                "Dropped item entity spawns");

        helper.assertTrue(level.getBlockState(wall).is(Blocks.STONE) && level.getBlockState(dropWall).is(Blocks.STONE),
                "Warded walls remain intact");
        helper.succeed();
    }

    public static void wardAreaGrowth(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);

        // 1a. Vanilla bone meal on moss next to a warded stone block.
        BlockPos mossRel = new BlockPos(4, 2, 4);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                helper.setBlock(mossRel.offset(dx, 0, dz), Blocks.STONE.defaultBlockState());
                helper.setBlock(mossRel.offset(dx, 1, dz), Blocks.AIR.defaultBlockState());
            }
        }
        helper.setBlock(mossRel, Blocks.MOSS_BLOCK.defaultBlockState());
        BlockPos mossPos = helper.absolutePos(mossRel);
        BlockPos wardedStone = helper.absolutePos(mossRel.east());
        data.ward(level, wardedStone, owner.getUUID());

        ItemStack boneMeal = new ItemStack(Items.BONE_MEAL, 4);
        helper.assertTrue(BoneMealItem.applyBonemeal(boneMeal, level, mossPos, owner),
                "Bone meal on unwarded moss should succeed");
        helper.assertTrue(level.getBlockState(wardedStone).is(Blocks.STONE),
                "Warded stone next to bone-mealed moss must remain stone");
        helper.assertTrue(data.isWarded(wardedStone), "Ward on neighbour stone must remain");

        int convertedMoss = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                if (level.getBlockState(helper.absolutePos(mossRel.offset(dx, 0, dz))).is(Blocks.MOSS_BLOCK)) {
                    convertedMoss++;
                }
            }
        }
        helper.assertTrue(convertedMoss > 0, "Unwarded stone neighbours should still convert to moss");

        // 1b. VerdureLens.castSunBloom on moss next to warded stone.
        BlockPos sunRel = new BlockPos(10, 2, 4);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                helper.setBlock(sunRel.offset(dx, 0, dz), Blocks.STONE.defaultBlockState());
                helper.setBlock(sunRel.offset(dx, 1, dz), Blocks.AIR.defaultBlockState());
            }
        }
        helper.setBlock(sunRel, Blocks.MOSS_BLOCK.defaultBlockState());
        BlockPos sunMossPos = helper.absolutePos(sunRel);
        BlockPos sunWardedStone = helper.absolutePos(sunRel.east());
        data.ward(level, sunWardedStone, owner.getUUID());

        ItemStack stylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.setActiveLens(stylus, StylusLensKind.VERDURE);
        CastingStylusData.setActiveMode(stylus, StylusLightMode.SOLAR);
        CastingStylusData.addLight(stylus, StylusLightMode.SOLAR, 200);
        InteractionResult bloomResult = VerdureLens.castSunBloom(owner, stylus, level, sunMossPos);
        helper.assertTrue(bloomResult.consumesAction(), "Sun-Bloom on unwarded moss should succeed");
        helper.assertTrue(level.getBlockState(sunWardedStone).is(Blocks.STONE),
                "VerdureLens Sun-Bloom must not overwrite warded stone neighbour");
        helper.assertTrue(data.isWarded(sunWardedStone), "Ward must remain after Sun-Bloom");

        // 1c. GolemBonemeal.apply on moss next to warded stone.
        BlockPos golemRel = new BlockPos(4, 2, 10);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                helper.setBlock(golemRel.offset(dx, 0, dz), Blocks.STONE.defaultBlockState());
                helper.setBlock(golemRel.offset(dx, 1, dz), Blocks.AIR.defaultBlockState());
            }
        }
        helper.setBlock(golemRel, Blocks.MOSS_BLOCK.defaultBlockState());
        BlockPos golemMossPos = helper.absolutePos(golemRel);
        BlockPos golemWardedStone = helper.absolutePos(golemRel.east());
        data.ward(level, golemWardedStone, owner.getUUID());

        GolemEntity golem = new GolemEntity(EntityTypeRegistry.GOLEM.get(), level);
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));
        golem.setHandItem(new ItemStack(Items.BONE_MEAL, 2));
        helper.assertTrue(GolemBonemeal.apply(level, golem, golemMossPos),
                "Golem bone meal on unwarded moss should succeed");
        helper.assertTrue(level.getBlockState(golemWardedStone).is(Blocks.STONE),
                "Golem bone meal must not overwrite warded stone neighbour");
        helper.assertTrue(data.isWarded(golemWardedStone), "Ward must remain after golem bone meal");

        // 1d. BoneMealItem.growWaterPlant leaves warded water untouched.
        BlockPos waterRel = new BlockPos(10, 2, 10);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                helper.setBlock(waterRel.offset(dx, -1, dz), Blocks.SAND.defaultBlockState());
                helper.setBlock(waterRel.offset(dx, 0, dz), Blocks.WATER.defaultBlockState());
            }
        }
        BlockPos waterPos = helper.absolutePos(waterRel);
        BlockPos wardedWater = helper.absolutePos(waterRel.east());
        data.ward(level, wardedWater, owner.getUUID());
        ItemStack waterMeal = new ItemStack(Items.BONE_MEAL, 4);
        helper.assertTrue(BoneMealItem.growWaterPlant(waterMeal, level, waterPos, Direction.UP),
                "growWaterPlant should succeed on unwarded water");
        helper.assertTrue(level.getBlockState(wardedWater).is(Blocks.WATER),
                "growWaterPlant must not place plants on a warded water block");
        helper.assertTrue(data.isWarded(wardedWater), "Ward on water block must remain");
        helper.succeed();
    }

    public static void wardTreeGround(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);

        // 2a. AlterGroundDecorator (podzol under large spruce) via AlterGroundEvent.
        BlockPos centerRel = new BlockPos(5, 2, 5);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                helper.setBlock(centerRel.offset(dx, 0, dz), Blocks.DIRT.defaultBlockState());
            }
        }
        BlockPos trunkPos = helper.absolutePos(centerRel.above());
        BlockPos wardedDirt = helper.absolutePos(centerRel.east());
        BlockPos unwardedDirt = helper.absolutePos(centerRel.west());
        data.ward(level, wardedDirt, owner.getUUID());

        BlockStateProvider dirtToPodzol = new BlockStateProvider() {
            @Override
            protected BlockStateProviderType<?> type() {
                return BlockStateProviderType.SIMPLE_STATE_PROVIDER;
            }

            @Override
            public BlockState getState(WorldGenLevel world, RandomSource random, BlockPos pos) {
                return Blocks.PODZOL.defaultBlockState();
            }

            @Override
            public @Nullable BlockState getOptionalState(WorldGenLevel world, RandomSource random, BlockPos pos) {
                return world.getBlockState(pos).is(Blocks.DIRT) ? Blocks.PODZOL.defaultBlockState() : null;
            }
        };
        AlterGroundDecorator decorator = new AlterGroundDecorator(dirtToPodzol);
        TreeDecorator.Context context = new TreeDecorator.Context(
                level,
                (pos, state) -> level.setBlock(pos, state, Block.UPDATE_ALL),
                RandomSource.create(42L),
                Set.of(trunkPos),
                Set.of(),
                Set.of()
        );
        decorator.place(context);
        helper.assertTrue(level.getBlockState(wardedDirt).is(Blocks.DIRT),
                "AlterGroundDecorator must not replace warded dirt with podzol");
        helper.assertTrue(data.isWarded(wardedDirt), "Ward on dirt must remain after AlterGroundDecorator");
        helper.assertTrue(level.getBlockState(unwardedDirt).is(Blocks.PODZOL),
                "Unwarded dirt under AlterGroundDecorator should turn into podzol");

        // 2b. RootSystemFeature.placeRootedDirt leaves warded ground untouched.
        BlockPos rootRel = new BlockPos(5, 2, 10);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                helper.setBlock(rootRel.offset(dx, 0, dz), Blocks.DIRT.defaultBlockState());
            }
        }
        BlockPos rootCenter = helper.absolutePos(rootRel);
        BlockPos wardedRootDirt = helper.absolutePos(rootRel.east());
        BlockPos unwardedRootDirt = helper.absolutePos(rootRel.west());
        data.ward(level, wardedRootDirt, owner.getUUID());

        RootSystemConfiguration config = new RootSystemConfiguration(
                Holder.direct(new PlacedFeature(
                        Holder.direct(new ConfiguredFeature<>(Feature.NO_OP, NoneFeatureConfiguration.INSTANCE)),
                        List.of())),
                1, 2, BlockTags.DIRT,
                BlockStateProvider.simple(Blocks.ROOTED_DIRT),
                200, 1, 1, 1,
                BlockStateProvider.simple(Blocks.HANGING_ROOTS),
                1, 0,
                BlockPredicate.alwaysTrue()
        );
        try {
            Method placeRootedDirt = RootSystemFeature.class.getDeclaredMethod("placeRootedDirt",
                    WorldGenLevel.class, RootSystemConfiguration.class, RandomSource.class,
                    int.class, int.class, BlockPos.MutableBlockPos.class);
            placeRootedDirt.setAccessible(true);
            placeRootedDirt.invoke(null, level, config, RandomSource.create(123L),
                    rootCenter.getX(), rootCenter.getZ(), rootCenter.mutable());
        } catch (ReflectiveOperationException exception) {
            helper.fail("RootSystemFeature.placeRootedDirt should be callable: " + exception);
        }
        helper.assertTrue(level.getBlockState(wardedRootDirt).is(Blocks.DIRT),
                "RootSystemFeature must not replace warded dirt with rooted dirt");
        helper.assertTrue(data.isWarded(wardedRootDirt), "Ward must remain after RootSystemFeature");
        helper.assertTrue(level.getBlockState(unwardedRootDirt).is(Blocks.ROOTED_DIRT),
                "Unwarded dirt should still turn into rooted dirt");
        helper.succeed();
    }

    public static void wardSculkSpread(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);

        BlockPos wardedRel = new BlockPos(4, 2, 4);
        BlockPos unwardedRel = new BlockPos(6, 2, 4);
        BlockPos wardedStone = placeStone(helper, wardedRel);
        BlockPos unwardedStone = placeStone(helper, unwardedRel);
        data.ward(level, wardedStone, owner.getUUID());

        BlockState downVein = Blocks.SCULK_VEIN.defaultBlockState()
                .setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true);
        helper.setBlock(wardedRel.above(), downVein);
        helper.setBlock(unwardedRel.above(), downVein);

        SculkSpreader spreader = SculkSpreader.createLevelSpreader();
        try {
            Method attemptPlaceSculk = SculkVeinBlock.class.getDeclaredMethod("attemptPlaceSculk",
                    SculkSpreader.class, LevelAccessor.class,
                    BlockPos.class, RandomSource.class);
            attemptPlaceSculk.setAccessible(true);
            attemptPlaceSculk.invoke(Blocks.SCULK_VEIN, spreader, level,
                    helper.absolutePos(wardedRel.above()), RandomSource.create(0L));
            attemptPlaceSculk.invoke(Blocks.SCULK_VEIN, spreader, level,
                    helper.absolutePos(unwardedRel.above()), RandomSource.create(0L));
        } catch (ReflectiveOperationException exception) {
            helper.fail("SculkVeinBlock.attemptPlaceSculk should be callable: " + exception);
        }

        helper.assertTrue(level.getBlockState(wardedStone).is(Blocks.STONE),
                "SculkVeinBlock must not convert a warded block into sculk");
        helper.assertTrue(data.isWarded(wardedStone), "Ward must remain after blocked sculk spread");
        helper.assertTrue(level.getBlockState(unwardedStone).is(Blocks.SCULK),
                "Unwarded stone should still convert into sculk");
        helper.succeed();
    }

    public static void wardBrushable(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);

        BlockPos wardedRel = new BlockPos(4, 2, 4);
        BlockPos unwardedRel = new BlockPos(6, 2, 4);
        helper.setBlock(wardedRel, Blocks.SUSPICIOUS_SAND.defaultBlockState());
        helper.setBlock(unwardedRel, Blocks.SUSPICIOUS_SAND.defaultBlockState());
        BlockPos wardedPos = helper.absolutePos(wardedRel);
        BlockPos unwardedPos = helper.absolutePos(unwardedRel);
        data.ward(level, wardedPos, owner.getUUID());

        BrushableBlockEntity wardedBe = (BrushableBlockEntity) level.getBlockEntity(wardedPos);
        BrushableBlockEntity unwardedBe = (BrushableBlockEntity) level.getBlockEntity(unwardedPos);
        helper.assertTrue(wardedBe != null && unwardedBe != null, "BrushableBlockEntity must exist");

        ItemStack brush = new ItemStack(Items.BRUSH);
        for (int i = 0; i < 12; i++) {
            long tick = level.getGameTime() + i * 12L;
            helper.assertFalse(wardedBe.brush(tick, level, owner, Direction.UP, brush),
                    "Brushing warded suspicious sand must never complete");
        }
        helper.assertTrue(level.getBlockState(wardedPos).is(Blocks.SUSPICIOUS_SAND),
                "Warded suspicious sand must remain");
        helper.assertValueEqual(0, level.getBlockState(wardedPos).getValue(BlockStateProperties.DUSTED),
                "Warded suspicious sand dust progress must stay 0");
        helper.assertTrue(data.isWarded(wardedPos), "Ward must remain after brushing");

        try {
            Method brushingCompleted = BrushableBlockEntity.class.getDeclaredMethod("brushingCompleted",
                    ServerLevel.class, LivingEntity.class, ItemStack.class);
            brushingCompleted.setAccessible(true);
            brushingCompleted.invoke(wardedBe, level, owner, brush);
        } catch (ReflectiveOperationException exception) {
            helper.fail("BrushableBlockEntity.brushingCompleted should be callable: " + exception);
        }
        helper.assertTrue(level.getBlockState(wardedPos).is(Blocks.SUSPICIOUS_SAND),
                "brushingCompleted must not break warded suspicious sand");
        helper.assertTrue(data.isWarded(wardedPos), "Ward must remain after brushingCompleted");

        for (int i = 0; i < 4; i++) {
            unwardedBe.brush(level.getGameTime() + i * 12L, level, owner, Direction.UP, brush);
        }
        helper.assertTrue(level.getBlockState(unwardedPos).getValue(BlockStateProperties.DUSTED) > 0,
                "Unwarded suspicious sand should still progress when brushed");
        helper.succeed();
    }

    public static void wardTridentDripstone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);

        BlockPos wardedRel = new BlockPos(4, 2, 4);
        BlockPos unwardedRel = new BlockPos(6, 2, 4);
        BlockState dripstone = Blocks.POINTED_DRIPSTONE.defaultBlockState()
                .setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.UP);
        helper.setBlock(wardedRel, dripstone);
        helper.setBlock(unwardedRel, dripstone);
        BlockPos wardedPos = helper.absolutePos(wardedRel);
        BlockPos unwardedPos = helper.absolutePos(unwardedRel);
        data.ward(level, wardedPos, owner.getUUID());

        ThrownTrident trident = new ThrownTrident(EntityType.TRIDENT, level);
        trident.setOwner(owner);
        trident.setDeltaMovement(2.0, 0.0, 0.0);

        BlockHitResult wardedHit = new BlockHitResult(WardedBlocksData.faceCenter(wardedPos, Direction.WEST),
                Direction.WEST, wardedPos, false);
        level.getBlockState(wardedPos).onProjectileHit(level, level.getBlockState(wardedPos), wardedHit, trident);
        helper.assertTrue(level.getBlockState(wardedPos).is(Blocks.POINTED_DRIPSTONE),
                "Thrown trident must not break warded pointed dripstone");
        helper.assertTrue(data.isWarded(wardedPos), "Ward must remain after trident hit");

        BlockHitResult unwardedHit = new BlockHitResult(WardedBlocksData.faceCenter(unwardedPos, Direction.WEST),
                Direction.WEST, unwardedPos, false);
        level.getBlockState(unwardedPos).onProjectileHit(level, level.getBlockState(unwardedPos), unwardedHit, trident);
        helper.assertTrue(level.getBlockState(unwardedPos).isAir(),
                "Thrown trident should still break unwarded pointed dripstone");
        helper.succeed();
    }

    public static void wardTurtleEgg(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);

        BlockPos wardedRel = new BlockPos(4, 2, 4);
        BlockPos unwardedRel = new BlockPos(6, 2, 4);
        BlockState eggs = Blocks.TURTLE_EGG.defaultBlockState().setValue(TurtleEggBlock.EGGS, 4);
        helper.setBlock(wardedRel.below(), Blocks.SAND.defaultBlockState());
        helper.setBlock(unwardedRel.below(), Blocks.SAND.defaultBlockState());
        helper.setBlock(wardedRel, eggs);
        helper.setBlock(unwardedRel, eggs);
        BlockPos wardedPos = helper.absolutePos(wardedRel);
        BlockPos unwardedPos = helper.absolutePos(unwardedRel);
        data.ward(level, wardedPos, owner.getUUID());

        try {
            Method destroyEgg = TurtleEggBlock.class.getDeclaredMethod("destroyEgg",
                    Level.class, BlockState.class, BlockPos.class, Entity.class, int.class);
            destroyEgg.setAccessible(true);
            Method decreaseEggs = TurtleEggBlock.class.getDeclaredMethod("decreaseEggs",
                    Level.class, BlockPos.class, BlockState.class);
            decreaseEggs.setAccessible(true);

            destroyEgg.invoke(Blocks.TURTLE_EGG, level, level.getBlockState(wardedPos), wardedPos, owner, 1);
            decreaseEggs.invoke(Blocks.TURTLE_EGG, level, wardedPos, level.getBlockState(wardedPos));
            helper.assertValueEqual(4, level.getBlockState(wardedPos).getValue(TurtleEggBlock.EGGS),
                    "Warded turtle eggs must not decrease when trampled");
            helper.assertTrue(data.isWarded(wardedPos), "Ward must remain on turtle eggs");

            decreaseEggs.invoke(Blocks.TURTLE_EGG, level, unwardedPos, level.getBlockState(unwardedPos));
            helper.assertValueEqual(3, level.getBlockState(unwardedPos).getValue(TurtleEggBlock.EGGS),
                    "Unwarded turtle eggs should still decrease");
        } catch (ReflectiveOperationException exception) {
            helper.fail("TurtleEggBlock methods should be callable: " + exception);
        }
        helper.succeed();
    }

    public static void wardEnderEyeFrame(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);

        BlockPos wardedRel = new BlockPos(4, 2, 4);
        BlockPos unwardedRel = new BlockPos(6, 2, 4);
        BlockState emptyFrame = Blocks.END_PORTAL_FRAME.defaultBlockState()
                .setValue(EndPortalFrameBlock.HAS_EYE, false);
        helper.setBlock(wardedRel, emptyFrame);
        helper.setBlock(unwardedRel, emptyFrame);
        BlockPos wardedPos = helper.absolutePos(wardedRel);
        BlockPos unwardedPos = helper.absolutePos(unwardedRel);
        data.ward(level, wardedPos, owner.getUUID());

        ItemStack eye = new ItemStack(Items.ENDER_EYE, 2);
        InteractionResult blocked = useOnBlock(helper, owner, eye, wardedPos, Direction.UP);
        helper.assertFalse(blocked.consumesAction(), "Eye of ender must be blocked on warded end portal frame");
        helper.assertFalse(level.getBlockState(wardedPos).getValue(EndPortalFrameBlock.HAS_EYE),
                "Warded end portal frame must not accept an eye of ender");
        helper.assertValueEqual(2, eye.getCount(), "Blocked eye of ender must not be consumed");
        helper.assertTrue(data.isWarded(wardedPos), "Ward must remain on end portal frame");

        InteractionResult allowed = useOnBlock(helper, owner, eye, unwardedPos, Direction.UP);
        helper.assertTrue(allowed.consumesAction(), "Eye of ender should work on unwarded end portal frame");
        helper.assertTrue(level.getBlockState(unwardedPos).getValue(EndPortalFrameBlock.HAS_EYE),
                "Unwarded end portal frame should receive the eye");
        helper.assertValueEqual(1, eye.getCount(), "Unwarded frame should consume one eye");
        helper.succeed();
    }

    public static void wardSponge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData data = WardedBlocksData.of(level);

        BlockPos wardedKelpRel = new BlockPos(4, 2, 4);
        BlockPos wardedSeagrassRel = new BlockPos(5, 2, 4);
        BlockPos unwardedKelpRel = new BlockPos(6, 2, 3);
        BlockPos unwardedWaterRel = new BlockPos(4, 2, 3);
        BlockPos spongeRel = new BlockPos(5, 2, 3);

        for (BlockPos rel : List.of(wardedKelpRel, wardedSeagrassRel, unwardedKelpRel)) {
            helper.setBlock(rel.below(), Blocks.SAND.defaultBlockState());
        }
        helper.setBlock(wardedKelpRel, Blocks.KELP.defaultBlockState());
        helper.setBlock(wardedSeagrassRel, Blocks.SEAGRASS.defaultBlockState());
        helper.setBlock(unwardedKelpRel, Blocks.KELP.defaultBlockState());
        helper.setBlock(unwardedWaterRel, Blocks.WATER.defaultBlockState());

        BlockPos wardedKelp = helper.absolutePos(wardedKelpRel);
        BlockPos wardedSeagrass = helper.absolutePos(wardedSeagrassRel);
        BlockPos unwardedKelp = helper.absolutePos(unwardedKelpRel);
        BlockPos unwardedWater = helper.absolutePos(unwardedWaterRel);
        data.ward(level, wardedKelp, owner.getUUID());
        data.ward(level, wardedSeagrass, owner.getUUID());

        AABB dropArea = AABB.encapsulatingFullBlocks(helper.absolutePos(new BlockPos(2, 1, 2)),
                helper.absolutePos(new BlockPos(8, 5, 8)));
        helper.setBlock(spongeRel, Blocks.SPONGE.defaultBlockState());

        helper.assertTrue(level.getBlockState(wardedKelp).is(Blocks.KELP),
                "Sponge must not remove warded kelp");
        helper.assertTrue(level.getBlockState(wardedSeagrass).is(Blocks.SEAGRASS),
                "Sponge must not remove warded seagrass");
        helper.assertTrue(data.isWarded(wardedKelp) && data.isWarded(wardedSeagrass),
                "Wards on kelp and seagrass must remain");
        helper.assertTrue(level.getBlockState(unwardedWater).isAir(),
                "Sponge should still absorb unwarded water");
        helper.assertTrue(level.getBlockState(unwardedKelp).isAir(),
                "Sponge should still remove unwarded kelp");
        helper.assertTrue(level.getBlockState(helper.absolutePos(spongeRel)).is(Blocks.WET_SPONGE),
                "Sponge should still become wet when absorbing unwarded water");
        helper.assertValueEqual(1, level.getEntitiesOfClass(ItemEntity.class, dropArea).size(),
                "Only the unwarded kelp should drop an item");
        helper.succeed();
    }

    public static void wardBedAndAnchorExplode(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1), GameType.SURVIVAL);
        WardedBlocksData overworldData = WardedBlocksData.of(overworld);

        // 9a. Respawn anchor in Overworld (where it explodes).
        BlockPos anchorRel = new BlockPos(4, 2, 4);
        helper.setBlock(anchorRel, Blocks.RESPAWN_ANCHOR.defaultBlockState()
                .setValue(RespawnAnchorBlock.CHARGE, 1));
        BlockPos anchorPos = helper.absolutePos(anchorRel);
        overworldData.ward(overworld, anchorPos, player.getUUID());

        useOnBlock(helper, player, ItemStack.EMPTY, anchorPos, Direction.UP);
        helper.assertTrue(overworld.getBlockState(anchorPos).is(Blocks.RESPAWN_ANCHOR),
                "Warded respawn anchor must not explode when used in the Overworld");
        helper.assertValueEqual(1, overworld.getBlockState(anchorPos).getValue(RespawnAnchorBlock.CHARGE),
                "Warded respawn anchor charge must stay unchanged");
        helper.assertTrue(overworldData.isWarded(anchorPos), "Ward on respawn anchor must remain");

        // Charging a warded respawn anchor with glowstone stays allowed.
        ItemStack glowstone = new ItemStack(Items.GLOWSTONE, 2);
        useOnBlock(helper, player, glowstone, anchorPos, Direction.UP);
        helper.assertValueEqual(2, overworld.getBlockState(anchorPos).getValue(RespawnAnchorBlock.CHARGE),
                "Charging a warded respawn anchor with glowstone should stay allowed");
        helper.assertValueEqual(1, glowstone.getCount(), "Glowstone should be consumed when charging");

        // 9b. Bed in the Nether (where it explodes).
        ServerLevel nether = overworld.getServer().getLevel(Level.NETHER);
        helper.assertTrue(nether != null, "Nether level must exist for bed explosion test");
        BlockPos bedFoot = new BlockPos(0, 120, 0);
        BlockPos bedHead = bedFoot.relative(Direction.NORTH);
        BlockState prevFoot = nether.getBlockState(bedFoot);
        BlockState prevHead = nether.getBlockState(bedHead);
        WardedBlocksData netherData = WardedBlocksData.of(nether);
        try {
            nether.setBlock(bedFoot, Blocks.RED_BED.defaultBlockState()
                    .setValue(BedBlock.FACING, Direction.NORTH)
                    .setValue(BedBlock.PART, BedPart.FOOT), Block.UPDATE_ALL);
            nether.setBlock(bedHead, Blocks.RED_BED.defaultBlockState()
                    .setValue(BedBlock.FACING, Direction.NORTH)
                    .setValue(BedBlock.PART, BedPart.HEAD), Block.UPDATE_ALL);
            netherData.ward(nether, bedFoot, player.getUUID());

            ServerPlayer netherPlayer = MockPlayers.serverPlayer(helper, GameType.SURVIVAL);
            netherPlayer.setServerLevel(nether);
            netherPlayer.setPos(bedFoot.getX() + 0.5, bedFoot.getY() + 1.0, bedFoot.getZ() + 1.5);
            netherPlayer.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            BlockHitResult hit = new BlockHitResult(WardedBlocksData.faceCenter(bedHead, Direction.UP),
                    Direction.UP, bedHead, false);
            netherPlayer.gameMode.useItemOn(netherPlayer, nether, ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);

            helper.assertTrue(nether.getBlockState(bedFoot).is(Blocks.RED_BED)
                            && nether.getBlockState(bedHead).is(Blocks.RED_BED),
                    "Warded bed must not explode when clicked in the Nether");
            helper.assertTrue(netherData.isWarded(bedFoot) && netherData.isWarded(bedHead),
                    "Ward on both halves of the bed must remain");
        } finally {
            netherData.unward(nether, bedFoot);
            nether.setBlock(bedFoot, prevFoot, Block.UPDATE_ALL);
            nether.setBlock(bedHead, prevHead, Block.UPDATE_ALL);
        }
        helper.succeed();
    }

    public static void wardFullCubeGeometry(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        double eps = 1.0E-6;
        double expectedSpan = 1.0 - 2.0 * WardFaceGeometry.FACE_INSET;

        // Every direction produces an unstretched square full-cube patch and inset outline corners.
        BlockPos origin = helper.absolutePos(new BlockPos(4, 3, 4));
        for (Direction face : Direction.values()) {
            WardFaceGeometry.FacePatch patch = WardFaceGeometry.fullFacePatch(origin, face);
            helper.assertTrue(Math.abs(patch.halfU() - 0.5F) < eps && Math.abs(patch.halfV() - 0.5F) < eps,
                    "Full-cube patch must be 1x1 square on " + face);
            helper.assertTrue(Math.abs(patch.normal().x - face.getStepX()) < eps
                            && Math.abs(patch.normal().y - face.getStepY()) < eps
                            && Math.abs(patch.normal().z - face.getStepZ()) < eps,
                    "Full-cube patch normal must match " + face);
            double expectedCentreX = origin.getX() + 0.5 + face.getStepX() * 0.5;
            double expectedCentreY = origin.getY() + 0.5 + face.getStepY() * 0.5;
            double expectedCentreZ = origin.getZ() + 0.5 + face.getStepZ() * 0.5;
            helper.assertTrue(Math.abs(patch.centre().x - expectedCentreX) < eps
                            && Math.abs(patch.centre().y - expectedCentreY) < eps
                            && Math.abs(patch.centre().z - expectedCentreZ) < eps,
                    "Full-cube patch centre must lie on the unit cube face for " + face);

            double[] corners = WardFaceGeometry.fullFaceCorners(face);
            helper.assertValueEqual(12, corners.length, "Full-cube face has 4 corners (12 doubles)");
            double edge01 = Math.sqrt(sq(corners[3] - corners[0]) + sq(corners[4] - corners[1])
                    + sq(corners[5] - corners[2]));
            double edge12 = Math.sqrt(sq(corners[6] - corners[3]) + sq(corners[7] - corners[4])
                    + sq(corners[8] - corners[5]));
            helper.assertTrue(Math.abs(edge01 - expectedSpan) < eps && Math.abs(edge12 - expectedSpan) < eps,
                    "Full-cube outline edges must have span " + expectedSpan + " on " + face);
        }

        // Isolated non-full blocks (slab, stair, fence, torch) keep all 6 outer faces visible.
        BlockState bottomSlab = Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState northStair = Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
        List<BlockPos> isolatedPositions = List.of(
                new BlockPos(2, 3, 2),
                new BlockPos(5, 3, 2),
                new BlockPos(8, 3, 2),
                new BlockPos(11, 3, 2),
                new BlockPos(11, 3, 5)
        );
        helper.setBlock(isolatedPositions.get(0), Blocks.DIRT.defaultBlockState());
        helper.setBlock(isolatedPositions.get(1), bottomSlab);
        helper.setBlock(isolatedPositions.get(2), northStair);
        helper.setBlock(isolatedPositions.get(3), Blocks.OAK_FENCE.defaultBlockState());
        helper.setBlock(isolatedPositions.get(4), Blocks.TORCH.defaultBlockState());
        for (BlockPos rel : isolatedPositions) {
            BlockPos abs = helper.absolutePos(rel);
            for (Direction face : Direction.values()) {
                BlockPos neighborPos = abs.relative(face);
                BlockState neighborState = level.getBlockState(neighborPos);
                helper.assertTrue(WardFaceGeometry.isFullFaceVisible(level, neighborPos, neighborState, false, face),
                        "Isolated " + level.getBlockState(abs).getBlock() + " must show face " + face);
            }
        }

        // Two-part door: shared horizontal face between warded halves is hidden; all 10 outer faces stay visible.
        BlockPos doorLowerRel = new BlockPos(2, 3, 6);
        BlockState doorLower = Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER).setValue(DoorBlock.FACING, Direction.NORTH);
        helper.setBlock(doorLowerRel, doorLower);
        helper.setBlock(doorLowerRel.above(), doorLower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        BlockPos doorLowerAbs = helper.absolutePos(doorLowerRel);
        BlockPos doorUpperAbs = helper.absolutePos(doorLowerRel.above());
        helper.assertFalse(WardFaceGeometry.isFullFaceVisible(level, doorUpperAbs,
                        level.getBlockState(doorUpperAbs), true, Direction.UP),
                "Lower door half hides its UP face against warded upper half");
        helper.assertFalse(WardFaceGeometry.isFullFaceVisible(level, doorLowerAbs,
                        level.getBlockState(doorLowerAbs), true, Direction.DOWN),
                "Upper door half hides its DOWN face against warded lower half");
        for (Direction face : Direction.Plane.HORIZONTAL) {
            BlockPos lowerNeighbor = doorLowerAbs.relative(face);
            BlockPos upperNeighbor = doorUpperAbs.relative(face);
            helper.assertTrue(WardFaceGeometry.isFullFaceVisible(level, lowerNeighbor,
                            level.getBlockState(lowerNeighbor), false, face),
                    "Lower door half shows outer face " + face);
            helper.assertTrue(WardFaceGeometry.isFullFaceVisible(level, upperNeighbor,
                            level.getBlockState(upperNeighbor), false, face),
                    "Upper door half shows outer face " + face);
        }

        // Adjacent mix of warded slab and warded dirt hides the shared face from both sides; unwarded slab does not.
        BlockPos mixSlabRel = new BlockPos(6, 3, 6);
        BlockPos mixDirtRel = mixSlabRel.east();
        BlockPos unwardedStoneRel = mixDirtRel.east();
        helper.setBlock(mixSlabRel, bottomSlab);
        helper.setBlock(mixDirtRel, Blocks.DIRT.defaultBlockState());
        helper.setBlock(unwardedStoneRel, Blocks.STONE.defaultBlockState());
        BlockPos mixSlabAbs = helper.absolutePos(mixSlabRel);
        BlockPos mixDirtAbs = helper.absolutePos(mixDirtRel);
        BlockPos unwardedStoneAbs = helper.absolutePos(unwardedStoneRel);
        helper.assertFalse(WardFaceGeometry.isFullFaceVisible(level, mixDirtAbs,
                        level.getBlockState(mixDirtAbs), true, Direction.EAST),
                "Warded slab hides face toward adjacent warded dirt");
        helper.assertFalse(WardFaceGeometry.isFullFaceVisible(level, mixSlabAbs,
                        level.getBlockState(mixSlabAbs), true, Direction.WEST),
                "Warded dirt hides face toward adjacent warded slab");
        helper.assertTrue(WardFaceGeometry.isFullFaceVisible(level, mixSlabAbs,
                        level.getBlockState(mixSlabAbs), false, Direction.WEST),
                "Warded dirt keeps face visible toward an unwarded bottom slab");
        helper.assertFalse(WardFaceGeometry.isFullFaceVisible(level, unwardedStoneAbs,
                        level.getBlockState(unwardedStoneAbs), false, Direction.EAST),
                "Warded dirt hides face toward an unwarded full stone block");

        // Signed UV bounds for NORTH, EAST and UP work against covering partial blocks (stair back / bottom slab).
        BlockPos centerRel = new BlockPos(6, 3, 10);
        helper.setBlock(centerRel, Blocks.DIRT.defaultBlockState());
        BlockPos centerAbs = helper.absolutePos(centerRel);
        BlockPos northStairPos = centerAbs.north();
        // Stair facing SOUTH has its full back face on the NORTH side, touching the center block's NORTH boundary.
        helper.setBlock(centerRel.north(), Blocks.OAK_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.SOUTH));
        helper.assertFalse(WardFaceGeometry.isFullFaceVisible(level, northStairPos,
                        level.getBlockState(northStairPos), false, Direction.NORTH),
                "NORTH face is hidden by a covering stair back face");
        // Stair facing WEST has its full back face on the EAST side, touching the center block's EAST boundary.
        BlockPos eastStairPos = centerAbs.east();
        helper.setBlock(centerRel.east(), Blocks.OAK_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.WEST));
        helper.assertFalse(WardFaceGeometry.isFullFaceVisible(level, eastStairPos,
                        level.getBlockState(eastStairPos), false, Direction.EAST),
                "EAST face is hidden by a covering stair back face");
        // Bottom slab above covers the UP face of the block below.
        BlockPos aboveSlabPos = centerAbs.above();
        helper.setBlock(centerRel.above(), bottomSlab);
        helper.assertFalse(WardFaceGeometry.isFullFaceVisible(level, aboveSlabPos,
                        level.getBlockState(aboveSlabPos), false, Direction.UP),
                "UP face is hidden by a bottom slab directly above");
        // Stair facing SOUTH at center.south() has its open step side on its NORTH face, touching center's SOUTH face.
        BlockPos southStairPos = centerAbs.south();
        helper.setBlock(centerRel.south(), Blocks.OAK_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.SOUTH));
        helper.assertTrue(WardFaceGeometry.isFullFaceVisible(level, southStairPos,
                        level.getBlockState(southStairPos), false, Direction.SOUTH),
                "SOUTH face remains visible against a stair's open step side");

        helper.succeed();
    }

    private static double sq(double value) {
        return value * value;
    }
}
