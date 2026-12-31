// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.archive.client;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The standalone baked models of the archive wall: the index's turning dial in the formed and unformed textures, and the offset inscription
 * models of the slates for every variant and slot.
 */
public final class ArchiveStandaloneModels {

    private static final Matrix4fc IDENTITY = new Matrix4f();
    private static final long MODEL_SEED = 42L;

    public static final StandaloneModelKey<BlockStateModel> INDEX_DIAL = key("archive_index_dial");
    public static final StandaloneModelKey<BlockStateModel> INDEX_DIAL_UNFORMED = key("archive_index_dial_unformed");

    private static final List<StandaloneModelKey<BlockStateModel>> INSCRIPTIONS = inscriptions();

    private ArchiveStandaloneModels() {
    }

    private static List<StandaloneModelKey<BlockStateModel>> inscriptions() {
        List<StandaloneModelKey<BlockStateModel>> keys = new ArrayList<>(4 * 3 * 3);
        for (int variant = 0; variant < 4; variant++) {
            for (int column = 0; column < 3; column++) {
                for (int row = 0; row < 3; row++) {
                    keys.add(key("archive_inscription_" + variant + "_" + column + "_" + row));
                }
            }
        }
        return List.copyOf(keys);
    }

    private static StandaloneModelKey<BlockStateModel> key(String path) {
        return new StandaloneModelKey<>(() -> PrincipiaMagica.MODID + ":block/" + path);
    }

    /**
     * @return the standalone key of the inscription model for a slot's variant and grid position
     */
    public static StandaloneModelKey<BlockStateModel> inscription(int variant, int column, int row) {
        int index = Math.floorMod(variant, 4) * 9 + Math.floorMod(column, 3) * 3 + Math.floorMod(row, 3);
        return INSCRIPTIONS.get(index);
    }

    public static void onRegisterStandalone(ModelEvent.RegisterStandalone event) {
        event.register(INDEX_DIAL, SimpleUnbakedStandaloneModel.blockStateModel(PrincipiaMagica.loc("block/archive_index_dial")));
        event.register(INDEX_DIAL_UNFORMED, SimpleUnbakedStandaloneModel.blockStateModel(PrincipiaMagica.loc("block/archive_index_dial_unformed")));
        for (int variant = 0; variant < 4; variant++) {
            for (int column = 0; column < 3; column++) {
                for (int row = 0; row < 3; row++) {
                    event.register(inscription(variant, column, row), SimpleUnbakedStandaloneModel.blockStateModel(
                            PrincipiaMagica.loc("block/archive_inscription_" + variant + "_" + column + "_" + row)));
                }
            }
        }
    }

    public static @Nullable BlockStateModel model(StandaloneModelKey<BlockStateModel> key) {
        return Minecraft.getInstance().getModelManager().getStandaloneModel(key);
    }

    static void populate(BlockModelRenderState renderState, StandaloneModelKey<BlockStateModel> key) {
        renderState.clear();
        BlockStateModel model = model(key);
        if (model == null) {
            return;
        }
        boolean translucent = model.hasMaterialFlag(BakedQuad.FLAG_TRANSLUCENT);
        List<BlockStateModelPart> parts = renderState.setupModel(IDENTITY, translucent);
        model.collectParts(renderState.scratchRandomSource(MODEL_SEED), parts);
    }
}
