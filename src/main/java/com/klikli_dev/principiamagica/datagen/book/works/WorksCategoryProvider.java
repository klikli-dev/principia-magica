// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.works;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.ModonomiconProviderBase;
import com.klikli_dev.modonomicon.api.datagen.book.BookCategoryModel;
import com.klikli_dev.modonomicon.api.datagen.book.BookEntryParentModel;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;

public class WorksCategoryProvider extends CategoryProvider {

    public static final String CATEGORY_ID = "works";

    public WorksCategoryProvider(ModonomiconProviderBase parent) {
        super(parent);
    }

    @Override
    protected BookCategoryModel additionalSetup(BookCategoryModel category) {
        // The node screen background is not part of the book theme, so it is set here.
        return super.additionalSetup(category)
                .withBackground(this.modLoc("textures/gui/sprites/modonomicon/themes/clay/background.png"))
                .withBackgroundSize(140, 140)
                .withSortNumber(2)
                .withCondition(this.entryStageCompleted("first_principles/discovering_works", "work"));
    }

    /*
     * Layout per the book spec. Coordinates are (x, y) with y growing downwards; entries sit on an even grid, two units apart.
     *
            x=-4              x=-2            x=0               x=2             x=4
y=-2        kohl_variants    kohl_makeup     black_earth       glazed_lamp     incense
y=0                                    imbuement
y=2         sandals          shard_tools(planned)              seep_jar
y=4                                    unguent_salve
     */
    @Override
    protected void generateEntries() {
        var imbuement = this.add(new ImbuementEntry(this).generate());
        this.layout().entry(imbuement).at(0, 0);

        var kohlMakeup = this.add(new KohlMakeupEntry(this).generate());
        this.layout().entry(kohlMakeup).at(-2, -2);
        kohlMakeup.withParent(imbuement).withParent(BookEntryParentModel.createWithoutLine(this.modLoc("first_principles/sight")));

        var kohlVariants = this.add(new KohlVariantsEntry(this).generate());
        this.layout().entry(kohlVariants).at(-4, -2);
        kohlVariants.withParent(kohlMakeup);

        var blackEarth = this.add(new BlackEarthEntry(this).generate());
        this.layout().entry(blackEarth).at(0, -2);
        blackEarth.withParent(imbuement).withParent(BookEntryParentModel.createWithoutLine(this.modLoc("khemia/wabet_basin")));

        var glazedLamp = this.add(new GlazedLampEntry(this).generate());
        this.layout().entry(glazedLamp).at(2, -2);
        glazedLamp.withParent(imbuement).withParent(BookEntryParentModel.createWithoutLine(this.modLoc("khemia/wabet_basin")));

        var incense = this.add(new IncenseEntry(this).generate());
        this.layout().entry(incense).at(4, -2);
        incense.withParent(glazedLamp);

        var seepJar = this.add(new SeepJarEntry(this).generate());
        this.layout().entry(seepJar).at(2, 2);
        seepJar.withParent(imbuement);
        // An explicit condition replaces the generated hierarchy research, so both gates are combined here: the
        // hierarchy gate is imbuement viewed once (imbuement has no research of its own), the extra gate is the
        // separation entry's vessel stage (storage jars must be known).
        seepJar.withCondition(this.condition().and(
                this.research().entryViewedOnce(imbuement),
                this.entryStageCompleted("khemia/separation", "vessel")));

        var shardTools = this.add(new ShardToolsEntry(this).generate());
        this.layout().entry(shardTools).at(-2, 2);
        shardTools.withParent(imbuement);

        var sandals = this.add(new SandalsEntry(this).generate());
        this.layout().entry(sandals).at(-4, 2);
        sandals.withParent(shardTools);

        var unguentSalve = this.add(new UnguentSalveEntry(this).generate());
        this.layout().entry(unguentSalve).at(0, 4);
        unguentSalve.withParent(imbuement);
    }

    @Override
    protected String categoryName() {
        return "Imbued Works";
    }

    @Override
    protected BookIconModel categoryIcon() {
        return BookIconModel.create(this.modLoc("textures/gui/book/icon/imbuement.png"));
    }

    @Override
    public String categoryId() {
        return CATEGORY_ID;
    }
}
