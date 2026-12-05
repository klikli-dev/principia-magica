// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation;

import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.Optional;

/**
 * A block entity that holds a single {@link Libation} in a {@link LibationTank}. Phials and sponges act on containers.
 */
public interface LibationContainer {

    /**
     * @return the libation held, {@link Libation#EMPTY} if none.
     */
    Libation getLibation();

    /**
     * @return the tank that holds the libation. Fills and pours go through it, so they follow the identical-chain rule and the limits.
     */
    LibationTank libationTank();

    /**
     * Whether the hand tools of the player, the clay phial and the natron sponge, act on this container. A container that only passes libation
     * on to the blocks below it, like the libation channel, returns false: the tools pass through it, and it is only fed by spouts and channels.
     *
     * @return true by default.
     */
    default boolean acceptsHandTools() {
        return true;
    }

    /**
     * The reason the container can never take the libation, whatever its volume. Only a processing vessel refuses, see
     * {@link com.klikli_dev.principiamagica.content.libation.vessel.VesselProperties#refusal}.
     *
     * @param offered the libation offered.
     * @return the reason, or empty if the container may take it.
     */
    default Optional<Outcome.Reason> refusal(Libation offered) {
        return Optional.empty();
    }

    /**
     * @return the text of a reason a container refuses a libation, e.g. "needs at least 2 links".
     */
    static Component refusalText(Outcome.Reason reason) {
        return Component.translatable("hud.principiamagica.refusal." + reason.name().toLowerCase(Locale.ROOT));
    }

}
