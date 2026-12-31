// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftContainer;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Start;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWall;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWallShape;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWalls;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The resolving of productions each tick, staggered over a second, and the planning cost: a production that lost its order, its archive, or its owner
 * is resolved, one with items waits to return them, and nothing unloaded is touched. A workshop asks for a plan at most once per second per order.
 */
public final class ProductionResolveGameTests {

    private static final BlockPos ARCHIVE_POS = new BlockPos(8, 2, 0);
    private static final BlockPos FAR = new BlockPos(1000000, 0, 1000000);

    private ProductionResolveGameTests() {
    }

    /**
     * Adds the order to the scene's workshop, as the board has it.
     */
    private static void addOrder(ServerLevel level, ProductionStartGameTests.Scene scene, Order order) {
        Workshops.of(level).update(scene.id(), workshop -> {
            List<Order> orders = new ArrayList<>(workshop.orders());
            orders.add(order);
            return workshop.withOrders(orders);
        });
    }

    /**
     * A started chest production whose order is on the board, and whose archive is owned by it.
     */
    private static Order startedChest(GameTestHelper helper, ProductionStartGameTests.Scene scene) {
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        addOrder(scene.level(), scene, order);
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");
        return order;
    }

    /**
     * An order that is gone from the board ends its production when nothing was collected, and the empty archive is released.
     */
    public static void orderGoneEndsAnEmptyProduction(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        Order order = startedChest(helper, scene);
        Workshops.of(scene.level()).update(scene.id(), workshop -> workshop.removeOrder(order.id()));

        Productions.resolveAll(scene.level());
        helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "A production whose order is gone ends");
        helper.assertTrue(ProductionStartGameTests.archiveSlate(helper).owner().isEmpty(), "Its empty archive is released");
        helper.succeed();
    }

    /**
     * An archive that is gone takes its items with it: the record forgets them, so nothing is left to return, and the production with nothing left ends.
     * The items are the archive's, and they drop with it, see {@link ArchiveSlateBlockEntity}.
     */
    public static void goneArchiveWithItemsEndsAndForgetsThem(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        Order order = startedChest(helper, scene);
        helper.assertTrue(ProductionStartGameTests.archiveSlate(helper).insert(new ItemStack(Items.OAK_LOG), 1) == 1, "The log goes into the slate");
        helper.setBlock(ARCHIVE_POS.above(), Blocks.AIR);

        Productions.resolveAll(scene.level());
        Optional<Production> kept = Productions.of(scene.level(), order.id());
        helper.assertTrue(kept.isEmpty(), "The slate's log left with it: nothing is left to return, got " + kept);
        helper.succeed();
    }

    /**
     * An archive that is gone with nothing collected: the production is removed.
     */
    public static void goneArchiveWithoutItemsEnds(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        Order order = startedChest(helper, scene);
        helper.setBlock(ARCHIVE_POS.above(), Blocks.AIR);

        Productions.resolveAll(scene.level());
        helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "A production with nothing collected ends with its slate");
        helper.succeed();
    }

    /**
     * A loaded archive owned by an order that has no production is released.
     */
    public static void ownerWithoutProductionIsReleased(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.archiveSlate(helper).setOwner(Optional.of(UUID.randomUUID()));

        Productions.resolveAll(scene.level());
        helper.assertTrue(ProductionStartGameTests.archiveSlate(helper).owner().isEmpty(), "An archive with no production behind its owner is released");
        helper.succeed();
    }

    /**
     * Breaking the index unforms the wall; the order returns the items left in its slate to storage from the now unformed slate.
     */
    public static void breakingIndexReturnsItemsFromAnUnformedSlate(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ServerLevel level = scene.level();
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        addOrder(level, scene, order);
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");
        ArchiveSlateBlockEntity slate = ProductionStartGameTests.archiveSlate(helper);
        helper.assertTrue(slate.insert(new ItemStack(Items.OAK_LOG), 1) == 1, "A log goes into the slate");
        helper.assertTrue(Productions.recordFetched(level, order.id(), new ItemStack(Items.OAK_LOG), 1), "The log is in the fetched ledger");

        helper.setBlock(ARCHIVE_POS, Blocks.AIR);
        Productions.resolveAll(level);
        Production kept = Productions.of(level, order.id()).orElseThrow();
        helper.assertTrue(kept.stage() == Production.Stage.RETURNING,
                "Breaking the index turns the production to returning, got " + kept.stage());
        helper.assertTrue(!ArchiveTestSupport.isFormed(helper, ARCHIVE_POS.above()), "The slate is unformed but still there");
        helper.assertTrue(slate.count(new ItemStack(Items.OAK_LOG)) == 1, "The log stays in the unformed slate until a golem returns it");

        helper.startSequence().thenWaitUntil(() -> {
            helper.assertTrue(Productions.of(level, order.id()).isEmpty(), "The returning production ends once the log is back");
            helper.assertTrue(slate.count(new ItemStack(Items.OAK_LOG)) == 0, "The unformed slate is empty");
            helper.assertTrue(logsInChest(helper) == 2, "Both logs are back in the chest, it holds " + logsInChest(helper));
        }).thenSucceed();
    }

    /**
     * A larger wall shrinks when an unclaimed corner is broken; an order whose slate stays in the smaller wall keeps going.
     */
    public static void shrinkingWallKeepsAnOrderInItsStillValidWall(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkMat(helper, scene);
        ArchiveTestSupport.placeWall(helper, ARCHIVE_POS, Direction.SOUTH, 3, 2, 0, 0);
        ArchiveTestSupport.floorWall(helper, ARCHIVE_POS, Direction.SOUTH, 3);
        ServerLevel level = scene.level();
        helper.assertTrue(WorkshopBoards.togglePart(scene.player(), level, scene.board(), helper.absolutePos(ARCHIVE_POS), scene.golem())
                == WorkshopBoards.PartResult.LINKED, "The archive links");
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        addOrder(level, scene, order);
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");
        ArchiveSlateBlockEntity claimed = ProductionStartGameTests.archiveSlate(helper);
        helper.assertTrue(claimed.owner().equals(Optional.of(order.id())), "The order owns the top-left slate");

        helper.setBlock(ARCHIVE_POS.above().east(2), Blocks.AIR);
        ArchiveWall shrunk = ArchiveWalls.formedWall(level, helper.absolutePos(ARCHIVE_POS)).orElseThrow();
        helper.assertTrue(shrunk.shape().equals(new ArchiveWallShape(2, 2, 0, 0)), "The wall shrinks to its remaining 2x2, got " + shrunk.shape());
        Production kept = Productions.of(level, order.id()).orElseThrow();
        helper.assertTrue(kept.stage() == Production.Stage.CRAFTING,
                "An order whose slate stays in the valid smaller wall keeps crafting, got " + kept.stage());
        helper.assertTrue(claimed.owner().equals(Optional.of(order.id())), "The claimed slate keeps its owner");
        helper.succeed();
    }

    /**
     * A real archive wall spanning a chunk boundary: while the other column is unloaded, resolving a production whose slate is in the
     * loaded column leaves it alone. Removing and refilling the wall's loaded index across the unload does not load the other column and
     * leaves the production alone too; when the column loads, the wall is repaired and the production keeps its slate.
     */
    public static void partiallyUnloadedWallIsLeftAlone(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkMat(helper, scene);
        ServerLevel level = scene.level();
        scene.golem().setNoAi(true);
        ArchiveTestSupport.FarWall far = ArchiveTestSupport.allocateFarWall();
        far.forceLoad(level, true);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        addOrder(level, scene, order);
        int[] phase = {0};
        helper.onEachTick(() -> {
            switch (phase[0]) {
                case 0 -> {
                    if (!far.loaded(level)) {
                        return;
                    }
                    ArchiveTestSupport.placeFarWall(level, far);
                    helper.assertTrue(ArchiveWalls.formedWall(level, far.index).isPresent(),
                            "The far 2x2 wall forms across the loaded chunks");
                    Workshops.of(level).update(scene.id(), workshop -> {
                        List<WorkshopPart> parts = new ArrayList<>(workshop.parts());
                        parts.add(new WorkshopPart(far.index, PartKind.ARCHIVE));
                        return workshop.withParts(parts);
                    });
                    helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts on the far wall");
                    Production started = Productions.of(level, order.id()).orElseThrow();
                    ArchiveWall wall = ArchiveWalls.formedWall(level, far.index).orElseThrow();
                    for (BlockPos pos : wall.slatePositions()) {
                        if (level.getBlockEntity(pos) instanceof ArchiveSlateBlockEntity slate) {
                            slate.setOwner(Optional.empty());
                        }
                    }
                    ArchiveSlateBlockEntity loadedSlate = (ArchiveSlateBlockEntity) level.getBlockEntity(far.loadedSlate());
                    helper.assertTrue(loadedSlate != null, "The loaded column's slate is there");
                    loadedSlate.setOwner(Optional.of(order.id()));
                    Workshops.of(level).putProduction(started.withSlates(List.of(far.loadedSlate())));
                    far.forceOtherColumn(level, false);
                    phase[0] = 1;
                }
                case 1 -> {
                    if (!far.otherColumnGone(level)) {
                        return;
                    }
                    helper.assertTrue(level.isLoaded(far.loadedSlate()), "The production's slate is in the loaded column");
                    helper.assertTrue(!far.otherColumnLoaded(level), "The wall's other column is unloaded");
                    ArchiveWall partial = ArchiveWalls.formedWall(level, far.loadedSlate()).orElse(null);
                    helper.assertTrue(partial != null && ArchiveWalls.availability(level, partial) == ArchiveWalls.Availability.UNAVAILABLE,
                            "The wall around the loaded slate is partly unloaded, got " + partial);
                    assertProductionLeftAlone(helper, level, order, far.loadedSlate(), "with the wall partly unloaded");

                    level.getChunkAt(far.index).setBlockState(far.index, Blocks.AIR.defaultBlockState(), 1);
                    helper.assertTrue(!far.otherColumnLoaded(level), "Removing a loaded wall block does not load the other column");
                    assertProductionLeftAlone(helper, level, order, far.loadedSlate(), "after removing a loaded wall block");

                    level.getChunkAt(far.index).setBlockState(far.index, ArchiveTestSupport.indexState(Direction.SOUTH), 1);
                    helper.assertTrue(!far.otherColumnLoaded(level), "Refilling a loaded wall block does not load the other column");
                    assertProductionLeftAlone(helper, level, order, far.loadedSlate(), "after refilling a loaded wall block");
                    far.forceOtherColumn(level, true);
                    phase[0] = 2;
                }
                case 2 -> {
                    if (!far.loaded(level)) {
                        return;
                    }
                    ArchiveWall repaired = ArchiveWalls.formedWall(level, far.index).orElse(null);
                    helper.assertTrue(repaired != null && repaired.shape().equals(new ArchiveWallShape(2, 2, 0, 0)),
                            "The wall removed and refilled across the unload is repaired when the column loads, got " + repaired);
                    for (BlockPos pos : repaired.allBlocks()) {
                        BlockState state = level.getBlockState(pos);
                        helper.assertTrue(state.getBlock() instanceof ArchiveBlock && state.getValue(ArchiveBlock.FORMED),
                                "Every block of the repaired wall is formed, at " + pos);
                    }
                    assertProductionLeftAlone(helper, level, order, far.loadedSlate(), "after the wall is repaired");
                    if (level.getBlockEntity(far.loadedSlate()) instanceof ArchiveSlateBlockEntity loadedSlate) {
                        loadedSlate.setOwner(Optional.empty());
                    }
                    ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
                    far.release(level);
                    phase[0] = 3;
                    helper.succeed();
                }
            }
        });
    }

    private static void assertProductionLeftAlone(GameTestHelper helper, ServerLevel level, Order order, BlockPos slatePos, String when) {
        Productions.resolveAll(level);
        Production kept = Productions.of(level, order.id()).orElseThrow();
        helper.assertTrue(kept.stage() == Production.Stage.CRAFTING,
                "The production is left alone " + when + ", got " + kept.stage());
        helper.assertTrue(kept.slates().equals(List.of(slatePos)), "The production keeps its loaded slate " + when);
        helper.assertTrue(level.getBlockEntity(slatePos) instanceof ArchiveSlateBlockEntity slate
                        && slate.owner().equals(Optional.of(order.id())),
                "The loaded slate keeps its owner " + when);
    }

    /**
     * Returning from a stand spot only returns slates whose production belongs to the golem's workshop. Two walls face each other across the
     * spot; the other workshop's returning slate is left alone by both the read-only check and the return.
     */
    public static void returningOnlyTouchesTheGolemsWorkshop(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper);
        ProductionStartGameTests.linkMat(helper, scene);
        ServerLevel level = scene.level();
        BlockPos indexA = new BlockPos(2, 2, 2);
        BlockPos indexB = new BlockPos(3, 2, 4);
        ArchiveTestSupport.placeWall(helper, indexA, Direction.SOUTH, 2, 2, 0, 0);
        ArchiveTestSupport.placeWall(helper, indexB, Direction.NORTH, 2, 2, 0, 0);
        BlockPos otherSlatePos = helper.absolutePos(new BlockPos(2, 2, 4));
        ArchiveSlateBlockEntity otherSlate = (ArchiveSlateBlockEntity) level.getBlockEntity(otherSlatePos);
        helper.assertTrue(otherSlate != null, "The other workshop's wall has its bottom slate");
        helper.assertTrue(otherSlate.insert(new ItemStack(Items.DIRT), 5) == 5, "The other slate holds five dirt");
        UUID otherOrder = UUID.randomUUID();
        UUID otherWorkshop = UUID.randomUUID();
        helper.assertTrue(!otherWorkshop.equals(scene.id()), "The second workshop is a different workshop");
        otherSlate.setOwner(Optional.of(otherOrder));
        Workshops.of(level).putProduction(new Production(otherOrder, otherWorkshop, otherWorkshop,
                ProductionRecordGameTests.planksPlan(), Production.Stage.RETURNING, List.of(otherSlatePos),
                List.of(), List.of(), List.of(), List.of()));
        BlockPos spot = helper.absolutePos(new BlockPos(2, 2, 3));
        List<CraftContainer> containers = Productions.linkedContainers(level, scene.golem());
        GolemEntity golem = scene.golem();
        helper.assertTrue(!Productions.returnableFrom(level, golem, otherSlatePos, containers),
                "A slate of another workshop is not returnable");
        helper.assertTrue(!Productions.returnableFromSpot(level, golem, spot, containers),
                "The shared stand spot does not report the other workshop's returning slate");
        helper.assertTrue(Productions.returnFromSlate(level, golem, otherSlatePos, containers) == 0,
                "Returning directly from another workshop's slate takes nothing");
        helper.assertTrue(Productions.returnFromSpot(level, golem, spot, containers) == 0,
                "Returning at the shared stand spot leaves the other workshop's slate alone");
        helper.assertTrue(otherSlate.count(new ItemStack(Items.DIRT)) == 5, "The other workshop's slate keeps its five dirt");
        helper.assertTrue(golem.getPouch().isEmpty(), "The golem of the first workshop took nothing");
        Workshops.of(level).removeProduction(otherOrder);
        ProductionCollectGameTests.cleanUp(level, scene.id(), otherOrder);
        helper.succeed();
    }

    private static int logsInChest(GameTestHelper helper) {
        if (!(helper.getLevel().getBlockEntity(helper.absolutePos(ProductionStartGameTests.chestPos())) instanceof Container chest)) {
            return 0;
        }
        int total = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            if (chest.getItem(slot).is(Items.OAK_LOG)) {
                total += chest.getItem(slot).getCount();
            }
        }
        return total;
    }

    /**
     * A production whose archive is unloaded is left alone, even when its order is gone.
     */
    public static void unloadedArchiveIsLeftAlone(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        UUID order = UUID.randomUUID();
        Production production = new Production(order, scene.id(), scene.id(), ProductionRecordGameTests.planksPlan(),
                Production.Stage.CRAFTING, List.of(FAR), List.of(), List.of(), List.of(), List.of());
        Workshops.of(scene.level()).putProduction(production);

        Productions.resolveAll(scene.level());
        helper.assertTrue(Productions.of(scene.level(), order).isPresent(), "A production with an unloaded archive is left alone");
        Workshops.of(scene.level()).removeProduction(order);
        helper.succeed();
    }

    /**
     * A production of a workshop whose board is unloaded is left alone, even when its order is gone.
     */
    public static void unloadedBoardIsLeftAlone(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        Order order = startedChest(helper, scene);
        Workshop original = scene.workshop();
        Workshops.of(scene.level()).update(scene.id(), workshop -> workshop.removeOrder(order.id()).withBoard(
                Optional.of(GlobalPos.of(scene.level().dimension(), FAR))));

        Productions.resolveAll(scene.level());
        helper.assertTrue(Productions.of(scene.level(), order.id()).isPresent(), "A production of an unloaded board is left alone");
        Workshops.of(scene.level()).update(scene.id(), workshop -> workshop.withBoard(original.board()));
        helper.succeed();
    }

    /**
     * Each order is resolved once in every second: over twenty ticks an order is due exactly once.
     */
    public static void resolvingIsStaggeredOverASecond(GameTestHelper helper) {
        for (int order = 0; order < 10; order++) {
            UUID id = UUID.randomUUID();
            int due = 0;
            for (long tick = 0; tick < 20; tick++) {
                if (Productions.dueAt(id, tick)) {
                    due++;
                }
            }
            helper.assertTrue(due == 1, "An order is due once in a second, got " + due);
        }
        helper.succeed();
    }

    /**
     * Asking for the same order many times in one second plans at most once.
     */
    public static void planningIsAskedOncePerSecond(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper);
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        int before = Productions.plans();
        for (int ask = 0; ask < 50; ask++) {
            Productions.ask(scene.level(), scene.workshop(), order);
        }
        int planned = Productions.plans() - before;
        helper.assertTrue(planned <= 1, "Fifty asks in one second plan at most once, got " + planned);
        helper.succeed();
    }

    /**
     * A workshop without an archive never plans: its asks are refused before any plan is made.
     */
    public static void workshopWithoutArchiveNeverPlans(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        int before = Productions.plans();
        for (int ask = 0; ask < 5; ask++) {
            helper.assertTrue(Productions.ask(scene.level(), scene.workshop(), order).start() == Start.NO_PARTS, "Without an archive nothing is planned");
        }
        helper.assertTrue(Productions.plans() == before, "No plan is made without an archive");
        helper.succeed();
    }

    /**
     * An idle workshop, with a golem, an archive and a mat but no order, costs no plan while it is resolved: a second of resolving with nothing to do makes
     * no plan at all.
     */
    public static void idleWorkshopCostsNoPlan(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        int before = Productions.plans();
        for (int tick = 0; tick < 20; tick++) {
            Productions.resolveAll(scene.level());
        }
        helper.assertTrue(Productions.plans() == before, "An idle workshop plans nothing, got " + (Productions.plans() - before));
        helper.succeed();
    }
}
