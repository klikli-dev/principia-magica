// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.client.render.workplace;

import com.klikli_dev.principiamagica.content.golem.workshop.MachineSide;
import com.klikli_dev.principiamagica.content.golem.workshop.MarkerRow;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashMap;
import java.util.SequencedMap;

/**
 * Builds the camera-facing ribbons, glyphs and faces used by the workplace elements. Positions are given in world
 * coordinates and converted to camera-relative coordinates here, so no large float values reach the GPU.
 */
public final class WorkplaceGeometry {

    private static final int BUFFER_SIZE = 1536;
    private static final float MIN_WIDTH = 0.02F;
    private static final float MAX_WIDTH = 0.12F;
    private static final float WIDTH_PER_BLOCK = 0.01F;
    private static final double DECAL_OFFSET = 0.01;

    /**
     * Corner index quads of a box, where bit 0 selects x, bit 1 y and bit 2 z of the corner (see {@link #boxCorner}).
     */
    private static final int[][] FACES = {{0, 2, 6, 4}, {1, 5, 7, 3}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 1, 3, 2}, {4, 6, 7, 5}};

    private final PoseStack.Pose pose;
    private final Vec3 camera;
    private final VertexConsumer ribbons;
    private final VertexConsumer glows;
    private final VertexConsumer glowsXray;
    private final VertexConsumer beams;
    private final VertexConsumer fills;
    private final VertexConsumer fillsXray;
    private final VertexConsumer decals;
    private final VertexConsumer xrayDecals;
    private final VertexConsumer supplyIcons;
    private final VertexConsumer depositIcons;
    private final VertexConsumer intakeIcons;
    private final VertexConsumer sortedIcons;
    private final VertexConsumer catchAllIcons;
    private final VertexConsumer deliveryIcons;
    private final VertexConsumer toPlayerIcons;
    private final VertexConsumer deliveryIconsXray;
    private final VertexConsumer toPlayerIconsXray;

    /**
     * @return a buffer source with a fixed buffer for each render type of the workplace geometry. The geometry asks for all of its render
     * types up front, which the shared vanilla buffer source does not support: requesting a second non-fixed render type ends the batch of
     * the previous one. Every user of this geometry draws through one of these, and ends its batch once per stage.
     */
    public static MultiBufferSource.BufferSource newBufferSource() {
        SequencedMap<RenderType, ByteBufferBuilder> fixed = new LinkedHashMap<>();
        fixed.put(WorkplaceRenderTypes.FILL, new ByteBufferBuilder(BUFFER_SIZE));
        fixed.put(WorkplaceRenderTypes.FILL_XRAY, new ByteBufferBuilder(BUFFER_SIZE));
        fixed.put(WorkplaceRenderTypes.BEAM, new ByteBufferBuilder(BUFFER_SIZE));
        fixed.put(WorkplaceRenderTypes.RIBBON, new ByteBufferBuilder(BUFFER_SIZE));
        fixed.put(WorkplaceRenderTypes.WORKSHOP_GLOW, new ByteBufferBuilder(BUFFER_SIZE));
        fixed.put(WorkplaceRenderTypes.WORKSHOP_GLOW_XRAY, new ByteBufferBuilder(BUFFER_SIZE));
        fixed.put(WorkplaceRenderTypes.GLYPH, new ByteBufferBuilder(BUFFER_SIZE));
        fixed.put(WorkplaceRenderTypes.GLYPH_XRAY, new ByteBufferBuilder(BUFFER_SIZE));
        fixed.put(WorkplaceRenderTypes.SUPPLY_ICON, new ByteBufferBuilder(BUFFER_SIZE));
        fixed.put(WorkplaceRenderTypes.DEPOSIT_ICON, new ByteBufferBuilder(BUFFER_SIZE));
        fixed.put(WorkplaceRenderTypes.INTAKE_ICON, new ByteBufferBuilder(BUFFER_SIZE));
        fixed.put(WorkplaceRenderTypes.SORTED_ICON, new ByteBufferBuilder(BUFFER_SIZE));
        fixed.put(WorkplaceRenderTypes.CATCH_ALL_ICON, new ByteBufferBuilder(BUFFER_SIZE));
        fixed.put(WorkplaceRenderTypes.DELIVERY_ICON, new ByteBufferBuilder(BUFFER_SIZE));
        fixed.put(WorkplaceRenderTypes.TO_PLAYER_ICON, new ByteBufferBuilder(BUFFER_SIZE));
        fixed.put(WorkplaceRenderTypes.DELIVERY_ICON_XRAY, new ByteBufferBuilder(BUFFER_SIZE));
        fixed.put(WorkplaceRenderTypes.TO_PLAYER_ICON_XRAY, new ByteBufferBuilder(BUFFER_SIZE));
        return MultiBufferSource.immediateWithBuffers(fixed, new ByteBufferBuilder(BUFFER_SIZE));
    }

    public WorkplaceGeometry(MultiBufferSource buffers, PoseStack.Pose pose, Vec3 camera) {
        this.pose = pose;
        this.camera = camera;
        this.ribbons = buffers.getBuffer(WorkplaceRenderTypes.RIBBON);
        this.glows = buffers.getBuffer(WorkplaceRenderTypes.WORKSHOP_GLOW);
        this.glowsXray = buffers.getBuffer(WorkplaceRenderTypes.WORKSHOP_GLOW_XRAY);
        this.beams = buffers.getBuffer(WorkplaceRenderTypes.BEAM);
        this.fills = buffers.getBuffer(WorkplaceRenderTypes.FILL);
        this.fillsXray = buffers.getBuffer(WorkplaceRenderTypes.FILL_XRAY);
        this.decals = buffers.getBuffer(WorkplaceRenderTypes.GLYPH);
        this.xrayDecals = buffers.getBuffer(WorkplaceRenderTypes.GLYPH_XRAY);
        this.supplyIcons = buffers.getBuffer(WorkplaceRenderTypes.SUPPLY_ICON);
        this.depositIcons = buffers.getBuffer(WorkplaceRenderTypes.DEPOSIT_ICON);
        this.intakeIcons = buffers.getBuffer(WorkplaceRenderTypes.INTAKE_ICON);
        this.sortedIcons = buffers.getBuffer(WorkplaceRenderTypes.SORTED_ICON);
        this.catchAllIcons = buffers.getBuffer(WorkplaceRenderTypes.CATCH_ALL_ICON);
        this.deliveryIcons = buffers.getBuffer(WorkplaceRenderTypes.DELIVERY_ICON);
        this.toPlayerIcons = buffers.getBuffer(WorkplaceRenderTypes.TO_PLAYER_ICON);
        this.deliveryIconsXray = buffers.getBuffer(WorkplaceRenderTypes.DELIVERY_ICON_XRAY);
        this.toPlayerIconsXray = buffers.getBuffer(WorkplaceRenderTypes.TO_PLAYER_ICON_XRAY);
    }

    public static int argb(int rgb, float alpha) {
        int a = Mth.clamp(Math.round(alpha * 255.0F), 0, 255);
        return a << 24 | rgb & 0xFFFFFF;
    }

    /**
     * Pulse factor in [min, 1] that oscillates with the given speed (radians per tick).
     */
    public static float pulse(double time, double speed, float min) {
        return min + (1.0F - min) * (0.5F + 0.5F * (float) Math.sin(time * speed));
    }

    public static boolean isWithin(Vec3 point, Vec3 camera, double rangeSqr) {
        return point.distanceToSqr(camera) <= rangeSqr;
    }

    public Vec3 camera() {
        return this.camera;
    }

    /**
     * Glowing camera-facing ribbon between two points, width scaled by distance to the camera.
     */
    public void ribbon(Vec3 from, Vec3 to, int argb) {
        this.segment(this.ribbons, from, to, this.width(from.add(to).scale(0.5)), argb);
    }

    /**
     * Same as {@link #ribbon}, but drawn with the dashed beam pipeline.
     */
    public void beam(Vec3 from, Vec3 to, int argb) {
        this.segment(this.beams, from, to, this.width(from.add(to).scale(0.5)), argb);
    }

    /**
     * Wireframe of a box made of camera-facing ribbons.
     */
    public void boxEdges(AABB box, int argb) {
        this.boxEdges(this.ribbons, box, argb);
    }

    /**
     * Glowing camera-facing ribbon drawn with the translucent workshop glow pipeline, see {@link WorkplaceRenderTypes#WORKSHOP_GLOW_PIPELINE}.
     */
    public void glowRibbon(Vec3 from, Vec3 to, int argb) {
        this.segment(this.glows, from, to, this.width(from.add(to).scale(0.5)), argb);
    }

    /**
     * Wireframe of a box made of the workshop glow ribbons, see {@link #glowRibbon}.
     */
    public void glowBoxEdges(AABB box, int argb) {
        this.boxEdges(this.glows, box, argb);
    }

    /**
     * Same as {@link #glowBoxEdges}, with the ribbons {@code widthScale} times as wide.
     */
    public void glowBoxEdges(AABB box, int argb, float widthScale) {
        this.boxEdges(this.glows, box, argb, widthScale);
    }

    /**
     * Wireframe of a box made of the x-ray workshop glow ribbons, drawn through blocks during world pick mode.
     */
    public void glowBoxEdgesXray(AABB box, int argb) {
        this.boxEdges(this.glowsXray, box, argb, 1.0F);
    }

    /**
     * Same as {@link #glowBoxEdgesXray}, with the ribbons {@code widthScale} times as wide: the pick-mode glow draws twice as wide.
     */
    public void glowBoxEdgesXray(AABB box, int argb, float widthScale) {
        this.boxEdges(this.glowsXray, box, argb, widthScale);
    }

    private void boxEdges(VertexConsumer target, AABB box, int argb) {
        this.boxEdges(target, box, argb, 1.0F);
    }

    private void boxEdges(VertexConsumer target, AABB box, int argb, float widthScale) {
        for (int i = 0; i < 8; i++) {
            for (int bit : new int[]{1, 2, 4}) {
                if ((i & bit) == 0) {
                    Vec3 from = boxCorner(box, i);
                    Vec3 to = boxCorner(box, i | bit);
                    this.segment(target, from, to, this.width(from.add(to).scale(0.5)) * widthScale, argb);
                }
            }
        }
    }

    /**
     * Faint translucent faces of a box.
     */
    public void boxFaces(AABB box, int argb) {
        for (int[] face : FACES) {
            for (int index : face) {
                this.vertex(this.fills, boxCorner(box, index), 0.0F, 0.0F, argb);
            }
        }
    }

    /**
     * Translucent faces of a box drawn through blocks, without depth testing: the pick-mode glow's fill. The box should sit slightly
     * outside the chest's own box so the faces never share a plane with it.
     */
    public void boxFacesXray(AABB box, int argb) {
        for (int[] face : FACES) {
            for (int index : face) {
                this.vertex(this.fillsXray, boxCorner(box, index), 0.0F, 0.0F, argb);
            }
        }
    }

    /**
     * Textured glyph decal lying flat on a face of a block, slightly off the face so it does not z-fight. Has no collision.
     */
    public void decal(BlockPos pos, Direction face, float size, int argb) {
        this.decal(this.decals, pos, face, size, argb);
    }

    /**
     * Same as {@link #decal}, but drawn without depth testing so it stays visible through terrain.
     */
    public void xrayDecal(BlockPos pos, Direction face, float size, int argb) {
        this.decal(this.xrayDecals, pos, face, size, argb);
    }

    /**
     * The two unit axes lying in a block face, for a shape drawn flat on it: the first is across the face, the second up or along it.
     *
     * @return the two axes, as {@code [across, up]}
     */
    private static Vec3[] planeAxes(Direction face) {
        if (face.getAxis() == Direction.Axis.Y) {
            return new Vec3[]{new Vec3(1.0, 0.0, 0.0), new Vec3(0.0, 0.0, 1.0)};
        }
        if (face.getAxis() == Direction.Axis.Z) {
            return new Vec3[]{new Vec3(1.0, 0.0, 0.0), new Vec3(0.0, 1.0, 0.0)};
        }
        return new Vec3[]{new Vec3(0.0, 0.0, 1.0), new Vec3(0.0, 1.0, 0.0)};
    }

    private void decal(VertexConsumer consumer, BlockPos pos, Direction face, float size, int argb) {
        Vec3 normal = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
        Vec3 centre = Vec3.atCenterOf(pos).add(normal.scale(0.5 + DECAL_OFFSET));
        Vec3[] axes = planeAxes(face);
        Vec3 u = axes[0];
        Vec3 v = axes[1];

        double half = size * 0.5;
        Vec3 du = u.scale(half);
        Vec3 dv = v.scale(half);
        this.vertex(consumer, centre.subtract(du).subtract(dv), 0.0F, 0.0F, argb);
        this.vertex(consumer, centre.subtract(du).add(dv), 0.0F, 1.0F, argb);
        this.vertex(consumer, centre.add(du).add(dv), 1.0F, 1.0F, argb);
        this.vertex(consumer, centre.add(du).subtract(dv), 1.0F, 0.0F, argb);
    }

    /**
     * The shape of a machine face's role, drawn flat on the face as ribbons, so the role reads without its colour: a square for a side with no role, a
     * V pointing down for input, and a caret pointing up for output. Depth tested, like the other ribbons.
     *
     * @param pos  the machine's position
     * @param face the face of the machine's block the shape lies on
     * @param size the width of the shape across the face, in blocks
     * @param role the face's role, see {@link MachineSide}
     * @param argb the colour of the shape
     */
    public void sideIcon(BlockPos pos, Direction face, float size, MachineSide role, int argb) {
        Vec3 normal = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
        Vec3 centre = Vec3.atCenterOf(pos).add(normal.scale(0.5 + DECAL_OFFSET));
        Vec3[] axes = planeAxes(face);
        Vec3 u = axes[0].scale(size * 0.5);
        Vec3 v = axes[1].scale(size * 0.5);
        float width = size * 0.12F;
        Vec3 bottomLeft = centre.subtract(u).subtract(v);
        Vec3 bottomRight = centre.add(u).subtract(v);
        Vec3 topRight = centre.add(u).add(v);
        Vec3 topLeft = centre.subtract(u).add(v);
        switch (role) {
            case ANY -> {
                this.segment(this.ribbons, bottomLeft, bottomRight, width, argb);
                this.segment(this.ribbons, bottomRight, topRight, width, argb);
                this.segment(this.ribbons, topRight, topLeft, width, argb);
                this.segment(this.ribbons, topLeft, bottomLeft, width, argb);
            }
            case INPUT -> {
                this.segment(this.ribbons, topLeft, centre.subtract(v), width, argb);
                this.segment(this.ribbons, centre.subtract(v), topRight, width, argb);
            }
            case OUTPUT -> {
                this.segment(this.ribbons, bottomLeft, centre.add(v), width, argb);
                this.segment(this.ribbons, centre.add(v), bottomRight, width, argb);
            }
        }
    }

    /**
     * Horizontal ring (in the XZ plane) of ribbon segments around the centre.
     */
    public void ring(Vec3 centre, double radius, double rotation, int segments, int argb) {
        double step = Math.PI * 2.0 / segments;
        Vec3 previous = centre.add(Math.cos(rotation) * radius, 0.0, Math.sin(rotation) * radius);
        for (int i = 1; i <= segments; i++) {
            double angle = rotation + step * i;
            Vec3 next = centre.add(Math.cos(angle) * radius, 0.0, Math.sin(angle) * radius);
            this.ribbon(previous, next, argb);
            previous = next;
        }
    }

    /**
     * Small 3D 3-axis cross marking an interactive box corner. Depth tested, so it is hidden behind terrain.
     */
    public void cornerNode(Vec3 centre, float size, int argb) {
        float width = size * 0.25F;
        double half = size * 0.5;
        this.segment(this.ribbons, centre.add(-half, 0.0, 0.0), centre.add(half, 0.0, 0.0), width, argb);
        this.segment(this.ribbons, centre.add(0.0, -half, 0.0), centre.add(0.0, half, 0.0), width, argb);
        this.segment(this.ribbons, centre.add(0.0, 0.0, -half), centre.add(0.0, 0.0, half), width, argb);
    }

    /**
     * Small cross glyph made of two diagonal crossing ribbons. Used to mark the active work target.
     */
    public void glyph(Vec3 centre, float size, int argb) {
        float width = size * 0.3F;
        double half = size * 0.5;
        double diagonal = half * Math.sqrt(0.5);
        this.segment(this.ribbons, centre.add(-diagonal, -diagonal, 0.0), centre.add(diagonal, diagonal, 0.0), width, argb);
        this.segment(this.ribbons, centre.add(-diagonal, diagonal, 0.0), centre.add(diagonal, -diagonal, 0.0), width, argb);
    }

    /**
     * Camera-facing textured quad of a container's role icon (supply, deposit, intake, sorted or catch-all). The art keeps its own colours, and the
     * argb only sets the alpha and the tint, so a missing container passes a red tint.
     */
    public void roleIcon(Vec3 centre, float size, MarkerRow.RoleIcon icon, int argb) {
        VertexConsumer consumer = switch (icon) {
            case SUPPLY -> this.supplyIcons;
            case DEPOSIT -> this.depositIcons;
            case INTAKE -> this.intakeIcons;
            case SORTED -> this.sortedIcons;
            case CATCH_ALL -> this.catchAllIcons;
        };
        this.billboardIcon(consumer, centre, size, argb);
    }

    /**
     * Camera-facing textured quad of a delivery or pickup marker icon, optionally drawn through blocks.
     */
    public void placeIcon(Vec3 centre, float size, boolean pickup, int argb, boolean xray) {
        VertexConsumer consumer = pickup
                ? (xray ? this.toPlayerIconsXray : this.toPlayerIcons)
                : (xray ? this.deliveryIconsXray : this.deliveryIcons);
        this.billboardIcon(consumer, centre, size, argb);
    }

    private void billboardIcon(VertexConsumer consumer, Vec3 centre, float size, int argb) {
        Vec3 toCamera = this.camera.subtract(centre);
        if (toCamera.lengthSqr() < 1.0E-10) {
            return;
        }

        Vec3 toCameraUnit = toCamera.normalize();
        Vec3 right = new Vec3(0.0, 1.0, 0.0).cross(toCameraUnit);
        if (right.lengthSqr() < 1.0E-10) {
            right = new Vec3(1.0, 0.0, 0.0);
        }

        right = right.normalize().scale(size * 0.5);
        Vec3 up = toCameraUnit.cross(right).normalize().scale(size * 0.5);
        this.vertex(consumer, centre.subtract(right).add(up), 0.0F, 0.0F, argb);
        this.vertex(consumer, centre.add(right).add(up), 1.0F, 0.0F, argb);
        this.vertex(consumer, centre.add(right).subtract(up), 1.0F, 1.0F, argb);
        this.vertex(consumer, centre.subtract(right).subtract(up), 0.0F, 1.0F, argb);
    }

    private float width(Vec3 point) {
        return Mth.clamp((float) point.distanceTo(this.camera) * WIDTH_PER_BLOCK, MIN_WIDTH, MAX_WIDTH);
    }

    private void segment(VertexConsumer consumer, Vec3 from, Vec3 to, float width, int argb) {
        Vec3 direction = to.subtract(from);
        double length = direction.length();
        if (length < 1.0E-6) {
            return;
        }

        Vec3 unit = direction.scale(1.0 / length);
        Vec3 toCamera = this.camera.subtract(from.add(to).scale(0.5));
        Vec3 side = unit.cross(toCamera);
        if (side.lengthSqr() < 1.0E-10) {
            side = unit.cross(Math.abs(unit.y) < 0.99 ? new Vec3(0.0, 1.0, 0.0) : new Vec3(1.0, 0.0, 0.0));
        }

        Vec3 offset = side.scale(width * 0.5 / side.length());
        float uvLength = (float) length;
        this.vertex(consumer, from.subtract(offset), 0.0F, 0.0F, argb);
        this.vertex(consumer, from.add(offset), 0.0F, 1.0F, argb);
        this.vertex(consumer, to.add(offset), uvLength, 1.0F, argb);
        this.vertex(consumer, to.subtract(offset), uvLength, 0.0F, argb);
    }

    private void vertex(VertexConsumer consumer, Vec3 position, float u, float v, int argb) {
        consumer.addVertex(this.pose, (float) (position.x - this.camera.x), (float) (position.y - this.camera.y), (float) (position.z - this.camera.z))
                .setUv(u, v)
                .setColor(argb);
    }

    public static Vec3 boxCorner(AABB box, int index) {
        return new Vec3(
                (index & 1) == 0 ? box.minX : box.maxX,
                (index & 2) == 0 ? box.minY : box.maxY,
                (index & 4) == 0 ? box.minZ : box.maxZ
        );
    }
}
