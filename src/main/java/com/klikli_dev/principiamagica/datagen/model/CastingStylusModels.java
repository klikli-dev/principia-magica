// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.model;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.stylus.client.StylusChargeProperty;
import com.klikli_dev.principiamagica.content.stylus.item.StylusCollet;
import com.klikli_dev.principiamagica.content.stylus.item.StylusHandle;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.klikli_dev.principiamagica.content.stylus.item.StylusShaft;
import com.klikli_dev.principiamagica.content.stylus.lens.StylusLensKind;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.renderer.item.EmptyModel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.SelectItemModel;
import net.minecraft.client.renderer.item.properties.select.ComponentContents;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Generates the composite dynamic item model for the Casting Stylus (Handle + Shaft + Charge Channel + Collet + Active Lens),
 * flat item models for all upgrade parts, lenses, and the Lens Pouch.
 */
public final class CastingStylusModels {

    private CastingStylusModels() {
    }

    public static void register(BlockModelGenerators blockModels, ItemModelGenerators itemModels) {
        // Part items
        itemModels.generateFlatItem(ItemRegistry.BRASS_COLLET.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.PITCH_WRAPPED_GRIP.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.MOON_INLAID_BRASS_SHAFT.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.SUN_INLAID_BRASS_SHAFT.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.GLAZED_COLLET.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.QUICKENED_GRIP.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.ALABASTER_SHAFT.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.LAPIS_COLLET.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.GILDED_GRIP.get(), ModelTemplates.FLAT_ITEM);

        // Lenses & Lens Pouch
        itemModels.generateFlatItem(ItemRegistry.BLANK_LENS.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.LENS_OF_CLEAVING.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.LENS_OF_SEARING.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.LENS_OF_ILLUMINATION.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.LENS_OF_VERDURE.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.LENS_OF_PASSAGE.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.LENS_OF_WARDING.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.LENS_OF_MENDING.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.LENS_POUCH.get(), ModelTemplates.FLAT_ITEM);

        // Dynamic Casting Stylus composite layers
        List<SelectItemModel.SwitchCase<StylusHandle>> handleCases = new ArrayList<>();
        ItemModel.Unbaked pitchHandleModel = null;
        for (StylusHandle handle : StylusHandle.values()) {
            ItemModel.Unbaked model = layerModel(itemModels, "casting_stylus/handle_" + handle.id());
            handleCases.add(ItemModelUtils.when(handle, model));
            if (handle == StylusHandle.PITCH) {
                pitchHandleModel = model;
            }
        }

        List<SelectItemModel.SwitchCase<StylusShaft>> shaftCases = new ArrayList<>();
        ItemModel.Unbaked copperShaftModel = null;
        for (StylusShaft shaft : StylusShaft.values()) {
            ItemModel.Unbaked model = layerModel(itemModels, "casting_stylus/shaft_" + shaft.id());
            shaftCases.add(ItemModelUtils.when(shaft, model));
            if (shaft == StylusShaft.COPPER) {
                copperShaftModel = model;
            }
        }

        List<SelectItemModel.SwitchCase<String>> chargeCases = new ArrayList<>();
        for (StylusLightMode mode : StylusLightMode.values()) {
            for (int step = 1; step <= 4; step++) {
                String key = mode.id() + "_" + step;
                chargeCases.add(ItemModelUtils.when(key, emissiveLayerModel(itemModels, "casting_stylus/charge_" + key)));
            }
        }

        List<SelectItemModel.SwitchCase<StylusCollet>> colletCases = new ArrayList<>();
        ItemModel.Unbaked brassColletModel = null;
        for (StylusCollet collet : StylusCollet.values()) {
            ItemModel.Unbaked model = layerModel(itemModels, "casting_stylus/collet_" + collet.id());
            colletCases.add(ItemModelUtils.when(collet, model));
            if (collet == StylusCollet.BRASS) {
                brassColletModel = model;
            }
        }

        List<SelectItemModel.SwitchCase<Identifier>> lensCases = new ArrayList<>();
        for (StylusLensKind lens : StylusLensKind.values()) {
            lensCases.add(ItemModelUtils.when(lens.id(), layerModel(itemModels, "casting_stylus/lens_" + lens.shortId())));
        }

        ItemModel.Unbaked composite = ItemModelUtils.composite(
                ItemModelUtils.select(new ComponentContents<>(DataComponentRegistry.STYLUS_HANDLE.get()), pitchHandleModel, handleCases),
                ItemModelUtils.select(new ComponentContents<>(DataComponentRegistry.STYLUS_SHAFT.get()), copperShaftModel, shaftCases),
                ItemModelUtils.select(new StylusChargeProperty(), new EmptyModel.Unbaked(), chargeCases),
                ItemModelUtils.select(new ComponentContents<>(DataComponentRegistry.STYLUS_COLLET.get()), brassColletModel, colletCases),
                ItemModelUtils.select(new ComponentContents<>(DataComponentRegistry.STYLUS_ACTIVE_LENS.get()), new EmptyModel.Unbaked(), lensCases)
        );
        itemModels.itemModelOutput.accept(ItemRegistry.CASTING_STYLUS.get(), composite);

    }

    private static ItemModel.Unbaked layerModel(ItemModelGenerators itemModels, String path) {
        Identifier id = PrincipiaMagica.loc("item/" + path);
        Identifier created = ModelTemplates.FLAT_HANDHELD_ITEM.create(id,
                TextureMapping.layer0(new Material(id)), itemModels.modelOutput);
        return ItemModelUtils.plainModel(created);
    }

    /**
     * A flat item layer rendered full-bright through NeoForge's item layer face data, so the charge channel stays
     * readable over a shaft of similar colour.
     */
    private static ItemModel.Unbaked emissiveLayerModel(ItemModelGenerators itemModels, String path) {
        Identifier id = PrincipiaMagica.loc("item/" + path);
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:item/handheld");
        JsonObject textures = new JsonObject();
        JsonObject layer0 = new JsonObject();
        layer0.addProperty("sprite", id.toString());
        JsonObject faceData = new JsonObject();
        faceData.addProperty("light_emission", 15);
        faceData.addProperty("ambient_occlusion", false);
        layer0.add("neoforge_data", faceData);
        textures.add("layer0", layer0);
        model.add("textures", textures);
        itemModels.modelOutput.accept(id, () -> model);
        return ItemModelUtils.plainModel(id);
    }
}
