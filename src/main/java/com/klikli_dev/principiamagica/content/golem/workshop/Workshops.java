// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.LenientLists;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftClaim;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipes;
import com.klikli_dev.principiamagica.content.golem.job.crafting.RunChooser;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.GroupKind;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import net.minecraft.world.item.ItemStack;
import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.Encoder;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.slf4j.Logger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.function.UnaryOperator;

/**
 * The workshops of the server, keyed by workshop id, see {@link Workshop}, and the machine batches running in them, see {@link MachineBatch}. Stored
 * once for the whole server, in the overworld's saved data.
 * <p>
 * Kept apart from the shared storages: a storage is deleted with its last golem, but a workshop keeps its board, its orders and its parts
 * until the board itself is broken. A batch is kept here too, so it outlives the golem that put the crafts into its machine.
 * <p>
 * Saved as a list of workshops, with the batches beside them. The saved form before batches existed is the plain list of workshops, and still loads.
 */
public class Workshops extends SavedData {

    /**
     * The most workshops a save may hold. Bounds the decoded state; a world never gets near it.
     */
    public static final int MAX_WORKSHOPS = 1024;

    /**
     * The most players a save keeps a digest for. Bounds the saved form; a digest is dropped with the player's next login.
     */
    public static final int MAX_DIGEST_PLAYERS = 64;

    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * The batches of a save, each read on its own: a batch that does not load, such as one of an item of a mod that was removed, or one whose recipe
     * no longer checks, is dropped with a log line, and the other batches and the workshops still load.
     */
    private static final Codec<List<MachineBatch>> BATCH_LIST = LenientLists.of(MachineBatch.CODEC, "machine batch", batch -> MachineRecipes.problem(batch.recipe())
            .map(problem -> "its recipe is not valid (" + problem + ")"));

    /**
     * The workshops of a save, each read on its own: a workshop that cannot be read is dropped alone, see {@link LenientLists}.
     */
    private static final Codec<List<Workshop>> WORKSHOP_LIST = LenientLists.of(Workshop.CODEC, "workshop")
            .validate(list -> list.size() > MAX_WORKSHOPS ? DataResult.error(() -> "Too many workshops") : DataResult.success(list));

    /**
     * One workshop's last known craftables, see {@link CraftableCache}, as saved.
     *
     * @param workshop the workshop
     * @param cached   its craftables
     */
    private record SavedCache(UUID workshop, CraftableCache.Cached cached) {
        private static final Codec<SavedCache> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("workshop").forGetter(SavedCache::workshop),
                CraftableCache.Cached.CODEC.fieldOf("cached").forGetter(SavedCache::cached)
        ).apply(instance, SavedCache::new));
    }

    /**
     * The craftables of the workshops, each read on its own: a cache that does not load is dropped alone, see {@link LenientLists}.
     */
    private static final Codec<List<SavedCache>> CACHE_LIST = LenientLists.of(SavedCache.CODEC, "cached workshop");

    /**
     * What a player missed while logged out, see {@link Digest}, as saved.
     *
     * @param player the player
     * @param digest what the player missed
     */
    private record SavedDigest(UUID player, Digest digest) {
        private static final Codec<SavedDigest> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("player").forGetter(SavedDigest::player),
                Digest.CODEC.fieldOf("digest").forGetter(SavedDigest::digest)
        ).apply(instance, SavedDigest::new));
    }

    /**
     * The digests of the players, each read on its own, see {@link LenientLists}.
     */
    private static final Codec<List<SavedDigest>> DIGEST_LIST = LenientLists.of(SavedDigest.CODEC, "digest");

    /**
     * The most delivery records a save may hold, for the whole server. A record is dropped only when it is empty, so a server at the limit gives no new
     * record until a player takes items; the items of the new order stay where they are.
     */
    public static final int MAX_RECORDS = 256;

    /**
     * The delivery records of a save, each read on its own: a record that does not load is dropped with a log line, see {@link LenientLists}.
     */
    private static final Codec<List<DeliveryRecord>> RECORD_LIST = LenientLists.of(DeliveryRecord.CODEC, "delivery record")
            .validate(list -> list.size() > MAX_RECORDS ? DataResult.error(() -> "Too many delivery records") : DataResult.success(list));

    /**
     * The most productions a save may hold, for the whole server. At most one per order, so this bounds the orders that produce at once.
     */
    public static final int MAX_PRODUCTIONS = 64;

    /**
     * The productions of a save, each read on its own: a production that does not load, or whose workshop is not in the save, is dropped with a log
     * line, see {@link LenientLists}.
     */
    private static final Codec<List<Production>> PRODUCTION_LIST = LenientLists.of(Production.CODEC, "production")
            .validate(list -> list.size() > MAX_PRODUCTIONS ? DataResult.error(() -> "Too many productions") : DataResult.success(list));

    /**
     * The most broken board restore tokens kept to prevent duplicated board items from restoring links twice.
     */
    public static final int MAX_BOARD_TOKENS = 1024;

    private record SavedClaim(UUID workshop, UUID member, CraftClaim claim) {
        private static final Codec<SavedClaim> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("workshop").forGetter(SavedClaim::workshop),
                UUIDUtil.CODEC.fieldOf("member").forGetter(SavedClaim::member),
                CraftClaim.CODEC.fieldOf("claim").forGetter(SavedClaim::claim)
        ).apply(instance, SavedClaim::new));
    }

    private record SavedSpot(UUID workshop, UUID member, BlockPos pos) {
        private static final Codec<SavedSpot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("workshop").forGetter(SavedSpot::workshop),
                UUIDUtil.CODEC.fieldOf("member").forGetter(SavedSpot::member),
                BlockPos.CODEC.fieldOf("pos").forGetter(SavedSpot::pos)
        ).apply(instance, SavedSpot::new));
    }

    private static final Codec<List<SavedClaim>> CLAIM_LIST = LenientLists.of(SavedClaim.CODEC, "workshop claim");
    private static final Codec<List<SavedSpot>> SPOT_LIST = LenientLists.of(SavedSpot.CODEC, "workshop member spot");
    private static final Codec<List<UUID>> TOKEN_LIST = LenientLists.of(UUIDUtil.CODEC, "board token")
            .validate(list -> list.size() > MAX_BOARD_TOKENS ? DataResult.error(() -> "Too many board tokens") : DataResult.success(list));
    private static final Codec<List<UUID>> MIGRATED_STORAGE_LIST = LenientLists.of(UUIDUtil.CODEC, "migrated storage")
            .validate(list -> list.size() > MAX_WORKSHOPS ? DataResult.error(() -> "Too many migrated storages") : DataResult.success(list));

    /**
     * The form with batches, craftables, digests, delivery records, productions, claims, member spots, used board tokens and migrated storages.
     */
    private static final Codec<Workshops> WITH_BATCHES = RecordCodecBuilder.create(instance -> instance.group(
            WORKSHOP_LIST.fieldOf("workshops").forGetter(Workshops::toList),
            BATCH_LIST.optionalFieldOf("batches", List.of()).forGetter(Workshops::batchList),
            CACHE_LIST.optionalFieldOf("craftables", List.of()).forGetter(Workshops::cacheList),
            DIGEST_LIST.optionalFieldOf("digests", List.of()).forGetter(Workshops::digestList),
            RECORD_LIST.optionalFieldOf("records", List.of()).forGetter(Workshops::recordList),
            PRODUCTION_LIST.optionalFieldOf("productions", List.of()).forGetter(Workshops::productionList),
            CLAIM_LIST.optionalFieldOf("claims", List.of()).forGetter(Workshops::claimList),
            SPOT_LIST.optionalFieldOf("spots", List.of()).forGetter(Workshops::spotList),
            TOKEN_LIST.optionalFieldOf("used_board_tokens", List.of()).forGetter(Workshops::usedTokenList),
            MIGRATED_STORAGE_LIST.optionalFieldOf("migrated_storages", List.of()).forGetter(Workshops::migratedStorageList)
    ).apply(instance, Workshops::fromSaved));

    /**
     * The form without batches, craftables, digests, records or productions: the plain list of workshops, as it was saved before they existed. Written
     * whenever none of them runs or is known, so a save like that is the same as before.
     */
    private static final Codec<Workshops> WITHOUT_BATCHES = WORKSHOP_LIST.xmap(Workshops::fromList, Workshops::toList);

    /**
     * Writes the plain list when no batch runs, no craftables are kept, no record is open and no production runs, and the compound otherwise. Reads
     * either form.
     */
    private static final Encoder<Workshops> ENCODER = new Encoder<>() {
        @Override
        public <T> DataResult<T> encode(Workshops data, DynamicOps<T> ops, T prefix) {
            return data.batches.isEmpty() && data.craftables.isEmpty() && data.digests.isEmpty() && data.records.isEmpty()
                    && data.productions.isEmpty() && data.claims.isEmpty() && data.spots.isEmpty() && data.usedBoardTokens.isEmpty()
                    && data.migratedStorages.isEmpty()
                    ? WITHOUT_BATCHES.encode(data, ops, prefix)
                    : WITH_BATCHES.encode(data, ops, prefix);
        }
    };

    public static final Codec<Workshops> CODEC = Codec.of(ENCODER, Codec.withAlternative(WITHOUT_BATCHES, WITH_BATCHES));

    public static final SavedDataType<Workshops> TYPE = new SavedDataType<>(
            PrincipiaMagica.loc("workshops"),
            Workshops::new,
            CODEC,
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE
    );

    private final Map<UUID, Workshop> workshops = new LinkedHashMap<>();

    /**
     * The machine batches, by the position of their machine. One batch per machine: a machine takes a batch only when it is free.
     */
    private final Map<GlobalPos, MachineBatch> batches = new LinkedHashMap<>();

    /**
     * The last known craftables of each workshop, see {@link CraftableCache}. Kept so a workshop that is asleep still shows them.
     */
    private final Map<UUID, CraftableCache.Cached> craftables = new LinkedHashMap<>();

    /**
     * What each player missed while logged out, see {@link Digest}. Bounded: at most {@link #MAX_DIGEST_PLAYERS} players are kept.
     */
    private final Map<UUID, Digest> digests = new LinkedHashMap<>();

    /**
     * The delivery records, by id: the items of orders to players, see {@link DeliveryRecord}. Bounded by {@link #MAX_RECORDS}.
     */
    private final Map<UUID, DeliveryRecord> records = new LinkedHashMap<>();

    /**
     * The productions, by the order they make: at most one per order, see {@link Production}. Bounded by {@link #MAX_PRODUCTIONS}.
     */
    private final Map<UUID, Production> productions = new LinkedHashMap<>();

    /**
     * The crafting claims of each workshop, keyed by workshop id then member golem id.
     */
    private final Map<UUID, Map<UUID, CraftClaim>> claims = new LinkedHashMap<>();

    /**
     * Where each member golem was last seen loaded, keyed by workshop id then member golem id.
     */
    private final Map<UUID, Map<UUID, BlockPos>> spots = new LinkedHashMap<>();

    /**
     * Revision counters per workshop, bumped whenever its links or members change. Not saved.
     */
    private final Map<UUID, Long> revisions = new LinkedHashMap<>();

    /**
     * Tokens of broken order boards whose saved links have already been restored, preventing duplicated items from cloning links.
     * Kept in insertion order so eviction drops the oldest token first.
     */
    private final Set<UUID> usedBoardTokens = new LinkedHashSet<>();

    /**
     * Legacy {@link SharedStorages} UUIDs that have already been migrated onto a workshop, so intentionally cleared links or members are never refilled.
     */
    private final Set<UUID> migratedStorages = new LinkedHashSet<>();

    /**
     * The linked parts of all workshops, by the dimension of their board and their position. Rebuilt on every change of a workshop, so
     * {@link #isLinkedPart} is a set lookup: it is asked for every container a golem looks at.
     */
    private final Set<GlobalPos> linkedParts = new HashSet<>();

    /** Counts for the tests, see {@link #notifications} and {@link #partIndexRebuilds}. Not saved. */
    private int notifications;
    private int partIndexRebuilds;

    /**
     * @return the workshops of the server, created empty if the server has none yet
     */
    public static Workshops of(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /**
     * @return a copy of all workshops, in the order they were created
     */
    public List<Workshop> all() {
        return List.copyOf(this.workshops.values());
    }

    public Optional<Workshop> get(UUID id) {
        return Optional.ofNullable(this.workshops.get(id));
    }

    /**
     * @return whether a workshop links a part at the position in the dimension: a machine or a shelf, whatever block is there now. Never loads a
     * chunk, and never reads the block.
     */
    public boolean isLinkedPart(ResourceKey<Level> dimension, BlockPos pos) {
        return this.linkedParts.contains(GlobalPos.of(dimension, pos));
    }

    /**
     * @return the workshop whose board is at the position, if one is
     */
    public Optional<Workshop> byBoard(GlobalPos board) {
        return this.workshops.values().stream().filter(workshop -> workshop.board().equals(Optional.of(board))).findFirst();
    }

    /**
     * @return the workshop that uses the shared storage, if one does (legacy saves only)
     */
    public Optional<Workshop> byStorage(UUID storage) {
        return this.workshops.values().stream().filter(workshop -> workshop.storage().equals(Optional.of(storage))).findFirst();
    }

    /**
     * @return the container links owned by the workshop, empty if no workshop has this id
     */
    public List<ContainerLink> links(UUID workshop) {
        Workshop found = this.workshops.get(workshop);
        return found == null ? List.of() : found.links();
    }

    /**
     * Sets the container links owned by the workshop. Does nothing if no workshop has this id.
     */
    public void setLinks(UUID workshop, List<ContainerLink> links) {
        Workshop found = this.workshops.get(workshop);
        if (found != null && !found.links().equals(List.copyOf(links))) {
            this.put(found.withLinks(links));
        }
    }

    /**
     * @return the member golem ids of the workshop, empty if no workshop has this id
     */
    public List<UUID> members(UUID workshop) {
        Workshop found = this.workshops.get(workshop);
        return found == null ? List.of() : found.members();
    }

    /**
     * Adds a crafting golem to the workshop's members if not already listed.
     */
    public void addMember(UUID workshop, UUID golem) {
        Workshop found = this.workshops.get(workshop);
        if (found != null && !found.members().contains(golem) && found.members().size() < Workshop.MAX_MEMBERS) {
            List<UUID> updated = new ArrayList<>(found.members());
            updated.add(golem);
            this.put(found.withMembers(updated));
        }
    }

    /**
     * Removes a crafting golem from the workshop's members, releasing its claim and last-seen spot.
     *
     * @return whether the golem was a member
     */
    public boolean removeMember(UUID workshop, UUID golem) {
        Workshop found = this.workshops.get(workshop);
        if (found == null || !found.members().contains(golem)) {
            return false;
        }

        List<UUID> updated = found.members().stream().filter(id -> !id.equals(golem)).toList();
        this.clearClaim(workshop, golem);
        Map<UUID, BlockPos> workshopSpots = this.spots.get(workshop);
        if (workshopSpots != null && workshopSpots.remove(golem) != null) {
            if (workshopSpots.isEmpty()) {
                this.spots.remove(workshop);
            }
            this.setDirty();
        }
        this.put(found.withMembers(updated));
        return true;
    }

    /**
     * Replaces a member id in the workshop, moving its claim and last-seen spot to the new id.
     */
    public void replaceMember(UUID workshop, UUID oldMember, UUID newMember) {
        Workshop found = this.workshops.get(workshop);
        if (found == null) {
            return;
        }

        List<UUID> updated = new ArrayList<>(found.members());
        updated.remove(oldMember);
        if (!updated.contains(newMember) && updated.size() < Workshop.MAX_MEMBERS) {
            updated.add(newMember);
        }
        Map<UUID, CraftClaim> workshopClaims = this.claims.get(workshop);
        if (workshopClaims != null) {
            CraftClaim moved = workshopClaims.remove(oldMember);
            if (moved != null) {
                workshopClaims.put(newMember, moved);
                this.setDirty();
            }
        }
        Map<UUID, BlockPos> workshopSpots = this.spots.get(workshop);
        if (workshopSpots != null) {
            BlockPos moved = workshopSpots.remove(oldMember);
            if (moved != null) {
                workshopSpots.put(newMember, moved);
                this.setDirty();
            }
        }
        this.put(found.withMembers(updated));
    }

    /**
     * @return a counter that changes whenever the workshop's links or members change
     */
    public long revision(UUID workshop) {
        return this.revisions.getOrDefault(workshop, 0L);
    }

    /**
     * @return the crafting claims of the workshop, keyed by member golem id
     */
    public Map<UUID, CraftClaim> claims(UUID workshop) {
        Map<UUID, CraftClaim> found = this.claims.get(workshop);
        return found == null ? Map.of() : Map.copyOf(found);
    }

    /**
     * Sets a member golem's crafting claim in the workshop. Does nothing if the golem is not a member.
     */
    public void setClaim(UUID workshop, UUID member, CraftClaim claim) {
        Workshop found = this.workshops.get(workshop);
        if (found == null || !found.members().contains(member)) {
            return;
        }

        Map<UUID, CraftClaim> workshopClaims = this.claims.computeIfAbsent(workshop, ignored -> new LinkedHashMap<>());
        CraftClaim existing = workshopClaims.get(member);
        if (!sameClaim(claim, existing)) {
            workshopClaims.put(member, claim);
            this.setDirty();
        }
    }

    /**
     * Clears a member golem's crafting claim in the workshop.
     */
    public void clearClaim(UUID workshop, UUID member) {
        Map<UUID, CraftClaim> workshopClaims = this.claims.get(workshop);
        if (workshopClaims != null && workshopClaims.remove(member) != null) {
            if (workshopClaims.isEmpty()) {
                this.claims.remove(workshop);
            }
            this.setDirty();
        }
    }

    private static boolean sameClaim(CraftClaim claim, CraftClaim other) {
        return other != null && claim.purpose().equals(other.purpose()) && claim.remaining() == other.remaining()
                && ItemStack.isSameItemSameComponents(claim.result(), other.result());
    }

    /**
     * Records where a member golem was last seen loaded, kept to chunk granularity for sleeping-workshop checks.
     */
    public void seen(UUID workshop, UUID golem, BlockPos pos) {
        Workshop found = this.workshops.get(workshop);
        if (found == null || !found.members().contains(golem)) {
            return;
        }

        Map<UUID, BlockPos> workshopSpots = this.spots.computeIfAbsent(workshop, ignored -> new LinkedHashMap<>());
        BlockPos previous = workshopSpots.put(golem, pos.immutable());
        if (previous == null || previous.getX() >> 4 != pos.getX() >> 4 || previous.getZ() >> 4 != pos.getZ() >> 4) {
            this.setDirty();
        }
    }

    /**
     * @return where a member golem was last seen loaded in this workshop, if recorded
     */
    public Optional<BlockPos> lastSeen(UUID workshop, UUID golem) {
        Map<UUID, BlockPos> workshopSpots = this.spots.get(workshop);
        return workshopSpots == null ? Optional.empty() : Optional.ofNullable(workshopSpots.get(golem));
    }

    /**
     * Claims a broken board's restore token so a duplicated item cannot restore its links twice.
     *
     * @return true if the token had not been used yet and is now recorded as used
     */
    public boolean claimBoardToken(UUID token) {
        if (!this.usedBoardTokens.add(token)) {
            return false;
        }
        while (this.usedBoardTokens.size() > MAX_BOARD_TOKENS) {
            var it = this.usedBoardTokens.iterator();
            it.next();
            it.remove();
        }
        this.setDirty();
        return true;
    }

    /**
     * Migrates workshops saved before PRINCIPIA-80: copies container links and crafting members from their legacy {@link SharedStorages} entry
     * into the workshop itself. Runs at most once per legacy storage UUID so intentionally cleared links or members are never refilled.
     * Leaves the legacy {@code storage} UUID intact so unloaded crafting golems still find their workshop when they load.
     */
    public void migrateLegacyStorages(ServerLevel level) {
        for (Workshop workshop : this.all()) {
            workshop.storage().ifPresent(legacy -> this.migrateLegacyStorage(level, legacy));
        }
    }

    /**
     * Migrates any workshop linked to the given legacy {@link SharedStorages} UUID, at most once per UUID so intentionally cleared links or members
     * are never refilled. Safe to call when a legacy crafting golem loads after server startup.
     */
    public void migrateLegacyStorage(ServerLevel level, UUID legacy) {
        if (this.migratedStorages.contains(legacy)) {
            return;
        }
        Optional<Workshop> found = this.byStorage(legacy);
        if (found.isEmpty()) {
            return;
        }
        Workshop workshop = found.get();
        SharedStorages shared = SharedStorages.of(level);
        if (!shared.contains(legacy)) {
            this.markStorageMigrated(legacy);
            return;
        }
        Workshop updated = workshop;
        if (updated.links().isEmpty()) {
            List<ContainerLink> links = shared.links(legacy).map(GroupKind.CRAFTING::upgrade).orElse(List.of());
            updated = updated.withLinks(links);
        }
        if (updated.members().isEmpty()) {
            List<UUID> members = shared.members(legacy);
            if (!members.isEmpty()) {
                updated = updated.withMembers(members.subList(0, Math.min(Workshop.MAX_MEMBERS, members.size())));
            }
        }
        this.markStorageMigrated(legacy);
        if (!updated.equals(workshop)) {
            this.put(updated);
        }
    }

    private void markStorageMigrated(UUID legacy) {
        if (this.migratedStorages.add(legacy)) {
            while (this.migratedStorages.size() > MAX_WORKSHOPS) {
                var it = this.migratedStorages.iterator();
                it.next();
                it.remove();
            }
            this.setDirty();
        }
    }

    /**
     * @return the batch running in the machine at the position, if one is
     */
    public Optional<MachineBatch> batchAt(GlobalPos machine) {
        return Optional.ofNullable(this.batches.get(machine));
    }

    /**
     * @return the batches of the workshop, in the order they started
     */
    public List<MachineBatch> batchesOf(UUID workshop) {
        return this.batches.values().stream().filter(batch -> batch.workshop().equals(workshop)).toList();
    }

    /**
     * @return a copy of all batches of the server, in the order they started
     */
    public List<MachineBatch> allBatches() {
        return List.copyOf(this.batches.values());
    }

    /**
     * Stores the workshop under its id, replacing the one it had. Only marks the data dirty when the workshop changed.
     */
    public void put(Workshop workshop) {
        Workshop previous = this.workshops.put(workshop.id(), workshop);
        if (!workshop.equals(previous)) {
            if (previous != null) {
                this.queueFinished(previous, workshop);
            }
            // The index of parts only depends on the parts and the board's dimension: a delivery or an order does not rebuild it
            if (previous == null || !previous.parts().equals(workshop.parts()) || !previous.board().equals(workshop.board())) {
                this.rebuildLinkedParts();
                // A new workshop, or one whose parts or board moved, is counted again so its craftables are kept, see CraftableKeeper
                CraftableKeeper.changed(workshop.id());
            }
            if (previous == null || !previous.links().equals(workshop.links()) || !previous.members().equals(workshop.members())) {
                this.revisions.merge(workshop.id(), 1L, Long::sum);
            }
            if (previous != null && !previous.members().equals(workshop.members())) {
                WorkshopRecipes.invalidatePool(workshop.id());
            }
            this.setDirty();
            this.notifyWorkshop(workshop.id());
        }
    }

    /**
     * An order that became finished, queued for its placer to be told, see {@link OrderMessages}. Transient: a load does not queue, so an order finished
     * before a restart is not told again.
     *
     * @param workshop the workshop
     * @param order    the order, as it finished
     */
    public record Finished(UUID workshop, Order order) {
    }

    /**
     * The most finished orders kept waiting to be told. Bounds the queue; the oldest is dropped first.
     */
    public static final int MAX_PENDING_FINISHED = 256;

    private final List<Finished> finishedOrders = new ArrayList<>();

    /**
     * Queues the orders of the workshop that are finished now but were not finished before the change. Placed by nobody, an order is not queued.
     */
    private void queueFinished(Workshop previous, Workshop workshop) {
        Set<UUID> before = previous.finished().stream().map(Order::id).collect(Collectors.toUnmodifiableSet());
        for (Order order : workshop.finished()) {
            if (before.contains(order.id()) || order.placedBy().isEmpty()) {
                continue;
            }

            if (this.finishedOrders.size() >= MAX_PENDING_FINISHED) {
                this.finishedOrders.removeFirst();
            }
            this.finishedOrders.add(new Finished(workshop.id(), order));
        }
    }

    /**
     * @return the orders that finished since the last call, in the order they finished, and forgets them: each is handed out once
     */
    public List<Finished> drainFinished() {
        List<Finished> drained = List.copyOf(this.finishedOrders);
        this.finishedOrders.clear();
        return drained;
    }

    /**
     * Any change of the workshop (orders, settings, links, deliveries) can make a place possible: the golems look again, and the open boards show it
     * on their next build. Counted, so the tests can tell how often a change woke the workshop.
     */
    private void notifyWorkshop(UUID workshop) {
        this.notifications++;
        RunChooser.wakeWorkshop(workshop);
    }

    /**
     * Wakes the golems of the workshop without a change of its data: a machine of the workshop gave out new results, so a golem may collect them, see
     * {@link MachineBatches}.
     */
    public void wake(UUID workshop) {
        this.notifyWorkshop(workshop);
    }

    /**
     * @return how many times the workshops were woken or their boards refreshed, for the tests: a tick of a batch must not count
     */
    public int notifications() {
        return this.notifications;
    }

    /**
     * @return how many times the index of linked parts was rebuilt, for the tests: a delivery must not count
     */
    public int partIndexRebuilds() {
        return this.partIndexRebuilds;
    }

    /**
     * Applies an edit to the workshop with the id. Does nothing if no workshop has the id, so an edit never creates one.
     */
    public void update(UUID id, UnaryOperator<Workshop> operator) {
        Workshop current = this.workshops.get(id);
        if (current != null) {
            this.put(operator.apply(current));
        }
    }

    /**
     * @return the last known craftables of the workshop, if it has ever been counted while loaded
     */
    public Optional<CraftableCache.Cached> cached(UUID workshop) {
        return Optional.ofNullable(this.craftables.get(workshop));
    }

    /**
     * Keeps the craftables of a loaded workshop as they were counted at the game time, see {@link CraftableCache}. Nothing is written when the list is
     * the same as the kept one: the time and the save stay as they are. The time is the game time of the change. Does nothing for a workshop that is gone.
     */
    public void cacheCraftables(UUID workshop, long asOf, List<CraftableCache.Entry> entries) {
        if (!this.workshops.containsKey(workshop)) {
            return;
        }

        CraftableCache.Cached previous = this.craftables.get(workshop);
        if (previous != null && previous.entries().equals(List.copyOf(entries))) {
            return;
        }

        this.craftables.put(workshop, new CraftableCache.Cached(asOf, entries));
        this.setDirty();
    }

    /**
     * What a player missed while logged out: the orders of theirs that finished and that got stuck, summed, see {@link OrderMessages}. Counts are capped,
     * so a digest stays a number and not a log.
     *
     * @param done  how many of the player's orders finished
     * @param stuck    how many of the player's orders got stuck, each once per state
     * @param pickup   how many of the player's records wait at an order board for pickup
     * @param gaveUp   how many of the player's promised orders a golem did not bring, so their items went to the pickup chest or wait at a board
     * @param chest    the pickup chest the items of a give-up went to, the last one known; empty if none did
     * @param interrupted the orders stopped by a machine's time limit, each with what the notice names; at most {@link OrderMessages#MAX_INTERRUPTIONS}
     */
    public record Digest(int done, int stuck, int pickup, int gaveUp, Optional<BlockPos> chest,
                         List<OrderMessages.Interruption> interrupted) {
        public Digest(int done, int stuck, int pickup, int gaveUp, Optional<BlockPos> chest) {
            this(done, stuck, pickup, gaveUp, chest, List.of());
        }

        public static final Codec<Digest> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(0, OrderMessages.MAX_COUNT).fieldOf("done").forGetter(Digest::done),
                Codec.intRange(0, OrderMessages.MAX_COUNT).fieldOf("stuck").forGetter(Digest::stuck),
                Codec.intRange(0, OrderMessages.MAX_COUNT).optionalFieldOf("pickup", 0).forGetter(Digest::pickup),
                Codec.intRange(0, OrderMessages.MAX_COUNT).optionalFieldOf("gaveUp", 0).forGetter(Digest::gaveUp),
                BlockPos.CODEC.optionalFieldOf("chest").forGetter(Digest::chest),
                Codec.list(OrderMessages.Interruption.CODEC).optionalFieldOf("interrupted", List.of()).forGetter(Digest::interrupted)
        ).apply(instance, Digest::new));

        /**
         * @return the digest with the counts added, each capped at {@link OrderMessages#MAX_COUNT}; a chest given replaces the last one, and none keeps it
         */
        public Digest plus(int moreDone, int moreStuck, int morePickup, int moreGaveUp, Optional<BlockPos> newChest) {
            return new Digest(Math.min(OrderMessages.MAX_COUNT, this.done + moreDone), Math.min(OrderMessages.MAX_COUNT, this.stuck + moreStuck),
                    Math.min(OrderMessages.MAX_COUNT, this.pickup + morePickup), Math.min(OrderMessages.MAX_COUNT, this.gaveUp + moreGaveUp),
                    newChest.or(() -> this.chest), this.interrupted);
        }

        /**
         * @return the digest with one more interruption notice, dropping the oldest when the list is full
         */
        public Digest plusInterruption(OrderMessages.Interruption interruption) {
            List<OrderMessages.Interruption> notices = new ArrayList<>(this.interrupted);
            notices.add(interruption);
            while (notices.size() > OrderMessages.MAX_INTERRUPTIONS) {
                notices.removeFirst();
            }
            return new Digest(this.done, this.stuck, this.pickup, this.gaveUp, this.chest, List.copyOf(notices));
        }
    }

    /**
     * Adds an interruption notice to a player's digest, so the player gets the same notice on login.
     */
    public void addInterruption(UUID player, OrderMessages.Interruption interruption) {
        Digest previous = this.digests.get(player);
        if (previous == null && this.digests.size() >= MAX_DIGEST_PLAYERS) {
            this.digests.remove(this.digests.keySet().iterator().next());
        }

        this.digests.put(player, (previous == null ? new Digest(0, 0, 0, 0, Optional.empty()) : previous).plusInterruption(interruption));
        this.setDirty();
    }

    /**
     * Adds to a player's digest, for an event the player did not see. When the store is full, the oldest digest is dropped for a new player, so the
     * newest player always gets one.
     */
    public void addDigest(UUID player, int done, int stuck) {
        this.addDigest(player, done, stuck, 0);
    }

    /**
     * Adds to a player's digest, with the records that wait for the player to pick them up, see {@link Digest#pickup}.
     */
    public void addDigest(UUID player, int done, int stuck, int pickup) {
        this.addDigest(player, done, stuck, pickup, 0, Optional.empty());
    }

    /**
     * Adds to a player's digest, with the give-ups of their promised orders and the pickup chest their items went to, see {@link Digest#gaveUp}.
     */
    public void addDigest(UUID player, int done, int stuck, int pickup, int gaveUp, Optional<BlockPos> chest) {
        Digest previous = this.digests.get(player);
        if (previous == null && this.digests.size() >= MAX_DIGEST_PLAYERS) {
            this.digests.remove(this.digests.keySet().iterator().next());
        }

        this.digests.put(player, (previous == null ? new Digest(0, 0, 0, 0, Optional.empty()) : previous).plus(done, stuck, pickup, gaveUp, chest));
        this.setDirty();
    }

    /**
     * Takes the player's digest out, so it is told once. Empty if nothing was missed.
     */
    public Optional<Digest> takeDigest(UUID player) {
        Digest digest = this.digests.remove(player);
        if (digest != null) {
            this.setDirty();
        }
        return Optional.ofNullable(digest);
    }

    /**
     * Stores the batch at its machine's position, replacing the batch there, and saves it. The workshop is woken and its boards refreshed only when the
     * batch's claim changed, since that decides what a golem may do and what an order shows. A tick of progress is saved without either.
     */
    public void putBatch(MachineBatch batch) {
        MachineBatch previous = this.batches.put(batch.machine(), batch);
        if (batch.equals(previous)) {
            return;
        }

        this.setDirty();
        if (previous == null || previous.claim() != batch.claim()) {
            this.notifyWorkshop(batch.workshop());
        }
    }

    /**
     * Removes the batch at the machine's position. Does nothing if none runs there.
     */
    public void removeBatch(GlobalPos machine) {
        MachineBatch removed = this.batches.remove(machine);
        if (removed != null) {
            this.setDirty();
            this.notifyWorkshop(removed.workshop());
        }
    }

    /**
     * Removes the workshop. Its orders go with it; the caller ends the golems' runs for them first. Its machine batches go with it too: the caller
     * takes out what the machines still give back first, see {@link MachineBatches}.
     */
    public void remove(UUID id) {
        if (this.workshops.remove(id) != null) {
            this.craftables.remove(id);
            this.claims.remove(id);
            this.spots.remove(id);
            this.revisions.remove(id);
            this.batches.values().removeIf(batch -> batch.workshop().equals(id));
            this.rebuildLinkedParts();
            WorkshopRecipes.invalidate(id);
            RunChooser.forgetWorkshop(id);
            this.setDirty();
        }
    }

    /**
     * Rebuilds the index of linked parts from the workshops: a part is keyed by the dimension of its workshop's board.
     */
    private void rebuildLinkedParts() {
        this.partIndexRebuilds++;
        this.linkedParts.clear();
        for (Workshop workshop : this.workshops.values()) {
            if (workshop.board().isEmpty()) {
                continue;
            }

            ResourceKey<Level> dimension = workshop.board().get().dimension();
            for (WorkshopPart part : workshop.parts()) {
                this.linkedParts.add(GlobalPos.of(dimension, part.pos()));
            }
        }
    }

    private List<MachineBatch> batchList() {
        return List.copyOf(this.batches.values());
    }

    private static Workshops fromList(List<Workshop> list) {
        return fromSaved(list, List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
    }

    private static Workshops fromSaved(List<Workshop> list, List<MachineBatch> savedBatches, List<SavedCache> savedCaches,
                                       List<SavedDigest> savedDigests, List<DeliveryRecord> savedRecords, List<Production> savedProductions,
                                       List<SavedClaim> savedClaims, List<SavedSpot> savedSpots, List<UUID> savedTokens,
                                       List<UUID> savedMigratedStorages) {

        Workshops data = new Workshops();
        for (DeliveryRecord record : savedRecords) {
            if (data.records.size() < MAX_RECORDS) {
                data.records.putIfAbsent(record.id(), record);
            }
        }
        for (Workshop workshop : list) {
            data.workshops.putIfAbsent(workshop.id(), workshop);
        }
        for (Production production : savedProductions) {
            // A production of a workshop that is not in the save has no storage to collect from, so it is dropped with it
            if (data.productions.size() < MAX_PRODUCTIONS && data.workshops.containsKey(production.workshop())) {
                data.productions.putIfAbsent(production.order(), production);
            }
        }
        // A stock order whose production did not load has nothing left to do
        data.workshops.replaceAll((id, workshop) -> workshop.stock().map(stock -> data.productions.containsKey(stock.order().id())).orElse(true)
                ? workshop : workshop.withStock(Optional.empty()));
        for (MachineBatch batch : savedBatches) {
            data.batches.putIfAbsent(batch.machine(), batch);
        }
        for (SavedCache saved : savedCaches) {
            // A craftable list of a workshop that is not in the save is dropped with it
            if (data.workshops.containsKey(saved.workshop())) {
                data.craftables.putIfAbsent(saved.workshop(), saved.cached());
            }
        }
        for (SavedDigest saved : savedDigests) {
            if (data.digests.size() < MAX_DIGEST_PLAYERS) {
                data.digests.putIfAbsent(saved.player(), saved.digest());
            }
        }
        for (SavedClaim saved : savedClaims) {
            Workshop workshop = data.workshops.get(saved.workshop());
            if (workshop != null && workshop.members().contains(saved.member())) {
                data.claims.computeIfAbsent(saved.workshop(), ignored -> new LinkedHashMap<>()).put(saved.member(), saved.claim());
            }
        }
        for (SavedSpot saved : savedSpots) {
            Workshop workshop = data.workshops.get(saved.workshop());
            if (workshop != null && workshop.members().contains(saved.member())) {
                data.spots.computeIfAbsent(saved.workshop(), ignored -> new LinkedHashMap<>()).put(saved.member(), saved.pos());
            }
        }
        for (UUID token : savedTokens) {
            if (data.usedBoardTokens.size() < MAX_BOARD_TOKENS) {
                data.usedBoardTokens.add(token);
            }
        }
        for (UUID legacy : savedMigratedStorages) {
            if (data.migratedStorages.size() < MAX_WORKSHOPS) {
                data.migratedStorages.add(legacy);
            }
        }
        data.rebuildLinkedParts();
        return data;
    }

    private List<SavedClaim> claimList() {
        List<SavedClaim> list = new ArrayList<>();
        this.claims.forEach((workshop, map) -> map.forEach((member, claim) -> list.add(new SavedClaim(workshop, member, claim))));
        return list;
    }

    private List<SavedSpot> spotList() {
        List<SavedSpot> list = new ArrayList<>();
        this.spots.forEach((workshop, map) -> map.forEach((member, pos) -> list.add(new SavedSpot(workshop, member, pos))));
        return list;
    }

    private List<UUID> usedTokenList() {
        return List.copyOf(this.usedBoardTokens);
    }

    private List<UUID> migratedStorageList() {
        return List.copyOf(this.migratedStorages);
    }

    private List<SavedCache> cacheList() {
        return this.craftables.entrySet().stream().map(entry -> new SavedCache(entry.getKey(), entry.getValue())).toList();
    }

    private List<SavedDigest> digestList() {
        return this.digests.entrySet().stream().map(entry -> new SavedDigest(entry.getKey(), entry.getValue())).toList();
    }

    private List<DeliveryRecord> recordList() {
        return List.copyOf(this.records.values());
    }

    private List<Production> productionList() {
        return List.copyOf(this.productions.values());
    }

    /**
     * @return a copy of the productions of the server, in the order they were started
     */
    public List<Production> productions() {
        return List.copyOf(this.productions.values());
    }

    /**
     * @return the production that makes the order's items, if one is kept
     */
    public Optional<Production> production(UUID order) {
        return Optional.ofNullable(this.productions.get(order));
    }

    /**
     * @return whether one more production fits in the save, see {@link #MAX_PRODUCTIONS}
     */
    public boolean hasRoomForProduction() {
        return this.productions.size() < MAX_PRODUCTIONS;
    }

    private int productionRevision;

    /**
     * @return a number that rises with every change of a production, for those that keep what they read from the productions
     */
    int productionRevision() {
        return this.productionRevision;
    }

    /**
     * Stores the production under its order, replacing the one the order had, and saves it. Only marks the data dirty when the production changed.
     */
    public void putProduction(Production production) {
        if (!production.equals(this.productions.get(production.order()))) {
            this.productions.put(production.order(), production);
            this.productionRevision++;
            this.setDirty();
        }
    }

    /**
     * Removes the production of the order. Does nothing if the order has none.
     */
    public void removeProduction(UUID order) {
        if (this.productions.remove(order) != null) {
            this.productionRevision++;
            this.setDirty();
        }
    }

    /**
     * @return a copy of the delivery records of the server, in the order they were started
     */
    public List<DeliveryRecord> records() {
        return List.copyOf(this.records.values());
    }

    /**
     * @return the delivery record with the id, if it is still kept
     */
    public Optional<DeliveryRecord> record(UUID id) {
        return Optional.ofNullable(this.records.get(id));
    }

    /**
     * @return a delivery record of the player in the workshop, if one is kept: a record collects for one order, or waits for pickup
     */
    public Optional<DeliveryRecord> recordOf(UUID workshop, UUID player) {
        return this.records.values().stream().filter(record -> record.workshop().equals(workshop) && record.player().equals(player)).findFirst();
    }

    /**
     * @return the delivery record that collects the items of the order, if one is kept
     */
    public Optional<DeliveryRecord> collectingOf(UUID order) {
        return this.records.values().stream().filter(record -> record.order().equals(Optional.of(order))).findFirst();
    }

    /**
     * @return the complete record of the player in the workshop that waits for pickup, if one is kept: complete orders of the player join it
     */
    public Optional<DeliveryRecord> waitingOf(UUID workshop, UUID player) {
        return this.records.values().stream().filter(record -> record.workshop().equals(workshop) && record.player().equals(player)
                && record.stage() == DeliveryRecord.Stage.WAITING_PICKUP).findFirst();
    }

    /**
     * @return whether one more delivery record fits in the save, see {@link #MAX_RECORDS}
     */
    public boolean hasRoomForRecord() {
        return this.records.size() < MAX_RECORDS;
    }

    /**
     * Stores the delivery record under its id, replacing the one it had, and saves it.
     */
    public void putRecord(DeliveryRecord record) {
        if (!record.equals(this.records.get(record.id()))) {
            this.records.put(record.id(), record);
            this.setDirty();
        }
    }

    /**
     * Removes the delivery record. Does nothing if none has the id. A record leaves only when it is empty, see {@link DeliveryRecords}.
     */
    public void removeRecord(UUID id) {
        if (this.records.remove(id) != null) {
            this.setDirty();
        }
    }

    private static List<Workshop> toList(Workshops data) {
        return List.copyOf(data.workshops.values());
    }
}
