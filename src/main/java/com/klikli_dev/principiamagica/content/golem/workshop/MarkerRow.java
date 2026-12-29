// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure layout for the row of floating symbols drawn over a container when a stylus is held.
 * Keeps every icon the same size and bob as the mode icons, spaced cleanly in one horizontal camera-facing row so symbols never overlap.
 */
public final class MarkerRow {

    /** Side length in blocks of each floating symbol. */
    public static final float ICON_SIZE = 0.4F;
    /** Clear gap in blocks between neighbouring symbols in the row. */
    public static final float GAP = 0.1F;
    /** Vertical offset above the container's centre. */
    public static final double HEIGHT = 0.9;
    /** Vertical bob amplitude in blocks. */
    public static final double BOB_AMPLITUDE = 0.08;
    /** Bob speed in radians per tick. */
    public static final double BOB_SPEED = 0.08;

    /**
     * Sprite icons used to represent {@link ContainerRole} values in the floating marker row.
     */
    public enum RoleIcon {
        SUPPLY("icon_supply"),
        DEPOSIT("icon_deposit"),
        SORTED("icon_sorted"),
        CATCH_ALL("icon_catch_all"),
        INTAKE("icon_intake");

        private final String spriteName;

        RoleIcon(String spriteName) {
            this.spriteName = spriteName;
        }

        public String spriteName() {
            return this.spriteName;
        }

        public Identifier texture() {
            return PrincipiaMagica.loc("textures/gui/sprites/golem/" + this.spriteName + ".png");
        }
    }

    private MarkerRow() {
    }

    /**
     * @return the floating sprite icon(s) representing {@code role}, left to right.
     * {@link ContainerRole#BOTH} shows supply and deposit side by side as two slots.
     */
    public static List<RoleIcon> roleIcons(ContainerRole role) {
        return switch (role) {
            case SUPPLY -> List.of(RoleIcon.SUPPLY);
            case DEPOSIT -> List.of(RoleIcon.DEPOSIT);
            case BOTH -> List.of(RoleIcon.SUPPLY, RoleIcon.DEPOSIT);
            case SORTED -> List.of(RoleIcon.SORTED);
            case CATCH_ALL -> List.of(RoleIcon.CATCH_ALL);
            case INTAKE -> List.of(RoleIcon.INTAKE);
        };
    }

    /**
     * @return number of horizontal slots occupied by a linked container's marker row
     */
    public static int slotCount(ContainerRole role, boolean delivery, boolean pickup) {
        return roleIcons(role).size() + (delivery ? 1 : 0) + (pickup ? 1 : 0);
    }

    /**
     * @param time game time plus partial tick
     * @return the height above the container's block centre for the current bob phase
     */
    public static double bobY(double time) {
        return HEIGHT + BOB_AMPLITUDE * Math.sin(time * BOB_SPEED);
    }

    /**
     * Computes the centres of {@code count} symbols arranged horizontally around {@code centre}, spaced {@link #ICON_SIZE} + {@link #GAP} apart
     * along {@code rightUnit}.
     *
     * @param centre    the row's centre point in world space
     * @param rightUnit unit vector pointing to the camera's right
     * @param count     number of symbols in the row
     * @return one centre per symbol, left to right
     */
    public static List<Vec3> positions(Vec3 centre, Vec3 rightUnit, int count) {
        if (count <= 0) {
            return List.of();
        }
        double step = ICON_SIZE + GAP;
        double start = -0.5 * (count - 1) * step;
        List<Vec3> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            result.add(centre.add(rightUnit.scale(start + i * step)));
        }
        return result;
    }

    /**
     * @param camera the camera position
     * @param centre the centre being faced
     * @return unit horizontal vector pointing to the camera's right
     */
    public static Vec3 cameraRight(Vec3 camera, Vec3 centre) {
        Vec3 toCamera = camera.subtract(centre);
        if (toCamera.lengthSqr() < 1.0E-10) {
            return new Vec3(1.0, 0.0, 0.0);
        }
        Vec3 right = new Vec3(0.0, 1.0, 0.0).cross(toCamera.normalize());
        return right.lengthSqr() < 1.0E-10 ? new Vec3(1.0, 0.0, 0.0) : right.normalize();
    }
}
