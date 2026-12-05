// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.channel;

/**
 * A counter of changes to the connections of the libation network: the sides of the channels and the inlets of the lifts. It is bumped by
 * the blocks whenever a connection changes. A fire lift remembers the version it last validated its outlets at, and checks them again only
 * when the version moved, so an unchanged network costs nothing.
 */
public final class ChannelTopology {

    private static int version;

    private ChannelTopology() {
    }

    /**
     * @return the version of the connections. Changes whenever a connection changes.
     */
    public static int version() {
        return version;
    }

    /**
     * Records a change of a connection. Called by the blocks on the server.
     */
    public static void changed() {
        version++;
    }
}
