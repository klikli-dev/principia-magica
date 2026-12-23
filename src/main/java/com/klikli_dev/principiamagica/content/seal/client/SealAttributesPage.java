// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterMode;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterState;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeRule;
import com.klikli_dev.principiamagica.content.seal.SealAction;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealEdits;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/**
 * The Attributes page: a reference item, the match mode, and the rules. The reference's tags are listed on the left, and each adds a rule that
 * the candidate is in that tag. The rules are on the right, each can be inverted or removed.
 */
final class SealAttributesPage extends SealPage {

    private static final int ROW_Y = 32;
    private static final int ROW_STEP = 19;
    private static final int BUTTON_HEIGHT = 17;
    private static final int LEFT_COLUMN_WIDTH = 100;
    private static final int RIGHT_COLUMN_X = 106;

    SealAttributesPage(SealScreen screen, ContentRect bounds, StyleContext style) {
        super(screen, bounds, style, Component.translatable("gui.principiamagica.seal.tab.attributes"), new ItemStack(Items.NAME_TAG));
        SealConfig config = this.config();
        AttributeFilterState attributes = config.attributes();
        this.addTitle(Component.translatable("gui.principiamagica.seal.attributes.title"));

        this.addGhost(0, 12, () -> ItemStack.EMPTY, () -> new SealAction(SealAction.Kind.SET_REFERENCE, 0, 0, this.screen.cursorStack()));
        this.add(Button.builder(modeLabel(attributes.mode()), button -> this.send(new SealAction(SealAction.Kind.ATTRIBUTE_MODE, 0, nextMode(attributes.mode()), ItemStack.EMPTY)))
                .bounds(this.x(22), this.y(12), 120, 18)
                .build());

        List<TagKey<Item>> tags = attributes.referenceStack().isEmpty() ? List.of() : SealEdits.referenceTags(attributes.referenceStack());
        if (tags.isEmpty()) {
            this.add(new LabelWidget(this.x(0), this.y(ROW_Y), LEFT_COLUMN_WIDTH, 40, () -> Component.translatable("gui.principiamagica.seal.attributes.hint"))
                    .withStyle(style));
        }

        for (int index = 0; index < tags.size() && index < SealConfig.MAX_RULES; index++) {
            int tagIndex = index;
            TagKey<Item> tag = tags.get(index);
            this.add(Button.builder(Component.translatable("gui.principiamagica.seal.attributes.add", tagName(tag)),
                            button -> this.send(new SealAction(SealAction.Kind.ADD_TAG_RULE, 0, tagIndex, ItemStack.EMPTY)))
                    .bounds(this.x(0), this.y(ROW_Y + index * ROW_STEP), LEFT_COLUMN_WIDTH, BUTTON_HEIGHT)
                    .build());
        }

        List<AttributeRule> rules = attributes.rules();
        for (int index = 0; index < rules.size(); index++) {
            AttributeRule rule = rules.get(index);
            int ruleIndex = index;
            int rowY = this.y(ROW_Y + index * ROW_STEP);
            String name = ruleName(rule);
            Component label = Component.translatable(rule.inverted() ? "gui.principiamagica.seal.attributes.not" : "gui.principiamagica.seal.attributes.is", name);
            this.add(Button.builder(label, button -> this.send(new SealAction(SealAction.Kind.INVERT_RULE, ruleIndex, 0, ItemStack.EMPTY)))
                    .bounds(this.x(RIGHT_COLUMN_X), rowY, 74, BUTTON_HEIGHT)
                    .build());
            this.add(Button.builder(Component.translatable("gui.principiamagica.seal.remove"), button -> this.send(new SealAction(SealAction.Kind.REMOVE_RULE, ruleIndex, 0, ItemStack.EMPTY)))
                    .bounds(this.x(RIGHT_COLUMN_X + 76), rowY, 20, BUTTON_HEIGHT)
                    .build());
        }
    }

    private static Component modeLabel(AttributeFilterMode mode) {
        return switch (mode) {
            case MATCH_ANY -> Component.translatable("gui.principiamagica.seal.attributes.match_any");
            case MATCH_ALL -> Component.translatable("gui.principiamagica.seal.attributes.match_all");
            case DENY -> Component.translatable("gui.principiamagica.seal.attributes.deny");
        };
    }

    private static int nextMode(AttributeFilterMode mode) {
        return (mode.ordinal() + 1) % AttributeFilterMode.values().length;
    }

    private static String tagName(TagKey<Item> tag) {
        return tag.location().getPath();
    }

    private static String ruleName(AttributeRule rule) {
        String id = rule.payload().copyTag().getStringOr("id", "");
        int colon = id.indexOf(':');
        return colon >= 0 ? id.substring(colon + 1) : id;
    }
}
