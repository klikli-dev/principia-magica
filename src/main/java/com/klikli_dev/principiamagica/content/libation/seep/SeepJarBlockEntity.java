// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.seep;

import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.ImbuementStrength;
import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.libation.SyncThrottle;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.DelegatingResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.PlayerInventoryWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.List;

/**
 * A storage jar imbued with a Mire core. It slowly seeps water into an internal tank, faster with Sap and roomier
 * with Silt, from the modifiers of its imbuement. The tank is exposed extract-only through the fluid capability, and
 * the jar pushes its water into the fluid handler directly below every cycle, so a Libation Slab below it stays
 * topped up: the slab's water handler accepts water through its fluid capability, see
 * {@link com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlockEntity}. An empty bucket takes a full
 * bucket of seeped water when the tank holds at least 1000 mB.
 * <p>
 * Only an empty storage jar can be imbued into a seep jar, see the imbuing recipe: a jar holding libation must be
 * emptied first, its libation is never taken into the seep jar.
 */
public class SeepJarBlockEntity extends LibationBlockEntity {

    /**
     * The base capacity of the water tank in mB, plus 1000 mB per Silt.
     */
    public static final int BASE_CAPACITY = 1000;
    /**
     * The water seeped per cycle in mB, plus 50% per Sap.
     */
    public static final int BASE_RATE = 50;
    /**
     * Ticks between two seeping cycles.
     */
    public static final int CYCLE_TICKS = 20;

    private final SyncThrottle sync = new SyncThrottle(this);
    private final FluidStacksResourceHandler water = new WaterHandler();
    private final ResourceHandler<FluidResource> fluidCapability = new ExtractOnlyResourceHandler(this.water);
    private Imbuement imbuement = new Imbuement(List.of());
    private int tickCounter;

    public SeepJarBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.SEEP_JAR.get(), pos, state);
    }

    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, BlockEntityTypeRegistry.SEEP_JAR.get(), (jar, side) -> jar.fluidCapability);
    }

    public Imbuement imbuement() {
        return this.imbuement;
    }

    /**
     * @return the capacity of the water tank in mB: the base plus 1000 per Silt of the imbuement.
     */
    public int capacity() {
        return BASE_CAPACITY + 1000 * ImbuementStrength.strength(this.imbuement, ImbuementStrength.SILT);
    }

    /**
     * @return the water seeped per cycle in mB: the base rate plus 50% per Sap of the imbuement.
     */
    public int seepRate() {
        int sap = ImbuementStrength.strength(this.imbuement, ImbuementStrength.SAP);
        return (int) (BASE_RATE * (1.0 + 0.5 * sap));
    }

    /**
     * @return the stored water in mB.
     */
    public int getWater() {
        return this.water.getAmountAsInt(0);
    }

    @Override
    public int comparatorSignal() {
        return LibationUtils.comparatorSignal(this.getWater(), this.capacity());
    }

    public static void tick(Level level, BlockPos pos, BlockState state, SeepJarBlockEntity blockEntity) {
        if (level.isClientSide()) {
            return;
        }
        blockEntity.serverTick(level, pos);
        blockEntity.sync.tick();
    }

    private void serverTick(Level level, BlockPos pos) {
        if (++this.tickCounter % CYCLE_TICKS != 0) {
            return;
        }
        if (this.getWater() < this.capacity()) {
            try (Transaction transaction = Transaction.open(null)) {
                this.water.insert(0, FluidResource.of(Fluids.WATER), this.seepRate(), transaction);
                transaction.commit();
            }
        }
        this.pushToBelow(level, pos);
    }

    /**
     * Pushes the seeped water into the fluid handler directly below, if there is one. A Libation Slab below accepts
     * it through its water input, which the slab exposes insert-only on its fluid capability.
     */
    private void pushToBelow(Level level, BlockPos pos) {
        if (this.getWater() <= 0) {
            return;
        }
        ResourceHandler<FluidResource> below = level.getCapability(Capabilities.Fluid.BLOCK, pos.below(), Direction.UP);
        if (below == null) {
            return;
        }
        try (Transaction transaction = Transaction.open(null)) {
            ResourceHandlerUtil.move(this.water, below, resource -> resource.getFluid() == Fluids.WATER, this.getWater(), transaction);
            transaction.commit();
        }
    }

    @Override
    public InteractionResult useItemOn(ItemStack held, Player player, InteractionHand hand) {
        if (held.isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (this.level.isClientSide()) {
            return held.is(Items.BUCKET) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        if (held.is(Items.BUCKET)) {
            return this.useEmptyBucket(player, hand);
        }
        if (!FluidUtil.getFirstStackContained(held).isEmpty()) {
            LibationUtils.message(player, "message.principiamagica.seep_jar.extract_only");
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    /**
     * An empty bucket takes exactly 1000 mB when the tank holds that much, or nothing with a message when it does not.
     */
    private InteractionResult useEmptyBucket(Player player, InteractionHand hand) {
        if (this.getWater() < 1000) {
            LibationUtils.message(player, "message.principiamagica.seep_jar.not_enough_water");
            return InteractionResult.SUCCESS;
        }
        try (Transaction transaction = Transaction.open(null)) {
            int taken = this.water.extract(0, FluidResource.of(Fluids.WATER), 1000, transaction);
            if (taken != 1000) {
                return InteractionResult.SUCCESS;
            }
            if (!player.hasInfiniteMaterials()) {
                player.getItemInHand(hand).shrink(1);
            }
            PlayerInventoryWrapper.of(player).placeItemBackInInventory(ItemResource.of(new ItemStack(Items.WATER_BUCKET)), 1, transaction);
            transaction.commit();
        }
        this.level.playSound(null, this.worldPosition, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
        this.sync.syncNow();
        return InteractionResult.SUCCESS;
    }

    /**
     * Restores the imbuement and water that a broken seep jar kept in its item. A stored libation is ignored: a seep
     * jar never holds one.
     */
    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        this.imbuement = Imbuement.of(components.get(DataComponentRegistry.IMBUEMENT.get()));
        int water = components.getOrDefault(DataComponentRegistry.STORED_WATER.get(), 0);
        if (water > 0) {
            try (Transaction transaction = Transaction.open(null)) {
                this.water.insert(0, FluidResource.of(Fluids.WATER), Math.min(water, this.capacity()), transaction);
                transaction.commit();
            }
        }
    }

    /**
     * Keeps the imbuement and the seeped water, so a broken seep jar does not lose them.
     */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        if (!this.imbuement.modifiers().isEmpty()) {
            components.set(DataComponentRegistry.IMBUEMENT.get(), this.imbuement);
        }
        if (this.getWater() > 0) {
            components.set(DataComponentRegistry.STORED_WATER.get(), this.getWater());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.imbuement = Imbuement.of(input.read("imbuement", Imbuement.CODEC).orElse(null));
        this.water.deserialize(input.childOrEmpty("water"));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!this.imbuement.modifiers().isEmpty()) {
            output.store("imbuement", Imbuement.CODEC, this.imbuement);
        }
        this.water.serialize(output.child("water"));
    }

    /**
     * Holds the seeped water. Only water is accepted, and the capacity grows with the Silt of the imbuement.
     * Water that appears or runs out syncs at once, level changes are requested.
     */
    private final class WaterHandler extends FluidStacksResourceHandler {
        private WaterHandler() {
            super(1, BASE_CAPACITY);
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            return resource.getFluid() == Fluids.WATER;
        }

        @Override
        protected int getCapacity(int index, FluidResource resource) {
            return SeepJarBlockEntity.this.capacity();
        }

        @Override
        protected void onContentsChanged(int index, FluidStack previousContents) {
            boolean emptinessChanged = previousContents.isEmpty() != (SeepJarBlockEntity.this.getWater() == 0);
            if (emptinessChanged) {
                SeepJarBlockEntity.this.sync.syncNow();
            } else {
                SeepJarBlockEntity.this.sync.requestSync();
            }
        }
    }

    /**
     * Exposes the tank for extraction only: pipes and buckets take water out, nothing pours in.
     */
    private static final class ExtractOnlyResourceHandler extends DelegatingResourceHandler<FluidResource> {
        private ExtractOnlyResourceHandler(ResourceHandler<FluidResource> delegate) {
            super(delegate);
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int insert(FluidResource resource, int amount, TransactionContext transaction) {
            return 0;
        }
    }
}
