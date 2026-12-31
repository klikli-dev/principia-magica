// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.entity;

import com.klikli_dev.principiamagica.Config;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.brigadier.context.ParsedArgument;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Protects golems from untargeted entity wipes (such as {@code /kill @e[type=!player]}, {@code /execute as @e run kill @s},
 * or direct {@code entity.kill(level)} calls) unless the golem is specifically targeted.
 */
public final class GolemWipeProtection {
    private static final Set<UUID> TARGETED_KILL_IDS = new HashSet<>();

    private GolemWipeProtection() {
    }

    /**
     * Returns whether a {@code GENERIC_KILL} damage source should be blocked for the given golem.
     */
    public static boolean shouldBlockKill(GolemEntity golem, ServerLevel level) {
        if (!Config.PROTECT_GOLEMS_FROM_WIPES.get()) {
            return false;
        }
        return !TARGETED_KILL_IDS.remove(golem.getUUID());
    }

    public static void onServerTickPre(ServerTickEvent.Pre event) {
        TARGETED_KILL_IDS.clear();
    }

    public static void onServerTickPost(ServerTickEvent.Post event) {
        TARGETED_KILL_IDS.clear();
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        TARGETED_KILL_IDS.clear();
    }

    public static void onCommand(CommandEvent event) {
        TARGETED_KILL_IDS.clear();
        if (!Config.PROTECT_GOLEMS_FROM_WIPES.get()) {
            return;
        }

        ParseResults<CommandSourceStack> parse = event.getParseResults();
        if (!parse.getExceptions().isEmpty() || parse.getReader().canRead()) {
            return;
        }

        CommandContextBuilder<CommandSourceStack> root = parse.getContext();
        CommandContextBuilder<CommandSourceStack> terminal = root;
        CommandContextBuilder<CommandSourceStack> lastExecuteAs = null;

        CommandContextBuilder<CommandSourceStack> current = root;
        while (current != null) {
            if (isExecuteAsContext(current)) {
                lastExecuteAs = current;
            }
            terminal = current;
            current = current.getChild();
        }

        List<ParsedCommandNode<CommandSourceStack>> terminalNodes = terminal.getNodes();
        if (terminalNodes.isEmpty() || !"kill".equals(terminalNodes.getFirst().getNode().getName())) {
            return;
        }

        String input = parse.getReader().getString();
        String golemTypeId = EntityTypeRegistry.GOLEM.getId().toString();
        CommandSourceStack source = root.getSource();
        ParsedArgument<CommandSourceStack, ?> killTargetsArg = terminal.getArguments().get("targets");

        ParsedArgument<CommandSourceStack, ?> governedArg;
        EntitySelector governedSelector;

        if (killTargetsArg != null && killTargetsArg.getResult() instanceof EntitySelector selector) {
            if (!selector.isSelfSelector()) {
                governedArg = killTargetsArg;
                governedSelector = selector;
            } else {
                String selfRaw = killTargetsArg.getRange().get(input);
                TargetKind selfFilter = classifySelfOptions(selfRaw, golemTypeId);
                if (selfFilter == TargetKind.SPECIFICALLY_TARGETED) {
                    markSelfIfGolem(source);
                    return;
                }
                if (selfFilter == TargetKind.NOT_GOLEM) {
                    return;
                }
                if (lastExecuteAs == null) {
                    markSelfIfGolem(source);
                    return;
                }
                governedArg = lastExecuteAs.getArguments().get("targets");
                if (governedArg == null || !(governedArg.getResult() instanceof EntitySelector asSelector)) {
                    return;
                }
                governedSelector = asSelector;
            }
        } else {
            if (lastExecuteAs == null) {
                markSelfIfGolem(source);
                return;
            }
            governedArg = lastExecuteAs.getArguments().get("targets");
            if (governedArg == null || !(governedArg.getResult() instanceof EntitySelector asSelector)) {
                return;
            }
            governedSelector = asSelector;
        }

        String raw = governedArg.getRange().get(input);
        TargetKind kind = classify(governedSelector, raw, golemTypeId);
        if (kind == TargetKind.SPECIFICALLY_TARGETED) {
            markTargets(source, governedSelector);
        } else if (kind == TargetKind.BROAD_WIPE) {
            String rewrittenSelector = excludeGolemFromSelector(raw, golemTypeId);
            StringRange range = governedArg.getRange();
            String rewrittenInput = input.substring(0, range.getStart()) + rewrittenSelector + input.substring(range.getEnd());
            ParseResults<CommandSourceStack> rewritten = source.getServer().getCommands().getDispatcher().parse(rewrittenInput, source);
            if (rewritten.getExceptions().isEmpty() && !rewritten.getReader().canRead()) {
                event.setParseResults(rewritten);
            }
        }
    }

    private static void markSelfIfGolem(CommandSourceStack source) {
        if (source.getEntity() instanceof GolemEntity golem) {
            TARGETED_KILL_IDS.add(golem.getUUID());
        }
    }

    private static void markTargets(CommandSourceStack source, EntitySelector selector) {
        try {
            for (Entity entity : selector.findEntities(source)) {
                if (entity instanceof GolemEntity golem) {
                    TARGETED_KILL_IDS.add(golem.getUUID());
                }
            }
        } catch (CommandSyntaxException ignored) {
        }
    }

    private static boolean isExecuteAsContext(CommandContextBuilder<CommandSourceStack> context) {
        List<ParsedCommandNode<CommandSourceStack>> nodes = context.getNodes();
        if (nodes.size() == 3) {
            return "execute".equals(nodes.get(0).getNode().getName())
                    && "as".equals(nodes.get(1).getNode().getName())
                    && "targets".equals(nodes.get(2).getNode().getName());
        }
        if (nodes.size() == 2) {
            return "as".equals(nodes.get(0).getNode().getName())
                    && "targets".equals(nodes.get(1).getNode().getName());
        }
        return false;
    }

    private static @Nullable TargetKind classifySelfOptions(String raw, String golemTypeId) {
        List<SelectorOption> options = parseOptions(raw);
        if (options == null || options.isEmpty()) {
            return null;
        }
        boolean alreadyExcludesGolem = false;
        boolean hasSpecificFilter = false;
        for (SelectorOption option : options) {
            String key = option.key();
            String value = option.value();
            if ("type".equals(key)) {
                if (!value.startsWith("!")) {
                    if (value.equals(golemTypeId) || value.startsWith("#")) {
                        return TargetKind.SPECIFICALLY_TARGETED;
                    }
                    return TargetKind.NOT_GOLEM;
                } else {
                    String negated = value.substring(1).trim();
                    if (negated.equals(golemTypeId)) {
                        alreadyExcludesGolem = true;
                    }
                }
            } else if ("name".equals(key) && !value.startsWith("!")) {
                hasSpecificFilter = true;
            } else if ("tag".equals(key) && !value.startsWith("!") && !value.isEmpty()) {
                hasSpecificFilter = true;
            } else if ("nbt".equals(key) && !value.startsWith("!")) {
                hasSpecificFilter = true;
            } else if ("team".equals(key) && !value.startsWith("!") && !value.isEmpty()) {
                hasSpecificFilter = true;
            }
        }
        if (alreadyExcludesGolem) {
            return TargetKind.NOT_GOLEM;
        }
        return hasSpecificFilter ? TargetKind.SPECIFICALLY_TARGETED : null;
    }

    private static TargetKind classify(EntitySelector selector, String raw, String golemTypeId) {
        if (!selector.usesSelector()) {
            return TargetKind.SPECIFICALLY_TARGETED;
        }
        if (!selector.includesEntities()) {
            return TargetKind.NOT_GOLEM;
        }
        if (selector.getMaxResults() == 1) {
            return TargetKind.SPECIFICALLY_TARGETED;
        }

        List<SelectorOption> options = parseOptions(raw);
        if (options == null || options.isEmpty()) {
            return TargetKind.BROAD_WIPE;
        }

        boolean alreadyExcludesGolem = false;
        boolean hasSpecificFilter = false;

        for (SelectorOption option : options) {
            String key = option.key();
            String value = option.value();
            if ("type".equals(key)) {
                if (!value.startsWith("!")) {
                    if (value.equals(golemTypeId) || value.startsWith("#")) {
                        return TargetKind.SPECIFICALLY_TARGETED;
                    }
                    return TargetKind.NOT_GOLEM;
                } else {
                    String negated = value.substring(1).trim();
                    if (negated.equals(golemTypeId)) {
                        alreadyExcludesGolem = true;
                    }
                }
            } else if ("name".equals(key) && !value.startsWith("!")) {
                hasSpecificFilter = true;
            } else if ("tag".equals(key) && !value.startsWith("!") && !value.isEmpty()) {
                hasSpecificFilter = true;
            } else if ("nbt".equals(key) && !value.startsWith("!")) {
                hasSpecificFilter = true;
            } else if ("team".equals(key) && !value.startsWith("!") && !value.isEmpty()) {
                hasSpecificFilter = true;
            }
        }

        if (alreadyExcludesGolem) {
            return TargetKind.NOT_GOLEM;
        }
        return hasSpecificFilter ? TargetKind.SPECIFICALLY_TARGETED : TargetKind.BROAD_WIPE;
    }

    private static String excludeGolemFromSelector(String raw, String golemTypeId) {
        String addition = "type=!" + golemTypeId;
        int open = raw.indexOf('[');
        int close = raw.lastIndexOf(']');
        if (open < 0 || close < open) {
            return raw + "[" + addition + "]";
        }
        String inner = raw.substring(open + 1, close).trim();
        if (inner.isEmpty()) {
            return raw.substring(0, open + 1) + addition + raw.substring(close);
        }
        if (inner.endsWith(",")) {
            return raw.substring(0, close) + addition + raw.substring(close);
        }
        return raw.substring(0, close) + "," + addition + raw.substring(close);
    }

    private static @Nullable List<SelectorOption> parseOptions(String raw) {
        int open = raw.indexOf('[');
        int close = raw.lastIndexOf(']');
        if (open < 0 || close < open) {
            return null;
        }
        String inner = raw.substring(open + 1, close);
        List<SelectorOption> options = new ArrayList<>();

        int start = 0;
        int braces = 0;
        int brackets = 0;
        char quote = 0;
        boolean escaped = false;

        for (int i = 0; i <= inner.length(); i++) {
            boolean atEnd = i == inner.length();
            char c = atEnd ? ',' : inner.charAt(i);
            if (!atEnd) {
                if (escaped) {
                    escaped = false;
                    continue;
                }
                if (quote != 0) {
                    if (c == '\\') {
                        escaped = true;
                    } else if (c == quote) {
                        quote = 0;
                    }
                    continue;
                }
                if (c == '"' || c == '\'') {
                    quote = c;
                    continue;
                }
                if (c == '{') {
                    braces++;
                    continue;
                }
                if (c == '}') {
                    braces--;
                    continue;
                }
                if (c == '[') {
                    brackets++;
                    continue;
                }
                if (c == ']') {
                    brackets--;
                    continue;
                }
            }
            if (c == ',' && braces == 0 && brackets == 0 && quote == 0) {
                String entry = inner.substring(start, i).trim();
                start = i + 1;
                if (entry.isEmpty()) {
                    continue;
                }
                int eq = entry.indexOf('=');
                if (eq > 0) {
                    String key = entry.substring(0, eq).trim().toLowerCase(Locale.ROOT);
                    String value = entry.substring(eq + 1).trim();
                    options.add(new SelectorOption(key, value));
                }
            }
        }
        return options;
    }

    private enum TargetKind {
        NOT_GOLEM,
        BROAD_WIPE,
        SPECIFICALLY_TARGETED
    }

    private record SelectorOption(String key, String value) {
    }
}
