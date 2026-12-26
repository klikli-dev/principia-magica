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
                .withSortNumber(3)
                .withCondition(this.entryStageCompleted("first_principles/discovering_golems", "quickened"));
    }

    /*
     * Layout per the book spec. Coordinates are (x, y) with y growing downwards; entries sit on an even grid, two units apart.
     *
            x=0               x=2             x=4          x=6                x=8             x=10
y=-2                                                       axiom_of_harvest
y=0         quickened_clay    axiom_tablet    axioms       axiom_of_gathering(planned)
y=2         the_body          purpose                      axiom_of_felling
y=4         imprint_tablet    kudurru           coffer     axiom_of_storage                   order_board
y=6                                           clay_seal    axiom_of_crafting  recipe_tablet   tablet_shelves
y=8                                                        machines                             planning
y=10                                                                                            long_planning
     */
    @Override
    protected void generateEntries() {
        var quickenedClay = this.add(new QuickenedClayEntry(this).generate());
        this.layout().entry(quickenedClay).at(0, 0);

        var axiomTablet = this.add(new AxiomTabletEntry(this).generate());
        this.layout().entry(axiomTablet).at(2, 0);
        axiomTablet.withParent(quickenedClay);

        var axiomEntry = this.add(new AxiomEntry(this).generate());
        this.layout().entry(axiomEntry).at(4, 0);
        axiomEntry.withParent(axiomTablet);

        var axiomOfHarvest = this.add(new AxiomOfHarvestEntry(this).generate());
        this.layout().entry(axiomOfHarvest).at(6, -2);
        axiomOfHarvest.withParent(axiomEntry);

        var axiomOfFelling = this.add(new AxiomOfFellingEntry(this).generate());
        this.layout().entry(axiomOfFelling).at(6, 2);
        axiomOfFelling.withParent(axiomEntry);

        var axiomOfStorage = this.add(new AxiomOfStorageEntry(this).generate());
        this.layout().entry(axiomOfStorage).at(6, 4);
        axiomOfStorage.withParent(axiomEntry);

        var axiomOfCrafting = this.add(new AxiomOfCraftingEntry(this).generate());
        this.layout().entry(axiomOfCrafting).at(6, 6);
        axiomOfCrafting.withParent(axiomEntry);
        var recipeTablet = this.add(new RecipeTabletEntry(this).generate());
        this.layout().entry(recipeTablet).at(8, 6);
        recipeTablet.withParent(axiomOfCrafting);

        var machines = this.add(new MachinesEntry(this).generate());
        this.layout().entry(machines).at(6, 8);
        machines.withParent(axiomOfCrafting);

        var axiomOfGathering = this.add(new AxiomOfGatheringEntry(this).generate());
        this.layout().entry(axiomOfGathering).at(6, 0);
        axiomOfGathering.withParent(axiomEntry);

        var theBodyEntry = this.add(new TheBodyEntry(this).generate());
        this.layout().entry(theBodyEntry).at(0, 2);
        theBodyEntry.withParent(quickenedClay);

        var purpose = this.add(new PurposeEntry(this).generate());
        this.layout().entry(purpose).at(2, 2);
        purpose.withParent(theBodyEntry);

        var kudurru = this.add(new KudurruEntry(this).generate());
        this.layout().entry(kudurru).at(2, 4);
        kudurru.withParent(purpose);

        var imprintTablet = this.add(new ImprintTabletEntry(this).generate());
        this.layout().entry(imprintTablet).at(0, 4);
        imprintTablet.withParent(kudurru);

        var coffer = this.add(new CofferEntry(this).generate());
        this.layout().entry(coffer).at(4, 4);
        coffer.withParent(axiomOfStorage);

        var claySeal = this.add(new ClaySealEntry(this).generate());
        this.layout().entry(claySeal).at(4, 6);
        claySeal.withParent(coffer);

        var tabletShelves = this.add(new TabletShelvesEntry(this).generate());
        this.layout().entry(tabletShelves).at(10, 6);
        tabletShelves.withParent(recipeTablet);

        var orderBoard = this.add(new OrderBoardEntry(this).generate());
        this.layout().entry(orderBoard).at(10, 4);
        orderBoard.withParent(tabletShelves);

        var planning = this.add(new PlanningEntry(this).generate());
        this.layout().entry(planning).at(10, 8);
        planning.withParent(tabletShelves);

        var longPlanning = this.add(new LongPlanningEntry(this).generate());
        this.layout().entry(longPlanning).at(10, 10);
        longPlanning.withParent(planning);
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
