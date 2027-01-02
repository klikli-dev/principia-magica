// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.content.golem.job.GolemDrops;
import com.klikli_dev.principiamagica.content.golem.spec.GolemSpec;
import com.klikli_dev.principiamagica.content.libation.item.ClayPhialItem;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.CelestialLampBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.MoonveilLampBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.SunfireLampBlockEntity;
import com.klikli_dev.principiamagica.content.sight.SightPulse;
import com.klikli_dev.principiamagica.content.stylus.client.CastingStylusActionPlan;
import com.klikli_dev.principiamagica.content.stylus.client.CastingStylusActionPlan.Action;
import com.klikli_dev.principiamagica.content.stylus.client.CastingStylusActionPlan.Context;
import com.klikli_dev.principiamagica.content.stylus.client.CastingStylusActionPlan.Row;
import com.klikli_dev.principiamagica.content.stylus.client.CastingStylusActionPlan.TargetBlock;
import com.klikli_dev.principiamagica.content.stylus.client.CastingStylusHudLayout;
import com.klikli_dev.principiamagica.content.stylus.client.CastingStylusInputState;
import com.klikli_dev.principiamagica.content.stylus.client.StylusChannelGeometry;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusActions;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusItem;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusRecharge;
import com.klikli_dev.principiamagica.content.stylus.item.StylusCollet;
import com.klikli_dev.principiamagica.content.stylus.item.StylusHandle;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.klikli_dev.principiamagica.content.stylus.item.StylusShaft;
import com.klikli_dev.principiamagica.content.stylus.lens.CleavingLens;
import com.klikli_dev.principiamagica.content.stylus.lens.IlluminationLens;
import com.klikli_dev.principiamagica.content.stylus.lens.LensCasting;
import com.klikli_dev.principiamagica.content.stylus.lens.LunarCrescentProjectile;
import com.klikli_dev.principiamagica.content.stylus.lens.MendingLens;
import com.klikli_dev.principiamagica.content.stylus.lens.PassageLens;
import com.klikli_dev.principiamagica.content.stylus.lens.SearingLens;
import com.klikli_dev.principiamagica.content.stylus.lens.StylusLensBalance;
import com.klikli_dev.principiamagica.content.stylus.lens.StylusLensKind;
import com.klikli_dev.principiamagica.content.stylus.lens.VerdureLens;
import com.klikli_dev.principiamagica.content.stylus.lens.WardingLens;
import com.klikli_dev.principiamagica.content.stylus.pouch.LensPouchItem;
import com.klikli_dev.principiamagica.content.stylus.pouch.LensPouchMenu;
import com.klikli_dev.principiamagica.content.stylus.recipe.CastingStylusCraftRecipe;
import com.klikli_dev.principiamagica.content.stylus.recipe.CastingStylusUpgradeRecipe;
import com.klikli_dev.principiamagica.content.stylus.world.StylusPacketRateLimit;
import com.klikli_dev.principiamagica.content.stylus.world.SunMoteBlock;
import com.klikli_dev.principiamagica.content.stylus.world.SunMoteBlockEntity;
import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import com.klikli_dev.principiamagica.network.messages.MessageCycleStylusLens;
import com.klikli_dev.principiamagica.network.messages.MessageSyncWardedBlocks;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.GolemMaterialRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.MobEffectRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Gametests for the Casting Stylus refactor: shaft caps and sky rates, upgrades, phial and container recharging with
 * exact Ka accounting, nine-slot pouch and Auto-Slip, last-lens swap, and the unchanged Copper Stylus.
 */
public class CastingStylusGameTests {

    private static ServerPlayer playerAt(GameTestHelper helper, BlockPos relPos) {
        ServerPlayer player = MockPlayers.serverPlayer(helper, GameType.SURVIVAL);
        player.getAbilities().instabuild = false;
        Vec3 world = Vec3.atBottomCenterOf(helper.absolutePos(relPos));
        player.setPos(world.x, world.y, world.z);
        return player;
    }

    private static void face(ServerPlayer player, Vec3 target) {
        Vec3 eye = player.getEyePosition();
        double dx = target.x - eye.x;
        double dy = target.y - eye.y;
        double dz = target.z - eye.z;
        double horiz = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(-Math.atan2(dy, horiz));
        player.setYRot(yaw);
        player.setXRot(pitch);
        player.setYHeadRot(yaw);
    }

    private static void movePlayerTo(GameTestHelper helper, ServerPlayer player, BlockPos relPos) {
        Vec3 world = Vec3.atBottomCenterOf(helper.absolutePos(relPos));
        player.setPos(world.x, world.y, world.z);
    }

    private static int countItem(ServerPlayer player, Item item) {
        int count = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static Chain gleamChain() {
        return Chain.of(new Link(PrincipleRegistry.GLEAM, 1));
    }

    private static Chain siltChain() {
        return Chain.of(new Link(PrincipleRegistry.SILT, 1));
    }

    private static boolean clickPhialOntoStylus(ServerPlayer player, ItemStack stylus, ItemStack phial) {
        SimpleContainer container = new SimpleContainer(1);
        container.setItem(0, stylus);
        Slot slot = new Slot(container, 0, 0, 0);
        SlotAccess carried = new SlotAccess() {
            @Override
            public ItemStack get() {
                return phial;
            }

            @Override
            public boolean set(ItemStack stack) {
                return false;
            }
        };
        return stylus.overrideOtherStackedOnMe(phial, slot, ClickAction.PRIMARY, player, carried);
    }

    private static boolean clickStylusOntoPhial(ServerPlayer player, ItemStack stylus, ItemStack phial) {
        SimpleContainer container = new SimpleContainer(1);
        container.setItem(0, phial);
        Slot slot = new Slot(container, 0, 0, 0);
        return stylus.overrideStackedOnOther(slot, ClickAction.PRIMARY, player);
    }
    private static void setJarLibation(GameTestHelper helper, BlockPos relPos, Libation libation) {
        helper.setBlock(relPos, BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        VesselBlockEntity jar = helper.getBlockEntity(relPos, VesselBlockEntity.class);
        helper.assertTrue(jar != null, "Storage jar block entity must exist");
        jar.libationTank().set(libation);
    }

    public static void craftAndUpgradePreservesState(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack copper = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        UUID selection = UUID.randomUUID();
        copper.set(DataComponentRegistry.STYLUS_SELECTION.get(), selection);

        CastingStylusCraftRecipe craftRecipe = new CastingStylusCraftRecipe();
        CraftingInput craftInput = CraftingInput.of(3, 1, List.of(
                copper,
                new ItemStack(ItemRegistry.BRASS_COLLET.get()),
                new ItemStack(ItemRegistry.PITCH_WRAPPED_GRIP.get())
        ));
        helper.assertTrue(craftRecipe.matches(craftInput, level), "Craft recipe should match starter parts");
        ItemStack starter = craftRecipe.assemble(craftInput);
        helper.assertTrue(starter.is(ItemRegistry.CASTING_STYLUS.get()), "Result should be Casting Stylus");
        helper.assertTrue(craftRecipe.getRemainingItems(craftInput).stream().allMatch(ItemStack::isEmpty),
                "Copper Stylus must NOT be duplicated via craftRemainder");
        helper.assertFalse(starter.has(DataComponentRegistry.STYLUS_SELECTION.get()), "Starter must not copy copper scribe selection");
        helper.assertTrue(CastingStylusData.activeLens(starter).isEmpty(), "Starter starts with no lens");
        helper.assertValueEqual(StylusShaft.COPPER, CastingStylusData.shaft(starter), "starter shaft");
        helper.assertValueEqual(StylusLightMode.SOLAR, CastingStylusData.activeMode(starter), "starter mode");

        starter.set(DataComponents.CUSTOM_NAME, Component.literal("Test Stylus"));
        CastingStylusData.addLight(starter, StylusLightMode.SOLAR, 500);
        CastingStylusData.addLight(starter, StylusLightMode.LUNAR, 400);
        CastingStylusData.setActiveMode(starter, StylusLightMode.LUNAR);
        CastingStylusData.setActiveLens(starter, StylusLensKind.CLEAVING);
        CastingStylusData.setActiveLens(starter, StylusLensKind.SEARING);

        CastingStylusUpgradeRecipe upgradeRecipe = new CastingStylusUpgradeRecipe();
        CraftingInput shaftInput = CraftingInput.of(2, 1, List.of(starter, new ItemStack(ItemRegistry.SUN_INLAID_BRASS_SHAFT.get())));
        helper.assertTrue(upgradeRecipe.matches(shaftInput, level), "Upgrade recipe should match Sun-Inlaid Brass Shaft");
        ItemStack upgraded = upgradeRecipe.assemble(shaftInput);

        helper.assertValueEqual(StylusShaft.SUN_BRASS, CastingStylusData.shaft(upgraded), "shaft");
        helper.assertValueEqual(500, CastingStylusData.solarLight(upgraded), "preserved solar light");
        helper.assertValueEqual(400, CastingStylusData.lunarLight(upgraded), "preserved lunar light");
        helper.assertValueEqual(StylusLightMode.LUNAR, CastingStylusData.activeMode(upgraded), "preserved mode");
        helper.assertValueEqual(StylusLensKind.SEARING, CastingStylusData.activeLens(upgraded).orElse(null), "preserved active lens");
        helper.assertValueEqual(Component.literal("Test Stylus"), upgraded.get(DataComponents.CUSTOM_NAME), "preserved custom name");

        // Branching upgrades: clamp light to each new shaft's per-mode caps.
        ItemStack branch = CastingStylusData.create(StylusShaft.COPPER, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.addLight(branch, StylusLightMode.SOLAR, 600);
        CastingStylusData.addLight(branch, StylusLightMode.LUNAR, 600);
        CastingStylusData.setActiveMode(branch, StylusLightMode.LUNAR);
        CastingStylusData.setActiveLens(branch, StylusLensKind.CLEAVING);
        CastingStylusData.setActiveLens(branch, StylusLensKind.SEARING);

        ItemStack toSun = upgradeRecipe.assemble(CraftingInput.of(2, 1, List.of(branch, new ItemStack(ItemRegistry.SUN_INLAID_BRASS_SHAFT.get()))));
        helper.assertValueEqual(600, CastingStylusData.solarLight(toSun), "sun branch solar preserved");
        helper.assertValueEqual(600, CastingStylusData.lunarLight(toSun), "sun branch lunar preserved");
        CastingStylusData.setLight(toSun, StylusLightMode.SOLAR, 3000);
        CastingStylusData.setLight(toSun, StylusLightMode.LUNAR, 1200);

        ItemStack toMoon = upgradeRecipe.assemble(CraftingInput.of(2, 1, List.of(toSun, new ItemStack(ItemRegistry.MOON_INLAID_BRASS_SHAFT.get()))));
        helper.assertValueEqual(StylusShaft.MOON_BRASS, CastingStylusData.shaft(toMoon), "moon branch shaft");
        helper.assertValueEqual(1200, CastingStylusData.solarLight(toMoon), "moon branch clamps solar to 1200");
        helper.assertValueEqual(1200, CastingStylusData.lunarLight(toMoon), "moon branch keeps lunar 1200");
        helper.assertValueEqual(StylusLightMode.LUNAR, CastingStylusData.activeMode(toMoon), "moon branch keeps mode");
        helper.assertValueEqual(StylusLensKind.SEARING, CastingStylusData.activeLens(toMoon).orElse(null), "moon branch keeps active lens");

        CastingStylusData.setLight(toMoon, StylusLightMode.SOLAR, 1200);
        CastingStylusData.setLight(toMoon, StylusLightMode.LUNAR, 3000);
        ItemStack toAlabaster = upgradeRecipe.assemble(CraftingInput.of(2, 1, List.of(toMoon, new ItemStack(ItemRegistry.ALABASTER_SHAFT.get()))));
        helper.assertValueEqual(StylusShaft.ALABASTER, CastingStylusData.shaft(toAlabaster), "alabaster branch shaft");
        helper.assertValueEqual(1200, CastingStylusData.solarLight(toAlabaster), "alabaster keeps solar 1200");
        helper.assertValueEqual(3000, CastingStylusData.lunarLight(toAlabaster), "alabaster keeps lunar 3000");
        helper.assertValueEqual(StylusLensKind.SEARING, CastingStylusData.activeLens(toAlabaster).orElse(null), "alabaster keeps active lens");

        ItemStack withHandle = upgradeRecipe.assemble(CraftingInput.of(2, 1, List.of(toAlabaster, new ItemStack(ItemRegistry.GILDED_GRIP.get()))));
        helper.assertValueEqual(StylusHandle.GILDED, CastingStylusData.handle(withHandle), "handle upgraded");
        helper.assertValueEqual(3000, CastingStylusData.lunarLight(withHandle), "handle upgrade keeps light");

        // Verify saved stylus items containing the removed stylus_last_lens component load without error or data loss.
        DynamicOps<Tag> nbtOps = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        CompoundTag savedTag = (CompoundTag) ItemStack.CODEC.encodeStart(nbtOps, withHandle).getOrThrow();
        CompoundTag components = savedTag.getCompoundOrEmpty("components");
        components.putString("principiamagica:stylus_last_lens", "principiamagica:cleaving");
        savedTag.put("components", components);
        DataResult<ItemStack> parsed = ItemStack.CODEC.parse(nbtOps, savedTag);
        helper.assertTrue(parsed.error().isEmpty(),
                "Legacy stylus_last_lens component must not cause decode error: " + parsed.error().map(DataResult.Error::message).orElse(""));
        ItemStack reloaded = parsed.result().orElseThrow();
        helper.assertValueEqual(StylusShaft.ALABASTER, CastingStylusData.shaft(reloaded), "reloaded shaft");
        helper.assertValueEqual(StylusHandle.GILDED, CastingStylusData.handle(reloaded), "reloaded handle");
        helper.assertValueEqual(1200, CastingStylusData.solarLight(reloaded), "reloaded solar light");
        helper.assertValueEqual(3000, CastingStylusData.lunarLight(reloaded), "reloaded lunar light");
        helper.assertValueEqual(StylusLensKind.SEARING, CastingStylusData.activeLens(reloaded).orElse(null), "reloaded active lens");

        // Verify MAP_CODEC decode -> STREAM_CODEC encode/decode round-trip (prevents world-join encoder crashes)
        CastingStylusCraftRecipe decodedCraft = CastingStylusCraftRecipe.MAP_CODEC.codec()
                .parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow();
        CastingStylusUpgradeRecipe decodedUpgrade = CastingStylusUpgradeRecipe.MAP_CODEC.codec()
                .parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow();
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        CastingStylusCraftRecipe.STREAM_CODEC.encode(buf, decodedCraft);
        helper.assertTrue(CastingStylusCraftRecipe.STREAM_CODEC.decode(buf) == CastingStylusCraftRecipe.INSTANCE,
                "Decoded craft recipe must match singleton STREAM_CODEC instance");
        CastingStylusUpgradeRecipe.STREAM_CODEC.encode(buf, decodedUpgrade);
        helper.assertTrue(CastingStylusUpgradeRecipe.STREAM_CODEC.decode(buf) == CastingStylusUpgradeRecipe.INSTANCE,
                "Decoded upgrade recipe must match singleton STREAM_CODEC instance");
        buf.release();
        helper.succeed();
    }

    public static void shaftCapsAndSkyRates(GameTestHelper helper) {
        assertShaft(helper, StylusShaft.COPPER, 600, 600, 1, 1);
        assertShaft(helper, StylusShaft.SUN_BRASS, 3000, 1200, 2, 1);
        assertShaft(helper, StylusShaft.MOON_BRASS, 1200, 3000, 1, 2);
        assertShaft(helper, StylusShaft.ALABASTER, 6000, 6000, 3, 3);

        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        long timeOfDay = Math.floorMod(helper.getLevel().getOverworldClockTime(), 24000L);
        StylusLightMode expectedMode = timeOfDay < 12500L ? StylusLightMode.SOLAR : StylusLightMode.LUNAR;
        for (StylusShaft shaft : StylusShaft.values()) {
            ItemStack stylus = CastingStylusData.create(shaft, StylusCollet.BRASS, StylusHandle.PITCH);
            player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            player.tickCount = CastingStylusRecharge.SKY_RECHARGE_INTERVAL;
            CastingStylusRecharge.onPlayerTick(player);
            int expected = CastingStylusRecharge.SKY_RECHARGE_BASE * shaft.skyRechargeMultiplier(expectedMode);
            helper.assertValueEqual(expected, CastingStylusData.getLight(stylus, expectedMode),
                    shaft.id() + " sky recharge for " + expectedMode.id());
        }
        helper.succeed();
    }

    private static void assertShaft(GameTestHelper helper, StylusShaft shaft, int solarCap, int lunarCap, int solarSky, int lunarSky) {
        helper.assertValueEqual(solarCap, shaft.maxLight(StylusLightMode.SOLAR), shaft.id() + " solar cap");
        helper.assertValueEqual(lunarCap, shaft.maxLight(StylusLightMode.LUNAR), shaft.id() + " lunar cap");
        helper.assertValueEqual(solarSky, shaft.skyRechargeMultiplier(StylusLightMode.SOLAR), shaft.id() + " solar sky multiplier");
        helper.assertValueEqual(lunarSky, shaft.skyRechargeMultiplier(StylusLightMode.LUNAR), shaft.id() + " lunar sky multiplier");
    }

    public static void purePhialRechargeAndRejection(GameTestHelper helper) {
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack stylus = CastingStylusData.create(StylusShaft.COPPER, StylusCollet.BRASS, StylusHandle.PITCH);

        // Reject multi-principle phial by clicking it onto the stylus in an inventory.
        Chain impure = Chain.of(new Link(PrincipleRegistry.GLEAM, 1), new Link(PrincipleRegistry.SILT, 1));
        ItemStack impurePhial = ClayPhialItem.createFilled(impure, 100);
        helper.assertTrue(clickPhialOntoStylus(player, stylus, impurePhial), "impure phial click is handled");
        helper.assertValueEqual(0, CastingStylusData.solarLight(stylus), "solar after impure");
        helper.assertFalse(ClayPhialItem.isEmpty(impurePhial), "impure phial stays filled");

        // Accept Solar phial (Gleam, 100 mB = 100 Ka) by clicking the phial onto the stylus.
        ItemStack gleamPhial = ClayPhialItem.createFilled(gleamChain(), 100);
        helper.assertTrue(clickPhialOntoStylus(player, stylus, gleamPhial), "solar phial click is handled");
        helper.assertValueEqual(100, CastingStylusData.solarLight(stylus), "solar light gained");
        helper.assertTrue(ClayPhialItem.isEmpty(gleamPhial), "phial emptied after recharge");

        // Both tanks and opposite alignment work at every tier, including Copper, clicking the stylus onto the phial.
        ItemStack siltPhial = ClayPhialItem.createFilled(siltChain(), 100);
        helper.assertTrue(clickStylusOntoPhial(player, stylus, siltPhial), "stylus onto phial click is handled");
        helper.assertValueEqual(100, CastingStylusData.lunarLight(stylus), "copper accepts lunar tank");
        helper.assertTrue(ClayPhialItem.isEmpty(siltPhial), "lunar phial emptied after recharge");

        // Quickened Grip grants +25% light per Ka, rounded down (no free light).
        ItemStack quickStylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.QUICKENED);
        ItemStack quickPhial = ClayPhialItem.createFilled(gleamChain(), 250);
        helper.assertTrue(clickPhialOntoStylus(player, quickStylus, quickPhial), "quickened phial click is handled");
        helper.assertValueEqual(312, CastingStylusData.solarLight(quickStylus), "quickened +25% rounded down from 250 Ka");
        helper.assertTrue(ClayPhialItem.isEmpty(quickPhial), "quickened phial emptied");
        helper.succeed();
    }

    public static void openSkyRecharge(GameTestHelper helper) {
        shaftCapsAndSkyRates(helper);
    }

    public static void lampConversionAndRemoteRecharge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos sunPos = new BlockPos(2, 2, 2);
        BlockPos moonPos = new BlockPos(4, 2, 2);
        helper.setBlock(sunPos, BlockRegistry.SUNFIRE_LAMP.get().defaultBlockState());
        helper.setBlock(moonPos, BlockRegistry.MOONVEIL_LAMP.get().defaultBlockState());

        SunfireLampBlockEntity sunLamp = helper.getBlockEntity(sunPos, SunfireLampBlockEntity.class);
        MoonveilLampBlockEntity moonLamp = helper.getBlockEntity(moonPos, MoonveilLampBlockEntity.class);
        helper.assertTrue(sunLamp != null && moonLamp != null, "Lamp block entities must exist");

        sunLamp.libationTank().receive(Libation.ofVolume(gleamChain(), 100));
        moonLamp.libationTank().receive(Libation.ofVolume(Chain.of(new Link(PrincipleRegistry.KOHL, 1)), 100));

        // Let the real block entity ticker run conversion cycles
        helper.runAfterDelay(CelestialLampBlockEntity.CONVERSION_INTERVAL * 3 + 2, () -> {
            int sunBefore = sunLamp.lightBuffer();
            int moonBefore = moonLamp.lightBuffer();
            helper.assertTrue(sunBefore > 0 && moonBefore > 0, "Lamps must convert libation Ka into light buffer");

            ServerPlayer player = playerAt(helper, new BlockPos(6, 2, 2));
            ItemStack gildedStylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.GILDED);
            player.getInventory().setItem(5, gildedStylus);
            player.tickCount = CastingStylusRecharge.REMOTE_RECHARGE_INTERVAL;

            CastingStylusRecharge.onPlayerTick(player);

            int solarPulled = CastingStylusData.solarLight(gildedStylus);
            int lunarPulled = CastingStylusData.lunarLight(gildedStylus);
            helper.assertTrue(solarPulled > 0 && lunarPulled > 0, "Gilded stylus must siphon both Solar and Lunar remotely");
            helper.assertValueEqual(sunBefore - solarPulled, sunLamp.lightBuffer(), "true consumption on Sunfire Lamp");
            helper.assertValueEqual(moonBefore - lunarPulled, moonLamp.lightBuffer(), "true consumption on Moonveil Lamp");
            helper.succeed();
        });
    }

    public static void sippingAndKaAccounting(GameTestHelper helper) {
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        BlockPos jarPos = new BlockPos(3, 2, 2);
        setJarLibation(helper, jarPos, Libation.ofVolume(gleamChain(), 100));
        VesselBlockEntity jar = helper.getBlockEntity(jarPos, VesselBlockEntity.class);
        helper.assertTrue(jar != null, "Jar exists");

        // Plain handle: one sip moves up to SIP_KA_PER_TICK Ka, one light per Ka.
        ItemStack stylus = CastingStylusData.create(StylusShaft.COPPER, StylusCollet.BRASS, StylusHandle.PITCH);
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        int added = CastingStylusRecharge.sipOnce(player, stylus, helper.absolutePos(jarPos));
        helper.assertValueEqual(CastingStylusRecharge.SIP_KA_PER_TICK, added, "sip light at 1x");
        helper.assertValueEqual(100 - CastingStylusRecharge.SIP_KA_PER_TICK, jar.libationTank().libation().ka(), "exact Ka consumed at 1x");
        helper.assertValueEqual(CastingStylusRecharge.SIP_KA_PER_TICK, CastingStylusData.solarLight(stylus), "stylus light after sip");

        // Quickened handle: same light per Ka as phial, no free light from rounding, never consumes more Ka than needed.
        setJarLibation(helper, jarPos, Libation.ofVolume(gleamChain(), 100));
        jar = helper.getBlockEntity(jarPos, VesselBlockEntity.class);
        ItemStack quick = CastingStylusData.create(StylusShaft.COPPER, StylusCollet.BRASS, StylusHandle.QUICKENED);
        CastingStylusData.setLight(quick, StylusLightMode.SOLAR, 596); // room 4
        player.setItemInHand(InteractionHand.MAIN_HAND, quick);
        int quickAdded = CastingStylusRecharge.sipOnce(player, quick, helper.absolutePos(jarPos));
        helper.assertValueEqual(4, quickAdded, "quickened fills the 4 light room");
        helper.assertValueEqual(600, CastingStylusData.solarLight(quick), "tank exactly full, not overfilled");
        helper.assertValueEqual(96, jar.libationTank().libation().ka(), "consumes 4 Ka for room 4, no more");

        // Sip continues while held and removes the Ka matching the rest of the tank.
        setJarLibation(helper, jarPos, Libation.ofVolume(gleamChain(), 100));
        jar = helper.getBlockEntity(jarPos, VesselBlockEntity.class);
        ItemStack held = CastingStylusData.create(StylusShaft.COPPER, StylusCollet.BRASS, StylusHandle.PITCH);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.setShiftKeyDown(true);
        BlockPos absJar = helper.absolutePos(jarPos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absJar), Direction.UP, absJar, false);
        InteractionResult useRes = held.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertValueEqual(InteractionResult.SUCCESS, useRes, "shift-right-click sips");
        helper.assertValueEqual(CastingStylusRecharge.SIP_KA_PER_TICK, CastingStylusData.solarLight(held), "initial sip on click");
        helper.assertValueEqual(100 - CastingStylusRecharge.SIP_KA_PER_TICK, jar.libationTank().libation().ka(), "initial sip Ka");
        helper.assertTrue(player.isUsingItem(), "holding continues sipping");

        // Lamps are sipped with Shift+Right-Click from their stored light buffer, not their libation tank.
        BlockPos lampPos = new BlockPos(4, 2, 2);
        helper.setBlock(lampPos, BlockRegistry.SUNFIRE_LAMP.get().defaultBlockState());
        SunfireLampBlockEntity lamp = helper.getBlockEntity(lampPos, SunfireLampBlockEntity.class);
        helper.assertTrue(lamp != null, "Lamp exists");
        lamp.libationTank().set(Libation.ofVolume(gleamChain(), 100));
        lamp.setLightBuffer(50);
        ItemStack lampStylus = CastingStylusData.create(StylusShaft.COPPER, StylusCollet.BRASS, StylusHandle.PITCH);
        player.setItemInHand(InteractionHand.MAIN_HAND, lampStylus);
        BlockPos absLamp = helper.absolutePos(lampPos);
        BlockHitResult lampHit = new BlockHitResult(Vec3.atCenterOf(absLamp), Direction.UP, absLamp, false);
        InteractionResult lampRes = lampStylus.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, lampHit));
        helper.assertValueEqual(InteractionResult.SUCCESS, lampRes, "shift-right-click siphons the lamp light buffer");
        helper.assertValueEqual(0, lamp.lightBuffer(), "lamp light buffer drained");
        helper.assertValueEqual(100, lamp.libationTank().libation().ka(), "lamp tank Ka untouched by light siphoning");
        helper.assertValueEqual(50, CastingStylusData.solarLight(lampStylus), "lamp light siphoned into the stylus");
        helper.succeed();
    }

    public static void fullTankFallthrough(GameTestHelper helper) {
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        BlockPos jarPos = new BlockPos(3, 2, 2);
        setJarLibation(helper, jarPos, Libation.ofVolume(gleamChain(), 100));
        VesselBlockEntity jar = helper.getBlockEntity(jarPos, VesselBlockEntity.class);
        helper.assertTrue(jar != null, "Jar exists");

        ItemStack stylus = CastingStylusData.create(StylusShaft.COPPER, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.setLight(stylus, StylusLightMode.SOLAR, 600); // full solar tank
        CastingStylusData.setLight(stylus, StylusLightMode.LUNAR, 100);
        CastingStylusData.setActiveMode(stylus, StylusLightMode.LUNAR);
        CastingStylusData.setActiveLens(stylus, StylusLensKind.WARDING);
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        player.setShiftKeyDown(true);

        BlockPos absJar = helper.absolutePos(jarPos);
        helper.assertTrue(CastingStylusRecharge.findSipSource(player, stylus, absJar) == null, "full matching tank rejects sipping");
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absJar), Direction.UP, absJar, false);
        InteractionResult result = stylus.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertValueEqual(InteractionResult.SUCCESS, result, "falls through to lens contextual action");
        helper.assertTrue(WardedBlocksData.of(helper.getLevel()).isWarded(absJar), "Warding lens sealed the jar instead of sipping");
        helper.assertValueEqual(100, jar.libationTank().libation().ka(), "full tank leaves libation untouched");
        helper.assertValueEqual(600, CastingStylusData.solarLight(stylus), "full tank stays full");

        // Full matching tank on a lamp falls through too: Warding seals the lamp instead of reporting the full tank.
        BlockPos lampPos = new BlockPos(4, 2, 2);
        helper.setBlock(lampPos, BlockRegistry.SUNFIRE_LAMP.get().defaultBlockState());
        BlockPos absLamp = helper.absolutePos(lampPos);
        SunfireLampBlockEntity lamp = helper.getBlockEntity(lampPos, SunfireLampBlockEntity.class);
        helper.assertTrue(lamp != null, "Lamp exists");
        lamp.setLightBuffer(50);
        CastingStylusItem.clearCooldown(player, stylus);
        BlockHitResult lampHit = new BlockHitResult(Vec3.atCenterOf(absLamp), Direction.UP, absLamp, false);
        InteractionResult lampResult = stylus.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, lampHit));
        helper.assertValueEqual(InteractionResult.SUCCESS, lampResult, "full tank falls through to lens contextual action on a lamp");
        helper.assertTrue(WardedBlocksData.of(helper.getLevel()).isWarded(absLamp), "Warding lens sealed the lamp instead of sipping");
        helper.assertValueEqual(50, lamp.lightBuffer(), "full tank leaves lamp buffer untouched");
        helper.assertValueEqual(600, CastingStylusData.solarLight(stylus), "full tank stays full on lamp");
        helper.succeed();
    }

    public static void rejectsMultiPrincipleChains(GameTestHelper helper) {
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        BlockPos jarPos = new BlockPos(3, 2, 2);
        Chain impure = Chain.of(new Link(PrincipleRegistry.GLEAM, 1), new Link(PrincipleRegistry.SILT, 1));
        setJarLibation(helper, jarPos, Libation.ofVolume(impure, 100));
        VesselBlockEntity jar = helper.getBlockEntity(jarPos, VesselBlockEntity.class);
        helper.assertTrue(jar != null, "Jar exists");
        int beforeKa = jar.libationTank().libation().ka();

        ItemStack stylus = CastingStylusData.create(StylusShaft.COPPER, StylusCollet.BRASS, StylusHandle.PITCH);
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        helper.assertTrue(CastingStylusRecharge.findSipSource(player, stylus, helper.absolutePos(jarPos)) == null,
                "multi-principle chain is not a sip source");
        helper.assertValueEqual(0, CastingStylusRecharge.sipOnce(player, stylus, helper.absolutePos(jarPos)), "no light from impure chain");
        helper.assertValueEqual(beforeKa, jar.libationTank().libation().ka(), "impure chain Ka untouched");
        helper.assertValueEqual(0, CastingStylusData.solarLight(stylus), "no solar gained from impure chain");

        // A processing vessel holds its contents back from sipping (drain hold).
        BlockPos steepingPos = new BlockPos(4, 2, 2);
        helper.setBlock(steepingPos, BlockRegistry.STEEPING_JAR.get().defaultBlockState());
        VesselBlockEntity steeping = helper.getBlockEntity(steepingPos, VesselBlockEntity.class);
        helper.assertTrue(steeping != null, "Steeping jar exists");
        steeping.libationTank().set(Libation.ofVolume(gleamChain(), 100));
        helper.assertTrue(steeping.drainHold() != null, "raw steeping jar contents are held back");
        helper.assertTrue(CastingStylusRecharge.findSipSource(player, stylus, helper.absolutePos(steepingPos)) == null,
                "drain hold rejects sipping");
        helper.succeed();
    }

    public static void lensPouchAndScrolling(GameTestHelper helper) {
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack pouch = new ItemStack(ItemRegistry.LENS_POUCH.get());
        NonNullList<ItemStack> items = NonNullList.withSize(LensPouchItem.SLOTS, ItemStack.EMPTY);
        items.set(0, new ItemStack(ItemRegistry.LENS_OF_CLEAVING.get()));
        items.set(1, new ItemStack(ItemRegistry.LENS_OF_SEARING.get()));
        LensPouchItem.setContents(pouch, items);
        player.getInventory().setItem(4, pouch);

        ItemStack stylus = CastingStylusData.createStarter();
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);

        List<StylusLensKind> available = LensPouchItem.collectAvailableLenses(player);
        helper.assertValueEqual(List.of(StylusLensKind.CLEAVING, StylusLensKind.SEARING), available, "available lenses");
        helper.assertValueEqual(available, MessageCycleStylusLens.buildEntries(player, stylus), "entries contain only available lenses, no scribe/no-lens entry");

        MessageCycleStylusLens.cycle(player, stylus, 1);
        helper.assertValueEqual(StylusLensKind.CLEAVING, CastingStylusData.activeLens(stylus).orElse(null), "step +1");
        MessageCycleStylusLens.cycle(player, stylus, 1);
        helper.assertValueEqual(StylusLensKind.SEARING, CastingStylusData.activeLens(stylus).orElse(null), "step +2");
        MessageCycleStylusLens.cycle(player, stylus, 1);
        helper.assertValueEqual(StylusLensKind.CLEAVING, CastingStylusData.activeLens(stylus).orElse(null), "wraps to first lens");
        helper.succeed();
    }

    public static void pouchNineSlotsAndTolerance(GameTestHelper helper) {
        helper.assertValueEqual(9, LensPouchItem.SLOTS, "pouch has 9 slots");
        ItemStack pouch = new ItemStack(ItemRegistry.LENS_POUCH.get());
        List<ItemStack> oldSix = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            oldSix.add(i % 2 == 0 ? new ItemStack(ItemRegistry.LENS_OF_CLEAVING.get()) : new ItemStack(ItemRegistry.LENS_OF_SEARING.get()));
        }
        pouch.set(DataComponentRegistry.LENS_POUCH_CONTENTS.get(), ItemContainerContents.fromItems(oldSix));
        NonNullList<ItemStack> contents = LensPouchItem.getContents(pouch);
        helper.assertValueEqual(9, contents.size(), "tolerant of six stored slots");
        helper.assertTrue(contents.get(0).is(ItemRegistry.LENS_OF_CLEAVING.get()), "old slot 0 kept");
        helper.assertTrue(contents.get(5).is(ItemRegistry.LENS_OF_SEARING.get()), "old slot 5 kept");
        helper.assertTrue(contents.get(8).isEmpty(), "new tail slots empty");

        List<ItemStack> oversized = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            oversized.add(new ItemStack(ItemRegistry.LENS_OF_MENDING.get()));
        }
        pouch.set(DataComponentRegistry.LENS_POUCH_CONTENTS.get(), ItemContainerContents.fromItems(oversized));
        helper.assertValueEqual(9, LensPouchItem.getContents(pouch).size(), "tolerant of oversized stored contents");
        helper.assertValueEqual(9L, LensPouchItem.getContents(pouch).stream().filter(s -> s.is(ItemRegistry.LENS_OF_MENDING.get())).count(),
                "only nine slots kept");

        NonNullList<ItemStack> nine = NonNullList.withSize(LensPouchItem.SLOTS, ItemStack.EMPTY);
        for (int i = 0; i < LensPouchItem.SLOTS; i++) {
            nine.set(i, new ItemStack(ItemRegistry.LENS_OF_CLEAVING.get()));
        }
        LensPouchItem.setContents(pouch, nine);
        helper.assertValueEqual(9, LensPouchItem.getContents(pouch).stream().filter(ItemStack::isEmpty).count() == 0 ? 9 : 0, "nine lenses stored in one row");
        helper.succeed();
    }

    public static void pouchAutoSlip(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        Vec3 pos = player.position();

        // Default on: picked-up lens slips into the pouch and leaves the item entity.
        ItemStack pouch = new ItemStack(ItemRegistry.LENS_POUCH.get());
        helper.assertTrue(LensPouchItem.isAutoSlip(pouch), "Auto-Slip defaults on");
        player.getInventory().setItem(5, pouch);
        ItemEntity onEntity = new ItemEntity(level, pos.x, pos.y, pos.z, new ItemStack(ItemRegistry.LENS_OF_CLEAVING.get()));
        helper.assertTrue(LensPouchItem.tryAutoSlip(player, onEntity), "auto-slip on stores lens");
        helper.assertTrue(onEntity.isRemoved(), "slip-in consumes picked-up item");
        helper.assertValueEqual(1L, LensPouchItem.getContents(pouch).stream().filter(s -> s.is(ItemRegistry.LENS_OF_CLEAVING.get())).count(),
                "lens in pouch");

        // Off: lens stays in the world.
        ItemStack offPouch = new ItemStack(ItemRegistry.LENS_POUCH.get());
        LensPouchItem.setAutoSlip(offPouch, false);
        player.getInventory().setItem(5, offPouch);
        ItemEntity offEntity = new ItemEntity(level, pos.x, pos.y, pos.z, new ItemStack(ItemRegistry.LENS_OF_SEARING.get()));
        helper.assertFalse(LensPouchItem.tryAutoSlip(player, offEntity), "auto-slip off does not store");
        helper.assertFalse(offEntity.isRemoved(), "off leaves item entity");
        helper.assertTrue(LensPouchItem.getContents(offPouch).stream().allMatch(ItemStack::isEmpty), "off pouch stays empty");

        // Full: lens stays in the world.
        ItemStack fullPouch = new ItemStack(ItemRegistry.LENS_POUCH.get());
        NonNullList<ItemStack> full = NonNullList.withSize(LensPouchItem.SLOTS, ItemStack.EMPTY);
        for (int i = 0; i < LensPouchItem.SLOTS; i++) {
            full.set(i, new ItemStack(ItemRegistry.LENS_OF_MENDING.get()));
        }
        LensPouchItem.setContents(fullPouch, full);
        player.getInventory().setItem(5, fullPouch);
        ItemEntity fullEntity = new ItemEntity(level, pos.x, pos.y, pos.z, new ItemStack(ItemRegistry.LENS_OF_SEARING.get()));
        helper.assertFalse(LensPouchItem.tryAutoSlip(player, fullEntity), "full pouch rejects auto-slip");
        helper.assertFalse(fullEntity.isRemoved(), "full leaves item entity");

        // Open pouch menu: insert goes into the live menu and closing must not lose or duplicate it.
        ItemStack openPouch = new ItemStack(ItemRegistry.LENS_POUCH.get());
        player.getInventory().setItem(4, openPouch);
        LensPouchMenu menu = new LensPouchMenu(1, player.getInventory(), 4);
        player.containerMenu = menu;
        ItemEntity menuEntity = new ItemEntity(level, pos.x, pos.y, pos.z, new ItemStack(ItemRegistry.LENS_OF_SEARING.get()));
        helper.assertTrue(LensPouchItem.tryAutoSlip(player, menuEntity), "auto-slip with open menu");
        menu.removed(player);
        long stored = LensPouchItem.getContents(openPouch).stream().filter(s -> s.is(ItemRegistry.LENS_OF_SEARING.get())).count();
        helper.assertValueEqual(1L, stored, "open menu stored exactly one lens after close");
        player.containerMenu = player.inventoryMenu;
        helper.succeed();
    }

    public static void phialDupeProtection(GameTestHelper helper) {
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack stylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);

        // A failing store must not leave the light behind while the phial stays filled.
        ItemStack phial = ClayPhialItem.createFilled(gleamChain(), 100);
        ItemAccess failingAccess = new ItemAccess() {
            @Override
            public ItemResource getResource() {
                return ItemResource.of(phial);
            }

            @Override
            public int getAmount() {
                return 1;
            }

            @Override
            public int insert(ItemResource resource, int amount, TransactionContext transaction) {
                return 0;
            }

            @Override
            public int extract(ItemResource resource, int amount, TransactionContext transaction) {
                return 0;
            }
        };
        InteractionResult failed = CastingStylusRecharge.rechargeFromPhial(player, stylus, phial, failingAccess);
        helper.assertValueEqual(InteractionResult.FAIL, failed, "failed phial store returns FAIL");
        helper.assertValueEqual(0, CastingStylusData.solarLight(stylus), "failed store adds no light");
        helper.assertFalse(ClayPhialItem.isEmpty(phial), "failed store leaves phial filled");

        // Full tank: fails before emptying the phial and adds no light.
        CastingStylusData.setLight(stylus, StylusLightMode.SOLAR, 3000);
        ItemStack fullPhial = ClayPhialItem.createFilled(gleamChain(), 100);
        helper.assertTrue(clickPhialOntoStylus(player, stylus, fullPhial), "full tank phial click is handled");
        helper.assertValueEqual(3000, CastingStylusData.solarLight(stylus), "full tank light unchanged");
        helper.assertFalse(ClayPhialItem.isEmpty(fullPhial), "full tank keeps phial filled");
        helper.assertValueEqual(100, ClayPhialItem.getStored(fullPhial).ka(), "full tank keeps all phial Ka");
        helper.succeed();
    }

    public static void copperStylusUnaffected(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        helper.assertTrue(ItemRegistry.COPPER_STYLUS.get() instanceof StylusItem, "Copper Stylus is the mundane stylus");
        helper.assertFalse((Object) ItemRegistry.CASTING_STYLUS.get() instanceof StylusItem, "Casting Stylus is no longer a scribe stylus");

        // Copper stylus still selects an owned golem.
        ItemStack copper = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, copper);
        GolemEntity golem = new GolemEntity(EntityTypeRegistry.GOLEM.get(), level);
        Vec3 pos = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 2, 2)));
        golem.setPos(pos.x, pos.y, pos.z);
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));
        golem.setOwnerUUID(player.getUUID());
        level.addFreshEntity(golem);
        InteractionResult res = copper.getItem().interactLivingEntity(copper, player, golem, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(InteractionResult.SUCCESS, res, "copper stylus interacts with owned golem");
        helper.assertValueEqual(golem.getUUID(), copper.get(DataComponentRegistry.STYLUS_SELECTION.get()), "copper selected golem");

        // A filled phial is not emptied in the world any more, neither on its own nor while a stylus is held.
        ItemStack casting = CastingStylusData.createStarter();
        ItemStack phial = ClayPhialItem.createFilled(gleamChain(), 100);
        player.setItemInHand(InteractionHand.MAIN_HAND, casting);
        player.setItemInHand(InteractionHand.OFF_HAND, phial);
        player.setShiftKeyDown(true);
        InteractionResult stylusUse = casting.getItem().use(level, player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(InteractionResult.PASS, stylusUse, "stylus use does not recharge from the other hand");
        InteractionResult phialUse = phial.getItem().use(level, player, InteractionHand.OFF_HAND);
        helper.assertValueEqual(InteractionResult.PASS, phialUse, "phial use does nothing in the world");
        player.setShiftKeyDown(false);
        helper.assertFalse(ClayPhialItem.isEmpty(phial), "phial stays filled in the world");
        helper.assertValueEqual(0, CastingStylusData.solarLight(casting), "held stylus unchanged by in-world phial use");
        helper.succeed();
    }

    public static void cleavingSmeltAndSilk(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));

        BlockPos orePos = new BlockPos(4, 2, 2);
        helper.setBlock(orePos, Blocks.IRON_ORE.defaultBlockState());
        ItemStack tool = CleavingLens.createVirtualTool(level, StylusCollet.BRASS, false);
        CleavingLens.breakWithMode(level, player, helper.absolutePos(orePos), helper.getBlockState(orePos), StylusLightMode.SOLAR, tool);
        helper.assertValueEqual(1, countItem(player, Items.IRON_INGOT), "Solar Cleaving should auto-smelt iron ore directly into inventory");
        List<ItemEntity> oreDrops = level.getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(orePos)).inflate(1.5));
        helper.assertFalse(oreDrops.stream().anyMatch(e -> e.getItem().is(Items.IRON_INGOT)),
                "Solar Cleaving should not spawn smelted drops on the ground while inventory has room");

        // Overflow drops at the player, not at the mined block.
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        }
        BlockPos overflowPos = new BlockPos(8, 2, 2);
        helper.setBlock(overflowPos, Blocks.IRON_ORE.defaultBlockState());
        CleavingLens.breakWithMode(level, player, helper.absolutePos(overflowPos), helper.getBlockState(overflowPos), StylusLightMode.SOLAR, tool);
        List<ItemEntity> playerDrops = level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(2.5));
        helper.assertTrue(playerDrops.stream().anyMatch(e -> e.getItem().is(Items.IRON_INGOT)),
                "Solar Cleaving overflow should drop the smelted ingot at the player when the inventory is full");
        List<ItemEntity> blockDrops = level.getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(overflowPos)).inflate(1.5));
        helper.assertFalse(blockDrops.stream().anyMatch(e -> e.getItem().is(Items.IRON_INGOT)),
                "Solar Cleaving overflow should not drop at the mined block");

        // A tick without enough light fails with no drain and keeps the block (Lapis first tick costs 2 Ka).
        player.getInventory().clearContent();
        ServerPlayer poor = playerAt(helper, new BlockPos(2, 2, 6));
        ItemStack stylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.LAPIS, StylusHandle.PITCH);
        CastingStylusData.addLight(stylus, StylusLightMode.SOLAR, 1);
        helper.setBlock(new BlockPos(4, 1, 6), Blocks.STONE.defaultBlockState());
        BlockPos torchPos = helper.absolutePos(new BlockPos(4, 2, 6));
        level.setBlock(torchPos, Blocks.TORCH.defaultBlockState(), Block.UPDATE_ALL);
        face(poor, Vec3.atCenterOf(torchPos));
        for (int tick = 0; tick < 8; tick++) {
            LensCasting.onUseTick(poor, stylus, tick);
        }
        helper.assertTrue(level.getBlockState(torchPos).is(Blocks.TORCH),
                "Cleaving must not break the block when the tick light cost cannot be paid");
        helper.assertValueEqual(1, CastingStylusData.solarLight(stylus),
                "A failed channel tick must not drain the remaining light");
        LensCasting.stopChannel(poor);

        BlockPos stonePos = new BlockPos(6, 2, 2);
        helper.setBlock(stonePos, Blocks.STONE.defaultBlockState());
        ItemStack silkTool = CleavingLens.createVirtualTool(level, StylusCollet.BRASS, true);
        CleavingLens.breakWithMode(level, player, helper.absolutePos(stonePos), helper.getBlockState(stonePos), StylusLightMode.LUNAR, silkTool);
        helper.assertTrue(countItem(player, Items.STONE) >= 1, "Lunar Cleaving should Silk Touch stone directly into inventory");
        helper.succeed();
    }

    public static void searingLanceAndCrescent(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack stylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.addLight(stylus, StylusLightMode.SOLAR, 200);
        CastingStylusData.addLight(stylus, StylusLightMode.LUNAR, 200);

        Zombie target = helper.spawn(EntityType.ZOMBIE, new BlockPos(6, 2, 2));
        float initialHp = target.getHealth();
        face(player, target.position().add(0, 1.0, 0));

        InteractionResult lanceRes = SearingLens.castSolarLance(player, stylus, level);
        helper.assertValueEqual(InteractionResult.SUCCESS, lanceRes, "solar lance cast");
        helper.assertTrue(target.getHealth() < initialHp, "Solar Lance should damage target");
        helper.assertTrue(target.getRemainingFireTicks() > 0, "Solar Lance should ignite target");

        CastingStylusItem.clearCooldown(player, stylus);
        InteractionResult crescentRes = SearingLens.castLunarCrescent(player, stylus, level);
        helper.assertValueEqual(InteractionResult.SUCCESS, crescentRes, "lunar crescent cast");
        List<LunarCrescentProjectile> projectiles = level.getEntitiesOfClass(LunarCrescentProjectile.class,
                new AABB(helper.absolutePos(new BlockPos(2, 2, 2))).inflate(10));
        helper.assertTrue(!projectiles.isEmpty(), "Lunar Crescent projectile should spawn");
        helper.succeed();
    }

    public static void passageBlink(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 2));
        ItemStack stylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.addLight(stylus, StylusLightMode.SOLAR, 500);
        CastingStylusData.addLight(stylus, StylusLightMode.LUNAR, 500);

        // Solar Passage (Anchor Step) fails without a Travel Anchor and charges no light.
        CastingStylusData.setActiveMode(stylus, StylusLightMode.SOLAR);
        helper.assertValueEqual(InteractionResult.FAIL, PassageLens.useInAir(player, stylus), "passage solar without anchor fails");
        helper.assertValueEqual(500, CastingStylusData.solarLight(stylus), "passage solar without anchor costs no light");

        CastingStylusData.setActiveMode(stylus, StylusLightMode.LUNAR);
        Vec3 before = player.position();
        player.setYRot(-90.0F);
        player.setXRot(0.0F);
        InteractionResult blinkRes = PassageLens.moonStep(player, stylus, level);
        helper.assertValueEqual(InteractionResult.SUCCESS, blinkRes, "moon-step blink");
        helper.assertTrue(player.position().distanceTo(before) > 1.0, "Moon-Step should move player forward");
        helper.succeed();
    }

    public static void wardingFlareAndSeal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(3, 2, 3));
        ItemStack stylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.addLight(stylus, StylusLightMode.SOLAR, 500);
        CastingStylusData.addLight(stylus, StylusLightMode.LUNAR, 500);

        Zombie mob = helper.spawn(EntityType.ZOMBIE, new BlockPos(5, 2, 3));
        WardingLens.blindingFlare(player, stylus, level);
        helper.assertTrue(mob.hasEffect(MobEffects.BLINDNESS), "Blinding Flare should apply Blindness");
        helper.assertTrue(mob.hasEffect(MobEffects.SLOWNESS), "Blinding Flare should apply brief stun");

        BlockPos wall = helper.absolutePos(new BlockPos(2, 2, 2));
        helper.setBlock(new BlockPos(2, 2, 2), Blocks.STONE.defaultBlockState());
        CastingStylusItem.clearCooldown(player, stylus);
        WardingLens.toggleSeal(player, stylus, level, wall);
        WardedBlocksData warded = WardedBlocksData.of(level);
        helper.assertTrue(warded.isWarded(wall), "Seal of Ma'at should ward block");

        ServerPlayer intruder = playerAt(helper, new BlockPos(2, 2, 3));
        helper.assertTrue(warded.isWarded(wall), "Ward remains for every player");
        helper.assertValueEqual(player.getUUID(), warded.ownerOf(wall).orElse(null), "Ward remembers its owner");
        helper.assertFalse(warded.ownerOf(intruder.blockPosition()).isPresent(), "Unwarded block has no owner");
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);

        CastingStylusItem.clearCooldown(player, stylus);
        WardingLens.toggleSeal(player, stylus, level, wall);
        helper.assertFalse(warded.isWarded(wall), "Casting Seal of Ma'at again should unseal block");
        helper.succeed();
    }

    public static void mendingVitalAndWithering(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack stylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.addLight(stylus, StylusLightMode.SOLAR, 500);
        CastingStylusData.addLight(stylus, StylusLightMode.LUNAR, 500);

        // Solar Vital Ray on self while sneaking
        player.setHealth(10.0F);
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 0));
        player.setShiftKeyDown(true);
        MendingLens.pulseVitalRay(player, stylus, level);
        helper.assertTrue(player.getHealth() > 10.0F, "Vital Ray should heal caster");
        helper.assertFalse(player.hasEffect(MobEffects.POISON), "Vital Ray should clear harmful effect");

        // Lunar Withering Ray on undead (bonus damage)
        player.setShiftKeyDown(false);
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(5, 2, 2));
        float zHp = zombie.getHealth();
        face(player, zombie.position().add(0, 1.0, 0));
        MendingLens.pulseWitheringRay(player, stylus, level);
        helper.assertTrue(zombie.getHealth() <= zHp - 3.9F, "Withering Ray should deal bonus damage to undead");
        helper.assertTrue(zombie.hasEffect(MobEffects.GLOWING), "Withering Ray should apply brief Glowing");

        // Lunar Withering Ray on living mob (drains to heal caster)
        zombie.discard();
        LivingEntity cow = helper.spawn(EntityType.COW, new BlockPos(5, 2, 2));
        player.setHealth(10.0F);
        float cHp = cow.getHealth();
        face(player, cow.position().add(0, 0.7, 0));
        MendingLens.pulseWitheringRay(player, stylus, level);
        helper.assertTrue(cow.getHealth() < cHp, "Withering Ray should damage living mob");
        helper.assertTrue(player.getHealth() > 10.0F, "Withering Ray should heal caster when draining living mob");
        helper.assertTrue(cow.hasEffect(MobEffects.GLOWING), "Withering Ray should apply brief Glowing to living mobs");
        helper.succeed();
    }

    public static void lensOrderAndImbuingRecipes(GameTestHelper helper) {
        StylusLensKind[] expected = {
                StylusLensKind.CLEAVING, StylusLensKind.SEARING, StylusLensKind.ILLUMINATION,
                StylusLensKind.VERDURE, StylusLensKind.PASSAGE, StylusLensKind.WARDING, StylusLensKind.MENDING
        };
        StylusLensKind[] actual = StylusLensKind.values();
        helper.assertValueEqual(expected.length, actual.length, "Stylus lens kind count");
        for (int i = 0; i < expected.length; i++) {
            helper.assertValueEqual(expected[i], actual[i], "Stylus lens kind order at " + i);
        }
        RecipeManager manager = helper.getLevel().getServer().getRecipeManager();
        helper.assertTrue(manager.byKey(ResourceKey.create(Registries.RECIPE,
                PrincipiaMagica.loc("imbuing/lens_of_illumination"))).isPresent(), "Illumination lens recipe must exist");
        helper.assertTrue(manager.byKey(ResourceKey.create(Registries.RECIPE,
                PrincipiaMagica.loc("imbuing/lens_of_verdure"))).isPresent(), "Verdure lens recipe must exist");
        helper.assertTrue(manager.byKey(ResourceKey.create(Registries.RECIPE,
                PrincipiaMagica.loc("imbuing/lens_of_cleaving"))).isPresent(), "Cleaving lens recipe must remain");
        helper.assertTrue(manager.byKey(ResourceKey.create(Registries.RECIPE,
                PrincipiaMagica.loc("imbuing/lens_of_searing"))).isPresent(), "Searing lens recipe must remain");
        helper.succeed();
    }

    public static void illuminationSunMote(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack stylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.setActiveLens(stylus, StylusLensKind.ILLUMINATION);
        CastingStylusData.setActiveMode(stylus, StylusLightMode.SOLAR);
        CastingStylusData.addLight(stylus, StylusLightMode.SOLAR, 300);
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);

        BlockPos stoneRel = new BlockPos(4, 2, 2);
        helper.setBlock(stoneRel, Blocks.STONE.defaultBlockState());
        BlockPos faceMoteRel = new BlockPos(4, 3, 2);
        UseOnContext context = new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(stoneRel)), Direction.UP, helper.absolutePos(stoneRel), false));
        InteractionResult faceResult = CastingStylusActions.useOn(player, stylus, context);
        helper.assertValueEqual(InteractionResult.SUCCESS, faceResult, "Sun-Mote face placement result");
        BlockPos faceMoteAbs = helper.absolutePos(faceMoteRel);
        BlockState moteState = level.getBlockState(faceMoteAbs);
        helper.assertTrue(moteState.is(BlockRegistry.SUN_MOTE.get()), "Sun-Mote should be placed on the targeted face");
        helper.assertValueEqual(15, moteState.getLightEmission(), "Sun-Mote light level");
        helper.assertTrue(moteState.getCollisionShape(level, faceMoteAbs).isEmpty(), "Sun-Mote must be collisionless");
        helper.assertTrue(level.getBlockEntity(faceMoteAbs) instanceof SunMoteBlockEntity, "Sun-Mote must have its anchor block entity");
        helper.assertFalse(moteState.canBeReplaced(), "Sun-Mote must not be replaceable");
        helper.assertFalse(moteState.is(BlockTags.REPLACEABLE), "Sun-Mote must not be in the replaceable block tag");
        helper.assertTrue(Block.getDrops(moteState, level, faceMoteAbs, null).isEmpty(), "Sun-Mote must drop nothing");
        helper.assertFalse(moteState.shouldSpawnTerrainParticles(), "Sun-Mote must spawn no vanilla terrain particles");
        helper.assertValueEqual(300 - IlluminationLens.MOTE_BASE_COST, CastingStylusData.solarLight(stylus), "Sun-Mote solar cost");
        double outlineSize = moteState.getShape(level, faceMoteAbs).bounds().getXsize();
        helper.assertTrue(outlineSize > 0.0 && outlineSize <= 0.6, "Sun-Mote selection outline must be small, was " + outlineSize);

        // Water next to the mote neither washes it away nor dims it; flowing water waterlogs the mote cell instead.
        BlockPos waterNeighbour = helper.absolutePos(new BlockPos(3, 3, 2));
        helper.setBlock(new BlockPos(3, 3, 2), Blocks.WATER.defaultBlockState());
        helper.assertTrue(level.getBlockState(faceMoteAbs).is(BlockRegistry.SUN_MOTE.get()),
                "Water next to the Sun-Mote must not wash it away");
        helper.assertValueEqual(15, level.getBlockState(faceMoteAbs).getLightEmission(), "Sun-Mote light next to water");
        BlockState beforeLiquid = level.getBlockState(faceMoteAbs);
        helper.assertTrue(((SunMoteBlock) beforeLiquid.getBlock()).placeLiquid(level, faceMoteAbs, beforeLiquid,
                        Fluids.WATER.getSource(false)),
                "Flowing water must waterlog the Sun-Mote instead of replacing it");
        BlockState waterlogged = level.getBlockState(faceMoteAbs);
        helper.assertTrue(waterlogged.is(BlockRegistry.SUN_MOTE.get()) && waterlogged.getValue(SunMoteBlock.WATERLOGGED),
                "Sun-Mote must survive as a waterlogged block");
        helper.assertValueEqual(15, waterlogged.getLightEmission(), "Waterlogged Sun-Mote light level");
        helper.assertTrue(level.getBlockEntity(faceMoteAbs) instanceof SunMoteBlockEntity,
                "Waterlogging must keep the Sun-Mote block entity");
        level.setBlock(waterNeighbour, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);

        // A single left-click breaks the mote in survival (instantly) and in creative.
        BlockPos survivalMoteRel = new BlockPos(4, 3, 4);
        BlockPos survivalMoteAbs = helper.absolutePos(survivalMoteRel);
        level.setBlock(survivalMoteAbs, BlockRegistry.SUN_MOTE.get().defaultBlockState(), Block.UPDATE_ALL);
        movePlayerTo(helper, player, new BlockPos(4, 2, 4));
        player.gameMode.handleBlockBreakAction(survivalMoteAbs, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
                Direction.UP, level.getMaxY(), 0);
        helper.assertTrue(level.getBlockState(survivalMoteAbs).isAir(), "One survival left-click must remove the Sun-Mote");
        helper.assertFalse(level.getBlockEntity(survivalMoteAbs) instanceof SunMoteBlockEntity,
                "Broken Sun-Mote must remove its block entity");

        BlockPos creativeMoteRel = new BlockPos(4, 3, 6);
        BlockPos creativeMoteAbs = helper.absolutePos(creativeMoteRel);
        level.setBlock(creativeMoteAbs, BlockRegistry.SUN_MOTE.get().defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(level.getBlockState(creativeMoteAbs).is(BlockRegistry.SUN_MOTE.get()), "Second Sun-Mote placed");
        ServerPlayer creative = MockPlayers.serverPlayer(helper, GameType.CREATIVE);
        creative.getAbilities().instabuild = true;
        movePlayerTo(helper, creative, new BlockPos(4, 2, 6));
        creative.gameMode.handleBlockBreakAction(creativeMoteAbs, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
                Direction.UP, level.getMaxY(), 0);
        helper.assertTrue(level.getBlockState(creativeMoteAbs).isAir(), "One creative left-click must remove the Sun-Mote");

        // Shift+Right-Click in air (dispatcher) places a mote mid-air about 4 blocks ahead.
        CastingStylusItem.clearCooldown(player, stylus);
        player.setShiftKeyDown(true);
        movePlayerTo(helper, player, new BlockPos(2, 2, 6));
        Vec3 eye = player.getEyePosition();
        face(player, eye.add(4.0, 0.0, 0.0));
        Vec3 midAirTarget = player.getEyePosition().add(player.getLookAngle().scale(IlluminationLens.sunMoteRange(StylusCollet.BRASS)));
        BlockPos expectedMidAir = BlockPos.containing(midAirTarget);
        InteractionResult midAirResult = CastingStylusActions.use(player, stylus, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(InteractionResult.SUCCESS, midAirResult, "Shift Sun-Mote mid-air cast result");
        helper.assertTrue(level.getBlockState(expectedMidAir).is(BlockRegistry.SUN_MOTE.get()),
                "Shift+Right-Click should place a Sun-Mote in mid-air ahead of the caster at " + expectedMidAir);

        // Mid-air placement stops in front of an obstruction.
        CastingStylusItem.clearCooldown(player, stylus);
        movePlayerTo(helper, player, new BlockPos(2, 2, 10));
        face(player, player.getEyePosition().add(4.0, 0.0, 0.0));
        BlockPos obstructionRel = new BlockPos(4, 3, 10);
        helper.setBlock(obstructionRel, Blocks.STONE.defaultBlockState());
        BlockPos inFrontRel = new BlockPos(3, 3, 10);
        InteractionResult obstructedResult = CastingStylusActions.use(player, stylus, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(InteractionResult.SUCCESS, obstructedResult, "Obstructed mid-air Sun-Mote cast result");
        helper.assertTrue(level.getBlockState(helper.absolutePos(obstructionRel)).is(Blocks.STONE), "Obstruction must stay intact");
        helper.assertTrue(level.getBlockState(helper.absolutePos(inFrontRel)).is(BlockRegistry.SUN_MOTE.get()),
                "Mid-air Sun-Mote should be placed in front of the obstruction");
        player.setShiftKeyDown(false);

        // mayBuild is respected: a player who may not build cannot place a mote and is not charged.
        ServerPlayer noBuild = playerAt(helper, new BlockPos(2, 2, 14));
        ItemStack noBuildStylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.setActiveLens(noBuildStylus, StylusLensKind.ILLUMINATION);
        CastingStylusData.addLight(noBuildStylus, StylusLightMode.SOLAR, 100);
        noBuild.getAbilities().mayBuild = false;
        BlockPos blockedRel = new BlockPos(4, 2, 14);
        helper.setBlock(blockedRel, Blocks.STONE.defaultBlockState());
        UseOnContext blockedContext = new UseOnContext(noBuild, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(blockedRel)), Direction.UP, helper.absolutePos(blockedRel), false));
        InteractionResult blockedResult = CastingStylusActions.useOn(noBuild, noBuildStylus, blockedContext);
        helper.assertValueEqual(InteractionResult.FAIL, blockedResult, "Sun-Mote placement without mayBuild fails");
        helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(4, 3, 14))).isAir(),
                "No Sun-Mote may be placed without mayBuild");
        helper.assertValueEqual(100, CastingStylusData.solarLight(noBuildStylus), "No light is charged when placement is denied");
        helper.succeed();
    }

    public static void illuminationRevealPulse(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        BlockPos centre = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos oreRel = new BlockPos(4, 2, 2);
        BlockPos chestRel = new BlockPos(5, 2, 2);
        BlockPos suspiciousRel = new BlockPos(6, 2, 2);
        BlockPos stoneRel = new BlockPos(7, 2, 2);
        helper.setBlock(oreRel, Blocks.IRON_ORE.defaultBlockState());
        helper.setBlock(chestRel, Blocks.CHEST.defaultBlockState());
        helper.setBlock(suspiciousRel, Blocks.SUSPICIOUS_SAND.defaultBlockState());
        helper.setBlock(stoneRel, Blocks.STONE.defaultBlockState());

        SightPulse.Result result = SightPulse.find(level, centre, 8, IlluminationLens.PULSE_SCAN_BUDGET, IlluminationLens.PULSE_MAX_TARGETS);
        helper.assertTrue(result.hits().stream().anyMatch(hit -> hit.pos().equals(helper.absolutePos(oreRel)) && hit.category() == SightPulse.Category.ORE),
                "Revealing Pulse scan should highlight ores");
        helper.assertTrue(result.hits().stream().anyMatch(hit -> hit.pos().equals(helper.absolutePos(chestRel)) && hit.category() == SightPulse.Category.CONTAINER),
                "Revealing Pulse scan should highlight containers");
        helper.assertTrue(result.hits().stream().anyMatch(hit -> hit.pos().equals(helper.absolutePos(suspiciousRel)) && hit.category() == SightPulse.Category.SUSPICIOUS),
                "Revealing Pulse scan should highlight suspicious blocks");
        helper.assertFalse(result.hits().stream().anyMatch(hit -> hit.pos().equals(helper.absolutePos(stoneRel))),
                "Revealing Pulse must not highlight plain stone");

        SightPulse.Result budgeted = SightPulse.find(level, centre, 8, 3, IlluminationLens.PULSE_MAX_TARGETS);
        helper.assertTrue(budgeted.visited() <= 3, "Revealing Pulse scan must respect its budget");
        helper.assertTrue(budgeted.truncated(), "A tiny scan budget should truncate the scan");
        SightPulse.Result capped = SightPulse.find(level, centre, 8, IlluminationLens.PULSE_SCAN_BUDGET, 1);
        helper.assertTrue(capped.hits().size() <= 1, "Revealing Pulse scan must cap its result count");

        helper.assertValueEqual(8, IlluminationLens.revealRadius(StylusCollet.BRASS), "Brass reveal radius");
        helper.assertValueEqual(10, IlluminationLens.revealRadius(StylusCollet.GLAZED), "Glazed reveal radius");
        helper.assertValueEqual(12, IlluminationLens.revealRadius(StylusCollet.LAPIS), "Lapis reveal radius");
        helper.assertValueEqual(100, IlluminationLens.revealDuration(StylusCollet.BRASS), "Brass reveal duration");
        helper.assertValueEqual(125, IlluminationLens.revealDuration(StylusCollet.GLAZED), "Glazed reveal duration");
        helper.assertValueEqual(150, IlluminationLens.revealDuration(StylusCollet.LAPIS), "Lapis reveal duration");

        ItemStack stylus = CastingStylusData.create(StylusShaft.MOON_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.setActiveLens(stylus, StylusLensKind.ILLUMINATION);
        CastingStylusData.setActiveMode(stylus, StylusLightMode.LUNAR);
        CastingStylusData.addLight(stylus, StylusLightMode.LUNAR, 500);
        InteractionResult cast = IlluminationLens.castRevealingPulse(player, stylus, level);
        helper.assertValueEqual(InteractionResult.SUCCESS, cast, "Revealing Pulse cast result");
        helper.assertValueEqual(500 - IlluminationLens.PULSE_BASE_COST, CastingStylusData.lunarLight(stylus), "Revealing Pulse lunar cost");
        helper.assertFalse(player.hasEffect(MobEffectRegistry.SIGHT), "Revealing Pulse must not grant the Sight effect");
        helper.succeed();
    }

    public static void verdureSunBloom(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack stylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.setActiveLens(stylus, StylusLensKind.VERDURE);
        CastingStylusData.setActiveMode(stylus, StylusLightMode.SOLAR);
        CastingStylusData.addLight(stylus, StylusLightMode.SOLAR, 300);

        // Nothing can grow: no light is charged.
        BlockPos emptyCentre = helper.absolutePos(new BlockPos(12, 2, 12));
        InteractionResult emptyResult = VerdureLens.castSunBloom(player, stylus, level, emptyCentre);
        helper.assertValueEqual(InteractionResult.FAIL, emptyResult, "Sun-Bloom with nothing to grow fails");
        helper.assertValueEqual(300, CastingStylusData.solarLight(stylus), "Sun-Bloom with nothing to grow costs no light");
        helper.assertValueEqual(1, VerdureLens.bloomRadius(StylusCollet.BRASS), "Brass bloom radius");
        helper.assertValueEqual(2, VerdureLens.bloomRadius(StylusCollet.GLAZED), "Glazed bloom radius");
        helper.assertValueEqual(3, VerdureLens.bloomRadius(StylusCollet.LAPIS), "Lapis bloom radius");

        BlockPos farmlandCentreRel = new BlockPos(4, 2, 2);
        for (BlockPos soil : new BlockPos[]{farmlandCentreRel, farmlandCentreRel.east(), farmlandCentreRel.west()}) {
            helper.setBlock(soil, BlockRegistry.BLACK_EARTH_FARMLAND.get().defaultBlockState());
            helper.setBlock(soil.above(), Blocks.WHEAT.defaultBlockState());
        }
        InteractionResult result = VerdureLens.castSunBloom(player, stylus, level, helper.absolutePos(farmlandCentreRel));
        helper.assertValueEqual(InteractionResult.SUCCESS, result, "Sun-Bloom should cast successfully on crops");
        BlockState centreCrop = level.getBlockState(helper.absolutePos(farmlandCentreRel.above()));
        helper.assertTrue(centreCrop.is(Blocks.WHEAT) && centreCrop.getValue(CropBlock.AGE) > 0,
                "Sun-Bloom should grow the crop on Black Earth Farmland");
        BlockState eastCrop = level.getBlockState(helper.absolutePos(farmlandCentreRel.east().above()));
        helper.assertTrue(eastCrop.is(Blocks.WHEAT) && eastCrop.getValue(CropBlock.AGE) > 0,
                "Sun-Bloom should grow the 3x3 area around the target");
        helper.assertValueEqual(300 - VerdureLens.BLOOM_BASE_COST, CastingStylusData.solarLight(stylus), "Sun-Bloom solar cost");
        helper.succeed();
    }

    public static void verdureReapingArc(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack stylus = CastingStylusData.create(StylusShaft.MOON_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.setActiveLens(stylus, StylusLensKind.VERDURE);
        CastingStylusData.setActiveMode(stylus, StylusLightMode.LUNAR);
        CastingStylusData.addLight(stylus, StylusLightMode.LUNAR, 300);

        BlockPos emptyCentre = helper.absolutePos(new BlockPos(12, 2, 12));
        InteractionResult emptyResult = VerdureLens.castReapingArc(player, stylus, level, emptyCentre);
        helper.assertValueEqual(InteractionResult.FAIL, emptyResult, "Reaping Arc with no ripe crops fails");
        helper.assertValueEqual(300, CastingStylusData.lunarLight(stylus), "Reaping Arc with no crops costs no light");

        BlockPos farmRel = new BlockPos(4, 2, 2);
        helper.setBlock(farmRel, BlockRegistry.BLACK_EARTH_FARMLAND.get().defaultBlockState());
        helper.setBlock(farmRel.above(), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE));
        BlockPos wardedFarmRel = new BlockPos(5, 2, 2);
        helper.setBlock(wardedFarmRel, BlockRegistry.BLACK_EARTH_FARMLAND.get().defaultBlockState());
        helper.setBlock(wardedFarmRel.above(), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE));
        WardedBlocksData.of(level).ward(level, helper.absolutePos(wardedFarmRel.above()), UUID.randomUUID());
        player.getInventory().add(new ItemStack(Items.WHEAT_SEEDS, 2));

        InteractionResult result = VerdureLens.castReapingArc(player, stylus, level, helper.absolutePos(farmRel));
        helper.assertValueEqual(InteractionResult.SUCCESS, result, "Reaping Arc should cast on mature crops");
        BlockState replanted = level.getBlockState(helper.absolutePos(farmRel.above()));
        helper.assertTrue(replanted.is(Blocks.WHEAT) && replanted.getValue(CropBlock.AGE) == 0,
                "Reaping Arc should replant the harvested crop");
        BlockState protectedCrop = level.getBlockState(helper.absolutePos(wardedFarmRel.above()));
        helper.assertTrue(protectedCrop.is(Blocks.WHEAT) && protectedCrop.getValue(CropBlock.AGE) == CropBlock.MAX_AGE,
                "Reaping Arc must respect warded protection");
        helper.assertTrue(countItem(player, Items.WHEAT) >= 1, "Reaping Arc drops should go into the inventory");
        helper.assertTrue(countItem(player, Items.WHEAT_SEEDS) >= 1, "Reaping Arc replanting should consume a seed from drops or inventory");
        helper.assertValueEqual(300 - VerdureLens.REAP_BASE_COST, CastingStylusData.lunarLight(stylus), "Reaping Arc lunar cost");
        helper.succeed();
    }

    public static void wardSyncScope(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        WardedBlocksData data = WardedBlocksData.of(level);
        BlockPos near = helper.absolutePos(new BlockPos(3, 2, 2));
        ChunkPos chunk = ChunkPos.containing(near);
        BlockPos other = near.getX() <= chunk.getMinBlockX() ? near.east() : near.west();
        helper.setBlock(new BlockPos(3, 2, 2), Blocks.STONE.defaultBlockState());
        level.setBlock(other, Blocks.STONE.defaultBlockState(), 3);
        data.ward(level, near, player.getUUID());
        data.ward(level, other, player.getUUID());

        helper.assertTrue(data.entriesInChunk(chunk).stream().anyMatch(entry -> entry.pos().equals(near)
                && entry.owner().equals(player.getUUID())), "Chunk index holds the ward near the player");
        helper.assertTrue(data.entriesInChunk(chunk).stream().anyMatch(entry -> entry.pos().equals(other)),
                "Chunk index holds all wards of that chunk");
        helper.assertTrue(data.entriesInChunk(chunk).stream().allMatch(entry -> ChunkPos.containing(entry.pos()).equals(chunk)),
                "Chunk index only contains positions of its chunk");
        data.unward(level, near);
        helper.assertTrue(data.entriesInChunk(chunk).stream().noneMatch(entry -> entry.pos().equals(near)),
                "Removing a ward updates its chunk");
        helper.assertTrue(data.isWarded(other), "Removing a ward leaves other positions untouched");
        data.unward(level, other);
        helper.assertTrue(data.entriesInChunk(chunk).isEmpty(), "Chunk index drops empty chunks");

        // Snapshot and delta payloads round-trip compactly through their stream codec.
        List<BlockPos> snapshotPositions = List.of(near, other);
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        MessageSyncWardedBlocks.STREAM_CODEC.encode(buf, MessageSyncWardedBlocks.snapshot(chunk, snapshotPositions));
        MessageSyncWardedBlocks decoded = MessageSyncWardedBlocks.STREAM_CODEC.decode(buf);
        helper.assertTrue(decoded.snapshot(), "Snapshot flag survives encoding");
        helper.assertValueEqual(chunk, decoded.chunk(), "Snapshot chunk survives encoding");
        helper.assertValueEqual(snapshotPositions, decoded.added(), "Snapshot positions survive encoding");
        helper.assertTrue(decoded.removed().isEmpty(), "Snapshot has no removals");

        MessageSyncWardedBlocks.STREAM_CODEC.encode(buf, MessageSyncWardedBlocks.delta(chunk, List.of(near), List.of(other)));
        MessageSyncWardedBlocks delta = MessageSyncWardedBlocks.STREAM_CODEC.decode(buf);
        buf.release();
        helper.assertFalse(delta.snapshot(), "Delta flag survives encoding");
        helper.assertValueEqual(List.of(near), delta.added(), "Delta additions survive encoding");
        helper.assertValueEqual(List.of(other), delta.removed(), "Delta removals survive encoding");
        helper.succeed();
    }

    public static void mendingTargetsAndSelfHeal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack stylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.setActiveLens(stylus, StylusLensKind.MENDING);
        CastingStylusData.setActiveMode(stylus, StylusLightMode.SOLAR);
        CastingStylusData.addLight(stylus, StylusLightMode.SOLAR, 500);

        GolemEntity golem = new GolemEntity(EntityTypeRegistry.GOLEM.get(), level);
        Vec3 golemPos = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(5, 2, 2)));
        golem.setPos(golemPos.x, golemPos.y, golemPos.z);
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));
        golem.setOwnerUUID(player.getUUID());
        golem.setHealth(4.0F);
        golem.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 0));
        golem.setRemainingFireTicks(100);
        level.addFreshEntity(golem);
        face(player, golem.position().add(0, golem.getBbHeight() * 0.5, 0));
        helper.assertTrue(MendingLens.pulseVitalRay(player, stylus, level), "Vital Ray should heal an owned golem");
        helper.assertTrue(golem.getHealth() > 4.0F, "Vital Ray should heal the golem");
        helper.assertFalse(golem.hasEffect(MobEffects.WEAKNESS), "Vital Ray should clear the golem's harmful effect");
        helper.assertTrue(golem.getRemainingFireTicks() <= 0, "Vital Ray should extinguish the golem");
        golem.discard();

        GolemEntity foreignGolem = new GolemEntity(EntityTypeRegistry.GOLEM.get(), level);
        foreignGolem.setPos(golemPos.x, golemPos.y, golemPos.z);
        foreignGolem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));
        foreignGolem.setOwnerUUID(UUID.randomUUID());
        level.addFreshEntity(foreignGolem);
        helper.assertFalse(MendingLens.canHelp(player, foreignGolem), "Vital Ray should not help another caster's golem");
        foreignGolem.discard();

        var wolf = helper.spawn(EntityType.WOLF, new BlockPos(5, 2, 3));
        wolf.tame(player);
        wolf.setHealth(2.0F);
        wolf.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 0));
        wolf.setRemainingFireTicks(100);
        face(player, wolf.position().add(0, 0.4, 0));
        helper.assertTrue(MendingLens.pulseVitalRay(player, stylus, level), "Vital Ray should heal a tamed pet");
        helper.assertTrue(wolf.getHealth() > 2.0F, "Vital Ray should heal the tamed pet");
        helper.assertFalse(wolf.hasEffect(MobEffects.WEAKNESS), "Vital Ray should clear the pet's harmful effect");
        helper.assertTrue(wolf.getRemainingFireTicks() <= 0, "Vital Ray should extinguish the pet");
        wolf.discard();

        var villager = helper.spawn(EntityType.VILLAGER, new BlockPos(5, 2, 4));
        villager.setHealth(4.0F);
        villager.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 0));
        villager.setRemainingFireTicks(100);
        face(player, villager.position().add(0, villager.getBbHeight() * 0.5, 0));
        helper.assertTrue(MendingLens.pulseVitalRay(player, stylus, level), "Vital Ray should heal a villager");
        helper.assertTrue(villager.getHealth() > 4.0F, "Vital Ray should heal the villager");
        helper.assertFalse(villager.hasEffect(MobEffects.WEAKNESS), "Vital Ray should clear the villager's harmful effect");
        helper.assertTrue(villager.getRemainingFireTicks() <= 0, "Vital Ray should extinguish the villager");
        villager.discard();

        // Shift+Right-Click self-heal through the contextual dispatcher.
        player.setHealth(8.0F);
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 0));
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 0));
        player.setRemainingFireTicks(100);
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        player.setShiftKeyDown(true);
        int before = CastingStylusData.solarLight(stylus);
        InteractionResult selfResult = CastingStylusActions.use(player, stylus, InteractionHand.MAIN_HAND);
        player.setShiftKeyDown(false);
        helper.assertValueEqual(InteractionResult.SUCCESS, selfResult, "Shift+Right-Click self-heal result");
        helper.assertTrue(player.getHealth() > 8.0F, "Self-heal should heal the caster");
        helper.assertFalse(player.hasEffect(MobEffects.POISON), "Self-heal should clear Poison");
        helper.assertFalse(player.hasEffect(MobEffects.WEAKNESS), "Self-heal should clear Weakness");
        helper.assertTrue(player.getRemainingFireTicks() <= 0, "Self-heal should extinguish the caster");
        helper.assertTrue(CastingStylusData.solarLight(stylus) < before, "Self-heal should consume Solar light");
        helper.succeed();
    }

    public static void cleavingProtectionAndSpecialDrops(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack tool = CleavingLens.createVirtualTool(level, StylusCollet.BRASS, false);

        // Container contents and special block entity drops are routed into the inventory without loss or duplicates.
        BlockPos chestRel = new BlockPos(5, 2, 2);
        helper.setBlock(chestRel, Blocks.CHEST.defaultBlockState());
        BlockPos chestAbs = helper.absolutePos(chestRel);
        ChestBlockEntity chest = helper.getBlockEntity(chestRel, ChestBlockEntity.class);
        helper.assertTrue(chest != null, "Chest block entity must exist");
        chest.setItem(0, new ItemStack(Items.DIAMOND, 3));
        helper.assertTrue(CleavingLens.breakWithMode(level, player, chestAbs, level.getBlockState(chestAbs),
                StylusLightMode.LUNAR, tool), "Cleaving should break the chest");
        helper.assertTrue(level.getBlockState(chestAbs).isAir(), "Chest must be gone");
        helper.assertValueEqual(1, countItem(player, Items.CHEST), "Chest item routed to inventory");
        helper.assertValueEqual(3, countItem(player, Items.DIAMOND), "Chest contents routed to inventory");
        helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(chestAbs).inflate(2.0)).isEmpty(),
                "No chest drops may remain on the ground");

        BlockPos lampRel = new BlockPos(6, 2, 2);
        helper.setBlock(lampRel, BlockRegistry.SUNFIRE_LAMP.get().defaultBlockState());
        BlockPos lampAbs = helper.absolutePos(lampRel);
        SunfireLampBlockEntity lamp = helper.getBlockEntity(lampRel, SunfireLampBlockEntity.class);
        helper.assertTrue(lamp != null, "Lamp block entity must exist");
        lamp.libationTank().set(Libation.ofVolume(gleamChain(), 12));
        helper.assertTrue(CleavingLens.breakWithMode(level, player, lampAbs, level.getBlockState(lampAbs),
                StylusLightMode.LUNAR, tool), "Cleaving should break the lamp");
        ItemStack lampDrop = null;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(ItemRegistry.SUNFIRE_LAMP.get())) {
                lampDrop = stack;
                break;
            }
        }
        helper.assertTrue(lampDrop != null, "Lamp item routed to inventory");
        Libation stored = lampDrop.get(DataComponentRegistry.STORED_LIBATION.get());
        helper.assertTrue(stored != null && stored.ka() == 12, "Lamp special drop keeps its stored libation");

        // Permission checks: mayBuild, adventure mode, and a cancelled BreakBlockEvent stop the break.
        BlockPos guardedRel = new BlockPos(7, 2, 2);
        helper.setBlock(guardedRel, Blocks.STONE.defaultBlockState());
        BlockPos guardedAbs = helper.absolutePos(guardedRel);
        player.getAbilities().mayBuild = false;
        helper.assertFalse(CleavingLens.breakWithMode(level, player, guardedAbs, level.getBlockState(guardedAbs),
                StylusLightMode.LUNAR, tool), "Cleaving must respect mayBuild");
        helper.assertTrue(level.getBlockState(guardedAbs).is(Blocks.STONE), "Block remains without mayBuild");
        player.getAbilities().mayBuild = true;
        player.gameMode.changeGameModeForPlayer(GameType.ADVENTURE);
        player.getAbilities().mayBuild = false;
        helper.assertFalse(CleavingLens.breakWithMode(level, player, guardedAbs, level.getBlockState(guardedAbs),
                StylusLightMode.LUNAR, tool), "Cleaving must respect adventure mode");
        helper.assertTrue(level.getBlockState(guardedAbs).is(Blocks.STONE), "Block remains in adventure mode");
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        player.getAbilities().mayBuild = true;
        Object cancelListener = new Object() {
            @SubscribeEvent
            public void onBreak(BreakBlockEvent event) {
                if (event.getPos().equals(guardedAbs)) {
                    event.setCanceled(true);
                }
            }
        };
        NeoForge.EVENT_BUS.register(cancelListener);
        try {
            helper.assertFalse(CleavingLens.breakWithMode(level, player, guardedAbs, level.getBlockState(guardedAbs),
                    StylusLightMode.LUNAR, tool), "Cleaving must respect a cancelled BreakBlockEvent");
            helper.assertTrue(level.getBlockState(guardedAbs).is(Blocks.STONE), "Block remains after cancelled break event");
        } finally {
            NeoForge.EVENT_BUS.unregister(cancelListener);
        }
        helper.succeed();
    }

    public static void phialPartialRechargeKeepsRemainder(GameTestHelper helper) {
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack stylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.QUICKENED);
        int maxSolar = CastingStylusData.maxLight(stylus, StylusLightMode.SOLAR);
        CastingStylusData.setLight(stylus, StylusLightMode.SOLAR, maxSolar - 4); // room 4
        ItemStack phial = ClayPhialItem.createFilled(gleamChain(), 100);
        helper.assertTrue(clickPhialOntoStylus(player, stylus, phial), "Partial phial click is handled");
        helper.assertValueEqual(maxSolar, CastingStylusData.solarLight(stylus), "Stylus tank exactly filled");
        Libation remainder = ClayPhialItem.getStored(phial);
        helper.assertValueEqual(96, remainder.ka(), "Only the 4 Ka needed for the room are consumed, remainder stays");
        helper.assertFalse(ClayPhialItem.isEmpty(phial), "Remainder keeps the phial filled");

        // Sipping with a small room never consumes Ka without giving matching light or gives free light.
        BlockPos jarRel = new BlockPos(3, 2, 2);
        setJarLibation(helper, jarRel, Libation.ofVolume(gleamChain(), 1));
        VesselBlockEntity jar = helper.getBlockEntity(jarRel, VesselBlockEntity.class);
        helper.assertTrue(jar != null, "Jar exists");
        CastingStylusData.setLight(stylus, StylusLightMode.SOLAR, maxSolar - 4);
        int added = CastingStylusRecharge.sipOnce(player, stylus, helper.absolutePos(jarRel));
        helper.assertValueEqual(1, added, "1 Ka at +25% gives exactly 1 light, no rounding up");
        helper.assertValueEqual(maxSolar - 3, CastingStylusData.solarLight(stylus), "Only the matching light is added");
        helper.assertValueEqual(0, jar.libationTank().libation().ka(), "The single Ka was consumed");
        helper.succeed();
    }

    public static void lampSiphonAndPlainLensCast(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        BlockPos lampRel = new BlockPos(4, 2, 2);
        helper.setBlock(lampRel, BlockRegistry.SUNFIRE_LAMP.get().defaultBlockState());
        BlockPos lampAbs = helper.absolutePos(lampRel);
        SunfireLampBlockEntity lamp = helper.getBlockEntity(lampRel, SunfireLampBlockEntity.class);
        helper.assertTrue(lamp != null, "Lamp exists");
        lamp.libationTank().set(Libation.ofVolume(gleamChain(), 100));
        lamp.setLightBuffer(50);

        // Plain right-click with a lens equipped casts the lens, not the lamp buffer.
        player.setShiftKeyDown(false);
        ItemStack sealStylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.setActiveLens(sealStylus, StylusLensKind.WARDING);
        CastingStylusData.setActiveMode(sealStylus, StylusLightMode.LUNAR);
        CastingStylusData.addLight(sealStylus, StylusLightMode.LUNAR, 500);
        player.setItemInHand(InteractionHand.MAIN_HAND, sealStylus);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(lampAbs), Direction.UP, lampAbs, false);
        InteractionResult plain = sealStylus.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertValueEqual(InteractionResult.SUCCESS, plain, "Plain right-click casts the active lens");
        helper.assertTrue(WardedBlocksData.of(level).isWarded(lampAbs), "Plain right-click with Warding sealed the lamp");
        helper.assertValueEqual(50, lamp.lightBuffer(), "Plain right-click with a lens leaves the lamp buffer alone");
        helper.assertValueEqual(100, lamp.libationTank().libation().ka(), "Plain right-click leaves the lamp tank alone");

        // Shift+Right-Click siphons the lamp light buffer, but only within reach.
        ServerPlayer far = playerAt(helper, new BlockPos(20, 2, 20));
        far.setShiftKeyDown(true);
        ItemStack farStylus = CastingStylusData.create(StylusShaft.COPPER, StylusCollet.BRASS, StylusHandle.PITCH);
        InteractionResult farResult = CastingStylusRecharge.startLampRecharge(far, farStylus, InteractionHand.MAIN_HAND, lamp);
        helper.assertValueEqual(InteractionResult.FAIL, farResult, "Out-of-reach lamp recharge is refused");
        helper.assertValueEqual(50, lamp.lightBuffer(), "Out-of-reach refusal extracts no lamp light");
        helper.assertValueEqual(0, CastingStylusData.solarLight(farStylus), "Out-of-reach refusal adds no light");
        helper.succeed();
    }

    public static void cooldownChecksAndSealCooldown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack stylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.addLight(stylus, StylusLightMode.SOLAR, 500);
        CastingStylusData.addLight(stylus, StylusLightMode.LUNAR, 500);
        Zombie target = helper.spawn(EntityType.ZOMBIE, new BlockPos(6, 2, 2));
        face(player, target.position().add(0, 1.0, 0));

        // Searing is a channel now: a cast cooldown still blocks starting any lens action, and clears normally.
        CastingStylusData.setActiveLens(stylus, StylusLensKind.SEARING);
        player.getCooldowns().addCooldown(stylus, 20);
        int beforeCooldownUse = CastingStylusData.solarLight(stylus);
        helper.assertValueEqual(InteractionResult.FAIL, LensCasting.use(player, stylus, InteractionHand.MAIN_HAND, false),
                "Cast cooldown rejects starting a lens channel");
        helper.assertValueEqual(beforeCooldownUse, CastingStylusData.solarLight(stylus), "Cooldown rejection charges no light");
        CastingStylusItem.clearCooldown(player, stylus);

        // Channelled lenses still start and tick normally, and switching lenses is not blocked by cast cooldown.
        CastingStylusData.setActiveLens(stylus, StylusLensKind.CLEAVING);
        helper.assertValueEqual(InteractionResult.CONSUME, LensCasting.use(player, stylus, InteractionHand.MAIN_HAND, false),
                "Channelled lens starts use");
        player.getCooldowns().addCooldown(stylus, 20);
        List<StylusLensKind> before = MessageCycleStylusLens.buildEntries(player, stylus);
        helper.assertFalse(before.isEmpty(), "Equipped lens is always an entry");
        CastingStylusData.setActiveLens(stylus, StylusLensKind.SEARING);
        helper.assertValueEqual(StylusLensKind.SEARING, CastingStylusData.activeLens(stylus).orElse(null),
                "Lens switch works during cooldown");

        // Seal toggle has a short cooldown.
        CastingStylusItem.clearCooldown(player, stylus);
        ItemStack sealStylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.addLight(sealStylus, StylusLightMode.LUNAR, 500);
        BlockPos stoneRel = new BlockPos(8, 2, 2);
        helper.setBlock(stoneRel, Blocks.STONE.defaultBlockState());
        BlockPos stoneAbs = helper.absolutePos(stoneRel);
        helper.assertValueEqual(InteractionResult.SUCCESS, WardingLens.toggleSeal(player, sealStylus, level, stoneAbs), "Seal succeeds");
        helper.assertTrue(player.getCooldowns().isOnCooldown(sealStylus), "Seal starts a short cooldown");
        helper.assertValueEqual(InteractionResult.FAIL, WardingLens.toggleSeal(player, sealStylus, level, stoneAbs),
                "Immediate seal toggle is on cooldown");
        helper.assertTrue(WardedBlocksData.of(level).isWarded(stoneAbs), "Cooldown rejection leaves the seal intact");
        CastingStylusItem.clearCooldown(player, sealStylus);
        helper.assertValueEqual(InteractionResult.SUCCESS, WardingLens.toggleSeal(player, sealStylus, level, stoneAbs),
                "Unseal succeeds after cooldown");

        // Custom state-changing packets are cheaply rate limited per player.
        StylusPacketRateLimit.clearPlayer(player.getUUID());
        helper.assertTrue(StylusPacketRateLimit.allowAnchorUse(player), "First anchor use packet is allowed");
        helper.assertTrue(StylusPacketRateLimit.allowAnchorUse(player), "Second anchor use packet is allowed");
        helper.assertFalse(StylusPacketRateLimit.allowAnchorUse(player), "Anchor use packet burst is rate limited");
        StylusPacketRateLimit.clearPlayer(player.getUUID());
        helper.assertTrue(StylusPacketRateLimit.allowAnchorUse(player), "Player state reset clears the packet rate limit");
        helper.succeed();
    }

    public static void verdureAndWardingRespectProtection(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));

        BlockPos farmRel = new BlockPos(4, 2, 8);
        helper.setBlock(farmRel, BlockRegistry.BLACK_EARTH_FARMLAND.get().defaultBlockState());
        helper.setBlock(farmRel.above(), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE));
        BlockPos cropAbs = helper.absolutePos(farmRel.above());
        ItemStack reaping = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.setActiveLens(reaping, StylusLensKind.VERDURE);
        CastingStylusData.setActiveMode(reaping, StylusLightMode.LUNAR);
        CastingStylusData.addLight(reaping, StylusLightMode.LUNAR, 300);
        player.getAbilities().mayBuild = false;
        helper.assertValueEqual(InteractionResult.FAIL, VerdureLens.castReapingArc(player, reaping, level, cropAbs),
                "Reaping Arc respects mayBuild");
        helper.assertTrue(level.getBlockState(cropAbs).is(Blocks.WHEAT)
                        && level.getBlockState(cropAbs).getValue(CropBlock.AGE) == CropBlock.MAX_AGE,
                "Reaping Arc leaves the crop when mayBuild is false");
        helper.assertValueEqual(300, CastingStylusData.lunarLight(reaping), "Reaping Arc refusal costs no light");
        player.getAbilities().mayBuild = true;

        BlockPos bloomFarmRel = new BlockPos(8, 2, 8);
        helper.setBlock(bloomFarmRel, BlockRegistry.BLACK_EARTH_FARMLAND.get().defaultBlockState());
        helper.setBlock(bloomFarmRel.above(), Blocks.WHEAT.defaultBlockState());
        BlockPos bloomCropAbs = helper.absolutePos(bloomFarmRel.above());
        ItemStack bloom = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.LAPIS, StylusHandle.PITCH);
        CastingStylusData.setActiveLens(bloom, StylusLensKind.VERDURE);
        CastingStylusData.setActiveMode(bloom, StylusLightMode.SOLAR);
        CastingStylusData.addLight(bloom, StylusLightMode.SOLAR, 300);
        Object cancelPlace = new Object() {
            @SubscribeEvent
            public void onPlace(BlockEvent.EntityPlaceEvent event) {
                if (event.getPos().equals(bloomCropAbs)) {
                    event.setCanceled(true);
                }
            }
        };
        NeoForge.EVENT_BUS.register(cancelPlace);
        try {
            helper.assertValueEqual(InteractionResult.FAIL, VerdureLens.castSunBloom(player, bloom, level, bloomCropAbs),
                    "Sun-Bloom respects a cancelled place event");
            helper.assertTrue(level.getBlockState(bloomCropAbs).is(Blocks.WHEAT)
                            && level.getBlockState(bloomCropAbs).getValue(CropBlock.AGE) == 0,
                    "Sun-Bloom leaves the crop unchanged when the place event is cancelled");
            helper.assertValueEqual(300, CastingStylusData.solarLight(bloom), "Sun-Bloom refusal costs no light");
        } finally {
            NeoForge.EVENT_BUS.unregister(cancelPlace);
        }

        BlockPos stoneRel = new BlockPos(6, 2, 8);
        helper.setBlock(stoneRel, Blocks.STONE.defaultBlockState());
        BlockPos stoneAbs = helper.absolutePos(stoneRel);
        ItemStack seal = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.addLight(seal, StylusLightMode.LUNAR, 100);
        player.getAbilities().mayBuild = false;
        helper.assertValueEqual(InteractionResult.FAIL, WardingLens.toggleSeal(player, seal, level, stoneAbs),
                "Seal of Ma'at respects mayBuild");
        helper.assertFalse(WardedBlocksData.of(level).isWarded(stoneAbs), "Seal is not placed without mayBuild");
        helper.assertValueEqual(100, CastingStylusData.lunarLight(seal), "Denied seal costs no light");
        player.getAbilities().mayBuild = true;
        helper.succeed();
    }

    public static void golemDropsPlayerHarvesterIgnoresMainHand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        BlockPos leavesRel = new BlockPos(4, 2, 2);
        helper.setBlock(leavesRel, Blocks.OAK_LEAVES.defaultBlockState());
        BlockPos leavesAbs = helper.absolutePos(leavesRel);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
        List<ItemStack> drops = GolemDrops.breakBlock(level, player, leavesAbs, level.getBlockState(leavesAbs));
        helper.assertFalse(drops.stream().anyMatch(stack -> stack.is(Items.OAK_LEAVES)),
                "Player harvester must not use its main-hand shears for GolemDrops");
        helper.assertTrue(level.getBlockState(leavesAbs).isAir(), "GolemDrops still breaks the block");
        helper.succeed();
    }

    public static void damageAttributionAndPvpRules(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack stylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.addLight(stylus, StylusLightMode.SOLAR, 500);
        CastingStylusData.addLight(stylus, StylusLightMode.LUNAR, 500);

        var blaze = helper.spawn(EntityType.BLAZE, new BlockPos(6, 2, 2));
        float blazeHp = blaze.getHealth();
        face(player, blaze.position().add(0, 1.0, 0));
        helper.assertValueEqual(InteractionResult.SUCCESS, SearingLens.castSolarLance(player, stylus, level), "Lance casts at blaze");
        helper.assertTrue(blaze.getHealth() < blazeHp, "Solar Lance must damage a fire-immune mob");
        helper.assertValueEqual(player, blaze.getLastHurtByPlayer(), "Solar Lance attributes the hit to the caster");
        blaze.discard();

        // Withering Ray heals only when the hurt actually landed.
        CastingStylusItem.clearCooldown(player, stylus);
        var cow = helper.spawn(EntityType.COW, new BlockPos(5, 2, 2));
        face(player, cow.position().add(0, 0.7, 0));
        cow.setInvulnerable(true);
        player.setHealth(8.0F);
        MendingLens.pulseWitheringRay(player, stylus, level);
        helper.assertValueEqual(8.0F, player.getHealth(), "Withering Ray must not heal when the target takes no damage");
        cow.discard();

        // Blinding Flare respects PvP rules for other players.
        ServerPlayer ally = playerAt(helper, new BlockPos(3, 2, 2));
        ally.setShiftKeyDown(false);
        GameRules gameRules = level.getGameRules();
        boolean pvp = gameRules.get(GameRules.PVP);
        gameRules.set(GameRules.PVP, false, level.getServer());
        try {
            WardingLens.blindingFlare(player, stylus, level);
            helper.assertFalse(ally.hasEffect(MobEffects.BLINDNESS), "Blinding Flare must not affect players when PvP is off");
        } finally {
            gameRules.set(GameRules.PVP, pvp, level.getServer());
        }
        helper.succeed();
    }

    public static void channelPersistsAndConsumesOnlyOnEffect(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack stylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.setActiveLens(stylus, StylusLensKind.CLEAVING);
        CastingStylusData.setActiveMode(stylus, StylusLightMode.SOLAR);
        CastingStylusData.addLight(stylus, StylusLightMode.SOLAR, 500);
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);

        // No target: the channel persists for as long as the use is held and consumes nothing.
        face(player, player.getEyePosition().add(0.0, 6.0, 0.0));
        helper.assertValueEqual(InteractionResult.CONSUME, LensCasting.use(player, stylus, InteractionHand.MAIN_HAND, false),
                "Cleaving starts one channel");
        helper.assertTrue(player.isUsingItem(), "Channel starts item use");
        for (int tick = 0; tick < 20; tick++) {
            LensCasting.onUseTick(player, stylus, tick);
        }
        helper.assertTrue(player.isUsingItem(), "Channel persists without a target");
        helper.assertValueEqual(500, CastingStylusData.solarLight(stylus), "No light consumed without a target");

        // Mining a block consumes light only while actually making progress; looking away pauses consumption.
        BlockPos stoneRel = new BlockPos(5, 2, 2);
        helper.setBlock(stoneRel, Blocks.STONE.defaultBlockState());
        BlockPos stoneAbs = helper.absolutePos(stoneRel);
        face(player, Vec3.atCenterOf(stoneAbs));
        for (int tick = 20; tick < 22; tick++) {
            LensCasting.onUseTick(player, stylus, tick);
        }
        helper.assertTrue(player.isUsingItem(), "Channel persists while mining");
        helper.assertTrue(level.getBlockState(stoneAbs).is(Blocks.STONE), "Stone is still being mined");
        int afterMining = CastingStylusData.solarLight(stylus);
        helper.assertTrue(afterMining < 500, "Mining a block consumes light");
        face(player, player.getEyePosition().add(0.0, 6.0, 0.0));
        for (int tick = 22; tick < 30; tick++) {
            LensCasting.onUseTick(player, stylus, tick);
        }
        helper.assertValueEqual(afterMining, CastingStylusData.solarLight(stylus),
                "Looking away stops consumption while the channel stays alive");
        helper.assertTrue(player.isUsingItem(), "Channel persists when the target changes or disappears");

        // Switching lens and mode while held continues the same use cleanly with the new lens.
        CastingStylusData.setActiveLens(stylus, StylusLensKind.SEARING);
        CastingStylusData.setActiveMode(stylus, StylusLightMode.SOLAR);
        CastingStylusData.addLight(stylus, StylusLightMode.SOLAR, 100);
        LensCasting.onUseTick(player, stylus, 30);
        helper.assertTrue(player.isUsingItem(), "Lens/mode change continues the channel");
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(6, 2, 2));
        face(player, zombie.position().add(0, 1.0, 0));
        int beforeLance = CastingStylusData.solarLight(stylus);
        float zombieHp = zombie.getHealth();
        LensCasting.onUseTick(player, stylus, 30 + StylusLensBalance.pulseInterval(stylus, StylusLensKind.SEARING, StylusLightMode.SOLAR));
        helper.assertTrue(zombie.getHealth() < zombieHp, "Solar Lance hits after the lens change");
        helper.assertValueEqual(beforeLance - 20, CastingStylusData.solarLight(stylus),
                "Solar Lance consumes once on the actual hit");
        zombie.discard();

        // Mending without a target consumes nothing; a damaged target consumes, a full-health target does not.
        CastingStylusData.setActiveLens(stylus, StylusLensKind.MENDING);
        CastingStylusData.setActiveMode(stylus, StylusLightMode.SOLAR);
        CastingStylusData.setLight(stylus, StylusLightMode.SOLAR, 100);
        player.setShiftKeyDown(false);
        face(player, player.getEyePosition().add(0.0, 6.0, 0.0));
        LensCasting.onUseTick(player, stylus, 200); // starts the Mending session, elapsed 0: no target
        for (int tick = 201; tick < 215; tick++) {
            LensCasting.onUseTick(player, stylus, tick);
        }
        helper.assertValueEqual(100, CastingStylusData.solarLight(stylus), "No target: Mending consumes no light");
        helper.assertTrue(player.isUsingItem(), "Mending channel persists without a target");
        var wolf = helper.spawn(EntityType.WOLF, new BlockPos(5, 2, 2));
        wolf.tame(player);
        wolf.setHealth(4.0F);
        face(player, wolf.position().add(0, 0.4, 0));
        // The Mending session started at tick 200 with pulse interval 8; tick 216 is the next pulse.
        LensCasting.onUseTick(player, stylus, 216);
        helper.assertTrue(wolf.getHealth() > 4.0F, "Mending heals a damaged target");
        int afterHeal = CastingStylusData.solarLight(stylus);
        helper.assertTrue(afterHeal < 100, "Mending consumes light when it heals");
        wolf.setHealth(wolf.getMaxHealth());
        LensCasting.onUseTick(player, stylus, 224);
        helper.assertValueEqual(afterHeal, CastingStylusData.solarLight(stylus),
                "Mending consumes nothing on an already healthy target");
        wolf.discard();
        player.stopUsingItem();
        LensCasting.onStopUsing(player);
        helper.succeed();
    }

    public static void solarLanceDamageRateAndInvulnerabilityFrames(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack stylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.setActiveLens(stylus, StylusLensKind.SEARING);
        CastingStylusData.setActiveMode(stylus, StylusLightMode.SOLAR);
        CastingStylusData.addLight(stylus, StylusLightMode.SOLAR, 500);
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);

        Zombie target = helper.spawn(EntityType.ZOMBIE, new BlockPos(6, 2, 2));
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
        target.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
        target.setHealth(200.0F);
        face(player, target.position().add(0, 1.0, 0));
        helper.assertValueEqual(InteractionResult.CONSUME, LensCasting.use(player, stylus, InteractionHand.MAIN_HAND, false),
                "Solar Lance starts one channel");
        int interval = StylusLensBalance.pulseInterval(stylus, StylusLensKind.SEARING, StylusLightMode.SOLAR);
        for (int tick = 0; tick < 64; tick++) {
            target.invulnerableTime = Math.max(0, target.invulnerableTime - 1);
            LensCasting.onUseTick(player, stylus, tick);
        }
        // 4 pulses in 64 ticks (ticks 0, 16, 32, 48), 8 damage and 20 Ka each: old DPS and 2.5 Ka per damage.
        helper.assertValueEqual(168.0F, target.getHealth(), "Solar Lance damage rate over 64 ticks");
        helper.assertValueEqual(500 - 4 * 20, CastingStylusData.solarLight(stylus), "Solar Lance Ka per damage");
        helper.assertTrue(player.isUsingItem(), "Solar Lance stays one channel through invulnerability frames");
        target.discard();

        // No target at all: the channel keeps running and costs nothing.
        CastingStylusData.setLight(stylus, StylusLightMode.SOLAR, 100);
        face(player, player.getEyePosition().add(0.0, 6.0, 0.0));
        for (int tick = 64; tick < 64 + interval * 3; tick++) {
            LensCasting.onUseTick(player, stylus, tick);
        }
        helper.assertValueEqual(100, CastingStylusData.solarLight(stylus), "Solar Lance without target consumes no light");
        helper.assertTrue(player.isUsingItem(), "Solar Lance channel persists without target");
        player.stopUsingItem();
        LensCasting.onStopUsing(player);
        helper.succeed();
    }

    public static void cleavingTimeAndChannelContinuation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack stylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.setActiveLens(stylus, StylusLensKind.CLEAVING);
        CastingStylusData.setActiveMode(stylus, StylusLightMode.SOLAR);
        CastingStylusData.addLight(stylus, StylusLightMode.SOLAR, 500);
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);

        BlockPos stoneRel = new BlockPos(5, 2, 2);
        helper.setBlock(stoneRel, Blocks.STONE.defaultBlockState());
        BlockPos stoneAbs = helper.absolutePos(stoneRel);
        face(player, Vec3.atCenterOf(stoneAbs));
        helper.assertValueEqual(InteractionResult.CONSUME, LensCasting.use(player, stylus, InteractionHand.MAIN_HAND, false),
                "Cleaving starts one channel");
        int breakTick = -1;
        for (int tick = 0; tick < 40; tick++) {
            LensCasting.onUseTick(player, stylus, tick);
            if (level.getBlockState(stoneAbs).isAir()) {
                breakTick = tick;
                break;
            }
        }
        helper.assertValueEqual(4, breakTick,
                "Stone with Brass + Pitch should break in 5 ticks (matching netherite, 0.25 s)");
        helper.assertTrue(player.isUsingItem(), "Cleaving channel continues after a block breaks");
        int expectedMiningCost = ((breakTick / StylusLensBalance.CLEAVING_TICK_COST_INTERVAL) + 1)
                * StylusLensBalance.CLEAVING_TICK_COST + StylusLensBalance.CLEAVING_BREAK_COST;
        helper.assertValueEqual(500 - expectedMiningCost, CastingStylusData.solarLight(stylus),
                "Cleaving charges the expected light cost per block");
        helper.assertTrue(level.getBlockState(stoneAbs).isAir(), "Stone broke");

        // The same channel immediately mines the next block the Brass Collet can harvest (iron block takes ~13 ticks).
        helper.setBlock(stoneRel, Blocks.IRON_BLOCK.defaultBlockState());
        face(player, Vec3.atCenterOf(stoneAbs));
        int beforeNextBlock = CastingStylusData.solarLight(stylus);
        int nextTick = breakTick + 1;
        for (int tick = nextTick; tick < nextTick + 5; tick++) {
            LensCasting.onUseTick(player, stylus, tick);
        }
        helper.assertTrue(player.isUsingItem(), "Cleaving channel persists across blocks");
        helper.assertTrue(level.getBlockState(stoneAbs).is(Blocks.IRON_BLOCK), "Iron block is still mining after 5 ticks");
        helper.assertTrue(CastingStylusData.solarLight(stylus) < beforeNextBlock, "Next block mining consumes light");
        player.stopUsingItem();
        LensCasting.onStopUsing(player);

        // Obsidian with a Lapis Collet (netherite tool) is still slow to mine.
        helper.setBlock(stoneRel, Blocks.OBSIDIAN.defaultBlockState());
        ItemStack lapisStylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.LAPIS, StylusHandle.PITCH);
        CastingStylusData.setActiveLens(lapisStylus, StylusLensKind.CLEAVING);
        CastingStylusData.setActiveMode(lapisStylus, StylusLightMode.SOLAR);
        CastingStylusData.addLight(lapisStylus, StylusLightMode.SOLAR, 1000);
        player.setItemInHand(InteractionHand.MAIN_HAND, lapisStylus);
        face(player, Vec3.atCenterOf(stoneAbs));
        helper.assertValueEqual(InteractionResult.CONSUME, LensCasting.use(player, lapisStylus, InteractionHand.MAIN_HAND, false),
                "Lapis Cleaving starts");
        for (int tick = 0; tick < 40; tick++) {
            LensCasting.onUseTick(player, lapisStylus, tick);
        }
        helper.assertTrue(level.getBlockState(stoneAbs).is(Blocks.OBSIDIAN), "Obsidian is still slow to mine");
        helper.assertTrue(CastingStylusData.solarLight(lapisStylus) < 1000, "Obsidian mining consumes light");
        player.stopUsingItem();
        LensCasting.onStopUsing(player);
        helper.succeed();
    }

    public static void cleavingBalanceAndExactDiscount(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        BlockPos targetRel = new BlockPos(5, 2, 2);
        BlockPos targetAbs = helper.absolutePos(targetRel);

        // Basic parts (Brass + Pitch) match unenchanted netherite tool break ticks (9 / hardness / 30).
        // Brass mines as iron tier so obsidian is checked at Lapis + Pitch (1.5x) and Lapis + Quickened (2.0x).
        Block[] basicBlocks = {Blocks.DIRT, Blocks.STONE, Blocks.OAK_LOG, Blocks.DEEPSLATE};
        int[] expectedBasicTicks = {2, 5, 7, 10};
        for (int i = 0; i < basicBlocks.length; i++) {
            int ticks = measureBreakTicks(helper, level, player, targetRel, targetAbs, basicBlocks[i],
                    StylusCollet.BRASS, StylusHandle.PITCH);
            helper.assertValueEqual(expectedBasicTicks[i], ticks,
                    "Brass + Pitch break ticks for " + basicBlocks[i].getName().getString());
        }

        // Lapis + Pitch (1.5x) breaks obsidian in 112 ticks (vanilla netherite 167 / 1.5 rounded up).
        int obsidianLapisPitch = measureBreakTicks(helper, level, player, targetRel, targetAbs, Blocks.OBSIDIAN,
                StylusCollet.LAPIS, StylusHandle.PITCH);
        helper.assertValueEqual(112, obsidianLapisPitch, "Lapis + Pitch break ticks for obsidian");

        // Lapis + Quickened (2.0x) is strictly faster on every block.
        Block[] allBlocks = {Blocks.DIRT, Blocks.STONE, Blocks.OAK_LOG, Blocks.DEEPSLATE, Blocks.OBSIDIAN};
        int[] expectedFastTicks = {1, 3, 4, 5, 84};
        for (int i = 0; i < allBlocks.length; i++) {
            int ticks = measureBreakTicks(helper, level, player, targetRel, targetAbs, allBlocks[i],
                    StylusCollet.LAPIS, StylusHandle.QUICKENED);
            helper.assertValueEqual(expectedFastTicks[i], ticks,
                    "Lapis + Quickened break ticks for " + allBlocks[i].getName().getString());
        }

        // Exact collet discount over 20 stone blocks in one continuous channel (within 1 Ka, never underpaying).
        int brassSpent = measureBatchStoneCost(helper, level, player, targetRel, targetAbs, StylusCollet.BRASS, 20);
        int glazedSpent = measureBatchStoneCost(helper, level, player, targetRel, targetAbs, StylusCollet.GLAZED, 20);
        int lapisSpent = measureBatchStoneCost(helper, level, player, targetRel, targetAbs, StylusCollet.LAPIS, 20);
        // Brass breaks stone in 5 ticks (13 Ka/block); Glazed and Lapis break stone in 4 ticks (11 Ka/block base).
        helper.assertValueEqual(20 * 13, brassSpent, "Brass 100% cost over 20 stone blocks");
        double expectedGlazed = 20 * 11 * 0.85;
        double expectedLapis = 20 * 11 * 0.70;
        helper.assertTrue(glazedSpent >= expectedGlazed && glazedSpent <= expectedGlazed + 1.0,
                "Glazed 85% cost over 20 stone blocks within 1 Ka: expected " + expectedGlazed + ", got " + glazedSpent);
        helper.assertTrue(lapisSpent >= expectedLapis && lapisSpent <= expectedLapis + 1.0,
                "Lapis 70% cost over 20 stone blocks within 1 Ka: expected " + expectedLapis + ", got " + lapisSpent);
        helper.assertTrue(lapisSpent < glazedSpent && glazedSpent < brassSpent,
                "Lapis < Glazed < Brass cost ordering");

        // Rapid re-clicking resets prepaid credit on stop, so it can never grant free mining.
        ItemStack reclickStylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.LAPIS, StylusHandle.PITCH);
        CastingStylusData.setActiveLens(reclickStylus, StylusLensKind.CLEAVING);
        CastingStylusData.setActiveMode(reclickStylus, StylusLightMode.SOLAR);
        CastingStylusData.addLight(reclickStylus, StylusLightMode.SOLAR, 200);
        player.setItemInHand(InteractionHand.MAIN_HAND, reclickStylus);
        helper.setBlock(targetRel, Blocks.STONE.defaultBlockState());
        face(player, Vec3.atCenterOf(targetAbs));
        for (int i = 0; i < 10; i++) {
            LensCasting.use(player, reclickStylus, InteractionHand.MAIN_HAND, false);
            LensCasting.onUseTick(player, reclickStylus, 0);
            player.stopUsingItem();
            LensCasting.onStopUsing(player);
        }
        int reclickSpent = 200 - CastingStylusData.solarLight(reclickStylus);
        helper.assertValueEqual(20, reclickSpent, "Rapid re-clicking with Lapis pays full first-tick cost each time");

        // Solar/Lunar mode switch resets prepaid credit (no carryover between modes).
        ItemStack modeStylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.LAPIS, StylusHandle.PITCH);
        CastingStylusData.setActiveLens(modeStylus, StylusLensKind.CLEAVING);
        CastingStylusData.setActiveMode(modeStylus, StylusLightMode.SOLAR);
        CastingStylusData.addLight(modeStylus, StylusLightMode.SOLAR, 50);
        CastingStylusData.addLight(modeStylus, StylusLightMode.LUNAR, 50);
        player.setItemInHand(InteractionHand.MAIN_HAND, modeStylus);
        helper.setBlock(targetRel, Blocks.STONE.defaultBlockState());
        face(player, Vec3.atCenterOf(targetAbs));
        LensCasting.use(player, modeStylus, InteractionHand.MAIN_HAND, false);
        LensCasting.onUseTick(player, modeStylus, 0);
        helper.assertValueEqual(48, CastingStylusData.solarLight(modeStylus), "First Solar Lapis tick costs 2 Ka");
        CastingStylusData.setActiveMode(modeStylus, StylusLightMode.LUNAR);
        LensCasting.onUseTick(player, modeStylus, 1);
        helper.assertValueEqual(48, CastingStylusData.lunarLight(modeStylus), "First Lunar Lapis tick after switch costs 2 Ka");
        player.stopUsingItem();
        LensCasting.onStopUsing(player);

        // Action-hint first-tick cost matches actual payment for all collets.
        for (StylusCollet collet : StylusCollet.values()) {
            helper.assertValueEqual(2, StylusLensBalance.cleavingFirstTickCost(collet),
                    "First-tick cost matches actual payment for " + collet.id());
        }

        helper.succeed();
    }

    private static int measureBreakTicks(GameTestHelper helper, ServerLevel level, ServerPlayer player,
                                         BlockPos targetRel, BlockPos targetAbs, Block block,
                                         StylusCollet collet, StylusHandle handle) {
        ItemStack stylus = CastingStylusData.create(StylusShaft.SUN_BRASS, collet, handle);
        CastingStylusData.setActiveLens(stylus, StylusLensKind.CLEAVING);
        CastingStylusData.setActiveMode(stylus, StylusLightMode.SOLAR);
        CastingStylusData.addLight(stylus, StylusLightMode.SOLAR, 1000);
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        helper.setBlock(targetRel, block.defaultBlockState());
        face(player, Vec3.atCenterOf(targetAbs));
        LensCasting.use(player, stylus, InteractionHand.MAIN_HAND, false);
        int ticks = -1;
        for (int tick = 0; tick < 300; tick++) {
            LensCasting.onUseTick(player, stylus, tick);
            if (level.getBlockState(targetAbs).isAir()) {
                ticks = tick + 1;
                break;
            }
        }
        player.stopUsingItem();
        LensCasting.onStopUsing(player);
        return ticks;
    }

    private static int measureBatchStoneCost(GameTestHelper helper, ServerLevel level, ServerPlayer player,
                                             BlockPos targetRel, BlockPos targetAbs,
                                             StylusCollet collet, int blockCount) {
        int startLight = 2000;
        ItemStack stylus = CastingStylusData.create(StylusShaft.SUN_BRASS, collet, StylusHandle.PITCH);
        CastingStylusData.setActiveLens(stylus, StylusLensKind.CLEAVING);
        CastingStylusData.setActiveMode(stylus, StylusLightMode.SOLAR);
        CastingStylusData.addLight(stylus, StylusLightMode.SOLAR, startLight);
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        face(player, Vec3.atCenterOf(targetAbs));
        LensCasting.use(player, stylus, InteractionHand.MAIN_HAND, false);
        int tick = 0;
        for (int i = 0; i < blockCount; i++) {
            helper.setBlock(targetRel, Blocks.STONE.defaultBlockState());
            for (int guard = 0; guard < 20; guard++) {
                LensCasting.onUseTick(player, stylus, tick++);
                if (level.getBlockState(targetAbs).isAir()) {
                    break;
                }
            }
        }
        player.stopUsingItem();
        LensCasting.onStopUsing(player);
        return startLight - CastingStylusData.solarLight(stylus);
    }

    public static void mendingFullHealthSelfHealConsumesNothing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        ItemStack stylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.setActiveLens(stylus, StylusLensKind.MENDING);
        CastingStylusData.setActiveMode(stylus, StylusLightMode.SOLAR);
        CastingStylusData.addLight(stylus, StylusLightMode.SOLAR, 100);
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        player.setShiftKeyDown(true);

        // At full health the instant self-heal still shows its effect but spends nothing.
        helper.assertValueEqual(InteractionResult.SUCCESS,
                CastingStylusActions.use(player, stylus, InteractionHand.MAIN_HAND), "Full-health self-heal succeeds");
        helper.assertValueEqual(100, CastingStylusData.solarLight(stylus), "Full-health self-heal costs no light");
        helper.assertTrue(MendingLens.pulseVitalRay(player, stylus, level), "Self-channel at full health still shows effect");
        helper.assertValueEqual(100, CastingStylusData.solarLight(stylus), "Self-channel at full health costs no light");

        // When there is something to mend it heals and consumes.
        player.setHealth(10.0F);
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 0));
        CastingStylusItem.clearCooldown(player, stylus);
        helper.assertValueEqual(InteractionResult.SUCCESS,
                CastingStylusActions.use(player, stylus, InteractionHand.MAIN_HAND), "Damaged self-heal succeeds");
        helper.assertTrue(player.getHealth() > 10.0F, "Self-heal heals");
        helper.assertFalse(player.hasEffect(MobEffects.POISON), "Self-heal clears harmful effects");
        helper.assertTrue(CastingStylusData.solarLight(stylus) < 100, "Self-heal consumes light when it heals");
        player.setShiftKeyDown(false);
        helper.succeed();
    }

    public static void dragRechargeBothDirectionsAndNoWorldRecharge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));

        // Direction 1: filled phial on the cursor clicked onto the stylus in a slot, with remainder.
        ItemStack stylusSlot = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.setLight(stylusSlot, StylusLightMode.SOLAR, 2990); // room 10
        ItemStack phialCursor = ClayPhialItem.createFilled(gleamChain(), 100);
        helper.assertTrue(clickPhialOntoStylus(player, stylusSlot, phialCursor), "phial onto stylus click handled");
        helper.assertValueEqual(3000, CastingStylusData.solarLight(stylusSlot), "phial onto stylus fills the tank");
        helper.assertValueEqual(90, ClayPhialItem.getStored(phialCursor).ka(), "phial onto stylus keeps remainder");
        helper.assertFalse(ClayPhialItem.isEmpty(phialCursor), "remainder phial stays filled");

        // Direction 2: stylus on the cursor clicked onto the filled phial in a slot, with remainder.
        ItemStack stylusCursor = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.setLight(stylusCursor, StylusLightMode.SOLAR, 2995); // room 5
        ItemStack phialSlot = ClayPhialItem.createFilled(gleamChain(), 100);
        helper.assertTrue(clickStylusOntoPhial(player, stylusCursor, phialSlot), "stylus onto phial click handled");
        helper.assertValueEqual(3000, CastingStylusData.solarLight(stylusCursor), "stylus onto phial fills the tank");
        helper.assertValueEqual(95, ClayPhialItem.getStored(phialSlot).ka(), "stylus onto phial keeps remainder");

        // Creative inventory click behaves the same and never duplicates light or libation.
        ServerPlayer creative = playerAt(helper, new BlockPos(2, 2, 4));
        creative.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
        ItemStack creativeStylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        ItemStack creativePhial = ClayPhialItem.createFilled(gleamChain(), 100);
        helper.assertTrue(clickPhialOntoStylus(creative, creativeStylus, creativePhial), "creative click handled");
        helper.assertValueEqual(100, CastingStylusData.solarLight(creativeStylus), "creative click adds matching light");
        helper.assertTrue(ClayPhialItem.isEmpty(creativePhial), "creative click empties the phial");

        // No in-world phial recharge on either item, even while sneaking with both in hand.
        ItemStack heldStylus = CastingStylusData.create(StylusShaft.SUN_BRASS, StylusCollet.BRASS, StylusHandle.PITCH);
        CastingStylusData.setActiveLens(heldStylus, StylusLensKind.CLEAVING);
        ItemStack heldPhial = ClayPhialItem.createFilled(gleamChain(), 100);
        player.setItemInHand(InteractionHand.MAIN_HAND, heldStylus);
        player.setItemInHand(InteractionHand.OFF_HAND, heldPhial);
        player.setShiftKeyDown(true);
        heldStylus.getItem().use(level, player, InteractionHand.MAIN_HAND);
        heldPhial.getItem().use(level, player, InteractionHand.OFF_HAND);
        player.stopUsingItem();
        player.setShiftKeyDown(false);
        helper.assertValueEqual(0, CastingStylusData.solarLight(heldStylus), "no in-world recharge");
        helper.assertValueEqual(100, ClayPhialItem.getStored(heldPhial).ka(), "in-world phial keeps its Ka");
        helper.succeed();
    }

    public static void effectGeometryBoundsAndHandedness(GameTestHelper helper) {
        // 1. Lunar Crescent blade starts small at the stylus and grows smoothly to about 1 block wide over 2.5 blocks.
        float startScale = LunarCrescentProjectile.bladeScale(0.0F);
        float midScale = LunarCrescentProjectile.bladeScale(1.25F);
        float fullScale = LunarCrescentProjectile.bladeScale(LunarCrescentProjectile.GROW_DISTANCE);
        float beyondScale = LunarCrescentProjectile.bladeScale(12.0F);
        float fullWidth = LunarCrescentProjectile.bladeWidth(LunarCrescentProjectile.GROW_DISTANCE);
        helper.assertTrue(startScale == LunarCrescentProjectile.MIN_SCALE, "crescent starts at min scale");
        helper.assertTrue(startScale < midScale && midScale < fullScale, "crescent grows monotonically");
        helper.assertTrue(Math.abs(fullScale - 1.0F) < 1.0E-5F && Math.abs(beyondScale - 1.0F) < 1.0E-5F,
                "crescent clamps at full scale");
        helper.assertTrue(fullWidth >= 0.9F && fullWidth <= 1.15F,
                "crescent full width should be about 1 block, got " + fullWidth);

        // 2. Searing Solar Lance flame licks stay <= 0.25 blocks and hug the ray across all lengths and inputs.
        double[] rayLengths = {0.0, 0.1, 0.5, 1.0, 4.0, 16.0, 40.0};
        double[] unitValues = {0.0, 0.25, 0.5, 0.75, 1.0};
        double[] flickValues = {0.0, 0.4, 0.7, 1.0};
        for (double rayLen : rayLengths) {
            for (double u : unitValues) {
                for (double f : flickValues) {
                    double lickLen = StylusChannelGeometry.flameLickLength(u, f, rayLen);
                    helper.assertTrue(Double.isFinite(lickLen) && lickLen >= 0.0
                                    && lickLen <= StylusChannelGeometry.MAX_FLAME_LICK_LENGTH,
                            "flame lick length out of bounds: " + lickLen + " for rayLen=" + rayLen);
                    if (rayLen > 0.0) {
                        helper.assertTrue(lickLen <= rayLen * 0.45 + 1.0E-9,
                                "flame lick overshoots short ray: " + lickLen + " for rayLen=" + rayLen);
                    }
                    for (int i = 0; i < 5; i++) {
                        double s = i / 4.0;
                        double along = StylusChannelGeometry.flameLickAlong(lickLen, s);
                        double out = StylusChannelGeometry.flameLickOutward(lickLen, s);
                        double lift = StylusChannelGeometry.flameLickLift(lickLen, s);
                        double perpWorst = out + lift;
                        double totalWorst = Math.sqrt(along * along + perpWorst * perpWorst);
                        helper.assertTrue(totalWorst <= 0.25 + 1.0E-9,
                                "flame lick total reach exceeds 0.25: " + totalWorst);
                        helper.assertTrue(perpWorst <= 0.10 + 1.0E-9,
                                "flame lick strays too far from ray: " + perpWorst);
                    }
                }
            }
        }

        // 3. Fallback stylusTip respects main/off hand and left-handed main arm.
        ServerPlayer player = playerAt(helper, new BlockPos(2, 2, 2));
        player.setYRot(0.0F);
        player.setXRot(0.0F);
        player.setMainArm(HumanoidArm.RIGHT);
        Vec3 rightMain = CastingStylusItem.stylusTip(player, InteractionHand.MAIN_HAND);
        Vec3 rightOff = CastingStylusItem.stylusTip(player, InteractionHand.OFF_HAND);
        player.setMainArm(HumanoidArm.LEFT);
        Vec3 leftMain = CastingStylusItem.stylusTip(player, InteractionHand.MAIN_HAND);
        Vec3 leftOff = CastingStylusItem.stylusTip(player, InteractionHand.OFF_HAND);
        helper.assertTrue(rightMain.distanceToSqr(leftOff) < 1.0E-6,
                "right-handed main hand matches left-handed off hand");
        helper.assertTrue(rightOff.distanceToSqr(leftMain) < 1.0E-6,
                "right-handed off hand matches left-handed main hand");
        helper.assertTrue(rightMain.distanceTo(rightOff) > 0.4,
                "main and off hand origins sit on opposite sides");

        helper.succeed();
    }

    public static void inputStateMachineTransitions(GameTestHelper helper) {
        CastingStylusInputState state = new CastingStylusInputState();

        // 1. Mode key hold with OS key repeat toggles exactly once.
        helper.assertTrue(state.tick(true, true, 1, false, false), "initial mode press toggles once");
        helper.assertTrue(!state.tick(true, true, 3, false, false), "held mode key repeats must not toggle again");
        helper.assertTrue(!state.tick(true, false, 0, false, false), "releasing mode key must not toggle");

        // 2. Quick tap between ticks toggles once.
        helper.assertTrue(state.tick(true, false, 1, false, false), "quick mode tap between ticks toggles once");

        // 3. Queued clicks collected while inactive are dropped.
        helper.assertTrue(!state.tick(false, false, 5, false, false), "inactive mode clicks are ignored");
        helper.assertTrue(!state.tick(true, false, 0, false, false), "no stale toggle fires after becoming active");

        // 4. Same binding: Lens Key wins, Mode Key never toggles.
        state.reset();
        helper.assertTrue(!state.tick(true, true, 1, true, false), "same binding suppresses mode toggle on press");
        helper.assertTrue(!state.tick(true, true, 4, true, false), "same binding suppresses mode toggle on repeat");
        helper.assertTrue(!state.tick(true, false, 0, true, false), "same binding release does not toggle");

        // 5. Shift+Left-Click held toggles once and cancels all continuation ticks.
        state.reset();
        helper.assertTrue(state.onAttack(true, true) == CastingStylusInputState.AttackAction.TOGGLE_AND_CANCEL,
                "first shift-left-click toggles and cancels");
        helper.assertTrue(state.onAttack(true, true) == CastingStylusInputState.AttackAction.CANCEL_ONLY,
                "held shift-left-click cancels without toggling again");
        state.tick(true, false, 0, false, true);
        helper.assertTrue(state.onAttack(true, true) == CastingStylusInputState.AttackAction.CANCEL_ONLY,
                "continueAttack while button stays down still only cancels");
        state.tick(true, false, 0, false, false);
        helper.assertTrue(state.onAttack(true, true) == CastingStylusInputState.AttackAction.TOGGLE_AND_CANCEL,
                "new shift-left-click after release toggles again");

        // 6. Non-shift or inactive attacks pass through.
        helper.assertTrue(state.onAttack(true, false) == CastingStylusInputState.AttackAction.ALLOW,
                "non-shift attack passes through");
        helper.assertTrue(state.onAttack(false, true) == CastingStylusInputState.AttackAction.ALLOW,
                "inactive shift attack passes through");

        helper.succeed();
    }

    public static void hudLayoutInvariants(GameTestHelper helper) {
        int[] widths = {320, 427, 640, 960};
        int screenHeight = 360;
        int margin = CastingStylusHudLayout.EDGE_MARGIN;

        // 1. Default bottom-right anchor: right edge sits margin pixels from screen right; never overlaps hotbar.
        for (int screenWidth : widths) {
            CastingStylusHudLayout.Layout layout = CastingStylusHudLayout.compute(
                    screenWidth, screenHeight, CastingStylusHudLayout.Anchor.BOTTOM_RIGHT, 0, 0, 0.0F);
            CastingStylusHudLayout.Rect main = layout.mainPanel();
            CastingStylusHudLayout.Rect hotbar = CastingStylusHudLayout.hotbarBounds(screenWidth, screenHeight);
            helper.assertTrue(main.width() == CastingStylusHudLayout.PANEL_WIDTH,
                    "panel width must stay constant at width " + screenWidth);
            helper.assertTrue(main.right() == screenWidth - margin,
                    "default bottom-right right edge must sit at screen right minus margin at width " + screenWidth);
            helper.assertTrue(!main.intersects(hotbar),
                    "default bottom-right must not overlap hotbar at width " + screenWidth);
            helper.assertTrue(!main.intersects(CastingStylusHudLayout.leftStatusBounds(screenWidth, screenHeight))
                            && !main.intersects(CastingStylusHudLayout.rightStatusBounds(screenWidth, screenHeight)),
                    "default bottom-right must not overlap reserved heart/food rows at width " + screenWidth);
            if (screenWidth <= 427) {
                helper.assertTrue(main.bottom() <= screenHeight - CastingStylusHudLayout.HOTBAR_CLEARANCE,
                        "small width " + screenWidth + " must sit above hotbar clearance");
            } else {
                helper.assertTrue(main.bottom() == screenHeight - margin,
                        "wide width " + screenWidth + " must sit at bottom margin");
            }
        }

        // 2. All anchors stay fully on screen and never overlap the hotbar across all target widths.
        for (CastingStylusHudLayout.Anchor anchor : CastingStylusHudLayout.Anchor.values()) {
            for (int screenWidth : widths) {
                CastingStylusHudLayout.Layout open = CastingStylusHudLayout.compute(
                        screenWidth, screenHeight, anchor, 0, 0, 1.0F);
                CastingStylusHudLayout.Rect main = open.mainPanel();
                CastingStylusHudLayout.Rect selector = open.selectorPanel();
                CastingStylusHudLayout.Rect hotbar = CastingStylusHudLayout.hotbarBounds(screenWidth, screenHeight);

                helper.assertTrue(main.x() >= margin && main.right() <= screenWidth - margin
                                && main.y() >= margin && main.bottom() <= screenHeight - margin,
                        "main panel out of bounds for " + anchor + " at " + screenWidth);
                helper.assertTrue(!main.intersects(hotbar),
                        "main panel overlaps hotbar for " + anchor + " at " + screenWidth);
                helper.assertTrue(!main.intersects(CastingStylusHudLayout.leftStatusBounds(screenWidth, screenHeight))
                                && !main.intersects(CastingStylusHudLayout.rightStatusBounds(screenWidth, screenHeight)),
                        "main panel overlaps reserved heart/food rows for " + anchor + " at " + screenWidth);
                helper.assertTrue(selector.x() >= margin && selector.right() <= screenWidth - margin
                                && selector.y() >= margin && selector.bottom() <= screenHeight - margin,
                        "selector panel out of bounds for " + anchor + " at " + screenWidth);
                helper.assertTrue(selector.height() == CastingStylusHudLayout.SELECTOR_FULL_HEIGHT,
                        "open selector must have full height for " + anchor + " at " + screenWidth);
                if (anchor.isTop()) {
                    helper.assertTrue(!open.selectorAbove(),
                            "top anchor " + anchor + " should open selector below");
                } else {
                    helper.assertTrue(open.selectorAbove(),
                            "non-top anchor " + anchor + " should open selector above");
                }
            }
        }

        // 3. Extreme offsets are clamped fully on screen and still avoid the hotbar.
        int[] extremeOffsets = {-1024, -500, 500, 1024};
        for (int ox : extremeOffsets) {
            for (int oy : extremeOffsets) {
                CastingStylusHudLayout.Layout layout = CastingStylusHudLayout.compute(
                        640, 360, CastingStylusHudLayout.Anchor.BOTTOM_RIGHT, ox, oy, 1.0F);
                CastingStylusHudLayout.Rect main = layout.mainPanel();
                CastingStylusHudLayout.Rect selector = layout.selectorPanel();
                CastingStylusHudLayout.Rect hotbar = CastingStylusHudLayout.hotbarBounds(640, 360);
                helper.assertTrue(main.x() >= margin && main.right() <= 640 - margin
                                && main.y() >= margin && main.bottom() <= 360 - margin,
                        "extreme offset main panel must clamp on screen for (" + ox + "," + oy + ")");
                helper.assertTrue(!main.intersects(hotbar),
                        "extreme offset main panel must avoid hotbar for (" + ox + "," + oy + ")");
                helper.assertTrue(selector.x() >= margin && selector.right() <= 640 - margin
                                && selector.y() >= margin && selector.bottom() <= 360 - margin,
                        "extreme offset selector must clamp on screen for (" + ox + "," + oy + ")");
            }
        }

        // 4. Main panel, bars, and lens row stay at identical coordinates when selector is closed, half-open, and open.
        for (CastingStylusHudLayout.Anchor anchor : CastingStylusHudLayout.Anchor.values()) {
            CastingStylusHudLayout.Layout closed = CastingStylusHudLayout.compute(
                    640, 360, anchor, 0, 0, 0.0F);
            CastingStylusHudLayout.Layout half = CastingStylusHudLayout.compute(
                    640, 360, anchor, 0, 0, 0.5F);
            CastingStylusHudLayout.Layout open = CastingStylusHudLayout.compute(
                    640, 360, anchor, 0, 0, 1.0F);
            helper.assertTrue(closed.mainPanel().equals(half.mainPanel())
                            && closed.mainPanel().equals(open.mainPanel()),
                    "main panel moved while selector opened for " + anchor);
            helper.assertTrue(closed.solarTextY() == half.solarTextY() && closed.solarTextY() == open.solarTextY()
                            && closed.solarBarY() == half.solarBarY() && closed.solarBarY() == open.solarBarY()
                            && closed.lunarTextY() == half.lunarTextY() && closed.lunarTextY() == open.lunarTextY()
                            && closed.lunarBarY() == half.lunarBarY() && closed.lunarBarY() == open.lunarBarY()
                            && closed.lensRowY() == half.lensRowY() && closed.lensRowY() == open.lensRowY(),
                    "row coordinates moved while selector opened for " + anchor);
            helper.assertTrue(closed.selectorPanel().height() == 0,
                    "closed selector must have zero height");
            helper.assertTrue(half.selectorPanel().height() > 0
                            && half.selectorPanel().height() < open.selectorPanel().height(),
                    "half-open selector must interpolate height");
            helper.assertTrue(closed.selectorAbove() == open.selectorAbove()
                            && half.selectorAbove() == open.selectorAbove(),
                    "selector open direction must not flip during animation for " + anchor);
        }

        // 5. Row spacing: visible 4 px gap between Solar bar and Lunar text, and between Lunar bar and lens row.
        CastingStylusHudLayout.Layout spacing = CastingStylusHudLayout.compute(
                640, 360, CastingStylusHudLayout.Anchor.BOTTOM_RIGHT, 0, 0, 0.0F);
        int solarToLunarGap = spacing.lunarTextY() - (spacing.solarBarY() + CastingStylusHudLayout.BAR_HEIGHT);
        int lunarToLensGap = spacing.lensRowY() - (spacing.lunarBarY() + CastingStylusHudLayout.BAR_HEIGHT);
        helper.assertTrue(solarToLunarGap == 4,
                "expected 4 px gap between solar bar and lunar text, got " + solarToLunarGap);
        helper.assertTrue(lunarToLensGap == 4,
                "expected 4 px gap between lunar bar and lens row, got " + lunarToLensGap);
        helper.assertTrue(solarToLunarGap == lunarToLensGap,
                "inter-row gaps must be equal");

        helper.succeed();
    }

    public static void actionHintsLayoutInvariants(GameTestHelper helper) {
        int[][] sizes = {{320, 240}, {427, 240}, {640, 360}, {960, 540}};
        int margin = CastingStylusHudLayout.EDGE_MARGIN;
        int sampleHintsHeight = CastingStylusHudLayout.MERGED_HINTS_HEIGHT;

        // 1. Default separate position (bottom left, clear of hotbar, offhand, main HUD, selector, and chat input line).
        for (int[] size : sizes) {
            int w = size[0];
            int h = size[1];
            int maxHintsW = CastingStylusHudLayout.separateHintsMaxWidth(
                    w, h, CastingStylusHudLayout.Anchor.BOTTOM_RIGHT, 0, 0,
                    CastingStylusHudLayout.DEFAULT_HINTS_ANCHOR, 0, CastingStylusHudLayout.DEFAULT_HINTS_Y);
            CastingStylusHudLayout.Layout layout = CastingStylusHudLayout.compute(
                    w, h, CastingStylusHudLayout.Anchor.BOTTOM_RIGHT, 0, 0, 1.0F,
                    true, false,
                    CastingStylusHudLayout.DEFAULT_HINTS_ANCHOR, 0, CastingStylusHudLayout.DEFAULT_HINTS_Y,
                    maxHintsW, sampleHintsHeight);
            CastingStylusHudLayout.Rect hints = layout.hintsPanel();
            CastingStylusHudLayout.Rect hotbar = CastingStylusHudLayout.hotbarBounds(w, h);
            helper.assertTrue(!hints.isEmpty(), "default separate hints must be visible at " + w + "x" + h);
            helper.assertTrue(layout.mergedHintsArea().isEmpty(), "separate mode must not reserve merged area");
            helper.assertTrue(hints.x() == margin, "default hints must sit at left margin at " + w + "x" + h);
            helper.assertTrue(hints.right() <= w - margin && hints.y() >= margin && hints.bottom() <= h - margin,
                    "default hints out of screen at " + w + "x" + h);
            helper.assertTrue(!hints.intersects(hotbar),
                    "default hints must not overlap hotbar/offhand at " + w + "x" + h);
            helper.assertTrue(!hints.intersects(CastingStylusHudLayout.leftStatusBounds(w, h))
                            && !hints.intersects(CastingStylusHudLayout.rightStatusBounds(w, h)),
                    "default hints must not overlap reserved heart/food rows at " + w + "x" + h);
            helper.assertTrue(hints.right() <= CastingStylusHudLayout.leftStatusBounds(w, h).x()
                            - CastingStylusHudLayout.VANILLA_GAP
                            || hints.bottom() <= CastingStylusHudLayout.leftStatusBounds(w, h).y()
                            - CastingStylusHudLayout.VANILLA_GAP,
                    "default hints must wrap left of the hearts or sit above the reserved rows at " + w + "x" + h);
            helper.assertTrue(!hints.intersects(layout.mainPanel()),
                    "default hints must not overlap main panel at " + w + "x" + h);
            helper.assertTrue(!hints.intersects(layout.selectorPanel()),
                    "default hints must not overlap open selector at " + w + "x" + h);
            helper.assertTrue(hints.bottom() <= h - CastingStylusHudLayout.CHAT_INPUT_CLEARANCE,
                    "default hints must leave chat input line free at " + w + "x" + h);
        }

        // 2. All anchors in both separate and merged modes stay inside screen and avoid hotbar / overlaps.
        for (CastingStylusHudLayout.Anchor anchor : CastingStylusHudLayout.Anchor.values()) {
            for (int[] size : sizes) {
                int w = size[0];
                int h = size[1];
                CastingStylusHudLayout.Rect hotbar = CastingStylusHudLayout.hotbarBounds(w, h);

                // Separate mode
                CastingStylusHudLayout.Layout sep = CastingStylusHudLayout.compute(
                        w, h, anchor, 0, 0, 1.0F,
                        true, false, anchor, 0, 0,
                        CastingStylusHudLayout.HINTS_MAX_WIDTH, sampleHintsHeight);
                CastingStylusHudLayout.Rect sepHints = sep.hintsPanel();
                helper.assertTrue(!sepHints.isEmpty(), "separate hints empty for " + anchor + " at " + w + "x" + h);
                helper.assertTrue(sepHints.x() >= margin && sepHints.right() <= w - margin
                                && sepHints.y() >= margin && sepHints.bottom() <= h - margin,
                        "separate hints out of bounds for " + anchor + " at " + w + "x" + h);
                helper.assertTrue(!sepHints.intersects(hotbar),
                        "separate hints overlap hotbar for " + anchor + " at " + w + "x" + h);
                helper.assertTrue(!sepHints.intersects(CastingStylusHudLayout.leftStatusBounds(w, h))
                                && !sepHints.intersects(CastingStylusHudLayout.rightStatusBounds(w, h)),
                        "separate hints overlap reserved heart/food rows for " + anchor + " at " + w + "x" + h);
                helper.assertTrue(!sepHints.intersects(sep.mainPanel()),
                        "separate hints overlap main panel for same anchor " + anchor + " at " + w + "x" + h);

                // Merged mode
                CastingStylusHudLayout.Layout merged = CastingStylusHudLayout.compute(
                        w, h, anchor, 0, 0, 1.0F,
                        true, true, CastingStylusHudLayout.Anchor.TOP_LEFT, 500, -500,
                        180, sampleHintsHeight);
                CastingStylusHudLayout.Rect main = merged.mainPanel();
                CastingStylusHudLayout.Rect sel = merged.selectorPanel();
                CastingStylusHudLayout.Rect area = merged.mergedHintsArea();
                helper.assertTrue(merged.hintsPanel().isEmpty(), "merged mode must not place separate panel");
                helper.assertTrue(!area.isEmpty(), "merged hints area must be present for " + anchor);
                helper.assertTrue(main.x() >= margin && main.right() <= w - margin
                                && main.y() >= margin && main.bottom() <= h - margin,
                        "merged main panel out of bounds for " + anchor + " at " + w + "x" + h);
                helper.assertTrue(!main.intersects(hotbar),
                        "merged main panel overlaps hotbar for " + anchor + " at " + w + "x" + h);
                helper.assertTrue(!main.intersects(CastingStylusHudLayout.leftStatusBounds(w, h))
                                && !main.intersects(CastingStylusHudLayout.rightStatusBounds(w, h)),
                        "merged main panel overlaps reserved heart/food rows for " + anchor + " at " + w + "x" + h);
                helper.assertTrue(sel.x() >= margin && sel.right() <= w - margin
                                && sel.y() >= margin && sel.bottom() <= h - margin,
                        "merged selector out of bounds for " + anchor + " at " + w + "x" + h);
                helper.assertTrue(!sel.intersects(area),
                        "merged selector overlaps hints area for " + anchor + " at " + w + "x" + h);
                helper.assertTrue(area.x() == main.x() + CastingStylusHudLayout.PADDING
                                && area.right() <= main.right() - CastingStylusHudLayout.PADDING
                                && area.bottom() <= main.bottom() - CastingStylusHudLayout.PADDING,
                        "merged hints area must sit aligned inside main panel for " + anchor + " at " + w + "x" + h);
                helper.assertTrue(area.y() == merged.lensRowY() + CastingStylusHudLayout.LENS_ROW_HEIGHT
                                + CastingStylusHudLayout.HINTS_DIVIDER_GAP,
                        "merged hints area must sit directly below lens row for " + anchor);

                // Merged mode ignores separate hint anchor/offsets.
                CastingStylusHudLayout.Layout mergedIgnored = CastingStylusHudLayout.compute(
                        w, h, anchor, 0, 0, 1.0F,
                        true, true, CastingStylusHudLayout.Anchor.BOTTOM_CENTER, -300, 300,
                        180, sampleHintsHeight);
                helper.assertTrue(merged.mainPanel().equals(mergedIgnored.mainPanel())
                                && merged.mergedHintsArea().equals(mergedIgnored.mergedHintsArea()),
                        "merged mode must ignore separate hint position options");
            }
        }

        // 3. Bottom anchor grows upward in merged mode (keeps bottom edge fixed).
        CastingStylusHudLayout.Layout offBottom = CastingStylusHudLayout.compute(
                640, 360, CastingStylusHudLayout.Anchor.BOTTOM_RIGHT, 0, 0, 0.0F,
                false, true, CastingStylusHudLayout.DEFAULT_HINTS_ANCHOR, 0, 0, 0, 0);
        CastingStylusHudLayout.Layout mergedBottom = CastingStylusHudLayout.compute(
                640, 360, CastingStylusHudLayout.Anchor.BOTTOM_RIGHT, 0, 0, 0.0F,
                true, true, CastingStylusHudLayout.DEFAULT_HINTS_ANCHOR, 0, 0, 180, sampleHintsHeight);
        helper.assertTrue(mergedBottom.mainPanel().bottom() == offBottom.mainPanel().bottom(),
                "merged bottom anchor must keep bottom edge fixed");
        helper.assertTrue(mergedBottom.mainPanel().y() < offBottom.mainPanel().y(),
                "merged bottom anchor must grow upward");

        // 4. Merged main part and rows stay completely fixed when hints change or temporarily clear.
        int[][] hintSizes = {{0, 0}, {100, 9}, {160, 18}, {192, 27}};
        CastingStylusHudLayout.Layout baseline = CastingStylusHudLayout.compute(
                640, 360, CastingStylusHudLayout.Anchor.BOTTOM_RIGHT, 0, 0, 0.0F,
                true, true, CastingStylusHudLayout.DEFAULT_HINTS_ANCHOR, 0, 0,
                hintSizes[0][0], hintSizes[0][1]);
        for (int[] hs : hintSizes) {
            CastingStylusHudLayout.Layout candidate = CastingStylusHudLayout.compute(
                    640, 360, CastingStylusHudLayout.Anchor.BOTTOM_RIGHT, 0, 0, 0.0F,
                    true, true, CastingStylusHudLayout.DEFAULT_HINTS_ANCHOR, 0, 0, hs[0], hs[1]);
            helper.assertTrue(baseline.mainPanel().equals(candidate.mainPanel())
                            && baseline.mergedHintsArea().equals(candidate.mergedHintsArea())
                            && baseline.solarTextY() == candidate.solarTextY()
                            && baseline.solarBarY() == candidate.solarBarY()
                            && baseline.lunarTextY() == candidate.lunarTextY()
                            && baseline.lunarBarY() == candidate.lunarBarY()
                            && baseline.lensRowY() == candidate.lensRowY(),
                    "merged HUD shifted when hints changed to " + hs[0] + "x" + hs[1]);
        }

        // 5. Hints off leaves no panel and no reserved gap even when merged is enabled.
        for (boolean mergedFlag : new boolean[]{false, true}) {
            CastingStylusHudLayout.Layout off = CastingStylusHudLayout.compute(
                    640, 360, CastingStylusHudLayout.Anchor.BOTTOM_RIGHT, 0, 0, 0.0F,
                    false, mergedFlag, CastingStylusHudLayout.DEFAULT_HINTS_ANCHOR, 0, 0, 180, sampleHintsHeight);
            helper.assertTrue(off.hintsPanel().isEmpty() && off.mergedHintsArea().isEmpty(),
                    "hints off must produce empty hint rects for merged=" + mergedFlag);
            helper.assertTrue(off.mainPanel().width() == CastingStylusHudLayout.PANEL_WIDTH
                            && off.mainPanel().height() == CastingStylusHudLayout.MAIN_HEIGHT,
                    "hints off must leave no reserved gap for merged=" + mergedFlag);
        }

        // 6. Vanilla status rows: hints wrap to the free width left of the hearts at 427x240, user-set
        // offsets are respected, and a panel too wide for the free side lifts above the reserved rows.
        int smallW = 427;
        int smallH = 240;
        int wrappedW = CastingStylusHudLayout.separateHintsMaxWidth(
                smallW, smallH, CastingStylusHudLayout.Anchor.BOTTOM_RIGHT, 0, 0,
                CastingStylusHudLayout.DEFAULT_HINTS_ANCHOR, 0, CastingStylusHudLayout.DEFAULT_HINTS_Y);
        int freeLeftW = CastingStylusHudLayout.leftStatusBounds(smallW, smallH).x()
                - CastingStylusHudLayout.VANILLA_GAP - margin;
        helper.assertTrue(wrappedW == freeLeftW,
                "default hints at 427x240 must wrap to the free width left of the hearts, got " + wrappedW
                        + " expected " + freeLeftW);
        CastingStylusHudLayout.Layout wrapped = CastingStylusHudLayout.compute(
                smallW, smallH, CastingStylusHudLayout.Anchor.BOTTOM_RIGHT, 0, 0, 1.0F,
                true, false, CastingStylusHudLayout.DEFAULT_HINTS_ANCHOR, 0, CastingStylusHudLayout.DEFAULT_HINTS_Y,
                wrappedW, sampleHintsHeight);
        helper.assertTrue(wrapped.hintsPanel().right()
                        <= CastingStylusHudLayout.leftStatusBounds(smallW, smallH).x() - CastingStylusHudLayout.VANILLA_GAP,
                "wrapped hints must end left of the reserved heart rows at 427x240");
        helper.assertTrue(!wrapped.hintsPanel().intersects(CastingStylusHudLayout.hotbarBounds(smallW, smallH)),
                "wrapped hints must not overlap the hotbar at 427x240");

        // User Y above the reserved rows: no wrapping needed and the offset position is kept exactly.
        int raisedW = CastingStylusHudLayout.separateHintsMaxWidth(
                smallW, smallH, CastingStylusHudLayout.Anchor.BOTTOM_RIGHT, 0, 0,
                CastingStylusHudLayout.DEFAULT_HINTS_ANCHOR, 10, -120);
        helper.assertTrue(raisedW == CastingStylusHudLayout.HINTS_MAX_WIDTH,
                "hints raised above the status rows must not be wrapped, got " + raisedW);
        CastingStylusHudLayout.Layout raised = CastingStylusHudLayout.compute(
                smallW, smallH, CastingStylusHudLayout.Anchor.BOTTOM_RIGHT, 0, 0, 0.0F,
                true, false, CastingStylusHudLayout.DEFAULT_HINTS_ANCHOR, 10, -120,
                CastingStylusHudLayout.HINTS_MAX_WIDTH, sampleHintsHeight);
        helper.assertTrue(raised.hintsPanel().x() == margin + 10
                        && raised.hintsPanel().bottom() == smallH - margin - 120,
                "user-set hints X/Y above the status rows must be respected at 427x240");

        // Too wide for the free side (direct wide panel on a narrow screen): lift above the reserved rows.
        CastingStylusHudLayout.Layout lifted = CastingStylusHudLayout.compute(
                240, smallH, CastingStylusHudLayout.Anchor.TOP_LEFT, 0, 0, 0.0F,
                true, false, CastingStylusHudLayout.DEFAULT_HINTS_ANCHOR, 0, CastingStylusHudLayout.DEFAULT_HINTS_Y,
                CastingStylusHudLayout.HINTS_MAX_WIDTH, sampleHintsHeight);
        helper.assertTrue(!lifted.hintsPanel().intersects(CastingStylusHudLayout.leftStatusBounds(240, smallH))
                        && !lifted.hintsPanel().intersects(CastingStylusHudLayout.rightStatusBounds(240, smallH))
                        && !lifted.hintsPanel().intersects(CastingStylusHudLayout.hotbarBounds(240, smallH)),
                "oversized hints on a narrow screen must lift above the reserved rows");
        helper.assertTrue(lifted.hintsPanel().bottom()
                        == smallH - CastingStylusHudLayout.RIGHT_STATUS_TOP_OFFSET - CastingStylusHudLayout.VANILLA_GAP,
                "lifted hints must sit exactly above the reserved right status rows");

        // The main panel at the default bottom-right anchor lifts above the food/air rows at 427x240
        // (its reserved zone is fixed, so armor or heart-row changes cannot move it).
        CastingStylusHudLayout.Layout smallMain = CastingStylusHudLayout.compute(
                smallW, smallH, CastingStylusHudLayout.Anchor.BOTTOM_RIGHT, 0, 0, 0.0F);
        helper.assertTrue(smallMain.mainPanel().bottom()
                        == smallH - CastingStylusHudLayout.RIGHT_STATUS_TOP_OFFSET - CastingStylusHudLayout.VANILLA_GAP,
                "main panel at 427x240 must sit above the reserved food/air rows");

        helper.succeed();
    }

    public static void actionPlanRows(GameTestHelper helper) {
        // No lens: hints how to choose a lens + controls, and optional sip.
        assertPlan(helper, CastingStylusActionPlan.plan(null, StylusLightMode.SOLAR, Context.basic(true)),
                List.of(Row.ok(Action.NO_LENS), Row.ok(Action.CONTROLS)), "no lens");
        assertPlan(helper, CastingStylusActionPlan.plan(null, StylusLightMode.LUNAR,
                        new Context(false, false, true, TargetBlock.NONE, false)),
                List.of(Row.ok(Action.NO_LENS), Row.ok(Action.SIP_LIGHT), Row.ok(Action.CONTROLS)), "no lens with sip");

        // Cleaving Solar / Lunar, with and without light.
        assertPlan(helper, CastingStylusActionPlan.plan(StylusLensKind.CLEAVING, StylusLightMode.SOLAR, Context.basic(true)),
                List.of(Row.ok(Action.MINE_SMELT), Row.ok(Action.CONTROLS)), "cleaving solar");
        assertPlan(helper, CastingStylusActionPlan.plan(StylusLensKind.CLEAVING, StylusLightMode.LUNAR, Context.basic(false)),
                List.of(Row.action(Action.MINE_SILK, false), Row.ok(Action.CONTROLS)), "cleaving lunar no light");

        // Searing Solar / Lunar, with and without light.
        assertPlan(helper, CastingStylusActionPlan.plan(StylusLensKind.SEARING, StylusLightMode.SOLAR, Context.basic(true)),
                List.of(Row.ok(Action.FIRE_LANCE), Row.ok(Action.CONTROLS)), "searing solar");
        assertPlan(helper, CastingStylusActionPlan.plan(StylusLensKind.SEARING, StylusLightMode.LUNAR, Context.basic(false)),
                List.of(Row.action(Action.FIRE_CRESCENTS, false), Row.ok(Action.CONTROLS)), "searing lunar no light");

        // Mending Solar: ray vs self-heal light, and sip shadows Crouch+Right-Click self-heal.
        assertPlan(helper, CastingStylusActionPlan.plan(StylusLensKind.MENDING, StylusLightMode.SOLAR, Context.basic(true)),
                List.of(Row.ok(Action.MEND), Row.ok(Action.HEAL_SELF), Row.ok(Action.CONTROLS)), "mending solar");
        assertPlan(helper, CastingStylusActionPlan.plan(StylusLensKind.MENDING, StylusLightMode.SOLAR,
                        new Context(true, false, false, TargetBlock.NONE, false)),
                List.of(Row.ok(Action.MEND), Row.action(Action.HEAL_SELF, false), Row.ok(Action.CONTROLS)),
                "mending solar ray only light");
        assertPlan(helper, CastingStylusActionPlan.plan(StylusLensKind.MENDING, StylusLightMode.SOLAR,
                        new Context(true, true, true, TargetBlock.NONE, false)),
                List.of(Row.ok(Action.MEND), Row.ok(Action.SIP_LIGHT), Row.ok(Action.CONTROLS)), "mending solar with sip");
        assertPlan(helper, CastingStylusActionPlan.plan(StylusLensKind.MENDING, StylusLightMode.LUNAR, Context.basic(false)),
                List.of(Row.action(Action.WITHER, false), Row.ok(Action.CONTROLS)), "mending lunar no light");

        // Verdure Solar / Lunar.
        assertPlan(helper, CastingStylusActionPlan.plan(StylusLensKind.VERDURE, StylusLightMode.SOLAR, Context.basic(true)),
                List.of(Row.ok(Action.GROW_PLANTS), Row.ok(Action.CONTROLS)), "verdure solar");
        assertPlan(helper, CastingStylusActionPlan.plan(StylusLensKind.VERDURE, StylusLightMode.LUNAR, Context.basic(false)),
                List.of(Row.action(Action.HARVEST_CROPS, false), Row.ok(Action.CONTROLS)), "verdure lunar no light");

        // Illumination Solar / Lunar, and sip shadows Crouch+Right-Click mid-air.
        assertPlan(helper, CastingStylusActionPlan.plan(StylusLensKind.ILLUMINATION, StylusLightMode.SOLAR, Context.basic(true)),
                List.of(Row.ok(Action.PLACE_MOTE), Row.ok(Action.PLACE_MOTE_AIR), Row.ok(Action.CONTROLS)), "illumination solar");
        assertPlan(helper, CastingStylusActionPlan.plan(StylusLensKind.ILLUMINATION, StylusLightMode.SOLAR,
                        new Context(false, false, true, TargetBlock.NONE, false)),
                List.of(Row.action(Action.PLACE_MOTE, false), Row.ok(Action.SIP_LIGHT), Row.ok(Action.CONTROLS)),
                "illumination solar with sip");
        assertPlan(helper, CastingStylusActionPlan.plan(StylusLensKind.ILLUMINATION, StylusLightMode.LUNAR, Context.basic(true)),
                List.of(Row.ok(Action.REVEAL_PULSE), Row.ok(Action.CONTROLS)), "illumination lunar");

        // Passage Solar (not aiming, aiming, with sip) and Lunar.
        assertPlan(helper, CastingStylusActionPlan.plan(StylusLensKind.PASSAGE, StylusLightMode.SOLAR, Context.basic(true)),
                List.of(Row.ok(Action.ANCHOR_CHOOSE), Row.ok(Action.CONTROLS)), "passage solar not aiming");
        assertPlan(helper, CastingStylusActionPlan.plan(StylusLensKind.PASSAGE, StylusLightMode.SOLAR,
                        new Context(true, true, false, TargetBlock.NONE, true)),
                List.of(Row.ok(Action.ANCHOR_STEP), Row.ok(Action.ANCHOR_CHOOSE), Row.ok(Action.CONTROLS)),
                "passage solar aiming");
        assertPlan(helper, CastingStylusActionPlan.plan(StylusLensKind.PASSAGE, StylusLightMode.SOLAR,
                        new Context(false, false, true, TargetBlock.NONE, true)),
                List.of(Row.action(Action.ANCHOR_STEP, false), Row.ok(Action.SIP_LIGHT), Row.ok(Action.CONTROLS)),
                "passage solar with sip shadows choose");
        assertPlan(helper, CastingStylusActionPlan.plan(StylusLensKind.PASSAGE, StylusLightMode.LUNAR, Context.basic(false)),
                List.of(Row.action(Action.BLINK, false), Row.ok(Action.CONTROLS)), "passage lunar no light");

        // Warding Solar / Lunar on none, sealable and sealed blocks (unseal is free even without light).
        assertPlan(helper, CastingStylusActionPlan.plan(StylusLensKind.WARDING, StylusLightMode.SOLAR, Context.basic(true)),
                List.of(Row.ok(Action.BLINDING_FLARE), Row.ok(Action.CONTROLS)), "warding solar");
        assertPlan(helper, CastingStylusActionPlan.plan(StylusLensKind.WARDING, StylusLightMode.LUNAR,
                        new Context(true, true, false, TargetBlock.NONE, false)),
                List.of(Row.ok(Action.CONTROLS)), "warding lunar air");
        assertPlan(helper, CastingStylusActionPlan.plan(StylusLensKind.WARDING, StylusLightMode.LUNAR,
                        new Context(true, true, false, TargetBlock.SEALABLE, false)),
                List.of(Row.ok(Action.SEAL_BLOCK), Row.ok(Action.CONTROLS)), "warding lunar sealable");
        assertPlan(helper, CastingStylusActionPlan.plan(StylusLensKind.WARDING, StylusLightMode.LUNAR,
                        new Context(false, false, false, TargetBlock.SEALABLE, false)),
                List.of(Row.action(Action.SEAL_BLOCK, false), Row.ok(Action.CONTROLS)), "warding lunar sealable no light");
        assertPlan(helper, CastingStylusActionPlan.plan(StylusLensKind.WARDING, StylusLightMode.LUNAR,
                        new Context(false, false, false, TargetBlock.SEALED, false)),
                List.of(Row.ok(Action.UNSEAL_BLOCK), Row.ok(Action.CONTROLS)), "warding lunar sealed no light");

        // Every lens x mode keeps CONTROLS last and stays within 4 rows.
        for (StylusLensKind lens : StylusLensKind.values()) {
            for (StylusLightMode mode : StylusLightMode.values()) {
                List<Row> rows = CastingStylusActionPlan.plan(lens, mode,
                        new Context(true, true, true, TargetBlock.SEALABLE, true));
                helper.assertTrue(rows.size() <= 4, "too many rows for " + lens + "/" + mode + ": " + rows);
                helper.assertTrue(rows.getLast().action() == Action.CONTROLS,
                        "CONTROLS must be last for " + lens + "/" + mode);
            }
        }

        helper.succeed();
    }

    private static void assertPlan(GameTestHelper helper, List<Row> actual, List<Row> expected, String label) {
        helper.assertTrue(actual.equals(expected), label + ": expected " + expected + ", got " + actual);
    }

    public static void pouchLayout(GameTestHelper helper) {
        LensPouchMenu.Box pouch = LensPouchMenu.pouchPanel();
        LensPouchMenu.Box inner = LensPouchMenu.pouchInner();
        LensPouchMenu.Box title = LensPouchMenu.titleBand();
        LensPouchMenu.Box button = LensPouchMenu.autoSlipButton();
        LensPouchMenu.Box gap = LensPouchMenu.gapStrip();
        LensPouchMenu.Box inventory = LensPouchMenu.inventoryPanel();

        helper.assertTrue(inner.x() == LensPouchMenu.PANEL_BORDER && inner.y() == LensPouchMenu.PANEL_BORDER,
                "pouch inner inset matches panel border");
        helper.assertTrue(pouch.contains(title), "title inside pouch panel");
        helper.assertTrue(inner.contains(title), "title inside pouch frame");
        helper.assertTrue(pouch.contains(button), "auto-slip button inside pouch panel");
        helper.assertTrue(inner.contains(button), "auto-slip button inside pouch frame");
        helper.assertTrue(!title.overlaps(button), "title does not overlap auto-slip button");
        helper.assertTrue(button.x() - title.right() == LensPouchMenu.TITLE_BUTTON_GAP,
                "title leaves gap before auto-slip button");
        helper.assertTrue(title.x() + title.right() == LensPouchMenu.WIDTH,
                "title cartouche centred horizontally on pouch panel");

        // Button has equal padding to the inner top and right edges of the frame.
        helper.assertTrue(button.y() - inner.y() == LensPouchMenu.BUTTON_PADDING,
                "button top padding matches constant");
        helper.assertTrue(inner.right() - button.right() == LensPouchMenu.BUTTON_PADDING,
                "button right padding matches constant");

        // Vertical spacing above title, between title and slots, and below slots are equal.
        int spaceAboveTitle = title.y() - inner.y();
        int spaceTitleToSlots = LensPouchMenu.POUCH_FRAME_Y - title.bottom();
        int spaceBelowSlots = inner.bottom() - (LensPouchMenu.POUCH_FRAME_Y + LensPouchMenu.SLOT_SIZE);
        helper.assertTrue(spaceAboveTitle == spaceTitleToSlots && spaceTitleToSlots == spaceBelowSlots,
                "vertical spacing must match: above=" + spaceAboveTitle
                        + " middle=" + spaceTitleToSlots + " below=" + spaceBelowSlots);

        // 18 px free space left and right of the nine pouch slots inside the frame.
        int leftSpace = LensPouchMenu.POUCH_FRAME_X - inner.x();
        int rightSpace = inner.right() - (LensPouchMenu.POUCH_FRAME_X + LensPouchMenu.SLOTS * LensPouchMenu.SLOT_SIZE);
        helper.assertTrue(leftSpace == LensPouchMenu.SLOT_SIZE && rightSpace == LensPouchMenu.SLOT_SIZE,
                "expected 18 px side space inside frame, got left=" + leftSpace + " right=" + rightSpace);

        // Player inventory panel is centred below pouch panel, and gap strip matches it.
        helper.assertTrue(inventory.x() == pouch.width() - inventory.right(),
                "inventory panel centred below pouch panel");
        helper.assertTrue(inventory.y() == pouch.bottom() + LensPouchMenu.PANEL_GAP,
                "inventory panel sits below pouch panel after gap");
        helper.assertTrue(gap.x() == inventory.x() && gap.width() == inventory.width()
                && gap.y() == pouch.bottom() && gap.bottom() == inventory.y(),
                "gap strip aligns with inventory panel between the two panels");

        // Check every actual slot created by LensPouchMenu.
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getInventory().setItem(4, new ItemStack(ItemRegistry.LENS_POUCH.get()));
        LensPouchMenu menu = new LensPouchMenu(1, player.getInventory(), 4);
        helper.assertTrue(menu.slots.size() == LensPouchMenu.SLOTS + 36, "unexpected slot count: " + menu.slots.size());
        for (int i = 0; i < LensPouchMenu.SLOTS; i++) {
            Slot slot = menu.slots.get(i);
            LensPouchMenu.Box frame = new LensPouchMenu.Box(slot.x - LensPouchMenu.ITEM_OFFSET,
                    slot.y - LensPouchMenu.ITEM_OFFSET, LensPouchMenu.SLOT_SIZE, LensPouchMenu.SLOT_SIZE);
            helper.assertTrue(inner.contains(frame), "pouch slot " + i + " frame outside pouch inner area");
            helper.assertTrue(!frame.overlaps(title), "pouch slot " + i + " overlaps title");
            helper.assertTrue(!frame.overlaps(button), "pouch slot " + i + " overlaps auto-slip button");
            // Aligns with the corresponding inventory column directly below.
            Slot invSlot = menu.slots.get(LensPouchMenu.SLOTS + i);
            Slot hotbarSlot = menu.slots.get(LensPouchMenu.SLOTS + 27 + i);
            helper.assertTrue(slot.x == invSlot.x && slot.x == hotbarSlot.x,
                    "pouch column " + i + " must align with inventory and hotbar columns");
        }
        for (int i = LensPouchMenu.SLOTS; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            LensPouchMenu.Box frame = new LensPouchMenu.Box(slot.x - LensPouchMenu.ITEM_OFFSET,
                    slot.y - LensPouchMenu.ITEM_OFFSET, LensPouchMenu.SLOT_SIZE, LensPouchMenu.SLOT_SIZE);
            helper.assertTrue(inventory.contains(frame), "player slot " + i + " frame outside inventory panel");
        }

        // Click outline covers both panels and gap strip, and excludes space beside inventory panel.
        helper.assertTrue(LensPouchMenu.contains(pouch.x() + 1, pouch.y() + 1), "pouch panel inside click area");
        helper.assertTrue(LensPouchMenu.contains(gap.x() + 1, gap.y() + 1), "gap strip inside click area");
        helper.assertTrue(LensPouchMenu.contains(inventory.x() + 1, inventory.y() + 1), "inventory inside click area");
        helper.assertTrue(!LensPouchMenu.contains(1, inventory.y() + 1), "left of inventory outside click area");
        helper.assertTrue(!LensPouchMenu.contains(pouch.right() - 1, inventory.y() + 1), "right of inventory outside click area");

        helper.succeed();
    }
}


