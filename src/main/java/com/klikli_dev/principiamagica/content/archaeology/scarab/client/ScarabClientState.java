// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.scarab.client;

import com.klikli_dev.magicparticleslib.premade.particle.glow.GlowParticleOptions;
import com.klikli_dev.principiamagica.content.archaeology.scarab.ScarabData;
import com.klikli_dev.principiamagica.content.archaeology.scarab.ScarabTarget;
import com.klikli_dev.principiamagica.content.archaeology.scarab.SeekingScarabItem;
import com.klikli_dev.principiamagica.network.messages.MessageScarabFeedback.Feedback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Client-side visual state for the Seeking Scarab: temporary glow flashes on target switch or launch,
 * plus palm particle bursts.
 */
public final class ScarabClientState {

    private static final int SWITCH_DURATION = 14;
    private static final int LAUNCH_DURATION = 16;
    private static final int GLEAM_COLOR = 0xEEC348;
    private static final int LAUNCH_GLOW_COLOR = 0xFFF3B0;

    private static int switchTicks;
    private static int launchTicks;
    private static ScarabTarget flashTarget = ScarabTarget.DESERT;

    private ScarabClientState() {
    }

    public static void onFeedback(InteractionHand hand, Feedback kind, ScarabTarget target) {
        flashTarget = target;
        switch (kind) {
            case SWITCH -> switchTicks = SWITCH_DURATION;
            case LAUNCH -> {
                launchTicks = LAUNCH_DURATION;
                spawnHandBurst(hand, true);
            }
            case NONE_IN_RANGE, EMPTY -> spawnHandBurst(hand, false);
        }
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        if (switchTicks > 0) {
            switchTicks--;
        }
        if (launchTicks > 0) {
            launchTicks--;
        }
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        switchTicks = 0;
        launchTicks = 0;
        flashTarget = ScarabTarget.DESERT;
    }

    /**
     * @return ARGB color for the scarab's inlaid Gleam glowmask, or {@code 0} when dark.
     */
    public static int computeItemGlowColor(ItemStack stack, float partialTick) {
        ScarabData data = SeekingScarabItem.getData(stack);
        boolean charged = !data.isEmpty();

        if (launchTicks > 0) {
            float progress = Math.max(0.0F, (launchTicks - partialTick) / LAUNCH_DURATION);
            float alpha = Mth.lerp(progress, 0.5F, 1.0F);
            return withAlpha(alpha, LAUNCH_GLOW_COLOR);
        }

        if (switchTicks > 0) {
            float progress = Math.max(0.0F, (switchTicks - partialTick) / SWITCH_DURATION);
            float baseAlpha = charged ? 0.52F : 0.0F;
            float peakAlpha = charged ? 0.95F : 0.35F;
            float alpha = Mth.lerp(progress, baseAlpha, peakAlpha);
            return withAlpha(alpha, flashTarget.tintColor());
        }

        if (!charged) {
            return 0;
        }

        Minecraft mc = Minecraft.getInstance();
        double time = mc.level != null ? (mc.level.getGameTime() + partialTick) : 0.0;
        float pulse = 0.52F + 0.10F * Mth.sin((float) (time * 0.08));
        return withAlpha(pulse, GLEAM_COLOR);
    }

    private static int withAlpha(float alpha, int rgb) {
        int a = Mth.clamp((int) (alpha * 255.0F), 0, 255);
        return (a << 24) | (rgb & 0x00FFFFFF);
    }

    private static void spawnHandBurst(InteractionHand hand, boolean golden) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null) {
            return;
        }

        HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        float sideSign = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        Vec3 look = player.getLookAngle();
        Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0));
        if (right.lengthSqr() > 1.0E-4) {
            right = right.normalize();
        }
        Vec3 palm = player.getEyePosition().add(look.scale(0.5)).add(right.scale(sideSign * 0.28)).add(0.0, -0.22, 0.0);
        RandomSource random = level.getRandom();

        if (golden) {
            for (int i = 0; i < 8; i++) {
                level.addParticle(
                        GlowParticleOptions.of(0xFF000000 | LAUNCH_GLOW_COLOR).size(0.05F).age(14),
                        palm.x + (random.nextDouble() - 0.5) * 0.12,
                        palm.y + (random.nextDouble() - 0.5) * 0.12,
                        palm.z + (random.nextDouble() - 0.5) * 0.12,
                        (random.nextDouble() - 0.5) * 0.03,
                        0.015 + random.nextDouble() * 0.02,
                        (random.nextDouble() - 0.5) * 0.03
                );
            }
        } else {
            for (int i = 0; i < 4; i++) {
                level.addParticle(
                        ParticleTypes.SMOKE,
                        palm.x + (random.nextDouble() - 0.5) * 0.1,
                        palm.y + (random.nextDouble() - 0.5) * 0.1,
                        palm.z + (random.nextDouble() - 0.5) * 0.1,
                        (random.nextDouble() - 0.5) * 0.015,
                        0.01 + random.nextDouble() * 0.01,
                        (random.nextDouble() - 0.5) * 0.015
                );
            }
        }
    }
}
