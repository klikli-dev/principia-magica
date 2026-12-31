// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.orrery.client;

import com.klikli_dev.principiamagica.ClientConfig;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.WorldPickMode;
import com.klikli_dev.principiamagica.content.golem.workshop.client.WorkshopInfoCache;
import com.klikli_dev.principiamagica.content.golem.workshop.info.WorkshopInfo;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.AstrolabeRingBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.OrreryCapacity;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.OrreryPlacement;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.ScribalOrreryBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.ScribalOrreryBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.WaterClockBlock;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageOrreryPlace;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Client-side ghost placement of the water clock and astrolabe ring while one of them is held near a scribal orrery. Water clocks only show
 * suggested and mirror ghosts above a sturdy floor, while rings also keep the free mid-air spot. Keeps the current ghost list, the aimed ghost and
 * its effect preview, turns the right click into a small server payload and lets sneak+scroll move the free ghost distance. Client side only.
 */
public final class OrreryPlacementClient {

    private static List<OrreryPlacement.Ghost> ghosts = List.of();
    private static OrreryPlacement.@Nullable Ghost aimed;
    private static OrreryPlacement.@Nullable Preview preview;
    private static OrreryCapacity.@Nullable Part part;
    private static double freeDistance = OrreryPlacement.DEFAULT_FREE_DISTANCE;
    private static boolean active;

    private OrreryPlacementClient() {
    }

    public static List<OrreryPlacement.Ghost> ghosts() {
        return ghosts;
    }

    public static OrreryPlacement.@Nullable Ghost aimed() {
        return aimed;
    }

    public static OrreryPlacement.@Nullable Preview preview() {
        return preview;
    }

    public static OrreryCapacity.@Nullable Part heldPart() {
        return part;
    }

    public static boolean isActive() {
        return active;
    }

    public static double freeDistance() {
        return freeDistance;
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        refresh(Minecraft.getInstance());
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
        freeDistance = OrreryPlacement.DEFAULT_FREE_DISTANCE;
    }

    private static void clear() {
        active = false;
        ghosts = List.of();
        aimed = null;
        preview = null;
        part = null;
    }

    private static void refresh(Minecraft minecraft) {
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (level == null || player == null || minecraft.screen != null || WorldPickMode.isActive()
                || !ClientConfig.ORRERY_PLACEMENT_GHOSTS.get()) {
            clear();
            return;
        }
        Held held = held(player);
        if (held == null) {
            clear();
            return;
        }
        active = true;
        part = held.part();
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 eye = player.getEyePosition(partialTick);
        Vec3 look = player.getViewVector(partialTick);
        BlockPos playerPos = player.blockPosition();
        Optional<BlockPos> nearest = OrreryPlacement.nearestOrrery(playerPos,
                pos -> level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof ScribalOrreryBlock,
                OrreryPlacement.NEAR_HORIZONTAL, -OrreryPlacement.NEAR_BELOW, OrreryPlacement.NEAR_ABOVE, OrreryPlacement.NEAR_DISTANCE);
        BlockPos orrery = nearest.orElse(null);
        OrreryCapacity.Scan scan = orrery == null ? OrreryCapacity.Scan.EMPTY : OrreryCapacity.scan(level, orrery);
        Predicate<BlockPos> free = pos -> isFreeForGhost(level, pos);
        Predicate<BlockPos> support = pos -> hasFloor(level, pos);
        double blockDistance = blockHitDistance(minecraft, eye);
        OrreryPlacement.Ghost freeGhost = null;
        if (held.part() != OrreryCapacity.Part.CLOCK && blockDistance > freeDistance) {
            BlockPos freeTarget = OrreryPlacement.freeTarget(eye, look, freeDistance);
            if (free.test(freeTarget)) {
                var facing = OrreryPlacement.facing(orrery, scan, freeTarget, held.part(), player.getDirection());
                freeGhost = new OrreryPlacement.Ghost(freeTarget, OrreryPlacement.GhostKind.FREE, facing);
            }
        }
        ghosts = OrreryPlacement.ghosts(orrery, scan, held.part(), free, support, player.getDirection(), freeGhost);
        aimed = OrreryPlacement.select(eye, look, player.blockInteractionRange(), ghosts, blockDistance).orElse(null);
        if (aimed != null) {
            int researchLevel = orrery == null ? 0 : researchLevel(level, orrery);
            preview = OrreryPlacement.preview(orrery, scan, aimed.pos(), held.part(), researchLevel);
        } else {
            preview = null;
        }
    }

    private static double blockHitDistance(Minecraft minecraft, Vec3 eye) {
        HitResult hit = minecraft.hitResult;
        if (hit instanceof BlockHitResult blockHit && blockHit.getType() == HitResult.Type.BLOCK) {
            return blockHit.getLocation().distanceTo(eye);
        }
        return Double.POSITIVE_INFINITY;
    }

    private static boolean isFreeForGhost(ClientLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (!state.isAir() && !state.canBeReplaced()) {
            return false;
        }
        return level.getEntities(null, new AABB(pos).deflate(0.05)).isEmpty();
    }

    private static boolean hasFloor(ClientLevel level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.isLoaded(below) && level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    private static int researchLevel(ClientLevel level, BlockPos orreryPos) {
        if (level.getBlockEntity(orreryPos) instanceof ScribalOrreryBlockEntity orrery) {
            return orrery.researchLevel();
        }
        Optional<WorkshopInfo> snapshot = WorkshopInfoCache.snapshotAt(orreryPos);
        if (snapshot.isPresent() && snapshot.get() instanceof WorkshopInfo.Orrery info) {
            for (int index = OrreryCapacity.RESEARCH_DEPTHS.length - 1; index >= 0; index--) {
                if (OrreryCapacity.RESEARCH_DEPTHS[index] <= info.depthCap()) {
                    return index;
                }
            }
        }
        return 0;
    }

    private static @Nullable Held held(Player player) {
        OrreryCapacity.Part main = partOf(player.getMainHandItem());
        if (main != null) {
            return new Held(main, InteractionHand.MAIN_HAND);
        }
        OrreryCapacity.Part offhand = partOf(player.getOffhandItem());
        if (offhand != null) {
            return new Held(offhand, InteractionHand.OFF_HAND);
        }
        return null;
    }

    private static OrreryCapacity.@Nullable Part partOf(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem item)) {
            return null;
        }
        Block block = item.getBlock();
        if (block instanceof WaterClockBlock) {
            return OrreryCapacity.Part.CLOCK;
        }
        if (block instanceof AstrolabeRingBlock) {
            return OrreryCapacity.Part.RING;
        }
        return null;
    }

    public static void onInteractionKeyMapping(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || WorldPickMode.isActive()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.screen != null) {
            return;
        }
        refresh(minecraft);
        if (aimed == null) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(true);
        Networking.sendToServer(new MessageOrreryPlace(aimed.pos()));
    }

    public static void onMouseScrolling(InputEvent.MouseScrollingEvent event) {
        if (event.isCanceled() || event.getScrollDeltaY() == 0.0 || WorldPickMode.isActive()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.screen != null || !player.isShiftKeyDown()) {
            return;
        }
        if (held(player) == null) {
            return;
        }
        event.setCanceled(true);
        int steps = event.getScrollDeltaY() > 0 ? 1 : -1;
        freeDistance = OrreryPlacement.adjustFreeDistance(freeDistance, steps, player.blockInteractionRange());
        refresh(minecraft);
    }

    private record Held(OrreryCapacity.Part part, InteractionHand hand) {
    }
}
