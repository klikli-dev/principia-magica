// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.archive;

import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The block entity of an {@link ArchiveSlateBlock}: its own nine slots and the order it is claimed by, if any. A world wall is built of
 * slates and one index; the claiming unit is the slate, so several orders share one wall, each owning its own slates. The slates one order
 * owns in one wall act as one merged vessel, see {@link ArchiveVessel}.
 * <p>
 * Nothing takes items out of a slate and nothing puts them in except the workshop's code, so a slate exposes no item capability, no menu
 * and no container interface. Its contents drop when it is removed, once, in full stacks, alone: breaking a slate drops only its own
 * content. The client sees only the used-slot flags in the blockstate, never the items.
 */
public class ArchiveSlateBlockEntity extends BlockEntity {

    /**
     * The number of slots of one slate.
     */
    public static final int SLOTS = 9;

    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * The key of the saved entries, see {@link ArchiveContents#ENTRIES}.
     */
    public static final String CONTENTS_KEY = "contents";
    /**
     * The key of the nine-bit used-slot mask in the client update tag and packet.
     */
    public static final String USED_MASK_KEY = "used_mask";
    private static final String OWNER_KEY = "owner";
    private static final String WALL_KEY = "wall";
    private static final int MASK_BITS = (1 << SLOTS) - 1;

    private final ArchiveContents contents = new ArchiveContents(SLOTS);
    private Optional<UUID> owner = Optional.empty();
    private Optional<ArchiveWallRef> wall = Optional.empty();
    private int usedMask;

    public ArchiveSlateBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.ARCHIVE_SLATE.get(), pos, state);
    }

    /**
     * @return the number of slots of the slate
     */
    public int slots() {
        return SLOTS;
    }

    /**
     * @return how many slots hold items
     */
    public int usedSlots() {
        return this.contents.usedSlots();
    }

    /**
     * @return the nine-bit mask of the used slots: bit n is set while slot n holds items
     */
    public int usedMask() {
        return this.usedMask;
    }

    private int computeMask() {
        int mask = 0;
        for (int slot = 0; slot < SLOTS; slot++) {
            if (this.contents.slotUsed(slot)) {
                mask |= 1 << slot;
            }
        }
        return mask;
    }

    /**
     * @return how many slots are empty
     */
    public int freeSlots() {
        return this.contents.freeSlots();
    }

    /**
     * @return how many items the slate holds, over all slots and any overflow
     */
    public int used() {
        return this.contents.used();
    }

    /**
     * @return whether saved contents exceed the slots and wait as extractable overflow
     */
    public boolean hasOverflow() {
        return this.contents.hasOverflow();
    }

    /**
     * @return how many items of the stack's kind the slate holds
     */
    public int count(ItemStack like) {
        return this.contents.count(like);
    }

    /**
     * @return how many items of the stack's kind the slate can still take, including room in a partial stack
     */
    public int room(ItemStack stack) {
        return this.contents.room(stack);
    }

    /**
     * @return how many items of the stack's kind lie in partial stacks of this slate
     */
    public int partialCount(ItemStack like) {
        return this.contents.partialCount(like);
    }

    /**
     * @return the kinds the slate holds, each once
     */
    public List<ArchiveContents.Entry> entries() {
        return this.contents.entries();
    }

    /**
     * Puts items in, as many as fit. The result is exact.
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
     * Takes items out, as many as there are. The result is exact.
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
     * Empties the slate without giving the items anywhere. The owner stays.
     */
    public void clear() {
        if (this.contents.used() > 0) {
            this.contents.clear();
            this.changed();
        }
    }

    /**
     * @return the order that owns the slate, if one does
     */
    public Optional<UUID> owner() {
        return this.owner;
    }

    /**
     * @param owner the order that owns the slate, or empty for none
     */
    public void setOwner(Optional<UUID> owner) {
        Optional<UUID> updated = owner == null ? Optional.empty() : owner;
        if (this.owner.equals(updated)) {
            return;
        }
        this.owner = updated;
        this.changed();
        if (this.level != null && !this.level.isClientSide()) {
            this.wall().ifPresent(ref -> ArchiveWalls.refreshActive((ServerLevel) this.level, ref.index()));
        }
    }

    /**
     * @return the formed wall this slate belongs to, if it belongs to one
     */
    public Optional<ArchiveWallRef> wall() {
        return this.wall;
    }

    /**
     * Sets the wall reference. A slate outside a formed wall has none.
     */
    public void setWall(Optional<ArchiveWallRef> wall) {
        this.wall = wall == null ? Optional.empty() : wall;
        this.setChanged();
    }

    /**
     * @return the index position of the wall this slate belongs to, if any
     */
    public Optional<BlockPos> wallIndex() {
        return this.wall.map(ArchiveWallRef::index);
    }

    /**
     * The contents as the vessel code sees them; package-private so only the archive package changes them directly.
     */
    ArchiveContents contents() {
        return this.contents;
    }

    /**
     * Tells the block, its clients and its comparator that the contents or owner changed. The used mask is sent only when it changes.
     */
    void changed() {
        this.setChanged();
        int mask = this.computeMask();
        if (mask != this.usedMask) {
            this.usedMask = mask;
            if (this.level != null && !this.level.isClientSide()) {
                this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        if (this.level != null && !this.level.isClientSide()) {
            ArchiveSlateBlock.updateClaimed(this.level, this.worldPosition);
            this.updateComparators();
        }
    }

    private void updateComparators() {
        if (!(this.level instanceof ServerLevel server)) {
            return;
        }
        BlockState state = this.getBlockState();
        server.updateNeighbourForOutputSignal(this.worldPosition, state.getBlock());
        this.wall().ifPresent(ref -> {
            if (server.isLoaded(ref.index())) {
                BlockState indexState = server.getBlockState(ref.index());
                if (indexState.getBlock() instanceof ArchiveIndexBlock) {
                    server.updateNeighbourForOutputSignal(ref.index(), indexState.getBlock());
                }
            }
        });
    }

    /**
     * Starts a transaction over the contents. Committing keeps the changes; closing without a commit takes them back, and tells the block
     * so.
     */
    public Transaction begin() {
        return new Transaction(this.contents.begin());
    }

    /**
     * The lines a right-click with an empty hand tells: the used slots of the slate and the item of the order that owns it, if any.
     */
    public List<Component> describe(Level level) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.principiamagica.archive.slate.used", this.usedSlots(), SLOTS));
        if (this.owner.isPresent()) {
            lines.add(Component.translatable("gui.principiamagica.archive.order", this.orderItem(level)));
        } else {
            lines.add(Component.translatable("gui.principiamagica.archive.unowned"));
        }
        return lines;
    }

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
        return Component.translatable("gui.principiamagica.archive.order.unknown");
    }

    /**
     * The contents drop with the slate, once, in full stacks, and only this slate's own content drops. The production that owns it loses
     * it with its items, at once, so the record never counts them after they dropped.
     */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (this.level != null && !this.level.isClientSide()) {
            for (ItemStack stack : this.contents.drain()) {
                Containers.dropItemStack(this.level, pos.getX(), pos.getY(), pos.getZ(), stack);
            }
            if (this.level instanceof ServerLevel server) {
                Productions.slateRemoved(server, pos);
            }
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.owner = input.read(OWNER_KEY, UUIDUtil.CODEC);
        this.wall = input.read(WALL_KEY, ArchiveWallRef.CODEC);
        if (this.owner == null) {
            this.owner = Optional.empty();
        }
        if (this.wall == null) {
            this.wall = Optional.empty();
        }
        this.contents.clear();
        int overflow = this.contents.load(input.read(CONTENTS_KEY, ArchiveContents.ENTRIES).orElse(List.of()));
        if (overflow > 0) {
            LOGGER.warn("A saved archive slate at {} holds {} items beyond its slots; they stay extractable as overflow",
                    this.worldPosition, overflow);
        }
        // The client update tag carries only the mask; the saved slate carries the contents, from which the mask is derived.
        int storedMask = input.getIntOr(USED_MASK_KEY, -1);
        this.usedMask = storedMask >= 0 ? storedMask & MASK_BITS : this.computeMask();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store(CONTENTS_KEY, ArchiveContents.ENTRIES, this.contents.entries());
        this.owner.ifPresent(id -> output.store(OWNER_KEY, UUIDUtil.CODEC, id));
        this.wall.ifPresent(ref -> output.store(WALL_KEY, ArchiveWallRef.CODEC, ref));
    }

    /**
     * The client gets only the nine-bit used-slot mask with the chunk, never the items.
     */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt(USED_MASK_KEY, this.usedMask);
        return tag;
    }

    /**
     * Sent only when the used mask changes, see {@link #changed()}.
     */
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel server && this.wall.isPresent()
                && this.getBlockState().getBlock() instanceof ArchiveSlateBlock) {
            ArchiveWallRef ref = this.wall.get();
            ArchiveWalls.reconcileOrQueue(server, new ArchiveWall(ref.index(),
                    this.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING), ref.shape()));
            ArchiveWalls.refreshActive(server, ref.index());
        }
    }

    /**
     * A transaction over the slate's contents: its changes are kept when committed, and taken back when closed without a commit, and then
     * the block is told.
     */
    public final class Transaction implements AutoCloseable {

        private final ArchiveContents.Transaction inner;

        private Transaction(ArchiveContents.Transaction inner) {
            this.inner = inner;
        }

        public void commit() {
            this.inner.commit();
        }

        @Override
        public void close() {
            this.inner.close();
            ArchiveSlateBlockEntity.this.changed();
        }
    }
}
