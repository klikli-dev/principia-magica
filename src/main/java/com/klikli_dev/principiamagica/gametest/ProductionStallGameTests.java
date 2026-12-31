// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemMode;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionStall;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionCrafts;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Work;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Golems that cannot go on with their part of a production, see {@link ProductionStall}: walled in, told to stay, kept from a work mat, not loaded. In
 * every scene the claim is free again after a while, no item is lost, and the order is made in the end.
 */
public final class ProductionStallGameTests {

    private static final BlockPos RAW = new BlockPos(2, 2, 0);
    private static final BlockPos TARGET = ProductionHandoverGameTests.CATCH_ALL_REL;
    private static final BlockPos FURNACE = new BlockPos(4, 2, 4);
    private static final BlockPos MAT = new BlockPos(8, 2, 6);
    /** A cell away from everything, in which a golem is walled in. */
    private static final BlockPos CELL = new BlockPos(6, 2, 6);
    /** By then a golem that makes no progress has given up once. */
    private static final int STALLED = (int) ProductionStall.STALL_TICKS + 60;

    private ProductionStallGameTests() {
    }

    /**
     * A golem is walled in while it carries the raw item to the archive. The board says that the archive is out of reach, and in the end the load is lost: the
     * golem holds it as leftovers, and no claim is left. Freed, it brings the item back, and the order is made.
     */
    public static void walledInWhileCarrying(GameTestHelper helper) {
        ProductionMachineGameTests.Scene scene = machineScene(helper, 1, 1);
        Order order = scene.order(Items.SMOOTH_STONE, 1);
        boolean[] lost = {false};
        boolean[] released = {false};
        GolemEntity golem = scene.scene().golems().getFirst();
        scene.start(order, List.of(Items.COBBLESTONE), () -> !lost[0]);
        scene.conserved(1, () -> true, scene::stone);
        scene.once(() -> !golem.getPouch().isEmpty(), () -> {
            lost[0] = true;
            ring(helper, CELL, Blocks.STONE);
            helper.setBlock(CELL.above(2), Blocks.STONE);
            Vec3 in = helper.absoluteVec(Vec3.atBottomCenterOf(CELL));
            golem.getNavigation().stop();
            golem.teleportTo(in.x, in.y, in.z);
            helper.runAfterDelay(STALLED, () -> {
                OrderAccounting.State state = state(scene.level(), scene.workshop(), order);
                helper.assertTrue(state == OrderAccounting.State.UNREACHABLE_MACHINE, "The board names the unreachable machine, got " + state);
            });
            helper.runAfterDelay(2 * STALLED, () -> {
                helper.assertTrue(golem.getPouch().isEmpty(), "The stalled golem returned its pouch raws to storage, got " + golem.getPouch().stacks());
                released[0] = true;
                ring(helper, CELL, Blocks.AIR);
                helper.setBlock(CELL.above(2), Blocks.AIR);
            });
        });
        scene.finish(order, () -> {
            helper.assertTrue(released[0], "The golem was walled in with its load");
            scene.delivered(order, Items.SMOOTH_STONE, 1);
        });
    }

    /**
     * A golem is told to stay while it holds a smelting: it fetches what it was on its way to, and then stands. It cannot bring the item back, so the
     * production ends, and the machine is free: the other golem makes the order from the second cobblestone.
     */
    public static void stayWithAMachineClaimed(GameTestHelper helper) {
        ProductionMachineGameTests.Scene scene = machineScene(helper, 2, 2);
        Order order = scene.order(Items.SMOOTH_STONE, 1);
        GolemEntity[] stayed = {null};
        boolean[] released = {false};
        scene.start(order, List.of(Items.COBBLESTONE), () -> stayed[0] == null);
        scene.conserved(2, () -> true, scene::stone);
        scene.once(() -> claimant(scene, order).isPresent(), () -> {
            stayed[0] = claimant(scene, order).orElseThrow();
            stayed[0].setMode(GolemMode.STAY);
            helper.runAfterDelay(2 * STALLED, () -> {
                helper.assertTrue(workOf(scene, order, stayed[0]).isEmpty(), "The golem holds no work, got " + workOf(scene, order, stayed[0]));
                released[0] = true;
            });
        });
        scene.finish(order, () -> {
            helper.assertTrue(released[0], "A golem that had claimed the machine was told to stay");
            helper.assertTrue(stayed[0].getMode() == GolemMode.STAY, "The golem still stays");
            scene.delivered(order, Items.SMOOTH_STONE, 1);
        });
    }

    /**
     * A golem is walled in on its way to a finished machine: the machine is not kept for it, and it is emptied once the golem is free.
     */
    public static void finishedMachineIsNotKeptForAGolemThatCannotCome(GameTestHelper helper) {
        ProductionMachineGameTests.Scene scene = machineScene(helper, 1, 1);
        Order order = scene.order(Items.SMOOTH_STONE, 1);
        boolean[] released = {false};
        GolemEntity golem = scene.scene().golems().getFirst();
        GlobalPos machine = GlobalPos.of(scene.level().dimension(), helper.absolutePos(FURNACE));
        scene.start(order, List.of(Items.COBBLESTONE), () -> true);
        scene.once(() -> !scene.furnace(FURNACE).getItem(2).isEmpty()
                && MachineBatches.reservedByOther(scene.level(), machine, UUID.randomUUID()), () -> {
            ring(helper, CELL, Blocks.STONE);
            helper.setBlock(CELL.above(2), Blocks.STONE);
            Vec3 in = helper.absoluteVec(Vec3.atBottomCenterOf(CELL));
            golem.getNavigation().stop();
            golem.teleportTo(in.x, in.y, in.z);
            helper.runAfterDelay(STALLED, () -> {
                helper.assertTrue(!MachineBatches.reservedByOther(scene.level(), machine, UUID.randomUUID()), "The machine is reserved for nobody");
                released[0] = true;
                ring(helper, CELL, Blocks.AIR);
                helper.setBlock(CELL.above(2), Blocks.AIR);
            });
        });
        scene.finish(order, () -> {
            helper.assertTrue(released[0], "The golem was walled in on its way to the finished machine");
            scene.delivered(order, Items.SMOOTH_STONE, 1);
        });
    }

    /**
     * The work mat is walled off: the golem brings the logs back to the archive, and the board says that the mat is out of reach. Once the wall is gone, the
     * chest is made.
     */
    public static void walledOffMatIsNamed(GameTestHelper helper) {
        ProductionHandoverGameTests.Scene scene = chestScene(helper, 1);
        Order order = scene.order(1);
        ring(helper, MAT, Blocks.STONE);
        start(helper, scene, order);
        boolean[] named = {false};
        GolemEntity golem = scene.golems().getFirst();
        for (int tick = 1; tick < ProductionMachineGameTests.END - 1; tick++) {
            helper.runAfterDelay(tick, () -> {
                Optional<Production> production = Productions.of(scene.level(), order.id());
                if (!named[0] && state(scene.level(), scene.workshop(), order) == OrderAccounting.State.UNREACHABLE_MAT
                        && production.flatMap(found -> found.workOf(golem.getUUID())).isEmpty() && golem.getPouch().isEmpty()) {
                    named[0] = true;
                    ring(helper, MAT, Blocks.AIR);
                }
            });
        }
        helper.runAfterDelay(ProductionMachineGameTests.END - 1, () -> {
            helper.assertTrue(named[0], "The golem brought the logs back and the board named the mat, the state is "
                    + state(scene.level(), scene.workshop(), order) + ", production " + Productions.of(scene.level(), order.id()));
            delivered(helper, scene, order);
        });
    }

    /**
     * One golem gets to the work mat and one does not: the one that does not claims nothing there, the other makes the chest, and the board does not call
     * the mat out of reach.
     */
    public static void matUnreachableForOneGolem(GameTestHelper helper) {
        ProductionHandoverGameTests.Scene scene = chestScene(helper, 2);
        Order order = scene.order(1);
        start(helper, scene, order);
        GolemEntity kept = scene.golems().getFirst();
        for (int tick = 1; tick < ProductionMachineGameTests.END - 1; tick++) {
            int at = tick;
            helper.runAfterDelay(tick, () -> {
                if (at % 100 == 1) {
                    MoveToAndInteract.markUnreachable(kept, helper.absolutePos(MAT));
                }
                helper.assertTrue(Productions.of(scene.level(), order.id()).flatMap(found -> found.workOf(kept.getUUID()))
                        .filter(work -> work.crafts() > 0).isEmpty(), "The golem claims nothing at the mat it cannot reach");
                OrderAccounting.State state = state(scene.level(), scene.workshop(), order);
                helper.assertTrue(state != OrderAccounting.State.UNREACHABLE_MAT, "The other golem reaches the mat");
            });
        }
        helper.runAfterDelay(ProductionMachineGameTests.END - 1, () -> delivered(helper, scene, order));
    }

    /**
     * A golem unloads with the input of a smelting. After a minute it is lost: its work is free and the production ends. Back again, it holds the input as
     * leftovers and returns it, and the order is made.
     */
    public static void unloadedWithInputs(GameTestHelper helper) {
        ProductionMachineGameTests.Scene scene = machineScene(helper, 2, 2);
        Order order = scene.order(Items.SMOOTH_STONE, 1);
        boolean[] gone = {false};
        boolean[] back = {false};
        scene.start(order, List.of(Items.COBBLESTONE), () -> !gone[0]);
        scene.conserved(2, () -> true, scene::stone);
        scene.once(() -> holder(scene, order).isPresent(), () -> {
            gone[0] = true;
            GolemEntity golem = holder(scene, order).orElseThrow();
            ServerLevel level = scene.level();
            TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            golem.saveWithoutId(output);
            CompoundTag saved = output.buildResult();
            golem.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            helper.runAfterDelay((int) Productions.ORPHAN_TICKS + 60, () -> {
                helper.assertTrue(workOf(scene, order, golem).isEmpty(), "The unloaded golem holds no work, got " + workOf(scene, order, golem));
                GolemEntity loaded = EntityTypeRegistry.GOLEM.get().create(level, EntitySpawnReason.LOAD);
                loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved));
                helper.assertTrue(level.addFreshEntity(loaded), "The golem is loaded again");
                scene.scene().golems().set(scene.scene().golems().indexOf(golem), loaded);
                back[0] = true;
            });
        });
        scene.finish(order, () -> {
            helper.assertTrue(back[0], "A golem unloaded with inputs and came back");
            scene.delivered(order, Items.SMOOTH_STONE, 1);
        });
    }

    /**
     * A golem does not stand in a pit beside a container if it cannot get back up from there.
     */
    public static void noStandingSpotWithoutAWayBack(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        BlockPos chest = new BlockPos(3, 4, 3);
        for (int i = 0; i <= 7; i++) {
            for (BlockPos edge : List.of(new BlockPos(i, 2, 0), new BlockPos(i, 2, 7), new BlockPos(0, 2, i), new BlockPos(7, 2, i))) {
                helper.setBlock(edge, Blocks.STONE);
                helper.setBlock(edge.above(), Blocks.STONE);
            }
        }
        for (int x = 0; x <= 2; x++) {
            helper.setBlock(new BlockPos(x, 3, 3), Blocks.STONE);
        }
        helper.setBlock(chest.west(), Blocks.STONE);
        helper.setBlock(chest.north(), Blocks.STONE);
        helper.setBlock(chest.south(), Blocks.STONE);
        StorageGameTests.chest(helper, chest);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, new BlockPos(1, 4, 3), List.of(), ProductionStartGameTests.chestTablet(helper));
        BlockPos absolute = helper.absolutePos(chest);

        BlockPos spot = ContainerAccess.standBeside(helper.getLevel(), golem, absolute);
        helper.assertTrue(spot.equals(absolute), "No cell of the pit is taken, got " + spot + " beside " + absolute);
        helper.setBlock(new BlockPos(5, 2, 3), Blocks.STONE);
        spot = ContainerAccess.standBeside(helper.getLevel(), golem, absolute);
        helper.assertTrue(spot.getY() == absolute.getY() - 2, "With a step out, a cell below is taken, got " + spot + " beside " + absolute);
        helper.succeed();
    }

    /**
     * A wall without any standable spot is named as out of reach even when no golem has given up a spot yet: there is no failed spot to remember.
     */
    public static void archiveWithoutStandableSpotIsNamedWithoutAnyFailure(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ServerLevel level = scene.level();
        BlockPos index = ProductionStartGameTests.archiveSlate(helper).getBlockPos().below();
        for (int x = 0; x < 2; x++) {
            for (int y = 0; y < 2; y++) {
                level.setBlock(index.east(x).above(y).relative(Direction.SOUTH), Blocks.STONE.defaultBlockState(), 3);
            }
        }
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(order).start() == Productions.Start.STARTED, "The chest starts");
        Workshop workshop = scene.workshop();
        OrderAccounting.State state = OrderAccounting.stateOf(level, workshop, order);
        helper.assertTrue(state == OrderAccounting.State.UNREACHABLE_ARCHIVE,
                "A wall without a standable spot is named as unreachable archive, got " + state);
        ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
        helper.succeed();
    }

    private static ProductionMachineGameTests.Scene machineScene(GameTestHelper helper, int golems, int cobblestone) {
        return ProductionMachineGameTests.build(helper, golems, ProductionMachineGameTests.smoothStoneTablets(helper), Blocks.FURNACE,
                List.of(FURNACE), true, new ItemStack(Items.COBBLESTONE, cobblestone));
    }

    private static ProductionHandoverGameTests.Scene chestScene(GameTestHelper helper, int golems) {
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, golems, List.of(
                new ProductionHandoverGameTests.Chest(RAW, null, new ItemStack(Items.OAK_LOG, 2)),
                new ProductionHandoverGameTests.Chest(TARGET, null)));
        Productions.enableCraftingFor(scene.workshop());
        return scene;
    }

    /** Places the order, starts its production, and checks the ledger of the logs on every tick. */
    private static void start(GameTestHelper helper, ProductionHandoverGameTests.Scene scene, Order order) {
        Workshops.of(scene.level()).update(scene.workshop(), workshop -> workshop.withOrders(List.of(order)));
        Map<Item, Integer> start = ProductionLedger.start(helper, scene.golems(), scene.players(), scene.workshop(),
                List.of(Items.OAK_LOG));
        Workshop workshop = Workshops.of(scene.level()).get(scene.workshop()).orElseThrow();
        Productions.Result result = Productions.tryStart(scene.level(), workshop, order);
        helper.assertTrue(result.start() == Productions.Start.STARTED, "The production starts, got " + result);
        ProductionLedger.everyTick(helper, ProductionMachineGameTests.END - 2, scene.workshop(), order.id(), scene.golems(), scene.players(), start);
    }

    private static void delivered(GameTestHelper helper, ProductionHandoverGameTests.Scene scene, Order order) {
        int chests = ProductionCraftFlowGameTests.chestCount(helper, TARGET, Items.CHEST);
        helper.assertTrue(chests == 1 && Productions.of(scene.level(), order.id()).isEmpty(), "The chest is delivered, the chest holds " + chests
                + ", production " + Productions.of(scene.level(), order.id()));
        Workshops.of(scene.level()).update(scene.workshop(), workshop -> workshop.withOrders(List.of()));
        helper.succeed();
    }

    private static OrderAccounting.State state(ServerLevel level, UUID workshop, Order order) {
        Workshop found = Workshops.of(level).get(workshop).orElseThrow();
        return OrderAccounting.stateOf(level, found, found.order(order.id()).orElse(order));
    }

    private static Optional<Work> workOf(ProductionMachineGameTests.Scene scene, Order order, GolemEntity golem) {
        return Productions.of(scene.level(), order.id()).flatMap(production -> production.workOf(golem.getUUID()));
    }

    /** The golem that holds a smelting and has fetched nothing for it yet. */
    private static Optional<GolemEntity> claimant(ProductionMachineGameTests.Scene scene, Order order) {
        return scene.scene().golems().stream()
                .filter(golem -> golem.getPouch().isEmpty() && Productions.of(scene.level(), order.id())
                        .flatMap(production -> production.workOf(golem.getUUID())
                                .filter(work -> production.plan().steps().get(work.step()).machine()))
                        .isPresent())
                .findFirst();
    }

    /** The golem that holds a work and items for it. */
    private static Optional<GolemEntity> holder(ProductionMachineGameTests.Scene scene, Order order) {
        return scene.scene().golems().stream()
                .filter(golem -> !golem.isRemoved() && !golem.getPouch().isEmpty() && workOf(scene, order, golem).isPresent())
                .findFirst();
    }

    /** A wall three blocks high on the four sides and the four corners of the cell. */
    private static void ring(GameTestHelper helper, BlockPos centre, Block block) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (x != 0 || z != 0) {
                    helper.setBlock(centre.offset(x, 0, z), block);
                    helper.setBlock(centre.offset(x, 1, z), block);
                    helper.setBlock(centre.offset(x, 2, z), block);
                }
            }
        }
    }
}