// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.block;

import com.klikli_dev.principiamagica.content.libation.FixedSizeItemStacksResourceHandler;
import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticAim;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticHelper;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticNode;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.PlayerInventoryWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Holds 1 physical reagent item floating inside an aimable brass sight-ring. When a Libation-charged Meridian ray
 * passes through this stand, it appends the held item to the active step's ordered sequence.
 */
public class LensStandBlockEntity extends LibationBlockEntity implements OpticNode {

    private final FixedSizeItemStacksResourceHandler items = new FixedSizeItemStacksResourceHandler(1) {
        @Override
        protected int getCapacity(int index, ItemResource resource) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int index, ItemStack previousContents) {
            if (LensStandBlockEntity.this.level != null && !LensStandBlockEntity.this.level.isClientSide()) {
                LibationUtils.sync(LensStandBlockEntity.this);
            }
        }
    };
    private OpticAim aim = OpticAim.DEFAULT;
    private boolean slipped;

    public LensStandBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.LENS_STAND.get(), pos, state);
    }

    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Item.BLOCK, BlockEntityTypeRegistry.LENS_STAND.get(), (be, side) -> be.items);
    }

    public ItemStack getItem() {
        ItemResource res = this.items.getResource(0);
        return res.isEmpty() ? ItemStack.EMPTY : res.toStack(this.items.getAmountAsInt(0));
    }

    public void setItem(ItemStack stack) {
        try (Transaction tx = Transaction.open(null)) {
            ItemResource cur = this.items.getResource(0);
            if (!cur.isEmpty()) {
                this.items.extract(0, cur, this.items.getAmountAsInt(0), tx);
            }
            if (!stack.isEmpty()) {
                this.items.insert(0, ItemResource.of(stack), 1, tx);
            }
            tx.commit();
        }
        LibationUtils.sync(this);
    }

    public ItemStack takeOne() {
        ItemStack current = this.getItem();
        if (current.isEmpty()) {
            return ItemStack.EMPTY;
        }
        this.setItem(ItemStack.EMPTY);
        return current.copyWithCount(1);
    }

    @Override
    public InteractionResult useItemOn(ItemStack held, Player player, InteractionHand hand) {
        if (held.isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (this.level == null || this.level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!this.getItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        try (Transaction tx = Transaction.open(null)) {
            int moved = this.items.insert(0, ItemResource.of(held), 1, tx);
            if (moved > 0) {
                PlayerInventoryWrapper.of(player).getHandSlot(hand).extract(ItemResource.of(held), 1, tx);
                tx.commit();
                this.level.playSound(null, this.worldPosition, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.7F, 1.1F);
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult useWithoutItem(Player player) {
        if (this.getItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (this.level == null || this.level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        ItemStack taken = this.takeOne();
        if (!taken.isEmpty()) {
            player.getInventory().placeItemBackInInventory(taken);
            this.level.playSound(null, this.worldPosition, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.7F, 1.0F);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public Vec3 opticalCenter() {
        return Vec3.atLowerCornerOf(this.worldPosition).add(0.5, 0.85, 0.5);
    }

    @Override
    public OpticAim aim() {
        return this.aim;
    }

    @Override
    public void setAim(OpticAim aim) {
        this.aim = aim;
        LibationUtils.sync(this);
    }

    @Override
    public boolean isSlipped() {
        return this.slipped;
    }

    @Override
    public void setSlipped(boolean slipped) {
        this.slipped = slipped;
        LibationUtils.sync(this);
    }

    @Override
    public void onAimClicked(ServerPlayer player, boolean sneaking) {
        if (this.level != null) {
            OpticHelper.handleAimClick(this.level, this.worldPosition, this, player, sneaking);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        this.dropItems(this.getItem());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items.deserialize(input.childOrEmpty("items"));
        this.aim = input.read("aim", OpticAim.CODEC).orElse(OpticAim.DEFAULT);
        this.slipped = input.getBooleanOr("slipped", false);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.items.serialize(output.child("items"));
        output.store("aim", OpticAim.CODEC, this.aim);
        if (this.slipped) {
            output.putBoolean("slipped", true);
        }
    }
}
