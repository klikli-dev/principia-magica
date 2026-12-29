// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.shelf;

import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipes;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.WorkshopRecipe;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopProductions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.world.ContainerHelper;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopRecipes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.minecraft.world.Container;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The nine slots of a tablet shelf. Each slot holds one written Recipe Tablet; a blank tablet is refused, so the shelf only ever offers recipes.
 * Its item capability lets pipes and other mods move the tablets; the workshop's golems read the tablets as recipes, see
 * {@link com.klikli_dev.principiamagica.content.golem.workshop.WorkshopRecipes}.
 */
public class TabletShelfBlockEntity extends BlockEntity implements Container {

    /**
     * The number of tablets a shelf holds.
     */
    public static final int SLOTS = 9;

    private NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private final ResourceHandler<ItemResource> itemCapability = VanillaContainerWrapper.of(this);

    public TabletShelfBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.TABLET_SHELF.get(), pos, state);
    }

    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Item.BLOCK, BlockEntityTypeRegistry.TABLET_SHELF.get(), (shelf, side) -> shelf.itemCapability);
    }

    /**
     * @return true if the stack is a written Recipe Tablet that a shelf may hold: a crafting tablet that makes a result, or a machine tablet whose
     * recipe is valid, see {@link MachineRecipes#problem}. A shelf holds no other kind.
     */
    public static boolean holdsRecipe(ItemStack stack) {
        Optional<MachineRecipe> machine = RecipeTabletItem.machineOf(stack);
        if (machine.isPresent()) {
            return MachineRecipes.problem(machine.get()).isEmpty();
        }
        return RecipeTabletItem.isWritten(stack) && RecipeTabletItem.statusOf(RecipeTabletItem.recipeOf(stack)) == RecipeTabletItem.Status.MAKES;
    }

    /**
     * @return the written tablets of the shelf, in slot order, as stacks of one. Empty slots are left out.
     */
    public List<ItemStack> tablets() {
        return this.items.stream().filter(stack -> !stack.isEmpty()).toList();
    }

    /**
     * @return the recipes of the shelf's tablets in slot order, in either form, see {@link WorkshopRecipe}. A machine tablet whose recipe is no longer
     * valid is left out, as it makes nothing. Empty slots are left out.
     */
    public List<WorkshopRecipe> written() {
        List<WorkshopRecipe> written = new ArrayList<>();
        for (ItemStack stack : this.tablets()) {
            Optional<MachineRecipe> machine = RecipeTabletItem.machineOf(stack);
            if (machine.isEmpty()) {
                written.add(RecipeTabletItem.recipeOf(stack));
            } else if (MachineRecipes.problem(machine.get()).isEmpty()) {
                written.add(machine.get());
            }
        }
        return List.copyOf(written);
    }

    /**
     * @return the crafting recipes of the shelf's tablets, in slot order, see {@link TabletRecipe}. Machine tablets and empty slots are left out.
     */
    public List<TabletRecipe> recipes() {
        return this.tablets().stream()
                .filter(stack -> RecipeTabletItem.machineOf(stack).isEmpty())
                .map(RecipeTabletItem::recipeOf)
                .toList();
    }

    /**
     * @return the machine recipes of the shelf's tablets, in slot order, see {@link MachineRecipe}. Crafting tablets and empty slots are left out.
     */
    public List<MachineRecipe> machineRecipes() {
        return this.tablets().stream()
                .map(RecipeTabletItem::machineOf)
                .flatMap(Optional::stream)
                .toList();
    }

    /**
     * Puts one tablet into the first empty slot, and tells the block the count changed.
     *
     * @return true if the tablet went into the shelf
     */
    public boolean addTablet(ItemStack tablet) {
        if (!holdsRecipe(tablet)) {
            return false;
        }

        for (int slot = 0; slot < SLOTS; slot++) {
            if (this.items.get(slot).isEmpty()) {
                this.items.set(slot, tablet.copyWithCount(1));
                this.changed();
                return true;
            }
        }
        return false;
    }

    /**
     * Places one written tablet into the given empty slot without triggering block updates or cache invalidation.
     * Call {@link #finishBatchChange()} once after moving tablets into this shelf.
     *
     * @return true if the tablet was placed
     */
    public boolean putTabletSilent(int slot, ItemStack tablet) {
        if (slot < 0 || slot >= SLOTS || !holdsRecipe(tablet) || !this.items.get(slot).isEmpty()) {
            return false;
        }

        this.items.set(slot, tablet.copyWithCount(1));
        return true;
    }

    /**
     * Commits batched changes made with {@link #putTabletSilent} to the chunk, block state, comparator and clients, without invalidating
     * {@link WorkshopRecipes} per shelf. The caller invalidates the workshop cache once.
     */
    public void finishBatchChange() {
        super.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            TabletShelfBlock.updateCount(this.level, this.worldPosition, this);
            this.level.updateNeighbourForOutputSignal(this.worldPosition, this.getBlockState().getBlock());
        }
    }

    /**
     * Takes the last tablet off the shelf.
     *
     * @return the tablet, or empty if the shelf holds none
     */
    public ItemStack takeLastTablet() {
        for (int slot = SLOTS - 1; slot >= 0; slot--) {
            if (!this.items.get(slot).isEmpty()) {
                ItemStack taken = this.items.get(slot);
                this.items.set(slot, ItemStack.EMPTY);
                this.changed();
                return taken;
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * @return the number of tablets on the shelf, the value of the block's tablets property
     */
    public int tabletCount() {
        return (int) this.items.stream().filter(stack -> !stack.isEmpty()).count();
    }

    /**
     * Tells the block the contents changed, so the count, the comparator and the clients follow.
     */
    private void changed() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            TabletShelfBlock.updateCount(this.level, this.worldPosition, this);
            this.level.updateNeighbourForOutputSignal(this.worldPosition, this.getBlockState().getBlock());
        }
    }

    /**
     * Every change of the shelf's items drops the cached recipes of the workshop the shelf is in, see {@link WorkshopRecipes}. A change while the
     * shelf loads has no level yet, and nothing is cached then.
     */
    @Override
    public void setChanged() {
        super.setChanged();
        WorkshopProductions.tabletsChanged();
        if (this.level instanceof ServerLevel server) {
            WorkshopRecipes.invalidateShelf(server, this.worldPosition);
        }
    }

    /**
     * The slots go with the chunk, so the client draws the tablets of the shelf, see
     * {@link com.klikli_dev.principiamagica.content.golem.workshop.shelf.client.TabletShelfRenderer}.
     */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveWithoutMetadata(registries);
    }

    /**
     * Sent only when the contents change, through {@link TabletShelfBlock#updateCount} in {@link #changed()}, which flags the chunk. The
     * packet carries the same tag as the chunk.
     */
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /**
     * The tablets are dropped with the shelf, like a coffer's contents. The shelf's recipes are dropped from the workshop's cache too.
     */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (this.level != null) {
            Containers.dropContents(this.level, pos, this);
            if (this.level instanceof ServerLevel server) {
                WorkshopRecipes.invalidateShelf(server, pos);
            }
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, this.items);
        // Only written tablets are kept: a blank one in the saved slots is dropped on load
        for (int slot = 0; slot < SLOTS; slot++) {
            if (!holdsRecipe(this.items.get(slot))) {
                this.items.set(slot, ItemStack.EMPTY);
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, this.items);
    }

    @Override
    public int getContainerSize() {
        return SLOTS;
    }

    @Override
    public boolean isEmpty() {
        return this.items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return this.items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack removed = this.items.get(slot).split(amount);
        if (!removed.isEmpty()) {
            this.changed();
        }
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack removed = this.items.get(slot);
        this.items.set(slot, ItemStack.EMPTY);
        return removed;
    }

    /**
     * Only written tablets go into a slot, one at a time.
     */
    @Override
    public void setItem(int slot, ItemStack stack) {
        this.items.set(slot, holdsRecipe(stack) ? stack.copyWithCount(1) : ItemStack.EMPTY);
        this.changed();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return holdsRecipe(stack);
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
        this.items.replaceAll(stack -> ItemStack.EMPTY);
    }
}
