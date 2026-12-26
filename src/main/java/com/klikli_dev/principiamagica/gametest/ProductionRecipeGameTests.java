// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloBlockEntity;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Scenes of recipes with a shared intermediate, with the surplus of the crafts back in the storage, with the remainders of a craft back in the storage,
 * with a stock target of an intermediate that stays untouched, with planks partly in the storage and partly crafted, with two independent steps that
 * run in parallel, with an order to the player, and with a workshop that sleeps while its production delivers. Each scene runs the ledger on every
 * tick, over the items of its plan, see {@link ProductionLedger}.
 */
public final class ProductionRecipeGameTests {

    /** The last tick of a crafting scene: the same as the crafting flow's. */
    private static final int END = ProductionCraftFlowGameTests.END;

    /** The chest the scene's first raw items are in: the plain or sorted storage of the scene. */
    private static final BlockPos CHEST = new BlockPos(2, 2, 0);

    /** A second storage chest of the scene. */
    private static final BlockPos SECOND = new BlockPos(2, 2, 4);

    /** The order's place: the catch-all chest of the scenes, see {@link ProductionHandoverGameTests#CATCH_ALL_REL}. */
    private static final BlockPos TARGET = ProductionHandoverGameTests.CATCH_ALL_REL;

    /** Where the workshop's board is sent to sleep: a position far from the test area, in a chunk that is not loaded, as the asleep tests use. */
    private static final BlockPos FAR = new BlockPos(4000, 2, 4000);

    /** How long a workshop sleeps once its production delivers, in ticks. */
    private static final int SLEEP_TICKS = 200;

    /** The slots of a chest: a full chest of dirt leaves no room for the order's chest. */
    private static final int FULL_CHEST_SLOTS = 27;

    private ProductionRecipeGameTests() {
    }

    /**
     * Starts the order of the scene and checks the ledger of the items on every tick until the end of the scene. The workshop crafts once it has started.
     */
    private static Map<Item, Integer> startCrafting(GameTestHelper helper, ProductionHandoverGameTests.Scene scene, Order order, List<Item> items) {
        Workshops.of(scene.level()).update(scene.workshop(), workshop -> workshop.withOrders(List.of(order)));
        Map<Item, Integer> start = ProductionLedger.start(helper, scene.golems(), scene.players(), scene.workshop(), items);
        Productions.Result result = Productions.tryStart(scene.level(), Workshops.of(scene.level()).get(scene.workshop()).orElseThrow(), order);
        helper.assertTrue(result.start() == Productions.Start.STARTED, "The production starts, got " + result.start());
        Productions.enableCraftingFor(scene.workshop());
        ProductionLedger.everyTick(helper, END - 2, scene.workshop(), order.id(), scene.golems(), scene.players(), start);
        return start;
    }

    /**
     * An order of one item: the item as result, one of it.
     */
    private static Order orderOf(ItemStack result) {
        return new Order(UUID.randomUUID(), result, 1, 0, Optional.empty(), Optional.empty(), 0L);
    }

    /**
     * The items of the kind in the storage of the scene: its chests, the order's place included, since it takes what the storage keeps.
     */
    private static int storedCount(GameTestHelper helper, Item item) {
        return countIn(helper, CHEST, item) + countIn(helper, SECOND, item) + countIn(helper, TARGET, item);
    }

    private static int countIn(GameTestHelper helper, BlockPos rel, Item item) {
        return helper.getLevel().getBlockEntity(helper.absolutePos(rel)) instanceof Container container ? container.countItem(item) : 0;
    }

    /**
     * @return whether the silo of the scene holds nothing
     */
    private static boolean siloEmpty(ProductionHandoverGameTests.Scene scene) {
        return scene.level().getBlockEntity(scene.silo()) instanceof SiloBlockEntity silo && silo.used() == 0;
    }

    /**
     * A wooden pickaxe: three planks and two sticks. The sticks are made of two of the planks, and the pickaxe takes the other three. The planks are
     * the shared intermediate of the scene, and they are in the storage: with the stick recipe on the shelf, the plan is two steps deep. Four sticks come
     * out of the craft, and two are left over: the surplus of the crafts goes back into the storage once the production returns.
     */
    public static void sharedPlanksMakeThePickaxeAndSurplusReturns(GameTestHelper helper) {
        ItemStack stickTablet = CraftingGameTests.tablet(helper, Items.OAK_PLANKS, null, null, Items.OAK_PLANKS, null, null, null, null, null);
        ItemStack pickaxeTablet = CraftingGameTests.tablet(helper, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, null, Items.STICK, null,
                null, Items.STICK, null);
        // The planning golem sees its own tablet and the shelves: the pickaxe is its own recipe, the sticks are on the shelf
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 2,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_PLANKS, 5)),
                        new ProductionHandoverGameTests.Chest(TARGET, null)), List.of(pickaxeTablet));
        WorkshopRecipeGameTests.shelf(helper).addTablet(stickTablet);
        Order order = orderOf(new ItemStack(Items.WOODEN_PICKAXE));
        startCrafting(helper, scene, order, List.of(Items.OAK_PLANKS, Items.STICK, Items.WOODEN_PICKAXE));
        helper.runAfterDelay(END - 1, () -> {
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production is done and gone, got "
                    + Productions.of(scene.level(), order.id()));
            helper.assertTrue(countIn(helper, TARGET, Items.WOODEN_PICKAXE) == 1, "The order's place holds the pickaxe, got "
                    + countIn(helper, TARGET, Items.WOODEN_PICKAXE));
            helper.assertTrue(siloEmpty(scene), "The silo is empty once the production returns");
            helper.assertTrue(storedCount(helper, Items.STICK) == 2, "The two surplus sticks are back in the storage, got "
                    + storedCount(helper, Items.STICK));
            helper.assertTrue(storedCount(helper, Items.OAK_PLANKS) == 0, "All five planks are used, got " + storedCount(helper, Items.OAK_PLANKS));
            helper.succeed();
        });
    }

    /**
     * A cake: three milk buckets, two sugar, an egg and three wheat. The sugar is not in the storage, only sugar cane is: a sugar step makes it from the
     * cane, so single-step crafting cannot cover the cake. The craft gives the cake and the three buckets its milk buckets left: the buckets are the
     * cake's remainders, and they go back into the storage with the cake delivered to the order's place.
     */
    public static void cakeReturnsItsBuckets(GameTestHelper helper) {
        ItemStack cakeTablet = CraftingGameTests.tablet(helper, Items.MILK_BUCKET, Items.MILK_BUCKET, Items.MILK_BUCKET,
                Items.SUGAR, Items.EGG, Items.SUGAR, Items.WHEAT, Items.WHEAT, Items.WHEAT);
        ItemStack sugarTablet = CraftingGameTests.tablet(helper, Items.SUGAR_CANE, null, null, null, null, null, null, null, null);
        // Milk buckets stack to one: each bucket is its own stack, as a chest holds them
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 2,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.MILK_BUCKET), new ItemStack(Items.MILK_BUCKET),
                                new ItemStack(Items.MILK_BUCKET), new ItemStack(Items.SUGAR_CANE, 2), new ItemStack(Items.EGG, 1),
                                new ItemStack(Items.WHEAT, 3)),
                        new ProductionHandoverGameTests.Chest(TARGET, null)),
                List.of(cakeTablet));
        WorkshopRecipeGameTests.shelf(helper).addTablet(sugarTablet);
        Order order = orderOf(new ItemStack(Items.CAKE));
        startCrafting(helper, scene, order, List.of(Items.MILK_BUCKET, Items.SUGAR_CANE, Items.SUGAR, Items.EGG, Items.WHEAT, Items.BUCKET, Items.CAKE));
        helper.runAfterDelay(END - 1, () -> {
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production is done and gone, got "
                    + Productions.of(scene.level(), order.id()));
            helper.assertTrue(countIn(helper, TARGET, Items.CAKE) == 1, "The order's place holds the cake, got " + countIn(helper, TARGET, Items.CAKE));
            helper.assertTrue(storedCount(helper, Items.BUCKET) == 3, "The three buckets are back in the storage, got " + storedCount(helper, Items.BUCKET));
            helper.assertTrue(storedCount(helper, Items.SUGAR_CANE) == 0, "The sugar cane is all made into sugar, got "
                    + storedCount(helper, Items.SUGAR_CANE));
            helper.assertTrue(siloEmpty(scene), "The silo is empty once the production returns");
            helper.succeed();
        });
    }

    /**
     * A sorted chest keeps four planks as its stock target, and holds them: the chest of planks is made from logs, and the planks of the chest stay
     * untouched. The chest of two logs is the only raw source.
     */
    public static void stockOfAnIntermediateStaysUntouched(GameTestHelper helper) {
        SealConfig stock = CraftingGameTests.stock(new Item[]{Items.OAK_PLANKS}, 4);
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 2,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, stock, new ItemStack(Items.OAK_PLANKS, 4)),
                        new ProductionHandoverGameTests.Chest(SECOND, null, new ItemStack(Items.OAK_LOG, 2)),
                        new ProductionHandoverGameTests.Chest(TARGET, null)));
        Order order = scene.order(1);
        startCrafting(helper, scene, order, List.of(Items.OAK_LOG, Items.OAK_PLANKS, Items.CHEST));
        helper.runAfterDelay(END - 1, () -> {
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production is done and gone, got "
                    + Productions.of(scene.level(), order.id()));
            helper.assertTrue(countIn(helper, CHEST, Items.OAK_PLANKS) == 4, "The sorted chest keeps its four planks as stock, it holds "
                    + countIn(helper, CHEST, Items.OAK_PLANKS));
            helper.assertTrue(countIn(helper, TARGET, Items.CHEST) == 1, "The order's place holds the chest, got " + countIn(helper, TARGET, Items.CHEST));
            helper.succeed();
        });
    }

    /**
     * A chest made of three planks in the storage and eight more crafted from two logs: the planks the storage holds are taken and crafted alike, and
     * the three planks the storage did not need come back to it once the production returns.
     */
    public static void planksPartlyInStockPartlyCrafted(GameTestHelper helper) {
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 2,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_LOG, 2)),
                        new ProductionHandoverGameTests.Chest(SECOND, null, new ItemStack(Items.OAK_PLANKS, 3)),
                        new ProductionHandoverGameTests.Chest(TARGET, null)));
        Order order = scene.order(1);
        startCrafting(helper, scene, order, List.of(Items.OAK_LOG, Items.OAK_PLANKS, Items.CHEST));
        helper.runAfterDelay(END - 1, () -> {
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production is done and gone, got "
                    + Productions.of(scene.level(), order.id()));
            helper.assertTrue(countIn(helper, TARGET, Items.CHEST) == 1, "The order's place holds the chest, got " + countIn(helper, TARGET, Items.CHEST));
            helper.assertTrue(storedCount(helper, Items.OAK_LOG) == 0, "Both logs are crafted into planks");
            helper.assertTrue(storedCount(helper, Items.OAK_PLANKS) == 3, "The planks the chest did not need are back in the storage, got "
                    + storedCount(helper, Items.OAK_PLANKS));
            helper.assertTrue(siloEmpty(scene), "The silo is empty once the production returns");
            helper.succeed();
        });
    }

    /**
     * A wooden hoe: two planks on top and two sticks below. The planks come from a log, the sticks from two stock planks, so the two steps take nothing
     * from each other: both are on the second level of the plan and run in parallel, with a golem each. The sticks are a surplus of two and the planks
     * are a surplus of two, and they go back into the storage.
     */
    public static void twoIndependentStepsRunInParallel(GameTestHelper helper) {
        ItemStack hoeTablet = CraftingGameTests.tablet(helper, Items.OAK_PLANKS, Items.OAK_PLANKS, null, null, Items.STICK, null, null, Items.STICK, null);
        ItemStack stickTablet = CraftingGameTests.tablet(helper, Items.OAK_PLANKS, null, null, Items.OAK_PLANKS, null, null, null, null, null);
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 2,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_LOG, 2), new ItemStack(Items.OAK_PLANKS, 2)),
                        new ProductionHandoverGameTests.Chest(TARGET, null)), List.of(hoeTablet));
        WorkshopRecipeGameTests.shelf(helper).addTablet(stickTablet);
        Order order = orderOf(new ItemStack(Items.WOODEN_HOE));
        startCrafting(helper, scene, order, List.of(Items.OAK_LOG, Items.OAK_PLANKS, Items.STICK, Items.WOODEN_HOE));
        helper.runAfterDelay(2, () -> {
            Production production = Productions.of(scene.level(), order.id()).orElseThrow();
            long secondLevel = production.plan().steps().stream().filter(step -> step.level() == 2).count();
            helper.assertTrue(secondLevel == 2, "Two steps of the plan are on the second level, got " + secondLevel + " in " + production.plan().steps());
        });
        helper.runAfterDelay(END - 1, () -> {
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production is done and gone, got "
                    + Productions.of(scene.level(), order.id()));
            helper.assertTrue(countIn(helper, TARGET, Items.WOODEN_HOE) == 1, "The order's place holds the hoe, got "
                    + countIn(helper, TARGET, Items.WOODEN_HOE));
            helper.assertTrue(siloEmpty(scene), "The silo is empty once the production returns");
            helper.assertTrue(storedCount(helper, Items.STICK) == 2, "The two surplus sticks are back in the storage, got "
                    + storedCount(helper, Items.STICK));
            helper.succeed();
        });
    }

    /**
     * A chest of planks for the player, not a container: the order goes to the player's delivery record, and the record holds the chest, waiting for
     * its pickup. No chest goes into the order's place, and the silo is empty.
     */
    public static void orderToThePlayerGoesThroughTheRecord(GameTestHelper helper) {
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 2,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_LOG, 2)),
                        new ProductionHandoverGameTests.Chest(TARGET, null)));
        Order order = new Order(UUID.randomUUID(), new ItemStack(Items.CHEST), 1, 0, Optional.empty(),
                Optional.of(scene.players().get(0).getUUID()), 0L, true);
        startCrafting(helper, scene, order, List.of(Items.OAK_LOG, Items.OAK_PLANKS, Items.CHEST));
        helper.runAfterDelay(END - 1, () -> {
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production is done and gone, got "
                    + Productions.of(scene.level(), order.id()));
            helper.assertTrue(countIn(helper, TARGET, Items.CHEST) == 0, "No chest goes into the order's place, got " + countIn(helper, TARGET, Items.CHEST));
            helper.assertTrue(WorkshopToPlayerGameTests.recordedFor(scene.level(), scene.workshop()) == 1,
                    "The delivery record holds the chest, got " + WorkshopToPlayerGameTests.recordedFor(scene.level(), scene.workshop()));
            helper.assertTrue(siloEmpty(scene), "The silo is empty once the production returns");
            helper.succeed();
        });
    }

    /**
     * The workshop's board goes far away while its production waits to deliver, and comes back 200 ticks later, as the asleep tests simulate an
     * unloaded workshop. The order's place is full of dirt, so the finished chest waits in DELIVERING; the dirt is taken out when the workshop wakes, and
     * the chest goes in then. The ledger holds on every tick of the sleep, and the production finishes once the workshop is awake.
     */
    public static void sleepWhileDeliveringKeepsTheLedger(GameTestHelper helper) {
        List<ItemStack> dirt = new ArrayList<>();
        for (int slot = 0; slot < FULL_CHEST_SLOTS; slot++) {
            dirt.add(new ItemStack(Items.DIRT, 64));
        }
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 2,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_LOG, 2)),
                        new ProductionHandoverGameTests.Chest(TARGET, null, dirt.toArray(ItemStack[]::new))));
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop();
        GlobalPos board = Workshops.of(level).get(workshop).flatMap(found -> found.board()).orElseThrow();
        GlobalPos far = GlobalPos.of(level.dimension(), helper.absolutePos(FAR));
        Order order = scene.order(1);
        startCrafting(helper, scene, order, List.of(Items.OAK_LOG, Items.OAK_PLANKS, Items.CHEST));

        // The sleep starts on the first tick the production delivers, so it is never a tick of crafting alone
        boolean[] slept = {false};
        boolean[] woke = {false};
        int[] tick = {0};
        int[] wakeAt = {0};
        helper.onEachTick(() -> {
            tick[0]++;
            Optional<Production> production = Productions.of(level, order.id());
            if (!slept[0] && production.map(found -> found.stage() == Production.Stage.DELIVERING).orElse(false)) {
                slept[0] = true;
                wakeAt[0] = tick[0] + SLEEP_TICKS;
                Workshops.of(level).update(workshop, current -> current.withBoard(Optional.of(far)));
            } else if (slept[0] && !woke[0] && tick[0] >= wakeAt[0]) {
                woke[0] = true;
                Workshops.of(level).update(workshop, current -> current.withBoard(Optional.of(board)));
                if (helper.getLevel().getBlockEntity(helper.absolutePos(TARGET)) instanceof Container container) {
                    container.clearContent();
                }
            }
        });
        helper.runAfterDelay(END - 1, () -> {
            helper.assertTrue(slept[0], "The workshop sleeps while the production delivers");
            helper.assertTrue(woke[0], "The workshop wakes after its sleep");
            helper.assertTrue(Productions.of(level, order.id()).isEmpty(), "The production is done and gone, got " + Productions.of(level, order.id()));
            helper.assertTrue(countIn(helper, TARGET, Items.CHEST) == 1, "The order's place holds the chest, got " + countIn(helper, TARGET, Items.CHEST));
            helper.assertTrue(siloEmpty(scene), "The silo is empty once the production returns");
            helper.succeed();
        });
    }
}
