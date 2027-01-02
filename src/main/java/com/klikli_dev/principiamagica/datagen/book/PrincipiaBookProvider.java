// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book;

import com.klikli_dev.modonomicon.api.datagen.SingleBookSubProvider;
import com.klikli_dev.modonomicon.api.datagen.book.BookModel;
import com.klikli_dev.modonomicon.api.datagen.research.ScholarshipTooltipModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.NodeConnectionRendererType;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.datagen.book.casting.CastingCategoryProvider;
import com.klikli_dev.principiamagica.datagen.book.firstprinciples.FirstPrinciplesCategoryProvider;
import com.klikli_dev.principiamagica.datagen.book.golems.GolemsCategoryProvider;
import com.klikli_dev.principiamagica.datagen.book.khemia.KhemiaCategoryProvider;
import com.klikli_dev.principiamagica.datagen.book.lostknowledge.LostKnowledgeCategoryProvider;
import com.klikli_dev.principiamagica.datagen.book.meridian.MeridianCategoryProvider;
import com.klikli_dev.principiamagica.datagen.book.works.WorksCategoryProvider;
import com.klikli_dev.principiamagica.registry.CreativeModeTabRegistry;

public class PrincipiaBookProvider extends SingleBookSubProvider {

    public static final String BOOK_ID = "principia";
    public static final String THEME_ID = "clay";

    public PrincipiaBookProvider() {
        super(BOOK_ID, PrincipiaMagica.MODID);
    }

    @Override
    protected void registerDefaultMacros() {
    }

    @Override
    protected void generateCategories() {
        this.add(new FirstPrinciplesCategoryProvider(this).generate());
        this.add(new KhemiaCategoryProvider(this).generate());
        this.add(new WorksCategoryProvider(this).generate());
        this.add(new GolemsCategoryProvider(this).generate());
        this.add(new LostKnowledgeCategoryProvider(this).generate());
        this.add(new MeridianCategoryProvider(this).generate());
        this.add(new CastingCategoryProvider(this).generate());
    }

    @Override
    protected String bookName() {
        return "Principia";
    }

    @Override
    protected String bookTooltip() {
        return "\u00A7oIn-game guide for Principia Magica.\u00A7r";
    }

    @Override
    protected BookModel additionalSetup(BookModel book) {
        return super.additionalSetup(book)
                .withGenerateBookItem(false)
                .withCustomBookItem(this.modLoc(BOOK_ID))
                .withCreativeTab(CreativeModeTabRegistry.PRINCIPIA_MAGICA.getId())
                .withGenerateEntryHierarchyResearch(true)
                // Requirement tooltips show the title, the status ("✘ Not done yet" while unmet, nothing once met), the action
                // effects, the costs and the game master grant hint. No description, stage, group or hint lines.
                .withScholarshipTooltip(ScholarshipTooltipModel.create()
                        .title()
                        .status()
                        .actionEffects()
                        .costs()
                        .grantHint())
                // Use a clay themed skin for the book. The theme keeps the default layout and palette and only serves
                // custom textures from the "clay" theme folder. Node connections use the dynamic direct line renderer,
                // drawn at 4.0 instead of its default width of 2.25, about 1.8 times as thick.
                .withTheme(theme -> theme
                        .withId(this.modLoc(THEME_ID))
                        // 16px item icons are drawn at 12px, leaving a 1px gap inside the 3px clay button border.
                        // The clay frame body sits a few px inside the frame box, so the side buttons
                        // extend 19 px under the frame. This draws the 44 px category button at its full
                        // width at rest, and the right-side buttons clamp to 16 px to show the full sprite.
                        .withLayout(layout -> layout
                                .withCategoryButtonIconScale(0.75f)
                                // The clay button's notch bevel reaches x=14 of the sprite, and the 12 px scaled icon
                                // would start at x=10. Shift it 6 px right to leave a 1 px gap.
                                .withCategoryButtonIconXOffset(6)
                                .withSideButtonFrameOverlap(19))
                        .withNode(node -> node
                                .withConnectionRenderer(NodeConnectionRendererType.DIRECT)
                                .withDirectConnections(direct -> direct.withWidth(4.0F))));
    }
}
