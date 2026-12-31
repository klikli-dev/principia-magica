// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workplace.shared;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * The kind of a link group. Golems share container links only with golems of their own kind, as the kinds give the links different roles: storage
 * golems sort between their containers, crafting golems take from supply and put into deposit containers.
 */
public enum GroupKind implements StringRepresentable {
    STORAGE,
    CRAFTING;

    public static final Codec<GroupKind> CODEC = StringRepresentable.fromEnum(GroupKind::values);

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }

}
