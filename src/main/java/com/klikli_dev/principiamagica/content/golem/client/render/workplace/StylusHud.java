// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.client.render.workplace;

import com.klikli_dev.principiamagica.client.hud.InfoRow;
import com.klikli_dev.principiamagica.content.KeyCombo;
import com.klikli_dev.principiamagica.content.golem.client.ClientGolemWorkplaceCache;
import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceTargeting.TargetedCorner;
import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceTargeting.TargetedContainer;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.item.StylusActions;
import com.klikli_dev.principiamagica.content.golem.item.StylusActions.EditFailure;
import com.klikli_dev.principiamagica.content.golem.item.StylusClick;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.PendingGlyph;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkFootprint;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.client.WorkshopHighlights;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineSide;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopParts;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.WorldPickMode;
import com.klikli_dev.principiamagica.content.meridian.block.MeridianDaisBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticNode;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * The stylus panel of the crosshair HUD, while a stylus is held. Looking at a container linked to the selected golem shows its role.
 * Looking at one of the player's own golems shows its name, a status dot and the status hint if it has a problem. Drawn by
 * {@link com.klikli_dev.principiamagica.client.hud.CrosshairHud}.
 */
public final class StylusHud {

    private static final int OK_COLOR = 0xFF55DD55;
    private static final int NEUTRAL_COLOR = InfoRow.NEUTRAL_COLOR;
    private static final int PROBLEM_COLOR = InfoRow.PROBLEM_COLOR;

    private StylusHud() {
    }

    /**
     * @return the rows of the stylus panel, empty if no stylus is held or nothing is targeted.
     */
    public static List<InfoRow> rows(Minecraft minecraft) {
        Player player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null || WorldPickMode.isActive()) {
            return List.of();
        }

        ItemStack stylus = WorkplaceTargeting.heldStylus(player);
        if (stylus == null) {
            return List.of();
        }

        if (minecraft.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof GolemEntity golem
                && player.getUUID().equals(golem.getOwnerUUID())) {
            boolean isSelected = golem.getUUID().equals(stylus.get(DataComponentRegistry.STYLUS_SELECTION.get()));
            return golemRows(golem, isSelected);
        }

        // Also while a corner is pending, so the sneak-click unlink hint of a linked container is shown
        TargetedContainer container = WorkplaceTargeting.containerAtCrosshair(minecraft);
        // A configurable block shows its setting, unless the golem has a claim on what is targeted
        boolean workplaceTargeted = container != null
                || WorkplaceTargeting.pendingGlyph(stylus, level) != null
                || WorkplaceTargeting.targetedCorner(minecraft) != null
                || WorkplaceTargeting.targetedZone(minecraft) != null;
        if (!workplaceTargeted) {
        }

        List<InfoRow> rows = new ArrayList<>();
        // A linked machine is no storage container: its face is not "not linked", the role of the face is shown by the hint
        if (container != null && !onLinkedPart(minecraft, level)) {
            Component status = container.role() == null
                    ? Component.translatable("hud.principiamagica.stylus.not_linked")
                    : roleName(container.role());
            rows.add(InfoRow.plain(status));
        }
        rows.addAll(workplaceHints(minecraft, stylus, level, container));
        return rows;
    }

    private static InfoRow neutral(Component text) {
        return InfoRow.colored(text, NEUTRAL_COLOR);
    }

    private static InfoRow problem(Component text) {
        return InfoRow.colored(text, PROBLEM_COLOR);
    }

    /**
     * @return the hint row of a board or a part, with the key the click's hint names
     */
    private static InfoRow workshopHint(StylusClick.TargetHint hint, boolean machine, boolean linked) {
        String key = switch (hint) {
            case SELECT_GOLEM -> "hud.principiamagica.stylus.hint.select_golem";
            case SELECT_WORKSHOP -> "hud.principiamagica.stylus.hint.select_workshop";
            case CLEAR_WORKSHOP -> "hud.principiamagica.stylus.hint.clear_workshop";
            case CONNECT_BOARD -> "hud.principiamagica.stylus.hint.connect_board";
            case TOGGLE_PART -> machine ? machineToggleKey(linked) : "hud.principiamagica.stylus.hint.toggle_part";
            case TOGGLE_PART_OF_WORKSHOP -> machine
                    ? machineToggleKey(linked)
                    : "hud.principiamagica.stylus.hint.toggle_part_of_workshop";
        };
        return neutral(Component.translatable(key, KeyCombo.RIGHT_CLICK.component(), KeyCombo.CROUCH_RIGHT_CLICK.component()));
    }

    /**
     * @return the hint of a machine's click. Only a linked machine mentions the sneak-click: it cycles the role of a linked machine's face, so an
     * unlinked machine does not promise it.
     */
    private static String machineToggleKey(boolean linked) {
        return linked ? "hud.principiamagica.stylus.hint.toggle_machine" : "hud.principiamagica.stylus.hint.link_machine";
    }

    /**
     * @return true if the crosshair is on a part of the selected workshop, as the server last sent it
     */
    private static boolean onLinkedPart(Minecraft minecraft, ClientLevel level) {
        return minecraft.hitResult instanceof BlockHitResult aimed && WorkshopHighlights.parts(level.dimension()).contains(aimed.getBlockPos());
    }

    /**
     * Context hints for the crosshair target while the stylus has a golem selected. They describe what the click does, in the order the
     * click resolves: the pending corner, a locked corner, a container, a corner, then the targeted zone box.
     */
    private static List<InfoRow> workplaceHints(Minecraft minecraft, ItemStack stylus, ClientLevel level, @Nullable TargetedContainer container) {
        List<InfoRow> hints = new ArrayList<>();
        UUID selected = stylus.get(DataComponentRegistry.STYLUS_SELECTION.get());
        GolemEntity golem = WorkplaceTargeting.findGolem(level, selected);

        // A board or a part is a workshop click, resolved before any corner or container, see StylusWorkshopInteraction
        if (minecraft.hitResult instanceof BlockHitResult aimed) {
            BlockState state = level.getBlockState(aimed.getBlockPos());
            // A face of a machine marked in the selected workshop, with a golem or a workshop selected: the sneak-click cycles its role, and a plain
            // click unlinks it, see StylusWorkshopInteraction
            Optional<MachineSide> role = WorkshopHighlights.role(level.dimension(), aimed.getBlockPos(), aimed.getDirection());
            if (role.isPresent()) {
                return List.of(neutral(Component.translatable("hud.principiamagica.machine_side.hint", MachineSide.faceName(aimed.getDirection()),
                                role.get().displayName(), KeyCombo.CROUCH_RIGHT_CLICK.component(), role.get().next().displayName())),
                        neutral(Component.translatable("hud.principiamagica.stylus.hint.unlink", KeyCombo.RIGHT_CLICK.component())));
            }
            if (state.getBlock() instanceof OrderBoardBlock) {
                Optional<UUID> workshop = level.getBlockEntity(aimed.getBlockPos()) instanceof OrderBoardBlockEntity board ? board.workshop() : Optional.empty();
                boolean selectedHere = workshop.isPresent() && workshop.equals(Optional.ofNullable(stylus.get(DataComponentRegistry.STYLUS_WORKSHOP.get())));
                return List.of(workshopHint(StylusClick.boardHint(golem != null, workshop.isPresent(), selectedHere), false, false));
            }
            if (WorkshopParts.isLinkableType(state)) {
                // The linked positions are the server's copy of the selected workshop, see WorkshopHighlights
                boolean linked = onLinkedPart(minecraft, level);
                return List.of(workshopHint(StylusClick.partHint(golem != null, stylus.has(DataComponentRegistry.STYLUS_WORKSHOP.get())),
                        WorkshopParts.isAllowed(state), linked));
            }
        }

        PendingGlyph pending = WorkplaceTargeting.pendingGlyph(stylus, level);
        if (pending != null) {
            boolean isMoving = pending.original().isPresent();
            hints.add(neutral(Component.translatable(isMoving
                    ? "hud.principiamagica.stylus.moving_corner"
                    : "hud.principiamagica.stylus.pending_corner")));
            boolean unreachable = golem == null || minecraft.player == null
                    || golem.distanceToSqr(minecraft.player) > StylusItem.MAX_DISTANCE_SQR;
            if (isMoving && unreachable) {
                // The move cannot be placed or cancelled until the golem is reachable again
                hints.add(neutral(Component.translatable("hud.principiamagica.stylus.hint.move_closer")));
                hints.add(neutral(Component.translatable("hud.principiamagica.stylus.hint.discard_move", KeyCombo.CROUCH_RIGHT_CLICK.component())));
                return hints;
            }

            BlockHitResult hovered = WorkplaceTargeting.hoveredHit(minecraft);
            if (hovered != null && golem != null) {
                Workplace workplace = ClientGolemWorkplaceCache.latest(golem.getId())
                        .map(ClientGolemWorkplaceCache.Entry::workplace)
                        .orElse(Workplace.EMPTY);
                BlockPos snapped = WorkplaceTargeting.snapReplaceable(level, hovered.getBlockPos());
                EditFailure failure = StylusActions.placeFootprint(workplace, level.dimension(), pending.pos().pos(), snapped.offset(0, pending.ghostLift(), 0)).failure();
                if (failure != null) {
                    hints.add(problem(failureMessage(failure)));
                }
            }
            hints.add(neutral(Component.translatable("hud.principiamagica.stylus.hint.lift_next", KeyCombo.CROUCH_SCROLL.component())));
            hints.add(neutral(Component.translatable(isMoving
                    ? "hud.principiamagica.stylus.hint.place_moved_corner"
                    : "hud.principiamagica.stylus.hint.carve_opposite", KeyCombo.RIGHT_CLICK.component())));
            if (container != null && container.linked()) {
                // With a pending corner, a plain click still carves, but a sneak-click on a linked container unlinks it
                hints.add(neutral(Component.translatable("hud.principiamagica.stylus.hint.unlink", KeyCombo.CROUCH_RIGHT_CLICK.component())));
            }
            hints.add(neutral(Component.translatable("hud.principiamagica.stylus.hint.cancel", KeyCombo.RIGHT_CLICK.component())));
            return hints;
        }

        // With no golem selected the stylus drives Meridian optics: auto-aim selection, pitch stepping, lock/unlock, or Dais start.
        if (selected == null) {
            GlobalPos pendingOptic = stylus.get(DataComponentRegistry.STYLUS_OPTIC.get());
            if (pendingOptic != null && pendingOptic.dimension().equals(level.dimension())) {
                hints.add(neutral(Component.translatable("hud.principiamagica.stylus.aiming_optic")));
                if (minecraft.hitResult instanceof BlockHitResult meridianAimed
                        && level.getBlockEntity(meridianAimed.getBlockPos()) instanceof OpticNode optic) {
                    if (pendingOptic.pos().equals(meridianAimed.getBlockPos())) {
                        hints.add(neutral(Component.translatable("hud.principiamagica.stylus.hint.meridian_cancel", KeyCombo.RIGHT_CLICK.component())));
                        hints.add(neutral(Component.translatable("hud.principiamagica.stylus.hint.meridian_pitch", KeyCombo.CROUCH_SCROLL.component())));
                        String lockKey = optic.aim().locked()
                                ? "hud.principiamagica.stylus.hint.meridian_unlock"
                                : "hud.principiamagica.stylus.hint.meridian_lock";
                        hints.add(neutral(Component.translatable(lockKey, KeyCombo.CROUCH_RIGHT_CLICK.component())));
                    } else {
                        hints.add(neutral(Component.translatable("hud.principiamagica.stylus.hint.meridian_aim_here", KeyCombo.RIGHT_CLICK.component())));
                    }
                    return hints;
                }
                hints.add(neutral(Component.translatable("hud.principiamagica.stylus.hint.meridian_pick_target", KeyCombo.RIGHT_CLICK.component())));
                hints.add(neutral(Component.translatable("hud.principiamagica.stylus.hint.cancel", KeyCombo.RIGHT_CLICK.component())));
                return hints;
            }
            if (minecraft.hitResult instanceof BlockHitResult meridianAimed) {
                BlockEntity target = level.getBlockEntity(meridianAimed.getBlockPos());
                // Ray faults are shown by the block info rows (LibationInfo), not repeated in the stylus hint.
                if (target instanceof MeridianDaisBlockEntity dais) {
                    if (dais.canStart()) {
                        return List.of(neutral(Component.translatable("hud.principiamagica.stylus.hint.meridian_start", KeyCombo.RIGHT_CLICK.component())));
                    }
                    return List.of();
                }
                if (target instanceof OpticNode optic && optic.isAimable()) {
                    hints.add(neutral(Component.translatable("hud.principiamagica.stylus.hint.meridian_aim", KeyCombo.RIGHT_CLICK.component())));
                    hints.add(neutral(Component.translatable("hud.principiamagica.stylus.hint.meridian_pitch", KeyCombo.CROUCH_SCROLL.component())));
                    String lockKey = optic.aim().locked()
                            ? "hud.principiamagica.stylus.hint.meridian_unlock"
                            : "hud.principiamagica.stylus.hint.meridian_lock";
                    hints.add(neutral(Component.translatable(lockKey, KeyCombo.CROUCH_RIGHT_CLICK.component())));
                    return hints;
                }
            }
        }

        if (golem == null) {
            hints.add(neutral(Component.translatable("hud.principiamagica.stylus.hint.select_golem", KeyCombo.RIGHT_CLICK.component())));
            return hints;
        }

        TargetedCorner corner = WorkplaceTargeting.targetedCorner(minecraft);
        if (corner != null && (corner.locked() || container == null)) {
            if (corner.locked()) {
                hints.add(neutral(Component.translatable("hud.principiamagica.stylus.corner_locked")));
            }
            hints.add(neutral(Component.translatable("hud.principiamagica.stylus.hint.lift_corner", KeyCombo.CROUCH_SCROLL.component())));
            hints.add(neutral(Component.translatable("hud.principiamagica.stylus.hint.move_corner", KeyCombo.RIGHT_CLICK.component())));
            hints.add(neutral(Component.translatable("hud.principiamagica.stylus.hint.erase", KeyCombo.CROUCH_RIGHT_CLICK.component())));
            return hints;
        }

        if (container != null) {
            return containerHints(container, StylusClick.linkRoles(golem.getJob()));
        }

        if (WorkplaceTargeting.targetedZone(minecraft) != null) {
            hints.add(neutral(Component.translatable("hud.principiamagica.stylus.hint.erase", KeyCombo.CROUCH_RIGHT_CLICK.component())));
            hints.add(neutral(Component.translatable("hud.principiamagica.stylus.hint.corner_options")));
        }
        return hints;
    }

    /**
     * The hints of a container under the crosshair, in the order of the click: the missing warning if it is gone, the plain click
     * (sets the next role, or unlinks after deposit), and the sneak-click that unlinks if it is linked.
     */
    private static List<InfoRow> containerHints(TargetedContainer container, List<ContainerRole> roles) {
        List<InfoRow> hints = new ArrayList<>();
        if (container.missing()) {
            hints.add(problem(Component.translatable("gui.principiamagica.golem.missing_container")));
        }

        ContainerRole next = StylusClick.nextRole(container.role(), roles);
        if (next == null) {
            hints.add(neutral(Component.translatable("hud.principiamagica.stylus.hint.unlink", KeyCombo.RIGHT_CLICK.component())));
        } else {
            String key = container.linked() ? "hud.principiamagica.stylus.hint.set_role" : "hud.principiamagica.stylus.hint.link_as";
            hints.add(neutral(Component.translatable(key, KeyCombo.RIGHT_CLICK.component(), roleName(next))));
        }

        if (container.linked()) {
            hints.add(neutral(Component.translatable("hud.principiamagica.stylus.hint.unlink", KeyCombo.CROUCH_RIGHT_CLICK.component())));
        }
        return hints;
    }

    private static Component failureMessage(EditFailure failure) {
        return switch (failure) {
            case CORNER_OCCUPIED -> Component.translatable("message.principiamagica.stylus.corner_occupied");
            case OUT_OF_BOUNDS -> Component.translatable("message.principiamagica.stylus.out_of_bounds");
            case TOO_LARGE, NOT_FOUND -> Component.translatable("message.principiamagica.stylus.footprint_too_large",
                    WorkFootprint.MAX_SIZE, WorkFootprint.MAX_SIZE);
        };
    }

    /**
     * @return the rows of a golem of the player: its name with the status dot, the status hint if it has a problem, and the select hint.
     */
    private static List<InfoRow> golemRows(GolemEntity golem, boolean selected) {
        GolemStatus status = golem.getStatus();
        List<InfoRow> rows = new ArrayList<>();
        rows.add(InfoRow.plain(golem.getName()).marked(statusColor(status)));
        if (status == GolemStatus.WAITING_MACHINE) {
            rows.add(InfoRow.plain(status.title(golem.getMissing())));
        } else if (status.namesItem(golem.getMissing())) {
            rows.add(InfoRow.plain(status.description(golem.getMissing(), golem.getMissingAmount(), golem.getTabletResult())));
        } else if (status != GolemStatus.OK) {
            rows.add(InfoRow.plain(hintOf(status)));
        }
        String hintKey = selected ? "hud.principiamagica.stylus.hint.deselect" : "hud.principiamagica.stylus.hint.select";
        rows.add(neutral(Component.translatable(hintKey, KeyCombo.RIGHT_CLICK.component())));
        return rows;
    }

    private static Component roleName(ContainerRole role) {
        return Component.translatable("hud.principiamagica.stylus.role." + role.name().toLowerCase(Locale.ROOT));
    }

    private static Component hintOf(GolemStatus status) {
        return Component.translatable("gui.principiamagica.golem.status_hint." + status.name().toLowerCase(Locale.ROOT));
    }

    private static int statusColor(GolemStatus status) {
        if (status == GolemStatus.OK) {
            return OK_COLOR;
        }

        return status.isProblem() ? PROBLEM_COLOR : NEUTRAL_COLOR;
    }
}
