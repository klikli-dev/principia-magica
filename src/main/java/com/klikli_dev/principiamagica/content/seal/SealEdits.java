// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import com.klikli_dev.codedefinedgui.CodeDefinedGui;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterMode;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterState;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeRule;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The edits of a seal's settings. Every edit is checked here, on the server, against the config it changes: indices must exist, the mode
 * must be a known one, the entry limits must hold, and tags must be real. A rejected edit leaves the config as it was.
 */
public final class SealEdits {

    /**
     * The attribute type of a tag rule, the same id the code-defined filter uses for "item is in tag".
     */
    private static final Identifier IN_TAG = Identifier.fromNamespaceAndPath(CodeDefinedGui.MODID, "in_tag");

    private SealEdits() {
    }

    /**
     * @return the config after the action, or empty if the action is not valid for the config
     */
    public static Optional<SealConfig> apply(SealConfig config, SealAction action) {
        return switch (action.kind()) {
            case NONE -> Optional.empty();
            case MODE -> mode(config, action.value());
            case RESPECT_COMPONENTS -> Optional.of(config.withRespectComponents(!config.respectComponents()));
            case ADD_ITEM -> addItem(config, action.stack());
            case REMOVE_ENTRY -> removeEntry(config, action.index());
            case TOGGLE_TAG -> toggleTag(config, action.index());
            case NEXT_TAG_ICON -> nextTagIcon(config, action.index());
            case SET_REFERENCE -> Optional.of(config.withAttributes(withReference(config.attributes(), action.stack())));
            case ATTRIBUTE_MODE -> attributeMode(config, action.value());
            case ADD_TAG_RULE -> addTagRule(config, action.value());
            case REMOVE_RULE -> removeRule(config, action.index());
            case INVERT_RULE -> invertRule(config, action.index());
        };
    }

    private static Optional<SealConfig> mode(SealConfig config, int value) {
        if (value < 0 || value >= SealMode.values().length) {
            return Optional.empty();
        }

        return Optional.of(config.withMode(SealMode.values()[value]));
    }

    /**
     * An item entry for a single item of the stack. Only one entry per item and components, and at most {@link SealConfig#MAX_ENTRIES}.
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
        SealEntry replacement;
        if (entry.tag().isPresent()) {
            replacement = SealEntry.ofItem(entry.stack());
        } else {
            Optional<TagKey<Item>> tag = firstTag(entry.stack());
            if (tag.isEmpty()) {
                return Optional.empty();
            }

            replacement = SealEntry.ofTag(tag.get(), entry.stack());
        }

        return Optional.of(replaceEntry(config, index, replacement));
    }

    /**
     * The icon of a tag entry moves to the next item of the tag, wrapping around. Tag entries only.
     */
    private static Optional<SealConfig> nextTagIcon(SealConfig config, int index) {
        if (!inRange(index, config.entries().size())) {
            return Optional.empty();
        }

        SealEntry entry = config.entries().get(index);
        if (entry.tag().isEmpty()) {
            return Optional.empty();
        }

        Optional<HolderSet.Named<Item>> items = BuiltInRegistries.ITEM.get(entry.tag().get());
        if (items.isEmpty() || items.get().size() == 0) {
            return Optional.empty();
        }

        List<Item> members = items.get().stream().map(Holder::value).toList();
        int current = members.indexOf(entry.stack().getItem());
        Item next = members.get((current + 1) % members.size());
        return Optional.of(replaceEntry(config, index, SealEntry.ofTag(entry.tag().get(), new ItemStack(next))));
    }

    private static AttributeFilterState withReference(AttributeFilterState attributes, ItemStack stack) {
        ItemStack reference = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
        return new AttributeFilterState(reference, attributes.mode(), attributes.rules());
    }

    private static Optional<SealConfig> attributeMode(SealConfig config, int value) {
        if (value < 0 || value >= AttributeFilterMode.values().length) {
            return Optional.empty();
        }

        AttributeFilterState attributes = config.attributes();
        return Optional.of(config.withAttributes(new AttributeFilterState(attributes.referenceStack(), AttributeFilterMode.values()[value], attributes.rules())));
    }

    /**
     * A rule that the candidate is in one of the reference item's tags. The value picks the tag, in the order the item's tags are listed.
     */
    private static Optional<SealConfig> addTagRule(SealConfig config, int value) {
        AttributeFilterState attributes = config.attributes();
        ItemStack reference = attributes.referenceStack();
        if (reference.isEmpty() || attributes.rules().size() >= SealConfig.MAX_RULES) {
            return Optional.empty();
        }

        List<TagKey<Item>> tags = referenceTags(reference);
        if (!inRange(value, tags.size())) {
            return Optional.empty();
        }

        AttributeRule rule = tagRule(tags.get(value));
        if (attributes.rules().contains(rule)) {
            return Optional.empty();
        }

        List<AttributeRule> rules = new ArrayList<>(attributes.rules());
        rules.add(rule);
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
     * @return the tags of the item, in the order the registry lists them
     */
    public static List<TagKey<Item>> referenceTags(ItemStack stack) {
        return BuiltInRegistries.ITEM.wrapAsHolder(stack.getItem()).tags().toList();
    }

    private static Optional<TagKey<Item>> firstTag(ItemStack stack) {
        return referenceTags(stack).stream().findFirst();
    }

    /**
     * The rule for "in the tag", a code-defined attribute rule with the tag id as its payload.
     */
    public static AttributeRule tagRule(TagKey<Item> tag) {
        CompoundTag payload = new CompoundTag();
        payload.putString("id", tag.location().toString());
        return new AttributeRule(IN_TAG, CustomData.of(payload), false);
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
