// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterMode;
import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterState;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealItem;
import com.klikli_dev.principiamagica.content.seal.SealKind;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Tests of the conversion recipes between the clay item seal and the clay attribute seal: each converts the other seal one for one, and the
 * result is always a fresh seal, without the settings of the seal it came from.
 */
public class SealConversionGameTests {

    /**
     * An item seal converts into an attribute seal and back, and each result carries no settings. A seal does not convert into its own kind.
     */
    public static void sealConversionsSwapKindWithFreshSeal(GameTestHelper helper) {
        ItemStack itemSeal = new ItemStack(ItemRegistry.CLAY_SEAL.get());
        itemSeal.set(SealItem.componentOf(SealKind.ITEMS), SealConfig.ItemsSettings.EMPTY.withItems(new ListFilterState(
                ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIRT))), ListFilterMode.ALLOW, false)));
        assertConversion(helper, "clay_attribute_seal_from_item_seal", itemSeal, ItemRegistry.CLAY_ATTRIBUTE_SEAL.get());

        ItemStack attributeSeal = new ItemStack(ItemRegistry.CLAY_ATTRIBUTE_SEAL.get());
        attributeSeal.set(SealItem.componentOf(SealKind.ATTRIBUTES), SealConfig.AttributeSettings.EMPTY.withShown(new ItemStack(Items.DIRT)));
        assertConversion(helper, "clay_item_seal_from_attribute_seal", attributeSeal, ItemRegistry.CLAY_SEAL.get());

        helper.assertTrue(!craftingRecipe(helper, "clay_attribute_seal_from_item_seal").matches(grid(new ItemStack(ItemRegistry.CLAY_ATTRIBUTE_SEAL.get())), helper.getLevel()),
                "An attribute seal should not convert into an attribute seal");
        helper.assertTrue(!craftingRecipe(helper, "clay_item_seal_from_attribute_seal").matches(grid(new ItemStack(ItemRegistry.CLAY_SEAL.get())), helper.getLevel()),
                "An item seal should not convert into an item seal");
        helper.succeed();
    }

    /**
     * Matches the recipe against the seal, and checks its one result: a single seal of the other kind, with none of the settings of the input.
     */
    private static void assertConversion(GameTestHelper helper, String recipe, ItemStack seal, Item result) {
        CraftingRecipe crafting = craftingRecipe(helper, recipe);
        CraftingInput input = grid(seal);
        helper.assertTrue(crafting.matches(input, helper.getLevel()), recipe + " should match a seal of the other kind");

        ItemStack output = crafting.assemble(input);
        helper.assertTrue(output.is(result) && output.getCount() == 1, recipe + " should give one of the other seal, gives " + output);
        helper.assertTrue(!output.has(SealItem.componentOf(SealKind.ITEMS)) && !output.has(SealItem.componentOf(SealKind.ATTRIBUTES)),
                recipe + " should give a fresh seal without settings, gives " + output);
    }

    private static CraftingRecipe craftingRecipe(GameTestHelper helper, String path) {
        var key = ResourceKey.create(Registries.RECIPE, PrincipiaMagica.loc(path));
        return (CraftingRecipe) helper.getLevel().getServer().getRecipeManager().byKey(key).orElseThrow().value();
    }

    private static CraftingInput grid(ItemStack... stacks) {
        List<ItemStack> items = new ArrayList<>(Collections.nCopies(9, ItemStack.EMPTY));
        for (int i = 0; i < stacks.length; i++) {
            items.set(i, stacks[i]);
        }

        return CraftingInput.of(3, 3, items);
    }
}
