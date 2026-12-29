// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.entity;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPouch;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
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
public record GolemStorage(ItemStack hand, ItemStack back, List<ItemStack> extra, ItemStack tablet, CraftPouch pouch, Optional<CraftRun> run,
                           int craftAmount, boolean craftUnlimited, Optional<BlockPos> workstation, Optional<MachineBatch> ownBatch) {

    public GolemStorage(ItemStack hand, ItemStack back, List<ItemStack> extra, ItemStack tablet, CraftPouch pouch, Optional<CraftRun> run) {
        this(hand, back, extra, tablet, pouch, run, 0, false, Optional.empty(), Optional.empty());
    }

    public static final Codec<GolemStorage> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.OPTIONAL_CODEC.fieldOf("hand").forGetter(GolemStorage::hand),
            ItemStack.OPTIONAL_CODEC.fieldOf("back").forGetter(GolemStorage::back),
            ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("extra", List.of()).forGetter(GolemStorage::extra),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("tablet", ItemStack.EMPTY).forGetter(GolemStorage::tablet),
            CraftPouch.CODEC.optionalFieldOf("pouch", new CraftPouch()).forGetter(GolemStorage::pouch),
            CraftRun.CODEC.optionalFieldOf("run").forGetter(GolemStorage::run),
            Codec.INT.optionalFieldOf("craft_amount", 0).forGetter(GolemStorage::craftAmount),
            Codec.BOOL.optionalFieldOf("craft_unlimited", false).forGetter(GolemStorage::craftUnlimited),
            BlockPos.CODEC.optionalFieldOf("workstation").forGetter(GolemStorage::workstation),
            MachineBatch.CODEC.optionalFieldOf("own_batch").forGetter(GolemStorage::ownBatch)
    ).apply(instance, GolemStorage::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, GolemStorage> STREAM_CODEC = StreamCodec.of(
            (buf, storage) -> {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, storage.hand());
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, storage.back());
                ByteBufCodecs.collection(ArrayList::new, ItemStack.OPTIONAL_STREAM_CODEC).encode(buf, new ArrayList<>(storage.extra()));
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, storage.tablet());
                CraftPouch.STREAM_CODEC.encode(buf, storage.pouch());
                ByteBufCodecs.optional(CraftRun.STREAM_CODEC).encode(buf, storage.run());
                ByteBufCodecs.VAR_INT.encode(buf, storage.craftAmount());
                ByteBufCodecs.BOOL.encode(buf, storage.craftUnlimited());
                ByteBufCodecs.optional(BlockPos.STREAM_CODEC).encode(buf, storage.workstation());
                ByteBufCodecs.BOOL.encode(buf, storage.ownBatch().isPresent());
                storage.ownBatch().ifPresent(batch ->
                        ByteBufCodecs.fromCodecWithRegistries(MachineBatch.CODEC).encode(buf, batch));
            },
            buf -> new GolemStorage(
                    ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                    ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                    ByteBufCodecs.collection(ArrayList::new, ItemStack.OPTIONAL_STREAM_CODEC).decode(buf),
                    ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                    CraftPouch.STREAM_CODEC.decode(buf),
                    ByteBufCodecs.optional(CraftRun.STREAM_CODEC).decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.optional(BlockPos.STREAM_CODEC).decode(buf),
                    ByteBufCodecs.BOOL.decode(buf)
                            ? Optional.of(ByteBufCodecs.fromCodecWithRegistries(MachineBatch.CODEC).decode(buf))
                            : Optional.empty()
            ));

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
        return this.itemCount() > 0 || !this.tablet.isEmpty() || !this.pouch.isEmpty() || this.run.isPresent()
                || this.craftAmount > 0 || this.craftUnlimited || this.workstation.isPresent() || this.ownBatch.isPresent();
    }

    /**
     * Snapshots the carried items, the tablet, the pouch and the run. The golem keeps them, so the caller decides what to do with the snapshot.
     */
    public static GolemStorage capture(GolemEntity golem) {
        return new GolemStorage(golem.getHandItem().copy(), golem.getBackItem().copy(),
                golem.getExtraCarry().stream().map(ItemStack::copy).toList(), golem.getTablet(), golem.getPouch().copy(),
                Optional.ofNullable(golem.getCraftRun()), golem.getCraftAmount(), golem.isCraftUnlimited(),
                Optional.ofNullable(golem.getWorkstation()), Optional.ofNullable(golem.getOwnBatch()));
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
        golem.setCraftTarget(this.craftAmount, this.craftUnlimited);
        golem.setWorkstation(this.workstation.orElse(null));
        golem.setOwnBatch(this.ownBatch.orElse(null));
    }
}
