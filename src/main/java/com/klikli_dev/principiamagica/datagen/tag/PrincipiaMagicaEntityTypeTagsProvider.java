// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.tag;

import com.klikli_dev.principiamagica.content.libation.lamp.GleamRepulsion;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.KeyTagProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;

import java.util.concurrent.CompletableFuture;

public class PrincipiaMagicaEntityTypeTagsProvider extends KeyTagProvider<EntityType<?>> {

    public PrincipiaMagicaEntityTypeTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        super(output, Registries.ENTITY_TYPE, lookupProvider);
    }

    /**
     * The mobs a Gleam lamp does not repel: the NeoForge common tags of the capturing exception and of bosses, and the warden and the
     * elder guardian. The common tags are optional, so the tag loads even where a mod does not provide them.
     */
    @Override
    protected void addTags(HolderLookup.Provider registries) {
        this.tag(GleamRepulsion.NOT_REPELLABLE)
                .addOptionalTag(TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("c", "capturing_not_supported")))
                .addOptionalTag(TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("c", "bosses")))
                .add(BuiltInRegistries.ENTITY_TYPE.getResourceKey(EntityType.WARDEN).orElseThrow())
                .add(BuiltInRegistries.ENTITY_TYPE.getResourceKey(EntityType.ELDER_GUARDIAN).orElseThrow());
    }
}
