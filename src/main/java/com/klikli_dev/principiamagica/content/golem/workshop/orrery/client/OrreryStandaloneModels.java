// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.orrery.client;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The standalone baked models of the clay slate library, registered through NeoForge's {@link ModelEvent.RegisterStandalone} so they do not
 * need extra blockstates, extra block state properties or fake blocks. The models stay pure visual resources and are resolved by the block
 * entity renderers and the placement ghost renderer.
 */
public final class OrreryStandaloneModels {

    private static final Matrix4fc IDENTITY = new Matrix4f();
    /**
     * Matches the seed {@link BlockModelResolver} uses for block models, so the random model variants stay stable from frame to frame.
     */
    private static final long MODEL_SEED = 42L;

    public static final StandaloneModelKey<BlockStateModel> ORRERY_CORE = key("scribal_orrery_core");
    public static final StandaloneModelKey<BlockStateModel> ORRERY_CORE_GLOW = key("scribal_orrery_core_glow");
    public static final StandaloneModelKey<BlockStateModel> ORRERY_RING_INNER = key("scribal_orrery_ring_inner");
    public static final StandaloneModelKey<BlockStateModel> ORRERY_RING_OUTER = key("scribal_orrery_ring_outer");
    public static final StandaloneModelKey<BlockStateModel> WATER_CLOCK_BODY = key("water_clock");
    public static final StandaloneModelKey<BlockStateModel> WATER_CLOCK_WATER = key("water_clock_water");
    public static final StandaloneModelKey<BlockStateModel> WATER_CLOCK_WATER_ACTIVE = key("water_clock_water_active");
    public static final StandaloneModelKey<BlockStateModel> WATER_CLOCK_FLOAT = key("water_clock_float");
    public static final StandaloneModelKey<BlockStateModel> WATER_CLOCK_FLOAT_ACTIVE = key("water_clock_float_active");
    public static final StandaloneModelKey<BlockStateModel> WATER_CLOCK_GEAR = key("water_clock_gear");
    public static final StandaloneModelKey<BlockStateModel> WATER_CLOCK_GLOW = key("water_clock_glow");
    public static final StandaloneModelKey<BlockStateModel> RING_MAIN = key("astrolabe_ring");
    public static final StandaloneModelKey<BlockStateModel> RING_BEAD = key("astrolabe_ring_bead");
    public static final StandaloneModelKey<BlockStateModel> RING_GLOW = key("astrolabe_ring_glow");

    private OrreryStandaloneModels() {
    }

    private static StandaloneModelKey<BlockStateModel> key(String path) {
        String name = PrincipiaMagica.MODID + ":block/" + path;
        return new StandaloneModelKey<>(() -> name);
    }

    private record CachedQuads(BlockStateModel model, List<BakedQuad> quads) {
    }

    private static final Map<StandaloneModelKey<BlockStateModel>, CachedQuads> QUAD_CACHE = new ConcurrentHashMap<>();

    public static void onRegisterStandalone(ModelEvent.RegisterStandalone event) {
        register(event, ORRERY_CORE, "scribal_orrery_core");
        register(event, ORRERY_CORE_GLOW, "scribal_orrery_core_glow");
        register(event, ORRERY_RING_INNER, "scribal_orrery_ring_inner");
        register(event, ORRERY_RING_OUTER, "scribal_orrery_ring_outer");
        register(event, WATER_CLOCK_BODY, "water_clock");
        register(event, WATER_CLOCK_WATER, "water_clock_water");
        register(event, WATER_CLOCK_WATER_ACTIVE, "water_clock_water_active");
        register(event, WATER_CLOCK_FLOAT, "water_clock_float");
        register(event, WATER_CLOCK_FLOAT_ACTIVE, "water_clock_float_active");
        register(event, WATER_CLOCK_GEAR, "water_clock_gear");
        register(event, WATER_CLOCK_GLOW, "water_clock_glow");
        register(event, RING_MAIN, "astrolabe_ring");
        register(event, RING_BEAD, "astrolabe_ring_bead");
        register(event, RING_GLOW, "astrolabe_ring_glow");
    }

    private static void register(ModelEvent.RegisterStandalone event, StandaloneModelKey<BlockStateModel> key, String path) {
        event.register(key, SimpleUnbakedStandaloneModel.blockStateModel(PrincipiaMagica.loc("block/" + path)));
    }

    public static @Nullable BlockStateModel model(StandaloneModelKey<BlockStateModel> key) {
        return Minecraft.getInstance().getModelManager().getStandaloneModel(key);
    }

    /**
     * Fills the model render state with the baked standalone model, matching what {@code BlockModelResolver.update} does for a blockstate
     * model: the same seed, translucency choice and empty tint list.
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

    /**
     * @return all baked quads of the standalone model, cached until the model manager bakes a new model for the key
     */
    static List<BakedQuad> quads(StandaloneModelKey<BlockStateModel> key) {
        BlockStateModel model = model(key);
        if (model == null) {
            return List.of();
        }
        CachedQuads cached = QUAD_CACHE.get(key);
        if (cached != null && cached.model() == model) {
            return cached.quads();
        }
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(RandomSource.create(MODEL_SEED), parts);
        List<BakedQuad> quads = new ArrayList<>();
        for (BlockStateModelPart part : parts) {
            for (Direction direction : Direction.values()) {
                quads.addAll(part.getQuads(direction));
            }
            quads.addAll(part.getQuads(null));
        }
        List<BakedQuad> immutable = List.copyOf(quads);
        QUAD_CACHE.put(key, new CachedQuads(model, immutable));
        return immutable;
    }
}
