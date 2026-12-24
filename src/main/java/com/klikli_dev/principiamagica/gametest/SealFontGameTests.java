// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.klikli_dev.codedefinedgui.api.widget.ToggleSwitch;
import com.klikli_dev.principiamagica.client.gui.ToggleRow;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.client.SealDisplayWording;
import com.klikli_dev.principiamagica.content.seal.client.SealLayout;
import com.mojang.logging.LogUtils;
import net.minecraft.client.gui.Font;
import net.minecraft.gametest.framework.GameTestHelper;
import org.slf4j.Logger;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Checks the seal screen's labels against their boxes with the default font's real glyph widths, which the gametests cannot draw. The widths
 * come from the font's ASCII texture: each glyph advances by its ink width plus one pixel, a space by four, as the font's providers set them. A
 * label fits when it is one line in its box, or when it wraps into the box's lines.
 * <p>
 * The table of labels is written out by hand, with the box each one is drawn in. A label missing from the table is not checked, so a new label
 * needs a row here. Each measured label is logged with its width, so the table can be read from the test log.
 */
public class SealFontGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * The side of a glyph cell in the ASCII texture, and of the default font's line.
     */
    private static final int GLYPH = 8;
    /**
     * The advance of a space in the default font.
     */
    private static final int SPACE = 4;
    /**
     * The height of a line of text, as the layout counts it.
     */
    private static final int LINE = SealLayout.TEXT_HEIGHT;
    /**
     * A text button cuts its label to its width less this, and centres it.
     */
    private static final int BUTTON_INSET = 4;
    /**
     * An edit box keeps its text this far from its edges.
     */
    private static final int EDIT_INSET = 8;
    /**
     * The display button's icon, and the inset of its icon and text, as the button draws them.
     */
    private static final int ICON = 16;
    private static final int CHOICE_INSET = 4;

    private static final String ASCII = "assets/minecraft/textures/font/ascii.png";
    private static final String LANG = "assets/principiamagica/lang/en_us.json";

    /**
     * One label to check: its key, the arguments of its format, the width it is drawn in, and the number of lines it may take.
     */
    private record Check(String key, List<String> args, int width, int lines, String where) {
    }

    /**
     * The default font's calibration: the Display button's text measured 79 pixels in the game, and the widths here must give the same.
     */
    public static void sealFontWidthsMatchTheDefaultFont(GameTestHelper helper) {
        int[] advances = advances(helper);
        int width = width(advances, "Display settings");
        LOGGER.info("SEAL FONT calibration: 'Display settings' measures {} pixels", width);
        helper.assertTrue(width == 79, "The font widths should measure 'Display settings' as 79 pixels in the default font, they give " + width);
        helper.succeed();
    }

    /**
     * A held seal has no container until it is placed, so its display texts say that the container shows once it is placed. A placed seal's texts
     * do not say so, and the keys the chooser picks from are in the English language file.
     */
    public static void sealHeldDisplayWordingSaysOnceTheSealIsPlaced(GameTestHelper helper) {
        Map<String, String> lang = lang(helper);
        String heldShown = lang.get(SealDisplayWording.shownKey(true));
        String heldClear = lang.get(SealDisplayWording.clearKey(true));
        String placedShown = lang.get(SealDisplayWording.shownKey(false));
        String placedClear = lang.get(SealDisplayWording.clearKey(false));
        helper.assertTrue("Shows what the container holds once placed".equals(heldShown),
                "A held seal's display should say what it shows once placed, it says " + heldShown);
        helper.assertTrue(heldClear != null && heldClear.contains("once placed"),
                "A held seal's clear line should say the container shows once placed, it says " + heldClear);
        helper.assertTrue(placedShown != null && !placedShown.contains("once placed"),
                "A placed seal's display should not say once placed, it says " + placedShown);
        helper.assertTrue(placedClear != null && !placedClear.contains("once placed"),
                "A placed seal's clear line should not say once placed, it says " + placedClear);
        String itemContents = lang.get("tooltip.principiamagica.clay_seal.contents.held");
        helper.assertTrue(itemContents != null && itemContents.contains("once placed"),
                "The item's contents line should say the container shows once placed, it says " + itemContents);
        helper.assertTrue(!lang.get("tooltip.principiamagica.clay_seal.contents").contains("once placed"),
                "Jade's contents line for a placed seal should not say once placed");
        helper.succeed();
    }

    /**
     * Every label of both tabs fits its box in English: a button's label fits its button less its inset, a switch's name fits the row left of its
     * switch, a title fits its band, and a hint or a grid message fits in the lines it has. The measured widths are logged.
     */
    public static void sealLabelsFitTheirBoxesInEnglish(GameTestHelper helper) {
        int[] advances = advances(helper);
        Map<String, String> lang = lang(helper);
        String maxRules = String.valueOf(SealConfig.MAX_RULES);
        int switchName = SealLayout.OPTIONS_LIST.width() - ToggleSwitch.WIDTH - ToggleRow.SWITCH_MARGIN - 2 * ToggleRow.LABEL_MARGIN;
        // The display button's text starts after its inset, its icon and the inset again, and keeps the inset at its right edge.
        int displayText = SealLayout.DISPLAY_CHOICE.width() - CHOICE_INSET - (CHOICE_INSET + ICON + CHOICE_INSET);

        List<Check> checks = List.of(
                // Items tab
                new Check("gui.principiamagica.seal.items.title", List.of(), SealLayout.TITLE_WIDTH, 1, "items title"),
                new Check("gui.principiamagica.seal.items.exclude", List.of(), switchName, 1, "items switch"),
                new Check("gui.principiamagica.seal.items.match_data", List.of(), switchName, 1, "items switch"),
                new Check("gui.principiamagica.seal.items.hint", List.of(), SealLayout.ITEMS_HINT.width(), 2, "items hint"),
                // Attributes tab
                new Check("gui.principiamagica.seal.attributes.title", List.of(), SealLayout.TITLE_WIDTH, 1, "attributes title"),
                new Check("gui.principiamagica.seal.attributes.match_any", List.of(), SealLayout.ATTRIBUTE_MODE.width() - BUTTON_INSET, 1, "mode button"),
                new Check("gui.principiamagica.seal.attributes.match_all", List.of(), SealLayout.ATTRIBUTE_MODE.width() - BUTTON_INSET, 1, "mode button"),
                new Check("gui.principiamagica.seal.attributes.deny", List.of(), SealLayout.ATTRIBUTE_MODE.width() - BUTTON_INSET, 1, "mode button"),
                new Check("gui.principiamagica.seal.attributes.add_rule", List.of(), SealLayout.CANDIDATE_ADD.width() - BUTTON_INSET, 1, "add button"),
                new Check("gui.principiamagica.seal.attributes.add_not", List.of(), SealLayout.CANDIDATE_NOT.width() - BUTTON_INSET, 1, "not button"),
                new Check("gui.principiamagica.seal.attributes.is", List.of(), SealLayout.RULE_INVERT.width() - BUTTON_INSET, 1, "is button"),
                new Check("gui.principiamagica.seal.attributes.is_not", List.of(), SealLayout.RULE_INVERT.width() - BUTTON_INSET, 1, "is not button"),
                new Check("gui.principiamagica.seal.items.remove", List.of(), SealLayout.RULE_REMOVE.width() - BUTTON_INSET, 1, "remove button"),
                new Check("gui.principiamagica.seal.attributes.clear_rules", List.of(), SealLayout.RULE_CLEAR.width() - BUTTON_INSET, 1, "clear button"),
                new Check("gui.principiamagica.seal.attributes.reference_empty", List.of(), SealLayout.REFERENCE_NAME.width(), 1, "reference name"),
                new Check("gui.principiamagica.seal.attributes.count", List.of(maxRules, maxRules), SealLayout.REFERENCE_COUNT.width(), 1,
                        "reference count"),
                new Check("gui.principiamagica.seal.attributes.hint", List.of(), SealLayout.CANDIDATE_LIST.width(),
                        SealLayout.CANDIDATE_LIST.height() / LINE, "candidate hint"),
                new Check("gui.principiamagica.seal.attributes.no_rules", List.of(), SealLayout.RULE_LIST.width(),
                        SealLayout.RULE_LIST.height() / LINE, "no rules"),
                // The display button and the chooser
                new Check("gui.principiamagica.seal.display.title", List.of(), displayText, 1, "display button"),
                new Check("gui.principiamagica.seal.display.title", List.of(), SealLayout.BACK_BUTTON.x() - SealLayout.PAD, 1, "chooser title"),
                new Check("gui.principiamagica.seal.nav.back", List.of(), SealLayout.BACK_BUTTON.width() - BUTTON_INSET, 1, "back button"),
                new Check("gui.principiamagica.seal.display.search.hint", List.of(), SealLayout.CHOOSER_SEARCH.width() - EDIT_INSET, 1, "search hint"),
                new Check("gui.principiamagica.seal.display.hint.no_rules", List.of(), SealLayout.CHOOSER_GRID.width() - EDIT_INSET, 1, "grid message"),
                new Check("gui.principiamagica.seal.display.hint.matching", List.of(), SealLayout.CHOOSER_GRID.width() - EDIT_INSET, 1, "grid message"),
                new Check("gui.principiamagica.seal.display.hint.no_match", List.of(), SealLayout.CHOOSER_GRID.width() - EDIT_INSET, 1, "grid message"));

        List<String> failures = new ArrayList<>();
        for (Check check : checks) {
            String text = lang.get(check.key());
            if (text == null) {
                failures.add(check.key() + " has no English text");
                continue;
            }

            String formatted = format(text, check.args());
            int width = width(advances, formatted);
            int lines = lines(advances, formatted, check.width());
            LOGGER.info("SEAL LABEL {}: '{}' is {} pixels, box {} pixels, lines {} of {} ({})", check.key(), formatted, width, check.width(),
                    lines, check.lines(), check.where());
            if (lines > check.lines()) {
                failures.add(check.where() + " '" + formatted + "' takes " + lines + " lines in " + check.width() + " pixels, it may take "
                        + check.lines());
            }
        }

        helper.assertTrue(failures.isEmpty(), "Labels that do not fit their boxes in English: " + failures);
        helper.succeed();
    }

    /**
     * The advance of each ASCII character in the default font, as the font's bitmap provider computes it: the ink width of its glyph cell plus one.
     */
    private static int[] advances(GameTestHelper helper) {
        BufferedImage image = read(helper, ASCII);
        int cellWidth = image.getWidth() / 16;
        int cellHeight = image.getHeight() / 16;
        float scale = (float) GLYPH / cellHeight;
        int[] advances = new int[128];
        for (int code = 0x21; code < 0x7F; code++) {
            int column = code % 16;
            int row = code / 16;
            int ink = 0;
            for (int x = cellWidth - 1; x >= 0 && ink == 0; x--) {
                for (int y = 0; y < cellHeight; y++) {
                    if (((image.getRGB(column * cellWidth + x, row * cellHeight + y) >>> 24) & 0xFF) != 0) {
                        ink = x + 1;
                        break;
                    }
                }
            }
            advances[code] = (int) (0.5 + ink * scale) + 1;
        }
        return advances;
    }

    /**
     * @return the width of the text in the default font, in pixels
     */
    private static int width(int[] advances, String text) {
        int width = 0;
        for (char c : text.toCharArray()) {
            if (c == ' ') {
                width += SPACE;
            } else if (c > 0x20 && c < 0x7F) {
                width += advances[c];
            } else {
                throw new IllegalArgumentException("The labels should be English text, '" + c + "' has no width in the checked font");
            }
        }
        return width;
    }

    /**
     * @return the number of lines the text takes when it is wrapped at the spaces into the width, or a huge number when a word is wider than the width
     */
    private static int lines(int[] advances, String text, int maxWidth) {
        int lines = 1;
        int current = -1;
        for (String word : text.split(" ")) {
            int wordWidth = width(advances, word);
            if (wordWidth > maxWidth) {
                return Integer.MAX_VALUE;
            }

            if (current < 0) {
                current = wordWidth;
            } else if (current + SPACE + wordWidth <= maxWidth) {
                current += SPACE + wordWidth;
            } else {
                lines++;
                current = wordWidth;
            }
        }
        return lines;
    }

    /**
     * Fills the %s places of the text with the arguments, in order.
     */
    private static String format(String text, List<String> args) {
        String formatted = text;
        for (String arg : args) {
            formatted = formatted.replaceFirst("%s", Matcher.quoteReplacement(arg));
        }
        return formatted;
    }

    private static Map<String, String> lang(GameTestHelper helper) {
        try (InputStream stream = resource(helper, LANG); InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            Map<String, String> lang = new HashMap<>();
            for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
                lang.put(entry.getKey(), entry.getValue().getAsString());
            }
            return lang;
        } catch (IOException e) {
            throw new IllegalStateException("The English language file should be readable", e);
        }
    }

    /**
     * Reads a texture of the game's own assets. The mod's class loader does not see them, so they are read from the jar of the game's font class.
     */
    private static BufferedImage read(GameTestHelper helper, String path) {
        try {
            File jar = new File(Font.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            try (ZipFile zip = new ZipFile(jar)) {
                ZipEntry entry = zip.getEntry(path);
                helper.assertTrue(entry != null, "The game's asset " + path + " should be in the game's jar");
                try (InputStream stream = zip.getInputStream(entry)) {
                    return ImageIO.read(new ByteArrayInputStream(stream.readAllBytes()));
                }
            }
        } catch (IOException | URISyntaxException e) {
            throw new IllegalStateException("The texture " + path + " should be readable", e);
        }
    }

    private static InputStream resource(GameTestHelper helper, String path) {
        InputStream stream = SealFontGameTests.class.getClassLoader().getResourceAsStream(path);
        helper.assertTrue(stream != null, "The resource " + path + " should be in the jar");
        return stream;
    }
}
