// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticHelper;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticNode;
import com.klikli_dev.principiamagica.network.Message;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/**
 * Steps the pitch of an aimable Meridian {@link OpticNode} up (+1) or down (-1) when the player crouch-scrolls
 * while looking at it with an empty hand or a Copper Stylus (with no golem selected).
 */
public record MessageStepOpticPitch(BlockPos pos, int delta) implements Message {

    public static final Type<MessageStepOpticPitch> TYPE = new Type<>(PrincipiaMagica.loc("step_optic_pitch"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessageStepOpticPitch> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, MessageStepOpticPitch::pos,
            ByteBufCodecs.VAR_INT, MessageStepOpticPitch::delta,
            MessageStepOpticPitch::new
    );

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        if (this.delta == 0 || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (!level.isLoaded(this.pos) || player.getEyePosition().distanceToSqr(Vec3.atCenterOf(this.pos)) > 64.0) {
            return;
        }
        if (!canAdjustPitch(player)) {
            return;
        }
        if (level.getBlockEntity(this.pos) instanceof OpticNode optic && optic.isAimable()) {
            OpticHelper.handlePitchStep(level, this.pos, optic, player, this.delta > 0 ? 1 : -1);
        }
    }

    private static boolean canAdjustPitch(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        if (main.getItem() instanceof StylusItem) {
            return !main.has(DataComponentRegistry.STYLUS_SELECTION.get())
                    && !main.has(DataComponentRegistry.STYLUS_PENDING_GLYPH.get());
        }
        if (off.getItem() instanceof StylusItem) {
            return !off.has(DataComponentRegistry.STYLUS_SELECTION.get())
                    && !off.has(DataComponentRegistry.STYLUS_PENDING_GLYPH.get());
        }
        return main.isEmpty();
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
