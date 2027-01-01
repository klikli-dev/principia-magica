// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.khemia;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.ModonomiconProviderBase;
import com.klikli_dev.modonomicon.api.datagen.book.BookCategoryModel;
import com.klikli_dev.modonomicon.api.datagen.book.BookEntryParentModel;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class KhemiaCategoryProvider extends CategoryProvider {

    public static final String CATEGORY_ID = "khemia";

    public KhemiaCategoryProvider(ModonomiconProviderBase parent) {
        super(parent);
    }

    @Override
    protected BookCategoryModel additionalSetup(BookCategoryModel category) {
        // The node screen background is not part of the book theme, so it is set here.
        return super.additionalSetup(category)
                .withBackground(this.modLoc("textures/gui/sprites/modonomicon/themes/clay/background.png"))
                .withBackgroundSize(140, 140)
                .withSortNumber(1)
                .withCondition(this.entryStageCompleted("first_principles/discovering_libation", "slab"));
    }

    /*
     * Layout per the book spec. Coordinates are (x, y) with y growing downwards; entries sit on an even grid, two units apart.
     * The vessel branch hangs off spout_and_jar: separation is its root and stays reached only once a storage jar is
     * crafted, see the vessel stage of the separation entry. The old cross-category links between the libation and
     * vessel entries stay cross-parents without lines, as lined parents would draw long lines across the whole tree.
     *
             x=-4              x=-2                   x=0                  x=2                x=4        x=6              x=8
y=-8                                                natron_pellets                          brass              iron
y=-6                natron_sponge         natron                                            metal_refining                                   copper
y=-4                natron_preserving                        crystallisation                   gold
y=-2                                                drying_slab         imbuing_trough       pitch          pitch_cake
y=0                 offerings             libation_slab       spout_and_jar
y=2   nemset_jar                                            clay_phial                                          alembic
y=4                         storage_jar                                             separation                 libation_channel  fire_lift
y=6   principle_gauge  vessel_tap            steeping_jar                                          wabet_basin
y=8                                                natron_bed            sema_table
     */
    @Override
    protected void generateEntries() {
        var libationSlab = this.add(new LibationSlabEntry(this).generate());
        this.layout().entry(libationSlab).at(0, 0);

        var offerings = this.add(new OfferingsEntry(this).generate());
        this.layout().entry(offerings).at(-2, 0);
        offerings.withParent(libationSlab);

        var clayPhial = this.add(new ClayPhialEntry(this).generate());
        this.layout().entry(clayPhial).at(0, 2);
        clayPhial.withParent(libationSlab);

        var spoutAndJar = this.add(new SpoutAndJarEntry(this).generate());
        this.layout().entry(spoutAndJar).at(2, 0);
        spoutAndJar.withParent(libationSlab);

        var imbuingTrough = this.add(new ImbuingTroughEntry(this).generate());
        this.layout().entry(imbuingTrough).at(2, -2);
        imbuingTrough.withParent(spoutAndJar);

        var dryingSlab = this.add(new DryingSlabEntry(this).generate());
        this.layout().entry(dryingSlab).at(0, -2);
        dryingSlab.withParent(imbuingTrough);

        var crystallisation = this.add(new CrystallisationEntry(this).generate());
        this.layout().entry(crystallisation).at(2, -4);
        crystallisation.withParent(imbuingTrough);

        var natron = this.add(new NatronEntry(this).generate());
        this.layout().entry(natron).at(0, -6);
        natron.withParent(crystallisation).withParent(BookEntryParentModel.createWithoutLine(this.modLoc("lost_knowledge/seshta")));

        var natronSponge = this.add(new NatronSpongeEntry(this).generate());
        this.layout().entry(natronSponge).at(-2, -6);
        natronSponge.withParent(natron);

        var natronPellets = this.add(new NatronPelletsEntry(this).generate());
        this.layout().entry(natronPellets).at(0, -8);
        natronPellets.withParent(natron);
        // An explicit condition replaces the generated hierarchy research, so both gates are combined here. Natron
        // has research, so its hierarchy gate is completion of its last stage (seshta); the extra gate is the same
        // stage, spelled out as its own child so both gates visibly apply.
        natronPellets.withCondition(this.condition().and(
                this.entryStageCompleted("khemia/natron", "seshta"),
                this.entryStageCompleted("khemia/natron", "seshta")));

        var natronPreserving = this.add(new NatronPreservingEntry(this).generate());
        this.layout().entry(natronPreserving).at(-2, -4);
        natronPreserving.withParent(dryingSlab).withParent(natron);
        // As above, both gates are combined: the hierarchy gates are drying_slab viewed once (it has no research)
        // and natron's seshta stage completed (its research completion), plus the extra seshta gate.
        natronPreserving.withCondition(this.condition().and(
                this.research().entryViewedOnce(dryingSlab),
                this.entryStageCompleted("khemia/natron", "seshta"),
                this.entryStageCompleted("khemia/natron", "seshta")));

        var metalRefining = this.add(new MetalRefiningEntry(this).generate());
        this.layout().entry(metalRefining).at(4, -6);
        metalRefining.withParent(crystallisation);

        // The routes of the vanilla metals hang off metal refining. Iron, copper and gold need the wabet basin, so those are parents without lines,
        // as the brass entry does.
        var metalRefiningIron = this.add(new MetalRefiningIronEntry(this).generate());
        this.layout().entry(metalRefiningIron).at(6, -8);
        metalRefiningIron.withParent(metalRefining).withParent(BookEntryParentModel.createWithoutLine(this.modLoc("khemia/wabet_basin")));

        var metalRefiningCopper = this.add(new MetalRefiningCopperEntry(this).generate());
        this.layout().entry(metalRefiningCopper).at(6, -6);
        metalRefiningCopper.withParent(metalRefining).withParent(BookEntryParentModel.createWithoutLine(this.modLoc("khemia/wabet_basin")));

        var metalRefiningGold = this.add(new MetalRefiningGoldEntry(this).generate());
        this.layout().entry(metalRefiningGold).at(6, -4);
        metalRefiningGold.withParent(metalRefining).withParent(BookEntryParentModel.createWithoutLine(this.modLoc("khemia/wabet_basin")));

        var brass = this.add(new BrassEntry(this).generate());
        this.layout().entry(brass).at(4, -8);
        brass.withParent(metalRefining).withParent(BookEntryParentModel.createWithoutLine(this.modLoc("khemia/wabet_basin"))).withParent(BookEntryParentModel.createWithoutLine(this.modLoc("khemia/sema_table")));

        var pitch = this.add(new PitchEntry(this).generate());
        this.layout().entry(pitch).at(4, -2);
        pitch.withParent(imbuingTrough).withParent(BookEntryParentModel.createWithoutLine(this.modLoc("khemia/steeping_jar")));

        var pitchCake = this.add(new PitchCakeEntry(this).generate());
        this.layout().entry(pitchCake).at(6, -2);
        pitchCake.withParent(pitch);

        // The vessel branch: separation hangs off spout_and_jar and its stage gates the branch on a crafted storage jar.
        var separation = this.add(new SeparationEntry(this).generate());
        this.layout().entry(separation).at(2, 4);
        separation.withParent(spoutAndJar);

        var storageJar = this.add(new StorageJarEntry(this).generate());
        this.layout().entry(storageJar).at(-2, 4);
        storageJar.withParent(separation);

        var nemsetJar = this.add(new NemsetJarEntry(this).generate());
        this.layout().entry(nemsetJar).at(-4, 2);
        nemsetJar.withParent(storageJar);

        var vesselTap = this.add(new VesselTapEntry(this).generate());
        this.layout().entry(vesselTap).at(-2, 6);
        vesselTap.withParent(storageJar).withParent(BookEntryParentModel.createWithoutLine(this.modLoc("khemia/brass")));

        var principleGauge = this.add(new PrincipleGaugeEntry(this).generate());
        this.layout().entry(principleGauge).at(-4, 6);
        principleGauge.withParent(vesselTap).withParent(BookEntryParentModel.createWithoutLine(this.modLoc("khemia/brass")));

        var steepingJar = this.add(new SteepingJarEntry(this).generate());
        this.layout().entry(steepingJar).at(0, 6);
        steepingJar.withParent(separation);

        var wabetBasin = this.add(new WabetBasinEntry(this).generate());
        this.layout().entry(wabetBasin).at(4, 6);
        wabetBasin.withParent(separation);

        var semaTable = this.add(new SemaTableEntry(this).generate());
        this.layout().entry(semaTable).at(2, 8);
        semaTable.withParent(steepingJar).withParent(wabetBasin);

        var lustralBasin = this.add(new LustralBasinEntry(this).generate());
        this.layout().entry(lustralBasin).at(4, 10);
        lustralBasin.withParent(wabetBasin);

        var abzuBasin = this.add(new AbzuBasinEntry(this).generate());
        this.layout().entry(abzuBasin).at(0, 10);
        abzuBasin.withParent(steepingJar);

        var fermentingVat = this.add(new FermentingVatEntry(this).generate());
        this.layout().entry(fermentingVat).at(-2, 10);
        fermentingVat.withParent(steepingJar);

        var alabasterVessels = this.add(new AlabasterVesselsEntry(this).generate());
        this.layout().entry(alabasterVessels).at(2, 10);
        alabasterVessels.withParent(semaTable);

        var alembic = this.add(new AlembicEntry(this).generate());
        this.layout().entry(alembic).at(4, 2);
        alembic.withParent(separation);

        var natronBed = this.add(new NatronBedEntry(this).generate());
        this.layout().entry(natronBed).at(0, 8);
        natronBed.withParent(separation).withParent(BookEntryParentModel.createWithoutLine(this.modLoc("khemia/natron")));

        var libationChannel = this.add(new LibationChannelEntry(this).generate());
        this.layout().entry(libationChannel).at(6, 4);
        libationChannel.withParent(separation).withParent(BookEntryParentModel.createWithoutLine(this.modLoc("khemia/pitch")));

        var fireLift = this.add(new FireLiftEntry(this).generate());
        this.layout().entry(fireLift).at(8, 4);
        fireLift.withParent(libationChannel);
    }

    @Override
    protected String categoryName() {
        return "Khemia";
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
