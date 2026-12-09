// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk;

import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The block entity of a {@link ScribesDeskBlock}. It lives on the scribe half only, and holds the seshta papyrus being solved, in its single slot.
 * <p>
 * The sacrifice and phial slots of the desk menu are not stored here: they belong to the menu, and their items go back to the player when
 * the menu closes.
 */
public class ScribesDeskBlockEntity extends BlockEntity implements Container {

    private static final String PAPYRUS_KEY = "papyrus";

    private ItemStack papyrus = ItemStack.EMPTY;

    public ScribesDeskBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.SCRIBES_DESK.get(), pos, state);
    }

    /**
     * @return the papyrus in the slot, empty if there is none.
     */
    public ItemStack getPapyrus() {
        return this.papyrus;
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.papyrus = input.read(PAPYRUS_KEY, ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!this.papyrus.isEmpty()) {
            output.store(PAPYRUS_KEY, ItemStack.OPTIONAL_CODEC, this.papyrus);
        }
    }

    /**
     * The papyrus is dropped when the desk is broken, like the contents of any container.
     */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (this.level != null) {
            Containers.dropContents(this.level, pos, this);
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public int getContainerSize() {
        return 1;
    }

    @Override
    public boolean isEmpty() {
        return this.papyrus.isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot == 0 ? this.papyrus : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (slot != 0 || this.papyrus.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack taken = this.papyrus.split(amount);
        this.setChanged();
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (slot != 0) {
            return ItemStack.EMPTY;
        }
        ItemStack taken = this.papyrus;
        this.papyrus = ItemStack.EMPTY;
        return taken;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot == 0) {
            this.papyrus = stack;
            this.setChanged();
        }
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        this.papyrus = ItemStack.EMPTY;
    }
}
