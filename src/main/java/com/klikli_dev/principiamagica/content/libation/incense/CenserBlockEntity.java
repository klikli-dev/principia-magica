// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.incense;

import com.klikli_dev.principiamagica.content.chain.ImbuementStrength;
import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationClientEffects;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.libation.SyncThrottle;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.PlayerInventoryWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;
/**
 * The censer burns one incense cone at a time. A myrrh cone carries extra principles, see
 * {@link com.klikli_dev.principiamagica.content.chain.Imbuement}: Sap strengthens the crop growth, Gleam widens the
 * radius, Silt lengthens the burn and Ash strengthens the regeneration of players nearby. A plain cone burns with no
 * extra principles. The cone and the remaining burn time are stored here. A cone is consumed only when it burns out: a doused or
 * broken censer gives it back with the burn time it has left, so a cone cannot be lit again for a full burn.
 */
public class CenserBlockEntity extends LibationBlockEntity {

    /**
     * How long one cone burns without Silt, in ticks.
     */
    public static final int BASE_BURN_TICKS = 2400;
    /**
     * The base radius of the censer effects, in blocks. Gleam adds one block per unit.
     */
    public static final int BASE_RADIUS = 4;

    private static final int CROP_INTERVAL = 40;
    private static final int REGEN_INTERVAL = 20;
    private static final int REGEN_DURATION = 60;

    private final SyncThrottle sync = new SyncThrottle(this);
    private final ItemStacksResourceHandler items = new ConeHandler();
    private int burnTicks;
    private int tickCounter;

    public CenserBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.CENSER.get(), pos, state);
    }

    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Item.BLOCK, BlockEntityTypeRegistry.CENSER.get(), (censer, side) -> censer.items);
    }

    /**
     * @return true if the item is an incense cone that a censer burns.
     */
    public static boolean isCone(ItemStack stack) {
        return stack.is(ItemRegistry.MYRRH_INCENSE_CONE.get()) || stack.is(ItemRegistry.INCENSE_CONE.get());
    }

    /**
     * @return the cone in the censer, {@link ItemStack#EMPTY} if none.
     */
    public ItemStack getCone() {
        ItemResource resource = this.items.getResource(0);
        return resource.isEmpty() ? ItemStack.EMPTY : resource.toStack(this.items.getAmountAsInt(0));
    }

    /**
     * @return the remaining burn time of the cone in ticks.
     */
    public int burnTicks() {
        return this.burnTicks;
    }

    /**
     * @return true while a cone burns in the censer.
     */
    public boolean isBurning() {
        return this.burnTicks > 0 && !this.getCone().isEmpty();
    }

    @Override
    public int comparatorSignal() {
        return this.isBurning() ? 15 : 0;
    }

    /**
     * @return the effect radius in blocks: the base radius plus one per Gleam of the cone.
     */
    public int radius() {
        return BASE_RADIUS + strength(ImbuementStrength.GLEAM);
    }

    /**
     * @return the burn time of the given cone: the base time plus 50% per Silt.
     */
    public static int burnDuration(ItemStack cone) {
        int silt = ImbuementStrength.strength(cone, ImbuementStrength.SILT);
        return (int) (BASE_BURN_TICKS * (1.0 + 0.5 * silt));
    }

    /**
     * @return the burn time the cone has left: the time it kept when it was doused or broken, or its full burn time if it never burned.
     */
    public static int remainingTicks(ItemStack cone) {
        return cone.getOrDefault(DataComponentRegistry.INCENSE_REMAINING.get(), burnDuration(cone));
    }

    /**
     * @return the regeneration amplifier: Regeneration I, plus one per two Ash of the cone, capped at II.
     */
    public int regenAmplifier() {
        return Math.min(1, strength(ImbuementStrength.ASH) / 2);
    }

    private int strength(ResourceKey<Principle> primal) {
        return ImbuementStrength.strength(this.getCone(), primal);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, CenserBlockEntity blockEntity) {
        if (level.isClientSide()) {
            return;
        }
        blockEntity.serverTick(level, pos, state);
        blockEntity.sync.tick();
    }

    private void serverTick(Level level, BlockPos pos, BlockState state) {
        if (!this.isBurning()) {
            return;
        }
        this.tickCounter++;
        if (--this.burnTicks <= 0) {
            this.burnTicks = 0;
            try (Transaction transaction = Transaction.open(null)) {
                this.items.extract(0, this.items.getResource(0), this.items.getAmountAsInt(0), transaction);
                transaction.commit();
            }
            this.setLit(level, pos, state, false);
            this.sync.syncNow();
            return;
        }
        if (this.tickCounter % REGEN_INTERVAL == 0) {
            this.regeneratePlayers(level, pos);
        }
        if (this.tickCounter % CROP_INTERVAL == 0) {
            this.growCrops(level, pos);
        }
    }

    /**
     * Gives every player within the radius a short Regeneration, refreshed while the cone burns.
     */
    private void regeneratePlayers(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        double radius = this.radius();
        Vec3 center = Vec3.atCenterOf(pos);
        for (ServerPlayer player : serverLevel.players()) {
            if (player.position().distanceToSqr(center) <= radius * radius) {
                player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, REGEN_DURATION, this.regenAmplifier(), true, false));
            }
        }
    }

    /**
     * Picks a few positions in the radius, at most every {@link #CROP_INTERVAL} ticks, and grows the crop there by one
     * stage. Sap of the cone adds attempts. Bonemealable plants that are not crops grow a bonemeal step instead.
     */
    private void growCrops(Level level, BlockPos pos) {
        int radius = this.radius();
        int attempts = 3 + this.strength(ImbuementStrength.SAP);
        RandomSource random = level.getRandom();
        for (int attempt = 0; attempt < attempts; attempt++) {
            BlockPos target = pos.offset(
                    random.nextIntBetweenInclusive(-radius, radius),
                    random.nextIntBetweenInclusive(-2, 2),
                    random.nextIntBetweenInclusive(-radius, radius));
            BlockState targetState = level.getBlockState(target);
            Block block = targetState.getBlock();
            if (block instanceof CropBlock crop) {
                if (!crop.isMaxAge(targetState)) {
                    level.setBlock(target, crop.getStateForAge(crop.getAge(targetState) + 1), Block.UPDATE_CLIENTS);
                }
            } else if (block instanceof BonemealableBlock bonemealable
                    && bonemealable.isValidBonemealTarget(level, target, targetState)
                    && bonemealable.isBonemealSuccess(level, random, target, targetState)
                    && level instanceof ServerLevel serverLevel) {
                bonemealable.performBonemeal(serverLevel, random, target, targetState);
            }
        }
    }

    @Override
    public InteractionResult useItemOn(ItemStack held, Player player, InteractionHand hand) {
        if (held.isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!isCone(held)) {
            return InteractionResult.PASS;
        }
        if (this.level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!this.getCone().isEmpty()) {
            LibationUtils.message(player, "message.principiamagica.censer.occupied");
            return InteractionResult.SUCCESS;
        }
        int duration = remainingTicks(held);
        int moved;
        try (Transaction transaction = Transaction.open(null)) {
            ResourceHandler<ItemResource> handHandler = PlayerInventoryWrapper.of(player).getHandSlot(hand);
            moved = ResourceHandlerUtil.move(handHandler, this.items, resource -> true, 1, transaction);
            transaction.commit();
        }
        if (moved > 0) {
            this.burnTicks = duration;
            this.tickCounter = 0;
            this.setLit(this.level, this.worldPosition, this.getBlockState(), true);
            this.level.playSound(null, this.worldPosition, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
            this.sync.syncNow();
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    /**
     * An empty hand douses the cone and takes it back, with its extra principles. A shift-click shows the area of the censer to the
     * player instead, and changes nothing.
     */
    @Override
    public InteractionResult useWithoutItem(Player player) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            if (this.level.isClientSide()) {
                LibationClientEffects.get().showCenserRange(this.worldPosition, this.radius());
            }
            return InteractionResult.SUCCESS;
        }
        if (this.level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (this.getCone().isEmpty()) {
            return InteractionResult.PASS;
        }
        ItemStack cone = this.coneWithRemaining();
        try (Transaction transaction = Transaction.open(null)) {
            ItemResource resource = this.items.getResource(0);
            int extracted = this.items.extract(0, resource, this.items.getAmountAsInt(0), transaction);
            if (extracted > 0) {
                PlayerInventoryWrapper.of(player).placeItemBackInInventory(ItemResource.of(cone), extracted, transaction);
            }
            transaction.commit();
        }
        this.burnTicks = 0;
        this.setLit(this.level, this.worldPosition, this.getBlockState(), false);
        this.level.playSound(null, this.worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 1.0F);
        this.sync.syncNow();
        return InteractionResult.SUCCESS;
    }

    private void setLit(Level level, BlockPos pos, BlockState state, boolean lit) {
        if (state.getValue(BlockStateProperties.LIT) != lit) {
            level.setBlock(pos, state.setValue(BlockStateProperties.LIT, lit), Block.UPDATE_ALL);
        }
    }

    /**
     * @return the cone in the censer with the burn time it has left stored on it, so a broken censer drops it with what it has left.
     * A cone that did not burn is returned as it is, so it still stacks with new cones.
     */
    private ItemStack coneWithRemaining() {
        ItemStack cone = this.getCone();
        if (cone.isEmpty()) {
            return cone;
        }
        if (this.burnTicks < burnDuration(cone)) {
            cone.set(DataComponentRegistry.INCENSE_REMAINING.get(), this.burnTicks);
        } else {
            cone.remove(DataComponentRegistry.INCENSE_REMAINING.get());
        }
        return cone;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        this.dropItem(this.coneWithRemaining());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items.deserialize(input.childOrEmpty("items"));
        this.burnTicks = input.getIntOr("burn_ticks", 0);
        if (this.getCone().isEmpty()) {
            this.burnTicks = 0;
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.items.serialize(output.child("items"));
        output.putInt("burn_ticks", this.burnTicks);
    }

    /**
     * Holds the one cone. Only incense cones are valid in its slot.
     */
    private final class ConeHandler extends ItemStacksResourceHandler {
        private ConeHandler() {
            super(1);
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            return isCone(resource.toStack());
        }

        @Override
        protected void onContentsChanged(int index, ItemStack previousContents) {
            CenserBlockEntity.this.sync.requestSync();
        }
    }
}
