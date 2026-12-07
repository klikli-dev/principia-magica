// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.relic;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import net.minecraft.resources.Identifier;

import java.util.Map;

/**
 * The named find profiles. A loot modifier refers to a profile by its id, see {@link RelicFindModifier}. Unknown ids get the default
 * profile, so a removed profile does not break a datapack.
 * <p>
 * Location pools (desert, ocean, trail) add their profiles here, see {@link #register}.
 */
public final class FindProfiles {

    public static final Identifier DEFAULT_ID = PrincipiaMagica.loc("default");

    private static final Map<Identifier, FindProfile> PROFILES = Map.of(DEFAULT_ID, FindProfile.DEFAULT);

    private FindProfiles() {
    }

    /**
     * @return the profile with the id, or the default profile if there is none.
     */
    public static FindProfile get(Identifier id) {
        return PROFILES.getOrDefault(id, FindProfile.DEFAULT);
    }
}
