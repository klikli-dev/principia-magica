// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.registry;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.job.GolemJob;
import com.klikli_dev.principiamagica.content.golem.job.farming.crop.CropHandler;
import com.klikli_dev.principiamagica.content.golem.spec.GolemMaterial;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayloadType;
import com.klikli_dev.principiamagica.content.research.seshta.Seshta;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.NewRegistryEvent;
import net.neoforged.neoforge.registries.RegistryBuilder;

public class PrincipiaMagicaRegistries {
    public static final Registry<GolemMaterial> GOLEM_MATERIAL = new RegistryBuilder<>(Keys.GOLEM_MATERIAL).sync(true).create();
    public static final Registry<GolemJob> GOLEM_JOB = new RegistryBuilder<>(Keys.GOLEM_JOB).sync(true).create();
    public static final Registry<CropHandler> CROP_HANDLER = new RegistryBuilder<>(Keys.CROP_HANDLER).sync(true).create();
    public static final Registry<Principle> PRINCIPLE = new RegistryBuilder<>(Keys.PRINCIPLE).sync(true).create();
    public static final Registry<RelicPayloadType<?>> RELIC_PAYLOAD_TYPE = new RegistryBuilder<>(Keys.RELIC_PAYLOAD_TYPE).sync(true).create();

    public static void onRegisterRegistries(NewRegistryEvent event) {
        event.register(GOLEM_MATERIAL);
        event.register(GOLEM_JOB);
        event.register(CROP_HANDLER);
        event.register(PRINCIPLE);
        event.register(RELIC_PAYLOAD_TYPE);
    }

    /**
     * Seshtas are a datapack registry: the data lives in {@code data/<ns>/seshta/*.json}, synced to clients without the hidden sequence.
     */
    public static void onRegisterDataPackRegistries(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(Keys.SESHTA, Seshta.CODEC, Seshta.NETWORK_CODEC);
    }

    public static final class Keys {
        public static final ResourceKey<Registry<GolemMaterial>> GOLEM_MATERIAL = ResourceKey.createRegistryKey(PrincipiaMagica.loc("golem_material"));
        public static final ResourceKey<Registry<GolemJob>> GOLEM_JOB = ResourceKey.createRegistryKey(PrincipiaMagica.loc("golem_job"));
        public static final ResourceKey<Registry<CropHandler>> CROP_HANDLER = ResourceKey.createRegistryKey(PrincipiaMagica.loc("crop_handler"));
        public static final ResourceKey<Registry<Principle>> PRINCIPLE = ResourceKey.createRegistryKey(PrincipiaMagica.loc("principle"));
        public static final ResourceKey<Registry<Seshta>> SESHTA = ResourceKey.createRegistryKey(PrincipiaMagica.loc("seshta"));
        public static final ResourceKey<Registry<RelicPayloadType<?>>> RELIC_PAYLOAD_TYPE = ResourceKey.createRegistryKey(PrincipiaMagica.loc("relic_payload_type"));
    }
}
