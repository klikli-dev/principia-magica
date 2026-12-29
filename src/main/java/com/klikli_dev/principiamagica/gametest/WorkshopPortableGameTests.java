// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardBinding;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardMenu;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Gametests of the portable order board: a click on the board binds the item, the item in the air opens the bound board from the inventory, and the
 * binding is checked on each use. A board that is gone or a workshop that changed clears the binding, another dimension keeps it.
 */
public class WorkshopPortableGameTests {
    static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);

    /**
     * A connected golem with its sorted chest and a board, and the owner standing next to the board.
     */
    record Scene(ServerLevel level, ServerPlayer owner, Workshop workshop, BlockPos board) {
    }

    static Scene scene(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 0),
                new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(owner, level, helper.absolutePos(BOARD_POS), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        Workshop workshop = WorkshopBoards.at(level, helper.absolutePos(BOARD_POS)).orElseThrow();
        WorkshopLinkGameTests.addMat(helper, helper.absolutePos(BOARD_POS), new BlockPos(2, 2, 2));
        workshop = WorkshopBoards.at(level, helper.absolutePos(BOARD_POS)).orElseThrow();
        moveTo(helper, owner, 0.5, 1.5);
        return new Scene(level, owner, workshop, helper.absolutePos(BOARD_POS));
    }

    static void moveTo(GameTestHelper helper, ServerPlayer player, double dx, double dz) {
        Vec3 spot = helper.absoluteVec(new Vec3(BOARD_POS.getX() + dx, 2, BOARD_POS.getZ() + dz));
        player.teleportTo(helper.getLevel(), spot.x, spot.y, spot.z, Set.of(), 0F, 0F, false);
    }

    /**
     * Holds a portable board in the main hand, bound to the board, and returns the held stack.
     */
    static ItemStack holdBound(Scene scene, BlockPos board, GlobalPos bound) {
        ItemStack held = new ItemStack(ItemRegistry.PORTABLE_ORDER_BOARD.get());
        held.set(DataComponentRegistry.ORDER_BOARD_BINDING.get(), new BoardBinding(scene.workshop().id(), bound));
        scene.owner().setItemInHand(InteractionHand.MAIN_HAND, held);
        return scene.owner().getMainHandItem();
    }

    private static Optional<BoardBinding> bindingOf(ItemStack stack) {
        return Optional.ofNullable(stack.get(DataComponentRegistry.ORDER_BOARD_BINDING.get()));
    }

    /**
     * A click on the board with an unbound portable board binds it to the board's workshop and position, and the item keeps no other board.
     */
    public static void clickBindsToBoard(GameTestHelper helper) {
        Scene scene = scene(helper);
        ItemStack held = new ItemStack(ItemRegistry.PORTABLE_ORDER_BOARD.get());
        scene.owner().setItemInHand(InteractionHand.MAIN_HAND, held);
        held = scene.owner().getMainHandItem();

        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(scene.board()), Direction.NORTH, scene.board(), false);
        InteractionResult result = ItemRegistry.PORTABLE_ORDER_BOARD.get()
                .useOn(new UseOnContext(scene.level(), scene.owner(), InteractionHand.MAIN_HAND, held, hit));

        helper.assertTrue(result == InteractionResult.SUCCESS, "The click binds the board");
        BoardBinding binding = bindingOf(held).orElseThrow(() -> new AssertionError("The portable board is not bound"));
        helper.assertTrue(binding.workshop().equals(scene.workshop().id()), "The binding names the board's workshop");
        helper.assertTrue(binding.board().equals(GlobalPos.of(scene.level().dimension(), scene.board())),
                "The binding names the board's dimension and position");
        helper.assertTrue(!(scene.owner().containerMenu instanceof OrderBoardMenu), "Binding does not open the screen");
        helper.succeed();
    }

    /**
     * A right click on the board, sent the way the game sends it, goes through the game mode: the item binds to the board, and the board's own use does
     * not run first, so its screen does not open.
     */
    public static void clickBindsThroughGameMode(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerPlayer owner = scene.owner();
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegistry.PORTABLE_ORDER_BOARD.get()));
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(scene.board()), Direction.NORTH, scene.board(), false);

        InteractionResult result = owner.gameMode.useItemOn(owner, scene.level(), owner.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(!(owner.containerMenu instanceof OrderBoardMenu), "A right click on the board does not open its screen");
        helper.assertTrue(bindingOf(owner.getMainHandItem()).isPresent(), "A right click on the board binds the item");
        helper.assertTrue(result.consumesAction(), "The click on the board is used");
        helper.succeed();
    }

    /**
     * A click on another block passes, and the game then sends the plain use of the item, which opens the bound board. The same chain as the game:
     * the game mode answers PASS for the block, then uses the item in the air.
     */
    public static void groundClickPassesToPlainUse(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerPlayer owner = scene.owner();
        BlockPos stone = new BlockPos(6, 2, 6);
        helper.setBlock(stone, Blocks.STONE);
        ItemStack held = holdBound(scene, scene.board(), GlobalPos.of(scene.level().dimension(), scene.board()));
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(stone)), Direction.UP, helper.absolutePos(stone), false);

        InteractionResult click = owner.gameMode.useItemOn(owner, scene.level(), held, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(click == InteractionResult.PASS, "A click on another block passes, so the plain use can follow");
        helper.assertTrue(!(owner.containerMenu instanceof OrderBoardMenu), "The click alone opens nothing");

        owner.gameMode.useItem(owner, scene.level(), owner.getMainHandItem(), InteractionHand.MAIN_HAND);
        helper.assertTrue(owner.containerMenu instanceof OrderBoardMenu, "The plain use opens the bound board");
        helper.succeed();
    }

    /**
     * A bound portable board used in the air opens the board's screen from anywhere in the same dimension. The screen stays open out of reach, as
     * the item is still carried.
     */
    public static void useInAirOpensBoundBoard(GameTestHelper helper) {
        Scene scene = scene(helper);
        ItemStack held = holdBound(scene, scene.board(), GlobalPos.of(scene.level().dimension(), scene.board()));

        InteractionResult result = ItemRegistry.PORTABLE_ORDER_BOARD.get().use(scene.level(), scene.owner(), InteractionHand.MAIN_HAND);
        helper.assertTrue(result == InteractionResult.SUCCESS, "The bound board is used in the air");
        helper.assertTrue(scene.owner().containerMenu instanceof OrderBoardMenu, "The bound board's screen opens in the air");

        moveTo(helper, scene.owner(), 40.5, 40.5);
        helper.assertTrue(((OrderBoardMenu) scene.owner().containerMenu).stillValid(scene.owner()),
                "The carried board's screen stays valid out of reach");
        helper.succeed();
    }

    /**
     * An unbound portable board used in the air tells the player, and opens nothing.
     */
    public static void unboundUseOpensNothing(GameTestHelper helper) {
        Scene scene = scene(helper);
        scene.owner().setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegistry.PORTABLE_ORDER_BOARD.get()));
        InteractionResult result = ItemRegistry.PORTABLE_ORDER_BOARD.get().use(scene.level(), scene.owner(), InteractionHand.MAIN_HAND);
        helper.assertTrue(result == InteractionResult.FAIL, "An unbound board is refused");
        helper.assertTrue(!(scene.owner().containerMenu instanceof OrderBoardMenu), "No screen opens for an unbound board");
        helper.succeed();
    }

    /**
     * The screen closes once the bound item leaves the inventory.
     */
    public static void screenClosesWhenItemIsDropped(GameTestHelper helper) {
        Scene scene = scene(helper);
        holdBound(scene, scene.board(), GlobalPos.of(scene.level().dimension(), scene.board()));
        ItemRegistry.PORTABLE_ORDER_BOARD.get().use(scene.level(), scene.owner(), InteractionHand.MAIN_HAND);
        helper.assertTrue(scene.owner().containerMenu instanceof OrderBoardMenu, "The screen is open while the item is carried");

        scene.owner().setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        OrderBoardMenu.tickMenus(List.of(scene.owner()), false);
        helper.assertTrue(!(scene.owner().containerMenu instanceof OrderBoardMenu), "The screen closes when the item leaves the inventory");
        helper.succeed();
    }

    /**
     * A bound board that is broken is gone: the use says so, and the binding is cleared.
     */
    public static void goneBoardClearsBinding(GameTestHelper helper) {
        Scene scene = scene(helper);
        ItemStack held = holdBound(scene, scene.board(), GlobalPos.of(scene.level().dimension(), scene.board()));
        helper.setBlock(BOARD_POS, Blocks.AIR);

        InteractionResult result = ItemRegistry.PORTABLE_ORDER_BOARD.get().use(scene.level(), scene.owner(), InteractionHand.MAIN_HAND);
        helper.assertTrue(result == InteractionResult.FAIL, "A gone board is refused");
        helper.assertTrue(bindingOf(held).isEmpty(), "A gone board clears the binding");
        helper.assertTrue(!(scene.owner().containerMenu instanceof OrderBoardMenu), "No screen opens for a gone board");
        helper.succeed();
    }

    /**
     * A binding to another dimension is kept: the use refuses it, and the binding stays for when the player returns.
     */
    public static void otherDimensionKeepsBinding(GameTestHelper helper) {
        Scene scene = scene(helper);
        ItemStack held = holdBound(scene, scene.board(), GlobalPos.of(Level.NETHER, scene.board()));

        InteractionResult result = ItemRegistry.PORTABLE_ORDER_BOARD.get().use(scene.level(), scene.owner(), InteractionHand.MAIN_HAND);
        helper.assertTrue(result == InteractionResult.FAIL, "A board in another dimension is refused");
        helper.assertTrue(bindingOf(held).isPresent(), "A board in another dimension keeps the binding");
        helper.assertTrue(!(scene.owner().containerMenu instanceof OrderBoardMenu), "No screen opens for another dimension");
        helper.succeed();
    }

    /**
     * A binding to a workshop that is no longer the board's clears the binding, so a stale item does not open another workshop.
     */
    public static void replacedWorkshopClearsBinding(GameTestHelper helper) {
        Scene scene = scene(helper);
        ItemStack held = new ItemStack(ItemRegistry.PORTABLE_ORDER_BOARD.get());
        held.set(DataComponentRegistry.ORDER_BOARD_BINDING.get(),
                new BoardBinding(UUID.randomUUID(), GlobalPos.of(scene.level().dimension(), scene.board())));
        scene.owner().setItemInHand(InteractionHand.MAIN_HAND, held);
        held = scene.owner().getMainHandItem();

        InteractionResult result = ItemRegistry.PORTABLE_ORDER_BOARD.get().use(scene.level(), scene.owner(), InteractionHand.MAIN_HAND);
        helper.assertTrue(result == InteractionResult.FAIL, "A stale binding is refused");
        helper.assertTrue(bindingOf(held).isEmpty(), "A stale binding is cleared");
        helper.succeed();
    }
}
