// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.modonomicon.research.ResearchServices;
import com.klikli_dev.modonomicon.research.state.ResearchStateManager;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderMessages;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Result;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Space;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Start;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopResearch;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardSnapshots;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloBlockEntity;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The start of a production: what the golems check before they plan one, in that order, and what a started production owns. The silos are chosen with
 * the fewest of them, then the least waste; no silo has two owners; and the places follow the planning desks.
 */
public final class ProductionStartGameTests {

    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos CHEST_POS = new BlockPos(2, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 0);
    private static final BlockPos SILO_POS = new BlockPos(8, 2, 0);
    private static final BlockPos MAT_POS = new BlockPos(8, 2, 2);
    private static final BlockPos DESK_POS = new BlockPos(8, 2, 4);
    private static final BlockPos DESK_TWO_POS = new BlockPos(8, 2, 6);

    private ProductionStartGameTests() {
    }

    /**
     * A workshop as a scene: a golem with a tablet that crafts from a chest, a shelf with the logs-to-planks tablet, and the board, connected and owned.
     *
     * @param board the absolute position of the board
     * @param id    the id of the workshop
     */
    record Scene(ServerLevel level, GolemEntity golem, ServerPlayer player, BlockPos board, UUID id) {

        Workshop workshop() {
            return Workshops.of(level).get(id).orElseThrow();
        }

        Order order(ItemStack result, int amount) {
            return new Order(UUID.randomUUID(), result, amount, 0, Optional.empty(), Optional.empty(), 0L);
        }

        Result tryStart(Order order) {
            return Productions.tryStart(level, workshop(), order);
        }
    }

    /**
     * The scene: the golem's tablet, and the chest's stock. The chest is linked to the golem, and the shelf holds the logs-to-planks tablet. The
     * feature is on for the workshop only when {@code enabled} is set.
     */
    static Scene scene(GameTestHelper helper, boolean enabled, ItemStack tablet, ItemStack... chestStock) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        StorageGameTests.chest(helper, CHEST_POS, chestStock);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS,
                List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH)), tablet);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopRecipeGameTests.workshopWithShelf(helper, golem, player);
        WorkshopRecipeGameTests.shelf(helper).addTablet(CraftingGameTests.tablet(helper, Items.OAK_LOG, null, null, null, null, null, null, null, null));
        BlockPos board = helper.absolutePos(BOARD_POS);
        UUID id = WorkshopBoards.at(level, board).orElseThrow().id();
        if (enabled) {
            Productions.enableFor(id);
        } else {
            Productions.disableFor(id);
        }
        MockPlayers.onTestEnd(helper, () -> WorkshopBoards.dissolve(level, id));
        return new Scene(level, golem, player, board, id);
    }

    /**
     * The chest scene, enabled: the golem crafts chests from planks, and the planks come from the logs in the chest.
     */
    static Scene chestScene(GameTestHelper helper, ItemStack... chestStock) {
        return scene(helper, true, chestTablet(helper), chestStock);
    }

    /**
     * The tablet of the chest scene: a chest of planks. Golems added to the scene take the same tablet.
     */
    static ItemStack chestTablet(GameTestHelper helper) {
        return CraftingGameTests.tablet(helper, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, null,
                Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS);
    }

    /**
     * The chest of the scene, the position of the chest that the golems take their logs from.
     */
    static BlockPos chestPos() {
        return CHEST_POS;
    }

    /**
     * The position of the scene's work mat.
     */
    static BlockPos matPos() {
        return MAT_POS;
    }

    /**
     * Links the silo as a part of the scene's workshop.
     */
    static void linkSilo(GameTestHelper helper, Scene scene) {
        WorkshopBuiltPartsGameTests.placeSilo(helper, SILO_POS);
        helper.assertTrue(WorkshopBoards.togglePart(scene.player(), scene.level(), scene.board(), helper.absolutePos(SILO_POS), scene.golem())
                == WorkshopBoards.PartResult.LINKED, "The silo links");
    }

    /**
     * Links a work mat as a part of the scene's workshop.
     */
    static void linkMat(GameTestHelper helper, Scene scene) {
        helper.setBlock(MAT_POS, BlockRegistry.WORK_MAT.get());
        helper.assertTrue(WorkshopBoards.togglePart(scene.player(), scene.level(), scene.board(), helper.absolutePos(MAT_POS), scene.golem())
                == WorkshopBoards.PartResult.LINKED, "The mat links");
    }

    /**
     * Links a planning desk at the position as a part of the scene's workshop.
     */
    static void linkDesk(GameTestHelper helper, Scene scene, BlockPos pos) {
        helper.setBlock(pos, BlockRegistry.PLANNING_DESK.get());
        helper.assertTrue(WorkshopBoards.togglePart(scene.player(), scene.level(), scene.board(), helper.absolutePos(pos), scene.golem())
                == WorkshopBoards.PartResult.LINKED, "The desk links");
    }

    /**
     * @return the position of the scene's first or second planning desk
     */
    static BlockPos deskPos(int index) {
        return index == 0 ? DESK_POS : DESK_TWO_POS;
    }

    static SiloBlockEntity silo(GameTestHelper helper) {
        return SiloGameTests.silo(helper, SILO_POS);
    }

    /**
     * With the feature off nothing changes: the start is refused as disabled, no production is kept, and the silo stays unowned.
     */
    public static void startIsOffWithoutTheFeature(GameTestHelper helper) {
        Scene scene = scene(helper, false, CraftingGameTests.torchTablet(helper), new ItemStack(Items.OAK_LOG, 2));
        linkSilo(helper, scene);
        linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(order).start() == Start.DISABLED, "A workshop without the feature is refused, got " + scene.tryStart(order));
        helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "No production is kept");
        helper.assertTrue(silo(helper).owner().isEmpty(), "The silo stays unowned");
        helper.succeed();
    }

    /**
     * A start needs a silo and a mat: without a silo it is NO_PARTS, and with a silo but no mat it is NO_PARTS too; with both it starts.
     */
    public static void startNeedsASiloAndAMat(GameTestHelper helper) {
        Scene scene = chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(order).start() == Start.NO_PARTS, "Without a silo nothing starts");

        linkSilo(helper, scene);
        helper.assertTrue(scene.tryStart(order).start() == Start.NO_PARTS, "Without a mat nothing starts");

        linkMat(helper, scene);
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "With a silo and a mat the chest starts, got " + scene.tryStart(order));
        helper.succeed();
    }

    /**
     * One crafting golem and one chest with logs, linked by a single stylus click: the click links it as both, so the golem takes the log from
     * it, crafts sticks through the workshop's silo and mat, and puts the sticks back into the same chest, leaving its pouch empty.
     */
    public static void singleStylusClickLinksChestForSticksOrder(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        StorageGameTests.chest(helper, CHEST_POS, new ItemStack(Items.OAK_LOG, 1));
        ItemStack sticksTablet = CraftingGameTests.tablet(helper, Items.OAK_PLANKS, null, null, Items.OAK_PLANKS, null, null, null, null, null);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(), sticksTablet);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopRecipeGameTests.workshopWithShelf(helper, golem, player);
        WorkshopRecipeGameTests.shelf(helper).addTablet(CraftingGameTests.tablet(helper, Items.OAK_LOG, null, null, null, null, null, null, null, null));
        BlockPos board = helper.absolutePos(BOARD_POS);
        UUID id = WorkshopBoards.at(level, board).orElseThrow().id();
        Productions.enableFor(id);

        BlockPos chest = helper.absolutePos(CHEST_POS);
        player.setPos(Vec3.atCenterOf(helper.absolutePos(GOLEM_POS)));
        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        stylus.set(DataComponentRegistry.STYLUS_SELECTION.get(), golem.getUUID());
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        player.setShiftKeyDown(false);
        stylus.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(chest), Direction.UP, chest, false)));
        List<ContainerLink> links = golem.getWorkplace(level).orElseThrow().links();
        helper.assertTrue(links.size() == 1 && links.getFirst().pos().equals(chest) && links.getFirst().role() == ContainerRole.BOTH,
                "A single stylus click should link the chest as both, got " + links);

        linkSilo(helper, new Scene(level, golem, player, board, id));
        linkMat(helper, new Scene(level, golem, player, board, id));
        // Floor around the silo and mat, as in the broken-silo scene, so the golem can reach them
        for (BlockPos pos : BlockPos.betweenClosed(SILO_POS.offset(0, -1, 0), SILO_POS.offset(1, -1, 7))) {
            helper.setBlock(pos, Blocks.STONE);
        }

        Order order = new Order(UUID.randomUUID(), new ItemStack(Items.STICK), 4, 0, Optional.of(chest), Optional.empty(), 0L);
        Workshops.of(level).update(id, workshop -> workshop.withOrders(List.of(order)));
        helper.assertTrue(Productions.tryStart(level, Workshops.of(level).get(id).orElseThrow(), order).start() == Start.STARTED,
                "The sticks order starts");
        Productions.enableCraftingFor(id);
        helper.succeedWhen(() -> {
            Container container = (Container) level.getBlockEntity(chest);
            helper.assertTrue(container.countItem(Items.STICK) == 4, "The sticks should end up in the chest, it holds " + container.countItem(Items.STICK));
            helper.assertTrue(golem.getPouch().isEmpty(), "Nothing should stay in the golem's pouch, it holds " + golem.getPouch().stacks());
        });
    }

    /**
     * Crafts a golem can make in one step are not a production: a torch from coal and a stick in the chest is NOT_NEEDED.
     */
    public static void singleStepCoveredIsNotNeeded(GameTestHelper helper) {
        Scene scene = scene(helper, true, CraftingGameTests.torchTablet(helper), new ItemStack(Items.COAL, 8), new ItemStack(Items.STICK, 2));
        linkSilo(helper, scene);
        linkMat(helper, scene);
        helper.assertTrue(scene.tryStart(scene.order(new ItemStack(Items.TORCH), 4)).start() == Start.NOT_NEEDED,
                "Torches are made in one step from the chest, so no production starts");
        helper.succeed();
    }

    /**
     * A chest with no logs in the storage: the plan is missing them, and the start says MISSING.
     */
    public static void missingItemsAreMissing(GameTestHelper helper) {
        Scene scene = chestScene(helper);
        linkSilo(helper, scene);
        linkMat(helper, scene);
        helper.assertTrue(scene.tryStart(scene.order(new ItemStack(Items.CHEST), 1)).start() == Start.MISSING,
                "A chest without logs in the storage is missing");
        helper.succeed();
    }

    /**
     * A huge amount is beyond the bounds of a plan: TOO_LARGE, not a plan.
     */
    public static void hugeAmountIsTooLarge(GameTestHelper helper) {
        Scene scene = chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        linkSilo(helper, scene);
        linkMat(helper, scene);
        helper.assertTrue(scene.tryStart(scene.order(new ItemStack(Items.CHEST), 4096)).start() == Start.TOO_LARGE,
                "4096 chests are beyond the plan's bounds");
        helper.succeed();
    }

    /**
     * The places are one without a desk, and one per linked and loaded desk beyond that: 0 desks give 1 place, 1 desk gives 1, and 2 desks give 2.
     */
    public static void placesFollowTheDesks(GameTestHelper helper) {
        Scene scene = chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        helper.assertTrue(Productions.placesOf(scene.level(), scene.workshop()) == 1, "Without a desk there is one place");
        linkDesk(helper, scene, DESK_POS);
        helper.assertTrue(Productions.placesOf(scene.level(), scene.workshop()) == 1, "One desk is one place");
        linkDesk(helper, scene, DESK_TWO_POS);
        helper.assertTrue(Productions.placesOf(scene.level(), scene.workshop()) == 2, "Two desks are two places");
        helper.succeed();
    }

    /**
     * The plan depth: two without a desk, three with one, then five and eight with the owner's research. The workshop keeps the research for an
     * owner who is away, and drops it for another owner.
     */
    public static void depthFollowsDesksAndResearch(GameTestHelper helper) {
        Scene scene = chestScene(helper);
        helper.assertTrue(Productions.depthOf(scene.level(), scene.workshop()) == 2, "Without a desk the plans are two steps deep");
        grant(scene, WorkshopResearch.PLANNING);
        helper.assertTrue(Productions.depthOf(scene.level(), scene.workshop()) == 2, "Research alone, without a desk, changes nothing");
        ResearchServices.state().resetFor(scene.player());

        linkDesk(helper, scene, DESK_POS);
        helper.assertTrue(Productions.depthOf(scene.level(), scene.workshop()) == 3, "A desk gives three steps");
        grant(scene, WorkshopResearch.PLANNING);
        helper.assertTrue(Productions.depthOf(scene.level(), scene.workshop()) == 5, "The first research gives five steps");
        grant(scene, WorkshopResearch.LONG_PLANNING);
        helper.assertTrue(Productions.depthOf(scene.level(), scene.workshop()) == 8, "The second research gives eight steps");

        WorkshopResearch.save(scene.level());
        Workshop saved = scene.workshop();
        helper.assertTrue(saved.research() == 2, "The workshop keeps the level, got " + saved.research());
        Workshop away = new Workshop(saved.id(), saved.board(), saved.storage(), saved.parts(), saved.orders(), saved.stock(), saved.finished(),
                saved.settings(), Optional.of(UUID.randomUUID()), saved.research(), saved.hadSilo());
        helper.assertTrue(Productions.depthOf(scene.level(), away) == 8, "An owner who is away keeps the level");
        helper.assertTrue(saved.withOwner(Optional.of(UUID.randomUUID())).research() == 0, "Another owner starts without it");
        Workshop read = Workshop.CODEC.parse(NbtOps.INSTANCE, Workshop.CODEC.encodeStart(NbtOps.INSTANCE, saved).getOrThrow()).getOrThrow();
        helper.assertTrue(read.research() == 2, "The level is saved");
        helper.succeed();
    }

    private static void grant(Scene scene, Identifier fact) {
        ResearchServices.hooks().applyStateChange(scene.player(), () -> ResearchStateManager.get().grantFact(scene.player(), fact));
    }

    /**
     * A workshop that nothing switched on or off has the feature by the config, crafting included.
     */
    public static void isOnByDefault(GameTestHelper helper) {
        UUID id = UUID.randomUUID();
        helper.assertTrue(Productions.enabledFor(id) && Productions.craftingEnabledFor(id), "Multi-step crafting is on by default");
        helper.succeed();
    }

    /**
     * Switching the feature off ends what runs: a production with items returns them, and one without leaves and frees its silo.
     */
    public static void switchingOffReturnsTheItems(GameTestHelper helper) {
        Scene scene = chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        linkSilo(helper, scene);
        linkMat(helper, scene);
        Order order = add(scene, scene.order(new ItemStack(Items.CHEST), 1));
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");
        helper.assertTrue(Productions.collect(scene.level(), order.id(), new ItemStack(Items.OAK_LOG), 1) == 1, "A log is collected");

        Productions.disableFor(scene.id());
        Productions.resolveAll(scene.level());
        Production production = Productions.of(scene.level(), order.id()).orElse(null);
        helper.assertTrue(production == null || production.stage() == Production.Stage.RETURNING,
                "The production returns its items, got " + production);
        helper.succeed();
    }

    /**
     * An order that the golems cannot start says why: the raw items its production lacks, a missing work mat, or a plan beyond the bounds.
     */
    public static void refusedOrdersSayWhy(GameTestHelper helper) {
        Scene scene = chestScene(helper);
        linkSilo(helper, scene);
        Order order = add(scene, deliveredToTheChest(helper, scene, 1));
        linkMat(helper, scene);
        Productions.ask(scene.level(), scene.workshop(), order);
        helper.assertTrue(OrderAccounting.stateOf(scene.level(), scene.workshop(), order) == OrderAccounting.State.WAITING_INGREDIENTS,
                "Without logs the order waits for ingredients");
        List<WorkshopOrders.Active> active = WorkshopOrders.active(scene.level(), scene.workshop());
        helper.assertTrue(active.size() == 1 && active.getFirst().missing().size() == 1
                        && active.getFirst().missing().getFirst().example().is(Items.OAK_LOG) && active.getFirst().missing().getFirst().missing() == 2,
                "It names the two logs, not the planks, got " + active);

        Order huge = add(scene, deliveredToTheChest(helper, scene, 4096));
        Productions.ask(scene.level(), scene.workshop(), huge);
        helper.assertTrue(OrderAccounting.stateOf(scene.level(), scene.workshop(), huge) == OrderAccounting.State.PLAN_TOO_LARGE,
                "4096 chests are too large to plan, got " + OrderAccounting.stateOf(scene.level(), scene.workshop(), huge));
        helper.succeed();
    }

    /**
     * With a silo but no work mat, an order the golems could craft in steps says that they need a mat.
     */
    public static void orderWithoutAMatSaysSo(GameTestHelper helper) {
        Scene scene = chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        linkSilo(helper, scene);
        Order order = add(scene, deliveredToTheChest(helper, scene, 1));
        Productions.ask(scene.level(), scene.workshop(), order);
        OrderAccounting.State state = OrderAccounting.stateOf(scene.level(), scene.workshop(), order);
        helper.assertTrue(state == OrderAccounting.State.NEEDS_MAT, "The order needs a mat, got " + state);
        helper.succeed();
    }

    /**
     * A silo broken during an order whose logs are in the storage: the order says that a silo is missing, on the board, in the list of orders and in
     * its message, and it keeps knowing after a save. With a new silo linked it goes on and completes.
     */
    public static void brokenSiloIsNamedUntilANewOneIsLinked(GameTestHelper helper) {
        Scene scene = chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        linkSilo(helper, scene);
        linkMat(helper, scene);
        // The golem crafts to the end here. The silo and the mat stand past the floor's edge, so they get floor around them to be worked from
        Productions.enableCraftingFor(scene.id());
        for (BlockPos pos : BlockPos.betweenClosed(SILO_POS.offset(0, -1, 0), SILO_POS.offset(1, -1, 7))) {
            helper.setBlock(pos, Blocks.STONE);
        }
        Order order = add(scene, deliveredToTheChest(helper, scene, 1));
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");
        helper.setBlock(SILO_POS, Blocks.AIR);

        helper.startSequence()
                // The golems' scans ask, and the broken silo is unlinked
                .thenWaitUntil(() -> {
                    OrderAccounting.State state = OrderAccounting.stateOf(scene.level(), scene.workshop(), order);
                    helper.assertTrue(state == OrderAccounting.State.NEEDS_SILO, "The order needs a silo, got " + state);
                    helper.assertTrue(scene.workshop().parts().stream().noneMatch(part -> part.kind() == PartKind.SILO),
                            "The broken silo is unlinked");
                })
                .thenExecute(() -> {
                    WorkshopSnapshot.OrderRow row = BoardSnapshots.rebuild(scene.level(), scene.workshop()).snapshot().active().getFirst();
                    helper.assertTrue(row.state() == OrderAccounting.State.NEEDS_SILO, "The board says so, got " + row.state());
                    helper.assertTrue(OrderMessages.stuck(OrderAccounting.State.NEEDS_SILO), "A missing silo is told to the player");
                    Workshop read = Workshop.CODEC.parse(NbtOps.INSTANCE, Workshop.CODEC.encodeStart(NbtOps.INSTANCE, scene.workshop()).getOrThrow())
                            .getOrThrow();
                    helper.assertTrue(read.hadSilo(), "The lost silo is saved");
                    linkSilo(helper, scene);
                })
                .thenWaitUntil(() -> helper.assertTrue(scene.workshop().finishedOrder(order.id()).isPresent(), "The order completes"))
                .thenSucceed();
    }

    /**
     * Only a lost silo is named. A workshop that never had one is as it was, a linked silo that is not loaded is not lost, and without a silo an
     * order that lacks raw materials still names them.
     */
    public static void lostSiloDoesNotHideWhatElseIsMissing(GameTestHelper helper) {
        Scene scene = chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        linkMat(helper, scene);
        Order order = add(scene, deliveredToTheChest(helper, scene, 1));
        helper.assertTrue(scene.tryStart(order).start() == Start.NO_PARTS, "A workshop that never had a silo misses none");

        linkSilo(helper, scene);
        WorkshopPart silo = scene.workshop().partAt(helper.absolutePos(SILO_POS)).orElseThrow();
        relink(scene, silo, new WorkshopPart(helper.absolutePos(SILO_POS).offset(100_000, 0, 0), PartKind.SILO));
        helper.assertTrue(scene.tryStart(order).start() == Start.NO_PARTS, "A silo that is not loaded is not lost");

        relink(scene, scene.workshop().parts().stream().filter(part -> part.kind() == PartKind.SILO).findFirst().orElseThrow(), null);
        helper.assertTrue(scene.tryStart(order).start() == Start.NO_SILO, "The unlinked silo is lost, got " + scene.tryStart(order));

        ContainerAccess.containerAt(scene.level(), helper.absolutePos(CHEST_POS)).setItem(0, ItemStack.EMPTY);
        Productions.ask(scene.level(), scene.workshop(), order);
        List<WorkshopOrders.Active> active = WorkshopOrders.active(scene.level(), scene.workshop());
        helper.assertTrue(active.getFirst().state() == OrderAccounting.State.WAITING_INGREDIENTS,
                "Without logs the order waits for ingredients, got " + active);
        helper.assertTrue(active.getFirst().missing().size() == 1 && active.getFirst().missing().getFirst().example().is(Items.OAK_LOG)
                && active.getFirst().missing().getFirst().missing() == 2, "It names the two logs, got " + active);
        helper.succeed();
    }

    /**
     * Replaces a part of the scene's workshop, or removes it when there is no replacement.
     */
    private static void relink(Scene scene, WorkshopPart old, WorkshopPart replacement) {
        Workshops.of(scene.level()).update(scene.id(), workshop -> {
            List<WorkshopPart> parts = new ArrayList<>(workshop.parts());
            parts.remove(old);
            if (replacement != null) {
                parts.add(replacement);
            }
            return workshop.withParts(parts);
        });
    }

    /**
     * @return an order of chests that goes into the scene's chest, so a place takes it
     */
    private static Order deliveredToTheChest(GameTestHelper helper, Scene scene, int amount) {
        Order order = scene.order(new ItemStack(Items.CHEST), amount);
        return new Order(order.id(), order.result(), amount, 0, Optional.of(helper.absolutePos(CHEST_POS)), Optional.empty(), 0L);
    }

    private static Order add(Scene scene, Order order) {
        Workshops.of(scene.level()).update(scene.id(), workshop -> {
            List<Order> orders = new ArrayList<>(workshop.orders());
            orders.add(order);
            return workshop.withOrders(orders);
        });
        return order;
    }

    /**
     * With one place, a second order finds no place while the first production runs.
     */
    public static void secondOrderWithoutAPlaceIsNoPlace(GameTestHelper helper) {
        Scene scene = chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        linkSilo(helper, scene);
        linkMat(helper, scene);
        Order first = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(first).start() == Start.STARTED, "The first chest starts");
        helper.assertTrue(scene.tryStart(scene.order(new ItemStack(Items.CHEST), 1)).start() == Start.NO_PLACE,
                "With one place and one production running, a second order has no place");
        helper.succeed();
    }

    /**
     * A started production owns its silo, is saved as collecting, and names the silo it owns.
     */
    public static void startSavesAndOwnsSilos(GameTestHelper helper) {
        Scene scene = chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        linkSilo(helper, scene);
        linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Result result = scene.tryStart(order);
        helper.assertTrue(result.start() == Start.STARTED, "The chest starts, got " + result);
        Production production = Productions.of(scene.level(), order.id()).orElseThrow();
        helper.assertTrue(production.stage() == Production.Stage.COLLECTING, "A new production collects");
        helper.assertTrue(production.silos().equals(List.of(helper.absolutePos(SILO_POS))), "The production names its silo, got " + production.silos());
        helper.assertTrue(silo(helper).owner().equals(Optional.of(order.id())), "The silo is owned by the order");
        helper.succeed();
    }

    /**
     * No silo has two owners: with two places and one silo, the first order takes the silo, and the second finds no space for its plan.
     */
    public static void noSiloHasTwoOwners(GameTestHelper helper) {
        // Four logs: the first production reserves two, so the second order still has its logs and reaches the silo check
        Scene scene = chestScene(helper, new ItemStack(Items.OAK_LOG, 4));
        linkSilo(helper, scene);
        linkMat(helper, scene);
        linkDesk(helper, scene, DESK_POS);
        linkDesk(helper, scene, DESK_TWO_POS);
        Order first = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(first).start() == Start.STARTED, "The first chest starts");
        Result second = scene.tryStart(scene.order(new ItemStack(Items.CHEST), 1));
        helper.assertTrue(second.start() == Start.NO_SILO_SPACE && second.free() == 0 && second.needed() > 0,
                "The second order finds no silo space, got " + second);
        helper.assertTrue(silo(helper).owner().equals(Optional.of(first.id())), "The silo keeps its first owner");
        helper.succeed();
    }

    /**
     * The choice of silos: a single silo is the smallest one that fits, else the fewest silos, largest first; and nothing when the space is short. A full
     * silo is never chosen.
     */
    public static void siloChoiceTakesTheFewest(GameTestHelper helper) {
        BlockPos a = new BlockPos(0, 0, 0);
        BlockPos b = new BlockPos(1, 0, 0);
        BlockPos c = new BlockPos(2, 0, 0);
        List<Space> spaces = List.of(new Space(a, 10), new Space(b, 20));
        helper.assertTrue(Productions.chooseSilos(spaces, 8).orElseThrow().equals(List.of(a)),
                "Eight fit the smallest silo that holds them, the ten");
        helper.assertTrue(Productions.chooseSilos(spaces, 15).orElseThrow().equals(List.of(b)),
                "Fifteen need the twenty alone, which is fewer than two");
        helper.assertTrue(Productions.chooseSilos(spaces, 25).orElseThrow().equals(List.of(b, a)),
                "Twenty-five take both, the largest first");
        helper.assertTrue(Productions.chooseSilos(spaces, 40).isEmpty(), "Forty do not fit in thirty");
        helper.assertTrue(Productions.chooseSilos(List.of(new Space(c, 0), new Space(a, 4)), 4).orElseThrow().equals(List.of(a)),
                "A full silo is never chosen");
        helper.succeed();
    }
}
