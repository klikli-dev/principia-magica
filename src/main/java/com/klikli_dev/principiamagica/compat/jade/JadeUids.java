// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jade;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import net.minecraft.resources.Identifier;

import java.util.List;

/**
 * The Jade provider UIDs of this mod. Kept free of Jade types, so datagen can read them without Jade on the classpath.
 * <p>
 * Jade's config screen needs a title for every provider UID, looked up as {@code config.jade.plugin_<namespace>.<path>}.
 * Every UID listed in {@link #ALL} needs that key in the English lang file, see the ENUS provider.
 */
public final class JadeUids {
    public static final Identifier LIBATION = PrincipiaMagica.loc("libation");

    /**
     * The fluid storage extension that hides Jade's generic fluid rows of the libation hosts. It has no config, so it is not in {@link #ALL}.
     */
    public static final Identifier HIDDEN_FLUID_STORAGE = PrincipiaMagica.loc("hidden_fluid_storage");

    /**
     * The item storage extension that hides Jade's generic item rows of the imbuing trough. No config, so not in {@link #ALL}.
     */
    public static final Identifier HIDDEN_ITEM_STORAGE = PrincipiaMagica.loc("hidden_item_storage");

    /**
     * The golem automation blocks and clay seals, shown in Jade from the same snapshot as the crosshair HUD. Listed in {@link #ALL}, so Jade's
     * config screen has a title for it.
     */
    public static final Identifier WORKSHOP = PrincipiaMagica.loc("workshop");

    /**
     * Marked machines of any block kind, shown in Jade from the same snapshot as the crosshair HUD. Listed in {@link #ALL}, so Jade's
     * config screen has a title for it.
     */
    public static final Identifier WORKSHOP_MACHINE = PrincipiaMagica.loc("workshop_machine");

    public static final List<Identifier> ALL = List.of(LIBATION, WORKSHOP, WORKSHOP_MACHINE);

    private JadeUids() {
    }

    /**
     * @return the lang key Jade looks up as the config title of the provider with the given UID.
     */
    public static String configKey(Identifier uid) {
        return "config.jade.plugin_" + uid.getNamespace() + "." + uid.getPath();
    }
}
