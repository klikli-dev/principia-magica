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
import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterMode;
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
 * The settings of one seal. The config is of the seal's {@link SealKind}, and holds only what that kind has: an item seal holds its Items
 * filter, an attribute seal its attribute settings and the item it shows. A config of the other kind cannot be made, so a seal never keeps
 * settings it cannot use.
 * <p>
 * A filter with nothing set does not filter: a seal whose entries, or whose attribute rules, are empty shows what its container holds.
 */
public sealed interface SealConfig permits SealConfig.ItemsSettings, SealConfig.AttributeSettings {

    /**
     * The number of entry slots of the Items filter. The grid of the Items page has one cell per slot.
     */
    int MAX_ENTRIES = 18;

    /**
     * The most attribute rules a seal keeps on the network.
     */
    int MAX_RULES = 16;

    /**
     * The most items an Items entry can keep in stock.
     */
    int MAX_STOCK = 4096;

    /**
     * @return the kind of seal this config is for
     */
    SealKind kind();

    /**
     * @return the stock target that applies to the item, the largest amount of an Items entry whose item matches it, zero if none. Only an item
     * seal keeps items in stock, see {@link ItemsSettings#stockFor}.
     */
    default int stockFor(ItemStack kind, Level level) {
        return 0;
    }

    /**
     * @return true if the seal's filter has something set, so the seal filters the items of its container
     */
    boolean filters();

    /**
     * @return the item the seal shows instead of the container's contents, if it has one that still passes the rules; empty otherwise
     */
    default Optional<ItemStack> pickedDisplay(Level level) {
        return Optional.empty();
    }

    /**
     * @return true if the candidate matches the filter of this seal. A seal that does not filter matches nothing.
     */
    boolean matches(ItemStack candidate, Level level);

    /**
     * @return the config a seal of the kind has when it is placed or made without settings
     */
    static SealConfig defaultOf(SealKind kind) {
        return switch (kind) {
            case ITEMS -> ItemsSettings.EMPTY;
            case ATTRIBUTES -> AttributeSettings.EMPTY;
        };
    }

    /**
     * @return the codec of a config of the kind, for the saved world and the item. The kind is never read from the data.
     */
    static Codec<SealConfig> codecOf(SealKind kind) {
        return switch (kind) {
            case ITEMS -> ItemsSettings.CODEC.xmap(config -> config, config -> (ItemsSettings) config);
            case ATTRIBUTES -> AttributeSettings.CODEC.xmap(config -> config, config -> (AttributeSettings) config);
        };
    }

    /**
     * @return the stream codec of a config of the kind, for the network. The kind is never read from the data.
     */
    static StreamCodec<RegistryFriendlyByteBuf, SealConfig> streamCodecOf(SealKind kind) {
        return switch (kind) {
            case ITEMS -> ItemsSettings.STREAM_CODEC.map(config -> config, config -> (ItemsSettings) config);
            case ATTRIBUTES -> AttributeSettings.STREAM_CODEC.map(config -> config, config -> (AttributeSettings) config);
        };
    }

    /**
     * A config on the network starts with its kind, so a reader knows which settings follow. The server only sends configs of the seal's kind.
     */
    StreamCodec<RegistryFriendlyByteBuf, SealConfig> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public SealConfig decode(RegistryFriendlyByteBuf buf) {
            return SealConfig.streamCodecOf(buf.readEnum(SealKind.class)).decode(buf);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, SealConfig config) {
            buf.writeEnum(config.kind());
            SealConfig.streamCodecOf(config.kind()).encode(buf, config);
        }
    };

    /**
     * @return the entry slots of the Items filter: {@link #MAX_ENTRIES} stacks, empty where no entry is set. The stacks are copies.
     */
    static List<ItemStack> itemSlots(ListFilterState items) {
        List<ItemStack> slots = new ArrayList<>(MAX_ENTRIES);
        for (int index = 0; index < MAX_ENTRIES; index++) {
            slots.add(index < items.entries().getSlots() ? items.entries().getStackInSlot(index) : ItemStack.EMPTY);
        }
        return slots;
    }

    /**
     * @return the Items filter with the entry slot at the index set to the stack, one item of it, or cleared if the stack is empty
     */
    static ListFilterState withItemSlot(ListFilterState items, int index, ItemStack stack) {
        List<ItemStack> slots = itemSlots(items);
        slots.set(index, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
        return new ListFilterState(ItemContainerContents.fromItems(slots), items.mode(), items.respectDataComponents());
    }

    /**
     * The attribute filter's match, shared by the sorting of a seal and the item choice of the display. Every caller uses this, so the two agree.
     *
     * @return true if the candidate passes the attribute settings, which are the rules and the match mode
     */
    static boolean matchesAttributes(AttributeFilterState attributes, ItemStack candidate, Level level) {
        return AttributeFilterDefinition.INSTANCE.matches(candidate, attributes, new FilterMatchContext(level));
    }

    /**
     * @return true if any of the seals' filters matches the candidate. Several seals on one container combine with any.
     */
    static boolean anyMatches(List<SealConfig> filters, ItemStack candidate, Level level) {
        return filters.stream().anyMatch(filter -> filter.matches(candidate, level));
    }

    /**
     * The settings of an item seal: its Items filter, the library's list filter. Its entries, its allow or deny mode (Invert Filter), and whether
     * entries match the item's data components (Match item data). A filter with no entries does not filter.
     *
     * The stock targets are per entry slot of the Items filter: a non-zero amount at an index keeps that many of the entry's item in the container,
     * see {@link #stockFor}. Crafting golems keep the target in the containers they deposit into, with the Items filter on an allow list. Entries without an amount hold no
     * target, and a config saved before targets existed loads with none.
     *
     * @param items the Items filter
     * @param stock the amount to keep in stock per Items entry slot, zero for none. Always {@link #MAX_ENTRIES} long.
     */
    record ItemsSettings(ListFilterState items, List<Integer> stock) implements SealConfig {

        public static final ItemsSettings EMPTY = new ItemsSettings(ListFilterState.EMPTY);

        public static final Codec<ItemsSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ListFilterState.CODEC.optionalFieldOf("items", ListFilterState.EMPTY).forGetter(ItemsSettings::items),
                Codec.INT.listOf().optionalFieldOf("stock", List.of()).forGetter(ItemsSettings::stock)
        ).apply(instance, ItemsSettings::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, ItemsSettings> STREAM_CODEC = StreamCodec.composite(
                ListFilterState.STREAM_CODEC,
                ItemsSettings::items,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(MAX_ENTRIES)),
                ItemsSettings::stock,
                ItemsSettings::new
        );

        /**
         * An Items filter without stock targets, which is every config saved before they existed.
         */
        public ItemsSettings(ListFilterState items) {
            this(items, List.of());
        }

        /**
         * The stock list is kept at {@link #MAX_ENTRIES} entries, zero where no target is set. Values are clamped to the stock limit.
         */
        public ItemsSettings {
            List<Integer> slots = new ArrayList<>(MAX_ENTRIES);
            for (int index = 0; index < MAX_ENTRIES; index++) {
                int amount = stock != null && index < stock.size() ? stock.get(index) : 0;
                slots.add(Math.max(0, Math.min(MAX_STOCK, amount)));
            }
            stock = List.copyOf(slots);
        }

        @Override
        public SealKind kind() {
            return SealKind.ITEMS;
        }

        /**
         * @return the amount the entry slot keeps in stock, zero if it holds no target
         */
        public int stockAt(int index) {
            return index >= 0 && index < MAX_ENTRIES ? this.stock.get(index) : 0;
        }

        /**
         * @return the stock target that applies to the item, in the Items filter: the largest amount of an entry whose item matches it, zero if no
         * entry keeps it in stock. Matching follows the filter: by item, or by its data components when the filter respects them. Only an allow
         * list keeps items in stock. Callers check the container is sorted, see the crafting job.
         */
        @Override
        public int stockFor(ItemStack kind, Level level) {
            if (this.items.mode() != ListFilterMode.ALLOW || kind.isEmpty()) {
                return 0;
            }

            int amount = 0;
            for (int index = 0; index < MAX_ENTRIES; index++) {
                int target = this.stockAt(index);
                if (target <= 0 || index >= this.items.entries().getSlots()) {
                    continue;
                }

                ItemStack entry = this.items.entries().getStackInSlot(index);
                if (entry.isEmpty()) {
                    continue;
                }

                boolean same = this.items.respectDataComponents()
                        ? ItemStack.isSameItemSameComponents(entry, kind)
                        : ItemStack.isSameItem(entry, kind);
                if (same) {
                    amount = Math.max(amount, target);
                }
            }
            return amount;
        }

        /**
         * @return a copy of this config with the stock target of the entry slot set, zero clears it
         */
        public ItemsSettings withStock(int index, int amount) {
            List<Integer> slots = new ArrayList<>(this.stock);
            slots.set(index, amount);
            return new ItemsSettings(this.items, slots);
        }

        /**
         * @return true if an entry is set, so the filter has something to match
         */
        public boolean itemsSet() {
            return this.items.entries().nonEmptyItemCopyStream().findAny().isPresent();
        }

        @Override
        public boolean filters() {
            return this.itemsSet();
        }

        @Override
        public boolean matches(ItemStack candidate, Level level) {
            if (!this.filters()) {
                return false;
            }

            return ListFilterDefinition.INSTANCE.matches(candidate, this.items, new FilterMatchContext(level));
        }

        /**
         * @return a copy of this config with the Items filter set
         */
        public ItemsSettings withItems(ListFilterState newItems) {
            return new ItemsSettings(newItems, this.stock);
        }
    }

    /**
     * The settings of an attribute seal: the reference item, the match mode and the rules, and the item the seal shows instead of the container.
     * Its rule source is the reference item, which the display does not use.
     *
     * @param attributes the attribute settings, the code-defined attribute filter
     * @param shown      the item the seal shows instead of the container: a single item that passes the rules, or empty for the contents
     */
    record AttributeSettings(AttributeFilterState attributes, ItemStack shown) implements SealConfig {

        public static final AttributeSettings EMPTY = new AttributeSettings(AttributeFilterState.EMPTY, ItemStack.EMPTY);

        public static final Codec<AttributeSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                AttributeFilterState.CODEC.optionalFieldOf("attributes", AttributeFilterState.EMPTY).forGetter(AttributeSettings::attributes),
                ItemStack.OPTIONAL_CODEC.optionalFieldOf("shown", ItemStack.EMPTY).forGetter(AttributeSettings::shown)
        ).apply(instance, AttributeSettings::new));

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

        public static final StreamCodec<RegistryFriendlyByteBuf, AttributeSettings> STREAM_CODEC = StreamCodec.composite(
                ATTRIBUTES_STREAM_CODEC, AttributeSettings::attributes,
                ItemStack.OPTIONAL_STREAM_CODEC, AttributeSettings::shown,
                AttributeSettings::new
        );

        @Override
        public SealKind kind() {
            return SealKind.ATTRIBUTES;
        }

        @Override
        public boolean filters() {
            return !this.attributes.rules().isEmpty();
        }

        @Override
        public Optional<ItemStack> pickedDisplay(Level level) {
            if (this.shown.isEmpty() || !this.filters()) {
                return Optional.empty();
            }

            return SealConfig.matchesAttributes(this.attributes, this.shown, level) ? Optional.of(this.shown) : Optional.empty();
        }

        @Override
        public boolean matches(ItemStack candidate, Level level) {
            if (!this.filters()) {
                return false;
            }

            return SealConfig.matchesAttributes(this.attributes, candidate, level);
        }

        /**
         * @return a copy of this config with the attribute settings set
         */
        public AttributeSettings withAttributes(AttributeFilterState newAttributes) {
            return new AttributeSettings(newAttributes, this.shown);
        }

        /**
         * @return a copy of this config with the shown item set: a single item, or empty for the container's contents
         */
        public AttributeSettings withShown(ItemStack newShown) {
            return new AttributeSettings(this.attributes, newShown.isEmpty() ? ItemStack.EMPTY : newShown.copyWithCount(1));
        }

        /**
         * Equal settings have the same rules, match mode, reference item and shown item. The stacks are compared by kind, since ItemStack has no
         * equality of its own.
         */
        @Override
        public boolean equals(Object other) {
            if (!(other instanceof AttributeSettings that)) {
                return false;
            }

            return this.attributes.mode() == that.attributes.mode()
                    && this.attributes.rules().equals(that.attributes.rules())
                    && ItemStack.isSameItemSameComponents(this.attributes.referenceStack(), that.attributes.referenceStack())
                    && ItemStack.isSameItemSameComponents(this.shown, that.shown);
        }

        /**
         * Hashes only the parts that equals compares by value: the stacks by their items, which are singletons, so equal configs hash alike.
         */
        @Override
        public int hashCode() {
            return Objects.hash(this.attributes.mode(), this.attributes.rules(), this.attributes.referenceStack().getItem(), this.shown.getItem());
        }
    }
}
