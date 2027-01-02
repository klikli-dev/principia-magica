// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.client.render.workplace;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.workshop.MarkerRow;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorIcon;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

public final class WorkplaceRenderTypes {

    private static final Identifier RIBBON_VERTEX_SHADER = PrincipiaMagica.loc("core/workplace_ribbon");
    private static final Identifier RIBBON_FRAGMENT_SHADER = PrincipiaMagica.loc("core/workplace_ribbon");
    private static final Identifier FILL_FRAGMENT_SHADER = PrincipiaMagica.loc("core/workplace_fill");
    private static final Identifier GLYPH_FRAGMENT_SHADER = PrincipiaMagica.loc("core/workplace_glyph");

    /**
     * Placeholder glyph art, a white texture that is tinted by the vertex colour.
     */
    public static final Identifier GLYPH_TEXTURE = PrincipiaMagica.loc("textures/misc/kudurru_glyph.png");

    /**
     * The white strokes, dark disc and cutout silhouette of the Seal of Ma'at, tinted in the translucent icon pipeline.
     */
    public static final Identifier WARD_SEAL_TEXTURE = PrincipiaMagica.loc("textures/misc/ward_seal.png");

    /**
     * Glowing camera-facing ribbons (zone edges, link frames, rune rings). Additive, depth tested, no depth write.
     */
    public static final RenderPipeline RIBBON_PIPELINE = pipeline("ribbon", RIBBON_FRAGMENT_SHADER, BlendFunction.ADDITIVE, false);

    /**
     * Same ribbon shader with dashes flowing along the ribbon, used for the work target beam.
     */
    public static final RenderPipeline BEAM_PIPELINE = pipeline("beam", RIBBON_FRAGMENT_SHADER, BlendFunction.ADDITIVE, true);

    /**
     * The workshop's glow, see {@link #WORKSHOP_GLOW}: the ribbon shader keeps the hue of the colour and blends translucently. Additive light on a
     * bright daylight sky clips to white, so a gold drawn additively reads as white by day.
     */
    public static final RenderPipeline WORKSHOP_GLOW_PIPELINE = pipeline("workshop_glow", RIBBON_FRAGMENT_SHADER, BlendFunction.TRANSLUCENT, false,
            "WORKSHOP_GLOW", CompareOp.LESS_THAN_OR_EQUAL);

    /**
     * X-ray variant of {@link #WORKSHOP_GLOW_PIPELINE}: drawn without depth testing so linked containers glow gold through blocks during world pick mode.
     */
    public static final RenderPipeline WORKSHOP_GLOW_XRAY_PIPELINE = pipeline("workshop_glow_xray", RIBBON_FRAGMENT_SHADER, BlendFunction.TRANSLUCENT,
            false, "WORKSHOP_GLOW", CompareOp.ALWAYS_PASS);

    /**
     * Very faint, static translucent zone faces.
     */
    public static final RenderPipeline FILL_PIPELINE = pipeline("fill", FILL_FRAGMENT_SHADER, BlendFunction.TRANSLUCENT, false);

    /**
     * X-ray variant of {@link #FILL_PIPELINE}: the pick-mode glow's faces, drawn through blocks without depth testing.
     */
    public static final RenderPipeline FILL_XRAY_PIPELINE = pipeline("fill_xray", FILL_FRAGMENT_SHADER, BlendFunction.TRANSLUCENT, false,
            "FILL_XRAY", CompareOp.ALWAYS_PASS);

    /**
     * Textured, unlit glyph decals carved on block faces. Additive, so the glyphs glow. Depth tested.
     */
    public static final RenderPipeline GLYPH_PIPELINE = glyphPipeline("glyph", CompareOp.LESS_THAN_OR_EQUAL, BlendFunction.ADDITIVE);

    /**
     * Same glyph shader without depth testing, so the corner glyphs stay visible and can be seen through terrain.
     */
    public static final RenderPipeline GLYPH_XRAY_PIPELINE = glyphPipeline("glyph_xray", CompareOp.ALWAYS_PASS, BlendFunction.ADDITIVE);

    /**
     * Coloured role and marker icons (supply, deposit, intake, sorted, catch-all, delivery, pickup): the art in its own colours, fully lit.
     * Translucent, not additive: additive blending adds the texture over the scene, so a coloured icon washes out toward white and pink on a bright sky.
     */
    public static final RenderPipeline ICON_PIPELINE = glyphPipeline("icon", CompareOp.LESS_THAN_OR_EQUAL, BlendFunction.TRANSLUCENT);

    /**
     * X-ray variant of {@link #ICON_PIPELINE}, for the delivery and pickup symbols in pick mode.
     */
    public static final RenderPipeline ICON_XRAY_PIPELINE = glyphPipeline("icon_xray", CompareOp.ALWAYS_PASS, BlendFunction.TRANSLUCENT);

    public static final RenderType RIBBON = create("principiamagica_workplace_ribbon", RIBBON_PIPELINE);
    public static final RenderType BEAM = create("principiamagica_workplace_beam", BEAM_PIPELINE);
    public static final RenderType WORKSHOP_GLOW = create("principiamagica_workplace_workshop_glow", WORKSHOP_GLOW_PIPELINE);
    public static final RenderType WORKSHOP_GLOW_XRAY = create("principiamagica_workplace_workshop_glow_xray", WORKSHOP_GLOW_XRAY_PIPELINE);
    public static final RenderType FILL = create("principiamagica_workplace_fill", FILL_PIPELINE);
    public static final RenderType FILL_XRAY = create("principiamagica_workplace_fill_xray", FILL_XRAY_PIPELINE);
    public static final RenderType GLYPH = createTextured("principiamagica_workplace_glyph", GLYPH_PIPELINE, GLYPH_TEXTURE);
    public static final RenderType GLYPH_XRAY = createTextured("principiamagica_workplace_glyph_xray", GLYPH_XRAY_PIPELINE, GLYPH_TEXTURE);

    /**
     * Tinted Seal of Ma'at decal in the translucent icon pipeline: keeps its hue over bright surfaces instead of
     * clipping to white, used for the Casting Stylus ward hit and seal mark effects.
     */
    public static final RenderType WARD_SEAL = createTextured("principiamagica_workplace_ward_seal", ICON_PIPELINE, WARD_SEAL_TEXTURE);

    /**
     * The white Travel Anchor glyph, tinted by the vertex colour and drawn through blocks as an x-ray marker. Uses the
     * translucent icon pipeline, not the additive glyph pipeline: additive blending clips every anchor colour toward
     * white on a bright sky (and washes the lifted grey of a near-black anchor into the sky entirely), so the marker
     * would not show its configured colour.
     */
    public static final Identifier TRAVEL_ANCHOR_GLYPH_TEXTURE = PrincipiaMagica.loc("textures/misc/travel_anchor_glyph.png");
    public static final RenderType TRAVEL_ANCHOR_GLYPH_XRAY = createTextured("principiamagica_travel_anchor_glyph_xray",
            ICON_XRAY_PIPELINE, TRAVEL_ANCHOR_GLYPH_TEXTURE);

    /**
     * X-ray render types for the 24 Travel Anchor icons, referencing the exact same PNG files in
     * {@code textures/gui/sprites/anchor_icon/} with no duplication.
     */
    private static final Map<PassageAnchorIcon, RenderType> TRAVEL_ANCHOR_ICONS_XRAY = createAnchorIconRenderTypes();

    private static Map<PassageAnchorIcon, RenderType> createAnchorIconRenderTypes() {
        Map<PassageAnchorIcon, RenderType> map = new EnumMap<>(PassageAnchorIcon.class);
        for (PassageAnchorIcon icon : PassageAnchorIcon.values()) {
            map.put(icon, createTextured("principiamagica_travel_anchor_icon_" + icon.id() + "_xray",
                    ICON_XRAY_PIPELINE, icon.texture()));
        }
        return map;
    }

    public static RenderType travelAnchorIconXray(PassageAnchorIcon icon) {
        return TRAVEL_ANCHOR_ICONS_XRAY.getOrDefault(icon, TRAVEL_ANCHOR_ICONS_XRAY.get(PassageAnchorIcon.ANCHOR));
    }

    /**
     * The role icons that float over linked containers: the same art as the Job tab's icons.
     */
    public static final Identifier SUPPLY_ICON_TEXTURE = MarkerRow.RoleIcon.SUPPLY.texture();
    public static final Identifier DEPOSIT_ICON_TEXTURE = MarkerRow.RoleIcon.DEPOSIT.texture();
    public static final Identifier INTAKE_ICON_TEXTURE = MarkerRow.RoleIcon.INTAKE.texture();
    public static final Identifier SORTED_ICON_TEXTURE = MarkerRow.RoleIcon.SORTED.texture();
    public static final Identifier CATCH_ALL_ICON_TEXTURE = MarkerRow.RoleIcon.CATCH_ALL.texture();
    public static final Identifier DELIVERY_ICON_TEXTURE = PrincipiaMagica.loc("textures/gui/sprites/golem/icon_delivery.png");
    public static final Identifier TO_PLAYER_ICON_TEXTURE = PrincipiaMagica.loc("textures/gui/sprites/golem/icon_to_player.png");

    public static final RenderType SUPPLY_ICON = createTextured("principiamagica_workplace_icon_supply", ICON_PIPELINE, SUPPLY_ICON_TEXTURE);
    public static final RenderType DEPOSIT_ICON = createTextured("principiamagica_workplace_icon_deposit", ICON_PIPELINE, DEPOSIT_ICON_TEXTURE);
    public static final RenderType INTAKE_ICON = createTextured("principiamagica_workplace_icon_intake", ICON_PIPELINE, INTAKE_ICON_TEXTURE);
    public static final RenderType SORTED_ICON = createTextured("principiamagica_workplace_icon_sorted", ICON_PIPELINE, SORTED_ICON_TEXTURE);
    public static final RenderType CATCH_ALL_ICON = createTextured("principiamagica_workplace_icon_catch_all", ICON_PIPELINE, CATCH_ALL_ICON_TEXTURE);
    public static final RenderType DELIVERY_ICON = createTextured("principiamagica_workplace_icon_delivery", ICON_PIPELINE, DELIVERY_ICON_TEXTURE);
    public static final RenderType TO_PLAYER_ICON = createTextured("principiamagica_workplace_icon_to_player", ICON_PIPELINE, TO_PLAYER_ICON_TEXTURE);
    public static final RenderType DELIVERY_ICON_XRAY = createTextured("principiamagica_workplace_icon_delivery_xray", ICON_XRAY_PIPELINE, DELIVERY_ICON_TEXTURE);
    public static final RenderType TO_PLAYER_ICON_XRAY = createTextured("principiamagica_workplace_icon_to_player_xray", ICON_XRAY_PIPELINE, TO_PLAYER_ICON_TEXTURE);

    private WorkplaceRenderTypes() {
    }

    public static void onRegisterRenderPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(RIBBON_PIPELINE);
        event.registerPipeline(BEAM_PIPELINE);
        event.registerPipeline(WORKSHOP_GLOW_PIPELINE);
        event.registerPipeline(WORKSHOP_GLOW_XRAY_PIPELINE);
        event.registerPipeline(FILL_PIPELINE);
        event.registerPipeline(FILL_XRAY_PIPELINE);
        event.registerPipeline(GLYPH_PIPELINE);
        event.registerPipeline(GLYPH_XRAY_PIPELINE);
        event.registerPipeline(ICON_PIPELINE);
        event.registerPipeline(ICON_XRAY_PIPELINE);
    }

    private static RenderPipeline glyphPipeline(String name, CompareOp depthTest, BlendFunction blend) {
        return RenderPipeline.builder()
                .withLocation(PrincipiaMagica.loc("pipeline/workplace_" + name))
                .withVertexShader(RIBBON_VERTEX_SHADER)
                .withFragmentShader(GLYPH_FRAGMENT_SHADER)
                .withSampler("Sampler0")
                .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                .withUniform("Fog", UniformType.UNIFORM_BUFFER)
                .withUniform("Globals", UniformType.UNIFORM_BUFFER)
                .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
                .withColorTargetState(new ColorTargetState(blend))
                .withCull(false)
                .withDepthStencilState(new DepthStencilState(depthTest, false))
                .build();
    }

    private static RenderPipeline pipeline(String name, Identifier fragmentShader, BlendFunction blend, boolean dashed) {
        return pipeline(name, fragmentShader, blend, dashed, null, CompareOp.LESS_THAN_OR_EQUAL);
    }

    private static RenderPipeline pipeline(String name, Identifier fragmentShader, BlendFunction blend, boolean dashed, @Nullable String define,
                                           CompareOp depthTest) {
        RenderPipeline.Builder builder = RenderPipeline.builder()
                .withLocation(PrincipiaMagica.loc("pipeline/workplace_" + name))
                .withVertexShader(RIBBON_VERTEX_SHADER)
                .withFragmentShader(fragmentShader)
                .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                .withUniform("Fog", UniformType.UNIFORM_BUFFER)
                .withUniform("Globals", UniformType.UNIFORM_BUFFER)
                .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
                .withColorTargetState(new ColorTargetState(blend))
                .withCull(false)
                .withDepthStencilState(new DepthStencilState(depthTest, false));

        if (dashed) {
            builder.withShaderDefine("DASHED");
        }

        if (define != null) {
            builder.withShaderDefine(define);
        }

        return builder.build();
    }

    private static RenderType create(String name, RenderPipeline pipeline) {
        RenderSetup setup = RenderSetup.builder(pipeline)
                .bufferSize(RenderType.TRANSIENT_BUFFER_SIZE)
                .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
                .createRenderSetup();
        return RenderType.create(name, setup);
    }

    private static RenderType createTextured(String name, RenderPipeline pipeline, Identifier texture) {
        RenderSetup setup = RenderSetup.builder(pipeline)
                .withTexture("Sampler0", texture)
                .bufferSize(RenderType.TRANSIENT_BUFFER_SIZE)
                .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
                .createRenderSetup();
        return RenderType.create(name, setup);
    }
}
