// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryProvider;
import com.klikli_dev.modonomicon.api.datagen.book.BookEntryModel;
import com.klikli_dev.modonomicon.api.datagen.book.BookEntryTabModel;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.api.datagen.research.ResearchFactRef;
import com.klikli_dev.modonomicon.book.entries.EntryTabSide;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.datagen.book.page.BookCrystallisationRecipePageModel;
import com.klikli_dev.principiamagica.datagen.book.page.BookDryingRecipePageModel;
import com.klikli_dev.principiamagica.datagen.book.page.BookImbuingRecipePageModel;
import com.klikli_dev.principiamagica.datagen.book.page.BookLibationRecipePageModel;
import com.klikli_dev.principiamagica.datagen.book.page.BookMultiRecipePageModel;
import com.klikli_dev.principiamagica.datagen.seshta.SeshtaPapyrus;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.phys.Vec2;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Base for entries of the Principia book. Every entry consists of a notebook passage (the player's own observations)
 * and a scribe passage (translated tablet text, rendered in italics).
 * <p>
 * While the book text is placeholder, {@link #scribePage} prefixes the lore with {@code Placeholder lore: },
 * {@link #notebookPage} prefixes the instructions with {@code Placeholder: } and {@link #plannedNotebookPage}
 * with {@code Placeholder (planned): }.
 */
public abstract class PrincipiaEntryProvider extends EntryProvider {

    public static final String NOTEBOOK_TITLE = "Notebook";
    public static final String SCRIBE_TITLE = "Scribe";

    /**
     * A page with more tabs than this has them split between the left and the right edge, see {@link #generate(Vec2)}.
     */
    public static final int TAB_SPLIT_THRESHOLD = 4;

    public PrincipiaEntryProvider(CategoryProvider parent) {
        super(parent);
    }

    /**
     * Generates the entry like {@link EntryProvider#generate(Vec2)}, then splits the tabs of every page that has more than
     * {@link #TAB_SPLIT_THRESHOLD} tabs between the left and the right edge. The first half, in the order the tabs were declared,
     * goes to the left edge and the rest to the right, so each edge reads top to bottom in the order of the tabs. Pages with
     * fewer tabs keep their tabs on the right edge.
     */
    @Override
    public BookEntryModel generate(Vec2 location) {
        BookEntryModel entry = super.generate(location);

        Map<String, List<BookEntryTabModel>> tabsByPage = new LinkedHashMap<>();
        for (BookEntryTabModel tab : entry.getTabs()) {
            tabsByPage.computeIfAbsent(tab.getAnchor(), anchor -> new ArrayList<>()).add(tab);
        }

        for (List<BookEntryTabModel> tabs : tabsByPage.values()) {
            if (tabs.size() <= TAB_SPLIT_THRESHOLD) {
                continue;
            }
            int leftCount = (tabs.size() + 1) / 2;
            for (int i = 0; i < tabs.size(); i++) {
                tabs.get(i).withSide(i < leftCount ? EntryTabSide.LEFT : EntryTabSide.RIGHT);
            }
        }
        return entry;
    }

    /**
     * Adds a notebook page with the given id and placeholder instructions text.
     */
    protected void notebookPage(String pageId, String text) {
        this.textPage(pageId, NOTEBOOK_TITLE, "Placeholder: " + text);
    }

    /**
     * Adds a planned-feature notebook page with the given id and placeholder text.
     */
    protected void plannedNotebookPage(String pageId, String text) {
        this.textPage(pageId, NOTEBOOK_TITLE, "Placeholder (planned): " + text);
    }

    /**
     * Adds a scribe page with the given id and placeholder lore text. The text is rendered in italics.
     */
    protected void scribePage(String pageId, String text) {
        this.textPage(pageId, SCRIBE_TITLE, "*Placeholder lore: " + text + "*");
    }

    /**
     * Adds the research stages of a seshta's entry, in order:
     * <ol>
     *     <li>{@code papyrus}: completes on the papyrus fact. The fact's repeatable action gives an unbound papyrus of the seshta for a sugar cane
     *     and grants the fact, see {@link SeshtaPapyrus}. The action is available once the entry is read, and stays available afterwards.</li>
     *     <li>{@code seshta}: the entry's pages stay closed until the seshta's fact is granted.</li>
     * </ol>
     * The papyrus fact and its action are declared in the research data, see {@code PrincipiaResearch}.
     *
     * @param seshtaName the subject of the seshta in the titles, e.g. {@code Natron}.
     * @param seshtaFact the fact granted when the seshta is revealed and read.
     */
    protected void seshtaStages(String seshtaName, ResearchFactRef seshtaFact) {
        this.stage("papyrus", s -> s
                .fact(SeshtaPapyrus.papyrusFact(seshtaFact))
                .title("Get a papyrus of the Seshta of " + seshtaName)
                .icon(ItemRegistry.SESHTA_PAPYRUS.get()));

        this.stage("seshta", s -> s
                .fact(seshtaFact)
                .title("Reveal the Seshta of " + seshtaName)
                .icon(ItemRegistry.SCRIBES_DESK.get()));
    }

    /**
     * Adds a tab opening the imbuing recipe with the given id on a native imbuing page. The title is the output's
     * name, the icon the output item.
     */
    protected void imbuingTab(String tabId, String title, String recipeId, ItemLike icon) {
        this.recipeTab(tabId, title, BookImbuingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc(recipeId)), icon);
    }

    /**
     * Adds a tab opening two imbuing recipes on one native imbuing page: an item and its longer-chain variant, or the
     * single and doubled variant of one primal. The title is the output's name, the icon the output item.
     */
    protected void imbuingTab(String tabId, String title, String recipeId, String recipeId2, ItemLike icon) {
        this.recipeTab(tabId, title, BookImbuingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc(recipeId))
                .withRecipeId2(PrincipiaMagica.loc(recipeId2)), icon);
    }

    /**
     * Adds a tab opening the drying recipe with the given id on a native drying page. The title is the output's
     * name, the icon the output item.
     */
    protected void dryingTab(String tabId, String title, String recipeId, ItemLike icon) {
        this.recipeTab(tabId, title, BookDryingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc(recipeId)), icon);
    }

    /**
     * Adds a tab opening the crystallisation recipe with the given id on a native crystallisation page. The title is
     * the output's name, the icon the output item.
     */
    protected void crystallisationTab(String tabId, String title, String recipeId, ItemLike icon) {
        this.recipeTab(tabId, title, BookCrystallisationRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc(recipeId)), icon);
    }

    /**
     * Adds a tab opening up to three recipes of arbitrary types on one mixed page, e.g. a crafting recipe and its smelting
     * recipe together. The first three given recipe ids are shown, in order.
     */
    protected void recipesTab(String tabId, String title, ItemLike icon, String... recipeIds) {
        var page = BookMultiRecipePageModel.create();
        if (recipeIds.length > 0) {
            page.withRecipeId1(PrincipiaMagica.loc(recipeIds[0]));
        }
        if (recipeIds.length > 1) {
            page.withRecipeId2(PrincipiaMagica.loc(recipeIds[1]));
        }
        if (recipeIds.length > 2) {
            page.withRecipeId3(PrincipiaMagica.loc(recipeIds[2]));
        }
        this.recipeTab(tabId, title, page, icon);
    }

    /**
     * Adds a tab opening what the item with the given id dissolves into in the Libation Slab, on a native libation
     * page. The title is the item's name, the icon the item itself.
     */
    protected void libationTab(String tabId, String title, String itemId, ItemLike icon) {
        // Offering items are mostly vanilla items, so a full namespaced id (e.g. minecraft:sand) is parsed as is;
        // a bare path is a mod item id.
        Identifier id = itemId.contains(":") ? Identifier.parse(itemId) : PrincipiaMagica.loc(itemId);
        this.recipeTab(tabId, title, BookLibationRecipePageModel.create()
                .withRecipeId1(id), icon);
    }

    /**
     * Icon from a concept texture in {@code textures/gui/book/icon/<name>.png}.
     */
    protected BookIconModel texIcon(String name) {
        return BookIconModel.create(this.modLoc("textures/gui/book/icon/" + name + ".png"));
    }

    /**
     * Placeholder icon from {@code textures/principle/<name>.png}, for planned features.
     */
    protected BookIconModel ptexIcon(String name) {
        return BookIconModel.create(this.modLoc("textures/principle/" + name + ".png"));
    }

}
