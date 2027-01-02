// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.casting;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.ModonomiconProviderBase;
import com.klikli_dev.modonomicon.api.datagen.book.BookCategoryModel;
import com.klikli_dev.modonomicon.api.datagen.book.BookEntryParentModel;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class CastingCategoryProvider extends CategoryProvider {

    public static final String CATEGORY_ID = "casting";

    public CastingCategoryProvider(ModonomiconProviderBase parent) {
        super(parent);
    }

    @Override
    protected BookCategoryModel additionalSetup(BookCategoryModel category) {
        return super.additionalSetup(category)
                .withBackground(this.modLoc("textures/gui/sprites/modonomicon/themes/clay/background.png"))
                .withBackgroundSize(140, 140)
                .withSortNumber(6)
                .withCondition(this.entryStageCompleted("first_principles/the_stylus", "wedge"));
    }

    /*
     * Compact layout on a two-unit grid, centred around the root so the whole category fits the initial view:
     *
     *               x=-4          x=-3          x=-2          x=-1          x=0           x=1           x=2           x=3           x=4
     * y=-2                            stylus_light  stylus_shafts stylus_collets stylus_grips
     * y=0                                                         casting_stylus              lens_pouch
     * y=2           cleaving      searing                        lenses         illumination  verdure
     * y=3                         travel_anchor passage          warding        mending
     *
     * More precisely, spacing two grid units apart horizontally:
     *   y=-2: stylus_light(-3), stylus_shafts(-1), stylus_collets(1), stylus_grips(3)
     *   y=0:  casting_stylus(0), lens_pouch(2)
     *   y=2:  cleaving(-4), searing(-2), lenses(0), illumination(2), verdure(4)   (Tier 1 lenses around lenses)
     *   y=3:  travel_anchor(-3), passage(-1), warding(1), mending(3)              (Tier 2 row, offset to clear the Tier 1
     *                                                                              icons, anchor next to passage)
     *
     * Entries that contain a Meridian-made part, lens or block link to the Meridian Dais without a line. Their
     * explicit condition combines that entry's normal hierarchy gate with the Meridian category's khemia/brass stage,
     * because an explicit condition replaces the automatic hierarchy gate.
     */
    @Override
    protected void generateEntries() {
        var castingStylus = this.add(new CastingStylusEntry(this).generate());
        this.layout().entry(castingStylus).at(0, 0);
        castingStylus.withParent(BookEntryParentModel.createWithoutLine(this.modLoc("first_principles/the_stylus")));

        var stylusLight = this.add(new StylusLightEntry(this).generate());
        this.layout().entry(stylusLight).at(-3, -2);
        stylusLight.withParent(castingStylus);

        var stylusShafts = this.add(new StylusShaftsEntry(this).generate());
        this.layout().entry(stylusShafts).at(-1, -2);
        stylusShafts.withParent(castingStylus)
                .withParent(BookEntryParentModel.createWithoutLine(this.modLoc("meridian/meridian_dais")));
        stylusShafts.withCondition(this.condition().and(
                this.entryStageCompleted("casting/casting_stylus", "stylus"),
                this.entryStageCompleted("khemia/brass", "brass")));

        var stylusCollets = this.add(new StylusColletsEntry(this).generate());
        this.layout().entry(stylusCollets).at(1, -2);
        stylusCollets.withParent(castingStylus)
                .withParent(BookEntryParentModel.createWithoutLine(this.modLoc("meridian/meridian_dais")));
        stylusCollets.withCondition(this.condition().and(
                this.entryStageCompleted("casting/casting_stylus", "stylus"),
                this.entryStageCompleted("khemia/brass", "brass")));

        var stylusGrips = this.add(new StylusGripsEntry(this).generate());
        this.layout().entry(stylusGrips).at(3, -2);
        stylusGrips.withParent(castingStylus)
                .withParent(BookEntryParentModel.createWithoutLine(this.modLoc("meridian/meridian_dais")));
        stylusGrips.withCondition(this.condition().and(
                this.entryStageCompleted("casting/casting_stylus", "stylus"),
                this.entryStageCompleted("khemia/brass", "brass")));

        var lenses = this.add(new LensesEntry(this).generate());
        this.layout().entry(lenses).at(0, 2);
        lenses.withParent(castingStylus);

        var lensPouch = this.add(new LensPouchEntry(this).generate());
        this.layout().entry(lensPouch).at(2, 0);
        lensPouch.withParent(lenses);

        var cleaving = this.add(new LensOfCleavingEntry(this).generate());
        this.layout().entry(cleaving).at(-4, 2);
        cleaving.withParent(lenses);

        var searing = this.add(new LensOfSearingEntry(this).generate());
        this.layout().entry(searing).at(-2, 2);
        searing.withParent(lenses);

        var illumination = this.add(new LensOfIlluminationEntry(this).generate());
        this.layout().entry(illumination).at(2, 2);
        illumination.withParent(lenses);

        var verdure = this.add(new LensOfVerdureEntry(this).generate());
        this.layout().entry(verdure).at(4, 2);
        verdure.withParent(lenses);

        var passage = this.add(new LensOfPassageEntry(this).generate());
        this.layout().entry(passage).at(-1, 3);
        passage.withParent(lenses)
                .withParent(BookEntryParentModel.createWithoutLine(this.modLoc("meridian/meridian_dais")));
        passage.withCondition(this.condition().and(
                this.research().entryViewedOnce(lenses),
                this.entryStageCompleted("khemia/brass", "brass")));

        var warding = this.add(new LensOfWardingEntry(this).generate());
        this.layout().entry(warding).at(1, 3);
        warding.withParent(lenses)
                .withParent(BookEntryParentModel.createWithoutLine(this.modLoc("meridian/meridian_dais")));
        warding.withCondition(this.condition().and(
                this.research().entryViewedOnce(lenses),
                this.entryStageCompleted("khemia/brass", "brass")));

        var mending = this.add(new LensOfMendingEntry(this).generate());
        this.layout().entry(mending).at(3, 3);
        mending.withParent(lenses)
                .withParent(BookEntryParentModel.createWithoutLine(this.modLoc("meridian/meridian_dais")));
        mending.withCondition(this.condition().and(
                this.research().entryViewedOnce(lenses),
                this.entryStageCompleted("khemia/brass", "brass")));

        var travelAnchor = this.add(new TravelAnchorEntry(this).generate());
        this.layout().entry(travelAnchor).at(-3, 3);
        travelAnchor.withParent(passage)
                .withParent(BookEntryParentModel.createWithoutLine(this.modLoc("meridian/meridian_dais")));
        travelAnchor.withCondition(this.condition().and(
                this.research().entryViewedOnce(passage),
                this.entryStageCompleted("khemia/brass", "brass")));
    }

    @Override
    protected String categoryName() {
        return "Casting";
    }

    @Override
    protected BookIconModel categoryIcon() {
        return BookIconModel.create(ItemRegistry.CASTING_STYLUS.get());
    }

    @Override
    public String categoryId() {
        return CATEGORY_ID;
    }
}
