// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.production;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import java.util.List;

/**
 * The codec helpers of the production plans: lists and texts with a bounded size, so a damaged save cannot make a plan or a step arbitrarily large.
 */
final class ProductionCodecs {

    private ProductionCodecs() {
    }

    /**
     * @return a list codec that refuses a list with more than the maximum entries
     */
    static <T> Codec<List<T>> bounded(Codec<T> element, int max) {
        return element.listOf().comapFlatMap(
                entries -> entries.size() <= max ? DataResult.success(entries)
                        : DataResult.error(() -> "A production plan holds at most " + max + " entries here, not " + entries.size()),
                entries -> entries);
    }

    /**
     * @return a text codec that refuses an empty text and a text longer than the maximum
     */
    static Codec<String> text(int max) {
        return Codec.STRING.comapFlatMap(
                text -> text.isEmpty() || text.length() > max ? DataResult.error(() -> "A production plan names a recipe by 1 to " + max + " characters")
                        : DataResult.success(text),
                text -> text);
    }
}
