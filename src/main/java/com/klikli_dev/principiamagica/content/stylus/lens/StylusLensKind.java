// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.lens;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * The dual-mode Cut Lenses that can be equipped onto a Casting Stylus.
 * Enum order is the deterministic scroll order in the Stylus HUD.
 */
public enum StylusLensKind implements StringRepresentable {
    CLEAVING("lens_of_cleaving", "cleaving", 1),
    SEARING("lens_of_searing", "searing", 1),
    ILLUMINATION("lens_of_illumination", "illumination", 1),
    VERDURE("lens_of_verdure", "verdure", 1),
    PASSAGE("lens_of_passage", "passage", 2),
    WARDING("lens_of_warding", "warding", 2),
    MENDING("lens_of_mending", "mending", 2);

    private final String itemPath;
    private final String shortId;
    private final int tier;
    private final Identifier id;

    StylusLensKind(String itemPath, String shortId, int tier) {
        this.itemPath = itemPath;
        this.shortId = shortId;
        this.tier = tier;
        this.id = PrincipiaMagica.loc(itemPath);
    }

    @Override
    public String getSerializedName() {
        return this.itemPath;
    }

    public String itemPath() {
        return this.itemPath;
    }

    public String shortId() {
        return this.shortId;
    }

    public int tier() {
        return this.tier;
    }

    public Identifier id() {
        return this.id;
    }

    public Component displayName() {
        return Component.translatable("item.principiamagica." + this.itemPath);
    }

    public Component solarName() {
        return Component.translatable("stylus.principiamagica.lens." + this.shortId + ".solar");
    }

    public Component lunarName() {
        return Component.translatable("stylus.principiamagica.lens." + this.shortId + ".lunar");
    }

    public static Optional<StylusLensKind> byId(@Nullable Identifier id) {
        if (id == null) {
            return Optional.empty();
        }
        for (StylusLensKind kind : values()) {
            if (kind.id.equals(id)) {
                return Optional.of(kind);
            }
        }
        return Optional.empty();
    }
}
