// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.lostknowledge;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.ModonomiconProviderBase;
import com.klikli_dev.modonomicon.api.datagen.book.BookCategoryModel;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.api.datagen.book.condition.BookOrConditionModel;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class LostKnowledgeCategoryProvider extends CategoryProvider {

    public static final String CATEGORY_ID = "lost_knowledge";

    public LostKnowledgeCategoryProvider(ModonomiconProviderBase parent) {
        super(parent);
    }

    @Override
    protected BookCategoryModel additionalSetup(BookCategoryModel category) {
        // The node screen background is not part of the book theme, so it is set here. The category opens when either
        // discovery is completed; each sub-tree root additionally requires its own discovery, see generateEntries.
        return super.additionalSetup(category)
                .withBackground(this.modLoc("textures/gui/sprites/modonomicon/themes/clay/background.png"))
                .withBackgroundSize(140, 140)
                .withSortNumber(4)
                .withCondition(BookOrConditionModel.create().withChildren(
                        PrincipiaEntryProvider.stageCompletedCondition("first_principles/discovering_scribing", "desk"),
                        PrincipiaEntryProvider.stageCompletedCondition("first_principles/discovering_excavation", "relic")));
    }

    /*
     * Layout per the book spec. Coordinates are (x, y) with y growing downwards; entries sit on an even grid, two units apart.
     * The category holds the scribing sub-tree (bottom, rooted at scribes_desk) and the excavation sub-tree (top, rooted
     * at excavation_sites) as fully separate trees with no links between them. Each root carries its own discovery stage as an entry
     * condition, so a root stays locked until its discovery is done even though the category is already visible; its
     * children then unlock by entry hierarchy research as usual.
     *
             x=-2               x=0                x=2                  x=4
y=-8                         glints             teaching_ostracon
y=-6        seeking_scarab   excavation_sites   encrusted_relic      seshta_tablets
y=-4                         scribes_brush      cylinder_seals       formula_ostracon
y=0                          marks              fits
y=2         scribes_desk     seshta             revealing            hint_table(planned)
     */
    @Override
    protected void generateEntries() {
        var scribesDesk = this.add(new ScribesDeskEntry(this).generate());
        this.layout().entry(scribesDesk).at(-2, 2);
        scribesDesk.withCondition(PrincipiaEntryProvider.stageCompletedCondition("first_principles/discovering_scribing", "desk"));

        var seshta = this.add(new SeshtaEntry(this).generate());
        this.layout().entry(seshta).at(0, 2);
        seshta.withParent(scribesDesk);

        var marks = this.add(new MarksEntry(this).generate());
        this.layout().entry(marks).at(0, 0);
        marks.withParent(seshta);

        var fits = this.add(new FitsEntry(this).generate());
        this.layout().entry(fits).at(2, 0);
        fits.withParent(marks);

        var revealing = this.add(new RevealingEntry(this).generate());
        this.layout().entry(revealing).at(2, 2);
        revealing.withParent(seshta).withParent(fits);

        var hintTable = this.add(new HintTableEntry(this).generate());
        this.layout().entry(hintTable).at(4, 2);
        hintTable.withParent(revealing);

        var excavationSites = this.add(new ExcavationSitesEntry(this).generate());
        this.layout().entry(excavationSites).at(0, -6);
        excavationSites.withCondition(PrincipiaEntryProvider.stageCompletedCondition("first_principles/discovering_excavation", "relic"));

        var glints = this.add(new GlintsEntry(this).generate());
        this.layout().entry(glints).at(0, -8);
        glints.withParent(excavationSites).withParent(PrincipiaEntryProvider.crossParent("first_principles/sight"));

        var seekingScarab = this.add(new SeekingScarabEntry(this).generate());
        this.layout().entry(seekingScarab).at(-2, -6);
        seekingScarab.withParent(excavationSites).withParent(PrincipiaEntryProvider.crossParent("khemia/natron"));

        var scribesBrush = this.add(new ScribesBrushEntry(this).generate());
        this.layout().entry(scribesBrush).at(0, -4);
        scribesBrush.withParent(excavationSites).withParent(PrincipiaEntryProvider.crossParent("khemia/brass"));

        var encrustedRelic = this.add(new EncrustedRelicEntry(this).generate());
        this.layout().entry(encrustedRelic).at(2, -6);
        encrustedRelic.withParent(excavationSites).withParent(PrincipiaEntryProvider.crossParent("khemia/drying_slab"));

        var teachingOstracon = this.add(new TeachingOstraconEntry(this).generate());
        this.layout().entry(teachingOstracon).at(2, -8);
        teachingOstracon.withParent(encrustedRelic);

        var formulaOstracon = this.add(new FormulaOstraconEntry(this).generate());
        this.layout().entry(formulaOstracon).at(4, -4);
        formulaOstracon.withParent(encrustedRelic);

        var cylinderSeals = this.add(new CylinderSealsEntry(this).generate());
        this.layout().entry(cylinderSeals).at(2, -4);
        cylinderSeals.withParent(encrustedRelic);

        var seshtaTablets = this.add(new SeshtaTabletsEntry(this).generate());
        this.layout().entry(seshtaTablets).at(4, -6);
        seshtaTablets.withParent(encrustedRelic);
    }

    @Override
    protected String categoryName() {
        return "Lost Knowledge";
    }

    @Override
    protected BookIconModel categoryIcon() {
        return BookIconModel.create(ItemRegistry.SCRIBES_DESK.get());
    }

    @Override
    public String categoryId() {
        return CATEGORY_ID;
    }
}
