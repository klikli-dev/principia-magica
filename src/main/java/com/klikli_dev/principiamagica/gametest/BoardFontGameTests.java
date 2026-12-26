// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.board.client.OrderBoardLayout;
import com.mojang.logging.LogUtils;
import net.minecraft.gametest.framework.GameTestHelper;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks the order board's labels against the boxes they are drawn in, with the default font's real glyph widths, as {@link SealFontGameTests}
 * does for the seal. A label fits when it is one line in its box, or when it wraps into the lines the box has; each measured label is logged with its
 * width, so the table can be read from the log.
 * <p>
 * The table is written out by hand, one row for each label the board draws, with the box it is drawn in. The English texts are the board's own
 * copy, except for the order states, which are shared with the other screens: those are checked too, and a state too long for its box is cut with
 * its full text in the tooltip.
 */
public class BoardFontGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    /**
     * A placeholder of a format: %s, or %n$s with the argument's number.
     */
    private static final Pattern PLACEHOLDER = Pattern.compile("%(?:(\\d+)\\$)?s");

    /**
     * The inset of a text button's label and of an edit box's text, as the seal's test measures them.
     */
    private static final int BUTTON_INSET = 4;
    private static final int EDIT_INSET = 8;
    /**
     * The width of the icon button, and the gap beside it, which the order rows leave for the label.
     */
    private static final int ICON_BUTTON = OrderBoardLayout.SLOT + 4;

    /**
     * One label to check: its key, the arguments of its format, the width it is drawn in, the number of lines it may take, and where it is drawn.
     */
    private record Check(String key, List<String> args, int width, int lines, String where) {
    }

    /**
     * Every label of the board fits its box in English: one line in a one-line box, and the lines of a hint in its box's lines.
     */
    public static void boardLabelsFitTheirBoxesInEnglish(GameTestHelper helper) {
        int[] advances = SealFontGameTests.advances(helper);
        Map<String, String> lang = SealFontGameTests.lang(helper);
        int craftWidth = OrderBoardLayout.ORDER_PANEL.width();
        int content = OrderBoardLayout.CONTENT.width();
        int status = OrderBoardLayout.STATUS.width();
        int list = OrderBoardLayout.LIST.width();
        int orderName = OrderBoardLayout.orderName().width();
        int orderState = OrderBoardLayout.orderState(list).width();
        int orderMark = OrderBoardLayout.orderMark(list).width();
        int standingStock = OrderBoardLayout.standingStock().width();
        int settingsRow = OrderBoardLayout.settingsRow(0).width();
        int half = settingsRow / 2 - 2;
        int chooseLink = list - OrderBoardLayout.SLOT - 56;
        int hint = OrderBoardLayout.TEXT_HEIGHT * 2;

        List<Check> checks = List.of(
                // Craft tab: the search, the grid's hints and notice, and the order panel
                new Check("gui.principiamagica.workshop.board.craft.search", List.of(), OrderBoardLayout.SEARCH.width() - EDIT_INSET, 1,
                        "search placeholder"),
                new Check("gui.principiamagica.workshop.board.craft.search.hint", List.of(), OrderBoardLayout.SEARCH.width() - EDIT_INSET, 1,
                        "search hint"),
                new Check("gui.principiamagica.workshop.board.craft.cut", List.of("512", "1234"), OrderBoardLayout.NOTE.width(), 1, "cut notice"),
                new Check("gui.principiamagica.workshop.board.craft.no_recipes", List.of(), content, 2, "no recipes hint"),
                new Check("gui.principiamagica.workshop.board.craft.no_match", List.of(), content, 1, "no match hint"),
                new Check("gui.principiamagica.workshop.board.craft.none", List.of(), craftWidth, 1, "panel: nothing selected"),
                new Check("gui.principiamagica.workshop.board.craft.stock", List.of("4096"), craftWidth, 1, "panel: stock"),
                new Check("gui.principiamagica.workshop.board.craft.stock.at_least", List.of("4096"), craftWidth, 1, "panel: at least"),
                new Check("gui.principiamagica.workshop.board.craft.counting", List.of(), craftWidth, 1, "panel: counting"),
                new Check("gui.principiamagica.workshop.board.craft.unreachable", List.of("12"), craftWidth, 1, "panel: unreachable"),
                new Check("gui.principiamagica.workshop.board.craft.order", List.of(), craftWidth - 44 - BUTTON_INSET, 1, "order button"),
                new Check("gui.principiamagica.workshop.board.craft.favourite.label", List.of(), craftWidth - ICON_BUTTON - BUTTON_INSET, 1,
                        "favourite label"),
                // The order panel's toggle, which sends the next order to the player: its two states, one line each
                new Check("gui.principiamagica.workshop.board.craft.to_player.on", List.of(), craftWidth - BUTTON_INSET, 1, "to player: on"),
                new Check("gui.principiamagica.workshop.board.craft.to_player.off", List.of(), craftWidth - BUTTON_INSET, 1, "to player: off"),
                // The ingredient preview: its line under the grid, and its status line
                new Check("gui.principiamagica.workshop.board.preview.waiting", List.of(), OrderBoardLayout.PREVIEW_HEAD.width(), 1,
                        "preview: counting"),
                new Check("gui.principiamagica.workshop.board.preview.crafts.other", List.of("12", "96"), OrderBoardLayout.PREVIEW_HEAD.width(), 1,
                        "preview: crafts"),
                new Check("gui.principiamagica.workshop.board.preview.crafts.one", List.of("1", "8"), OrderBoardLayout.PREVIEW_HEAD.width(), 1,
                        "preview: one craft"),
                new Check("gui.principiamagica.workshop.board.preview.no_crafter", List.of(), OrderBoardLayout.PREVIEW_HEAD.width(), 1,
                        "preview: no crafter"),
                new Check("gui.principiamagica.workshop.board.preview.no_recipe", List.of(), OrderBoardLayout.PREVIEW_HEAD.width(), 1,
                        "preview: no recipe"),
                new Check("gui.principiamagica.workshop.board.preview.limited", List.of(), OrderBoardLayout.PREVIEW_HEAD.width(), 1,
                        "preview: limited"),
                new Check("gui.principiamagica.workshop.board.preview.refused", List.of(), OrderBoardLayout.PREVIEW_HEAD.width(), 1,
                        "preview: refused"),
                new Check("gui.principiamagica.workshop.board.preview.unavailable", List.of(), OrderBoardLayout.PREVIEW_HEAD.width(), 1,
                        "preview: unavailable"),
                new Check("gui.principiamagica.workshop.board.preview.no_crafter_wait", List.of(), status, 1, "status: no crafter waits"),
                new Check("gui.principiamagica.workshop.board.preview.missing_wait", List.of(), status, 1, "status: missing waits"),
                new Check("gui.principiamagica.workshop.board.plan.head", List.of("64", "4096"), OrderBoardLayout.PLAN_HEAD.width(), 1, "plan: head"),
                new Check("gui.principiamagica.workshop.board.plan.button", List.of(), OrderBoardLayout.PLAN_BUTTON.width() - BUTTON_INSET, 1, "plan button"),
                new Check("gui.principiamagica.workshop.board.plan.back", List.of(), OrderBoardLayout.TREE_BACK.width() - BUTTON_INSET, 1, "plan back button"),
                new Check("gui.principiamagica.workshop.board.plan.title", List.of("4096", "Golden Apple"), OrderBoardLayout.TREE_TITLE.width(), 1, "plan: title"),
                new Check("gui.principiamagica.workshop.board.plan.stock", List.of(), OrderBoardLayout.PLAN_STOCK.width(), 1, "plan: from stock"),
                new Check("gui.principiamagica.workshop.board.plan.make", List.of(), OrderBoardLayout.PLAN_MAKE.width(), 1, "plan: crafts first"),
                new Check("gui.principiamagica.workshop.board.plan.missing", List.of(), OrderBoardLayout.PLAN_MISSING.width(), 1, "plan: missing"),
                new Check("gui.principiamagica.workshop.board.plan.silo", List.of("9999", "9999"), OrderBoardLayout.PLAN_SILO.width(), 1, "plan: silo"),
                new Check("gui.principiamagica.workshop.board.plan.cut", List.of(), OrderBoardLayout.treeName(0).width(), 1, "plan: cut"),
                new Check("gui.principiamagica.workshop.board.plan.how.hand", List.of(), OrderBoardLayout.treeHow().width(), 1, "plan: how hand"),
                new Check("gui.principiamagica.workshop.board.plan.how.machine", List.of(), OrderBoardLayout.treeHow().width(), 1, "plan: how machine"),
                new Check("gui.principiamagica.workshop.board.plan.how.stock", List.of(), OrderBoardLayout.treeHow().width(), 1, "plan: how stock"),
                new Check("gui.principiamagica.workshop.board.plan.how.missing", List.of(), OrderBoardLayout.treeHow().width(), 1, "plan: how missing"),
                new Check("gui.principiamagica.workshop.board.plan.blocker.no_silo", List.of(), status, 1, "status: plan no_silo"),
                new Check("gui.principiamagica.workshop.board.plan.blocker.no_mat", List.of(), status, 1, "status: plan no_mat"),
                new Check("gui.principiamagica.workshop.board.plan.blocker.no_place", List.of(), status, 1, "status: plan no_place"),
                new Check("gui.principiamagica.workshop.board.plan.blocker.silo_space", List.of(), status, 1, "status: plan silo_space"),
                new Check("gui.principiamagica.workshop.board.plan.blocker.too_large", List.of(), status, 1, "status: plan too_large"),
                new Check("gui.principiamagica.workshop.board.plan.blocker.no_machine", List.of(), status, 1, "status: plan no_machine"),
                new Check("gui.principiamagica.workshop.board.plan.blocker.missing", List.of(), status, 1, "status: plan missing"),
                new Check("gui.principiamagica.workshop.board.plan.blocker.needs_parts", List.of(), status, 1, "status: plan needs_parts"),
                // The refusals, on the status line
                new Check("gui.principiamagica.workshop.board.refused.not_owner", List.of(), status, 1, "refused: not owner"),
                new Check("gui.principiamagica.workshop.board.refused.not_allowed", List.of(), status, 1, "refused: not allowed"),
                new Check("gui.principiamagica.workshop.board.refused.not_found", List.of(), status, 1, "refused: not found"),
                new Check("gui.principiamagica.workshop.board.refused.changed", List.of(), status, 1, "refused: changed"),
                new Check("gui.principiamagica.workshop.board.refused.full", List.of(), status, 1, "refused: full"),
                new Check("gui.principiamagica.workshop.board.refused.no_recipe", List.of(), status, 1, "refused: no recipe"),
                new Check("gui.principiamagica.workshop.board.refused.unloaded", List.of(), status, 1, "refused: unloaded"),
                new Check("gui.principiamagica.workshop.board.refused.bad_target", List.of(), status, 1, "refused: bad target"),
                new Check("gui.principiamagica.workshop.board.refused.no_board", List.of(), status, 1, "refused: no board"),
                new Check("gui.principiamagica.workshop.board.refused.no_workshop", List.of(), status, 1, "refused: no workshop"),
                new Check("gui.principiamagica.workshop.board.refused.refused", List.of(), status, 1, "refused: refused"),
                new Check("gui.principiamagica.workshop.board.refused.no_room", List.of(), status, 1, "refused: no room"),
                new Check("gui.principiamagica.workshop.board.refused.not_yours", List.of(), status, 1, "refused: not yours"),
                new Check("gui.principiamagica.workshop.board.refused.spectator", List.of(), status, 1, "refused: spectator"),
                // The pickup chest's automatic row: it says that the delivery place is used, in the chooser's row
                new Check("gui.principiamagica.workshop.board.settings.choose.pickup_automatic", List.of(), chooseLink, 1, "chooser: pickup automatic"),
                // The asleep banner, on the status line, and the line of a JEI drop the workshop cannot make
                new Check("gui.principiamagica.workshop.board.asleep", List.of(), status, 1, "status: asleep"),
                new Check("gui.principiamagica.workshop.board.jei.cannot_make", List.of("Golden Apple"), status, 1, "status: cannot make"),
                // Orders: the none hint, and a row's name and state
                new Check("gui.principiamagica.workshop.board.orders.none", List.of(), list, 2, "orders: none hint"),
                new Check("gui.principiamagica.workshop.board.orders.row", List.of("Golden Apple", "12", "64"), orderName, 1, "orders: row name"),
                // A row that counts keeps the name and the delivered count, unless the mark of an order to the player takes their room
                new Check("gui.principiamagica.workshop.board.orders.row", List.of("Golden Apple", "12", "64"),
                        OrderBoardLayout.orderNameMaking(list, false).width(), 1, "orders: name of a row that counts"),
                new Check("gui.principiamagica.workshop.board.orders.mark.player", List.of(), orderMark, 1, "orders: to player mark"),
                // every state's short label is drawn in the state box, on one line; the full sentence is in the tooltip
                new Check("gui.principiamagica.workshop.board.orders.short.finished", List.of(), orderState, 1, "orders: finished label"),
                new Check("gui.principiamagica.workshop.board.orders.short.in_progress", List.of(), orderState, 1, "orders: crafting label"),
                new Check("gui.principiamagica.workshop.board.orders.short.no_golem", List.of(), orderState, 1, "orders: no golem label"),
                new Check("gui.principiamagica.workshop.board.orders.short.no_storage", List.of(), orderState, 1, "orders: no storage label"),
                new Check("gui.principiamagica.workshop.board.orders.short.no_recipe", List.of(), orderState, 1, "orders: no recipe label"),
                new Check("gui.principiamagica.workshop.board.orders.short.no_target", List.of(), orderState, 1, "orders: no place label"),
                new Check("gui.principiamagica.workshop.board.orders.short.no_acceptor", List.of(), orderState, 1, "orders: no chest label"),
                new Check("gui.principiamagica.workshop.board.orders.short.unreachable", List.of(), orderState, 1, "orders: unloaded label"),
                new Check("gui.principiamagica.workshop.board.orders.short.no_room", List.of(), orderState, 1, "orders: no room label"),
                new Check("gui.principiamagica.workshop.board.orders.short.waiting_ingredients", List.of(), orderState, 1, "orders: waiting label"),
                new Check("gui.principiamagica.workshop.board.orders.short.queued", List.of(), orderState, 1, "orders: queued label"),
                new Check("gui.principiamagica.workshop.board.orders.short.collecting", List.of(), orderState, 1, "orders: collecting label"),
                // A production that waits: the largest count the box shows. The labels that count are checked below, with their word
                new Check("gui.principiamagica.workshop.board.orders.short.waiting_items", List.of("999"), orderState, 1,
                        "orders: waiting for n items label"),
                new Check("gui.principiamagica.workshop.board.orders.short.on_the_way", List.of(), orderState, 1, "orders: on the way label"),
                new Check("gui.principiamagica.workshop.board.orders.short.waiting_pickup", List.of(), orderState, 1, "orders: pickup label"),
                new Check("gui.principiamagica.workshop.board.orders.short.needs_mat", List.of(), orderState, 1, "orders: needs_mat label"),
                new Check("gui.principiamagica.workshop.board.orders.short.needs_silo", List.of(), orderState, 1, "orders: needs_silo label"),
                new Check("gui.principiamagica.workshop.board.orders.short.waiting_place", List.of(), orderState, 1, "orders: waiting_place label"),
                new Check("gui.principiamagica.workshop.board.orders.short.waiting_silo_space", List.of(), orderState, 1, "orders: waiting_silo_space label"),
                new Check("gui.principiamagica.workshop.board.orders.short.plan_too_large", List.of(), orderState, 1, "orders: plan_too_large label"),
                // A waiting record: its name and count in the name box, and its take button
                new Check("gui.principiamagica.workshop.board.orders.record", List.of("Golden Apple", "12"), orderName, 1, "orders: record name"),
                new Check("gui.principiamagica.workshop.board.orders.take", List.of(), OrderBoardLayout.TAKE_WIDTH - BUTTON_INSET, 1, "orders: take button"),
                // Standing: the none hint, and a row
                new Check("gui.principiamagica.workshop.board.standing.none", List.of(), list, 2, "standing: none hint"),
                new Check("gui.principiamagica.workshop.board.standing.stock", List.of("4096", "4096"), standingStock, 1, "standing: stock"),
                new Check("gui.principiamagica.workshop.board.standing.unreachable", List.of(), standingStock, 1, "standing: not reachable"),
                // Settings: the delivery button, the priority buttons, the info lines, and the chooser
                new Check("gui.principiamagica.workshop.board.settings.delivery", List.of("automatic"), settingsRow - BUTTON_INSET, 1,
                        "delivery button"),
                new Check("gui.principiamagica.workshop.board.settings.delivery", List.of("-1234, 64, -5678"), settingsRow - BUTTON_INSET, 1,
                        "delivery button at"),
                new Check("gui.principiamagica.workshop.board.settings.pickup", List.of("the delivery place"), settingsRow - BUTTON_INSET, 1,
                        "pickup button"),
                new Check("gui.principiamagica.workshop.board.settings.pickup", List.of("-1234, 64, -5678"), settingsRow - BUTTON_INSET, 1,
                        "pickup button at"),
                new Check("gui.principiamagica.workshop.board.settings.orders_first", List.of(), half - BUTTON_INSET, 1, "orders first"),
                new Check("gui.principiamagica.workshop.board.settings.stock_first", List.of(), half - BUTTON_INSET, 1, "stock first"),
                new Check("gui.principiamagica.workshop.board.settings.golems", List.of("12"), content, 1, "golems line"),
                new Check("gui.principiamagica.workshop.board.settings.shelves", List.of("12", "3", "1", "2"), content, 1, "shelves line"),
                new Check("gui.principiamagica.workshop.board.settings.linked", List.of("64"), content, 1, "linked line"),
                new Check("gui.principiamagica.workshop.board.settings.choose", List.of(), OrderBoardLayout.SLOT * 2 + 4 - BUTTON_INSET, 1,
                        "choose button"),
                new Check("gui.principiamagica.workshop.board.settings.back", List.of(), list - BUTTON_INSET, 1, "back button"),
                new Check("gui.principiamagica.workshop.board.settings.choose.automatic", List.of(), chooseLink, 1, "chooser: automatic"),
                new Check("gui.principiamagica.workshop.board.settings.choose.link", List.of("Chest", "-1234", "64", "-5678", "Catch-all"),
                        chooseLink, 1, "chooser: linked"),
                new Check("gui.principiamagica.workshop.board.settings.choose.link.unloaded",
                        List.of("Chest", "-1234", "64", "-5678", "Catch-all"), chooseLink, 1, "chooser: linked, not loaded"),
                // Settings: the machines row, the list of the machines, and a machine's view
                new Check("gui.principiamagica.workshop.board.settings.machines", List.of("12"), settingsRow - BUTTON_INSET, 1, "machines row"),
                new Check("gui.principiamagica.workshop.board.machines.empty", List.of(), list, 2, "machines: none hint"),
                new Check("gui.principiamagica.workshop.board.machines.line", List.of("Blast Furnace", "-1234", "64", "-5678"), chooseLink, 1,
                        "machines: row, name and position"),
                new Check("gui.principiamagica.workshop.board.machine.state", List.of("out of fuel"), chooseLink, 1, "machines: row, state"),
                new Check("gui.principiamagica.workshop.board.machine.state", List.of("stuck"), chooseLink, 1, "machines: row, stuck"),
                new Check("gui.principiamagica.workshop.board.machines.open", List.of(), 44 - BUTTON_INSET, 1, "machines: open button"),
                new Check("gui.principiamagica.workshop.board.machine.name", List.of("Blast Furnace", "-1234", "64", "-5678"),
                        content - OrderBoardLayout.SLOT - 6, 1, "machine: name"),
                new Check("gui.principiamagica.workshop.board.machine.state", List.of("out of fuel"), content, 1, "machine: state"),
                new Check("gui.principiamagica.workshop.board.machine.state", List.of("not loaded"), content, 1, "machine: state, not loaded"),
                new Check("gui.principiamagica.workshop.board.machine.batch", List.of("Golden Apple", "12", "64"), content, 1, "machine: batch"),
                new Check("gui.principiamagica.workshop.board.machine.batch.none", List.of(), content, 1, "machine: no batch"),
                new Check("gui.principiamagica.workshop.board.machine.fuel", List.of("Coal", "64", "128"), content, 1, "machine: fuel target"),
                new Check("gui.principiamagica.workshop.board.machine.fuel.slot", List.of("Coal", "64"), content, 1, "machine: fuel in slot"),
                new Check("gui.principiamagica.workshop.board.machine.fuel.none", List.of(), content, 1, "machine: no fuel"),
                new Check("gui.principiamagica.workshop.board.machine.sides", List.of("Top: Input, Bottom: Output, North: Fuel"), content, 2,
                        "machine: sides"),
                new Check("gui.principiamagica.workshop.board.machine.sides.any", List.of(), content, 2, "machine: every side any"),
                new Check("gui.principiamagica.workshop.board.machine.fuel.set", List.of(), 84 - BUTTON_INSET, 1, "machine: set fuel"),
                new Check("gui.principiamagica.workshop.board.machine.fuel.remove", List.of(), 56 - BUTTON_INSET, 1, "machine: remove fuel"),
                new Check("gui.principiamagica.workshop.board.machine.clear", List.of(), 96 - BUTTON_INSET, 1, "machine: clear batch"),
                new Check("gui.principiamagica.workshop.board.machine.clear.confirm", List.of(), 96 - BUTTON_INSET, 1, "machine: confirm clear"),
                new Check("gui.principiamagica.workshop.board.machine.clear.keep", List.of(), 56 - BUTTON_INSET, 1, "machine: keep"),
                new Check("gui.principiamagica.workshop.board.machine.clear.confirm_text", List.of(), content, 3, "machine: confirm text"),
                new Check("gui.principiamagica.workshop.board.preview.machine_unmarked", List.of("Blast Furnace"), status, 1,
                        "status: machine unmarked waits"));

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
            LOGGER.info("BOARD LABEL {}: '{}' is {} pixels, box {} pixels, lines {} of {} ({})", check.key(), formatted, width, check.width(),
                    lines, check.lines(), check.where());
            if (lines > check.lines()) {
                failures.add(check.where() + " '" + formatted + "' takes " + lines + " lines in " + check.width() + " pixels, it may take "
                        + check.lines());
            }
        }

        // A production that counts, of an order or of a target made in steps: the state and its numbers are two texts drawn as one label
        int counted = Math.min(OrderBoardLayout.standingMaking().width(),
                Math.min(OrderBoardLayout.orderMaking(list, false).width(), OrderBoardLayout.orderMaking(list, true).width()));
        for (String state : List.of("collecting", "crafting")) {
            String key = "gui.principiamagica.workshop.board.orders.short." + state;
            String text = lang.get(key) + " " + fill(lang.get(key + "_of"), List.of("9999", "9999"));
            int width = SealFontGameTests.width(advances, text);
            LOGGER.info("BOARD LABEL {}: '{}' is {} pixels, box {} pixels", key, text, width, counted);
            if (width > counted) {
                failures.add("counted: '" + text + "' is wider than " + counted + " pixels");
            }
        }

        helper.assertTrue(failures.isEmpty(), "Board labels that do not fit their boxes in English: " + failures);
        helper.succeed();
    }

    /**
     * Fills the placeholders of the text with the arguments: a plain %s takes the next argument, a numbered %1$s takes the argument of its number.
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
