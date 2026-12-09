// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight.client;

import com.klikli_dev.principiamagica.content.readings.client.ClientReadings;
import com.klikli_dev.principiamagica.content.libation.Offerings;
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
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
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
     * @return what the crosshair points at: a block, or an entity, with the stack it gives. Null for nothing.
     */
    private static Reading readingInWorld(Minecraft minecraft) {
        ClientLevel level = minecraft.level;
        HitResult hit = minecraft.hitResult;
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
     * What the eye looks at in the world: the target the server is sent, and the stack it reads.
     */
    private record Reading(Target target, ItemStack stack) {
    }
}
