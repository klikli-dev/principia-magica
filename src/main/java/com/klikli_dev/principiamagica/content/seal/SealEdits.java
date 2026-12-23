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
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The edits of a seal's settings. Every edit is checked here, on the server, against the config and the world: indices must exist, the mode
 * must be a known one, the entry and rule limits must hold, a tag must belong to its item, an icon must be in its tag, and an attribute rule
 * must be one the library offers for the reference item. A rejected edit leaves the config as it was.
 */
public final class SealEdits {

    private SealEdits() {
    }

    /**
     * @return the config after the action, or empty if the action is not valid for the config
     */
    public static Optional<SealConfig> apply(SealConfig config, SealAction action, Level level) {
        return switch (action.kind()) {
            case NONE -> Optional.empty();
            case MODE -> mode(config, action.value());
            case RESPECT_COMPONENTS -> Optional.of(config.withRespectComponents(!config.respectComponents()));
            case ADD_ITEM -> addItem(config, action.stack());
            case REMOVE_ENTRY -> removeEntry(config, action.index());
            case TOGGLE_TAG -> toggleTag(config, action.index());
            case SET_ENTRY_TAG -> setEntryTag(config, action.index(), action.value());
            case SET_ICON -> setIcon(config, action.index(), action.stack());
            case SET_REFERENCE -> Optional.of(config.withAttributes(withReferenceStack(config.attributes(), action.stack())));
            case ATTRIBUTE_MODE -> attributeMode(config, action.value());
            case ADD_RULE -> addRule(config, action.rule(), level);
            case REMOVE_RULE -> removeRule(config, action.index());
            case INVERT_RULE -> invertRule(config, action.index());
            case SET_DISPLAY -> setDisplay(config, action.stack(), level);
            case CLEAR_RULES -> clearRules(config);
        };
    }

    /**
     * The shown item is a single item that passes the attribute settings of the seal, the same match the sorting uses. An empty stack clears it,
     * which always works. A pick needs rules to pass, since without rules there is nothing to choose by.
     */
    private static Optional<SealConfig> setDisplay(SealConfig config, ItemStack stack, Level level) {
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

    private static Optional<SealConfig> mode(SealConfig config, int value) {
        if (!inRange(value, SealMode.values().length)) {
            return Optional.empty();
        }

        return Optional.of(config.withMode(SealMode.values()[value]));
    }

    /**
     * An item entry for a single item of the stack. One entry per item and components, and at most {@link SealConfig#MAX_ENTRIES}.
     */
    private static Optional<SealConfig> addItem(SealConfig config, ItemStack stack) {
        if (stack.isEmpty() || config.entries().size() >= SealConfig.MAX_ENTRIES) {
            return Optional.empty();
        }

        SealEntry entry = SealEntry.ofItem(stack);
        boolean duplicate = config.entries().stream().anyMatch(existing -> existing.tag().isEmpty()
                && ItemStack.isSameItemSameComponents(existing.stack(), entry.stack()));
        if (duplicate) {
            return Optional.empty();
        }

        List<SealEntry> entries = new ArrayList<>(config.entries());
        entries.add(entry);
        return Optional.of(config.withEntries(entries));
    }

    private static Optional<SealConfig> removeEntry(SealConfig config, int index) {
        if (!inRange(index, config.entries().size())) {
            return Optional.empty();
        }

        List<SealEntry> entries = new ArrayList<>(config.entries());
        entries.remove(index);
        return Optional.of(config.withEntries(entries));
    }

    /**
     * An item entry becomes a tag entry of its item's first tag. A tag entry becomes an item entry of its icon item.
     */
    private static Optional<SealConfig> toggleTag(SealConfig config, int index) {
        if (!inRange(index, config.entries().size())) {
            return Optional.empty();
        }

        SealEntry entry = config.entries().get(index);
        if (entry.tag().isPresent()) {
            return Optional.of(replaceEntry(config, index, SealEntry.ofItem(entry.stack())));
        }

        List<TagKey<Item>> tags = referenceTags(entry.stack());
        if (tags.isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(replaceEntry(config, index, SealEntry.ofTag(tags.get(0), entry.stack())));
    }

    /**
     * The tag of a tag entry becomes the tag at the value, among the tags of its icon item. The icon stays, since it is in every tag of its item.
     */
    private static Optional<SealConfig> setEntryTag(SealConfig config, int index, int value) {
        if (!inRange(index, config.entries().size())) {
            return Optional.empty();
        }

        SealEntry entry = config.entries().get(index);
        if (entry.tag().isEmpty()) {
            return Optional.empty();
        }

        List<TagKey<Item>> tags = referenceTags(entry.stack());
        if (!inRange(value, tags.size())) {
            return Optional.empty();
        }

        return Optional.of(replaceEntry(config, index, SealEntry.ofTag(tags.get(value), entry.stack())));
    }

    /**
     * The icon of a tag entry becomes the stack, which must be an item of the entry's tag.
     */
    private static Optional<SealConfig> setIcon(SealConfig config, int index, ItemStack stack) {
        if (!inRange(index, config.entries().size()) || stack.isEmpty()) {
            return Optional.empty();
        }

        SealEntry entry = config.entries().get(index);
        Optional<TagKey<Item>> tag = entry.tag();
        if (tag.isEmpty() || !stack.is(tag.get())) {
            return Optional.empty();
        }

        return Optional.of(replaceEntry(config, index, SealEntry.ofTag(tag.get(), stack)));
    }

    private static ItemStack withReference(AttributeFilterState attributes, ItemStack stack) {
        return stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
    }

    private static AttributeFilterState withReferenceStack(AttributeFilterState attributes, ItemStack stack) {
        return new AttributeFilterState(withReference(attributes, stack), attributes.mode(), attributes.rules());
    }

    private static Optional<SealConfig> attributeMode(SealConfig config, int value) {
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
    private static Optional<SealConfig> addRule(SealConfig config, Optional<AttributeRule> rule, Level level) {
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

    private static Optional<SealConfig> removeRule(SealConfig config, int index) {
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
     * {@link SealConfig#pickedDisplay}. Clearing a seal that has no rules changes nothing.
     */
    private static Optional<SealConfig> clearRules(SealConfig config) {
        AttributeFilterState attributes = config.attributes();
        if (attributes.rules().isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(config.withAttributes(new AttributeFilterState(attributes.referenceStack(), attributes.mode(), List.of())));
    }

    private static Optional<SealConfig> invertRule(SealConfig config, int index) {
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

    /**
     * @return the tags of the item, in the order the registry lists them, which is the order the tag chooser shows them in
     */
    public static List<TagKey<Item>> referenceTags(ItemStack stack) {
        return BuiltInRegistries.ITEM.wrapAsHolder(stack.getItem()).tags().toList();
    }

    /**
     * @return the items of the tag, in the order the registry lists them, which is the order the icon picker shows them in
     */
    public static List<Item> tagItems(TagKey<Item> tag) {
        Optional<HolderSet.Named<Item>> items = BuiltInRegistries.ITEM.get(tag);
        if (items.isEmpty()) {
            return List.of();
        }

        return items.get().stream().map(Holder::value).toList();
    }

    private static SealConfig replaceEntry(SealConfig config, int index, SealEntry replacement) {
        List<SealEntry> entries = new ArrayList<>(config.entries());
        entries.set(index, replacement);
        return config.withEntries(entries);
    }

    private static boolean inRange(int index, int size) {
        return index >= 0 && index < size;
    }
}
