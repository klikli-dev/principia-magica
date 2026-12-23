// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget;
import com.klikli_dev.codedefinedgui.api.widget.ScrollListWidget;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeCandidate;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterMode;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterState;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeRule;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.ItemAttributeType;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.ItemAttributes;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.ItemTagAttributeType;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.seal.SealAction;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The Attributes page: the reference item, the display choice, the match mode and the rules.
 * <p>
 * The reference item is where the rule candidates come from: the candidates on the left are the rules the library offers for it, for every
 * attribute type. Add takes the selected candidate, and Not takes it inverted. The rules are a scrolling list, and the selected rule can be
 * inverted or removed. The server accepts a rule only if the library offers it for the reference.
 * <p>
 * The display choice sits at the reference panel's right. Its popup is the chooser: the container option first, then a searchable grid of the items
 * that pass the rules. The chooser replaces the page, with a back button, as the tag chooser does.
 */
final class SealAttributesPage extends SealPage {

    /**
     * A candidate with its index in the list, which the selection keeps.
     */
    private record CandidateChoice(int index, AttributeCandidate candidate) {
    }

    /**
     * A rule with its index in the rules, and the row's text.
     */
    private record RuleChoice(int index, AttributeRule rule, Component label) {
    }

    private static final ItemTagAttributeType TAG_TYPE = new ItemTagAttributeType();
    private static final String IN_TAG = "gui.principiamagica.seal.attributes.in_tag";
    private static final String IN_TAG_TOOLTIP = "gui.principiamagica.seal.attributes.in_tag.tooltip";
    private static final String IS = "gui.principiamagica.seal.attributes.is";
    private static final String IS_TOOLTIP = "gui.principiamagica.seal.attributes.is.tooltip";
    private static final String IS_NOT = "gui.principiamagica.seal.attributes.is_not";
    private static final String IS_NOT_TOOLTIP = "gui.principiamagica.seal.attributes.is_not.tooltip";

    SealAttributesPage(SealScreen screen, ContentRect bounds, StyleContext style) {
        super(screen, bounds, style, Component.translatable("gui.principiamagica.seal.tab.attributes"), GuiStyles.sprite("icon_attributes"));
        SealScreen.Ui ui = screen.ui();
        if (!ui.displayChooser) {
            screen.forgetScrolling(SealScreen.Scrolling.CHOOSER);
        }
        if (ui.displayChooser) {
            this.buildChooser(screen, ui);
            return;
        }

        SealConfig config = this.config();
        AttributeFilterState attributes = config.attributes();
        ItemStack reference = attributes.referenceStack();
        Level level = screen.level();

        this.addTitle(Component.translatable("gui.principiamagica.seal.attributes.title"), SealLayout.TITLE_WIDTH);
        this.addModeButton(attributes);
        this.addReference(reference, config, screen);

        List<AttributeCandidate> candidates = candidates(reference, level);
        AttributeCandidate chosen = ui.candidate >= 0 && ui.candidate < candidates.size() ? candidates.get(ui.candidate) : null;
        this.addCandidates(reference, candidates, chosen, ui, screen);

        this.addRules(attributes.rules(), ui, screen, level);
    }

    private void addModeButton(AttributeFilterState attributes) {
        AttributeFilterMode next = AttributeFilterMode.values()[(attributes.mode().ordinal() + 1) % AttributeFilterMode.values().length];
        this.textButton(SealLayout.ATTRIBUTE_MODE, modeLabel(attributes.mode()), modeTooltip(attributes.mode()), true,
                () -> this.send(new SealAction(SealAction.Kind.ATTRIBUTE_MODE, 0, next.ordinal(), ItemStack.EMPTY)));
    }

    /**
     * The reference slot, its name and how many rules the seal has, and the display choice at the right, which shows what the seal shows now.
     */
    private void addReference(ItemStack reference, SealConfig config, SealScreen screen) {
        this.addFrame(SealLayout.REFERENCE_PANEL);
        this.addSlot(this.dropCell(SealLayout.REFERENCE_SLOT.x(), SealLayout.REFERENCE_SLOT.y(),
                stack -> new SealAction(SealAction.Kind.SET_REFERENCE, 0, 0, stack)), () -> reference);

        Component name = reference.isEmpty() ? Component.translatable("gui.principiamagica.seal.attributes.reference_empty") : reference.getHoverName();
        this.addText(SealLayout.REFERENCE_NAME, name, name);

        Component count = Component.translatable("gui.principiamagica.seal.attributes.count", config.attributes().rules().size(), SealConfig.MAX_RULES);
        this.addText(SealLayout.REFERENCE_COUNT, count, Component.translatable("gui.principiamagica.seal.attributes.count.tooltip"));

        ItemStack picked = screen.pickedDisplay().orElse(ItemStack.EMPTY);
        boolean held = screen.held();
        Component label = picked.isEmpty()
                ? Component.translatable(held ? "gui.principiamagica.seal.display.held_label" : "gui.principiamagica.seal.display.container")
                : picked.getHoverName();
        SealChoice choice = this.add(new SealChoice(this.x(SealLayout.DISPLAY_CHOICE.x()), this.y(SealLayout.DISPLAY_CHOICE.y()),
                SealLayout.DISPLAY_CHOICE.width(), SealLayout.DISPLAY_CHOICE.height(), () -> picked, GuiStyles.sprite("icon_contents"),
                Component.translatable("gui.principiamagica.seal.display.caption"), label, false,
                () -> screen.update(state -> state.displayChooser = true)));
        choice.explain(Component.translatable(held ? "gui.principiamagica.seal.display.tooltip.held" : "gui.principiamagica.seal.display.tooltip"));
    }

    /**
     * The candidate column: the list, or a hint while there is no reference item, and the Add and Not buttons for the selected candidate.
     */
    private void addCandidates(ItemStack reference, List<AttributeCandidate> candidates, AttributeCandidate chosen, SealScreen.Ui ui,
                               SealScreen screen) {
        this.addFrame(SealLayout.CANDIDATE_PANEL);
        SealLayout.Box list = SealLayout.CANDIDATE_LIST;
        if (reference.isEmpty()) {
            this.add(new LabelWidget(this.x(list.x()), this.y(list.y()), list.width(), list.height(),
                    () -> Component.translatable("gui.principiamagica.seal.attributes.hint"))
                    .withStyle(this.style));
        } else {
            List<CandidateChoice> choices = new ArrayList<>();
            for (int index = 0; index < candidates.size(); index++) {
                choices.add(new CandidateChoice(index, candidates.get(index)));
            }
            ScrollListWidget<CandidateChoice> widget = this.add(screen.keepScrolling(SealScreen.Scrolling.CANDIDATES, this.x(list.x()),
                    this.y(list.y()), () -> new ScrollListWidget<CandidateChoice>(this.x(list.x()), this.y(list.y()),
                    list.width(), list.height(), SealLayout.CANDIDATE_ROW_HEIGHT,
                    (graphics, choice, row, x, y, width, height, hovered, textColor) -> drawRow(graphics, choice.candidate().label(), null, x, y,
                            width, height, hovered || choice.index() == ui.candidate, textColor),
                    choice -> screen.update(state -> state.candidate = choice.index()))
                    .withStyle(this.style)
                    .withTooltips(choice -> tooltip(choice.candidate().rule(), choice.candidate().label()))));
            widget.setEntries(choices);
        }

        boolean canAdd = chosen != null && this.config().attributes().rules().size() < SealConfig.MAX_RULES;
        this.textButton(SealLayout.CANDIDATE_ADD, Component.translatable("gui.principiamagica.seal.attributes.add_rule"),
                Component.translatable("gui.principiamagica.seal.attributes.add_rule.tooltip"), canAdd,
                () -> this.send(new SealAction(SealAction.Kind.ADD_RULE, 0, 0, ItemStack.EMPTY, Optional.of(chosen.rule()))));

        this.textButton(SealLayout.CANDIDATE_NOT, Component.translatable("gui.principiamagica.seal.attributes.add_not"),
                Component.translatable("gui.principiamagica.seal.attributes.add_not.tooltip"), canAdd,
                () -> this.send(new SealAction(SealAction.Kind.ADD_RULE, 0, 0, ItemStack.EMPTY,
                        Optional.of(new AttributeRule(chosen.rule().typeId(), chosen.rule().payload(), true)))));
    }

    /**
     * The rule column: the scrolling list of rules, and the Is or Is not and Remove buttons of the selected rule.
     */
    private void addRules(List<AttributeRule> rules, SealScreen.Ui ui, SealScreen screen, Level level) {
        this.addFrame(SealLayout.RULE_PANEL);
        SealLayout.Box list = SealLayout.RULE_LIST;

        if (rules.isEmpty()) {
            this.add(new LabelWidget(this.x(list.x()), this.y(list.y()), list.width(), list.height(),
                    () -> Component.translatable("gui.principiamagica.seal.attributes.no_rules"))
                    .withStyle(this.style));
        } else {
            List<RuleChoice> choices = new ArrayList<>();
            for (int index = 0; index < rules.size(); index++) {
                AttributeRule rule = rules.get(index);
                Component text = describe(rule, level);
                Component label = rule.inverted() ? Component.translatable("gui.principiamagica.seal.attributes.not_rule", text) : text;
                choices.add(new RuleChoice(index, rule, label));
            }

            ScrollListWidget<RuleChoice> widget = this.add(screen.keepScrolling(SealScreen.Scrolling.RULES, this.x(list.x()), this.y(list.y()),
                    () -> new ScrollListWidget<RuleChoice>(this.x(list.x()), this.y(list.y()), list.width(),
                    list.height(), SealLayout.RULE_ROW_HEIGHT,
                    (graphics, choice, row, x, y, width, height, hovered, textColor) -> drawRow(graphics, choice.label(), null, x, y, width,
                            height, hovered || choice.index() == ui.rule, textColor),
                    choice -> screen.update(state -> state.rule = choice.index()))
                    .withStyle(this.style)
                    .withTooltips(choice -> tooltip(choice.rule(), choice.label()))));
            widget.setEntries(choices);
            if (rules.size() > ui.seenRules) {
                // A rule is added at the end of the list, so scrolling to the end brings the new rule into view.
                widget.scrollBy(Float.MAX_VALUE);
            }
        }
        ui.seenRules = rules.size();

        boolean hasSelection = ui.rule >= 0 && ui.rule < rules.size();
        boolean inverted = hasSelection && rules.get(ui.rule).inverted();
        int selected = ui.rule;
        this.textButton(SealLayout.RULE_INVERT, Component.translatable(inverted ? IS_NOT : IS),
                Component.translatable(inverted ? IS_NOT_TOOLTIP : IS_TOOLTIP), hasSelection,
                () -> this.send(new SealAction(SealAction.Kind.INVERT_RULE, selected, 0, ItemStack.EMPTY)));
        this.textButton(SealLayout.RULE_REMOVE, Component.translatable("gui.principiamagica.seal.items.remove"),
                Component.translatable("gui.principiamagica.seal.remove.tooltip"), hasSelection, () -> {
                    screen.update(state -> state.rule = -1);
                    this.send(new SealAction(SealAction.Kind.REMOVE_RULE, selected, 0, ItemStack.EMPTY));
                });
        this.textButton(SealLayout.RULE_CLEAR, Component.translatable("gui.principiamagica.seal.attributes.clear_rules"),
                Component.translatable("gui.principiamagica.seal.attributes.clear_rules.tooltip"), !rules.isEmpty(), () -> {
                    screen.update(state -> state.rule = -1);
                    this.send(new SealAction(SealAction.Kind.CLEAR_RULES, 0, 0, ItemStack.EMPTY));
                });
    }

    /**
     * The display chooser: the search, the container option, one line of hint, and the grid of items that pass the rules. The grid's entries
     * come from the screen, which matches them over ticks while the chooser is open.
     */
    private void buildChooser(SealScreen screen, SealScreen.Ui ui) {
        SealConfig config = this.config();
        this.addTitle(Component.translatable("gui.principiamagica.seal.display.title"), SealLayout.BACK_BUTTON.x() - SealLayout.PAD);
        this.textButton(SealLayout.BACK_BUTTON, Component.translatable("gui.principiamagica.seal.nav.back"),
                Component.translatable("gui.principiamagica.seal.nav.back.tooltip"), true, () -> screen.update(state -> state.displayChooser = false));
        this.addFrame(SealLayout.PAGE);

        SealLayout.Box search = SealLayout.CHOOSER_SEARCH;
        EditBox box = this.add(new EditBox(Minecraft.getInstance().font, this.x(search.x()), this.y(search.y()), search.width(), search.height(),
                Component.translatable("gui.principiamagica.seal.display.search")));
        box.setHint(Component.translatable("gui.principiamagica.seal.display.search.hint"));
        box.setMaxLength(48);
        box.setValue(ui.search);
        box.setResponder(screen::searchChanged);

        SealLayout.Box option = SealLayout.CHOOSER_OPTION;
        this.add(new SealChoice(this.x(option.x()), this.y(option.y()), option.width(), option.height(), () -> ItemStack.EMPTY,
                GuiStyles.sprite("icon_contents"), null, Component.translatable("gui.principiamagica.seal.display.container"),
                config.shown().isEmpty(), () -> {
            this.send(new SealAction(SealAction.Kind.SET_DISPLAY, 0, 0, ItemStack.EMPTY));
            screen.update(state -> state.displayChooser = false);
        }))
                .explain(Component.translatable("gui.principiamagica.seal.display.container.tooltip"));

        SealLayout.Box hint = SealLayout.CHOOSER_HINT;
        this.add(new LabelWidget(this.x(hint.x()), this.y(hint.y()), hint.width(), hint.height(), () -> screen.chooserHint())
                .withStyle(this.style)
                .withMaxLines(1));

        SealLayout.Box grid = SealLayout.CHOOSER_GRID;
        ItemStack shown = config.shown();
        int gridX = this.x(grid.x());
        int gridY = this.y(grid.y());
        SealItemGrid items = screen.keepScrolling(SealScreen.Scrolling.CHOOSER, gridX, gridY, () -> new SealItemGrid(gridX, gridY,
                SealLayout.PICKER_COLUMNS, SealLayout.CHOOSER_ROWS, stack -> {
            this.send(new SealAction(SealAction.Kind.SET_DISPLAY, 0, 0, stack));
            screen.update(state -> state.displayChooser = false);
        }));
        items.setHighlighted(stack -> !shown.isEmpty() && ItemStack.isSameItemSameComponents(stack, shown));
        items.setEntries(screen.chooserEntries());
        items.widgets().forEach(this::add);
        screen.setChooserGrid(items);
    }

    /**
     * @return the candidates of every attribute type the library has for the reference item, in the library's order
     */
    static List<AttributeCandidate> candidates(ItemStack reference, Level level) {
        List<AttributeCandidate> candidates = new ArrayList<>();
        if (reference.isEmpty() || level == null) {
            return candidates;
        }

        for (ItemAttributeType type : ItemAttributes.all()) {
            for (AttributeCandidate candidate : type.collectCandidates(reference, level)) {
                Identifier tag = tagId(candidate.rule());
                candidates.add(tag == null ? candidate : new AttributeCandidate(candidate.rule(), Component.translatable(IN_TAG, SealTags.text(tag))));
            }
        }

        return candidates;
    }

    /**
     * @return the tag a rule matches, or null if the rule is not a tag rule. The library's own tag text shows the raw id, so the seal names tags itself.
     */
    private static @Nullable Identifier tagId(AttributeRule rule) {
        if (!rule.typeId().equals(TAG_TYPE.id())) {
            return null;
        }

        return Identifier.tryParse(rule.payload().copyTag().getString("id").orElse(""));
    }

    /**
     * @return the tooltip of a rule or candidate: the full tag id for a tag, otherwise the label itself
     */
    private static Component tooltip(AttributeRule rule, Component label) {
        Identifier tag = tagId(rule);
        return tag == null ? label : Component.translatable(IN_TAG_TOOLTIP, tag.toString());
    }

    /**
     * @return the rule's description without its invert, which the toggle shows
     */
    private static Component describe(AttributeRule rule, Level level) {
        Identifier tag = tagId(rule);
        if (tag != null) {
            return Component.translatable(IN_TAG, SealTags.text(tag));
        }

        ItemAttributeType type = ItemAttributes.get(rule.typeId());
        if (type == null || level == null) {
            return Component.literal(rule.typeId().toString());
        }

        return type.describe(rule.payload(), level.registryAccess(), false);
    }

    private static Component modeLabel(AttributeFilterMode mode) {
        return switch (mode) {
            case MATCH_ANY -> Component.translatable("gui.principiamagica.seal.attributes.match_any");
            case MATCH_ALL -> Component.translatable("gui.principiamagica.seal.attributes.match_all");
            case DENY -> Component.translatable("gui.principiamagica.seal.attributes.deny");
        };
    }

    private static Component modeTooltip(AttributeFilterMode mode) {
        return switch (mode) {
            case MATCH_ANY -> Component.translatable("gui.principiamagica.seal.attributes.match_any.tooltip");
            case MATCH_ALL -> Component.translatable("gui.principiamagica.seal.attributes.match_all.tooltip");
            case DENY -> Component.translatable("gui.principiamagica.seal.attributes.deny.tooltip");
        };
    }
}
