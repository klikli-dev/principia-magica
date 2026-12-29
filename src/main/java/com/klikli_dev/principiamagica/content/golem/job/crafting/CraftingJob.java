// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.job.GolemJob;
import com.klikli_dev.principiamagica.content.golem.job.SapEffect;
import com.klikli_dev.principiamagica.content.golem.job.WorkTargetFinder;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.GroupKind;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/**
 * Crafts the item of a Recipe Tablet, the golem being the crafter. It gathers the ingredients from its supply containers into its pouch, crafts one
 * item at a time, then delivers the results to a deposit container or the workshop's delivery record.
 * <p>
 * The job shares its container links with the other crafting golems of a shared storage, but not the shared logistics: its own behaviours move the
 * items. The roles are those of the other work jobs, see {@link ContainerRole#DEFAULT_CYCLE}.
 */
public final class CraftingJob implements GolemJob {
    public static final ResourceKey<GolemJob> KEY = ResourceKey.create(PrincipiaMagicaRegistries.Keys.GOLEM_JOB, PrincipiaMagica.loc("crafting"));


    private CraftingJob() {
    }

    public static CraftingJob create() {
        return new CraftingJob();
    }

    @Override
    public String getDescriptionId() {
        return "golem_job." + PrincipiaMagica.MODID + ".crafting";
    }


    @Override
    public boolean hasZone() {
        return false;
    }

    @Override
    public boolean sharesLogistics() {
        return false;
    }

    @Override
    public Optional<GroupKind> groupKind() {
        return Optional.of(GroupKind.CRAFTING);
    }

    /**
     * Sap does nothing for crafting yet: the pouch has a fixed size.
     */
    @Override
    public SapEffect sapEffect() {
        return SapEffect.NONE;
    }

    @Override
    public int below() {
        return 0;
    }

    @Override
    public int above() {
        return 0;
    }

    /**
     * The crafting job has no work targets in zones: its behaviours find their containers from the links.
     */
    @Override
    public WorkTargetFinder targetFinder() {
        return new WorkTargetFinder((level, golem, pos) -> false, (level, golem, pos) -> Optional.empty());
    }

    /**
     * A run saved by PRINCIPIA-4 holds the result alone, with a blank pattern. It takes the pattern of the golem's own tablet if that tablet still
     * makes the run's result, and otherwise the run ends, as it did before runs carried their tablet.
     */
    private static void repairLegacyRun(ServerLevel level, GolemEntity golem) {
        CraftRun run = golem.getCraftRun();
        if (run == null || run.tablet().map(tablet -> !tablet.isBlankPattern()).orElse(true)) {
            return;
        }

        TabletRecipe own = TabletRecipes.resolve(level, RecipeTabletItem.recipeOf(golem.getTablet()));
        if (own.recipe().isPresent() && ItemStack.matches(own.result(), run.result())) {
            golem.setCraftRun(run.withTablet(own));
        } else {
            golem.endCraftRun();
        }
    }

    /**
     * Without a written tablet, or with a tablet whose recipe is gone, the golem cannot craft. Without a supply container it has nothing to craft
     * from, without a deposit container nowhere to put it. The other reasons (no stock target, missing ingredients, no room) come from the
     * behaviours, which report them while they run.
     */
    @Override
    public Optional<GolemStatus> setupProblem(ServerLevel level, GolemEntity golem) {
        repairLegacyRun(level, golem);
        CraftPlanning.endIfOrderGone(level, golem);
        CraftPlanning.trimRun(level, golem);

        CraftingChecklist checklist = CraftingChecklist.evaluate(level, golem);
        for (CraftingChecklist.Entry entry : checklist.entries()) {
            if (entry.kind() == CraftingChecklist.Kind.WORKSTATION) {
                continue;
            }
            Optional<GolemStatus> status = entry.status();
            if (status.isPresent()) {
                return status;
            }
        }

        boolean delivering = golem.getCraftRun() != null && golem.getCraftRun().stage() == CraftStage.DELIVER;
        if (!delivering) {
            return checklist.entry(CraftingChecklist.Kind.WORKSTATION).flatMap(CraftingChecklist.Entry::status);
        }

        return Optional.empty();
    }

    /**
     * Deliver first, then return the pouch's leftovers, then craft and gather: see the behaviours. A run goes through gather, craft and deliver in that
     * order, and it starts only once the pouch holds no leftovers from an earlier run.
     */
    @Override
    public List<BehaviorControl<? super GolemEntity>> createJobBehaviours() {
        // Collecting comes after the gathering: a golem that can start a run starts it, and collects only when it has nothing else to do
        // Fetching from stock comes before gathering, so a golem that can fetch an order's items does not start a craft for them
        // The raw items of a production are carried after the machines' output and before any new run, see CollectForProduction
        // The contents of a returning production go back to storage right after the leftovers, see ReturnProduction
        return List.of(new DeliverCrafted(), new ReturnLeftovers(), new ReturnProduction(), new CollectMachine(false), new CollectForProduction(),
                new CraftForProduction(), new CraftOnce(), new FeedMachine(), new FetchForOrder(), new GatherIngredients(), new CollectMachine(true));
    }
}
