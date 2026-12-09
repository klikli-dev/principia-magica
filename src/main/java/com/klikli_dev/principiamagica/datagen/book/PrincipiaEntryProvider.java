// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryProvider;
import com.klikli_dev.modonomicon.api.datagen.book.BookEntryTabModel;
import com.klikli_dev.modonomicon.api.datagen.book.page.BookPageModel;
import com.klikli_dev.modonomicon.api.datagen.book.page.BookTextPageModel;
import com.klikli_dev.modonomicon.api.datagen.research.ResearchFactRef;
import com.klikli_dev.principiamagica.datagen.seshta.SeshtaPapyrus;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

/**
 * Base for entries of the Principia book. Every entry consists of a notebook passage (the player's own observations)
 * and a scribe passage (translated tablet text, rendered in italics).
 */
public abstract class PrincipiaEntryProvider extends EntryProvider {

    public static final String NOTEBOOK_TITLE = "Notebook";
    public static final String SCRIBE_TITLE = "Scribe";

    public PrincipiaEntryProvider(CategoryProvider parent) {
        super(parent);
    }

    /**
     * Adds a notebook page with the given id and text.
     */
    protected void notebookPage(String pageId, String text) {
        this.textPage(pageId, NOTEBOOK_TITLE, text);
    }

    /**
     * Adds a scribe page with the given id and text. The text is rendered in italics.
     */
    protected void scribePage(String pageId, String text) {
        this.textPage(pageId, SCRIBE_TITLE, "*" + text + "*");
    }

    private void textPage(String pageId, String title, String text) {
        this.page(pageId, () -> BookTextPageModel.create()
                .withTitle(this.context().pageTitle())
                .withText(this.context().pageText()));
        this.pageTitle(title);
        this.pageText(text);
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
     * Adds a tab for the entry that opens the given recipe page over the book, on the right edge.
     * The tab icon is derived from the recipe output.
     */
    protected void recipeTab(String tabId, String title, BookPageModel<?> page) {
        this.tab(tabId, () -> BookEntryTabModel.create()
                .withPage(page)
                .withTitle(this.tabTitleKey())
        );
        this.tabTitle(title);
    }
}
