// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.scarab;

import com.klikli_dev.principiamagica.registry.AttachmentTypeRegistry;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BrushItem;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.block.BrushableBlock;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Tracks archaeological structure sites a player has already excavated so the Seeking Scarab
 * skips them and guides the player to fresh ruins.
 */
public record ScarabVisitedSites(Set<SiteKey> sites) {

    public static final ScarabVisitedSites EMPTY = new ScarabVisitedSites(Set.of());

    public static final MapCodec<ScarabVisitedSites> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            SiteKey.CODEC.listOf().optionalFieldOf("sites", List.of()).forGetter(data -> List.copyOf(data.sites()))
    ).apply(instance, sites -> new ScarabVisitedSites(Set.copyOf(sites))));

    public record SiteKey(ResourceKey<Level> dimension, Identifier structureId, long chunkPos) {
        public static final Codec<SiteKey> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(SiteKey::dimension),
                Identifier.CODEC.fieldOf("structure").forGetter(SiteKey::structureId),
                Codec.LONG.fieldOf("chunk_pos").forGetter(SiteKey::chunkPos)
        ).apply(instance, SiteKey::new));
    }

    public boolean isVisited(ResourceKey<Level> dimension, Identifier structureId, ChunkPos startChunk) {
        return this.sites.contains(new SiteKey(dimension, structureId, startChunk.pack()));
    }

    public ScarabVisitedSites withVisited(ResourceKey<Level> dimension, Identifier structureId, ChunkPos startChunk) {
        SiteKey key = new SiteKey(dimension, structureId, startChunk.pack());
        if (this.sites.contains(key)) {
            return this;
        }
        Set<SiteKey> next = new HashSet<>(this.sites);
        next.add(key);
        return new ScarabVisitedSites(Set.copyOf(next));
    }

    public int count() {
        return this.sites.size();
    }

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!(event.getItemStack().getItem() instanceof BrushItem)) {
            return;
        }
        ServerLevel level = player.level();
        BlockPos pos = event.getPos();
        if (level.getBlockState(pos).getBlock() instanceof BrushableBlock) {
            markExcavatedAt(player, level, pos);
        }
    }

    /**
     * Marks any scarab-tracked structure whose bounding box contains (or closely borders) {@code pos}
     * as visited for {@code player}.
     */
    public static void markExcavatedAt(ServerPlayer player, ServerLevel level, BlockPos pos) {
        Registry<Structure> structureRegistry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        StructureManager structureManager = level.structureManager();
        ChunkPos center = ChunkPos.containing(pos);

        ScarabVisitedSites visited = player.getData(AttachmentTypeRegistry.SCARAB_VISITED_SITES.get());
        ScarabVisitedSites updated = visited;

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                ChunkPos chunkPos = new ChunkPos(center.x() + dx, center.z() + dz);
                for (StructureStart start : structureManager.startsForStructure(chunkPos, s -> true)) {
                    if (!start.isValid() || !start.getBoundingBox().inflatedBy(16).isInside(pos)) {
                        continue;
                    }
                    Identifier structureId = structureRegistry.getKey(start.getStructure());
                    if (structureId == null) {
                        continue;
                    }
                    var holderOpt = structureRegistry.get(structureId);
                    if (holderOpt.isEmpty()) {
                        continue;
                    }
                    boolean tracked = false;
                    for (ScarabTarget target : ScarabTarget.values()) {
                        if (holderOpt.get().is(target.tag())) {
                            tracked = true;
                            break;
                        }
                    }
                    if (tracked) {
                        updated = updated.withVisited(level.dimension(), structureId, start.getChunkPos());
                    }
                }
            }
        }

        if (updated != visited) {
            player.setData(AttachmentTypeRegistry.SCARAB_VISITED_SITES.get(), updated);
        }
    }
}
