// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.libation.Offerings;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Tests of the pottery sherds: every vanilla sherd has its own offering chain.
 */
public class SherdGameTests {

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
}
