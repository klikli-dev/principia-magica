// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.lens.StylusLensKind;
import com.klikli_dev.principiamagica.content.stylus.world.StylusPacketRateLimit;
import com.klikli_dev.principiamagica.content.stylus.pouch.LensPouchItem;
import com.klikli_dev.principiamagica.network.Message;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Cycles the active Cut Lens on the held Casting Stylus through the lenses available in the player's pouch and
 * inventory. There is no Scribe entry: an empty lens list leaves the plain "no lens" state.
 */
public record MessageCycleStylusLens(int delta) implements Message {

    public static final Type<MessageCycleStylusLens> TYPE = new Type<>(PrincipiaMagica.loc("cycle_stylus_lens"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessageCycleStylusLens> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MessageCycleStylusLens::delta,
            MessageCycleStylusLens::new
    );

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        if (this.delta != -1 && this.delta != 1) {
            return;
        }
        if (!StylusPacketRateLimit.allowCycleLens(player)) {
            return;
        }
        ItemStack stylus = CastingStylusData.heldStylus(player);
        if (stylus == null) {
            return;
        }
        cycle(player, stylus, this.delta);
    }

    /**
     * Builds the ordered lens wheel entries: every available lens from the player's pouches/inventory in enum order,
     * plus the currently equipped lens if it is no longer present.
     */
    public static List<StylusLensKind> buildEntries(Player player, ItemStack stylus) {
        List<StylusLensKind> entries = new ArrayList<>(LensPouchItem.collectAvailableLenses(player));
        Optional<StylusLensKind> equipped = CastingStylusData.activeLens(stylus);
        if (equipped.isPresent() && !entries.contains(equipped.get())) {
            entries.add(equipped.get());
        }
        return entries;
    }

    public static void cycle(ServerPlayer player, ItemStack stylus, int step) {
        List<StylusLensKind> entries = buildEntries(player, stylus);
        if (entries.isEmpty()) {
            return;
        }
        StylusLensKind current = CastingStylusData.activeLens(stylus).orElse(null);
        int currentIndex = entries.indexOf(current);
        int nextIndex;
        if (currentIndex < 0) {
            nextIndex = step > 0 ? 0 : entries.size() - 1;
        } else {
            nextIndex = Math.floorMod(currentIndex + step, entries.size());
        }
        StylusLensKind next = entries.get(nextIndex);
        if (next == current) {
            return;
        }
        CastingStylusData.setActiveLens(stylus, next);
        player.level().playSound(null, player.blockPosition(), SoundRegistry.PRINCIPLE_SELECT.get(),
                SoundSource.PLAYERS, 0.5F, 1.15F);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
