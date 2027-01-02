// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.select.SelectItemModelProperty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Dynamic item model select property returning the inlaid charge channel overlay state:
 * {@code "none"}, {@code "solar_1"}..{@code "solar_4"}, or {@code "lunar_1"}..{@code "lunar_4"}.
 */
public record StylusChargeProperty() implements SelectItemModelProperty<String> {

    public static final MapCodec<StylusChargeProperty> MAP_CODEC = MapCodec.unit(StylusChargeProperty::new);
    public static final SelectItemModelProperty.Type<StylusChargeProperty, String> TYPE =
            SelectItemModelProperty.Type.create(MAP_CODEC, Codec.STRING);

    @Override
    public @Nullable String get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner,
                                int seed, ItemDisplayContext displayContext) {
        StylusLightMode mode = CastingStylusData.activeMode(stack);
        int amount = CastingStylusData.getLight(stack, mode);
        int max = CastingStylusData.maxLight(stack, mode);
        if (amount <= 0 || max <= 0) {
            return "none";
        }
        int step = Math.clamp((int) Math.ceil(4.0 * amount / max), 1, 4);
        return mode.id() + "_" + step;
    }

    @Override
    public Codec<String> valueCodec() {
        return Codec.STRING;
    }

    @Override
    public SelectItemModelProperty.Type<? extends SelectItemModelProperty<String>, String> type() {
        return TYPE;
    }
}
