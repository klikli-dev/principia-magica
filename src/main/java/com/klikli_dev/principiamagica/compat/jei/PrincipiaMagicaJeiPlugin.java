// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jei;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.client.recipe.ClientRecipes;
import com.klikli_dev.principiamagica.content.golem.client.gui.GolemScreen;
import com.klikli_dev.principiamagica.content.golem.menu.GolemMenuLayout;
import com.klikli_dev.principiamagica.compat.jei.ingredient.PrincipleIngredientHelper;
import com.klikli_dev.principiamagica.compat.jei.ingredient.PrincipleIngredientRenderer;
import com.klikli_dev.principiamagica.compat.jei.ingredient.PrincipleIngredientType;
import com.klikli_dev.principiamagica.content.archaeology.relic.EncrustedRelicItem;
import com.klikli_dev.principiamagica.content.archaeology.relic.ostracon.FormulaOstraconItem;
import com.klikli_dev.principiamagica.content.archaeology.relic.ostracon.TeachingOstraconItem;
import com.klikli_dev.principiamagica.content.archaeology.relic.payload.TeachingOstracon;
import com.klikli_dev.principiamagica.content.archaeology.seal.Attunement;
import com.klikli_dev.principiamagica.content.archaeology.seal.CylinderSealItem;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.content.libation.item.ClayPhialItem;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.principle.recipe.ImbuedVariants;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusItem;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.klikli_dev.principiamagica.registry.RecipeTypeRegistry;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.registration.IExtraIngredientRegistration;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IModIngredientRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@JeiPlugin
public class PrincipiaMagicaJeiPlugin implements IModPlugin {

    @Override
    public Identifier getPluginUid() {
        return PrincipiaMagica.loc("jei");
    }

    /**
     * Every imbued item is its own ingredient per imbuement: the {@link DataComponentRegistry#IMBUEMENT} component is the
     * subtype data, for the wet axioms and for the dry axioms drying copies the component onto.
     */
    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        for (ImbuedVariants.Family family : ImbuedVariants.families()) {
            registration.registerFromDataComponentTypes(family.result(), DataComponentRegistry.IMBUEMENT.get());
        }
        registration.registerFromDataComponentTypes(ItemRegistry.AXIOM_OF_HARVEST.get(), DataComponentRegistry.IMBUEMENT.get());
        registration.registerFromDataComponentTypes(ItemRegistry.AXIOM_OF_FELLING.get(), DataComponentRegistry.IMBUEMENT.get());
        // The other component-carrying stacks of the creative tab, each variant its own ingredient: a filled phial per
        // libation, a seal per attunement, and the finds and papyruses per payload, item, chain and seshta.
        registration.registerFromDataComponentTypes(ItemRegistry.CLAY_PHIAL.get(), DataComponentRegistry.STORED_LIBATION.get());
        registration.registerFromDataComponentTypes(ItemRegistry.CYLINDER_SEAL.get(), DataComponentRegistry.CYLINDER_SEAL_DATA.get());
        registration.registerFromDataComponentTypes(ItemRegistry.TEACHING_OSTRACON.get(), DataComponentRegistry.OSTRACON_ITEM.get());
        registration.registerFromDataComponentTypes(ItemRegistry.FORMULA_OSTRACON.get(), DataComponentRegistry.OSTRACON_CHAIN.get());
        registration.registerFromDataComponentTypes(ItemRegistry.ENCRUSTED_RELIC.get(), DataComponentRegistry.RELIC_PAYLOAD.get());
        registration.registerFromDataComponentTypes(ItemRegistry.SESHTA_PAPYRUS.get(), DataComponentRegistry.SESHTA_PAPYRUS.get(), DataComponentRegistry.UNBOUND_SESHTA.get());
    }

    /**
     * Every variant is listed in the ingredient list, so it can be cheated in: the base items are the creative menu entries.
     */
    @Override
    public void registerExtraIngredients(IExtraIngredientRegistration registration) {
        List<ItemStack> extras = new ArrayList<>(ImbuedVariants.allVariantStacks());
        extras.addAll(ImbuedVariants.driedVariantStacks());
        // The filled phials of the creative tab, one full phial per principle, and the working stacks of the finds and
        // papyruses: the representatives of the creative tab (the dirt ostraca and relic, the seals per attunement).
        PrincipiaMagicaRegistries.PRINCIPLE.listElements().forEach(principle -> extras.add(ClayPhialItem.createFilled(principle)));
        for (Attunement attunement : Attunement.values()) {
            extras.add(CylinderSealItem.create(attunement));
        }
        Offerings.get(Items.DIRT).ifPresent(offering -> {
            extras.add(EncrustedRelicItem.create(new TeachingOstracon(BuiltInRegistries.ITEM.getKey(Items.DIRT))));
            extras.add(TeachingOstraconItem.create(BuiltInRegistries.ITEM.getKey(Items.DIRT)));
            extras.add(FormulaOstraconItem.create(offering.chain()));
        });
        extras.add(SeshtaPapyrusItem.unboundTemplate(PrincipiaMagica.loc("natron")).create());
        registration.addExtraItemStacks(extras);
    }

    /**
     * Principles are their own ingredient type, shown with their icon. Primal first, then compound, then exalted, each in registry order.
     */
    @Override
    public void registerIngredients(IModIngredientRegistration registration) {
        List<Holder<Principle>> principles = PrincipiaMagicaRegistries.PRINCIPLE.listElements()
                .<Holder<Principle>>map(holder -> holder)
                .sorted(Comparator.comparing((Holder<Principle> holder) -> holder.value().grade()))
                .toList();
        registration.register(PrincipleIngredientType.INSTANCE, principles, new PrincipleIngredientHelper(), new PrincipleIngredientRenderer(),
                PrincipiaMagicaRegistries.PRINCIPLE.holderByNameCodec());
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper guiHelper = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new LibationCategory(guiHelper),
                new DryingCategory(guiHelper),
                new ImbuingCategory(guiHelper),
                new CrystallisationCategory(guiHelper)
        );
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(JeiRecipeTypes.DISSOLUTION, dissolutions());
        registration.addRecipes(JeiRecipeTypes.DRYING, List.copyOf(ClientRecipes.byType(RecipeTypeRegistry.DRYING.get())));
        registration.addRecipes(JeiRecipeTypes.IMBUING, List.copyOf(ClientRecipes.byType(RecipeTypeRegistry.IMBUING.get())));
        registration.addRecipes(JeiRecipeTypes.CRYSTALLISATION, List.copyOf(ClientRecipes.byType(RecipeTypeRegistry.CRYSTALLISATION.get())));
    }

    /**
     * The golem screen is one composition with the tab rail on its left. JEI's recipe overlays must not cover any of it. The eye slot of the Sight
     * is drawn on the container screens, so JEI's item list keeps off it too.
     */
    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(GolemScreen.class, new IGuiContainerHandler<GolemScreen>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(GolemScreen screen) {
                return List.of(new Rect2i(screen.leftPos(), screen.topPos(), GolemMenuLayout.WIDTH, GolemMenuLayout.HEIGHT));
            }
        });
        registration.addGlobalGuiHandler(new EyeSlotGuiHandler());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(JeiRecipeTypes.DISSOLUTION, ItemRegistry.LIBATION_SLAB.get());
        registration.addCraftingStation(JeiRecipeTypes.DRYING, ItemRegistry.DRYING_SLAB.get());
        registration.addCraftingStation(JeiRecipeTypes.IMBUING, ItemRegistry.IMBUING_TROUGH.get());
        registration.addCraftingStation(JeiRecipeTypes.CRYSTALLISATION, ItemRegistry.IMBUING_TROUGH.get());
    }

    /**
     * One entry per item that has an offering, read from the offerings data map.
     */
    private static List<Dissolution> dissolutions() {
        return BuiltInRegistries.ITEM.listElements()
                .map(holder -> Offerings.get(holder.value()).map(offering -> new Dissolution(new ItemStack(holder.value()), offering)))
                .flatMap(Optional::stream)
                .toList();
    }
}
