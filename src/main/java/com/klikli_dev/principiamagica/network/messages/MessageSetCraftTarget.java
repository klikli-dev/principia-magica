// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingJob;
import com.klikli_dev.principiamagica.content.golem.job.crafting.RunChooser;
import com.klikli_dev.principiamagica.content.golem.menu.GolemCommands;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * Sets a lone crafting golem's target item amount (in steps of the recipe output) and unlimited flag.
 * Validated on the server: ownership, distance, crafting job, not attached to a board workshop, valid tablet step, and bounds.
 */
public record MessageSetCraftTarget(int entityId, int amount, boolean unlimited) implements Message {

    public static final Type<MessageSetCraftTarget> TYPE = new Type<>(PrincipiaMagica.loc("set_craft_target"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessageSetCraftTarget> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MessageSetCraftTarget::entityId,
            ByteBufCodecs.VAR_INT, MessageSetCraftTarget::amount,
            ByteBufCodecs.BOOL, MessageSetCraftTarget::unlimited,
            MessageSetCraftTarget::new
    );

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        GolemCommands.findOwnedGolem(player, this.entityId)
                .ifPresent(golem -> apply(golem, this.amount, this.unlimited));
    }

    /**
     * Validates and applies the target amount and unlimited flag to a golem. Returns true if applied.
     */
    public static boolean apply(GolemEntity golem, int amount, boolean unlimited) {
        if (!(golem.level() instanceof ServerLevel level)) {
            return false;
        }
        boolean crafting = golem.getSpec().job().map(job -> job.value() instanceof CraftingJob).orElse(false);
        if (!crafting || WorkshopBoards.boardWorkshopOf(level, golem).isPresent()) {
            return false;
        }
        int step = golem.craftOutputStep();
        if (step <= 0) {
            if (amount == 0 && !unlimited) {
                golem.clearCraftTarget();
                return true;
            }
            return false;
        }
        if (amount < 0 || amount > GolemEntity.MAX_CRAFT_AMOUNT || amount % step != 0) {
            return false;
        }

        if (amount == 0 && !unlimited) {
            // The player stopped the lone golem: release any batch it owns at once, leaving its items in the machine for the player
            golem.clearCraftTarget();
        } else {
            golem.setCraftTarget(amount, unlimited);
        }
        CraftPlanning.trimRun(level, golem);
        RunChooser.wakeScope(level, golem);
        return true;
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
