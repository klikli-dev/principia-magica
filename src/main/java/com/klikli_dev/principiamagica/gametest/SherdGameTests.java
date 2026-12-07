// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.lexicon.Lexicon;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselSherds;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Tests of the pottery sherds: every vanilla sherd has its own offering chain, and sherds fired into a storage jar are consumed, read
 * in the Lexicon, and capped at the capacity of the jar.
 */
public class SherdGameTests {

    private static final BlockPos JAR = new BlockPos(3, 2, 3);

    /**
     * The sherds of the vanilla {@code #minecraft:decorated_pot_sherds} tag.
     */
    private static final List<Item> SHERDS = List.of(
            Items.ANGLER_POTTERY_SHERD, Items.ARCHER_POTTERY_SHERD, Items.ARMS_UP_POTTERY_SHERD, Items.BLADE_POTTERY_SHERD,
            Items.BREWER_POTTERY_SHERD, Items.BURN_POTTERY_SHERD, Items.DANGER_POTTERY_SHERD, Items.EXPLORER_POTTERY_SHERD,
            Items.FLOW_POTTERY_SHERD, Items.FRIEND_POTTERY_SHERD, Items.GUSTER_POTTERY_SHERD, Items.HEART_POTTERY_SHERD,
            Items.HEARTBREAK_POTTERY_SHERD, Items.HOWL_POTTERY_SHERD, Items.MINER_POTTERY_SHERD, Items.MOURNER_POTTERY_SHERD,
            Items.PLENTY_POTTERY_SHERD, Items.PRIZE_POTTERY_SHERD, Items.SCRAPE_POTTERY_SHERD, Items.SHEAF_POTTERY_SHERD,
            Items.SHELTER_POTTERY_SHERD, Items.SKULL_POTTERY_SHERD, Items.SNORT_POTTERY_SHERD
    );

    public static void everySherdHasAnOffering(GameTestHelper helper) {
        helper.assertTrue(SHERDS.size() == 23, "The vanilla decorated pot sherd tag has 23 sherds, got " + SHERDS.size());
        for (Item sherd : SHERDS) {
            helper.assertTrue(new ItemStack(sherd).is(ItemTags.DECORATED_POT_SHERDS), sherd + " should be in the decorated pot sherd tag");
            helper.assertTrue(Offerings.get(sherd).isPresent(), sherd + " should have an offering chain, so it is not profane");
        }
        helper.succeed();
    }

    public static void sherdChainsAreUnique(GameTestHelper helper) {
        Set<String> chains = new HashSet<>();
        for (Item sherd : SHERDS) {
            String text = Offerings.get(sherd).orElseThrow().chain().text().getString();
            helper.assertTrue(chains.add(text), sherd + " shares its chain " + text + " with another sherd");
        }
        helper.succeed();
    }

    public static void firingConsumesOneSherdAndReadsIt(GameTestHelper helper) {
        helper.setBlock(JAR, BlockRegistry.STORAGE_JAR.get());
        VesselBlockEntity vessel = (VesselBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(JAR));
        ServerPlayer player = LexiconGameTests.survivalPlayer(helper);
        ItemStack held = new ItemStack(Items.ANGLER_POTTERY_SHERD, 2);

        InteractionResult result = VesselSherds.fire(helper.getLevel(), helper.absolutePos(JAR), vessel, held, player);

        helper.assertTrue(result == InteractionResult.SUCCESS, "Firing a sherd into an empty jar should succeed, got " + result);
        helper.assertTrue(vessel.firedSherds().equals(List.of(Items.ANGLER_POTTERY_SHERD)), "The jar should hold the fired angler sherd, got " + vessel.firedSherds());
        helper.assertTrue(held.getCount() == 1, "Firing should consume one sherd, one should be left, got " + held.getCount());
        helper.assertTrue(Lexicon.isRead(player, Items.ANGLER_POTTERY_SHERD), "Firing a sherd should read it in the lexicon of the player");
        helper.succeed();
    }

    public static void fullJarRefusesMoreSherds(GameTestHelper helper) {
        helper.setBlock(JAR, BlockRegistry.STORAGE_JAR.get());
        VesselBlockEntity vessel = (VesselBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(JAR));
        ServerPlayer player = LexiconGameTests.survivalPlayer(helper);
        ItemStack held = new ItemStack(Items.HEART_POTTERY_SHERD, VesselSherds.CAPACITY + 1);

        for (int i = 0; i < VesselSherds.CAPACITY; i++) {
            InteractionResult result = VesselSherds.fire(helper.getLevel(), helper.absolutePos(JAR), vessel, held, player);
            helper.assertTrue(result == InteractionResult.SUCCESS, "Firing sherd " + (i + 1) + " should succeed, got " + result);
        }
        InteractionResult result = VesselSherds.fire(helper.getLevel(), helper.absolutePos(JAR), vessel, held, player);

        helper.assertTrue(result == InteractionResult.PASS, "A full jar should pass on another sherd, got " + result);
        helper.assertTrue(vessel.firedSherds().size() == VesselSherds.CAPACITY, "A full jar should keep its capacity of sherds, got " + vessel.firedSherds().size());
        helper.assertTrue(held.getCount() == 1, "A refused sherd should not be consumed, one should be left, got " + held.getCount());
        helper.succeed();
    }

    public static void otherItemsAreNotFired(GameTestHelper helper) {
        helper.setBlock(JAR, BlockRegistry.STORAGE_JAR.get());
        VesselBlockEntity vessel = (VesselBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(JAR));
        ServerPlayer player = LexiconGameTests.survivalPlayer(helper);
        ItemStack held = new ItemStack(Items.STICK, 3);

        InteractionResult result = VesselSherds.fire(helper.getLevel(), helper.absolutePos(JAR), vessel, held, player);

        helper.assertTrue(result == InteractionResult.PASS, "A stick is not a sherd and should pass, got " + result);
        helper.assertTrue(vessel.firedSherds().isEmpty(), "A stick should not be fired into the jar");
        helper.assertTrue(held.getCount() == 3, "A stick should not be consumed, got " + held.getCount());
        helper.succeed();
    }
}
