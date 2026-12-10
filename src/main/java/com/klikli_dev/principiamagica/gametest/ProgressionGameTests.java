// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.modonomicon.api.datagen.GeneratedResearchPaths;
import com.klikli_dev.modonomicon.bookstate.BookServices;
import com.klikli_dev.modonomicon.client.gui.book.entry.EntryDisplayState;
import com.klikli_dev.modonomicon.data.BookDataManager;
import com.klikli_dev.modonomicon.research.ResearchServices;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.GolemItem;
import com.klikli_dev.principiamagica.content.golem.spec.GolemSpec;
import com.klikli_dev.principiamagica.content.item.book.PrincipiaItem;
import com.klikli_dev.principiamagica.datagen.advancement.PrincipiaMagicaAdvancementSubProvider;
import com.klikli_dev.principiamagica.datagen.book.golems.AxiomEntry;
import com.klikli_dev.principiamagica.datagen.book.golems.QuickenedClayEntry;
import com.klikli_dev.principiamagica.datagen.book.firstprinciples.FirstPrinciplesCategoryProvider;
import com.klikli_dev.principiamagica.datagen.book.firstprinciples.PrincipiaEntry;
import com.klikli_dev.principiamagica.datagen.book.golems.KudurruEntry;
import com.klikli_dev.principiamagica.datagen.book.firstprinciples.StylusEntry;
import com.klikli_dev.principiamagica.datagen.book.golems.PurposeEntry;
import com.klikli_dev.principiamagica.datagen.book.golems.TheBodyEntry;
import com.klikli_dev.principiamagica.datagen.book.golems.GolemsCategoryProvider;
import com.klikli_dev.principiamagica.datagen.book.golems.AxiomTabletEntry;
import com.klikli_dev.principiamagica.datagen.research.PrincipiaResearch;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.GolemMaterialRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class ProgressionGameTests {

    public static void principiaBookAndFirstEntryLoad(GameTestHelper helper) {
        var book = BookDataManager.get().getBook(PrincipiaItem.PRINCIPIA);
        helper.assertTrue(book != null, "Modonomicon book principia is missing");
        var category = book.getCategory(PrincipiaMagica.loc(FirstPrinciplesCategoryProvider.CATEGORY_ID));
        helper.assertTrue(category != null, "Category first_principles is missing");
        helper.assertTrue(category.getEntry(PrincipiaMagica.loc(FirstPrinciplesCategoryProvider.CATEGORY_ID + "/" + PrincipiaEntry.ENTRY_ID)) != null,
                "Entry principia is missing from Category first_principles");
        helper.succeed();
    }

    public static void principiaRecipeExists(GameTestHelper helper) {
        var server = helper.getLevel().getServer();

        helper.assertTrue(server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, PrincipiaMagica.loc("principia"))).isPresent(),
                "Recipe principia is missing");
        helper.succeed();
    }

    public static void wedgeOfCopperStylusRecipeExists(GameTestHelper helper) {
        var server = helper.getLevel().getServer();

        helper.assertTrue(server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, PrincipiaMagica.loc("copper_stylus"))).isPresent(),
                "Recipe copper_stylus is missing");
        helper.succeed();
    }

    public static void stylusEntryLoads(GameTestHelper helper) {
        var book = BookDataManager.get().getBook(PrincipiaItem.PRINCIPIA);
        helper.assertTrue(book != null, "Modonomicon book principia is missing");
        var category = book.getCategory(PrincipiaMagica.loc(FirstPrinciplesCategoryProvider.CATEGORY_ID));
        helper.assertTrue(category != null, "Category first_principles is missing");
        helper.assertTrue(category.getEntry(PrincipiaMagica.loc(FirstPrinciplesCategoryProvider.CATEGORY_ID + "/" + StylusEntry.ENTRY_ID)) != null,
                "Entry the_stylus is missing from Category first_principles");
        helper.succeed();
    }

    public static void axiomTabletRecipeAndEntryExist(GameTestHelper helper) {
        var server = helper.getLevel().getServer();

        helper.assertTrue(server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, PrincipiaMagica.loc("axiom_tablet"))).isPresent(),
                "Recipe axiom_tablet is missing");
        var book = BookDataManager.get().getBook(PrincipiaItem.PRINCIPIA);
        helper.assertTrue(book != null, "Modonomicon book principia is missing");
        var category = book.getCategory(PrincipiaMagica.loc(GolemsCategoryProvider.CATEGORY_ID));
        helper.assertTrue(category != null, "Category golems is missing");
        helper.assertTrue(category.getEntry(PrincipiaMagica.loc(GolemsCategoryProvider.CATEGORY_ID + "/" + AxiomTabletEntry.ENTRY_ID)) != null,
                "Entry axiom_tablet is missing from Category golems");
        helper.succeed();
    }

    public static void axiomRecipesAndEntryExist(GameTestHelper helper) {
        var server = helper.getLevel().getServer();

        for (var recipe : List.of("imbuing/wet_axiom_of_harvest", "imbuing/wet_axiom_of_felling", "drying/axiom_of_harvest", "drying/axiom_of_felling")) {
            helper.assertTrue(server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, PrincipiaMagica.loc(recipe))).isPresent(),
                    "Recipe " + recipe + " is missing");
        }
        var book = BookDataManager.get().getBook(PrincipiaItem.PRINCIPIA);
        helper.assertTrue(book != null, "Modonomicon book principia is missing");
        var category = book.getCategory(PrincipiaMagica.loc(GolemsCategoryProvider.CATEGORY_ID));
        helper.assertTrue(category != null, "Category golems is missing");
        helper.assertTrue(category.getEntry(PrincipiaMagica.loc(GolemsCategoryProvider.CATEGORY_ID + "/" + AxiomEntry.ENTRY_ID)) != null,
                "Entry axioms is missing from Category golems");
        helper.succeed();
    }

    /**
     * The quickened clay is made by imbuing (see the imbuing recipes), this checks its book entry.
     */
    public static void quickenedRecipeAndEntryExist(GameTestHelper helper) {
        var book = BookDataManager.get().getBook(PrincipiaItem.PRINCIPIA);
        helper.assertTrue(book != null, "Modonomicon book principia is missing");
        var category = book.getCategory(PrincipiaMagica.loc(GolemsCategoryProvider.CATEGORY_ID));
        helper.assertTrue(category != null, "Category golems is missing");
        helper.assertTrue(category.getEntry(PrincipiaMagica.loc(GolemsCategoryProvider.CATEGORY_ID + "/" + QuickenedClayEntry.ENTRY_ID)) != null,
                "Entry quickened_clay is missing from Category golems");
        helper.succeed();
    }

    public static void golemBodyRecipeAndEntryExist(GameTestHelper helper) {
        var server = helper.getLevel().getServer();

        helper.assertTrue(server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, PrincipiaMagica.loc("golem/wood"))).isPresent(),
                "Recipe golem/wood is missing");
        var book = BookDataManager.get().getBook(PrincipiaItem.PRINCIPIA);
        helper.assertTrue(book != null, "Modonomicon book principia is missing");
        var category = book.getCategory(PrincipiaMagica.loc(GolemsCategoryProvider.CATEGORY_ID));
        helper.assertTrue(category != null, "Category golems is missing");
        helper.assertTrue(category.getEntry(PrincipiaMagica.loc(GolemsCategoryProvider.CATEGORY_ID + "/" + TheBodyEntry.ENTRY_ID)) != null,
                "Entry the_body is missing from Category golems");
        helper.succeed();
    }

    public static void purposeEntryExists(GameTestHelper helper) {
        var book = BookDataManager.get().getBook(PrincipiaItem.PRINCIPIA);
        helper.assertTrue(book != null, "Modonomicon book principia is missing");
        var category = book.getCategory(PrincipiaMagica.loc(GolemsCategoryProvider.CATEGORY_ID));
        helper.assertTrue(category != null, "Category golems is missing");
        helper.assertTrue(category.getEntry(PrincipiaMagica.loc(GolemsCategoryProvider.CATEGORY_ID + "/" + PurposeEntry.ENTRY_ID)) != null,
                "Entry purpose is missing from Category golems");
        helper.succeed();
    }

    /**
     * The golem milestones are hidden roots without a display, and they are triggered by the golem criteria.
     */
    public static void golemMilestonesAreHiddenRoots(GameTestHelper helper) {
        var server = helper.getLevel().getServer();

        for (var entry : List.of(
                new Milestone(PrincipiaMagicaAdvancementSubProvider.GOLEM_PLACED, "golem_placed"),
                new Milestone(PrincipiaMagicaAdvancementSubProvider.GOLEM_GIVEN_AXIOM, "golem_given_axiom"))) {
            var holder = server.getAdvancements().get(entry.id());
            helper.assertTrue(holder != null, "Advancement " + entry.id() + " is missing");
            helper.assertTrue(holder.value().display().isEmpty(), "Advancement " + entry.id() + " should have no display");
            helper.assertTrue(holder.value().parent().isEmpty(), "Advancement " + entry.id() + " should be a root");
            helper.assertTrue(holder.value().criteria().containsKey(entry.criterion()),
                    "Advancement " + entry.id() + " should be triggered by " + entry.criterion());
        }
        helper.succeed();
    }

    public static void golemPlacementGrantsResearchFact(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos clicked = helper.absolutePos(new BlockPos(1, 1, 1));
        ItemStack stack = GolemItem.createStack(GolemSpec.of(GolemMaterialRegistry.WOOD));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);

        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(clicked), Direction.UP, clicked, false)));

        helper.assertTrue(ResearchServices.state().getStateFor(player).hasFact(PrincipiaResearch.GOLEM_PLACED.id()),
                "Placing a golem should grant the golem_placed fact");
        helper.succeed();
    }

    public static void axiomGivenGrantsResearchFact(GameTestHelper helper) {
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), new BlockPos(1, 2, 1));
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        golem.setOwnerUUID(player.getUUID());
        ItemStack axiom = ItemRegistry.AXIOM_OF_HARVEST.get().getDefaultInstance();
        player.setItemInHand(InteractionHand.MAIN_HAND, axiom);

        axiom.interactLivingEntity(player, golem, InteractionHand.MAIN_HAND);

        helper.assertTrue(ResearchServices.state().getStateFor(player).hasFact(PrincipiaResearch.GOLEM_GIVEN_AXIOM.id()),
                "Giving an axiom should grant the golem_given_axiom fact");
        helper.succeed();
    }

    public static void kudurruEntryExists(GameTestHelper helper) {
        var book = BookDataManager.get().getBook(PrincipiaItem.PRINCIPIA);
        helper.assertTrue(book != null, "Modonomicon book principia is missing");
        var category = book.getCategory(PrincipiaMagica.loc(GolemsCategoryProvider.CATEGORY_ID));
        helper.assertTrue(category != null, "Category golems is missing");
        helper.assertTrue(category.getEntry(PrincipiaMagica.loc(GolemsCategoryProvider.CATEGORY_ID + "/" + KudurruEntry.ENTRY_ID)) != null,
                "Entry kudurru is missing from Category golems");
        helper.succeed();
    }

    /**
     * The book overhaul categories and the entries moved into them must load: the libation and vessel entries in
     * khemia, the scribing and excavation entries in lost_knowledge and imbuement in works. The old libation, vessels,
     * scribing and excavation categories and the discovering_vessels entry are gone.
     */
    public static void bookCategoriesAndMovedEntriesLoad(GameTestHelper helper) {
        var book = BookDataManager.get().getBook(PrincipiaItem.PRINCIPIA);
        helper.assertTrue(book != null, "Modonomicon book principia is missing");
        for (var categoryId : List.of("khemia", "works", "lost_knowledge")) {
            helper.assertTrue(book.getCategory(PrincipiaMagica.loc(categoryId)) != null,
                    "Category " + categoryId + " is missing");
        }
        for (var categoryId : List.of("libation", "vessels", "scribing", "excavation")) {
            helper.assertTrue(book.getCategory(PrincipiaMagica.loc(categoryId)) == null,
                    "Category " + categoryId + " should be gone");
        }
        helper.assertTrue(book.getCategory(PrincipiaMagica.loc(FirstPrinciplesCategoryProvider.CATEGORY_ID))
                        .getEntry(PrincipiaMagica.loc("first_principles/discovering_vessels")) == null,
                "Entry discovering_vessels should be gone");
        var moved = List.of(
                "khemia/separation", "khemia/natron_bed", "khemia/fire_lift",
                "works/imbuement", "works/kohl_makeup",
                "lost_knowledge/scribes_desk", "lost_knowledge/seshta",
                "lost_knowledge/excavation_sites", "lost_knowledge/scribes_brush", "lost_knowledge/encrusted_relic",
                "khemia/natron", "khemia/libation_slab", "khemia/spout_and_jar",
                "first_principles/discovering_works",
                "first_principles/discovering_scribing", "first_principles/discovering_excavation");
        for (var entryId : moved) {
            var categoryId = entryId.substring(0, entryId.indexOf('/'));
            var category = book.getCategory(PrincipiaMagica.loc(categoryId));
            helper.assertTrue(category.getEntry(PrincipiaMagica.loc(entryId)) != null,
                    "Entry " + entryId + " is missing from Category " + categoryId);
        }
        helper.succeed();
    }

    /**
     * The lost_knowledge category opens when either discovery stage is completed, but each sub-tree root stays locked
     * until its own discovery is done: scribes_desk needs the desk stage of discovering_scribing, excavation_sites
     * needs the relic stage of discovering_excavation.
     */
    public static void lostKnowledgeRootsLockedUntilDiscoveryStages(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        var book = BookDataManager.get().getBook(PrincipiaItem.PRINCIPIA);
        helper.assertTrue(book != null, "Modonomicon book principia is missing");
        var category = book.getCategory(PrincipiaMagica.loc("lost_knowledge"));
        helper.assertTrue(category != null, "Category lost_knowledge is missing");
        var scribesDesk = category.getEntry(PrincipiaMagica.loc("lost_knowledge/scribes_desk"));
        var excavationSites = category.getEntry(PrincipiaMagica.loc("lost_knowledge/excavation_sites"));
        helper.assertTrue(scribesDesk != null, "Entry scribes_desk is missing from Category lost_knowledge");
        helper.assertTrue(excavationSites != null, "Entry excavation_sites is missing from Category lost_knowledge");

        helper.assertTrue(!BookServices.visibility().isVisible(player, category),
                "Category lost_knowledge should be hidden until a discovery stage is completed");
        helper.assertTrue(scribesDesk.getEntryDisplayState(player) != EntryDisplayState.UNLOCKED,
                "Entry scribes_desk should be locked until the discovering_scribing desk stage is completed");
        helper.assertTrue(excavationSites.getEntryDisplayState(player) != EntryDisplayState.UNLOCKED,
                "Entry excavation_sites should be locked until the discovering_excavation relic stage is completed");

        var deskNode = Identifier.fromNamespaceAndPath(PrincipiaMagica.MODID,
                GeneratedResearchPaths.entryResearchNode("principia", PrincipiaMagica.loc("first_principles/discovering_scribing")));
        ResearchServices.state().setNodeStage(player, deskNode, 2);

        helper.assertTrue(BookServices.visibility().isVisible(player, category),
                "Category lost_knowledge should open once the discovering_scribing desk stage is completed");
        helper.assertTrue(scribesDesk.getEntryDisplayState(player) == EntryDisplayState.UNLOCKED,
                "Entry scribes_desk should unlock once the discovering_scribing desk stage is completed");
        helper.assertTrue(excavationSites.getEntryDisplayState(player) != EntryDisplayState.UNLOCKED,
                "Entry excavation_sites should stay locked until the discovering_excavation relic stage is completed");
        helper.succeed();
    }

    private record Milestone(Identifier id, String criterion) {
    }
}
