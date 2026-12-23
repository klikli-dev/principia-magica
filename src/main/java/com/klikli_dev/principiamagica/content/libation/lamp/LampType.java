// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.lamp;

import com.klikli_dev.principiamagica.PrincipiaMagicaConstants;
import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.ImbuementStrength;
import net.minecraft.network.chat.Component;

/**
 * The type of a glazed lamp and its name. The extra principles of the lamp decide the type, so this is the one place that names a lamp:
 * the item stack (inventory, creative tab, JEI, item entity, see {@link GlazedLampItem}), the placed block (the picked stack that Jade
 * names it by, see {@link GlazedLampBlock}) and the crosshair HUD, see {@code LibationHud}.
 * <p>
 * The types, by their extra principles:
 * <ul>
 *     <li>no active extra principle: the Glazed Lamp.</li>
 *     <li>Gleam: the Warding Lamp, with two or more Gleam the Greater Warding Lamp.</li>
 *     <li>Ash: the Kiln Lamp, with two or more Ash the Greater Kiln Lamp.</li>
 *     <li>a tier 2 lamp (an Exalted principle) with Ash: the Sunfire Lamp, which also burns the undead.</li>
 *     <li>Gleam and Ash together, only by datapack: the Warding Kiln Lamp.</li>
 * </ul>
 * A tier 2 lamp takes precedence over the Gleam and Ash names, as it is the one with the most effects.
 */
public enum LampType {
    GLAZED("block.principiamagica.glazed_lamp"),
    WARDING("block.principiamagica.glazed_lamp.warding"),
    GREATER_WARDING("block.principiamagica.glazed_lamp.greater_warding"),
    KILN("block.principiamagica.glazed_lamp.kiln"),
    GREATER_KILN("block.principiamagica.glazed_lamp.greater_kiln"),
    WARDING_KILN("block.principiamagica.glazed_lamp.warding_kiln"),
    SUNFIRE("block.principiamagica.glazed_lamp.sunfire");

    private final String translationKey;

    LampType(String translationKey) {
        this.translationKey = translationKey;
    }

    /**
     * @param imbuement the extra principles of a lamp, null for none.
     * @return the type of a lamp with these extra principles.
     */
    public static LampType of(Imbuement imbuement) {
        Imbuement extra = Imbuement.of(imbuement);
        int gleam = ImbuementStrength.strength(extra, ImbuementStrength.GLEAM);
        int ash = ImbuementStrength.strength(extra, ImbuementStrength.ASH);
        if (ash > 0 && GlazedLampBlockEntity.isTier2(extra)) {
            return SUNFIRE;
        }
        if (gleam > 0 && ash > 0) {
            return WARDING_KILN;
        }
        if (ash > 0) {
            return ash >= 2 ? GREATER_KILN : KILN;
        }
        if (gleam > 0) {
            return gleam >= 2 ? GREATER_WARDING : WARDING;
        }
        return GLAZED;
    }

    /**
     * @return the translation key of the name, the block's key for the Glazed Lamp and the key with the type as suffix for the others.
     */
    public String translationKey() {
        return this.translationKey;
    }

    /**
     * @return the translation key of the summary line of the type: the key of the name with the tooltip suffix, so the name and the
     * summary of a type stay parallel. The summary is the one function line of the lamp's tooltip, see {@link GlazedLampItem}.
     */
    public String tooltipKey() {
        return this.translationKey + PrincipiaMagicaConstants.I18n.Tooltip.SUFFIX;
    }

    /**
     * @return the name of the type, translated: the title of the lamp.
     */
    public Component title() {
        return Component.translatable(this.translationKey);
    }
}
