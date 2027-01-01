// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.optics;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

/**
 * Plain-language reasons why a Meridian ray or a ritual setup cannot work. Broken rays carry one of these to their
 * offending optic and the dais shows them in the HUD, Jade and stylus hint.
 */
public enum MeridianFault implements StringRepresentable {
    TOO_CLOSE("too_close"),
    NOT_BENT_AFTER_INGREDIENT("not_bent_after_ingredient"),
    EACH_PHASE_NEEDS_OWN_RAY("each_phase_needs_own_ray"),
    REQUIRES_ELECTRUM_APERTURE("requires_electrum_aperture"),
    REQUIRES_ELECTRUM_OBELISKS("requires_electrum_obelisk_pairs");

    public static final Codec<MeridianFault> CODEC = StringRepresentable.fromEnum(MeridianFault::values);

    private final String id;

    MeridianFault(String id) {
        this.id = id;
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    public Component description() {
        return Component.translatable("hud.principiamagica.meridian.fault." + this.id);
    }
}
