// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.libation.client.ClayPhialRenderState.PrincipleMark;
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
import java.util.function.Supplier;

/**
 * Draws a fired clay phial, modelled on the alchemical derivative renderer of Theurgy.
 * <p>
 * An empty phial is the open body. A phial holding a libation is the closed body with the label painted on the belly. A chain
 * of one link shows the icon of its principle on the label. A longer chain shows a ticker on the label: the icons of its
 * principles in chain order, one at a time, sliding through the label in time with the animated colour of the chain.
 * Shift in the GUI shows the principles' icons as a grid instead of the phial.
 * <p>
 * The body is a dummy item (flat model) drawn in the same pose. The principle icon is a raw texture, so it is drawn as a
 * custom quad with its outline, cropped to the label window where needed.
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
     * Whether the shift grid is off on this thread. A seal resolves its icons in the GUI display, which enables the grid, but the grid must not
     * show on a seal in the world, so the seal resolves them with the grid off. The inventory is not affected.
     */
    private static final ThreadLocal<Boolean> SHIFT_VIEW_OFF = ThreadLocal.withInitial(() -> false);

    /**
     * Runs the action with the shift grid off for every phial extracted on this thread, and restores the previous state afterwards.
     */
    public static <T> T withoutShiftView(Supplier<T> action) {
        boolean previous = SHIFT_VIEW_OFF.get();
        SHIFT_VIEW_OFF.set(true);
        try {
            return action.get();
        } finally {
            SHIFT_VIEW_OFF.set(previous);
        }
    }

    /**
     * @return whether the shift grid is off on this thread, see {@link #withoutShiftView(Supplier)}
     */
    public static boolean shiftViewSuppressed() {
        return SHIFT_VIEW_OFF.get();
    }

    /**
     * The step between the layers of the phial: the body, the outline and the icon are stacked this far apart in the phial's own model. A seal
     * flattens the phial with the rest of its picture, so it scales the steps to keep them apart, see {@link #withLayerScale(float, Runnable)}.
     */
    public static final float LAYER_STEP = 0.001f;

    /**
     * The smallest gap in world blocks between two layers of the phial drawn on a seal. The step the phial has in its own model is smaller
     * than the other renderers' lifts of 0.01 block, and flattening makes it smaller still. Two steps of this gap fit the recess, which
     * is 0.5 model pixels deep, so the gap is half the lifts of the other renderers.
     */
    public static final float MIN_LAYER_GAP = 0.005f;

    /**
     * The layer scale of the phial on this thread. It multiplies {@link #LAYER_STEP}, and is 1 outside a seal.
     */
    private static final ThreadLocal<Float> LAYER_SCALE = ThreadLocal.withInitial(() -> 1f);

    /**
     * Runs the action with the phial's layer steps multiplied by the given scale, and restores the previous scale afterwards. A seal sets this
     * from {@link #layerScaleFor(float)} around the submit of an icon, so its phial keeps the gaps of the world.
     */
    public static void withLayerScale(float scale, Runnable action) {
        float previous = LAYER_SCALE.get();
        LAYER_SCALE.set(scale);
        try {
            action.run();
        } finally {
            LAYER_SCALE.set(previous);
        }
    }

    /**
     * @param depthScale the factor by which the drawn phial's z is scaled, in world blocks per block of the phial's model
     * @return the layer scale that makes each step at least {@link #MIN_LAYER_GAP} blocks in the world, or 1 if the steps are already that large
     */
    public static float layerScaleFor(float depthScale) {
        if (depthScale <= 0.0f) {
            return 1.0f;
        }
        return Math.max(1.0f, MIN_LAYER_GAP / (LAYER_STEP * depthScale));
    }

    /**
     * @return the z of the body's front face: the outline and the icon are in front of it.
     */
    public static float bodyFrontZ() {
        return BODY_FRONT_Z;
    }

    /**
     * @return the z of the outline quads, one layer step in front of the body. It is one step behind the icon.
     */
    public static float outlineZ() {
        return BODY_FRONT_Z + LAYER_STEP * LAYER_SCALE.get();
    }

    /**
     * @return the z of the icon quad, two layer steps in front of the body.
     */
    public static float iconZ() {
        return BODY_FRONT_Z + 2 * LAYER_STEP * LAYER_SCALE.get();
    }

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
     * The canvas centre, in canvas pixels. Canvas pixels are converted to block units from it.
     */
    private static final float CANVAS_CENTRE = 8f;

    /**
     * Extra canvas rows the ticker may use below the label. The ticker's icons are cropped to a window one row taller at the bottom
     * than the label, so the bottom of the icon is not cut off. Only the ticker uses this, the label and the grid do not.
     */
    private static final int TICKER_EXTRA_BOTTOM_ROWS = 1;

    /**
     * The ticker window, in block units from the item centre. The label window, extended by {@link #TICKER_EXTRA_BOTTOM_ROWS} at the bottom.
     * The ticker's icons and their outlines are cropped to it.
     */
    private static final Clip TICKER_WINDOW = new Clip(
            (LABEL_LEFT - CANVAS_CENTRE) * PIXEL,
            (CANVAS_CENTRE - LABEL_TOP - LABEL_ROWS - TICKER_EXTRA_BOTTOM_ROWS) * PIXEL,
            (LABEL_LEFT + LABEL_COLUMNS - CANVAS_CENTRE) * PIXEL,
            (CANVAS_CENTRE - LABEL_TOP) * PIXEL);

    /**
     * Nothing is cropped. Quads are only ever cropped to a clip, so this one leaves every quad whole.
     */
    private static final Clip NO_CLIP = new Clip(-Float.MAX_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE);

    /**
     * Front face of the body, in block units from the item centre. An item/generated body is extruded over z 7.5 to 8.5
     * of 16 model units. The item centre is at 8, so the front face is 0.5 px in front of it. The body is drawn with
     * {@code ItemDisplayContext.NONE}, which uses {@code ItemTransform.NO_TRANSFORM}, and that adds a
     * {@code translate(-0.5)} that cancels our {@code translate(0.5)} in {@link #submit}.
     */
    private static final float BODY_FRONT_Z = 0.5f * PIXEL;

    /**
     * The icon of a single-link chain sits on the label, centred 3.25 px below the item centre, which is canvas y 11.25.
     */
    private static final float ICON_OFFSET_Y = -3.25f * PIXEL;

    /**
     * Principle icon at 0.252 of the canvas, which is about 4 px. The outline is one texel of the icon, so it follows.
     */
    private static final float ICON_SCALE = 0.252f;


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
            this.submitIcon(principles.getFirst().texture(), ICON_SCALE, 0f, ICON_OFFSET_Y, outlineZ(), iconZ(), NO_CLIP, poseStack, submitNodeCollector, light, overlay);
            return;
        }

        this.submitTicker(state, poseStack, submitNodeCollector, light, overlay);
    }

    /**
     * Draws the ticker of a chain of several links. The current icon sits where the icon of a single link sits, and the icon of
     * the next link slides in from the right while the current one slides out to the left, in whole canvas pixels. The label
     * window crops both, so they only show on the label. The state holds the current link and the slide, see {@link ClayPhialRenderState}.
     */
    private void submitTicker(ClayPhialRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int light, int overlay) {
        List<PrincipleMark> principles = state.principles();
        int link = state.tickerLink();
        int shift = state.tickerShift();
        int centre = (int) CANVAS_CENTRE;
        float currentX = canvasToBlockX(centre - shift);
        float nextX = canvasToBlockX(centre + LABEL_COLUMNS - shift);

        this.submitIcon(principles.get(link).texture(), ICON_SCALE, currentX, ICON_OFFSET_Y, outlineZ(), iconZ(), TICKER_WINDOW,
                poseStack, submitNodeCollector, light, overlay);
        this.submitIcon(principles.get((link + 1) % principles.size()).texture(), ICON_SCALE, nextX, ICON_OFFSET_Y, outlineZ(), iconZ(), TICKER_WINDOW,
                poseStack, submitNodeCollector, light, overlay);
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
            this.submitIcon(principles.get(index).texture(), size, centreX, centreY, GRID_OUTLINE_Z, GRID_ICON_Z, NO_CLIP, poseStack, submitNodeCollector, light, overlay);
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
     * @param clip     the window the icon is cropped to, in block units from the item centre. {@link #NO_CLIP} for none.
     */
    private void submitIcon(Identifier texture, float size, float centreX, float centreY, float outlineZ, float iconZ, Clip clip,
                            PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int light, int overlay) {
        RenderType renderType = RenderTypes.itemCutout(texture);
        float half = size / 2f;
        float texel = size / 16f;

        // The outline reaches one texel beyond the icon, an icon entirely outside the clip draws nothing.
        float reach = half + texel;
        if (!clip.overlaps(centreX - reach, centreY - reach, centreX + reach, centreY + reach)) return;

        submitNodeCollector.submitCustomGeometry(poseStack, renderType, (pose, buffer) -> {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    if (dx == 0 && dy == 0) continue;
                    addPrincipleQuad(pose, buffer, centreX + dx * texel, centreY + dy * texel, half, outlineZ, OUTLINE_COLOR, clip, light, overlay);
                }
            }
            addPrincipleQuad(pose, buffer, centreX, centreY, half, iconZ, ICON_COLOR, clip, light, overlay);
        });
    }

    /**
     * Adds one square facing the viewer (+Z), centred on (centreX, centreY) at depth z, cropped to the clip. The texture's top row is at the top.
     */
    private static void addPrincipleQuad(PoseStack.Pose pose, VertexConsumer buffer, float centreX, float centreY, float half, float z, int color, Clip clip, int light, int overlay) {
        addQuad(pose, buffer, centreX - half, centreY - half, centreX + half, centreY + half, z, clip, color, light, overlay);
    }

    /**
     * Adds one quad facing the viewer (+Z) spanning the given block coordinates at depth z, cropped to the clip. The whole texture
     * spans the uncropped quad, so a cropped quad takes the matching part of the texture: the texture's top row is at the top.
     * Nothing is added if the clip leaves no area.
     */
    private static void addQuad(PoseStack.Pose pose, VertexConsumer buffer, float left, float bottom, float right, float top, float z, Clip clip, int color, int light, int overlay) {
        float x0 = Math.max(left, clip.left());
        float x1 = Math.min(right, clip.right());
        float y0 = Math.max(bottom, clip.bottom());
        float y1 = Math.min(top, clip.top());
        if (x0 >= x1 || y0 >= y1) return;

        float u0 = (x0 - left) / (right - left);
        float u1 = (x1 - left) / (right - left);
        // V grows downwards from the top edge of the quad.
        float v0 = (top - y1) / (top - bottom);
        float v1 = (top - y0) / (top - bottom);

        addPrincipleVertex(pose, buffer, x0, y1, z, u0, v0, color, light, overlay);
        addPrincipleVertex(pose, buffer, x0, y0, z, u0, v1, color, light, overlay);
        addPrincipleVertex(pose, buffer, x1, y0, z, u1, v1, color, light, overlay);
        addPrincipleVertex(pose, buffer, x1, y1, z, u1, v0, color, light, overlay);
    }

    /**
     * A rectangle in block units from the item centre, that quads are cropped to.
     *
     * @param left   the left edge, in block units
     * @param bottom the bottom edge, in block units
     * @param right  the right edge, in block units
     * @param top    the top edge, in block units
     */
    private record Clip(float left, float bottom, float right, float top) {
        boolean overlaps(float otherLeft, float otherBottom, float otherRight, float otherTop) {
            return otherLeft < this.right && otherRight > this.left && otherBottom < this.top && otherTop > this.bottom;
        }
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
        boolean shiftDown = this.shiftView && !SHIFT_VIEW_OFF.get() && Minecraft.getInstance().hasShiftDown();
        List<PrincipleMark> marks = marksOf(stored);

        // Only a ticker moves, so only a ticker reads the time. Its position follows the cycle of the animated colour of the chain.
        if (marks.size() > 1 && !shiftDown) {
            ChainColorCurve.Position position = ChainColors.positionAt(stored.chain(), ChainColors.currentTime());
            int shift = ChainColorCurve.slideStep(position.progress(), LABEL_COLUMNS);
            return new ClayPhialRenderState(marks, false, position.link(), shift);
        }
        return new ClayPhialRenderState(marks, shiftDown, 0, 0);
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
