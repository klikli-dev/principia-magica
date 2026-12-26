// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterMode;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterState;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeRule;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The items a seal's attribute display can show: every registered item, and the variants of the creative search list, such as potions and
 * enchanted books, so that rules on components have items to pass. The client matches them against the rules, once per rule change, in slices
 * over ticks. The match is the same one the sorting uses, see {@link SealConfig#matchesAttributes}.
 */
public final class SealCandidates {

    /**
     * A candidate that passed the rules, with its lower-case name for the search.
     *
     * @param stack the item, a single one
     * @param name  its name, lower-cased
     */
    public record Match(ItemStack stack, String name) {
    }

    private static @Nullable List<ItemStack> universe;

    private SealCandidates() {
    }

    /**
     * @return every item the display can show, built once per session: the default stack of each registered item, then the search tab's variants
     */
    public static List<ItemStack> universe(Level level) {
        if (universe == null) {
            CreativeModeTabs.tryRebuildTabContents(level.enabledFeatures(), false, level.registryAccess());
            Set<ItemStack> all = ItemStackLinkedSet.createTypeAndComponentsSet();
            for (Item item : BuiltInRegistries.ITEM) {
                if (item != Items.AIR) {
                    all.add(item.getDefaultInstance());
                }
            }

            CreativeModeTab search = BuiltInRegistries.CREATIVE_MODE_TAB.getValue(CreativeModeTabs.SEARCH);
            all.addAll(search.getDisplayItems());
            universe = List.copyOf(all);
        }
        return universe;
    }

    /**
     * The job of the rules: the current one if the mode and rules are unchanged, otherwise a new one. The reference item and the display do not
     * count, since neither changes what passes.
     */
    public static Job jobFor(@Nullable Job current, AttributeFilterState attributes, Level level) {
        if (current != null && current.sameRules(attributes.mode(), attributes.rules())) {
            return current;
        }

        return new Job(attributes.mode(), attributes.rules(), level, universe(level));
    }

    /**
     * @return the matches whose name contains the search text, in order. A blank search keeps every match.
     */
    static List<ItemStack> filter(List<Match> matches, String search) {
        String needle = search.trim().toLowerCase(Locale.ROOT);
        List<ItemStack> shown = new ArrayList<>();
        for (Match match : matches) {
            if (needle.isEmpty() || match.name().contains(needle)) {
                shown.add(match.stack());
            }
        }
        return shown;
    }

    /**
     * The matching of the candidates against one set of rules. It checks the candidates in order, a slice per call, and keeps what passes.
     */
    public static final class Job {
        private final AttributeFilterMode mode;
        private final List<AttributeRule> rules;
        private final AttributeFilterState matching;
        private final Level level;
        private final List<ItemStack> candidates;
        private final List<Match> matched = new ArrayList<>();
        private int next;
        private long spentNanos;

        private Job(AttributeFilterMode mode, List<AttributeRule> rules, Level level, List<ItemStack> candidates) {
            this.mode = mode;
            this.rules = List.copyOf(rules);
            this.matching = new AttributeFilterState(ItemStack.EMPTY, mode, this.rules);
            this.level = level;
            this.candidates = candidates;
        }

        boolean sameRules(AttributeFilterMode otherMode, List<AttributeRule> otherRules) {
            return this.mode == otherMode && this.rules.equals(otherRules);
        }

        /**
         * Checks candidates until the budget is spent, and at least one. The clock is read after each candidate, so a budget is never overrun by
         * more than one check.
         */
        public void advance(long budgetNanos) {
            long start = System.nanoTime();
            long end = start + budgetNanos;
            while (this.next < this.candidates.size()) {
                ItemStack stack = this.candidates.get(this.next++);
                if (SealConfig.matchesAttributes(this.matching, stack, this.level)) {
                    this.matched.add(new Match(stack, stack.getHoverName().getString().toLowerCase(Locale.ROOT)));
                }
                if (System.nanoTime() >= end) {
                    break;
                }
            }
            this.spentNanos += System.nanoTime() - start;
        }

        public boolean done() {
            return this.next >= this.candidates.size();
        }

        public int checked() {
            return this.next;
        }

        public int total() {
            return this.candidates.size();
        }

        public List<Match> matched() {
            return this.matched;
        }

        /**
         * @return the total time the checks took, in nanoseconds
         */
        public long spentNanos() {
            return this.spentNanos;
        }
    }
}
