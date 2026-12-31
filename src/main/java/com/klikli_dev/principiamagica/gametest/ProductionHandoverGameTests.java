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
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlockEntity;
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
 * Scenes in which a golem is killed on the tick it takes from a chest, takes from a vessel or returns to a chest; a double chest; a sealed container
 * with a stock target; a save and load while returning; and three golems returning at once. Every scene checks the ledger on every tick, see
 * {@link ProductionLedger}.
 */
public final class ProductionHandoverGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    /** The tick every scene finishes on; the ledger is checked on every tick before it. */
    static final int FINISH = 1400;
    /** The tick the production is cancelled on, once it has collected its logs. */
    private static final int CANCEL = 600;
    private static final BlockPos BOARD = new BlockPos(4, 2, 0);
    private static final BlockPos ARCHIVE = new BlockPos(8, 2, 0);
    private static final BlockPos MAT = new BlockPos(8, 2, 6);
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
     * The scene: the workshop with its golems, the chests, the archive and the mat, and the absolute positions the checks use.
     *
     * @param level    the level of the test
     * @param workshop the workshop
     * @param players  the players of the scene, whose inventories the ledger counts
     * @param golems   the golems, the first one owned by the player
     * @param chests   the chests, absolute
     * @param archive     the archive, absolute
     */
    record Scene(ServerLevel level, UUID workshop, List<ServerPlayer> players, List<GolemEntity> golems, List<BlockPos> chests, BlockPos archive) {

        Order order(int amount) {
            return new Order(UUID.randomUUID(), new ItemStack(Items.CHEST), amount, 0, Optional.empty(), Optional.empty(), 0L, false);
        }

        /** The logs of the chest at the index. */
        int logsIn(int index) {
            return countLogs(this.level.getBlockEntity(this.chests.get(index)));
        }

        int logsInArchive() {
            return this.level.getBlockEntity(this.archive) instanceof ArchiveSlateBlockEntity archive ? archive.count(new ItemStack(Items.OAK_LOG)) : 0;
        }
    }

    /**
     * Builds the scene: the chests, the golems, the workshop with its board and shelf, an archive and a mat, all linked. Every golem is connected to the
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
        // The archive and the mats stand past the edge of that floor. Without floor under and around them, a golem that stands beside one of them picks a
        // cell two blocks down, drops off the floor and can no longer reach the chests
        for (int x = ARCHIVE.getX(); x <= ARCHIVE.getX() + 1; x++) {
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
            helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "A golem connects");
            golems.add(golem);
        }

        WorkshopBuiltPartsGameTests.placeArchiveWall(helper, ARCHIVE);
        BlockPos index = helper.absolutePos(ARCHIVE);
        BlockPos archive = helper.absolutePos(ARCHIVE.above());
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, index, first) == WorkshopBoards.PartResult.LINKED, "The archive links");
        helper.setBlock(MAT, BlockRegistry.WORK_MAT.get());
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, helper.absolutePos(MAT), first) == WorkshopBoards.PartResult.LINKED,
                "The mat links");
        return new Scene(level, workshop, List.of(player), golems, absolute, archive);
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
                    golem.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), Float.MAX_VALUE);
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

    private static int logsIn(GolemEntity golem) {
        return golem.getPouch().count(stack -> stack.is(Items.OAK_LOG));
    }

    private static int planksIn(GolemEntity golem) {
        return golem.getPouch().count(stack -> stack.is(Items.OAK_PLANKS));
    }

    private static int groundLogs(GameTestHelper helper, Scene scene) {
        int total = 0;
        for (ItemEntity entity : scene.level().getEntitiesOfClass(ItemEntity.class, WorkshopLedgerGameTests.area(helper))) {
            if (entity.getItem().is(Items.OAK_LOG)) {
                total += entity.getItem().getCount();
            }
        }
        return total;
    }

    private static int groundPlanks(GameTestHelper helper, Scene scene) {
        int total = 0;
        for (ItemEntity entity : scene.level().getEntitiesOfClass(ItemEntity.class, WorkshopLedgerGameTests.area(helper))) {
            if (entity.getItem().is(Items.OAK_PLANKS)) {
                total += entity.getItem().getCount();
            }
        }
        return total;
    }

    private static int planksInChests(Scene scene) {
        int total = 0;
        for (BlockPos pos : scene.chests()) {
            if (scene.level().getBlockEntity(pos) instanceof Container container) {
                total += container.countItem(Items.OAK_PLANKS);
            }
        }
        return total;
    }

    private static int planksInArchive(Scene scene) {
        return scene.level().getBlockEntity(scene.archive()) instanceof ArchiveSlateBlockEntity archive
                ? archive.count(new ItemStack(Items.OAK_PLANKS)) : 0;
    }

    private static void cleanUp(Scene scene, Order order) {
        ProductionCollectGameTests.cleanUp(scene.level(), scene.workshop(), order.id());
    }

    /**
     * A golem is killed on the tick it has fetched logs from a chest into its pouch: its work ends, its pouch drops the logs where it died, and no log
     * is lost or duplicated. The ledger holds on every tick.
     */
    public static void killedWhenTakingFromAChest(GameTestHelper helper) {
        Scene scene = build(helper, 2, List.of(new Chest(new BlockPos(2, 2, 0), null, new ItemStack(Items.OAK_LOG, 4)),
                new Chest(CATCH_ALL_REL, null)));
        Order order = start(helper, scene, scene.order(2));
        Productions.enableCraftingFor(scene.workshop());
        boolean[] killed = {false};
        GolemEntity[] victim = {null};
        for (GolemEntity golem : scene.golems()) {
            for (int tick = 1; tick < FINISH - 1 && victim[0] == null; tick++) {
                helper.runAfterDelay(tick, () -> {
                    if (!killed[0] && !golem.isRemoved() && logsIn(golem) > 0
                            && Productions.of(scene.level(), order.id()).flatMap(production -> production.workOf(golem.getUUID())
                            .filter(work -> work.made() == 0)).isPresent()) {
                        killed[0] = true;
                        victim[0] = golem;
                        golem.hurtServer(scene.level(), scene.level().damageSources().generic(), Float.MAX_VALUE);
                    }
                });
            }
        }
        helper.runAfterDelay(FINISH - 1, () -> {
            helper.assertTrue(killed[0], "A golem was killed while taking logs from the chest");
            helper.assertTrue(Productions.of(scene.level(), order.id()).flatMap(production -> production.workOf(victim[0].getUUID())).isEmpty(),
                    "The dead golem holds no work");
            helper.assertTrue(scene.logsIn(0) + scene.logsInArchive() + groundLogs(helper, scene) == 4,
                    "All four logs are in the chest, the archive or on the ground, got chest " + scene.logsIn(0) + ", archive "
                            + scene.logsInArchive() + ", ground " + groundLogs(helper, scene));
            cleanUp(scene, order);
            helper.succeed();
        });
    }

    /**
     * A golem is killed on the tick it has taken the intermediate planks out of the order's vessel: its work ends, the planks drop where it died, and
     * the production ends with all planks accounted for. The ledger holds on every tick.
     */
    public static void killedWhenTakingFromAVessel(GameTestHelper helper) {
        Scene scene = build(helper, 1, List.of(new Chest(new BlockPos(2, 2, 0), null, new ItemStack(Items.OAK_LOG, 2)),
                new Chest(CATCH_ALL_REL, null)));
        Order order = start(helper, scene, scene.order(1));
        Productions.enableCraftingFor(scene.workshop());
        GolemEntity golem = scene.golems().getFirst();
        int[] before = {0};
        boolean[] killed = {false};
        for (int tick = 1; tick < FINISH - 1; tick++) {
            helper.runAfterDelay(tick, () -> {
                if (killed[0] || golem.isRemoved()) {
                    return;
                }
                Productions.of(scene.level(), order.id()).ifPresent(production -> {
                    int finalStep = production.plan().steps().size() - 1;
                    boolean takingFromVessel = production.finishedTotal() > 0
                            && production.workOf(golem.getUUID()).map(work -> work.step() == finalStep).orElse(false)
                            && planksIn(golem) > before[0];
                    if (takingFromVessel) {
                        killed[0] = true;
                        golem.hurtServer(scene.level(), scene.level().damageSources().generic(), Float.MAX_VALUE);
                    }
                });
                before[0] = planksIn(golem);
            });
        }
        helper.runAfterDelay(FINISH - 1, () -> {
            helper.assertTrue(killed[0], "A golem was killed while taking planks from the vessel");
            helper.assertTrue(Productions.of(scene.level(), order.id()).flatMap(production -> production.workOf(golem.getUUID())).isEmpty(),
                    "The dead golem holds no work");
            helper.assertTrue(planksInChests(scene) + planksInArchive(scene) + groundPlanks(helper, scene) == 8,
                    "All eight planks are in the chests, the archive or on the ground, got chests " + planksInChests(scene) + ", archive "
                            + planksInArchive(scene) + ", ground " + groundPlanks(helper, scene));
            cleanUp(scene, order);
            helper.succeed();
        });
    }

    /**
     * A golem is killed on the tick it puts its planks back into a chest while a production returns: the planks it still held drop where it died, and
     * the other golem returns the rest. The ledger holds on every tick.
     */
    public static void killedWhenReturningToAChest(GameTestHelper helper) {
        Scene scene = build(helper, 2, List.of(new Chest(new BlockPos(2, 2, 0), null, new ItemStack(Items.OAK_LOG, 2)),
                new Chest(CATCH_ALL_REL, null)));
        Order order = start(helper, scene, scene.order(1));
        Productions.enableCraftingFor(scene.workshop());
        boolean[] cancelled = {false};
        boolean[] killed = {false};
        GolemEntity[] victim = {null};
        int[] expectedPlanks = {0};
        int[] beforePlanks = {0};
        int[] beforeChest = {0};
        for (int tick = 1; tick < FINISH - 1; tick++) {
            helper.runAfterDelay(tick, () -> {
                Production production = Productions.of(scene.level(), order.id()).orElse(null);
                if (!cancelled[0] && production != null && production.finishedTotal() > 0 && planksInArchive(scene) > 0) {
                    cancelled[0] = true;
                    expectedPlanks[0] = planksInArchive(scene) + planksInChests(scene) + groundPlanks(helper, scene);
                    for (GolemEntity golem : scene.golems()) {
                        expectedPlanks[0] += planksIn(golem);
                    }
                    WorkshopOrders.cancel(scene.level(), scene.workshop(), order.id());
                    return;
                }
                if (cancelled[0] && !killed[0]) {
                    int chest = planksInChests(scene);
                    for (GolemEntity golem : scene.golems()) {
                        if (!golem.isRemoved() && planksIn(golem) > 0) {
                            victim[0] = golem;
                        }
                    }
                    if (chest > beforeChest[0]) {
                        for (GolemEntity golem : scene.golems()) {
                            if (!golem.isRemoved() && golem == victim[0] && planksIn(golem) < beforePlanks[0]) {
                                killed[0] = true;
                                victim[0] = golem;
                                golem.hurtServer(scene.level(), scene.level().damageSources().generic(), Float.MAX_VALUE);
                                break;
                            }
                        }
                    }
                    beforeChest[0] = chest;
                    beforePlanks[0] = scene.golems().stream().filter(golem -> !golem.isRemoved()).mapToInt(ProductionHandoverGameTests::planksIn)
                            .sum();
                }
            });
        }
        helper.runAfterDelay(FINISH - 1, () -> {
            helper.assertTrue(cancelled[0] && killed[0], "A golem was killed while returning planks to a chest");
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production is gone once the rest is back");
            helper.assertTrue(planksInArchive(scene) == 0, "The archive is empty, got " + planksInArchive(scene));
            helper.assertTrue(planksInChests(scene) + groundPlanks(helper, scene) == expectedPlanks[0],
                    "All planks are in the chests or on the ground, got " + (planksInChests(scene) + groundPlanks(helper, scene))
                            + " of " + expectedPlanks[0]);
            cleanUp(scene, order);
            helper.succeed();
        });
    }

    /**
     * A double chest: both halves supply the logs, and the golems craft and deliver the order. One fetch draws from both halves, so both halves are
     * used. The ledger holds on every tick.
     */
    public static void doubleChestCollectsFromBothHalves(GameTestHelper helper) {
        Scene scene = build(helper, 2, List.of(new Chest(new BlockPos(2, 2, 0), null, new ItemStack(Items.OAK_LOG, 3)),
                new Chest(new BlockPos(3, 2, 0), null, new ItemStack(Items.OAK_LOG, 3)),
                new Chest(CATCH_ALL_REL, null)));
        Order order = start(helper, scene, scene.order(2));
        Productions.enableCraftingFor(scene.workshop());
        helper.runAfterDelay(ProductionCraftFlowGameTests.END - 1, () -> {
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production is done and gone, got "
                    + Productions.of(scene.level(), order.id()));
            helper.assertTrue(ProductionCraftFlowGameTests.chestCount(helper, CATCH_ALL_REL, Items.CHEST) == 2,
                    "The order's place holds two chests");
            helper.assertTrue(scene.logsIn(0) + scene.logsIn(1) == 2, "Two logs are left in the double chest, got "
                    + scene.logsIn(0) + " and " + scene.logsIn(1));
            helper.assertTrue(scene.logsIn(0) < 3 && scene.logsIn(1) < 3, "Both halves of the double chest gave logs, got "
                    + scene.logsIn(0) + " and " + scene.logsIn(1));
            cleanUp(scene, order);
            helper.succeed();
        });
    }

    /**
     * A sealed container with a stock target: the production takes its raw logs from linked containers regardless of the seal, and the order completes
     * with the one unused log still in storage. The ledger holds on every tick.
     */
    public static void sortedContainerKeepsItsStockTarget(GameTestHelper helper) {
        SealConfig stock = CraftingGameTests.stock(new Item[]{Items.OAK_LOG}, 1);
        Scene scene = build(helper, 2, List.of(new Chest(new BlockPos(2, 2, 0), stock, new ItemStack(Items.OAK_LOG, 2)),
                new Chest(new BlockPos(2, 2, 4), null, new ItemStack(Items.OAK_LOG, 1)),
                new Chest(CATCH_ALL_REL, null)));
        Order order = start(helper, scene, scene.order(1));
        Productions.enableCraftingFor(scene.workshop());
        helper.runAfterDelay(ProductionCraftFlowGameTests.END - 1, () -> {
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production is done and gone, got "
                    + Productions.of(scene.level(), order.id()));
            helper.assertTrue(ProductionCraftFlowGameTests.chestCount(helper, CATCH_ALL_REL, Items.CHEST) == 1,
                    "The order's place holds the chest");
            helper.assertTrue(scene.logsIn(0) + scene.logsIn(1) == 1, "One log is left in storage, got "
                    + (scene.logsIn(0) + scene.logsIn(1)));
            cleanUp(scene, order);
            helper.succeed();
        });
    }

    /**
     * A save and load while returning: the workshops are encoded and decoded while the production returns its planks, the saved form of each
     * production is the same after the load, and the planks return afterwards as before. The ledger holds on every tick.
     */
    public static void saveAndLoadWhileReturning(GameTestHelper helper) {
        Scene scene = build(helper, 2, List.of(new Chest(new BlockPos(2, 2, 0), null, new ItemStack(Items.OAK_LOG, 2)),
                new Chest(CATCH_ALL_REL, null)));
        Order order = start(helper, scene, scene.order(1));
        Productions.enableCraftingFor(scene.workshop());
        boolean[] loaded = {false};
        for (int tick = 1; tick < FINISH - 1; tick++) {
            helper.runAfterDelay(tick, () -> {
                if (!loaded[0]) {
                    Production production = Productions.of(scene.level(), order.id()).orElse(null);
                    if (production != null && production.finishedTotal() > 0 && planksInArchive(scene) > 0) {
                        WorkshopOrders.cancel(scene.level(), scene.workshop(), order.id());
                        Production returning = Productions.of(scene.level(), order.id()).orElse(null);
                        if (returning != null && returning.stage() == Production.Stage.RETURNING && planksInArchive(scene) > 0) {
                            loaded[0] = true;
                            saveAndLoad(helper, scene.level(), scene.workshop());
                        }
                    }
                }
            });
        }
        helper.runAfterDelay(FINISH - 1, () -> {
            helper.assertTrue(loaded[0], "The production was saved and loaded while returning");
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production is gone once its planks are back");
            helper.assertTrue(planksInArchive(scene) == 0, "The archive is empty, got " + planksInArchive(scene));
            cleanUp(scene, order);
            helper.succeed();
        });
    }

    /**
     * Three golems return logs at once: each takes its share from the archive, and every log is back in the chest once. The ledger holds on every tick.
     */
    public static void threeGolemsReturnAtOnce(GameTestHelper helper) {
        Scene scene = build(helper, 3, List.of(new Chest(new BlockPos(2, 2, 0), null, new ItemStack(Items.OAK_LOG, 6))));
        Order order = start(helper, scene, scene.order(3));
        Container chest = (Container) scene.level().getBlockEntity(scene.chests().getFirst());
        ItemStack first = chest.getItem(0);
        helper.assertTrue(first.is(Items.OAK_LOG), "The first slot holds the logs");
        int moved = chest.removeItem(0, 3).getCount();
        helper.assertTrue(moved == 3, "Three logs of the six go into the archive, moved " + moved);
        ArchiveSlateBlockEntity archive = (ArchiveSlateBlockEntity) scene.level().getBlockEntity(scene.archive());
        helper.assertTrue(archive.insert(new ItemStack(Items.OAK_LOG), moved) == moved, "The logs go into the archive");
        helper.assertTrue(Productions.recordFetched(scene.level(), order.id(), new ItemStack(Items.OAK_LOG), moved),
                "The logs are in the fetched ledger");
        WorkshopOrders.cancel(scene.level(), scene.workshop(), order.id());
        helper.runAfterDelay(FINISH - 1, () -> {
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production is gone once its logs are back");
            helper.assertTrue(scene.logsIn(0) == 6, "The six logs are back in the chest, got " + scene.logsIn(0));
            cleanUp(scene, order);
            helper.succeed();
        });
    }

}
