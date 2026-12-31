// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board;

import com.klikli_dev.principiamagica.content.golem.LenientLists;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSettings;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The links, parts, and settings remembered by a broken order board item. When placed again by its original owner, valid links and parts in range
 * are restored to a new workshop. A unique {@code token} prevents creative-copied items from restoring the same links into a second workshop.
 *
 * @param owner     the UUID of the player who owned the workshop (only this player may restore the links)
 * @param token     unique UUID generated when the board was broken, consumed once on placement
 * @param dimension the dimension the saved links and parts belong to
 * @param links     the workshop's linked containers with their roles
 * @param parts     the workshop's linked parts (mats, machines with side marks, shelves, archives)
 * @param settings  the workshop's settings (delivery/pickup chest, priority, favourites)
 * @param hadArchive whether the workshop ever had an archive linked
 */
public record SavedBoardLinks(Optional<UUID> owner, UUID token, ResourceKey<Level> dimension, List<ContainerLink> links,
                              List<WorkshopPart> parts, WorkshopSettings settings, boolean hadArchive) {

    public static final Codec<SavedBoardLinks> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(SavedBoardLinks::owner),
            UUIDUtil.CODEC.fieldOf("token").forGetter(SavedBoardLinks::token),
            Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(SavedBoardLinks::dimension),
            LenientLists.of(ContainerLink.CODEC, "container link").optionalFieldOf("links", List.of()).forGetter(SavedBoardLinks::links),
            LenientLists.of(WorkshopPart.CODEC, "workshop part").optionalFieldOf("parts", List.of()).forGetter(SavedBoardLinks::parts),
            WorkshopSettings.CODEC.optionalFieldOf("settings", WorkshopSettings.DEFAULT).forGetter(SavedBoardLinks::settings),
            Codec.BOOL.optionalFieldOf("had_archive", false).forGetter(SavedBoardLinks::hadArchive)
    ).apply(instance, SavedBoardLinks::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, SavedBoardLinks> STREAM_CODEC = StreamCodec.of(
            (buf, value) -> {
                ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC).encode(buf, value.owner);
                UUIDUtil.STREAM_CODEC.encode(buf, value.token);
                ResourceKey.streamCodec(Registries.DIMENSION).encode(buf, value.dimension);
                ContainerLink.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, value.links);
                ByteBufCodecs.VAR_INT.encode(buf, value.parts.size());
                for (WorkshopPart part : value.parts) {
                    ByteBufCodecs.fromCodecWithRegistries(WorkshopPart.CODEC).encode(buf, part);
                }
                ByteBufCodecs.fromCodecWithRegistries(WorkshopSettings.CODEC).encode(buf, value.settings);
                ByteBufCodecs.BOOL.encode(buf, value.hadArchive);
            },
            buf -> {
                Optional<UUID> owner = ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC).decode(buf);
                UUID token = UUIDUtil.STREAM_CODEC.decode(buf);
                ResourceKey<Level> dimension = ResourceKey.streamCodec(Registries.DIMENSION).decode(buf);
                List<ContainerLink> links = ContainerLink.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf);
                int partCount = ByteBufCodecs.VAR_INT.decode(buf);
                List<WorkshopPart> parts = new ArrayList<>(partCount);
                for (int i = 0; i < partCount; i++) {
                    parts.add(ByteBufCodecs.fromCodecWithRegistries(WorkshopPart.CODEC).decode(buf));
                }
                WorkshopSettings settings = ByteBufCodecs.fromCodecWithRegistries(WorkshopSettings.CODEC).decode(buf);
                boolean hadArchive = ByteBufCodecs.BOOL.decode(buf);
                return new SavedBoardLinks(owner, token, dimension, links, parts, settings, hadArchive);
            }
    );

    public SavedBoardLinks {
        owner = owner == null ? Optional.empty() : owner;
        links = List.copyOf(links == null ? List.of() : links);
        parts = List.copyOf(parts == null ? List.of() : parts);
        settings = settings == null ? WorkshopSettings.DEFAULT : settings;
    }

    /**
     * Captures the links, parts, and settings of a workshop that is being broken. Returns empty if the workshop has nothing worth saving.
     */
    public static Optional<SavedBoardLinks> capture(Workshop workshop) {
        if (workshop.board().isEmpty()) {
            return Optional.empty();
        }
        if (workshop.links().isEmpty() && workshop.parts().isEmpty() && workshop.settings().equals(WorkshopSettings.DEFAULT)) {
            return Optional.empty();
        }
        return Optional.of(new SavedBoardLinks(
                workshop.owner(),
                workshop.id(),
                workshop.board().get().dimension(),
                workshop.links(),
                workshop.parts(),
                workshop.settings(),
                workshop.hadArchive()
        ));
    }

    public int totalCount() {
        return this.links.size() + this.parts.size();
    }

    public boolean isEmpty() {
        return this.links.isEmpty() && this.parts.isEmpty() && this.settings.equals(WorkshopSettings.DEFAULT);
    }
}
