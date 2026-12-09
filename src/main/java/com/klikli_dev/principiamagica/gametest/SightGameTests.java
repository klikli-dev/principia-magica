// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.readings.Readings;
import com.klikli_dev.principiamagica.content.readings.Readings.ReadResult;
import com.klikli_dev.principiamagica.content.sight.SightReading;
import com.klikli_dev.principiamagica.network.messages.MessageSightRead;
import com.klikli_dev.principiamagica.network.messages.MessageSightRead.Target.BlockTarget;
import com.klikli_dev.principiamagica.network.messages.MessageSightRead.Target.EntityTarget;
import com.klikli_dev.principiamagica.network.messages.MessageSightRead.Target.SlotTarget;
import com.klikli_dev.principiamagica.registry.MobEffectRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.Optional;

/**
 * Tests of the server side of a sight reading: the Sight effect, the reach, the slots of the open menu, and the message that carries a reading.
 * The players are survival players, see {@link ReadingsGameTests#survivalPlayer}.
 */
public class SightGameTests {

    /**
     * The first slot of the hotbar in the inventory menu of a player.
     */
    private static final int HOTBAR_SLOT = 36;

    /**
     * A block and an item entity near the player, relative to the test structure.
     */
    private static final BlockPos NEAR = new BlockPos(2, 2, 2);

    public static void readNeedsSight(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        player.getInventory().setItem(0, new ItemStack(Items.OAK_LOG));
        Optional<ReadResult> result = SightReading.read(player, slotTarget(player, HOTBAR_SLOT));
        helper.assertTrue(result.isEmpty(), "A player without the Sight should be refused, got " + result);
        helper.assertTrue(!Readings.isRead(player, Items.OAK_LOG), "A refused reading should record nothing");
        helper.succeed();
    }

    public static void readSlotOfOpenMenu(GameTestHelper helper) {
        ServerPlayer player = withSight(helper);
        player.getInventory().setItem(0, new ItemStack(Items.OAK_LOG));
        assertRead(helper, SightReading.read(player, slotTarget(player, HOTBAR_SLOT)), ReadResult.NEW, "A log in the open menu should be read");
        helper.assertTrue(Readings.isRead(player, Items.OAK_LOG), "Reading the log in the open menu should record it");
        helper.succeed();
    }

    public static void readRefusesOtherContainer(GameTestHelper helper) {
        ServerPlayer player = withSight(helper);
        player.getInventory().setItem(0, new ItemStack(Items.OAK_LOG));
        SlotTarget wrong = new SlotTarget(player.containerMenu.containerId + 1, HOTBAR_SLOT);
        helper.assertTrue(SightReading.read(player, wrong).isEmpty(), "A slot of a menu that is not open should be refused");
        helper.assertTrue(!Readings.isRead(player, Items.OAK_LOG), "A refused reading should record nothing");
        helper.succeed();
    }

    public static void readRefusesBadSlot(GameTestHelper helper) {
        ServerPlayer player = withSight(helper);
        helper.assertTrue(SightReading.read(player, slotTarget(player, -1)).isEmpty(), "A negative slot should be refused");
        helper.assertTrue(SightReading.read(player, slotTarget(player, 999)).isEmpty(), "A slot beyond the menu should be refused");
        helper.succeed();
    }

    public static void readRefusesProfaneSlot(GameTestHelper helper) {
        ServerPlayer player = withSight(helper);
        player.getInventory().setItem(0, new ItemStack(Items.STONE));
        assertRead(helper, SightReading.read(player, slotTarget(player, HOTBAR_SLOT)), ReadResult.PROFANE, "Stone has no offering, so it is profane");
        helper.assertTrue(Readings.data(player).readItems().isEmpty(), "A profane reading should record nothing");
        helper.succeed();
    }

    public static void readNearBlock(GameTestHelper helper) {
        ServerPlayer player = withSight(helper);
        helper.setBlock(NEAR, Blocks.GRAVEL);
        standNear(helper, player, NEAR);
        BlockPos pos = helper.absolutePos(NEAR);
        assertRead(helper, SightReading.read(player, new BlockTarget(pos)), ReadResult.NEW, "A gravel block within reach should be read");
        helper.assertTrue(Readings.isRead(player, Items.GRAVEL), "Reading the gravel block should record gravel");
        helper.succeed();
    }

    public static void readRefusesFarBlock(GameTestHelper helper) {
        ServerPlayer player = withSight(helper);
        helper.setBlock(NEAR, Blocks.GRAVEL);
        standFar(helper, player, NEAR);
        BlockPos pos = helper.absolutePos(NEAR);
        helper.assertTrue(SightReading.read(player, new BlockTarget(pos)).isEmpty(), "A block out of reach should be refused");
        helper.assertTrue(!Readings.isRead(player, Items.GRAVEL), "A refused reading should record nothing");
        helper.succeed();
    }

    public static void readNearItemEntity(GameTestHelper helper) {
        ServerPlayer player = withSight(helper);
        ItemEntity item = dropGravel(helper);
        standNear(helper, player, NEAR);
        assertRead(helper, SightReading.read(player, new EntityTarget(item.getId())), ReadResult.NEW, "An item entity within reach should be read");
        helper.assertTrue(Readings.isRead(player, Items.GRAVEL), "Reading the item entity should record its item");
        helper.succeed();
    }

    public static void readRefusesFarEntity(GameTestHelper helper) {
        ServerPlayer player = withSight(helper);
        ItemEntity item = dropGravel(helper);
        standFar(helper, player, NEAR);
        helper.assertTrue(SightReading.read(player, new EntityTarget(item.getId())).isEmpty(), "An entity out of reach should be refused");
        helper.assertTrue(!Readings.isRead(player, Items.GRAVEL), "A refused reading should record nothing");
        helper.succeed();
    }

    public static void messageReadsOpenSlot(GameTestHelper helper) {
        ServerPlayer player = withSight(helper);
        player.getInventory().setItem(0, new ItemStack(Items.OAK_LOG));
        new MessageSightRead(slotTarget(player, HOTBAR_SLOT)).onServerReceived(helper.getLevel().getServer(), player);
        helper.assertTrue(Readings.isRead(player, Items.OAK_LOG), "The sight read message should read the slot the server resolves");
        helper.succeed();
    }

    /**
     * A survival player with the Sight, with the inventory menu open.
     */
    private static ServerPlayer withSight(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        player.addEffect(new MobEffectInstance(MobEffectRegistry.SIGHT, 200));
        return player;
    }

    private static SlotTarget slotTarget(ServerPlayer player, int slot) {
        return new SlotTarget(player.containerMenu.containerId, slot);
    }

    private static ItemEntity dropGravel(GameTestHelper helper) {
        BlockPos abs = helper.absolutePos(NEAR);
        ItemEntity item = new ItemEntity(helper.getLevel(), abs.getX() + 0.5D, abs.getY(), abs.getZ() + 0.5D, new ItemStack(Items.GRAVEL));
        helper.getLevel().addFreshEntity(item);
        return item;
    }

    /**
     * Puts the player two blocks from the position, well within reach.
     */
    private static void standNear(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        BlockPos abs = helper.absolutePos(pos);
        player.setPos(abs.getX() + 0.5D, abs.getY(), abs.getZ() + 2.5D);
    }

    /**
     * Puts the player forty blocks from the position, out of reach.
     */
    private static void standFar(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        BlockPos abs = helper.absolutePos(pos);
        player.setPos(abs.getX() + 40.5D, abs.getY(), abs.getZ() + 0.5D);
    }

    private static void assertRead(GameTestHelper helper, Optional<ReadResult> result, ReadResult expected, String message) {
        helper.assertTrue(result.isPresent() && result.get() == expected, message + ", it was " + result);
    }
}
