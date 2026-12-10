// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.page;

import com.klikli_dev.modonomicon.api.datagen.book.page.BookRecipePageModel;
import com.klikli_dev.modonomicon.book.page.BookPage;
import com.klikli_dev.modonomicon.book.page.BookRecipePage;
import com.klikli_dev.principiamagica.book.page.BookCrystallisationRecipePage;

public class BookCrystallisationRecipePageModel extends BookRecipePageModel<BookCrystallisationRecipePageModel> {

    protected BookCrystallisationRecipePageModel() {
        super(BookCrystallisationRecipePage.ID);
    }

    public static BookCrystallisationRecipePageModel create() {
        return new BookCrystallisationRecipePageModel();
    }

    @Override
    protected BookPage createPage(BookRecipePage.JsonDataHolder common) {
        return new BookCrystallisationRecipePage(common);
    }
}
