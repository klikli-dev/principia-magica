// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.registry;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.scarab.ScarabVisitedSites;
import com.klikli_dev.principiamagica.content.readings.Readings;
import com.klikli_dev.principiamagica.content.readings.ReadingsData;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public class AttachmentTypeRegistry {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, PrincipiaMagica.MODID);

    /**
     * What the player knows of the principles: the items read and the decrees granted. Kept on death. Synced by the readings messages, not
     * automatically, see the readings service, {@link Readings}.
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ReadingsData>> READINGS = ATTACHMENT_TYPES.register("readings",
            () -> AttachmentType.builder(() -> ReadingsData.EMPTY)
                    .serialize(ReadingsData.CODEC)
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
