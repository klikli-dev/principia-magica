// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.workshop.info.WorkshopInfo;
import com.klikli_dev.principiamagica.content.golem.workshop.info.WorkshopInfoBuilder;
import com.klikli_dev.principiamagica.network.Message;
import com.klikli_dev.principiamagica.network.Networking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The client asks the server for the snapshot of the block under its crosshair, see {@link WorkshopInfo}. The server answers with a
 * {@link MessageWorkshopInfo}, at most once per player per {@link #MIN_TICKS_BETWEEN_ANSWERS} ticks, and only when the block is in the
 * player's interaction range and its chunk is loaded: a block the client should not ask about gets an empty answer, so the client re-asks
 * rarely. The client keeps the same minimum gap itself, so a fast-moving crosshair still reaches the newest target, see
 * {@code WorkshopInfoClient}.
 *
 * @param pos the position of the block
 * @param hit the location the crosshair hits on the block, for the aimed slot of a tablet shelf
 */
public record MessageWorkshopInfoRequest(BlockPos pos, Vec3 hit) implements Message {

    public static final Type<MessageWorkshopInfoRequest> TYPE = new Type<>(PrincipiaMagica.loc("workshop_info_request"));

    private static final StreamCodec<RegistryFriendlyByteBuf, Vec3> VEC3 = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, Vec3::x,
            ByteBufCodecs.DOUBLE, Vec3::y,
            ByteBufCodecs.DOUBLE, Vec3::z,
            Vec3::new);

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageWorkshopInfoRequest> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, MessageWorkshopInfoRequest::pos,
            VEC3, MessageWorkshopInfoRequest::hit,
            MessageWorkshopInfoRequest::new);

    /**
     * The ticks between two answers to one player.
     */
    public static final int MIN_TICKS_BETWEEN_ANSWERS = 4;

    /**
     * The margin past the vanilla block interaction range, so a hit on the far edge of the block still counts.
     */
    public static final double RANGE_MARGIN = 1.0D;

    /**
     * The game time of the last answer to each player, so a player cannot flood the server with requests. Dropped when a player logs out
     * and when the server stops, see {@link #onPlayerLoggedOut} and {@link #onServerStopped}.
     */
    private static final Map<UUID, Long> LAST_ANSWER = new HashMap<>();

    /**
     * Drops the last answer time of a player who logged out.
     */
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_ANSWER.remove(event.getEntity().getUUID());
    }

    /**
     * Drops every last answer time once the server stops.
     */
    public static void onServerStopped(ServerStoppedEvent event) {
        LAST_ANSWER.clear();
    }

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        answer(level, player, this.pos, this.hit).ifPresent(info -> Networking.sendTo(player, new MessageWorkshopInfo(this.pos, info)));
    }

    /**
     * The answer to a request, or no answer when the player is rate-limited: an outer empty means no answer is sent at all, an inner empty means an
     * answer with no snapshot (out of range, a non-finite hit, or an unloaded chunk), and an inner snapshot is the block's answer. The block itself
     * is judged first, from the player's eye: the hit the client sends is not trusted, and it need not be finite.
     */
    public static Optional<Optional<WorkshopInfo>> answer(ServerLevel level, ServerPlayer player, BlockPos pos, Vec3 hit) {
        if (!player.isWithinBlockInteractionRange(pos, RANGE_MARGIN)) {
            return Optional.of(Optional.empty());
        }
        Vec3 clamped = clampHit(pos, hit);
        if (clamped == null) {
            return Optional.of(Optional.empty());
        }
        long now = level.getGameTime();
        if (!answerAllowed(now, LAST_ANSWER.get(player.getUUID()), MIN_TICKS_BETWEEN_ANSWERS)) {
            return Optional.empty();
        }
        LAST_ANSWER.put(player.getUUID(), now);
        if (!level.hasChunkAt(pos)) {
            return Optional.of(Optional.empty());
        }
        return Optional.of(WorkshopInfoBuilder.of(level, pos, clamped));
    }

    /**
     * @return whether an answer at {@code now} is allowed, {@code minTicks} after the last answer, or at any time with no last answer; a
     * game time that went backwards counts as expired, so a younger world never locks a player out
     */
    public static boolean answerAllowed(long now, @Nullable Long last, int minTicks) {
        return last == null || now < last || now - last >= minTicks;
    }

    /**
     * @return the hit pulled onto the block it names, or null when the hit is not finite
     */
    public static @Nullable Vec3 clampHit(BlockPos pos, Vec3 hit) {
        if (!Double.isFinite(hit.x) || !Double.isFinite(hit.y) || !Double.isFinite(hit.z)) {
            return null;
        }
        return new Vec3(clamp(hit.x, pos.getX(), pos.getX() + 1.0D), clamp(hit.y, pos.getY(), pos.getY() + 1.0D),
                clamp(hit.z, pos.getZ(), pos.getZ() + 1.0D));
    }

    private static double clamp(double value, double min, double max) {
        return Math.min(max, Math.max(min, value));
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
