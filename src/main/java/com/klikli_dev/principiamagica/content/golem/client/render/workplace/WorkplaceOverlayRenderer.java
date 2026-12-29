// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.client.render.workplace;

import com.klikli_dev.principiamagica.content.golem.client.ClientGolemWorkplaceCache;
import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceTargeting.TargetedCorner;
import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceTargeting.TargetedLink;
import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceTargeting.TargetedZone;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.GolemJob;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.PendingGlyph;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkFootprint;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkArea;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.PlacePicking;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.WorldPickMode;
import com.klikli_dev.principiamagica.content.golem.workshop.client.WorkshopHighlights;
import com.klikli_dev.principiamagica.content.golem.workshop.client.WorkshopRenderer;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Draws the workplace of the golem selected on a held stylus: footprints with 8 interactive corner glyphs, container links,
 * anchor, work target, and the pending corner with a preview of the footprint under the cursor. Elements fade in and out
 * when the stylus is equipped, unequipped or the selection changes.
 */
public class WorkplaceOverlayRenderer {

    private static final long SPARKLE_INTERVAL_TICKS = 4;
    private static final double SPARKLE_RANGE_SQR = 32.0 * 32.0;
    private static final int HIGHLIGHT_COLOR = 0xFFFFFF;

    private final FadingElementTracker<UUID> golemFade = new FadingElementTracker<>();
    private final FadingElementTracker<PendingGlyph> cornerFade = new FadingElementTracker<>();
    private final PendingZoneRenderer pending = new PendingZoneRenderer();
    private MultiBufferSource.@Nullable BufferSource buffers;
    @Nullable
    private TargetedCorner targetedCorner;
    @Nullable
    private TargetedZone targetedZone;
    @Nullable
    private TargetedLink targetedLink;

    public void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        ClientLevel level = minecraft.level;

        ItemStack stylus = player == null || level == null ? null : WorkplaceTargeting.heldStylus(player);
        UUID selected = stylus == null ? null : stylus.get(DataComponentRegistry.STYLUS_SELECTION.get());
        PendingGlyph corner = stylus == null ? null : WorkplaceTargeting.pendingGlyph(stylus, level);

        GolemEntity selectedGolem = level == null ? null : WorkplaceTargeting.findGolem(level, selected);
        Workplace workplace = selectedGolem == null ? Workplace.EMPTY : ClientGolemWorkplaceCache.latest(selectedGolem.getId())
                .map(ClientGolemWorkplaceCache.Entry::workplace)
                .orElse(Workplace.EMPTY);

        this.golemFade.tick(selected);
        this.cornerFade.tick(corner);
        this.pending.tick(level, corner, WorkplaceTargeting.hoveredHit(minecraft), workplace);
        // A golem without a work area (storage) has no corners or zones to target, see WorkArea
        boolean hasWorkArea = selectedGolem == null || WorkArea.usedBy(selectedGolem);
        this.targetedCorner = hasWorkArea ? WorkplaceTargeting.targetedCorner(minecraft) : null;
        this.targetedZone = hasWorkArea ? WorkplaceTargeting.targetedZone(minecraft) : null;
        // A locked corner takes the click over a link under it, so that link is not highlighted
        boolean cornerLocked = this.targetedCorner != null && this.targetedCorner.locked();
        this.targetedLink = cornerLocked ? null : WorkplaceTargeting.targetedLink(minecraft);

        if (player != null && level != null) {
            this.spawnSparkles(level, player);
        }
    }

    public void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentParticles event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || WorldPickMode.isActive()) {
            return;
        }

        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        boolean golemVisible = this.golemFade.isVisible(partialTick);
        PendingGlyph corner = this.cornerFade.isVisible(partialTick) ? this.cornerFade.key() : null;
        if (!golemVisible && corner == null) {
            return;
        }

        Vec3 camera = minecraft.gameRenderer.getMainCamera().position();
        MultiBufferSource.BufferSource buffers = this.buffers();
        WorkplaceGeometry geometry = new WorkplaceGeometry(buffers, event.getPoseStack().last(), camera);
        double time = level.getGameTime() + partialTick;

        if (golemVisible) {
            this.renderGolem(minecraft, geometry, level, this.golemFade.key(), this.golemFade.alpha(partialTick), partialTick, time);
        }

        if (corner != null) {
            this.pending.render(geometry, corner, this.cornerFade.alpha(partialTick), partialTick, time);
        }

        // Draws in the insertion order of the fixed buffers: fill, beam, ribbon, glyph, glyph x-ray.
        buffers.endBatch();
    }

    /**
     * Buffer source with a fixed buffer per workplace render type, see {@link WorkplaceGeometry#newBufferSource}.
     */
    private MultiBufferSource.BufferSource buffers() {
        if (this.buffers == null) {
            this.buffers = WorkplaceGeometry.newBufferSource();
        }
        return this.buffers;
    }

    private void spawnSparkles(ClientLevel level, Player player) {
        UUID golemId = this.golemFade.key();
        if (golemId == null || this.golemFade.alpha(1.0F) < 1.0F || level.getGameTime() % SPARKLE_INTERVAL_TICKS != 0) {
            return;
        }

        GolemEntity golem = WorkplaceTargeting.findGolem(level, golemId);
        if (golem == null || golem.distanceToSqr(player) > SPARKLE_RANGE_SQR || !WorkArea.usedBy(golem)) {
            return;
        }

        int below = golem.getJob().map(GolemJob::below).orElse(WorkFootprint.DEFAULT_BELOW);
        int above = golem.getJob().map(GolemJob::above).orElse(WorkFootprint.DEFAULT_ABOVE);
        ClientGolemWorkplaceCache.latest(golem.getId())
                .ifPresent(entry -> WorkplaceSparkles.spawn(level, entry.workplace().zones(level.dimension(), below, above)));
    }

    private void renderGolem(Minecraft minecraft, WorkplaceGeometry geometry, ClientLevel level, @Nullable UUID golemId, float alpha, float partialTick, double time) {
        GolemEntity golem = WorkplaceTargeting.findGolem(level, golemId);
        if (golem == null) {
            return;
        }

        double range = minecraft.options.getEffectiveRenderDistance() * 16.0 + 16.0;
        double rangeSqr = range * range;
        Vec3 camera = geometry.camera();
        Vec3 feet = golem.getPosition(partialTick);

        if (!WorkplaceGeometry.isWithin(feet, camera, rangeSqr)) {
            return;
        }

        SelectedGolemRenderer.render(geometry, feet, golem.getBbWidth(), alpha, time);

        ClientGolemWorkplaceCache.latest(golem.getId()).ifPresent(entry -> {
            // Other loaded members of the shared storage get a smaller amber ring, so the storage's members are visible at a glance
            for (UUID member : entry.sharedMembers()) {
                GolemEntity other = member.equals(golem.getUUID()) ? null : WorkplaceTargeting.findGolem(level, member);
                if (other != null) {
                    Vec3 otherFeet = other.getPosition(partialTick);
                    if (WorkplaceGeometry.isWithin(otherFeet, camera, rangeSqr)) {
                        SelectedGolemRenderer.renderMember(geometry, otherFeet, other.getBbWidth(), alpha, time);
                    }
                }
            }

            entry.anchor().ifPresent(anchor -> AnchorRenderer.render(geometry, anchor.pos(), alpha, time));

            @Nullable
            TargetedCorner highlight = this.targetedCorner != null && this.targetedCorner.golemId() == golem.getId()
                    ? this.targetedCorner
                    : null;
            @Nullable
            TargetedZone zoneHighlight = highlight == null && this.targetedZone != null && this.targetedZone.golemId() == golem.getId()
                    ? this.targetedZone
                    : null;

            // The stored footprints of a golem without a work area are kept, but not drawn, see WorkArea
            int drawnFootprints = WorkArea.usedBy(golem) ? entry.workplace().footprints().size() : 0;
            for (int i = 0; i < drawnFootprints; i++) {
                WorkFootprint footprint = entry.workplace().footprints().get(i);
                if (!footprint.isInDimension(level.dimension())) {
                    continue;
                }
                BlockPos highlightedCornerBlock = highlight != null && highlight.footprintIndex() == i ? highlight.block() : null;
                AABB box = footprint.zone(0, 0).aabb();
                if (WorkplaceGeometry.isWithin(box.getCenter(), camera, rangeSqr)) {
                    ZoneRenderer.render(geometry, footprint, highlightedCornerBlock, alpha, time);
                }

                boolean highlightBox = highlightedCornerBlock != null || (zoneHighlight != null && zoneHighlight.hit().index() == i);
                if (highlightBox) {
                    geometry.boxEdges(box.inflate(0.01), WorkplaceGeometry.argb(HIGHLIGHT_COLOR, alpha * WorkplaceGeometry.pulse(time, 0.25, 0.4F)));
                }
                if (highlight != null && highlight.footprintIndex() == i && highlight.locked()) {
                    ZoneRenderer.renderCornerTether(geometry, highlight.anchorBlock(), highlight.block(), alpha, time);
                }
            }

            // When a board workshop is active, WorkshopRenderer draws all of its container links (with role + delivery/pickup icons) in one path.
            // Keep drawing the white hover outline here when targeting a link of the selected golem.
            boolean workshopDrawsLinks = entry.inWorkshop() && WorkshopHighlights.board(level.dimension()).isPresent();
            if (workshopDrawsLinks) {
                if (this.targetedLink != null && this.targetedLink.golemId() == golem.getId()) {
                    BlockPos pos = this.targetedLink.link().pos();
                    AABB box = level.isLoaded(pos) ? PlacePicking.containerBox(level, pos) : new AABB(pos);
                    if (WorkplaceGeometry.isWithin(box.getCenter(), camera, rangeSqr)) {
                        geometry.boxEdges(box.inflate(0.02), WorkplaceGeometry.argb(HIGHLIGHT_COLOR, alpha * WorkplaceGeometry.pulse(time, 0.25, 0.4F)));
                    }
                }
            } else {
                // Both halves of a double chest are one container: draw it once, whole, or the two boxes would lie over one another.
                List<BlockPos> drawn = new ArrayList<>();
                for (ContainerLink link : entry.workplace().links()) {
                    if (drawn.stream().anyMatch(placed -> PlacePicking.sameContainer(level, placed, link.pos()))) {
                        continue;
                    }
                    if (WorkplaceGeometry.isWithin(PlacePicking.containerBox(level, link.pos()).getCenter(), camera, rangeSqr)) {
                        drawn.add(link.pos());
                        LinkRenderer.render(geometry, level, link, LinkRenderer.isMissing(level, link.pos()), false, false, alpha, time);
                        boolean targeted = this.targetedLink != null && this.targetedLink.golemId() == golem.getId()
                                && this.targetedLink.link().pos().equals(link.pos());
                        if (targeted) {
                            geometry.boxEdges(PlacePicking.containerBox(level, link.pos()).inflate(0.02), WorkplaceGeometry.argb(HIGHLIGHT_COLOR, alpha * WorkplaceGeometry.pulse(time, 0.25, 0.4F)));
                        }
                    }
                }
            }

            entry.workstation().ifPresent(workstation -> {
                Vec3 stationCentre = Vec3.atCenterOf(workstation);
                if (WorkplaceGeometry.isWithin(stationCentre, camera, rangeSqr)) {
                    boolean missing = !level.isLoaded(workstation) || level.getBlockState(workstation).isAir();
                    int color = missing ? LinkRenderer.MISSING_COLOR : WorkshopRenderer.GLOW_COLOR;
                    int glow = WorkplaceGeometry.argb(color, alpha * WorkplaceGeometry.pulse(time, 0.2, 0.5F));
                    geometry.glowBoxEdges(new AABB(workstation).inflate(0.02), glow);
                    geometry.glowRibbon(feet.add(0.0, golem.getBbHeight() / 2.0, 0.0), stationCentre,
                            WorkplaceGeometry.argb(color, alpha * WorkshopRenderer.LINE_ALPHA));
                }
            });

            entry.currentTarget().ifPresent(target -> TargetBeamRenderer.render(geometry,
                    feet.add(0.0, golem.getBbHeight() / 2.0, 0.0), target, alpha, time));
        });
    }
}
