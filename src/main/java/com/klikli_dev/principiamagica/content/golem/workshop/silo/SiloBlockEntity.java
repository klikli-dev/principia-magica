// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.silo;

import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The block entity of the lower half of a {@link SiloBlock}: the contents of the silo and the order it is owned by, if any.
 * <p>
 * Nothing takes items out of a silo and nothing puts them in except the workshop's code, so the silo exposes no item capability, no menu and no
 * container interface. The operations here are the workshop's: {@link #insert}, {@link #extract}, {@link #count}, {@link #freeSpace},
 * {@link #owner} and {@link #setOwner}, {@link #clear}, and {@link #begin} for a transaction. Each change updates the fill step of the block and the
 * comparator, see {@link SiloBlock#updateFill}.
 * <p>
 * The contents drop when the silo is removed, once, in full stacks, see {@link #preRemoveSideEffects}.
 */
public class SiloBlockEntity extends BlockEntity {

    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * The key of the saved entries, see {@link SiloContents#ENTRIES}.
     */
    public static final String CONTENTS_KEY = "contents";
    private static final String OWNER_KEY = "owner";

    private final SiloTier tier;
    private final SiloContents contents;
    private Optional<UUID> owner = Optional.empty();

    public SiloBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.SILO.get(), pos, state);
        this.tier = ((SiloBlock) state.getBlock()).tier();
        this.contents = new SiloContents(this.tier.capacity());
    }

    /**
     * @return the tier of the silo, which sets how many items it holds
     */
    public SiloTier tier() {
        return this.tier;
    }

    /**
     * @return how many items the silo holds, over all kinds
     */
    public int used() {
        return this.contents.used();
    }

    /**
     * @return how many items still fit
     */
    public int freeSpace() {
        return this.contents.free();
    }

    /**
     * @return how many items of the stack's kind the silo holds, see {@link SiloContents#count}
     */
    public int count(ItemStack like) {
        return this.contents.count(like);
    }

    /**
     * @return the kinds the silo holds, each once
     */
    public List<SiloContents.Entry> entries() {
        return this.contents.entries();
    }

    /**
     * Puts items in, as many as fit. The result is exact, see {@link SiloContents#insert}.
     *
     * @return how many went in
     */
    public int insert(ItemStack stack, int amount) {
        int taken = this.contents.insert(stack, amount);
        if (taken > 0) {
            this.changed();
        }
        return taken;
    }

    /**
     * Takes items out, as many as there are. The result is exact, see {@link SiloContents#extract}.
     *
     * @return how many were taken
     */
    public int extract(ItemStack like, int amount) {
        int taken = this.contents.extract(like, amount);
        if (taken > 0) {
            this.changed();
        }
        return taken;
    }

    /**
     * Empties the silo without giving the items anywhere. The owner stays.
     */
    public void clear() {
        if (this.contents.used() > 0) {
            this.contents.clear();
            this.changed();
        }
    }

    /**
     * @return the order that owns the silo, if one does: an order owns at most one silo
     */
    public Optional<UUID> owner() {
        return this.owner;
    }

    /**
     * @param owner the order that owns the silo, or empty for none
     */
    public void setOwner(Optional<UUID> owner) {
        this.owner = owner == null ? Optional.empty() : owner;
        this.setChanged();
    }

    /**
     * Starts a transaction over the contents. Committing keeps the changes; closing without a commit takes them back, and tells the block so.
     *
     * @return the transaction, to be closed, see {@link SiloContents.Transaction}
     */
    public Transaction begin() {
        return new Transaction(this.contents.begin());
    }

    /**
     * The lines a right-click with an empty hand tells: the tier, the used space of the capacity, and the item of the order that owns the silo.
     *
     * @param level the level the silo is in, to find the order
     */
    public List<Component> describe(Level level) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.principiamagica.silo.tier", Component.translatable("block.principiamagica." + this.tier.id())));
        lines.add(Component.translatable("gui.principiamagica.silo.used", this.used(), this.tier.capacity()));
        if (this.owner.isPresent()) {
            lines.add(Component.translatable("gui.principiamagica.silo.order", this.orderItem(level)));
        } else {
            lines.add(Component.translatable("gui.principiamagica.silo.unowned"));
        }
        return lines;
    }

    /**
     * @return the name of the item of the order that owns the silo, or the words for an order that is not known
     */
    private Component orderItem(Level level) {
        if (level instanceof ServerLevel server && this.owner.isPresent()) {
            Optional<ItemStack> item = Workshops.of(server).all().stream()
                    .flatMap(workshop -> workshop.producingOrders().stream())
                    .filter(order -> order.id().equals(this.owner.get()))
                    .map(Order::result)
                    .findFirst();
            if (item.isPresent()) {
                return item.get().getHoverName();
            }
        }
        return Component.translatable("gui.principiamagica.silo.order.unknown");
    }

    /**
     * Tells the block the contents changed: the fill step of both halves follows, the comparator is told, and the block entity is saved.
     */
    private void changed() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            SiloBlock.updateFill(this.level, this.worldPosition, SiloContents.fillStep(this.contents.used(), this.tier.capacity()));
            this.level.updateNeighbourForOutputSignal(this.worldPosition, this.getBlockState().getBlock());
            this.level.updateNeighbourForOutputSignal(this.worldPosition.above(), this.getBlockState().getBlock());
        }
    }

    /**
     * The contents drop with the lower half, once, in full stacks. Nothing drops for a silo that is already empty.
     */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (this.level != null && !this.level.isClientSide()) {
            for (ItemStack stack : this.contents.drain()) {
                Containers.dropItemStack(this.level, pos.getX(), pos.getY(), pos.getZ(), stack);
            }
            // The production that holds the silo loses it with its items, at once: the record never counts them after they dropped
            if (this.level instanceof ServerLevel server) {
                Productions.siloRemoved(server, pos);
            }
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.owner = input.read(OWNER_KEY, UUIDUtil.CODEC);
        this.contents.clear();
        int overflow = this.contents.load(input.read(CONTENTS_KEY, SiloContents.ENTRIES).orElse(List.of()));
        if (overflow > 0) {
            LOGGER.warn("A saved silo at {} holds {} items more than its capacity, which are dropped", this.worldPosition, overflow);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store(CONTENTS_KEY, SiloContents.ENTRIES, this.contents.entries());
        this.owner.ifPresent(id -> output.store(OWNER_KEY, UUIDUtil.CODEC, id));
    }

    /**
     * A transaction over the silo's contents: its changes are kept when committed, and taken back when closed without a commit, and then the block
     * is told.
     */
    public final class Transaction implements AutoCloseable {

        private final SiloContents.Transaction inner;

        private Transaction(SiloContents.Transaction inner) {
            this.inner = inner;
        }

        public void commit() {
            this.inner.commit();
        }

        @Override
        public void close() {
            this.inner.close();
            SiloBlockEntity.this.changed();
        }
    }
}
