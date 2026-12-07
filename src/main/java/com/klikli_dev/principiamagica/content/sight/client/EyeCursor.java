// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight.client;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * The eye cursor, used both in the world, where it replaces the crosshair, and on container screens, where it follows the mouse. It is the eye
 * sprite and, beside it on the same centre, a ring that fills as the gaze holds, and the label of what is looked at, under it.
 * <p>
 * The sprite and the ring share one centre. The centre is a pixel of the screen: the sprite's centre pixel, drawn over that pixel, and the ring
 * is centred on the middle of that pixel. The screen cursor is the same, scaled by {@code scale} around that middle point.
 * <p>
 * The sprite size and its centre pixel are the constants {@link #SPRITE_SIZE} and {@link #SPRITE_CENTRE}, the only place they are written.
 */
public final class EyeCursor {

    public static final Identifier SPRITE = PrincipiaMagica.loc("sight/eye_cursor");

    /**
     * The edge of the eye sprite in pixels. The sprite is square, and odd, so it has a centre pixel.
     */
    public static final int SPRITE_SIZE = 15;

    /**
     * The index of the sprite's centre pixel, counted from 0 at its top left. Exact, the sprite is drawn so that this pixel is the one under the
     * centre point of the cursor.
     */
    public static final int SPRITE_CENTRE = 7;

    /**
     * Radius of the ring at full scale, in pixels from the middle of the centre pixel. Just outside the sprite.
     */
    private static final float RING_RADIUS = 11.0F;

    /**
     * Segments of the ring at full scale, about one per pixel of its circumference.
     */
    private static final int RING_SEGMENTS = 72;

    private static final int RING_TRACK_COLOR = 0x66000000;
    private static final int RING_FILL_COLOR = 0xFFE8C872;
    private static final int LABEL_COLOR = 0xFFFFFFFF;

    private EyeCursor() {
    }

    /**
     * The centre pixel of the eye in the world, which is the centre pixel of the screen. Vanilla places its 15 pixel crosshair at
     * {@code (width - 15) / 2}, and the eye does the same with its own sprite size, so both use the same pixel.
     *
     * @return the x index of the centre pixel of the crosshair eye
     */
    public static int worldCentreX(int guiWidth) {
        return (guiWidth - SPRITE_SIZE) / 2 + SPRITE_CENTRE;
    }

    /**
     * @return the y index of the centre pixel of the crosshair eye, the same way as {@link #worldCentreX(int)}.
     */
    public static int worldCentreY(int guiHeight) {
        return (guiHeight - SPRITE_SIZE) / 2 + SPRITE_CENTRE;
    }

    /**
     * Draws the cursor, with its centre pixel at the given pixel, its ring and the label beneath it.
     *
     * @param centreX the x index of the screen pixel under the centre of the cursor
     * @param centreY the y index of the screen pixel under the centre of the cursor
     * @param scale the size of the cursor, 1 in the world and 0.5 on container screens, about the centre
     * @param fraction how full the ring is, from 0 to 1
     * @param label the text under the cursor, or null for none
     */
    public static void draw(GuiGraphicsExtractor graphics, Font font, int centreX, int centreY, float scale, float fraction, Component label) {
        // The middle of the centre pixel, the point the sprite and the ring are both centred on
        float cx = centreX + 0.5F;
        float cy = centreY + 0.5F;

        // The sprite, scaled about the centre point, with its centre pixel moved onto that point
        graphics.pose().pushMatrix();
        graphics.pose().translate(cx, cy);
        graphics.pose().scale(scale, scale);
        graphics.pose().translate(-(SPRITE_CENTRE + 0.5F), -(SPRITE_CENTRE + 0.5F));
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE, 0, 0, SPRITE_SIZE, SPRITE_SIZE);
        graphics.pose().popMatrix();

        drawRing(graphics, cx, cy, scale, fraction);

        if (label != null) {
            int half = Math.round(SPRITE_SIZE * scale / 2.0F);
            graphics.textWithBackdrop(font, label, centreX + half + 2, centreY + half, font.width(label), LABEL_COLOR);
        }
    }

    /**
     * A dim full ring, with the filled part drawn over it from the top, clockwise. Each segment is one pixel, placed in the pixel that holds its
     * exact point, so the ring is centred on the same point as the sprite.
     */
    private static void drawRing(GuiGraphicsExtractor graphics, float cx, float cy, float scale, float fraction) {
        float radius = RING_RADIUS * scale;
        int segments = Math.max(24, Math.round(RING_SEGMENTS * scale));
        int lit = Math.round(fraction * segments);
        for (int i = 0; i < segments; i++) {
            double angle = -Math.PI / 2.0D + 2.0D * Math.PI * i / segments;
            int px = (int) Math.floor(cx + Math.cos(angle) * radius);
            int py = (int) Math.floor(cy + Math.sin(angle) * radius);
            int color = i < lit ? RING_FILL_COLOR : RING_TRACK_COLOR;
            graphics.fill(RenderPipelines.GUI, px, py, px + 1, py + 1, color);
        }
    }
}
