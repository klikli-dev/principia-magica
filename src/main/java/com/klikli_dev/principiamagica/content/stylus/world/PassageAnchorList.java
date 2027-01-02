// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.world;

import com.klikli_dev.principiamagica.content.stylus.item.StylusCollet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Pure, client-independent filtering, sorting and reachability logic for the Travel Anchor chooser screen.
 */
public final class PassageAnchorList {

    public static final String[] DIRECTION_KEYS = {
            "north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest"
    };

    public enum Status {
        REACHABLE,
        TOO_FAR,
        TOO_EXPENSIVE
    }

    public record Entry(BlockPos pos, String name, String icon, int color, double distance, int cost, int directionIndex, Status status) {
        public boolean reachable() {
            return this.status == Status.REACHABLE;
        }
    }

    private PassageAnchorList() {
    }

    /**
     * Builds the sorted, filtered list of anchors for the chooser screen.
     *
     * @param anchors        all anchors known in the current dimension
     * @param origin         the player's current position
     * @param exclude        the anchor the player is standing on, or null
     * @param query          case-insensitive substring filter applied to the resolved display name
     * @param maxRange       maximum allowed teleport distance (e.g. collet list range or standalone list range)
     * @param collet         the stylus collet when paying Solar Ka, or null for free standalone travel
     * @param availableLight current Solar light in the stylus (ignored when creative or standalone)
     * @param creative       whether the player is in creative mode
     * @param displayName    resolves an anchor entry to the display name shown in the UI and searched against
     */
    public static List<Entry> build(List<PassageAnchorData.AnchorEntry> anchors, Vec3 origin,
                                    @Nullable BlockPos exclude, String query, double maxRange,
                                    @Nullable StylusCollet collet, int availableLight, boolean creative,
                                    Function<PassageAnchorData.AnchorEntry, String> displayName) {
        if (anchors.isEmpty()) {
            return List.of();
        }
        String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<Entry> result = new ArrayList<>();
        for (PassageAnchorData.AnchorEntry anchor : anchors) {
            BlockPos pos = anchor.pos();
            if (exclude != null && pos.equals(exclude)) {
                continue;
            }
            String name = displayName.apply(anchor);
            if (!normalizedQuery.isEmpty() && !name.toLowerCase(Locale.ROOT).contains(normalizedQuery)) {
                continue;
            }
            double distance = origin.distanceTo(PassageAnchors.center(pos));
            int cost = collet != null ? PassageTeleport.anchorStepCost(collet, distance) : 0;
            Status status = statusOf(distance, maxRange, collet != null, cost, availableLight, creative);
            result.add(new Entry(pos.immutable(), name, anchor.icon(), anchor.color(), distance, cost, directionIndex(origin, pos), status));
        }
        result.sort(Comparator
                .comparingDouble(Entry::distance)
                .thenComparingInt(entry -> entry.pos().getY())
                .thenComparingInt(entry -> entry.pos().getX())
                .thenComparingInt(entry -> entry.pos().getZ()));
        return result;
    }

    public static Status statusOf(double distance, double maxRange, boolean hasCost, int cost,
                                  int availableLight, boolean creative) {
        if (distance > maxRange + 1.0E-6) {
            return Status.TOO_FAR;
        }
        if (hasCost && !creative && availableLight < cost) {
            return Status.TOO_EXPENSIVE;
        }
        return Status.REACHABLE;
    }

    public static int directionIndex(Vec3 origin, BlockPos pos) {
        double dx = pos.getX() + 0.5 - origin.x;
        double dz = pos.getZ() + 0.5 - origin.z;
        double degrees = Math.toDegrees(Math.atan2(dx, -dz));
        return Math.floorMod((int) Math.round(degrees / 45.0), 8);
    }
}
