// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import net.minecraft.network.chat.Component;

/**
 * The kind of a clay seal. It is fixed by the block and the item the seal is, never by its data: the item seal filters by a list of items, the
 * attribute seal by attribute rules. A seal's config is always of its kind, see {@link SealConfig}.
 */
public enum SealKind {
    /**
     * The item seal: a list of items, which it allows or, with Invert Filter, denies.
     */
    ITEMS("clay_seal"),
    /**
     * The attribute seal: attribute rules, matched against the reference item's attributes.
     */
    ATTRIBUTES("clay_attribute_seal");

    private final String id;

    SealKind(String id) {
        this.id = id;
    }

    /**
     * @return the registry name of the seal's block and item, which also names its translation keys
     */
    public String id() {
        return this.id;
    }

    /**
     * @return the name of the seal's block, which is its item's name too
     */
    public Component displayName() {
        return Component.translatable("block.principiamagica." + this.id);
    }

    /**
     * @return the translation key of a tooltip line of this kind, under {@code tooltip.principiamagica.<id>.<name>}
     */
    public String tooltipKey(String name) {
        return "tooltip.principiamagica." + this.id + "." + name;
    }
}
