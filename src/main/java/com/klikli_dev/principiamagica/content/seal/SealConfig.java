// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterDefinition;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterMode;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterState;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeRule;
import com.klikli_dev.codedefinedgui.premade.filter.core.FilterMatchContext;
import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterDefinition;
import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterState;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The settings of one seal. Both filters are kept, so the mode only decides which one applies.
 * <p>
 * The Items filter is the library's list filter: its entries, its allow or deny mode, and whether entries match the item's data components. A
 * filter with nothing set does not filter: a seal whose Items entries, or whose attribute rules, are empty shows what its container holds.
 * The attribute filter also has a display setting, {@link #shown}: the item the seal shows instead of the container, if the item still passes the
 * rules. Its rule source is the reference item, which the display does not use.
 *
 * @param mode       the filter that is selected and applied
 * @param items      the Items mode filter, the code-defined list filter
 * @param attributes the Attributes mode settings, the code-defined attribute filter
 * @param shown      the item an attribute filter shows instead of the container's contents, a single item, or empty for the contents
 */
public record SealConfig(SealMode mode, ListFilterState items, AttributeFilterState attributes, ItemStack shown) {

    /**
     * The number of entry slots of the Items filter. The grid of the Items page has one cell per slot.
     */
    public static final int MAX_ENTRIES = 18;

    /**
     * The most attribute rules a seal keeps on the network.
     */
    public static final int MAX_RULES = 16;

    /**
     * The seal as placed without configuration. A seal with this config drops as a plain item, so default seals stack.
     */
    public static final SealConfig DEFAULT = new SealConfig(SealMode.ITEMS, ListFilterState.EMPTY, AttributeFilterState.EMPTY, ItemStack.EMPTY);

    public static final Codec<SealConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            SealMode.CODEC.optionalFieldOf("mode", SealMode.ITEMS).forGetter(SealConfig::mode),
            ListFilterState.CODEC.optionalFieldOf("items", ListFilterState.EMPTY).forGetter(SealConfig::items),
            AttributeFilterState.CODEC.optionalFieldOf("attributes", AttributeFilterState.EMPTY).forGetter(SealConfig::attributes),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("shown", ItemStack.EMPTY).forGetter(SealConfig::shown)
    ).apply(instance, SealConfig::new));

    /**
     * The attribute settings on the network. The reference item may be empty, which the library's own stream codec does not allow.
     */
    private static final StreamCodec<RegistryFriendlyByteBuf, AttributeFilterState> ATTRIBUTES_STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC,
            AttributeFilterState::referenceStack,
            AttributeFilterMode.STREAM_CODEC,
            AttributeFilterState::mode,
            AttributeRule.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_RULES)),
            AttributeFilterState::rules,
            AttributeFilterState::new
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, SealConfig> STREAM_CODEC = StreamCodec.composite(
            SealMode.STREAM_CODEC,
            SealConfig::mode,
            ListFilterState.STREAM_CODEC,
            SealConfig::items,
            ATTRIBUTES_STREAM_CODEC,
            SealConfig::attributes,
            ItemStack.OPTIONAL_STREAM_CODEC,
            SealConfig::shown,
            SealConfig::new
    );

    /**
     * @return the entry slots of the Items filter: {@link #MAX_ENTRIES} stacks, empty where no entry is set. The stacks are copies.
     */
    public static List<ItemStack> itemSlots(ListFilterState items) {
        List<ItemStack> slots = new ArrayList<>(MAX_ENTRIES);
        for (int index = 0; index < MAX_ENTRIES; index++) {
            slots.add(index < items.entries().getSlots() ? items.entries().getStackInSlot(index) : ItemStack.EMPTY);
        }
        return slots;
    }

    /**
     * @return the Items filter with the entry slot at the index set to the stack, one item of it, or cleared if the stack is empty
     */
    public static ListFilterState withItemSlot(ListFilterState items, int index, ItemStack stack) {
        List<ItemStack> slots = itemSlots(items);
        slots.set(index, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
        return new ListFilterState(ItemContainerContents.fromItems(slots), items.mode(), items.respectDataComponents());
    }

    /**
     * @return true if the candidate has at least one entry set in the Items filter, so the filter has something to match
     */
    public boolean itemsSet() {
        return this.items.entries().nonEmptyItemCopyStream().findAny().isPresent();
    }

    /**
     * @return true if the selected filter has something set, so the seal filters the items of its container
     */
    public boolean filters() {
        return switch (this.mode) {
            case ITEMS -> this.itemsSet();
            case ATTRIBUTES -> !this.attributes.rules().isEmpty();
        };
    }

    /**
     * @return true if the candidate matches the selected filter of this seal. A seal that does not filter matches nothing.
     */
    public boolean matches(ItemStack candidate, Level level) {
        if (!this.filters()) {
            return false;
        }

        return switch (this.mode) {
            case ITEMS -> ListFilterDefinition.INSTANCE.matches(candidate, this.items, new FilterMatchContext(level));
            case ATTRIBUTES -> matchesAttributes(this.attributes, candidate, level);
        };
    }

    /**
     * The attribute filter's match, shared by the sorting of a seal and the item choice of the display. Every caller uses this, so the two agree.
     *
     * @return true if the candidate passes the attribute settings, which are the rules and the match mode
     */
    public static boolean matchesAttributes(AttributeFilterState attributes, ItemStack candidate, Level level) {
        return AttributeFilterDefinition.INSTANCE.matches(candidate, attributes, new FilterMatchContext(level));
    }

    /**
     * @return the item the seal shows instead of the container's contents: the picked item, if the attribute filter is selected and set, and the
     * item still passes its rules. Otherwise empty, and the seal shows the container.
     */
    public Optional<ItemStack> pickedDisplay(Level level) {
        if (this.mode != SealMode.ATTRIBUTES || this.shown.isEmpty() || !this.filters()) {
            return Optional.empty();
        }

        return matchesAttributes(this.attributes, this.shown, level) ? Optional.of(this.shown) : Optional.empty();
    }

    /**
     * @return a copy of this config with the mode set
     */
    public SealConfig withMode(SealMode newMode) {
        return new SealConfig(newMode, this.items, this.attributes, this.shown);
    }

    /**
     * @return a copy of this config with the Items filter set
     */
    public SealConfig withItems(ListFilterState newItems) {
        return new SealConfig(this.mode, newItems, this.attributes, this.shown);
    }

    /**
     * @return a copy of this config with the attribute settings set
     */
    public SealConfig withAttributes(AttributeFilterState newAttributes) {
        return new SealConfig(this.mode, this.items, newAttributes, this.shown);
    }

    /**
     * @return a copy of this config with the shown item set: a single item, or empty for the container's contents
     */
    public SealConfig withShown(ItemStack newShown) {
        return new SealConfig(this.mode, this.items, this.attributes, newShown.isEmpty() ? ItemStack.EMPTY : newShown.copyWithCount(1));
    }

    /**
     * Equal configs have the same mode, Items filter, attribute settings and shown item. The stacks are compared by kind, since ItemStack has no
     * equality of its own.
     */
    @Override
    public boolean equals(Object other) {
        if (!(other instanceof SealConfig that)) {
            return false;
        }

        return this.mode == that.mode
                && this.items.equals(that.items)
                && sameAttributes(this.attributes, that.attributes)
                && ItemStack.isSameItemSameComponents(this.shown, that.shown);
    }

    /**
     * Equal attribute settings have the same mode and rules, and the same reference item by kind.
     */
    private static boolean sameAttributes(AttributeFilterState first, AttributeFilterState second) {
        return first.mode() == second.mode()
                && first.rules().equals(second.rules())
                && ItemStack.isSameItemSameComponents(first.referenceStack(), second.referenceStack());
    }

    /**
     * Hashes only the parts that equals compares by value: the stacks by their items, which are singletons, so equal configs hash alike.
     */
    @Override
    public int hashCode() {
        return Objects.hash(this.mode, this.items, this.attributes.mode(), this.attributes.rules(), this.attributes.referenceStack().getItem(),
                this.shown.getItem());
    }

    /**
     * @return true if any of the seals' filters matches the candidate. Several seals on one container combine with any.
     */
    public static boolean anyMatches(List<SealConfig> filters, ItemStack candidate, Level level) {
        return filters.stream().anyMatch(filter -> filter.matches(candidate, level));
    }
}
