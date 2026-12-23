// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.widget.GuiSpriteWidget;
import com.klikli_dev.codedefinedgui.api.widget.ItemIconWidget;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget;
import com.klikli_dev.codedefinedgui.api.widget.ScrollListWidget;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.seal.SealAction;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealEdits;
import com.klikli_dev.principiamagica.content.seal.SealEntry;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * The Items page: the entries the seal matches, in a grid of {@link SealLayout#GRID_CAPACITY} slots. Clicking an entry selects it, and its panel
 * below shows what it matches and sets its tag and icon. The tag chooser and the icon picker replace the whole page, with a back button, so each
 * has the full width. Dropping an item into an empty slot adds it. Every change is sent to the server, which validates it.
 */
final class SealItemsPage extends SealPage {

    /**
     * A tag of the icon's item, with its index in the item's tags: the index the server takes.
     */
    private record TagChoice(int index, TagKey<Item> tag) {
    }

    SealItemsPage(SealScreen screen, ContentRect bounds, StyleContext style) {
        super(screen, bounds, style, Component.translatable("gui.principiamagica.seal.tab.items"), new ItemStack(Items.CHEST));
        SealConfig config = this.config();
        List<SealEntry> entries = config.entries();
        SealScreen.Ui ui = screen.ui();
        SealEntry selected = ui.selected >= 0 && ui.selected < entries.size() ? entries.get(ui.selected) : null;
        boolean tagged = selected != null && selected.tag().isPresent();

        if (tagged && ui.tagChooser) {
            this.buildTagPage(selected, ui.selected, screen);
            return;
        }

        if (tagged && ui.iconPicker) {
            this.buildIconPage(selected, ui, screen);
            return;
        }

        this.addTitle(Component.translatable("gui.principiamagica.seal.items.title"), SealLayout.TITLE_WIDTH);
        boolean exact = config.respectComponents();
        this.textButton(SealLayout.ITEMS_MODE,
                Component.translatable(exact ? "gui.principiamagica.seal.items.exact" : "gui.principiamagica.seal.items.any"),
                Component.translatable(exact ? "gui.principiamagica.seal.items.exact.tooltip" : "gui.principiamagica.seal.items.any.tooltip"),
                true, () -> this.send(new SealAction(SealAction.Kind.RESPECT_COMPONENTS, 0, 0, ItemStack.EMPTY)));

        this.addGrid(entries, ui);

        if (selected != null) {
            this.addDetail(selected, ui.selected, screen);
        } else {
            this.addHint(entries.isEmpty());
        }
    }

    private void addGrid(List<SealEntry> entries, SealScreen.Ui ui) {
        this.addFrame(SealLayout.GRID_INSET);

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
     * The hint under the grid, shown only while no entry is selected.
     */
    private void addHint(boolean empty) {
        SealLayout.Box panel = SealLayout.DETAIL;
        this.addFrame(panel);
        this.add(new LabelWidget(this.x(SealLayout.DETAIL_INNER.x()), this.y(SealLayout.DETAIL_INNER.y()),
                SealLayout.DETAIL_INNER.width(), SealLayout.DETAIL_INNER.height(),
                () -> Component.translatable(empty ? "gui.principiamagica.seal.items.empty" : "gui.principiamagica.seal.items.select"))
                .withStyle(this.style));
    }

    /**
     * The panel of the selected entry: its icon and name, what it matches, and the actions. Its actions sit on the panel's bottom pad.
     */
    private void addDetail(SealEntry entry, int index, SealScreen screen) {
        this.addFrame(SealLayout.DETAIL);
        this.add(new ItemIconWidget(this.x(SealLayout.DETAIL_ICON.x()), this.y(SealLayout.DETAIL_ICON.y()), SealLayout.ICON, entry::stack));

        boolean tagged = entry.tag().isPresent();
        Component name = entry.stack().getHoverName();
        this.addText(SealLayout.DETAIL_NAME, name, name);

        Component match = tagged
                ? Component.translatable("gui.principiamagica.seal.items.match_tag_all", SealTags.text(entry.tag().get().location()))
                : Component.translatable("gui.principiamagica.seal.items.match_this");
        Component matchTooltip = tagged
                ? Component.translatable("gui.principiamagica.seal.items.match_tag_all.tooltip", entry.tag().get().location().toString())
                : Component.translatable("gui.principiamagica.seal.items.match_this.tooltip");
        this.addText(SealLayout.DETAIL_MATCH, match, matchTooltip);

        this.textButton(SealLayout.ACTION_MODE,
                Component.translatable(tagged ? "gui.principiamagica.seal.items.match_item" : "gui.principiamagica.seal.items.match_tag"),
                Component.translatable(tagged ? "gui.principiamagica.seal.items.match_item.tooltip" : "gui.principiamagica.seal.items.match_tag.tooltip"),
                true, () -> this.send(new SealAction(SealAction.Kind.TOGGLE_TAG, index, 0, ItemStack.EMPTY)));

        this.textButton(SealLayout.ACTION_TAG, Component.translatable("gui.principiamagica.seal.items.choose_tag"),
                Component.translatable("gui.principiamagica.seal.items.choose_tag.tooltip"), tagged,
                () -> screen.update(ui -> {
                    ui.tagChooser = true;
                    ui.iconPicker = false;
                }));

        this.textButton(SealLayout.ACTION_ICON, Component.translatable("gui.principiamagica.seal.items.choose_icon"),
                Component.translatable("gui.principiamagica.seal.items.choose_icon.tooltip"), tagged,
                () -> screen.update(ui -> {
                    ui.iconPicker = true;
                    ui.tagChooser = false;
                    ui.iconRow = 0;
                }));

        this.textButton(SealLayout.ACTION_REMOVE, Component.translatable("gui.principiamagica.seal.items.remove"),
                Component.translatable("gui.principiamagica.seal.items.remove.tooltip"), true,
                () -> this.send(new SealAction(SealAction.Kind.REMOVE_ENTRY, index, 0, ItemStack.EMPTY)));
    }

    /**
     * The tag chooser: every tag of the icon's item, in a scrolled list over the full page. Picking one sets the entry's tag.
     */
    private void buildTagPage(SealEntry entry, int index, SealScreen screen) {
        this.addTitle(Component.translatable("gui.principiamagica.seal.items.tag_page", entry.stack().getHoverName()),
                SealLayout.BACK_BUTTON.x() - SealLayout.PAD);
        this.textButton(SealLayout.BACK_BUTTON, Component.translatable("gui.principiamagica.seal.nav.back"),
                Component.translatable("gui.principiamagica.seal.nav.back.tooltip"), true, () -> screen.update(ui -> ui.tagChooser = false));

        this.addFrame(SealLayout.PAGE);

        List<TagChoice> choices = new ArrayList<>();
        List<TagKey<Item>> tags = SealEdits.referenceTags(entry.stack());
        for (int tagIndex = 0; tagIndex < tags.size(); tagIndex++) {
            choices.add(new TagChoice(tagIndex, tags.get(tagIndex)));
        }
        TagKey<Item> current = entry.tag().orElse(null);

        SealLayout.Box list = SealLayout.PAGE_INNER;
        ScrollListWidget<TagChoice> widget = this.add(new ScrollListWidget<TagChoice>(this.x(list.x()), this.y(list.y()), list.width(), list.height(),
                SealLayout.LIST_ROW_HEIGHT,
                (graphics, choice, row, x, y, width, height, hovered, textColor) -> drawTag(graphics, choice.tag(), current, x, y, width, height,
                        hovered, textColor),
                choice -> {
                    screen.update(ui -> ui.tagChooser = false);
                    this.send(new SealAction(SealAction.Kind.SET_ENTRY_TAG, index, choice.index(), ItemStack.EMPTY));
                })
                .withStyle(this.style)
                .withTooltips(choice -> Component.literal(choice.tag().location().toString())));
        widget.setEntries(choices);
    }

    private static void drawTag(GuiGraphicsExtractor graphics, TagKey<Item> tag, TagKey<Item> current, int x, int y, int width, int height,
                                boolean hovered, int textColor) {
        boolean highlighted = hovered || tag.equals(current);
        Identifier id = tag.location();
        String namespace = id.getNamespace();
        drawRow(graphics, Component.literal(SealTags.text(id)), namespace, x, y, width, height, highlighted, textColor);
    }

    /**
     * The icon picker: the items of the entry's tag, in a grid of {@link SealLayout#PICKER_COLUMNS} columns that scrolls by rows. Clicking an item
     * sets the entry's icon, and the picker closes.
     */
    private void buildIconPage(SealEntry entry, SealScreen.Ui ui, SealScreen screen) {
        TagKey<Item> tag = entry.tag().orElseThrow();
        List<Item> items = SealEdits.tagItems(tag);
        int columns = SealLayout.PICKER_COLUMNS;
        int rows = (items.size() + columns - 1) / columns;
        int maxRow = Math.max(0, rows - SealLayout.PICKER_ROWS);
        int row = Math.min(Math.max(0, ui.iconRow), maxRow);

        this.addTitle(Component.translatable("gui.principiamagica.seal.items.icon_page", SealTags.text(tag.location())),
                SealLayout.UP_BUTTON.x() - SealLayout.PAD);
        this.textButton(SealLayout.BACK_BUTTON, Component.translatable("gui.principiamagica.seal.nav.back"),
                Component.translatable("gui.principiamagica.seal.nav.back.tooltip"), true, () -> screen.update(state -> state.iconPicker = false));
        this.textButton(SealLayout.DOWN_BUTTON, Component.translatable("gui.principiamagica.seal.nav.down"),
                Component.translatable("gui.principiamagica.seal.nav.down.tooltip"), row < maxRow, () -> screen.update(state -> state.iconRow = row + 1));
        this.textButton(SealLayout.UP_BUTTON, Component.translatable("gui.principiamagica.seal.nav.up"),
                Component.translatable("gui.principiamagica.seal.nav.up.tooltip"), row > 0, () -> screen.update(state -> state.iconRow = row - 1));

        this.addFrame(SealLayout.PAGE);

        for (int visible = 0; visible < SealLayout.PICKER_CAPACITY; visible++) {
            int cellX = SealLayout.pickerCellX(visible);
            int cellY = SealLayout.pickerCellY(visible);
            int itemIndex = row * columns + visible;
            if (itemIndex >= items.size()) {
                this.add(new GuiSpriteWidget(this.x(cellX), this.y(cellY), GuiStyles.sprite("slot")));
                continue;
            }

            Item item = items.get(itemIndex);
            if (entry.stack().is(item)) {
                this.add(new GuiSpriteWidget(this.x(cellX), this.y(cellY), SealLayout.SLOT, SealLayout.SLOT, GuiStyles.sprite("button_selected")));
            }
            this.addSlot(this.cell(cellX, cellY, null, () -> {
                        this.send(new SealAction(SealAction.Kind.SET_ICON, ui.selected, 0, new ItemStack(item)));
                        screen.update(state -> state.iconPicker = false);
                    }),
                    () -> new ItemStack(item));
        }
    }
}
