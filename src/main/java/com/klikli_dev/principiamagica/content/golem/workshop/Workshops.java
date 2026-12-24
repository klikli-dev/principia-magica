// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.job.crafting.RunChooser;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardSnapshots;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * The workshops of the server, keyed by workshop id, see {@link Workshop}. Stored once for the whole server, in the overworld's saved data.
 * <p>
 * Kept apart from the shared storages: a storage is deleted with its last golem, but a workshop keeps its board, its orders and its parts
 * until the board itself is broken.
 * <p>
 * Saved as a list of workshops: the map keys are ids, and saved map keys must be strings.
 */
public class Workshops extends SavedData {

    /**
     * The most workshops a save may hold. Bounds the decoded state; a world never gets near it.
     */
    public static final int MAX_WORKSHOPS = 1024;

    public static final Codec<Workshops> CODEC = Workshop.CODEC.listOf()
            .validate(list -> list.size() > MAX_WORKSHOPS ? DataResult.error(() -> "Too many workshops") : DataResult.success(list))
            .xmap(Workshops::fromList, Workshops::toList);

    public static final SavedDataType<Workshops> TYPE = new SavedDataType<>(
            PrincipiaMagica.loc("workshops"),
            Workshops::new,
            CODEC,
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE
    );

    private final Map<UUID, Workshop> workshops = new LinkedHashMap<>();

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
     * @return the workshop whose board is at the position, if one is
     */
    public Optional<Workshop> byBoard(GlobalPos board) {
        return this.workshops.values().stream().filter(workshop -> workshop.board().equals(Optional.of(board))).findFirst();
    }

    /**
     * @return the workshop that uses the shared storage, if one does
     */
    public Optional<Workshop> byStorage(UUID storage) {
        return this.workshops.values().stream().filter(workshop -> workshop.storage().equals(Optional.of(storage))).findFirst();
    }

    /**
     * Stores the workshop under its id, replacing the one it had. Only marks the data dirty when the workshop changed.
     */
    public void put(Workshop workshop) {
        Workshop previous = this.workshops.put(workshop.id(), workshop);
        if (!workshop.equals(previous)) {
            this.setDirty();
            // Any change of the workshop (orders, settings, links, deliveries) can make a place possible: the golems look again
            RunChooser.wakeWorkshop(workshop.id());
            // ... and the open boards show it on their next build
            BoardSnapshots.markChanged(workshop.id());
        }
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
     * Removes the workshop. Its orders go with it; the caller ends the golems' runs for them first.
     */
    public void remove(UUID id) {
        if (this.workshops.remove(id) != null) {
            RunChooser.forgetWorkshop(id);
            this.setDirty();
        }
    }

    private static Workshops fromList(List<Workshop> list) {
        Workshops data = new Workshops();
        for (Workshop workshop : list) {
            data.workshops.putIfAbsent(workshop.id(), workshop);
        }
        return data;
    }

    private static List<Workshop> toList(Workshops data) {
        return List.copyOf(data.workshops.values());
    }
}
