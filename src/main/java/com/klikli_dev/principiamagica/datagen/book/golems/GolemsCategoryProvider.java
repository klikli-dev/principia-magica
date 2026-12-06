// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.golems;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.ModonomiconProviderBase;
import com.klikli_dev.modonomicon.api.datagen.book.BookCategoryModel;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class GolemsCategoryProvider extends CategoryProvider {

    public static final String CATEGORY_ID = "golems";

    public GolemsCategoryProvider(ModonomiconProviderBase parent) {
        super(parent);
    }

    @Override
    protected BookCategoryModel additionalSetup(BookCategoryModel category) {
        // The node screen background is not part of the book theme, so it is set here.
        return super.additionalSetup(category)
                .withBackground(this.modLoc("textures/gui/sprites/modonomicon/themes/clay/background.png"))
                .withBackgroundSize(140, 140)
                // Sorted after First Principles and Libation
                .withSortNumber(2);
    }

    /*
     * Layout in the Thaumaturge style: the quickened clay is the root. The axioms are a hub on the spine east of it, with three
     * children fanning out: axiom_of_harvest north-east, axiom_of_felling south-east, and the east slot reserved for a future
     * axiom_of_gathering. The body, purpose, kudurru and imprint tablet run south from the root as a second branch. Entries sit
     * on an even grid, two units apart, so no two entries touch. Coordinates are (x, y) with y growing downwards.
     *
     *            x=0              x=2             x=4            x=6
     *   y=-2                                                     axiom_of_harvest
     *   y=0      quickened_clay   axiom_tablet    axioms         (reserved)
     *   y=2      the_body         purpose                        axiom_of_felling
     *   y=4      imprint_tablet   kudurru
     *
     * Every parent line is a single straight or diagonal step, and no line passes through another entry.
     */
    @Override
    protected void generateEntries() {
        var quickenedClayEntry = this.add(new QuickenedClayEntry(this).generate());
        this.layout().entry(quickenedClayEntry).at(0, 0);

        var axiomTabletEntry = this.add(new AxiomTabletEntry(this).generate());
        this.layout().entry(axiomTabletEntry).at(2, 0);
        axiomTabletEntry.withParent(quickenedClayEntry);

        var axiomEntry = this.add(new AxiomEntry(this).generate());
        this.layout().entry(axiomEntry).at(4, 0);
        axiomEntry.withParent(axiomTabletEntry);

        var axiomOfHarvestEntry = this.add(new AxiomOfHarvestEntry(this).generate());
        this.layout().entry(axiomOfHarvestEntry).at(6, -2);
        axiomOfHarvestEntry.withParent(axiomEntry);

        var axiomOfFellingEntry = this.add(new AxiomOfFellingEntry(this).generate());
        this.layout().entry(axiomOfFellingEntry).at(6, 2);
        axiomOfFellingEntry.withParent(axiomEntry);

        var theBodyEntry = this.add(new TheBodyEntry(this).generate());
        this.layout().entry(theBodyEntry).at(0, 2);
        theBodyEntry.withParent(quickenedClayEntry);

        var purposeEntry = this.add(new PurposeEntry(this).generate());
        this.layout().entry(purposeEntry).at(2, 2);
        purposeEntry.withParent(theBodyEntry);

        var kudurruEntry = this.add(new KudurruEntry(this).generate());
        this.layout().entry(kudurruEntry).at(2, 4);
        kudurruEntry.withParent(purposeEntry);

        var imprintTabletEntry = this.add(new ImprintTabletEntry(this).generate());
        this.layout().entry(imprintTabletEntry).at(0, 4);
        imprintTabletEntry.withParent(kudurruEntry);
    }

    @Override
    protected String categoryName() {
        return "Golems";
    }

    @Override
    protected BookIconModel categoryIcon() {
        return BookIconModel.create(ItemRegistry.GOLEM.get());
    }

    @Override
    public String categoryId() {
        return CATEGORY_ID;
    }
}
