// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

/**
 * Gametests of the claims of an order while its delivery place is full: the claims of the golems stay reserved, the accounting balances on every
 * tick, and the order is delivered in full once the place has room, also when a golem is picked up and placed again in the middle of its run.
 */
public class WorkshopClaimGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos SECOND_POS = new BlockPos(0, 2, 2);
    private static final BlockPos CATCH_ALL_POS = new BlockPos(2, 2, 0);
    private static final BlockPos TARGET_POS = new BlockPos(6, 2, 2);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final int AMOUNT = 8;
    private static final int INITIAL_TORCHES = 60;
    private static final int TICKS = 900;
    private static final int ROOM_FOR_FOUR_AT = 300;
    private static final int ROOM_FOR_ALL_AT = 500;
    private static final int PICKUP_FROM = 100;
    private static final int PICKUP_UNTIL = 600;

    /**
     * Two golems share an order of eight torches whose explicit place is a full chest. Room for four opens first, then room for all. The accounting
     * balances on every tick.
     */
    public static void claimsStayBalancedWhileFull(GameTestHelper helper) {
        run(helper, false);
    }

    /**
     * As {@link #claimsStayBalancedWhileFull}, and the second golem is picked up in the middle of its run, while the place is full, and placed again.
     */
    public static void claimsStayBalancedAfterPickupAndRestore(GameTestHelper helper) {
        run(helper, true);
    }

    private static void run(GameTestHelper helper, boolean restore) {
        ServerLevel level = helper.getLevel();
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CATCH_ALL_POS, new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        ContainerLink catchAll = StorageGameTests.link(helper, CATCH_ALL_POS, ContainerRole.BOTH);

        ItemStack[] full = new ItemStack[27];
        // Room for four torches at first: the runs start and claim, the deliveries fill the place, and the room is taken away again below
        full[0] = new ItemStack(Items.TORCH, INITIAL_TORCHES);
        for (int slot = 1; slot < full.length; slot++) {
            full[slot] = new ItemStack(Items.COBBLESTONE, 64);
        }
        StorageGameTests.chest(helper, TARGET_POS, full);
        ContainerLink target = StorageGameTests.link(helper, TARGET_POS, ContainerRole.BOTH);

        GolemEntity first = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(catchAll, target), CraftingGameTests.torchTablet(helper));
        GolemEntity[] second = {CraftingGameTests.craftingGolem(helper, SECOND_POS, List.of(catchAll, target), CraftingGameTests.torchTablet(helper))};
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, first);
        second[0].setOwnerUUID(owner.getUUID());
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(owner, level, board, first) == WorkshopBoards.ConnectResult.CONNECTED, "The first golem connects");
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(owner, level, board, second[0]) == WorkshopBoards.ConnectResult.CONNECTED, "The second golem connects");
        WorkshopLinkGameTests.addMat(helper, board, new BlockPos(2, 2, 2));
        UUID workshopId = WorkshopBoards.at(level, board).orElseThrow().id();

        WorkshopOrders.Placement placed = WorkshopOrders.place(level, workshopId, new ItemStack(Items.TORCH), AMOUNT,
                Optional.of(helper.absolutePos(TARGET_POS)), Optional.empty());
        helper.assertTrue(placed.result() == WorkshopOrders.PlaceResult.PLACED, "The order is placed, the result is " + placed.result());
        UUID order = placed.order().orElseThrow().id();
        Container chest = (Container) level.getBlockEntity(helper.absolutePos(TARGET_POS));
        Container catchChest = (Container) level.getBlockEntity(helper.absolutePos(CATCH_ALL_POS));
        AtomicInteger removed = new AtomicInteger();

        for (int tick = 1; tick <= TICKS; tick++) {
            int at = tick;
            helper.runAfterDelay(tick, () -> {
                Workshop workshop = Workshops.of(level).get(workshopId).orElseThrow();
                helper.assertTrue(OrderAccounting.balanced(level, workshop), "The accounting balances at tick " + at);
            });
        }

        AtomicBoolean pickedUp = new AtomicBoolean();
        if (restore) {
            // The pickup happens at the first tick from PICKUP_FROM on at which the second golem has a run: the run is what is carried over
            for (int tick = PICKUP_FROM; tick <= PICKUP_UNTIL; tick++) {
                helper.runAfterDelay(tick, () -> {
                    if (pickedUp.get() || second[0].getCraftRun() == null) {
                        return;
                    }
                    pickedUp.set(true);
                    second[0] = pickUpAndPlace(helper, owner, second[0]);
                });
            }
        }
        helper.runAfterDelay(ROOM_FOR_FOUR_AT, () -> {
            Order before = findOrder(level, workshopId, order).orElseThrow();
            helper.assertTrue(before.delivered() <= 4, "Before room for four, at most four are delivered, delivered " + before.delivered());
            // The place is full once the deliveries have taken the room: then four are taken away, so only four more fit
            int slot = chest.getItem(0).getCount();
            if (slot == 64) {
                chest.setItem(0, new ItemStack(Items.TORCH, 60));
                removed.addAndGet(4);
            }
        });

        helper.runAfterDelay(ROOM_FOR_ALL_AT, () -> {
            removed.addAndGet(chest.getItem(0).getCount());
            chest.setItem(0, ItemStack.EMPTY);
        });

        helper.runAfterDelay(TICKS, () -> {
            Order current = findOrder(level, workshopId, order).orElseThrow();
            helper.assertTrue(current.finished() && current.delivered() == AMOUNT,
                    "The order is delivered in full once there is room, delivered " + current.delivered() + " of " + AMOUNT);

            int coal = countKind(catchChest, Items.COAL) + pouchCount(first, Items.COAL) + pouchCount(second[0], Items.COAL);
            int crafts = 16 - coal;
            int torches = countKind(chest, Items.TORCH) + countKind(catchChest, Items.TORCH) + pouchCount(first, Items.TORCH) + pouchCount(second[0], Items.TORCH);
            helper.assertTrue(!restore || pickedUp.get(), "The second golem was picked up and placed again mid-run");
            helper.assertTrue(pouchCount(first, Items.TORCH) == 0 && pouchCount(second[0], Items.TORCH) == 0,
                    "Nothing is left in the pouches");
            helper.assertTrue(torches == INITIAL_TORCHES + 4 * crafts - removed.get(),
                    "The torches are conserved: " + torches + " against " + (INITIAL_TORCHES + 4 * crafts - removed.get()));
            helper.succeed();
        });
    }

    /**
     * Picks the golem up with the copper stylus, as a player does, and places its golem item again where the golem stood. The golem keeps its
     * membership, and the run it carries goes with the item.
     *
     * @return the placed golem
     */
    private static GolemEntity pickUpAndPlace(GameTestHelper helper, ServerPlayer owner, GolemEntity golem) {
        ServerLevel level = helper.getLevel();
        owner.setShiftKeyDown(true);
        boolean picked = ItemRegistry.COPPER_STYLUS.get().onLeftClickEntity(new ItemStack(ItemRegistry.COPPER_STYLUS.get()), owner, golem);
        owner.setShiftKeyDown(false);
        helper.assertTrue(picked, "The stylus picks the golem up");

        ItemStack item = ItemStack.EMPTY;
        for (int slot = 0; slot < owner.getInventory().getContainerSize(); slot++) {
            if (owner.getInventory().getItem(slot).is(ItemRegistry.GOLEM.get())) {
                item = owner.getInventory().getItem(slot);
                break;
            }
        }
        helper.assertTrue(!item.isEmpty(), "The pickup gives the owner a golem item");

        owner.setItemInHand(InteractionHand.MAIN_HAND, item);
        BlockPos clicked = helper.absolutePos(SECOND_POS.below());
        AABB spawnArea = new AABB(clicked.above()).inflate(1);
        List<UUID> before = level.getEntitiesOfClass(GolemEntity.class, spawnArea).stream().map(GolemEntity::getUUID).toList();
        InteractionResult result = item.useOn(new UseOnContext(owner, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(clicked), Direction.UP, clicked, false)));
        helper.assertTrue(result.consumesAction(), "The golem item is placed again, the result is " + result);

        List<GolemEntity> placed = level.getEntitiesOfClass(GolemEntity.class, spawnArea,
                candidate -> !before.contains(candidate.getUUID()));
        helper.assertTrue(placed.size() == 1, "Placing the item spawns one golem, found " + placed.size());
        helper.assertTrue(placed.getFirst().workshop().isPresent(), "The placed golem is still a member of the workshop");
        return placed.getFirst();
    }

    private static Optional<Order> findOrder(ServerLevel level, UUID workshopId, UUID order) {
        Workshop workshop = Workshops.of(level).get(workshopId).orElseThrow();
        return Stream.concat(workshop.orders().stream(), workshop.finished().stream())
                .filter(candidate -> candidate.id().equals(order))
                .findFirst();
    }

    private static int countKind(Container container, Item kind) {
        int total = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.is(kind)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static int pouchCount(GolemEntity golem, Item kind) {
        int total = 0;
        for (ItemStack stack : golem.getPouch().stacks()) {
            if (stack.is(kind)) {
                total += stack.getCount();
            }
        }
        return total;
    }
}
