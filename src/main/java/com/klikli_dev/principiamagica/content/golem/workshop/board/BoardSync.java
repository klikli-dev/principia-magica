// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board;

import java.util.Arrays;

/**
 * What one player's board last received: the encoded snapshot and whether the player owns the workshop. A new snapshot goes out only when either
 * differs. The snapshot is compared as its encoded bytes, since an item stack has no equality the snapshot could use. Server side only.
 */
public final class BoardSync {

    private boolean sentOnce;
    private byte[] sent = new byte[0];
    private boolean sentOwner;

    /**
     * Records what the player would now receive, and tells whether it differs from what was sent last. The first call always differs.
     *
     * @param encoded the snapshot as it would be sent, encoded; empty if the board has no workshop
     * @param owner   whether the player owns the workshop
     * @return true if the player must be sent the snapshot now
     */
    public boolean update(byte[] encoded, boolean owner) {
        if (this.sentOnce && this.sentOwner == owner && Arrays.equals(this.sent, encoded)) {
            return false;
        }

        this.sentOnce = true;
        this.sent = encoded;
        this.sentOwner = owner;
        return true;
    }
}
