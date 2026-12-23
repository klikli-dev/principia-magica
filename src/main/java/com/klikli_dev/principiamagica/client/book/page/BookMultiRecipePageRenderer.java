// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.book.page;

import com.klikli_dev.modonomicon.api.ModonomiconConstants;
import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.principiamagica.book.page.BookMultiRecipePage;
import com.klikli_dev.principiamagica.content.principle.recipe.CrystallisationRecipe;
import com.klikli_dev.principiamagica.content.principle.recipe.DryingRecipe;
import com.klikli_dev.principiamagica.content.principle.recipe.ImbuingRecipe;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.recipebook.PlaceRecipeHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws a {@link BookMultiRecipePage}: up to three recipes of arbitrary types stacked on the page, each with its own type's
 * layout. Vanilla crafting and cooking recipes are drawn like Modonomicon's crafting and processing pages; the mod's own recipes
 * are drawn like their native pages, reusing the shared helpers of {@link PrincipiaRecipePageRenderer}. When the stack is taller
 * than the page it is scaled down around the page top centre, with the mouse mapped back into unscaled coordinates so the item
 * hovers still land on their items.
 */
public class BookMultiRecipePageRenderer extends PrincipiaRecipePageRenderer<Recipe<?>, BookMultiRecipePage> {

    private static final int CRAFTING_X = 13;
    private static final int CRAFTING_HEIGHT = 62;
    private static final int DRYING_HEIGHT = CHAIN_Y_OFFSET + 9;
    private static final int CHAINED_HEIGHT = CHAIN_Y_OFFSET + CHAIN_HEIGHT + 2 + 10 + 9;
    private static final int FALLBACK_HEIGHT = 24;

    /**
     * One recipe of the stack: its key, its title (shown unless empty or repeating the previous shown title, so the smelting and
     * campfire tabs of one output do not both title the same page), its resolved holder (null when missing) and its height
     * without the title.
     */
    private record Block(ResourceKey<Recipe<?>> key, BookTextHolder title, boolean showTitle,
                         @Nullable RecipeHolder<Recipe<?>> holder, int height) {
    }

    public BookMultiRecipePageRenderer(BookMultiRecipePage page) {
        super(page);
    }

    @Override
    public void render(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float ticks) {
        var blocks = this.blocks();
        float scale = scale(blocks);
        int scaledMouseX = scaledMouse(mouseX, BookEntryScreen.PAGE_WIDTH / 2.0, scale);
        int scaledMouseY = scaledMouse(mouseY, Y, scale);

        guiGraphics.pose().pushMatrix();
        if (scale < 1.0F) {
            guiGraphics.pose().translate(BookEntryScreen.PAGE_WIDTH / 2.0F, Y);
            guiGraphics.pose().scale(scale, scale);
            guiGraphics.pose().translate(-BookEntryScreen.PAGE_WIDTH / 2.0F, -Y);
        }
        int y = Y;
        for (Block block : blocks) {
            if (block.showTitle()) {
                this.renderTitle(guiGraphics, block.title(), false, BookEntryScreen.PAGE_WIDTH / 2, y);
                y += TITLE_HEIGHT;
            }
            if (block.holder() == null) {
                this.drawMissing(guiGraphics, block.key(), y);
            } else {
                this.drawRecipe(guiGraphics, block.holder(), y, scaledMouseX, scaledMouseY);
            }
            y += block.height() + RECIPE_GAP;
        }
        guiGraphics.pose().popMatrix();

        int textY = this.getTextY();
        int textHeight = this.getAvailablePageHeight() - textY;
        if (textHeight > 0) {
            this.renderBookTextHolder(guiGraphics, this.page.getText(), 0, textY, BookEntryScreen.PAGE_WIDTH, textHeight);
        }

        var style = this.getClickedComponentStyleAt(mouseX, mouseY);
        if (style != null) {
            this.parentScreen.renderComponentHoverEffect(guiGraphics, style, mouseX + this.parentScreen.getBookLeft() + this.left, mouseY + this.parentScreen.getBookTop() + this.top);
        }
    }

    @Override
    public int getTextY() {
        var blocks = this.blocks();
        return Y + Math.round(totalHeight(blocks) * scale(blocks));
    }

    @Nullable
    @Override
    public Style getClickedComponentStyleAt(double pMouseX, double pMouseY) {
        if (pMouseX > 0 && pMouseY > 0) {
            var textY = this.getTextY();
            var bounds = this.getBookTextHolderBounds(0, textY, BookEntryScreen.PAGE_WIDTH, this.getAvailablePageHeight() - textY);
            var textStyle = this.getClickedComponentStyleAtForTextHolder(this.page.getText(), bounds.x, bounds.y, bounds.width, bounds.height, pMouseX, pMouseY);
            if (textStyle != null) {
                return textStyle;
            }
        }
        return super.getClickedComponentStyleAt(pMouseX, pMouseY);
    }

    /**
     * Unused: this renderer stacks blocks of different heights itself in {@link #render}, so there is no single recipe height.
     */
    @Override
    protected int recipeHeight() {
        return FALLBACK_HEIGHT;
    }

    @Override
    protected void drawRecipe(GuiGraphicsExtractor guiGraphics, RecipeHolder<Recipe<?>> holder, int y, int mouseX, int mouseY) {
        switch (holder.value()) {
            case ShapedRecipe shaped -> this.drawShaped(guiGraphics, shaped, y, mouseX, mouseY);
            case ShapelessRecipe shapeless -> this.drawShapeless(guiGraphics, shapeless, y, mouseX, mouseY);
            case CampfireCookingRecipe campfire -> this.drawCooking(guiGraphics, campfire, Blocks.CAMPFIRE, y, mouseX, mouseY);
            case AbstractCookingRecipe cooking -> this.drawCooking(guiGraphics, cooking, Blocks.FURNACE, y, mouseX, mouseY);
            case ImbuingRecipe imbuing -> this.drawImbuing(guiGraphics, imbuing, y, mouseX, mouseY);
            case DryingRecipe drying -> this.drawDrying(guiGraphics, drying, y, mouseX, mouseY);
            case CrystallisationRecipe crystallisation -> this.drawCrystallisation(guiGraphics, crystallisation, y, mouseX, mouseY);
            case null, default -> this.drawMissing(guiGraphics, holder.id(), y);
        }
    }

    private void drawShaped(GuiGraphicsExtractor guiGraphics, ShapedRecipe recipe, int y, int mouseX, int mouseY) {
        this.drawCraftingBackground(guiGraphics, y);
        this.renderStack(guiGraphics, CRAFTING_X + 79, y + 22, mouseX, mouseY, recipe.assemble(CraftingInput.EMPTY));
        PlaceRecipeHelper.placeRecipe(3, 3, recipe.getWidth(), recipe.getHeight(), recipe.getIngredients(),
                (ingredient, slot, x, yy) -> ingredient.ifPresent(ing ->
                        this.renderIngredient(guiGraphics, CRAFTING_X + 3 + x * 19, y + 3 + yy * 19, mouseX, mouseY, ing)));
        this.renderStation(guiGraphics, CRAFTING_X + 79, y + 41, mouseX, mouseY, Items.CRAFTING_TABLE);
    }

    private void drawShapeless(GuiGraphicsExtractor guiGraphics, ShapelessRecipe recipe, int y, int mouseX, int mouseY) {
        this.drawCraftingBackground(guiGraphics, y);
        int iconX = CRAFTING_X + 62;
        int iconY = y + 2;
        this.page.getBook().theme().content().shapelessIcon().extractRenderState(guiGraphics, iconX, iconY);
        if (this.parentScreen.isMouseInRange(mouseX, mouseY, iconX, iconY, 11, 11)) {
            this.parentScreen.setTooltip(Component.translatable("tooltip.modonomicon.recipe.crafting_shapeless"));
        }
        this.renderResult(guiGraphics, CRAFTING_X + 79, y + 22, mouseX, mouseY, recipe.result());
        PlaceRecipeHelper.placeRecipe(3, 3, 3, 3, recipe.placementInfo().ingredients(),
                (ingredient, slot, x, yy) -> {
                    if (!ingredient.isEmpty()) {
                        this.renderIngredient(guiGraphics, CRAFTING_X + 3 + x * 19, y + 3 + yy * 19, mouseX, mouseY, ingredient);
                    }
                });
        this.renderStation(guiGraphics, CRAFTING_X + 79, y + 41, mouseX, mouseY, Items.CRAFTING_TABLE);
    }

    private void renderStack(GuiGraphicsExtractor guiGraphics, int x, int y, int mouseX, int mouseY, ItemStack stack) {
        this.parentScreen.renderItemStacks(guiGraphics, x, y, mouseX, mouseY, List.of(stack));
    }

    private void drawCraftingBackground(GuiGraphicsExtractor guiGraphics, int y) {
        this.page.getBook().theme().content().craftingRecipeBackground().extractRenderState(guiGraphics, CRAFTING_X - 2, y - 2);
    }

    private void drawCooking(GuiGraphicsExtractor guiGraphics, AbstractCookingRecipe recipe, ItemLike station, int y, int mouseX, int mouseY) {
        this.drawBackground(guiGraphics, y);
        this.renderIngredient(guiGraphics, BG_X + INPUT_X, y + SLOT_Y, mouseX, mouseY, recipe.input());
        this.renderStation(guiGraphics, BG_X + STATION_X, y + SLOT_Y, mouseX, mouseY, station);
        this.renderStack(guiGraphics, BG_X + OUTPUT_X, y + SLOT_Y, mouseX, mouseY, recipe.assemble(new SingleRecipeInput(ItemStack.EMPTY)));
    }

    private void drawImbuing(GuiGraphicsExtractor guiGraphics, ImbuingRecipe recipe, int y, int mouseX, int mouseY) {
        this.drawBackground(guiGraphics, y);
        this.renderIngredient(guiGraphics, BG_X + INPUT_X, y + SLOT_Y, mouseX, mouseY, recipe.input());
        this.renderStation(guiGraphics, BG_X + STATION_X, y + SLOT_Y, mouseX, mouseY, ItemRegistry.IMBUING_TROUGH.get());
        this.renderResult(guiGraphics, BG_X + OUTPUT_X, y + SLOT_Y, mouseX, mouseY, recipe.result());

        this.drawChain(guiGraphics, recipe.chain(), y + CHAIN_Y_OFFSET, mouseX, mouseY);
        this.drawCentered(guiGraphics, cost(recipe.cost()), y + CHAIN_Y_OFFSET + CHAIN_HEIGHT + 2);
        this.drawCentered(guiGraphics, time(recipe.time()), y + CHAIN_Y_OFFSET + CHAIN_HEIGHT + 2 + 10);
    }

    private void drawDrying(GuiGraphicsExtractor guiGraphics, DryingRecipe recipe, int y, int mouseX, int mouseY) {
        this.drawBackground(guiGraphics, y);
        this.renderIngredient(guiGraphics, BG_X + INPUT_X, y + SLOT_Y, mouseX, mouseY, recipe.ingredient());
        this.renderStation(guiGraphics, BG_X + STATION_X, y + SLOT_Y, mouseX, mouseY, ItemRegistry.DRYING_SLAB.get());
        this.renderResult(guiGraphics, BG_X + OUTPUT_X, y + SLOT_Y, mouseX, mouseY, recipe.result());

        this.drawCentered(guiGraphics, timeAtFullLight(recipe.time()), y + CHAIN_Y_OFFSET);
    }

    private void drawCrystallisation(GuiGraphicsExtractor guiGraphics, CrystallisationRecipe recipe, int y, int mouseX, int mouseY) {
        this.drawBackground(guiGraphics, y);
        recipe.seed().ifPresent(seed -> this.renderIngredient(guiGraphics, BG_X + INPUT_X, y + SLOT_Y, mouseX, mouseY, seed));
        this.renderStation(guiGraphics, BG_X + STATION_X, y + SLOT_Y, mouseX, mouseY, ItemRegistry.IMBUING_TROUGH.get());
        this.renderResult(guiGraphics, BG_X + OUTPUT_X, y + SLOT_Y, mouseX, mouseY, recipe.result());

        this.drawChain(guiGraphics, recipe.chain(), y + CHAIN_Y_OFFSET, mouseX, mouseY);
        this.drawCentered(guiGraphics, Component.translatable("jei.principiamagica.crystallisation.ka", recipe.ka()), y + CHAIN_Y_OFFSET + CHAIN_HEIGHT + 2);
        this.drawCentered(guiGraphics, timeAtFullLight(recipe.time()), y + CHAIN_Y_OFFSET + CHAIN_HEIGHT + 2 + 10);
    }

    private void drawMissing(GuiGraphicsExtractor guiGraphics, @Nullable ResourceKey<Recipe<?>> recipeKey, int y) {
        this.drawWrappedStringNoShadow(guiGraphics,
                Component.translatable(ModonomiconConstants.I18n.Gui.RECIPE_PAGE_RECIPE_MISSING, recipeKey == null ? "" : recipeKey.toString()).withStyle(ChatFormatting.RED),
                BG_X - 13, y, -1, BookEntryScreen.PAGE_WIDTH);
    }

    private List<Block> blocks() {
        List<ResourceKey<Recipe<?>>> keys = new ArrayList<>();
        keys.add(this.page.getRecipeKey1());
        keys.add(this.page.getRecipeKey2());
        keys.add(this.page.getRecipeKey3());
        List<BookTextHolder> titles = List.of(this.page.getTitle1(), this.page.getTitle2(), this.page.getTitle3());

        List<Block> blocks = new ArrayList<>();
        String shownTitle = null;
        for (int index = 0; index < keys.size(); index++) {
            var key = keys.get(index);
            if (key == null) {
                continue;
            }
            var holder = this.resolve(key);
            var title = titles.get(index);
            boolean showTitle = !title.isEmpty() && (shownTitle == null || !title.getString().equals(shownTitle));
            if (showTitle) {
                shownTitle = title.getString();
            }
            int height = holder == null ? FALLBACK_HEIGHT : blockHeight(holder.value());
            blocks.add(new Block(key, title, showTitle, holder, height));
        }
        return blocks;
    }

    private static int totalHeight(List<Block> blocks) {
        int total = 0;
        for (int index = 0; index < blocks.size(); index++) {
            var block = blocks.get(index);
            total += (block.showTitle() ? TITLE_HEIGHT : 0) + block.height();
            if (index > 0) {
                total += RECIPE_GAP;
            }
        }
        return total;
    }

    private static float scale(List<Block> blocks) {
        int total = totalHeight(blocks);
        if (total <= 0) {
            return 1.0F;
        }
        return Math.min(1.0F, (float) (BookEntryScreen.PAGE_HEIGHT - Y) / total);
    }

    /**
     * Maps a mouse coordinate from the scaled page back into the unscaled block stack, around the given anchor.
     */
    private static int scaledMouse(int mouse, double anchor, float scale) {
        return scale >= 1.0F ? mouse : (int) Math.round(anchor + (mouse - anchor) / scale);
    }

    private static int blockHeight(Object recipe) {
        if (recipe instanceof ShapedRecipe || recipe instanceof ShapelessRecipe) {
            return CRAFTING_HEIGHT;
        }
        if (recipe instanceof AbstractCookingRecipe) {
            return BG_HEIGHT;
        }
        if (recipe instanceof DryingRecipe) {
            return DRYING_HEIGHT;
        }
        if (recipe instanceof ImbuingRecipe || recipe instanceof CrystallisationRecipe) {
            return CHAINED_HEIGHT;
        }
        return FALLBACK_HEIGHT;
    }

    /**
     * @return the cost of an imbuing recipe, the same texts as the JEI imbuing category and the native imbuing page.
     */
    private static Component cost(ImbuingRecipe.Cost cost) {
        return switch (cost) {
            case ImbuingRecipe.Cost.PerItem perItem ->
                    Component.translatable("jei.principiamagica.imbuing.cost_per_item", perItem.ka());
            case ImbuingRecipe.Cost.PerCharge perCharge ->
                    Component.translatable("jei.principiamagica.imbuing.cost_per_charge", perCharge.kaPerCharge());
        };
    }
}
