// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jei;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.client.recipe.ClientRecipes;
import com.klikli_dev.principiamagica.content.coffer.client.CofferScreen;
import com.klikli_dev.principiamagica.content.golem.client.gui.GolemScreen;
import com.klikli_dev.principiamagica.content.golem.menu.GolemMenuLayout;
import com.klikli_dev.principiamagica.content.golem.item.client.RecipeTabletScreen;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.OrderBoardScreen;
import com.klikli_dev.principiamagica.content.seal.client.SealScreen;
import com.klikli_dev.principiamagica.content.kernel.OreKernels;
import com.klikli_dev.principiamagica.content.principle.recipe.CrystallisationRecipe;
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
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.registration.IExtraIngredientRegistration;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IModIngredientRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleItemRecipe;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@JeiPlugin
public class PrincipiaMagicaJeiPlugin implements IModPlugin {

    /** The runtime JEI gave the plugin, while JEI runs: see {@link #runtime()}. */
    private static @Nullable IJeiRuntime jeiRuntimeHolder;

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
        registration.registerFromDataComponentTypes(ItemRegistry.AXIOM_OF_STORAGE.get(), DataComponentRegistry.IMBUEMENT.get());
        registration.registerFromDataComponentTypes(ItemRegistry.AXIOM_OF_CRAFTING.get(), DataComponentRegistry.IMBUEMENT.get());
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
                new CrystallisationCategory(guiHelper),
                new MeridianCategory(guiHelper)
        );
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(JeiRecipeTypes.DISSOLUTION, dissolutions());
        registration.addRecipes(JeiRecipeTypes.DRYING, List.copyOf(ClientRecipes.byType(RecipeTypeRegistry.DRYING.get())));
        registration.addRecipes(JeiRecipeTypes.IMBUING, List.copyOf(ClientRecipes.byType(RecipeTypeRegistry.IMBUING.get())));
        registration.addRecipes(JeiRecipeTypes.MERIDIAN, List.copyOf(ClientRecipes.byType(RecipeTypeRegistry.MERIDIAN.get())));

        // A seed without items, like dense gold ore in a metal whose rate tag misses it, never matches: its recipe is not listed.
        List<RecipeHolder<CrystallisationRecipe>> crystallisations = ClientRecipes.byType(RecipeTypeRegistry.CRYSTALLISATION.get()).stream()
                .filter(holder -> holder.value().hasSeedItems())
                .toList();
        registration.addRecipes(JeiRecipeTypes.CRYSTALLISATION, crystallisations);

        // The kernels that no crystallisation makes cannot be obtained, so they are removed from the ingredient list. The active set is refreshed
        // from the same recipes that are listed, so the two agree whatever order the recipes arrived in.
        OreKernels.refreshActive(OreKernels.Side.CLIENT, crystallisations.stream().map(RecipeHolder::value).toList());
        // Valid here: JEI builds its ingredient index before it registers recipes, and the runtime's ingredient filter is built after this,
        // so the kernels are gone from the list the player sees. Hiding recipes needs the runtime, see onRuntimeAvailable.
        List<ItemStack> inactiveKernels = ItemRegistry.ORE_KERNELS.stream()
                .map(kernel -> kernel.get())
                .filter(kernel -> !OreKernels.isActive(OreKernels.Side.CLIENT, kernel))
                .map(ItemStack::new)
                .toList();
        registration.getIngredientManager().removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, inactiveKernels);
    }

    /**
     * Hides the smelting and blasting recipes of the kernels that no crystallisation makes, so JEI does not show a route to an ingot from a kernel
     * the player cannot get. Recipe hiding is on the runtime's recipe manager, so it happens here, once the runtime exists.
     */
    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        jeiRuntimeHolder = jeiRuntime;
        var recipes = jeiRuntime.getRecipeManager();
        recipes.hideRecipes(RecipeTypes.SMELTING, inactiveKernelCooking(RecipeType.SMELTING));
        recipes.hideRecipes(RecipeTypes.BLASTING, inactiveKernelCooking(RecipeType.BLASTING));
    }

    @Override
    public void onRuntimeUnavailable() {
        jeiRuntimeHolder = null;
    }

    /**
     * @return the JEI runtime while JEI runs, so a recipe button can ask JEI's recipe view for the screen it was opened from
     */
    public static Optional<IJeiRuntime> runtime() {
        return Optional.ofNullable(jeiRuntimeHolder);
    }

    /**
     * @return the synced cooking recipes whose ingredient is a kernel that no crystallisation makes.
     */
    private static <T extends SingleItemRecipe> List<RecipeHolder<T>> inactiveKernelCooking(RecipeType<T> type) {
        return ClientRecipes.byType(type).stream()
                .filter(holder -> holder.value().input().items()
                        .anyMatch(ingredient -> OreKernels.isKernel(ingredient.value()) && !OreKernels.isActive(OreKernels.Side.CLIENT, ingredient.value())))
                .toList();
    }

    /**
     * The golem screen is one composition with the tab rail on its left, and the coffer screen is its two panels. JEI's recipe overlays must not
     * cover any of it. The eye slot of the Sight is drawn on the container screens, so JEI's item list keeps off it too.
     */
    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(GolemScreen.class, new IGuiContainerHandler<GolemScreen>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(GolemScreen screen) {
                return List.of(new Rect2i(screen.leftPos(), screen.topPos(), GolemMenuLayout.WIDTH, GolemMenuLayout.HEIGHT));
            }
        });
        registration.addGuiContainerHandler(CofferScreen.class, new IGuiContainerHandler<CofferScreen>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(CofferScreen screen) {
                return screen.jeiExtraAreas();
            }
        });
        registration.addGuiContainerHandler(OrderBoardScreen.class, new IGuiContainerHandler<OrderBoardScreen>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(OrderBoardScreen screen) {
                return screen.jeiExtraAreas();
            }
        });
        registration.addGlobalGuiHandler(new EyeSlotGuiHandler());
        registration.addGhostIngredientHandler(OrderBoardScreen.class, new OrderBoardGhostHandler());
        registration.addGhostIngredientHandler(SealScreen.class, new SealGhostHandler());
        registration.addGuiContainerHandler(RecipeTabletScreen.class, new IGuiContainerHandler<RecipeTabletScreen>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(RecipeTabletScreen screen) {
                RecipeTabletScreen.Rect bounds = screen.bounds();
                return List.of(new Rect2i(bounds.x(), bounds.y(), bounds.width(), bounds.height()));
            }
        });
        registration.addGhostIngredientHandler(RecipeTabletScreen.class, new RecipeTabletGhostHandler());
    }

    /**
     * The order board's button on a recipe, shown only while a bound portable board is held, see {@link OrderBoardRecipeButton}.
     */
    @Override
    public void registerAdvanced(IAdvancedRegistration registration) {
        registration.addRecipeButtonFactory(new OrderBoardRecipeButton.Factory());
    }

    /**
     * The transfer button of a recipe writes an open Recipe Tablet, see {@link RecipeTabletTransferHandlers}.
     */
    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        RecipeTabletTransferHandlers.register(registration);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(JeiRecipeTypes.DISSOLUTION, ItemRegistry.LIBATION_SLAB.get());
        registration.addCraftingStation(JeiRecipeTypes.DRYING, ItemRegistry.DRYING_SLAB.get());
        registration.addCraftingStation(JeiRecipeTypes.IMBUING, ItemRegistry.IMBUING_TROUGH.get());
        registration.addCraftingStation(JeiRecipeTypes.CRYSTALLISATION, ItemRegistry.IMBUING_TROUGH.get());
        registration.addCraftingStation(JeiRecipeTypes.MERIDIAN, ItemRegistry.MERIDIAN_DAIS.get());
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
