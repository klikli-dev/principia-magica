// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

/**
 * What the display chooser's grid says while it has no items to show. The decision is kept apart from the screen, so the gametests can check it
 * without a client.
 */
public enum SealChooserMessage {
    /**
     * The grid shows items, or it is empty because of the search, which shows nothing at all.
     */
    NONE,
    /**
     * The seal has no rules, so nothing can be picked.
     */
    NO_RULES,
    /**
     * The matching has not finished, and it has found nothing yet.
     */
    CHECKING,
    /**
     * The matching has finished and found nothing.
     */
    NO_MATCH;

    /**
     * @param hasRules   whether the seal has rules
     * @param hasMatches whether the matching found any item, before the search filters them
     * @param finished   whether the matching is done
     * @return the message for the grid
     */
    public static SealChooserMessage of(boolean hasRules, boolean hasMatches, boolean finished) {
        if (!hasRules) {
            return NO_RULES;
        }

        if (hasMatches) {
            return NONE;
        }

        return finished ? NO_MATCH : CHECKING;
    }
}
