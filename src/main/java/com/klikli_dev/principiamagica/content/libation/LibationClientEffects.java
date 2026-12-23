// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation;

import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlockEntity;
import com.klikli_dev.principiamagica.content.libation.seep.SeepJarBlockEntity;
import com.klikli_dev.principiamagica.content.libation.drying.DryingSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlockEntity;
import com.klikli_dev.principiamagica.content.libation.lift.FireLiftBlockEntity;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.spout.SpoutBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The seam between the common libation code and the client-only effects.
 * <p>
 * The blocks and block entities only ever call the {@link Handler} returned by {@link #get()}, from their client tickers and
 * from the client side of their block events. The client installs its implementation on startup. A dedicated server never
 * installs one, so the common code never loads a client class.
 */
public final class LibationClientEffects {

    private static Handler handler = new Handler() {
    };

    private LibationClientEffects() {
    }

    /**
     * Installs the handler that runs the client effects. Called by the client on startup.
     */
    public static void install(Handler handler) {
        LibationClientEffects.handler = handler;
    }

    /**
     * @return the installed handler, or a handler that does nothing if none is installed, as on a dedicated server.
     */
    public static Handler get() {
        return handler;
    }

    /**
     * The client effects. Every method does nothing by default.
     */
    public interface Handler {

        default void tickSlab(Level level, BlockPos pos, BlockState state, LibationSlabBlockEntity slab) {
        }

        default void tickSpout(Level level, BlockPos pos, BlockState state, SpoutBlockEntity spout) {
        }

        default void tickDrying(Level level, BlockPos pos, BlockState state, DryingSlabBlockEntity drying) {
        }

        default void tickTrough(Level level, BlockPos pos, BlockState state, ImbuingTroughBlockEntity trough) {
        }

        default void tickVessel(Level level, BlockPos pos, BlockState state, VesselBlockEntity vessel) {
        }

        default void tickChannel(Level level, BlockPos pos, BlockState state, ChannelBlockEntity channel) {
        }

        default void tickFireLift(Level level, BlockPos pos, BlockState state, FireLiftBlockEntity lift) {
        }

        default void tickSeepJar(Level level, BlockPos pos, BlockState state, SeepJarBlockEntity jar) {
        }

        /**
         * Shows the area of a censer to the player who shift-right-clicked it.
         */
        default void showCenserRange(BlockPos pos, int radius) {
        }
    }
}
