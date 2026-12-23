// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletMenu;
import com.klikli_dev.principiamagica.content.golem.item.TabletAction;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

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
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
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
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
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
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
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
     * A stack of three blank tablets: writing changes one. The stack keeps two blank tablets in its slot, and the written one goes to the
     * player's inventory, so none is lost.
     */
    public static void tabletWriteChangesOneOfAStack(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getInventory().setItem(0, blank(3));
        player.getInventory().setItem(1, stylus());
        RecipeTabletMenu menu = new RecipeTabletMenu(0, player.getInventory(), 0);
        menu.apply(player, set(0, new ItemStack(Items.COAL)));

        helper.assertTrue(player.getInventory().getItem(0).getCount() == 2 && !RecipeTabletItem.isWritten(player.getInventory().getItem(0)),
                "The stack should keep two blank tablets, it is " + player.getInventory().getItem(0));
        helper.assertTrue(writtenIn(player.getInventory()) == 1, "Exactly one tablet should be written, the others should be blank");
        helper.assertTrue(player.getInventory().countItem(ItemRegistry.RECIPE_TABLET.get()) == 3, "No tablet should be lost");
        player.discard();
        helper.succeed();
    }

    /**
     * The tablet left its slot, and a stylus took it: an edit for the old tablet does nothing to the stylus.
     */
    public static void tabletWriteIgnoresAStaleSlot(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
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
}
