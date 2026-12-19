// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.kernel;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.conditions.ICondition;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Load conditions of the ore kernel recipes. The seeds of the crystallisations are unions and differences of item tags, which a recipe can
 * only use if they hold items: a recipe whose seed is empty would never match and is not loaded. The tags are read from the load context, so
 * the conditions see the tags of the mods that are loaded.
 */
public final class OreKernelConditions {

    private static final Codec<TagKey<Item>> ITEM_TAG = Identifier.CODEC.xmap(id -> TagKey.create(Registries.ITEM, id), TagKey::location);

    private OreKernelConditions() {
    }

    /**
     * Holds when some item is in both tags, as the dense or sparse ore of a metal is.
     *
     * @param a the first item tag.
     * @param b the second item tag.
     */
    public record TagsIntersect(TagKey<Item> a, TagKey<Item> b) implements ICondition {

        public static final MapCodec<TagsIntersect> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ITEM_TAG.fieldOf("a").forGetter(TagsIntersect::a),
                ITEM_TAG.fieldOf("b").forGetter(TagsIntersect::b)
        ).apply(instance, TagsIntersect::new));

        @Override
        public boolean test(ICondition.IContext context) {
            Set<Item> first = items(context, this.a);
            return items(context, this.b).stream().anyMatch(first::contains);
        }

        @Override
        public MapCodec<? extends ICondition> codec() {
            return CODEC;
        }
    }

    /**
     * Holds when some item is in the base tag and in none of the subtracted tags, as the ore of a metal that is neither dense nor sparse is.
     *
     * @param base       the tag the items come from.
     * @param subtracted the tags whose items are taken out of the base.
     */
    public record TagDifference(TagKey<Item> base, List<TagKey<Item>> subtracted) implements ICondition {

        public static final MapCodec<TagDifference> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ITEM_TAG.fieldOf("base").forGetter(TagDifference::base),
                ITEM_TAG.listOf().fieldOf("subtracted").forGetter(TagDifference::subtracted)
        ).apply(instance, TagDifference::new));

        @Override
        public boolean test(ICondition.IContext context) {
            Set<Item> remaining = items(context, this.base);
            for (TagKey<Item> tag : this.subtracted) {
                remaining.removeAll(items(context, tag));
            }
            return !remaining.isEmpty();
        }

        @Override
        public MapCodec<? extends ICondition> codec() {
            return CODEC;
        }
    }

    /**
     * @return the items of the tag in the load context, empty if the tag is unknown.
     */
    private static Set<Item> items(ICondition.IContext context, TagKey<Item> tag) {
        Set<Item> items = new HashSet<>();
        for (Holder<Item> holder : context.getTag(tag)) {
            items.add(holder.value());
        }
        return items;
    }
}
