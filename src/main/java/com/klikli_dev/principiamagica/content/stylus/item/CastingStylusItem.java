// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.item;

import com.klikli_dev.principiamagica.content.libation.item.ClayPhialItem;
import com.klikli_dev.principiamagica.content.meridian.block.CelestialLampBlockEntity;
import com.klikli_dev.principiamagica.content.stylus.lens.LensCasting;
import com.klikli_dev.principiamagica.content.stylus.lens.StylusLensKind;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageStylusBeam;
import com.klikli_dev.principiamagica.network.messages.MessageStylusCut;
import com.klikli_dev.principiamagica.network.messages.MessageStylusPulse;
import com.klikli_dev.principiamagica.network.messages.MessageStylusSiphon;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The upgradeable Casting Stylus: stores separate Solar and Lunar celestial light tanks, recharges from sky, lamps,
 * pure phials and libation containers, switches modes at every shaft tier, and casts the Cut Lenses.
 */
public class CastingStylusItem extends Item {

    private static final int MAX_USE_TICKS = 72000;

    public CastingStylusItem(Properties properties) {
        super(properties);
    }

    /**
     * Only an actual slot change or item change plays the re-equip animation. Light, mode and lens component updates
     * (sky recharge, siphoning, casting costs, lens swapping) happen continuously and must leave the hand still.
     */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    /**
     * Component changes such as a light tick, a mode toggle or a lens swap never interrupt an ongoing channel; only
     * swapping the item or emptying the hand does.
     */
    @Override
    public boolean canContinueUsing(ItemStack oldStack, ItemStack newStack) {
        return !oldStack.isEmpty() && !newStack.isEmpty() && ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BOW;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return MAX_USE_TICKS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        if (player == null) {
            return InteractionResult.PASS;
        }

        if (level.isClientSide()) {
            if (player.isShiftKeyDown() && (level.getBlockEntity(context.getClickedPos()) instanceof CelestialLampBlockEntity
                    || CastingStylusRecharge.hasValidSipSource(player, stack, context.getClickedPos()))) {
                return InteractionResult.SUCCESS;
            }
            return CastingStylusData.activeLens(stack).isPresent() ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        return CastingStylusActions.useOn(serverPlayer, stack, context);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return CastingStylusData.activeLens(stack).isPresent() ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        return CastingStylusActions.use(serverPlayer, stack, hand);
    }

    /**
     * Inventory click with a Casting Stylus on the cursor onto a filled Clay Phial in a slot: recharges the stylus and
     * leaves the remainder in the phial.
     */
    @Override
    public boolean overrideStackedOnOther(ItemStack self, Slot slot, ClickAction clickAction, Player player) {
        if (clickAction != ClickAction.PRIMARY) {
            return false;
        }
        ItemStack other = slot.getItem();
        if (!(other.getItem() instanceof ClayPhialItem) || ClayPhialItem.isEmpty(other)) {
            return false;
        }
        if (!slot.allowModification(player)) {
            return true;
        }
        CastingStylusRecharge.rechargeFromPhialStacks(player, self, other);
        slot.setChanged();
        broadcastInventoryChange(player);
        return true;
    }

    /**
     * Inventory click with a filled Clay Phial on the cursor onto a Casting Stylus in a slot: recharges the stylus and
     * leaves the remainder on the cursor phial.
     */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack self, ItemStack other, Slot slot, ClickAction clickAction,
                                            Player player, SlotAccess carriedItem) {
        if (clickAction != ClickAction.PRIMARY || other.isEmpty()
                || !(other.getItem() instanceof ClayPhialItem) || ClayPhialItem.isEmpty(other)) {
            return false;
        }
        if (!slot.allowModification(player)) {
            return true;
        }
        CastingStylusRecharge.rechargeFromPhialStacks(player, self, other);
        slot.setChanged();
        broadcastInventoryChange(player);
        return true;
    }

    private static void broadcastInventoryChange(Player player) {
        AbstractContainerMenu menu = player.containerMenu;
        if (menu != null) {
            menu.slotsChanged(player.getInventory());
        }
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        Level level = player.level();
        if (level.isClientSide()) {
            return CastingStylusData.activeLens(stack).isPresent() ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        return CastingStylusActions.useOnEntity(serverPlayer, stack, hand);
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        if (level.isClientSide() || !(entity instanceof ServerPlayer player)) {
            return;
        }
        InteractionHand hand = player.getUsedItemHand();
        if (CastingStylusRecharge.tickActiveChannel(player, stack, hand)) {
            return;
        }
        int elapsed = MAX_USE_TICKS - remainingUseDuration;
        LensCasting.onUseTick(player, stack, elapsed);
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeCharged) {
        if (!level.isClientSide() && entity instanceof ServerPlayer player) {
            CastingStylusRecharge.clearChannel(player);
            LensCasting.onStopUsing(player);
        }
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
                                Consumer<Component> adder, TooltipFlag flag) {
        StylusShaft shaft = CastingStylusData.shaft(stack);
        StylusCollet collet = CastingStylusData.collet(stack);
        StylusHandle handle = CastingStylusData.handle(stack);
        StylusLightMode mode = CastingStylusData.activeMode(stack);

        adder.accept(Component.translatable("tooltip.principiamagica.casting_stylus.parts",
                shaft.displayName(), collet.displayName(), handle.displayName()).withStyle(ChatFormatting.GRAY));
        adder.accept(Component.translatable("tooltip.principiamagica.casting_stylus.solar",
                CastingStylusData.solarLight(stack), shaft.maxLight(StylusLightMode.SOLAR)).withStyle(ChatFormatting.GOLD));
        adder.accept(Component.translatable("tooltip.principiamagica.casting_stylus.lunar",
                CastingStylusData.lunarLight(stack), shaft.maxLight(StylusLightMode.LUNAR)).withStyle(ChatFormatting.AQUA));
        adder.accept(Component.translatable("tooltip.principiamagica.casting_stylus.mode",
                mode.displayName()).withStyle(mode == StylusLightMode.SOLAR ? ChatFormatting.GOLD : ChatFormatting.AQUA));

        Optional<StylusLensKind> lens = CastingStylusData.activeLens(stack);
        adder.accept(Component.translatable("tooltip.principiamagica.casting_stylus.lens",
                lens.<Component>map(StylusLensKind::displayName).orElse(CastingStylusData.NO_LENS))
                .withStyle(lens.isPresent() ? ChatFormatting.YELLOW : ChatFormatting.GRAY));
        adder.accept(Component.translatable("tooltip.principiamagica.casting_stylus.phial").withStyle(ChatFormatting.DARK_GRAY));
    }

    public static void clearPlayerState(UUID playerId) {
        CastingStylusRecharge.clearPlayerState(playerId);
        LensCasting.clearPlayerState(playerId);
    }

    /**
     * @return whether the stylus is on its item cast cooldown for this player.
     */
    public static boolean isOnCooldown(Player player, ItemStack stylus) {
        return player.getCooldowns().isOnCooldown(stylus);
    }

    public static void clearCooldown(Player player, ItemStack stylus) {
        player.getCooldowns().removeCooldown(player.getCooldowns().getCooldownGroup(stylus));
    }

    public static void sendBeam(ServerPlayer source, Vec3 from, Vec3 to, int rgbColor, int durationTicks) {
        sendBeam(source, from, to, rgbColor, durationTicks, false);
    }

    /**
     * Sends a beam whose stylus-tip end is {@code to} (for siphoning from a container to the stylus). Lets the local
     * first-person renderer start the beam at the lens while other viewers keep the server coordinates.
     */
    public static void sendBeamToStylus(ServerPlayer source, Vec3 from, Vec3 to, int rgbColor, int durationTicks) {
        sendBeam(source, from, to, rgbColor, durationTicks, true);
    }

    private static void sendBeam(ServerPlayer source, Vec3 from, Vec3 to, int rgbColor, int durationTicks,
                                 boolean stylusAtEnd) {
        if (source.level() instanceof ServerLevel serverLevel) {
            MessageStylusBeam msg = new MessageStylusBeam(source.getUUID(), from, to, rgbColor, durationTicks, stylusAtEnd);
            for (ServerPlayer viewer : serverLevel.players()) {
                if (viewer.distanceToSqr(source) <= 64.0 * 64.0) {
                    Networking.sendTo(viewer, msg);
                }
            }
        }
    }

    /**
     * One-off start/stop sync of a siphon channel to nearby clients.
     */
    public static void sendSiphonChannel(ServerPlayer source, boolean active, @Nullable Vec3 target, int rgbColor) {
        if (source.level() instanceof ServerLevel serverLevel) {
            MessageStylusSiphon msg = active
                    ? MessageStylusSiphon.start(source.getUUID(), target, rgbColor)
                    : MessageStylusSiphon.stop(source.getUUID());
            for (ServerPlayer viewer : serverLevel.players()) {
                if (viewer.distanceToSqr(source) <= 64.0 * 64.0) {
                    Networking.sendTo(viewer, msg);
                }
            }
        }
    }

    /**
     * One-off Cleaving cut-progress sync to nearby clients.
     */
    public static void sendCutStage(ServerPlayer source, BlockPos pos, int stage) {
        if (source.level() instanceof ServerLevel serverLevel) {
            MessageStylusCut msg = new MessageStylusCut(source.getUUID(), pos.immutable(), stage);
            for (ServerPlayer viewer : serverLevel.players()) {
                if (viewer.distanceToSqr(source) <= 64.0 * 64.0) {
                    Networking.sendTo(viewer, msg);
                }
            }
        }
    }

    /**
     * Sends a short world-space Casting Stylus effect (ring wave or seal mark) to nearby clients.
     */
    public static void sendPulse(ServerPlayer source, Vec3 center, float radius, int rgbColor, int durationTicks, StylusVfxKind kind) {
        if (source.level() instanceof ServerLevel serverLevel) {
            MessageStylusPulse msg = MessageStylusPulse.of(center, radius, rgbColor, durationTicks, kind);
            for (ServerPlayer viewer : serverLevel.players()) {
                if (viewer.distanceToSqr(source) <= 64.0 * 64.0) {
                    Networking.sendTo(viewer, msg);
                }
            }
        }
    }

    /**
     * The visual origin of the stylus tip for beams, close to the hand in first and third person rather than the eye.
     */
    public static Vec3 stylusTip(Player player) {
        InteractionHand hand = player.getMainHandItem().getItem() instanceof CastingStylusItem
                ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        if (player.getUsedItemHand() != null && player.getUsedItemHand() != hand
                && player.getItemInHand(player.getUsedItemHand()).getItem() instanceof CastingStylusItem) {
            hand = player.getUsedItemHand();
        }
        return stylusTip(player, hand);
    }

    public static Vec3 stylusTip(LivingEntity entity, InteractionHand hand) {
        Vec3 eye = entity.getEyePosition();
        Vec3 look = entity.getLookAngle();
        if (look.lengthSqr() < 1.0E-8) {
            look = new Vec3(0.0, 0.0, 1.0);
        } else {
            look = look.normalize();
        }
        Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0));
        if (right.lengthSqr() < 1.0E-8) {
            right = new Vec3(1.0, 0.0, 0.0);
        } else {
            right = right.normalize();
        }
        // The side depends on the arm holding the stylus, not the main/off hand name, so left-handed play matches.
        boolean leftArm = hand == InteractionHand.MAIN_HAND
                ? entity.getMainArm() == HumanoidArm.LEFT
                : entity.getMainArm() != HumanoidArm.LEFT;
        double side = leftArm ? -0.26 : 0.26;
        return eye.add(look.scale(0.55)).add(right.scale(side)).add(0.0, -0.18, 0.0);
    }
}
