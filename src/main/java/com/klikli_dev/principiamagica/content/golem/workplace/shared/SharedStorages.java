// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workplace.shared;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The container links of every shared storage, keyed by the storage's id. Golems that share a storage refer to it by id, and the links
 * are read and edited through the storage, so an edit through any member applies to all of them at once.
 * <p>
 * Stored once for the whole server, in the overworld's saved data, because the links name positions in any dimension.
 * <p>
 * A storage that is missing (an unknown id, e.g. a golem moved to another world) is not an error: the golem falls back to its own last
 * known links, see {@link com.klikli_dev.principiamagica.content.golem.workplace.WorkplaceSource.Shared}.
 */
public class SharedStorages extends SavedData {

    public static final SavedDataType<SharedStorages> TYPE = new SavedDataType<>(
            PrincipiaMagica.loc("shared_storages"),
            SharedStorages::new,
            Entry.CODEC.listOf().xmap(SharedStorages::fromEntries, SharedStorages::toEntries),
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE
    );

    private final Map<UUID, List<ContainerLink>> storages = new HashMap<>();

    /**
     * @return the shared storages of the server, created empty if the server has none yet.
     */
    public static SharedStorages of(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /**
     * @return the links of the storage, or empty if no storage has this id
     */
    public Optional<List<ContainerLink>> links(UUID storage) {
        return Optional.ofNullable(this.storages.get(storage));
    }

    /**
     * Sets the links of the storage, creating the storage if it is missing. Marks the data dirty only if the links changed.
     */
    public void setLinks(UUID storage, List<ContainerLink> links) {
        List<ContainerLink> copy = List.copyOf(links);
        if (!Objects.equals(this.storages.get(storage), copy)) {
            this.storages.put(storage, copy);
            this.setDirty();
        }
    }

    public boolean contains(UUID storage) {
        return this.storages.containsKey(storage);
    }

    private static SharedStorages fromEntries(List<Entry> entries) {
        SharedStorages data = new SharedStorages();
        entries.forEach(entry -> data.storages.put(entry.id(), List.copyOf(entry.links())));
        return data;
    }

    private static List<Entry> toEntries(SharedStorages data) {
        return data.storages.entrySet().stream().map(entry -> new Entry(entry.getKey(), entry.getValue())).toList();
    }

    private record Entry(UUID id, List<ContainerLink> links) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Entry::id),
                ContainerLink.CODEC.listOf().fieldOf("links").forGetter(Entry::links)
        ).apply(instance, Entry::new));
    }
}
