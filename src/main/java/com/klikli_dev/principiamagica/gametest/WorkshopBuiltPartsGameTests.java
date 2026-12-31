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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Gametests of the archive wall, the work mat and the scribal orrery as workshop parts: they link and unlink with the stylus and the board like a
 * shelf, an archive wall by its index or any block of the formed wall, and the part kinds keep the saved names.
 */
public final class WorkshopBuiltPartsGameTests {

    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 0);
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos ARCHIVE_POS = new BlockPos(6, 2, 0);
    private static final BlockPos MAT_POS = new BlockPos(6, 2, 2);
    private static final BlockPos DESK_POS = new BlockPos(6, 2, 4);
    private static final BlockPos SHELF_POS = new BlockPos(6, 2, 6);

    private WorkshopBuiltPartsGameTests() {
    }

    /**
     * A formed 2x2 archive wall with its index at the given bottom-left block, facing south.
     */
    static void placeArchiveWall(GameTestHelper helper, BlockPos index) {
        ArchiveTestSupport.placeWall(helper, index);
        ArchiveTestSupport.floorWall(helper, index, Direction.SOUTH, 2);
    }

    static void placeArchiveWall(GameTestHelper helper, BlockPos index, Direction facing, int width, int height, int indexX, int indexY) {
        ArchiveTestSupport.placeWall(helper, index, facing, width, height, indexX, indexY);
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
     * An archive wall links by any block of its formed wall to its index, and clicking another wall block unlinks the same part.
     */
    public static void archiveLinksAndUnlinksByAnyWallBlock(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        placeArchiveWall(helper, ARCHIVE_POS);
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, GOLEM_POS);
        ServerPlayer player = connected(helper, golem);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos index = helper.absolutePos(ARCHIVE_POS);
        BlockPos slate = index.above();

        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, slate, golem) == PartResult.LINKED, "A slate of a formed archive links the wall");
        Workshop workshop = WorkshopLinkGameTests.workshopAt(helper, BOARD_POS).orElseThrow();
        helper.assertTrue(workshop.partAt(index).isPresent(), "The archive is linked by its index");
        helper.assertTrue(workshop.partAt(index).orElseThrow().kind() == PartKind.ARCHIVE, "The part is an archive");
        BlockPos otherSlate = index.relative(Direction.EAST);
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, otherSlate, golem) == PartResult.UNLINKED,
                "Another slate of the wall unlinks the archive");
        helper.assertTrue(WorkshopLinkGameTests.workshopAt(helper, BOARD_POS).orElseThrow().partAt(index).isEmpty(), "The archive is gone from the parts");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, index, golem) == PartResult.LINKED, "The index links it again");
        helper.succeed();
    }

    /**
     * An archive index may be linked to one board only and refuses another board with the existing linked-elsewhere result, while one board
     * may link several archive walls.
     */
    public static void archiveIndexLinksToOneBoardOnly(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        BlockPos secondBoardPos = new BlockPos(4, 2, 4);
        WorkshopLinkGameTests.placeBoard(helper, secondBoardPos);
        BlockPos firstIndex = ARCHIVE_POS;
        BlockPos secondIndex = new BlockPos(6, 2, 3);
        placeArchiveWall(helper, firstIndex);
        placeArchiveWall(helper, secondIndex);
        GolemEntity firstGolem = WorkshopLinkGameTests.golem(helper, GOLEM_POS);
        GolemEntity secondGolem = WorkshopLinkGameTests.golem(helper, new BlockPos(0, 2, 2));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, firstGolem, secondGolem);
        ServerLevel level = helper.getLevel();
        BlockPos firstBoard = helper.absolutePos(BOARD_POS);
        BlockPos secondBoard = helper.absolutePos(secondBoardPos);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, firstBoard, firstGolem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The first golem connects to the first board");
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, secondBoard, secondGolem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The second golem connects to the second board");
        BlockPos firstAbs = helper.absolutePos(firstIndex);
        BlockPos secondAbs = helper.absolutePos(secondIndex);
        helper.assertTrue(WorkshopBoards.togglePart(player, level, firstBoard, firstAbs, firstGolem) == PartResult.LINKED,
                "The first board links the first archive");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, firstBoard, secondAbs, firstGolem) == PartResult.LINKED,
                "One board may link several archive walls");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, secondBoard, firstAbs, secondGolem) == PartResult.LINKED_ELSEWHERE,
                "Another board is refused the already linked archive index");
        helper.assertTrue(WorkshopLinkGameTests.workshopAt(helper, secondBoardPos).orElseThrow().partAt(firstAbs).isEmpty(),
                "The refused board does not link the archive");
        helper.succeed();
    }

    /**
     * A work mat and a scribal orrery link as parts of their own kinds, and unlink again.
     */
    public static void matAndOrreryLinkAsTheirOwnKinds(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.setBlock(MAT_POS, BlockRegistry.WORK_MAT.get());
        helper.setBlock(DESK_POS, BlockRegistry.SCRIBAL_ORRERY.get());
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, GOLEM_POS);
        ServerPlayer player = connected(helper, golem);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos mat = helper.absolutePos(MAT_POS);
        BlockPos desk = helper.absolutePos(DESK_POS);

        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, mat, golem) == PartResult.LINKED, "A work mat links");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, desk, golem) == PartResult.LINKED, "A scribal orrery links");
        Workshop workshop = WorkshopLinkGameTests.workshopAt(helper, BOARD_POS).orElseThrow();
        helper.assertTrue(workshop.partAt(mat).orElseThrow().kind() == PartKind.MAT, "The mat is a mat part");
        helper.assertTrue(workshop.partAt(desk).orElseThrow().kind() == PartKind.ORRERY, "The desk is a desk part");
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
        helper.assertTrue(PartKind.CODEC.encodeStart(NbtOps.INSTANCE, PartKind.ARCHIVE).result().orElseThrow().equals(StringTag.valueOf("archive")),
                "An archive saves as archive");
        helper.assertTrue(PartKind.CODEC.encodeStart(NbtOps.INSTANCE, PartKind.MAT).result().orElseThrow().equals(StringTag.valueOf("mat")),
                "A mat saves as mat");
        helper.assertTrue(PartKind.CODEC.encodeStart(NbtOps.INSTANCE, PartKind.ORRERY).result().orElseThrow().equals(StringTag.valueOf("orrery")),
                "An orrery saves as orrery");
        helper.succeed();
    }

    /**
     * The archive, the work mat and the scribal orrery follow the link rules of a shelf: beyond the range they are refused, a stranger is refused, a
     * full workshop takes no more parts, and a board of another dimension refuses them. Every refusal changes nothing.
     */
    public static void builtPartsFollowTheLinkRules(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        placeArchiveWall(helper, ARCHIVE_POS);
        helper.setBlock(MAT_POS, BlockRegistry.WORK_MAT.get());
        helper.setBlock(DESK_POS, BlockRegistry.SCRIBAL_ORRERY.get());
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, GOLEM_POS);
        ServerPlayer player = connected(helper, golem);
        ServerPlayer stranger = MockPlayers.serverPlayer(helper);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos far = board.offset(WorkshopParts.range() + 8, 0, 0);
        List<BlockPos> built = List.of(helper.absolutePos(ARCHIVE_POS), helper.absolutePos(MAT_POS), helper.absolutePos(DESK_POS));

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
     * The board counts the archives, the work mats and the scribal orreries of the workshop as it counts its shelves, in {@link WorkshopSnapshot.PartCounts}.
     */
    public static void boardCountsEveryBuiltPartKind(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        WorkshopLinkGameTests.placeShelf(helper, SHELF_POS);
        placeArchiveWall(helper, ARCHIVE_POS);
        helper.setBlock(MAT_POS, BlockRegistry.WORK_MAT.get());
        helper.setBlock(DESK_POS, BlockRegistry.SCRIBAL_ORRERY.get());
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, GOLEM_POS);
        ServerPlayer player = connected(helper, golem);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        for (BlockPos part : List.of(helper.absolutePos(SHELF_POS), helper.absolutePos(ARCHIVE_POS), helper.absolutePos(MAT_POS), helper.absolutePos(DESK_POS))) {
            helper.assertTrue(WorkshopBoards.togglePart(player, level, board, part, golem) == PartResult.LINKED, "The built part links");
        }

        Workshop workshop = WorkshopLinkGameTests.workshopAt(helper, BOARD_POS).orElseThrow();
        WorkshopSnapshot snapshot = WorkshopSnapshot.build(level, workshop, List.of(), List.of());
        helper.assertTrue(snapshot.info().counts().equals(new WorkshopSnapshot.PartCounts(1, 1, 1, 1)),
                "The board counts one shelf, one archive, one mat and one desk");
        helper.succeed();
    }

    /**
     * A built part whose loaded position no longer holds a block of its kind leaves its workshop within one look. A shelf, an archive and a work mat
     * taken away are unlinked, and a scribal orrery that still stands stays linked.
     */
    public static void brokenBuiltPartsLeaveTheWorkshop(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        WorkshopLinkGameTests.placeShelf(helper, SHELF_POS);
        placeArchiveWall(helper, ARCHIVE_POS);
        helper.setBlock(MAT_POS, BlockRegistry.WORK_MAT.get());
        helper.setBlock(DESK_POS, BlockRegistry.SCRIBAL_ORRERY.get());
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, GOLEM_POS);
        ServerPlayer player = connected(helper, golem);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos shelf = helper.absolutePos(SHELF_POS);
        BlockPos archive = helper.absolutePos(ARCHIVE_POS);
        BlockPos mat = helper.absolutePos(MAT_POS);
        BlockPos desk = helper.absolutePos(DESK_POS);
        for (BlockPos part : List.of(shelf, archive, mat, desk)) {
            helper.assertTrue(WorkshopBoards.togglePart(player, level, board, part, golem) == PartResult.LINKED, "The built part links");
        }

        helper.setBlock(SHELF_POS, Blocks.AIR);
        helper.setBlock(ARCHIVE_POS, Blocks.AIR);
        helper.setBlock(ARCHIVE_POS.above(), Blocks.AIR);
        helper.setBlock(MAT_POS, Blocks.AIR);
        helper.runAfterDelay(WorkshopParts.LOOK_TICKS + 1, () -> {
            Workshop workshop = WorkshopLinkGameTests.workshopAt(helper, BOARD_POS).orElseThrow();
            helper.assertTrue(workshop.partAt(shelf).isEmpty(), "A shelf that is gone leaves the workshop");
            helper.assertTrue(workshop.partAt(archive).isEmpty(), "An archive that is gone leaves the workshop");
            helper.assertTrue(workshop.partAt(mat).isEmpty(), "A work mat that is gone leaves the workshop");
            helper.assertTrue(workshop.partAt(desk).isPresent(), "A scribal orrery that still stands stays linked");
            helper.succeed();
        });
    }
}
