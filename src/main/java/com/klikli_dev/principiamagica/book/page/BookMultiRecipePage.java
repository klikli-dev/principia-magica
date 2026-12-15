// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.book.page;

import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.RenderedBookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.book.conditions.BookNoneCondition;
import com.klikli_dev.modonomicon.book.entries.BookContentEntry;
import com.klikli_dev.modonomicon.book.page.BookPage;
import com.klikli_dev.modonomicon.client.gui.book.markdown.BookTextRenderer;
import com.klikli_dev.modonomicon.data.BookPageType;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.principle.recipe.CrystallisationRecipe;
import com.klikli_dev.principiamagica.content.principle.recipe.DryingRecipe;
import com.klikli_dev.principiamagica.content.principle.recipe.ImbuingRecipe;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * A book page showing up to three recipes of arbitrary, possibly different types, each drawn with its own type's layout by the
 * client-side multi-recipe renderer. Modonomicon's built-in recipe pages show at most two recipes of one type, so a tab like
 * "Clay Lamp" (craft the unfired lamp, smelt or campfire-cook it) needed its recipes together on one page. The first two recipes
 * ride on the inherited keys and titles; this page adds a third. Recipes are resolved by key, as custom recipes have no
 * {@code RecipeDisplay}.
 */
public class BookMultiRecipePage extends PrincipiaRecipePage<Recipe<?>> {

    public static final Identifier ID = PrincipiaMagica.loc("multi_recipe");

    public static final MapCodec<BookMultiRecipePage> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BookTextHolder.CODEC.optionalFieldOf("title1", BookTextHolder.EMPTY).forGetter(BookMultiRecipePage::getTitle1),
            ResourceKey.codec(Registries.RECIPE).optionalFieldOf("recipe_id_1").forGetter(page -> Optional.ofNullable(page.getRecipeKey1())),
            BookTextHolder.CODEC.optionalFieldOf("title2", BookTextHolder.EMPTY).forGetter(BookMultiRecipePage::getTitle2),
            ResourceKey.codec(Registries.RECIPE).optionalFieldOf("recipe_id_2").forGetter(page -> Optional.ofNullable(page.getRecipeKey2())),
            BookTextHolder.CODEC.optionalFieldOf("title3", BookTextHolder.EMPTY).forGetter(BookMultiRecipePage::getTitle3),
            ResourceKey.codec(Registries.RECIPE).optionalFieldOf("recipe_id_3").forGetter(page -> Optional.ofNullable(page.getRecipeKey3())),
            BookTextHolder.CODEC.optionalFieldOf("text", BookTextHolder.EMPTY).forGetter(BookMultiRecipePage::getText),
            Codec.BOOL.optionalFieldOf("auto_scale").forGetter(page -> Optional.ofNullable(page.getAutoScaleOverride())),
            Codec.BOOL.optionalFieldOf("allow_page_split").forGetter(page -> Optional.ofNullable(page.getAllowPageSplitOverride())),
            Codec.STRING.fieldOf("id").forGetter(BookPage::getId),
            BookCondition.CODEC.optionalFieldOf("condition", new BookNoneCondition()).forGetter(BookPage::getCondition),
            BookPage.ASSOCIATED_ITEMS_CODEC.optionalFieldOf("associated_items", List.of()).forGetter(BookPage::getAssociatedItems)
    ).apply(instance, (title1, recipeKey1, title2, recipeKey2, title3, recipeKey3, text, autoScale, allowPageSplit, id, condition, associatedItems) ->
            new BookMultiRecipePage(
                    new JsonDataHolder(title1, recipeKey1.orElse(null), title2, recipeKey2.orElse(null), text,
                            autoScale.orElse(null), allowPageSplit.orElse(null), id, condition, associatedItems),
                    title3, recipeKey3.orElse(null))));

    /**
     * The inherited stream codec carries the first two recipes, titles, text and page metadata; this page appends its third
     * title and key after them.
     */
    public static final StreamCodec<RegistryFriendlyByteBuf, BookMultiRecipePage> STREAM_CODEC = StreamCodec.of(
            (buffer, page) -> {
                NETWORK_COMMON_STREAM_CODEC.encode(buffer, page.toNetworkDataHolder());
                BookTextHolder.STREAM_CODEC.encode(buffer, page.title3);
                ByteBufCodecs.optional(ResourceKey.streamCodec(Registries.RECIPE)).encode(buffer, Optional.ofNullable(page.recipeKey3));
            },
            buffer -> {
                var holder = NETWORK_COMMON_STREAM_CODEC.decode(buffer);
                var title3 = BookTextHolder.STREAM_CODEC.decode(buffer);
                var recipeKey3 = ByteBufCodecs.optional(ResourceKey.streamCodec(Registries.RECIPE)).decode(buffer);
                return new BookMultiRecipePage(holder, title3, recipeKey3.orElse(null));
            });

    protected BookTextHolder title3 = BookTextHolder.EMPTY;
    protected @Nullable ResourceKey<Recipe<?>> recipeKey3;

    public BookMultiRecipePage(JsonDataHolder common) {
        super(common);
    }

    public BookMultiRecipePage(NetworkDataHolder common) {
        super(common);
    }

    public BookMultiRecipePage(JsonDataHolder common, BookTextHolder title3, @Nullable ResourceKey<Recipe<?>> recipeKey3) {
        super(common);
        this.title3 = title3;
        this.recipeKey3 = recipeKey3;
    }

    public BookMultiRecipePage(NetworkDataHolder common, BookTextHolder title3, @Nullable ResourceKey<Recipe<?>> recipeKey3) {
        super(common);
        this.title3 = title3;
        this.recipeKey3 = recipeKey3;
    }

    public BookTextHolder getTitle3() {
        return this.title3;
    }

    public @Nullable ResourceKey<Recipe<?>> getRecipeKey3() {
        return this.recipeKey3;
    }

    @Override
    public BookPageType<?> type() {
        return PrincipiaBookPageTypes.MULTI_RECIPE;
    }

    @Override
    protected ItemStack outputForTabIcon(@Nullable Recipe<?> recipe, @Nullable ResourceKey<Recipe<?>> recipeKey) {
        return switch (recipe) {
            case ImbuingRecipe imbuing -> imbuing.result().create();
            case DryingRecipe drying -> drying.result().create();
            case CrystallisationRecipe crystallisation -> crystallisation.result().create();
            case null, default -> ItemStack.EMPTY;
        };
    }

    @Override
    public void build(Level level, BookContentEntry parentEntry, int pageNum) {
        if (this.recipeKey2 == null && this.recipeKey3 != null) {
            this.recipeKey2 = this.recipeKey3;
            this.title2 = this.title3;
            this.recipeKey3 = null;
            this.title3 = BookTextHolder.EMPTY;
        }
        super.build(level, parentEntry, pageNum);

        // Vanilla crafting and cooking results need the level's registries, which outputForTabIcon does not have, so the tab
        // icon and any missing titles are derived here from the resolved recipes.
        var output1 = outputOf(level, resolveRecipe(level, this.recipeKey1));
        var output2 = outputOf(level, resolveRecipe(level, this.recipeKey2));
        var output3 = outputOf(level, resolveRecipe(level, this.recipeKey3));
        if (this.tabIcon.isEmpty()) {
            this.tabIcon = !output1.isEmpty() ? output1 : !output2.isEmpty() ? output2 : output3;
        }
        if (this.title1.isEmpty() && !output1.isEmpty()) {
            this.title1 = titled(output1);
        }
        if (this.title2.isEmpty() && !output2.isEmpty()) {
            this.title2 = titled(output2);
        }
        if (this.title3.isEmpty() && !output3.isEmpty()) {
            this.title3 = titled(output3);
        }
        if (this.title3.equals(this.title1) || this.title3.equals(this.title2)) {
            this.title3 = BookTextHolder.EMPTY;
        }
    }

    @Override
    public void prerenderMarkdown(BookTextRenderer textRenderer) {
        super.prerenderMarkdown(textRenderer);
        if (!this.title3.hasComponent()) {
            this.title3 = new BookTextHolder(
                    Component.translatable(this.title3.getKey())
                            .withStyle(Style.EMPTY.withBold(true).withColor(this.getParentEntry().getCategory().getBook().themeData().palette().defaultTitleColor())));
            this.title3 = new RenderedBookTextHolder(this.title3, textRenderer.render(this.title3.getString()));
        }
    }

    @Override
    public boolean matchesQuery(String query, Level level) {
        return super.matchesQuery(query, level) || this.title3.getString().toLowerCase().contains(query);
    }

    /**
     * @return the result stack of a recipe for the tab icon and titles: the template of the mod's own recipes, or the vanilla
     * crafting/cooking result resolved against the level, empty for anything else.
     */
    private static ItemStack outputOf(Level level, @Nullable RecipeHolder<?> holder) {
        if (holder == null) {
            return ItemStack.EMPTY;
        }
        return switch (holder.value()) {
            case ImbuingRecipe imbuing -> imbuing.result().create();
            case DryingRecipe drying -> drying.result().create();
            case CrystallisationRecipe crystallisation -> crystallisation.result().create();
            case AbstractCookingRecipe cooking -> cooking.assemble(new SingleRecipeInput(ItemStack.EMPTY));
            case CraftingRecipe crafting -> crafting.assemble(CraftingInput.EMPTY);
            case null, default -> ItemStack.EMPTY;
        };
    }

    private BookTextHolder titled(ItemStack output) {
        return new BookTextHolder(output.getHoverName().copy()
                .withStyle(Style.EMPTY
                        .withBold(true)
                        .withColor(this.getParentEntry().getBook().themeData().palette().defaultTitleColor())));
    }
}
