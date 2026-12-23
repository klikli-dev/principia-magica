// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.book.page;

import com.klikli_dev.modonomicon.data.BookPageType;
import com.klikli_dev.modonomicon.registry.BookPageTypeRegistry;

/**
 * The page types of the mod's own book recipe pages, registered with Modonomicon's {@link BookPageTypeRegistry} so book
 * JSON and network data can resolve them by id. {@link #bootstrap()} is called from the mod constructor and only exists
 * to trigger the registrations.
 */
public final class PrincipiaBookPageTypes {

    public static final BookPageType<BookImbuingRecipePage> IMBUING_RECIPE =
            BookPageTypeRegistry.register(BookImbuingRecipePage.ID, BookImbuingRecipePage.CODEC, BookImbuingRecipePage.STREAM_CODEC);

    public static final BookPageType<BookDryingRecipePage> DRYING_RECIPE =
            BookPageTypeRegistry.register(BookDryingRecipePage.ID, BookDryingRecipePage.CODEC, BookDryingRecipePage.STREAM_CODEC);

    public static final BookPageType<BookCrystallisationRecipePage> CRYSTALLISATION_RECIPE =
            BookPageTypeRegistry.register(BookCrystallisationRecipePage.ID, BookCrystallisationRecipePage.CODEC, BookCrystallisationRecipePage.STREAM_CODEC);

    public static final BookPageType<BookLibationRecipePage> LIBATION_RECIPE =
            BookPageTypeRegistry.register(BookLibationRecipePage.ID, BookLibationRecipePage.CODEC, BookLibationRecipePage.STREAM_CODEC);

    public static final BookPageType<BookMultiRecipePage> MULTI_RECIPE =
            BookPageTypeRegistry.register(BookMultiRecipePage.ID, BookMultiRecipePage.CODEC, BookMultiRecipePage.STREAM_CODEC);

    private PrincipiaBookPageTypes() {
    }

    public static void bootstrap() {
    }
}
