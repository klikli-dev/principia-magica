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
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The Attributes page: a reference item, the match mode, and the rules. The candidates on the left are the rules the library offers for the
 * reference item, for every attribute type it has: item tags, standard attributes, enchantments and the rest. Add takes the selected candidate,
 * and Not takes it inverted. The rules on the right are scrolled, and each can be inverted or removed. The server accepts a rule only if the
 * library offers it for the reference.
 */
final class SealAttributesPage extends SealPage {

    /**
     * A candidate with its index in the list, which the selection keeps.
     */
    private record CandidateChoice(int index, AttributeCandidate candidate) {
    }

    private static final ItemTagAttributeType TAG_TYPE = new ItemTagAttributeType();
    private static final String IN_TAG = "gui.principiamagica.seal.attributes.in_tag";
    private static final String IN_TAG_TOOLTIP = "gui.principiamagica.seal.attributes.in_tag.tooltip";
    private static final String IS = "gui.principiamagica.seal.attributes.is";
    private static final String IS_TOOLTIP = "gui.principiamagica.seal.attributes.is.tooltip";
    private static final String IS_NOT = "gui.principiamagica.seal.attributes.is_not";
    private static final String IS_NOT_TOOLTIP = "gui.principiamagica.seal.attributes.is_not.tooltip";

    SealAttributesPage(SealScreen screen, ContentRect bounds, StyleContext style) {
        super(screen, bounds, style, Component.translatable("gui.principiamagica.seal.tab.attributes"), GuiStyles.sprite("icon_seal_attributes"));
        SealConfig config = this.config();
        AttributeFilterState attributes = config.attributes();
        SealScreen.Ui ui = screen.ui();
        ItemStack reference = attributes.referenceStack();
        Level level = screen.level();

        this.addTitle(Component.translatable("gui.principiamagica.seal.attributes.title"), SealLayout.TITLE_WIDTH);
        this.addModeButton(attributes, screen);
        this.addReference(reference, attributes);

        List<AttributeCandidate> candidates = candidates(reference, level);
        AttributeCandidate chosen = ui.candidate >= 0 && ui.candidate < candidates.size() ? candidates.get(ui.candidate) : null;
        this.addCandidates(reference, candidates, chosen, ui, screen);

        this.addRules(attributes.rules(), ui, screen, level);
    }

    private void addModeButton(AttributeFilterState attributes, SealScreen screen) {
        AttributeFilterMode next = AttributeFilterMode.values()[(attributes.mode().ordinal() + 1) % AttributeFilterMode.values().length];
        this.textButton(SealLayout.ATTRIBUTE_MODE, modeLabel(attributes.mode()), modeTooltip(attributes.mode()), true,
                () -> this.send(new SealAction(SealAction.Kind.ATTRIBUTE_MODE, 0, next.ordinal(), ItemStack.EMPTY)));
    }

    /**
     * The reference slot, its name, and how many rules the seal has.
     */
    private void addReference(ItemStack reference, AttributeFilterState attributes) {
        this.addFrame(SealLayout.REFERENCE_PANEL);
        this.addSlot(this.dropCell(SealLayout.REFERENCE_SLOT.x(), SealLayout.REFERENCE_SLOT.y(),
                stack -> new SealAction(SealAction.Kind.SET_REFERENCE, 0, 0, stack)), () -> reference);

        Component name = reference.isEmpty() ? Component.translatable("gui.principiamagica.seal.attributes.reference_empty") : reference.getHoverName();
        this.addText(SealLayout.REFERENCE_NAME, name, name);

        Component count = Component.translatable("gui.principiamagica.seal.attributes.count", attributes.rules().size(), SealConfig.MAX_RULES);
        this.addText(SealLayout.REFERENCE_COUNT, count, Component.translatable("gui.principiamagica.seal.attributes.count.tooltip"));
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
            int selected = ui.candidate;
            ScrollListWidget<CandidateChoice> widget = this.add(new ScrollListWidget<CandidateChoice>(this.x(list.x()), this.y(list.y()),
                    list.width(), list.height(), SealLayout.CANDIDATE_ROW_HEIGHT,
                    (graphics, choice, row, x, y, width, height, hovered, textColor) -> drawRow(graphics, choice.candidate().label(), null, x, y,
                            width, height, hovered || choice.index() == selected, textColor),
                    choice -> screen.update(state -> state.candidate = choice.index()))
                    .withStyle(this.style)
                    .withTooltips(choice -> tooltip(choice.candidate().rule(), choice.candidate().label())));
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
     * The rule column: the rules that are shown, each with its description, its In or Not toggle and its remove button. The rule list scrolls with
     * the Up and Down buttons at its bottom.
     */
    private void addRules(List<AttributeRule> rules, SealScreen.Ui ui, SealScreen screen, Level level) {
        this.addFrame(SealLayout.RULE_PANEL);

        if (rules.isEmpty()) {
            this.add(new LabelWidget(this.x(SealLayout.RULE_X), this.y(SealLayout.RULE_Y), SealLayout.RULE_PANEL.width() - 2 * SealLayout.PAD,
                    SealLayout.RULE_ROW_HEIGHT * 3, () -> Component.translatable("gui.principiamagica.seal.attributes.no_rules"))
                    .withStyle(this.style));
        }

        int maxScroll = Math.max(0, rules.size() - SealLayout.RULE_ROWS);
        int scroll = Math.min(Math.max(0, ui.ruleScroll), maxScroll);
        for (int row = 0; row < SealLayout.RULE_ROWS && scroll + row < rules.size(); row++) {
            int ruleIndex = scroll + row;
            AttributeRule rule = rules.get(ruleIndex);
            int rowY = SealLayout.ruleRowY(row);
            Component text = describe(rule, level);
            this.addText(new SealLayout.Box(SealLayout.RULE_X, rowY, SealLayout.RULE_LABEL_WIDTH, SealLayout.RULE_ROW_HEIGHT), text,
                    tooltip(rule, text));

            boolean inverted = rule.inverted();
            this.textButton(new SealLayout.Box(SealLayout.RULE_INVERT_X, rowY, SealLayout.RULE_INVERT_WIDTH, SealLayout.RULE_ROW_HEIGHT),
                    Component.translatable(inverted ? IS_NOT : IS),
                    Component.translatable(inverted ? IS_NOT_TOOLTIP : IS_TOOLTIP),
                    true, () -> this.send(new SealAction(SealAction.Kind.INVERT_RULE, ruleIndex, 0, ItemStack.EMPTY)));
            this.textButton(new SealLayout.Box(SealLayout.RULE_REMOVE_X, rowY, SealLayout.RULE_REMOVE_WIDTH, SealLayout.RULE_ROW_HEIGHT),
                    Component.translatable("gui.principiamagica.seal.remove"),
                    Component.translatable("gui.principiamagica.seal.remove.tooltip"), true,
                    () -> this.send(new SealAction(SealAction.Kind.REMOVE_RULE, ruleIndex, 0, ItemStack.EMPTY)));
        }

        this.textButton(SealLayout.RULE_UP, Component.translatable("gui.principiamagica.seal.nav.up"),
                Component.translatable("gui.principiamagica.seal.attributes.up.tooltip"), scroll > 0,
                () -> screen.update(state -> state.ruleScroll = scroll - 1));
        this.textButton(SealLayout.RULE_DOWN, Component.translatable("gui.principiamagica.seal.nav.down"),
                Component.translatable("gui.principiamagica.seal.attributes.down.tooltip"), scroll < maxScroll,
                () -> screen.update(state -> state.ruleScroll = scroll + 1));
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
    private static Identifier tagId(AttributeRule rule) {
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
