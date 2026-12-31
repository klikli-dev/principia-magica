// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.optics;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Implemented by all block entities that participate in the Meridian optical ray network (collectors, mirrors,
 * lens stands, libation prisms, splitter prisms, and the Meridian Dais centerpiece).
 */
public interface OpticNode {

    /**
     * @return the exact world-space center of this optic's lens, mirror disc, prism core, or dais aperture.
     */
    Vec3 opticalCenter();

    /**
     * @return the current look-direction orientation of this optic.
     */
    OpticAim aim();

    /**
     * Updates the optic's orientation and syncs it to clients.
     */
    void setAim(OpticAim aim);

    /**
     * @return true if players can orient this optic (false for the omnidirectional Meridian Dais receiver).
     */
    default boolean isAimable() {
        return true;
    }

    /**
     * @return true if this optic is currently slipped off-axis by an Isfet Refraction Slip event.
     */
    default boolean isSlipped() {
        return false;
    }

    /**
     * Marks or clears the slipped visual warning flag.
     */
    default void setSlipped(boolean slipped) {
    }

    /**
     * Handles an aiming click (typically via the Copper Stylus or empty hand on pure optics).
     */
    void onAimClicked(ServerPlayer player, boolean sneaking);

    /**
     * @return the current ray fault this optic is the offending node of, or null if the last survey found none.
     */
    default @Nullable MeridianFault rayFailure() {
        return null;
    }

    /**
     * Sets the synced ray fault shown on this optic, cleared by the next clean survey.
     */
    default void setRayFailure(@Nullable MeridianFault failure) {
    }
}
