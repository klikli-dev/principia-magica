// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.firstprinciples;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.ModonomiconProviderBase;
import com.klikli_dev.modonomicon.api.datagen.book.BookCategoryModel;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class FirstPrinciplesCategoryProvider extends CategoryProvider {

    public static final String CATEGORY_ID = "first_principles";

    public FirstPrinciplesCategoryProvider(ModonomiconProviderBase parent) {
        super(parent);
    }

    @Override
    protected BookCategoryModel additionalSetup(BookCategoryModel category) {
        // The node screen background is not part of the book theme, so it is set here.
        return super.additionalSetup(category)
                .withBackground(this.modLoc("textures/gui/sprites/modonomicon/themes/clay/background.png"))
                .withBackgroundSize(140, 140)
                // The basics come first, before any other category
                .withSortNumber(0);
    }

    /*
     * Layout in the Thaumaturge style: principia is the root, the spine runs east through ka and the principles, and the theory
     * branches fan out from the principles. The stylus is a first step to the west. The two gates sit below the spine, like the
     * unlock nodes under the first steps in Thaumaturge. Entries sit on an even grid, two units apart, so no two entries touch.
     * Coordinates are (x, y) with y growing downwards.
     *
     *            x=-2        x=0         x=2                 x=4          x=6
     *   y=-2                                                              sight
     *   y=0      the_stylus  principia   ka                  principles   settling
     *   y=2                                discovering_libation scribes_desk  discovering_golems
     *
     * Every parent line is a single straight or diagonal step, and no line passes through another entry.
     */
    @Override
    protected void generateEntries() {
        var principiaEntry = this.add(new PrincipiaEntry(this).generate());
        this.layout().entry(principiaEntry).at(0, 0);

        var stylusEntry = this.add(new StylusEntry(this).generate());
        this.layout().entry(stylusEntry).at(-2, 0);
        stylusEntry.withParent(principiaEntry);

        var kaEntry = this.add(new KaEntry(this).generate());
        this.layout().entry(kaEntry).at(2, 0);
        kaEntry.withParent(principiaEntry);

        var discoveringLibationEntry = this.add(new DiscoveringLibationEntry(this).generate());
        this.layout().entry(discoveringLibationEntry).at(2, 2);
        discoveringLibationEntry.withParent(kaEntry);

        var principlesEntry = this.add(new PrinciplesEntry(this).generate());
        this.layout().entry(principlesEntry).at(4, 0);
        principlesEntry.withParent(kaEntry);

        var sightEntry = this.add(new SightEntry(this).generate());
        this.layout().entry(sightEntry).at(6, -2);
        sightEntry.withParent(principlesEntry);

        var settlingEntry = this.add(new SettlingEntry(this).generate());
        this.layout().entry(settlingEntry).at(6, 0);
        settlingEntry.withParent(principlesEntry);

        // The desk is for the seshta papyruses the books hand out, so it follows discovering the libation.
        var scribesDeskEntry = this.add(new ScribesDeskEntry(this).generate());
        this.layout().entry(scribesDeskEntry).at(4, 2);
        scribesDeskEntry.withParent(discoveringLibationEntry);

        var discoveringGolemsEntry = this.add(new DiscoveringGolemsEntry(this).generate());
        this.layout().entry(discoveringGolemsEntry).at(6, 2);
        discoveringGolemsEntry.withParent(principlesEntry);
    }

    @Override
    protected String categoryName() {
        return "First Principles";
    }

    @Override
    protected BookIconModel categoryIcon() {
        return BookIconModel.create(ItemRegistry.PRINCIPIA.get());
    }

    @Override
    public String categoryId() {
        return CATEGORY_ID;
    }
}
