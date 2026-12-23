// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletLayout;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletMenu;
import com.klikli_dev.principiamagica.content.golem.item.TabletAction;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Writing a Recipe Tablet's pattern: the Stylus gate, the recipe the pattern resolves to, the blank tablet, the stacks of tablets, and an edit
 * that arrives after the tablet has left its slot.
 */
public final class RecipeTabletGameTests {

    private RecipeTabletGameTests() {
    }

    private static ItemStack blank(int count) {
        return new ItemStack(ItemRegistry.RECIPE_TABLET.get(), count);
    }

    private static ItemStack stylus() {
        return new ItemStack(ItemRegistry.COPPER_STYLUS.get());
    }

    private static TabletAction set(int index, ItemStack stack) {
        return new TabletAction(TabletAction.Kind.SET_CELL, index, stack);
    }

    /**
     * @return the number of written tablets in the inventory, counted by their stacks
     */
    private static int writtenIn(Inventory inventory) {
        int written = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (RecipeTabletItem.isWritten(stack)) {
                written += stack.getCount();
            }
        }
        return written;
    }

    /**
     * Without a Stylus the pattern does not change, whatever the edit: the screen is read-only, and the server refuses.
     */
    public static void tabletWriteNeedsStylus(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        player.getInventory().setItem(0, blank(1));
        RecipeTabletMenu menu = new RecipeTabletMenu(0, player.getInventory(), 0);
        menu.apply(player, set(0, new ItemStack(Items.COAL)));

        helper.assertTrue(!RecipeTabletItem.isWritten(player.getInventory().getItem(0)), "A tablet should stay blank without a Stylus");
        player.discard();
        helper.succeed();
    }

    /**
     * Coal on the top-left cell and a stick below it is the torch recipe: the tablet gets the recipe key and the four torches. An index past the
     * grid does nothing.
     */
    public static void tabletWriteResolvesTheRecipe(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        player.getInventory().setItem(0, blank(1));
        player.getInventory().setItem(1, stylus());
        RecipeTabletMenu menu = new RecipeTabletMenu(0, player.getInventory(), 0);
        menu.apply(player, set(9, new ItemStack(Items.COAL)));
        menu.apply(player, set(0, new ItemStack(Items.COAL)));
        menu.apply(player, set(3, new ItemStack(Items.STICK)));

        TabletRecipe recipe = RecipeTabletItem.recipeOf(player.getInventory().getItem(0));
        helper.assertTrue(recipe.recipe().isPresent(), "Coal over a stick should resolve to a recipe");
        helper.assertTrue(recipe.result().is(Items.TORCH) && recipe.result().getCount() == 4, "The recipe should make four torches, it makes " + recipe.result());
        helper.assertTrue(recipe.pattern().get(0).is(Items.COAL) && recipe.pattern().get(3).is(Items.STICK) && recipe.pattern().size() == TabletRecipe.SIZE,
                "The grid should hold the two edits and nothing else, it holds " + recipe.pattern());
        player.discard();
        helper.succeed();
    }

    /**
     * Clearing the grid drops the recipe component: the tablet is blank, not written, and blank tablets stack again.
     */
    public static void tabletClearBlanksAndStacks(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        player.getInventory().setItem(0, blank(1));
        player.getInventory().setItem(1, stylus());
        RecipeTabletMenu menu = new RecipeTabletMenu(0, player.getInventory(), 0);
        menu.apply(player, set(0, new ItemStack(Items.COAL)));
        helper.assertTrue(RecipeTabletItem.isWritten(player.getInventory().getItem(0)), "The tablet should be written before the clear");

        menu.apply(player, new TabletAction(TabletAction.Kind.CLEAR, 0, ItemStack.EMPTY));
        ItemStack cleared = player.getInventory().getItem(0);
        helper.assertTrue(!RecipeTabletItem.isWritten(cleared), "A cleared tablet should be blank, it is " + cleared);
        helper.assertTrue(ItemStack.isSameItemSameComponents(cleared, blank(1)), "A cleared tablet should match a blank one");

        player.getInventory().add(blank(1));
        helper.assertTrue(player.getInventory().getItem(0).getCount() == 2, "A blank tablet should stack with a cleared one");
        player.discard();
        helper.succeed();
    }

    /**
     * A stack of three blank tablets: writing changes one. The written tablet stays in the bound slot and the two blank ones leave it, so none is
     * lost and no blank stays behind the written one.
     */
    public static void tabletWriteChangesOneOfAStack(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        player.getInventory().setItem(0, blank(3));
        player.getInventory().setItem(1, stylus());
        RecipeTabletMenu menu = new RecipeTabletMenu(0, player.getInventory(), 0);
        menu.apply(player, set(0, new ItemStack(Items.COAL)));

        helper.assertTrue(RecipeTabletItem.isWritten(player.getInventory().getItem(0)) && player.getInventory().getItem(0).getCount() == 1,
                "The bound slot should hold the one written tablet, it is " + player.getInventory().getItem(0));
        helper.assertTrue(writtenIn(player.getInventory()) == 1, "Exactly one tablet should be written, the others should be blank");
        helper.assertTrue(player.getInventory().countItem(ItemRegistry.RECIPE_TABLET.get()) == 3, "No tablet should be lost");
        player.discard();
        helper.succeed();
    }

    /**
     * The tablet left its slot, and a stylus took it: an edit for the old tablet does nothing to the stylus.
     */
    public static void tabletWriteIgnoresAStaleSlot(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        player.getInventory().setItem(0, blank(1));
        RecipeTabletMenu menu = new RecipeTabletMenu(0, player.getInventory(), 0);
        player.getInventory().setItem(0, stylus());
        player.getInventory().setItem(1, stylus());
        menu.apply(player, set(0, new ItemStack(Items.COAL)));

        helper.assertTrue(player.getInventory().getItem(0).is(ItemRegistry.COPPER_STYLUS.get()), "The stylus in the old slot should not change");
        helper.assertTrue(writtenIn(player.getInventory()) == 0, "No tablet should be written from a stale slot");
        player.discard();
        helper.succeed();
    }

    /**
     * A blank tablet is blank. A pattern that makes nothing is not blank: its tooltip must not say so, and it says it makes nothing. A pattern with
     * a recipe makes its result.
     */
    public static void tabletStatusTellsBlankFromMakesNothing(GameTestHelper helper) {
        helper.assertTrue(RecipeTabletItem.statusOf(TabletRecipe.EMPTY) == RecipeTabletItem.Status.BLANK, "An empty tablet should be blank");

        List<ItemStack> pattern = new ArrayList<>();
        pattern.add(new ItemStack(Items.COAL));
        for (int cell = 1; cell < TabletRecipe.SIZE; cell++) {
            pattern.add(ItemStack.EMPTY);
        }
        helper.assertTrue(RecipeTabletItem.statusOf(new TabletRecipe(pattern, Optional.empty(), ItemStack.EMPTY)) == RecipeTabletItem.Status.MAKES_NOTHING,
                "A pattern that makes nothing should not be called blank");

        TabletRecipe torch = new TabletRecipe(pattern, Optional.of(ResourceKey.create(Registries.RECIPE, PrincipiaMagica.loc("torch_test"))),
                new ItemStack(Items.TORCH, 4));
        helper.assertTrue(RecipeTabletItem.statusOf(torch) == RecipeTabletItem.Status.MAKES, "A pattern with a result should make it");
        helper.succeed();
    }

    /**
     * Every part of the screen lies on the screen and above the parts below it, and the menu's slots sit where the layout puts them. The note's
     * lines fit above the player's inventory.
     */
    public static void tabletLayoutFitsTheScreen(GameTestHelper helper) {
        int slot = RecipeTabletLayout.SLOT;
        for (int index = 0; index < RecipeTabletLayout.CELLS; index++) {
            helper.assertTrue(RecipeTabletLayout.cellX(index) + slot <= RecipeTabletLayout.ARROW_X, "Cell " + index + " should be left of the arrow");
        }
        helper.assertTrue(RecipeTabletLayout.RESULT_X + slot <= RecipeTabletLayout.WIDTH, "The result should be on the screen");
        helper.assertTrue(RecipeTabletLayout.RESULT_Y + slot < RecipeTabletLayout.CLEAR_Y, "The result should be above the clear button");
        helper.assertTrue(RecipeTabletLayout.CLEAR_X + RecipeTabletLayout.CLEAR_WIDTH <= RecipeTabletLayout.WIDTH
                && RecipeTabletLayout.CLEAR_Y + RecipeTabletLayout.CLEAR_HEIGHT <= RecipeTabletLayout.NOTE_Y, "The clear button should fit above the note");
        helper.assertTrue(RecipeTabletLayout.NOTE_X + RecipeTabletLayout.NOTE_WIDTH <= RecipeTabletLayout.WIDTH, "The note should be on the screen");
        helper.assertTrue(RecipeTabletLayout.NOTE_Y + RecipeTabletLayout.NOTE_LINES * RecipeTabletLayout.LINE_HEIGHT <= RecipeTabletLayout.MAIN_Y,
                "The note's lines should fit above the inventory");
        helper.assertTrue(RecipeTabletLayout.mainY(RecipeTabletLayout.PLAYER_ROWS - 1) + slot <= RecipeTabletLayout.HOTBAR_Y,
                "The inventory rows should end above the hotbar");
        helper.assertTrue(RecipeTabletLayout.HOTBAR_Y + slot <= RecipeTabletLayout.HEIGHT, "The hotbar should be on the screen");
        helper.assertTrue(RecipeTabletLayout.playerX(RecipeTabletLayout.PLAYER_COLUMNS - 1) + slot <= RecipeTabletLayout.WIDTH,
                "The inventory columns should be on the screen");

        ServerPlayer player = MockPlayers.serverPlayer(helper);
        RecipeTabletMenu menu = new RecipeTabletMenu(0, player.getInventory(), 0);
        helper.assertTrue(menu.slots.get(0).x == RecipeTabletLayout.playerX(0) && menu.slots.get(0).y == RecipeTabletLayout.mainY(0),
                "The first inventory slot should sit at the layout's position");
        helper.assertTrue(menu.slots.get(menu.slots.size() - 1).y == RecipeTabletLayout.HOTBAR_Y, "The last slot should be in the hotbar row");
        player.discard();
        helper.succeed();
    }

    /**
     * The tablet's slot is locked in the menu: a pick up, a throw, a swap with its hotbar slot, and a shift-click leave the tablet where it is. A
     * shift-click on other items moves them between the inventory and the hotbar, and loses none.
     */
    public static void tabletLockRefusesMovesOfTheTablet(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        Inventory inventory = player.getInventory();
        inventory.setItem(2, blank(1));
        inventory.setItem(3, new ItemStack(Items.DIRT, 5));
        RecipeTabletMenu menu = new RecipeTabletMenu(0, inventory, 2);
        int tabletSlot = RecipeTabletLayout.PLAYER_COLUMNS * RecipeTabletLayout.PLAYER_ROWS + 2;
        int dirtSlot = RecipeTabletLayout.PLAYER_COLUMNS * RecipeTabletLayout.PLAYER_ROWS + 3;
        helper.assertTrue(menu.slots.get(tabletSlot).getItem().is(ItemRegistry.RECIPE_TABLET.get()), "The menu should show the tablet's slot");

        menu.clicked(tabletSlot, 0, ContainerInput.PICKUP, player);
        menu.clicked(tabletSlot, 0, ContainerInput.THROW, player);
        menu.clicked(dirtSlot, 2, ContainerInput.SWAP, player);
        menu.clicked(tabletSlot, 0, ContainerInput.QUICK_MOVE, player);
        helper.assertTrue(inventory.getItem(2).is(ItemRegistry.RECIPE_TABLET.get()) && inventory.getItem(2).getCount() == 1,
                "The tablet should stay in its slot, it is " + inventory.getItem(2));
        helper.assertTrue(menu.getCarried().isEmpty(), "Nothing should be on the cursor");

        // A double click collects matching items from every slot: the blank tablet in slot 4 is taken, the one in the locked slot is not
        inventory.setItem(4, blank(1));
        menu.setCarried(blank(1));
        menu.clicked(RecipeTabletLayout.PLAYER_COLUMNS * RecipeTabletLayout.PLAYER_ROWS + 4, 0, ContainerInput.PICKUP_ALL, player);
        helper.assertTrue(inventory.getItem(2).is(ItemRegistry.RECIPE_TABLET.get()) && !RecipeTabletItem.isWritten(inventory.getItem(2)),
                "A double click should not take the locked tablet");
        menu.setCarried(ItemStack.EMPTY);

        menu.clicked(dirtSlot, 0, ContainerInput.QUICK_MOVE, player);
        helper.assertTrue(inventory.countItem(Items.DIRT) == 5, "The dirt should move without loss, the inventory holds " + inventory.countItem(Items.DIRT));
        helper.assertTrue(inventory.getItem(3).isEmpty(), "The dirt should leave the hotbar slot");
        player.discard();
        helper.succeed();
    }

    /**
     * A stack of three, several edits forming the torch recipe: the first edit keeps the written tablet in the bound slot and moves the two
     * blank ones away, so every later edit goes to the same tablet. The result is one tablet with the full recipe and two blanks, none lost.
     */
    public static void tabletWriteKeepsTheWrittenTabletBound(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        player.getInventory().setItem(0, blank(3));
        player.getInventory().setItem(1, stylus());
        RecipeTabletMenu menu = new RecipeTabletMenu(0, player.getInventory(), 0);
        menu.apply(player, set(0, new ItemStack(Items.COAL)));
        menu.apply(player, set(3, new ItemStack(Items.STICK)));

        ItemStack bound = player.getInventory().getItem(0);
        TabletRecipe recipe = RecipeTabletItem.recipeOf(bound);
        helper.assertTrue(RecipeTabletItem.isWritten(bound) && bound.getCount() == 1,
                "The bound slot should hold one written tablet, it holds " + bound);
        helper.assertTrue(recipe.recipe().isPresent() && recipe.result().is(Items.TORCH) && recipe.result().getCount() == 4,
                "The bound tablet should hold the full torch recipe, it holds " + recipe.result());
        helper.assertTrue(writtenIn(player.getInventory()) == 1, "Only the bound tablet should be written");
        helper.assertTrue(player.getInventory().countItem(ItemRegistry.RECIPE_TABLET.get()) == 3, "No tablet should be lost");
        player.discard();
        helper.succeed();
    }

    /**
     * The same edits with a full inventory: the two blank tablets that fit nowhere drop at the player, and none is lost.
     */
    public static void tabletWriteKeepsTheTabletWithAFullInventory(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        // Inside the test area, so the dropped tablets land in loaded chunks where the check can see them
        Vec3 spot = Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 2, 1)));
        player.setPos(spot.x, spot.y, spot.z);
        // A creative player's inventory voids what does not fit, so the player is a survival one: the overflow has to drop
        player.setGameMode(GameType.SURVIVAL);
        Inventory inventory = player.getInventory();
        for (int slot = 2; slot < inventory.getContainerSize(); slot++) {
            inventory.setItem(slot, new ItemStack(Items.DIRT, 64));
        }
        inventory.setItem(0, blank(3));
        inventory.setItem(1, stylus());
        RecipeTabletMenu menu = new RecipeTabletMenu(0, inventory, 0);
        menu.apply(player, set(0, new ItemStack(Items.COAL)));
        menu.apply(player, set(3, new ItemStack(Items.STICK)));

        ItemStack bound = inventory.getItem(0);
        helper.assertTrue(RecipeTabletItem.isWritten(bound) && bound.getCount() == 1 && RecipeTabletItem.recipeOf(bound).result().is(Items.TORCH),
                "The bound slot should hold the written torch tablet, it holds " + bound);
        int dropped = CraftingGameTests.countDropped(helper, player.getBoundingBox().inflate(6), ItemRegistry.RECIPE_TABLET.get());
        int blanksKept = inventory.countItem(ItemRegistry.RECIPE_TABLET.get()) - 1;
        helper.assertTrue(blanksKept == 0 && dropped == 2, "With no room the two blank tablets should drop at the player: "
                + blanksKept + " kept, " + dropped + " dropped");
        player.discard();
        helper.succeed();
    }
}
