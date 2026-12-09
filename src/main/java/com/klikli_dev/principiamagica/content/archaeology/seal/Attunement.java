// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.seal;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.research.seshta.Marks;
import com.mojang.serialization.Codec;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;
import java.util.Optional;

/**
 * What a cylinder seal is attuned to: a principle family, or a polarity. A seal probes a gap with its attunement, and the probe answers one
 * yes or no question about the gap's principle: is it in the family, or is it of the polarity.
 * <ul>
 *     <li>A family is a primal. A principle is in the family if it is made of that primal: the primal itself, and every compound or exalted
 *     principle with it among its primals, see {@link Marks#primals}.</li>
 *     <li>A polarity is light or dark. Only compounds have one, so a primal or an exalted principle is in neither polarity.</li>
 * </ul>
 */
public enum Attunement implements StringRepresentable {
    SILT,
    GLEAM,
    SAP,
    ASH,
    LIGHT,
    DARK;

    public static final Codec<Attunement> CODEC = StringRepresentable.fromEnum(Attunement::values);

    /**
     * @return the primal of a family attunement, empty for a polarity.
     */
    public Optional<Identifier> family() {
        return switch (this) {
            case SILT -> Optional.of(PrincipiaMagica.loc("silt"));
            case GLEAM -> Optional.of(PrincipiaMagica.loc("gleam"));
            case SAP -> Optional.of(PrincipiaMagica.loc("sap"));
            case ASH -> Optional.of(PrincipiaMagica.loc("ash"));
            case LIGHT, DARK -> Optional.empty();
        };
    }

    /**
     * @return the polarity of a polarity attunement, empty for a family.
     */
    public Optional<Principle.Polarity> polarity() {
        return switch (this) {
            case LIGHT -> Optional.of(Principle.Polarity.LIGHT);
            case DARK -> Optional.of(Principle.Polarity.DARK);
            case SILT, GLEAM, SAP, ASH -> Optional.empty();
        };
    }

    /**
     * @return true if the principle is in the attunement: it is made of the family's primal, or it has the polarity.
     */
    public boolean holds(Holder<Principle> principle) {
        Optional<Identifier> family = this.family();
        if (family.isPresent()) {
            return Marks.primals(principle).contains(family.get());
        }
        return principle.value().polarity().equals(this.polarity());
    }

    /**
     * @return the name of the attunement, e.g. "Silt family" or "Light polarity".
     */
    public Component displayName() {
        return Component.translatable("attunement.principiamagica." + this.getSerializedName());
    }

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
