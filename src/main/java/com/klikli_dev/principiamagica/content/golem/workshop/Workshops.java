// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipes;
import com.klikli_dev.principiamagica.content.golem.job.crafting.RunChooser;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardSnapshots;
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
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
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

    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * The batches of a save, each read on its own: a batch that does not load, such as one of an item of a mod that was removed, or one whose recipe
     * no longer checks, is dropped with a log line, and the other batches and the workshops still load.
     */
    private static final Codec<List<MachineBatch>> BATCH_LIST = Codec.of(
            new Encoder<>() {
                @Override
                public <T> DataResult<T> encode(List<MachineBatch> batches, DynamicOps<T> ops, T prefix) {
                    return MachineBatch.CODEC.listOf().encode(batches, ops, prefix);
                }
            },
            new Decoder<>() {
                @Override
                public <T> DataResult<Pair<List<MachineBatch>, T>> decode(DynamicOps<T> ops, T input) {
                    Optional<Consumer<Consumer<T>>> elements = ops.getList(input).result();
                    if (elements.isEmpty()) {
                        return DataResult.error(() -> "Machine batches are not a list");
                    }

                    List<MachineBatch> batches = new ArrayList<>();
                    elements.get().accept(element -> {
                        DataResult<MachineBatch> parsed = MachineBatch.CODEC.parse(ops, element);
                        if (parsed.error().isPresent()) {
                            LOGGER.warn("Dropped a machine batch that does not load: {}", parsed.error().get().message());
                            return;
                        }

                        parsed.result().ifPresent(loaded -> {
                            Optional<MachineRecipes.Problem> problem = MachineRecipes.problem(loaded.recipe());
                            if (problem.isPresent()) {
                                LOGGER.warn("Dropped the machine batch at {}: its recipe is not valid ({})", loaded.machine(), problem.get());
                            } else {
                                batches.add(loaded);
                            }
                        });
                    });
                    return DataResult.success(Pair.of(batches, input));
                }
            });

    private static final Codec<List<Workshop>> WORKSHOP_LIST = Workshop.CODEC.listOf()
            .validate(list -> list.size() > MAX_WORKSHOPS ? DataResult.error(() -> "Too many workshops") : DataResult.success(list));

    /**
     * The form with batches: the workshops and their batches, in one compound.
     */
    private static final Codec<Workshops> WITH_BATCHES = RecordCodecBuilder.create(instance -> instance.group(
            WORKSHOP_LIST.fieldOf("workshops").forGetter(Workshops::toList),
            BATCH_LIST.optionalFieldOf("batches", List.of()).forGetter(Workshops::batchList)
    ).apply(instance, Workshops::fromSaved));

    /**
     * The form without batches: the plain list of workshops, as it was saved before batches existed. Written whenever no batch runs, so a save with no
     * batch is the same as before.
     */
    private static final Codec<Workshops> WITHOUT_BATCHES = WORKSHOP_LIST.xmap(Workshops::fromList, Workshops::toList);

    /**
     * Writes the plain list when no batch runs, and the compound with the batches otherwise. Reads either form.
     */
    private static final Encoder<Workshops> ENCODER = new Encoder<>() {
        @Override
        public <T> DataResult<T> encode(Workshops data, DynamicOps<T> ops, T prefix) {
            return data.batches.isEmpty()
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
     * @return the workshop that uses the shared storage, if one does
     */
    public Optional<Workshop> byStorage(UUID storage) {
        return this.workshops.values().stream().filter(workshop -> workshop.storage().equals(Optional.of(storage))).findFirst();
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
            // The index of parts only depends on the parts and the board's dimension: a delivery or an order does not rebuild it
            if (previous == null || !previous.parts().equals(workshop.parts()) || !previous.board().equals(workshop.board())) {
                this.rebuildLinkedParts();
            }
            this.setDirty();
            this.notifyWorkshop(workshop.id());
        }
    }

    /**
     * Any change of the workshop (orders, settings, links, deliveries) can make a place possible: the golems look again, and the open boards show it
     * on their next build. Counted, so the tests can tell how often a change woke the workshop.
     */
    private void notifyWorkshop(UUID workshop) {
        this.notifications++;
        RunChooser.wakeWorkshop(workshop);
        BoardSnapshots.markChanged(workshop);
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
     * Stores the batch at its machine's position, replacing the batch there, and saves it. The workshop is woken and its boards refreshed only when the
     * batch's state or claim changed, since those decide what a golem may do and what an order shows. A tick of progress is saved without either.
     */
    public void putBatch(MachineBatch batch) {
        MachineBatch previous = this.batches.put(batch.machine(), batch);
        if (batch.equals(previous)) {
            return;
        }

        this.setDirty();
        if (previous == null || previous.state() != batch.state() || previous.claim() != batch.claim()) {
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
            this.batches.values().removeIf(batch -> batch.workshop().equals(id));
            this.rebuildLinkedParts();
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
        return fromSaved(list, List.of());
    }

    private static Workshops fromSaved(List<Workshop> list, List<MachineBatch> savedBatches) {
        Workshops data = new Workshops();
        for (Workshop workshop : list) {
            data.workshops.putIfAbsent(workshop.id(), workshop);
        }
        for (MachineBatch batch : savedBatches) {
            data.batches.putIfAbsent(batch.machine(), batch);
        }
        data.rebuildLinkedParts();
        return data;
    }

    private static List<Workshop> toList(Workshops data) {
        return List.copyOf(data.workshops.values());
    }
}
