// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.libation.client.ClayPhialRenderState.PrincipleMark;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.libation.item.ClayPhialItem;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Draws a fired clay phial, modelled on the alchemical derivative renderer of Theurgy.
 * <p>
 * An empty phial is the open body. A phial holding a libation is the closed body with the label painted on the belly. A chain
 * of one link shows the icon of its principle on the label, and a longer chain shows one pixel per principle on the label,
 * in chain order, each coloured with its principle. Shift in the GUI shows the principles' icons as a grid instead of the
 * phial.
 * <p>
 * The body is a dummy item (flat model) drawn in the same pose. The principle icon is a raw texture, so it is drawn as a
 * custom quad with its outline. The label pixels are quads of a white texture, tinted by the vertex colour.
 */
public class ClayPhialRenderer implements SpecialModelRenderer<ClayPhialRenderState> {

    /**
     * Whether holding shift shows the principle at full size. Disabled outside the GUI.
     */
    private final boolean shiftView;

    public ClayPhialRenderer(boolean shiftView) {
        this.shiftView = shiftView;
    }

    private static final float PIXEL = 1f / 16f;

    /**
     * The cream label on the belly of the labeled body, in canvas pixels: columns {@link #LABEL_LEFT} to
     * {@link #LABEL_LEFT} + {@link #LABEL_COLUMNS} − 1, rows {@link #LABEL_TOP} to {@link #LABEL_TOP} + {@link #LABEL_ROWS} − 1.
     * The label is centred on canvas x 8 and y 11.
     */
    private static final int LABEL_LEFT = 5;
    private static final int LABEL_TOP = 9;
    private static final int LABEL_COLUMNS = 6;
    private static final int LABEL_ROWS = 4;

    /**
     * Each principle is one pixel of the label, so a label fits this many principles. Longer chains are clipped.
     */
    private static final int LABEL_CAPACITY = LABEL_COLUMNS * LABEL_ROWS;

    /**
     * The canvas centre, in canvas pixels. Canvas pixels are converted to block units from it.
     */
    private static final float CANVAS_CENTRE = 8f;

    /**
     * A plain white texture. The label pixels are quads of this texture, tinted by the principle colour in the vertices.
     */
    private static final Identifier WHITE_TEXTURE = PrincipiaMagica.loc("textures/misc/white.png");

    /**
     * Front face of the body, in block units from the item centre. An item/generated body is extruded over z 7.5 to 8.5
     * of 16 model units. The item centre is at 8, so the front face is 0.5 px in front of it. The body is drawn with
     * {@code ItemDisplayContext.NONE}, which uses {@code ItemTransform.NO_TRANSFORM}, and that adds a
     * {@code translate(-0.5)} that cancels our {@code translate(0.5)} in {@link #submit}.
     */
    private static final float BODY_FRONT_Z = 0.5f * PIXEL;

    /**
     * Label pixels sit 0.002 block in front of the body face, so they do not z-fight with it.
     */
    private static final float PIXEL_Z = BODY_FRONT_Z + 0.002f;

    /**
     * The icon of a single-link chain sits on the label, centred 3.25 px below the item centre, which is canvas y 11.25.
     */
    private static final float ICON_OFFSET_Y = -3.25f * PIXEL;

    /**
     * Principle icon at 0.252 of the canvas, which is about 4 px. The outline is one texel of the icon, so it follows.
     */
    private static final float ICON_SCALE = 0.252f;

    /**
     * The icon of a single-link chain sits 0.002 block in front of the body face, and its outline 0.001 block behind the icon.
     */
    private static final float ICON_OUTLINE_Z = BODY_FRONT_Z + 0.001f;
    private static final float ICON_Z = BODY_FRONT_Z + 0.002f;

    /**
     * Share of its grid cell that a principle icon fills in the shift grid. The rest is the gap around it.
     */
    private static final float GRID_ICON_FILL = 0.9f;

    /**
     * The shift grid replaces the body, so its icons sit at the origin, with the outline 0.001 block behind them.
     */
    private static final float GRID_ICON_Z = 0f;
    private static final float GRID_OUTLINE_Z = GRID_ICON_Z - 0.001f;

    /**
     * Colour of the outline. It multiplies the principle texture, so it is a dark silhouette.
     */
    private static final int OUTLINE_COLOR = 0xFF2B1D14;

    /**
     * Colour of the icon itself. White leaves the texture unchanged.
     */
    private static final int ICON_COLOR = 0xFFFFFFFF;

    /**
     * Principle textures by their icon texture id, cached so that each frame only looks them up.
     */
    private static final Function<Identifier, Identifier> PRINCIPLE_TEXTURE = Util.memoize(Principle::texture);

    @Override
    public void submit(@Nullable ClayPhialRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int light, int overlay, boolean hasFoil, int outlineColor) {
        if (state == null) return;

        // The base model has no elements, so the origin is the corner of the unit cube. Move it to the centre so that the
        // sub-items are centred.
        poseStack.translate(0.5f, 0.5f, 0.5f);

        // Shift in the GUI shows the principles as a grid of icons instead of the phial.
        List<PrincipleMark> principles = state.principles();
        if (state.shiftDown() && !principles.isEmpty()) {
            this.submitGrid(principles, poseStack, submitNodeCollector, light, overlay);
            return;
        }

        // Empty phials are open. Phials holding a principle use the body with the label painted on.
        Item body = principles.isEmpty() ? ItemRegistry.CLAY_PHIAL_OPEN_ICON.get() : ItemRegistry.CLAY_PHIAL_LABELED_ICON.get();
        this.submitItem(new ItemStack(body), ItemDisplayContext.NONE, poseStack, submitNodeCollector, light, overlay, outlineColor);

        if (principles.isEmpty()) return;

        if (principles.size() == 1) {
            // A single link is one principle, so its icon fills the label as it did before the label pixels.
            this.submitIcon(principles.getFirst().texture(), ICON_SCALE, 0f, ICON_OFFSET_Y, ICON_OUTLINE_Z, ICON_Z, poseStack, submitNodeCollector, light, overlay);
            return;
        }

        this.submitLabel(principles, poseStack, submitNodeCollector, light, overlay);
    }

    /**
     * Draws one pixel per principle on the label, in chain order. The label fills row by row, from the top, and each row is
     * centred. Principles beyond {@link #LABEL_CAPACITY} are not drawn.
     */
    private void submitLabel(List<PrincipleMark> principles, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int light, int overlay) {
        int count = Math.min(principles.size(), LABEL_CAPACITY);
        int rows = (count + LABEL_COLUMNS - 1) / LABEL_COLUMNS;
        // Rows are centred vertically on the label, the first row is the upper one.
        int firstRow = LABEL_TOP + (LABEL_ROWS - rows) / 2;

        submitNodeCollector.submitCustomGeometry(poseStack, RenderTypes.itemCutout(WHITE_TEXTURE), (pose, buffer) -> {
            for (int index = 0; index < count; index++) {
                int row = index / LABEL_COLUMNS;
                int inRow = Math.min(LABEL_COLUMNS, count - row * LABEL_COLUMNS);
                int column = (LABEL_COLUMNS - inRow) / 2 + index % LABEL_COLUMNS;

                float left = canvasToBlockX(LABEL_LEFT + column);
                float top = canvasToBlockY(firstRow + row);
                // The pixel is one canvas pixel wide and high.
                addQuad(pose, buffer, left, top - PIXEL, left + PIXEL, top, PIXEL_Z,
                        0xFF000000 | principles.get(index).color(), light, overlay);
            }
        });
    }

    /**
     * @return the block x of a canvas x, measured from the item centre.
     */
    private static float canvasToBlockX(int canvasX) {
        return (canvasX - CANVAS_CENTRE) * PIXEL;
    }

    /**
     * @return the block y of a canvas y, measured from the item centre. Canvas y grows downwards, block y upwards.
     */
    private static float canvasToBlockY(int canvasY) {
        return (CANVAS_CENTRE - canvasY) * PIXEL;
    }

    private void submitItem(ItemStack itemStack, ItemDisplayContext displayContext, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int light, int overlay, int outlineColor) {
        ItemStackRenderState renderState = new ItemStackRenderState();
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.getItemModelResolver().updateForTopItem(renderState, itemStack, displayContext, minecraft.level, null, 0);
        renderState.submit(poseStack, submitNodeCollector, light, overlay, outlineColor);
    }

    /**
     * Draws the principles as a grid that fills the icon space, in chain order. The grid has {@code ceil(sqrt(n))} columns
     * and as many rows as needed, so one principle fills the space, two sit side by side and three or four form a 2×2 grid.
     * Each icon fills {@link #GRID_ICON_FILL} of its cell and rows are centred, so a short last row is centred too.
     */
    private void submitGrid(List<PrincipleMark> principles, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int light, int overlay) {
        int count = principles.size();
        int columns = (int) Math.ceil(Math.sqrt(count));
        int rows = (count + columns - 1) / columns;
        float cell = 1f / columns;
        float size = cell * GRID_ICON_FILL;
        float top = rows * cell / 2f;

        for (int index = 0; index < count; index++) {
            int row = index / columns;
            int inRow = Math.min(columns, count - row * columns);
            int column = index % columns;
            float left = -inRow * cell / 2f;
            float centreX = left + (column + 0.5f) * cell;
            float centreY = top - (row + 0.5f) * cell;
            this.submitIcon(principles.get(index).texture(), size, centreX, centreY, GRID_OUTLINE_Z, GRID_ICON_Z, poseStack, submitNodeCollector, light, overlay);
        }
    }

    /**
     * Draws the principle icon as a square of the given size, centred on the given point, with a one-texel dark outline
     * behind it. The outline is eight copies of the square, offset by one texel of the icon in each direction, so the
     * outline is one texel of the principle texture wide. All copies go into one buffer.
     * <p>
     * The icon uses the item cutout render type, like item quads, so it uses the item light and overlay.
     *
     * @param centreX  the x of the centre, in block units from the item centre
     * @param centreY  the y of the centre, in block units from the item centre
     * @param outlineZ the z of the outline quads, in block units from the item centre
     * @param iconZ    the z of the icon quad, in block units from the item centre
     */
    private void submitIcon(Identifier texture, float size, float centreX, float centreY, float outlineZ, float iconZ, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int light, int overlay) {
        RenderType renderType = RenderTypes.itemCutout(texture);
        float half = size / 2f;
        float texel = size / 16f;

        submitNodeCollector.submitCustomGeometry(poseStack, renderType, (pose, buffer) -> {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    if (dx == 0 && dy == 0) continue;
                    addPrincipleQuad(pose, buffer, centreX + dx * texel, centreY + dy * texel, half, outlineZ, OUTLINE_COLOR, light, overlay);
                }
            }
            addPrincipleQuad(pose, buffer, centreX, centreY, half, iconZ, ICON_COLOR, light, overlay);
        });
    }

    /**
     * Adds one square facing the viewer (+Z), centred on (centreX, centreY) at depth z. The texture's top row is at the top.
     */
    private static void addPrincipleQuad(PoseStack.Pose pose, VertexConsumer buffer, float centreX, float centreY, float half, float z, int color, int light, int overlay) {
        addQuad(pose, buffer, centreX - half, centreY - half, centreX + half, centreY + half, z, color, light, overlay);
    }

    /**
     * Adds one quad facing the viewer (+Z) spanning the given block coordinates at depth z, with the whole texture on it. The
     * texture's top row is at the top.
     */
    private static void addQuad(PoseStack.Pose pose, VertexConsumer buffer, float left, float bottom, float right, float top, float z, int color, int light, int overlay) {
        addPrincipleVertex(pose, buffer, left, top, z, 0f, 0f, color, light, overlay);
        addPrincipleVertex(pose, buffer, left, bottom, z, 0f, 1f, color, light, overlay);
        addPrincipleVertex(pose, buffer, right, bottom, z, 1f, 1f, color, light, overlay);
        addPrincipleVertex(pose, buffer, right, top, z, 1f, 0f, color, light, overlay);
    }

    /**
     * Supplies every element of the item cutout vertex format (position, colour, UV0, UV1 overlay, UV2 light, normal).
     * Missing elements make the buffer fail when the vertex is ended.
     */
    private static void addPrincipleVertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color, int light, int overlay) {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(overlay)
                .setLight(light)
                .setNormal(pose, 0f, 0f, 1f);
    }

    @Override
    public @Nullable ClayPhialRenderState extractArgument(ItemStack stack) {
        if (stack.isEmpty()) return null;

        Libation stored = ClayPhialItem.getStored(stack);
        boolean shiftDown = this.shiftView && Minecraft.getInstance().hasShiftDown();
        return new ClayPhialRenderState(marksOf(stored), shiftDown);
    }

    /**
     * @return one mark per link of the libation's chain, in chain order. Multiplicity is not represented. Empty if the libation is empty.
     */
    private static List<PrincipleMark> marksOf(Libation libation) {
        List<Link> links = libation.chain().links();
        if (links.isEmpty()) return List.of();

        List<PrincipleMark> marks = new ArrayList<>(links.size());
        for (Link link : links) {
            Principle principle = link.principle().value();
            Identifier id = PrincipiaMagicaRegistries.PRINCIPLE.getKey(principle);
            marks.add(new PrincipleMark(PRINCIPLE_TEXTURE.apply(id), principle.color()));
        }
        return marks;
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        output.accept(new Vector3f(-0.5f, -0.5f, -0.5f));
        output.accept(new Vector3f(0.5f, 0.5f, 0.5f));
    }

    /**
     * @param shiftView whether holding shift shows the principle at full size. Only the GUI uses this, so the item
     *                  definition enables it for the GUI display context only.
     */
    public record Unbaked(boolean shiftView) implements SpecialModelRenderer.Unbaked<ClayPhialRenderState> {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.BOOL.optionalFieldOf("shift_view", false).forGetter(Unbaked::shiftView)
        ).apply(instance, Unbaked::new));

        @Override
        public @Nullable SpecialModelRenderer<ClayPhialRenderState> bake(SpecialModelRenderer.BakingContext context) {
            return new ClayPhialRenderer(this.shiftView);
        }

        @Override
        public MapCodec<? extends SpecialModelRenderer.Unbaked<ClayPhialRenderState>> type() {
            return MAP_CODEC;
        }
    }
}
