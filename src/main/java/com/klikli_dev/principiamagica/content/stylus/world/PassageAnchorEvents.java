// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.world;

import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusItem;
import com.klikli_dev.principiamagica.content.stylus.lens.CleavingLens;
import com.klikli_dev.principiamagica.content.stylus.lens.PassageLens;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server event hooks for Travel Anchors: dimension anchor sync on login, respawn, dimension change and logout;
 * periodic stale-entry reconciliation; and standalone anchor travel without a stylus (jump or right-click with an
 * empty hand while standing on an anchor).
 */
public final class PassageAnchorEvents {

    private static final int RECONCILE_INTERVAL = 40;

    /**
     * Cached "has its own right-click use" check per block class, for avoiding hijacking interactive blocks.
     */
    private static final Map<Class<?>, Boolean> OWN_USE_CACHE = new ConcurrentHashMap<>();

    private record PendingJump(BlockPos sourceAnchor, BlockPos target) {
    }

    private static final Map<UUID, PendingJump> PENDING_JUMPS = new ConcurrentHashMap<>();

    private PassageAnchorEvents() {
    }

    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level() instanceof ServerLevel level) {
            PassageAnchorData.syncFull(player, level);
        }
    }

    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level() instanceof ServerLevel level) {
            clearServerPlayerState(player, level);
            PassageAnchorData.syncFull(player, level);
        }
    }

    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level() instanceof ServerLevel level) {
            ServerLevel oldLevel = level.getServer().getLevel(event.getFrom());
            clearServerPlayerState(player, oldLevel);
            PassageAnchorData.syncFull(player, level);
        }
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        Entity entity = event.getEntity();
        if (entity instanceof Player player) {
            UUID uuid = player.getUUID();
            PassageTeleport.clearPlayer(uuid);
            PassageAnchorData.clearPlayer(uuid);
            CastingStylusItem.clearPlayerState(uuid);
            StylusPacketRateLimit.clearPlayer(uuid);
            if (player instanceof ServerPlayer serverPlayer) {
                CleavingLens.clearPlayer(serverPlayer, null);
            }
            PENDING_JUMPS.remove(uuid);
        }
    }

    private static void clearServerPlayerState(ServerPlayer player, @Nullable ServerLevel oldLevel) {
        UUID uuid = player.getUUID();
        PassageTeleport.clearPlayer(uuid);
        CastingStylusItem.clearPlayerState(uuid);
        StylusPacketRateLimit.clearPlayer(uuid);
        CleavingLens.clearPlayer(player, oldLevel);
        PENDING_JUMPS.remove(uuid);
        player.stopUsingItem();
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            flushPendingJump(player);
        }
    }

    public static void flushPendingJump(ServerPlayer player) {
        PendingJump pending = PENDING_JUMPS.remove(player.getUUID());
        if (pending == null) {
            return;
        }
        PassageTeleport.teleportStandaloneFromJump(player, pending.target(), pending.sourceAnchor());
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % RECONCILE_INTERVAL != 0) {
            return;
        }
        for (ServerLevel level : server.getAllLevels()) {
            PassageAnchorData.of(level).reconcile(level);
        }
    }

    /**
     * Standalone right-click: while standing on an anchor with an empty hand and clicking something without its own
     * use, teleport to the aimed anchor within direct range. Clicking a Travel Anchor itself (including looking down
     * at the one being stood on) opens its edit menu instead.
     */
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (player.isShiftKeyDown() || !hasEmptyHands(player)) {
            return;
        }
        BlockState clicked = level.getBlockState(event.getPos());
        if (clicked.is(BlockRegistry.TRAVEL_ANCHOR.get()) || blockHasOwnUse(clicked)) {
            return;
        }
        if (tryStandaloneTeleport(player)) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.isShiftKeyDown() || !hasEmptyHands(player)) {
            return;
        }
        if (tryStandaloneTeleport(player)) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    public static void onLivingJump(LivingEvent.LivingJumpEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        BlockPos sourceAnchor = PassageAnchors.standingAnchorPos(level, player);
        if (sourceAnchor == null) {
            return;
        }
        if (PassageTeleport.canUseElevator(player) && PassageTeleport.hasVerticalTarget(level, sourceAnchor,
                anchorPositions(level), true, player.position())) {
            return;
        }
        // Jump only teleports when an anchor is aimed at, otherwise it stays a normal jump.
        BlockPos target = PassageTeleport.findAimedAnchor(level, player, PassageTeleport.STANDALONE_DIRECT_RANGE);
        if (target == null) {
            return;
        }
        // The jump event runs inside the movement packet handler, so complete the teleport on the next player tick.
        PENDING_JUMPS.put(player.getUUID(), new PendingJump(sourceAnchor, target));
    }

    /**
     * @return true if a vertical elevator teleport happened.
     */
    public static boolean tryElevatorTeleport(ServerPlayer player, boolean up) {
        return PassageTeleport.teleportElevator(player, up).success();
    }

    private static List<BlockPos> anchorPositions(ServerLevel level) {
        List<BlockPos> positions = new ArrayList<>();
        for (PassageAnchorData.AnchorEntry entry : PassageAnchorData.of(level).entries()) {
            positions.add(entry.pos());
        }
        return positions;
    }

    /**
     * @return true if a standalone teleport happened.
     */
    public static boolean tryStandaloneTeleport(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level) || !hasEmptyHands(player)) {
            return false;
        }
        if (!PassageAnchors.isStandingOnAnchor(level, player)) {
            return false;
        }
        BlockPos target = PassageTeleport.findAimedAnchor(level, player, PassageTeleport.STANDALONE_DIRECT_RANGE);
        if (target == null) {
            return false;
        }
        return PassageTeleport.teleportStandalone(player, target, false).success();
    }

    /**
     * Handles a teleport request from the anchor chooser screen. Rejects unregistered/foreign-dimension targets,
     * the anchor being stood on, and players who neither hold Passage Solar nor stand on an anchor with empty hands.
     */
    public static PassageTeleport.Result handleTeleportRequest(ServerPlayer player, BlockPos target) {
        if (!(player.level() instanceof ServerLevel level)) {
            return PassageTeleport.Result.fail(PassageTeleport.Failure.NO_TARGET);
        }
        if (!level.isInWorldBounds(target) || !PassageAnchorData.of(level).isAnchor(target)) {
            PassageTeleport.sendFailureMessage(player, PassageTeleport.Failure.STALE);
            return PassageTeleport.Result.fail(PassageTeleport.Failure.STALE);
        }
        BlockPos standing = PassageAnchors.standingAnchorPos(level, player);
        if (target.equals(standing)) {
            return PassageTeleport.Result.fail(PassageTeleport.Failure.NO_TARGET);
        }
        if (PassageAnchors.hasSolarPassage(player)) {
            ItemStack stylus = CastingStylusData.heldStylus(player);
            if (stylus == null || CastingStylusItem.isOnCooldown(player, stylus)) {
                return PassageTeleport.Result.fail(PassageTeleport.Failure.COOLDOWN);
            }
            PassageTeleport.Result result = PassageTeleport.teleportSolar(player, stylus, target, true);
            if (result.success()) {
                player.getCooldowns().addCooldown(stylus,
                        CastingStylusData.handle(stylus).scaleCooldown(PassageLens.ANCHOR_STEP_BASE_COOLDOWN));
            }
            return result;
        }
        if (hasEmptyHands(player) && standing != null) {
            return PassageTeleport.teleportStandalone(player, target, true);
        }
        return PassageTeleport.Result.fail(PassageTeleport.Failure.NO_TARGET);
    }

    /**
     * Result of validating a client request to update a Travel Anchor's name, icon and colour.
     */
    public enum UpdateResult {
        ACCEPTED,
        RATE_LIMITED,
        OUT_OF_RANGE,
        NOT_LOADED,
        NOT_ANCHOR,
        NO_PERMISSION,
        NAME_TOO_LONG,
        INVALID_ICON,
        INVALID_COLOR
    }

    /**
     * Validates and applies a Travel Anchor name/icon/colour update from the edit screen.
     */
    public static UpdateResult handleUpdateRequest(ServerPlayer player, BlockPos pos, String rawName, String iconId,
                                                     int color) {
        if (!StylusPacketRateLimit.allowAnchorUpdate(player)) {
            return UpdateResult.RATE_LIMITED;
        }
        return applyUpdate(player, pos, rawName, iconId, color);
    }

    /**
     * Core validation and mutation for anchor name/icon updates (without rate limiting, keeping the existing colour).
     */
    public static UpdateResult applyUpdate(ServerPlayer player, BlockPos pos, String rawName, String iconId) {
        int existingColor = player.level() instanceof ServerLevel level && pos != null
                ? PassageAnchorData.of(level).color(pos)
                : PassageAnchorColor.DEFAULT;
        return applyUpdate(player, pos, rawName, iconId, existingColor);
    }

    /**
     * Core validation and mutation for anchor name/icon/colour updates (without rate limiting, for direct tests).
     */
    public static UpdateResult applyUpdate(ServerPlayer player, BlockPos pos, String rawName, String iconId,
                                           int color) {
        if (!(player.level() instanceof ServerLevel level) || pos == null) {
            return UpdateResult.NOT_LOADED;
        }
        if (!level.isInWorldBounds(pos) || !level.isLoaded(pos)) {
            return UpdateResult.NOT_LOADED;
        }
        if (!player.isWithinBlockInteractionRange(pos, 1.0)) {
            return UpdateResult.OUT_OF_RANGE;
        }
        if (!level.getBlockState(pos).is(BlockRegistry.TRAVEL_ANCHOR.get())) {
            return UpdateResult.NOT_ANCHOR;
        }
        if (!StylusBlockProtection.canEditBlock(player, level, pos)) {
            return UpdateResult.NO_PERMISSION;
        }
        if (rawName == null) {
            rawName = "";
        }
        if (rawName.length() > PassageAnchors.MAX_NAME_LENGTH) {
            return UpdateResult.NAME_TOO_LONG;
        }
        if (!PassageAnchorIcon.isKnownId(iconId)) {
            return UpdateResult.INVALID_ICON;
        }
        if (!PassageAnchorColor.isValid(color)) {
            return UpdateResult.INVALID_COLOR;
        }
        String sanitized = PassageAnchors.sanitizeName(rawName);
        PassageAnchorData.of(level).updateAnchor(level, pos, sanitized, iconId, color);
        return UpdateResult.ACCEPTED;
    }

    public static boolean hasEmptyHands(Player player) {
        return player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty();
    }

    /**
     * @return whether a block overrides block right-click use (or has a block entity), so standalone anchor travel must
     * not steal its right-click.
     */
    public static boolean blockHasOwnUse(BlockState state) {
        if (state.is(BlockRegistry.TRAVEL_ANCHOR.get())) {
            return false;
        }
        if (state.hasBlockEntity()) {
            return true;
        }
        return OWN_USE_CACHE.computeIfAbsent(state.getBlock().getClass(), PassageAnchorEvents::computeOwnUse);
    }

    private static boolean computeOwnUse(Class<?> blockClass) {
        Class<?> current = blockClass;
        while (current != null && current != Block.class && current != Object.class) {
            if (overridesUse(current)) {
                return true;
            }
            current = current.getSuperclass();
        }
        return false;
    }

    private static boolean overridesUse(Class<?> blockClass) {
        for (Method method : blockClass.getDeclaredMethods()) {
            if (method.isSynthetic()) {
                continue;
            }
            String name = method.getName();
            if (name.equals("useWithoutItem") || name.equals("useItemOn")) {
                return true;
            }
        }
        return false;
    }
}
