// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.golems;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.api.datagen.book.page.BookTextPageModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.datagen.research.PrincipiaResearch;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class PurposeEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "purpose";

    public PurposeEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe",
                "Let him bear the toil of the gods. Let him bear the basket.");

        this.page("giving", () -> BookTextPageModel.create()
                .withTitle(this.context().pageTitle())
                .withText(this.context().pageText()));
        this.pageTitle("Giving an Axiom");
        this.pageText("""
                Hold a dried axiom and right-click your golem. The axiom is set into the clay and used up. A golem that holds an axiom is no longer purposeless: it sets to work at once.
                """
        );

        this.stage("purpose", s -> s
                .fact(PrincipiaResearch.GOLEM_GIVEN_AXIOM)
                .title("A law given")
                .icon(ItemRegistry.AXIOM_OF_HARVEST.get()));

        this.notebookPage("notebook",
                "I pressed the axiom against its chest and the clay took it like a mouth. It went to the field at once. It has not looked at me since.");

        this.page("modes", () -> BookTextPageModel.create()
                .withTitle(this.context().pageTitle())
                .withText(this.context().pageText()));
        this.pageTitle("Work, Follow, Stay");
        this.pageText("""
                **Work** makes the golem do its job inside its work area.
                \\
                \\
                **Follow** makes it walk after you.
                \\
                \\
                **Stay** keeps it in place. A golem without an axiom has no job, so Work acts as Stay, and it can only follow or stay.
                """
        );

        this.page("screen", () -> BookTextPageModel.create()
                .withTitle(this.context().pageTitle())
                .withText(this.context().pageText()));
        this.pageTitle("The Golem Screen");
        this.pageText("""
                Right-click your golem with an empty hand to open its screen. There you set its mode, its work area and its links to containers.
                """
        );

        this.page("removing", () -> BookTextPageModel.create()
                .withTitle(this.context().pageTitle())
                .withText(this.context().pageText()));
        this.pageTitle("Taking an Axiom Back");
        this.pageText("""
                Shift-right-click your golem with an empty hand, or remove the axiom in its screen. The axiom returns to your hands and the job is gone. The golem stays where it is, in Stay mode, until you set it to follow you again.
                """
        );

        this.page("work_area", () -> BookTextPageModel.create()
                .withTitle(this.context().pageTitle())
                .withText(this.context().pageText()));
        this.pageTitle("The Default Work Area");
        this.pageText("""
                Without a work area of its own, a golem given an axiom gets a field of nine by nine blocks, centred on the spot where it stands, on the ground beneath it. Its job works the blocks above that ground, as far up as the job reaches. Chests touching the golem are linked to it as both supply and deposit.
                \\
                \\
                A work area you have already set up is kept.
                """
        );
    }

    @Override
    protected String entryName() {
        return "Purpose";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(this.modLoc("textures/gui/book/icon/purpose.png"));
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
