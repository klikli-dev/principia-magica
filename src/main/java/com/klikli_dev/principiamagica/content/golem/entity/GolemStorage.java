// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.entity;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPouch;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The items a golem carries, kept on a golem item so they survive stylus pickup. Also the golem's recipe tablet, its crafting pouch and its
 * crafting run, so a picked up crafting golem resumes where it was.
 *
 * @param hand   the hand item: the tool while working, or the carried item
 * @param back   the back item: the tool while the golem carries something
 * @param extra  the extra carry stacks of a Sap-widened job, see {@link GolemEntity#getExtraCarry}
 * @param tablet the Recipe Tablet in the tablet slot, or empty
 * @param pouch  the crafting pouch
 * @param run    the crafting run, or empty
 */
public record GolemStorage(ItemStack hand, ItemStack back, List<ItemStack> extra, ItemStack tablet, CraftPouch pouch, Optional<CraftRun> run) {

    public static final Codec<GolemStorage> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.OPTIONAL_CODEC.fieldOf("hand").forGetter(GolemStorage::hand),
            ItemStack.OPTIONAL_CODEC.fieldOf("back").forGetter(GolemStorage::back),
            ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("extra", List.of()).forGetter(GolemStorage::extra),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("tablet", ItemStack.EMPTY).forGetter(GolemStorage::tablet),
            CraftPouch.CODEC.optionalFieldOf("pouch", new CraftPouch()).forGetter(GolemStorage::pouch),
            CraftRun.CODEC.optionalFieldOf("run").forGetter(GolemStorage::run)
    ).apply(instance, GolemStorage::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, GolemStorage> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, GolemStorage::hand,
            ItemStack.OPTIONAL_STREAM_CODEC, GolemStorage::back,
            ByteBufCodecs.collection(ArrayList::new, ItemStack.OPTIONAL_STREAM_CODEC), GolemStorage::extra,
            ItemStack.OPTIONAL_STREAM_CODEC, GolemStorage::tablet,
            CraftPouch.STREAM_CODEC, GolemStorage::pouch,
            ByteBufCodecs.optional(CraftRun.STREAM_CODEC), GolemStorage::run,
            GolemStorage::new
    );

    /**
     * @return the total number of items stored in the hand, the back and the extra stacks
     */
    public int itemCount() {
        return this.hand.getCount() + this.back.getCount() + this.extra.stream().mapToInt(ItemStack::getCount).sum();
    }

    /**
     * @return true if the golem item must keep anything: carried items, the tablet, pouch items or a crafting run
     */
    public boolean hasContents() {
        return this.itemCount() > 0 || !this.tablet.isEmpty() || !this.pouch.isEmpty() || this.run.isPresent();
    }

    /**
     * Snapshots the carried items, the tablet, the pouch and the run. The golem keeps them, so the caller decides what to do with the snapshot.
     */
    public static GolemStorage capture(GolemEntity golem) {
        return new GolemStorage(golem.getHandItem().copy(), golem.getBackItem().copy(),
                golem.getExtraCarry().stream().map(ItemStack::copy).toList(), golem.getTablet(), golem.getPouch().copy(),
                Optional.ofNullable(golem.getCraftRun()));
    }

    /**
     * Puts the stored items back on the golem. Used when a golem item with storage is placed.
     */
    public void restoreTo(GolemEntity golem) {
        golem.setHandItem(this.hand.copy());
        golem.setBackItem(this.back.copy());
        golem.setExtraCarry(this.extra);
        golem.setTablet(this.tablet);
        golem.getPouch().replaceWith(this.pouch);
        golem.setCraftRun(this.run.orElse(null));
    }
}
