// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.principle.recipe;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The variant families of the imbued items: each family is one item made by its own recipes, the base recipe with the
 * base chain, and for every relevant primal one recipe with the base chain plus the primal once, and one with it twice.
 * The variants carry the {@link DataComponentRegistry#IMBUEMENT} component with that primal link, the base carries none.
 * <p>
 * The relevant primals of an item are the ones its behaviour reads from the imbuement, see {@link ImbuementStrength}:
 * kohl makeup reads Gleam, Sap and Silt; sandals Sap, Gleam and Silt; unguent salve Sap and Silt; the glazed lamp Gleam
 * and Ash; the myrrh incense cone Sap, Gleam, Silt and Ash; the seep jar Sap and Silt; the wet axioms all four primals,
 * like every axiom.
 */
public final class ImbuedVariants {

    private ImbuedVariants() {
    }

    /**
     * One imbued item and its family of recipes.
     *
     * @param name    the recipe name under {@code imbuing/}: the base recipe is {@code imbuing/<name>}, a variant is
     *                {@code imbuing/<name>_<primal>} or {@code imbuing/<name>_<primal>_2} for the doubled primal.
     * @param input   the item to imbue.
     * @param baseChain the base chain of the item.
     * @param baseKa  the Ka of the base recipe; a variant scales it with its chain weight over the base chain weight.
     * @param result  the item the family makes, in its base form without an imbuement.
     * @param primals the primals the item's behaviour reads, in family order.
     */
    public record Family(String name, Ingredient input, Chain baseChain, int baseKa, Item result, List<Holder<Principle>> primals) {
        public Family {
            primals = List.copyOf(primals);
        }
    }

    /**
     * @return every variant family, in recipe order.
     */
    public static List<Family> families() {
        // Only an empty storage jar: a jar holding libation is refused, so its libation is never lost into a seep jar.
        Ingredient emptyJar = DataComponentIngredient.of(false,
                DataComponentPatch.builder().remove(DataComponentRegistry.STORED_LIBATION.get()).build(),
                ItemRegistry.STORAGE_JAR.get());
        return List.of(
                new Family("kohl_makeup", Ingredient.of(ItemRegistry.UNFIRED_CLAY_PHIAL.get()),
                        Chain.of(link(PrincipleRegistry.KOHL, 1)), 250, ItemRegistry.KOHL_MAKEUP.get(),
                        List.of(PrincipleRegistry.GLEAM, PrincipleRegistry.SAP, PrincipleRegistry.SILT)),
                new Family("sandals", Ingredient.of(Items.LEATHER_BOOTS),
                        Chain.of(link(PrincipleRegistry.SAP, 1)), 100, ItemRegistry.SANDALS.get(),
                        List.of(PrincipleRegistry.SAP, PrincipleRegistry.GLEAM, PrincipleRegistry.SILT)),
                new Family("unguent_salve", Ingredient.of(Items.HONEYCOMB),
                        Chain.of(link(PrincipleRegistry.UNGUENT, 1)), 100, ItemRegistry.UNGUENT_SALVE.get(),
                        List.of(PrincipleRegistry.SAP, PrincipleRegistry.SILT)),
                new Family("glazed_lamp", Ingredient.of(ItemRegistry.CLAY_LAMP.get()),
                        Chain.of(link(PrincipleRegistry.GLAZE, 1)), 100, ItemRegistry.GLAZED_LAMP.get(),
                        List.of(PrincipleRegistry.GLEAM, PrincipleRegistry.ASH)),
                new Family("myrrh_incense_cone", Ingredient.of(ItemRegistry.INCENSE_CONE.get()),
                        Chain.of(link(PrincipleRegistry.MYRRH, 1)), 100, ItemRegistry.MYRRH_INCENSE_CONE.get(),
                        List.of(PrincipleRegistry.SAP, PrincipleRegistry.GLEAM, PrincipleRegistry.SILT, PrincipleRegistry.ASH)),
                new Family("seep_jar", emptyJar,
                        Chain.of(link(PrincipleRegistry.MIRE, 1)), 100, ItemRegistry.SEEP_JAR.get(),
                        List.of(PrincipleRegistry.SAP, PrincipleRegistry.SILT)),
                new Family("wet_axiom_of_harvest", Ingredient.of(ItemRegistry.AXIOM_TABLET.get()),
                        Chain.of(link(PrincipleRegistry.LOAM, 1), link(PrincipleRegistry.SAP, 1)), 250, ItemRegistry.WET_AXIOM_OF_HARVEST.get(),
                        List.of(PrincipleRegistry.SILT, PrincipleRegistry.GLEAM, PrincipleRegistry.SAP, PrincipleRegistry.ASH)),
                new Family("wet_axiom_of_felling", Ingredient.of(ItemRegistry.AXIOM_TABLET.get()),
                        Chain.of(link(PrincipleRegistry.SHARD, 1), link(PrincipleRegistry.SAP, 1)), 250, ItemRegistry.WET_AXIOM_OF_FELLING.get(),
                        List.of(PrincipleRegistry.SILT, PrincipleRegistry.GLEAM, PrincipleRegistry.SAP, PrincipleRegistry.ASH)),
                new Family("wet_axiom_of_storage", Ingredient.of(ItemRegistry.AXIOM_TABLET.get()),
                        Chain.of(link(PrincipleRegistry.BITUMEN, 1), link(PrincipleRegistry.SAP, 1)), 250, ItemRegistry.WET_AXIOM_OF_STORAGE.get(),
                        List.of(PrincipleRegistry.SILT, PrincipleRegistry.GLEAM, PrincipleRegistry.SAP, PrincipleRegistry.ASH)),
                new Family("wet_axiom_of_crafting", Ingredient.of(ItemRegistry.AXIOM_TABLET.get()),
                        Chain.of(link(PrincipleRegistry.GLAZE, 1), link(PrincipleRegistry.SAP, 1)), 250, ItemRegistry.WET_AXIOM_OF_CRAFTING.get(),
                        List.of(PrincipleRegistry.SILT, PrincipleRegistry.GLEAM, PrincipleRegistry.SAP, PrincipleRegistry.ASH))
        );
    }

    /**
     * @return the variant stacks of the family: for every primal the single and the doubled extra principle, in family order.
     */
    public static List<ItemStack> variantStacks(Family family) {
        List<ItemStack> stacks = new ArrayList<>();
        for (Holder<Principle> primal : family.primals()) {
            stacks.add(variantStack(family.result(), primal, 1));
            stacks.add(variantStack(family.result(), primal, 2));
        }
        return stacks;
    }

    /**
     * @return every variant stack of every family, in family order.
     */
    public static List<ItemStack> allVariantStacks() {
        List<ItemStack> stacks = new ArrayList<>();
        for (Family family : families()) {
            stacks.addAll(variantStacks(family));
        }
        return stacks;
    }

    /**
     * @return the dried variants of the wet axiom families: the dry axiom of each wet axiom with the same extra principles,
     * as drying copies the imbuement of the wet axiom into the axiom.
     */
    public static List<ItemStack> driedVariantStacks() {
        Map<String, Item> dried = Map.of(
                "wet_axiom_of_harvest", ItemRegistry.AXIOM_OF_HARVEST.get(),
                "wet_axiom_of_felling", ItemRegistry.AXIOM_OF_FELLING.get(),
                "wet_axiom_of_storage", ItemRegistry.AXIOM_OF_STORAGE.get(),
                "wet_axiom_of_crafting", ItemRegistry.AXIOM_OF_CRAFTING.get());
        List<ItemStack> stacks = new ArrayList<>();
        for (Family family : families()) {
            Item dry = dried.get(family.name());
            if (dry == null) {
                continue;
            }
            for (Holder<Principle> primal : family.primals()) {
                stacks.add(variantStack(dry, primal, 1));
                stacks.add(variantStack(dry, primal, 2));
            }
        }
        return stacks;
    }

    /**
     * @return one stack of the item carrying the extra principle of the primal with the given multiplicity as its imbuement.
     */
    public static ItemStack variantStack(Item item, Holder<Principle> primal, int multiplicity) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponentRegistry.IMBUEMENT.get(), new Imbuement(List.of(new Link(primal, multiplicity))));
        return stack;
    }

    private static Link link(Holder<Principle> principle, int multiplicity) {
        return new Link(principle, multiplicity);
    }
}
