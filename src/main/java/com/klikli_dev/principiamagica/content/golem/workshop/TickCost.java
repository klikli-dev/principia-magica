// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import java.util.HashMap;
import java.util.Map;

/**
 * Counts the costly work of productions, for the tests: how often a destination is computed, a storage index built, the key of the recipes built,
 * the reservations summed and a machine's output looked at. Only owners that are watched are counted, so this costs a lookup in an empty map.
 */
public final class TickCost {

    public enum Work {
        /** By golem. */
        DESTINATION,
        /** By the position of the first link of the workplace. */
        STORAGE_INDEX,
        /** By workshop. */
        RECIPE_KEY,
        /** By storage. */
        RESERVATION_SUM,
        /** By golem. */
        OUTPUT_CHECK
    }

    private static final Map<Object, int[]> WATCHED = new HashMap<>();

    private TickCost() {
    }

    public static void watch(Object owner) {
        WATCHED.put(owner, new int[Work.values().length]);
    }

    public static void unwatch(Object owner) {
        WATCHED.remove(owner);
    }

    public static void count(Work work, Object owner) {
        int[] counts = WATCHED.get(owner);
        if (counts != null) {
            counts[work.ordinal()]++;
        }
    }

    public static int of(Work work, Object owner) {
        int[] counts = WATCHED.get(owner);
        return counts == null ? 0 : counts[work.ordinal()];
    }
}