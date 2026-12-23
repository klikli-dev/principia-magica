// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeCandidate;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterMode;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterState;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeRule;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.ItemAttributeType;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.ItemAttributes;
import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterMode;
import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterState;
import com.klikli_dev.principiamagica.content.seal.SealConfig.AttributeSettings;
import com.klikli_dev.principiamagica.content.seal.SealConfig.ItemsSettings;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The edits of a seal's settings. Every edit is checked here, on the server, against the config and the world: an edit of the other kind is
 * refused, indices must exist, the entry and rule limits must hold, and an attribute rule must be one the library offers for the reference
 * item. A rejected edit leaves the config as it was.
 */
public final class SealEdits {

    private SealEdits() {
    }

    /**
     * @return the config after the action, or empty if the action is not valid for the config: an edit of another kind, or one the config refuses
     */
    public static Optional<SealConfig> apply(SealConfig config, SealAction action, Level level) {
        if (action.kind().sealKind() != config.kind()) {
            return Optional.empty();
        }

        return switch (action.kind()) {
            case NONE -> Optional.empty();
            case ITEMS_MODE -> config instanceof ItemsSettings items ? itemsMode(items, action.value()) : Optional.empty();
            case RESPECT_DATA -> config instanceof ItemsSettings items ? respectData(items, action.value()) : Optional.empty();
            case SET_ITEM -> config instanceof ItemsSettings items ? setItem(items, action.index(), action.stack()) : Optional.empty();
            case SET_REFERENCE -> config instanceof AttributeSettings attributes
                    ? Optional.of(attributes.withAttributes(withReferenceStack(attributes.attributes(), action.stack()))) : Optional.empty();
            case ATTRIBUTE_MODE -> config instanceof AttributeSettings attributes ? attributeMode(attributes, action.value()) : Optional.empty();
            case ADD_RULE -> config instanceof AttributeSettings attributes ? addRule(attributes, action.rule(), level) : Optional.empty();
            case REMOVE_RULE -> config instanceof AttributeSettings attributes ? removeRule(attributes, action.index()) : Optional.empty();
            case INVERT_RULE -> config instanceof AttributeSettings attributes ? invertRule(attributes, action.index()) : Optional.empty();
            case SET_DISPLAY -> config instanceof AttributeSettings attributes ? setDisplay(attributes, action.stack(), level) : Optional.empty();
            case CLEAR_RULES -> config instanceof AttributeSettings attributes ? clearRules(attributes) : Optional.empty();
            case SET_STOCK -> config instanceof ItemsSettings items ? setStock(items, action.index(), action.value()) : Optional.empty();
        };
    }

    /**
     * Sets the amount an Items entry keeps in stock. The entry must hold an item, so a target never points at an empty slot, and the amount must
     * be within the stock limit. Zero clears the target.
     */
    private static Optional<SealConfig> setStock(ItemsSettings config, int index, int amount) {
        if (!inRange(index, SealConfig.MAX_ENTRIES) || !inRange(amount, SealConfig.MAX_STOCK + 1)) {
            return Optional.empty();
        }

        if (amount > 0 && SealConfig.itemSlots(config.items()).get(index).isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(config.withStock(index, amount));
    }

    /**
     * The shown item is a single item that passes the attribute settings of the seal, the same match the sorting uses. An empty stack clears it,
     * which always works. A pick needs rules to pass, since without rules there is nothing to choose by.
     */
    private static Optional<SealConfig> setDisplay(AttributeSettings config, ItemStack stack, Level level) {
        if (stack.isEmpty()) {
            return Optional.of(config.withShown(ItemStack.EMPTY));
        }

        AttributeFilterState attributes = config.attributes();
        if (attributes.rules().isEmpty()) {
            return Optional.empty();
        }

        ItemStack picked = stack.copyWithCount(1);
        if (!SealConfig.matchesAttributes(attributes, picked, level)) {
            return Optional.empty();
        }

        return Optional.of(config.withShown(picked));
    }

    /**
     * Sets the Items mode to allow or deny; the value is the {@link ListFilterMode} ordinal.
     */
    private static Optional<SealConfig> itemsMode(ItemsSettings config, int value) {
        if (!inRange(value, ListFilterMode.values().length)) {
            return Optional.empty();
        }

        ListFilterState items = config.items();
        return Optional.of(config.withItems(new ListFilterState(items.entries(), ListFilterMode.values()[value], items.respectDataComponents())));
    }

    /**
     * Sets whether Items entries match the data components of their item; the value is 1 to respect the data and 0 to ignore it.
     */
    private static Optional<SealConfig> respectData(ItemsSettings config, int value) {
        if (!inRange(value, 2)) {
            return Optional.empty();
        }

        ListFilterState items = config.items();
        return Optional.of(config.withItems(new ListFilterState(items.entries(), items.mode(), value == 1)));
    }

    /**
     * Sets an entry slot to one item of the stack, or clears it if the stack is empty. Like the library's filter slots, a slot takes any item,
     * including one already in another slot.
     */
    private static Optional<SealConfig> setItem(ItemsSettings config, int index, ItemStack stack) {
        if (!inRange(index, SealConfig.MAX_ENTRIES)) {
            return Optional.empty();
        }

        // A cleared or retyped entry takes its stock target with it: the target was for the item it held. Setting the same item keeps it.
        ItemStack previous = SealConfig.itemSlots(config.items()).get(index);
        ItemsSettings changed = config.withItems(SealConfig.withItemSlot(config.items(), index, stack));
        boolean sameItem = !stack.isEmpty() && ItemStack.isSameItem(previous, stack);
        return Optional.of(sameItem ? changed : changed.withStock(index, 0));
    }

    private static ItemStack withReference(ItemStack stack) {
        return stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
    }

    private static AttributeFilterState withReferenceStack(AttributeFilterState attributes, ItemStack stack) {
        return new AttributeFilterState(withReference(stack), attributes.mode(), attributes.rules());
    }

    private static Optional<SealConfig> attributeMode(AttributeSettings config, int value) {
        if (!inRange(value, AttributeFilterMode.values().length)) {
            return Optional.empty();
        }

        AttributeFilterState attributes = config.attributes();
        return Optional.of(config.withAttributes(new AttributeFilterState(attributes.referenceStack(), AttributeFilterMode.values()[value], attributes.rules())));
    }

    /**
     * A rule is kept if the library offers it for the reference item: the same attribute type and payload as one of its candidates. The
     * inverted flag is the player's choice. A rule is kept once, and at most {@link SealConfig#MAX_RULES} are kept.
     */
    private static Optional<SealConfig> addRule(AttributeSettings config, Optional<AttributeRule> rule, Level level) {
        AttributeFilterState attributes = config.attributes();
        ItemStack reference = attributes.referenceStack();
        if (rule.isEmpty() || reference.isEmpty() || attributes.rules().size() >= SealConfig.MAX_RULES) {
            return Optional.empty();
        }

        AttributeRule candidate = rule.get();
        if (!offeredFor(reference, candidate, level)) {
            return Optional.empty();
        }

        if (attributes.rules().contains(candidate)) {
            return Optional.empty();
        }

        List<AttributeRule> rules = new ArrayList<>(attributes.rules());
        rules.add(candidate);
        return Optional.of(config.withAttributes(new AttributeFilterState(attributes.referenceStack(), attributes.mode(), rules)));
    }

    private static Optional<SealConfig> removeRule(AttributeSettings config, int index) {
        AttributeFilterState attributes = config.attributes();
        if (!inRange(index, attributes.rules().size())) {
            return Optional.empty();
        }

        List<AttributeRule> rules = new ArrayList<>(attributes.rules());
        rules.remove(index);
        return Optional.of(config.withAttributes(new AttributeFilterState(attributes.referenceStack(), attributes.mode(), rules)));
    }

    /**
     * Removes every rule in one edit. Without rules the display falls back to the container, and a shown item is kept dormant, see
     * {@link AttributeSettings#pickedDisplay}. Clearing a seal that has no rules changes nothing.
     */
    private static Optional<SealConfig> clearRules(AttributeSettings config) {
        AttributeFilterState attributes = config.attributes();
        if (attributes.rules().isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(config.withAttributes(new AttributeFilterState(attributes.referenceStack(), attributes.mode(), List.of())));
    }

    private static Optional<SealConfig> invertRule(AttributeSettings config, int index) {
        AttributeFilterState attributes = config.attributes();
        if (!inRange(index, attributes.rules().size())) {
            return Optional.empty();
        }

        AttributeRule rule = attributes.rules().get(index);
        List<AttributeRule> rules = new ArrayList<>(attributes.rules());
        rules.set(index, new AttributeRule(rule.typeId(), rule.payload(), !rule.inverted()));
        return Optional.of(config.withAttributes(new AttributeFilterState(attributes.referenceStack(), attributes.mode(), rules)));
    }

    /**
     * @return true if the library offers a rule with the same type and payload for the reference item, whatever its inverted flag
     */
    static boolean offeredFor(ItemStack reference, AttributeRule rule, Level level) {
        for (ItemAttributeType type : ItemAttributes.all()) {
            for (AttributeCandidate candidate : type.collectCandidates(reference, level)) {
                AttributeRule offered = candidate.rule();
                if (offered.typeId().equals(rule.typeId()) && offered.payload().equals(rule.payload())) {
                    return true;
                }
            }
        }

        return false;
    }

    private static boolean inRange(int index, int size) {
        return index >= 0 && index < size;
    }
}
