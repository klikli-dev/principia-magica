// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board;

import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * The block entity of an order board. It holds only the id of its workshop; the workshop itself, with its orders, parts and settings, is saved with
 * the server, see {@link com.klikli_dev.principiamagica.content.golem.workshop.Workshops}.
 */
public class OrderBoardBlockEntity extends BlockEntity {

    private Optional<UUID> workshop = Optional.empty();
    private @Nullable SavedBoardLinks capturedLinks;

    public OrderBoardBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.ORDER_BOARD.get(), pos, state);
    }

    /**
     * @return the links and parts captured when this board was broken, or null if not broken or empty
     */
    public @Nullable SavedBoardLinks capturedLinks() {
        return this.capturedLinks;
    }

    /**
     * @return the id of the workshop this board belongs to, if it has one yet
     */
    public Optional<UUID> workshop() {
        return this.workshop;
    }

    /**
     * Sets the workshop the board belongs to, and sends the change to the clients, so their hints know whether the board has a workshop.
     */
    public void setWorkshop(Optional<UUID> workshopId) {
        this.workshop = workshopId;
        this.setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /**
     * The client copies the workshop id with the chunk and with every update, see {@link #setWorkshop}.
     */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveWithoutMetadata(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /**
     * The workshop ends with the board: its orders are cancelled, its golems and parts are unlinked, see
     * {@link com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards#dissolve}. Called before the block entity is removed.
     */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (this.level instanceof ServerLevel serverLevel && this.workshop.isPresent()) {
            UUID id = this.workshop.get();
            this.capturedLinks = Workshops.of(serverLevel).get(id).flatMap(SavedBoardLinks::capture).orElse(null);
            WorkshopBoards.dissolve(serverLevel, id);
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.workshop = input.read("workshop", UUIDUtil.CODEC);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.workshop.ifPresent(id -> output.store("workshop", UUIDUtil.CODEC, id));
    }
}
