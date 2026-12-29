// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workplace.shared;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.LenientLists;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftClaim;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The shared storages of the server. A storage holds the container links of its members, its dimension and the ids of its member golems.
 * Golems that share a storage refer to it by id, and their links are read and edited through the storage, so an edit through any member
 * applies to all of them at once.
 * <p>
 * Stored once for the whole server, in the overworld's saved data. A storage is deleted when its last member leaves or dies. A storage that
 * is missing (an unknown id) is not an error: the golem falls back to its own last known links.
 */
public class SharedStorages extends SavedData {

    /**
     * The saved form of all storages. Entries saved before members and dimensions existed load with no members in the overworld.
     */
    public static final Codec<SharedStorages> CODEC = LenientLists.of(Entry.CODEC, "shared storage").xmap(SharedStorages::fromEntries, SharedStorages::toEntries);

    public static final SavedDataType<SharedStorages> TYPE = new SavedDataType<>(
            PrincipiaMagica.loc("shared_storages"),
            SharedStorages::new,
            CODEC,
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE
    );

    private final Map<UUID, Storage> storages = new HashMap<>();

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
        return Optional.ofNullable(this.storages.get(storage)).map(Storage::links);
    }

    /**
     * @return the links of all storages that golems of the kind share and whose links are in the dimension
     */
    public List<ContainerLink> links(GroupKind kind, ResourceKey<Level> dimension) {
        return this.storages.values().stream()
                .filter(storage -> storage.kind == kind && storage.dimension.equals(dimension))
                .flatMap(storage -> storage.links.stream())
                .toList();
    }

    /**
     * @return the dimension the storage's links are in, or empty if no storage has this id
     */
    public Optional<ResourceKey<Level>> dimension(UUID storage) {
        return Optional.ofNullable(this.storages.get(storage)).map(Storage::dimension);
    }

    /**
     * @return the member golem ids of the storage, empty if no storage has this id
     */
    public List<UUID> members(UUID storage) {
        Storage found = this.storages.get(storage);
        return found == null ? List.of() : List.copyOf(found.members);
    }

    /**
     * @return a counter that changes whenever the storage's links or members change. Open menus compare it to see if they need a sync.
     */
    public long revision(UUID storage) {
        Storage found = this.storages.get(storage);
        return found == null ? 0 : found.revision;
    }

    public boolean contains(UUID storage) {
        return this.storages.containsKey(storage);
    }

    /**
     * @return the kind of golems that share the storage; empty if no storage has this id, or no golem has given it its kind yet
     */
    public Optional<GroupKind> kind(UUID storage) {
        return Optional.ofNullable(this.storages.get(storage)).map(found -> found.kind);
    }

    /**
     * Gives the storage its kind. A kind is set once: a storage that has one keeps it.
     */
    public void setKind(UUID storage, GroupKind kind) {
        Storage found = this.storages.get(storage);
        if (found != null && found.kind == null) {
            found.kind = kind;
            this.setDirty();
        }
    }

    /**
     * @return the crafting claims of the storage per member golem, a copy. Empty if no storage has this id.
     */
    public Map<UUID, CraftClaim> claims(UUID storage) {
        Storage found = this.storages.get(storage);
        return found == null ? Map.of() : Map.copyOf(found.claims);
    }

    /**
     * Sets the claim of a member, see {@link CraftClaim}. Does nothing if the storage does not exist or the golem is not a member, so a claim never
     * outlives its membership. Only saves when the claim changed.
     */
    public void setClaim(UUID storage, UUID member, CraftClaim claim) {
        Storage found = this.storages.get(storage);
        if (found != null && found.members.contains(member) && !sameClaim(claim, found.claims.get(member))) {
            found.claims.put(member, claim);
            this.setDirty();
        }
    }

    /**
     * Records where a member golem was last seen loaded, in the storage's dimension. Saved, so a restart still knows where a golem is, and kept to the
     * chunk: the data is only written when the golem moves to another chunk. Does nothing for a golem that is not a member.
     *
     * @param pos the golem's position
     */
    public void seen(UUID storage, UUID golem, BlockPos pos) {
        Storage found = this.storages.get(storage);
        if (found == null || !found.members.contains(golem)) {
            return;
        }

        BlockPos previous = found.spots.put(golem, pos.immutable());
        if (previous == null || previous.getX() >> 4 != pos.getX() >> 4 || previous.getZ() >> 4 != pos.getZ() >> 4) {
            this.setDirty();
        }
    }

    /**
     * @return where the member golem was last seen loaded, if it was seen since it became a member
     */
    public Optional<BlockPos> lastSeen(UUID storage, UUID golem) {
        Storage found = this.storages.get(storage);
        return found == null ? Optional.empty() : Optional.ofNullable(found.spots.get(golem));
    }

    /**
     * Compares the fields of two claims. Record equality is not enough: an item stack compares by identity.
     */
    private static boolean sameClaim(CraftClaim claim, CraftClaim other) {
        return other != null && claim.purpose().equals(other.purpose()) && claim.remaining() == other.remaining()
                && ItemStack.isSameItemSameComponents(claim.result(), other.result());
    }

    /**
     * Removes the claim of a member, if it has one.
     */
    public void clearClaim(UUID storage, UUID member) {
        Storage found = this.storages.get(storage);
        if (found != null && found.claims.remove(member) != null) {
            this.setDirty();
        }
    }

    /**
     * Creates a storage with the given links, dimension and first member. Replaces a storage with the same id.
     */
    public void create(UUID storage, ResourceKey<Level> dimension, List<ContainerLink> links, UUID firstMember) {
        Storage created = new Storage(List.copyOf(links), new LinkedHashSet<>(Set.of(firstMember)), dimension, 0, new HashMap<>(), new HashMap<>(),
                null);
        this.storages.put(storage, created);
        this.setDirty();
    }

    /**
     * Sets the links of the storage. Does nothing if no storage has this id, so a golem never creates an empty storage by editing. Marks the data
     * dirty and bumps the revision only if the links changed.
     */
    public void setLinks(UUID storage, List<ContainerLink> links) {
        Storage found = this.storages.get(storage);
        List<ContainerLink> copy = List.copyOf(links);
        if (found != null && !Objects.equals(found.links, copy)) {
            found.links = copy;
            this.changed(found);
        }
    }

    /**
     * Adds a member to the storage, if the storage exists and the golem is not a member yet.
     */
    public void addMember(UUID storage, UUID golem) {
        Storage found = this.storages.get(storage);
        if (found != null && found.members.add(golem)) {
            this.changed(found);
        }
    }

    /**
     * Removes a member. A storage whose last member leaves is deleted. Removing a golem that is not a member does nothing, so an old save
     * with no member list keeps its storage.
     *
     * @return whether the golem was a member
     */
    public boolean removeMember(UUID storage, UUID golem) {
        Storage found = this.storages.get(storage);
        if (found == null || !found.members.remove(golem)) {
            return false;
        }

        // A golem that leaves releases its claim: its run no longer counts as stock. Its last seen spot goes with it.
        found.claims.remove(golem);
        found.spots.remove(golem);
        if (found.members.isEmpty()) {
            this.storages.remove(storage);
            this.setDirty();
        } else {
            this.changed(found);
        }
        return true;
    }

    /**
     * Deletes the storage with its members and claims, whatever they are. Used when a workshop ends: its golems that are not loaded keep the id,
     * and fall back to their own copy of the links, as with any unknown storage. Does nothing if no storage has this id.
     */
    public void dissolve(UUID storage) {
        if (this.storages.remove(storage) != null) {
            this.setDirty();
        }
    }

    /**
     * Replaces a member id, for example when a picked-up golem is placed again as a new entity with a new id. The new id is added even if the
     * old one was not a member. Does nothing if the storage does not exist.
     */
    public void replaceMember(UUID storage, UUID oldMember, UUID newMember) {
        Storage found = this.storages.get(storage);
        if (found == null) {
            return;
        }

        found.members.remove(oldMember);
        found.members.add(newMember);
        CraftClaim claim = found.claims.remove(oldMember);
        if (claim != null) {
            found.claims.put(newMember, claim);
        }
        BlockPos spot = found.spots.remove(oldMember);
        if (spot != null) {
            found.spots.put(newMember, spot);
        }
        this.changed(found);
    }

    private void changed(Storage found) {
        found.revision++;
        this.setDirty();
    }

    private static SharedStorages fromEntries(List<Entry> entries) {
        SharedStorages data = new SharedStorages();
        for (Entry entry : entries) {
            // Claims of members that are not listed any more are dropped, as a claim belongs to a member
            Map<UUID, CraftClaim> claims = new HashMap<>();
            for (ClaimEntry claim : entry.claims()) {
                if (entry.members().contains(claim.member())) {
                    claims.put(claim.member(), claim.claim());
                }
            }
            // Spots of members that are not listed any more are dropped, as with the claims
            Map<UUID, BlockPos> spots = new HashMap<>();
            for (SpotEntry spot : entry.spots()) {
                if (entry.members().contains(spot.member())) {
                    spots.put(spot.member(), spot.pos());
                }
            }
            data.storages.put(entry.id(), new Storage(List.copyOf(entry.links()), new LinkedHashSet<>(entry.members()), entry.dimension(), 0, claims,
                    spots, entry.kind().orElse(null)));
        }
        return data;
    }

    private static List<Entry> toEntries(SharedStorages data) {
        return data.storages.entrySet().stream()
                .map(entry -> new Entry(entry.getKey(), entry.getValue().links, List.copyOf(entry.getValue().members), entry.getValue().dimension,
                        entry.getValue().claims.entrySet().stream().map(claim -> new ClaimEntry(claim.getKey(), claim.getValue())).toList(),
                        entry.getValue().spots.entrySet().stream().map(spot -> new SpotEntry(spot.getKey(), spot.getValue())).toList(),
                        Optional.ofNullable(entry.getValue().kind)))
                .toList();
    }

    /**
     * The mutable state of one storage. The revision is not saved: it only has to change within one server run.
     */
    private static final class Storage {
        private List<ContainerLink> links;
        private final Set<UUID> members;
        private final ResourceKey<Level> dimension;
        private final Map<UUID, CraftClaim> claims;
        /** The block each member was last seen loaded at, see {@link SharedStorages#seen}. */
        private final Map<UUID, BlockPos> spots;
        private long revision;
        /** Null until a golem of a sharing job attaches, as for a storage saved before kinds existed. */
        @Nullable
        private GroupKind kind;

        private Storage(List<ContainerLink> links, Set<UUID> members, ResourceKey<Level> dimension, long revision, Map<UUID, CraftClaim> claims,
                        Map<UUID, BlockPos> spots, @Nullable GroupKind kind) {
            this.kind = kind;
            this.links = links;
            this.members = members;
            this.dimension = dimension;
            this.revision = revision;
            this.claims = claims;
            this.spots = spots;
        }

        private List<ContainerLink> links() {
            return this.links;
        }

        private ResourceKey<Level> dimension() {
            return this.dimension;
        }
    }

    /**
     * One member's claim in the saved form. Saved as a list of entries: saved map keys must be strings, and a member id is not one.
     */
    private record ClaimEntry(UUID member, CraftClaim claim) {
        static final Codec<ClaimEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("member").forGetter(ClaimEntry::member),
                CraftClaim.CODEC.fieldOf("claim").forGetter(ClaimEntry::claim)
        ).apply(instance, ClaimEntry::new));
    }

    /**
     * One member's last seen block in the saved form, see {@link SharedStorages#seen}.
     */
    private record SpotEntry(UUID member, BlockPos pos) {
        static final Codec<SpotEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("member").forGetter(SpotEntry::member),
                BlockPos.CODEC.fieldOf("pos").forGetter(SpotEntry::pos)
        ).apply(instance, SpotEntry::new));
    }

    private record Entry(UUID id, List<ContainerLink> links, List<UUID> members, ResourceKey<Level> dimension, List<ClaimEntry> claims,
                         List<SpotEntry> spots, Optional<GroupKind> kind) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Entry::id),
                LenientLists.of(ContainerLink.CODEC, "container link").fieldOf("links").forGetter(Entry::links),
                UUIDUtil.CODEC.listOf().optionalFieldOf("members", List.of()).forGetter(Entry::members),
                Level.RESOURCE_KEY_CODEC.optionalFieldOf("dimension", Level.OVERWORLD).forGetter(Entry::dimension),
                LenientLists.of(ClaimEntry.CODEC, "claim").optionalFieldOf("claims", List.of()).forGetter(Entry::claims),
                LenientLists.of(SpotEntry.CODEC, "member spot").optionalFieldOf("spots", List.of()).forGetter(Entry::spots),
                GroupKind.CODEC.optionalFieldOf("kind").forGetter(Entry::kind)
        ).apply(instance, Entry::new));
    }
}
