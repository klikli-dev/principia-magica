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
import com.klikli_dev.principiamagica.content.seal.SealKind;
import com.klikli_dev.principiamagica.content.seal.SealItem;
import com.klikli_dev.principiamagica.content.seal.client.SealCandidates;
import com.klikli_dev.principiamagica.content.seal.client.SealChooserMessage;
import com.klikli_dev.principiamagica.content.seal.client.SealItemGrid;
import com.klikli_dev.principiamagica.content.seal.client.SealLayout;
import com.klikli_dev.principiamagica.content.seal.client.SealKeyRouting;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.mojang.logging.LogUtils;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Tests of the attribute filter's display choice and of clearing the rules. The display is a single item that must pass the rules, the server
 * checks it, it stays separate from the reference item, and it falls back to the container when the rules no longer pass it. Clearing the rules
 * is one edit. Fresh seals still stack.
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
        SealSettingsGameTests.sealAttributesOnChest(helper);
        SealSettingsGameTests.standNear(helper, player, 2);
        SealMenu menu = SealSettingsGameTests.menuFor(helper, player);
        menu.apply(player, action(SealAction.Kind.SET_REFERENCE, 0, 0, new ItemStack(Items.OAK_PLANKS)));
        if (withRule) {
            menu.apply(player, addRule(planksTagRule(helper)));
        }
        return menu;
    }

    /**
     * A pick of an item that passes the rules is stored as a single item, whatever the count of the stack it came from.
     */
    public static void sealDisplayPickIsAcceptedWhenItPasses(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        SealMenu menu = attributesSeal(helper, player, true);

        menu.apply(player, action(SealAction.Kind.SET_DISPLAY, 0, 0, new ItemStack(Items.SPRUCE_PLANKS, 5)));
        SealConfig.AttributeSettings config = SealSettingsGameTests.attributesOf(SealSettingsGameTests.current(helper));
        helper.assertTrue(config.shown().is(Items.SPRUCE_PLANKS), "A spruce plank passes the planks rule, so it should be the display");
        helper.assertTrue(config.shown().getCount() == 1, "A pick should be stored as a single item, it has " + config.shown().getCount());
        helper.assertTrue(config.pickedDisplay(helper.getLevel()).isPresent(), "The pick should be the display while it passes");
        helper.succeed();
    }

    /**
     * A pick that fails the rules is refused, and the display stays with the container.
     */
    public static void sealDisplayPickIsRejectedWhenItFails(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        SealMenu menu = attributesSeal(helper, player, true);

        menu.apply(player, action(SealAction.Kind.SET_DISPLAY, 0, 0, new ItemStack(Items.COBBLESTONE)));
        helper.assertTrue(SealSettingsGameTests.attributesOf(SealSettingsGameTests.current(helper)).shown().isEmpty(), "Cobblestone does not pass the planks rule and should be refused");
        helper.succeed();
    }

    /**
     * Without rules nothing can be picked: the display choice is refused, even for an item the reference would pass.
     */
    public static void sealDisplayPickNeedsRules(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        SealMenu menu = attributesSeal(helper, player, false);

        menu.apply(player, action(SealAction.Kind.SET_DISPLAY, 0, 0, new ItemStack(Items.SPRUCE_PLANKS)));
        helper.assertTrue(SealSettingsGameTests.attributesOf(SealSettingsGameTests.current(helper)).shown().isEmpty(), "A pick without rules should be refused");
        helper.succeed();
    }

    /**
     * The display is independent of the reference: changing the reference keeps the pick, since the rules are the same.
     */
    public static void sealDisplayIsIndependentOfReference(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        SealMenu menu = attributesSeal(helper, player, true);
        menu.apply(player, action(SealAction.Kind.SET_DISPLAY, 0, 0, new ItemStack(Items.SPRUCE_PLANKS)));

        menu.apply(player, action(SealAction.Kind.SET_REFERENCE, 0, 0, new ItemStack(Items.COBBLESTONE)));
        SealConfig.AttributeSettings config = SealSettingsGameTests.attributesOf(SealSettingsGameTests.current(helper));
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
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        SealMenu menu = attributesSeal(helper, player, true);
        menu.apply(player, action(SealAction.Kind.SET_DISPLAY, 0, 0, new ItemStack(Items.SPRUCE_PLANKS)));

        menu.apply(player, action(SealAction.Kind.REMOVE_RULE, 0, 0, ItemStack.EMPTY));
        SealConfig.AttributeSettings config = SealSettingsGameTests.attributesOf(SealSettingsGameTests.current(helper));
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
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        SealMenu menu = attributesSeal(helper, player, true);
        menu.apply(player, action(SealAction.Kind.SET_DISPLAY, 0, 0, new ItemStack(Items.SPRUCE_PLANKS)));
        menu.apply(player, action(SealAction.Kind.INVERT_RULE, 0, 0, ItemStack.EMPTY));
        menu.apply(player, addRule(new AttributeRule(planksTagRule(helper).typeId(), planksTagRule(helper).payload(), false)));
        helper.assertTrue(SealSettingsGameTests.attributesOf(SealSettingsGameTests.current(helper)).attributes().rules().size() == 2, "Two rules should be set before clearing");

        menu.apply(player, action(SealAction.Kind.CLEAR_RULES, 0, 0, ItemStack.EMPTY));
        SealConfig.AttributeSettings config = SealSettingsGameTests.attributesOf(SealSettingsGameTests.current(helper));
        helper.assertTrue(config.attributes().rules().isEmpty(), "Clearing should remove every rule");
        helper.assertTrue(config.attributes().referenceStack().is(Items.OAK_PLANKS), "Clearing should keep the reference item");
        helper.assertTrue(config.pickedDisplay(helper.getLevel()).isEmpty(), "Without rules the display should fall back to the container");

        menu.apply(player, action(SealAction.Kind.CLEAR_RULES, 0, 0, ItemStack.EMPTY));
        helper.assertTrue(SealSettingsGameTests.attributesOf(SealSettingsGameTests.current(helper)).attributes().rules().isEmpty(), "A second clear should keep the seal without rules");
        helper.succeed();
    }

    /**
     * The sync payload of an attribute display carries the picked item alone, never the reference item, and nothing when there is no pick and no
     * container to show.
     */
    public static void sealDisplayPayloadCarriesOnlyThePick(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        SealMenu menu = attributesSeal(helper, player, true);
        menu.apply(player, action(SealAction.Kind.SET_DISPLAY, 0, 0, new ItemStack(Items.SPRUCE_PLANKS)));

        SealDisplay picked = SealDisplay.of(SealSettingsGameTests.current(helper), helper.getLevel(), null);
        helper.assertTrue(picked.icons().size() == 1 && picked.icons().get(0).is(Items.SPRUCE_PLANKS) && !picked.more(),
                "The display should carry the pick alone, it carries " + picked.icons().size() + " icons");

        SealDisplay none = SealDisplay.of(SealSettingsGameTests.attributesOf(SealSettingsGameTests.current(helper)).withShown(ItemStack.EMPTY), helper.getLevel(), null);
        helper.assertTrue(none.icons().isEmpty(), "Without a pick and without a container there should be nothing to send");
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
     * The chooser's matching as the screen runs it: the job is made when the chooser opens, advanced by a slice each tick, and its matches fill the
     * grid. A rule that some items pass fills the grid, a rule that no item passes ends with no matches, and both end: the progress text always
     * goes away. The job is kept while the rules stay the same.
     */
    public static void sealChooserMatchingFillsAndEnds(GameTestHelper helper) {
        AttributeRule planks = planksTagRule(helper);
        SealCandidates.Job filled = matchUntilDone(helper, jobOpenedWith(helper, planks));
        helper.assertTrue(!filled.matched().isEmpty(), "A rule that planks pass should fill the chooser's grid, the matching found none");

        CompoundTag payload = new CompoundTag();
        payload.putString("id", "minecraft:no_such_tag");
        AttributeRule nothing = new AttributeRule(planks.typeId(), CustomData.of(payload), false);
        SealCandidates.Job empty = matchUntilDone(helper, jobOpenedWith(helper, nothing));
        helper.assertTrue(empty.matched().isEmpty(), "A rule no item passes should leave the chooser empty, it matched " + empty.matched().size());

        SealCandidates.Job kept = SealCandidates.jobFor(filled, new AttributeFilterState(ItemStack.EMPTY, AttributeFilterMode.MATCH_ANY, List.of(planks)),
                helper.getLevel());
        helper.assertTrue(kept == filled, "The same rules should keep the finished job, so the chooser does not match again");
        helper.succeed();
    }

    /**
     * The chooser's grid says why it is empty: no rules, still checking, or no match. It says nothing while the matches exist, even when the
     * search filters them all out, since the search is not part of the decision.
     */
    /**
     * The grid draws the message, and the cells paint their slot frames over whatever is drawn under them. So while the grid draws a message no cell
     * is drawn, and the message is the only thing in the grid's area. With items the cells are drawn and no message is.
     */
    public static void sealChooserMessageIsDrawnAlone(GameTestHelper helper) {
        SealItemGrid grid = new SealItemGrid(0, 0, SealLayout.PICKER_COLUMNS, SealLayout.CHOOSER_ROWS, stack -> {
        }, Component.empty());
        int cells = SealLayout.PICKER_COLUMNS * SealLayout.CHOOSER_ROWS;

        grid.setMessage(Component.translatable("gui.principiamagica.seal.display.hint.no_rules"));
        helper.assertTrue(grid.showsMessage(), "An empty grid with a message should draw the message");
        helper.assertTrue(grid.drawnWidgets().equals(List.of(grid)),
                "While the message is drawn, only the grid should be drawn, the drawn widgets are " + grid.drawnWidgets().size());

        grid.setEntries(List.of(new ItemStack(Items.COBBLESTONE)));
        helper.assertTrue(!grid.showsMessage(), "A grid with items should not draw its message");
        helper.assertTrue(grid.drawnWidgets().size() == cells + 1 && grid.drawnWidgets().getFirst() == grid,
                "With items the grid and its " + cells + " cells should be drawn, in that order, drawn " + grid.drawnWidgets().size());

        grid.setEntries(List.of());
        helper.assertTrue(grid.showsMessage() && grid.drawnWidgets().equals(List.of(grid)),
                "Emptying the grid again should bring the message back, alone in the grid");

        grid.setMessage(null);
        helper.assertTrue(!grid.showsMessage() && grid.drawnWidgets().size() == cells + 1,
                "Without a message an empty grid should show its empty slots, and no text");
        helper.succeed();
    }

    public static void sealChooserMessageFollowsTheMatches(GameTestHelper helper) {
        helper.assertTrue(SealChooserMessage.of(false, false, false) == SealChooserMessage.NO_RULES, "Without rules the chooser says to add a rule");
        helper.assertTrue(SealChooserMessage.of(false, true, true) == SealChooserMessage.NO_RULES, "Without rules the chooser says to add a rule, whatever the matches");
        helper.assertTrue(SealChooserMessage.of(true, false, false) == SealChooserMessage.CHECKING, "While the matching runs with nothing found, the chooser says it is checking");
        helper.assertTrue(SealChooserMessage.of(true, false, true) == SealChooserMessage.NO_MATCH, "A finished matching with nothing found says no item passes");
        helper.assertTrue(SealChooserMessage.of(true, true, false) == SealChooserMessage.NONE, "Matches found while checking show no message");
        helper.assertTrue(SealChooserMessage.of(true, true, true) == SealChooserMessage.NONE, "Matches found show no message");
        helper.succeed();
    }

    /**
     * A key on the seal screen goes where the routing says. With the search focused, every key is typed into it except Escape, which closes the
     * chooser, and Tab, which moves the focus; so the chat, inventory, drop and command keys never act. Without the focus, Escape closes the
     * chooser when it is open, and the other keys take the screen's usual path.
     */
    public static void sealKeyRoutingKeepsTypingInTheSearch(GameTestHelper helper) {
        int escape = 256;
        int tab = 258;
        int chat = 84;
        int inventory = 69;
        int drop = 81;
        int command = 47;
        int digit = 49;
        int enter = 257;
        int backspace = 259;

        helper.assertTrue(SealKeyRouting.route(escape, true, false) == SealKeyRouting.Route.CLOSE_CHOOSER, "Escape should close an open chooser");
        helper.assertTrue(SealKeyRouting.route(escape, true, true) == SealKeyRouting.Route.CLOSE_CHOOSER, "Escape should close an open chooser from its search");
        helper.assertTrue(SealKeyRouting.route(escape, false, false) == SealKeyRouting.Route.DEFAULT, "Escape with no chooser should close the screen as usual");

        for (int key : List.of(chat, inventory, drop, command, digit, enter, backspace)) {
            helper.assertTrue(SealKeyRouting.route(key, true, true) == SealKeyRouting.Route.SEARCH,
                    "A focused search should take key " + key + ", the chat, inventory, drop and command keys must not act");
        }
        helper.assertTrue(SealKeyRouting.route(tab, true, true) == SealKeyRouting.Route.DEFAULT, "Tab should keep its focus behaviour in the search");

        helper.assertTrue(SealKeyRouting.route(chat, true, false) == SealKeyRouting.Route.DEFAULT, "Without the focus, the chat key should take the screen's usual path");
        helper.assertTrue(SealKeyRouting.route(inventory, false, false) == SealKeyRouting.Route.DEFAULT, "Without the focus, the inventory key should take the screen's usual path");
        helper.succeed();
    }

    /**
     * The job for the attribute rules, as the screen makes it when the chooser opens with rules.
     */
    private static SealCandidates.Job jobOpenedWith(GameTestHelper helper, AttributeRule rule) {
        return SealCandidates.jobFor(null, new AttributeFilterState(ItemStack.EMPTY, AttributeFilterMode.MATCH_ANY, List.of(rule)), helper.getLevel());
    }

    /**
     * Advances the job by slices, as one slice per game tick, until it is done. It fails if the matching does not end.
     */
    private static SealCandidates.Job matchUntilDone(GameTestHelper helper, SealCandidates.Job job) {
        int ticks = 0;
        while (!job.done()) {
            job.advance(MATCH_SLICE_NANOS);
            helper.assertTrue(++ticks < 10_000, "The matching should end, it is at " + job.checked() + " of " + job.total());
        }
        return job;
    }

    /**
     * Fresh seals carry no config and stack together, and a default config is the same as an empty display.
     */
    public static void sealFreshStacksStack(GameTestHelper helper) {
        ItemStack first = new ItemStack(ItemRegistry.CLAY_SEAL.get());
        ItemStack second = new ItemStack(ItemRegistry.CLAY_SEAL.get());
        helper.assertTrue(!first.has(SealItem.componentOf(SealKind.ITEMS)), "A fresh seal should carry no config");
        helper.assertTrue(ItemStack.isSameItemSameComponents(first, second), "Fresh seals should stack together");
        helper.assertTrue(SealConfig.AttributeSettings.EMPTY.withShown(ItemStack.EMPTY).equals(SealConfig.AttributeSettings.EMPTY), "An empty display should equal the default config");
        helper.assertTrue(!SealConfig.AttributeSettings.EMPTY.withShown(new ItemStack(Items.COBBLESTONE)).equals(SealConfig.AttributeSettings.EMPTY),
                "A config with a display should differ from the default");
        helper.succeed();
    }
}
