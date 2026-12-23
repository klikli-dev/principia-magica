// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workplace;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;

/**
 * Whether a golem works in a work area. A job without a zone (storage) works from its container links alone: its work area is neither
 * shown nor editable. The stored work area itself is kept, so it returns with another axiom.
 */
public final class WorkArea {

    private WorkArea() {
    }

    /**
     * @return true if the golem's job works inside its work area. A golem without a job keeps its work area editable, as it is set up before its job.
     */
    public static boolean usedBy(GolemEntity golem) {
        return golem.getJob().map(job -> job.hasZone()).orElse(true);
    }
}
