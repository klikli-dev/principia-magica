// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.client.render.workplace;

import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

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
    public static void render(WorkplaceGeometry geometry, ContainerLink link, boolean missing, float alpha, double time) {
        int color = missing ? MISSING_COLOR : colorOf(link.role());
        float pulse = WorkplaceGeometry.pulse(time, 0.12, 0.55F);
        AABB box = new AABB(link.pos()).inflate(0.01);

        geometry.boxFaces(box, WorkplaceGeometry.argb(color, alpha * 0.05F * pulse));
        geometry.boxEdges(box, WorkplaceGeometry.argb(color, alpha * pulse));

        Vec3 glyphCentre = Vec3.atCenterOf(link.pos()).add(0.0, 0.9 + 0.08 * Math.sin(time * 0.08), 0.0);
        if (isModeIcon(link.role())) {
            // The mode icons keep their own colours, a missing container only gets the red tint
            int tint = missing ? MISSING_COLOR : 0xFFFFFF;
            geometry.modeIcon(glyphCentre, MODE_ICON_SIZE, link.role(), WorkplaceGeometry.argb(tint, alpha));
        } else {
            geometry.glyph(glyphCentre, 0.3F, glyphOf(link.role()), WorkplaceGeometry.argb(color, alpha));
        }
    }

    /**
     * @return whether the role floats its mode icon over its containers, instead of a glyph in its role colour
     */
    public static boolean isModeIcon(ContainerRole role) {
        return role == ContainerRole.INTAKE || role == ContainerRole.SORTED || role == ContainerRole.CATCH_ALL;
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

    /**
     * @return the glyph of a work role; the storage roles are drawn as mode icons, see {@link #isModeIcon}
     */
    private static WorkplaceGeometry.Glyph glyphOf(ContainerRole role) {
        return switch (role) {
            case SUPPLY -> WorkplaceGeometry.Glyph.PLUS;
            case DEPOSIT -> WorkplaceGeometry.Glyph.CROSS;
            case BOTH -> WorkplaceGeometry.Glyph.STAR;
            case SORTED, CATCH_ALL, INTAKE -> throw new IllegalArgumentException("Storage role " + role + " is drawn as a mode icon");
        };
    }
}
