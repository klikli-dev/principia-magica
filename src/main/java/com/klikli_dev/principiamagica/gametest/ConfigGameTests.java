// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.InMemoryCommentedFormat;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.core.io.ParsingMode;
import com.electronwill.nightconfig.toml.TomlParser;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.klikli_dev.principiamagica.ClientConfig;
import com.klikli_dev.principiamagica.Config;
import com.klikli_dev.principiamagica.ConfigMigration;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.sight.client.EyeSlotPlacement;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Tests for the nested config layout, its English translations, and the one-time flat-to-nested TOML migration.
 */
public final class ConfigGameTests {
    private ConfigGameTests() {
    }

    public static void mappingsMatchSpecs(GameTestHelper helper) {
        assertMappingsCoverSpec(helper, "client", ConfigMigration.CLIENT_MAPPINGS, ClientConfig.SPEC);
        assertMappingsCoverSpec(helper, "common", ConfigMigration.COMMON_MAPPINGS, Config.SPEC);
        helper.succeed();
    }

    public static void migrationPreservesNonDefaults(GameTestHelper helper) {
        withTempDir(helper, dir -> {
            Path clientFile = dir.resolve(ConfigMigration.CLIENT_FILE_NAME);
            Files.writeString(clientFile, """
                    blockHud = false
                    jadeInfo = true
                    showPrincipleTooltips = "NEVER"
                    sightEyeScrollSlot = false
                    eyeSlotAnchor = "CUSTOM"
                    eyeSlotX = 42
                    eyeSlotY = -12
                    sightGlintRadius = 12
                    sightGlintBudget = 512
                    stylusHudAnchor = "TOP_LEFT"
                    stylusHudX = -15
                    stylusHudY = 30
                    stylusActionHints = false
                    stylusActionHintsMerged = true
                    stylusActionHintsAnchor = "MIDDLE_RIGHT"
                    stylusActionHintsX = 8
                    stylusActionHintsY = 25
                    scarabLineOfSightHalo = false
                    orreryPlacementGhosts = false
                    scribesDeskTutorialSeen = true
                    """);

            boolean clientChanged = ConfigMigration.migrateFile(clientFile, ConfigMigration.CLIENT_MAPPINGS, ClientConfig.SPEC);
            helper.assertTrue(clientChanged, "Client migration should report changes");
            CommentedConfig client = readToml(clientFile);
            for (String oldKey : ConfigMigration.CLIENT_MAPPINGS.keySet()) {
                helper.assertTrue(!client.contains(oldKey), "Old client key should be removed: " + oldKey);
            }
            helper.assertTrue(Boolean.FALSE.equals(client.getRaw("interface.block_info.hud")), "hud should stay false");
            helper.assertTrue(Boolean.TRUE.equals(client.getRaw("interface.block_info.jade")), "jade should stay true");
            helper.assertTrue("NEVER".equals(client.getRaw("interface.showPrincipleTooltips")), "showPrincipleTooltips should stay NEVER");
            helper.assertTrue(Boolean.FALSE.equals(client.getRaw("eye_of_sight.slot.scroll")), "scroll should stay false");
            helper.assertTrue("CUSTOM".equals(client.getRaw("eye_of_sight.slot.anchor")), "eye slot anchor should stay CUSTOM");
            helper.assertTrue(Integer.valueOf(42).equals(client.getRaw("eye_of_sight.slot.x")), "eye slot x should stay 42");
            helper.assertTrue(Integer.valueOf(-12).equals(client.getRaw("eye_of_sight.slot.y")), "eye slot y should stay -12");
            helper.assertTrue(Integer.valueOf(12).equals(client.getRaw("eye_of_sight.glint.radius")), "glint radius should stay 12");
            helper.assertTrue(Integer.valueOf(512).equals(client.getRaw("eye_of_sight.glint.budget")), "glint budget should stay 512");
            helper.assertTrue("TOP_LEFT".equals(client.getRaw("stylus.casting_stylus.hud.anchor")), "stylus hud anchor should stay TOP_LEFT");
            helper.assertTrue(Integer.valueOf(-15).equals(client.getRaw("stylus.casting_stylus.hud.x")), "stylus hud x should stay -15");
            helper.assertTrue(Integer.valueOf(30).equals(client.getRaw("stylus.casting_stylus.hud.y")), "stylus hud y should stay 30");
            helper.assertTrue(Boolean.FALSE.equals(client.getRaw("stylus.casting_stylus.usage_hints.enabled")), "hints enabled should stay false");
            helper.assertTrue(Boolean.TRUE.equals(client.getRaw("stylus.casting_stylus.usage_hints.merged")), "hints merged should stay true");
            helper.assertTrue("MIDDLE_RIGHT".equals(client.getRaw("stylus.casting_stylus.usage_hints.anchor")), "hints anchor should stay MIDDLE_RIGHT");
            helper.assertTrue(Integer.valueOf(8).equals(client.getRaw("stylus.casting_stylus.usage_hints.x")), "hints x should stay 8");
            helper.assertTrue(Integer.valueOf(25).equals(client.getRaw("stylus.casting_stylus.usage_hints.y")), "hints y should stay 25");
            helper.assertTrue(Boolean.FALSE.equals(client.getRaw("world_display.scarabLineOfSightHalo")), "scarab halo should stay false");
            helper.assertTrue(Boolean.FALSE.equals(client.getRaw("world_display.orreryPlacementGhosts")), "orrery ghosts should stay false");
            helper.assertTrue(Boolean.TRUE.equals(client.getRaw("other.scribesDeskTutorialSeen")), "tutorial seen should stay true");
            helper.assertTrue(correctedValues(ClientConfig.SPEC, client) == 0, "No value of the migrated client config should need correction");

            Path commonFile = dir.resolve(ConfigMigration.COMMON_FILE_NAME);
            Files.writeString(commonFile, """
                    workshopPartRange = 64
                    couriers = false
                    multiStepCrafting = false
                    protectGolemsFromWipes = false
                    """);

            boolean commonChanged = ConfigMigration.migrateFile(commonFile, ConfigMigration.COMMON_MAPPINGS, Config.SPEC);
            helper.assertTrue(commonChanged, "Common migration should report changes");
            CommentedConfig common = readToml(commonFile);
            for (String oldKey : ConfigMigration.COMMON_MAPPINGS.keySet()) {
                helper.assertTrue(!common.contains(oldKey), "Old common key should be removed: " + oldKey);
            }
            helper.assertTrue(Integer.valueOf(64).equals(common.getRaw("golems.workshopPartRange")), "workshopPartRange should stay 64");
            helper.assertTrue(Boolean.FALSE.equals(common.getRaw("golems.couriers")), "couriers should stay false");
            helper.assertTrue(Boolean.FALSE.equals(common.getRaw("golems.multiStepCrafting")), "multiStepCrafting should stay false");
            helper.assertTrue(Boolean.FALSE.equals(common.getRaw("golems.protectGolemsFromWipes")), "protectGolemsFromWipes should stay false");
            helper.assertTrue(correctedValues(Config.SPEC, common) == 0, "No value of the migrated common config should need correction");
        });
        helper.succeed();
    }

    /**
     * Counts corrected values only. {@code isCorrect} would also reject the missing comments, which NeoForge adds when it loads the file.
     */
    private static int correctedValues(ModConfigSpec spec, CommentedConfig config) {
        return spec.correct(config, (action, path, oldValue, newValue) -> {
        });
    }

    public static void migrationNewValueWins(GameTestHelper helper) {
        withTempDir(helper, dir -> {
            Path commonFile = dir.resolve(ConfigMigration.COMMON_FILE_NAME);
            Files.writeString(commonFile, """
                    workshopPartRange = 64
                    couriers = false

                    [golems]
                    workshopPartRange = 16
                    couriers = true
                    """);

            boolean changed = ConfigMigration.migrateFile(commonFile, ConfigMigration.COMMON_MAPPINGS, Config.SPEC);
            helper.assertTrue(changed, "Migration should report removing obsolete old keys");
            CommentedConfig common = readToml(commonFile);
            helper.assertTrue(!common.contains("workshopPartRange"), "Old workshopPartRange should be removed");
            helper.assertTrue(!common.contains("couriers"), "Old couriers should be removed");
            helper.assertTrue(Integer.valueOf(16).equals(common.getRaw("golems.workshopPartRange")), "New workshopPartRange should win");
            helper.assertTrue(Boolean.TRUE.equals(common.getRaw("golems.couriers")), "New couriers should win");
        });
        helper.succeed();
    }

    public static void migrationInvalidValuesFallBackToDefault(GameTestHelper helper) {
        withTempDir(helper, dir -> {
            Path commonFile = dir.resolve(ConfigMigration.COMMON_FILE_NAME);
            Files.writeString(commonFile, """
                    workshopPartRange = 999
                    couriers = "not_a_boolean"
                    """);
            ConfigMigration.migrateFile(commonFile, ConfigMigration.COMMON_MAPPINGS, Config.SPEC);
            CommentedConfig common = readToml(commonFile);
            helper.assertTrue(Integer.valueOf(32).equals(common.getRaw("golems.workshopPartRange")), "Out-of-range int should fall back to default 32");
            helper.assertTrue(Boolean.TRUE.equals(common.getRaw("golems.couriers")), "Wrong-type bool should fall back to default true");

            Path clientFile = dir.resolve(ConfigMigration.CLIENT_FILE_NAME);
            Files.writeString(clientFile, """
                    stylusHudAnchor = "SIDEWAYS"
                    """);
            ConfigMigration.migrateFile(clientFile, ConfigMigration.CLIENT_MAPPINGS, ClientConfig.SPEC);
            CommentedConfig client = readToml(clientFile);
            helper.assertTrue("BOTTOM_RIGHT".equals(client.getRaw("stylus.casting_stylus.hud.anchor")), "Invalid enum should fall back to default BOTTOM_RIGHT");
        });
        helper.succeed();
    }

    public static void migrationMissingAndUnreadableFiles(GameTestHelper helper) {
        withTempDir(helper, dir -> {
            Path missing = dir.resolve("missing.toml");
            boolean missingChanged = ConfigMigration.migrateFile(missing, ConfigMigration.COMMON_MAPPINGS, Config.SPEC);
            helper.assertTrue(!missingChanged, "Missing file should return false");
            helper.assertTrue(!Files.exists(missing), "Missing file should not be created");

            Path corrupt = dir.resolve("corrupt.toml");
            String badContent = "this is = [not valid toml";
            Files.writeString(corrupt, badContent);
            boolean corruptChanged = ConfigMigration.migrateFile(corrupt, ConfigMigration.COMMON_MAPPINGS, Config.SPEC);
            helper.assertTrue(!corruptChanged, "Unreadable/corrupt file should return false");
            helper.assertTrue(badContent.equals(Files.readString(corrupt)), "Corrupt file should be left untouched");
        });
        helper.succeed();
    }

    public static void migrationIdempotentAndKeepsUnrelated(GameTestHelper helper) {
        withTempDir(helper, dir -> {
            Path migrated = dir.resolve(ConfigMigration.COMMON_FILE_NAME);
            String alreadyMigrated = """
                    [golems]
                    workshopPartRange = 48
                    couriers = true
                    multiStepCrafting = true
                    protectGolemsFromWipes = true

                    [unrelated]
                    note = "keep me"
                    """;
            Files.writeString(migrated, alreadyMigrated);
            boolean changed = ConfigMigration.migrateFile(migrated, ConfigMigration.COMMON_MAPPINGS, Config.SPEC);
            helper.assertTrue(!changed, "Already-migrated file should report no changes");
            helper.assertTrue(alreadyMigrated.equals(Files.readString(migrated)), "Already-migrated file content should be untouched");

            Path mixed = dir.resolve("mixed.toml");
            Files.writeString(mixed, """
                    couriers = false

                    [unrelated]
                    note = "still here"
                    """);
            boolean mixedChanged = ConfigMigration.migrateFile(mixed, ConfigMigration.COMMON_MAPPINGS, Config.SPEC);
            helper.assertTrue(mixedChanged, "Mixed file should migrate old key");
            CommentedConfig parsed = readToml(mixed);
            helper.assertTrue(!parsed.contains("couriers"), "Old couriers key should be removed");
            helper.assertTrue(Boolean.FALSE.equals(parsed.getRaw("golems.couriers")), "Migrated couriers should be false");
            helper.assertTrue("still here".equals(parsed.getRaw("unrelated.note")), "Unrelated key should be preserved");
        });
        helper.succeed();
    }

    public static void translationsExist(GameTestHelper helper) {
        JsonObject lang = loadEnglishLang(helper);
        assertSpecTranslations(helper, lang, ClientConfig.SPEC);
        assertSpecTranslations(helper, lang, Config.SPEC);

        for (ClientConfig.StylusHudAnchor anchor : ClientConfig.StylusHudAnchor.values()) {
            assertKeyPresent(helper, lang, "config.principiamagica.stylus_hud_anchor." + anchor.name().toLowerCase(Locale.ROOT));
        }
        for (ClientConfig.PrincipleTooltipMode mode : ClientConfig.PrincipleTooltipMode.values()) {
            assertKeyPresent(helper, lang, "config.principiamagica.show_principle_tooltips." + mode.name().toLowerCase(Locale.ROOT));
        }
        for (EyeSlotPlacement.Anchor anchor : EyeSlotPlacement.Anchor.values()) {
            assertKeyPresent(helper, lang, "config.principiamagica.eye_slot_anchor." + anchor.name().toLowerCase(Locale.ROOT));
        }
        helper.succeed();
    }

    private static void assertMappingsCoverSpec(GameTestHelper helper, String label, Map<String, String> mappings, ModConfigSpec spec) {
        Set<String> specLeaves = new HashSet<>();
        collectLeafPaths(spec.getSpec(), List.of(), specLeaves);

        for (Map.Entry<String, String> entry : mappings.entrySet()) {
            String target = entry.getValue();
            Object rawSpec = spec.getSpec().get(target);
            helper.assertTrue(rawSpec instanceof ModConfigSpec.ValueSpec,
                    label + " migration target missing in spec: " + entry.getKey() + " -> " + target);
        }

        Set<String> mappedTargets = new HashSet<>(mappings.values());
        for (String leaf : specLeaves) {
            helper.assertTrue(mappedTargets.contains(leaf), label + " spec option has no migration entry: " + leaf);
        }
    }

    private static void collectLeafPaths(UnmodifiableConfig config, List<String> prefix, Set<String> out) {
        for (UnmodifiableConfig.Entry entry : config.entrySet()) {
            List<String> path = new ArrayList<>(prefix);
            path.add(entry.getKey());
            Object value = entry.getRawValue();
            if (value instanceof UnmodifiableConfig sub) {
                collectLeafPaths(sub, path, out);
            } else if (value instanceof ModConfigSpec.ValueSpec) {
                out.add(String.join(".", path));
            }
        }
    }

    private static void assertSpecTranslations(GameTestHelper helper, JsonObject lang, ModConfigSpec spec) {
        assertSectionTranslations(helper, lang, spec, spec.getSpec(), List.of());
    }

    private static void assertSectionTranslations(GameTestHelper helper, JsonObject lang, ModConfigSpec spec,
                                                  UnmodifiableConfig config, List<String> prefix) {
        for (UnmodifiableConfig.Entry entry : config.entrySet()) {
            List<String> path = new ArrayList<>(prefix);
            path.add(entry.getKey());
            Object value = entry.getRawValue();
            if (value instanceof UnmodifiableConfig sub) {
                String sectionKey = spec.getLevelTranslationKey(path);
                helper.assertTrue(sectionKey != null && !sectionKey.isBlank(), "Missing translation key for section " + String.join(".", path));
                assertKeyPresent(helper, lang, sectionKey);
                assertKeyPresent(helper, lang, sectionKey + ".tooltip");
                assertKeyPresent(helper, lang, sectionKey + ".button");
                assertSectionTranslations(helper, lang, spec, sub, path);
            } else if (value instanceof ModConfigSpec.ValueSpec valueSpec) {
                String key = valueSpec.getTranslationKey();
                helper.assertTrue(key != null && !key.isBlank(), "Missing translation key for option " + String.join(".", path));
                assertKeyPresent(helper, lang, key);
                assertKeyPresent(helper, lang, key + ".tooltip");
            }
        }
    }

    private static void assertKeyPresent(GameTestHelper helper, JsonObject lang, String key) {
        helper.assertTrue(lang.has(key) && !lang.get(key).getAsString().isBlank(), "Missing or blank en_us translation: " + key);
    }

    private static JsonObject loadEnglishLang(GameTestHelper helper) {
        try (InputStream in = PrincipiaMagica.class.getResourceAsStream("/assets/principiamagica/lang/en_us.json")) {
            helper.assertTrue(in != null, "Could not load /assets/principiamagica/lang/en_us.json from classpath");
            try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(reader).getAsJsonObject();
            }
        } catch (IOException e) {
            helper.fail("Failed to read en_us.json: " + e.getMessage());
            throw new AssertionError(e);
        }
    }

    private static CommentedConfig readToml(Path file) throws IOException {
        try (BufferedReader reader = Files.newBufferedReader(file)) {
            CommentedConfig config = InMemoryCommentedFormat.defaultInstance().createConfig(LinkedHashMap::new);
            new TomlParser().parse(reader, config, ParsingMode.REPLACE);
            return config;
        }
    }

    @FunctionalInterface
    private interface TempDirConsumer {
        void accept(Path dir) throws IOException;
    }

    private static void withTempDir(GameTestHelper helper, TempDirConsumer body) {
        Path dir = null;
        try {
            dir = Files.createTempDirectory("principiamagica-config-test-");
            body.accept(dir);
        } catch (IOException e) {
            helper.fail("Config test IO error: " + e.getMessage());
            throw new AssertionError(e);
        } finally {
            if (dir != null) {
                try (Stream<Path> walk = Files.walk(dir)) {
                    walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException ignored) {
                        }
                    });
                } catch (IOException ignored) {
                }
            }
        }
    }
}
