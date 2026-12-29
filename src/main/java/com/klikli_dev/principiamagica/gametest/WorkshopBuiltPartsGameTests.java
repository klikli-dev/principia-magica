// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards.PartResult;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopParts;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloBlock;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Gametests of the silo, the work mat and the planning desk as workshop parts: they link and unlink with the stylus and the board like a shelf,
 * a silo by either of its halves, and the part kinds keep the saved names.
 */
public final class WorkshopBuiltPartsGameTests {

    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 0);
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos SILO_POS = new BlockPos(6, 2, 0);
    private static final BlockPos MAT_POS = new BlockPos(6, 2, 2);
    private static final BlockPos DESK_POS = new BlockPos(6, 2, 4);
    private static final BlockPos SHELF_POS = new BlockPos(6, 2, 6);

    private WorkshopBuiltPartsGameTests() {
    }

    /**
     * A silo of two blocks: the lower half holds the contents, the upper half is only its other half.
     */
    static void placeSilo(GameTestHelper helper, BlockPos lower) {
        helper.setBlock(lower, BlockRegistry.CLAY_SILO.get().defaultBlockState()
                .setValue(SiloBlock.HALF, DoubleBlockHalf.LOWER)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        helper.setBlock(lower.above(), BlockRegistry.CLAY_SILO.get().defaultBlockState()
                .setValue(SiloBlock.HALF, DoubleBlockHalf.UPPER)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    /**
     * A connected workshop with the golem and its owner, the board placed and the golem connected to it.
     */
    private static ServerPlayer connected(GameTestHelper helper, GolemEntity golem) {
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.connectForTest(player, helper.getLevel(), helper.absolutePos(BOARD_POS), golem);
        return player;
    }

    /**
     * A silo links by its lower half, and the upper half of the same silo links and unlinks the same part: a click on either half is one part.
     */
    public static void siloLinksAndUnlinksByEitherHalf(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        placeSilo(helper, SILO_POS);
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, GOLEM_POS);
        ServerPlayer player = connected(helper, golem);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos lower = helper.absolutePos(SILO_POS);
        BlockPos upper = lower.above();

        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, upper, golem) == PartResult.LINKED, "The upper half of a silo links the silo");
        Workshop workshop = WorkshopLinkGameTests.workshopAt(helper, BOARD_POS).orElseThrow();
        helper.assertTrue(workshop.partAt(lower).isPresent(), "The silo is linked by its lower half");
        helper.assertTrue(workshop.partAt(lower).orElseThrow().kind() == PartKind.SILO, "The part is a silo");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, lower, golem) == PartResult.UNLINKED, "The lower half unlinks the silo");
        helper.assertTrue(WorkshopLinkGameTests.workshopAt(helper, BOARD_POS).orElseThrow().partAt(lower).isEmpty(), "The silo is gone from the parts");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, lower, golem) == PartResult.LINKED, "The lower half links it again");
        helper.succeed();
    }

    /**
     * A work mat and a planning desk link as parts of their own kinds, and unlink again.
     */
    public static void matAndDeskLinkAsTheirOwnKinds(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.setBlock(MAT_POS, BlockRegistry.WORK_MAT.get());
        helper.setBlock(DESK_POS, BlockRegistry.PLANNING_DESK.get());
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, GOLEM_POS);
        ServerPlayer player = connected(helper, golem);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos mat = helper.absolutePos(MAT_POS);
        BlockPos desk = helper.absolutePos(DESK_POS);

        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, mat, golem) == PartResult.LINKED, "A work mat links");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, desk, golem) == PartResult.LINKED, "A planning desk links");
        Workshop workshop = WorkshopLinkGameTests.workshopAt(helper, BOARD_POS).orElseThrow();
        helper.assertTrue(workshop.partAt(mat).orElseThrow().kind() == PartKind.MAT, "The mat is a mat part");
        helper.assertTrue(workshop.partAt(desk).orElseThrow().kind() == PartKind.DESK, "The desk is a desk part");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, mat, golem) == PartResult.UNLINKED, "The mat unlinks again");
        helper.succeed();
    }

    /**
     * The saved names of the part kinds: the shelf and the machine keep their names, the new kinds are appended after them.
     */
    public static void partKindsKeepTheirSavedNames(GameTestHelper helper) {
        helper.assertTrue(PartKind.SHELF.ordinal() == 0 && PartKind.MACHINE.ordinal() == 1, "The shelf and the machine keep their places");
        helper.assertTrue(PartKind.CODEC.parse(NbtOps.INSTANCE, StringTag.valueOf("shelf")).result().orElseThrow() == PartKind.SHELF,
                "A saved shelf still loads");
        helper.assertTrue(PartKind.CODEC.encodeStart(NbtOps.INSTANCE, PartKind.SILO).result().orElseThrow().equals(StringTag.valueOf("silo")),
                "A silo saves as silo");
        helper.assertTrue(PartKind.CODEC.encodeStart(NbtOps.INSTANCE, PartKind.MAT).result().orElseThrow().equals(StringTag.valueOf("mat")),
                "A mat saves as mat");
        helper.assertTrue(PartKind.CODEC.encodeStart(NbtOps.INSTANCE, PartKind.DESK).result().orElseThrow().equals(StringTag.valueOf("desk")),
                "A desk saves as desk");
        helper.succeed();
    }

    /**
     * The silo, the work mat and the planning desk follow the link rules of a shelf: beyond the range they are refused, a stranger is refused, a
     * full workshop takes no more parts, and a board of another dimension refuses them. Every refusal changes nothing.
     */
    public static void builtPartsFollowTheLinkRules(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        placeSilo(helper, SILO_POS);
        helper.setBlock(MAT_POS, BlockRegistry.WORK_MAT.get());
        helper.setBlock(DESK_POS, BlockRegistry.PLANNING_DESK.get());
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, GOLEM_POS);
        ServerPlayer player = connected(helper, golem);
        ServerPlayer stranger = MockPlayers.serverPlayer(helper);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos far = board.offset(WorkshopParts.range() + 8, 0, 0);
        List<BlockPos> built = List.of(helper.absolutePos(SILO_POS), helper.absolutePos(MAT_POS), helper.absolutePos(DESK_POS));

        for (BlockPos part : built) {
            helper.assertTrue(WorkshopBoards.togglePart(stranger, level, board, part, golem) == PartResult.NOT_OWNER,
                    "A stranger cannot link a built part with a golem");
            helper.assertTrue(WorkshopBoards.togglePart(player, level, board, far, golem) == PartResult.OUT_OF_RANGE,
                    "A built part beyond the range is refused");
        }
        helper.assertTrue(WorkshopLinkGameTests.workshopAt(helper, BOARD_POS).orElseThrow().parts().isEmpty(), "A refused link adds no part");

        Workshops.of(level).put(WorkshopLinkGameTests.workshopAt(helper, BOARD_POS).orElseThrow()
                .withBoard(Optional.of(GlobalPos.of(Level.NETHER, board))));
        for (BlockPos part : built) {
            helper.assertTrue(WorkshopBoards.togglePart(player, level, board, part, golem) == PartResult.OTHER_DIMENSION,
                    "A board in another dimension refuses the built parts");
        }
        Workshops.of(level).put(WorkshopLinkGameTests.workshopAt(helper, BOARD_POS).orElseThrow()
                .withBoard(Optional.of(GlobalPos.of(level.dimension(), board))));

        List<WorkshopPart> full = new ArrayList<>();
        for (int i = 0; i < Workshop.MAX_PARTS; i++) {
            full.add(new WorkshopPart(board.offset(0, 2 + i, 0), PartKind.SHELF));
        }
        Workshops.of(level).put(WorkshopLinkGameTests.workshopAt(helper, BOARD_POS).orElseThrow().withParts(full));
        for (BlockPos part : built) {
            helper.assertTrue(WorkshopBoards.togglePart(player, level, board, part, golem) == PartResult.FULL,
                    "A full workshop takes no more built parts");
        }
        helper.assertTrue(WorkshopLinkGameTests.workshopAt(helper, BOARD_POS).orElseThrow().parts().size() == Workshop.MAX_PARTS,
                "The full workshop keeps its parts");
        helper.succeed();
    }

    /**
     * The board counts the silos, the work mats and the planning desks of the workshop as it counts its shelves, in {@link WorkshopSnapshot.PartCounts}.
     */
    public static void boardCountsEveryBuiltPartKind(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        WorkshopLinkGameTests.placeShelf(helper, SHELF_POS);
        placeSilo(helper, SILO_POS);
        helper.setBlock(MAT_POS, BlockRegistry.WORK_MAT.get());
        helper.setBlock(DESK_POS, BlockRegistry.PLANNING_DESK.get());
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, GOLEM_POS);
        ServerPlayer player = connected(helper, golem);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        for (BlockPos part : List.of(helper.absolutePos(SHELF_POS), helper.absolutePos(SILO_POS), helper.absolutePos(MAT_POS), helper.absolutePos(DESK_POS))) {
            helper.assertTrue(WorkshopBoards.togglePart(player, level, board, part, golem) == PartResult.LINKED, "The built part links");
        }

        Workshop workshop = WorkshopLinkGameTests.workshopAt(helper, BOARD_POS).orElseThrow();
        WorkshopSnapshot snapshot = WorkshopSnapshot.build(level, workshop, List.of(), List.of());
        helper.assertTrue(snapshot.info().counts().equals(new WorkshopSnapshot.PartCounts(1, 1, 1, 1)),
                "The board counts one shelf, one silo, one mat and one desk");
        helper.succeed();
    }

    /**
     * A built part whose loaded position no longer holds a block of its kind leaves its workshop within one look. A shelf, a silo and a work mat
     * taken away are unlinked, and a planning desk that still stands stays linked.
     */
    public static void brokenBuiltPartsLeaveTheWorkshop(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        WorkshopLinkGameTests.placeShelf(helper, SHELF_POS);
        placeSilo(helper, SILO_POS);
        helper.setBlock(MAT_POS, BlockRegistry.WORK_MAT.get());
        helper.setBlock(DESK_POS, BlockRegistry.PLANNING_DESK.get());
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, GOLEM_POS);
        ServerPlayer player = connected(helper, golem);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos shelf = helper.absolutePos(SHELF_POS);
        BlockPos silo = helper.absolutePos(SILO_POS);
        BlockPos mat = helper.absolutePos(MAT_POS);
        BlockPos desk = helper.absolutePos(DESK_POS);
        for (BlockPos part : List.of(shelf, silo, mat, desk)) {
            helper.assertTrue(WorkshopBoards.togglePart(player, level, board, part, golem) == PartResult.LINKED, "The built part links");
        }

        helper.setBlock(SHELF_POS, Blocks.AIR);
        helper.setBlock(SILO_POS, Blocks.AIR);
        helper.setBlock(SILO_POS.above(), Blocks.AIR);
        helper.setBlock(MAT_POS, Blocks.AIR);
        helper.runAfterDelay(WorkshopParts.LOOK_TICKS + 1, () -> {
            Workshop workshop = WorkshopLinkGameTests.workshopAt(helper, BOARD_POS).orElseThrow();
            helper.assertTrue(workshop.partAt(shelf).isEmpty(), "A shelf that is gone leaves the workshop");
            helper.assertTrue(workshop.partAt(silo).isEmpty(), "A silo that is gone leaves the workshop");
            helper.assertTrue(workshop.partAt(mat).isEmpty(), "A work mat that is gone leaves the workshop");
            helper.assertTrue(workshop.partAt(desk).isPresent(), "A planning desk that still stands stays linked");
            helper.succeed();
        });
    }
}
