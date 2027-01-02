// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.item;

import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.item.ClayPhialItem;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.CelestialLampBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.CelestialLampIndex;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles recharging a Casting Stylus from open sky, pure Clay Phials, Sunfire/Moonveil Lamps (direct and remote),
 * and Shift+Right-Click sipping from any libation container holding a pure (single-link) chain.
 */
public final class CastingStylusRecharge {

    public static final int SKY_RECHARGE_INTERVAL = 20;
    public static final int SKY_RECHARGE_BASE = 2;
    public static final int REMOTE_RECHARGE_INTERVAL = 5;
    public static final int REMOTE_RECHARGE_RANGE = 16;
    public static final int REMOTE_RECHARGE_PER_PULSE = 25;
    public static final int DIRECT_LAMP_INITIAL = 100;
    public static final int DIRECT_LAMP_PER_TICK = 40;
    public static final int SIP_KA_PER_TICK = 25;

    private enum ChannelKind {
        LAMP_BUFFER,
        SIP_LIBATION
    }

    private record ActiveChannel(ChannelKind kind, InteractionHand hand, BlockPos pos) {
    }

    private static final Map<UUID, ActiveChannel> ACTIVE_CHANNELS = new ConcurrentHashMap<>();

    private CastingStylusRecharge() {
    }

    /**
     * Attempts to consume one pure (single-link) Clay Phial to recharge the matching light tank on {@code stylus},
     * writing the remainder back to {@code phialStack} in place. Used by inventory drag/click recharge on both sides.
     */
    public static InteractionResult rechargeFromPhialStacks(Player player, ItemStack stylus, ItemStack phialStack) {
        return rechargeFromPhial(player, stylus, phialStack, remainder -> {
            if (remainder.isEmpty()) {
                phialStack.remove(DataComponentRegistry.STORED_LIBATION.get());
            } else {
                phialStack.set(DataComponentRegistry.STORED_LIBATION.get(), remainder);
            }
            return true;
        });
    }

    /**
     * Same as {@link #rechargeFromPhial(ServerPlayer, ItemStack, ItemStack, ItemAccess)}, with an explicit
     * {@link ItemAccess} used to empty the phial.
     */
    public static InteractionResult rechargeFromPhial(ServerPlayer player, ItemStack stylus, ItemStack phialStack, ItemAccess access) {
        return rechargeFromPhial(player, stylus, phialStack, remainder -> ClayPhialItem.store(access, remainder));
    }

    @FunctionalInterface
    private interface PhialSink {
        boolean store(Libation remainder);
    }

    private static InteractionResult rechargeFromPhial(Player player, ItemStack stylus, ItemStack phialStack, PhialSink sink) {
        Libation stored = ClayPhialItem.getStored(phialStack);
        if (stored.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (stored.chain().links().size() != 1) {
            return phialFailed(player, "message.principiamagica.stylus.phial_not_pure");
        }
        Optional<StylusLightMode> alignmentOpt = StylusPrincipleAlignment.alignmentOf(stored.chain());
        if (alignmentOpt.isEmpty()) {
            return phialFailed(player, "message.principiamagica.stylus.phial_not_pure");
        }
        StylusLightMode alignment = alignmentOpt.get();
        if (!CastingStylusData.canAccept(stylus, alignment)) {
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.tank_full", alignment.displayName()));
                playFail(serverPlayer);
            }
            return InteractionResult.FAIL;
        }

        int room = CastingStylusData.maxLight(stylus, alignment) - CastingStylusData.getLight(stylus, alignment);
        float bonus = CastingStylusData.handle(stylus).phialBonus();
        int storedKa = stored.ka();
        int take = Math.min(kaForLight(room, bonus), storedKa);
        if (take < storedKa) {
            // A partial draw must leave at least one mB of libation in the phial, otherwise the remainder dissipates.
            take = Math.min(take, storedKa - stored.chain().weight());
        }
        if (take <= 0) {
            return InteractionResult.FAIL;
        }
        int light = Math.min(room, lightFromKa(take, bonus));
        if (light <= 0) {
            return InteractionResult.FAIL;
        }

        Libation remainder = take >= storedKa ? Libation.EMPTY : stored.consumeKa(take);
        // Store the remainder first, so a failed store never leaves both the light and the libation behind.
        if (!sink.store(remainder)) {
            return InteractionResult.FAIL;
        }
        int added = CastingStylusData.addLight(stylus, alignment, light);
        if (added <= 0) {
            sink.store(stored);
            return InteractionResult.FAIL;
        }

        if (player instanceof ServerPlayer serverPlayer) {
            ServerLevel level = serverPlayer.level();
            level.playSound(null, serverPlayer.blockPosition(), SoundRegistry.PHIAL_EMPTY.get(), SoundSource.PLAYERS, 0.9F, 1.15F);
            level.sendParticles(new DustParticleOptions(alignment.color(), 1.0F),
                    serverPlayer.getX(), serverPlayer.getY() + 1.1, serverPlayer.getZ(), 10, 0.25, 0.25, 0.25, 0.02);
            serverPlayer.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.recharged", added, alignment.displayName()));
        }
        return InteractionResult.SUCCESS;
    }
    private static InteractionResult phialFailed(Player player, String messageKey) {
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendOverlayMessage(Component.translatable(messageKey));
            playFail(serverPlayer);
        }
        return InteractionResult.FAIL;
    }

    private static void playFail(ServerPlayer player) {
        player.level().playSound(null, player.blockPosition(), SoundRegistry.STYLUS_FAIL.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
    }

    /**
     * Converts Ka into light using the handle's phial bonus, rounded down so rounding never grants free light.
     */
    public static int lightFromKa(int ka, float phialBonus) {
        if (ka <= 0) {
            return 0;
        }
        int percent = Math.round(phialBonus * 100.0F);
        return (int) ((long) ka * percent / 100L);
    }

    /**
     * @return the fewest whole Ka needed to produce {@code light} light at the given bonus, rounded up.
     */
    public static int kaForLight(int light, float phialBonus) {
        if (light <= 0) {
            return 0;
        }
        int percent = Math.round(phialBonus * 100.0F);
        return (int) (((long) light * 100L + percent - 1L) / percent);
    }

    /**
     * A valid libation container to sip from, with the light alignment of its single-principle chain.
     */
    public record SipSource(LibationContainer container, StylusLightMode mode) {
    }

    /**
     * @return the sip source at {@code pos} if it is a directly targeted, reachable container whose chain aligns with a
     * tank that is not full, or null if sipping must fall through.
     */
    public static @Nullable SipSource findSipSource(Player player, ItemStack stylus, BlockPos pos) {
        if (!(player.level().getBlockEntity(pos) instanceof LibationContainer container)) {
            return null;
        }
        if (!container.acceptsHandTools()) {
            return null;
        }
        // Lamps siphon their stored light buffer with Shift+Right-Click, not their libation tank.
        if (container instanceof CelestialLampBlockEntity) {
            return null;
        }
        if (container instanceof VesselBlockEntity vessel && vessel.drainHold() != null) {
            return null;
        }
        if (!player.isWithinBlockInteractionRange(pos, 1.0)) {
            return null;
        }
        Libation libation = container.libationTank().libation();
        if (libation.isEmpty() || libation.chain().links().size() != 1) {
            return null;
        }
        Optional<StylusLightMode> alignment = StylusPrincipleAlignment.alignmentOf(libation.chain());
        if (alignment.isEmpty() || !CastingStylusData.canAccept(stylus, alignment.get())) {
            return null;
        }
        return new SipSource(container, alignment.get());
    }

    public static boolean hasValidSipSource(Player player, ItemStack stylus, BlockPos pos) {
        return findSipSource(player, stylus, pos) != null;
    }

    /**
     * Starts Shift+Right-Click sipping from a valid source, moving the first sip and continuing while the stylus is held.
     *
     * @return true if the target was a valid sip source (so the interaction is consumed), false to fall through.
     */
    public static boolean startSipping(ServerPlayer player, ItemStack stylus, InteractionHand hand, BlockPos pos) {
        SipSource source = findSipSource(player, stylus, pos);
        if (source == null) {
            return false;
        }
        int added = sipFromSource(player, stylus, source, true);
        if (added <= 0) {
            return false;
        }
        player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.recharged", added, source.mode().displayName()));
        if (findSipSource(player, stylus, pos) != null) {
            ACTIVE_CHANNELS.put(player.getUUID(), new ActiveChannel(ChannelKind.SIP_LIBATION, hand, pos.immutable()));
            player.startUsingItem(hand);
            CastingStylusItem.sendSiphonChannel(player, true, Vec3.atCenterOf(pos), source.mode().color());
        }
        return true;
    }

    /**
     * Moves a single sip from the valid source at {@code pos}.
     *
     * @return the light added, zero if nothing moved.
     */
    public static int sipOnce(ServerPlayer player, ItemStack stylus, BlockPos pos) {
        SipSource source = findSipSource(player, stylus, pos);
        if (source == null) {
            return 0;
        }
        return sipFromSource(player, stylus, source, true);
    }

    private static int sipFromSource(ServerPlayer player, ItemStack stylus, SipSource source, boolean playSound) {
        Libation libation = source.container().libationTank().libation();
        if (libation.isEmpty() || libation.chain().links().size() != 1) {
            return 0;
        }
        StylusLightMode mode = source.mode();
        int room = CastingStylusData.maxLight(stylus, mode) - CastingStylusData.getLight(stylus, mode);
        if (room <= 0) {
            return 0;
        }
        float bonus = CastingStylusData.handle(stylus).phialBonus();
        int wanted = Math.min(kaForLight(room, bonus), SIP_KA_PER_TICK);
        int capped = capKaKeepingMinimumMib(libation, wanted);
        if (capped <= 0 || lightFromKa(capped, bonus) <= 0) {
            // Never consume Ka when the rounded conversion would give no light.
            return 0;
        }
        int consumed = source.container().libationTank().consumeKa(capped);
        if (consumed <= 0) {
            return 0;
        }
        int light = Math.min(room, lightFromKa(consumed, bonus));
        if (light <= 0) {
            source.container().libationTank().set(libation);
            return 0;
        }
        int added = CastingStylusData.addLight(stylus, mode, light);
        if (added <= 0) {
            source.container().libationTank().set(libation);
            return 0;
        }

        ServerLevel level = (ServerLevel) player.level();
        BlockPos pos = source.container() instanceof BlockEntity blockEntity ? blockEntity.getBlockPos() : player.blockPosition();
        Vec3 from = Vec3.atCenterOf(pos).add(0, 0.5, 0);
        Vec3 to = CastingStylusItem.stylusTip(player);
        if (player.tickCount % 2 == 0) {
            spawnSiphonParticles(level, from, to, mode);
        }
        if (playSound || player.tickCount % 10 == 0) {
            level.playSound(null, pos, SoundRegistry.PHIAL_FILL.get(), SoundSource.BLOCKS, 0.6F, 1.2F);
        }
        return added;
    }

    /**
     * Caps a Ka draw so a partial draw never leaves less than one mB of libation behind (which would dissipate the
     * remainder), while a draw that covers the whole contents takes all of them.
     */
    private static int capKaKeepingMinimumMib(Libation libation, int wantedKa) {
        int available = libation.ka();
        if (wantedKa <= 0 || available <= 0) {
            return 0;
        }
        if (wantedKa >= available) {
            return available;
        }
        int weight = libation.chain().weight();
        int maxPartial = available - weight;
        return Math.max(0, Math.min(wantedKa, maxPartial));
    }

    /**
     * Starts a direct buffer recharge from a Sunfire or Moonveil Lamp.
     */
    public static InteractionResult startLampRecharge(ServerPlayer player, ItemStack stylus, InteractionHand hand, CelestialLampBlockEntity lamp) {
        if (!player.isWithinBlockInteractionRange(lamp.getBlockPos(), 1.0)) {
            return InteractionResult.FAIL;
        }
        StylusLightMode mode = lamp.lightMode();
        if (!CastingStylusData.canAccept(stylus, mode)) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.tank_full", mode.displayName()));
            return InteractionResult.FAIL;
        }
        if (lamp.lightBuffer() <= 0) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.lamp_empty", mode.displayName()));
            return InteractionResult.FAIL;
        }

        int remaining = CastingStylusData.maxLight(stylus, mode) - CastingStylusData.getLight(stylus, mode);
        int pulled = lamp.extractLight(Math.min(DIRECT_LAMP_INITIAL, remaining));
        if (pulled > 0) {
            int added = CastingStylusData.addLight(stylus, mode, pulled);
            if (added < pulled) {
                lamp.refundLight(pulled - added);
            }
            player.level().playSound(null, lamp.getBlockPos(), SoundRegistry.PHIAL_FILL.get(), SoundSource.BLOCKS, 0.6F, 1.3F);
        }

        if (CastingStylusData.canAccept(stylus, mode) && lamp.lightBuffer() > 0) {
            ACTIVE_CHANNELS.put(player.getUUID(), new ActiveChannel(ChannelKind.LAMP_BUFFER, hand, lamp.getBlockPos().immutable()));
            player.startUsingItem(hand);
            CastingStylusItem.sendSiphonChannel(player, true, Vec3.atCenterOf(lamp.getBlockPos()), mode.color());
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Ticks the active recharge channel of the player, if any, for the given held hand.
     *
     * @return true if an active recharge channel was handled; false to let lens channel logic run.
     */
    public static boolean tickActiveChannel(ServerPlayer player, ItemStack stylus, InteractionHand hand) {
        ActiveChannel channel = ACTIVE_CHANNELS.get(player.getUUID());
        if (channel == null) {
            return false;
        }
        if (channel.hand() != hand || !(stylus.getItem() instanceof CastingStylusItem)) {
            ACTIVE_CHANNELS.remove(player.getUUID());
            return false;
        }
        boolean keep = switch (channel.kind()) {
            case LAMP_BUFFER -> tickLampRecharge(player, stylus, channel.pos());
            case SIP_LIBATION -> tickSipRecharge(player, stylus, channel.pos());
        };
        if (!keep) {
            ACTIVE_CHANNELS.remove(player.getUUID());
            CastingStylusItem.sendSiphonChannel(player, false, null, 0);
            player.stopUsingItem();
        }
        return true;
    }

    private static boolean tickLampRecharge(ServerPlayer player, ItemStack stylus, BlockPos lampPos) {
        if (!player.level().isLoaded(lampPos) || !player.isWithinBlockInteractionRange(lampPos, 1.0)) {
            return false;
        }
        BlockEntity be = player.level().getBlockEntity(lampPos);
        if (!(be instanceof CelestialLampBlockEntity lamp)) {
            return false;
        }
        StylusLightMode mode = lamp.lightMode();
        if (!CastingStylusData.canAccept(stylus, mode) || lamp.lightBuffer() <= 0) {
            return false;
        }
        int remaining = CastingStylusData.maxLight(stylus, mode) - CastingStylusData.getLight(stylus, mode);
        int pulled = lamp.extractLight(Math.min(DIRECT_LAMP_PER_TICK, remaining));
        if (pulled > 0) {
            int added = CastingStylusData.addLight(stylus, mode, pulled);
            if (added < pulled) {
                lamp.refundLight(pulled - added);
            }
        }
        return true;
    }

    private static boolean tickSipRecharge(ServerPlayer player, ItemStack stylus, BlockPos pos) {
        if (!player.level().isLoaded(pos)) {
            return false;
        }
        SipSource source = findSipSource(player, stylus, pos);
        if (source == null) {
            return false;
        }
        int added = sipFromSource(player, stylus, source, false);
        return added > 0 && findSipSource(player, stylus, pos) != null;
    }

    public static void clearChannel(ServerPlayer player) {
        ActiveChannel previous = ACTIVE_CHANNELS.remove(player.getUUID());
        if (previous != null) {
            CastingStylusItem.sendSiphonChannel(player, false, null, 0);
        }
    }

    public static void clearPlayerState(UUID playerId) {
        ACTIVE_CHANNELS.remove(playerId);
    }

    /**
     * Ticks open-sky passive trickle recharge for held Casting Styluses, and Gilded Grip remote siphoning from
     * nearby Sunfire/Moonveil Lamps for any Gilded Casting Stylus in the player's inventory.
     */
    public static void onPlayerTick(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }

        // Open-sky passive recharge when held in mainhand or offhand
        if (player.tickCount % SKY_RECHARGE_INTERVAL == 0 && level.canSeeSky(player.blockPosition().above())) {
            long timeOfDay = Math.floorMod(level.getOverworldClockTime(), 24000L);
            StylusLightMode skyMode = timeOfDay < 12500L ? StylusLightMode.SOLAR : StylusLightMode.LUNAR;
            for (ItemStack held : new ItemStack[]{player.getMainHandItem(), player.getOffhandItem()}) {
                if (held.getItem() instanceof CastingStylusItem && CastingStylusData.canAccept(held, skyMode)) {
                    int gain = SKY_RECHARGE_BASE * CastingStylusData.shaft(held).skyRechargeMultiplier(skyMode);
                    CastingStylusData.addLight(held, skyMode, gain);
                }
            }
        }

        // Gilded Grip remote siphoning from nearby Sunfire/Moonveil Lamps (anywhere in inventory)
        if (player.tickCount % REMOTE_RECHARGE_INTERVAL == 0) {
            Inventory inv = player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack stack = inv.getItem(i);
                if (!(stack.getItem() instanceof CastingStylusItem)) {
                    continue;
                }
                if (!CastingStylusData.handle(stack).remoteCharge()) {
                    continue;
                }
                for (StylusLightMode mode : StylusLightMode.values()) {
                    if (!CastingStylusData.canAccept(stack, mode)) {
                        continue;
                    }
                    CelestialLampBlockEntity lamp = CelestialLampIndex.findNearestChargedLamp(
                            level, player.blockPosition(), REMOTE_RECHARGE_RANGE, mode);
                    if (lamp == null) {
                        continue;
                    }
                    int remaining = CastingStylusData.maxLight(stack, mode) - CastingStylusData.getLight(stack, mode);
                    int pulled = lamp.extractLight(Math.min(REMOTE_RECHARGE_PER_PULSE, remaining));
                    if (pulled > 0) {
                        int added = CastingStylusData.addLight(stack, mode, pulled);
                        if (added < pulled) {
                            lamp.refundLight(pulled - added);
                        }
                        if (added > 0) {
                            spawnSiphonParticles(level, Vec3.atCenterOf(lamp.getBlockPos()), CastingStylusItem.stylusTip(player), mode);
                        }
                    }
                }
            }
        }
    }

    /**
     * Spawns subtle glint particles traveling from a lamp or container toward the player while siphoning light.
     */
    public static void spawnSiphonParticles(ServerLevel level, Vec3 from, Vec3 to, StylusLightMode mode) {
        DustParticleOptions dust = new DustParticleOptions(mode.color(), 0.75F);
        int steps = 5;
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / (steps + 1);
            Vec3 p = from.lerp(to, t);
            level.sendParticles(dust, p.x, p.y, p.z, 1, 0.03, 0.03, 0.03, 0.0);
        }
    }
}
