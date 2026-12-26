// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.coffer;

import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;

import java.util.List;
import java.util.Objects;

/**
 * The block entity of a {@link CofferBlock}. It holds the coffer's items, in as many slots as its {@link CofferTier}, and it counts the
 * players and golems that have the coffer open, the way a barrel does: the coffer's OPEN state follows the count, with its sound.
 * <p>
 * The items are exposed to pipes and golems as an item handler on every side, and the comparator reads the fullness of the coffer. The
 * items are dropped when the coffer is removed.
 */
public class CofferBlockEntity extends BaseContainerBlockEntity {

    private final CofferTier tier;
    private NonNullList<ItemStack> items;
    private final ResourceHandler<ItemResource> itemCapability;

    private final ContainerOpenersCounter openersCounter = new ContainerOpenersCounter() {
        {
            Objects.requireNonNull(CofferBlockEntity.this);
        }

        @Override
        protected void onOpen(Level level, BlockPos pos, BlockState state) {
            CofferBlockEntity.this.playSound(state, SoundRegistry.COFFER_OPEN.get());
            CofferBlockEntity.this.updateBlockState(state, true);
        }

        @Override
        protected void onClose(Level level, BlockPos pos, BlockState state) {
            CofferBlockEntity.this.playSound(state, SoundRegistry.COFFER_CLOSE.get());
            CofferBlockEntity.this.updateBlockState(state, false);
        }

        @Override
        protected void openerCountChanged(Level level, BlockPos pos, BlockState state, int previous, int current) {
        }

        @Override
        public boolean isOwnContainer(Player player) {
            return player.containerMenu instanceof CofferMenu menu && menu.getContainer() == CofferBlockEntity.this;
        }
    };

    public CofferBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.COFFER.get(), pos, state);
        this.tier = ((CofferBlock) state.getBlock()).tier();
        this.items = NonNullList.withSize(this.tier.slots(), ItemStack.EMPTY);
        this.itemCapability = VanillaContainerWrapper.of(this);
    }

    /**
     * The items are an item handler on every side, so pipes and golems can move them.
     */
    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Item.BLOCK, BlockEntityTypeRegistry.COFFER.get(), (coffer, side) -> coffer.itemCapability);
    }

    /**
     * @return the tier of the coffer, which sets its size.
     */
    public CofferTier tier() {
        return this.tier;
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items = NonNullList.withSize(this.tier.slots(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, this.items);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, this.items);
    }

    @Override
    public int getContainerSize() {
        return this.items.size();
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return this.items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    /**
     * Empties the slots. The list keeps its size, the coffer's slots never disappear.
     */
    @Override
    public void clearContent() {
        this.items.replaceAll(stack -> ItemStack.EMPTY);
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.principiamagica." + this.tier.id());
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return new CofferMenu(containerId, inventory, this, this.tier);
    }

    /**
     * The contents are dropped with the coffer, the coffer item itself keeps only its name.
     */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (this.level != null) {
            Containers.dropContents(this.level, pos, this);
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    public void startOpen(ContainerUser containerUser) {
        if (!this.remove && !containerUser.getLivingEntity().isSpectator()) {
            this.openersCounter.incrementOpeners(containerUser.getLivingEntity(), this.getLevel(), this.getBlockPos(), this.getBlockState(),
                    containerUser.getContainerInteractionRange());
        }
    }

    @Override
    public void stopOpen(ContainerUser containerUser) {
        if (!this.remove && !containerUser.getLivingEntity().isSpectator()) {
            this.openersCounter.decrementOpeners(containerUser.getLivingEntity(), this.getLevel(), this.getBlockPos(), this.getBlockState());
        }
    }

    @Override
    public List<ContainerUser> getEntitiesWithContainerOpen() {
        return this.openersCounter.getEntitiesWithContainerOpen(this.getLevel(), this.getBlockPos());
    }

    /**
     * Rechecks the openers, so a player or golem that left without closing the coffer does not keep it open.
     */
    public void recheckOpen() {
        if (!this.remove) {
            this.openersCounter.recheckOpeners(this.getLevel(), this.getBlockPos(), this.getBlockState());
        }
    }

    private void updateBlockState(BlockState state, boolean isOpen) {
        this.level.setBlock(this.getBlockPos(), state.setValue(BlockStateProperties.OPEN, isOpen), 3);
    }

    private void playSound(BlockState state, SoundEvent event) {
        Vec3i direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING).getUnitVec3i();
        double x = this.worldPosition.getX() + 0.5 + direction.getX() / 2.0;
        double y = this.worldPosition.getY() + 0.5 + direction.getY() / 2.0;
        double z = this.worldPosition.getZ() + 0.5 + direction.getZ() / 2.0;
        this.level.playSound(null, x, y, z, event, SoundSource.BLOCKS, 0.5F, this.level.getRandom().nextFloat() * 0.1F + 0.9F);
    }
}
