// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jei;

import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletMenu;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletTransfer;
import com.klikli_dev.principiamagica.content.golem.item.client.RecipeTabletScreen;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferContext;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * JEI's transfer button on a recipe writes an open Recipe Tablet: a crafting recipe writes the Crafting form, a smelting, blasting or smoking recipe, a
 * drying and an imbuing recipe write the Machine form with their machine, and a libation recipe writes nothing, as a libation is supplied by the player.
 * <p>
 * The shown items are read from JEI's slots, so an alternative that is shown is the one written. The writes go through the open screen, so the screen
 * sends the same edits as a click, and the server checks them. Without a Stylus, or without the tablet open, the button shows why it cannot transfer.
 * <p>
 * Everything here is JEI's API: the classes are only loaded by JEI, so the mod runs without JEI.
 */
final class RecipeTabletTransferHandlers {

    private RecipeTabletTransferHandlers() {
    }

    static void register(IRecipeTransferRegistration registration) {
        IRecipeTransferHandlerHelper helper = registration.getTransferHelper();
        registration.addRecipeTransferHandler(new CraftingTransfer(helper), RecipeTypes.CRAFTING);
        registration.addRecipeTransferHandler(machine(helper, RecipeTypes.SMELTING, Items.FURNACE), RecipeTypes.SMELTING);
        registration.addRecipeTransferHandler(machine(helper, RecipeTypes.BLASTING, Items.BLAST_FURNACE), RecipeTypes.BLASTING);
        registration.addRecipeTransferHandler(machine(helper, RecipeTypes.SMOKING, Items.SMOKER), RecipeTypes.SMOKING);
        registration.addRecipeTransferHandler(machine(helper, JeiRecipeTypes.DRYING, ItemRegistry.DRYING_SLAB.get()), JeiRecipeTypes.DRYING);
        registration.addRecipeTransferHandler(machine(helper, JeiRecipeTypes.IMBUING, ItemRegistry.IMBUING_TROUGH.get()), JeiRecipeTypes.IMBUING);
        registration.addRecipeTransferHandler(new LibationTransfer(helper), JeiRecipeTypes.DISSOLUTION);
    }

    /**
     * @return a machine transfer for the recipe type, whose recipes are written in the machine of the item's block
     */
    private static <R> MachineTransfer<R> machine(IRecipeTransferHandlerHelper helper, IRecipeType<R> type, ItemLike machine) {
        return new MachineTransfer<>(helper, type, machine);
    }

    /**
     * JEI shows its own recipe screen when the button is clicked, so the tablet screen is not the open screen then. JEI's context names the screen the
     * transfer started from, and the handlers take the tablet from there.
     *
     * @return the tablet screen if it is the given screen and shows this container, see {@link RecipeTabletScreen}
     */
    private static Optional<RecipeTabletScreen> openScreen(Screen screen, RecipeTabletMenu container) {
        return screen instanceof RecipeTabletScreen tablet && tablet.getMenu() == container
                ? Optional.of(tablet)
                : Optional.empty();
    }

    /**
     * @return the items JEI shows in the slots, in slot order, the slots without an item skipped
     */
    private static List<ItemStack> shown(List<IRecipeSlotView> views) {
        return views.stream().map(IRecipeSlotView::getDisplayedItemStack).flatMap(Optional::stream).toList();
    }

    /**
     * A crafting recipe: each grid slot of JEI's layout is written to the tablet's cell of the same place, with the item JEI shows in it.
     */
    private static final class CraftingTransfer implements IRecipeTransferHandler<RecipeTabletMenu, RecipeHolder<CraftingRecipe>> {
        private final IRecipeTransferHandlerHelper helper;

        private CraftingTransfer(IRecipeTransferHandlerHelper helper) {
            this.helper = helper;
        }

        @Override
        public Class<? extends RecipeTabletMenu> getContainerClass() {
            return RecipeTabletMenu.class;
        }

        @Override
        public Optional<MenuType<RecipeTabletMenu>> getMenuType() {
            return Optional.empty();
        }

        @Override
        public IRecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() {
            return RecipeTypes.CRAFTING;
        }

        @Override
        public @Nullable IRecipeTransferError transferRecipe(IRecipeTransferContext<RecipeHolder<CraftingRecipe>, RecipeTabletMenu> context,
                                                             boolean doTransfer) {
            return this.transfer(context.getScreen(), context.getContainer(), context.getRecipe(), context.getRecipeSlots(), context.getPlayer(),
                    doTransfer);
        }

        // JEI marks this overload for removal, but it is the abstract one this JEI version requires: the context overload above is the one JEI calls.
        @Override
        @SuppressWarnings("removal")
        public @Nullable IRecipeTransferError transferRecipe(RecipeTabletMenu container, RecipeHolder<CraftingRecipe> recipe,
                                                             IRecipeSlotsView recipeSlots, Player player, boolean maxTransfer, boolean doTransfer) {
            return this.transfer(Minecraft.getInstance().screen, container, recipe, recipeSlots, player, doTransfer);
        }

        private @Nullable IRecipeTransferError transfer(Screen openScreen, RecipeTabletMenu container, RecipeHolder<CraftingRecipe> recipe,
                                                        IRecipeSlotsView recipeSlots, Player player, boolean doTransfer) {
            if (!RecipeTabletMenu.hasStylus(player.getInventory())) {
                return this.helper.createUserErrorWithTooltip(Component.translatable("gui.principiamagica.recipe_tablet.needs_stylus"));
            }
            Optional<RecipeTabletScreen> screen = openScreen(openScreen, container);
            if (screen.isEmpty()) {
                return this.helper.createInternalError();
            }
            Optional<Map<Integer, ItemStack>> shown = this.shownGrid(recipe, recipeSlots, player.level());
            if (shown.isEmpty()) {
                return this.helper.createInternalError();
            }

            if (doTransfer) {
                screen.get().writeCrafting(RecipeTabletTransfer.grid(shown.get()));
            }
            return null;
        }

        /**
         * Pairs each grid slot of the recipe, as JEI lays it out, with the slot view of the same items, and takes the item that view shows.
         *
         * @return the shown item of each grid slot, empty if a slot has no view to take it from
         */
        private Optional<Map<Integer, ItemStack>> shownGrid(RecipeHolder<CraftingRecipe> recipe, IRecipeSlotsView recipeSlots, Level level) {
            ContextMap context = SlotDisplayContext.fromLevel(level);
            List<IRecipeSlotView> views = new ArrayList<>(recipeSlots.getSlotViews(RecipeIngredientRole.INPUT));
            Map<Integer, ItemStack> shown = new HashMap<>();
            for (Map.Entry<Integer, SlotDisplay> entry : this.helper.getGuiSlotIndexToIngredientMap(recipe).entrySet()) {
                List<ItemStack> candidates = entry.getValue().resolveForStacks(context);
                Optional<IRecipeSlotView> view = views.stream()
                        .filter(candidate -> candidate.getItemStacks().anyMatch(stack -> candidates.stream().anyMatch(c -> ItemStack.isSameItem(c, stack))))
                        .findFirst();
                if (candidates.isEmpty() || view.isEmpty()) {
                    return Optional.empty();
                }
                views.remove(view.get());
                shown.put(entry.getKey(), view.get().getDisplayedItemStack().orElseGet(candidates::getFirst));
            }
            return Optional.of(shown);
        }
    }

    /**
     * A recipe that makes its output in a machine: the machine is the block of the given item, its input is the item JEI shows in the input slot, and its
     * output is the item shown in the output slot. The machine's form is written, so the golems feed the machine with the input.
     */
    private static final class MachineTransfer<R> implements IRecipeTransferHandler<RecipeTabletMenu, R> {
        private final IRecipeTransferHandlerHelper helper;
        private final IRecipeType<R> type;
        private final ItemLike machine;

        private MachineTransfer(IRecipeTransferHandlerHelper helper, IRecipeType<R> type, ItemLike machine) {
            this.helper = helper;
            this.type = type;
            this.machine = machine;
        }

        @Override
        public Class<? extends RecipeTabletMenu> getContainerClass() {
            return RecipeTabletMenu.class;
        }

        @Override
        public Optional<MenuType<RecipeTabletMenu>> getMenuType() {
            return Optional.empty();
        }

        @Override
        public IRecipeType<R> getRecipeType() {
            return this.type;
        }

        @Override
        public @Nullable IRecipeTransferError transferRecipe(IRecipeTransferContext<R, RecipeTabletMenu> context, boolean doTransfer) {
            return this.transfer(context.getScreen(), context.getContainer(), context.getRecipeSlots(), context.getPlayer(), doTransfer);
        }

        // JEI marks this overload for removal, but it is the abstract one this JEI version requires: the context overload above is the one JEI calls.
        @Override
        @SuppressWarnings("removal")
        public @Nullable IRecipeTransferError transferRecipe(RecipeTabletMenu container, R recipe, IRecipeSlotsView recipeSlots, Player player,
                                                             boolean maxTransfer, boolean doTransfer) {
            return this.transfer(Minecraft.getInstance().screen, container, recipeSlots, player, doTransfer);
        }

        private @Nullable IRecipeTransferError transfer(Screen openScreen, RecipeTabletMenu container, IRecipeSlotsView recipeSlots, Player player,
                                                        boolean doTransfer) {
            if (!RecipeTabletMenu.hasStylus(player.getInventory())) {
                return this.helper.createUserErrorWithTooltip(Component.translatable("gui.principiamagica.recipe_tablet.needs_stylus"));
            }
            Optional<RecipeTabletScreen> screen = openScreen(openScreen, container);
            if (screen.isEmpty()) {
                return this.helper.createInternalError();
            }

            List<ItemStack> inputs = shown(recipeSlots.getSlotViews(RecipeIngredientRole.INPUT));
            ItemStack output = shown(recipeSlots.getSlotViews(RecipeIngredientRole.OUTPUT)).stream().findFirst().orElse(ItemStack.EMPTY);
            Identifier block = BuiltInRegistries.BLOCK.getKey(Block.byItem(this.machine.asItem()));
            Optional<MachineRecipe> written = RecipeTabletTransfer.machine(block, inputs, output);
            if (written.isEmpty()) {
                return this.helper.createUserErrorWithTooltip(Component.translatable("tooltip.principiamagica.recipe_tablet.jei.not_written"));
            }

            if (doTransfer) {
                screen.get().writeMachine(written.get());
            }
            return null;
        }
    }

    /**
     * A libation recipe writes nothing: the libation is supplied by the player at the libation slab, so the button says so.
     */
    private static final class LibationTransfer implements IRecipeTransferHandler<RecipeTabletMenu, Dissolution> {
        private final IRecipeTransferHandlerHelper helper;

        private LibationTransfer(IRecipeTransferHandlerHelper helper) {
            this.helper = helper;
        }

        @Override
        public Class<? extends RecipeTabletMenu> getContainerClass() {
            return RecipeTabletMenu.class;
        }

        @Override
        public Optional<MenuType<RecipeTabletMenu>> getMenuType() {
            return Optional.empty();
        }

        @Override
        public IRecipeType<Dissolution> getRecipeType() {
            return JeiRecipeTypes.DISSOLUTION;
        }

        // JEI marks this overload for removal, but it is the abstract one this JEI version requires: the context overload delegates to it.
        @Override
        @SuppressWarnings("removal")
        public @Nullable IRecipeTransferError transferRecipe(RecipeTabletMenu container, Dissolution recipe, IRecipeSlotsView recipeSlots, Player player,
                                                             boolean maxTransfer, boolean doTransfer) {
            return this.helper.createUserErrorWithTooltip(Component.translatable("tooltip.principiamagica.recipe_tablet.jei.libation"));
        }
    }
}
