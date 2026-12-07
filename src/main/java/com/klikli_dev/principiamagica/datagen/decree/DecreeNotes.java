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
 * The research parts that let the book hand out more copies of a decree's note, for a clay ball each.
 * <p>
 * A copy is a repeatable research action on a dedicated copy fact. The note stage of the decree grants that fact, see
 * {@link com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider#decreeStages}, so the copy stage completes at once and gates nothing.
 */
public final class DecreeCopies {

    /**
     * The clay balls one copy costs.
     */
    public static final int CLAY_BALLS = 1;

    private DecreeCopies() {
    }

    /**
     * @return the fact that makes a copy of the note available: the decree's fact with the suffix {@code _copy}.
     */
    public static ResearchFactRef copyFact(ResearchFactRef decreeFact) {
        Identifier id = decreeFact.id();
        return ResearchFactRef.of(Identifier.fromNamespaceAndPath(id.getNamespace(), id.getPath() + "_copy"));
    }

    /**
     * The repeatable action that gives an unbound note of the decree for {@link #CLAY_BALLS} clay balls. It does not grant a fact, so
     * it is repeatable, and it is not limited by whether the player already holds a note: a copy is wanted when a note is lost.
     */
    public static ResearchActionModel copyAction(ResourceKey<Decree> decree) {
        return ResearchActionModel.create()
                .cost(ResearchCostModel.create().item(Items.CLAY_BALL, CLAY_BALLS))
                .effect(ResearchEffectModel.giveItem(DecreeNoteItem.unboundTemplate(decree.identifier()), false))
                .repeatable();
    }
}
