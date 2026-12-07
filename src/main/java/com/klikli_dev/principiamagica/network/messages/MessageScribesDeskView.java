// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.research.desk.DeskView;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskMenu;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Sends the Scribe's Desk view to the client, see {@link DeskView}. Applied to the open desk menu of the player.
 *
 * @param view the view.
 */
public record MessageScribesDeskView(DeskView view) implements Message {

    public static final Type<MessageScribesDeskView> TYPE = new Type<>(PrincipiaMagica.loc("scribes_desk_view"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessageScribesDeskView> STREAM_CODEC =
            DeskView.STREAM_CODEC.map(MessageScribesDeskView::new, MessageScribesDeskView::view);

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        if (player != null && player.containerMenu instanceof ScribesDeskMenu menu) {
            menu.applyView(this.view);
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
