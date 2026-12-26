// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.StandingOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSettings;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Gametests of the order board's actions: each one is validated on the server, and a refused action changes nothing. The actions are checked for
 * the reach of the player, for the owner, for linked containers, for stale ids, for the favourites' bounds and for the standing orders' edits.
 */
public class WorkshopActionGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);
    private static final BlockPos OTHER_CHEST_POS = new BlockPos(6, 2, 0);

    /**
     * The owner and a connected golem, with the sorted chest linked and a board. The owner stands next to the board, so the board is in reach.
     *
     * @param level    the level
     * @param owner    the owner, a mock player
     * @param workshop the workshop of the board
     * @param board    the absolute position of the board
     */
    private record Setup(ServerLevel level, ServerPlayer owner, Workshop workshop, BlockPos board) {
    }

    private static Setup setup(GameTestHelper helper, SealConfig seal) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, SORTED_POS, seal, new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        helper.setBlock(OTHER_CHEST_POS, Blocks.CHEST);
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.SORTED));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.assertTrue(WorkshopBoards.connect(owner, level, helper.absolutePos(BOARD_POS), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        Workshop workshop = WorkshopBoards.at(level, helper.absolutePos(BOARD_POS)).orElseThrow();
        standNear(helper, owner);
        return new Setup(level, owner, workshop, helper.absolutePos(BOARD_POS));
    }

    /**
     * Moves the player next to the board, within reach.
     */
    private static void standNear(GameTestHelper helper, ServerPlayer player) {
        Vec3 near = helper.absoluteVec(new Vec3(BOARD_POS.getX() + 0.5, 2, BOARD_POS.getZ() + 1.5));
        player.teleportTo(helper.getLevel(), near.x, near.y, near.z, Set.of(), 0F, 0F, false);
    }

    /**
     * Moves the player far from the board: the board is out of reach.
     */
    private static void standFar(GameTestHelper helper, ServerPlayer player) {
        Vec3 far = helper.absoluteVec(new Vec3(40.5, 2, 40.5));
        player.teleportTo(helper.getLevel(), far.x, far.y, far.z, Set.of(), 0F, 0F, false);
    }

    private static Workshop saved(Setup setup) {
        return Workshops.of(setup.level()).get(setup.workshop().id()).orElseThrow();
    }

    /**
     * An order's delivery place must be a linked container: an unlinked chest is refused and nothing is placed; the linked chest is accepted, and an
     * order with no place goes by the storage rules.
     */
    public static void orderTargetMustBeLinked(GameTestHelper helper) {
        Setup setup = setup(helper, CraftingGameTests.stock(new Item[]{Items.TORCH}, 0));
        int before = saved(setup).orders().size();

        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(),
                        WorkshopAction.placeOrder(new ItemStack(Items.TORCH), 4, Optional.of(helper.absolutePos(OTHER_CHEST_POS))))
                == WorkshopBoardActions.Outcome.BAD_TARGET, "An unlinked chest is no delivery place");
        helper.assertTrue(saved(setup).orders().size() == before, "A refused order is not placed");

        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(),
                        WorkshopAction.placeOrder(new ItemStack(Items.TORCH), 4, Optional.of(helper.absolutePos(SORTED_POS))))
                == WorkshopBoardActions.Outcome.DONE, "The linked chest is a delivery place");
        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(),
                        WorkshopAction.placeOrder(new ItemStack(Items.TORCH), 4, Optional.empty()))
                == WorkshopBoardActions.Outcome.DONE, "An order with no place goes by the storage rules");
        helper.assertTrue(saved(setup).orders().size() == before + 2, "The two accepted orders are placed");
        helper.succeed();
    }

    /**
     * Only the owner sets the delivery place and the priority. The owner's choice must be a linked container, and an empty choice clears it.
     */
    public static void deliveryAndPriorityAreOwnerOnly(GameTestHelper helper) {
        Setup setup = setup(helper, CraftingGameTests.stock(new Item[]{Items.TORCH}, 0));
        ServerPlayer stranger = MockPlayers.serverPlayer(helper);
        standNear(helper, stranger);

        helper.assertTrue(WorkshopBoardActions.apply(stranger, setup.board(), WorkshopAction.delivery(Optional.of(helper.absolutePos(SORTED_POS))))
                == WorkshopBoardActions.Outcome.NOT_OWNER, "A stranger may not set the delivery place");
        helper.assertTrue(WorkshopBoardActions.apply(stranger, setup.board(), WorkshopAction.ordersFirst(false))
                == WorkshopBoardActions.Outcome.NOT_OWNER, "A stranger may not set the priority");

        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(), WorkshopAction.delivery(Optional.of(helper.absolutePos(OTHER_CHEST_POS))))
                == WorkshopBoardActions.Outcome.BAD_TARGET, "The owner may only choose a linked container");
        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(), WorkshopAction.delivery(Optional.of(helper.absolutePos(SORTED_POS))))
                == WorkshopBoardActions.Outcome.DONE, "The owner sets the linked container");
        helper.assertTrue(saved(setup).settings().delivery().equals(Optional.of(helper.absolutePos(SORTED_POS))),
                "The delivery place is saved");

        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(), WorkshopAction.ordersFirst(false))
                == WorkshopBoardActions.Outcome.DONE, "The owner sets the priority");
        helper.assertTrue(!saved(setup).settings().ordersFirst(), "The priority is saved");

        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(), WorkshopAction.delivery(Optional.empty()))
                == WorkshopBoardActions.Outcome.DONE, "The owner clears the delivery place");
        helper.assertTrue(saved(setup).settings().delivery().isEmpty(), "The cleared place is saved");
        helper.succeed();
    }

    /**
     * Favourites hold only what the workshop makes, unpinning always works, and the list is bounded: a longer list keeps its bound.
     */
    public static void favouritesAreBoundedAndCraftable(GameTestHelper helper) {
        Setup setup = setup(helper, CraftingGameTests.stock(new Item[]{Items.TORCH}, 0));

        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(), WorkshopAction.favourite(new ItemStack(Items.TORCH), true))
                == WorkshopBoardActions.Outcome.DONE, "A torch is craftable, so it can be a favourite");
        helper.assertTrue(saved(setup).settings().favourites().stream().anyMatch(stack -> stack.is(Items.TORCH)), "The favourite is saved");
        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(), WorkshopAction.favourite(new ItemStack(Items.CAKE), true))
                == WorkshopBoardActions.Outcome.REFUSED, "A cake is not made here, so it cannot be a favourite");
        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(), WorkshopAction.favourite(new ItemStack(Items.TORCH), false))
                == WorkshopBoardActions.Outcome.DONE, "A favourite is unpinned");
        helper.assertTrue(saved(setup).settings().favourites().isEmpty(), "The unpinned favourite is gone");

        WorkshopSettings settings = WorkshopSettings.DEFAULT;
        for (Item item : BuiltInRegistries.ITEM.stream().limit(WorkshopSettings.MAX_FAVOURITES + 10L).toList()) {
            settings = settings.withFavourite(new ItemStack(item), true);
        }
        helper.assertTrue(settings.favourites().size() == WorkshopSettings.MAX_FAVOURITES,
                "The favourites keep their bound, they hold " + settings.favourites().size());
        helper.succeed();
    }

    /**
     * Actions with ids that are not open orders, and actions from a player out of reach, change nothing and say why.
     */
    public static void staleIdsAndReachAreRefused(GameTestHelper helper) {
        Setup setup = setup(helper, CraftingGameTests.stock(new Item[]{Items.TORCH}, 0));
        UUID order = WorkshopOrders.place(setup.level(), setup.workshop().id(), new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty())
                .order().orElseThrow().id();

        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(), WorkshopAction.cancelOrder(UUID.randomUUID()))
                == WorkshopBoardActions.Outcome.NOT_FOUND, "An unknown order cannot be cancelled");
        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(), WorkshopAction.moveToTop(UUID.randomUUID()))
                == WorkshopBoardActions.Outcome.NOT_FOUND, "An unknown order cannot be moved");
        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(), WorkshopAction.moveToTop(order))
                == WorkshopBoardActions.Outcome.DONE, "An open order moves to the top");

        WorkshopOrders.cancel(setup.level(), setup.workshop().id(), order);
        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(), WorkshopAction.cancelOrder(order))
                == WorkshopBoardActions.Outcome.NOT_FOUND, "A cancelled order is not open any more");

        standFar(helper, setup.owner());
        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(), WorkshopAction.placeOrder(new ItemStack(Items.TORCH), 4, Optional.empty()))
                == WorkshopBoardActions.Outcome.NO_BOARD, "A player out of reach may not use the board");
        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(), new WorkshopAction(WorkshopAction.Kind.NONE, Optional.empty(),
                Optional.empty(), ItemStack.EMPTY, 0, 0, 0, false)) == WorkshopBoardActions.Outcome.NONE, "An unknown action does nothing");
        helper.succeed();
    }

    /**
     * A standing order is edited on its seal, with the amount the player saw. A stale amount, a stale item or a seal that is not there is refused,
     * and an amount above the seal's limit is refused too.
     */
    public static void standingAmountIsCheckedAgainstTheSeal(GameTestHelper helper) {
        Setup setup = setup(helper, CraftingGameTests.stock(new Item[]{Items.TORCH}, 64));
        StandingOrders.Standing seen = StandingOrders.list(setup.level(), setup.workshop()).get(0);

        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(),
                        WorkshopAction.standingAmount(seen.seal(), seen.index(), seen.kind(), 32, 16)) == WorkshopBoardActions.Outcome.CHANGED,
                "An amount the player did not see is refused");
        helper.assertTrue(StandingOrders.list(setup.level(), setup.workshop()).get(0).amount() == 64, "A refused edit keeps the amount");

        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(),
                        WorkshopAction.standingAmount(seen.seal(), seen.index(), new ItemStack(Items.STICK), 64, 16)) == WorkshopBoardActions.Outcome.CHANGED,
                "A standing amount for another item is refused");

        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(),
                        WorkshopAction.standingAmount(seen.seal(), seen.index(), seen.kind(), 64, SealConfig.MAX_STOCK + 1)) == WorkshopBoardActions.Outcome.REFUSED,
                "An amount above the limit is refused");

        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(),
                        WorkshopAction.standingAmount(seen.seal(), seen.index(), seen.kind(), 64, 16)) == WorkshopBoardActions.Outcome.DONE,
                "The amount the player saw is set");
        helper.assertTrue(StandingOrders.list(setup.level(), setup.workshop()).get(0).amount() == 16, "The new amount is the seal's target");

        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(),
                        WorkshopAction.standingAmount(setup.board(), seen.index(), seen.kind(), 16, 8)) == WorkshopBoardActions.Outcome.UNLOADED,
                "A position that is no seal of the workshop is not a standing order");
        helper.succeed();
    }

    /**
     * A stranger standing at the board may not change a standing amount: only the workshop's owner may, and the seal keeps its amount.
     */
    public static void standingAmountRefusedForStranger(GameTestHelper helper) {
        Setup setup = setup(helper, CraftingGameTests.stock(new Item[]{Items.TORCH}, 64));
        StandingOrders.Standing seen = StandingOrders.list(setup.level(), setup.workshop()).get(0);
        ServerPlayer stranger = MockPlayers.serverPlayer(helper);
        standNear(helper, stranger);

        helper.assertTrue(WorkshopBoardActions.apply(stranger, setup.board(),
                        WorkshopAction.standingAmount(seen.seal(), seen.index(), seen.kind(), 64, 16)) == WorkshopBoardActions.Outcome.NOT_OWNER,
                "A stranger may not change a standing amount");
        helper.assertTrue(StandingOrders.list(setup.level(), setup.workshop()).get(0).amount() == 64, "The refused edit keeps the amount");
        helper.succeed();
    }

    /**
     * The gate of a standing edit: a non-owner is refused first, then a player who may not interact with the seal, and only the owner who may
     * interact passes.
     */
    public static void standingGateRefusesNonOwnerThenUninteractable(GameTestHelper helper) {
        helper.assertTrue(WorkshopBoardActions.standingGate(true, true).isEmpty(), "The owner who may interact passes the gate");
        helper.assertTrue(WorkshopBoardActions.standingGate(false, true).orElseThrow() == WorkshopBoardActions.Outcome.NOT_OWNER,
                "A non-owner is refused, whatever the seal allows");
        helper.assertTrue(WorkshopBoardActions.standingGate(false, false).orElseThrow() == WorkshopBoardActions.Outcome.NOT_OWNER,
                "A non-owner who may not interact is refused as a non-owner");
        helper.assertTrue(WorkshopBoardActions.standingGate(true, false).orElseThrow() == WorkshopBoardActions.Outcome.NOT_ALLOWED,
                "The owner who may not interact with the seal is refused");
        helper.succeed();
    }

    /**
     * The production edit calls the gate with the seal's interact check: outside the world border the seal may not be interacted with, so the owner's
     * edit is refused as not allowed and the amount stays. The border is restored after the test.
     */
    public static void standingEditRefusedWhereSealMayNotBeInteractedWith(GameTestHelper helper) {
        Setup setup = setup(helper, CraftingGameTests.stock(new Item[]{Items.TORCH}, 64));
        StandingOrders.Standing seen = StandingOrders.list(setup.level(), setup.workshop()).get(0);
        WorldBorder border = setup.level().getWorldBorder();
        double centerX = border.getCenterX();
        double centerZ = border.getCenterZ();
        double size = border.getSize();
        try {
            border.setCenter(0, 0);
            border.setSize(2);
            helper.assertTrue(!setup.level().mayInteract(setup.owner(), seen.seal()), "The seal lies outside the border, so it may not be interacted with");
            helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(),
                            WorkshopAction.standingAmount(seen.seal(), seen.index(), seen.kind(), 64, 16)) == WorkshopBoardActions.Outcome.NOT_ALLOWED,
                    "An owner who may not interact with the seal is refused");
        } finally {
            border.setCenter(centerX, centerZ);
            border.setSize(size);
        }
        helper.assertTrue(StandingOrders.list(setup.level(), setup.workshop()).get(0).amount() == 64, "A refused edit keeps the amount");
        helper.succeed();
    }

    /**
     * An amount of zero on a standing order removes the target: it is no longer a standing order of the workshop.
     */
    public static void standingZeroRemovesTheTarget(GameTestHelper helper) {
        Setup setup = setup(helper, CraftingGameTests.stock(new Item[]{Items.TORCH}, 64));
        StandingOrders.Standing seen = StandingOrders.list(setup.level(), setup.workshop()).get(0);
        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(),
                        WorkshopAction.standingAmount(seen.seal(), seen.index(), seen.kind(), 64, 0)) == WorkshopBoardActions.Outcome.DONE,
                "A zero amount is accepted");
        helper.assertTrue(StandingOrders.list(setup.level(), setup.workshop()).stream()
                .noneMatch(standing -> standing.seal().equals(seen.seal()) && standing.index() == seen.index()), "The target is removed");
        helper.succeed();
    }

    /**
     * A standing order whose golems are not loaded is not in the list, so it cannot be edited: the edit is refused, and the chest gets nothing.
     */
    public static void standingEditRefusedWhenGolemsUnloaded(GameTestHelper helper) {
        Setup setup = setup(helper, CraftingGameTests.stock(new Item[]{Items.TORCH}, 64));
        StandingOrders.Standing seen = StandingOrders.list(setup.level(), setup.workshop()).get(0);
        for (GolemEntity golem : setup.level().getEntitiesOfClass(GolemEntity.class, helper.getBounds().inflate(4))) {
            golem.discard();
        }

        helper.assertTrue(StandingOrders.setAmount(setup.level(), setup.workshop(), seen.seal(), seen.index(), seen.kind(), seen.amount(), 8)
                == StandingOrders.EditResult.NOT_FOUND, "A standing order with no loaded golem cannot be edited");
        helper.assertTrue(CraftingGameTests.countIn(helper, SORTED_POS, Items.TORCH) == 0, "The refused edit puts no torch in the chest");
        helper.succeed();
    }

    /**
     * An item is its components too: a torch with a custom name is not a torch the workshop makes, so it can be neither ordered nor pinned, while the
     * plain torch can be both.
     */
    public static void componentsDecideTheItem(GameTestHelper helper) {
        Setup setup = setup(helper, CraftingGameTests.stock(new Item[]{Items.TORCH}, 0));
        ItemStack named = new ItemStack(Items.TORCH);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Named"));

        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(), WorkshopAction.placeOrder(named, 4, Optional.empty()))
                == WorkshopBoardActions.Outcome.NO_RECIPE, "A named torch is not a torch the workshop makes, so it is not ordered");
        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(), WorkshopAction.favourite(named, true))
                == WorkshopBoardActions.Outcome.REFUSED, "A named torch cannot be pinned");
        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(), WorkshopAction.placeOrder(new ItemStack(Items.TORCH), 4, Optional.empty()))
                == WorkshopBoardActions.Outcome.DONE, "The plain torch is ordered");
        helper.assertTrue(WorkshopBoardActions.apply(setup.owner(), setup.board(), WorkshopAction.favourite(new ItemStack(Items.TORCH), true))
                == WorkshopBoardActions.Outcome.DONE, "The plain torch is pinned");
        helper.assertTrue(saved(setup).orders().stream().noneMatch(order -> order.result().has(DataComponents.CUSTOM_NAME)),
                "No order is for the named torch");
        helper.succeed();
    }
}
