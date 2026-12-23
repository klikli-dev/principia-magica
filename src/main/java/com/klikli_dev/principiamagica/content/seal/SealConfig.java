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

/**
 * The settings of one seal. All modes are kept, so the mode only decides which one applies.
 * <p>
 * A seal without entries in Items mode, or without rules in Attributes mode, counts as unconfigured: it shows the contents and does not sort.
 *
 * @param mode              the mode that is shown and applied
 * @param entries           the Items mode entries, matched with any
 * @param respectComponents whether Items entries match the same kind of item (with its data components) instead of the item only
 * @param attributes        the Attributes mode settings, the code-defined attribute filter
 */
public record SealConfig(SealMode mode, List<SealEntry> entries, boolean respectComponents, AttributeFilterState attributes) {

    /**
     * The most entries an Items seal keeps.
     */
    public static final int MAX_ENTRIES = 16;

    /**
     * The most attribute rules a seal keeps on the network.
     */
    public static final int MAX_RULES = 16;

    /**
     * The seal as placed without configuration. A seal with this config drops as a plain item, so default seals stack.
     */
    public static final SealConfig DEFAULT = new SealConfig(SealMode.CONTENTS, List.of(), false, AttributeFilterState.EMPTY);

    public static final Codec<SealConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            SealMode.CODEC.optionalFieldOf("mode", SealMode.CONTENTS).forGetter(SealConfig::mode),
            SealEntry.CODEC.listOf().optionalFieldOf("entries", List.of()).forGetter(SealConfig::entries),
            Codec.BOOL.optionalFieldOf("respect_components", false).forGetter(SealConfig::respectComponents),
            AttributeFilterState.CODEC.optionalFieldOf("attributes", AttributeFilterState.EMPTY).forGetter(SealConfig::attributes)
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
            SealEntry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ENTRIES)),
            SealConfig::entries,
            ByteBufCodecs.BOOL,
            SealConfig::respectComponents,
            ATTRIBUTES_STREAM_CODEC,
            SealConfig::attributes,
            SealConfig::new
    );

    /**
     * @return the mode that applies: the configured one, or Contents if the configured mode has nothing set
     */
    public SealMode effectiveMode() {
        return switch (this.mode) {
            case ITEMS -> this.entries.isEmpty() ? SealMode.CONTENTS : SealMode.ITEMS;
            case ATTRIBUTES -> this.attributes.rules().isEmpty() ? SealMode.CONTENTS : SealMode.ATTRIBUTES;
            case CONTENTS -> SealMode.CONTENTS;
        };
    }

    /**
     * @return true if the seal filters the items of its container, see {@link #effectiveMode}
     */
    public boolean filters() {
        return this.effectiveMode() != SealMode.CONTENTS;
    }

    /**
     * @return true if the candidate matches the filter of this seal. A seal that does not filter matches nothing.
     */
    public boolean matches(ItemStack candidate, Level level) {
        return switch (this.effectiveMode()) {
            case CONTENTS -> false;
            case ITEMS -> this.entries.stream().anyMatch(entry -> entry.matches(candidate, this.respectComponents));
            case ATTRIBUTES -> AttributeFilterDefinition.INSTANCE.matches(candidate, this.attributes, new FilterMatchContext(level));
        };
    }

    /**
     * @return a copy of this config with the mode set
     */
    public SealConfig withMode(SealMode newMode) {
        return new SealConfig(newMode, this.entries, this.respectComponents, this.attributes);
    }

    /**
     * @return a copy of this config with the entries set
     */
    public SealConfig withEntries(List<SealEntry> newEntries) {
        return new SealConfig(this.mode, List.copyOf(newEntries), this.respectComponents, this.attributes);
    }

    /**
     * @return a copy of this config with the component option set
     */
    public SealConfig withRespectComponents(boolean respect) {
        return new SealConfig(this.mode, this.entries, respect, this.attributes);
    }

    /**
     * @return a copy of this config with the attribute settings set
     */
    public SealConfig withAttributes(AttributeFilterState newAttributes) {
        return new SealConfig(this.mode, this.entries, this.respectComponents, newAttributes);
    }

    /**
     * @return true if any of the seals' filters matches the candidate. Several seals on one container combine with any.
     */
    public static boolean anyMatches(List<SealConfig> filters, ItemStack candidate, Level level) {
        return filters.stream().anyMatch(filter -> filter.matches(candidate, level));
    }
}
