// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.InMemoryCommentedFormat;
import com.electronwill.nightconfig.core.io.ParsingMode;
import com.electronwill.nightconfig.core.io.WritingMode;
import com.electronwill.nightconfig.toml.TomlParser;
import com.electronwill.nightconfig.toml.TomlWriter;
import com.mojang.logging.LogUtils;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.slf4j.Logger;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One-time migration from the old flat config keys to the nested section layout.
 * <p>
 * Runs before NeoForge reads and corrects each config file so existing user values are preserved instead of being dropped.
 * Safe to remove in a future release once flat config files are no longer supported.
 */
public final class ConfigMigration {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final String CLIENT_FILE_NAME = "principiamagica-client.toml";
    public static final String COMMON_FILE_NAME = "principiamagica-common.toml";

    public static final Map<String, String> CLIENT_MAPPINGS = createClientMappings();
    public static final Map<String, String> COMMON_MAPPINGS = createCommonMappings();

    private ConfigMigration() {
    }

    private static Map<String, String> createClientMappings() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("blockHud", "interface.block_info.hud");
        map.put("jadeInfo", "interface.block_info.jade");
        map.put("showPrincipleTooltips", "interface.showPrincipleTooltips");
        map.put("sightEyeScrollSlot", "eye_of_sight.slot.scroll");
        map.put("eyeSlotAnchor", "eye_of_sight.slot.anchor");
        map.put("eyeSlotX", "eye_of_sight.slot.x");
        map.put("eyeSlotY", "eye_of_sight.slot.y");
        map.put("sightGlintRadius", "eye_of_sight.glint.radius");
        map.put("sightGlintBudget", "eye_of_sight.glint.budget");
        map.put("stylusHudAnchor", "stylus.casting_stylus.hud.anchor");
        map.put("stylusHudX", "stylus.casting_stylus.hud.x");
        map.put("stylusHudY", "stylus.casting_stylus.hud.y");
        map.put("stylusActionHints", "stylus.casting_stylus.usage_hints.enabled");
        map.put("stylusActionHintsMerged", "stylus.casting_stylus.usage_hints.merged");
        map.put("stylusActionHintsAnchor", "stylus.casting_stylus.usage_hints.anchor");
        map.put("stylusActionHintsX", "stylus.casting_stylus.usage_hints.x");
        map.put("stylusActionHintsY", "stylus.casting_stylus.usage_hints.y");
        map.put("scarabLineOfSightHalo", "world_display.scarabLineOfSightHalo");
        map.put("orreryPlacementGhosts", "world_display.orreryPlacementGhosts");
        map.put("scribesDeskTutorialSeen", "other.scribesDeskTutorialSeen");
        return Collections.unmodifiableMap(map);
    }

    private static Map<String, String> createCommonMappings() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("workshopPartRange", "golems.workshopPartRange");
        map.put("couriers", "golems.couriers");
        map.put("multiStepCrafting", "golems.multiStepCrafting");
        map.put("protectGolemsFromWipes", "golems.protectGolemsFromWipes");
        return Collections.unmodifiableMap(map);
    }

    /**
     * Migrates a TOML config file on disk if it exists and contains any mapped old keys.
     * Never throws: unreadable or malformed files are logged and left untouched.
     */
    public static boolean migrateFile(Path file, Map<String, String> mappings, ModConfigSpec spec) {
        if (!Files.exists(file)) {
            return false;
        }

        CommentedConfig config;
        try (BufferedReader reader = Files.newBufferedReader(file)) {
            config = InMemoryCommentedFormat.defaultInstance().createConfig(LinkedHashMap::new);
            new TomlParser().parse(reader, config, ParsingMode.REPLACE);
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not read config file {} for migration; leaving it untouched: {}", file, e.getMessage());
            return false;
        }

        if (!migrateConfig(config, mappings, spec)) {
            return false;
        }

        try {
            writeAtomic(file, config);
            LOGGER.info("Migrated legacy config keys in {}", file);
            return true;
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not write migrated config file {}; leaving original untouched: {}", file, e.getMessage());
            return false;
        }
    }

    /**
     * Applies the mapping table to an in-memory config.
     * Returns true if any old key was found and removed/moved.
     */
    public static boolean migrateConfig(CommentedConfig config, Map<String, String> mappings, ModConfigSpec spec) {
        boolean changed = false;

        for (Map.Entry<String, String> entry : mappings.entrySet()) {
            String oldPath = entry.getKey();
            String newPath = entry.getValue();

            if (!config.contains(oldPath)) {
                continue;
            }

            Object oldValue = config.getRaw(oldPath);
            config.remove(oldPath);
            changed = true;

            if (config.contains(newPath)) {
                LOGGER.debug("Skipping migration of {} -> {} because {} is already present", oldPath, newPath, newPath);
                continue;
            }

            Object rawSpec = spec.getSpec().get(newPath);
            if (!(rawSpec instanceof ModConfigSpec.ValueSpec valueSpec)) {
                LOGGER.warn("Config migration target {} does not exist in spec", newPath);
                continue;
            }

            if (valueSpec.test(oldValue)) {
                config.set(newPath, oldValue);
            } else {
                Object defaultValue = valueSpec.getDefault();
                config.set(newPath, defaultValue instanceof Enum<?> e ? e.name() : defaultValue);
                LOGGER.warn("Legacy config value {} = {} is invalid for {}; using default {}", oldPath, oldValue, newPath, defaultValue);
            }
        }

        return changed;
    }

    private static void writeAtomic(Path file, CommentedConfig config) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        Path tempFile = Files.createTempFile(parent, file.getFileName().toString() + ".", ".tmp");
        try {
            new TomlWriter().write(config, tempFile, WritingMode.REPLACE);
            try {
                Files.move(tempFile, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tempFile, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tempFile);
        }
    }
}
