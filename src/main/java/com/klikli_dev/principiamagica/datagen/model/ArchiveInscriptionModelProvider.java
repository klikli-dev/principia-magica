// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Generates the offset inscription overlay models for the archive slate's nine slots and four glyph variants. The art's centre-slot models
 * are in the main resources; the four variants are shifted by x = 5 * (1 - column) and y = 5 * (1 - row) model units, column 0 at the
 * viewer's left and row 0 at the top.
 */
public final class ArchiveInscriptionModelProvider implements DataProvider {

    private final PackOutput.PathProvider blockModels;

    public ArchiveInscriptionModelProvider(PackOutput output) {
        this.blockModels = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "models/block");
    }

    @Override
    public String getName() {
        return "Archive Inscription Models";
    }

    @Override
    public CompletableFuture<?> run(CachedOutput output) {
        List<CompletableFuture<?>> futures = new ArrayList<>();
        for (int variant = 0; variant < 4; variant++) {
            for (int row = 0; row < 3; row++) {
                for (int column = 0; column < 3; column++) {
                    JsonObject model = model(variant, column, row);
                    Path path = this.blockModels.json(PrincipiaMagica.loc("archive_inscription_" + variant + "_" + column + "_" + row));
                    futures.add(DataProvider.saveStable(output, model, path));
                }
            }
        }
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    private static JsonObject model(int variant, int column, int row) {
        double dx = 5.0 * (1 - column);
        double dy = 5.0 * (1 - row);
        JsonObject root = new JsonObject();
        root.addProperty("parent", "minecraft:block/block");
        JsonObject textures = new JsonObject();
        textures.addProperty("particle", "principiamagica:block/archive_side");
        textures.addProperty("ink", "principiamagica:block/archive_inscriptions");
        root.add("textures", textures);
        JsonArray elements = new JsonArray();
        double u = variant * 4.0;
        elements.add(element("pane", new double[]{6.5 + dx, 6 + dy, 1.9}, new double[]{9.5 + dx, 9.25 + dy, 1.9},
                new double[]{u, 0.75, u + 3, 4}, false));
        elements.add(element("pane_top", new double[]{7 + dx, 9.25 + dy, 1.9}, new double[]{9 + dx, 9.75 + dy, 1.9},
                new double[]{u + 0.5, 0.25, u + 2.5, 0.75}, false));
        elements.add(element("strokes", new double[]{6.5 + dx, 6 + dy, 1.8}, new double[]{9.5 + dx, 9.75 + dy, 1.8},
                new double[]{u, 4.25, u + 3, 8}, true));
        root.add("elements", elements);
        return root;
    }

    private static JsonObject element(String name, double[] from, double[] to, double[] uv, boolean glowing) {
        JsonObject element = new JsonObject();
        element.addProperty("name", name);
        element.add("from", array(from));
        element.add("to", array(to));
        JsonObject faces = new JsonObject();
        JsonObject north = new JsonObject();
        north.add("uv", array(uv));
        north.addProperty("texture", "#ink");
        faces.add("north", north);
        element.add("faces", faces);
        if (glowing) {
            element.addProperty("light_emission", 15);
            element.addProperty("shade", false);
        }
        return element;
    }

    private static JsonArray array(double[] values) {
        JsonArray array = new JsonArray();
        for (double value : values) {
            array.add(value);
        }
        return array;
    }
}
