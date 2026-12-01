// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation;

import net.minecraft.util.Mth;

/**
 * Liquid area of a container in model pixels (1/16 block). The surface rises from bottom to top with the amount of principles.
 *
 * @param minX     the minimum x of the area.
 * @param maxX     the maximum x of the area.
 * @param minZ     the minimum z of the area.
 * @param maxZ     the maximum z of the area.
 * @param bottom   the surface height when empty.
 * @param top      the surface height when full.
 * @param capacity the total amount of principles in mB that fill the container.
 * @param minFilm  the minimum height in pixels above the bottom for any non-zero amount, so a little liquid still shows as a layer.
 */
public record LiquidArea(float minX, float maxX, float minZ, float maxZ, float bottom, float top, int capacity, float minFilm) {

    /**
     * Minimum film height in pixels of containers that do not set their own, see the constructor without it.
     */
    public static final float DEFAULT_MIN_FILM = 0.5F;

    /**
     * Lift of the liquid surface in blocks, so the empty level does not z-fight with the container.
     */
    private static final float LIQUID_LIFT = 0.01F;

    public LiquidArea(float minX, float maxX, float minZ, float maxZ, float bottom, float top, int capacity) {
        this(minX, maxX, minZ, maxZ, bottom, top, capacity, DEFAULT_MIN_FILM);
    }

    /**
     * @param total the amount of liquid in mB, may be eased on the client, see {@link AmountSmoother}.
     * @return the surface height in pixels for the given total amount of principles, without the lift.
     */
    public float surfaceLevel(float total) {
        float fraction = Mth.clamp(total / (float) this.capacity, 0.0F, 1.0F);
        float level = this.bottom + fraction * (this.top - this.bottom);
        if (total > 0) {
            level = Math.max(level, this.bottom + this.minFilm);
        }
        return level;
    }

    /**
     * @param total the amount of liquid in mB, may be eased on the client, see {@link AmountSmoother}.
     * @return the surface height in blocks for the given total amount of principles.
     */
    public float surfaceY(float total) {
        return this.surfaceLevel(total) / 16.0F + LIQUID_LIFT;
    }
}
