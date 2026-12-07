// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.registry;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.scarab.ScarabVisitedSites;
import com.klikli_dev.principiamagica.content.lexicon.LexiconData;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public class AttachmentTypeRegistry {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, PrincipiaMagica.MODID);

    /**
     * What the player knows of the principles: the items read and the decrees granted. Kept on death. Synced by the lexicon messages, not
     * automatically, see the lexicon service.
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<LexiconData>> LEXICON = ATTACHMENT_TYPES.register("lexicon",
            () -> AttachmentType.builder(() -> LexiconData.EMPTY)
                    .serialize(LexiconData.CODEC)
                    .copyOnDeath()
                    .build());

    /**
     * Archaeological sites already excavated by the player, skipped by the Seeking Scarab.
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ScarabVisitedSites>> SCARAB_VISITED_SITES = ATTACHMENT_TYPES.register("scarab_visited_sites",
            () -> AttachmentType.builder(() -> ScarabVisitedSites.EMPTY)
                    .serialize(ScarabVisitedSites.CODEC)
                    .copyOnDeath()
                    .build());
}
