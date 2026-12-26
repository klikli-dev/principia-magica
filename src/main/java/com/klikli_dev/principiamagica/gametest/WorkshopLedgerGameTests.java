// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecord;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Gametests of the items across the record's life: every tick of the window, the items of a workshop are counted everywhere they can be, and the
 * count must balance. Everywhere is the chests and the furnaces of the test, the golems' pouches, the players' inventories, the items on the ground
 * near the golems, and the delivery records of the workshop, so an item that waits in a record is still counted.
 * <p>
 * The invariant, as in {@link WorkshopConservationGameTests}: a torch craft takes one coal and one stick and makes four torches, and a delivery moves
 * torches without changing their count everywhere. So four coal plus the torches, and four sticks plus the torches, are constant.
 */
public class WorkshopLedgerGameTests {

    static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos GOLEM2_POS = new BlockPos(0, 2, 2);
    static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);
    private static final BlockPos PLAYER2_POS = new BlockPos(1, 2, 6);
    private static final int COAL = 16;
    private static final int STICKS = 16;
    /** One torch in the chest from the start: a sorted chest only takes the kinds it already holds. Stock torches are added to it. */
    private static final int TORCH_SEED = 1;
    /** The window that is checked on every tick: long enough for the crafts of the orders below. */
    private static final int WINDOW = 600;
    /**
     * The tick a scene finishes on: one tick after its last count. A finished test clears the non-player entities of its structure, see
     * {@code GameTestInfo#succeed}, and the tasks due on one tick run in no fixed order, so a scene that finished on its last count could lose its own
     * dropped items before that count. Every count is at most {@link #WINDOW}, so every count runs before any scene finishes.
     */
    static final int FINISH = WINDOW + 1;

    /**
     * The workshop of a scene: its golems, its links, its owner and any other player, and the counts of the items when it began.
     */
    record Scene(List<GolemEntity> golems, List<ContainerLink> links, UUID workshop, List<ServerPlayer> players, int coal, int sticks,
                         int torches) {
    }

    /**
     * A sorted chest with the given coal, sticks, and stock torches, and a golem connected to a board with that chest linked. The counts of the items
     * are taken now, so the invariant starts from what the scene holds.
     */
    static Scene build(GameTestHelper helper, int coal, int stockTorches) {
        return build(helper, coal, stockTorches, 0);
    }

    /**
     * As {@link #build(GameTestHelper, int, int)}, with a keep-in-stock target of torches in the chest: the target is kept, so the stock is not
     * taken below it.
     */
    static Scene build(GameTestHelper helper, int coal, int stockTorches, int target) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        // Items dropped by an earlier run in this area would be counted as this scene's, so the area starts without ground items
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, area(helper))) {
            entity.discard();
        }
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, target),
                new ItemStack(Items.COAL, coal), new ItemStack(Items.STICK, STICKS), new ItemStack(Items.TORCH, TORCH_SEED + stockTorches));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.SORTED));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.assertTrue(WorkshopBoards.connect(owner, level, helper.absolutePos(BOARD_POS), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        UUID workshop = WorkshopBoards.at(level, helper.absolutePos(BOARD_POS)).orElseThrow().id();
        List<GolemEntity> golems = new ArrayList<>(List.of(golem));
        List<ServerPlayer> players = new ArrayList<>(List.of(owner));
        return new Scene(golems, links, workshop, players, everywhere(helper, golems, players, workshop, Items.COAL),
                everywhere(helper, golems, players, workshop, Items.STICK), everywhere(helper, golems, players, workshop, Items.TORCH));
    }

    /**
     * A second golem on the same workshop, which works on the same orders.
     */
    static void addGolem(GameTestHelper helper, Scene scene) {
        GolemEntity second = CraftingGameTests.craftingGolem(helper, GOLEM2_POS, scene.links(), CraftingGameTests.torchTablet(helper));
        second.setOwnerUUID(scene.players().get(0).getUUID());
        helper.assertTrue(WorkshopBoards.connect(scene.players().get(0), helper.getLevel(), helper.absolutePos(BOARD_POS), second)
                == WorkshopBoards.ConnectResult.CONNECTED, "The second golem connects to the board");
        scene.golems().add(second);
    }

    /**
     * Checks the balance of the workshop, if it still exists, and the conservation of coal, sticks and torches, on every tick up to the window.
     */
    static void checkEveryTick(GameTestHelper helper, Scene scene) {
        for (int tick = 1; tick <= WINDOW; tick++) {
            helper.runAfterDelay(tick, () -> assertInvariants(helper, scene));
        }
    }

    private static void assertInvariants(GameTestHelper helper, Scene scene) {
        ServerLevel level = helper.getLevel();
        Workshops.of(level).get(scene.workshop()).ifPresent(found -> helper.assertTrue(OrderAccounting.balanced(level, found),
                "The orders should stay balanced, they are " + found.orders()));
        int coal = everywhere(helper, scene.golems(), scene.players(), scene.workshop(), Items.COAL);
        int sticks = everywhere(helper, scene.golems(), scene.players(), scene.workshop(), Items.STICK);
        int torches = everywhere(helper, scene.golems(), scene.players(), scene.workshop(), Items.TORCH);
        helper.assertTrue(4 * coal + torches == 4 * scene.coal() + scene.torches(),
                "Coal and torches must be conserved: " + coal + " coal, " + torches + " torches");
        helper.assertTrue(4 * sticks + torches == 4 * scene.sticks() + scene.torches(),
                "Sticks and torches must be conserved: " + sticks + " sticks, " + torches + " torches");
    }

    /**
     * The item in the containers and furnaces of the test, the golems' pouches, the players' inventories, the items on the ground near the golems,
     * and the workshop's delivery records.
     */
    static int everywhere(GameTestHelper helper, List<GolemEntity> golems, List<ServerPlayer> players, UUID workshop, Item item) {
        ServerLevel level = helper.getLevel();
        int total = 0;
        for (Container container : containersIn(helper, new BlockPos(-1, 0, -1), new BlockPos(6, 6, 6))) {
            total += count(container, item);
        }
        // The items on the ground of the test area, and near the golems, which may stand outside it. An item is counted once, whichever search found it.
        Set<ItemEntity> ground = new HashSet<>(level.getEntitiesOfClass(ItemEntity.class, area(helper)));
        for (GolemEntity golem : golems) {
            for (ItemStack stack : golem.getPouch().stacks()) {
                if (stack.is(item)) {
                    total += stack.getCount();
                }
            }
            ground.addAll(level.getEntitiesOfClass(ItemEntity.class, golem.getBoundingBox().inflate(12, 6, 12)));
        }
        for (ItemEntity entity : ground) {
            if (entity.getItem().is(item)) {
                total += entity.getItem().getCount();
            }
        }
        for (ServerPlayer player : players) {
            total += count(player.getInventory(), item);
        }
        for (DeliveryRecord record : Workshops.of(level).records()) {
            if (record.workshop().equals(workshop)) {
                for (ItemStack stack : record.stacks()) {
                    if (stack.is(item)) {
                        total += stack.getCount();
                    }
                }
            }
        }
        return total;
    }

    /**
     * The containers in the box between the two positions of the test, from the block entities of its chunks. The ledgers ask this on every tick: a
     * look at each position of the box costs too much there, as {@link GameTestHelper#absolutePos} looks the test up in the registries.
     */
    static List<Container> containersIn(GameTestHelper helper, BlockPos from, BlockPos to) {
        ServerLevel level = helper.getLevel();
        BoundingBox box = BoundingBox.fromCorners(helper.absolutePos(from), helper.absolutePos(to));
        List<Container> containers = new ArrayList<>();
        for (int x = SectionPos.blockToSectionCoord(box.minX()); x <= SectionPos.blockToSectionCoord(box.maxX()); x++) {
            for (int z = SectionPos.blockToSectionCoord(box.minZ()); z <= SectionPos.blockToSectionCoord(box.maxZ()); z++) {
                level.getChunk(x, z).getBlockEntities().forEach((pos, entity) -> {
                    if (box.isInside(pos) && entity instanceof Container container) {
                        containers.add(container);
                    }
                });
            }
        }
        return containers;
    }

    /**
     * @return the test area of the scene, with a margin around its chest and golems, in world coordinates
     */
    static AABB area(GameTestHelper helper) {
        BlockPos low = helper.absolutePos(new BlockPos(-4, -1, -4));
        BlockPos high = helper.absolutePos(new BlockPos(12, 8, 12));
        return new AABB(Math.min(low.getX(), high.getX()), Math.min(low.getY(), high.getY()), Math.min(low.getZ(), high.getZ()),
                Math.max(low.getX(), high.getX()) + 1, Math.max(low.getY(), high.getY()) + 1, Math.max(low.getZ(), high.getZ()) + 1);
    }

    private static int count(Container container, Item item) {
        int total = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    /**
     * The records of the workshop that a player holds, waiting for pickup, and how many items they hold in all.
     */
    static int waitingFor(ServerLevel level, UUID workshop, UUID player) {
        int total = 0;
        for (DeliveryRecord record : Workshops.of(level).records()) {
            if (record.workshop().equals(workshop) && record.player().equals(player) && record.stage() == DeliveryRecord.Stage.WAITING_PICKUP) {
                total += record.count();
            }
        }
        return total;
    }

    static int finishedOrders(ServerLevel level, UUID workshop) {
        return Workshops.of(level).get(workshop).map(found -> found.finished().size()).orElse(-1);
    }

    /**
     * Four torches for the owner from stock: the chest's torches are enough, so the golems deliver them and craft nothing. The coal and the sticks
     * are not touched.
     */
    public static void stockOnlyDeliversWithoutCrafting(GameTestHelper helper) {
        Scene scene = build(helper, COAL, 16);
        ServerLevel level = helper.getLevel();
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, scene.players().get(0).getUUID());
        checkEveryTick(helper, scene);
        helper.runAfterDelay(FINISH, () -> {
            helper.assertTrue(finishedOrders(level, scene.workshop()) == 1, "The order from stock is done");
            helper.assertTrue(everywhere(helper, scene.golems(), scene.players(), scene.workshop(), Items.COAL) == scene.coal(),
                    "Nothing is crafted, so the coal is as it was");
            helper.succeed();
        });
    }

    /**
     * Eight torches with five in stock: one craft of four makes the rest, so the order uses the stock first and crafts exactly once.
     */
    public static void mixedUsesStockThenCraftsOnce(GameTestHelper helper) {
        Scene scene = build(helper, COAL, 4);
        ServerLevel level = helper.getLevel();
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 8, scene.players().get(0).getUUID());
        checkEveryTick(helper, scene);
        helper.runAfterDelay(FINISH, () -> {
            helper.assertTrue(finishedOrders(level, scene.workshop()) == 1, "The mixed order is done");
            helper.assertTrue(everywhere(helper, scene.golems(), scene.players(), scene.workshop(), Items.COAL) == scene.coal() - 1,
                    "The stock covers all but four, so exactly one craft is made");
            helper.succeed();
        });
    }

    /**
     * Two players order at once: each gets a record of their own, and the items of one do not go into the other's.
     */
    public static void twoPlayersGetTheirOwnRecords(GameTestHelper helper) {
        Scene scene = build(helper, COAL, 0);
        ServerLevel level = helper.getLevel();
        ServerPlayer second = helper.makeMockServerPlayerInLevel();
        second.teleportTo(level, helper.absolutePos(PLAYER2_POS).getX() + 0.5, helper.absolutePos(PLAYER2_POS).getY(),
                helper.absolutePos(PLAYER2_POS).getZ() + 0.5, Set.of(), 0F, 0F, false);
        scene.players().add(second);
        WorkshopToPlayerGameTests.noCourierFor(scene.players().get(0));
        WorkshopToPlayerGameTests.noCourierFor(second);
        UUID owner = scene.players().get(0).getUUID();
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, second.getUUID());
        checkEveryTick(helper, scene);
        helper.runAfterDelay(FINISH, () -> {
            helper.assertTrue(waitingFor(level, scene.workshop(), owner) == 4, "The owner's record holds their four torches");
            helper.assertTrue(waitingFor(level, scene.workshop(), second.getUUID()) == 4, "The second player's record holds their four torches");
            helper.succeed();
        });
    }

    /**
     * Two orders of one player are done: their items join the player's one waiting record, and the record holds all of them.
     */
    public static void twoOrdersOfOnePlayerShareOneRecord(GameTestHelper helper) {
        Scene scene = build(helper, COAL, 0);
        ServerLevel level = helper.getLevel();
        UUID owner = scene.players().get(0).getUUID();
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner);
        checkEveryTick(helper, scene);
        helper.runAfterDelay(FINISH, () -> {
            long records = Workshops.of(level).records().stream()
                    .filter(record -> record.workshop().equals(scene.workshop()) && record.player().equals(owner)
                            && record.stage() == DeliveryRecord.Stage.WAITING_PICKUP)
                    .count();
            helper.assertTrue(records == 1, "The player has one waiting record, it has " + records);
            helper.assertTrue(waitingFor(level, scene.workshop(), owner) == 8, "The record holds all eight torches");
            helper.succeed();
        });
    }

    /**
     * An order is cancelled while the golem crafts it: the workshop has no order left, and the items the golem held go back to the storage.
     */
    public static void cancelWhileCraftingReturnsItems(GameTestHelper helper) {
        Scene scene = build(helper, COAL, 0);
        ServerLevel level = helper.getLevel();
        Optional<UUID> order = WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 16,
                scene.players().get(0).getUUID()).order().map(found -> found.id());
        helper.assertTrue(order.isPresent(), "The order is placed");
        checkEveryTick(helper, scene);
        helper.runAfterDelay(60, () -> WorkshopOrders.cancel(level, scene.workshop(), order.get()));
        helper.runAfterDelay(FINISH, () -> {
            helper.assertTrue(Workshops.of(level).get(scene.workshop()).orElseThrow().orders().isEmpty(), "The cancelled order is gone");
            helper.assertTrue(waitingFor(level, scene.workshop(), scene.players().get(0).getUUID()) == 0, "Nothing is delivered");
            helper.succeed();
        });
    }

    /**
     * An order waits for coal that the chest does not have, and is cancelled while it waits: it leaves nothing behind, and the items are balanced
     * every tick.
     */
    public static void cancelWhileWaitingForIngredients(GameTestHelper helper) {
        Scene scene = build(helper, 0, 0);
        ServerLevel level = helper.getLevel();
        Optional<UUID> order = WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4,
                scene.players().get(0).getUUID()).order().map(found -> found.id());
        helper.assertTrue(order.isPresent(), "The order is placed");
        checkEveryTick(helper, scene);
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(OrderAccounting.stateOf(level, Workshops.of(level).get(scene.workshop()).orElseThrow(), Workshops.of(level)
                    .get(scene.workshop()).orElseThrow().orders().get(0)) == OrderAccounting.State.WAITING_INGREDIENTS,
                    "The order waits for ingredients");
            WorkshopOrders.cancel(level, scene.workshop(), order.get());
        });
        helper.runAfterDelay(FINISH, () -> {
            helper.assertTrue(Workshops.of(level).get(scene.workshop()).orElseThrow().orders().isEmpty(), "The cancelled order is gone");
            helper.succeed();
        });
    }

    /**
     * The workshops are saved and loaded while a delivery record waits for pickup: the loaded record is the saved one, with its player and its items,
     * and the balance holds on every tick.
     */
    public static void saveAndLoadWhileRecordWaits(GameTestHelper helper) {
        Scene scene = build(helper, COAL, 16);
        ServerLevel level = helper.getLevel();
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, scene.players().get(0).getUUID());
        checkEveryTick(helper, scene);
        helper.runAfterDelay(200, () -> {
            helper.assertTrue(waitingFor(level, scene.workshop(), scene.players().get(0).getUUID()) == 4,
                    "The record waits for pickup before it is saved");
            Workshops saved = Workshops.of(level);
            Tag tag = Workshops.CODEC.encodeStart(NbtOps.INSTANCE, saved).result().orElseThrow();
            Workshops loaded = Workshops.CODEC.parse(NbtOps.INSTANCE, tag).result().orElseThrow();
            helper.assertTrue(loaded.records().equals(saved.records()), "The loaded records are the saved ones");
            helper.assertTrue(waitingFor(level, scene.workshop(), scene.players().get(0).getUUID()) == 4, "The record still waits after the load");
        });
        helper.runAfterDelay(FINISH, helper::succeed);
    }

    /**
     * The board breaks while a record with items waits: the workshop is gone, the record and its items are not, and the items stay balanced.
     */
    public static void boardBreakKeepsWaitingRecord(GameTestHelper helper) {
        Scene scene = build(helper, COAL, 16);
        ServerLevel level = helper.getLevel();
        UUID owner = scene.players().get(0).getUUID();
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner);
        checkEveryTick(helper, scene);
        helper.runAfterDelay(200, () -> {
            helper.assertTrue(waitingFor(level, scene.workshop(), owner) == 4, "The record waits before the board breaks");
            WorkshopBoards.dissolve(level, scene.workshop());
        });
        helper.runAfterDelay(FINISH, () -> {
            helper.assertTrue(Workshops.of(level).get(scene.workshop()).isEmpty(), "The workshop is gone with its board");
            helper.assertTrue(Workshops.of(level).records().stream().anyMatch(record -> record.workshop().equals(scene.workshop())
                    && record.player().equals(owner) && record.count() == 4), "The record with its four torches is kept");
            helper.succeed();
        });
    }

    /**
     * Two golems work on one order: the order is done, and the items are balanced on every tick, so neither golem takes or drops items twice.
     */
    public static void twoGolemsOneOrderConserve(GameTestHelper helper) {
        Scene scene = build(helper, COAL, 0);
        addGolem(helper, scene);
        ServerLevel level = helper.getLevel();
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 8, scene.players().get(0).getUUID());
        checkEveryTick(helper, scene);
        helper.runAfterDelay(FINISH, () -> {
            helper.assertTrue(waitingFor(level, scene.workshop(), scene.players().get(0).getUUID()) == 8, "Both golems' items are delivered");
            helper.succeed();
        });
    }
}
