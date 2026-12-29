// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.client.render.workplace;

import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.MarkerRow;
import com.klikli_dev.principiamagica.content.golem.workshop.PlacePicking;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class LinkRenderer {

    public static final int SUPPLY_COLOR = 0x3366FF;
    public static final int DEPOSIT_COLOR = 0xFF8800;
    public static final int BOTH_COLOR = 0x33FF55;
    public static final int SORTED_COLOR = 0xB35CFF;
    public static final int CATCH_ALL_COLOR = 0xFFE14D;
    public static final int INTAKE_COLOR = 0x4DE8FF;
    public static final int MISSING_COLOR = 0xFF5555;

    /**
     * Side length in blocks of a mode icon floating over a storage container.
     */
    public static final float MODE_ICON_SIZE = 0.4F;

    private LinkRenderer() {
    }

    /**
     * The client cannot reliably query item capabilities, so a link counts as missing when its chunk is loaded and there is no block entity
     * at its position. A broken container leaves air, and whatever replaced it usually has no block entity. Positions in unloaded chunks are
     * never judged missing. Mods with containers that have no block entity would show as missing here, though the server still uses them.
     *
     * @return whether the linked position is loaded and has no block entity
     */
    public static boolean isMissing(Level level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockEntity(pos) == null;
    }

    /**
     * @param missing whether the container is missing, drawn in red instead of its role color
     */
    public static void render(WorkplaceGeometry geometry, Level level, ContainerLink link, boolean missing, float alpha, double time) {
        render(geometry, level, link, missing, false, false, alpha, time);
    }

    /**
     * Draws a linked container's box and its floating symbol row: the role sprite icon(s) plus delivery and/or pickup symbols beside them in one row.
     * {@link ContainerRole#BOTH} shows supply and deposit side by side as two slots. A double chest is outlined whole, with the row centred over both
     * halves; the caller draws only the first half it meets, see {@link WorkplaceOverlayRenderer}.
     *
     * @param missing  whether the container is missing, drawn in red instead of its role color
     * @param delivery whether this container is the workshop's delivery chest
     * @param pickup   whether this container is the workshop's pickup chest
     */
    public static void render(WorkplaceGeometry geometry, Level level, ContainerLink link, boolean missing, boolean delivery, boolean pickup,
                              float alpha, double time) {
        render(geometry, PlacePicking.containerBox(level, link.pos()), link, missing, delivery, pickup, alpha, time);
    }

    /**
     * Same as {@link #render(WorkplaceGeometry, Level, ContainerLink, boolean, boolean, boolean, float, double)}, using a pre-computed {@code box}
     * (for unloaded chunks where {@link PlacePicking#containerBox} must not be called).
     */
    public static void render(WorkplaceGeometry geometry, AABB box, ContainerLink link, boolean missing, boolean delivery, boolean pickup,
                              float alpha, double time) {
        int color = missing ? MISSING_COLOR : colorOf(link.role());
        float pulse = WorkplaceGeometry.pulse(time, 0.12, 0.55F);
        AABB inflated = box.inflate(0.01);

        geometry.boxFaces(inflated, WorkplaceGeometry.argb(color, alpha * 0.05F * pulse));
        geometry.boxEdges(inflated, WorkplaceGeometry.argb(color, alpha * pulse));

        List<MarkerRow.RoleIcon> icons = MarkerRow.roleIcons(link.role());
        int count = MarkerRow.slotCount(link.role(), delivery, pickup);
        Vec3 centre = box.getCenter().add(0.0, MarkerRow.bobY(time), 0.0);
        Vec3 right = MarkerRow.cameraRight(geometry.camera(), centre);
        List<Vec3> positions = MarkerRow.positions(centre, right, count);

        // Role and marker icons keep their own colours; a missing container only gets the red tint.
        int iconColor = WorkplaceGeometry.argb(missing ? MISSING_COLOR : 0xFFFFFF, alpha);
        int idx = 0;
        for (MarkerRow.RoleIcon icon : icons) {
            geometry.roleIcon(positions.get(idx++), MODE_ICON_SIZE, icon, iconColor);
        }
        if (delivery) {
            geometry.placeIcon(positions.get(idx++), MODE_ICON_SIZE, false, iconColor, false);
        }
        if (pickup) {
            geometry.placeIcon(positions.get(idx), MODE_ICON_SIZE, true, iconColor, false);
        }
    }

    public static int colorOf(ContainerRole role) {
        return switch (role) {
            case SUPPLY -> SUPPLY_COLOR;
            case DEPOSIT -> DEPOSIT_COLOR;
            case BOTH -> BOTH_COLOR;
            case SORTED -> SORTED_COLOR;
            case CATCH_ALL -> CATCH_ALL_COLOR;
            case INTAKE -> INTAKE_COLOR;
        };
    }
}
