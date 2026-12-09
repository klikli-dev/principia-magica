// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.libation;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.ModonomiconProviderBase;
import com.klikli_dev.modonomicon.api.datagen.book.BookCategoryModel;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class LibationCategoryProvider extends CategoryProvider {

    public static final String CATEGORY_ID = "libation";

    public LibationCategoryProvider(ModonomiconProviderBase parent) {
        super(parent);
    }

    @Override
    protected BookCategoryModel additionalSetup(BookCategoryModel category) {
        // The node screen background is not part of the book theme, so it is set here.
        return super.additionalSetup(category)
                .withBackground(this.modLoc("textures/gui/sprites/modonomicon/themes/clay/background.png"))
                .withBackgroundSize(140, 140)
                // Between First Principles and Golems
                .withSortNumber(1);
    }

    /*
     * Layout follows the agreed progression, not the other way round. The slab is the root, and the spout runs east from it.
     * Entries sit on an even grid, two units apart, so no two entries touch. Lines between parents and children may run several
     * cells, but no line passes through another entry, and no two lines cross. Coordinates are (x, y) with y growing downwards.
     *
     *            x=-2               x=0               x=2               x=4               x=6
     *   y=-2     drying_slab        imbuing_trough    pitch             libation_channel  fire_lift
     *   y=0                         libation_slab     spout_and_jar     steeping_jar      nemset_jar
     *   y=2      crystallisation    clay_phial        natron_bed        separation        alembic
     *   y=4                         natron            natron_sponge     wabet_basin       sema_table
     *   y=6      metal_refining                                         brass             scribes_brush
     *
     * The separation ring is the cluster around separation: natron_bed west, steeping_jar north, alembic east, sema_table
     * south-east and wabet_basin south. Brass has three parents, metal_refining, wabet_basin and sema_table, and is fed from
     * below. The scribes_brush hangs off brass to the east. Pitch has two parents, imbuing_trough and steeping_jar. Natron bed
     * has two parents, separation and natron.
     * The longest lines are crystallisation from imbuing_trough (4.5 cells), metal_refining from crystallisation (4 cells) and
     * brass from metal_refining (6 cells). None crosses another line.
     *
     * Entries are created before anything that uses them as a parent, so the order below matters.
     */
    @Override
    protected void generateEntries() {
        var libationSlabEntry = this.add(new LibationSlabEntry(this).generate());
        this.layout().entry(libationSlabEntry).at(0, 0);

        var clayPhialEntry = this.add(new ClayPhialEntry(this).generate());
        this.layout().entry(clayPhialEntry).at(0, 2);
        clayPhialEntry.withParent(libationSlabEntry);

        var spoutAndJarEntry = this.add(new SpoutAndJarEntry(this).generate());
        this.layout().entry(spoutAndJarEntry).at(2, 0);
        spoutAndJarEntry.withParent(libationSlabEntry);

        var imbuingTroughEntry = this.add(new ImbuingTroughEntry(this).generate());
        this.layout().entry(imbuingTroughEntry).at(0, -2);
        imbuingTroughEntry.withParent(spoutAndJarEntry);

        var dryingSlabEntry = this.add(new DryingSlabEntry(this).generate());
        this.layout().entry(dryingSlabEntry).at(-2, -2);
        dryingSlabEntry.withParent(imbuingTroughEntry);

        var encrustedRelicEntry = this.add(new EncrustedRelicEntry(this).generate());
        this.layout().entry(encrustedRelicEntry).at(-4, -2);
        encrustedRelicEntry.withParent(dryingSlabEntry);

        // The cylinder seals hang from the encrusted relics, the only way to find one.
        var cylinderSealsEntry = this.add(new CylinderSealsEntry(this).generate());
        this.layout().entry(cylinderSealsEntry).at(-6, -2);
        cylinderSealsEntry.withParent(encrustedRelicEntry);

        // The excavation sites hang from the encrusted relics they yield.
        var excavationSitesEntry = this.add(new ExcavationSitesEntry(this).generate());
        this.layout().entry(excavationSitesEntry).at(-4, 0);
        excavationSitesEntry.withParent(encrustedRelicEntry);
        var crystallisationEntry = this.add(new CrystallisationEntry(this).generate());
        this.layout().entry(crystallisationEntry).at(-2, 2);
        crystallisationEntry.withParent(imbuingTroughEntry);

        var natronEntry = this.add(new NatronEntry(this).generate());
        this.layout().entry(natronEntry).at(0, 4);
        natronEntry.withParent(crystallisationEntry);

        var natronSpongeEntry = this.add(new NatronSpongeEntry(this).generate());
        this.layout().entry(natronSpongeEntry).at(2, 4);
        natronSpongeEntry.withParent(natronEntry);

        var metalRefiningEntry = this.add(new MetalRefiningEntry(this).generate());
        this.layout().entry(metalRefiningEntry).at(-2, 6);
        metalRefiningEntry.withParent(crystallisationEntry);

        var separationEntry = this.add(new SeparationEntry(this).generate());
        this.layout().entry(separationEntry).at(4, 2);
        separationEntry.withParent(spoutAndJarEntry);

        var steepingJarEntry = this.add(new SteepingJarEntry(this).generate());
        this.layout().entry(steepingJarEntry).at(4, 0);
        steepingJarEntry.withParent(separationEntry);

        var natronBedEntry = this.add(new NatronBedEntry(this).generate());
        this.layout().entry(natronBedEntry).at(2, 2);
        natronBedEntry.withParent(separationEntry).withParent(natronEntry);

        var wabetBasinEntry = this.add(new WabetBasinEntry(this).generate());
        this.layout().entry(wabetBasinEntry).at(4, 4);
        wabetBasinEntry.withParent(separationEntry);

        var alembicEntry = this.add(new AlembicEntry(this).generate());
        this.layout().entry(alembicEntry).at(6, 2);
        alembicEntry.withParent(separationEntry);

        var semaTableEntry = this.add(new SemaTableEntry(this).generate());
        this.layout().entry(semaTableEntry).at(6, 4);
        semaTableEntry.withParent(separationEntry);

        var brassEntry = this.add(new BrassEntry(this).generate());
        this.layout().entry(brassEntry).at(4, 6);
        brassEntry.withParent(metalRefiningEntry).withParent(wabetBasinEntry).withParent(semaTableEntry);

        // The scribe's brush is gated by brass, the metal it is made of.
        var scribesBrushEntry = this.add(new ScribesBrushEntry(this).generate());
        this.layout().entry(scribesBrushEntry).at(6, 6);
        scribesBrushEntry.withParent(brassEntry);

        var pitchEntry = this.add(new PitchEntry(this).generate());
        this.layout().entry(pitchEntry).at(2, -2);
        pitchEntry.withParent(imbuingTroughEntry).withParent(steepingJarEntry);

        var libationChannelEntry = this.add(new LibationChannelEntry(this).generate());
        this.layout().entry(libationChannelEntry).at(4, -2);
        libationChannelEntry.withParent(pitchEntry);

        var fireLiftEntry = this.add(new FireLiftEntry(this).generate());
        this.layout().entry(fireLiftEntry).at(6, -2);
        fireLiftEntry.withParent(libationChannelEntry);

        var nemsetJarEntry = this.add(new NemsetJarEntry(this).generate());
        this.layout().entry(nemsetJarEntry).at(6, 0);
        nemsetJarEntry.withParent(fireLiftEntry);
    }

    @Override
    protected String categoryName() {
        return "Libation";
    }

    @Override
    protected BookIconModel categoryIcon() {
        return BookIconModel.create(ItemRegistry.LIBATION_SLAB.get());
    }

    @Override
    public String categoryId() {
        return CATEGORY_ID;
    }
}
