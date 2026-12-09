// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.relic;

import com.klikli_dev.principiamagica.content.archaeology.relic.payload.TeachingOstracon;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.ToDoubleFunction;

/**
 * Rolls the payload of an encrusted relic for a player. Two weighted choices: first the type, by its pool weight times the profile's type
 * weight, then the candidate of that type, by the candidate weight.
 * <p>
 * Every player can find relics. If no type has a candidate, the find falls back to a teaching ostracon, see {@link TeachingOstracon#fallback}, so
 * a find always holds a payload, unless the world has no chain at all.
 */
public final class RelicFinds {

    private RelicFinds() {
    }

    /**
     * @return a rolled payload, or empty if the find does not turn up a relic: the profile's chance misses, or the world has no chain to
     * record.
     */
    public static Optional<RelicPayload> roll(ServerPlayer player, FindProfile profile, RandomSource random) {
        if (random.nextDouble() >= profile.chance()) {
            return Optional.empty();
        }
        RelicFind find = RelicFind.of(player, profile);

        List<Weighted<RelicPayloadType.Pool>> types = new ArrayList<>();
        for (RelicPayloadType<?> type : PrincipiaMagicaRegistries.RELIC_PAYLOAD_TYPE) {
            RelicPayloadType.Pool pool = type.roller().apply(find);
            if (pool.weight() <= 0.0 || pool.candidates().isEmpty()) {
                continue;
            }
            var id = PrincipiaMagicaRegistries.RELIC_PAYLOAD_TYPE.getKey(type);
            double multiplier = id == null ? 1.0 : profile.weightOf(id);
            types.add(new Weighted<>(pool.weight() * multiplier, pool));
        }

        Weighted<RelicPayloadType.Pool> type = pick(types, Weighted::weight, random);
        if (type == null) {
            return TeachingOstracon.fallback(random);
        }
        return pickCandidate(type.value(), random).or(() -> TeachingOstracon.fallback(random));
    }

    /**
     * Rolls a payload of one type for the player, as a find would roll it, but only among the candidates of that type. The chance of the
     * find does not apply, and nothing falls back. Used by the debug commands, see {@code RelicCommands}.
     *
     * @return the payload, or empty if the type has no candidate for the player, e.g. a decree tablet with no open decree.
     */
    public static Optional<RelicPayload> rollOfType(ServerPlayer player, RelicPayloadType<?> type, RandomSource random) {
        return pickCandidate(type.roller().apply(RelicFind.of(player)), random);
    }

    /**
     * Picks one candidate of a pool by weight and makes its payload.
     *
     * @return the payload, or empty if the pool has no candidate with a weight.
     */
    private static Optional<RelicPayload> pickCandidate(RelicPayloadType.Pool pool, RandomSource random) {
        List<Weighted<RelicPayloadType.Candidate>> candidates = new ArrayList<>();
        for (RelicPayloadType.Candidate candidate : pool.candidates()) {
            candidates.add(new Weighted<>(candidate.weight(), candidate));
        }
        Weighted<RelicPayloadType.Candidate> candidate = pick(candidates, Weighted::weight, random);
        return candidate == null ? Optional.empty() : Optional.of(candidate.value().make().apply(random));
    }

    /**
     * A value with the weight it is picked with.
     */
    private record Weighted<T>(double weight, T value) {
    }

    /**
     * Picks one value by weight, ignoring values with no weight.
     *
     * @return the picked value, or null if no value has a weight.
     */
    private static <T> @Nullable Weighted<T> pick(List<Weighted<T>> items, ToDoubleFunction<Weighted<T>> weight, RandomSource random) {
        double total = 0.0;
        for (Weighted<T> item : items) {
            total += Math.max(0.0, weight.applyAsDouble(item));
        }
        if (total <= 0.0) {
            return null;
        }
        double roll = random.nextDouble() * total;
        Weighted<T> last = null;
        for (Weighted<T> item : items) {
            double itemWeight = Math.max(0.0, weight.applyAsDouble(item));
            if (itemWeight <= 0.0) {
                continue;
            }
            last = item;
            roll -= itemWeight;
            if (roll < 0.0) {
                return item;
            }
        }
        return last;
    }
}
