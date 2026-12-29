// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Optional;
import java.util.UUID;

/**
 * What the crafted items of a run are for: a container whose Clay Seal keeps the item in stock, or an order of a workshop.
 * <p>
 * Saved as a map with the container, and with the order's id for an order. The PRINCIPIA-4 form was the bare position of the container, and it still
 * loads, as a stock purpose.
 */
public sealed interface CraftPurpose permits CraftPurpose.Stock, CraftPurpose.Order, CraftPurpose.ProductionStep, CraftPurpose.Self {

    /**
     * The container the items go to, as its canonical position, see {@link com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems#canonical}.
     * For an order without a delivery target this is the workshop's board: a key for the order's claim, which no container stock is kept in.
     */
    BlockPos container();

    /**
     * Keep the item in stock in the container.
     *
     * @param container the canonical position of the container
     */
    record Stock(BlockPos container) implements CraftPurpose {
    }

    /**
     * Make the item for an order of a workshop. The order's accounting lives in its {@link com.klikli_dev.principiamagica.content.golem.workshop.Order};
     * the purpose only names it.
     *
     * @param order     the id of the order
     * @param container where the items are delivered, see {@link #container()}
     */
    record Order(UUID order, BlockPos container) implements CraftPurpose {
    }

    /**
     * Run crafts of a machine step of an order's production, see {@link com.klikli_dev.principiamagica.content.golem.workshop.production.MachineRun}.
     * Only a machine batch has this purpose, never a golem's run: its results are no claim on the order, as the production counts them itself.
     *
     * @param order     the id of the order whose production it is
     * @param step      the index of the step in the production's plan
     * @param start     the number of the first craft in the batch
     * @param container the workshop's board or the machine, a key only: the items go into the production's silos or to its order
     */
    record ProductionStep(UUID order, int step, int start, BlockPos container) implements CraftPurpose {
    }

    /**
     * Craft the item for the golem's own amount or unlimited setting, without an order board.
     *
     * @param container the canonical position of the deposit container
     */
    record Self(BlockPos container) implements CraftPurpose {
    }

    /**
     * The saved map: the container, the order if the purpose names one, and the step and first craft for a production's step.
     */
    record Saved(BlockPos container, Optional<UUID> order, Optional<Integer> step, int start, boolean self) {
        public Saved(BlockPos container, Optional<UUID> order, Optional<Integer> step, int start) {
            this(container, order, step, start, false);
        }
    }

    Codec<Saved> SAVED_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("container").forGetter(Saved::container),
            UUIDUtil.CODEC.optionalFieldOf("order").forGetter(Saved::order),
            Codec.INT.optionalFieldOf("step").forGetter(Saved::step),
            Codec.INT.optionalFieldOf("start", 0).forGetter(Saved::start),
            Codec.BOOL.optionalFieldOf("self", false).forGetter(Saved::self)
    ).apply(instance, Saved::new));

    /**
     * Writes the map. Reads the map, or the bare position of a PRINCIPIA-4 run, which is a stock purpose.
     */
    Codec<CraftPurpose> CODEC = Codec.either(SAVED_CODEC, BlockPos.CODEC).xmap(
            either -> either.map(CraftPurpose::fromSaved, Stock::new),
            purpose -> Either.left(toSaved(purpose)));

    StreamCodec<ByteBuf, CraftPurpose> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, CraftPurpose::container,
            ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), purpose -> toSaved(purpose).order(),
            ByteBufCodecs.optional(ByteBufCodecs.VAR_INT), purpose -> toSaved(purpose).step(),
            ByteBufCodecs.VAR_INT, purpose -> toSaved(purpose).start(),
            ByteBufCodecs.BOOL, purpose -> toSaved(purpose).self(),
            (container, order, step, start, self) -> fromSaved(new Saved(container, order, step, start, self)));

    /**
     * @return the purpose of a saved map
     */
    static CraftPurpose fromSaved(Saved saved) {
        if (saved.self()) {
            return new Self(saved.container());
        }
        if (saved.order().isPresent() && saved.step().isPresent()) {
            return new ProductionStep(saved.order().get(), saved.step().get(), saved.start(), saved.container());
        }
        return saved.order().<CraftPurpose>map(id -> new Order(id, saved.container())).orElseGet(() -> new Stock(saved.container()));
    }

    /**
     * @return the saved map of a purpose
     */
    static Saved toSaved(CraftPurpose purpose) {
        if (purpose instanceof Self self) {
            return new Saved(self.container(), Optional.empty(), Optional.empty(), 0, true);
        }
        if (purpose instanceof ProductionStep step) {
            return new Saved(step.container(), Optional.of(step.order()), Optional.of(step.step()), step.start(), false);
        }
        Optional<UUID> order = purpose instanceof Order owned ? Optional.of(owned.order()) : Optional.empty();
        return new Saved(purpose.container(), order, Optional.empty(), 0, false);
    }
}
