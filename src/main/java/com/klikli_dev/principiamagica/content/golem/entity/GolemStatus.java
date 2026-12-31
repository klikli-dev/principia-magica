// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.entity;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/**
 * Status shown in the GUI. Declaration order is priority: when several blockers are active, the first one wins.
 */
public enum GolemStatus {
    OK,
    NO_PURPOSE,
    /**
     * The golem is in another dimension than the one its container links were made in. The links stay stored, but are not used here.
     */
    OTHER_DIMENSION,
    NO_ZONE,
    /**
     * The storage job has no sorted or catch-all container linked that it can use.
     */
    NO_STORAGE,
    MISSING_TOOL,
    /**
     * The crafting golem has no container linked that it may take items from.
     */
    NO_SUPPLY,
    NO_DEPOSIT,
    DEPOSIT_FULL,
    /**
     * The storage job carries items that no sorted container has room for, and no catch-all container takes them back.
     */
    STORAGE_FULL,
    /**
     * The storage job has items in a sorted or catch-all container that the golem cannot reach, e.g. the container has no free side to stand on.
     */
    CONTAINER_UNREACHABLE,
    /**
     * An intake container holds an item that has no sorted home and no catch-all container with room, so it waits in the intake.
     */
    INTAKE_STUCK,
    NEEDS_SUPPLIES,
    /**
     * The crafting golem's tablet is blank: no pattern is written on it yet.
     */
    NO_RECIPE,
    /**
     * The crafting golem's tablet names a recipe that no longer exists, or no longer makes the tablet's result.
     */
    RECIPE_GONE,
    /**
     * The crafting golem has a recipe, but no container keeps its item in stock.
     */
    NO_TARGET,
    /**
     * The crafting golem is short of an ingredient: no linked container holds one it may take.
     */
    MISSING_INGREDIENT,
    /**
     * The crafting golem cannot put its results into the container that keeps them in stock: the container is full.
     */
    NO_ROOM,
    /**
     * The crafting golem's recipe is made in a machine, and no machine of its kind is marked in the workshop.
     */
    NO_MACHINE,
    /**
     * The machines of the crafting golem's recipe are marked, but none is free: each runs a batch, or another golem reserved it.
     */
    NO_FREE_MACHINE,
    /**
     * A crafting golem waiting for a machine (its own linked machine, or a workshop machine batch) to finish. The machine is named in the status.
     */
    WAITING_MACHINE,
    /**
     * The crafting golem has no board and no work mat linked for its bench recipe.
     */
    NO_MAT,
    /**
     * The crafting golem's linked work mat is currently reserved by another golem.
     */
    MAT_BUSY,
    /**
     * The crafting golem has no board and its craft amount is 0 (and unlimited is off).
     */
    IDLE_ZERO;

    /**
     * How a status is shown to the player. Both the golem GUI and the icon above the golem in the world derive their icon from this.
     */
    public enum Severity {
        /**
         * Working normally.
         */
        OK,
        /**
         * Without a purpose. A calm state, shown with an idle icon in the GUI only.
         */
        IDLE,
        /**
         * Can be fixed in the golem's setup, e.g. a missing tool.
         */
        WARNING,
        /**
         * Blocked, e.g. no zone or no deposit.
         */
        PROBLEM
    }

    /**
     * @return true if the status needs the player's attention. Purposeless is a calm state, not a problem.
     */
    public boolean isProblem() {
        return this.severity() == Severity.WARNING || this.severity() == Severity.PROBLEM;
    }

    /**
     * @return how severe this status is for the player, see {@link Severity}.
     */
    public Severity severity() {
        return switch (this) {
            case OK -> Severity.OK;
            case NO_PURPOSE, NO_FREE_MACHINE, WAITING_MACHINE, MAT_BUSY, IDLE_ZERO -> Severity.IDLE;
            case MISSING_TOOL, NEEDS_SUPPLIES, NO_RECIPE, NO_TARGET, NO_MACHINE, NO_MAT -> Severity.WARNING;
            case NO_ZONE, OTHER_DIMENSION, NO_STORAGE, NO_SUPPLY, NO_DEPOSIT, DEPOSIT_FULL, STORAGE_FULL, CONTAINER_UNREACHABLE, INTAKE_STUCK,
                 RECIPE_GONE, MISSING_INGREDIENT, NO_ROOM -> Severity.PROBLEM;
        };
    }

    public String translationKey() {
        return "golem_status.principiamagica." + this.name().toLowerCase(Locale.ROOT);
    }

    /**
     * @return the one-line status text, e.g. "Carve a footprint with the Copper Stylus." The GUI can show it as a hint or a tooltip.
     */
    public Component description() {
        return Component.translatable(this.translationKey() + ".description");
    }

    /**
     * @return the status headline, naming the item it waits for when the status names one, e.g. "Waiting for Furnace"
     */
    public MutableComponent title(ItemStack named) {
        if (this == WAITING_MACHINE && !named.isEmpty()) {
            return Component.translatable(this.translationKey() + ".title", named.getHoverName());
        }
        return Component.translatable(this.translationKey());
    }

    /**
     * The status text with the item it is about. A missing ingredient names the item and, if there is one, the result the golem crafts. Other
     * statuses, and a missing ingredient without an item, have the plain description.
     *
     * @param missing  one example item of the ingredient the golem is short of, or empty
     * @param crafting the result of the golem's tablet, or empty
     * @return the one-line status text
     */
    public Component description(ItemStack missing, ItemStack crafting) {
        return this.description(missing, 0, crafting);
    }

    /**
     * The status text with the item and exact missing amount for the next craft.
     *
     * @param missing       one example item of the ingredient the golem is short of, or empty
     * @param missingAmount how many more items the next craft needs, or 0 if unknown
     * @param crafting      the result of the golem's tablet, or empty
     * @return the one-line status text
     */
    public Component description(ItemStack missing, int missingAmount, ItemStack crafting) {
        if (this != MISSING_INGREDIENT || missing.isEmpty()) {
            return this.description();
        }

        if (missingAmount > 0) {
            return Component.translatable(this.translationKey() + ".needs", missingAmount, missing.getHoverName());
        }

        if (crafting.isEmpty()) {
            return Component.translatable(this.translationKey() + ".named", missing.getHoverName());
        }

        return Component.translatable(this.translationKey() + ".named_for", missing.getHoverName(), crafting.getHoverName());
    }

    /**
     * @return whether this status names the item in the status text as well as its own description
     */
    public boolean namesItem(ItemStack missing) {
        return !missing.isEmpty() && this == MISSING_INGREDIENT;
    }
}
