// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardAccess;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardBinding;
import com.klikli_dev.principiamagica.content.golem.workshop.board.PreviewLimiter;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopPreview;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopPreviews;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the remote order session: the access of a carried board is checked on every action, so a far player with the bound item may do what a
 * player at the board may, not more. The item's dropping, rebinding, another dimension, and forged ids change nothing.
 */
public class WorkshopRemoteGameTests {

    private static ItemStack bound(WorkshopPortableGameTests.Scene scene, GlobalPos board) {
        return WorkshopPortableGameTests.holdBound(scene, scene.board(), board);
    }

    private static BoardBinding bindingOf(WorkshopPortableGameTests.Scene scene) {
        return new BoardBinding(scene.workshop().id(), GlobalPos.of(scene.level().dimension(), scene.board()));
    }

    /**
     * A player with the bound item, forty blocks from the board, places an order. The same action from the same spot without the item is refused.
     */
    public static void carriedFarPlacesOrder(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        bound(scene, GlobalPos.of(scene.level().dimension(), scene.board()));
        WorkshopPortableGameTests.moveTo(helper, scene.owner(), 40.5, 40.5);

        BoardAccess access = BoardAccess.carried(bindingOf(scene));
        WorkshopAction order = WorkshopAction.placeOrder(new ItemStack(Items.TORCH), 4, Optional.empty());
        helper.assertTrue(WorkshopBoardActions.apply(scene.owner(), access, order) == WorkshopBoardActions.Outcome.DONE,
                "A carried board places an order from far away");
        helper.assertTrue(Workshops.of(scene.level()).get(scene.workshop().id()).orElseThrow().orders().size() == 1,
                "The far order is kept");

        helper.assertTrue(WorkshopBoardActions.apply(scene.owner(), BoardAccess.atBoard(scene.board()), order) == WorkshopBoardActions.Outcome.NO_BOARD,
                "Without standing at the board, the board's own access is refused");
        helper.succeed();
    }

    /**
     * A stranger carrying the bound item may order, as anyone at the board may, but may not change the delivery place or the priority: the owner's
     * rights do not come with the item.
     */
    public static void strangerWithItemOrdersButNotOwns(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerPlayer stranger = MockPlayers.serverPlayer(helper);
        ItemStack held = new ItemStack(ItemRegistry.PORTABLE_ORDER_BOARD.get());
        held.set(DataComponentRegistry.ORDER_BOARD_BINDING.get(), bindingOf(scene));
        stranger.setItemInHand(InteractionHand.MAIN_HAND, held);
        BoardAccess access = BoardAccess.carried(bindingOf(scene));

        helper.assertTrue(WorkshopBoardActions.apply(stranger, access, WorkshopAction.placeOrder(new ItemStack(Items.TORCH), 4, Optional.empty()))
                == WorkshopBoardActions.Outcome.DONE, "A stranger with the item may order");
        helper.assertTrue(WorkshopBoardActions.apply(stranger, access, WorkshopAction.ordersFirst(false))
                == WorkshopBoardActions.Outcome.NOT_OWNER, "A stranger with the item may not set the priority");
        helper.assertTrue(WorkshopBoardActions.apply(stranger, access, WorkshopAction.delivery(Optional.empty()))
                == WorkshopBoardActions.Outcome.NOT_OWNER, "A stranger with the item may not set the delivery place");
        helper.succeed();
    }

    /**
     * Once the item has left the inventory, the same access refuses every action, and no order is placed.
     */
    public static void droppedItemRefusesActions(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        bound(scene, GlobalPos.of(scene.level().dimension(), scene.board()));
        BoardAccess access = BoardAccess.carried(bindingOf(scene));
        scene.owner().setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

        helper.assertTrue(WorkshopBoardActions.apply(scene.owner(), access, WorkshopAction.placeOrder(new ItemStack(Items.TORCH), 4, Optional.empty()))
                == WorkshopBoardActions.Outcome.NOT_CARRIED, "A dropped item refuses the order");
        helper.assertTrue(Workshops.of(scene.level()).get(scene.workshop().id()).orElseThrow().orders().isEmpty(),
                "A refused order is not placed");
        helper.succeed();
    }

    /**
     * An access to one binding is refused while the player carries the item bound to another board or workshop: a stale access never acts on the
     * board the item now names.
     */
    public static void reboundItemRefusesOldAccess(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        BoardBinding old = bindingOf(scene);
        ItemStack held = new ItemStack(ItemRegistry.PORTABLE_ORDER_BOARD.get());
        held.set(DataComponentRegistry.ORDER_BOARD_BINDING.get(), new BoardBinding(UUID.randomUUID(), old.board()));
        scene.owner().setItemInHand(InteractionHand.MAIN_HAND, held);

        helper.assertTrue(WorkshopBoardActions.apply(scene.owner(), BoardAccess.carried(old),
                        WorkshopAction.placeOrder(new ItemStack(Items.TORCH), 4, Optional.empty())) == WorkshopBoardActions.Outcome.NOT_CARRIED,
                "An access to the old binding is refused");
        helper.succeed();
    }

    /**
     * A carried binding to another dimension is refused for every action, whatever the item holds.
     */
    public static void otherDimensionRefusesActions(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        GlobalPos netherBoard = GlobalPos.of(Level.NETHER, scene.board());
        ItemStack held = bound(scene, netherBoard);

        BoardAccess access = BoardAccess.carried(new BoardBinding(scene.workshop().id(), netherBoard));
        helper.assertTrue(WorkshopBoardActions.apply(scene.owner(), access, WorkshopAction.placeOrder(new ItemStack(Items.TORCH), 4, Optional.empty()))
                == WorkshopBoardActions.Outcome.OTHER_DIMENSION, "A board in another dimension refuses the order");
        helper.assertTrue(held.has(DataComponentRegistry.ORDER_BOARD_BINDING.get()), "The binding of another dimension is kept");
        helper.succeed();
    }

    /**
     * A forged id, an order that is not there, changes nothing, even through a valid carried access.
     */
    public static void forgedOrderIdRefused(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        bound(scene, GlobalPos.of(scene.level().dimension(), scene.board()));
        BoardAccess access = BoardAccess.carried(bindingOf(scene));

        helper.assertTrue(WorkshopBoardActions.apply(scene.owner(), access, WorkshopAction.cancelOrder(UUID.randomUUID()))
                == WorkshopBoardActions.Outcome.NOT_FOUND, "A forged order id is not found");
        helper.succeed();
    }

    /**
     * The preview answers the carried board from anywhere in the dimension, and refuses the board's own access out of reach.
     */
    public static void previewReachesCarriedBoard(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        bound(scene, GlobalPos.of(scene.level().dimension(), scene.board()));
        WorkshopPortableGameTests.moveTo(helper, scene.owner(), 40.5, 40.5);

        WorkshopPreview carried = WorkshopPreviews.answer(scene.owner(), BoardAccess.carried(bindingOf(scene)),
                new ItemStack(Items.TORCH), 4, new PreviewLimiter(), 0);
        helper.assertTrue(carried.status() != WorkshopPreview.Status.NO_BOARD, "The carried board answers a preview from far away");

        WorkshopPreview far = WorkshopPreviews.answer(scene.owner(), BoardAccess.atBoard(scene.board()),
                new ItemStack(Items.TORCH), 4, new PreviewLimiter(), 0);
        helper.assertTrue(far.status() == WorkshopPreview.Status.NO_BOARD, "A player out of reach gets no preview from the board");
        helper.succeed();
    }
}
