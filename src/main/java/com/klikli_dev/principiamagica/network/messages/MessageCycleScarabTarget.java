// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.geckolib.animatable.GeoItem;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.scarab.ScarabData;
import com.klikli_dev.principiamagica.content.archaeology.scarab.ScarabTarget;
import com.klikli_dev.principiamagica.content.archaeology.scarab.SeekingScarabItem;
import com.klikli_dev.principiamagica.network.Message;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageScarabFeedback.Feedback;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * Cycles the attuned structure target of the held Seeking Scarab on Shift+Scroll.
 */
public record MessageCycleScarabTarget(int delta) implements Message {

    public static final Type<MessageCycleScarabTarget> TYPE = new Type<>(PrincipiaMagica.loc("cycle_scarab_target"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessageCycleScarabTarget> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MessageCycleScarabTarget::delta,
            MessageCycleScarabTarget::new
    );

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        InteractionHand hand = null;
        ItemStack stack = ItemStack.EMPTY;
        if (player.getMainHandItem().getItem() instanceof SeekingScarabItem) {
            hand = InteractionHand.MAIN_HAND;
            stack = player.getMainHandItem();
        } else if (player.getOffhandItem().getItem() instanceof SeekingScarabItem) {
            hand = InteractionHand.OFF_HAND;
            stack = player.getOffhandItem();
        }
        if (hand == null || !(stack.getItem() instanceof SeekingScarabItem scarab)) {
            return;
        }

        ScarabData data = SeekingScarabItem.getData(stack);
        ScarabTarget nextTarget = data.target().cycle(this.delta);
        SeekingScarabItem.setData(stack, data.withTarget(nextTarget));

        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundRegistry.SCARAB_SWITCH.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
        long animId = GeoItem.getOrAssignId(stack, level);
        if (SeekingScarabItem.hasClientChannel(player)) {
            scarab.triggerAnim(player, animId, SeekingScarabItem.ACTION_CONTROLLER, SeekingScarabItem.ANIM_SWITCH);
            Networking.sendTo(player, new MessageScarabFeedback(hand, Feedback.SWITCH, nextTarget));
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
