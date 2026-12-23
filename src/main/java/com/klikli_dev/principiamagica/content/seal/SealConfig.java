// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterDefinition;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterMode;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterState;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeRule;
import com.klikli_dev.codedefinedgui.premade.filter.core.FilterMatchContext;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The settings of one seal. Both filters are kept, so the mode only decides which one applies.
 * <p>
 * A filter with nothing set does not filter: a seal whose Items entries, or whose attribute rules, are empty shows what its container holds.
 * The attribute filter also has a display setting, {@link #shown}: the item the seal shows instead of the container, if the item still passes the
 * rules. Its rule source is the reference item, which the display does not use.
 *
 * @param mode              the filter that is selected and applied
 * @param entries           the Items mode entries, matched with any
 * @param respectComponents whether Items entries match the same kind of item (with its data components) instead of the item only
 * @param attributes        the Attributes mode settings, the code-defined attribute filter
 * @param shown             the item an attribute filter shows instead of the container's contents, a single item, or empty for the contents
 */
public record SealConfig(SealMode mode, List<SealEntry> entries, boolean respectComponents, AttributeFilterState attributes, ItemStack shown) {

    /**
     * The most entries an Items seal keeps.
     */
    public static final int MAX_ENTRIES = 18;

    /**
     * The most attribute rules a seal keeps on the network.
     */
    public static final int MAX_RULES = 16;

    /**
     * The seal as placed without configuration. A seal with this config drops as a plain item, so default seals stack.
     */
    public static final SealConfig DEFAULT = new SealConfig(SealMode.ITEMS, List.of(), false, AttributeFilterState.EMPTY, ItemStack.EMPTY);

    /**
     * The mode name of seals saved before the Contents tab was removed. Those seals applied no filter, so they load unconfigured.
     */
    private static final String LEGACY_CONTENTS = "contents";

    /**
     * The saved form. The mode is a name, so a saved mode the code no longer has still loads.
     */
    private record Stored(String mode, List<SealEntry> entries, boolean respectComponents, AttributeFilterState attributes, ItemStack shown) {
    }

    private static final Codec<Stored> STORED_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.optionalFieldOf("mode", SealMode.ITEMS.getSerializedName()).forGetter(Stored::mode),
            SealEntry.CODEC.listOf().optionalFieldOf("entries", List.of()).forGetter(Stored::entries),
            Codec.BOOL.optionalFieldOf("respect_components", false).forGetter(Stored::respectComponents),
            AttributeFilterState.CODEC.optionalFieldOf("attributes", AttributeFilterState.EMPTY).forGetter(Stored::attributes),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("shown", ItemStack.EMPTY).forGetter(Stored::shown)
    ).apply(instance, Stored::new));

    public static final Codec<SealConfig> CODEC = STORED_CODEC.xmap(SealConfig::fromStored, SealConfig::toStored);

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
            SealEntry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ENTRIES)),
            SealConfig::entries,
            ByteBufCodecs.BOOL,
            SealConfig::respectComponents,
            ATTRIBUTES_STREAM_CODEC,
            SealConfig::attributes,
            ItemStack.OPTIONAL_STREAM_CODEC,
            SealConfig::shown,
            SealConfig::new
    );

    /**
     * Loads the saved form. A Contents seal loads as an unconfigured Items seal: its Items entries are dropped, since they never applied, and its
     * attribute settings are kept for when that filter is selected. An unknown mode name loads as Items.
     */
    private static SealConfig fromStored(Stored stored) {
        if (LEGACY_CONTENTS.equals(stored.mode())) {
            return new SealConfig(SealMode.ITEMS, List.of(), stored.respectComponents(), stored.attributes(), stored.shown());
        }

        SealMode mode = SealMode.ITEMS;
        for (SealMode candidate : SealMode.values()) {
            if (candidate.getSerializedName().equals(stored.mode())) {
                mode = candidate;
            }
        }
        return new SealConfig(mode, stored.entries(), stored.respectComponents(), stored.attributes(), stored.shown());
    }

    private static Stored toStored(SealConfig config) {
        return new Stored(config.mode().getSerializedName(), config.entries(), config.respectComponents(), config.attributes(), config.shown());
    }

    /**
     * @return true if the selected filter has something set, so the seal filters the items of its container
     */
    public boolean filters() {
        return switch (this.mode) {
            case ITEMS -> !this.entries.isEmpty();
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
            case ITEMS -> this.entries.stream().anyMatch(entry -> entry.matches(candidate, this.respectComponents));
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
        return new SealConfig(newMode, this.entries, this.respectComponents, this.attributes, this.shown);
    }

    /**
     * @return a copy of this config with the entries set
     */
    public SealConfig withEntries(List<SealEntry> newEntries) {
        return new SealConfig(this.mode, List.copyOf(newEntries), this.respectComponents, this.attributes, this.shown);
    }

    /**
     * @return a copy of this config with the component option set
     */
    public SealConfig withRespectComponents(boolean respect) {
        return new SealConfig(this.mode, this.entries, respect, this.attributes, this.shown);
    }

    /**
     * @return a copy of this config with the attribute settings set
     */
    public SealConfig withAttributes(AttributeFilterState newAttributes) {
        return new SealConfig(this.mode, this.entries, this.respectComponents, newAttributes, this.shown);
    }

    /**
     * @return a copy of this config with the shown item set: a single item, or empty for the container's contents
     */
    public SealConfig withShown(ItemStack newShown) {
        return new SealConfig(this.mode, this.entries, this.respectComponents, this.attributes, newShown.isEmpty() ? ItemStack.EMPTY : newShown.copyWithCount(1));
    }

    /**
     * Equal configs have the same mode, entries, component option, attribute settings and shown item. The shown item is compared by kind, since
     * ItemStack has no equality of its own.
     */
    @Override
    public boolean equals(Object other) {
        if (!(other instanceof SealConfig that)) {
            return false;
        }

        return this.mode == that.mode
                && this.respectComponents == that.respectComponents
                && sameEntries(this.entries, that.entries)
                && sameAttributes(this.attributes, that.attributes)
                && ItemStack.isSameItemSameComponents(this.shown, that.shown);
    }

    /**
     * Equal entries have the same tag and the same item kind and components. ItemStack has no equality of its own, so the stacks are compared by kind.
     */
    private static boolean sameEntries(List<SealEntry> first, List<SealEntry> second) {
        if (first.size() != second.size()) {
            return false;
        }

        for (int index = 0; index < first.size(); index++) {
            SealEntry a = first.get(index);
            SealEntry b = second.get(index);
            if (!a.tag().equals(b.tag()) || !ItemStack.isSameItemSameComponents(a.stack(), b.stack())) {
                return false;
            }
        }
        return true;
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
        return Objects.hash(this.mode, this.respectComponents, this.entries.size(), this.attributes.mode(), this.attributes.rules(),
                this.attributes.referenceStack().getItem(), this.shown.getItem());
    }

    /**
     * @return true if any of the seals' filters matches the candidate. Several seals on one container combine with any.
     */
    public static boolean anyMatches(List<SealConfig> filters, ItemStack candidate, Level level) {
        return filters.stream().anyMatch(filter -> filter.matches(candidate, level));
    }
}
