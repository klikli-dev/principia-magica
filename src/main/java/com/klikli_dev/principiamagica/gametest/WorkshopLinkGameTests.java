// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkplaceDefaults;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorageActions;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards.ConnectResult;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards.PartResult;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopParts;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlockEntity;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the workshop's linking: the board's connect and disconnect with the golems' storage, the refusals (two boards, ownership,
 * dimension, range), the tablet shelf as a part that is never a container, and the board's end when it is broken.
 */
public class WorkshopLinkGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos SECOND_GOLEM_POS = new BlockPos(0, 2, 2);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 0);
    private static final BlockPos OTHER_BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos SHELF_POS = new BlockPos(6, 2, 0);

    static void placeBoard(GameTestHelper helper, BlockPos rel) {
        helper.setBlock(rel, BlockRegistry.ORDER_BOARD.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    /**
     * Test-setup helper for scenes that create a crafting golem with container links before attaching it to a board.
     * Connects the golem (which discards its own links per PRINCIPIA-80) and attaches those links directly to the board's workshop.
     */
    static ConnectResult connectForTest(ServerPlayer player, ServerLevel level, BlockPos board, GolemEntity golem) {
        List<ContainerLink> links = golem.resolvedWorkplace(level).orElse(Workplace.EMPTY).links();
        ConnectResult result = WorkshopBoards.connect(player, level, board, golem);
        if (result == ConnectResult.CONNECTED || result == ConnectResult.CONNECTED_DISCARDED) {
            if (!links.isEmpty()) {
                WorkshopBoards.at(level, board).ifPresent(workshop -> {
                    List<ContainerLink> merged = SharedStorageActions.merge(workshop.links(), links);
                    Workshops.of(level).setLinks(workshop.id(), merged);
                });
            }
            return ConnectResult.CONNECTED;
        }
        return result;
    }

    /**
     * Test-setup helper: places a work mat at {@code relMat} and links it to the board's workshop so board golems can craft bench recipes.
     */
    static void addMat(GameTestHelper helper, BlockPos boardAbs, BlockPos relMat) {
        helper.setBlock(relMat, BlockRegistry.WORK_MAT.get().defaultBlockState());
        ServerLevel level = helper.getLevel();
        BlockPos matAbs = helper.absolutePos(relMat);
        WorkshopBoards.at(level, boardAbs).ifPresent(workshop -> {
            if (workshop.partAt(matAbs).isEmpty()) {
                List<WorkshopPart> parts = new ArrayList<>(workshop.parts());
                parts.add(new WorkshopPart(matAbs, PartKind.MAT));
                Workshops.of(level).put(workshop.withParts(parts));
            }
        });
    }

    static void placeShelf(GameTestHelper helper, BlockPos rel) {
        helper.setBlock(rel, BlockRegistry.TABLET_SHELF.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    /**
     * A mock player that owns the golems, so they can be connected by it.
     */
    static ServerPlayer owner(GameTestHelper helper, GolemEntity... golems) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        for (GolemEntity golem : golems) {
            golem.setOwnerUUID(player.getUUID());
        }
        return player;
    }

    static Optional<Workshop> workshopAt(GameTestHelper helper, BlockPos rel) {
        return WorkshopBoards.at(helper.getLevel(), helper.absolutePos(rel));
    }

    static GolemEntity golem(GameTestHelper helper, BlockPos rel) {
        return CraftingGameTests.craftingGolem(helper, rel, List.of(), CraftingGameTests.torchTablet(helper));
    }

    /**
     * Connecting an unshared golem to a board gives it the board's storage, and the same gesture again disconnects it.
     */
    public static void boardConnectsAndDisconnectsAGolem(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        placeBoard(helper, BOARD_POS);
        GolemEntity golem = golem(helper, GOLEM_POS);
        ServerPlayer player = owner(helper, golem);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);

        helper.assertTrue(WorkshopBoards.connect(player, level, board, golem) == ConnectResult.CONNECTED, "The first click should connect the golem");
        helper.assertTrue(golem.workshop().isPresent(), "A connected golem belongs to a workshop");
        helper.assertTrue(golem.sharedStorage().isEmpty(), "A connected crafting golem does not use shared storage");
        Workshop workshop = workshopAt(helper, BOARD_POS).orElseThrow();
        helper.assertTrue(workshop.id().equals(golem.workshop().orElse(null)), "The golem's workshop id matches the board's workshop");
        helper.assertTrue(workshop.members().contains(golem.getUUID()), "The workshop lists the golem as a member");
        helper.assertTrue(workshop.owner().equals(Optional.of(player.getUUID())), "The connecting player owns the workshop");

        helper.assertTrue(WorkshopBoards.connect(player, level, board, golem) == ConnectResult.DISCONNECTED, "The same click should disconnect");
        helper.assertTrue(golem.workshop().isEmpty(), "A disconnected golem leaves its workshop");
        helper.assertTrue(golem.getWorkplace(level).orElseThrow().links().isEmpty(), "A disconnected golem has no chests");
        helper.assertTrue(!workshopAt(helper, BOARD_POS).orElseThrow().members().contains(golem.getUUID()), "The workshop removes the golem");
        helper.succeed();
    }

    /**
     * Two groups that each have a board never merge: connecting one to the other board is refused, and so is the golem-to-golem gesture.
     */
    public static void twoBoardsNeverMerge(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        placeBoard(helper, BOARD_POS);
        placeBoard(helper, OTHER_BOARD_POS);
        GolemEntity first = golem(helper, GOLEM_POS);
        GolemEntity second = golem(helper, SECOND_GOLEM_POS);
        ServerPlayer player = owner(helper, first, second);
        ServerLevel level = helper.getLevel();

        helper.assertTrue(WorkshopBoards.connect(player, level, helper.absolutePos(BOARD_POS), first) == ConnectResult.CONNECTED, "The first board connects");
        helper.assertTrue(WorkshopBoards.connect(player, level, helper.absolutePos(OTHER_BOARD_POS), second) == ConnectResult.CONNECTED,
                "The second board connects its own golem");
        helper.assertTrue(WorkshopBoards.connect(player, level, helper.absolutePos(OTHER_BOARD_POS), first) == ConnectResult.TWO_BOARDS,
                "A golem of the first board must not join the second board");
        helper.assertTrue(SharedStorageActions.toggle(player, first, second) != InteractionResult.SUCCESS,
                "Golem to golem must not merge two boards");
        helper.assertTrue(!first.workshop().equals(second.workshop()), "The two golems stay on their own boards");
        helper.succeed();
    }

    /**
     * A group without a board joins the board's workshop: all of its golems join, and the board keeps its storage. The golem-to-golem gesture with
     * a golem of the board as the target works the same way and never takes the board away.
     */
    public static void groupWithoutBoardJoinsTheBoard(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        placeBoard(helper, BOARD_POS);
        GolemEntity boarded = golem(helper, GOLEM_POS);
        GolemEntity loose = golem(helper, SECOND_GOLEM_POS);
        GolemEntity partner = golem(helper, new BlockPos(2, 2, 2));
        GolemEntity lateComer = golem(helper, new BlockPos(0, 2, 4));
        ServerPlayer player = owner(helper, boarded, loose, partner, lateComer);
        ServerLevel level = helper.getLevel();

        helper.assertTrue(WorkshopBoards.connect(player, level, helper.absolutePos(BOARD_POS), boarded) == ConnectResult.CONNECTED, "The board connects");
        helper.assertTrue(SharedStorageActions.toggle(player, loose, partner) != InteractionResult.SUCCESS,
                "Manual grouping of crafting golems is removed");
        helper.assertTrue(WorkshopBoards.connect(player, level, helper.absolutePos(BOARD_POS), loose) == ConnectResult.CONNECTED,
                "Each crafting golem joins the board individually");
        helper.assertTrue(loose.workshop().equals(boarded.workshop()), "The loose golem joins the board's workshop");
        helper.assertTrue(partner.workshop().isEmpty(), "Its ungrouped partner does not join with it");
        helper.assertTrue(WorkshopBoards.connect(player, level, helper.absolutePos(BOARD_POS), partner) == ConnectResult.CONNECTED,
                "The partner joins individually");
        helper.assertTrue(partner.workshop().equals(boarded.workshop()), "The partner now belongs to the workshop");
        helper.assertTrue(SharedStorageActions.toggle(player, loose, lateComer) != InteractionResult.SUCCESS,
                "Golem-to-golem sharing is refused for crafting golems");
        helper.assertTrue(lateComer.workshop().isEmpty(), "The latecomer must join the board directly");
        helper.succeed();
    }

    /**
     * A part's links are toggled by a golem of the workshop or by the board. Parts beyond the range or in another dimension are refused, and a
     * plain block that is no part is refused too.
     */
    public static void partsLinkWithinRangeAndDimension(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        placeBoard(helper, BOARD_POS);
        placeShelf(helper, SHELF_POS);
        GolemEntity golem = golem(helper, GOLEM_POS);
        ServerPlayer player = owner(helper, golem);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos shelf = helper.absolutePos(SHELF_POS);
        WorkshopBoards.connect(player, level, board, golem);

        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, shelf, golem) == PartResult.LINKED, "A shelf in range links");
        helper.assertTrue(workshopAt(helper, BOARD_POS).orElseThrow().partAt(shelf).isPresent(), "The shelf is in the workshop's parts");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, shelf, null) == PartResult.UNLINKED, "The board itself unlinks it again");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, shelf, null) == PartResult.LINKED, "The board itself links it");

        BlockPos far = board.offset(WorkshopParts.range() + 8, 0, 0);
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, far, golem) == PartResult.OUT_OF_RANGE, "A part beyond the range is refused");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, helper.absolutePos(new BlockPos(5, 2, 0)), golem) == PartResult.NOT_A_PART,
                "A block that is no part is refused");

        Workshops.of(level).put(workshopAt(helper, BOARD_POS).orElseThrow().withBoard(Optional.of(GlobalPos.of(Level.NETHER, board))));
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, shelf, golem) == PartResult.OTHER_DIMENSION,
                "A board in another dimension refuses the parts");
        helper.succeed();
    }

    /**
     * Only the owner of the golem connects it, and only the owner of the workshop links parts. Another player is refused with nothing changed.
     */
    public static void onlyTheOwnerConnectsAndLinks(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        placeBoard(helper, BOARD_POS);
        placeShelf(helper, SHELF_POS);
        GolemEntity golem = golem(helper, GOLEM_POS);
        ServerPlayer player = owner(helper, golem);
        ServerPlayer stranger = MockPlayers.serverPlayer(helper);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos shelf = helper.absolutePos(SHELF_POS);
        helper.assertTrue(WorkshopBoards.connect(player, level, board, golem) == ConnectResult.CONNECTED, "The owner connects the golem");
        UUID workshop = golem.workshop().orElseThrow();

        helper.assertTrue(WorkshopBoards.connect(stranger, level, board, golem) == ConnectResult.NOT_OWNER, "A stranger cannot connect a golem");
        helper.assertTrue(workshop.equals(golem.workshop().orElse(null)), "Nothing changes for a refused connect");
        helper.assertTrue(WorkshopBoards.togglePart(stranger, level, board, shelf, golem) == PartResult.NOT_OWNER,
                "A stranger cannot link a part with a golem");
        helper.assertTrue(WorkshopBoards.togglePart(stranger, level, board, shelf, null) == PartResult.NOT_OWNER,
                "A stranger cannot link a part from the board");
        helper.assertTrue(workshopAt(helper, BOARD_POS).orElseThrow().parts().isEmpty(), "A refused link adds no part");
        helper.succeed();
    }

    /**
     * A golem whose links belong to another dimension cannot be connected here: its links are not used outside the dimension they were made in.
     */
    public static void linksFromAnotherDimensionAreRefused(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        placeBoard(helper, BOARD_POS);
        GolemEntity golem = golem(helper, GOLEM_POS);
        ServerPlayer player = owner(helper, golem);
        golem.setLinkDimension(Level.NETHER);
        helper.assertTrue(WorkshopBoards.connect(player, helper.getLevel(), helper.absolutePos(BOARD_POS), golem) == ConnectResult.LINKS_OTHER_DIMENSION,
                "Links of another dimension are not used here");
        helper.succeed();
    }

    /**
     * A tablet shelf is never a container of the golems' storage: it has an item capability for pipes, but no link is made to it, and the
     * auto-link defaults of a golem skip it while they keep the chest.
     */
    public static void shelfIsNeverAStorageContainer(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        placeShelf(helper, new BlockPos(1, 2, 0));
        StorageGameTests.chest(helper, new BlockPos(-1, 2, 0), new ItemStack(Items.COAL, 4));
        ServerLevel level = helper.getLevel();
        BlockPos shelf = helper.absolutePos(new BlockPos(1, 2, 0));
        BlockPos chest = helper.absolutePos(new BlockPos(-1, 2, 0));

        helper.assertTrue(!ContainerAccess.hasItemCapability(level, shelf), "A shelf is not a container for the stylus");
        helper.assertTrue(ContainerAccess.hasItemCapability(level, chest), "A chest is a container");
        helper.assertTrue(ContainerAccess.itemHandler(level, new ContainerLink(shelf, Direction.UP, ContainerRole.BOTH)) == null,
                "A shelf has no item handler for a golem");

        Workplace defaults = WorkplaceDefaults.initialize(level, helper.absolutePos(GOLEM_POS), Workplace.EMPTY);
        helper.assertTrue(defaults.links().stream().noneMatch(link -> link.pos().equals(shelf)), "The defaults never link a shelf");
        helper.assertTrue(defaults.links().stream().anyMatch(link -> link.pos().equals(chest)), "The defaults still link the chest");
        helper.succeed();
    }

    /**
     * The shelf takes written tablets only, one at a time, through the block's own use: a blank tablet is refused, a written one goes on, and an
     * empty hand takes the last one back. The count drives the state and the comparator.
     */
    public static void shelfTakesWrittenTabletsThroughUse(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        placeShelf(helper, SHELF_POS);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        ServerLevel level = helper.getLevel();
        BlockPos shelf = helper.absolutePos(SHELF_POS);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(shelf), Direction.UP, shelf, false);

        ItemStack blank = new ItemStack(ItemRegistry.RECIPE_TABLET.get());
        helper.assertTrue(level.getBlockState(shelf).useItemOn(blank, level, player, InteractionHand.MAIN_HAND, hit) != InteractionResult.SUCCESS,
                "A blank tablet is not put on the shelf");
        helper.assertTrue(level.getBlockEntity(shelf) instanceof TabletShelfBlockEntity entity && entity.tabletCount() == 0,
                "The shelf is still empty");

        ItemStack written = CraftingGameTests.torchTablet(helper);
        helper.assertTrue(level.getBlockState(shelf).useItemOn(written, level, player, InteractionHand.MAIN_HAND, hit) == InteractionResult.SUCCESS,
                "A written tablet goes on the shelf");
        helper.assertTrue(level.getBlockState(shelf).getValue(TabletShelfBlock.TABLETS) == 1, "The state counts one tablet");
        helper.assertTrue(level.getBlockState(shelf).getAnalogOutputSignal(level, shelf, Direction.UP) > 0, "The comparator reads the shelf");

        helper.assertTrue(level.getBlockState(shelf).useWithoutItem(level, player, hit) == InteractionResult.SUCCESS,
                "An empty hand takes the last tablet off");
        helper.assertTrue(level.getBlockState(shelf).getValue(TabletShelfBlock.TABLETS) == 0, "The state counts none again");
        helper.assertTrue(player.getInventory().countItem(ItemRegistry.RECIPE_TABLET.get()) == 1, "The taken tablet goes to the player");
        helper.succeed();
    }

    /**
     * Breaking the shelf drops its tablets, as a coffer drops its contents.
     */
    public static void shelfDropsItsTabletsWhenBroken(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        placeShelf(helper, SHELF_POS);
        ServerLevel level = helper.getLevel();
        BlockPos shelf = helper.absolutePos(SHELF_POS);
        TabletShelfBlockEntity entity = (TabletShelfBlockEntity) level.getBlockEntity(shelf);
        entity.addTablet(CraftingGameTests.torchTablet(helper));
        entity.addTablet(CraftingGameTests.torchTablet(helper));

        level.destroyBlock(shelf, true);
        int dropped = 0;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(shelf).inflate(3))) {
            if (item.getItem().is(ItemRegistry.RECIPE_TABLET.get())) {
                dropped += item.getItem().getCount();
            }
        }
        helper.assertTrue(dropped == 2, "Both tablets should drop with the shelf, dropped " + dropped);
        helper.succeed();
    }

    /**
     * Breaking the board ends its workshop: the golems leave the storage, and the workshop is gone. The golem keeps its own copy of the links.
     */
    public static void boardBreakEndsTheWorkshop(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        placeBoard(helper, BOARD_POS);
        placeShelf(helper, SHELF_POS);
        GolemEntity golem = golem(helper, GOLEM_POS);
        ServerPlayer player = owner(helper, golem);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        WorkshopBoards.connect(player, level, board, golem);
        WorkshopBoards.togglePart(player, level, board, helper.absolutePos(SHELF_POS), golem);
        UUID workshopId = workshopAt(helper, BOARD_POS).orElseThrow().id();

        level.destroyBlock(board, true);
        helper.assertTrue(Workshops.of(level).get(workshopId).isEmpty(), "The workshop ends with its board");
        helper.assertTrue(golem.workshop().isEmpty(), "The golem loses the workshop when the board breaks");
        helper.assertTrue(golem.getWorkplace(level).orElseThrow().links().isEmpty(), "The golem has no chests when the board breaks");
        helper.assertTrue(golem.isAlive(), "The golem itself stays");
        helper.succeed();
    }

    /**
     * Every golem of a workshop gone, then a new one connected: the board keeps its workshop, and the new golem joins it under the same storage id.
     */
    public static void allGolemsGoneThenNewOneConnects(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        placeBoard(helper, BOARD_POS);
        GolemEntity first = golem(helper, GOLEM_POS);
        ServerPlayer player = owner(helper, first);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        WorkshopBoards.connect(player, level, board, first);
        UUID workshop = first.workshop().orElseThrow();

        first.remove(Entity.RemovalReason.KILLED);
        helper.assertTrue(workshopAt(helper, BOARD_POS).isPresent(), "The board keeps its workshop without golems");
        helper.assertTrue(Workshops.of(level).members(workshop).isEmpty(),
                "The workshop has no members once its last golem is gone");

        GolemEntity second = golem(helper, SECOND_GOLEM_POS);
        second.setOwnerUUID(player.getUUID());
        helper.assertTrue(WorkshopBoards.connect(player, level, board, second) == ConnectResult.CONNECTED, "A new golem connects to the board");
        helper.assertTrue(workshop.equals(second.workshop().orElse(null)), "The new golem joins the workshop under the same id");
        helper.succeed();
    }

    /**
     * With a golem selected on the stylus, a click on the board connects the golem's group, and a click on a shelf links it as a part. A shelf
     * clicked before the golem is in a workshop is refused, and the click leaves nothing linked.
     */
    public static void stylusClicksConnectBoardAndLinkParts(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        placeBoard(helper, BOARD_POS);
        placeShelf(helper, SHELF_POS);
        GolemEntity golem = golem(helper, GOLEM_POS);
        ServerPlayer player = owner(helper, golem);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos shelf = helper.absolutePos(SHELF_POS);

        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        stylus.set(DataComponentRegistry.STYLUS_SELECTION.get(), golem.getUUID());
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        player.setPos(Vec3.atCenterOf(helper.absolutePos(GOLEM_POS)));

        stylus.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(shelf), Direction.UP, shelf, false)));
        helper.assertTrue(workshopAt(helper, BOARD_POS).isEmpty() || workshopAt(helper, BOARD_POS).orElseThrow().parts().isEmpty(),
                "A part click before the golem is in a workshop links nothing");

        stylus.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(board), Direction.UP, board, false)));
        helper.assertTrue(golem.workshop().isPresent(), "A board click connects the selected golem");
        helper.assertTrue(workshopAt(helper, BOARD_POS).orElseThrow().id().equals(golem.workshop().orElse(null)),
                "The golem belongs to the board's workshop");

        stylus.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(shelf), Direction.UP, shelf, false)));
        helper.assertTrue(workshopAt(helper, BOARD_POS).orElseThrow().partAt(shelf).isPresent(), "A shelf click links the shelf as a part");
        helper.assertTrue(level.getBlockState(shelf).getBlock() instanceof TabletShelfBlock, "The shelf is still there");
        helper.succeed();
    }

    /**
     * The workshop with its owner, its parts and its storage saves and loads equal, so the links survive a restart.
     */
    public static void workshopSaveKeepsItsLinks(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        placeBoard(helper, BOARD_POS);
        placeShelf(helper, SHELF_POS);
        WorkshopBuiltPartsGameTests.placeArchiveWall(helper, new BlockPos(6, 2, 2));
        helper.setBlock(new BlockPos(8, 2, 0), BlockRegistry.SCRIBAL_ORRERY.get());
        GolemEntity golem = golem(helper, GOLEM_POS);
        ServerPlayer player = owner(helper, golem);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        WorkshopBoards.connect(player, level, board, golem);
        WorkshopBoards.togglePart(player, level, board, helper.absolutePos(SHELF_POS), golem);
        WorkshopBoards.togglePart(player, level, board, helper.absolutePos(new BlockPos(6, 2, 2)), golem);
        WorkshopBoards.togglePart(player, level, board, helper.absolutePos(new BlockPos(8, 2, 0)), golem);

        Workshop before = workshopAt(helper, BOARD_POS).orElseThrow();
        Codec<Workshops> codec = Workshops.CODEC;
        Workshops saved = codec.parse(NbtOps.INSTANCE, codec.encodeStart(NbtOps.INSTANCE, Workshops.of(level)).getOrThrow()).getOrThrow();
        Workshop loaded = saved.get(before.id()).orElseThrow();
        helper.assertTrue(loaded.equals(before), "The workshop with its parts and owner saves and loads");
        helper.assertTrue(loaded.parts().size() == 3, "The shelf, archive and orrery stay linked");
        helper.succeed();
    }
}
