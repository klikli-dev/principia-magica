// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation;

import com.klikli_dev.principiamagica.content.meridian.optics.MeridianFault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Base of the libation block entities that are synced to the clients and interacted with by players.
 * <p>
 * This is a shallow base on purpose: it holds no state, only the overrides that every such block entity needs (Java does not
 * inherit them from interfaces), and no-op defaults for the interaction and comparator hooks. The state and behaviour live in
 * composed components, such as {@link LibationTank}, {@link LibationDrain} and {@link ProgressTracker}.
 */
public abstract class LibationBlockEntity extends BlockEntity {

    private @Nullable MeridianFault rayFailure;

    protected LibationBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /**
     * Called when the player uses the block with an item in hand. By default an empty hand falls through to {@link #useWithoutItem}, and a
     * held item passes on to the item, so that it is placed or used by its own item use. Hosts that take items override this.
     *
     * @return the result of the interaction.
     */
    public InteractionResult useItemOn(ItemStack held, Player player, InteractionHand hand) {
        return held.isEmpty() ? InteractionResult.TRY_WITH_EMPTY_HAND : InteractionResult.PASS;
    }

    /**
     * Called when the player uses the block with an empty hand.
     *
     * @return the result of the interaction, {@link InteractionResult#PASS} by default.
     */
    public InteractionResult useWithoutItem(Player player) {
        return InteractionResult.PASS;
    }

    /**
     * @return the comparator signal of the block entity, 0 by default.
     */
    public int comparatorSignal() {
        return 0;
    }

    /**
     * @return the ray fault this optic is the offending node of, synced to clients for the HUD, Jade and stylus hint.
     */
    public @Nullable MeridianFault rayFailure() {
        return this.rayFailure;
    }

    public void setRayFailure(@Nullable MeridianFault failure) {
        if (this.rayFailure == failure) {
            return;
        }
        this.rayFailure = failure;
        if (this.level != null && !this.level.isClientSide()) {
            LibationUtils.sync(this);
        }
    }

    /**
     * Drops the stack at the centre of the block, when the block entity is removed. Does nothing for empty stacks.
     */
    protected void dropItem(ItemStack stack) {
        if (this.level != null && !stack.isEmpty()) {
            Containers.dropItemStack(this.level, this.worldPosition.getX() + 0.5D, this.worldPosition.getY() + 0.5D, this.worldPosition.getZ() + 0.5D, stack);
        }
    }

    /**
     * Drops all the given stacks at the block, when the block entity is removed.
     */
    protected void dropItems(ItemStack... stacks) {
        if (this.level != null) {
            Containers.dropContents(this.level, this.worldPosition, NonNullList.of(ItemStack.EMPTY, stacks));
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.rayFailure = input.read("ray_failure", MeridianFault.CODEC).orElse(null);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (this.rayFailure != null) {
            output.store("ray_failure", MeridianFault.CODEC, this.rayFailure);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
