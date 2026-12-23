// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.lang;

import com.klikli_dev.principiamagica.PrincipiaMagicaConstants;
import net.minecraft.world.item.Item;

import java.util.function.Supplier;

/**
 * Adds the summary tooltip of an item: the one-line description shown on the item's tooltip. Keys hang off
 * {@code item.getDescriptionId()}, so a block item's key hangs off its block's description id.
 */
public interface TooltipLanguageProvider {
    void add(String key, String value);

    default void addTooltip(Supplier<? extends Item> key, String tooltip) {
        if (tooltip != null) {
            this.add(key.get().getDescriptionId() + PrincipiaMagicaConstants.I18n.Tooltip.SUFFIX, tooltip);
        }
    }
}
