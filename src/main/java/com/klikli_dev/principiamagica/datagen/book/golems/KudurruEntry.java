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

public class KudurruEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "kudurru";

    public KudurruEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe",
                "This is the boundary of the field. Whoever moves this stone, whoever says \"the field is not bounded\", may the gods of the land curse him, may his name be torn out.");

        this.notebookPage("notebook",
                "The old landholders carved their boundaries in stone and cursed whoever moved them. My golem needs only the marks. Carved corners tell it where its field begins and ends. How high it reaches is up to its job, unless I lift a corner myself.");

        this.page("select", () -> BookTextPageModel.create()
                .withTitle(this.context().pageTitle())
                .withText(this.context().pageText()));
        this.pageTitle("Selecting a Golem");
        this.pageText("""
                Right-click your golem with the stylus to select it. Right-click it again to deselect it. Only the selected golem shows its boundaries while you hold the stylus.
                """
        );

        this.page("carve", () -> BookTextPageModel.create()
                .withTitle(this.context().pageTitle())
                .withText(this.context().pageText()));
        this.pageTitle("Setting the Boundary");
        this.pageText("""
                Right-click a block with the stylus to set the first corner of a boundary. Right-click a second block to set the opposite corner. Together the two corners mark a rectangle no wider or deeper than 64 blocks. Boundaries may overlap, but no two corners may sit on the same block, so the stylus refuses a corner on a block that another corner already uses.
                """
        );

        this.page("raise", () -> BookTextPageModel.create()
                .withTitle(this.context().pageTitle())
                .withText(this.context().pageText()));
        this.pageTitle("Moving a Corner");
        this.pageText("""
                Crouch and scroll over a corner with the stylus to raise or lower its whole face: every corner at that height moves together, and the boundary stays a box, up to 64 blocks of height. The golem works the whole box, reaching as far as its axiom allows. To move a corner sideways, right-click it to pick it up, then right-click the block it should go to. While a corner is in hand, crouch and scroll to raise or lower it instead. Right-click the air to cancel the move and restore the boundary as it was. If the golem is out of reach, right-click the air only asks you to move closer, so crouch and right-click the air to discard the moved area, which loses it. While a corner is in hand, the stylus cannot pick up your golem.
                """
        );

        this.page("erase", () -> BookTextPageModel.create()
                .withTitle(this.context().pageTitle())
                .withText(this.context().pageText()));
        this.pageTitle("Erasing a Boundary");
        this.pageText("""
                Crouch and right-click one of a boundary's corners, or its box, with the stylus to erase that boundary, and the field it belonged to is gone. You can do this from a distance: aim at a corner or box and it highlights, then crouch and right-click to erase. A crouch-click on any other block does nothing.
                """
        );

        this.page("link", () -> BookTextPageModel.create()
                .withTitle(this.context().pageTitle())
                .withText(this.context().pageText()));
        this.pageTitle("Linking Containers");
        this.pageText("""
                With your golem selected, right-click a chest with the stylus to link it. Each further right-click changes the link: supply, then deposit, then both, then unlinked again. A supply chest gives the golem what its job needs, such as seeds, saplings and bone meal. A deposit chest takes what the job gathers. Crouch and right-click a linked chest to remove its link at once, and the boundary around it stays as it is.
                """
        );

        this.page("link_auto", () -> BookTextPageModel.create()
                .withTitle(this.context().pageTitle())
                .withText(this.context().pageText()));
        this.pageTitle("Linked by Default");
        this.pageText("""
                A golem given an axiom with no boundary of its own takes the chests touching it as both supply and deposit, so a golem placed beside its field and a chest works right away.
                """
        );

        this.notebookPage("link_notebook",
                "A chest is only a chest until the golem knows what to do with it. Let it fetch from one, and let it fill another. I do not need to touch either myself.");
    }

    @Override
    protected String entryName() {
        return "Kudurru";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(this.modLoc("textures/gui/book/icon/kudurru.png"));
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
