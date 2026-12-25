// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.content.golem.workshop.CraftableCache;
import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecord;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardAccess;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardBinding;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of a workshop that sleeps with orders open and wakes up. The board is saved far away and back, the golem is saved, removed and loaded
 * again from its saved state as a chunk does, and an order to the storage and an order to the player are placed while it sleeps. Each delivery place of
 * the settings is tried: none, the both place, a sorted chest and the deposit chest. A gametest cannot unload a chest, so the chests stay loaded here.
 */
public class WorkshopWakeGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);
    private static final BlockPos BOTH_POS = new BlockPos(2, 2, 2);
    private static final BlockPos DEPOSIT_POS = new BlockPos(6, 2, 6);

    /**
     * A connected golem with its three links, a board, and the owner next to the board.
     */
    private record Scene(ServerLevel level, ServerPlayer owner, GolemEntity golem, UUID workshop, BlockPos board) {
    }

    private static BlockPos far(GameTestHelper helper) {
        return helper.absolutePos(new BlockPos(4000, 2, 4000));
    }

    private static Scene scene(GameTestHelper helper, Optional<BlockPos> delivery) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 0),
                new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        StorageGameTests.chest(helper, BOTH_POS);
        StorageGameTests.chest(helper, DEPOSIT_POS);
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.SORTED),
                CraftingGameTests.link(helper, BOTH_POS, ContainerRole.BOTH),
                CraftingGameTests.link(helper, DEPOSIT_POS, ContainerRole.DEPOSIT));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopBoards.connect(owner, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        UUID workshop = WorkshopBoards.at(level, board).orElseThrow().id();
        WorkshopPortableGameTests.moveTo(helper, owner, 0.5, 1.5);
        helper.assertTrue(WorkshopBoardActions.apply(owner, board, WorkshopAction.pickupChest(Optional.of(helper.absolutePos(DEPOSIT_POS))))
                == WorkshopBoardActions.Outcome.DONE, "The pickup chest is set");
        helper.assertTrue(WorkshopBoardActions.apply(owner, board, WorkshopAction.delivery(delivery.map(helper::absolutePos)))
                == WorkshopBoardActions.Outcome.DONE, "The delivery place is set");
        return new Scene(level, owner, golem, workshop, board);
    }

    /**
     * Saves the golem and removes it, as its chunk unloads. Returns the saved state, which {@link #load} brings back.
     */
    private static CompoundTag unload(ServerLevel level, GolemEntity golem) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        golem.saveWithoutId(output);
        CompoundTag saved = output.buildResult();
        golem.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        return saved;
    }

    /**
     * Saves the board at its place again, so the workshop is loaded, as its chunk loads.
     */
    private static void wake(ServerLevel level, UUID workshop, BlockPos board) {
        Workshops.of(level).update(workshop, current -> current.withBoard(Optional.of(GlobalPos.of(level.dimension(), board))));
    }

    /**
     * Loads the golem from its saved state under its own id, as its chunk loads.
     */
    private static GolemEntity load(ServerLevel level, CompoundTag saved) {
        GolemEntity loaded = EntityTypeRegistry.GOLEM.get().create(level, EntitySpawnReason.LOAD);
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved));
        level.addFreshEntity(loaded);
        return loaded;
    }

    /**
     * Places an order for eight torches from a board held in the owner's hand, bound to the far board, and returns the outcome.
     */
    private static WorkshopBoardActions.Outcome placeWhileAsleep(Scene scene, GlobalPos farBoard, boolean toPlayer) {
        ItemStack held = new ItemStack(ItemRegistry.PORTABLE_ORDER_BOARD.get());
        held.set(DataComponentRegistry.ORDER_BOARD_BINDING.get(), new BoardBinding(scene.workshop(), farBoard));
        scene.owner().setItemInHand(InteractionHand.MAIN_HAND, held);
        BoardAccess carried = BoardAccess.carried(new BoardBinding(scene.workshop(), farBoard));
        return WorkshopBoardActions.apply(scene.owner(), carried, WorkshopAction.placeOrder(new ItemStack(Items.TORCH), 8, Optional.empty(), toPlayer));
    }

    /**
     * Two orders placed while the workshop sleeps, one to the storage and one to the player, are both made and delivered once the workshop wakes,
     * with the delivery place set as given. Items balance: each craft makes four torches from one coal and one stick.
     */
    private static void wakesWithBothOrders(GameTestHelper helper, Optional<BlockPos> delivery, boolean asleep) {
        Scene scene = scene(helper, delivery);
        ServerLevel level = scene.level();
        UUID id = scene.workshop();
        BlockPos far = far(helper);
        GlobalPos farBoard = GlobalPos.of(level.dimension(), far);
        Workshops.of(level).cacheCraftables(id, 1L, List.of(new CraftableCache.Entry(new ItemStack(Items.TORCH), 4, 4)));

        // Asleep: the board goes far away and the golem leaves its chunk. The awake control keeps everything in place.
        CompoundTag saved = null;
        GolemEntity[] golem = {scene.golem()};
        GlobalPos orderBoard = GlobalPos.of(level.dimension(), scene.board());
        if (asleep) {
            Workshops.of(level).update(id, current -> current.withBoard(Optional.of(farBoard)));
            UUID storage = Workshops.of(level).get(id).orElseThrow().storage().orElseThrow();
            SharedStorages.of(level).seen(storage, scene.golem().getUUID(), far);
            saved = unload(level, golem[0]);
            orderBoard = farBoard;
        }

        helper.assertTrue(placeWhileAsleep(scene, orderBoard, false) == WorkshopBoardActions.Outcome.DONE, "An order to the storage is accepted");
        helper.assertTrue(placeWhileAsleep(scene, orderBoard, true) == WorkshopBoardActions.Outcome.DONE, "An order to the player is accepted");
        List<Order> open = Workshops.of(level).get(id).orElseThrow().orders();
        helper.assertTrue(open.size() == 2, "Both orders are open, there are " + open.size());
        Order toStorage = open.get(0);
        Order toPlayer = open.get(1);

        // The golem loads again, then the board, as the chunks load
        if (asleep) {
            golem[0] = load(level, saved);
            wake(level, id, scene.board());
        }
        helper.onEachTick(() -> {
            Workshop current = Workshops.of(level).get(id).orElseThrow();
            helper.assertTrue(OrderAccounting.balanced(level, current), "The accounting holds on every tick");
        });

        helper.runAfterDelay(3000, () -> {
            Workshop current = Workshops.of(level).get(id).orElseThrow();
            Optional<Order> storageDone = current.finishedOrder(toStorage.id());
            Optional<Order> playerDone = current.finishedOrder(toPlayer.id());
            helper.assertTrue(storageDone.isPresent() && storageDone.get().delivered() == 8, "The order to the storage is made and delivered, its state is "
                    + current.orders().stream().map(order -> OrderAccounting.stateOf(level, current, order)).toList());
            helper.assertTrue(playerDone.isPresent() && playerDone.get().delivered() == 8, "The order to the player is made, its state is "
                    + current.orders().stream().map(order -> OrderAccounting.stateOf(level, current, order)).toList());
            int sorted = StorageGameTests.countIn(helper, SORTED_POS, Items.TORCH);
            int both = StorageGameTests.countIn(helper, BOTH_POS, Items.TORCH);
            int deposit = StorageGameTests.countIn(helper, DEPOSIT_POS, Items.TORCH);
            int records = recordTorches(level, id);
            int player = scene.owner().getInventory().countItem(Items.TORCH);
            int pouch = golem[0].getPouch().stacks().stream().filter(stack -> stack.is(Items.TORCH)).mapToInt(ItemStack::getCount).sum();
            int torches = sorted + both + deposit + records + player + pouch;
            // Balance: every craft is one coal and one stick for four torches. An order to the player may take torches a storage order left in the
            // sorted chest, as stock above its target, so the torches that exist are counted, not the torches the orders asked for.
            int coal = StorageGameTests.countIn(helper, SORTED_POS, Items.COAL) + golem[0].getPouch().stacks().stream()
                    .filter(stack -> stack.is(Items.COAL)).mapToInt(ItemStack::getCount).sum();
            int used = 16 - coal;
            helper.assertTrue(used > 0 && torches == 4 * used, "Four torches exist per coal used: " + torches + " torches, " + used + " coal used, sorted "
                    + sorted + ", both " + both + ", deposit " + deposit + ", records " + records + ", player " + player + ", pouch " + pouch);
            helper.succeed();
        });
    }

    private static int recordTorches(ServerLevel level, UUID workshop) {
        int total = 0;
        for (DeliveryRecord record : Workshops.of(level).records()) {
            if (record.workshop().equals(workshop)) {
                for (ItemStack stack : record.stacks()) {
                    if (stack.is(Items.TORCH)) {
                        total += stack.getCount();
                    }
                }
            }
        }
        return total;
    }

    /**
     * Both orders are made and delivered after waking, with no delivery place set: the storage picks the place.
     */
    public static void wakeWithNoDeliveryPlace(GameTestHelper helper) {
        wakesWithBothOrders(helper, Optional.empty(), true);
    }

    /**
     * Both orders are made and delivered after waking, with the both place as the delivery place.
     */
    public static void wakeWithBothDeliveryPlace(GameTestHelper helper) {
        wakesWithBothOrders(helper, Optional.of(BOTH_POS), true);
    }

    /**
     * Both orders are made and delivered after waking, with the sorted chest as the delivery place.
     */
    public static void wakeWithSortedDeliveryPlace(GameTestHelper helper) {
        wakesWithBothOrders(helper, Optional.of(SORTED_POS), true);
    }

    /**
     * Both orders are made and delivered after waking, with the deposit chest as the delivery place.
     */
    public static void wakeWithDepositDeliveryPlace(GameTestHelper helper) {
        wakesWithBothOrders(helper, Optional.of(DEPOSIT_POS), true);
    }

    /**
     * A complete record of the player is taken from the carried board of an asleep workshop: the torches go to the player and the record is gone. The
     * carried board needs no reach, so the player's place does not matter; the board at its place says it is out of reach instead, see BoardAccess.
     */
    public static void takeWhileAsleepFromCarriedBoard(GameTestHelper helper) {
        Scene scene = scene(helper, Optional.empty());
        ServerLevel level = scene.level();
        UUID id = scene.workshop();
        DeliveryRecord record = new DeliveryRecord(UUID.randomUUID(), id, scene.owner().getUUID(), List.of(new ItemStack(Items.TORCH, 4)),
                DeliveryRecord.Stage.WAITING_PICKUP, Optional.empty(), level.getGameTime(), Optional.empty());
        Workshops.of(level).putRecord(record);

        GlobalPos farBoard = GlobalPos.of(level.dimension(), far(helper));
        Workshops.of(level).update(id, current -> current.withBoard(Optional.of(farBoard)));
        ItemStack held = new ItemStack(ItemRegistry.PORTABLE_ORDER_BOARD.get());
        held.set(DataComponentRegistry.ORDER_BOARD_BINDING.get(), new BoardBinding(id, farBoard));
        scene.owner().setItemInHand(InteractionHand.MAIN_HAND, held);

        WorkshopBoardActions.Outcome outcome = WorkshopBoardActions.apply(scene.owner(), BoardAccess.carried(new BoardBinding(id, farBoard)),
                WorkshopAction.takeRecord(record.id()));
        helper.assertTrue(outcome == WorkshopBoardActions.Outcome.DONE, "Take from the carried board of an asleep workshop is done, it was " + outcome);
        helper.assertTrue(scene.owner().getInventory().countItem(Items.TORCH) == 4, "The four torches of the record are in the player's inventory");
        helper.assertTrue(Workshops.of(level).record(record.id()).isEmpty(), "The taken record is gone");
        helper.succeed();
    }

    /**
     * The control of the both place: both orders are made and delivered without any sleep, so the delivery place alone decides the outcome.
     */
    public static void awakeBothDeliveryPlace(GameTestHelper helper) {
        wakesWithBothOrders(helper, Optional.of(BOTH_POS), false);
    }
}
