// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeCandidate;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterMode;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterState;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeRule;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.ItemAttributeType;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.ItemAttributes;
import com.klikli_dev.principiamagica.content.seal.SealAction;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealDisplay;
import com.klikli_dev.principiamagica.content.seal.SealMenu;
import com.klikli_dev.principiamagica.content.seal.SealMode;
import com.klikli_dev.principiamagica.content.seal.client.SealCandidates;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.mojang.logging.LogUtils;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Tests of the attribute filter's display choice and of clearing the rules. The display is a single item that must pass the rules, the server
 * checks it, it stays separate from the reference item, and it falls back to the container when the rules no longer pass it. Clearing the rules
 * is one edit. Configs saved before the Contents mode was removed still load, and fresh seals still stack.
 */
public class SealDisplayGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    /**
     * The slice the client's chooser matches per tick, in nanoseconds: the same budget the screen uses.
     */
    private static final long MATCH_SLICE_NANOS = 2_000_000L;

    /**
     * The library's candidate for the planks tag of oak planks, which the rules use for the display tests.
     */
    private static AttributeRule planksTagRule(GameTestHelper helper) {
        for (ItemAttributeType type : ItemAttributes.all()) {
            for (AttributeCandidate candidate : type.collectCandidates(new ItemStack(Items.OAK_PLANKS), helper.getLevel())) {
                if (candidate.rule().typeId().getPath().equals("in_tag")) {
                    return candidate.rule();
                }
            }
        }
        throw new IllegalStateException("The library should offer a tag rule for oak planks");
    }

    private static SealAction action(SealAction.Kind kind, int index, int value, ItemStack stack) {
        return new SealAction(kind, index, value, stack);
    }

    private static SealAction addRule(AttributeRule rule) {
        return new SealAction(SealAction.Kind.ADD_RULE, 0, 0, ItemStack.EMPTY, Optional.of(rule));
    }

    /**
     * A seal on a chest in attributes mode, with oak planks as its reference and the planks tag rule, from a player next to it.
     */
    private static SealMenu attributesSeal(GameTestHelper helper, ServerPlayer player, boolean withRule) {
        SealSettingsGameTests.sealOnChest(helper);
        SealSettingsGameTests.standNear(helper, player, 2);
        SealMenu menu = SealSettingsGameTests.menuFor(helper, player);
        menu.apply(player, action(SealAction.Kind.SET_REFERENCE, 0, 0, new ItemStack(Items.OAK_PLANKS)));
        menu.apply(player, action(SealAction.Kind.MODE, 0, SealMode.ATTRIBUTES.ordinal(), ItemStack.EMPTY));
        if (withRule) {
            menu.apply(player, addRule(planksTagRule(helper)));
        }
        return menu;
    }

    /**
     * A pick of an item that passes the rules is stored as a single item, whatever the count of the stack it came from.
     */
    public static void sealDisplayPickIsAcceptedWhenItPasses(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        SealMenu menu = attributesSeal(helper, player, true);

        menu.apply(player, action(SealAction.Kind.SET_DISPLAY, 0, 0, new ItemStack(Items.SPRUCE_PLANKS, 5)));
        SealConfig config = SealSettingsGameTests.current(helper);
        helper.assertTrue(config.shown().is(Items.SPRUCE_PLANKS), "A spruce plank passes the planks rule, so it should be the display");
        helper.assertTrue(config.shown().getCount() == 1, "A pick should be stored as a single item, it has " + config.shown().getCount());
        helper.assertTrue(config.pickedDisplay(helper.getLevel()).isPresent(), "The pick should be the display while it passes");
        helper.succeed();
    }

    /**
     * A pick that fails the rules is refused, and the display stays with the container.
     */
    public static void sealDisplayPickIsRejectedWhenItFails(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        SealMenu menu = attributesSeal(helper, player, true);

        menu.apply(player, action(SealAction.Kind.SET_DISPLAY, 0, 0, new ItemStack(Items.COBBLESTONE)));
        helper.assertTrue(SealSettingsGameTests.current(helper).shown().isEmpty(), "Cobblestone does not pass the planks rule and should be refused");
        helper.succeed();
    }

    /**
     * Without rules nothing can be picked: the display choice is refused, even for an item the reference would pass.
     */
    public static void sealDisplayPickNeedsRules(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        SealMenu menu = attributesSeal(helper, player, false);

        menu.apply(player, action(SealAction.Kind.SET_DISPLAY, 0, 0, new ItemStack(Items.SPRUCE_PLANKS)));
        helper.assertTrue(SealSettingsGameTests.current(helper).shown().isEmpty(), "A pick without rules should be refused");
        helper.succeed();
    }

    /**
     * The display is independent of the reference: changing the reference keeps the pick, since the rules are the same.
     */
    public static void sealDisplayIsIndependentOfReference(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        SealMenu menu = attributesSeal(helper, player, true);
        menu.apply(player, action(SealAction.Kind.SET_DISPLAY, 0, 0, new ItemStack(Items.SPRUCE_PLANKS)));

        menu.apply(player, action(SealAction.Kind.SET_REFERENCE, 0, 0, new ItemStack(Items.COBBLESTONE)));
        SealConfig config = SealSettingsGameTests.current(helper);
        helper.assertTrue(config.attributes().referenceStack().is(Items.COBBLESTONE), "The reference should be the cobblestone");
        helper.assertTrue(config.shown().is(Items.SPRUCE_PLANKS), "The reference should not change the display");
        helper.assertTrue(config.pickedDisplay(helper.getLevel()).isPresent(), "The pick should still pass the same rules");
        helper.succeed();
    }

    /**
     * When a rule change makes the pick fail, the display returns to the container, and the pick is kept: it comes back when the rules pass it
     * again.
     */
    public static void sealDisplayFallsBackAfterRuleChange(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        SealMenu menu = attributesSeal(helper, player, true);
        menu.apply(player, action(SealAction.Kind.SET_DISPLAY, 0, 0, new ItemStack(Items.SPRUCE_PLANKS)));

        menu.apply(player, action(SealAction.Kind.REMOVE_RULE, 0, 0, ItemStack.EMPTY));
        SealConfig config = SealSettingsGameTests.current(helper);
        helper.assertTrue(config.pickedDisplay(helper.getLevel()).isEmpty(), "Without the rule the display should fall back to the container");
        helper.assertTrue(config.shown().is(Items.SPRUCE_PLANKS), "The pick should be kept while the rules do not pass it");

        menu.apply(player, addRule(planksTagRule(helper)));
        helper.assertTrue(SealSettingsGameTests.current(helper).pickedDisplay(helper.getLevel()).isPresent(),
                "The kept pick should show again once the rules pass it");
        helper.succeed();
    }

    /**
     * Clearing the rules is one edit that removes every rule. The reference and the mode stay, the display falls back to the container, and a second
     * clear, with nothing to clear, changes nothing.
     */
    public static void sealClearRulesRemovesEveryRule(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        SealMenu menu = attributesSeal(helper, player, true);
        menu.apply(player, action(SealAction.Kind.SET_DISPLAY, 0, 0, new ItemStack(Items.SPRUCE_PLANKS)));
        menu.apply(player, action(SealAction.Kind.INVERT_RULE, 0, 0, ItemStack.EMPTY));
        menu.apply(player, addRule(new AttributeRule(planksTagRule(helper).typeId(), planksTagRule(helper).payload(), false)));
        helper.assertTrue(SealSettingsGameTests.current(helper).attributes().rules().size() == 2, "Two rules should be set before clearing");

        menu.apply(player, action(SealAction.Kind.CLEAR_RULES, 0, 0, ItemStack.EMPTY));
        SealConfig config = SealSettingsGameTests.current(helper);
        helper.assertTrue(config.attributes().rules().isEmpty(), "Clearing should remove every rule");
        helper.assertTrue(config.attributes().referenceStack().is(Items.OAK_PLANKS), "Clearing should keep the reference item");
        helper.assertTrue(config.mode() == SealMode.ATTRIBUTES, "Clearing should keep the filter selected");
        helper.assertTrue(config.pickedDisplay(helper.getLevel()).isEmpty(), "Without rules the display should fall back to the container");

        menu.apply(player, action(SealAction.Kind.CLEAR_RULES, 0, 0, ItemStack.EMPTY));
        helper.assertTrue(SealSettingsGameTests.current(helper).attributes().rules().isEmpty(), "A second clear should keep the seal without rules");
        helper.succeed();
    }

    /**
     * The sync payload of an attribute display carries the picked item alone, never the reference item, and nothing when there is no pick and no
     * container to show.
     */
    public static void sealDisplayPayloadCarriesOnlyThePick(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        SealMenu menu = attributesSeal(helper, player, true);
        menu.apply(player, action(SealAction.Kind.SET_DISPLAY, 0, 0, new ItemStack(Items.SPRUCE_PLANKS)));

        SealDisplay picked = SealDisplay.of(SealSettingsGameTests.current(helper), helper.getLevel(), null);
        helper.assertTrue(picked.icons().size() == 1 && picked.icons().get(0).is(Items.SPRUCE_PLANKS) && !picked.more(),
                "The display should carry the pick alone, it carries " + picked.icons().size() + " icons");

        SealDisplay none = SealDisplay.of(SealSettingsGameTests.current(helper).withShown(ItemStack.EMPTY), helper.getLevel(), null);
        helper.assertTrue(none.icons().isEmpty(), "Without a pick and without a container there should be nothing to send");
        helper.succeed();
    }

    /**
     * A saved config in the removed Contents mode loads as an Items seal with no entries, and a saved attribute config without a display loads with
     * the container shown.
     */
    public static void sealDisplayOldConfigsLoad(GameTestHelper helper) {
        CompoundTag legacy = new CompoundTag();
        legacy.putString("mode", "contents");
        ListTag entries = new ListTag();
        CompoundTag item = new CompoundTag();
        item.put("stack", ItemStack.CODEC.encodeStart(NbtOps.INSTANCE, new ItemStack(Items.COBBLESTONE)).getOrThrow());
        entries.add(item);
        legacy.put("entries", entries);
        SealConfig contents = SealConfig.CODEC.parse(NbtOps.INSTANCE, legacy).getOrThrow();
        helper.assertTrue(contents.mode() == SealMode.ITEMS, "A saved Contents seal should load as an Items seal, it loads as " + contents.mode());
        helper.assertTrue(contents.entries().isEmpty(), "The entries of a saved Contents seal never applied and should not load");
        helper.assertTrue(!contents.filters(), "A saved Contents seal should count as unconfigured");

        CompoundTag attributes = new CompoundTag();
        attributes.putString("mode", "attributes");
        SealConfig noDisplay = SealConfig.CODEC.parse(NbtOps.INSTANCE, attributes).getOrThrow();
        helper.assertTrue(noDisplay.mode() == SealMode.ATTRIBUTES, "The attribute mode should load");
        helper.assertTrue(noDisplay.shown().isEmpty(), "A saved attribute config without a display should show the container");
        helper.succeed();
    }

    /**
     * Measures what the display chooser's matching costs. It builds the candidate universe, then matches it against an any-match rule and against a
     * deny rule, which passes almost every item. The matching runs in slices of at most two milliseconds, as the client runs it, and the test logs the
     * universe size, the matches, the total time, and the worst slice. The deny rule must pass more items than the any-match rule.
     */
    public static void sealDisplayMatchingCost(GameTestHelper helper) {
        Level level = helper.getLevel();
        long start = System.nanoTime();
        int universe = SealCandidates.universe(level).size();
        LOGGER.info("Seal display: universe of {} candidates built in {} ms", universe, (System.nanoTime() - start) / 1_000_000.0);

        AttributeRule planks = planksTagRule(helper);
        int any = measureMatching(helper, "match any, planks tag", new AttributeFilterState(new ItemStack(Items.OAK_PLANKS),
                AttributeFilterMode.MATCH_ANY, List.of(planks)));
        int deny = measureMatching(helper, "deny, planks tag", new AttributeFilterState(new ItemStack(Items.OAK_PLANKS),
                AttributeFilterMode.DENY, List.of(planks)));
        helper.assertTrue(deny > any, "A deny rule should pass more items than an any-match rule, it passes " + deny + " against " + any);
        helper.succeed();
    }

    private static int measureMatching(GameTestHelper helper, String label, AttributeFilterState attributes) {
        SealCandidates.Job job = SealCandidates.jobFor(null, attributes, helper.getLevel());
        long total = 0;
        long worst = 0;
        int slices = 0;
        while (!job.done()) {
            long sliceStart = System.nanoTime();
            job.advance(MATCH_SLICE_NANOS);
            long spent = System.nanoTime() - sliceStart;
            total += spent;
            worst = Math.max(worst, spent);
            slices++;
        }
        LOGGER.info("Seal display: {} over {} candidates: {} matches, {} ms in {} slices, worst slice {} ms", label, job.total(),
                job.matched().size(), total / 1_000_000.0, slices, worst / 1_000_000.0);
        return job.matched().size();
    }

    /**
     * Fresh seals carry no config and stack together, and a default config is the same as an empty display.
     */
    public static void sealFreshStacksStack(GameTestHelper helper) {
        ItemStack first = new ItemStack(ItemRegistry.CLAY_SEAL.get());
        ItemStack second = new ItemStack(ItemRegistry.CLAY_SEAL.get());
        helper.assertTrue(!first.has(DataComponentRegistry.SEAL_CONFIG.get()), "A fresh seal should carry no config");
        helper.assertTrue(ItemStack.isSameItemSameComponents(first, second), "Fresh seals should stack together");
        helper.assertTrue(SealConfig.DEFAULT.withShown(ItemStack.EMPTY).equals(SealConfig.DEFAULT), "An empty display should equal the default config");
        helper.assertTrue(!SealConfig.DEFAULT.withShown(new ItemStack(Items.COBBLESTONE)).equals(SealConfig.DEFAULT),
                "A config with a display should differ from the default");
        helper.succeed();
    }
}
