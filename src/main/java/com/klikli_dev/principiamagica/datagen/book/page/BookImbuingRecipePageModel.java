// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.page;

import com.klikli_dev.modonomicon.api.datagen.book.page.BookRecipePageModel;
import com.klikli_dev.modonomicon.book.page.BookPage;
import com.klikli_dev.modonomicon.book.page.BookRecipePage;
import com.klikli_dev.principiamagica.book.page.BookImbuingRecipePage;

public class BookImbuingRecipePageModel extends BookRecipePageModel<BookImbuingRecipePageModel> {

    protected BookImbuingRecipePageModel() {
        super(BookImbuingRecipePage.ID);
    }

    public static BookImbuingRecipePageModel create() {
        return new BookImbuingRecipePageModel();
    }

    @Override
    protected BookPage createPage(BookRecipePage.JsonDataHolder common) {
        return new BookImbuingRecipePage(common);
    }
}
