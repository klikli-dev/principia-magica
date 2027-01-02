// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.world;

import com.klikli_dev.magicparticleslib.premade.particle.glow.GlowParticleOptions;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.item.StylusCollet;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.klikli_dev.principiamagica.content.stylus.item.StylusVfxKind;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageStylusPulse;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The single server-side Travel Anchor teleport service used by every path: standalone anchor-to-anchor travel,
 * Passage Solar (Anchor Step) aimed casts and anchor chooser screen teleports. It re-validates everything
 * itself, never trusting the client: range, target chunk load, block existence (pruning stale entries), headroom,
 * world border, vehicle/sleeping state, cooldown, and charges light only after the teleport succeeded.
 */
public final class PassageTeleport {

    public static final double STANDALONE_DIRECT_RANGE = 48.0;
    public static final double STANDALONE_LIST_RANGE = 256.0;

    public static final int ANCHOR_STEP_BASE_COST = 25;
    public static final int ANCHOR_STEP_COST_PER_CHUNK = 20;
    public static final int ANCHOR_STEP_MAX_COST = 5000;

    /**
     * Minimum ticks between successful teleports of one player, to stop packet spam.
     */
    public static final int COOLDOWN_TICKS = 10;

    /**
     * Failed attempts allowed per player in one window before further attempts are rejected with a cooldown.
     */
    public static final int FAILED_ATTEMPT_LIMIT = 8;
    public static final long FAILED_ATTEMPT_WINDOW_TICKS = 40L;

    private record FailedAttempts(int count, long windowStart) {
    }

    private static final Map<UUID, Long> LAST_TELEPORT = new ConcurrentHashMap<>();
    private static final Map<UUID, FailedAttempts> FAILED_ATTEMPTS = new ConcurrentHashMap<>();

    public enum Failure {
        NONE,
        NO_TARGET,
        OUT_OF_RANGE,
        STALE,
        BLOCKED,
        BORDER,
        NOT_ENOUGH_LIGHT,
        COOLDOWN
    }

    public record Result(boolean success, Failure failure, int cost) {

        public static Result ok(int cost) {
            return new Result(true, Failure.NONE, cost);
        }

        public static Result fail(Failure failure) {
            return new Result(false, failure, 0);
        }

        public static Result fail(Failure failure, int cost) {
            return new Result(false, failure, cost);
        }
    }

    private PassageTeleport() {
    }

    public static void clearPlayer(UUID playerId) {
        LAST_TELEPORT.remove(playerId);
        FAILED_ATTEMPTS.remove(playerId);
    }

    public static void clearCooldown(UUID playerId) {
        LAST_TELEPORT.remove(playerId);
        FAILED_ATTEMPTS.remove(playerId);
    }

    public static double directRange(StylusCollet collet) {
        return switch (collet) {
            case BRASS -> 48.0;
            case GLAZED -> 64.0;
            case LAPIS -> 96.0;
        };
    }

    public static double listRange(StylusCollet collet) {
        return switch (collet) {
            case BRASS -> 256.0;
            case GLAZED -> 512.0;
            case LAPIS -> Double.POSITIVE_INFINITY;
        };
    }

    /**
     * The uncapped part of the Anchor Step cost: base cost plus the per-chunk cost, capped before the collet applies.
     */
    public static int anchorStepBaseCost(double distance) {
        long chunks = (long) Math.floor(Math.max(0.0, distance) / 16.0);
        long raw = ANCHOR_STEP_BASE_COST + chunks * ANCHOR_STEP_COST_PER_CHUNK;
        return (int) Math.min(ANCHOR_STEP_MAX_COST, raw);
    }

    public static int anchorStepCost(StylusCollet collet, double distance) {
        return Math.max(1, Math.round(anchorStepBaseCost(distance) * collet.costMultiplier()));
    }

    /**
     * Finds the anchor the player is aiming at in the current dimension, using the shared angular aim function.
     */
    public static @Nullable BlockPos findAimedAnchor(ServerLevel level, ServerPlayer player, double maxRange) {
        List<BlockPos> candidates = new ArrayList<>();
        for (PassageAnchorData.AnchorEntry entry : PassageAnchorData.of(level).entries()) {
            candidates.add(entry.pos());
        }
        BlockPos exclude = PassageAnchors.standingAnchorPos(level, player);
        return PassageAnchorAim.pick(player.getEyePosition(), player.getLookAngle(), candidates, maxRange, exclude);
    }

    /**
     * Checks that the two blocks above {@code target} have empty collision shapes.
     */
    public static boolean hasClearHeadroom(Level level, BlockPos target) {
        for (int dy = 1; dy <= 2; dy++) {
            BlockPos head = target.above(dy);
            if (!level.getBlockState(head).getCollisionShape(level, head).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns whether {@code player} is in a state that may trigger Travel Anchor elevator travel.
     */
    public static boolean canUseElevator(Player player) {
        return player.isAlive()
                && !player.isSpectator()
                && !player.isPassenger()
                && !player.isSleeping()
                && !(player.isCreative() && player.getAbilities().flying);
    }

    /**
     * Returns whether {@code candidate} is in the same vertical column as {@code source}, in the requested direction,
     * and within {@code maxRange} of {@code origin}.
     */
    public static boolean isVerticalCandidate(BlockPos source, BlockPos candidate, boolean up, Vec3 origin,
                                              double maxRange) {
        if (candidate.getX() != source.getX() || candidate.getZ() != source.getZ()) {
            return false;
        }
        if (up ? candidate.getY() <= source.getY() : candidate.getY() >= source.getY()) {
            return false;
        }
        return origin.distanceTo(PassageAnchors.center(candidate)) <= maxRange + 1.0E-6;
    }

    /**
     * Collects candidate anchors in the same vertical column as {@code source} in the requested direction, ordered
     * nearest first, filtered by range and world border.
     */
    public static List<BlockPos> verticalCandidates(Level level, BlockPos source, Iterable<BlockPos> allAnchors,
                                                    boolean up, Vec3 origin, double maxRange) {
        WorldBorder border = level.getWorldBorder();
        List<BlockPos> matches = new ArrayList<>();
        for (BlockPos pos : allAnchors) {
            if (!isVerticalCandidate(source, pos, up, origin, maxRange)) {
                continue;
            }
            if (!border.isWithinBounds(pos) || !border.isWithinBounds(PassageAnchors.standingCenter(pos))) {
                continue;
            }
            matches.add(pos.immutable());
        }
        matches.sort((a, b) -> up ? Integer.compare(a.getY(), b.getY()) : Integer.compare(b.getY(), a.getY()));
        return matches;
    }

    /**
     * Non-chunk-loading check for whether a vertical elevator target is likely usable. Used on the client to decide
     * whether to suppress vanilla jump and send the elevator packet, and on the server to avoid queueing an aimed jump
     * over a vertical anchor. The server always re-validates on teleport.
     */
    public static boolean hasVerticalTarget(Level level, BlockPos source, Iterable<BlockPos> allAnchors,
                                            boolean up, Vec3 origin) {
        for (BlockPos candidate : verticalCandidates(level, source, allAnchors, up, origin, STANDALONE_DIRECT_RANGE)) {
            if (!level.isLoaded(candidate)) {
                return true;
            }
            if (!level.getBlockState(candidate).is(BlockRegistry.TRAVEL_ANCHOR.get())) {
                continue;
            }
            if (hasClearHeadroom(level, candidate)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Vertical elevator travel between Travel Anchors stacked in the same X/Z column: jump goes up to the nearest
     * usable anchor above, crouch goes down to the nearest usable anchor below. Reuses the same validation, range,
     * headroom, world border, cooldown, failure rate limit and arrival effects as standalone anchor travel, skipping
     * unusable anchors to pick the next usable one. Costs no light and requires no stylus.
     */
    public static Result teleportElevator(ServerPlayer player, boolean up) {
        if (!(player.level() instanceof ServerLevel level)) {
            return Result.fail(Failure.NO_TARGET);
        }
        if (!canUseElevator(player)) {
            return Result.fail(Failure.NO_TARGET);
        }
        BlockPos source = PassageAnchors.standingAnchorPos(level, player);
        if (source == null) {
            return Result.fail(Failure.NO_TARGET);
        }
        long now = level.getGameTime();
        Long last = LAST_TELEPORT.get(player.getUUID());
        if (last != null && now - last < COOLDOWN_TICKS) {
            return Result.fail(Failure.COOLDOWN);
        }
        if (isFailureRateLimited(player, now)) {
            return Result.fail(Failure.COOLDOWN);
        }

        PassageAnchorData data = PassageAnchorData.of(level);
        List<BlockPos> allPositions = new ArrayList<>();
        for (PassageAnchorData.AnchorEntry entry : data.entries()) {
            allPositions.add(entry.pos());
        }
        List<BlockPos> candidates = verticalCandidates(level, source, allPositions, up,
                player.position(), STANDALONE_DIRECT_RANGE);
        for (BlockPos candidate : candidates) {
            if (!isElevatorDestinationUsable(level, data, player, candidate)) {
                continue;
            }
            return teleport(level, player, candidate, STANDALONE_DIRECT_RANGE, null, null);
        }
        return Result.fail(Failure.NO_TARGET);
    }

    private static boolean isElevatorDestinationUsable(ServerLevel level, PassageAnchorData data,
                                                       ServerPlayer player, BlockPos target) {
        if (!level.isLoaded(target)) {
            level.getChunkAt(target);
        }
        if (!level.getBlockState(target).is(BlockRegistry.TRAVEL_ANCHOR.get())) {
            data.removeAnchor(level, target);
            return false;
        }
        if (!hasClearHeadroom(level, target)) {
            return false;
        }
        Vec3 destination = PassageAnchors.standingCenter(target);
        Vec3 offset = destination.subtract(player.position());
        return level.noCollision(player, player.getBoundingBox().move(offset));
    }

    /**
     * Standalone travel from one anchor to another: the player must stand on a Travel Anchor, pays no light, and uses
     * the fixed direct (48) or chooser list (256) range.
     */
    public static Result teleportStandalone(ServerPlayer player, BlockPos target, boolean fromList) {
        if (!(player.level() instanceof ServerLevel level)) {
            return Result.fail(Failure.NO_TARGET);
        }
        if (!PassageAnchors.isStandingOnAnchor(level, player)) {
            return Result.fail(Failure.NO_TARGET);
        }
        double range = fromList ? STANDALONE_LIST_RANGE : STANDALONE_DIRECT_RANGE;
        return teleport(level, player, target, range, null, null);
    }

    /**
     * Standalone jump travel, validated against the anchor captured by the server-side jump event. The jump event runs
     * inside the movement packet handler, so the teleport is completed on the next player tick to avoid the movement
     * handler's anti-cheat rollback; the source anchor must still be there and the player still above it.
     */
    public static Result teleportStandaloneFromJump(ServerPlayer player, BlockPos target, BlockPos sourceAnchor) {
        if (!(player.level() instanceof ServerLevel level)) {
            return Result.fail(Failure.NO_TARGET);
        }
        if (!isValidJumpSource(level, player, sourceAnchor)) {
            return Result.fail(Failure.NO_TARGET);
        }
        return teleport(level, player, target, STANDALONE_DIRECT_RANGE, null, null);
    }

    private static boolean isValidJumpSource(ServerLevel level, ServerPlayer player, BlockPos sourceAnchor) {
        if (!level.getBlockState(sourceAnchor).is(BlockRegistry.TRAVEL_ANCHOR.get())) {
            return false;
        }
        double dx = player.getX() - (sourceAnchor.getX() + 0.5);
        double dz = player.getZ() - (sourceAnchor.getZ() + 0.5);
        double top = sourceAnchor.getY() + PassageAnchorBlock.TOP_HEIGHT;
        return dx * dx + dz * dz <= 0.36 && player.getY() >= top - 0.25 && player.getY() <= top + 1.5;
    }

    /**
     * Passage Solar (Anchor Step): aimed teleport with the collet's direct range (48/64/96), or chooser-list teleport
     * with the collet's list range (256/512/unlimited). Costs light only on success.
     */
    public static Result teleportSolar(ServerPlayer player, ItemStack stylus, BlockPos target, boolean fromList) {
        if (!(player.level() instanceof ServerLevel level)) {
            return Result.fail(Failure.NO_TARGET);
        }
        StylusCollet collet = CastingStylusData.collet(stylus);
        double range = fromList ? listRange(collet) : directRange(collet);
        return teleport(level, player, target, range, stylus, collet);
    }

    private static Result teleport(ServerLevel level, ServerPlayer player, @Nullable BlockPos target, double maxRange,
                                   @Nullable ItemStack solarStylus, @Nullable StylusCollet collet) {
        if (target == null) {
            return Result.fail(Failure.NO_TARGET);
        }
        if (player.isSpectator()) {
            return Result.fail(Failure.NO_TARGET);
        }
        long now = level.getGameTime();
        Long last = LAST_TELEPORT.get(player.getUUID());
        if (last != null && now - last < COOLDOWN_TICKS) {
            return Result.fail(Failure.COOLDOWN);
        }
        if (isFailureRateLimited(player, now)) {
            return Result.fail(Failure.COOLDOWN);
        }

        // Cheap checks first, before loading the target chunk: registered anchor, range by position, border and cost.
        PassageAnchorData data = PassageAnchorData.of(level);
        if (!data.isAnchor(target)) {
            // A loaded target that exists but was never registered (for example a strict /setblock) becomes a valid
            // anchor; an unregistered target in an unloaded chunk is rejected without loading it.
            if (!level.isLoaded(target) || !level.getBlockState(target).is(BlockRegistry.TRAVEL_ANCHOR.get())) {
                return fail(level, player, Failure.STALE, 0);
            }
            data.addAnchor(level, target, "");
        }

        double distance = player.position().distanceTo(PassageAnchors.center(target));
        if (distance > maxRange + 1.0E-6) {
            return fail(level, player, Failure.OUT_OF_RANGE, 0);
        }

        WorldBorder border = level.getWorldBorder();
        Vec3 destination = PassageAnchors.standingCenter(target);
        if (!border.isWithinBounds(target) || !border.isWithinBounds(destination)) {
            return fail(level, player, Failure.BORDER, 0);
        }

        int cost = 0;
        if (solarStylus != null && collet != null) {
            cost = anchorStepCost(collet, distance);
            if (!player.isCreative() && CastingStylusData.getLight(solarStylus, StylusLightMode.SOLAR) < cost) {
                return fail(level, player, Failure.NOT_ENOUGH_LIGHT, cost);
            }
        }

        // Now load the target chunk and verify the anchor still exists there.
        if (!level.isLoaded(target)) {
            level.getChunkAt(target);
        }
        BlockState state = level.getBlockState(target);
        if (!state.is(BlockRegistry.TRAVEL_ANCHOR.get())) {
            data.removeAnchor(level, target);
            return fail(level, player, Failure.STALE, 0);
        }

        // Two non-colliding blocks of headroom above the anchor.
        if (!hasClearHeadroom(level, target)) {
            return fail(level, player, Failure.BLOCKED, 0);
        }
        Vec3 offset = destination.subtract(player.position());
        if (!level.noCollision(player, player.getBoundingBox().move(offset))) {
            return fail(level, player, Failure.BLOCKED, 0);
        }

        Vec3 departure = player.position();
        if (player.isPassenger()) {
            player.stopRiding();
        }
        if (player.isSleeping()) {
            player.stopSleeping();
        }

        int color = StylusLightMode.SOLAR.color();
        playTeleportEffects(level, departure, false);

        boolean moved = player.teleportTo(level, destination.x, destination.y, destination.z, Set.of(),
                player.getYRot(), player.getXRot(), false);
        if (!moved) {
            return Result.fail(Failure.NO_TARGET, cost);
        }
        player.resetFallDistance();
        player.setDeltaMovement(Vec3.ZERO);

        // Charge light only after the teleport succeeded.
        if (solarStylus != null && cost > 0 && !player.isCreative()) {
            CastingStylusData.consumeLight(solarStylus, StylusLightMode.SOLAR, cost);
        }

        LAST_TELEPORT.put(player.getUUID(), now);
        FAILED_ATTEMPTS.remove(player.getUUID());
        playTeleportEffects(level, destination, true);
        return Result.ok(cost);
    }

    private static boolean isFailureRateLimited(ServerPlayer player, long now) {
        FailedAttempts attempts = FAILED_ATTEMPTS.get(player.getUUID());
        return attempts != null && now - attempts.windowStart() <= FAILED_ATTEMPT_WINDOW_TICKS
                && attempts.count() >= FAILED_ATTEMPT_LIMIT;
    }

    private static void recordFailure(ServerLevel level, ServerPlayer player) {
        long now = level.getGameTime();
        FAILED_ATTEMPTS.compute(player.getUUID(), (uuid, previous) -> {
            if (previous == null || now - previous.windowStart() > FAILED_ATTEMPT_WINDOW_TICKS) {
                return new FailedAttempts(1, now);
            }
            return new FailedAttempts(previous.count() + 1, previous.windowStart());
        });
    }

    private static Result fail(ServerLevel level, ServerPlayer player, Failure failure, int cost) {
        recordFailure(level, player);
        sendFailureMessage(player, failure);
        return Result.fail(failure, cost);
    }

    public static void sendFailureMessage(ServerPlayer player, Failure failure) {
        switch (failure) {
            case NOT_ENOUGH_LIGHT -> player.sendOverlayMessage(Component.translatable(
                    "message.principiamagica.stylus.not_enough_light", StylusLightMode.SOLAR.displayName()));
            case OUT_OF_RANGE -> player.sendOverlayMessage(Component.translatable("message.principiamagica.passage.out_of_range"));
            case STALE -> player.sendOverlayMessage(Component.translatable("message.principiamagica.passage.stale"));
            case BLOCKED -> player.sendOverlayMessage(Component.translatable("message.principiamagica.passage.blocked"));
            case BORDER -> player.sendOverlayMessage(Component.translatable("message.principiamagica.passage.border"));
            default -> {
            }
        }
    }

    /**
     * The mod's own teleport effect: expanding Solar rings, gold glow motes and a layered chime at departure and arrival.
     */
    private static void playTeleportEffects(ServerLevel level, Vec3 center, boolean arrival) {
        int color = StylusLightMode.SOLAR.color();
        sendPulse(level, center, 1.15F, color, 12, StylusVfxKind.RING);
        if (arrival) {
            sendPulse(level, center, 0.75F, StylusLightMode.SOLAR.highlightColor(), 10, StylusVfxKind.SEAL_MARK);
        }
        level.sendParticles(new DustParticleOptions(color, 1.0F),
                center.x, center.y + 0.7, center.z, 16, 0.32, 0.45, 0.32, 0.02);
        level.sendParticles(GlowParticleOptions.of(0xFF000000 | StylusLightMode.SOLAR.highlightColor()).size(0.1F).age(16),
                center.x, center.y + 0.7, center.z, 8, 0.22, 0.38, 0.22, 0.01);
        BlockPos soundPos = BlockPos.containing(center);
        level.playSound(null, soundPos, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.75F, arrival ? 1.25F : 1.1F);
        level.playSound(null, soundPos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.5F, arrival ? 1.5F : 1.35F);
    }

    /**
     * Sends a world-space pulse to players near the centre, not merely near the caster.
     */
    public static void sendPulse(ServerLevel level, Vec3 center, float radius, int rgb, int durationTicks, StylusVfxKind kind) {
        MessageStylusPulse message = MessageStylusPulse.of(center, radius, rgb, durationTicks, kind);
        double rangeSqr = 64.0 * 64.0;
        for (ServerPlayer viewer : level.players()) {
            if (viewer.distanceToSqr(center) <= rangeSqr) {
                Networking.sendTo(viewer, message);
            }
        }
    }
}
