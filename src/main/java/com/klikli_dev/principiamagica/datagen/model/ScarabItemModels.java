// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.model;

import com.geckolib.renderer.internal.GeckolibItemSpecialRenderer;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.scarab.SeekingScarabItem;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.resources.Identifier;

/**
 * Item model of the Seeking Scarab: the GeckoLib scarab model as a special model, on top of a base model
 * providing display transforms so the palm-sized scarab sits naturally in hand and in GUI slots.
 */
public final class ScarabItemModels {

    private static final Identifier BASE_MODEL = PrincipiaMagica.loc("item/seeking_scarab");
    private static final Identifier PARTICLE = PrincipiaMagica.loc("entity/seeking_scarab");

    private ScarabItemModels() {
    }

    public static void register(ItemModelGenerators itemModels) {
        itemModels.itemModelOutput.accept(ItemRegistry.SEEKING_SCARAB.get(),
                ItemModelUtils.specialModel(BASE_MODEL, new GeckolibItemSpecialRenderer.Unbaked<SeekingScarabItem>()));
        itemModels.modelOutput.accept(BASE_MODEL, ScarabItemModels::baseModel);
    }

    private static JsonObject baseModel() {
        JsonObject textures = new JsonObject();
        textures.addProperty("particle", PARTICLE.toString());

        JsonObject display = new JsonObject();
        display.add("gui", transform(45, 225, 0, 0, 1.5F, 0, 1.4F));
        display.add("ground", transform(0, 0, 0, 0, 3, 0, 1.0F));
        display.add("fixed", transform(-90, 0, 0, 0, 0, -2.0F, 1.4F));
        display.add("thirdperson_righthand", transform(15, 0, 0, 0, 1.5F, 1.0F, 0.9F));
        display.add("thirdperson_lefthand", transform(15, 0, 0, 0, 1.5F, 1.0F, 0.9F));
        display.add("firstperson_righthand", transform(12, 145, -10, 1.5F, 2.0F, 0, 1.15F));
        display.add("firstperson_lefthand", transform(12, 145, -10, 1.5F, 2.0F, 0, 1.15F));

        JsonObject root = new JsonObject();
        root.add("textures", textures);
        root.add("display", display);
        return root;
    }

    private static JsonObject transform(float rotX, float rotY, float rotZ, float transX, float transY, float transZ, float scale) {
        JsonObject transform = new JsonObject();
        transform.add("rotation", vector(rotX, rotY, rotZ));
        transform.add("translation", vector(transX, transY, transZ));
        transform.add("scale", vector(scale, scale, scale));
        return transform;
    }

    private static JsonElement vector(float x, float y, float z) {
        JsonArray array = new JsonArray();
        array.add(x);
        array.add(y);
        array.add(z);
        return array;
    }
}
