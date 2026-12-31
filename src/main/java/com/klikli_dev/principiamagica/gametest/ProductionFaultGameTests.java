// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftContainer;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftClaim;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.StorageIndex;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Start;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The faults of the first productions slices: the other dimensions, the refusals that were kept too long, the reservation's cost, the places of the
 * crafting and returning productions, and the one rule of kind that the reservation uses, the plan's exact components.
 */
public final class ProductionFaultGameTests {

    private static final BlockPos CHEST_POS = new BlockPos(2, 2, 0);
    private static final BlockPos DESK_POS = new BlockPos(8, 2, 4);
    private static final BlockPos DESK_TWO_POS = new BlockPos(8, 2, 6);
    private static final BlockPos OWN_CHEST_POS = new BlockPos(6, 2, 6);
    /**
     * Relative positions one block above the bottom of the nether: the test area is below the nether's build height, so the dimension tests use these,
     * whose absolute height is the nether's too.
     */
    private static final BlockPos HIGH_ARCHIVE = new BlockPos(0, 60, 0);
    private static final BlockPos HIGH_BOARD = new BlockPos(2, 60, 0);
    private static final BlockPos HIGH_CHEST = new BlockPos(4, 60, 0);

    /**
     * How long a refused answer may be kept when nothing it depends on changes. A few seconds: the storage's contents do not bump its revision.
     */
    private static final int ASK_KEPT_TICKS = 60;

    /**
     * One second in ticks: the least time between two plans of one order.
     */
    private static final int SECOND = 20;

    private ProductionFaultGameTests() {
    }

    private static ServerLevel nether(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(Level.NETHER);
    }

    /**
     * An order that is on a workshop's board, for the productions that are put by hand.
     */
    private static Order fakeOrder() {
        return new Order(UUID.randomUUID(), new ItemStack(Items.CHEST), 1, 0, Optional.empty(), Optional.empty(), 0L, false);
    }

    /**
     * The plan of two oak logs, complete: the raw items are the only part the production reads.
     */
    private static ProductionPlan logsPlan() {
        return plan(List.of(new Amount(new ItemStack(Items.OAK_LOG), 2)));
    }

    /**
     * The workshop's archive and mat, and a started chest production of two logs, as the start tests build it.
     */
    private static ProductionStartGameTests.Scene startedChest(GameTestHelper helper, Order[] order) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        order[0] = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(order[0]).start() == Start.STARTED, "The first chest starts");
        return scene;
    }

    /**
     * Dimensions: a production of the overworld is resolved by the overworld only. The nether has a loaded chunk with no archive at the production's
     * archive position: the production must not end because of it.
     */
    public static void otherDimensionDoesNotEndTheProduction(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel nether = nether(helper);
        WorkshopBuiltPartsGameTests.placeArchiveWall(helper, HIGH_ARCHIVE);
        BlockPos index = helper.absolutePos(HIGH_ARCHIVE);
        BlockPos slate = helper.absolutePos(HIGH_ARCHIVE.above());
        BlockPos board = helper.absolutePos(HIGH_BOARD);
        // Both are loaded in the nether too: then the nether would see the overworld's wall as gone, if it resolved the production
        nether.getChunkAt(index);
        nether.getChunkAt(board);

        UUID workshop = UUID.randomUUID();
        Order order = fakeOrder();
        // The wall index is a part of the workshop: an archive wall that is not linked is unlinked, and a production that holds its slate returns, see Productions.resolve
        Workshops.of(level).put(Workshop.empty(workshop).withBoard(Optional.of(GlobalPos.of(level.dimension(), board))).withOrders(List.of(order))
                .withParts(List.of(new WorkshopPart(index, PartKind.ARCHIVE, Optional.empty()))));
        Workshops.of(level).putProduction(new Production(order.id(), workshop, UUID.randomUUID(), logsPlan(), Production.Stage.CRAFTING,
                List.of(slate), List.of(), List.of(), List.of(), List.of()));

        Productions.resolveAll(nether);
        boolean kept = Productions.of(level, order.id()).isPresent();
        Productions.resolveAll(level);
        boolean keptHere = Productions.of(level, order.id()).isPresent();
        Workshops.of(level).removeProduction(order.id());
        Workshops.of(level).remove(workshop);
        helper.assertTrue(kept, "A production of the overworld is not ended by the nether's resolving");
        helper.assertTrue(keptHere, "The overworld keeps its production");
        helper.succeed();
    }

    /**
     * Dimensions: the places of a workshop are its own orrery and the water clocks around it. Two places in the overworld stay two, whatever level counts
     * them.
     */
    public static void placesAreTheDesksOfTheWorkshopsLevel(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.addParallelOrder(helper, scene);
        helper.assertTrue(Productions.placesOf(scene.level(), scene.workshop()) == 2, "An orrery and a water clock are two places in the overworld");
        helper.assertTrue(Productions.placesOf(nether(helper), scene.workshop()) == 2,
                "The nether counts the workshop's orrery and water clock in the overworld, got " + Productions.placesOf(nether(helper), scene.workshop()));
        helper.succeed();
    }

    /**
     * Dimensions: a reservation is for the containers of the storage's dimension. The storage's chest, seen from the nether at the same position, is
     * not a container of the storage, so nothing is reserved in it.
     */
    public static void reservationIsOnlyForTheStoragesDimension(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel nether = nether(helper);
        BlockPos chest = helper.absolutePos(HIGH_CHEST);
        StorageGameTests.chest(helper, HIGH_CHEST, new ItemStack(Items.OAK_LOG, 2));
        nether.getChunkAt(chest);
        nether.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
        ContainerAccess.containerAt(nether, chest).setItem(0, new ItemStack(Items.OAK_LOG, 2));

        UUID workshop = UUID.randomUUID();
        List<ContainerLink> links = List.of(new ContainerLink(chest, Direction.UP, ContainerRole.BOTH));
        Workshops.of(level).put(Workshop.empty(workshop)
                .withBoard(Optional.of(GlobalPos.of(level.dimension(), helper.absolutePos(HIGH_BOARD))))
                .withLinks(links));
        UUID order = UUID.randomUUID();
        Workshops.of(level).putProduction(new Production(order, workshop, workshop, logsPlan(), Production.Stage.CRAFTING, List.of(), List.of(), List.of(), List.of(), List.of()));

        ItemStack log = new ItemStack(Items.OAK_LOG);
        List<CraftContainer> overworldContainers = new StorageIndex(level, Workplace.EMPTY.withLinks(links)).linked();
        List<CraftContainer> netherContainers = new StorageIndex(nether, Workplace.EMPTY.withLinks(links)).linked();
        int overworldReserved = overworldContainers.isEmpty() ? -1 : Productions.reservedAt(level, overworldContainers.get(0), log);
        int netherReserved = netherContainers.isEmpty() ? -1 : Productions.reservedAt(nether, netherContainers.get(0), log);
        Workshops.of(level).removeProduction(order);
        Workshops.of(level).remove(workshop);

        helper.assertTrue(overworldReserved == 2, "The overworld chest reserves both logs, got " + overworldReserved);
        helper.assertTrue(netherReserved == 0, "The nether chest of the same position reserves nothing, got " + netherReserved);
        helper.succeed();
    }

    /**
     * Refusals: a refused NO_PLACE is asked again once the production that held the place has ended, within a few seconds.
     */
    public static void noPlaceIsAskedAgainAfterTheProductionEnds(GameTestHelper helper) {
        Order[] first = new Order[1];
        ProductionStartGameTests.Scene scene = startedChest(helper, first);
        Order second = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(Productions.ask(scene.level(), scene.workshop(), second).start() == Start.NO_PLACE, "The second chest has no place");

        Productions.end(scene.level(), first[0].id());
        helper.runAfterDelay(SECOND + 5, () -> {
            Productions.Result result = Productions.ask(scene.level(), scene.workshop(), second);
            helper.assertTrue(result.start() == Start.STARTED, "After the first ends, the second starts, got " + result);
            helper.succeed();
        });
    }

    /**
     * Refusals: a refused MISSING is asked again when the items arrive in the storage. The contents do not bump the revision, so the answer expires.
     */
    public static void missingIsAskedAgainWhenTheItemsArrive(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper);
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(Productions.ask(scene.level(), scene.workshop(), order).start() == Start.MISSING, "Without logs the chest is missing");

        ContainerAccess.containerAt(scene.level(), helper.absolutePos(CHEST_POS)).setItem(0, new ItemStack(Items.OAK_LOG, 2));
        helper.runAfterDelay(ASK_KEPT_TICKS + 5, () -> {
            Productions.Result result = Productions.ask(scene.level(), scene.workshop(), order);
            helper.assertTrue(result.start() == Start.STARTED, "With logs in the storage the chest starts, got " + result);
            helper.succeed();
        });
    }

    /**
     * Refusals: a refused NO_PARTS is asked again once the archive is linked.
     */
    public static void noPartsIsAskedAgainAfterTheArchiveIsLinked(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(Productions.ask(scene.level(), scene.workshop(), order).start() == Start.NO_PARTS, "Without an archive there are no parts");

        ProductionStartGameTests.linkArchive(helper, scene);
        helper.runAfterDelay(SECOND + 5, () -> {
            Productions.Result result = Productions.ask(scene.level(), scene.workshop(), order);
            helper.assertTrue(result.start() == Start.STARTED, "With the archive linked the chest starts, got " + result);
            helper.succeed();
        });
    }

    /**
     * Refusals: a refused NO_ARCHIVE_SPACE is asked again once the owner of the archive has ended.
     */
    public static void noArchiveSpaceIsAskedAgainAfterTheOwnerEnds(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 4));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ProductionStartGameTests.addParallelOrder(helper, scene);
        Order first = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(first).start() == Start.STARTED, "The first chest starts");
        // The first order owns one slate; the other two hold items without an owner, so the wall has no free slate
        ProductionStartGameTests.archiveSlate(helper).owner().orElseThrow();
        ArchiveTestSupport.slateAt(helper, new BlockPos(8, 3, 0).east()).insert(new ItemStack(Items.DIRT), 1);
        ArchiveTestSupport.slateAt(helper, new BlockPos(8, 2, 0).east()).insert(new ItemStack(Items.DIRT), 1);
        Order second = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(Productions.ask(scene.level(), scene.workshop(), second).start() == Start.NO_ARCHIVE_SPACE, "The wall has no free slate");

        Productions.end(scene.level(), first.id());
        helper.runAfterDelay(SECOND + 5, () -> {
            Productions.Result result = Productions.ask(scene.level(), scene.workshop(), second);
            helper.assertTrue(result.start() == Start.STARTED, "After the first ends the second starts, got " + result);
            helper.succeed();
        });
    }

    /**
     * Refusals: a refused BUSY is asked again once the golems' claim for the order is gone.
     */
    public static void busyIsAskedAgainAfterTheClaimEnds(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        UUID workshop = scene.workshop().id();
        UUID golem = scene.golem().getUUID();
        Workshops.of(scene.level()).setClaim(workshop, golem,
                new CraftClaim(new CraftPurpose.Order(order.id(), helper.absolutePos(CHEST_POS)), new ItemStack(Items.CHEST), 1));
        helper.assertTrue(Productions.ask(scene.level(), scene.workshop(), order).start() == Start.BUSY, "A claimed order is busy");

        Workshops.of(scene.level()).clearClaim(workshop, golem);
        helper.runAfterDelay(ASK_KEPT_TICKS + 5, () -> {
            Productions.Result result = Productions.ask(scene.level(), scene.workshop(), order);
            helper.assertTrue(result.start() == Start.STARTED, "Without the claim the chest starts, got " + result);
            helper.succeed();
        });
    }

    /**
     * Refusals: a change is seen at once, but an order is planned at most once a second. An archive linked after a refusal is seen a second later.
     */
    public static void changesAreSeenAtMostOncePerSecond(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(Productions.ask(scene.level(), scene.workshop(), order).start() == Start.NO_PARTS, "Without an archive there are no parts");

        ProductionStartGameTests.linkArchive(helper, scene);
        int before = Productions.plans();
        helper.assertTrue(Productions.ask(scene.level(), scene.workshop(), order).start() == Start.NO_PARTS,
                "Within the second the refusal is kept");
        helper.assertTrue(Productions.plans() == before, "No plan is made within the second");
        helper.runAfterDelay(SECOND + 1, () -> {
            Productions.Result result = Productions.ask(scene.level(), scene.workshop(), order);
            helper.assertTrue(result.start() == Start.STARTED, "After the second the change is seen, got " + result);
            helper.succeed();
        });
    }

    /**
     * Places: a production that crafts takes its place, as one that collects does.
     */
    public static void craftingProductionTakesThePlace(GameTestHelper helper) {
        Order[] first = new Order[1];
        ProductionStartGameTests.Scene scene = startedChest(helper, first);
        Production production = Productions.of(scene.level(), first[0].id()).orElseThrow();
        Workshops.of(scene.level()).putProduction(production.withStage(Production.Stage.CRAFTING));

        Order second = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(second).start() == Start.NO_PLACE,
                "A crafting production holds the only place, got " + scene.tryStart(second));
        helper.succeed();
    }

    /**
     * Places: a production that returns its items takes no place.
     */
    public static void returningProductionTakesNoPlace(GameTestHelper helper) {
        Order[] first = new Order[1];
        ProductionStartGameTests.Scene scene = startedChest(helper, first);
        Production production = Productions.of(scene.level(), first[0].id()).orElseThrow();
        Workshops.of(scene.level()).putProduction(production.withStage(Production.Stage.RETURNING));

        Order second = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(second).start() != Start.NO_PLACE,
                "A returning production takes no place, got " + scene.tryStart(second));
        helper.succeed();
    }

    /**
     * Cost: the reservation of a storage is computed once, not per container and kind. Twenty containers and thirty kinds, all in one tick: the
     * storage is indexed once, and every reservation adds up to the plan's outstanding amount of its kind.
     */
    public static void reservationIndexesTheStorageOnce(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper);
        ServerLevel level = scene.level();
        List<Item> kinds = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item != Items.AIR && kinds.size() < 30) {
                kinds.add(item);
            }
        }

        List<ContainerLink> links = new ArrayList<>();
        List<List<ItemStack>> stacks = new ArrayList<>();
        for (int index = 0; index < 20; index++) {
            BlockPos rel = new BlockPos(index % 8, 2, 2 + index / 8);
            links.add(StorageGameTests.link(helper, rel, ContainerRole.BOTH));
            stacks.add(new ArrayList<>());
        }
        for (int kind = 0; kind < kinds.size(); kind++) {
            stacks.get(kind % 20).add(new ItemStack(kinds.get(kind), 3));
        }
        for (int index = 0; index < 20; index++) {
            StorageGameTests.chest(helper, new BlockPos(index % 8, 2, 2 + index / 8), stacks.get(index).toArray(ItemStack[]::new));
        }

        Workshops.of(level).setLinks(scene.id(), links);
        List<Amount> raw = new ArrayList<>();
        for (Item item : kinds) {
            raw.add(new Amount(new ItemStack(item), 3));
        }
        Production production = new Production(UUID.randomUUID(), scene.id(), scene.id(), plan(raw), Production.Stage.CRAFTING, List.of(), List.of(), List.of(), List.of(), List.of());
        Workshops.of(level).putProduction(production);

        List<CraftContainer> containers = new StorageIndex(level, Workplace.EMPTY.withLinks(links)).linked();
        helper.assertTrue(containers.size() == 20, "Twenty containers, got " + containers.size());
        // Per workshop: the other scenes index their own workshops, which do not count here
        int before = Productions.indexesOf(scene.id());
        for (Item item : kinds) {
            int reserved = 0;
            for (CraftContainer container : containers) {
                reserved += Productions.reservedAt(level, container, new ItemStack(item));
            }
            helper.assertTrue(reserved == 3, "Each kind reserves its three items, got " + reserved + " for " + item);
        }
        int builds = Productions.indexesOf(scene.id()) - before;
        helper.assertTrue(builds <= 1, "The storage is indexed once for 600 reservations, got " + builds + " index builds");
        helper.succeed();
    }

    /**
     * Kinds: the reservation uses the plan's exact components. A damaged pickaxe of the storage is not the plan's undamaged pickaxe, so nothing is
     * reserved for it.
     */
    public static void reservationUsesTheExactComponents(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper);
        ServerLevel level = scene.level();
        ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
        ItemStack damaged = pickaxe.copy();
        damaged.setDamageValue(5);
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, OWN_CHEST_POS, damaged);
        List<ContainerLink> links = List.of(StorageGameTests.link(helper, OWN_CHEST_POS, ContainerRole.BOTH));
        Workshops.of(level).setLinks(scene.id(), links);
        Workshops.of(level).putProduction(new Production(UUID.randomUUID(), scene.id(), scene.id(), plan(List.of(new Amount(pickaxe, 1))),
                Production.Stage.CRAFTING, List.of(), List.of(), List.of(), List.of(), List.of()));

        List<CraftContainer> containers = new StorageIndex(level, Workplace.EMPTY.withLinks(links)).linked();
        helper.assertTrue(containers.size() == 1, "One chest of the storage");
        helper.assertTrue(Productions.reservedAt(level, containers.get(0), pickaxe) == 0,
                "A damaged pickaxe is not the plan's pickaxe, got " + Productions.reservedAt(level, containers.get(0), pickaxe));
        helper.succeed();
    }

    /**
     * Kinds: two stacks of one item that differ by their name are two kinds: the plan's named pickaxe is reserved, the plain one is not.
     */
    public static void namedStackIsNotThePlainOne(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper);
        ServerLevel level = scene.level();
        ItemStack plain = new ItemStack(Items.IRON_PICKAXE);
        ItemStack named = new ItemStack(Items.IRON_PICKAXE);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Named"));
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, OWN_CHEST_POS, plain, named);
        List<ContainerLink> links = List.of(StorageGameTests.link(helper, OWN_CHEST_POS, ContainerRole.BOTH));
        Workshops.of(level).setLinks(scene.id(), links);
        Workshops.of(level).putProduction(new Production(UUID.randomUUID(), scene.id(), scene.id(), plan(List.of(new Amount(named, 1))),
                Production.Stage.CRAFTING, List.of(), List.of(), List.of(), List.of(), List.of()));

        CraftContainer container = new StorageIndex(level, Workplace.EMPTY.withLinks(links)).linked().get(0);
        helper.assertTrue(Productions.reservedAt(level, container, named) == 1, "The named pickaxe is reserved");
        helper.assertTrue(Productions.reservedAt(level, container, plain) == 0, "The plain pickaxe is not reserved");
        helper.succeed();
    }

    /**
     * A plan with the given raw items, complete, for the productions of the fault tests. Only its raw items are read here.
     */
    private static ProductionPlan plan(List<Amount> raw) {
        return new ProductionPlan(ProductionPlan.Outcome.COMPLETE, new ItemStack(Items.CHEST), 1, 1, 1, raw.size(), raw, List.of(), List.of(),
                List.of());
    }
}
