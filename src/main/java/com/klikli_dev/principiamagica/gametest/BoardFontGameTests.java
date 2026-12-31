// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.board.PlanPreview;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.OrderBoardLayout;
import com.mojang.logging.LogUtils;
import net.minecraft.gametest.framework.GameTestHelper;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks the order board's labels against the new 212x170 layout boxes with the default font's real glyph widths.
 */
public class BoardFontGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Pattern PLACEHOLDER = Pattern.compile("%(?:(\\d+)\\$)?s");
    private static final int BUTTON_INSET = 4;
    private static final int CARTOUCHE_INSET = 12;

    private record Check(String key, List<String> args, int width, int lines, String where) {
    }

    public static void golemTranslationKeysPresent(GameTestHelper helper) {
        Map<String, String> lang = SealFontGameTests.lang(helper);
        List<String> missing = new ArrayList<>();
        for (GolemStatus status : GolemStatus.values()) {
            if (status == GolemStatus.OK) {
                continue;
            }
            String name = status.name().toLowerCase(Locale.ROOT);
            requireKey(lang, missing, status.translationKey());
            requireKey(lang, missing, status.translationKey() + ".description");
            requireKey(lang, missing, "gui.principiamagica.golem.status_hint." + name);
        }
        for (OrderAccounting.State state : OrderAccounting.State.values()) {
            String name = state.name().toLowerCase(Locale.ROOT);
            requireKey(lang, missing, OrderAccounting.reasonKey(state));
            requireKey(lang, missing, "gui.principiamagica.workshop.board.queue.short." + name);
        }
        for (WorkshopBoardActions.Outcome outcome : WorkshopBoardActions.Outcome.values()) {
            if (outcome == WorkshopBoardActions.Outcome.DONE || outcome == WorkshopBoardActions.Outcome.NONE) {
                continue;
            }
            requireKey(lang, missing, "gui.principiamagica.workshop.board.refused." + outcome.name().toLowerCase(Locale.ROOT));
        }
        for (PlanPreview.How how : PlanPreview.How.values()) {
            String key = "gui.principiamagica.workshop.board.plan.how." + how.name().toLowerCase(Locale.ROOT);
            requireKey(lang, missing, key);
            requireKey(lang, missing, key + ".tooltip");
        }
        for (PlanPreview.Blocker blocker : PlanPreview.Blocker.values()) {
            if (blocker == PlanPreview.Blocker.NONE) {
                continue;
            }
            String key = "gui.principiamagica.workshop.board.plan.blocker." + blocker.name().toLowerCase(Locale.ROOT);
            requireKey(lang, missing, key);
            requireKey(lang, missing, key + ".tooltip");
        }
        for (ContainerRole role : ContainerRole.values()) {
            requireKey(lang, missing, "golem_role.principiamagica." + role.getSerializedName());
        }
        for (String machineState : List.of("unloaded", "making", "idle")) {
            requireKey(lang, missing, "gui.principiamagica.workshop.board.machine.state." + machineState);
        }
        helper.assertTrue(missing.isEmpty(), "Missing translation keys in en_us.json: " + missing);
        helper.succeed();
    }

    private static void requireKey(Map<String, String> lang, List<String> missing, String key) {
        if (!lang.containsKey(key) || lang.get(key).isBlank()) {
            missing.add(key);
        }
    }

    public static void boardLabelsFitTheirBoxesInEnglish(GameTestHelper helper) {
        int[] advances = SealFontGameTests.advances(helper);
        Map<String, String> lang = SealFontGameTests.lang(helper);
        int content = OrderBoardLayout.CONTENT.width();
        int status = OrderBoardLayout.STATUS.width();
        int selectedStock = OrderBoardLayout.SELECTED_STOCK.width();
        int queueName = OrderBoardLayout.queueName().width();
        int queueState = OrderBoardLayout.queueState().width();
        int stockState = OrderBoardLayout.stockState().width();
        int machineText = OrderBoardLayout.listRowText(OrderBoardLayout.MACHINE_LIST.width()).width();
        int machineSide = OrderBoardLayout.SIDES_COL_WIDTH - OrderBoardLayout.SIDE_TEXT_X;

        List<Check> checks = List.of(
                // Craft tab
                new Check("gui.principiamagica.workshop.board.craft.search.hint", List.of(), OrderBoardLayout.SEARCH.width(), 1, "search hint"),
                new Check("gui.principiamagica.workshop.board.craft.no_recipes", List.of(), content, 3, "no recipes hint"),
                new Check("gui.principiamagica.workshop.board.craft.no_match", List.of(), content, 1, "no match hint"),
                new Check("gui.principiamagica.workshop.board.craft.asleep", List.of(), content, 2, "asleep hint"),
                new Check("gui.principiamagica.workshop.board.craft.stock", List.of("4096"), selectedStock, 1, "selected: stock"),
                new Check("gui.principiamagica.workshop.board.craft.stock.at_least", List.of("4096"), selectedStock, 1, "selected: at least"),
                new Check("gui.principiamagica.workshop.board.craft.counting", List.of(), selectedStock, 1, "selected: counting"),
                new Check("gui.principiamagica.workshop.board.craft.order", List.of(), OrderBoardLayout.ORDER_BUTTON.width() - BUTTON_INSET, 1,
                        "order button"),
                // Status line notes
                new Check("gui.principiamagica.workshop.board.preview.waiting", List.of(), status, 1, "status: counting"),
                new Check("gui.principiamagica.workshop.board.preview.crafts.other", List.of("12", "96"), status, 1, "status: crafts"),
                new Check("gui.principiamagica.workshop.board.preview.crafts.one", List.of("1", "8"), status, 1, "status: one craft"),
                new Check("gui.principiamagica.workshop.board.preview.no_crafter", List.of(), status, 1, "status: no crafter"),
                new Check("gui.principiamagica.workshop.board.preview.no_recipe", List.of(), status, 1, "status: no recipe"),
                new Check("gui.principiamagica.workshop.board.preview.limited", List.of(), status, 1, "status: limited"),
                new Check("gui.principiamagica.workshop.board.preview.refused", List.of(), status, 1, "status: refused"),
                new Check("gui.principiamagica.workshop.board.preview.unavailable", List.of(), status, 1, "status: unavailable"),
                new Check("gui.principiamagica.workshop.board.preview.missing_wait", List.of(), status, 1, "status: missing waits"),
                new Check("gui.principiamagica.workshop.board.plan.steps_crafts", List.of("64", "4096"), status, 1, "status: plan steps"),
                new Check("gui.principiamagica.workshop.board.plan.title", List.of("Golden Apple", "4096"),
                        OrderBoardLayout.TREE_TITLE.width() - CARTOUCHE_INSET, 1, "plan: title"),
                new Check("gui.principiamagica.workshop.board.plan.archive", List.of("9999", "9999"), OrderBoardLayout.TREE_ARCHIVE.width(), 1, "plan: archive"),
                new Check("gui.principiamagica.workshop.board.plan.how.hand", List.of(), OrderBoardLayout.treeHow(0).width(), 1, "plan: how hand"),
                new Check("gui.principiamagica.workshop.board.plan.how.machine", List.of(), OrderBoardLayout.treeHow(0).width(), 1, "plan: how machine"),
                new Check("gui.principiamagica.workshop.board.plan.how.stock", List.of(), OrderBoardLayout.treeHow(0).width(), 1, "plan: how stock"),
                new Check("gui.principiamagica.workshop.board.plan.how.missing", List.of(), OrderBoardLayout.treeHow(0).width(), 1, "plan: how missing"),
                new Check("gui.principiamagica.workshop.board.asleep", List.of(), status, 1, "status: asleep"),
                new Check("gui.principiamagica.workshop.board.status.no_golem", List.of(), status, 1, "status: no golem"),
                new Check("gui.principiamagica.workshop.board.craft.cut", List.of("9999", "9999"), status, 1, "status: craft cut"),
                new Check("gui.principiamagica.workshop.board.jei.cannot_make", List.of("Golden Apple"), status, 1, "status: cannot make"),
                // Queue & longest texts of section 8
                new Check("gui.principiamagica.workshop.board.queue.heading", List.of("64"), status, 1, "queue: heading"),
                new Check("gui.principiamagica.workshop.board.queue.empty", List.of(), OrderBoardLayout.QUEUE_EMPTY.width(), 1, "queue: empty"),
                new Check("gui.principiamagica.workshop.board.queue.empty.pick", List.of(), OrderBoardLayout.QUEUE_EMPTY_2.width(), 1,
                        "queue: empty pick"),
                new Check("gui.principiamagica.workshop.board.queue.row", List.of("Golden Apple", "12", "64"), queueName, 1, "queue: row name"),
                new Check("gui.principiamagica.workshop.board.queue.short.waiting_place", List.of(), queueState, 1, "section 8: Waiting to plan"),
                new Check("gui.principiamagica.workshop.board.queue.short.unreachable_machine", List.of(), queueState, 1,
                        "section 8: Machine blocked"),
                new Check("gui.principiamagica.workshop.board.queue.short.collecting_of", List.of("9999", "9999"), queueState, 1,
                        "queue: collecting of"),
                new Check("gui.principiamagica.workshop.board.queue.short.crafting_of", List.of("9999", "9999"), queueState, 1,
                        "queue: crafting of"),
                new Check("gui.principiamagica.workshop.board.queue.short.waiting_pickup", List.of(), queueState, 1, "queue: pickup"),
                new Check("gui.principiamagica.workshop.board.queue.short.returning_full", List.of(), queueState, 1, "queue: returning full"),
                new Check("gui.principiamagica.workshop.board.queue.record", List.of("Golden Apple", "12"), queueName, 1, "queue: record name"),
                // Stock
                new Check("gui.principiamagica.workshop.board.stock.head", List.of("9999"), OrderBoardLayout.STOCK_HEAD.width() - CARTOUCHE_INSET, 1,
                        "stock: head"),
                new Check("gui.principiamagica.workshop.board.stock.empty.1", List.of(), OrderBoardLayout.STOCK_EMPTY.width(), 2, "stock: empty 1"),
                new Check("gui.principiamagica.workshop.board.stock.empty.2", List.of(), OrderBoardLayout.STOCK_EMPTY_2.width(), 2, "stock: empty 2"),
                new Check("gui.principiamagica.workshop.board.stock.status.enough", List.of("4096", "4096"), stockState, 1, "stock: enough"),
                new Check("gui.principiamagica.workshop.board.stock.status.crafting", List.of("4096", "4096"), stockState, 1, "stock: crafting"),
                new Check("gui.principiamagica.workshop.board.stock.status.missing", List.of("999", "99", "1098"), stockState, 1, "stock: missing"),
                new Check("gui.principiamagica.workshop.board.stock.status.paused", List.of(), stockState, 1, "stock: paused"),
                new Check("gui.principiamagica.workshop.board.stock.status.no_recipe", List.of(), stockState, 1, "stock: no recipe"),
                new Check("gui.principiamagica.workshop.board.stock.status.no_destination", List.of(), stockState, 1, "stock: no drop-off"),
                new Check("gui.principiamagica.workshop.board.stock.status.full", List.of("4096", "4096"), stockState, 1, "stock: full"),
                // Settings
                new Check("gui.principiamagica.workshop.board.tab.settings", List.of(),
                        OrderBoardLayout.SETTINGS_TITLE.width() - CARTOUCHE_INSET, 1, "settings title"),
                new Check("gui.principiamagica.workshop.board.settings.move_recipes", List.of(),
                        OrderBoardLayout.MOVE_RECIPES_BUTTON.width() - BUTTON_INSET, 1, "move recipes button"),
                new Check("gui.principiamagica.workshop.board.settings.delivery.label", List.of(), OrderBoardLayout.DELIVERY_LABEL.width(), 1,
                        "delivery label"),
                new Check("gui.principiamagica.workshop.board.settings.delivery.automatic", List.of(),
                        OrderBoardLayout.DELIVERY_VALUE_UNSET.width(), 1, "delivery automatic"),
                new Check("gui.principiamagica.workshop.board.settings.pickup.short_label", List.of(), OrderBoardLayout.PICKUP_LABEL.width(), 1,
                        "pickup label"),
                new Check("gui.principiamagica.workshop.board.settings.pickup.short_same", List.of(),
                        OrderBoardLayout.PICKUP_VALUE_UNSET.width(), 1, "pickup same chest"),
                new Check("gui.principiamagica.workshop.board.settings.place.short", List.of("Chest", "24"),
                        OrderBoardLayout.DELIVERY_VALUE.width(), 1, "place short"),
                new Check("gui.principiamagica.workshop.board.settings.priority.orders_first", List.of(),
                        OrderBoardLayout.PRIORITY_LABEL.width(), 1, "orders first"),
                new Check("gui.principiamagica.workshop.board.settings.priority.stock_first", List.of(),
                        OrderBoardLayout.PRIORITY_LABEL.width(), 1, "stock first"),
                new Check("gui.principiamagica.workshop.board.settings.machines", List.of("12"), status, 1, "machines status"),
                new Check("gui.principiamagica.workshop.board.machines.empty", List.of(), OrderBoardLayout.MACHINE_EMPTY.width(), 2, "machines empty"),
                // Machine
                new Check("gui.principiamagica.workshop.board.machine.state", List.of("not loaded"), OrderBoardLayout.MACHINE_STATE.width(), 1,
                        "machine state"),
                new Check("gui.principiamagica.workshop.board.machine.batch.none", List.of(), OrderBoardLayout.MACHINE_BATCH.width(), 1,
                        "machine no batch"),
                new Check("gui.principiamagica.workshop.board.machine.side", List.of("Top", "Input"), machineSide, 1, "machine side"),
                new Check("gui.principiamagica.workshop.board.machine.clear", List.of(), OrderBoardLayout.MACHINE_CLEAR.width() - BUTTON_INSET, 1,
                        "machine clear"),
                new Check("gui.principiamagica.workshop.board.machine.clear.confirm", List.of(),
                        OrderBoardLayout.MACHINE_CLEAR.width() - BUTTON_INSET, 1, "machine really clear"),
                new Check("gui.principiamagica.workshop.board.machine.clear.confirm_short", List.of(), status, 1, "machine clear status"),
                new Check("gui.principiamagica.workshop.board.machine.clear.keep", List.of(),
                        OrderBoardLayout.MACHINE_CLEAR_KEEP.width() - BUTTON_INSET, 1, "machine keep"),
                new Check("gui.principiamagica.workshop.board.machine.row.batch.none", List.of(), machineText, 1, "machine row no batch"));

        List<String> failures = new ArrayList<>();
        for (Check check : checks) {
            String text = lang.get(check.key());
            if (text == null) {
                failures.add(check.key() + " has no English text");
                continue;
            }
            String formatted = fill(text, check.args());
            int width = SealFontGameTests.width(advances, formatted);
            int lines = SealFontGameTests.lines(advances, formatted, check.width());
            LOGGER.info("BOARD LABEL {}: '{}' is {} px, box {} px, lines {} of {} ({})", check.key(), formatted, width, check.width(),
                    lines, check.lines(), check.where());
            if (lines > check.lines()) {
                failures.add(check.where() + " '" + formatted + "' takes " + lines + " lines in " + check.width() + " px, allowed "
                        + check.lines());
            }
        }

        // Log section 8 long item name (cut with full tooltip on QueuePage).
        String darkOak = fill(lang.get("gui.principiamagica.workshop.board.queue.row"), List.of("Dark Oak Pressure Plate", "0", "64"));
        LOGGER.info("BOARD LABEL section 8 long item: '{}' is {} px in queueName {} px (cut with tooltip if wider)", darkOak,
                SealFontGameTests.width(advances, darkOak), queueName);

        helper.assertTrue(failures.isEmpty(), "Board labels that do not fit their boxes in English: " + failures);
        helper.succeed();
    }

    /**
     * Fills the placeholders of the text with the arguments: a plain %s takes the next argument, a numbered %n$s takes the argument of its number.
     * The seal's helper fills only the plain ones, and the board's texts use the numbered ones too.
     */
    static String fill(String text, List<String> args) {
        Matcher matcher = PLACEHOLDER.matcher(text);
        StringBuilder out = new StringBuilder();
        int next = 0;
        while (matcher.find()) {
            int index = matcher.group(1) == null ? next++ : Integer.parseInt(matcher.group(1)) - 1;
            matcher.appendReplacement(out, Matcher.quoteReplacement(args.get(index)));
        }
        matcher.appendTail(out);
        return out.toString();
    }
}
