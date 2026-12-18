// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.book.page;

import com.klikli_dev.modonomicon.api.ModonomiconConstants;
import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import com.klikli_dev.modonomicon.client.render.page.PageWithTextRenderer;
import com.klikli_dev.modonomicon.fluid.NeoFluidHolder;
import com.klikli_dev.principiamagica.book.page.PrincipiaRecipePage;
import com.klikli_dev.principiamagica.client.principle.PrincipleRenderer;
import com.klikli_dev.principiamagica.client.recipe.ClientRecipes;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.principle.Principle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.client.fluid.FluidTintSource;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Base of the renderers for the mod's recipe pages. Draws the recipe on the book page with Modonomicon's processing
 * recipe background (the sprite also used by the smelting pages), so the recipe sits in the book's style instead of a
 * recipe viewer's. The layout mirrors the JEI categories: input slot, station slot and output slot in the background
 * row, then the chain's principle icons and the cost and time lines below it.
 */
public abstract class PrincipiaRecipePageRenderer<R extends Recipe<?>, T extends PrincipiaRecipePage<R>> extends BookPageRenderer<T> implements PageWithTextRenderer {

    public static final int Y = 4;

    protected static final int TITLE_HEIGHT = 12;
    protected static final int RECIPE_GAP = 6;
    private static final int FALLBACK_HEIGHT = 24;

    /**
     * The processing background's slot rows, as in Modonomicon's processing renderer: the 96x24 background with the
     * input slot at +4, the station slot at +40 and the output slot at +76.
     */
    protected static final int BG_X = BookEntryScreen.PAGE_WIDTH / 2 - 49;
    protected static final int BG_HEIGHT = 24;
    protected static final int INPUT_X = 4;
    protected static final int STATION_X = 40;
    protected static final int OUTPUT_X = 76;
    protected static final int SLOT_Y = 4;

    protected static final int CHAIN_Y_OFFSET = BG_HEIGHT + 3;
    protected static final int CHAIN_HEIGHT = 16;

    protected PrincipiaRecipePageRenderer(T page) {
        super(page);
    }

    @Override
    public void render(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float ticks) {
        int y = Y;
        y = this.drawBlock(guiGraphics, this.page.getRecipeKey1(), this.page.getTitle1(), y, mouseX, mouseY);
        if (this.page.getRecipeKey2() != null) {
            y += RECIPE_GAP;
            y = this.drawBlock(guiGraphics, this.page.getRecipeKey2(), this.page.getTitle2(), y, mouseX, mouseY);
        }

        var textY = this.getTextY();
        this.renderBookTextHolder(guiGraphics, this.page.getText(), 0, textY, BookEntryScreen.PAGE_WIDTH, this.getAvailablePageHeight() - textY);

        var style = this.getClickedComponentStyleAt(mouseX, mouseY);
        if (style != null) {
            this.parentScreen.renderComponentHoverEffect(guiGraphics, style, mouseX + this.parentScreen.getBookLeft() + this.left, mouseY + this.parentScreen.getBookTop() + this.top);
        }
    }

    private int drawBlock(GuiGraphicsExtractor guiGraphics, @Nullable ResourceKey<Recipe<?>> recipeKey, BookTextHolder title, int y, int mouseX, int mouseY) {
        if (!title.isEmpty()) {
            this.renderTitle(guiGraphics, title, false, BookEntryScreen.PAGE_WIDTH / 2, y);
            y += TITLE_HEIGHT;
        }
        var holder = this.resolve(recipeKey);
        if (holder == null && !this.hasRecipe(recipeKey)) {
            this.drawMissing(guiGraphics, recipeKey, y);
            return y + FALLBACK_HEIGHT;
        }
        this.drawRecipe(guiGraphics, holder, y, mouseX, mouseY);
        return y + this.recipeHeight();
    }

    private void drawMissing(GuiGraphicsExtractor guiGraphics, @Nullable ResourceKey<Recipe<?>> recipeKey, int y) {
        this.drawWrappedStringNoShadow(guiGraphics,
                Component.translatable(ModonomiconConstants.I18n.Gui.RECIPE_PAGE_RECIPE_MISSING, recipeKey == null ? "" : recipeKey.toString()).withStyle(ChatFormatting.RED),
                BG_X - 13, y, -1, BookEntryScreen.PAGE_WIDTH);
    }

    @Override
    public int getTextY() {
        int y = Y;
        if (!this.page.getTitle1().isEmpty()) {
            y += TITLE_HEIGHT;
        }
        y += this.recipeHeight();
        if (this.page.getRecipeKey2() != null) {
            y += RECIPE_GAP;
            if (!this.page.getTitle2().isEmpty()) {
                y += TITLE_HEIGHT;
            }
            y += this.recipeHeight();
        }
        return y;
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
     * Whether the block for the key can be drawn at all. The recipe pages resolve a recipe holder; the libation page
     * has none and overrides this to check its offering item instead.
     */
    protected boolean hasRecipe(@Nullable ResourceKey<Recipe<?>> recipeKey) {
        return this.resolve(recipeKey) != null;
    }

    /**
     * The height of one recipe block below its title, in pixels.
     */
    protected abstract int recipeHeight();

    /**
     * @param holder the resolved recipe
     * @param y      the top of the recipe background row
     */
    protected abstract void drawRecipe(GuiGraphicsExtractor guiGraphics, RecipeHolder<R> holder, int y, int mouseX, int mouseY);

    /**
     * Resolves a recipe by key on the client: first the mod's synced recipes, then the level's recipe manager.
     */
    @SuppressWarnings("unchecked")
    protected @Nullable RecipeHolder<R> resolve(@Nullable ResourceKey<Recipe<?>> recipeKey) {
        if (recipeKey == null) {
            return null;
        }
        var synced = ClientRecipes.byKey(recipeKey);
        if (synced != null) {
            return (RecipeHolder<R>) synced;
        }
        var level = Minecraft.getInstance().level;
        if (level != null && level.recipeAccess() instanceof RecipeManager recipeManager) {
            return (RecipeHolder<R>) recipeManager.byKey(recipeKey).orElse(null);
        }
        return null;
    }

    /**
     * Draws the processing recipe background of the book theme at the given position.
     */
    protected void drawBackground(GuiGraphicsExtractor guiGraphics, int y) {
        this.page.getBook().theme().content().processingRecipeBackground().extractRenderState(guiGraphics, BG_X, y);
    }

    protected void renderIngredient(GuiGraphicsExtractor guiGraphics, int x, int y, int mouseX, int mouseY, Ingredient ingredient) {
        this.parentScreen.renderIngredient(guiGraphics, x, y, mouseX, mouseY, ingredient);
    }

    protected void renderResult(GuiGraphicsExtractor guiGraphics, int x, int y, int mouseX, int mouseY, ItemStackTemplate result) {
        this.parentScreen.renderItemStacks(guiGraphics, x, y, mouseX, mouseY, List.of(result.create()));
    }

    protected void renderStation(GuiGraphicsExtractor guiGraphics, int x, int y, int mouseX, int mouseY, ItemLike station) {
        this.parentScreen.renderItemStack(guiGraphics, x, y, mouseX, mouseY, new ItemStack(station));
    }

    /**
     * Draws a fluid as a full 16x16 slot content at the given position, the same place {@link #renderIngredient} and
     * {@link #renderStation} draw item slots, like the JEI libation category. The fluid is tinted by its own stack,
     * so the water and the chain-coloured libation show their colours. Modonomicon's fluid drawing is not used: it
     * draws 18x18 filled relative to a bucket, which overflows the 16x16 slots and tints by block state.
     * Hovering the slot shows Modonomicon's fluid tooltip.
     */
    protected void renderFluid(GuiGraphicsExtractor guiGraphics, int x, int y, int mouseX, int mouseY, FluidStack stack) {
        if (stack.isEmpty()) {
            return;
        }

        var fluidModel = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(stack.getFluid().defaultFluidState());
        TextureAtlasSprite sprite = fluidModel.stillMaterial().sprite();
        if (sprite != null) {
            FluidTintSource tintSource = fluidModel.fluidTintSource();
            int color = ARGB.opaque(tintSource == null ? -1 : tintSource.colorAsStack(stack));
            guiGraphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, 16, 16, color);
        }

        if (this.parentScreen.isMouseInRange(mouseX, mouseY, x, y, 16, 16)) {
            this.parentScreen.setTooltipStack(new NeoFluidHolder(stack));
        }
    }

    /**
     * Draws the chain's principle icons in a centred row, one icon per link. Hovering an icon shows the principle's
     * name and, for repeated links, its multiplicity, like in JEI. A row wider than the page (a chain with many links)
     * is scaled down around its centre so it always fits the page width.
     */
    protected void drawChain(GuiGraphicsExtractor guiGraphics, Chain chain, int y, int mouseX, int mouseY) {
        var links = chain.links();
        int rowWidth = links.size() * 18;
        float scale = Math.min(1.0f, (float) BookEntryScreen.MAX_TITLE_WIDTH / Math.max(1, rowWidth));
        float centerX = BookEntryScreen.PAGE_WIDTH / 2.0f;
        float centerY = y + CHAIN_HEIGHT / 2.0f;

        guiGraphics.pose().pushMatrix();
        if (scale < 1.0f) {
            guiGraphics.pose().translate(centerX, centerY);
            guiGraphics.pose().scale(scale, scale);
            guiGraphics.pose().translate(-centerX, -centerY);
        }
        int startX = (BookEntryScreen.PAGE_WIDTH - rowWidth) / 2;
        for (int index = 0; index < links.size(); index++) {
            var link = links.get(index);
            int x = startX + index * 18;
            PrincipleRenderer.renderIcon(guiGraphics, link.principle(), x + 1, y);
            int hoverX = (int) (centerX + (x - centerX) * scale);
            int hoverWidth = Math.max(1, Math.round(18 * scale));
            if (this.parentScreen.isMouseInRange(mouseX, mouseY, hoverX, y, hoverWidth, CHAIN_HEIGHT)) {
                this.parentScreen.setTooltip(this.chainTooltip(link));
            }
        }
        guiGraphics.pose().popMatrix();
    }

    private List<Component> chainTooltip(Link link) {
        Principle principle = link.principle().value();
        List<Component> tooltip = new ArrayList<>();
        tooltip.add(principle.prefixedName());
        tooltip.add(Component.translatable(principle.getDescriptionId() + ".description").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("jei.principiamagica.principle.grade",
                        Component.translatable("jei.principiamagica.principle.grade." + principle.grade().name().toLowerCase(Locale.ROOT)),
                        principle.weight())
                .withStyle(ChatFormatting.DARK_GRAY));
        if (link.multiplicity() > 1) {
            tooltip.add(Component.translatable("jei.principiamagica.principle.multiplicity", link.multiplicity()).withStyle(ChatFormatting.DARK_GRAY));
        }
        return tooltip;
    }

    /**
     * Draws a line of recipe text centred on the page, in the book's text colour. A line wider than the usable page
     * width is scaled down around its centre so it always fits; used for the cost, time and Ka info lines of every
     * recipe page. Page titles are scaled by {@link BookPageRenderer#renderTitle} the same way.
     */
    protected void drawCentered(GuiGraphicsExtractor guiGraphics, Component text, int y) {
        int color = this.parentScreen.getBook().theme().palette().defaultTextColor();
        int width = this.font.width(text);
        float scale = Math.min(1.0f, (float) BookEntryScreen.MAX_TITLE_WIDTH / Math.max(1, width));
        float centerX = BookEntryScreen.PAGE_WIDTH / 2.0f;

        guiGraphics.pose().pushMatrix();
        if (scale < 1.0f) {
            guiGraphics.pose().translate(centerX, y);
            guiGraphics.pose().scale(scale, scale);
            guiGraphics.pose().translate(-centerX, -y);
        }
        guiGraphics.text(this.font, text, (int) (centerX - width / 2.0f), y, color, false);
        guiGraphics.pose().popMatrix();
    }

    /**
     * @return the ticks as seconds, without a fraction if the time is a whole number of seconds.
     */
    protected static String seconds(int ticks) {
        if (ticks % 20 == 0) {
            return String.valueOf(ticks / 20);
        }
        return String.format(Locale.ROOT, "%.1f", ticks / 20.0F);
    }

    protected static Component time(int ticks) {
        return Component.translatable("jei.principiamagica.time", seconds(ticks));
    }

    protected static Component timeAtFullLight(int ticks) {
        return Component.translatable("jei.principiamagica.time_at_full_light", seconds(ticks));
    }
}
