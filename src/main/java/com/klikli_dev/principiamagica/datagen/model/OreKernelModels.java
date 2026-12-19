// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.model;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.kernel.OreKernelItem;
import com.klikli_dev.principiamagica.content.kernel.OreKernels;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;

import java.util.Optional;

/**
 * The ore kernels share one layered model: the untinted stone husk, the metal layer and the highlight. Each kernel tints the metal and
 * highlight layers with its colours, see {@link OreKernels.Metal}.
 */
public final class OreKernelModels {

    /**
     * The layers are tinted by the item definition: layer 0 stays white, so the husk keeps its own colour.
     */
    private static final int UNTINTED = 0xFFFFFFFF;

    private static final ModelTemplate LAYERED = new ModelTemplate(
            Optional.of(Identifier.parse("minecraft:item/generated")), Optional.empty(),
            TextureSlot.LAYER0, TextureSlot.LAYER1, TextureSlot.LAYER2);

    private OreKernelModels() {
    }

    public static void register(ItemModelGenerators itemModels) {
        Identifier model = LAYERED.create(PrincipiaMagica.loc("item/ore_kernel"),
                TextureMapping.layered(
                        new Material(PrincipiaMagica.loc("item/ore_kernel/base")),
                        new Material(PrincipiaMagica.loc("item/ore_kernel/metal")),
                        new Material(PrincipiaMagica.loc("item/ore_kernel/highlight"))),
                itemModels.modelOutput);

        for (var kernel : ItemRegistry.ORE_KERNELS) {
            OreKernelItem item = kernel.get();
            itemModels.itemModelOutput.accept(item, ItemModelUtils.tintedModel(model,
                    ItemModelUtils.constantTint(UNTINTED),
                    ItemModelUtils.constantTint(item.metal().primary()),
                    ItemModelUtils.constantTint(item.metal().highlight())));
        }
    }
}
