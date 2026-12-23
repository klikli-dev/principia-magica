// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.firstprinciples;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.ModonomiconProviderBase;
import com.klikli_dev.modonomicon.api.datagen.book.BookCategoryModel;
import com.klikli_dev.modonomicon.api.datagen.book.BookEntryParentModel;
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
                .withSortNumber(0);
    }

    /*
     * Layout per the book spec. Coordinates are (x, y) with y growing downwards; entries sit on an even grid, two units apart.
     *
            x=-2          x=0          x=2                  x=4                    x=6
y=-4                                   discovering_scribing discovering_excavation
y=-2                                                        sight                  kohl_seeking
y=0                       principia    ka                   principles             settling
y=2         the_stylus                 discovering_libation
y=4                       disc_golems  discovering_works
     */
    @Override
    protected void generateEntries() {
        var principia = this.add(new PrincipiaEntry(this).generate());
        this.layout().entry(principia).at(0, 0);

        var stylusEntry = this.add(new StylusEntry(this).generate());
        this.layout().entry(stylusEntry).at(-2, 2);
        stylusEntry.withParent(principia);

        var ka = this.add(new KaEntry(this).generate());
        this.layout().entry(ka).at(2, 0);
        ka.withParent(principia);

        var principles = this.add(new PrinciplesEntry(this).generate());
        this.layout().entry(principles).at(4, 0);
        principles.withParent(ka);

        var settling = this.add(new SettlingEntry(this).generate());
        this.layout().entry(settling).at(6, 0);
        settling.withParent(principles);

        var sight = this.add(new SightEntry(this).generate());
        this.layout().entry(sight).at(4, -2);
        sight.withParent(principles);

        var kohlSeeking = this.add(new KohlSeekingEntry(this).generate());
        this.layout().entry(kohlSeeking).at(6, -2);
        kohlSeeking.withParent(sight);

        var discoveringScribing = this.add(new DiscoveringScribingEntry(this).generate());
        this.layout().entry(discoveringScribing).at(2, -4);
        discoveringScribing.withParent(sight).withParent(BookEntryParentModel.createWithoutLine(this.modLoc("khemia/clay_phial")));

        var discoveringExcavation = this.add(new DiscoveringExcavationEntry(this).generate());
        this.layout().entry(discoveringExcavation).at(4, -4);
        discoveringExcavation.withParent(sight).withParent(discoveringScribing).withParent(BookEntryParentModel.createWithoutLine(this.modLoc("khemia/drying_slab")));

        var discoveringLibation = this.add(new DiscoveringLibationEntry(this).generate());
        this.layout().entry(discoveringLibation).at(2, 2);
        discoveringLibation.withParent(ka);

        var discoveringGolems = this.add(new DiscoveringGolemsEntry(this).generate());
        this.layout().entry(discoveringGolems).at(0, 4);
        discoveringGolems.withParent(discoveringLibation).withParent(BookEntryParentModel.createWithoutLine(this.modLoc("khemia/imbuing_trough")));

        var discoveringWorks = this.add(new DiscoveringWorksEntry(this).generate());
        this.layout().entry(discoveringWorks).at(2, 4);
        discoveringWorks.withParent(discoveringLibation).withParent(BookEntryParentModel.createWithoutLine(this.modLoc("khemia/imbuing_trough")));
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
