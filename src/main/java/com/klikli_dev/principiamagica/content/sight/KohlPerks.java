// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight;

import com.klikli_dev.principiamagica.registry.AttachmentTypeRegistry;
import com.klikli_dev.principiamagica.registry.MobEffectRegistry;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * The perks of imbued kohl makeup, from the extra principles of its imbuement: Gleam lets the Sight see in the dark, Sap lengthens
 * the gaze, and Silt senses ores. Attached to the player as the {@code principiamagica:kohl_perks} attachment, synced to the
 * owning client, see {@link AttachmentTypeRegistry}. The perks are granted when kohl makeup is applied, see {@link KohlMakeupItem},
 * and expire with the Sight effect: {@link #expiresAt} is the game time at which the Sight ends, and the attachment is cleared
 * when the Sight is gone, see {@link #onPlayerTick(ServerPlayer)}. Crude kohl grants no perks.
 *
 * @param gleam      the Gleam strength of the kohl makeup, 0 for none.
 * @param sap        the Sap strength, 0 for none.
 * @param silt       the Silt strength, 0 for none.
 * @param expiresAt  the game time at which the Sight, and with it the perks, ends.
 */
public record KohlPerks(int gleam, int sap, int silt, long expiresAt) {

    public static final KohlPerks EMPTY = new KohlPerks(0, 0, 0, 0L);

    public static final MapCodec<KohlPerks> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("gleam", 0).forGetter(KohlPerks::gleam),
            Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("sap", 0).forGetter(KohlPerks::sap),
            Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("silt", 0).forGetter(KohlPerks::silt),
            Codec.LONG.optionalFieldOf("expires_at", 0L).forGetter(KohlPerks::expiresAt)
    ).apply(instance, KohlPerks::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, KohlPerks> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, KohlPerks::gleam,
            ByteBufCodecs.VAR_INT, KohlPerks::sap,
            ByteBufCodecs.VAR_INT, KohlPerks::silt,
            ByteBufCodecs.VAR_LONG, KohlPerks::expiresAt,
            KohlPerks::new
    );

    public KohlPerks {
        gleam = Math.max(0, gleam);
        sap = Math.max(0, sap);
        silt = Math.max(0, silt);
    }

    /**
     * @return true if the player has no kohl perks.
     */
    public boolean isEmpty() {
        return this.gleam == 0 && this.sap == 0 && this.silt == 0;
    }

    /**
     * @return true if the perks are in force at the game time: present, and not yet expired.
     */
    public boolean isActiveAt(long gameTime) {
        return !isEmpty() && gameTime < this.expiresAt;
    }

    /**
     * @return the extra gaze reach in blocks from the Sap strength: 2 blocks per unit.
     */
    public int gazeReachBonus() {
        return 2 * this.sap;
    }

    /**
     * @return the ore sense radius in blocks from the Silt strength: 4 blocks plus 2 per unit, capped at
     * {@link OreSense#MAX_RADIUS}, or 0 without the perk.
     */
    public int oreSenseRadius() {
        if (this.silt <= 0) {
            return 0;
        }
        return Math.min(OreSense.MAX_RADIUS, OreSense.BASE_RADIUS + OreSense.RADIUS_PER_UNIT * this.silt);
    }

    /**
     * @return the perks of the player in force now, {@link #EMPTY} if the player has none or they have expired. Whether the
     * player has the Sight itself is the caller's check, see {@link SightReading}.
     */
    public static KohlPerks active(Player player) {
        KohlPerks perks = player.getData(AttachmentTypeRegistry.KOHL_PERKS.get());
        return perks.isActiveAt(player.level().getGameTime()) ? perks : EMPTY;
    }

    /**
     * Grants the perks to the player, replacing any they had.
     */
    public static void grant(Player player, KohlPerks perks) {
        player.setData(AttachmentTypeRegistry.KOHL_PERKS.get(), perks);
    }

    /**
     * Clears the perks of the player, if they have any.
     */
    public static void clear(Player player) {
        if (!player.getData(AttachmentTypeRegistry.KOHL_PERKS.get()).isEmpty()) {
            player.setData(AttachmentTypeRegistry.KOHL_PERKS.get(), EMPTY);
        }
    }

    /**
     * Clears the perks when the Sight has ended or expired, so they never outlive it. Called every tick for server players, see
     * the player tick in {@code PrincipiaMagica}.
     */
    public static void onPlayerTick(ServerPlayer player) {
        KohlPerks perks = player.getData(AttachmentTypeRegistry.KOHL_PERKS.get());
        if (!perks.isEmpty() && (!player.hasEffect(MobEffectRegistry.SIGHT)
                || player.level().getGameTime() >= perks.expiresAt())) {
            clear(player);
        }
    }
}
