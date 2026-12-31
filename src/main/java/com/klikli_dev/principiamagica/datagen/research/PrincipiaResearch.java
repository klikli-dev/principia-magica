// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.research;

import com.klikli_dev.modonomicon.api.datagen.research.ResearchActionModel;
import com.klikli_dev.modonomicon.api.datagen.research.ResearchCostModel;
import com.klikli_dev.modonomicon.api.datagen.research.ResearchDisplayModel;
import com.klikli_dev.modonomicon.api.datagen.research.ResearchFactRef;
import com.klikli_dev.modonomicon.api.datagen.research.SingleResearchSubProvider;
import com.klikli_dev.modonomicon.research.data.ResearchGroups;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopResearch;
import com.klikli_dev.principiamagica.datagen.seshta.SeshtaPapyrus;
import com.klikli_dev.principiamagica.datagen.seshta.PrincipiaSeshta;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.ResearchTriggerTypeRegistry;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

public class PrincipiaResearch extends SingleResearchSubProvider {

    public static final ResearchFactRef GOLEM_PLACED = factRef("golem_placed");
    public static final ResearchFactRef GOLEM_GIVEN_AXIOM = factRef("golem_given_axiom");

    /**
     * Granted by reading the solved natron seshta papyrus, see {@code SeshtaProgression}. The fact is not hooked, so it is declared directly.
     */
    public static final ResearchFactRef SESHTA_NATRON = factRef("seshta_natron");

    /**
     * Bought in the book: the scribal orrery of the owner's workshops follows deeper plans, see {@link WorkshopResearch}.
     */
    public static final ResearchFactRef GOLEM_PLANNING = ResearchFactRef.of(WorkshopResearch.PLANNING);
    public static final ResearchFactRef GOLEM_LONG_PLANNING = ResearchFactRef.of(WorkshopResearch.LONG_PLANNING);

    public PrincipiaResearch() {
        super("principia", PrincipiaMagica.MODID);
    }

    @Override
    protected void generateResearch() {
        var golemPlacedFact = this.hook()
                .on(ResearchTriggerTypeRegistry.GOLEM_PLACED)
                .declareFact(GOLEM_PLACED.id().getPath());
        this.factDisplay(golemPlacedFact, ItemRegistry.GOLEM.get(), "Place a golem",
                "A body must stand on its own before it can be given a purpose.");

        var golemGivenAxiomFact = this.hook()
                .on(ResearchTriggerTypeRegistry.GOLEM_GIVEN_AXIOM)
                .declareFact(GOLEM_GIVEN_AXIOM.id().getPath());
        this.factDisplay(golemGivenAxiomFact, ItemRegistry.AXIOM_OF_HARVEST.get(), "Give a golem an axiom",
                "Hold a fired axiom and right-click the golem with it.");

        this.research().fact(GOLEM_PLANNING);
        this.factDisplay(GOLEM_PLANNING, ItemRegistry.SCRIBAL_ORRERY.get(), "Learn to plan in steps",
                "The owner's scribal orreries plan up to five steps deep, with astrolabe rings adding depth up to that cap and water clocks adding parallel orders.",
                ResearchActionModel.learn(ResearchCostModel.create().item(ItemRegistry.RECIPE_TABLET.get(), 4).levels(5)));

        this.research().fact(GOLEM_LONG_PLANNING);
        this.factDisplay(GOLEM_LONG_PLANNING, ItemRegistry.ASTROLABE_RING.get(), "Learn long plans",
                "The owner's scribal orreries plan up to eight steps deep, with astrolabe rings adding depth up to that cap and water clocks adding parallel orders.",
                ResearchActionModel.learn(ResearchCostModel.create().item(ItemRegistry.RECIPE_TABLET.get(), 8)
                        .item(ItemRegistry.QUICKENED_CLAY.get(), 8).levels(15)));

        this.research().fact(SESHTA_NATRON);
        this.factDisplay(SESHTA_NATRON, ItemRegistry.NATRON.get(), "Reveal the Seshta of Natron",
                "Fill every gap of the Seshta of Natron at a Scribe's Desk, then read it.");

        // The papyrus fact completes the first stage of the natron entry. Its action gives a papyrus for a sugar cane and grants the fact, see SeshtaPapyrus.
        ResearchFactRef papyrusFact = SeshtaPapyrus.papyrusFact(SESHTA_NATRON);
        this.research().fact(papyrusFact);
        this.factDisplay(papyrusFact, ItemRegistry.SESHTA_PAPYRUS.get(), "Get a papyrus of the Seshta of Natron",
                null, SeshtaPapyrus.papyrusAction(PrincipiaSeshta.NATRON));
    }

    /**
     * Sets the icon, title and description shown for a fact in requirement blocks.
     * Golem events have no default presenter, so the facts are grouped into the knowledge category, like the advancements they replace.
     */
    private void factDisplay(ResearchFactRef fact, Item icon, String title, @Nullable String description) {
        this.factDisplay(fact, icon, title, description, null);
    }

    /**
     * As {@link #factDisplay(ResearchFactRef, Item, String, String)}, and the fact's research action, if any, is shown with the fact.
     */
    private void factDisplay(ResearchFactRef fact, Item icon, String title, @Nullable String description, @Nullable ResearchActionModel action) {
        var titleKey = Util.makeDescriptionId("research_fact", fact.id());
        var descriptionKey = description != null ? titleKey + ".description" : null;
        this.research().display(fact, ResearchDisplayModel.create()
                .withIcon(icon)
                .withTitle(titleKey)
                .withDescription(descriptionKey)
                .withGroup(ResearchGroups.KNOWLEDGE)
                .withAction(action));
        this.add(titleKey, title);
        if (description != null) {
            this.add(descriptionKey, description);
        }
    }

    static ResearchFactRef factRef(String path) {
        return ResearchFactRef.of(Identifier.fromNamespaceAndPath(PrincipiaMagica.MODID, path));
    }
}
