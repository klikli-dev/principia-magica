// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.client;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceRenderTypes;
import com.klikli_dev.principiamagica.content.meridian.ray.MeridianRayGeometry;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

import java.util.LinkedHashMap;
import java.util.SequencedMap;

/**
 * Render types and quad helpers for the Meridian Dais caustics, optical rays, and brass sighting rings.
 * The optical rays have their own pipeline and shader so the shared {@link WorkplaceRenderTypes} golem visuals stay
 * untouched.
 */
public final class MeridianRenderTypes {

    public static final Identifier CAUSTIC_TEXTURE = PrincipiaMagica.loc("textures/misc/meridian_caustic.png");
    private static final Identifier RAY_SHADER = PrincipiaMagica.loc("core/meridian_ray");

    public static final RenderType CAUSTIC = RenderType.create("principiamagica_meridian_caustic",
            RenderSetup.builder(WorkplaceRenderTypes.GLYPH_PIPELINE)
                    .withTexture("Sampler0", CAUSTIC_TEXTURE)
                    .bufferSize(RenderType.TRANSIENT_BUFFER_SIZE)
                    .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
                    .createRenderSetup());

    /**
     * Meridian light rays. Translucent (not additive) so warm solar and charged colours keep their hue against a bright
     * daytime sky, depth tested and without depth writes, with a procedural profile that shapes ribbons, motes and
     * arrival glows.
     */
    public static final RenderPipeline RAY_PIPELINE = RenderPipeline.builder()
            .withLocation(PrincipiaMagica.loc("pipeline/meridian_ray"))
            .withVertexShader(RAY_SHADER)
            .withFragmentShader(RAY_SHADER)
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withUniform("Fog", UniformType.UNIFORM_BUFFER)
            .withUniform("Globals", UniformType.UNIFORM_BUFFER)
            .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withCull(false)
            .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false))
            .build();

    public static final RenderType RAY = RenderType.create("principiamagica_meridian_ray",
            RenderSetup.builder(RAY_PIPELINE)
                    .bufferSize(RenderType.TRANSIENT_BUFFER_SIZE)
                    .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
                    .createRenderSetup());

    public static final RenderType BEAM = WorkplaceRenderTypes.BEAM;
    public static final RenderType RIBBON = WorkplaceRenderTypes.RIBBON;
    public static final RenderType GLOW = WorkplaceRenderTypes.WORKSHOP_GLOW;

    private static final int BUFFER_SIZE = 1536;

    private MeridianRenderTypes() {
    }

    public static void onRegisterRenderPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(RAY_PIPELINE);
    }

    /**
     * Copies one built ray mesh into the vertex consumer of {@link #RAY}.
     */
    public static void emitRay(VertexConsumer consumer, PoseStack.Pose pose, MeridianRayGeometry.Mesh mesh) {
        float[] vertices = mesh.vertices();
        int count = mesh.vertexCount();
        int index = 0;
        for (int vertex = 0; vertex < count; vertex++) {
            consumer.addVertex(pose, vertices[index], vertices[index + 1], vertices[index + 2])
                    .setColor(vertices[index + 5], vertices[index + 6], vertices[index + 7], vertices[index + 8])
                    .setUv(vertices[index + 3], vertices[index + 4]);
            index += MeridianRayGeometry.FLOATS_PER_VERTEX;
        }
    }

    public static MultiBufferSource.BufferSource newBufferSource() {
        SequencedMap<RenderType, ByteBufferBuilder> fixed = new LinkedHashMap<>();
        fixed.put(CAUSTIC, new ByteBufferBuilder(BUFFER_SIZE));
        fixed.put(BEAM, new ByteBufferBuilder(BUFFER_SIZE));
        fixed.put(RIBBON, new ByteBufferBuilder(BUFFER_SIZE));
        fixed.put(GLOW, new ByteBufferBuilder(BUFFER_SIZE));
        fixed.put(RAY, new ByteBufferBuilder(BUFFER_SIZE));
        return MultiBufferSource.immediateWithBuffers(fixed, new ByteBufferBuilder(BUFFER_SIZE));
    }

    public static int argb(int rgb, float alpha) {
        int a = Mth.clamp(Math.round(alpha * 255.0F), 0, 255);
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    public static void flatQuad(VertexConsumer consumer, PoseStack.Pose pose, float cx, float cy, float cz,
                                float halfSize, float yawRad, int color) {
        float cos = (float) Math.cos(yawRad);
        float sin = (float) Math.sin(yawRad);
        float[] lx = {-halfSize, halfSize, halfSize, -halfSize};
        float[] lz = {-halfSize, -halfSize, halfSize, halfSize};
        float[] u = {0.0F, 1.0F, 1.0F, 0.0F};
        float[] v = {0.0F, 0.0F, 1.0F, 1.0F};
        for (int i = 0; i < 4; i++) {
            float rx = lx[i] * cos - lz[i] * sin;
            float rz = lx[i] * sin + lz[i] * cos;
            consumer.addVertex(pose, cx + rx, cy, cz + rz)
                    .setColor(color)
                    .setUv(u[i], v[i]);
        }
    }

    public static void beamSegment(VertexConsumer consumer, PoseStack.Pose pose, Vec3 from, Vec3 to,
                                   Vec3 cameraOffset, float halfWidth, int color, float vScale) {
        Vec3 dir = to.subtract(from);
        double len = dir.length();
        if (len < 1.0E-4) {
            return;
        }
        Vec3 nDir = dir.scale(1.0 / len);
        Vec3 mid = from.add(to).scale(0.5);
        Vec3 toCam = cameraOffset.subtract(mid);
        Vec3 side = nDir.cross(toCam);
        if (side.lengthSqr() < 1.0E-6) {
            side = new Vec3(0.0, 1.0, 0.0);
        } else {
            side = side.normalize();
        }
        Vec3 off = side.scale(halfWidth);

        float vEnd = (float) (len * vScale);
        // The ribbon shader expects x to be the distance along the beam and y across its width.
        addBeamVertex(consumer, pose, from.subtract(off), 0.0F, 0.0F, color);
        addBeamVertex(consumer, pose, from.add(off), 0.0F, 1.0F, color);
        addBeamVertex(consumer, pose, to.add(off), vEnd, 1.0F, color);
        addBeamVertex(consumer, pose, to.subtract(off), vEnd, 0.0F, color);
    }

    private static void addBeamVertex(VertexConsumer consumer, PoseStack.Pose pose, Vec3 p, float u, float v, int color) {
        consumer.addVertex(pose, (float) p.x, (float) p.y, (float) p.z)
                .setColor(color)
                .setUv(u, v);
    }

    /**
     * Draws a sight ring centred at {@code (cx, cy, cz)} whose plane is perpendicular to {@code normal}.
     * The basis is derived from the aim vector so every yaw and pitch is handled, including straight up and down.
     */
    public static void ringLoop(VertexConsumer consumer, PoseStack.Pose pose, float cx, float cy, float cz,
                                float radius, float thickness, int segments, Vec3 normal, int color) {
        Vec3 n = normal.lengthSqr() < 1.0E-8 ? new Vec3(0.0, 0.0, 1.0) : normal.normalize();
        Vec3 reference = Math.abs(n.y) > 0.99 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
        Vec3 u = n.cross(reference).normalize();
        Vec3 v = n.cross(u).normalize();
        for (int i = 0; i < segments; i++) {
            double a0 = (Math.PI * 2.0 * i) / segments;
            double a1 = (Math.PI * 2.0 * (i + 1)) / segments;
            Vec3 p0 = ringPoint(cx, cy, cz, radius, a0, u, v);
            Vec3 p1 = ringPoint(cx, cy, cz, radius, a1, u, v);
            Vec3 out0 = p0.subtract(cx, cy, cz).normalize().scale(thickness);
            Vec3 out1 = p1.subtract(cx, cy, cz).normalize().scale(thickness);
            Vec3 q0 = p0.add(out0);
            Vec3 q1 = p1.add(out1);
            addBeamVertex(consumer, pose, p0, 0.0F, 0.0F, color);
            addBeamVertex(consumer, pose, q0, 1.0F, 0.0F, color);
            addBeamVertex(consumer, pose, q1, 1.0F, 1.0F, color);
            addBeamVertex(consumer, pose, p1, 0.0F, 1.0F, color);
        }
    }

    private static Vec3 ringPoint(float cx, float cy, float cz, float radius, double angle, Vec3 u, Vec3 v) {
        double cos = Math.cos(angle) * radius;
        double sin = Math.sin(angle) * radius;
        return new Vec3(cx + u.x * cos + v.x * sin, cy + u.y * cos + v.y * sin, cz + u.z * cos + v.z * sin);
    }

    public static void ringLoop(VertexConsumer consumer, PoseStack.Pose pose, float cx, float cy, float cz,
                                float radius, float thickness, int segments, float tiltX, float tiltZ, int color) {
        float cosX = (float) Math.cos(tiltX);
        float sinX = (float) Math.sin(tiltX);
        float cosZ = (float) Math.cos(tiltZ);
        float sinZ = (float) Math.sin(tiltZ);
        for (int i = 0; i < segments; i++) {
            double a0 = (Math.PI * 2.0 * i) / segments;
            double a1 = (Math.PI * 2.0 * (i + 1)) / segments;
            Vec3 p0 = tiltedPoint(cx, cy, cz, (float) Math.cos(a0) * radius, 0.0F, (float) Math.sin(a0) * radius, cosX, sinX, cosZ, sinZ);
            Vec3 p1 = tiltedPoint(cx, cy, cz, (float) Math.cos(a1) * radius, 0.0F, (float) Math.sin(a1) * radius, cosX, sinX, cosZ, sinZ);
            Vec3 out0 = p0.subtract(cx, cy, cz).normalize().scale(thickness);
            Vec3 out1 = p1.subtract(cx, cy, cz).normalize().scale(thickness);
            Vec3 q0 = p0.add(out0);
            Vec3 q1 = p1.add(out1);
            addBeamVertex(consumer, pose, p0, 0.0F, 0.0F, color);
            addBeamVertex(consumer, pose, q0, 1.0F, 0.0F, color);
            addBeamVertex(consumer, pose, q1, 1.0F, 1.0F, color);
            addBeamVertex(consumer, pose, p1, 0.0F, 1.0F, color);
        }
    }

    private static Vec3 tiltedPoint(float cx, float cy, float cz, float x, float y, float z,
                                    float cosX, float sinX, float cosZ, float sinZ) {
        float y1 = y * cosX - z * sinX;
        float z1 = y * sinX + z * cosX;
        float x2 = x * cosZ - y1 * sinZ;
        float y2 = x * sinZ + y1 * cosZ;
        return new Vec3(cx + x2, cy + y2, cz + z1);
    }
}
