// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.meridian;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.ModonomiconProviderBase;
import com.klikli_dev.modonomicon.api.datagen.book.BookCategoryModel;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class MeridianCategoryProvider extends CategoryProvider {

    public static final String CATEGORY_ID = "meridian";

    public MeridianCategoryProvider(ModonomiconProviderBase parent) {
        super(parent);
    }

    @Override
    protected BookCategoryModel additionalSetup(BookCategoryModel category) {
        return super.additionalSetup(category)
                .withBackground(this.modLoc("textures/gui/sprites/modonomicon/themes/clay/background.png"))
                .withBackgroundSize(140, 140)
                .withSortNumber(5)
                .withCondition(this.entryStageCompleted("khemia/brass", "brass"));
    }

    /*
     * Layout on an even grid:
     *
            x=-2                    x=0                     x=2                 x=4
y=-2        celestial_optics                                chain_routing       splitter_prism
y=0                                 meridian_dais
y=2         solar_and_lunar_works   maat_and_isfet
     */
    @Override
    protected void generateEntries() {
        var meridianDais = this.add(new MeridianDaisEntry(this).generate());
        this.layout().entry(meridianDais).at(0, 0);

        var celestialOptics = this.add(new CelestialOpticsEntry(this).generate());
        this.layout().entry(celestialOptics).at(-2, -2);
        celestialOptics.withParent(meridianDais);

        var chainRouting = this.add(new ChainRoutingEntry(this).generate());
        this.layout().entry(chainRouting).at(2, -2);
        chainRouting.withParent(meridianDais);

        var splitterPrism = this.add(new SplitterPrismEntry(this).generate());
        this.layout().entry(splitterPrism).at(4, -2);
        splitterPrism.withParent(chainRouting);

        var maatAndIsfet = this.add(new MaatAndIsfetEntry(this).generate());
        this.layout().entry(maatAndIsfet).at(0, 2);
        maatAndIsfet.withParent(meridianDais);

        var solarAndLunarWorks = this.add(new SolarAndLunarWorksEntry(this).generate());
        this.layout().entry(solarAndLunarWorks).at(-2, 2);
        solarAndLunarWorks.withParent(meridianDais);

        var electrumAperture = this.add(new ElectrumApertureEntry(this).generate());
        this.layout().entry(electrumAperture).at(2, 2);
        electrumAperture.withParent(meridianDais);

        var electrumSanctuary = this.add(new ElectrumSanctuaryEntry(this).generate());
        this.layout().entry(electrumSanctuary).at(4, 2);
        electrumSanctuary.withParent(electrumAperture);

        var greatWorkRites = this.add(new GreatWorkRitesEntry(this).generate());
        this.layout().entry(greatWorkRites).at(2, 4);
        greatWorkRites.withParent(electrumAperture);

        var stackRites = this.add(new StackRitesEntry(this).generate());
        this.layout().entry(stackRites).at(4, 4);
        stackRites.withParent(electrumSanctuary);
    }

    @Override
    protected String categoryName() {
        return "Meridian";
    }

    @Override
    protected BookIconModel categoryIcon() {
        return BookIconModel.create(ItemRegistry.MERIDIAN_DAIS.get());
    }

    @Override
    public String categoryId() {
        return CATEGORY_ID;
    }
}
