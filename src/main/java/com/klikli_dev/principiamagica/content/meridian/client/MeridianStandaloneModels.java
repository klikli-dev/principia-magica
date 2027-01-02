// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.client;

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

import java.util.List;

/**
 * The standalone baked models of the Meridian Dais aperture: the upright electrum ring and one blade that the renderer
 * draws seven times at different hinge angles. They stay pure visual resources resolved by the dais renderer, so the
 * dais needs no extra blockstate model for the moving parts.
 */
public final class MeridianStandaloneModels {

    private static final Matrix4fc IDENTITY = new Matrix4f();
    private static final long MODEL_SEED = 42L;

    public static final StandaloneModelKey<BlockStateModel> APERTURE = key("meridian_dais_aperture");
    public static final StandaloneModelKey<BlockStateModel> APERTURE_BLADE = key("meridian_dais_aperture_blade");

    private MeridianStandaloneModels() {
    }

    private static StandaloneModelKey<BlockStateModel> key(String path) {
        return new StandaloneModelKey<>(() -> PrincipiaMagica.MODID + ":block/" + path);
    }

    public static void onRegisterStandalone(ModelEvent.RegisterStandalone event) {
        event.register(APERTURE, SimpleUnbakedStandaloneModel.blockStateModel(PrincipiaMagica.loc("block/meridian_dais_aperture")));
        event.register(APERTURE_BLADE, SimpleUnbakedStandaloneModel.blockStateModel(PrincipiaMagica.loc("block/meridian_dais_aperture_blade")));
    }

    public static @Nullable BlockStateModel model(StandaloneModelKey<BlockStateModel> key) {
        return Minecraft.getInstance().getModelManager().getStandaloneModel(key);
    }

    /**
     * Fills the model render state with the baked standalone model, matching what {@code BlockModelResolver.update}
     * does for a blockstate model: the same seed, translucency choice and empty tint list.
     */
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
