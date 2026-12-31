// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionCapacity;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.decor.SlatePillarBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.AstrolabeRingBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.ScribalOrreryBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.WaterClockBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.WaterClockBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Span;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Game tests of the clay slate library: the scribal orrery, its water clocks and astrolabe rings, the cached scan updates, the clock tracking,
 * assignment, progress, draining, darkening and reload, surviving orders after losing a clock, golem count independence and the decorative
 * shapes.
 */
public final class ScribalOrreryGameTests {

    private static final BlockPos ORRERY_POS = new BlockPos(4, 2, 4);

    private ScribalOrreryGameTests() {
    }

    private static void assertBounds(GameTestHelper helper, VoxelShape shape, double minX, double minY, double minZ, double maxX, double maxY,
                                     double maxZ, String what) {
        var box = shape.bounds();
        helper.assertTrue(Math.abs(box.minX - minX / 16.0) < 1.0E-6 && Math.abs(box.minY - minY / 16.0) < 1.0E-6
                        && Math.abs(box.minZ - minZ / 16.0) < 1.0E-6 && Math.abs(box.maxX - maxX / 16.0) < 1.0E-6
                        && Math.abs(box.maxY - maxY / 16.0) < 1.0E-6 && Math.abs(box.maxZ - maxZ / 16.0) < 1.0E-6,
                what + " bounds should be " + minX + "," + minY + "," + minZ + "-" + maxX + "," + maxY + "," + maxZ + ", got " + box);
    }

    private static WaterClockBlockEntity clockAt(GameTestHelper helper, BlockPos relative) {
        return (WaterClockBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(relative));
    }

    private static void linkSecondArchive(GameTestHelper helper, ProductionStartGameTests.Scene scene, BlockPos relative) {
        WorkshopBuiltPartsGameTests.placeArchiveWall(helper, relative);
        helper.assertTrue(WorkshopBoards.togglePart(scene.player(), scene.level(), scene.board(), helper.absolutePos(relative),
                scene.golem()) == WorkshopBoards.PartResult.LINKED, "The second archive links");
    }

    /**
     * The scribal orrery has its block entity, turns with its facing and has the specified low, square shape.
     */
    public static void scribalOrreryHasBlockEntityAndShape(GameTestHelper helper) {
        helper.setBlock(ORRERY_POS, BlockRegistry.SCRIBAL_ORRERY.get());
        BlockPos pos = helper.absolutePos(ORRERY_POS);
        helper.assertTrue(helper.getLevel().getBlockEntity(pos) instanceof ScribalOrreryBlockEntity, "The orrery has its block entity");
        helper.setBlock(ORRERY_POS, BlockRegistry.SCRIBAL_ORRERY.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        VoxelShape north = helper.getBlockState(ORRERY_POS).getShape(helper.getLevel(), pos);
        assertBounds(helper, north, 0, 0, 0, 16, 6, 16, "Orrery north");
        helper.setBlock(ORRERY_POS, BlockRegistry.SCRIBAL_ORRERY.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        helper.assertTrue(helper.getBlockState(ORRERY_POS).getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.EAST,
                "The orrery keeps its facing");
        helper.succeed();
    }

    /**
     * The water clock and ring have their block entities, exact shapes and turn with their facing. The clock has collision while the ring's
     * outline is the ring and it does not collide. The ring floats in mid-air, and losing the floor under a clock does not break it.
     */
    public static void clockAndRingShapesAndStanding(GameTestHelper helper) {
        BlockPos clockPos = helper.absolutePos(ORRERY_POS);
        helper.setBlock(ORRERY_POS, BlockRegistry.WATER_CLOCK.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        helper.assertTrue(helper.getLevel().getBlockEntity(clockPos) instanceof WaterClockBlockEntity, "The water clock has its block entity");
        assertBounds(helper, helper.getBlockState(ORRERY_POS).getShape(helper.getLevel(), clockPos), 1, 0, 0, 15, 16.75, 16,
                "Water clock north");
        helper.setBlock(ORRERY_POS, BlockRegistry.WATER_CLOCK.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        assertBounds(helper, helper.getBlockState(ORRERY_POS).getShape(helper.getLevel(), clockPos), 0, 0, 1, 16, 16.75, 15,
                "Water clock east");

        BlockPos ringPos = helper.absolutePos(ORRERY_POS.offset(2, 0, 0));
        helper.setBlock(ORRERY_POS.offset(2, 0, 0), BlockRegistry.ASTROLABE_RING.get());
        helper.assertTrue(helper.getLevel().getBlockEntity(ringPos) instanceof AstrolabeRingBlockEntity, "The ring has its block entity");
        assertBounds(helper, helper.getBlockState(ORRERY_POS.offset(2, 0, 0)).getShape(helper.getLevel(), ringPos),
                1.5, 1.5, 1.5, 14.5, 15.5, 14.5, "Ring outline");
        helper.assertTrue(helper.getBlockState(ORRERY_POS.offset(2, 0, 0)).getCollisionShape(helper.getLevel(), ringPos).isEmpty(),
                "The ring has no collision");

        // The ring hangs in the air. A clock stands on a floor, and removing that floor later leaves it intact.
        BlockPos floating = new BlockPos(10, 4, 10);
        helper.setBlock(floating.offset(0, 0, 2), BlockRegistry.ASTROLABE_RING.get());
        helper.setBlock(floating.offset(-1, 0, 0), Blocks.STONE);
        helper.setBlock(floating, BlockRegistry.WATER_CLOCK.get());
        helper.setBlock(floating.offset(-1, 0, 0), Blocks.AIR);
        helper.runAfterDelay(10, () -> {
            helper.assertBlockPresent(BlockRegistry.WATER_CLOCK.get(), floating);
            helper.assertBlockPresent(BlockRegistry.ASTROLABE_RING.get(), floating.offset(0, 0, 2));
            helper.succeed();
        });
    }

    /**
     * A normal save and load of the orrery block entity keeps the block entity and its scan works again.
     */
    public static void orrerySavesAndLoadsBlockEntity(GameTestHelper helper) {
        helper.setBlock(ORRERY_POS, BlockRegistry.SCRIBAL_ORRERY.get());
        ProductionStartGameTests.placeClock(helper, ORRERY_POS.offset(2, 0, 0));
        BlockPos pos = helper.absolutePos(ORRERY_POS);
        ScribalOrreryBlockEntity orrery = (ScribalOrreryBlockEntity) helper.getLevel().getBlockEntity(pos);
        orrery.refreshNow(helper.getLevel());
        helper.assertTrue(orrery.scan(helper.getLevel()).clocks() == 1, "The placed water clock is in the scan");

        CompoundTag saved = orrery.saveWithFullMetadata(helper.getLevel().registryAccess());
        BlockEntity loaded = BlockEntity.loadStatic(pos, orrery.getBlockState(), saved, helper.getLevel().registryAccess());
        helper.assertTrue(loaded instanceof ScribalOrreryBlockEntity copy, "The orrery block entity loads from its saved form");
        helper.assertTrue(((ScribalOrreryBlockEntity) loaded).scan(helper.getLevel()).clocks() == 1,
                "The loaded orrery scans the water clock again");
        helper.succeed();
    }

    /**
     * A water clock placed or removed around a linked orrery refreshes the scan at once without waiting for the once-a-second scan.
     */
    public static void clockPlacedAndRemovedUpdatesOrreryAtOnce(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkDesk(helper, scene, ProductionStartGameTests.deskPos(0));
        ServerLevel level = scene.level();
        BlockPos orrery = helper.absolutePos(ProductionStartGameTests.deskPos(0));
        helper.assertTrue(ProductionCapacity.of(level, scene.workshop()).places() == 1, "The orrery alone allows one order");

        BlockPos clockRel = ProductionStartGameTests.deskPos(0).offset(2, 0, 0);
        ProductionStartGameTests.placeClock(helper, clockRel);
        helper.assertTrue(ProductionCapacity.of(level, scene.workshop()).places() == 2,
                "The water clock counts as soon as it is placed");
        helper.assertTrue(((ScribalOrreryBlockEntity) level.getBlockEntity(orrery)).scan(level).clocks() == 1,
                "The orrery's cached scan sees the placed water clock at once");

        helper.setBlock(clockRel, Blocks.AIR);
        helper.assertTrue(ProductionCapacity.of(level, scene.workshop()).places() == 1,
                "The water clock stops counting as soon as it is removed");
        helper.assertTrue(((ScribalOrreryBlockEntity) level.getBlockEntity(orrery)).scan(level).clocks() == 0,
                "The orrery's cached scan sees the removed water clock at once");

        BlockPos ringRel = ProductionStartGameTests.deskPos(0).offset(0, 0, 2);
        ProductionStartGameTests.placeRing(helper, ringRel);
        ScribalOrreryBlockEntity orreryEntity = (ScribalOrreryBlockEntity) level.getBlockEntity(orrery);
        helper.assertTrue(orreryEntity.scan(level).rings() == 1, "The cached scan sees the placed ring at once");
        BlockPos ring = helper.absolutePos(ringRel);
        AstrolabeRingBlockEntity ringEntity = (AstrolabeRingBlockEntity) level.getBlockEntity(ring);
        helper.assertTrue(ringEntity != null && ringEntity.countsForOrrery(),
                "The ring counts through the orrery's cached scan");
        helper.setBlock(ringRel, Blocks.AIR);
        helper.assertTrue(orreryEntity.scan(level).rings() == 0, "The cached scan sees the removed ring at once");
        helper.succeed();
    }

    /**
     * A stale tracking state left in the saved state goes dark: the clock clears itself with no assigned active order, both beside an idle
     * orrery and alone.
     */
    public static void staleClockLightGoesDark(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkDesk(helper, scene, ProductionStartGameTests.deskPos(0));
        ServerLevel level = scene.level();
        BlockPos beside = helper.absolutePos(ProductionStartGameTests.deskPos(0).offset(2, 0, 0));
        level.setBlock(beside, BlockRegistry.WATER_CLOCK.get().defaultBlockState().setValue(WaterClockBlock.TRACKING, true), 3);
        BlockPos lone = helper.absolutePos(new BlockPos(12, 4, 12));
        level.setBlock(lone, BlockRegistry.WATER_CLOCK.get().defaultBlockState().setValue(WaterClockBlock.TRACKING, true), 3);
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(!level.getBlockState(beside).getValue(WaterClockBlock.TRACKING),
                    "A stale tracking water clock beside an idle orrery goes dark");
            helper.assertTrue(!level.getBlockState(lone).getValue(WaterClockBlock.TRACKING),
                    "A stale tracking water clock with no orrery goes dark");
            helper.succeed();
        });
    }

    /**
     * Active orders light the deterministic water clock, it goes dark when the order ends, a new order lights it again, and an orrery removed
     * darkens it at once while the running order continues.
     */
    public static void clockTrackingAndGoingDark(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 4));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ProductionStartGameTests.linkDesk(helper, scene, ProductionStartGameTests.deskPos(0));
        BlockPos orreryRel = ProductionStartGameTests.deskPos(0);
        BlockPos firstRel = orreryRel.offset(-1, 0, 0);
        BlockPos secondRel = orreryRel.offset(1, 0, 0);
        ProductionStartGameTests.placeClock(helper, firstRel);
        ProductionStartGameTests.placeClock(helper, secondRel);
        ServerLevel level = scene.level();
        BlockPos orrery = helper.absolutePos(orreryRel);
        BlockPos first = helper.absolutePos(firstRel);
        BlockPos second = helper.absolutePos(secondRel);

        Order firstOrder = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(firstOrder).start() == Productions.Start.STARTED, "The chest order starts");
        ScribalOrreryBlockEntity orreryEntity = (ScribalOrreryBlockEntity) level.getBlockEntity(orrery);
        orreryEntity.refreshNow(level);
        BlockState firstLit = level.getBlockState(first);
        BlockState secondLit = level.getBlockState(second);
        WaterClockBlockEntity firstClock = (WaterClockBlockEntity) level.getBlockEntity(first);
        WaterClockBlockEntity secondClock = (WaterClockBlockEntity) level.getBlockEntity(second);
        helper.assertTrue(firstLit.getValue(WaterClockBlock.TRACKING) && firstLit.getLightEmission() == 7,
                "The first water clock in deterministic order tracks and lights, got " + firstLit);
        helper.assertTrue(firstClock.assignedOrder().equals(Optional.of(firstOrder.id()))
                        && firstClock.trackedItem().is(Items.CHEST),
                "The first water clock tracks the order's item, got " + firstClock.assignedOrder() + " " + firstClock.trackedItem());
        helper.assertTrue(!secondLit.getValue(WaterClockBlock.TRACKING) && secondLit.getLightEmission() == 0
                        && secondClock.assignedOrder().isEmpty(),
                "The second water clock stays idle for one active order, got " + secondLit);

        Productions.end(level, firstOrder.id());
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(!level.getBlockState(first).getValue(WaterClockBlock.TRACKING),
                    "The water clock goes dark when the order ends");
            helper.assertTrue(firstClock.progress() == 0.0F && firstClock.assignedOrder().isEmpty(),
                    "The ended water clock drains back to zero");

            Order secondOrder = scene.order(new ItemStack(Items.CHEST), 1);
            helper.assertTrue(scene.tryStart(secondOrder).start() == Productions.Start.STARTED, "A new order starts");
            orreryEntity.refreshNow(level);
            helper.assertTrue(level.getBlockState(first).getValue(WaterClockBlock.TRACKING),
                    "The water clock lights for the new order");
            helper.assertTrue(firstClock.assignedOrder().equals(Optional.of(secondOrder.id())),
                    "The water clock tracks the new order");

            helper.setBlock(orreryRel, Blocks.AIR);
            helper.assertTrue(!level.getBlockState(first).getValue(WaterClockBlock.TRACKING),
                    "Removing the orrery darkens the water clock at once");
            helper.assertTrue(firstClock.assignedOrder().isEmpty() && firstClock.progress() == 0.0F,
                    "Removing the orrery clears the water clock at once");
            helper.assertTrue(Productions.of(level, secondOrder.id()).isPresent(),
                    "Removing the orrery does not cancel the running order");
            helper.succeed();
        });
    }

    /**
     * When the first of two orders ends, the second stays on its own clock; a new order takes the freed clock.
     */
    public static void stableAssignmentWhenFirstOrderEnds(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 4));
        ProductionStartGameTests.linkArchive(helper, scene);
        linkSecondArchive(helper, scene, new BlockPos(4, 2, 4));
        ProductionStartGameTests.linkMat(helper, scene);
        ProductionStartGameTests.addParallelOrder(helper, scene);
        BlockPos clockARel = ProductionStartGameTests.deskPos(0).offset(1, 0, 0);
        BlockPos clockBRel = ProductionStartGameTests.deskPos(0).offset(0, 0, 1);
        ProductionStartGameTests.placeClock(helper, clockBRel);
        ServerLevel level = scene.level();
        BlockPos orrery = helper.absolutePos(ProductionStartGameTests.deskPos(0));
        WaterClockBlockEntity clockA = clockAt(helper, clockARel);
        WaterClockBlockEntity clockB = clockAt(helper, clockBRel);

        Order first = scene.order(new ItemStack(Items.CHEST), 1);
        Order second = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(first).start() == Productions.Start.STARTED, "The first order starts");
        helper.assertTrue(scene.tryStart(second).start() == Productions.Start.STARTED, "The second order starts");
        ScribalOrreryBlockEntity orreryEntity = (ScribalOrreryBlockEntity) level.getBlockEntity(orrery);
        orreryEntity.refreshNow(level);
        helper.assertTrue(clockA.isTracking() && clockB.isTracking(), "Both clocks track one order each");
        UUID clockAOrder = clockA.assignedOrder().orElseThrow();
        UUID clockBOrder = clockB.assignedOrder().orElseThrow();
        helper.assertTrue(!clockAOrder.equals(clockBOrder)
                        && List.of(clockAOrder, clockBOrder).containsAll(List.of(first.id(), second.id())),
                "The two orders sit on different clocks, got " + clockAOrder + " and " + clockBOrder);
        UUID remainingOrder = second.id();
        WaterClockBlockEntity remainingClock = clockAOrder.equals(second.id()) ? clockA : clockB;
        WaterClockBlockEntity freedClock = remainingClock == clockA ? clockB : clockA;

        Productions.end(level, first.id());
        orreryEntity.refreshNow(level);
        helper.assertTrue(!freedClock.isTracking() && freedClock.assignedOrder().isEmpty(),
                "The clock of the ended order clears");
        helper.assertTrue(remainingClock.isTracking() && remainingClock.assignedOrder().orElseThrow().equals(remainingOrder),
                "The remaining order stays on its clock and does not hop");

        Order third = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(third).start() == Productions.Start.STARTED, "The freed place takes a new order");
        orreryEntity.refreshNow(level);
        helper.assertTrue(remainingClock.assignedOrder().orElseThrow().equals(remainingOrder),
                "The running order still stays on its clock after the new order starts");
        helper.assertTrue(freedClock.assignedOrder().orElseThrow().equals(third.id()),
                "The new order takes the freed clock");
        helper.succeed();
    }

    /**
     * With more active orders than water clocks, the extra orders stay unshown and the clocks still track the rest.
     */
    public static void moreOrdersThanClocks(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 4));
        ProductionStartGameTests.linkArchive(helper, scene);
        linkSecondArchive(helper, scene, new BlockPos(4, 2, 4));
        ProductionStartGameTests.linkMat(helper, scene);
        ProductionStartGameTests.addParallelOrder(helper, scene);
        ServerLevel level = scene.level();
        BlockPos orrery = helper.absolutePos(ProductionStartGameTests.deskPos(0));
        WaterClockBlockEntity clock = clockAt(helper, ProductionStartGameTests.deskPos(0).offset(1, 0, 0));

        Order first = scene.order(new ItemStack(Items.CHEST), 1);
        Order second = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(first).start() == Productions.Start.STARTED, "The first order starts");
        helper.assertTrue(scene.tryStart(second).start() == Productions.Start.STARTED, "The second order starts too");
        ScribalOrreryBlockEntity orreryEntity = (ScribalOrreryBlockEntity) level.getBlockEntity(orrery);
        orreryEntity.refreshNow(level);
        helper.assertTrue(clock.isTracking(), "The single clock tracks one of the two orders");
        UUID shown = clock.assignedOrder().orElseThrow();
        helper.assertTrue(shown.equals(first.id()) || shown.equals(second.id()),
                "The shown order is one of the active ones, got " + shown);
        helper.assertTrue(clock.trackedItem().is(Items.CHEST), "The shown clock holds the tracked item");
        helper.succeed();
    }

    /**
     * The clock's progress follows finished crafts of all crafts from 0 to 1, rising to 1, and ignores changes below the sync step.
     */
    public static void clockProgressRisesToOne(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ProductionStartGameTests.addParallelOrder(helper, scene);
        ServerLevel level = scene.level();
        BlockPos orrery = helper.absolutePos(ProductionStartGameTests.deskPos(0));
        BlockPos clockRel = ProductionStartGameTests.deskPos(0).offset(1, 0, 0);
        WaterClockBlockEntity clock = clockAt(helper, clockRel);

        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(order).start() == Productions.Start.STARTED, "The order starts");
        ScribalOrreryBlockEntity orreryEntity = (ScribalOrreryBlockEntity) level.getBlockEntity(orrery);
        orreryEntity.refreshNow(level);
        helper.assertTrue(clock.isTracking() && clock.progress() == 0.0F, "The clock starts at zero progress, got " + clock.progress());

        UUID orderId = clock.assignedOrder().orElseThrow();
        ItemStack item = clock.trackedItem();
        clock.track(level, orderId, item, 0.002F);
        helper.assertTrue(clock.progress() == 0.0F, "A tiny progress change is not synced, got " + clock.progress());
        clock.track(level, orderId, item, 0.05F);
        helper.assertTrue(Math.abs(clock.progress() - 0.05F) < 1.0E-5F,
                "A noticeable progress change is synced, got " + clock.progress());

        Production production = Productions.of(level, order.id()).orElseThrow();
        int totalCrafts = 0;
        for (int step = 0; step < production.plan().steps().size(); step++) {
            totalCrafts += production.craftsOf(step);
        }
        helper.assertTrue(totalCrafts > 0, "The chest plan has crafts");
        List<Span> spans = new ArrayList<>();
        int finished = 0;
        float previous = -1.0F;
        for (int step = 0; step < production.plan().steps().size(); step++) {
            int crafts = production.craftsOf(step);
            for (int index = 0; index < crafts; index++) {
                spans.add(new Span(step, index, 1));
                finished++;
                Workshops.of(level).putProduction(production.withFinished(List.copyOf(spans)));
                orreryEntity.refreshNow(level);
                float expected = finished / (float) totalCrafts;
                helper.assertTrue(clock.isTracking(), "The clock stays tracking while the order runs");
                helper.assertTrue(clock.progress() > previous && Math.abs(clock.progress() - expected) < 1.0E-5F,
                        "Progress rises with finished crafts, expected " + expected + ", got " + clock.progress());
                previous = clock.progress();
            }
        }
        helper.assertTrue(Math.abs(clock.progress() - 1.0F) < 1.0E-5F, "Progress reaches 1 at the end, got " + clock.progress());
        helper.succeed();
    }

    /**
     * Cancelling an order drains and darkens its clock, and unlinking the orrery from its workshop clears the clock too.
     */
    public static void clockGoesDarkOnCancelAndUnlink(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ProductionStartGameTests.addParallelOrder(helper, scene);
        ServerLevel level = scene.level();
        BlockPos orrery = helper.absolutePos(ProductionStartGameTests.deskPos(0));
        BlockPos clockRel = ProductionStartGameTests.deskPos(0).offset(1, 0, 0);
        WaterClockBlockEntity clock = clockAt(helper, clockRel);

        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(order).start() == Productions.Start.STARTED, "The order starts");
        ScribalOrreryBlockEntity orreryEntity = (ScribalOrreryBlockEntity) level.getBlockEntity(orrery);
        Production production = Productions.of(level, order.id()).orElseThrow();
        Workshops.of(level).putProduction(production.withFinished(List.of(new Span(0, 0, 1))));
        orreryEntity.refreshNow(level);
        helper.assertTrue(clock.isTracking() && clock.progress() > 0.0F, "The clock tracks some progress before cancelling");

        WorkshopOrders.cancel(level, scene.id(), order.id());
        orreryEntity.refreshNow(level);
        helper.assertTrue(!clock.isTracking() && clock.assignedOrder().isEmpty() && clock.progress() == 0.0F,
                "A cancelled order drains and goes dark");
        helper.assertTrue(level.getBlockState(helper.absolutePos(clockRel)).getLightEmission() == 0,
                "A cancelled order leaves the clock dark");

        Order second = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(second).start() == Productions.Start.STARTED, "A new order starts");
        orreryEntity.refreshNow(level);
        helper.assertTrue(clock.isTracking() && clock.assignedOrder().orElseThrow().equals(second.id()),
                "The clock tracks the new order again");
        Workshops.of(level).update(scene.id(), workshop -> workshop.withParts(workshop.parts().stream()
                .filter(part -> !part.pos().equals(orrery)).toList()));
        orreryEntity.refreshNow(level);
        helper.assertTrue(!clock.isTracking() && clock.assignedOrder().isEmpty() && clock.progress() == 0.0F,
                "An unlinked orrery leaves no stale clock");
        helper.succeed();
    }

    /**
     * A save and load keeps the clock's assignment and progress, and a reload through the orrery leaves the assignment stable.
     */
    public static void clockAssignmentSurvivesReload(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 4));
        ProductionStartGameTests.linkArchive(helper, scene);
        linkSecondArchive(helper, scene, new BlockPos(4, 2, 4));
        ProductionStartGameTests.linkMat(helper, scene);
        ProductionStartGameTests.addParallelOrder(helper, scene);
        BlockPos clockBRel = ProductionStartGameTests.deskPos(0).offset(0, 0, 1);
        ProductionStartGameTests.placeClock(helper, clockBRel);
        ServerLevel level = scene.level();
        BlockPos orrery = helper.absolutePos(ProductionStartGameTests.deskPos(0));
        BlockPos clockARel = ProductionStartGameTests.deskPos(0).offset(1, 0, 0);
        WaterClockBlockEntity clockA = clockAt(helper, clockARel);
        WaterClockBlockEntity clockB = clockAt(helper, clockBRel);
        Order first = scene.order(new ItemStack(Items.CHEST), 1);
        Order second = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(first).start() == Productions.Start.STARTED, "The first order starts");
        helper.assertTrue(scene.tryStart(second).start() == Productions.Start.STARTED, "The second order starts");
        ScribalOrreryBlockEntity orreryEntity = (ScribalOrreryBlockEntity) level.getBlockEntity(orrery);
        orreryEntity.refreshNow(level);
        UUID orderA = clockA.assignedOrder().orElseThrow();
        UUID orderB = clockB.assignedOrder().orElseThrow();

        for (WaterClockBlockEntity clock : List.of(clockA, clockB)) {
            CompoundTag saved = clock.saveWithFullMetadata(level.registryAccess());
            BlockEntity loaded = BlockEntity.loadStatic(clock.getBlockPos(), clock.getBlockState(), saved, level.registryAccess());
            helper.assertTrue(loaded instanceof WaterClockBlockEntity copy, "The water clock loads from its saved form");
            helper.assertTrue(((WaterClockBlockEntity) loaded).assignedOrder().equals(clock.assignedOrder()),
                    "The loaded water clock keeps its assigned order");
            helper.assertTrue(((WaterClockBlockEntity) loaded).progress() == clock.progress(),
                    "The loaded water clock keeps its progress");
        }
        orreryEntity.onLoad();
        orreryEntity.invalidateScanCache();
        orreryEntity.refreshNow(level);
        helper.assertTrue(clockA.assignedOrder().orElseThrow().equals(orderA) && clockB.assignedOrder().orElseThrow().equals(orderB),
                "Reloading the orrery keeps the assignments stable");
        helper.succeed();
    }

    /**
     * Losing a water clock lowers the parallel orders only: the running productions continue, and a further order has no place while the
     * reduced capacity is full.
     */
    public static void ordersContinueAfterLosingAClock(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 4));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ProductionStartGameTests.addParallelOrder(helper, scene);
        ServerLevel level = scene.level();
        BlockPos secondArchive = new BlockPos(4, 2, 4);
        WorkshopBuiltPartsGameTests.placeArchiveWall(helper, secondArchive);
        helper.assertTrue(WorkshopBoards.togglePart(scene.player(), level, scene.board(), helper.absolutePos(secondArchive), scene.golem())
                == WorkshopBoards.PartResult.LINKED, "The second archive links");
        Order first = scene.order(new ItemStack(Items.CHEST), 1);
        Order second = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(first).start() == Productions.Start.STARTED, "The first order starts");
        helper.assertTrue(scene.tryStart(second).start() == Productions.Start.STARTED, "The second order starts beside it");

        helper.setBlock(ProductionStartGameTests.deskPos(0).offset(1, 0, 0), Blocks.AIR);
        helper.assertTrue(Productions.of(level, first.id()).isPresent() && Productions.of(level, second.id()).isPresent(),
                "Both running orders survive the lost water clock");
        helper.assertTrue(Productions.placesOf(level, scene.workshop()) == 1, "The lost water clock lowers the capacity to one");
        Order third = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(third).start() == Productions.Start.NO_PLACE,
                "No new order starts while the reduced capacity is full, got " + scene.tryStart(third));
        helper.succeed();
    }

    /**
     * More golems never change the parallel orders or depth of the workshop.
     */
    public static void golemCountDoesNotMatter(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.addParallelOrder(helper, scene);
        ProductionStartGameTests.placeRing(helper, ProductionStartGameTests.deskPos(0).offset(0, 0, 1));
        int places = Productions.placesOf(scene.level(), scene.workshop());
        int depth = Productions.depthOf(scene.level(), scene.workshop());
        var second = CraftingGameTests.craftingGolem(helper, new BlockPos(0, 2, 2),
                List.of(CraftingGameTests.link(helper, ProductionStartGameTests.chestPos(), ContainerRole.BOTH)),
                ProductionStartGameTests.chestTablet(helper));
        second.setOwnerUUID(scene.player().getUUID());
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(scene.player(), scene.level(), scene.board(), second)
                == WorkshopBoards.ConnectResult.CONNECTED, "The second golem connects");
        helper.assertTrue(Productions.placesOf(scene.level(), scene.workshop()) == places
                        && Productions.depthOf(scene.level(), scene.workshop()) == depth,
                "Adding a golem does not change the capacity");
        helper.succeed();
    }

    /**
     * The decorative blocks: the pillar connects vertically through single, base, shaft and capital; the slate relief is a full cube. All have the
     * specified shapes.
     */
    public static void decorativeShapesAndConnections(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        BlockPos bottom = new BlockPos(2, 2, 2);
        BlockPos middle = new BlockPos(2, 3, 2);
        BlockPos top = new BlockPos(2, 4, 2);
        helper.setBlock(bottom, BlockRegistry.SLATE_PILLAR.get());
        helper.assertTrue(helper.getBlockState(bottom).getValue(SlatePillarBlock.PART) == SlatePillarBlock.PillarPart.SINGLE,
                "A lone pillar is single");
        assertBounds(helper, helper.getBlockState(bottom).getShape(helper.getLevel(), helper.absolutePos(bottom)),
                0, 0, 0, 16, 16, 16, "Pillar single");
        helper.setBlock(middle, BlockRegistry.SLATE_PILLAR.get());
        helper.setBlock(top, BlockRegistry.SLATE_PILLAR.get());
        helper.assertTrue(helper.getBlockState(bottom).getValue(SlatePillarBlock.PART) == SlatePillarBlock.PillarPart.BASE,
                "The bottom of a column is a base");
        helper.assertTrue(helper.getBlockState(middle).getValue(SlatePillarBlock.PART) == SlatePillarBlock.PillarPart.SHAFT,
                "The middle of a column is a shaft");
        helper.assertTrue(helper.getBlockState(top).getValue(SlatePillarBlock.PART) == SlatePillarBlock.PillarPart.CAPITAL,
                "The top of a column is a capital");
        assertBounds(helper, helper.getBlockState(middle).getShape(helper.getLevel(), helper.absolutePos(middle)),
                3, 0, 3, 13, 16, 13, "Pillar shaft");
        helper.setBlock(middle, Blocks.AIR);
        helper.setBlock(top, Blocks.AIR);
        helper.assertTrue(helper.getBlockState(bottom).getValue(SlatePillarBlock.PART) == SlatePillarBlock.PillarPart.SINGLE,
                "Breaking the column leaves the bottom single again");

        helper.setBlock(new BlockPos(6, 2, 8), BlockRegistry.SLATE_RELIEF.get());
        helper.assertTrue(helper.getBlockState(new BlockPos(6, 2, 8)).isCollisionShapeFullBlock(helper.getLevel(),
                helper.absolutePos(new BlockPos(6, 2, 8))), "The slate relief is a full cube");
        helper.succeed();
    }

    /**
     * Stone bricks craft the plain slate relief, and the stonecutter converts each of the three reliefs into either of the other two, one for one.
     */
    public static void slateReliefRecipes(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = level.getServer().getRecipeManager();
        CraftingRecipe crafting = (CraftingRecipe) manager.byKey(ResourceKey.create(Registries.RECIPE, PrincipiaMagica.loc("slate_relief")))
                .orElseThrow().value();
        CraftingInput input = CraftingInput.of(2, 2, List.of(new ItemStack(Items.STONE_BRICKS), new ItemStack(Items.STONE_BRICKS),
                new ItemStack(Items.STONE_BRICKS), new ItemStack(Items.STONE_BRICKS)));
        helper.assertTrue(crafting.matches(input, level), "Four stone bricks should craft slate relief");
        ItemStack crafted = crafting.assemble(input);
        helper.assertTrue(crafted.is(ItemRegistry.SLATE_RELIEF.get()) && crafted.getCount() == 4,
                "Crafting should give four plain slate reliefs, got " + crafted);

        List<String> ids = List.of("slate_relief", "slate_relief_inlaid", "slate_relief_gilded");
        List<Item> items = List.of(ItemRegistry.SLATE_RELIEF.get(), ItemRegistry.SLATE_RELIEF_INLAID.get(), ItemRegistry.SLATE_RELIEF_GILDED.get());
        for (int sourceIndex = 0; sourceIndex < ids.size(); sourceIndex++) {
            for (int targetIndex = 0; targetIndex < ids.size(); targetIndex++) {
                if (sourceIndex == targetIndex) {
                    continue;
                }
                String id = ids.get(targetIndex) + "_from_" + ids.get(sourceIndex);
                Recipe<?> recipe = manager.byKey(ResourceKey.create(Registries.RECIPE, PrincipiaMagica.loc(id))).orElseThrow().value();
                helper.assertTrue(recipe instanceof StonecutterRecipe, id + " should be a stonecutter recipe");
                StonecutterRecipe stonecutter = (StonecutterRecipe) recipe;
                SingleRecipeInput single = new SingleRecipeInput(new ItemStack(items.get(sourceIndex)));
                helper.assertTrue(stonecutter.matches(single, level), id + " should accept " + ids.get(sourceIndex));
                ItemStack output = stonecutter.assemble(single);
                helper.assertTrue(output.is(items.get(targetIndex)) && output.getCount() == 1,
                        id + " should give one " + ids.get(targetIndex) + ", got " + output);
            }
        }
        helper.succeed();
    }

    /**
     * The archive and water clock recipes exist; the water clock recipe takes bricks,
     * copper, lapis and a water bucket and returns the empty bucket. The new single blocks drop their own item once.
     */
    public static void recipesAndLoot(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = level.getServer().getRecipeManager();
        for (String id : List.of("archive_slate", "archive_index", "scribal_orrery", "water_clock", "astrolabe_ring",
                "slate_pillar", "slate_relief")) {
            helper.assertTrue(manager.byKey(ResourceKey.create(Registries.RECIPE, PrincipiaMagica.loc(id))).isPresent(),
                    "Recipe " + id + " is missing");
        }
        ShapedRecipe clockRecipe = (ShapedRecipe) manager.byKey(ResourceKey.create(Registries.RECIPE, PrincipiaMagica.loc("water_clock")))
                .orElseThrow().value();
        CraftingInput clockInput = CraftingInput.of(3, 3, List.of(
                new ItemStack(Items.BRICK), new ItemStack(Items.COPPER_INGOT), new ItemStack(Items.BRICK),
                new ItemStack(Items.BRICK), new ItemStack(Items.LAPIS_LAZULI), new ItemStack(Items.BRICK),
                ItemStack.EMPTY, new ItemStack(Items.WATER_BUCKET), ItemStack.EMPTY));
        helper.assertTrue(clockRecipe.matches(clockInput, level), "Bricks, copper, lapis and a water bucket should craft a water clock");
        helper.assertTrue(clockRecipe.assemble(clockInput).is(ItemRegistry.WATER_CLOCK.get()), "The water clock recipe gives a water clock");
        helper.assertTrue(clockRecipe.getRemainingItems(clockInput).get(7).is(Items.BUCKET),
                "The water bucket leaves its empty bucket behind");

        StorageGameTests.buildFloor(helper);
        ServerPlayer player = ArchiveGameTests.survivalPlayer(helper);
        List<Block> blocks = List.of(BlockRegistry.SCRIBAL_ORRERY.get(), BlockRegistry.WATER_CLOCK.get(),
                BlockRegistry.ARCHIVE_SLATE.get(), BlockRegistry.ARCHIVE_INDEX.get(),
                BlockRegistry.ASTROLABE_RING.get(), BlockRegistry.SLATE_PILLAR.get(), BlockRegistry.SLATE_RELIEF.get(),
                BlockRegistry.SLATE_RELIEF_INLAID.get(), BlockRegistry.SLATE_RELIEF_GILDED.get());
        for (int index = 0; index < blocks.size(); index++) {
            BlockPos pos = new BlockPos(2 + index * 2, 2, 2);
            Block block = blocks.get(index);
            helper.setBlock(pos, block);
            player.gameMode.destroyBlock(helper.absolutePos(pos));
            helper.assertTrue(ArchiveGameTests.countDrops(helper, new AABB(helper.absolutePos(pos)).inflate(3),
                    block.asItem()) == 1, "The block " + block + " drops its item once");
        }
        helper.succeed();
    }
}
