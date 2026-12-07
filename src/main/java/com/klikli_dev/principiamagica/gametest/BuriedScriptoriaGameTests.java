// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.relic.FindProfile;
import com.klikli_dev.principiamagica.content.archaeology.relic.FindProfiles;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicFind;
import com.klikli_dev.principiamagica.content.archaeology.scarab.ScarabTarget;
import com.klikli_dev.principiamagica.content.archaeology.scriptoria.BuriedScriptoria;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * GameTests of the buried scriptoria: its registered structure and template, its scarab target, its loot table, and its find profile.
 */
public final class BuriedScriptoriaGameTests {

    private BuriedScriptoriaGameTests() {
    }

    /**
     * The worldgen entries of the scriptoria are registered, and its template loads at the size of the room.
     */
    public static void scriptoriaStructureIsRegistered(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        helper.assertTrue(registries.lookupOrThrow(Registries.STRUCTURE).get(BuriedScriptoria.STRUCTURE).isPresent(),
                "The buried scriptoria structure should be registered");
        helper.assertTrue(registries.lookupOrThrow(Registries.STRUCTURE_SET).get(BuriedScriptoria.STRUCTURE_SET).isPresent(),
                "The buried scriptoria structure set should be registered");
        helper.assertTrue(registries.lookupOrThrow(Registries.TEMPLATE_POOL).get(BuriedScriptoria.TEMPLATE_POOL).isPresent(),
                "The buried scriptoria template pool should be registered");
        helper.assertTrue(registries.lookupOrThrow(Registries.PROCESSOR_LIST).get(BuriedScriptoria.PROCESSOR_LIST).isPresent(),
                "The buried scriptoria processor list should be registered");

        StructureTemplate template = helper.getLevel().getStructureManager().getOrCreate(PrincipiaMagica.loc("buried_scriptoria"));
        helper.assertTrue(template.getSize().equals(new Vec3i(7, 5, 7)),
                "The scriptoria template should be 7x5x7, got " + template.getSize());
        helper.succeed();
    }

    /**
     * The scriptoria is a desert scarab target, through the structure tag of the desert target.
     */
    public static void scriptoriaIsADesertScarabTarget(GameTestHelper helper) {
        HolderLookup.RegistryLookup<Structure> structures = helper.getLevel().registryAccess().lookupOrThrow(Registries.STRUCTURE);
        HolderSet.Named<Structure> desert = structures.get(ScarabTarget.DESERT.tag()).orElseThrow();
        boolean inDesert = false;
        for (Holder<Structure> holder : desert) {
            inDesert |= holder.is(BuriedScriptoria.STRUCTURE);
        }
        helper.assertTrue(inDesert, "The desert scarab target should include the buried scriptoria");
        helper.succeed();
    }

    /**
     * The scriptoria table gives one find per dig, and only its own finds: sherds, clay, paper and the T1 materials.
     */
    public static void scriptoriaLootYieldsItsFinds(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        LootTable table = helper.getLevel().getServer().reloadableRegistries().getLootTable(BuriedScriptoria.LOOT_TABLE);
        ItemStack brush = new ItemStack(Items.BRUSH);
        Set<Item> allowed = Set.of(
                Items.ARCHER_POTTERY_SHERD,
                Items.PRIZE_POTTERY_SHERD,
                Items.ARMS_UP_POTTERY_SHERD,
                Items.SKULL_POTTERY_SHERD,
                Items.CLAY_BALL,
                Items.PAPER,
                ItemRegistry.NATRON.get(),
                ItemRegistry.PITCH.get(),
                ItemRegistry.BRASS_NUGGET.get(),
                ItemRegistry.QUICKENED_CLAY.get());

        Set<Item> seen = new HashSet<>();
        for (long seed = 1; seed <= 200; seed++) {
            List<ItemStack> drops = table.getRandomItems(RelicGameTests.brushParams(helper, player, brush), seed);
            helper.assertTrue(drops.size() == 1, "A brushed block gives one find, got " + drops.size());
            Item item = drops.get(0).getItem();
            helper.assertTrue(allowed.contains(item), "The scriptoria should give its own finds, got " + drops.get(0));
            seen.add(item);
        }
        helper.assertTrue(seen.size() >= 5, "200 digs should show a spread of finds, got " + seen.size());
        helper.succeed();
    }

    /**
     * The scriptoria profile leans to the decrees, has the highest chance of the sites, and round-trips its codec, the one the modifier reads.
     */
    public static void scriptoriaProfileFavoursDecrees(GameTestHelper helper) {
        FindProfile scriptoria = FindProfiles.SCRIPTORIA;
        for (FindProfile site : List.of(FindProfiles.DESERT, FindProfiles.OCEAN, FindProfiles.TRAIL)) {
            helper.assertTrue(scriptoria.chance() > site.chance(),
                    "The scriptoria should have the highest chance, got " + scriptoria.chance() + " against " + site.chance());
        }
        helper.assertTrue(scriptoria.weightOf(PrincipiaMagica.loc("weathered_decree")) > 1.0, "Weathered decrees should weigh up");
        helper.assertTrue(scriptoria.weightOf(PrincipiaMagica.loc("complete_decree")) > 1.0, "Complete decrees should weigh up");
        helper.assertTrue(scriptoria.focus().containsAll(List.of(
                PrincipiaMagica.loc("alabaster"), PrincipiaMagica.loc("stele"), PrincipiaMagica.loc("veil"))),
                "The scriptoria focus should be Alabaster, Stele and Veil, got " + scriptoria.focus());

        Tag encoded = FindProfile.CODEC.encodeStart(NbtOps.INSTANCE, scriptoria).getOrThrow();
        FindProfile decoded = FindProfile.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();
        helper.assertTrue(decoded.equals(scriptoria), "The scriptoria profile should round-trip, got " + decoded);
        helper.succeed();
    }

    /**
     * Brushing the scriptoria table gives relics through its modifier, and only once the player started the mod. This checks the datagen
     * activation of the modifier together with the table, as the desert well test does for its table.
     */
    public static void scriptoriaBrushYieldsRelicOnlyWhenStarted(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        LootTable table = helper.getLevel().getServer().reloadableRegistries().getLootTable(BuriedScriptoria.LOOT_TABLE);
        ItemStack brush = new ItemStack(Items.BRUSH);

        boolean foundBeforeStart = false;
        for (long seed = 1; seed <= 100; seed++) {
            foundBeforeStart |= table.getRandomItems(RelicGameTests.brushParams(helper, player, brush), seed).stream()
                    .anyMatch(stack -> stack.is(ItemRegistry.ENCRUSTED_RELIC.get()));
        }
        helper.assertTrue(!foundBeforeStart, "Before the mod is started the scriptoria gives no relic");

        RelicGameTests.grant(player, RelicFind.STARTED_FACT);
        boolean found = false;
        for (long seed = 1; seed <= 200; seed++) {
            found |= table.getRandomItems(RelicGameTests.brushParams(helper, player, brush), seed).stream()
                    .anyMatch(stack -> stack.is(ItemRegistry.ENCRUSTED_RELIC.get()));
        }
        helper.assertTrue(found, "Once started, the scriptoria yields a relic through its loot modifier");
        helper.succeed();
    }
}
