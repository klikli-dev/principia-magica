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
import com.klikli_dev.principiamagica.content.seal.SealBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

/**
 * Gametests of an automatic order's delivery, when the seal of the place it chose changes while its results are on the way: the results go to another
 * place that takes them, or back to storage, and the order shows the state that is true.
 */
public class AutomaticDeliveryGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos CATCH_ALL_POS = new BlockPos(2, 2, 0);
    private static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);
    private static final BlockPos SEAL_POS = new BlockPos(5, 2, 0);
    private static final BlockPos SPARE_POS = new BlockPos(6, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final int AMOUNT = 4;
    private static final int TICKS = 800;

    /**
     * An automatic order of four torches delivers into the sorted chest it chose. While the golem carries the torches, the seal of that chest is
     * changed to refuse torches. Another deposit place takes the results, and the order is delivered in full.
     */
    public static void sealChangeMidRunMovesDeliveryToAnotherPlace(GameTestHelper helper) {
        run(helper, true);
    }

    /**
     * As {@link #sealChangeMidRunMovesDeliveryToAnotherPlace}, with the sorted chest as the only destination: no place takes torches any more, so the
     * results go back into the supply chest, nothing is delivered, and the order shows that no place takes its item.
     */
    public static void sealChangeMidRunWithNoPlaceReturnsToStorage(GameTestHelper helper) {
        run(helper, false);
    }

    private static void run(GameTestHelper helper, boolean spare) {
        ServerLevel level = helper.getLevel();
        StorageGameTests.buildFloor(helper);
        ItemStack[] ingredients = {new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16)};
        List<ContainerLink> links = new ArrayList<>();
        if (spare) {
            StorageGameTests.chest(helper, CATCH_ALL_POS, ingredients);
            links.add(StorageGameTests.link(helper, CATCH_ALL_POS, ContainerRole.BOTH));
        }
        // With no spare place, the sorted chest holds the ingredients too: it is the only place results go into. A supply chest takes them back
        if (!spare) {
            StorageGameTests.chest(helper, CATCH_ALL_POS);
            links.add(StorageGameTests.link(helper, CATCH_ALL_POS, ContainerRole.SUPPLY));
        }
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 8), spare ? new ItemStack[0] : ingredients);
        links.add(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH));
        if (spare) {
            StorageGameTests.chest(helper, SPARE_POS);
            links.add(StorageGameTests.link(helper, SPARE_POS, ContainerRole.BOTH));
        }

        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(owner, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects");
        WorkshopLinkGameTests.addMat(helper, board, new BlockPos(2, 2, 2));
        UUID workshopId = WorkshopBoards.at(level, board).orElseThrow().id();

        WorkshopOrders.Placement placed = WorkshopOrders.place(level, workshopId, new ItemStack(Items.TORCH), AMOUNT, Optional.empty(), Optional.empty());
        helper.assertTrue(placed.result() == WorkshopOrders.PlaceResult.PLACED, "The order is placed, the result is " + placed.result());
        UUID order = placed.order().orElseThrow().id();

        Container sortedChest = (Container) level.getBlockEntity(helper.absolutePos(SORTED_POS));
        AtomicBoolean changed = new AtomicBoolean();
        AtomicInteger sortedAtChange = new AtomicInteger();

        for (int tick = 1; tick <= 400; tick++) {
            helper.runAfterDelay(tick, () -> {
                if (changed.get() || count(golem, Items.TORCH) == 0) {
                    return;
                }
                // The golem carries the results: the seal of the chosen chest now refuses torches
                changed.set(true);
                sortedAtChange.set(countKind(sortedChest, Items.TORCH));
                SealBlockEntity seal = helper.getBlockEntity(SEAL_POS, SealBlockEntity.class);
                seal.setConfig(CraftingGameTests.stock(new Item[]{Items.STICK}, 8));
            });
        }

        helper.runAfterDelay(TICKS, () -> {
            helper.assertTrue(changed.get(), "The seal changed while the golem carried the torches");
            Workshop workshop = Workshops.of(level).get(workshopId).orElseThrow();
            helper.assertTrue(OrderAccounting.balanced(level, workshop), "The accounting balances");
            Optional<Order> current = Stream.concat(workshop.orders().stream(), workshop.finished().stream())
                    .filter(candidate -> candidate.id().equals(order)).findFirst();
            helper.assertTrue(current.isPresent(), "The order is on the board");
            helper.assertTrue(count(golem, Items.TORCH) == 0, "The golem's pouch holds no torches at the end");
            if (spare) {
                helper.assertTrue(countKind(sortedChest, Items.TORCH) == sortedAtChange.get(),
                        "The chest with the changed seal receives no torch after the change");
                helper.assertTrue(current.get().finished() && current.get().delivered() == AMOUNT,
                        "The order is delivered in full to another place, delivered " + current.get().delivered());
                int others = countKind(catchAllChest(helper), Items.TORCH) + countKind((Container) level.getBlockEntity(helper.absolutePos(SPARE_POS)), Items.TORCH);
                helper.assertTrue(others == AMOUNT, "The other places hold the four torches, they hold " + others);
            } else {
                helper.assertTrue(current.get().delivered() == 0, "Nothing is delivered with no place that takes torches, delivered " + current.get().delivered());
                OrderAccounting.State state = OrderAccounting.stateOf(level, workshop, current.get());
                helper.assertTrue(state == OrderAccounting.State.NO_ACCEPTOR, "The order says that no place takes its item, the state is " + state);
                helper.assertTrue(countKind(catchAllChest(helper), Items.TORCH) == AMOUNT, "The four torches are back in the supply chest, it holds "
                        + countKind(catchAllChest(helper), Items.TORCH));
                helper.assertTrue(countKind(sortedChest, Items.TORCH) == 0, "The chest whose seal refuses torches takes none, it holds "
                        + countKind(sortedChest, Items.TORCH));
            }
            helper.succeed();
        });
    }

    private static Container catchAllChest(GameTestHelper helper) {
        return (Container) helper.getLevel().getBlockEntity(helper.absolutePos(CATCH_ALL_POS));
    }

    private static int count(GolemEntity golem, Item kind) {
        int total = 0;
        for (ItemStack stack : golem.getPouch().stacks()) {
            if (stack.is(kind)) {
                total += stack.getCount();
            }
        }
        return total;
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
}
