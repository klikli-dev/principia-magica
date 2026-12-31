// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.incense;

import com.klikli_dev.principiamagica.content.chain.ImbuementStrength;
import com.klikli_dev.principiamagica.content.libation.FixedSizeItemStacksResourceHandler;
import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationClientEffects;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.libation.SyncThrottle;
import com.klikli_dev.principiamagica.registry.AttachmentTypeRegistry;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectCategory;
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
import net.neoforged.neoforge.transfer.item.PlayerInventoryWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.Collection;
import java.util.List;

/**
 * The censer burns one incense cone at a time. A myrrh cone carries extra principles, see
 * {@link com.klikli_dev.principiamagica.content.chain.Imbuement}: Sap strengthens the crop growth and the regeneration of players
 * nearby, Ash makes the harmful effects of players nearby run out faster, Gleam widens the radius, Silt lengthens the burn. A plain cone burns with no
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
    /**
     * How often, in game time, the Ash of the burning censers cuts the harmful effects of the players nearby.
     */
    public static final int SEVERANCE_INTERVAL = 20;

    private final SyncThrottle sync = new SyncThrottle(this);
    private final FixedSizeItemStacksResourceHandler items = new ConeHandler();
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
        return radius(this.getCone());
    }

    /**
     * @return the effect radius of the cone in blocks: the base radius plus one per Gleam.
     */
    public static int radius(ItemStack cone) {
        return BASE_RADIUS + ImbuementStrength.strength(cone, ImbuementStrength.GLEAM);
    }

    /**
     * @return the number of crop growth attempts of the cone every {@link #CROP_INTERVAL} ticks: three plus one per Sap.
     */
    public static int cropAttempts(ItemStack cone) {
        return 3 + ImbuementStrength.strength(cone, ImbuementStrength.SAP);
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
     * @return the regeneration amplifier of the censer's cone, see {@link #regenAmplifier(ItemStack)}.
     */
    public int regenAmplifier() {
        return regenAmplifier(this.getCone());
    }

    /**
     * @return the regeneration amplifier of the cone: Regeneration I, and Regeneration II with two Sap. Every burning cone gives at least I.
     */
    public static int regenAmplifier(ItemStack cone) {
        return Math.min(1, ImbuementStrength.strength(cone, ImbuementStrength.SAP) / 2);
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
        if (level instanceof ServerLevel serverLevel && serverLevel.getGameTime() % SEVERANCE_INTERVAL == 0) {
            severAilments(serverLevel.players(), Vec3.atCenterOf(pos), this.radius(), serverLevel.getGameTime(), this.ashStrength());
        }
    }

    /**
     * @return the strength of Ash in the censer's cone: every link makes the harmful effects of the players nearby run out one more time
     * as fast, see {@link #severAilments}.
     */
    public int ashStrength() {
        return this.strength(ImbuementStrength.ASH);
    }

    /**
     * The Ash of a censer cuts the harmful effects of every player within the radius short. Each Ash link makes them run out one more time
     * as fast: one Ash twice as fast, two Ash three times as fast. The cut is applied once every {@link #SEVERANCE_INTERVAL} ticks of the
     * level's game time, on the remaining duration, see {@link #cutHarmfulEffects}.
     * <p>
     * Several censers do not stack: the strongest Ash in range of a player counts. The cut of a player is recorded with its game time in
     * {@link AshSeverance}, and a censer only cuts what the strongest Ash so far in the same game time has not cut yet.
     *
     * @param players  the players of the level, the same players the healing reaches.
     * @param center   the position of the censer.
     * @param radius   the effect radius of the censer in blocks.
     * @param gameTime the game time of the level. Only multiples of {@link #SEVERANCE_INTERVAL} cut.
     * @param ash      the Ash of the censer's cone, 0 cuts nothing.
     */
    public static void severAilments(Collection<ServerPlayer> players, Vec3 center, double radius, long gameTime, int ash) {
        if (ash <= 0 || gameTime % SEVERANCE_INTERVAL != 0) {
            return;
        }
        for (ServerPlayer player : players) {
            if (player.position().distanceToSqr(center) > radius * radius) {
                continue;
            }
            AshSeverance applied = player.getData(AttachmentTypeRegistry.ASH_SEVERANCE.get());
            int alreadyCut = applied.gameTime() == gameTime ? applied.ash() : 0;
            if (ash <= alreadyCut) {
                continue;
            }
            cutHarmfulEffects(player, (ash - alreadyCut) * SEVERANCE_INTERVAL);
            player.setData(AttachmentTypeRegistry.ASH_SEVERANCE.get(), new AshSeverance(gameTime, ash));
        }
    }

    /**
     * Cuts the remaining duration of the harmful effects of the player by the given ticks. The effect and its hidden successors count down
     * together, as vanilla counts them, so cutting every one of them by the same ticks keeps their order and runs the whole effect out
     * faster.
     * <p>
     * The cut uses {@link MobEffectInstance#tickClient()}, which only counts the duration down and moves on to the hidden effect when it
     * runs out. It applies no effect tick, so poison and wither deal no more damage than unshortened: a cut only skips ticks. The instance is
     * changed in place, so its amplifier, flags, blend and attribute modifiers stay as they are. A cut never reaches zero: the last tick is
     * left to vanilla, which expires the effect through the normal removal path with its events. Infinite and non-harmful effects are not cut.
     * The player gets the changed effects synced, the way vanilla syncs an updated effect.
     *
     * @param player the player whose effects are cut.
     * @param ticks  the ticks to cut from each effect, at most leaves the effect at one tick.
     */
    private static void cutHarmfulEffects(ServerPlayer player, int ticks) {
        for (MobEffectInstance effect : List.copyOf(player.getActiveEffects())) {
            if (effect.getEffect().value().getCategory() != MobEffectCategory.HARMFUL || effect.isInfiniteDuration()) {
                continue;
            }
            int cut = Math.min(ticks, effect.getDuration() - 1);
            if (cut <= 0) {
                continue;
            }
            for (int tick = 0; tick < cut; tick++) {
                effect.tickClient();
            }
            player.connection.send(new ClientboundUpdateMobEffectPacket(player.getId(), effect, false));
        }
    }

    /**
     * The Ash severance of a player: the game time of the last cut and the Ash that cut it. Not saved and not synced: it only tells which
     * censers already cut the player in that game time, see {@link #severAilments}.
     *
     * @param gameTime the game time of the cut.
     * @param ash      the strongest Ash that cut the player at that game time.
     */
    public record AshSeverance(long gameTime, int ash) {
        public static final AshSeverance NONE = new AshSeverance(-1L, 0);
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
        int attempts = cropAttempts(this.getCone());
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
    private final class ConeHandler extends FixedSizeItemStacksResourceHandler {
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
