// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.seshta;

import com.klikli_dev.modonomicon.api.datagen.research.ResearchActionModel;
import com.klikli_dev.modonomicon.api.datagen.research.ResearchCostModel;
import com.klikli_dev.modonomicon.api.datagen.research.ResearchEffectModel;
import com.klikli_dev.modonomicon.api.datagen.research.ResearchFactRef;
import com.klikli_dev.principiamagica.content.research.seshta.Seshta;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusItem;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Items;

/**
 * The research parts that let the book hand out a seshta's papyrus, for a sugar cane each.
 * <p>
 * Getting a papyrus is a repeatable research action on a dedicated papyrus fact. Performing the action grants the papyrus fact, which completes
 * the first stage of the seshta's entry, see {@link com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider#seshtaStages}.
 * The action stays available after that, so the player can buy another papyrus whenever they need one.
 */
public final class SeshtaPapyrus {

    /**
     * The sugar canes one papyrus costs.
     */
    public static final int SUGAR_CANES = 1;

    private SeshtaPapyrus() {
    }

    /**
     * @return the fact that the papyrus action grants: the seshta's fact with the suffix {@code _papyrus}.
     */
    public static ResearchFactRef papyrusFact(ResearchFactRef seshtaFact) {
        Identifier id = seshtaFact.id();
        return ResearchFactRef.of(Identifier.fromNamespaceAndPath(id.getNamespace(), id.getPath() + "_papyrus"));
    }

    /**
     * The repeatable action that gives an unbound papyrus of the seshta for {@link #SUGAR_CANES} sugar canes, and grants the papyrus fact.
     */
    public static ResearchActionModel papyrusAction(ResourceKey<Seshta> seshta) {
        return ResearchActionModel.create()
                .cost(ResearchCostModel.create().item(Items.SUGAR_CANE, SUGAR_CANES))
                .effect(ResearchEffectModel.giveItem(SeshtaPapyrusItem.unboundTemplate(seshta.identifier())))
                .grantsFact()
                .repeatable();
    }
}
