// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The operations on the productions: the only place that changes them. A production is saved in {@link Workshops}, one per order, and its silos are
 * owned by its order while it lasts. Every change keeps the rules of {@link Production#problem()}.
 * <p>
 * The reserved items are never stored: they are what the collecting productions still have to collect, see {@link #reserved}.
 */
public final class Productions {

    /**
     * Whether the golems start productions on their own. Off for now: the gametests turn it on for their own workshop, see {@link #enableFor}.
     */
    public static final boolean ENABLED = false;

    /**
     * The workshops that start productions in the tests, by id. Transient, and never on in a game.
     */
    private static final Set<UUID> ENABLED_FOR_TESTS = new HashSet<>();

    private Productions() {
    }

    /**
     * Turns the production feature on for one workshop, for the gametests. Other workshops, and scenes running at the same time, are not changed.
     */
    public static void enableFor(UUID workshop) {
        ENABLED_FOR_TESTS.add(workshop);
    }

    /**
     * @return whether the feature is on for the workshop: on for all workshops when {@link #ENABLED} is set, else for the ones a test enabled
     */
    public static boolean enabledFor(UUID workshop) {
        return ENABLED || ENABLED_FOR_TESTS.contains(workshop);
    }

    /**
     * @return the production that makes the order's items, if one is kept
     */
    public static Optional<Production> of(ServerLevel level, UUID order) {
        return Workshops.of(level).production(order);
    }

    /**
     * @return what the production still has to collect, per kind: its plan's raw items minus what it collected. Kinds with nothing left are not listed.
     */
    public static List<Amount> outstanding(Production production) {
        List<Amount> outstanding = new ArrayList<>();
        for (Amount raw : production.plan().raw()) {
            int left = raw.count() - production.collectedOf(raw.item());
            if (left > 0) {
                outstanding.add(new Amount(raw.item(), left));
            }
        }
        return outstanding;
    }

    /**
     * Collects items of a kind into the production, as many as the plan still takes of the kind, up to the count. Counts only what the plan takes:
     * nothing above {@link Production#rawOf} is collected.
     *
     * @return how many were collected
     */
    public static int collect(ServerLevel level, UUID order, ItemStack kind, int count) {
        Workshops data = Workshops.of(level);
        Optional<Production> found = data.production(order);
        if (found.isEmpty() || count <= 0 || kind.isEmpty()) {
            return 0;
        }

        Production production = found.get();
        int taken = Math.min(count, production.rawOf(kind) - production.collectedOf(kind));
        if (taken <= 0) {
            return 0;
        }

        List<Amount> collected = new ArrayList<>(production.collected());
        boolean merged = false;
        for (int index = 0; index < collected.size(); index++) {
            Amount made = collected.get(index);
            if (ItemStack.isSameItemSameComponents(made.item(), kind)) {
                collected.set(index, new Amount(made.item(), made.count() + taken));
                merged = true;
                break;
            }
        }
        if (!merged) {
            collected.add(new Amount(kind.copyWithCount(1), taken));
        }
        data.putProduction(production.withCollected(collected));
        return taken;
    }

    /**
     * Ends the production of the order. A production that collected nothing and whose silos are empty leaves, and its silos are released. One that
     * holds items goes to {@link Production.Stage#RETURNING} and keeps its silos: the items wait there to go back to the storage.
     */
    public static void end(ServerLevel level, UUID order) {
        Workshops data = Workshops.of(level);
        Optional<Production> found = data.production(order);
        if (found.isEmpty()) {
            return;
        }

        Production production = found.get();
        if (!production.collected().isEmpty() || holdsItems(level, production)) {
            data.putProduction(production.withStage(Production.Stage.RETURNING));
            return;
        }

        release(level, production);
        data.removeProduction(order);
    }

    /**
     * Releases the loaded silos the production owns, if they are empty: their owner is cleared. A silo with items, or an unloaded silo, keeps its owner.
     */
    static void release(ServerLevel level, Production production) {
        for (BlockPos pos : production.silos()) {
            Optional<SiloBlockEntity> silo = siloAt(level, pos);
            if (silo.isPresent() && silo.get().owner().equals(Optional.of(production.order())) && silo.get().used() == 0) {
                silo.get().setOwner(Optional.empty());
            }
        }
    }

    /**
     * @return whether a loaded silo of the production holds items, so the production cannot just leave
     */
    static boolean holdsItems(ServerLevel level, Production production) {
        for (BlockPos pos : production.silos()) {
            Optional<SiloBlockEntity> silo = siloAt(level, pos);
            if (silo.isPresent() && silo.get().used() > 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return the silo at the position, if its chunk is loaded and a silo block entity is there
     */
    static Optional<SiloBlockEntity> siloAt(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof SiloBlockEntity silo)) {
            return Optional.empty();
        }
        return Optional.of(silo);
    }
}
