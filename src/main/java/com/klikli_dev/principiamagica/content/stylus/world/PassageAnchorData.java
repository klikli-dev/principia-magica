// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.world;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessagePassageAnchorDelta;
import com.klikli_dev.principiamagica.network.messages.MessageSyncPassageAnchors;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-level saved data of the placed Travel Anchors, their custom names, icons and colours. Every placement, removal
 * and edit through any means is reflected here, and clients receive the full list for their dimension on join, respawn
 * and dimension change, followed by deltas for later changes. This keeps unloaded anchors selectable in the Passage HUD.
 */
public class PassageAnchorData extends SavedData {

    public record AnchorEntry(BlockPos pos, String name, String icon, int color) {
        public static final Codec<AnchorEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(AnchorEntry::pos),
                Codec.STRING.optionalFieldOf("name", "").forGetter(AnchorEntry::name),
                Codec.STRING.optionalFieldOf("icon", PassageAnchorIcon.DEFAULT_ID).forGetter(AnchorEntry::icon),
                Codec.INT.optionalFieldOf("color", PassageAnchorColor.DEFAULT).forGetter(AnchorEntry::color)
        ).apply(instance, AnchorEntry::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, AnchorEntry> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, AnchorEntry::pos,
                ByteBufCodecs.stringUtf8(PassageAnchors.MAX_NAME_LENGTH), AnchorEntry::name,
                ByteBufCodecs.stringUtf8(PassageAnchorIcon.MAX_ID_LENGTH), AnchorEntry::icon,
                ByteBufCodecs.INT, AnchorEntry::color,
                AnchorEntry::new
        );

        public AnchorEntry(BlockPos pos, String name) {
            this(pos, name, PassageAnchorIcon.DEFAULT_ID, PassageAnchorColor.DEFAULT);
        }

        public AnchorEntry(BlockPos pos, String name, String icon) {
            this(pos, name, icon, PassageAnchorColor.DEFAULT);
        }

        public AnchorEntry {
            pos = pos.immutable();
            name = PassageAnchors.sanitizeName(name);
            icon = PassageAnchorIcon.normalizeId(icon);
            color = PassageAnchorColor.normalize(color);
        }
    }

    public static final Codec<PassageAnchorData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            AnchorEntry.CODEC.listOf().optionalFieldOf("anchors", List.of()).forGetter(PassageAnchorData::toList)
    ).apply(instance, PassageAnchorData::fromList));

    public static final SavedDataType<PassageAnchorData> TYPE = new SavedDataType<>(
            PrincipiaMagica.loc("passage_anchors"),
            PassageAnchorData::new,
            CODEC,
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE
    );

    /**
     * Tracks which dimension's full anchor list each client has received, so deltas are only sent after that full sync.
     */
    private static final Map<UUID, ResourceKey<Level>> SYNCED = new ConcurrentHashMap<>();

    private final Map<BlockPos, AnchorEntry> anchors = new LinkedHashMap<>();

    public static PassageAnchorData of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    private List<AnchorEntry> toList() {
        return new ArrayList<>(this.anchors.values());
    }

    private static PassageAnchorData fromList(List<AnchorEntry> list) {
        PassageAnchorData data = new PassageAnchorData();
        for (AnchorEntry entry : list) {
            data.anchors.put(entry.pos(), entry);
        }
        return data;
    }

    public List<AnchorEntry> entries() {
        return this.toList();
    }

    public boolean isAnchor(BlockPos pos) {
        return this.anchors.containsKey(pos);
    }

    /**
     * @return the custom name of the anchor, or null when it is unnamed (or not registered).
     */
    public @Nullable String customName(BlockPos pos) {
        AnchorEntry entry = this.anchors.get(pos);
        return entry == null || entry.name().isBlank() ? null : entry.name();
    }

    /**
     * @return the icon id of the anchor, or {@link PassageAnchorIcon#DEFAULT_ID} when unset or not registered.
     */
    public String icon(BlockPos pos) {
        AnchorEntry entry = this.anchors.get(pos);
        return entry == null ? PassageAnchorIcon.DEFAULT_ID : entry.icon();
    }

    /**
     * @return the 24-bit RGB colour of the anchor, or {@link PassageAnchorColor#DEFAULT} when unset or not registered.
     */
    public int color(BlockPos pos) {
        AnchorEntry entry = this.anchors.get(pos);
        return entry == null ? PassageAnchorColor.DEFAULT : entry.color();
    }

    public void addAnchor(ServerLevel level, BlockPos pos, String name) {
        this.addAnchor(level, pos, name, PassageAnchorIcon.DEFAULT_ID, PassageAnchorColor.DEFAULT);
    }

    public void addAnchor(ServerLevel level, BlockPos pos, String name, String icon) {
        this.addAnchor(level, pos, name, icon, PassageAnchorColor.DEFAULT);
    }

    public void addAnchor(ServerLevel level, BlockPos pos, String name, String icon, int color) {
        AnchorEntry entry = new AnchorEntry(pos, name, icon, color);
        AnchorEntry previous = this.anchors.get(entry.pos());
        if (previous != null) {
            if (!previous.name().equals(entry.name())
                    || !previous.icon().equals(entry.icon())
                    || previous.color() != entry.color()) {
                this.updateAnchor(level, entry.pos(), entry.name(), entry.icon(), entry.color());
            }
            return;
        }
        this.anchors.put(entry.pos(), entry);
        this.setDirty();
        broadcastDelta(level, MessagePassageAnchorDelta.Op.ADD, entry);
    }

    public void removeAnchor(ServerLevel level, BlockPos pos) {
        AnchorEntry previous = this.anchors.remove(pos);
        if (previous == null) {
            return;
        }
        this.setDirty();
        broadcastDelta(level, MessagePassageAnchorDelta.Op.REMOVE, previous);
    }

    public void renameAnchor(ServerLevel level, BlockPos pos, String name) {
        AnchorEntry previous = this.anchors.get(pos);
        String icon = previous == null ? PassageAnchorIcon.DEFAULT_ID : previous.icon();
        int color = previous == null ? PassageAnchorColor.DEFAULT : previous.color();
        this.updateAnchor(level, pos, name, icon, color);
    }

    public void updateAnchor(ServerLevel level, BlockPos pos, String name, String icon) {
        AnchorEntry previous = this.anchors.get(pos);
        int color = previous == null ? PassageAnchorColor.DEFAULT : previous.color();
        this.updateAnchor(level, pos, name, icon, color);
    }

    public void updateAnchor(ServerLevel level, BlockPos pos, String name, String icon, int color) {
        AnchorEntry updated = new AnchorEntry(pos, name, icon, color);
        AnchorEntry previous = this.anchors.get(updated.pos());
        if (previous == null) {
            this.anchors.put(updated.pos(), updated);
            this.setDirty();
            broadcastDelta(level, MessagePassageAnchorDelta.Op.ADD, updated);
            return;
        }
        if (previous.name().equals(updated.name())
                && previous.icon().equals(updated.icon())
                && previous.color() == updated.color()) {
            return;
        }
        this.anchors.put(updated.pos(), updated);
        this.setDirty();
        broadcastDelta(level, MessagePassageAnchorDelta.Op.RENAME, updated);
    }

    /**
     * Prunes entries whose chunk is loaded but whose block is no longer a Travel Anchor. Covers removals that bypass the
     * block hooks, such as a strict /setblock or a copied region.
     */
    public void reconcile(ServerLevel level) {
        if (this.anchors.isEmpty()) {
            return;
        }
        List<AnchorEntry> stale = new ArrayList<>();
        for (AnchorEntry entry : this.anchors.values()) {
            BlockPos pos = entry.pos();
            if (!level.isLoaded(pos)) {
                continue;
            }
            if (!level.getBlockState(pos).is(BlockRegistry.TRAVEL_ANCHOR.get())) {
                stale.add(entry);
            }
        }
        if (stale.isEmpty()) {
            return;
        }
        for (AnchorEntry entry : stale) {
            this.anchors.remove(entry.pos());
            broadcastDelta(level, MessagePassageAnchorDelta.Op.REMOVE, entry);
        }
        this.setDirty();
    }

    /**
     * Sends the whole anchor list of the player's current dimension. Call on login, respawn and dimension change.
     */
    public static void syncFull(ServerPlayer player, ServerLevel level) {
        PassageAnchorData data = of(level);
        for (MessageSyncPassageAnchors message : MessageSyncPassageAnchors.batches(data.toList())) {
            Networking.sendTo(player, message);
        }
        SYNCED.put(player.getUUID(), level.dimension());
    }

    public static void clearPlayer(UUID playerId) {
        SYNCED.remove(playerId);
    }

    private static void broadcastDelta(ServerLevel level, MessagePassageAnchorDelta.Op op, AnchorEntry entry) {
        if (SYNCED.isEmpty()) {
            return;
        }
        MessagePassageAnchorDelta message = MessagePassageAnchorDelta.of(op, entry);
        for (ServerPlayer player : level.players()) {
            if (level.dimension().equals(SYNCED.get(player.getUUID()))) {
                Networking.sendTo(player, message);
            }
        }
    }
}
