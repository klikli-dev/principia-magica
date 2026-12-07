// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.tag;

import com.klikli_dev.principiamagica.content.archaeology.scarab.ScarabTarget;
import com.klikli_dev.principiamagica.content.archaeology.scriptoria.BuriedScriptoria;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.KeyTagProvider;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.concurrent.CompletableFuture;

public class PrincipiaMagicaStructureTagsProvider extends KeyTagProvider<Structure> {

    public PrincipiaMagicaStructureTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        super(output, Registries.STRUCTURE, lookupProvider);
    }

    @Override
    protected void addTags(HolderLookup.Provider registries) {
        // The scriptoria lies in the arid biomes, so it is a desert target. Only the tag changes, the scarab itself is untouched.
        this.tag(ScarabTarget.DESERT.tag())
                .add(BuiltinStructures.DESERT_PYRAMID)
                .add(BuriedScriptoria.STRUCTURE);

        this.tag(ScarabTarget.OCEAN.tag())
                .addTag(StructureTags.OCEAN_RUIN);

        this.tag(ScarabTarget.TRAIL.tag())
                .add(BuiltinStructures.TRAIL_RUINS);
    }
}
