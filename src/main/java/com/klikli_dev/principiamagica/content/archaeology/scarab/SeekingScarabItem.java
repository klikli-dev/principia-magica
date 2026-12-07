// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.scarab;

import com.geckolib.animatable.GeoItem;
import com.geckolib.animatable.client.GeoRenderProvider;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.renderer.GeoItemRenderer;
import com.geckolib.util.GeckoLibUtil;
import com.klikli_dev.principiamagica.content.KeyCombo;
import com.klikli_dev.principiamagica.content.archaeology.scarab.client.ScarabItemRenderer;
import com.klikli_dev.principiamagica.content.chain.KaChargeable;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageScarabFeedback;
import com.klikli_dev.principiamagica.network.messages.MessageScarabFeedback.Feedback;
import com.klikli_dev.principiamagica.registry.AttachmentTypeRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.function.Consumer;

/**
 * Palm-sized carved brass-and-faience scarab talisman that releases a spectral scarab-mote
 * toward the nearest unvisited matching archaeological structure.
 */
public class SeekingScarabItem extends Item implements GeoItem, KaChargeable {

    public static final int KA_PER_CHARGE = 50;
    public static final int USE_COOLDOWN_TICKS = 25;
    public static final int FAIL_COOLDOWN_TICKS = 12;
    public static final String ACTION_CONTROLLER = "action";
    public static final String ANIM_SWITCH = "switch";
    public static final String ANIM_LAUNCH = "launch";
    public static final String ANIM_FAIL = "fail";

    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("animation.seeking_scarab.idle");
    private static final RawAnimation SWITCH_ANIM = RawAnimation.begin().thenPlay("animation.seeking_scarab.switch");
    private static final RawAnimation LAUNCH_ANIM = RawAnimation.begin().thenPlay("animation.seeking_scarab.launch");
    private static final RawAnimation FAIL_ANIM = RawAnimation.begin().thenPlay("animation.seeking_scarab.fail");

    private final AnimatableInstanceCache animatableInstanceCache = GeckoLibUtil.createInstanceCache(this);

    public SeekingScarabItem(Properties properties) {
        super(properties);
        GeoItem.registerSyncedAnimatable(this);
    }

    public static ScarabData getData(ItemStack stack) {
        return stack.getOrDefault(DataComponentRegistry.SCARAB_DATA.get(), ScarabData.EMPTY);
    }

    public static void setData(ItemStack stack, ScarabData data) {
        stack.set(DataComponentRegistry.SCARAB_DATA.get(), data);
    }

    public static ItemStack createCharged() {
        ItemStack stack = new ItemStack(ItemRegistry.SEEKING_SCARAB.get());
        setData(stack, ScarabData.FULL);
        return stack;
    }

    public static @Nullable ItemStack heldScarab(Player player) {
        if (player.getMainHandItem().getItem() instanceof SeekingScarabItem) {
            return player.getMainHandItem();
        }
        if (player.getOffhandItem().getItem() instanceof SeekingScarabItem) {
            return player.getOffhandItem();
        }
        return null;
    }

    @Override
    public int getCharges(ItemStack stack) {
        return getData(stack).charges();
    }

    @Override
    public int getMaxCharges(ItemStack stack) {
        return ScarabData.MAX_CHARGES;
    }

    @Override
    public ItemStack withCharges(ItemStack stack, int charges) {
        ItemStack copy = stack.copy();
        setData(copy, getData(copy).withCharges(charges));
        return copy;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }

        ItemStack stack = player.getItemInHand(hand);
        ScarabData data = getData(stack);
        long animId = GeoItem.getOrAssignId(stack, serverLevel);

        if (data.isEmpty() && !player.getAbilities().instabuild) {
            serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundRegistry.SCARAB_FAIL.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
            if (player instanceof ServerPlayer serverPlayer && hasClientChannel(serverPlayer)) {
                this.triggerAnim(player, animId, ACTION_CONTROLLER, ANIM_FAIL);
                Networking.sendTo(serverPlayer, new MessageScarabFeedback(hand, Feedback.EMPTY, data.target()));
            }
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendOverlayMessage(Component.translatable("message.principiamagica.seeking_scarab.empty"));
            }
            player.getCooldowns().addCooldown(stack, FAIL_COOLDOWN_TICKS);
            return InteractionResult.CONSUME;
        }

        ScarabVisitedSites visited = player.getData(AttachmentTypeRegistry.SCARAB_VISITED_SITES.get());
        Optional<ScarabLocator.LocateResult> located = ScarabLocator.findNearestUnvisited(
                serverLevel, player.blockPosition(), data.target(), visited);

        if (located.isEmpty()) {
            serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundRegistry.SCARAB_FAIL.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
            if (player instanceof ServerPlayer serverPlayer && hasClientChannel(serverPlayer)) {
                this.triggerAnim(player, animId, ACTION_CONTROLLER, ANIM_FAIL);
                Networking.sendTo(serverPlayer, new MessageScarabFeedback(hand, Feedback.NONE_IN_RANGE, data.target()));
            }
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendOverlayMessage(Component.translatable("message.principiamagica.seeking_scarab.none_in_range",
                        data.target().displayName()));
            }
            player.getCooldowns().addCooldown(stack, FAIL_COOLDOWN_TICKS);
            return InteractionResult.CONSUME;
        }

        if (!player.getAbilities().instabuild) {
            setData(stack, data.spendCharge());
        }

        ScarabLocator.LocateResult result = located.get();
        if (player instanceof ServerPlayer serverPlayer && hasClientChannel(serverPlayer)) {
            this.triggerAnim(player, animId, ACTION_CONTROLLER, ANIM_LAUNCH);
            Networking.sendTo(serverPlayer, new MessageScarabFeedback(hand, Feedback.LAUNCH, data.target()));
        }
        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundRegistry.SCARAB_SWITCH.get(), SoundSource.PLAYERS, 0.9F, 1.0F);

        Vec3 look = player.getLookAngle();
        Vec3 horizLook = new Vec3(look.x, 0.0, look.z);
        if (horizLook.lengthSqr() > 1.0E-6) {
            horizLook = horizLook.normalize();
        } else {
            horizLook = new Vec3(0.0, 0.0, 1.0);
        }
        Vec3 spawnPos = player.getEyePosition().add(horizLook.scale(0.65)).add(0.0, -0.35, 0.0);
        SeekingScarabEntity scarabEntity = new SeekingScarabEntity(serverLevel, spawnPos.x, spawnPos.y, spawnPos.z);
        scarabEntity.launch(spawnPos, horizLook, Vec3.atCenterOf(result.targetPos()), data.target(), result.close());
        serverLevel.addFreshEntity(scarabEntity);

        player.getCooldowns().addCooldown(stack, USE_COOLDOWN_TICKS);
        return InteractionResult.SUCCESS_SERVER;
    }

    public static boolean hasClientChannel(ServerPlayer player) {
        return player.connection != null && player.connection.hasChannel(MessageScarabFeedback.TYPE);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getData(stack).charges() < ScarabData.MAX_CHARGES;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(getData(stack).charges() * 13.0F / ScarabData.MAX_CHARGES);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xEEC348;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> adder, TooltipFlag flag) {
        ScarabData data = getData(stack);
        adder.accept(Component.translatable("tooltip.principiamagica.seeking_scarab.target",
                data.target().displayName().copy().withColor(data.target().tintColor())).withStyle(ChatFormatting.GRAY));
        adder.accept(Component.translatable("tooltip.principiamagica.seeking_scarab.charges",
                data.charges(), ScarabData.MAX_CHARGES).withStyle(ChatFormatting.GOLD));
        adder.accept(Component.translatable("tooltip.principiamagica.seeking_scarab.cycle",
                KeyCombo.CROUCH_SCROLL.component()).withStyle(ChatFormatting.DARK_GRAY));
        if (data.charges() < ScarabData.MAX_CHARGES) {
            adder.accept(Component.translatable("tooltip.principiamagica.seeking_scarab.recharge")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(
                new AnimationController<SeekingScarabItem>("base", 2, test -> test.setAndContinue(IDLE_ANIM)),
                new AnimationController<SeekingScarabItem>(ACTION_CONTROLLER, 1, test -> PlayState.STOP)
                        .triggerableAnim(ANIM_SWITCH, SWITCH_ANIM)
                        .triggerableAnim(ANIM_LAUNCH, LAUNCH_ANIM)
                        .triggerableAnim(ANIM_FAIL, FAIL_ANIM)
        );
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animatableInstanceCache;
    }

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        consumer.accept(new GeoRenderProvider() {
            private @Nullable GeoItemRenderer<SeekingScarabItem> renderer;

            @Override
            public GeoItemRenderer<SeekingScarabItem> getGeoItemRenderer() {
                if (this.renderer == null) {
                    this.renderer = new ScarabItemRenderer();
                }
                return this.renderer;
            }
        });
    }
}
