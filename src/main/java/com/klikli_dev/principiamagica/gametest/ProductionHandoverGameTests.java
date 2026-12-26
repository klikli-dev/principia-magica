// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloBlockEntity;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * Scenes in which a golem is killed on the tick it takes from a chest, hands over to a silo, takes from a silo or returns to a chest; a double chest; a
 * sorted container with a stock target; a save and load while returning; and three golems returning at once. Every scene checks the ledger of the logs on
 * every tick, see {@link ProductionLedger}.
 */
public final class ProductionHandoverGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    /** The tick every scene finishes on; the ledger is checked on every tick before it. */
    static final int FINISH = 1400;
    /** The tick the production is cancelled on, once it has collected its logs. */
    private static final int CANCEL = 600;
    private static final BlockPos BOARD = new BlockPos(4, 2, 0);
    private static final BlockPos SILO = new BlockPos(8, 2, 0);
    private static final BlockPos MAT = new BlockPos(8, 2, 2);
    private static final BlockPos[] GOLEMS = {new BlockPos(0, 2, 0), new BlockPos(0, 2, 2), new BlockPos(0, 2, 4)};

    private ProductionHandoverGameTests() {
    }

    /**
     * A chest of the scene: its position, its stock target when it is sorted, and its stacks.
     *
     * @param rel    the position of the chest, relative to the test
     * @param config the seal of a sorted chest, or null for a plain chest
     * @param stacks the stacks of the chest's first slots
     */
    record Chest(BlockPos rel, SealConfig config, ItemStack... stacks) {
    }

    /**
     * The scene: the workshop with its golems, the chests, the silo and the mat, and the absolute positions the checks use.
     *
     * @param level    the level of the test
     * @param workshop the workshop
     * @param players  the players of the scene, whose inventories the ledger counts
     * @param golems   the golems, the first one owned by the player
     * @param chests   the chests, absolute
     * @param silo     the silo, absolute
     */
    record Scene(ServerLevel level, UUID workshop, List<ServerPlayer> players, List<GolemEntity> golems, List<BlockPos> chests, BlockPos silo) {

        Order order(int amount) {
            return new Order(UUID.randomUUID(), new ItemStack(Items.CHEST), amount, 0, Optional.empty(), Optional.empty(), 0L);
        }

        /** The logs of the chest at the index. */
        int logsIn(int index) {
            return countLogs(this.level.getBlockEntity(this.chests.get(index)));
        }

        int logsInSilo() {
            return this.level.getBlockEntity(this.silo) instanceof SiloBlockEntity silo ? silo.count(new ItemStack(Items.OAK_LOG)) : 0;
        }
    }

    /**
     * Builds the scene: the chests, the golems, the workshop with its board and shelf, a silo and a mat, all linked. Every golem is connected to the
     * workshop and shares its storage.
     */
    /** The chest at this position, when a scene lists one, is linked as supply and deposit, so it takes results such as an order's target. */
    static final BlockPos CATCH_ALL_REL = new BlockPos(2, 2, 2);

    static Scene build(GameTestHelper helper, int golemCount, List<Chest> chests) {
        return build(helper, golemCount, chests, List.of(ProductionStartGameTests.chestTablet(helper)));
    }

    /**
     * Builds the scene as {@link #build(GameTestHelper, int, List)} does, but the golems carry the tablets of the list: golem n carries the tablet at
     * n modulo the size of the list. The planner knows the recipes of the golems' tablets, so a scene whose recipes are not chests names them here.
     */
    static Scene build(GameTestHelper helper, int golemCount, List<Chest> chests, List<ItemStack> tablets) {
        StorageGameTests.buildFloor(helper);
        // The silo and the mats stand past the edge of that floor. Without floor under and around them, a golem that stands beside one of them picks a
        // cell two blocks down, drops off the floor and can no longer reach the chests
        for (int x = SILO.getX(); x <= SILO.getX() + 1; x++) {
            for (int z = 0; z <= 7; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        List<ContainerLink> links = new ArrayList<>();
        List<BlockPos> absolute = new ArrayList<>();
        for (Chest chest : chests) {
            if (chest.config() != null) {
                CraftingGameTests.sortedChest(helper, chest.rel(), chest.config(), chest.stacks());
            } else {
                StorageGameTests.chest(helper, chest.rel(), chest.stacks());
            }
            links.add(CraftingGameTests.link(helper, chest.rel(), chest.rel().equals(CATCH_ALL_REL) || chest.config() != null || chest.stacks().length == 0
                    ? ContainerRole.BOTH : ContainerRole.SUPPLY));
            absolute.add(helper.absolutePos(chest.rel()));
        }

        GolemEntity first = CraftingGameTests.craftingGolem(helper, GOLEMS[0], links, tablets.get(0));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, first);
        WorkshopRecipeGameTests.workshopWithShelf(helper, first, player);
        WorkshopRecipeGameTests.shelf(helper).addTablet(CraftingGameTests.tablet(helper, Items.OAK_LOG, null, null, null, null, null, null, null, null));
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD);
        UUID workshop = WorkshopBoards.at(level, board).orElseThrow().id();
        Productions.enableFor(workshop);

        List<GolemEntity> golems = new ArrayList<>();
        golems.add(first);
        for (int index = 1; index < golemCount; index++) {
            GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEMS[index], links, tablets.get(index % tablets.size()));
            golem.setOwnerUUID(player.getUUID());
            helper.assertTrue(WorkshopBoards.connect(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "A golem connects");
            golems.add(golem);
        }

        WorkshopBuiltPartsGameTests.placeSilo(helper, SILO);
        BlockPos silo = helper.absolutePos(SILO);
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, silo, first) == WorkshopBoards.PartResult.LINKED, "The silo links");
        helper.setBlock(MAT, BlockRegistry.WORK_MAT.get());
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, helper.absolutePos(MAT), first) == WorkshopBoards.PartResult.LINKED,
                "The mat links");
        return new Scene(level, workshop, List.of(player), golems, absolute, silo);
    }

    /**
     * Starts the order's production, and checks the ledger on every tick up to {@link #FINISH}.
     */
    static Order start(GameTestHelper helper, Scene scene, Order order) {
        Workshops.of(scene.level()).update(scene.workshop(), workshop -> workshop.withOrders(List.of(order)));
        Map<Item, Integer> start = ProductionLedger.start(helper, scene.golems(), scene.players(), scene.workshop(), List.of(Items.OAK_LOG));
        helper.assertTrue(Productions.tryStart(scene.level(), Workshops.of(scene.level()).get(scene.workshop()).orElseThrow(), order).start()
                == Productions.Start.STARTED, "The production starts");
        // The last check is a tick before the final tick, which the scene's own checks use and then succeed on: succeeding discards the items
        ProductionLedger.everyTick(helper, FINISH - 2, scene.workshop(), order.id(), scene.golems(), scene.players(), start);
        return order;
    }

    /**
     * Kills the golem on the first tick of the window in which the condition holds, once. The condition is looked at on every tick of the window, so its
     * state is kept by the caller and updated on every call.
     */
    static void killWhen(GameTestHelper helper, GolemEntity golem, int from, BooleanSupplier when) {
        boolean[] done = {false};
        for (int tick = from; tick < FINISH; tick++) {
            helper.runAfterDelay(tick, () -> {
                boolean holds = when.getAsBoolean();
                if (!done[0] && holds && !golem.isRemoved()) {
                    done[0] = true;
                    LOGGER.info("Killing the golem of the scene");
                    golem.kill(helper.getLevel());
                }
            });
        }
    }

    /**
     * Encodes the workshops and decodes them again: all productions are there, and the saved form of each production of the workshop is the same after
     * the load.
     */
    static void saveAndLoad(GameTestHelper helper, ServerLevel level, UUID workshop) {
        Tag saved = Workshops.CODEC.encodeStart(NbtOps.INSTANCE, Workshops.of(level)).getOrThrow();
        Workshops back = Workshops.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        helper.assertTrue(back.productions().size() == Workshops.of(level).productions().size(), "All productions are saved and loaded");
        for (Production production : Workshops.of(level).productions()) {
            if (production.workshop().equals(workshop)) {
                Tag first = Production.CODEC.encodeStart(NbtOps.INSTANCE, production).getOrThrow();
                Production decoded = Production.CODEC.parse(NbtOps.INSTANCE, first).getOrThrow();
                Tag second = Production.CODEC.encodeStart(NbtOps.INSTANCE, decoded).getOrThrow();
                helper.assertTrue(first.equals(second), "A production keeps its saved form over a load: " + first + " against " + second);
            }
        }
    }

    /**
     * A golem is killed on the tick it takes the logs out of a chest: the logs are in its pouch, which drops with it, so they lie on the ground and
     * are counted there. The production keeps collecting: it waits for them, and says so.
     */
    public static void killedWhenTakingFromAChest(GameTestHelper helper) {
        Scene scene = build(helper, 2, List.of(new Chest(new BlockPos(2, 2, 0), null, new ItemStack(Items.OAK_LOG, 4))));
        Order order = start(helper, scene, scene.order(2));
        GolemEntity golem = scene.golems().get(0);
        killWhen(helper, golem, 1, () -> golem.getLoad() != null);
        helper.runAfterDelay(FINISH - 1, () -> {
            Production production = Productions.of(scene.level(), order.id()).orElseThrow();
            helper.assertTrue(production.stage() == Production.Stage.COLLECTING, "The production keeps collecting, got " + production.stage());
            helper.assertTrue(!Productions.missingOf(scene.level(), production).isEmpty(), "The production waits for the logs it lost, and says so");
            helper.assertTrue(groundLogs(helper, scene) == 4, "The four logs lie on the ground where the golem died, got " + groundLogs(helper, scene));
            helper.assertTrue(scene.logsInSilo() == 0, "Nothing reached the silo, got " + scene.logsInSilo());
            cleanUp(scene, order);
            helper.succeed();
        });
    }

    /**
     * A golem is killed on the tick it hands its logs over to the silo: the silo has them, and the golem's load is what it did not hand over.
     */
    public static void killedWhenHandingOverToASilo(GameTestHelper helper) {
        Scene scene = build(helper, 2, List.of(new Chest(new BlockPos(2, 2, 0), null, new ItemStack(Items.OAK_LOG, 4))));
        Order order = start(helper, scene, scene.order(2));
        GolemEntity golem = scene.golems().get(0);
        int[] before = {0, 0};
        killWhen(helper, golem, 1, () -> {
            int load = golem.getLoad() == null ? 0 : golem.getLoad().count();
            int silo = scene.logsInSilo();
            boolean handedOver = before[0] > 0 && load < before[0] && silo > before[1];
            before[0] = load;
            before[1] = silo;
            return handedOver;
        });
        helper.runAfterDelay(FINISH - 1, () -> {
            helper.assertTrue(Productions.of(scene.level(), order.id()).map(Production::stage).orElse(null) == Production.Stage.CRAFTING,
                    "The production collects all four logs, got " + Productions.of(scene.level(), order.id()));
            helper.assertTrue(scene.logsInSilo() == 4, "Four logs are in the silo, got " + scene.logsInSilo());
            cleanUp(scene, order);
            helper.succeed();
        });
    }

    /**
     * A golem is killed on the tick it takes logs out of the silo for the return: the logs are in its pouch, and the production goes on returning the
     * rest with the other golem.
     */
    public static void killedWhenTakingFromASilo(GameTestHelper helper) {
        returningKilled(helper, 0);
    }

    /**
     * A golem is killed on the tick it puts its logs back into the chest: the logs are in the chest, and nothing is lost with the golem.
     */
    public static void killedWhenReturningToAChest(GameTestHelper helper) {
        returningKilled(helper, 1);
    }

    /**
     * The return of four logs from the silo to the chest, with the first golem killed while it takes them ({@code phase} 0) or puts them back
     * ({@code phase} 1). The order is cancelled once the logs are in the silo.
     */
    private static void returningKilled(GameTestHelper helper, int phase) {
        Scene scene = build(helper, 2, List.of(new Chest(new BlockPos(2, 2, 0), null, new ItemStack(Items.OAK_LOG, 4))));
        Order order = start(helper, scene, scene.order(2));
        helper.runAfterDelay(CANCEL, () -> WorkshopOrders.cancel(scene.level(), scene.workshop(), order.id()));
        GolemEntity golem = scene.golems().get(0);
        int[] before = {0, 0};
        killWhen(helper, golem, CANCEL, () -> {
            int pouch = logsIn(golem);
            int silo = scene.logsInSilo();
            int chest = scene.logsIn(0);
            boolean fired = phase == 0 ? pouch > before[0] && silo < before[1] : pouch < before[0] && chest > before[1];
            before[0] = pouch;
            before[1] = phase == 0 ? silo : chest;
            return fired;
        });
        helper.runAfterDelay(FINISH - 1, () -> {
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production is gone once its logs are back, got " + Productions.of(scene.level(), order.id()));
            helper.assertTrue(scene.logsInSilo() == 0, "The silo is empty, got " + scene.logsInSilo());
            // The logs of a killed golem's pouch lie on the ground, as its items always do; the rest went back to the chest
            int back = scene.logsIn(0) + groundLogs(helper, scene);
            helper.assertTrue(back == 4, "Every log is in the chest or on the ground where the golem died, got " + back);
            cleanUp(scene, order);
            helper.succeed();
        });
    }

    /**
     * @return how many logs lie on the ground of the test area
     */
    private static int groundLogs(GameTestHelper helper, Scene scene) {
        int total = 0;
        for (ItemEntity entity : scene.level().getEntitiesOfClass(ItemEntity.class, WorkshopLedgerGameTests.area(helper))) {
            if (entity.getItem().is(Items.OAK_LOG)) {
                total += entity.getItem().getCount();
            }
        }
        return total;
    }

    /**
     * A double chest: two chests side by side, the golems take from both halves, and the silo holds all six logs.
     */
    public static void doubleChestCollectsFromBothHalves(GameTestHelper helper) {
        Scene scene = build(helper, 2, List.of(new Chest(new BlockPos(2, 2, 0), null, new ItemStack(Items.OAK_LOG, 3)),
                new Chest(new BlockPos(3, 2, 0), null, new ItemStack(Items.OAK_LOG, 3))));
        Order order = start(helper, scene, scene.order(3));
        helper.runAfterDelay(FINISH - 1, () -> {
            helper.assertTrue(Productions.of(scene.level(), order.id()).map(Production::stage).orElse(null) == Production.Stage.CRAFTING,
                    "All six logs are collected, got " + Productions.of(scene.level(), order.id()));
            helper.assertTrue(scene.logsInSilo() == 6, "Six logs are in the silo, got " + scene.logsInSilo());
            helper.assertTrue(scene.logsIn(0) == 0 && scene.logsIn(1) == 0, "Both halves are empty");
            cleanUp(scene, order);
            helper.succeed();
        });
    }

    /**
     * A sorted container with a stock target of one log, holding two logs, and a plain chest with one: the golems take only one log from the sorted
     * one, so it keeps its target, and the other log comes from the plain chest.
     */
    public static void sortedContainerKeepsItsStockTarget(GameTestHelper helper) {
        SealConfig stock = CraftingGameTests.stock(new Item[]{Items.OAK_LOG}, 1);
        Scene scene = build(helper, 2, List.of(new Chest(new BlockPos(2, 2, 0), stock, new ItemStack(Items.OAK_LOG, 2)),
                new Chest(new BlockPos(2, 2, 2), null, new ItemStack(Items.OAK_LOG, 1))));
        Order order = start(helper, scene, scene.order(1));
        helper.runAfterDelay(FINISH - 1, () -> {
            helper.assertTrue(Productions.of(scene.level(), order.id()).map(Production::stage).orElse(null) == Production.Stage.CRAFTING,
                    "Both logs are collected, got " + Productions.of(scene.level(), order.id()));
            helper.assertTrue(scene.logsIn(0) == 1, "The sorted chest keeps its stock target of one log, it holds " + scene.logsIn(0));
            helper.assertTrue(scene.logsInSilo() == 2, "Two logs are in the silo, got " + scene.logsInSilo());
            cleanUp(scene, order);
            helper.succeed();
        });
    }

    /**
     * A save and load while returning: the workshops are encoded and decoded, and the saved form of each production is the same after the load. The logs
     * return afterwards as before.
     */
    public static void saveAndLoadWhileReturning(GameTestHelper helper) {
        Scene scene = build(helper, 2, List.of(new Chest(new BlockPos(2, 2, 0), null, new ItemStack(Items.OAK_LOG, 4))));
        Order order = start(helper, scene, scene.order(2));
        helper.runAfterDelay(CANCEL, () -> WorkshopOrders.cancel(scene.level(), scene.workshop(), order.id()));
        helper.runAfterDelay(CANCEL + 20, () -> {
            helper.assertTrue(Productions.of(scene.level(), order.id()).map(Production::stage).orElse(null) == Production.Stage.RETURNING,
                    "The production returns, got " + Productions.of(scene.level(), order.id()));
            saveAndLoad(helper, scene.level(), scene.workshop());
        });
        helper.runAfterDelay(FINISH - 1, () -> {
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production is gone once its logs are back");
            helper.assertTrue(scene.logsIn(0) == 4, "The four logs are back in the chest, got " + scene.logsIn(0));
            cleanUp(scene, order);
            helper.succeed();
        });
    }

    /**
     * Three golems return six logs at once: each takes its share from the silo, and every log is back in the chest once.
     */
    public static void threeGolemsReturnAtOnce(GameTestHelper helper) {
        Scene scene = build(helper, 3, List.of(new Chest(new BlockPos(2, 2, 0), null, new ItemStack(Items.OAK_LOG, 6))));
        Order order = start(helper, scene, scene.order(3));
        helper.runAfterDelay(CANCEL, () -> WorkshopOrders.cancel(scene.level(), scene.workshop(), order.id()));
        helper.runAfterDelay(FINISH - 1, () -> {
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production is gone once its logs are back");
            helper.assertTrue(scene.logsIn(0) == 6, "The six logs are back in the chest, got " + scene.logsIn(0));
            cleanUp(scene, order);
            helper.succeed();
        });
    }

    private static void cleanUp(Scene scene, Order order) {
        ProductionCollectGameTests.cleanUp(scene.level(), scene.workshop(), order.id());
    }

    private static int logsIn(GolemEntity golem) {
        int total = 0;
        for (ItemStack stack : golem.getPouch().stacks()) {
            if (stack.is(Items.OAK_LOG)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static int countLogs(BlockEntity entity) {
        if (!(entity instanceof Container container)) {
            return 0;
        }
        int total = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.is(Items.OAK_LOG)) {
                total += stack.getCount();
            }
        }
        return total;
    }
}
