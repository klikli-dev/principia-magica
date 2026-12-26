// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterMode;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The small picture a seal shows on its face: up to two icons and a mark that more follow. This is the only data a seal syncs to the
 * clients for drawing.
 *
 * @param icons the icons to draw, at most {@link #MAX_ICONS}
 * @param more     true if there are more icons than the ones shown
 * @param inverted true if the seal filters out the items it lists: an Items seal with entries in deny mode. The badge marks it.
 */
public record SealDisplay(List<ItemStack> icons, boolean more, boolean inverted) {

    public static final int MAX_ICONS = 2;

    public static final SealDisplay EMPTY = new SealDisplay(List.of(), false, false);

    public static final Codec<SealDisplay> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.CODEC.listOf().optionalFieldOf("icons", List.of()).forGetter(SealDisplay::icons),
            Codec.BOOL.optionalFieldOf("more", false).forGetter(SealDisplay::more),
            Codec.BOOL.optionalFieldOf("inverted", false).forGetter(SealDisplay::inverted)
    ).apply(instance, SealDisplay::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, SealDisplay> STREAM_CODEC = StreamCodec.composite(
            ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ICONS)),
            SealDisplay::icons,
            ByteBufCodecs.BOOL,
            SealDisplay::more,
            ByteBufCodecs.BOOL,
            SealDisplay::inverted,
            SealDisplay::new
    );

    /**
     * Two displays are equal when their icons are the same kinds in the same order and their more marks and badges agree. ItemStack does not
     * override equals, and a count is not shown on the seal, so the icons are compared by item and components only. Equal displays send nothing.
     */
    @Override
    public boolean equals(Object other) {
        if (!(other instanceof SealDisplay that) || this.more != that.more || this.inverted != that.inverted
                || this.icons.size() != that.icons.size()) {
            return false;
        }

        for (int index = 0; index < this.icons.size(); index++) {
            if (!ItemStack.isSameItemSameComponents(this.icons.get(index), that.icons.get(index))) {
                return false;
            }
        }

        return true;
    }

    /**
     * Consistent with {@link #equals}: it only uses what equal displays share.
     */
    @Override
    public int hashCode() {
        return (Boolean.hashCode(this.more) * 31 + Boolean.hashCode(this.inverted)) * 31 + this.icons.size();
    }

    /**
     * The display of a seal with the config, given the level and the item handler behind it (both null if unknown).
     * <p>
     * An Items seal with entries shows the entries' icons. An Attributes seal with rules shows its picked item while the item passes the rules,
     * and the container's contents otherwise. Every other seal shows the kinds the container holds: a seal without a filter, and a held seal,
     * which has no container and shows nothing.
     */
    public static SealDisplay of(SealConfig config, @Nullable Level level, @Nullable ResourceHandler<ItemResource> support) {
        if (config instanceof SealConfig.ItemsSettings items && items.filters()) {
            List<ItemStack> icons = SealConfig.itemSlots(items.items()).stream().filter(stack -> !stack.isEmpty()).toList();
            // Only an item seal that denies its entries is inverted: the attribute seal has no badge.
            boolean inverted = items.items().mode() == ListFilterMode.DENY;
            return new SealDisplay(first(icons), icons.size() > MAX_ICONS, inverted);
        }

        Optional<ItemStack> picked = level == null ? Optional.empty() : config.pickedDisplay(level);
        if (picked.isPresent()) {
            return new SealDisplay(List.of(picked.get().copyWithCount(1)), false, false);
        }

        List<ItemStack> kinds = contentKinds(support);
        return new SealDisplay(first(kinds), kinds.size() > MAX_ICONS, false);
    }

    /**
     * The distinct kinds the handler holds, in slot order. Stops after one kind more than the icons, since that is all the mark needs.
     */
    private static List<ItemStack> contentKinds(@Nullable ResourceHandler<ItemResource> support) {
        List<ItemStack> kinds = new ArrayList<>();
        if (support == null) {
            return kinds;
        }

        for (int slot = 0; slot < support.size() && kinds.size() <= MAX_ICONS; slot++) {
            ItemResource resource = support.getResource(slot);
            if (resource.isEmpty()) {
                continue;
            }

            ItemStack stack = resource.toStack();
            if (kinds.stream().noneMatch(kind -> StorageItems.sameKind(kind, stack))) {
                kinds.add(StorageItems.kindOf(stack));
            }
        }

        return kinds;
    }

    private static List<ItemStack> first(List<ItemStack> stacks) {
        return List.copyOf(stacks.subList(0, Math.min(MAX_ICONS, stacks.size())));
    }
}
