// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.chain;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * How much Ka an offering is worth. Offerings dissolve into a libation of {@code ka} Ka (times the water yield) divided by the
 * weight of their chain.
 *
 * @param ka the Ka of the tier.
 */
public enum ValueTier implements StringRepresentable {
    TRACE(50),
    COMMON(100),
    BASIC(250),
    REFINED(500),
    PRECIOUS(1000),
    RARE(2000);

    public static final Codec<ValueTier> CODEC = StringRepresentable.fromEnum(ValueTier::values);

    private final int ka;

    ValueTier(int ka) {
        this.ka = ka;
    }

    public int ka() {
        return this.ka;
    }

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
