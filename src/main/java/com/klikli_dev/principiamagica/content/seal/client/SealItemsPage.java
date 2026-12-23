// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;

import com.klikli_dev.codedefinedgui.api.widget.GuiSpriteWidget;
import com.klikli_dev.codedefinedgui.api.widget.ItemIconWidget;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.ItemTagAttributeType;
import com.klikli_dev.codedefinedgui.premade.filter.widget.AttributeSelectionWidget;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.seal.SealAction;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealEdits;
import com.klikli_dev.principiamagica.content.seal.SealEntry;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/**
 * The Items page: the entries the seal matches, in a grid of up to {@link SealLayout#GRID_CAPACITY} slots. Clicking an entry selects it, and
 * its panel below sets its kind, its tag and its icon. A tag's tag is picked from the item's tags in the library's attribute list, and its icon
 * from the items of the tag in a paged grid. Dropping an item into an empty slot adds it. Every change is sent to the server, which validates it.
 */
final class SealItemsPage extends SealPage {

    SealItemsPage(SealScreen screen, ContentRect bounds, StyleContext style) {
        super(screen, bounds, style, Component.translatable("gui.principiamagica.seal.tab.items"), new ItemStack(Items.CLAY_BALL));
        SealConfig config = this.config();
        List<SealEntry> entries = config.entries();
        SealScreen.Ui ui = screen.ui();

        this.addTitle(Component.translatable("gui.principiamagica.seal.items.title"), 120);
        this.add(Button.builder(Component.translatable(config.respectComponents() ? "gui.principiamagica.seal.items.exact" : "gui.principiamagica.seal.items.any"),
                        button -> this.send(new SealAction(SealAction.Kind.RESPECT_COMPONENTS, 0, 0, ItemStack.EMPTY)))
                .bounds(this.x(124), this.y(SealLayout.TITLE.y()), 80, SealLayout.BUTTON_HEIGHT)
                .build());

        this.addGrid(entries, ui);

        SealEntry selected = ui.selected >= 0 && ui.selected < entries.size() ? entries.get(ui.selected) : null;
        if (selected != null) {
            this.addDetail(selected, ui.selected, screen);
        }

        this.addRightColumn(entries, selected, ui, screen);
    }

    private void addGrid(List<SealEntry> entries, SealScreen.Ui ui) {
        SealLayout.Box inset = SealLayout.GRID_INSET;
        this.add(new GuiSpriteWidget(this.x(inset.x()), this.y(inset.y()), inset.width(), inset.height(), GuiStyles.sprite("inset")));

        for (int index = 0; index < SealLayout.GRID_CAPACITY; index++) {
            int cellX = SealLayout.gridCellX(index);
            int cellY = SealLayout.gridCellY(index);
            if (index < entries.size()) {
                SealEntry entry = entries.get(index);
                int entryIndex = index;
                if (ui.selected == index) {
                    this.add(new GuiSpriteWidget(this.x(cellX), this.y(cellY), SealLayout.SLOT, SealLayout.SLOT, GuiStyles.sprite("button_selected")));
                }
                this.addSlot(this.cell(cellX, cellY, null, () -> this.screen.select(entryIndex)), entry::stack);
            } else {
                this.addSlot(this.dropCell(cellX, cellY, stack -> new SealAction(SealAction.Kind.ADD_ITEM, 0, 0, stack)), () -> ItemStack.EMPTY);
            }
        }
    }

    /**
     * The left column of the detail panel: the selected entry, its kind, and the actions that need a tag.
     */
    private void addDetail(SealEntry entry, int index, SealScreen screen) {
        SealLayout.Box panel = SealLayout.DETAIL;
        this.add(new GuiSpriteWidget(this.x(panel.x()), this.y(panel.y()), panel.width(), panel.height(), GuiStyles.sprite("inset")));
        this.add(new ItemIconWidget(this.x(SealLayout.DETAIL_ICON_X), this.y(SealLayout.DETAIL_ICON_Y), SealLayout.ICON, entry::stack));

        Component label = entry.tag().isPresent()
                ? Component.translatable("gui.principiamagica.seal.items.tag_entry", entry.tag().get().location().getPath())
                : entry.stack().getHoverName();
        SealLayout.Box text = SealLayout.DETAIL_LABEL;
        this.add(new LabelWidget(this.x(text.x()), this.y(text.y()), text.width(), text.height(), () -> label)
                .withStyle(this.style)
                .withMaxLines(2));

        SealLayout.Box mode = SealLayout.MODE_BUTTON;
        this.add(Button.builder(Component.translatable(entry.tag().isPresent() ? "gui.principiamagica.seal.items.as_item" : "gui.principiamagica.seal.items.as_tag"),
                        button -> this.send(new SealAction(SealAction.Kind.TOGGLE_TAG, index, 0, ItemStack.EMPTY)))
                .bounds(this.x(mode.x()), this.y(mode.y()), mode.width(), mode.height())
                .build());

        SealLayout.Box remove = SealLayout.REMOVE_BUTTON;
        this.add(Button.builder(Component.translatable("gui.principiamagica.seal.items.remove"),
                        button -> this.send(new SealAction(SealAction.Kind.REMOVE_ENTRY, index, 0, ItemStack.EMPTY)))
                .bounds(this.x(remove.x()), this.y(remove.y()), remove.width(), remove.height())
                .build());

        boolean tagged = entry.tag().isPresent();
        SealLayout.Box chooseTag = SealLayout.CHOOSE_TAG_BUTTON;
        this.add(Button.builder(Component.translatable("gui.principiamagica.seal.items.choose_tag"), button -> screen.update(ui -> {
                    ui.tagChooser = true;
                    ui.iconPicker = false;
                }))
                .bounds(this.x(chooseTag.x()), this.y(chooseTag.y()), chooseTag.width(), chooseTag.height())
                .build()).active = tagged;

        SealLayout.Box chooseIcon = SealLayout.CHOOSE_ICON_BUTTON;
        this.add(Button.builder(Component.translatable("gui.principiamagica.seal.items.choose_icon"), button -> screen.update(ui -> {
                    ui.iconPicker = true;
                    ui.tagChooser = false;
                    ui.iconPage = 0;
                }))
                .bounds(this.x(chooseIcon.x()), this.y(chooseIcon.y()), chooseIcon.width(), chooseIcon.height())
                .build()).active = tagged;
    }

    /**
     * The right column of the detail panel: the tag chooser, the icon picker, or a hint.
     */
    private void addRightColumn(List<SealEntry> entries, SealEntry selected, SealScreen.Ui ui, SealScreen screen) {
        SealLayout.Box right = SealLayout.DETAIL_RIGHT;
        if (selected != null && selected.tag().isPresent() && ui.tagChooser) {
            this.addTagChooser(selected, ui.selected, screen);
            this.addNav(null, null, screen, true);
            return;
        }

        if (selected != null && selected.tag().isPresent() && ui.iconPicker) {
            this.addIconPicker(selected, ui, screen);
            return;
        }

        Component hint = entries.isEmpty()
                ? Component.translatable("gui.principiamagica.seal.items.empty")
                : selected == null
                ? Component.translatable("gui.principiamagica.seal.items.select")
                : Component.translatable("gui.principiamagica.seal.items.item_hint");
        this.add(new LabelWidget(this.x(right.x()), this.y(right.y()), right.width(), right.height(), () -> hint)
                .withStyle(this.style));
    }

    /**
     * The tags of the entry's icon item, listed like the library's attribute selection, with the names visible. Picking one sets the entry's tag.
     */
    private void addTagChooser(SealEntry entry, int index, SealScreen screen) {
        SealLayout.Box list = SealLayout.TAG_LIST;
        ItemStack icon = entry.stack();
        this.add(new AttributeSelectionWidget(this.x(list.x()), this.y(list.y()), list.width(), list.height(),
                () -> new ItemTagAttributeType().collectCandidates(icon, screen.level()),
                () -> SealEdits.referenceTags(icon).indexOf(entry.tag().orElseThrow()),
                choice -> {
                    screen.update(state -> state.tagChooser = false);
                    this.send(new SealAction(SealAction.Kind.SET_ENTRY_TAG, index, choice, ItemStack.EMPTY));
                }));
    }

    /**
     * The items of the entry's tag, in pages of {@link SealLayout#PICKER_CAPACITY}. Clicking one sets the entry's icon.
     */
    private void addIconPicker(SealEntry entry, SealScreen.Ui ui, SealScreen screen) {
        TagKey<Item> tag = entry.tag().orElseThrow();
        List<Item> items = SealEdits.tagItems(tag);
        int capacity = SealLayout.PICKER_CAPACITY;
        int lastPage = Math.max(0, (items.size() - 1) / capacity);
        int page = Math.min(ui.iconPage, lastPage);

        for (int slot = 0; slot < capacity; slot++) {
            int cellX = SealLayout.pickerCellX(slot);
            int cellY = SealLayout.pickerCellY(slot);
            int itemIndex = page * capacity + slot;
            if (itemIndex >= items.size()) {
                this.add(new GuiSpriteWidget(this.x(cellX), this.y(cellY), SealLayout.SLOT, SealLayout.SLOT, GuiStyles.sprite("slot")));
                continue;
            }

            Item item = items.get(itemIndex);
            if (entry.stack().is(item)) {
                this.add(new GuiSpriteWidget(this.x(cellX), this.y(cellY), SealLayout.SLOT, SealLayout.SLOT, GuiStyles.sprite("button_selected")));
            }
            this.addSlot(this.cell(cellX, cellY, null, () -> this.send(new SealAction(SealAction.Kind.SET_ICON, ui.selected, 0, new ItemStack(item)))),
                    () -> new ItemStack(item));
        }

        this.addNav(page, lastPage, screen, false);
    }

    /**
     * The bottom row of the right column: Back in both views, and Previous and Next in the icon picker. The tag chooser has no pages.
     */
    private void addNav(Integer page, Integer lastPage, SealScreen screen, boolean tagChooser) {
        if (!tagChooser) {
            SealLayout.Box previous = SealLayout.NAV_PREVIOUS;
            this.add(Button.builder(Component.translatable("gui.principiamagica.seal.nav.previous"), button -> screen.update(ui -> ui.iconPage = page - 1))
                    .bounds(this.x(previous.x()), this.y(previous.y()), previous.width(), previous.height())
                    .build()).active = page > 0;

            SealLayout.Box next = SealLayout.NAV_NEXT;
            this.add(Button.builder(Component.translatable("gui.principiamagica.seal.nav.next"), button -> screen.update(ui -> ui.iconPage = page + 1))
                    .bounds(this.x(next.x()), this.y(next.y()), next.width(), next.height())
                    .build()).active = page < lastPage;
        }

        SealLayout.Box back = SealLayout.NAV_BACK;
        this.add(Button.builder(Component.translatable("gui.principiamagica.seal.nav.back"), button -> screen.update(ui -> {
                    ui.tagChooser = false;
                    ui.iconPicker = false;
                }))
                .bounds(this.x(back.x()), this.y(back.y()), back.width(), back.height())
                .build());
    }
}
