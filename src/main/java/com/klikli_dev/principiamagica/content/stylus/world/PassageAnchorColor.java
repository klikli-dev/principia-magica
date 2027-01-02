// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.world;

import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.DyeColor;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.OptionalInt;

/**
 * Pure helpers for Travel Anchor colours: default value, validation, hex parsing/formatting,
 * Minecraft {@link DyeColor} palette lookup, and contrast/readability adjustments for dark and light colours.
 */
public final class PassageAnchorColor {

    public static final int DEFAULT = StylusLightMode.SOLAR.color() & 0xFFFFFF;
    public static final int MIN_RGB = 0x000000;
    public static final int MAX_RGB = 0xFFFFFF;

    /**
     * Dark backing used behind light icons on the warm terracotta {@code inset} background.
     */
    public static final int BADGE_DARK_BG = 0x9924140D;
    /**
     * Light backing used behind dark icons on the warm terracotta {@code inset} background.
     */
    public static final int BADGE_LIGHT_BG = 0xCCF2E6D0;

    /**
     * Pale outline drawn behind dark in-world anchor markers so they stay readable against sky, stone and night
     * while the marker itself keeps its dark colour. Warm cream, matching {@link #BADGE_LIGHT_BG} without alpha.
     */
    public static final int WORLD_OUTLINE_RGB = 0xF2E6D0;

    private PassageAnchorColor() {
    }

    public static boolean isValid(int rgb) {
        return rgb >= MIN_RGB && rgb <= MAX_RGB;
    }

    public static int normalize(int rgb) {
        return isValid(rgb) ? rgb : DEFAULT;
    }

    public static boolean isDefault(int rgb) {
        return normalize(rgb) == DEFAULT;
    }

    /**
     * Formats a 24-bit RGB colour as uppercase {@code #RRGGBB}.
     */
    public static String formatHex(int rgb) {
        return String.format(Locale.ROOT, "#%06X", normalize(rgb));
    }

    /**
     * Parses a hex colour string ({@code #RRGGBB} or {@code RRGGBB}, case-insensitive, whitespace trimmed).
     * Rejects empty strings, short forms, alpha channels, multiple hashes, and non-hex characters.
     */
    public static OptionalInt parseHex(@Nullable String raw) {
        if (raw == null) {
            return OptionalInt.empty();
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("#")) {
            trimmed = trimmed.substring(1);
        }
        if (trimmed.length() != 6) {
            return OptionalInt.empty();
        }
        for (int i = 0; i < 6; i++) {
            char c = trimmed.charAt(i);
            boolean hex = (c >= '0' && c <= '9')
                    || (c >= 'a' && c <= 'f')
                    || (c >= 'A' && c <= 'F');
            if (!hex) {
                return OptionalInt.empty();
            }
        }
        return OptionalInt.of(Integer.parseInt(trimmed, 16));
    }

    /**
     * @return the 24-bit RGB value of the given Minecraft dye colour.
     */
    public static int ofDye(DyeColor dye) {
        return dye.getTextureDiffuseColor() & 0xFFFFFF;
    }

    /**
     * @return the translated Minecraft display name of the given dye colour.
     */
    public static Component dyeName(DyeColor dye) {
        return Component.translatable("color.minecraft." + dye.getName());
    }

    /**
     * @return the matching {@link DyeColor} for {@code rgb}, or null if it does not match any dye exactly.
     */
    public static @Nullable DyeColor matchingDye(int rgb) {
        int masked = rgb & 0xFFFFFF;
        for (DyeColor dye : DyeColor.values()) {
            if (ofDye(dye) == masked) {
                return dye;
            }
        }
        return null;
    }

    /**
     * @return perceived relative brightness in {@code [0, 1]} using Rec. 709 luma weights.
     */
    public static double luminance(int rgb) {
        int masked = rgb & 0xFFFFFF;
        double r = ((masked >> 16) & 0xFF) / 255.0;
        double g = ((masked >> 8) & 0xFF) / 255.0;
        double b = (masked & 0xFF) / 255.0;
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    /**
     * @return a contrasting badge background ARGB behind a tinted anchor icon on the terracotta {@code inset}.
     */
    public static int badgeBackground(int rgb) {
        double lum = luminance(rgb);
        if (lum < 0.22) {
            return BADGE_LIGHT_BG;
        }
        return BADGE_DARK_BG;
    }

    /**
     * @return an opaque border colour for a colour swatch or badge that remains visible for both very dark and very
     * light anchor colours.
     */
    public static int contrastBorder(int rgb) {
        return luminance(rgb) < 0.15 ? 0xFFB8AA96 : ARGB.opaque(rgb & 0xFFFFFF);
    }

    /**
     * @return whether the colour counts as dark in-world (same threshold that lifts dark colours in
     * {@link #worldVisibleColor}), i.e. it needs the pale outline in {@link #WORLD_OUTLINE_RGB} to stay readable.
     */
    public static boolean isDark(int rgb) {
        return luminance(rgb) < 0.25;
    }

    /**
     * Ensures very dark anchor colours remain legible in-world where see-through rendering fades near-black pixels,
     * while leaving medium and light colours unchanged.
     */
    public static int worldVisibleColor(int rgb) {
        int masked = normalize(rgb);
        if (!isDark(masked)) {
            return masked;
        }
        int r = ((masked >> 16) & 0xFF);
        int g = ((masked >> 8) & 0xFF);
        int b = (masked & 0xFF);
        // Lift gently toward warm light grey while preserving the hue.
        int liftR = Math.min(255, (int) Math.round(r * 0.55 + 115));
        int liftG = Math.min(255, (int) Math.round(g * 0.55 + 115));
        int liftB = Math.min(255, (int) Math.round(b * 0.55 + 115));
        return (liftR << 16) | (liftG << 8) | liftB;
    }

    /**
     * Highlighted variant of a colour for aimed in-world markers, blended slightly toward white.
     */
    public static int highlightColor(int rgb) {
        return blendTowardWhite(worldVisibleColor(rgb));
    }

    /**
     * Colour of an in-world marker glyph/icon. Dark colours keep their own colour (the renderer draws the pale
     * {@link #WORLD_OUTLINE_RGB} outline behind them, which the previous grey lift blended into stone and sky);
     * medium and light colours are unchanged apart from the aimed highlight.
     */
    public static int worldMarkerColor(int rgb, boolean highlighted) {
        int masked = normalize(rgb);
        if (!isDark(masked)) {
            return highlighted ? highlightColor(masked) : masked;
        }
        return highlighted ? blendTowardWhite(masked) : masked;
    }

    private static int blendTowardWhite(int rgb) {
        int r = ((rgb >> 16) & 0xFF);
        int g = ((rgb >> 8) & 0xFF);
        int b = (rgb & 0xFF);
        int hr = r + (255 - r) / 3;
        int hg = g + (255 - g) / 3;
        int hb = b + (255 - b) / 3;
        return (hr << 16) | (hg << 8) | hb;
    }
}
