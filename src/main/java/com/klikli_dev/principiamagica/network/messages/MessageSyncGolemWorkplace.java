// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.client.ClientGolemWorkplaceCache;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingChecklist;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MissingItem;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * @param sharedStorage the shared storage of the golem, if it is a member
 * @param sharedMembers the ids of all members of that storage, including the golem, so the client can count and highlight them
 * @param workstation   the lone crafting golem's linked work mat or machine, if any
 * @param inWorkshop    whether the golem belongs to an order board workshop
 * @param checklist     the crafting golem's setup checklist, or empty for non-crafting golems
 * @param missingItems  all ingredients the next craft is short of, with exact missing amounts
 */
public record MessageSyncGolemWorkplace(
        int entityId,
        Workplace workplace,
        Optional<GlobalPos> anchor,
        Optional<BlockPos> currentTarget,
        Optional<UUID> sharedStorage,
        List<UUID> sharedMembers,
        Optional<BlockPos> workstation,
        boolean inWorkshop,
        Optional<CraftingChecklist> checklist,
        List<MissingItem> missingItems
) implements Message {

    public static final Type<MessageSyncGolemWorkplace> TYPE = new Type<>(PrincipiaMagica.loc("sync_golem_workplace"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessageSyncGolemWorkplace> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            MessageSyncGolemWorkplace::entityId,
            Workplace.STREAM_CODEC,
            MessageSyncGolemWorkplace::workplace,
            ByteBufCodecs.optional(GlobalPos.STREAM_CODEC),
            MessageSyncGolemWorkplace::anchor,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC),
            MessageSyncGolemWorkplace::currentTarget,
            ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC),
            MessageSyncGolemWorkplace::sharedStorage,
            UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list()),
            MessageSyncGolemWorkplace::sharedMembers,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC),
            MessageSyncGolemWorkplace::workstation,
            ByteBufCodecs.BOOL,
            MessageSyncGolemWorkplace::inWorkshop,
            ByteBufCodecs.optional(CraftingChecklist.STREAM_CODEC),
            MessageSyncGolemWorkplace::checklist,
            MissingItem.LIST_STREAM_CODEC,
            MessageSyncGolemWorkplace::missingItems,
            MessageSyncGolemWorkplace::new
    );

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        ClientGolemWorkplaceCache.accept(this);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
