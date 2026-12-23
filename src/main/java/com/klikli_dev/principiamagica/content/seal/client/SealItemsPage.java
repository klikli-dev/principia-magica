// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.widget.ItemIconWidget;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget;
import com.klikli_dev.principiamagica.content.seal.SealAction;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealEntry;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * The Items page: the entries the seal matches. An entry is an item or a tag. A tag entry shows its icon item, and Next moves the icon to
 * another item of the tag. The ghost slot adds the item on the cursor as an entry. Components are matched exactly with the option on.
 */
final class SealItemsPage extends SealPage {

    private static final int ROW_Y = 32;
    private static final int ROW_STEP = 19;
    private static final int BUTTON_HEIGHT = 17;

    SealItemsPage(SealScreen screen, ContentRect bounds, StyleContext style) {
        super(screen, bounds, style, Component.translatable("gui.principiamagica.seal.tab.items"), new ItemStack(Items.CLAY_BALL));
        SealConfig config = this.config();
        this.addTitle(Component.translatable("gui.principiamagica.seal.items.title"));

        this.addGhost(0, 12, () -> ItemStack.EMPTY, () -> new SealAction(SealAction.Kind.ADD_ITEM, 0, 0, this.screen.cursorStack()));
        this.add(Button.builder(Component.translatable(config.respectComponents() ? "gui.principiamagica.seal.items.exact" : "gui.principiamagica.seal.items.any"),
                        button -> this.send(new SealAction(SealAction.Kind.RESPECT_COMPONENTS, 0, 0, ItemStack.EMPTY)))
                .bounds(this.x(22), this.y(12), 120, 18)
                .build());

        List<SealEntry> entries = config.entries();
        if (entries.isEmpty()) {
            this.add(new LabelWidget(this.x(0), this.y(ROW_Y), this.bounds.width(), 30,
                            () -> Component.translatable("gui.principiamagica.seal.items.empty"))
                    .withStyle(style));
        }

        for (int index = 0; index < entries.size(); index++) {
            SealEntry entry = entries.get(index);
            int row = index;
            int rowY = this.y(ROW_Y + index * ROW_STEP);
            this.add(new ItemIconWidget(this.x(2), rowY, 16, () -> entry.stack()));
            Component kind = Component.translatable(entry.tag().isPresent() ? "gui.principiamagica.seal.items.as_tag" : "gui.principiamagica.seal.items.as_item");
            this.add(Button.builder(kind, button -> this.send(new SealAction(SealAction.Kind.TOGGLE_TAG, row, 0, ItemStack.EMPTY)))
                    .bounds(this.x(22), rowY, 56, BUTTON_HEIGHT)
                    .build());
            if (entry.tag().isPresent()) {
                this.add(Button.builder(Component.translatable("gui.principiamagica.seal.items.next"), button -> this.send(new SealAction(SealAction.Kind.NEXT_TAG_ICON, row, 0, ItemStack.EMPTY)))
                        .bounds(this.x(80), rowY, 50, BUTTON_HEIGHT)
                        .build());
            }
            this.add(Button.builder(Component.translatable("gui.principiamagica.seal.remove"), button -> this.send(new SealAction(SealAction.Kind.REMOVE_ENTRY, row, 0, ItemStack.EMPTY)))
                    .bounds(this.x(134), rowY, 20, BUTTON_HEIGHT)
                    .build());
        }
    }
}
