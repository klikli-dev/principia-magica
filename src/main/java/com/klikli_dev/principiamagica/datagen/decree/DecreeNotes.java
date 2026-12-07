// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.decree;

import com.klikli_dev.modonomicon.api.datagen.research.ResearchActionModel;
import com.klikli_dev.modonomicon.api.datagen.research.ResearchCostModel;
import com.klikli_dev.modonomicon.api.datagen.research.ResearchEffectModel;
import com.klikli_dev.modonomicon.api.datagen.research.ResearchFactRef;
import com.klikli_dev.principiamagica.content.research.decree.Decree;
import com.klikli_dev.principiamagica.content.research.decree.DecreeNoteItem;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Items;

/**
 * The research parts that let the book hand out a decree's note, for a clay ball each.
 * <p>
 * Getting a note is a repeatable research action on a dedicated note fact. Performing the action grants the note fact, which completes
 * the first stage of the decree's entry, see {@link com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider#decreeStages}.
 * The action stays available after that, so the player can buy another note whenever they need one.
 */
public final class DecreeNotes {

    /**
     * The clay balls one note costs.
     */
    public static final int CLAY_BALLS = 1;

    private DecreeNotes() {
    }

    /**
     * @return the fact that the note action grants: the decree's fact with the suffix {@code _note}.
     */
    public static ResearchFactRef noteFact(ResearchFactRef decreeFact) {
        Identifier id = decreeFact.id();
        return ResearchFactRef.of(Identifier.fromNamespaceAndPath(id.getNamespace(), id.getPath() + "_note"));
    }

    /**
     * The repeatable action that gives an unbound note of the decree for {@link #CLAY_BALLS} clay balls, and grants the note fact.
     */
    public static ResearchActionModel noteAction(ResourceKey<Decree> decree) {
        return ResearchActionModel.create()
                .cost(ResearchCostModel.create().item(Items.CLAY_BALL, CLAY_BALLS))
                .effect(ResearchEffectModel.giveItem(DecreeNoteItem.unboundTemplate(decree.identifier())))
                .grantsFact()
                .repeatable();
    }
}
