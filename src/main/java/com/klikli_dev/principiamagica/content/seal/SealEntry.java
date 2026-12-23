// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * One line of an Items seal: an item, or a tag. A tag entry keeps one item of the tag as its icon, which the player picks, and matches every
 * item of the tag. An item entry matches its item, or with the seal's component option, the same kind of item as {@link StorageItems#sameKind}.
 *
 * @param stack the item shown as the icon. For an item entry, the item it matches
 * @param tag   the tag of a tag entry, or empty for an item entry
 */
public record SealEntry(ItemStack stack, Optional<TagKey<Item>> tag) {

    public static final Codec<SealEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.CODEC.fieldOf("stack").forGetter(SealEntry::stack),
            TagKey.codec(Registries.ITEM).optionalFieldOf("tag").forGetter(SealEntry::tag)
    ).apply(instance, SealEntry::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, SealEntry> STREAM_CODEC = StreamCodec.of(
            (buf, entry) -> {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, entry.stack());
                buf.writeBoolean(entry.tag().isPresent());
                entry.tag().ifPresent(tag -> Identifier.STREAM_CODEC.encode(buf, tag.location()));
            },
            buf -> {
                ItemStack stack = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
                Optional<TagKey<Item>> tag = buf.readBoolean()
                        ? Optional.of(TagKey.create(Registries.ITEM, Identifier.STREAM_CODEC.decode(buf)))
                        : Optional.empty();
                return new SealEntry(stack, tag);
            }
    );

    /**
     * An item entry for the item of the stack, with the count set to one.
     */
    public static SealEntry ofItem(ItemStack stack) {
        return new SealEntry(stack.copyWithCount(1), Optional.empty());
    }

    /**
     * A tag entry for the tag, showing the icon item.
     */
    public static SealEntry ofTag(TagKey<Item> tag, ItemStack icon) {
        return new SealEntry(icon.copyWithCount(1), Optional.of(tag));
    }

    /**
     * @return true if the candidate matches this entry
     */
    public boolean matches(ItemStack candidate, boolean respectComponents) {
        if (this.tag.isPresent()) {
            return candidate.is(this.tag.get());
        }

        if (respectComponents) {
            return StorageItems.sameKind(this.stack, candidate);
        }

        return this.stack.is(candidate.getItem());
    }
}
