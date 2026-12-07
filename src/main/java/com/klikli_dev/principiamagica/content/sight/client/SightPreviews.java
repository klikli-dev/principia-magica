// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight.client;

import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.research.decree.Mark;
import com.klikli_dev.principiamagica.content.sight.SightPreview.Lean;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageSightPreviewRequest;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The client side of the Eye's preview of a suspicious block: what its find leans toward, see {@link Lean}. The server is asked once for each block,
 * and the answer is kept until the Sight is lost. A refused answer is asked again after {@link #RETRY_TICKS}, so that walking into reach
 * gives the preview.
 * <p>
 * Client only, not covered by GameTests. The answer is checked by the server, see {@code SightPreview#read}.
 */
public final class SightPreviews {

    /**
     * Ticks before a refused request is asked again, about two seconds.
     */
    public static final int RETRY_TICKS = 40;

    /**
     * An answer for a block: the lean, empty if the request was refused or is pending, and the game time of the answer or the request.
     */
    private record Entry(Optional<Lean> lean, long tick) {
    }

    private static final Map<BlockPos, Entry> ENTRIES = new HashMap<>();

    private SightPreviews() {
    }

    /**
     * Drops every answer. Called when the Sight is lost, and when the player logs out.
     */
    public static void reset() {
        ENTRIES.clear();
    }

    /**
     * The Eye's label for a suspicious block: the lean of its find. Asks the server when no answer is known, or the last one was refused and is
     * old enough to ask again.
     *
     * @return the label, or empty while the answer is pending or was refused.
     */
    public static Optional<Component> label(ClientLevel level, BlockPos pos) {
        long now = level.getGameTime();
        Entry entry = ENTRIES.get(pos);
        if (entry == null || (entry.lean().isEmpty() && now - entry.tick() >= RETRY_TICKS)) {
            ENTRIES.put(pos, new Entry(Optional.empty(), now));
            Networking.sendToServer(new MessageSightPreviewRequest(pos));
            return Optional.empty();
        }
        return entry.lean().map(lean -> text(level, lean));
    }

    /**
     * Keeps the answer of the server for a block.
     *
     * @param pos  the block that was asked about
     * @param lean the lean, empty if the request was refused
     */
    public static void receive(BlockPos pos, Optional<Lean> lean) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        ENTRIES.put(pos, new Entry(lean, level.getGameTime()));
    }

    /**
     * @return the label of a lean, such as "Leans to Silt, kin to an open gap".
     */
    private static Component text(ClientLevel level, Lean lean) {
        Component principle = level.registryAccess()
                .lookupOrThrow(PrincipiaMagicaRegistries.Keys.PRINCIPLE)
                .get(ResourceKey.create(PrincipiaMagicaRegistries.Keys.PRINCIPLE, lean.principle()))
                .map(holder -> holder.value().name())
                .orElseGet(() -> Component.literal(lean.principle().toString()));
        return Component.translatable(key(lean.mark()), principle);
    }

    private static String key(Mark mark) {
        return switch (mark) {
            case EXACT -> "hud.principiamagica.sight_preview.exact";
            case TWIN -> "hud.principiamagica.sight_preview.twin";
            case KIN -> "hud.principiamagica.sight_preview.kin";
            case NONE -> "hud.principiamagica.sight_preview.none";
        };
    }
}
