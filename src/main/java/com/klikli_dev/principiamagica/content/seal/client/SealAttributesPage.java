// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.widget.GuiSpriteWidget;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeCandidate;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterMode;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterState;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeRule;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.ItemAttributeType;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.ItemAttributes;
import com.klikli_dev.codedefinedgui.premade.filter.widget.AttributeRuleSummaryWidget;
import com.klikli_dev.codedefinedgui.premade.filter.widget.AttributeSelectionWidget;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.seal.SealAction;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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

    SealAttributesPage(SealScreen screen, ContentRect bounds, StyleContext style) {
        super(screen, bounds, style, Component.translatable("gui.principiamagica.seal.tab.attributes"), new ItemStack(Items.NAME_TAG));
        SealConfig config = this.config();
        AttributeFilterState attributes = config.attributes();
        SealScreen.Ui ui = screen.ui();
        ItemStack reference = attributes.referenceStack();
        Level level = screen.level();

        this.addTitle(Component.translatable("gui.principiamagica.seal.attributes.title"), SealLayout.CONTENT_WIDTH);
        this.addReference(reference, attributes, screen);

        List<AttributeCandidate> candidates = candidates(reference, level);
        this.addCandidates(reference, candidates, ui, screen);
        AttributeCandidate chosen = ui.candidate >= 0 && ui.candidate < candidates.size() ? candidates.get(ui.candidate) : null;
        this.addCandidateButtons(chosen, attributes.rules().size());

        this.addRules(attributes.rules(), ui, screen, level);
    }

    private void addReference(ItemStack reference, AttributeFilterState attributes, SealScreen screen) {
        SealLayout.Box panel = SealLayout.REFERENCE_PANEL;
        this.add(new GuiSpriteWidget(this.x(panel.x()), this.y(panel.y()), panel.width(), panel.height(), GuiStyles.sprite("inset")));
        this.addSlot(this.dropCell(SealLayout.REFERENCE_SLOT.x(), SealLayout.REFERENCE_SLOT.y(),
                stack -> new SealAction(SealAction.Kind.SET_REFERENCE, 0, 0, stack)), () -> reference);

        SealLayout.Box mode = SealLayout.MODE_ATTRIBUTE;
        AttributeFilterMode next = AttributeFilterMode.values()[(attributes.mode().ordinal() + 1) % AttributeFilterMode.values().length];
        this.add(Button.builder(modeLabel(attributes.mode()),
                        button -> this.send(new SealAction(SealAction.Kind.ATTRIBUTE_MODE, 0, next.ordinal(), ItemStack.EMPTY)))
                .bounds(this.x(mode.x()), this.y(mode.y()), mode.width(), mode.height())
                .build());

        SealLayout.Box summary = SealLayout.SUMMARY;
        this.add(new AttributeRuleSummaryWidget(this.x(summary.x()), this.y(summary.y()), GuiStyles.sprite("cartouche"),
                () -> screen.config().attributes().rules().size(), () -> screen.config().attributes().referenceStack()));
    }

    /**
     * The candidate list, or a hint while there is no reference item.
     */
    private void addCandidates(ItemStack reference, List<AttributeCandidate> candidates, SealScreen.Ui ui, SealScreen screen) {
        SealLayout.Box panel = SealLayout.CANDIDATE_PANEL;
        this.add(new GuiSpriteWidget(this.x(panel.x()), this.y(panel.y()), panel.width(), panel.height(), GuiStyles.sprite("inset")));

        SealLayout.Box list = SealLayout.CANDIDATE_LIST;
        if (reference.isEmpty()) {
            this.add(new LabelWidget(this.x(list.x()), this.y(list.y()), list.width(), list.height(),
                    () -> Component.translatable("gui.principiamagica.seal.attributes.hint"))
                    .withStyle(this.style));
            return;
        }

        this.add(new AttributeSelectionWidget(this.x(list.x()), this.y(list.y()), list.width(), list.height(),
                () -> candidates,
                () -> ui.candidate,
                index -> screen.update(state -> state.candidate = index)));
    }

    private void addCandidateButtons(AttributeCandidate chosen, int ruleCount) {
        boolean canAdd = chosen != null && ruleCount < SealConfig.MAX_RULES;
        SealLayout.Box add = SealLayout.ADD_BUTTON;
        this.add(Button.builder(Component.translatable("gui.principiamagica.seal.attributes.add_rule"),
                        button -> this.send(new SealAction(SealAction.Kind.ADD_RULE, 0, 0, ItemStack.EMPTY, Optional.of(chosen.rule()))))
                .bounds(this.x(add.x()), this.y(add.y()), add.width(), add.height())
                .build()).active = canAdd;

        SealLayout.Box inverted = SealLayout.ADD_INVERTED_BUTTON;
        this.add(Button.builder(Component.translatable("gui.principiamagica.seal.attributes.add_not"),
                        button -> this.send(new SealAction(SealAction.Kind.ADD_RULE, 0, 0, ItemStack.EMPTY,
                                Optional.of(new AttributeRule(chosen.rule().typeId(), chosen.rule().payload(), true)))))
                .bounds(this.x(inverted.x()), this.y(inverted.y()), inverted.width(), inverted.height())
                .build()).active = canAdd;
    }

    /**
     * The rules, scrolled to the shown rows. Each row has the rule's description, its invert toggle and its remove button.
     */
    private void addRules(List<AttributeRule> rules, SealScreen.Ui ui, SealScreen screen, Level level) {
        SealLayout.Box panel = SealLayout.RULE_PANEL;
        this.add(new GuiSpriteWidget(this.x(panel.x()), this.y(panel.y()), panel.width(), panel.height(), GuiStyles.sprite("inset")));

        if (rules.isEmpty()) {
            this.add(new LabelWidget(this.x(SealLayout.RULE_X), this.y(SealLayout.RULE_Y), SealLayout.RULE_LABEL_WIDTH + 40, 40,
                    () -> Component.translatable("gui.principiamagica.seal.attributes.no_rules"))
                    .withStyle(this.style));
        }

        int maxScroll = Math.max(0, rules.size() - SealLayout.RULE_ROWS);
        int scroll = Math.min(Math.max(0, ui.ruleScroll), maxScroll);
        for (int row = 0; row < SealLayout.RULE_ROWS && scroll + row < rules.size(); row++) {
            int ruleIndex = scroll + row;
            AttributeRule rule = rules.get(ruleIndex);
            int rowY = SealLayout.ruleRowY(row);
            Component text = describe(rule, level);
            this.add(new LabelWidget(this.x(SealLayout.RULE_X), this.y(rowY), SealLayout.RULE_LABEL_WIDTH, SealLayout.BUTTON_HEIGHT, () -> text)
                    .withStyle(this.style)
                    .withMaxLines(1));

            this.add(Button.builder(Component.translatable(rule.inverted() ? "gui.principiamagica.seal.attributes.not" : "gui.principiamagica.seal.attributes.in"),
                            button -> this.send(new SealAction(SealAction.Kind.INVERT_RULE, ruleIndex, 0, ItemStack.EMPTY)))
                    .bounds(this.x(SealLayout.RULE_INVERT_X), this.y(rowY), SealLayout.RULE_INVERT_WIDTH, SealLayout.BUTTON_HEIGHT)
                    .build());
            this.add(Button.builder(Component.translatable("gui.principiamagica.seal.remove"),
                            button -> this.send(new SealAction(SealAction.Kind.REMOVE_RULE, ruleIndex, 0, ItemStack.EMPTY)))
                    .bounds(this.x(SealLayout.RULE_REMOVE_X), this.y(rowY), SealLayout.RULE_SMALL_WIDTH, SealLayout.BUTTON_HEIGHT)
                    .build());
        }

        SealLayout.Box up = SealLayout.RULE_UP;
        this.add(Button.builder(Component.translatable("gui.principiamagica.seal.nav.up"), button -> screen.update(state -> state.ruleScroll = scroll - 1))
                .bounds(this.x(up.x()), this.y(up.y()), up.width(), up.height())
                .build()).active = scroll > 0;
        SealLayout.Box down = SealLayout.RULE_DOWN;
        this.add(Button.builder(Component.translatable("gui.principiamagica.seal.nav.down"), button -> screen.update(state -> state.ruleScroll = scroll + 1))
                .bounds(this.x(down.x()), this.y(down.y()), down.width(), down.height())
                .build()).active = scroll < maxScroll;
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
            candidates.addAll(type.collectCandidates(reference, level));
        }

        return candidates;
    }

    /**
     * @return the rule's description without its invert, which the toggle shows
     */
    private static Component describe(AttributeRule rule, Level level) {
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
}
