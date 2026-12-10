// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.model;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.item.SandalsItem;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.equipment.EquipmentAsset;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * What the equipment assets look like worn, written to {@code assets/principiamagica/equipment} by the data run. The sandals wear
 * the humanoid layers of {@code textures/entity/equipment/humanoid/sandals.png}.
 */
public class PrincipiaEquipmentAssetProvider implements DataProvider {

    private final PackOutput.PathProvider pathProvider;

    public PrincipiaEquipmentAssetProvider(PackOutput packOutput) {
        this.pathProvider = packOutput.createPathProvider(PackOutput.Target.RESOURCE_PACK, "equipment");
    }

    @Override
    public @NotNull String getName() {
        return "Equipment Asset Definitions - " + PrincipiaMagica.MODID;
    }

    @Override
    public @NotNull CompletableFuture<?> run(@NotNull CachedOutput cache) {
        Map<ResourceKey<EquipmentAsset>, EquipmentClientInfo> equipmentAssets = Map.of(
                SandalsItem.ASSET,
                EquipmentClientInfo.builder().addHumanoidLayers(PrincipiaMagica.loc("sandals")).build());
        return DataProvider.saveAll(cache, EquipmentClientInfo.CODEC, this.pathProvider::json, equipmentAssets);
    }
}
