// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.trough;

import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.AmountSmoother;
import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.LibationTank;
import com.klikli_dev.principiamagica.content.libation.SyncThrottle;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;

/**
 * The imbuing trough holds a single libation in a {@link LibationTank}, filled by a spout, a tap or a phial.
 * <p>
 * Steeping is stubbed: the trough does not process items yet, so its item handler refuses everything. Imbuing replaces this.
 */
public class ImbuingTroughBlockEntity extends LibationBlockEntity implements LibationContainer {

    private final SyncThrottle sync = new SyncThrottle(this);
    private final LibationTank tank = new LibationTank(VesselLimits.T1, this.sync);
    private final ItemStacksResourceHandler items = new ItemHandler();
    /**
     * Client-only: the volume shown, eased towards the synced volume, see {@link #getDisplayedVolume}.
     */
    private final AmountSmoother displayedVolume = new AmountSmoother();

    public ImbuingTroughBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.IMBUING_TROUGH.get(), pos, state);
    }

    /**
     * @return the item held by the trough, or empty.
     */
    public ItemStack getItem() {
        ItemResource resource = this.items.getResource(0);
        return resource.isEmpty() ? ItemStack.EMPTY : resource.toStack(this.items.getAmountAsInt(0));
    }

    /**
     * Client-only. Eases the volume shown towards the synced volume, so that throttled syncs look smooth.
     *
     * @return the volume in mB to draw, see {@link AmountSmoother}.
     */
    public float getDisplayedVolume(long gameTime, float partialTick) {
        return this.displayedVolume.update(this.tank.libation().volume(), gameTime, partialTick);
    }

    @Override
    public Libation getLibation() {
        return this.tank.libation();
    }

    @Override
    public LibationTank libationTank() {
        return this.tank;
    }

    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, BlockEntityTypeRegistry.IMBUING_TROUGH.get(), (trough, side) -> trough.tank);
        event.registerBlockEntity(Capabilities.Item.BLOCK, BlockEntityTypeRegistry.IMBUING_TROUGH.get(), (trough, side) -> trough.items);
    }

    @Override
    public int comparatorSignal() {
        return this.tank.comparatorSignal();
    }

    /**
     * Items are refused until steeping is replaced by imbuing, so the trough does not take any interaction.
     */
    @Override
    public InteractionResult useItemOn(ItemStack held, Player player, InteractionHand hand) {
        return InteractionResult.PASS;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, ImbuingTroughBlockEntity blockEntity) {
        if (level.isClientSide()) {
            return;
        }
        blockEntity.sync.tick();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        this.dropItem(this.getItem());
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        this.tank.set(components.getOrDefault(DataComponentRegistry.STORED_LIBATION.get(), Libation.EMPTY));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        if (!this.tank.isEmpty()) {
            components.set(DataComponentRegistry.STORED_LIBATION.get(), this.tank.libation());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items.deserialize(input.childOrEmpty("items"));
        this.tank.deserialize(input.childOrEmpty("libation"));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.items.serialize(output.child("items"));
        this.tank.serialize(output.child("libation"));
    }

    /**
     * Holds one item, but accepts none until steeping is replaced by imbuing.
     */
    private final class ItemHandler extends ItemStacksResourceHandler {
        private ItemHandler() {
            super(1);
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            return false;
        }

        @Override
        protected int getCapacity(int index, ItemResource resource) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int index, ItemStack previousContents) {
            ImbuingTroughBlockEntity.this.sync.syncNow();
        }
    }
}
