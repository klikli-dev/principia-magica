// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.relic;

import com.mojang.serialization.MapCodec;
import net.minecraft.util.RandomSource;

import java.util.List;
import java.util.function.Function;

/**
 * The type of an encrusted relic's payload, registered in {@code principiamagica:relic_payload_type}. It is the extension point of the
 * relic system: a type says how its payload is stored ({@link #codec}), and how a find weighs it ({@link #roller}).
 * <p>
 * <b>Adding a payload type</b>, in four steps:
 * <ol>
 *     <li>Add a record implementing {@link RelicPayload}, with a {@code MapCodec} and a static {@code pool(RelicFind)} method. The pool holds
 *     the weight of the type and its candidates, see {@link Pool}.</li>
 *     <li>Register a {@code RelicPayloadType} in {@code RelicPayloadTypeRegistry.PAYLOAD_TYPES}, with the codec and the pool method.</li>
 *     <li>Give the payload an item form in {@link RelicPayload#unwrap()}, or reuse an existing item.</li>
 *     <li>Add a GameTest for the codec round trip and for the pool, like {@code RelicGameTests}.</li>
 * </ol>
 * The types are rolled by {@link RelicFinds}, so a new type appears in every find with no code change there. A location profile can weight
 * it, see {@link FindProfile#typeWeights()}.
 *
 * @param codec  the codec of the payload, its registered name is the type's id in the save data.
 * @param roller computes the pool of the type for a find: the weight of the type as a whole, and its candidates.
 * @param <T>    the payload.
 */
public record RelicPayloadType<T extends RelicPayload>(MapCodec<T> codec, Function<RelicFind, Pool> roller) {

    /**
     * The candidates of a type for one find.
     *
     * @param weight     the weight of the type against the other types. Zero, or no candidates, leaves the type out of the find.
     * @param candidates the payloads the type can roll, each with its weight among the candidates.
     */
    public record Pool(double weight, List<Candidate> candidates) {
        public static final Pool EMPTY = new Pool(0.0, List.of());
    }

    /**
     * One payload a type can roll.
     *
     * @param weight the weight of the candidate among the candidates of its type.
     * @param make   makes the payload. Gets the random source of the find, so a payload can be rolled from it.
     */
    public record Candidate(double weight, Function<RandomSource, RelicPayload> make) {
    }
}
