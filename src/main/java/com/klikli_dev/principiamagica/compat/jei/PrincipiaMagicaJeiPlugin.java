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
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.klikli_dev.principiamagica.registry.RecipeTypeRegistry;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IModIngredientRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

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
        registerVesselInfo(registration);
    }

    /**
     * The operations of the vessels are rules, not recipes, so they are shown as info on the vessel items.
     */
    private static void registerVesselInfo(IRecipeRegistration registration) {
        registration.addItemStackInfo(new ItemStack(ItemRegistry.WABET_BASIN.get()),
                Component.translatable("jei.principiamagica.info.wabet_basin"));
        registration.addItemStackInfo(new ItemStack(ItemRegistry.STEEPING_JAR.get()),
                Component.translatable("jei.principiamagica.info.steeping_jar"));
        registration.addItemStackInfo(new ItemStack(ItemRegistry.ALEMBIC.get()),
                Component.translatable("jei.principiamagica.info.alembic"));
        registration.addItemStackInfo(new ItemStack(ItemRegistry.NATRON_BED.get()),
                Component.translatable("jei.principiamagica.info.natron_bed"));
        registration.addItemStackInfo(new ItemStack(ItemRegistry.STORAGE_JAR.get()),
                Component.translatable("jei.principiamagica.info.storage_jar"));
        registration.addItemStackInfo(new ItemStack(ItemRegistry.DREGS_JAR.get()),
                Component.translatable("jei.principiamagica.info.dregs_jar"));
        registration.addItemStackInfo(new ItemStack(ItemRegistry.NEMSET_JAR.get()),
                Component.translatable("jei.principiamagica.info.nemset_jar"));
        registration.addItemStackInfo(new ItemStack(ItemRegistry.LOTUS_VASE.get()),
                Component.translatable("jei.principiamagica.info.lotus_vase"));
        registration.addItemStackInfo(new ItemStack(ItemRegistry.PAPYRUS_VASE.get()),
                Component.translatable("jei.principiamagica.info.papyrus_vase"));
        registration.addItemStackInfo(new ItemStack(ItemRegistry.SEMA_TABLE.get()),
                Component.translatable("jei.principiamagica.info.sema_table"));
        registration.addItemStackInfo(new ItemStack(ItemRegistry.LIBATION_CHANNEL.get()),
                Component.translatable("jei.principiamagica.info.libation_channel"));
        registration.addItemStackInfo(new ItemStack(ItemRegistry.LIBATION_LIFT.get()),
                Component.translatable("jei.principiamagica.info.libation_lift"));
        registration.addItemStackInfo(new ItemStack(ItemRegistry.LIBATION_SPOUT.get()),
                Component.translatable("jei.principiamagica.info.libation_spout"));
        registration.addItemStackInfo(new ItemStack(ItemRegistry.LIBATION_RISER.get()),
                Component.translatable("jei.principiamagica.info.libation_riser"));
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
