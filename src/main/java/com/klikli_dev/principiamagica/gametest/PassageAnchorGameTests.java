// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.meridian.block.CelestialLampBlockEntity;
import com.klikli_dev.principiamagica.content.sight.SightPulse;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusActions;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusEvents;
import com.klikli_dev.principiamagica.content.stylus.item.StylusCollet;
import com.klikli_dev.principiamagica.content.stylus.item.StylusHandle;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.klikli_dev.principiamagica.content.stylus.item.StylusShaft;
import com.klikli_dev.principiamagica.content.stylus.lens.PassageLens;
import com.klikli_dev.principiamagica.content.stylus.lens.StylusLensKind;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorAim;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorColor;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorData;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorEditLayout;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorEditLayout.Box;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorEvents;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorIcon;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorList;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchors;
import com.klikli_dev.principiamagica.content.stylus.world.PassageTeleport;
import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import com.klikli_dev.principiamagica.network.messages.MessagePassageAnchorDelta;
import com.klikli_dev.principiamagica.network.messages.MessagePassageAnchorElevator;
import com.klikli_dev.principiamagica.network.messages.MessagePassageAnchorTeleport;
import com.klikli_dev.principiamagica.network.messages.MessagePassageAnchorUse;
import com.klikli_dev.principiamagica.network.messages.MessageSyncPassageAnchors;
import com.klikli_dev.principiamagica.network.messages.MessageUpdatePassageAnchor;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.mojang.serialization.JsonOps;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.util.TriState;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Gametests for the Travel Anchor block, Passage Anchor Step, standalone anchor travel, the shared aim function,
 * Moon-Step safety and the nearest-first Revealing Pulse scan.
 */
public class PassageAnchorGameTests {

    private static ServerPlayer playerAt(GameTestHelper helper, BlockPos relPos) {
        return playerAt(helper, relPos, GameType.SURVIVAL);
    }

    private static ServerPlayer playerAt(GameTestHelper helper, BlockPos relPos, GameType gameType) {
        ServerPlayer player = MockPlayers.serverPlayer(helper, gameType);
        player.getAbilities().instabuild = gameType == GameType.CREATIVE;
        player.getAbilities().mayBuild = true;
        Vec3 world = Vec3.atBottomCenterOf(helper.absolutePos(relPos));
        player.setPos(world.x, world.y, world.z);
        return player;
    }

    private static void face(ServerPlayer player, Vec3 target) {
        Vec3 eye = player.getEyePosition();
        double dx = target.x - eye.x;
        double dy = target.y - eye.y;
        double dz = target.z - eye.z;
        double horiz = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(-Math.atan2(dy, horiz));
        player.setYRot(yaw);
        player.setXRot(pitch);
        player.setYHeadRot(yaw);
    }

    private static BlockPos standOnAnchor(GameTestHelper helper, ServerPlayer player, BlockPos anchorRel) {
        BlockPos abs = helper.absolutePos(anchorRel);
        Vec3 stand = PassageAnchors.standingCenter(abs);
        player.setPos(stand.x, stand.y, stand.z);
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        return abs;
    }

    private static ItemStack passageStylus(StylusCollet collet, StylusShaft shaft, int solar, int lunar) {
        ItemStack stylus = CastingStylusData.create(shaft, collet, StylusHandle.PITCH);
        CastingStylusData.setActiveLens(stylus, StylusLensKind.PASSAGE);
        CastingStylusData.setActiveMode(stylus, StylusLightMode.SOLAR);
        CastingStylusData.setLight(stylus, StylusLightMode.SOLAR, solar);
        CastingStylusData.setLight(stylus, StylusLightMode.LUNAR, lunar);
        return stylus;
    }

    private static void registerCleanup(GameTestHelper helper, ServerLevel level, List<BlockPos> placedAnchors,
                                        List<BlockPos> placedBlocks) {
        MockPlayers.onTestEnd(helper, () -> {
            PassageAnchorData data = PassageAnchorData.of(level);
            for (BlockPos pos : placedAnchors) {
                data.removeAnchor(level, pos);
            }
            for (BlockPos pos : placedBlocks) {
                if (level.isLoaded(pos)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
            }
        });
    }

    public static void registrationAndNaming(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PassageAnchorData data = PassageAnchorData.of(level);
        List<BlockPos> anchors = new ArrayList<>();
        List<BlockPos> placedBlocks = new ArrayList<>();
        registerCleanup(helper, level, anchors, placedBlocks);

        // Place by setBlock: registered, unnamed.
        BlockPos plainRel = new BlockPos(2, 2, 2);
        helper.setBlock(plainRel, BlockRegistry.TRAVEL_ANCHOR.get().defaultBlockState());
        BlockPos plain = helper.absolutePos(plainRel);
        anchors.add(plain);
        helper.assertTrue(level.getBlockState(plain).is(BlockRegistry.TRAVEL_ANCHOR.get()), "Travel Anchor should be placed");
        helper.assertTrue(data.isAnchor(plain), "Placing a Travel Anchor registers it");
        helper.assertTrue(data.customName(plain) == null, "Unnamed anchor has no custom name");
        helper.assertValueEqual(PushReaction.BLOCK, level.getBlockState(plain).getPistonPushReaction(),
                "Travel Anchor must be immovable by pistons");

        // Fallback name is a translatable with the coordinates.
        Component fallback = PassageAnchors.displayName(plain, "");
        helper.assertValueEqual(Component.translatable(PassageAnchors.UNNAMED_KEY, plain.getX(), plain.getY(), plain.getZ()),
                fallback, "Unnamed anchor shows the translatable fallback with coordinates");

        // Place via the block item with an anvil custom name: the name is kept.
        BlockPos supportRel = new BlockPos(4, 1, 2);
        BlockPos itemTargetRel = new BlockPos(4, 2, 2);
        helper.setBlock(supportRel, Blocks.STONE.defaultBlockState());
        ServerPlayer planter = playerAt(helper, new BlockPos(1, 2, 2));
        ItemStack namedAnchor = new ItemStack(ItemRegistry.TRAVEL_ANCHOR.get());
        namedAnchor.set(DataComponents.CUSTOM_NAME, Component.literal("North Gate"));
        planter.setItemInHand(InteractionHand.MAIN_HAND, namedAnchor);
        BlockPos supportAbs = helper.absolutePos(supportRel);
        BlockHitResult placeHit = new BlockHitResult(Vec3.atCenterOf(supportAbs).add(0, 0.5, 0), Direction.UP, supportAbs, false);
        InteractionResult placeResult = namedAnchor.getItem().useOn(new UseOnContext(planter, InteractionHand.MAIN_HAND, placeHit));
        BlockPos itemTarget = helper.absolutePos(itemTargetRel);
        anchors.add(itemTarget);
        helper.assertValueEqual(InteractionResult.SUCCESS, placeResult, "Placing the Travel Anchor item succeeds");
        helper.assertTrue(level.getBlockState(itemTarget).is(BlockRegistry.TRAVEL_ANCHOR.get()), "Travel Anchor item places the block");
        helper.assertValueEqual("North Gate", data.customName(itemTarget), "Anvil-renamed item keeps its name when placed");

        // Rename with a Name Tag: consumes the tag outside creative.
        BlockPos renameHitPos = itemTarget;
        BlockHitResult renameHit = new BlockHitResult(Vec3.atCenterOf(renameHitPos), Direction.UP, renameHitPos, false);
        ItemStack tag = new ItemStack(Items.NAME_TAG);
        tag.set(DataComponents.CUSTOM_NAME, Component.literal("Riverside"));
        BlockState anchorState = level.getBlockState(itemTarget);
        InteractionResult renameResult = anchorState.useItemOn(tag, level, planter, InteractionHand.MAIN_HAND, renameHit);
        helper.assertValueEqual(InteractionResult.SUCCESS, renameResult, "Name Tag renames a Travel Anchor");
        helper.assertValueEqual("Riverside", data.customName(itemTarget), "Name Tag updates the anchor name");
        helper.assertTrue(tag.isEmpty(), "Name Tag is consumed outside creative");

        // Creative does not consume the tag.
        ServerPlayer creative = playerAt(helper, new BlockPos(1, 2, 3), GameType.CREATIVE);
        ItemStack creativeTag = new ItemStack(Items.NAME_TAG);
        creativeTag.set(DataComponents.CUSTOM_NAME, Component.literal("Creative Name"));
        InteractionResult creativeRename = level.getBlockState(itemTarget).useItemOn(creativeTag, level, creative,
                InteractionHand.MAIN_HAND, renameHit);
        helper.assertValueEqual(InteractionResult.SUCCESS, creativeRename, "Creative Name Tag rename succeeds");
        helper.assertValueEqual("Creative Name", data.customName(itemTarget), "Creative Name Tag renames the anchor");
        helper.assertValueEqual(1, creativeTag.getCount(), "Creative keeps the Name Tag");

        // mayBuild check: no rename and no tag consumed.
        planter.getAbilities().mayBuild = false;
        ItemStack blockedTag = new ItemStack(Items.NAME_TAG);
        blockedTag.set(DataComponents.CUSTOM_NAME, Component.literal("Denied"));
        InteractionResult denied = level.getBlockState(itemTarget).useItemOn(blockedTag, level, planter,
                InteractionHand.MAIN_HAND, renameHit);
        planter.getAbilities().mayBuild = true;
        helper.assertTrue(denied != InteractionResult.SUCCESS, "Rename without mayBuild is denied");
        helper.assertValueEqual("Creative Name", data.customName(itemTarget), "Denied rename leaves the name untouched");
        helper.assertValueEqual(1, blockedTag.getCount(), "Denied rename keeps the Name Tag");

        // Name length is limited and formatting is stripped.
        String longName = "§a" + "LongAnchorNameThatKeepsGoingAndGoingAndGoingAndGoing";
        data.renameAnchor(level, itemTarget, longName);
        String stored = data.customName(itemTarget);
        helper.assertTrue(stored != null && stored.length() == PassageAnchors.MAX_NAME_LENGTH,
                "Renamed anchor name is capped to the max length");
        helper.assertFalse(stored.contains("\u00A7"), "Anchor name strips formatting codes");

        // Drops keep the custom name.
        List<ItemStack> drops = Block.getDrops(level.getBlockState(itemTarget), level, itemTarget, null);
        helper.assertFalse(drops.isEmpty(), "Travel Anchor drops itself");
        Component dropName = drops.get(0).get(DataComponents.CUSTOM_NAME);
        helper.assertTrue(dropName != null && dropName.getString().equals(stored), "Dropped anchor keeps the custom name");

        // Removal via setBlock unregisters.
        helper.setBlock(itemTargetRel, Blocks.AIR.defaultBlockState());
        helper.assertFalse(data.isAnchor(itemTarget), "Removing the block removes the anchor entry");

        // Placement with /setblock-like flags (2) and removal through updateNeighboursOnBlockSet.
        BlockPos setblockRel = new BlockPos(6, 2, 2);
        BlockPos setblock = helper.absolutePos(setblockRel);
        anchors.add(setblock);
        level.setBlock(setblock, BlockRegistry.TRAVEL_ANCHOR.get().defaultBlockState(), 2);
        helper.assertTrue(data.isAnchor(setblock), "A place with update flags 2 is registered");
        BlockState old = level.getBlockState(setblock);
        level.setBlock(setblock, Blocks.AIR.defaultBlockState(), 2);
        level.updateNeighboursOnBlockSet(setblock, old);
        helper.assertFalse(data.isAnchor(setblock), "A /setblock-style removal unregisters the anchor");

        // Reconcile prunes a stale entry whose block is gone and keeps a real one.
        BlockPos stale = helper.absolutePos(new BlockPos(8, 2, 2));
        data.addAnchor(level, stale, "Ghost");
        helper.assertTrue(data.isAnchor(stale), "Ghost anchor entry exists before reconcile");
        data.reconcile(level);
        helper.assertFalse(data.isAnchor(stale), "Reconcile prunes a loaded entry whose block is gone");
        helper.assertTrue(data.isAnchor(plain), "Reconcile keeps real anchors");
        helper.succeed();
    }

    public static void syncAndCodecValidation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos a = new BlockPos(100, 64, 100);
        BlockPos b = new BlockPos(-200, 70, 300);
        List<PassageAnchorData.AnchorEntry> entries = List.of(
                new PassageAnchorData.AnchorEntry(a, "A"),
                new PassageAnchorData.AnchorEntry(b, "B")
        );
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        MessageSyncPassageAnchors.STREAM_CODEC.encode(buf, MessageSyncPassageAnchors.of(entries));
        MessageSyncPassageAnchors decodedSync = MessageSyncPassageAnchors.STREAM_CODEC.decode(buf);
        helper.assertValueEqual(2, decodedSync.entries().size(), "Full sync entry count round-trips");
        helper.assertValueEqual(a, decodedSync.entries().get(0).pos(), "Full sync position round-trips");
        helper.assertValueEqual("A", decodedSync.entries().get(0).name(), "Full sync name round-trips");

        MessagePassageAnchorDelta.STREAM_CODEC.encode(buf, MessagePassageAnchorDelta.of(
                MessagePassageAnchorDelta.Op.RENAME, new PassageAnchorData.AnchorEntry(a, "Renamed")));
        MessagePassageAnchorDelta decodedDelta = MessagePassageAnchorDelta.STREAM_CODEC.decode(buf);
        helper.assertValueEqual(MessagePassageAnchorDelta.Op.RENAME, decodedDelta.op(), "Delta op round-trips");
        helper.assertValueEqual("Renamed", decodedDelta.entry().name(), "Delta name round-trips");

        MessagePassageAnchorTeleport.STREAM_CODEC.encode(buf, new MessagePassageAnchorTeleport(a));
        helper.assertValueEqual(a, MessagePassageAnchorTeleport.STREAM_CODEC.decode(buf).target(),
                "Teleport request position round-trips");
        buf.release();

        // The entry codec enforces the name limit and strips formatting.
        PassageAnchorData.AnchorEntry sanitized = new PassageAnchorData.AnchorEntry(a, "\u00A7c" + "x".repeat(80));
        helper.assertValueEqual(PassageAnchors.MAX_NAME_LENGTH, sanitized.name().length(),
                "Anchor entry sanitizes and caps names");
        helper.succeed();
    }

    public static void stalePruningAndBlockedHeadroom(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PassageAnchorData data = PassageAnchorData.of(level);
        List<BlockPos> anchors = new ArrayList<>();
        List<BlockPos> placedBlocks = new ArrayList<>();
        registerCleanup(helper, level, anchors, placedBlocks);

        BlockPos targetRel = new BlockPos(4, 2, 2);
        helper.setBlock(targetRel, BlockRegistry.TRAVEL_ANCHOR.get().defaultBlockState());
        BlockPos target = helper.absolutePos(targetRel);
        anchors.add(target);

        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack stylus = passageStylus(StylusCollet.BRASS, StylusShaft.SUN_BRASS, 500, 500);
        PassageTeleport.clearPlayer(player.getUUID());
        PassageTeleport.clearCooldown(player.getUUID());

        // Stale: entry without block gets pruned, fails with STALE and charges nothing.
        BlockPos stale = helper.absolutePos(new BlockPos(8, 2, 2));
        anchors.add(stale);
        data.addAnchor(level, stale, "Stale");
        PassageTeleport.Result staleResult = PassageTeleport.teleportSolar(player, stylus, stale, false);
        helper.assertValueEqual(PassageTeleport.Failure.STALE, staleResult.failure(), "Missing anchor fails as stale");
        helper.assertFalse(staleResult.success(), "Stale teleport does not succeed");
        helper.assertFalse(data.isAnchor(stale), "Stale target entry is pruned");
        helper.assertValueEqual(500, CastingStylusData.solarLight(stylus), "Stale teleport charges no light");

        // Blocked headroom: stone above the anchor blocks the teleport and charges nothing.
        BlockPos blockedRel = new BlockPos(6, 2, 2);
        helper.setBlock(blockedRel, BlockRegistry.TRAVEL_ANCHOR.get().defaultBlockState());
        BlockPos blocked = helper.absolutePos(blockedRel);
        anchors.add(blocked);
        helper.setBlock(blockedRel.above(), Blocks.STONE.defaultBlockState());
        PassageTeleport.Result blockedResult = PassageTeleport.teleportSolar(player, stylus, blocked, false);
        helper.assertValueEqual(PassageTeleport.Failure.BLOCKED, blockedResult.failure(), "Blocked headroom fails as BLOCKED");
        helper.assertValueEqual(500, CastingStylusData.solarLight(stylus), "Blocked teleport charges no light");

        // Blocked on the second headroom block as well.
        helper.setBlock(blockedRel.above(), Blocks.AIR.defaultBlockState());
        helper.setBlock(blockedRel.above(2), Blocks.STONE.defaultBlockState());
        PassageTeleport.Result blocked2 = PassageTeleport.teleportSolar(player, stylus, blocked, false);
        helper.assertValueEqual(PassageTeleport.Failure.BLOCKED, blocked2.failure(), "Second headroom block also blocks");
        helper.assertValueEqual(500, CastingStylusData.solarLight(stylus), "Second blocked teleport charges no light");

        // World border rejection, restoring the border afterwards.
        WorldBorder border = level.getWorldBorder();
        double oldSize = border.getSize();
        double oldCenterX = border.getCenterX();
        double oldCenterZ = border.getCenterZ();
        try {
            border.setCenter(target.getX() + 10000.0, target.getZ());
            border.setSize(8.0);
            PassageTeleport.clearCooldown(player.getUUID());
            PassageTeleport.Result borderResult = PassageTeleport.teleportSolar(player, stylus, target, false);
            helper.assertValueEqual(PassageTeleport.Failure.BORDER, borderResult.failure(), "World border rejects target");
            helper.assertValueEqual(500, CastingStylusData.solarLight(stylus), "Border failure charges no light");
        } finally {
            border.setCenter(oldCenterX, oldCenterZ);
            border.setSize(oldSize);
        }
        helper.succeed();
    }

    public static void rangesAndCost(GameTestHelper helper) {
        helper.assertValueEqual(48.0, PassageTeleport.directRange(StylusCollet.BRASS), "Brass direct range");
        helper.assertValueEqual(64.0, PassageTeleport.directRange(StylusCollet.GLAZED), "Glazed direct range");
        helper.assertValueEqual(96.0, PassageTeleport.directRange(StylusCollet.LAPIS), "Lapis direct range");
        helper.assertValueEqual(256.0, PassageTeleport.listRange(StylusCollet.BRASS), "Brass list range");
        helper.assertValueEqual(512.0, PassageTeleport.listRange(StylusCollet.GLAZED), "Glazed list range");
        helper.assertValueEqual(Double.POSITIVE_INFINITY, PassageTeleport.listRange(StylusCollet.LAPIS),
                "Lapis list range is unlimited");
        helper.assertValueEqual(48.0, PassageTeleport.STANDALONE_DIRECT_RANGE, "Standalone direct range");
        helper.assertValueEqual(256.0, PassageTeleport.STANDALONE_LIST_RANGE, "Standalone list range");

        helper.assertValueEqual(25, PassageTeleport.anchorStepBaseCost(0.0), "Base Anchor Step cost");
        helper.assertValueEqual(45, PassageTeleport.anchorStepBaseCost(16.0), "One chunk cost");
        helper.assertValueEqual(65, PassageTeleport.anchorStepBaseCost(32.0), "Two chunk cost");
        helper.assertValueEqual(PassageTeleport.ANCHOR_STEP_MAX_COST, PassageTeleport.anchorStepBaseCost(100000.0),
                "Anchor Step cost cap");
        helper.assertValueEqual(65, PassageTeleport.anchorStepCost(StylusCollet.BRASS, 32.0), "Brass cost multiplier");
        helper.assertValueEqual(55, PassageTeleport.anchorStepCost(StylusCollet.GLAZED, 32.0), "Glazed cost multiplier");
        helper.assertValueEqual(46, PassageTeleport.anchorStepCost(StylusCollet.LAPIS, 32.0), "Lapis cost multiplier");
        helper.assertValueEqual(5000, PassageTeleport.anchorStepCost(StylusCollet.BRASS, 100000.0), "Brass capped cost");
        helper.assertValueEqual(4250, PassageTeleport.anchorStepCost(StylusCollet.GLAZED, 100000.0), "Glazed capped cost");
        helper.assertValueEqual(3500, PassageTeleport.anchorStepCost(StylusCollet.LAPIS, 100000.0), "Lapis capped cost");
        helper.assertTrue(PassageTeleport.anchorStepCost(StylusCollet.BRASS, 48.0) <= StylusShaft.COPPER.maxLight(StylusLightMode.SOLAR),
                "Copper shaft can afford a short trip");
        helper.assertTrue(PassageTeleport.ANCHOR_STEP_MAX_COST <= StylusShaft.ALABASTER.maxLight(StylusLightMode.SOLAR),
                "Anchor Step cap fits the Alabaster shaft");
        helper.succeed();
    }

    public static void anchorStepSuccessRangeAndCost(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<BlockPos> anchors = new ArrayList<>();
        List<BlockPos> placedBlocks = new ArrayList<>();
        registerCleanup(helper, level, anchors, placedBlocks);

        BlockPos targetRel = new BlockPos(4, 2, 2);
        helper.setBlock(targetRel, BlockRegistry.TRAVEL_ANCHOR.get().defaultBlockState());
        BlockPos target = helper.absolutePos(targetRel);
        anchors.add(target);

        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack stylus = passageStylus(StylusCollet.BRASS, StylusShaft.SUN_BRASS, 500, 500);
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        face(player, PassageAnchors.center(target));
        PassageTeleport.clearPlayer(player.getUUID());

        // Aimed right-click through the dispatcher succeeds and charges the exact cost.
        double distance = player.position().distanceTo(PassageAnchors.center(target));
        int expectedCost = PassageTeleport.anchorStepCost(StylusCollet.BRASS, distance);
        InteractionResult result = PassageLens.useInAir(player, stylus);
        helper.assertValueEqual(InteractionResult.SUCCESS, result, "Aimed Anchor Step succeeds");
        helper.assertTrue(player.position().distanceTo(PassageAnchors.standingCenter(target)) < 0.05,
                "Player lands centred on the target plinth");
        helper.assertTrue(player.fallDistance == 0.0F, "Teleport resets fall distance");
        helper.assertValueEqual(500 - expectedCost, CastingStylusData.solarLight(stylus), "Anchor Step charges exact cost");

        // Cooldown rejects an immediate second teleport.
        PassageTeleport.Result cooldown = PassageTeleport.teleportSolar(player, stylus, target, false);
        helper.assertValueEqual(PassageTeleport.Failure.COOLDOWN, cooldown.failure(), "Immediate repeat is on cooldown");

        // Direct range 48: at 60 blocks a Brass direct cast fails, selected cast within 256 succeeds.
        PassageTeleport.clearCooldown(player.getUUID());
        Vec3 farAway = PassageAnchors.center(target).add(100.0, 0.0, 0.0);
        player.setPos(farAway.x, farAway.y, farAway.z);
        PassageTeleport.Result directOutOfRange = PassageTeleport.teleportSolar(player, stylus, target, false);
        helper.assertValueEqual(PassageTeleport.Failure.OUT_OF_RANGE, directOutOfRange.failure(),
                "Brass direct cast beyond 48 is rejected");
        helper.assertValueEqual(500 - expectedCost, CastingStylusData.solarLight(stylus),
                "Out-of-range failure charges no light");
        int selectedCost = PassageTeleport.anchorStepCost(StylusCollet.BRASS, 100.0);
        PassageTeleport.Result selectedOk = PassageTeleport.teleportSolar(player, stylus, target, true);
        helper.assertTrue(selectedOk.success(), "Brass selected cast at 100 succeeds within 256");
        helper.assertValueEqual(500 - expectedCost - selectedCost, CastingStylusData.solarLight(stylus),
                "Selected cast charges distance cost");

        // Not enough light fails without charging or moving.
        PassageTeleport.clearCooldown(player.getUUID());
        ItemStack poor = passageStylus(StylusCollet.BRASS, StylusShaft.COPPER, 10, 10);
        player.setItemInHand(InteractionHand.MAIN_HAND, poor);
        player.setPos(farAway.x, farAway.y, farAway.z);
        PassageTeleport.Result poorResult = PassageTeleport.teleportSolar(player, poor, target, true);
        helper.assertValueEqual(PassageTeleport.Failure.NOT_ENOUGH_LIGHT, poorResult.failure(),
                "Insufficient light fails");
        helper.assertValueEqual(10, CastingStylusData.solarLight(poor), "Insufficient light charges nothing");
        helper.assertTrue(player.position().distanceTo(farAway) < 0.05, "Failed cast does not move the player");

        // Passage Solar with no target fails without charging.
        PassageTeleport.clearCooldown(player.getUUID());
        ItemStack noTarget = passageStylus(StylusCollet.BRASS, StylusShaft.SUN_BRASS, 300, 300);
        player.setItemInHand(InteractionHand.MAIN_HAND, noTarget);
        player.setPos(target.getX() + 0.5, target.getY() + 0.25, target.getZ() + 0.5);
        player.setYRot(0.0F);
        player.setXRot(80.0F);
        InteractionResult noTargetResult = PassageLens.useInAir(player, noTarget);
        helper.assertValueEqual(InteractionResult.FAIL, noTargetResult, "Anchor Step without target fails");
        helper.assertValueEqual(300, CastingStylusData.solarLight(noTarget), "No destination charges no light");
        helper.succeed();
    }

    public static void standaloneUse(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<BlockPos> anchors = new ArrayList<>();
        List<BlockPos> placedBlocks = new ArrayList<>();
        registerCleanup(helper, level, anchors, placedBlocks);

        BlockPos aRel = new BlockPos(2, 2, 2);
        BlockPos bRel = new BlockPos(8, 2, 2);
        helper.setBlock(aRel, BlockRegistry.TRAVEL_ANCHOR.get().defaultBlockState());
        helper.setBlock(bRel, BlockRegistry.TRAVEL_ANCHOR.get().defaultBlockState());
        BlockPos a = helper.absolutePos(aRel);
        BlockPos b = helper.absolutePos(bRel);
        anchors.add(a);
        anchors.add(b);

        ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 2));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        standOnAnchor(helper, player, aRel);
        face(player, PassageAnchors.center(b));
        PassageTeleport.clearPlayer(player.getUUID());

        helper.assertTrue(PassageAnchors.isStandingOnAnchor(level, player), "Player stands on the source anchor");
        BlockPos aimed = PassageTeleport.findAimedAnchor(level, player, PassageTeleport.STANDALONE_DIRECT_RANGE);
        helper.assertValueEqual(b, aimed, "Aimed anchor is found while standing on source anchor");

        // Standalone aimed teleport costs no light and centres the player.
        helper.assertTrue(PassageAnchorEvents.tryStandaloneTeleport(player), "Standalone right-click teleports");
        helper.assertTrue(player.position().distanceTo(PassageAnchors.standingCenter(b)) < 0.05,
                "Standalone teleport lands centred on target");
        helper.assertTrue(player.fallDistance == 0.0F, "Standalone teleport resets fall distance");

        // Jump teleports only when an anchor is aimed at (completed on the following player tick).
        PassageTeleport.clearCooldown(player.getUUID());
        standOnAnchor(helper, player, aRel);
        face(player, PassageAnchors.center(b));
        PassageAnchorEvents.onLivingJump(new LivingEvent.LivingJumpEvent(player));
        PassageAnchorEvents.flushPendingJump(player);
        helper.assertTrue(player.position().distanceTo(PassageAnchors.standingCenter(b)) < 0.05,
                "Jump teleports to the aimed anchor");

        // Jump without aim is a normal jump (player stays in place).
        PassageTeleport.clearCooldown(player.getUUID());
        standOnAnchor(helper, player, aRel);
        player.setYRot(0.0F);
        player.setXRot(80.0F);
        PassageAnchorEvents.onLivingJump(new LivingEvent.LivingJumpEvent(player));
        PassageAnchorEvents.flushPendingJump(player);
        helper.assertTrue(player.position().distanceTo(PassageAnchors.standingCenter(a)) < 0.05,
                "Jump without an aimed or selected anchor does not teleport");

        // Right-click item event with empty hand teleports.
        PassageTeleport.clearCooldown(player.getUUID());
        standOnAnchor(helper, player, aRel);
        face(player, PassageAnchors.center(b));
        PlayerInteractEvent.RightClickItem itemEvent = new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND);
        PassageAnchorEvents.onRightClickItem(itemEvent);
        helper.assertTrue(itemEvent.isCanceled(), "Empty-hand right-click item is consumed by the teleport");
        helper.assertTrue(player.position().distanceTo(PassageAnchors.standingCenter(b)) < 0.05,
                "Empty-hand right-click teleports to aimed anchor");

        // The client request packet runs the same validated standalone teleport.
        PassageTeleport.clearCooldown(player.getUUID());
        standOnAnchor(helper, player, aRel);
        face(player, PassageAnchors.center(b));
        MessagePassageAnchorUse packet = new MessagePassageAnchorUse();
        packet.onServerReceived(level.getServer(), player);
        helper.assertTrue(player.position().distanceTo(PassageAnchors.standingCenter(b)) < 0.05,
                "Anchor use packet runs the standalone teleport");

        // A chest keeps its own right-click and a stone click teleports.
        BlockPos chestRel = new BlockPos(4, 2, 2);
        helper.setBlock(chestRel, Blocks.CHEST.defaultBlockState());
        BlockPos chestAbs = helper.absolutePos(chestRel);
        PassageTeleport.clearCooldown(player.getUUID());
        standOnAnchor(helper, player, aRel);
        face(player, PassageAnchors.center(b));
        PlayerInteractEvent.RightClickBlock chestEvent = new PlayerInteractEvent.RightClickBlock(player,
                InteractionHand.MAIN_HAND, chestAbs, new BlockHitResult(Vec3.atCenterOf(chestAbs), Direction.UP, chestAbs, false));
        PassageAnchorEvents.onRightClickBlock(chestEvent);
        helper.assertFalse(chestEvent.isCanceled(), "Right-click on a chest is not hijacked");
        helper.assertTrue(player.position().distanceTo(PassageAnchors.standingCenter(a)) < 0.05,
                "Chest click leaves the player in place");
        helper.assertTrue(PassageAnchorEvents.blockHasOwnUse(Blocks.CHEST.defaultBlockState()),
                "Chest has its own use");
        helper.assertFalse(PassageAnchorEvents.blockHasOwnUse(Blocks.STONE.defaultBlockState()), "Stone has no use");
        helper.assertFalse(PassageAnchorEvents.blockHasOwnUse(BlockRegistry.TRAVEL_ANCHOR.get().defaultBlockState()),
                "Travel Anchor allows empty-hand travel");

        BlockPos stoneRel = new BlockPos(5, 2, 2);
        helper.setBlock(stoneRel, Blocks.STONE.defaultBlockState());
        BlockPos stoneAbs = helper.absolutePos(stoneRel);
        PlayerInteractEvent.RightClickBlock stoneEvent = new PlayerInteractEvent.RightClickBlock(player,
                InteractionHand.MAIN_HAND, stoneAbs, new BlockHitResult(Vec3.atCenterOf(stoneAbs), Direction.UP, stoneAbs, false));
        PassageAnchorEvents.onRightClickBlock(stoneEvent);
        helper.assertTrue(stoneEvent.isCanceled(), "Empty-hand click on stone teleports");
        helper.assertTrue(player.position().distanceTo(PassageAnchors.standingCenter(b)) < 0.05,
                "Stone click teleports to the aimed anchor");

        // Chooser teleport request works standalone at 256 range, rejects standing anchor and beyond 256.
        PassageTeleport.clearCooldown(player.getUUID());
        BlockPos farAbs = helper.absolutePos(new BlockPos(8, 2, 2)).offset(120, 0, 0);
        level.setBlock(farAbs, BlockRegistry.TRAVEL_ANCHOR.get().defaultBlockState(), 3);
        level.setBlock(farAbs.above(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(farAbs.above(2), Blocks.AIR.defaultBlockState(), 3);
        anchors.add(farAbs);
        placedBlocks.add(farAbs);
        standOnAnchor(helper, player, aRel);
        player.setYRot(0.0F);
        player.setXRot(80.0F);
        PassageTeleport.Result selfResult = PassageAnchorEvents.handleTeleportRequest(player, a);
        helper.assertValueEqual(PassageTeleport.Failure.NO_TARGET, selfResult.failure(),
                "Standing anchor itself is rejected");
        PassageTeleport.Result standaloneListOk = PassageAnchorEvents.handleTeleportRequest(player, farAbs);
        helper.assertTrue(standaloneListOk.success(), "Standalone chooser teleport succeeds");
        helper.assertValueEqual(0, standaloneListOk.cost(), "Standalone chooser teleport costs no light");
        helper.assertTrue(player.position().distanceTo(PassageAnchors.standingCenter(farAbs)) < 0.05,
                "Standalone chooser anchor at 120 blocks teleports within 256 range");

        PassageTeleport.clearCooldown(player.getUUID());
        BlockPos tooFar = farAbs.offset(300, 0, 0);
        level.setBlock(tooFar, BlockRegistry.TRAVEL_ANCHOR.get().defaultBlockState(), 3);
        level.setBlock(tooFar.above(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(tooFar.above(2), Blocks.AIR.defaultBlockState(), 3);
        anchors.add(tooFar);
        placedBlocks.add(tooFar);
        standOnAnchor(helper, player, aRel);
        PassageTeleport.Result farResult = PassageAnchorEvents.handleTeleportRequest(player, tooFar);
        helper.assertValueEqual(PassageTeleport.Failure.OUT_OF_RANGE, farResult.failure(),
                "Standalone chooser anchor beyond 256 is rejected");
        helper.succeed();
    }

    public static void aimFunction(GameTestHelper helper) {
        double base = PassageAnchorAim.toleranceDegrees(0.0);
        double mid = PassageAnchorAim.toleranceDegrees(10.0);
        double max = PassageAnchorAim.toleranceDegrees(1000.0);
        helper.assertValueEqual(PassageAnchorAim.BASE_TOLERANCE_DEGREES, base, "Aim tolerance at zero distance");
        helper.assertTrue(mid > base, "Aim tolerance grows with distance");
        helper.assertValueEqual(PassageAnchorAim.MAX_TOLERANCE_DEGREES, max, "Aim tolerance is capped");

        Vec3 eye = new Vec3(0.5, 0.5, 0.5);
        Vec3 forward = new Vec3(0.0, 0.0, 1.0);
        BlockPos exact = new BlockPos(0, 0, 10);
        BlockPos slightlyOff = new BlockPos(1, 0, 10);
        helper.assertValueEqual(exact, PassageAnchorAim.pick(eye, forward, List.of(exact), 48.0),
                "Exact crosshair anchor is picked");
        helper.assertValueEqual(exact, PassageAnchorAim.pick(eye, forward, List.of(exact, slightlyOff), 48.0),
                "Closer-to-crosshair anchor wins");
        helper.assertValueEqual(slightlyOff, PassageAnchorAim.pick(eye, forward, List.of(exact, slightlyOff), 48.0, exact),
                "Excluded anchor is skipped");
        helper.assertTrue(PassageAnchorAim.pick(eye, forward, List.of(exact), 5.0) == null,
                "Anchor beyond max range is rejected");

        // Near anchor at 5 blocks with a 5.5 degree aim offset is outside the ~4.9 degree tolerance.
        double offsetRadians = Math.toRadians(5.5);
        Vec3 offLook = new Vec3(Math.sin(offsetRadians), 0.0, Math.cos(offsetRadians));
        BlockPos near = new BlockPos(0, 0, 5);
        helper.assertTrue(PassageAnchorAim.pick(eye, offLook, List.of(near), 48.0) == null,
                "Near anchor outside its tighter tolerance is rejected");
        BlockPos far = new BlockPos(0, 0, 40);
        helper.assertValueEqual(far, PassageAnchorAim.pick(eye, offLook, List.of(far), 48.0),
                "Same angular offset is accepted for a distant anchor");
        helper.succeed();
    }

    public static void moonStepSafety(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertValueEqual(12, StylusCollet.BRASS.blinkDistance(), "Brass Moon-Step distance");
        helper.assertValueEqual(15, StylusCollet.GLAZED.blinkDistance(), "Glazed Moon-Step distance");
        helper.assertValueEqual(18, StylusCollet.LAPIS.blinkDistance(), "Lapis Moon-Step distance");

        // Enclosed in solid blocks: no clear destination and no light consumed.
        for (int x = 0; x <= 17; x++) {
            for (int y = 1; y <= 5; y++) {
                for (int z = 0; z <= 6; z++) {
                    if (x == 2 && (y == 2 || y == 3) && z == 2) {
                        continue;
                    }
                    helper.setBlock(new BlockPos(x, y, z), Blocks.STONE.defaultBlockState());
                }
            }
        }
        ServerPlayer tucked = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack stylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.setActiveMode(stylus, StylusLightMode.LUNAR);
        CastingStylusData.setLight(stylus, StylusLightMode.LUNAR, 500);
        tucked.setYRot(-90.0F);
        tucked.setXRot(0.0F);
        Vec3 before = tucked.position();
        InteractionResult enclosed = PassageLens.moonStep(tucked, stylus, level);
        helper.assertValueEqual(InteractionResult.FAIL, enclosed, "Moon-Step fails when every candidate collides");
        helper.assertValueEqual(500, CastingStylusData.lunarLight(stylus), "Failed Moon-Step consumes no light");
        helper.assertTrue(tucked.position().distanceTo(before) < 0.05, "Failed Moon-Step does not move the player");

        // Unloaded destination chunks: stand at the edge of the loaded region and look into an unloaded chunk.
        ServerPlayer unloaded = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack unloadedStylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.setActiveMode(unloadedStylus, StylusLightMode.LUNAR);
        CastingStylusData.setLight(unloadedStylus, StylusLightMode.LUNAR, 500);
        BlockPos probe = helper.absolutePos(new BlockPos(2, 2, 2));
        int baseChunkX = probe.getX() >> 4;
        int baseChunkZ = probe.getZ() >> 4;
        int unloadedChunkX = baseChunkX;
        for (int step = 1; step <= 512; step++) {
            if (!level.isLoaded(new BlockPos((baseChunkX + step) * 16 + 8, probe.getY(), baseChunkZ * 16 + 8))) {
                unloadedChunkX = baseChunkX + step;
                break;
            }
        }
        double edgeX = unloadedChunkX * 16.0 - 0.5;
        unloaded.setPos(edgeX, before.y, probe.getZ() + 0.5);
        unloaded.setYRot(-90.0F);
        unloaded.setXRot(0.0F);
        Vec3 unloadedBefore = unloaded.position();
        InteractionResult unloadedResult = PassageLens.moonStep(unloaded, unloadedStylus, level);
        helper.assertValueEqual(InteractionResult.FAIL, unloadedResult, "Moon-Step refuses unloaded chunks");
        helper.assertValueEqual(500, CastingStylusData.lunarLight(unloadedStylus), "Unloaded refusal consumes no light");
        helper.assertTrue(unloaded.position().distanceTo(unloadedBefore) < 0.05, "Unloaded refusal does not move");

        // World border: restore it afterwards.
        ServerPlayer borderPlayer = playerAt(helper, new BlockPos(10, 2, 10));
        ItemStack borderStylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.setActiveMode(borderStylus, StylusLightMode.LUNAR);
        CastingStylusData.setLight(borderStylus, StylusLightMode.LUNAR, 500);
        borderPlayer.setYRot(-90.0F);
        borderPlayer.setXRot(0.0F);
        WorldBorder border = level.getWorldBorder();
        double oldSize = border.getSize();
        double oldCenterX = border.getCenterX();
        double oldCenterZ = border.getCenterZ();
        try {
            border.setCenter(borderPlayer.getX() + 10000.0, borderPlayer.getZ());
            border.setSize(8.0);
            Vec3 borderBefore = borderPlayer.position();
            InteractionResult borderResult = PassageLens.moonStep(borderPlayer, borderStylus, level);
            helper.assertValueEqual(InteractionResult.FAIL, borderResult, "Moon-Step refuses the world border");
            helper.assertValueEqual(500, CastingStylusData.lunarLight(borderStylus),
                    "World border refusal consumes no light");
            helper.assertTrue(borderPlayer.position().distanceTo(borderBefore) < 0.05,
                    "World border refusal does not move");
        } finally {
            border.setCenter(oldCenterX, oldCenterZ);
            border.setSize(oldSize);
        }
        helper.succeed();
    }

    public static void revealPulseNearestFirst(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos centre = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos nearRel = new BlockPos(4, 2, 2);
        BlockPos farRel = new BlockPos(8, 2, 2);
        helper.setBlock(nearRel, Blocks.IRON_ORE.defaultBlockState());
        helper.setBlock(farRel, Blocks.IRON_ORE.defaultBlockState());
        BlockPos near = helper.absolutePos(nearRel);
        BlockPos far = helper.absolutePos(farRel);
        SightPulse.Result capped = SightPulse.find(level, centre, 10, 8192, 1);
        helper.assertValueEqual(1, capped.hits().size(), "Nearest-first pulse keeps one hit");
        helper.assertValueEqual(near, capped.hits().get(0).pos(), "Capped pulse keeps the nearest hit");
        SightPulse.Result both = SightPulse.find(level, centre, 10, 8192, 2);
        helper.assertValueEqual(2, both.hits().size(), "Nearest-first pulse keeps two hits");
        helper.assertValueEqual(near, both.hits().get(0).pos(), "Nearest-first pulse orders nearest first");
        helper.assertValueEqual(far, both.hits().get(1).pos(), "Nearest-first pulse orders far second");
        helper.succeed();
    }

    public static void syncBatchesAbove4096Anchors(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<PassageAnchorData.AnchorEntry> entries = new ArrayList<>(4097);
        for (int i = 0; i < 4097; i++) {
            entries.add(new PassageAnchorData.AnchorEntry(new BlockPos(i * 3, 64, i * 5), "Anchor " + i));
        }
        List<MessageSyncPassageAnchors> messages = MessageSyncPassageAnchors.batches(entries);
        helper.assertTrue(messages.size() > 8, "A full sync above 4096 anchors is split into batches");
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        int total = 0;
        for (MessageSyncPassageAnchors message : messages) {
            helper.assertTrue(message.entries().size() <= MessageSyncPassageAnchors.MAX_BATCH_ENTRIES,
                    "Each sync batch fits the packet limit");
            MessageSyncPassageAnchors.STREAM_CODEC.encode(buf, message);
            MessageSyncPassageAnchors decoded = MessageSyncPassageAnchors.STREAM_CODEC.decode(buf);
            helper.assertValueEqual(message.batch(), decoded.batch(), "Batch index round-trips");
            helper.assertValueEqual(messages.size(), decoded.batches(), "Batch count round-trips");
            total += decoded.entries().size();
        }
        buf.release();
        helper.assertValueEqual(4097, total, "Every anchor is sent in the batches, none dropped");
        helper.succeed();
    }

    public static void moonStepKeepsHeightAndStepsUp(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack stylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.setActiveMode(stylus, StylusLightMode.LUNAR);
        CastingStylusData.addLight(stylus, StylusLightMode.LUNAR, 500);
        player.setYRot(-90.0F);
        player.setXRot(0.0F);
        double beforeY = player.getY();
        Vec3 before = player.position();
        helper.assertValueEqual(InteractionResult.SUCCESS, PassageLens.moonStep(player, stylus, level), "Horizontal blink succeeds");
        helper.assertTrue(player.position().distanceTo(before) > 1.0, "Horizontal blink moves forward");
        helper.assertTrue(Math.abs(player.getY() - beforeY) < 1.0E-6,
                "A horizontal Moon-Step keeps the player's Y, got " + player.getY() + " from " + beforeY);

        ServerPlayer climber = playerAt(helper, new BlockPos(2, 2, 6));
        ItemStack climbStylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.setActiveMode(climbStylus, StylusLightMode.LUNAR);
        CastingStylusData.addLight(climbStylus, StylusLightMode.LUNAR, 500);
        climber.setYRot(-90.0F);
        climber.setXRot(0.0F);
        BlockPos ledgeRel = new BlockPos(5, 2, 6);
        helper.setBlock(ledgeRel, Blocks.STONE.defaultBlockState());
        double ledgeY = climber.getY() + 1.0;
        helper.assertValueEqual(InteractionResult.SUCCESS, PassageLens.moonStep(climber, climbStylus, level), "Ledge blink succeeds");
        helper.assertTrue(Math.abs(climber.getY() - ledgeY) < 0.05,
                "Moon-Step steps onto a one-block ledge, expected y " + ledgeY + " got " + climber.getY());
        helper.succeed();
    }

    public static void teleportCheapChecksAndFailureRateLimit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack stylus = passageStylus(StylusCollet.BRASS, StylusShaft.SUN_BRASS, 500, 500);
        PassageTeleport.clearPlayer(player.getUUID());

        BlockPos farPos = helper.absolutePos(new BlockPos(4, 2, 2)).offset(100000, 0, 0);
        helper.assertFalse(level.isLoaded(farPos), "Far target starts unloaded");
        PassageTeleport.Result unregistered = PassageTeleport.teleportSolar(player, stylus, farPos, true);
        helper.assertValueEqual(PassageTeleport.Failure.STALE, unregistered.failure(),
                "Unregistered far anchor is rejected as stale");
        helper.assertFalse(level.isLoaded(farPos), "Unregistered target is rejected before loading its chunk");

        // Registered but unaffordable target: cost is checked before loading the chunk as well.
        PassageTeleport.clearCooldown(player.getUUID());
        PassageAnchorData data = PassageAnchorData.of(level);
        data.addAnchor(level, farPos, "Far Unloaded");
        try {
            ItemStack poor = passageStylus(StylusCollet.LAPIS, StylusShaft.COPPER, 10, 10);
            PassageTeleport.Result unaffordable = PassageTeleport.teleportSolar(player, poor, farPos, true);
            helper.assertValueEqual(PassageTeleport.Failure.NOT_ENOUGH_LIGHT, unaffordable.failure(),
                    "Unaffordable far anchor fails on cost");
            helper.assertFalse(level.isLoaded(farPos), "Cost is checked before loading the target chunk");
        } finally {
            data.removeAnchor(level, farPos);
        }

        // Failed attempts are rate limited per player.
        PassageTeleport.clearCooldown(player.getUUID());
        for (int i = 0; i < PassageTeleport.FAILED_ATTEMPT_LIMIT; i++) {
            PassageTeleport.Result failure = PassageTeleport.teleportSolar(player, stylus, farPos, true);
            helper.assertValueEqual(PassageTeleport.Failure.STALE, failure.failure(),
                    "Failure " + i + " keeps its reason before the limit");
        }
        PassageTeleport.Result limited = PassageTeleport.teleportSolar(player, stylus, farPos, true);
        helper.assertValueEqual(PassageTeleport.Failure.COOLDOWN, limited.failure(),
                "Failed attempts beyond the limit are rate limited");
        PassageTeleport.clearCooldown(player.getUUID());
        PassageTeleport.Result reset = PassageTeleport.teleportSolar(player, stylus, farPos, true);
        helper.assertValueEqual(PassageTeleport.Failure.STALE, reset.failure(),
                "Clearing cooldown resets the failure rate limit");
        PassageTeleport.clearPlayer(player.getUUID());
        helper.succeed();
    }

    public static void listFilterSortAndStatus(GameTestHelper helper) {
        Vec3 origin = new Vec3(0.5, 64.5, 0.5);
        BlockPos standing = new BlockPos(0, 64, 0);
        BlockPos near = new BlockPos(0, 64, -10);
        BlockPos mid = new BlockPos(20, 64, 0);
        BlockPos far = new BlockPos(300, 64, 0);
        BlockPos unnamed = new BlockPos(0, 64, 5);
        List<PassageAnchorData.AnchorEntry> anchors = List.of(
                new PassageAnchorData.AnchorEntry(standing, "Home"),
                new PassageAnchorData.AnchorEntry(far, "Far Citadel"),
                new PassageAnchorData.AnchorEntry(mid, "Market Square"),
                new PassageAnchorData.AnchorEntry(near, "north gate"),
                new PassageAnchorData.AnchorEntry(unnamed, "")
        );

        // Excludes standing anchor, sorts nearest-first, flags TOO_FAR and computes cost/direction.
        List<PassageAnchorList.Entry> all = PassageAnchorList.build(
                anchors, origin, standing, "", PassageTeleport.listRange(StylusCollet.BRASS),
                StylusCollet.BRASS, 500, false,
                entry -> PassageAnchors.displayName(entry.pos(), entry.name()).getString());
        helper.assertValueEqual(4, all.size(), "Standing anchor is excluded from list");
        helper.assertValueEqual(unnamed, all.get(0).pos(), "Nearest unnamed anchor sorts first");
        helper.assertValueEqual(near, all.get(1).pos(), "Second nearest anchor sorts second");
        helper.assertValueEqual(mid, all.get(2).pos(), "Third nearest anchor sorts third");
        helper.assertValueEqual(far, all.get(3).pos(), "Farthest anchor sorts last");
        helper.assertValueEqual(PassageAnchorList.Status.REACHABLE, all.get(0).status(), "Near anchor is reachable");
        helper.assertValueEqual(PassageAnchorList.Status.TOO_FAR, all.get(3).status(), "Anchor beyond Brass 256 is TOO_FAR");
        helper.assertValueEqual(0, all.get(1).directionIndex(), "Anchor at -Z is north (0)");
        helper.assertValueEqual(2, all.get(2).directionIndex(), "Anchor at +X is east (2)");
        helper.assertValueEqual(4, all.get(0).directionIndex(), "Anchor at +Z is south (4)");

        // Case-insensitive search filters by name.
        List<PassageAnchorList.Entry> filtered = PassageAnchorList.build(
                anchors, origin, standing, "NORTH", PassageTeleport.listRange(StylusCollet.BRASS),
                StylusCollet.BRASS, 500, false,
                entry -> PassageAnchors.displayName(entry.pos(), entry.name()).getString());
        helper.assertValueEqual(1, filtered.size(), "Case-insensitive search matches one anchor");
        helper.assertValueEqual(near, filtered.get(0).pos(), "Matched anchor is north gate");

        // Too expensive when light < cost, reachable in creative or standalone (no cost).
        List<PassageAnchorList.Entry> poor = PassageAnchorList.build(
                List.of(new PassageAnchorData.AnchorEntry(mid, "Market Square")),
                origin, null, "", PassageTeleport.listRange(StylusCollet.BRASS),
                StylusCollet.BRASS, 1, false,
                entry -> entry.name());
        helper.assertValueEqual(PassageAnchorList.Status.TOO_EXPENSIVE, poor.get(0).status(),
                "Unaffordable anchor is marked TOO_EXPENSIVE");
        List<PassageAnchorList.Entry> creative = PassageAnchorList.build(
                List.of(new PassageAnchorData.AnchorEntry(mid, "Market Square")),
                origin, null, "", PassageTeleport.listRange(StylusCollet.BRASS),
                StylusCollet.BRASS, 0, true,
                entry -> entry.name());
        helper.assertValueEqual(PassageAnchorList.Status.REACHABLE, creative.get(0).status(),
                "Creative ignores anchor cost");
        List<PassageAnchorList.Entry> standalone = PassageAnchorList.build(
                List.of(new PassageAnchorData.AnchorEntry(mid, "Market Square")),
                origin, null, "", PassageTeleport.STANDALONE_LIST_RANGE,
                null, 0, false,
                entry -> entry.name());
        helper.assertValueEqual(0, standalone.get(0).cost(), "Standalone list entries have zero cost");
        helper.assertValueEqual(PassageAnchorList.Status.REACHABLE, standalone.get(0).status(),
                "Standalone list entry within 256 is reachable");
        helper.succeed();
    }

    public static void teleportRequestValidation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<BlockPos> anchors = new ArrayList<>();
        List<BlockPos> placedBlocks = new ArrayList<>();
        registerCleanup(helper, level, anchors, placedBlocks);

        BlockPos nearRel = new BlockPos(4, 2, 2);
        helper.setBlock(nearRel, BlockRegistry.TRAVEL_ANCHOR.get().defaultBlockState());
        BlockPos near = helper.absolutePos(nearRel);
        anchors.add(near);

        BlockPos farAbs = helper.absolutePos(new BlockPos(4, 2, 2)).offset(300, 0, 0);
        level.setBlock(farAbs, BlockRegistry.TRAVEL_ANCHOR.get().defaultBlockState(), 3);
        level.setBlock(farAbs.above(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(farAbs.above(2), Blocks.AIR.defaultBlockState(), 3);
        anchors.add(farAbs);
        placedBlocks.add(farAbs);

        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack stylus = passageStylus(StylusCollet.BRASS, StylusShaft.SUN_BRASS, 500, 500);
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        PassageTeleport.clearPlayer(player.getUUID());

        // Accepted with Passage Solar via packet handler, charges exact cost.
        double distance = player.position().distanceTo(PassageAnchors.center(near));
        int expectedCost = PassageTeleport.anchorStepCost(StylusCollet.BRASS, distance);
        new MessagePassageAnchorTeleport(near).onServerReceived(level.getServer(), player);
        helper.assertTrue(player.position().distanceTo(PassageAnchors.standingCenter(near)) < 0.05,
                "Teleport request packet moves player to target anchor");
        helper.assertValueEqual(500 - expectedCost, CastingStylusData.solarLight(stylus),
                "Teleport request charges exact Solar cost");

        // Rejected: out of range for Brass (300 > 256).
        PassageTeleport.clearCooldown(player.getUUID());
        ItemStack freshStylus = passageStylus(StylusCollet.BRASS, StylusShaft.SUN_BRASS, 500, 500);
        player.setItemInHand(InteractionHand.MAIN_HAND, freshStylus);
        player.getCooldowns().removeCooldown(player.getCooldowns().getCooldownGroup(stylus));
        PassageTeleport.Result outOfRange = PassageAnchorEvents.handleTeleportRequest(player, farAbs);
        helper.assertValueEqual(PassageTeleport.Failure.OUT_OF_RANGE, outOfRange.failure(),
                "Brass request beyond 256 is rejected");

        // Rejected: not enough Solar light.
        PassageTeleport.clearCooldown(player.getUUID());
        ItemStack poor = passageStylus(StylusCollet.BRASS, StylusShaft.COPPER, 1, 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, poor);
        Vec3 start = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 2, 2)));
        player.setPos(start.x, start.y, start.z);
        PassageTeleport.Result tooExpensive = PassageAnchorEvents.handleTeleportRequest(player, near);
        helper.assertValueEqual(PassageTeleport.Failure.NOT_ENOUGH_LIGHT, tooExpensive.failure(),
                "Request without enough light is rejected");
        helper.assertValueEqual(1, CastingStylusData.solarLight(poor), "Rejected light request charges nothing");

        // Rejected: unregistered block (no anchor).
        PassageTeleport.clearCooldown(player.getUUID());
        player.setItemInHand(InteractionHand.MAIN_HAND, freshStylus);
        BlockPos notAnchor = helper.absolutePos(new BlockPos(6, 2, 2));
        PassageTeleport.Result missing = PassageAnchorEvents.handleTeleportRequest(player, notAnchor);
        helper.assertValueEqual(PassageTeleport.Failure.STALE, missing.failure(),
                "Request to non-anchor position is rejected");

        // Rejected: anchor registered only in another dimension.
        ServerLevel nether = level.getServer().getLevel(Level.NETHER);
        if (nether != null) {
            BlockPos netherOnly = new BlockPos(9999, 64, 9999);
            PassageAnchorData netherData = PassageAnchorData.of(nether);
            netherData.addAnchor(nether, netherOnly, "Nether Only");
            try {
                PassageTeleport.clearCooldown(player.getUUID());
                PassageTeleport.Result foreign = PassageAnchorEvents.handleTeleportRequest(player, netherOnly);
                helper.assertValueEqual(PassageTeleport.Failure.STALE, foreign.failure(),
                        "Anchor from another dimension is rejected");
            } finally {
                netherData.removeAnchor(nether, netherOnly);
            }
        }

        // Rejected: without Passage Solar lens (e.g. Lunar mode or empty hand off anchor).
        PassageTeleport.clearCooldown(player.getUUID());
        CastingStylusData.setActiveMode(freshStylus, StylusLightMode.LUNAR);
        PassageTeleport.Result lunar = PassageAnchorEvents.handleTeleportRequest(player, near);
        helper.assertValueEqual(PassageTeleport.Failure.NO_TARGET, lunar.failure(),
                "Request in Lunar mode is rejected");
        CastingStylusData.setActiveMode(freshStylus, StylusLightMode.SOLAR);

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        PassageTeleport.Result offAnchor = PassageAnchorEvents.handleTeleportRequest(player, near);
        helper.assertValueEqual(PassageTeleport.Failure.NO_TARGET, offAnchor.failure(),
                "Empty-hand request while not standing on an anchor is rejected");

        // Sip priority: Shift+Right-Click with Passage Solar on a Sunfire Lamp with room in tank sips instead of teleporting.
        BlockPos lampRel = new BlockPos(2, 2, 4);
        helper.setBlock(lampRel, BlockRegistry.SUNFIRE_LAMP.get().defaultBlockState());
        BlockPos lampPos = helper.absolutePos(lampRel);
        if (level.getBlockEntity(lampPos) instanceof CelestialLampBlockEntity lamp) {
            lamp.setLightBuffer(200);
        }
        ItemStack thirstyStylus = passageStylus(StylusCollet.BRASS, StylusShaft.SUN_BRASS, 100, 100);
        player.setItemInHand(InteractionHand.MAIN_HAND, thirstyStylus);
        player.setShiftKeyDown(true);
        face(player, PassageAnchors.center(near));
        BlockHitResult lampHit = new BlockHitResult(Vec3.atCenterOf(lampPos), Direction.UP, lampPos, false);
        Vec3 beforeSip = player.position();
        InteractionResult sipResult = CastingStylusActions.useOn(player, thirstyStylus,
                new UseOnContext(player, InteractionHand.MAIN_HAND, lampHit));
        player.setShiftKeyDown(false);
        helper.assertTrue(sipResult.consumesAction(), "Shift+Right-Click on a usable lamp consumes the action to recharge");
        helper.assertTrue(player.position().distanceTo(beforeSip) < 0.05,
                "Sipping from a lamp does not teleport away");
        PassageTeleport.clearPlayer(player.getUUID());
        helper.succeed();
    }

    public static void iconCodecAndLegacyLoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos posA = new BlockPos(10, 64, 20);
        BlockPos posB = new BlockPos(-5, 70, 15);
        BlockPos posC = new BlockPos(0, 64, 0);

        // Save/load with icon
        JsonObject withIcon = new JsonObject();
        JsonArray anchorsArr = new JsonArray();
        JsonObject entryA = new JsonObject();
        JsonArray coordsA = new JsonArray();
        coordsA.add(posA.getX());
        coordsA.add(posA.getY());
        coordsA.add(posA.getZ());
        entryA.add("pos", coordsA);
        entryA.addProperty("name", "Home Base");
        entryA.addProperty("icon", "home");
        anchorsArr.add(entryA);

        // Legacy format without icon field -> loads as "anchor"
        JsonObject entryB = new JsonObject();
        JsonArray coordsB = new JsonArray();
        coordsB.add(posB.getX());
        coordsB.add(posB.getY());
        coordsB.add(posB.getZ());
        entryB.add("pos", coordsB);
        entryB.addProperty("name", "Legacy");
        anchorsArr.add(entryB);

        // Unknown icon id -> falls back to "anchor"
        JsonObject entryC = new JsonObject();
        JsonArray coordsC = new JsonArray();
        coordsC.add(posC.getX());
        coordsC.add(posC.getY());
        coordsC.add(posC.getZ());
        entryC.add("pos", coordsC);
        entryC.addProperty("name", "Mystery");
        entryC.addProperty("icon", "nonexistent_icon");
        anchorsArr.add(entryC);

        withIcon.add("anchors", anchorsArr);

        PassageAnchorData decoded = PassageAnchorData.CODEC.parse(JsonOps.INSTANCE, withIcon)
                .getOrThrow(msg -> new AssertionError("Failed to decode PassageAnchorData: " + msg));
        helper.assertValueEqual("Home Base", decoded.customName(posA), "Name with icon round-trips");
        helper.assertValueEqual("home", decoded.icon(posA), "Known icon round-trips");
        helper.assertValueEqual("Legacy", decoded.customName(posB), "Legacy entry name loads");
        helper.assertValueEqual(PassageAnchorIcon.DEFAULT_ID, decoded.icon(posB),
                "Legacy entry without icon defaults to anchor");
        helper.assertValueEqual("Mystery", decoded.customName(posC), "Unknown-icon entry name loads");
        helper.assertValueEqual(PassageAnchorIcon.DEFAULT_ID, decoded.icon(posC),
                "Unknown icon falls back to anchor");

        // Re-encode and verify icon persists
        var reencoded = PassageAnchorData.CODEC.encodeStart(JsonOps.INSTANCE, decoded)
                .getOrThrow(msg -> new AssertionError("Failed to encode PassageAnchorData: " + msg));
        PassageAnchorData roundTripped = PassageAnchorData.CODEC.parse(JsonOps.INSTANCE, reencoded)
                .getOrThrow(msg -> new AssertionError("Failed to re-decode PassageAnchorData: " + msg));
        helper.assertValueEqual("home", roundTripped.icon(posA), "Icon survives save/load round-trip");
        helper.assertValueEqual(PassageAnchorIcon.DEFAULT_ID, roundTripped.icon(posB),
                "Default icon survives save/load round-trip");

        // All 24 icons are registered and recognized
        helper.assertValueEqual(24, PassageAnchorIcon.values().length, "Exactly 24 anchor icons exist");
        for (PassageAnchorIcon icon : PassageAnchorIcon.values()) {
            helper.assertTrue(PassageAnchorIcon.isKnownId(icon.id()), "Icon id is known: " + icon.id());
            helper.assertValueEqual(icon, PassageAnchorIcon.fromId(icon.id()), "fromId round-trips: " + icon.id());
        }
        helper.assertFalse(PassageAnchorIcon.isKnownId("bogus"), "Unknown id is rejected by isKnownId");
        helper.assertValueEqual(PassageAnchorIcon.ANCHOR, PassageAnchorIcon.fromId("bogus"), "Unknown id falls back to ANCHOR");
        helper.succeed();
    }

    public static void updateValidation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PassageAnchorData data = PassageAnchorData.of(level);
        List<BlockPos> anchors = new ArrayList<>();
        List<BlockPos> placedBlocks = new ArrayList<>();
        registerCleanup(helper, level, anchors, placedBlocks);

        BlockPos anchorRel = new BlockPos(3, 2, 2);
        helper.setBlock(anchorRel, BlockRegistry.TRAVEL_ANCHOR.get().defaultBlockState());
        BlockPos anchorPos = helper.absolutePos(anchorRel);
        anchors.add(anchorPos);

        BlockPos stoneRel = new BlockPos(5, 2, 2);
        helper.setBlock(stoneRel, Blocks.STONE.defaultBlockState());
        BlockPos stonePos = helper.absolutePos(stoneRel);
        placedBlocks.add(stonePos);

        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));

        // Valid update accepted
        PassageAnchorEvents.UpdateResult ok = PassageAnchorEvents.applyUpdate(player, anchorPos, "Workshop Gate", "workshop");
        helper.assertValueEqual(PassageAnchorEvents.UpdateResult.ACCEPTED, ok, "Valid anchor update is accepted");
        helper.assertValueEqual("Workshop Gate", data.customName(anchorPos), "Update stores custom name");
        helper.assertValueEqual("workshop", data.icon(anchorPos), "Update stores icon");

        // Rejected: invalid icon
        PassageAnchorEvents.UpdateResult badIcon = PassageAnchorEvents.applyUpdate(player, anchorPos, "Bad", "not_an_icon");
        helper.assertValueEqual(PassageAnchorEvents.UpdateResult.INVALID_ICON, badIcon, "Invalid icon is rejected");
        helper.assertValueEqual("Workshop Gate", data.customName(anchorPos), "Rejected icon leaves name unchanged");
        helper.assertValueEqual("workshop", data.icon(anchorPos), "Rejected icon leaves icon unchanged");

        // Rejected: too long name
        String tooLong = "A".repeat(PassageAnchors.MAX_NAME_LENGTH + 1);
        PassageAnchorEvents.UpdateResult longResult = PassageAnchorEvents.applyUpdate(player, anchorPos, tooLong, "home");
        helper.assertValueEqual(PassageAnchorEvents.UpdateResult.NAME_TOO_LONG, longResult, "Over-long name is rejected");
        helper.assertValueEqual("Workshop Gate", data.customName(anchorPos), "Rejected long name leaves name unchanged");

        // Rejected: not an anchor
        PassageAnchorEvents.UpdateResult notAnchor = PassageAnchorEvents.applyUpdate(player, stonePos, "Stone", "mine");
        helper.assertValueEqual(PassageAnchorEvents.UpdateResult.NOT_ANCHOR, notAnchor, "Non-anchor block is rejected");

        // Rejected: out of reach
        player.setPos(anchorPos.getX() + 20.0, anchorPos.getY(), anchorPos.getZ());
        PassageAnchorEvents.UpdateResult far = PassageAnchorEvents.applyUpdate(player, anchorPos, "Far", "star");
        helper.assertValueEqual(PassageAnchorEvents.UpdateResult.OUT_OF_RANGE, far, "Out-of-reach update is rejected");
        helper.assertValueEqual("Workshop Gate", data.customName(anchorPos), "Out-of-reach leaves name unchanged");

        // Stream codec round-trip for MessageUpdatePassageAnchor
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        MessageUpdatePassageAnchor packet = new MessageUpdatePassageAnchor(anchorPos, "Library", "library");
        MessageUpdatePassageAnchor.STREAM_CODEC.encode(buf, packet);
        MessageUpdatePassageAnchor decoded = MessageUpdatePassageAnchor.STREAM_CODEC.decode(buf);
        helper.assertValueEqual(anchorPos, decoded.pos(), "Update packet pos round-trips");
        helper.assertValueEqual("Library", decoded.name(), "Update packet name round-trips");
        helper.assertValueEqual("library", decoded.icon(), "Update packet icon round-trips");
        buf.release();

        helper.succeed();
    }

    public static void deltaAndDropIcon(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PassageAnchorData data = PassageAnchorData.of(level);
        List<BlockPos> anchors = new ArrayList<>();
        List<BlockPos> placedBlocks = new ArrayList<>();
        registerCleanup(helper, level, anchors, placedBlocks);

        // Sync & delta codec round-trip carries icon
        BlockPos pos = new BlockPos(12, 64, -34);
        PassageAnchorData.AnchorEntry entry = new PassageAnchorData.AnchorEntry(pos, "Portal Hub", "portal");
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        MessageSyncPassageAnchors.STREAM_CODEC.encode(buf, MessageSyncPassageAnchors.of(List.of(entry)));
        MessageSyncPassageAnchors syncDecoded = MessageSyncPassageAnchors.STREAM_CODEC.decode(buf);
        helper.assertValueEqual("portal", syncDecoded.entries().get(0).icon(), "Full sync carries icon");

        MessagePassageAnchorDelta.STREAM_CODEC.encode(buf,
                MessagePassageAnchorDelta.of(MessagePassageAnchorDelta.Op.RENAME, entry));
        MessagePassageAnchorDelta deltaDecoded = MessagePassageAnchorDelta.STREAM_CODEC.decode(buf);
        helper.assertValueEqual("Portal Hub", deltaDecoded.entry().name(), "Delta carries name");
        helper.assertValueEqual("portal", deltaDecoded.entry().icon(), "Delta carries icon");
        buf.release();

        // Plain anchor drop has NO ANCHOR_ICON component so plain items stack
        BlockPos plainRel = new BlockPos(2, 2, 2);
        helper.setBlock(plainRel, BlockRegistry.TRAVEL_ANCHOR.get().defaultBlockState());
        BlockPos plainPos = helper.absolutePos(plainRel);
        anchors.add(plainPos);
        List<ItemStack> plainDrops = Block.getDrops(level.getBlockState(plainPos), level, plainPos, null);
        helper.assertFalse(plainDrops.isEmpty(), "Plain anchor drops itself");
        helper.assertTrue(plainDrops.get(0).get(DataComponentRegistry.ANCHOR_ICON.get()) == null,
                "Default anchor icon is omitted so plain anchors stack");
        helper.assertTrue(ItemStack.isSameItemSameComponents(plainDrops.get(0),
                new ItemStack(ItemRegistry.TRAVEL_ANCHOR.get())),
                "Dropped plain anchor stacks with a crafted anchor");

        // Named & iconed anchor keeps both on drop and restores both when placed
        BlockPos customRel = new BlockPos(4, 2, 2);
        helper.setBlock(customRel, BlockRegistry.TRAVEL_ANCHOR.get().defaultBlockState());
        BlockPos customPos = helper.absolutePos(customRel);
        anchors.add(customPos);
        data.updateAnchor(level, customPos, "Deep Mine", "mine");
        List<ItemStack> customDrops = Block.getDrops(level.getBlockState(customPos), level, customPos, null);
        helper.assertFalse(customDrops.isEmpty(), "Custom anchor drops itself");
        ItemStack dropped = customDrops.get(0);
        Component droppedName = dropped.get(DataComponents.CUSTOM_NAME);
        helper.assertTrue(droppedName != null && "Deep Mine".equals(droppedName.getString()),
                "Dropped anchor keeps custom name");
        helper.assertValueEqual("mine", dropped.get(DataComponentRegistry.ANCHOR_ICON.get()),
                "Dropped anchor keeps custom icon");

        // Re-place the dropped item
        BlockPos supportRel = new BlockPos(6, 1, 2);
        BlockPos targetRel = new BlockPos(6, 2, 2);
        helper.setBlock(supportRel, Blocks.STONE.defaultBlockState());
        ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 2));
        player.setItemInHand(InteractionHand.MAIN_HAND, dropped);
        BlockPos supportAbs = helper.absolutePos(supportRel);
        BlockHitResult placeHit = new BlockHitResult(Vec3.atCenterOf(supportAbs).add(0, 0.5, 0),
                Direction.UP, supportAbs, false);
        InteractionResult placed = dropped.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, placeHit));
        BlockPos targetAbs = helper.absolutePos(targetRel);
        anchors.add(targetAbs);
        helper.assertValueEqual(InteractionResult.SUCCESS, placed, "Re-placing dropped anchor succeeds");
        helper.assertValueEqual("Deep Mine", data.customName(targetAbs), "Re-placed anchor restores name");
        helper.assertValueEqual("mine", data.icon(targetAbs), "Re-placed anchor restores icon");
        helper.succeed();
    }

    public static void openingPriority(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<BlockPos> anchors = new ArrayList<>();
        List<BlockPos> placedBlocks = new ArrayList<>();
        registerCleanup(helper, level, anchors, placedBlocks);

        BlockPos anchorRel = new BlockPos(3, 2, 2);
        helper.setBlock(anchorRel, BlockRegistry.TRAVEL_ANCHOR.get().defaultBlockState());
        BlockPos anchorPos = helper.absolutePos(anchorRel);
        anchors.add(anchorPos);

        BlockPos stoneRel = new BlockPos(5, 2, 2);
        helper.setBlock(stoneRel, Blocks.STONE.defaultBlockState());
        BlockPos stonePos = helper.absolutePos(stoneRel);
        placedBlocks.add(stonePos);

        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        BlockHitResult anchorHit = new BlockHitResult(Vec3.atCenterOf(anchorPos), Direction.UP, anchorPos, false);
        BlockHitResult stoneHit = new BlockHitResult(Vec3.atCenterOf(stonePos), Direction.UP, stonePos, false);

        // Stylus with Passage Solar directly clicking the anchor: block use is NOT suppressed (menu opens).
        ItemStack passageStylus = passageStylus(StylusCollet.BRASS, StylusShaft.SUN_BRASS, 500, 500);
        player.setItemInHand(InteractionHand.MAIN_HAND, passageStylus);
        player.setShiftKeyDown(false);
        PlayerInteractEvent.RightClickBlock onAnchorPassage = new PlayerInteractEvent.RightClickBlock(
                player, InteractionHand.MAIN_HAND, anchorPos, anchorHit);
        CastingStylusEvents.onRightClickBlock(onAnchorPassage);
        helper.assertTrue(onAnchorPassage.getUseBlock() != TriState.FALSE,
                "Passage Solar clicking the anchor itself allows the edit menu to open");

        // Stylus with Passage Solar clicking another block (aimed elsewhere): block use IS suppressed (casts Passage).
        PlayerInteractEvent.RightClickBlock onStonePassage = new PlayerInteractEvent.RightClickBlock(
                player, InteractionHand.MAIN_HAND, stonePos, stoneHit);
        CastingStylusEvents.onRightClickBlock(onStonePassage);
        helper.assertValueEqual(TriState.FALSE, onStonePassage.getUseBlock(),
                "Passage Solar aimed elsewhere suppresses block use to cast Passage");

        // Stylus with Warding Lunar clicking the anchor: block use IS suppressed (seals the anchor).
        ItemStack wardingStylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.setActiveLens(wardingStylus, StylusLensKind.WARDING);
        CastingStylusData.setActiveMode(wardingStylus, StylusLightMode.LUNAR);
        player.setItemInHand(InteractionHand.MAIN_HAND, wardingStylus);
        PlayerInteractEvent.RightClickBlock onAnchorWard = new PlayerInteractEvent.RightClickBlock(
                player, InteractionHand.MAIN_HAND, anchorPos, anchorHit);
        CastingStylusEvents.onRightClickBlock(onAnchorWard);
        helper.assertValueEqual(TriState.FALSE, onAnchorWard.getUseBlock(),
                "Warding Lunar on the anchor suppresses block use so it can seal the anchor");

        // Sneaking on the anchor with Passage Solar: block use IS suppressed (Shift+Right-Click list / placing).
        player.setItemInHand(InteractionHand.MAIN_HAND, passageStylus);
        player.setShiftKeyDown(true);
        PlayerInteractEvent.RightClickBlock sneakOnAnchor = new PlayerInteractEvent.RightClickBlock(
                player, InteractionHand.MAIN_HAND, anchorPos, anchorHit);
        CastingStylusEvents.onRightClickBlock(sneakOnAnchor);
        helper.assertValueEqual(TriState.FALSE, sneakOnAnchor.getUseBlock(),
                "Sneaking on the anchor suppresses block use");

        // Sneaking useWithoutItem returns PASS so placing blocks against the anchor works.
        InteractionResult sneakUse = level.getBlockState(anchorPos).useWithoutItem(level, player, anchorHit);
        helper.assertValueEqual(InteractionResult.PASS, sneakUse,
                "Sneaking right-click on the anchor passes so blocks can be placed against it");
        player.setShiftKeyDown(false);

        // Plain empty-hand click on the anchor being stood on is NOT hijacked for standalone teleport.
        BlockPos otherRel = new BlockPos(8, 2, 2);
        helper.setBlock(otherRel, BlockRegistry.TRAVEL_ANCHOR.get().defaultBlockState());
        BlockPos otherPos = helper.absolutePos(otherRel);
        anchors.add(otherPos);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        standOnAnchor(helper, player, anchorRel);
        face(player, PassageAnchors.center(otherPos));
        PlayerInteractEvent.RightClickBlock clickSelfAnchor = new PlayerInteractEvent.RightClickBlock(
                player, InteractionHand.MAIN_HAND, anchorPos, anchorHit);
        PassageAnchorEvents.onRightClickBlock(clickSelfAnchor);
        helper.assertFalse(clickSelfAnchor.isCanceled(),
                "Empty-hand click directly on the anchor is not hijacked for standalone teleport");
        helper.assertTrue(player.position().distanceTo(PassageAnchors.standingCenter(anchorPos)) < 0.05,
                "Clicking the anchor leaves the player standing on it");
        helper.succeed();
    }

    public static void colorCodecAndValidation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PassageAnchorData data = PassageAnchorData.of(level);
        List<BlockPos> anchors = new ArrayList<>();
        List<BlockPos> placedBlocks = new ArrayList<>();
        registerCleanup(helper, level, anchors, placedBlocks);

        // JSON codec round-trip with colour, legacy without colour, and out-of-range colour fallback.
        BlockPos posWithColor = new BlockPos(1, 64, 2);
        BlockPos posLegacy = new BlockPos(3, 64, 4);
        BlockPos posBadColor = new BlockPos(5, 64, 6);
        int customColor = 0x33AAFF;

        JsonObject root = new JsonObject();
        JsonArray arr = new JsonArray();

        JsonObject withColor = new JsonObject();
        JsonArray coordsA = new JsonArray();
        coordsA.add(posWithColor.getX());
        coordsA.add(posWithColor.getY());
        coordsA.add(posWithColor.getZ());
        withColor.add("pos", coordsA);
        withColor.addProperty("name", "Azure");
        withColor.addProperty("icon", "water");
        withColor.addProperty("color", customColor);
        arr.add(withColor);

        JsonObject legacy = new JsonObject();
        JsonArray coordsB = new JsonArray();
        coordsB.add(posLegacy.getX());
        coordsB.add(posLegacy.getY());
        coordsB.add(posLegacy.getZ());
        legacy.add("pos", coordsB);
        legacy.addProperty("name", "Old Anchor");
        legacy.addProperty("icon", "home");
        arr.add(legacy);

        JsonObject bad = new JsonObject();
        JsonArray coordsC = new JsonArray();
        coordsC.add(posBadColor.getX());
        coordsC.add(posBadColor.getY());
        coordsC.add(posBadColor.getZ());
        bad.add("pos", coordsC);
        bad.addProperty("name", "Out Of Range");
        bad.addProperty("color", 0x1FFFFFF);
        arr.add(bad);

        root.add("anchors", arr);

        PassageAnchorData decoded = PassageAnchorData.CODEC.parse(JsonOps.INSTANCE, root)
                .getOrThrow(msg -> new AssertionError("Failed to decode PassageAnchorData: " + msg));
        helper.assertValueEqual(customColor, decoded.color(posWithColor), "Anchor colour round-trips from JSON");
        helper.assertValueEqual(PassageAnchorColor.DEFAULT, decoded.color(posLegacy),
                "Legacy anchor without colour defaults to Solar colour");
        helper.assertValueEqual(PassageAnchorColor.DEFAULT, decoded.color(posBadColor),
                "Out-of-range colour falls back to default");

        var reencoded = PassageAnchorData.CODEC.encodeStart(JsonOps.INSTANCE, decoded)
                .getOrThrow(msg -> new AssertionError("Failed to encode PassageAnchorData: " + msg));
        PassageAnchorData roundTripped = PassageAnchorData.CODEC.parse(JsonOps.INSTANCE, reencoded)
                .getOrThrow(msg -> new AssertionError("Failed to re-decode PassageAnchorData: " + msg));
        helper.assertValueEqual(customColor, roundTripped.color(posWithColor), "Colour survives save/load round-trip");

        // Network stream codecs carry colour.
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        PassageAnchorData.AnchorEntry entry = new PassageAnchorData.AnchorEntry(posWithColor, "Azure", "water", customColor);
        MessageSyncPassageAnchors.STREAM_CODEC.encode(buf, MessageSyncPassageAnchors.of(List.of(entry)));
        helper.assertValueEqual(customColor, MessageSyncPassageAnchors.STREAM_CODEC.decode(buf).entries().get(0).color(),
                "Full sync carries colour");
        MessagePassageAnchorDelta.STREAM_CODEC.encode(buf,
                MessagePassageAnchorDelta.of(MessagePassageAnchorDelta.Op.RENAME, entry));
        helper.assertValueEqual(customColor, MessagePassageAnchorDelta.STREAM_CODEC.decode(buf).entry().color(),
                "Delta carries colour");
        MessageUpdatePassageAnchor.STREAM_CODEC.encode(buf,
                new MessageUpdatePassageAnchor(posWithColor, "Azure", "water", customColor));
        helper.assertValueEqual(customColor, MessageUpdatePassageAnchor.STREAM_CODEC.decode(buf).color(),
                "Update packet carries colour");
        buf.release();

        // Server validation accepts valid RGB, rejects negative and > 0xFFFFFF, respects permissions and reach.
        BlockPos anchorRel = new BlockPos(3, 2, 2);
        helper.setBlock(anchorRel, BlockRegistry.TRAVEL_ANCHOR.get().defaultBlockState());
        BlockPos anchorPos = helper.absolutePos(anchorRel);
        anchors.add(anchorPos);
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));

        helper.assertValueEqual(PassageAnchorEvents.UpdateResult.ACCEPTED,
                PassageAnchorEvents.applyUpdate(player, anchorPos, "Cobalt", "portal", customColor),
                "Valid colour update is accepted");
        helper.assertValueEqual(customColor, data.color(anchorPos), "Valid colour is stored");

        helper.assertValueEqual(PassageAnchorEvents.UpdateResult.INVALID_COLOR,
                PassageAnchorEvents.applyUpdate(player, anchorPos, "Bad", "portal", -1),
                "Negative colour is rejected");
        helper.assertValueEqual(PassageAnchorEvents.UpdateResult.INVALID_COLOR,
                PassageAnchorEvents.applyUpdate(player, anchorPos, "Bad", "portal", 0x1000000),
                "Colour above 0xFFFFFF is rejected");
        helper.assertValueEqual(customColor, data.color(anchorPos), "Rejected colour leaves stored colour unchanged");

        player.getAbilities().mayBuild = false;
        helper.assertValueEqual(PassageAnchorEvents.UpdateResult.NO_PERMISSION,
                PassageAnchorEvents.applyUpdate(player, anchorPos, "Denied", "portal", 0xFF0000),
                "Colour update without build permission is rejected");
        player.getAbilities().mayBuild = true;
        helper.assertValueEqual(customColor, data.color(anchorPos), "Denied update leaves stored colour unchanged");

        player.setPos(anchorPos.getX() + 20.0, anchorPos.getY(), anchorPos.getZ());
        helper.assertValueEqual(PassageAnchorEvents.UpdateResult.OUT_OF_RANGE,
                PassageAnchorEvents.applyUpdate(player, anchorPos, "Far", "portal", 0xFF0000),
                "Out-of-range colour update is rejected");
        player.setPos(anchorPos.getX() - 0.5, anchorPos.getY(), anchorPos.getZ() + 0.5);

        // Plain anchor drop omits ANCHOR_COLOR; coloured anchor keeps it and restores it when re-placed.
        BlockPos plainRel = new BlockPos(5, 2, 2);
        helper.setBlock(plainRel, BlockRegistry.TRAVEL_ANCHOR.get().defaultBlockState());
        BlockPos plainPos = helper.absolutePos(plainRel);
        anchors.add(plainPos);
        List<ItemStack> plainDrops = Block.getDrops(level.getBlockState(plainPos), level, plainPos, null);
        helper.assertTrue(plainDrops.get(0).get(DataComponentRegistry.ANCHOR_COLOR.get()) == null,
                "Default anchor colour is omitted on drop so plain anchors stack");

        List<ItemStack> customDrops = Block.getDrops(level.getBlockState(anchorPos), level, anchorPos, null);
        ItemStack dropped = customDrops.get(0);
        helper.assertValueEqual(customColor, dropped.get(DataComponentRegistry.ANCHOR_COLOR.get()),
                "Dropped anchor keeps custom colour");

        BlockPos supportRel = new BlockPos(7, 1, 2);
        BlockPos targetRel = new BlockPos(7, 2, 2);
        helper.setBlock(supportRel, Blocks.STONE.defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, dropped);
        BlockPos supportAbs = helper.absolutePos(supportRel);
        BlockHitResult placeHit = new BlockHitResult(Vec3.atCenterOf(supportAbs).add(0, 0.5, 0),
                Direction.UP, supportAbs, false);
        InteractionResult placed = dropped.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, placeHit));
        BlockPos targetAbs = helper.absolutePos(targetRel);
        anchors.add(targetAbs);
        helper.assertValueEqual(InteractionResult.SUCCESS, placed, "Re-placing coloured anchor succeeds");
        helper.assertValueEqual(customColor, data.color(targetAbs), "Re-placed anchor restores colour");
        helper.succeed();
    }

    public static void colorHexParsing(GameTestHelper helper) {
        helper.assertValueEqual(0xFF00AA, PassageAnchorColor.parseHex("#FF00AA").orElse(-1), "Uppercase with hash parses");
        helper.assertValueEqual(0xFF00AA, PassageAnchorColor.parseHex("ff00aa").orElse(-1), "Lowercase without hash parses");
        helper.assertValueEqual(0x0A1B2C, PassageAnchorColor.parseHex("  #0a1B2c  ").orElse(-1), "Mixed case with whitespace parses");
        helper.assertValueEqual(0x000000, PassageAnchorColor.parseHex("#000000").orElse(-1), "Black parses");
        helper.assertValueEqual(0xFFFFFF, PassageAnchorColor.parseHex("FFFFFF").orElse(-1), "White parses");

        helper.assertTrue(PassageAnchorColor.parseHex(null).isEmpty(), "Null hex is invalid");
        helper.assertTrue(PassageAnchorColor.parseHex("").isEmpty(), "Empty hex is invalid");
        helper.assertTrue(PassageAnchorColor.parseHex("#FFF").isEmpty(), "Short hex is invalid");
        helper.assertTrue(PassageAnchorColor.parseHex("#FF00AAFF").isEmpty(), "8-digit RGBA hex is invalid");
        helper.assertTrue(PassageAnchorColor.parseHex("##FF00AA").isEmpty(), "Double hash is invalid");
        helper.assertTrue(PassageAnchorColor.parseHex("#GGGGGG").isEmpty(), "Non-hex characters are invalid");

        helper.assertValueEqual("#0A1B2C", PassageAnchorColor.formatHex(0x0A1B2C), "formatHex zero-pads uppercase #RRGGBB");

        for (DyeColor dye : DyeColor.values()) {
            int rgb = PassageAnchorColor.ofDye(dye);
            helper.assertTrue(PassageAnchorColor.isValid(rgb), "Dye colour is valid 24-bit RGB: " + dye.getName());
            helper.assertValueEqual(rgb, PassageAnchorColor.parseHex(PassageAnchorColor.formatHex(rgb)).orElse(-1),
                    "Dye colour round-trips through hex format: " + dye.getName());
            helper.assertValueEqual(dye, PassageAnchorColor.matchingDye(rgb),
                    "matchingDye finds dye: " + dye.getName());
        }
        helper.succeed();
    }

    public static void editLayoutGeometry(GameTestHelper helper) {
        Box panel = PassageAnchorEditLayout.panel();
        Box inner = PassageAnchorEditLayout.innerArea();
        helper.assertTrue(panel.width() <= 320 && panel.height() <= 240,
                "Edit screen fits inside 320x240 scaled resolution");

        List<Box> sections = PassageAnchorEditLayout.sections();
        for (int i = 0; i < sections.size(); i++) {
            Box a = sections.get(i);
            helper.assertTrue(inner.contains(a), "Section " + i + " fits inside the panel inner area: " + a);
            for (int j = i + 1; j < sections.size(); j++) {
                Box b = sections.get(j);
                helper.assertFalse(a.overlaps(b), "Section " + i + " does not overlap section " + j);
            }
        }

        // Title is centred horizontally inside the panel.
        Box title = PassageAnchorEditLayout.titleBand();
        int leftMargin = title.x();
        int rightMargin = panel.width() - title.right();
        helper.assertValueEqual(leftMargin, rightMargin, "Title cartouche is horizontally centred");

        // All 24 icon cells fit inside the grid inset and do not overlap.
        Box gridInset = PassageAnchorEditLayout.iconGridInset();
        int iconCount = PassageAnchorIcon.values().length;
        for (int i = 0; i < iconCount; i++) {
            Box a = PassageAnchorEditLayout.iconCell(i);
            helper.assertTrue(gridInset.contains(a), "Icon cell " + i + " fits inside icon grid inset");
            for (int j = i + 1; j < iconCount; j++) {
                helper.assertFalse(a.overlaps(PassageAnchorEditLayout.iconCell(j)),
                        "Icon cell " + i + " does not overlap icon cell " + j);
            }
        }

        // Colour controls fit inside colour inset and do not overlap each other or dye swatches.
        Box colorInset = PassageAnchorEditLayout.colorInset();
        List<Box> controls = PassageAnchorEditLayout.colorControls();
        for (int i = 0; i < controls.size(); i++) {
            Box a = controls.get(i);
            helper.assertTrue(colorInset.contains(a), "Colour control " + i + " fits inside colour inset");
            for (int j = i + 1; j < controls.size(); j++) {
                helper.assertFalse(a.overlaps(controls.get(j)),
                        "Colour control " + i + " does not overlap colour control " + j);
            }
        }

        int dyeCount = DyeColor.values().length;
        for (int i = 0; i < dyeCount; i++) {
            Box swatch = PassageAnchorEditLayout.dyeSwatch(i);
            helper.assertTrue(colorInset.contains(swatch), "Dye swatch " + i + " fits inside colour inset");
            for (Box control : controls) {
                helper.assertFalse(swatch.overlaps(control), "Dye swatch " + i + " does not overlap colour control");
            }
            for (int j = i + 1; j < dyeCount; j++) {
                helper.assertFalse(swatch.overlaps(PassageAnchorEditLayout.dyeSwatch(j)),
                        "Dye swatch " + i + " does not overlap dye swatch " + j);
            }
        }
        helper.succeed();
    }

    public static void elevatorUpDownNearestAndOffset(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<BlockPos> anchors = new ArrayList<>();
        List<BlockPos> placedBlocks = new ArrayList<>();
        registerCleanup(helper, level, anchors, placedBlocks);

        BlockPos bottomRel = new BlockPos(3, 2, 3);
        BlockPos middleRel = new BlockPos(3, 7, 3);
        BlockPos topRel = new BlockPos(3, 12, 3);
        BlockPos offsetXRel = new BlockPos(4, 5, 3);
        BlockPos offsetZRel = new BlockPos(3, 6, 4);
        for (BlockPos rel : List.of(bottomRel, middleRel, topRel, offsetXRel, offsetZRel)) {
            helper.setBlock(rel, BlockRegistry.TRAVEL_ANCHOR.get().defaultBlockState());
            BlockPos abs = helper.absolutePos(rel);
            anchors.add(abs);
            placedBlocks.add(abs);
        }

        BlockPos bottom = helper.absolutePos(bottomRel);
        BlockPos middle = helper.absolutePos(middleRel);
        BlockPos top = helper.absolutePos(topRel);

        // Player holds a stylus with Solar light to confirm zero cost and no aiming required.
        ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
        ItemStack stylus = passageStylus(StylusCollet.BRASS, StylusShaft.SUN_BRASS, 300, 300);
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        player.setYRot(0.0F);
        player.setXRot(0.0F);
        standOnAnchor(helper, player, bottomRel);
        PassageTeleport.clearPlayer(player.getUUID());

        // Packet codec round-trip.
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        MessagePassageAnchorElevator.STREAM_CODEC.encode(buf, new MessagePassageAnchorElevator(true));
        helper.assertTrue(MessagePassageAnchorElevator.STREAM_CODEC.decode(buf).up(), "Elevator packet up=true round-trips");
        MessagePassageAnchorElevator.STREAM_CODEC.encode(buf, new MessagePassageAnchorElevator(false));
        helper.assertFalse(MessagePassageAnchorElevator.STREAM_CODEC.decode(buf).up(), "Elevator packet up=false round-trips");
        buf.release();

        // Up from bottom picks middle (nearest straight above), ignoring offsetX and offsetZ anchors.
        PassageTeleport.Result firstUp = PassageTeleport.teleportElevator(player, true);
        helper.assertTrue(firstUp.success(), "Elevator up from bottom succeeds");
        helper.assertValueEqual(0, firstUp.cost(), "Elevator costs zero light");
        helper.assertValueEqual(300, CastingStylusData.solarLight(stylus), "Held stylus keeps all Solar light");
        helper.assertTrue(player.position().distanceTo(PassageAnchors.standingCenter(middle)) < 0.05,
                "Elevator up lands on nearest same-X/Z anchor (middle), ignoring offset anchors");

        // Repeat protection: immediate second transfer is rejected by cooldown.
        PassageTeleport.Result repeat = PassageTeleport.teleportElevator(player, true);
        helper.assertValueEqual(PassageTeleport.Failure.COOLDOWN, repeat.failure(),
                "Immediate repeat elevator transfer is blocked by cooldown");

        // Next up goes to top.
        PassageTeleport.clearCooldown(player.getUUID());
        PassageTeleport.Result secondUp = PassageTeleport.teleportElevator(player, true);
        helper.assertTrue(secondUp.success(), "Elevator up from middle succeeds");
        helper.assertTrue(player.position().distanceTo(PassageAnchors.standingCenter(top)) < 0.05,
                "Elevator up from middle lands on top");

        // No anchor above top -> fails with NO_TARGET and player stays put.
        PassageTeleport.clearCooldown(player.getUUID());
        PassageTeleport.Result noAbove = PassageTeleport.teleportElevator(player, true);
        helper.assertValueEqual(PassageTeleport.Failure.NO_TARGET, noAbove.failure(),
                "Elevator up from top anchor has no target");
        helper.assertTrue(player.position().distanceTo(PassageAnchors.standingCenter(top)) < 0.05,
                "Player stays on top anchor when no target above");

        // Down from top lands on middle, then down again lands on bottom.
        PassageTeleport.clearCooldown(player.getUUID());
        PassageTeleport.Result firstDown = PassageTeleport.teleportElevator(player, false);
        helper.assertTrue(firstDown.success(), "Elevator down from top succeeds");
        helper.assertValueEqual(0, firstDown.cost(), "Elevator down costs zero light");
        helper.assertTrue(player.position().distanceTo(PassageAnchors.standingCenter(middle)) < 0.05,
                "Elevator down from top lands on middle");

        PassageTeleport.clearCooldown(player.getUUID());
        PassageTeleport.Result secondDown = PassageTeleport.teleportElevator(player, false);
        helper.assertTrue(secondDown.success(), "Elevator down from middle succeeds");
        helper.assertTrue(player.position().distanceTo(PassageAnchors.standingCenter(bottom)) < 0.05,
                "Elevator down from middle lands on bottom");

        // Packet handler runs the same validated elevator logic.
        PassageTeleport.clearCooldown(player.getUUID());
        new MessagePassageAnchorElevator(true).onServerReceived(level.getServer(), player);
        helper.assertTrue(player.position().distanceTo(PassageAnchors.standingCenter(middle)) < 0.05,
                "Elevator packet moves player to middle");

        helper.succeed();
    }

    public static void elevatorBlockedSealedRangeAndEligibility(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<BlockPos> anchors = new ArrayList<>();
        List<BlockPos> placedBlocks = new ArrayList<>();
        registerCleanup(helper, level, anchors, placedBlocks);
        WardedBlocksData wards = WardedBlocksData.of(level);

        BlockPos baseRel = new BlockPos(5, 2, 5);
        BlockPos blockedRel = new BlockPos(5, 7, 5);
        BlockPos clearRel = new BlockPos(5, 12, 5);
        BlockPos base = helper.absolutePos(baseRel);
        BlockPos blocked = helper.absolutePos(blockedRel);
        BlockPos clear = helper.absolutePos(clearRel);
        BlockPos tooFar = clear.above((int) PassageTeleport.STANDALONE_DIRECT_RANGE + 5);

        for (BlockPos abs : List.of(base, blocked, clear, tooFar)) {
            level.setBlock(abs, BlockRegistry.TRAVEL_ANCHOR.get().defaultBlockState(), 3);
            anchors.add(abs);
            placedBlocks.add(abs);
        }
        level.setBlock(blocked.above(), Blocks.STONE.defaultBlockState(), 3);
        placedBlocks.add(blocked.above());

        MockPlayers.onTestEnd(helper, () -> wards.unward(level, clear));

        ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        PassageTeleport.clearPlayer(player.getUUID());

        // Not standing on an anchor -> rejected.
        PassageTeleport.Result notStanding = PassageTeleport.teleportElevator(player, true);
        helper.assertValueEqual(PassageTeleport.Failure.NO_TARGET, notStanding.failure(),
                "Elevator fails when not standing on an anchor");

        // Blocked nearest anchor is skipped and the next clear anchor is chosen.
        standOnAnchor(helper, player, baseRel);
        PassageTeleport.Result skipBlocked = PassageTeleport.teleportElevator(player, true);
        helper.assertTrue(skipBlocked.success(), "Elevator skips blocked anchor to reach clear anchor above");
        helper.assertTrue(player.position().distanceTo(PassageAnchors.standingCenter(clear)) < 0.05,
                "Elevator lands on clear anchor above blocked one");

        // Sealed (warded) target matches existing PassageTeleport behaviour (sealing protects the block from
        // breaking/editing, not teleporting).
        wards.ward(level, clear, player.getUUID());
        PassageTeleport.clearCooldown(player.getUUID());
        standOnAnchor(helper, player, baseRel);
        PassageTeleport.Result toSealed = PassageTeleport.teleportElevator(player, true);
        helper.assertTrue(toSealed.success(), "Sealed anchor remains reachable by elevator, matching normal travel rules");
        helper.assertTrue(player.position().distanceTo(PassageAnchors.standingCenter(clear)) < 0.05,
                "Elevator lands on sealed anchor");

        // Too far target beyond STANDALONE_DIRECT_RANGE is ignored.
        PassageTeleport.clearCooldown(player.getUUID());
        PassageTeleport.Result outOfRange = PassageTeleport.teleportElevator(player, true);
        helper.assertValueEqual(PassageTeleport.Failure.NO_TARGET, outOfRange.failure(),
                "Elevator ignores anchor beyond standalone direct range");

        // Spectator and creative flying cannot trigger elevator travel.
        ServerPlayer spectator = playerAt(helper, new BlockPos(1, 2, 1), GameType.SPECTATOR);
        standOnAnchor(helper, spectator, baseRel);
        PassageTeleport.clearPlayer(spectator.getUUID());
        helper.assertFalse(PassageTeleport.canUseElevator(spectator), "Spectator cannot use elevator");
        helper.assertValueEqual(PassageTeleport.Failure.NO_TARGET, PassageTeleport.teleportElevator(spectator, true).failure(),
                "Spectator elevator request is rejected");

        ServerPlayer flying = playerAt(helper, new BlockPos(1, 2, 1), GameType.CREATIVE);
        flying.getAbilities().flying = true;
        standOnAnchor(helper, flying, baseRel);
        PassageTeleport.clearPlayer(flying.getUUID());
        helper.assertFalse(PassageTeleport.canUseElevator(flying), "Creative flying player cannot use elevator");
        helper.assertValueEqual(PassageTeleport.Failure.NO_TARGET, PassageTeleport.teleportElevator(flying, true).failure(),
                "Creative flying elevator request is rejected");

        helper.succeed();
    }
}
