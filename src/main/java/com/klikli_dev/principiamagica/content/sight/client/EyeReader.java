// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight.client;

import com.klikli_dev.principiamagica.content.readings.client.ClientReadings;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.content.sight.KohlPerks;
import com.klikli_dev.principiamagica.content.sight.SightGlintRule;
import com.klikli_dev.principiamagica.content.sight.SightTargets;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageSightRead;
import com.klikli_dev.principiamagica.network.messages.MessageSightRead.Target;
import com.klikli_dev.principiamagica.network.messages.MessageSightRead.Target.BlockTarget;
import com.klikli_dev.principiamagica.network.messages.MessageSightRead.Target.EntityTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Reads the block or entity under the crosshair while the eye is selected. Holding the gaze on an unknown target fills the ring, and the read is
 * sent to the server once it is full. Known targets show their chain at once, and nothing is sent for them. Profane targets show a hint.
 * <p>
 * The label rules are shared with the container screens, see {@link #label(ItemStack)} and {@link #needsReading(ItemStack)}.
 */
public final class EyeReader {

    private static final EyeProgress PROGRESS = new EyeProgress();

    private static Component label;

    private EyeReader() {
    }

    /**
     * @return the text under the eye in the world, or null if the eye looks at nothing readable.
     */
    public static Component label() {
        return label;
    }

    /**
     * @return how full the ring of the world eye is, from 0 to 1.
     */
    public static float progress() {
        return PROGRESS.fraction();
    }

    /**
     * @return the text for a stack: its chain if the player knows it, "Unknown Principle" with its links if not, and the hint if the stack is
     * profane or empty.
     */
    public static Component label(ItemStack stack) {
        if (stack.isEmpty()) {
            return nothingToRead();
        }
        return ClientReadings.chainText(stack.getItem()).orElseGet(EyeReader::nothingToRead);
    }

    /**
     * @return true if the stack is readable and not known yet, so that holding the gaze on it is needed.
     */
    public static boolean needsReading(ItemStack stack) {
        return !stack.isEmpty() && Offerings.get(stack).isPresent() && !ClientReadings.knows(stack.getItem());
    }

    public static Component nothingToRead() {
        return Component.translatable("hud.principiamagica.nothing_to_read");
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        Reading reading = EyeSlot.isSelected() && minecraft.screen == null ? readingInWorld(minecraft) : null;
        if (reading == null) {
            PROGRESS.reset();
            label = null;
            return;
        }

        label = label(reading.stack());
        if (reading.target() instanceof BlockTarget block && minecraft.level != null
                && SightGlintRule.isSuspicious(minecraft.level.getBlockState(block.pos()))) {
            // A suspicious block has no chain, so the eye shows what its find leans toward instead, when that is known.
            label = SightPreviews.label(minecraft.level, block.pos()).orElse(label);
        }
        if (!needsReading(reading.stack())) {
            PROGRESS.reset();
            return;
        }
        if (PROGRESS.tick(reading.target())) {
            Networking.sendToServer(new MessageSightRead(reading.target()));
        }
    }

    /**
     * @return what the crosshair points at: a block, or an entity, with the stack it gives. Null for nothing. With the Sap perk
     * of kohl makeup the gaze reaches further than the vanilla crosshair, and the pick is redone with the lengthened reach, see
     * {@link #hitInWorld(Minecraft)}. Without the perk the vanilla hit result is used as it was.
     */
    private static Reading readingInWorld(Minecraft minecraft) {
        ClientLevel level = minecraft.level;
        HitResult hit = hitInWorld(minecraft);
        if (level == null || hit == null) {
            return null;
        }

        if (hit instanceof BlockHitResult blockHit) {
            BlockPos pos = blockHit.getBlockPos();
            return new Reading(new BlockTarget(pos), SightTargets.blockStack(level, pos));
        }
        if (hit instanceof EntityHitResult entityHit) {
            Entity entity = entityHit.getEntity();
            return new Reading(new EntityTarget(entity.getId()), SightTargets.entityStack(entity));
        }
        return null;
    }

    /**
     * @return what the crosshair points at, with the Sap perk reaching {@link KohlPerks#gazeReachBonus()} blocks further. The
     * pick mirrors the vanilla one of the local player, with the block and entity ranges lengthened by the bonus. Null without
     * a player.
     */
    private static HitResult hitInWorld(Minecraft minecraft) {
        if (minecraft.player == null) {
            return null;
        }
        double bonus = KohlPerks.active(minecraft.player).gazeReachBonus();
        if (bonus <= 0.0D) {
            return minecraft.hitResult;
        }

        var player = minecraft.player;
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 from = player.getEyePosition(partialTick);
        double blockRange = player.blockInteractionRange() + bonus;
        double entityRange = player.entityInteractionRange() + bonus;
        double maxDistance = Math.max(blockRange, entityRange);

        HitResult blockHit = player.pick(maxDistance, partialTick, false);
        double blockDistanceSqr = blockHit.getLocation().distanceToSqr(from);
        double maxDistanceSqr = maxDistance * maxDistance;
        if (blockHit.getType() != HitResult.Type.MISS) {
            maxDistanceSqr = blockDistanceSqr;
            maxDistance = Math.sqrt(blockDistanceSqr);
        }

        Vec3 direction = player.getViewVector(partialTick);
        Vec3 to = from.add(direction.scale(maxDistance));
        AABB box = player.getBoundingBox().expandTowards(direction.scale(maxDistance)).inflate(1.0D, 1.0D, 1.0D);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(player, from, to, box, EntitySelector.CAN_BE_PICKED, maxDistanceSqr);
        if (entityHit != null && entityHit.getLocation().distanceToSqr(from) < blockDistanceSqr) {
            return filterHit(entityHit, from, entityRange);
        }
        return filterHit(blockHit, from, blockRange);
    }

    /**
     * @return the hit if it lies within the range, a miss at its location otherwise, as the vanilla pick filters its hits.
     */
    private static HitResult filterHit(HitResult hit, Vec3 from, double maxRange) {
        Vec3 location = hit.getLocation();
        if (!location.closerThan(from, maxRange)) {
            Direction direction = Direction.getApproximateNearest(location.x - from.x, location.y - from.y, location.z - from.z);
            return BlockHitResult.miss(location, direction, BlockPos.containing(location));
        }
        return hit;
    }

    /**
     * What the eye looks at in the world: the target the server is sent, and the stack it reads.
     */
    private record Reading(Target target, ItemStack stack) {
    }
}
