// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem;

import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.Encoder;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * A list codec for saved data that drops only the entries that do not load. A list codec fails as a whole when one entry fails, so one unknown item
 * would cost the whole list, and with it everything the list holds. This codec reads each entry on its own: an entry that does not load, or that a
 * check refuses, is dropped with one log line, and the other entries load.
 * <p>
 * Saving writes the plain list, so a list that is saved is the same as before.
 */
public final class LenientLists {

    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * The entries dropped since the server started, for the tests: each drop counts once.
     */
    private static final AtomicInteger DROPPED = new AtomicInteger();

    private LenientLists() {
    }

    /**
     * @return a list codec for the entries, which drops the entries that do not load
     * @param element the codec of one entry
     * @param what    what an entry is, for the log line, such as "order"
     */
    public static <T> Codec<List<T>> of(Codec<T> element, String what) {
        return of(element, what, value -> Optional.empty());
    }

    /**
     * @return a list codec for the entries, which drops the entries that do not load, and the entries a check refuses
     * @param element the codec of one entry
     * @param what    what an entry is, for the log line, such as "machine batch"
     * @param refusal the reason an entry that loads must still be dropped, or empty to keep it
     */
    public static <T> Codec<List<T>> of(Codec<T> element, String what, Function<T, Optional<String>> refusal) {
        return Codec.of(new Encoder<List<T>>() {
            @Override
            public <R> DataResult<R> encode(List<T> entries, DynamicOps<R> ops, R prefix) {
                return element.listOf().encode(entries, ops, prefix);
            }
        }, new Decoder<List<T>>() {
            @Override
            public <R> DataResult<Pair<List<T>, R>> decode(DynamicOps<R> ops, R input) {
                Optional<Consumer<Consumer<R>>> elements = ops.getList(input).result();
                if (elements.isEmpty()) {
                    return DataResult.error(() -> "Saved " + what + "s are not a list");
                }

                List<T> loaded = new ArrayList<>();
                elements.get().accept(entry -> {
                    DataResult<T> parsed = element.parse(ops, entry);
                    if (parsed.error().isPresent()) {
                        drop(what, parsed.error().get().message());
                        return;
                    }

                    parsed.result().ifPresent(value -> {
                        Optional<String> reason = refusal.apply(value);
                        if (reason.isPresent()) {
                            drop(what, reason.get());
                        } else {
                            loaded.add(value);
                        }
                    });
                });
                return DataResult.success(Pair.of(loaded, input));
            }
        });
    }

    private static void drop(String what, String reason) {
        DROPPED.incrementAndGet();
        LOGGER.warn("Dropped a saved {} that does not load: {}", what, reason);
    }

    /**
     * @return how many entries were dropped since the server started, see {@link #DROPPED}
     */
    public static int dropped() {
        return DROPPED.get();
    }
}
