// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.vessel;

import com.klikli_dev.principiamagica.content.lexicon.Lexicon;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Pottery sherds fired into a decorated storage jar. The jar keeps up to {@link #CAPACITY} sherds, like the sides of a vanilla decorated pot,
 * in its {@code FIRED_SHERDS} component. Firing a sherd reads it in the Lexicon of the player who fired it, the same reading as dissolving
 * it in a slab would give, so the sherd's chain is known before it is dissolved. Sherds have a chain of their own, see the
 * {@code principiamagica:offerings} data map.
 */
public final class VesselSherds {

    /**
     * The number of sherds a vessel takes, one per side of a vanilla decorated pot.
     */
    public static final int CAPACITY = 4;

    /**
     * The key of the fired sherds in the save data of the vessel.
     */
    public static final String SAVE_KEY = "FiredSherds";

    public static final Codec<List<Item>> LIST_CODEC = BuiltInRegistries.ITEM.byNameCodec().listOf();

    private VesselSherds() {
    }

    /**
     * @return true if the stack is a pottery sherd, the {@code #minecraft:decorated_pot_sherds} tag.
     */
    public static boolean isSherd(ItemStack stack) {
        return stack.is(ItemTags.DECORATED_POT_SHERDS);
    }

    /**
     * Fires the sherd in the held stack into the vessel. Consumes one sherd unless the player is in creative mode. On the server the
     * player's Lexicon reads the sherd. Passes if the held stack is not a sherd or the vessel is full.
     *
     * @return the result of the interaction.
     */
    public static InteractionResult fire(Level level, BlockPos pos, VesselBlockEntity vessel, ItemStack held, Player player) {
        if (!isSherd(held) || vessel.firedSherds().size() >= CAPACITY) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            Item sherd = held.getItem();
            vessel.fireSherd(sherd);
            if (!player.isCreative()) {
                held.shrink(1);
            }
            if (player instanceof ServerPlayer serverPlayer) {
                Lexicon.read(serverPlayer, new ItemStack(sherd));
            }
            level.playSound(player, pos, SoundEvents.DECORATED_POT_INSERT, SoundSource.BLOCKS, 0.6F, 1.0F);
        }
        return InteractionResult.SUCCESS;
    }
}
