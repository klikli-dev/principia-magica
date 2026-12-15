// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.lang;

import com.klikli_dev.principiamagica.PrincipiaMagicaConstants;
import net.minecraft.world.item.Item;

import java.util.function.Supplier;

/**
 * Adds the three tooltip tiers of an item: the always-shown summary, the Shift ("more") details and the Ctrl
 * ("usage") instructions. Keys hang off {@code item.getDescriptionId()}, so a block item's keys hang off its
 * block's description id.
 */
public interface TooltipLanguageProvider {
    void add(String key, String value);

    default void addTooltip(Supplier<? extends Item> key, String tooltip) {
        if (tooltip != null) {
            this.add(key.get().getDescriptionId() + PrincipiaMagicaConstants.I18n.Tooltip.SUFFIX, tooltip);
        }
    }

    default void addTooltip(Supplier<? extends Item> key, String tooltip, String extendedTooltip) {
        this.addTooltip(key, tooltip);
        if (extendedTooltip != null) {
            this.add(key.get().getDescriptionId() + PrincipiaMagicaConstants.I18n.Tooltip.EXTENDED_SUFFIX, extendedTooltip);
        }
    }

    default void addTooltip(Supplier<? extends Item> key, String tooltip, String extendedTooltip, String usageTooltip) {
        this.addTooltip(key, tooltip, extendedTooltip);
        if (usageTooltip != null) {
            this.add(key.get().getDescriptionId() + PrincipiaMagicaConstants.I18n.Tooltip.USAGE_SUFFIX, usageTooltip);
        }
    }

    default void addExtendedTooltip(Supplier<? extends Item> key, String extendedTooltip) {
        this.addTooltip(key, null, extendedTooltip);
    }

    default void addExtendedTooltip(Supplier<? extends Item> key, String extendedTooltip, String usageTooltip) {
        this.addTooltip(key, null, extendedTooltip, usageTooltip);
    }

    default void addUsageTooltip(Supplier<? extends Item> key, String usageTooltip) {
        this.addTooltip(key, null, null, usageTooltip);
    }
}
