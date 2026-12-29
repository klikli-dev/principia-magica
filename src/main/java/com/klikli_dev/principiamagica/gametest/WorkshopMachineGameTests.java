// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards.PartResult;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.List;

/**
 * Gametests of the workshop machines: a furnace is marked for a workshop with the stylus, a marked machine is never a storage container, a chest is
 * refused as a machine, and an unmarked furnace stays an ordinary container.
 */
public class WorkshopMachineGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 0);
    private static final BlockPos FURNACE_POS = new BlockPos(6, 2, 0);
    private static final BlockPos CHEST_POS = new BlockPos(6, 2, 2);

    static void placeFurnace(GameTestHelper helper, BlockPos rel) {
        helper.setBlock(rel, Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    /**
     * A furnace is marked for the workshop of a golem that is connected to its board, the way a shelf is. A chest is refused with nothing changed.
     */
    public static void furnaceMarksAsMachineAndChestIsRefused(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        placeFurnace(helper, FURNACE_POS);
        StorageGameTests.chest(helper, CHEST_POS, new ItemStack(Items.COAL, 1));
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, GOLEM_POS);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        WorkshopLinkGameTests.connectForTest(player, level, board, golem);

        BlockPos furnace = helper.absolutePos(FURNACE_POS);
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, furnace, golem) == PartResult.LINKED,
                "A furnace is marked as a machine of the workshop");
        WorkshopPart part = WorkshopLinkGameTests.workshopAt(helper, BOARD_POS).orElseThrow().partAt(furnace).orElseThrow();
        helper.assertTrue(part.kind() != PartKind.SHELF, "A marked furnace is a machine part, not a shelf");

        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, helper.absolutePos(CHEST_POS), golem) == PartResult.NOT_A_PART,
                "A chest is refused as a machine");
        helper.succeed();
    }

    /**
     * A marked machine is never a container of the golems' storage: no link can query its items, and the storage code does not count it.
     */
    public static void markedMachineIsNoStorageContainer(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        placeFurnace(helper, FURNACE_POS);
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, GOLEM_POS);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos furnace = helper.absolutePos(FURNACE_POS);
        WorkshopLinkGameTests.connectForTest(player, level, board, golem);
        WorkshopBoards.togglePart(player, level, board, furnace, golem);

        helper.assertTrue(ContainerAccess.isWorkshopPart(level, furnace), "A marked furnace is a workshop part");
        helper.assertTrue(ContainerAccess.itemHandler(level, new ContainerLink(furnace, Direction.UP, ContainerRole.BOTH)) == null,
                "A marked furnace has no item handler for a golem's storage");
        helper.assertTrue(ContainerAccess.usableSide(level, furnace, null) == null, "A marked furnace cannot be linked as a container");
        helper.succeed();
    }

    /**
     * An unmarked furnace is an ordinary block: it is a container the stylus can link and the golems can use, as before.
     */
    public static void unmarkedFurnaceStaysAnOrdinaryContainer(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        placeFurnace(helper, FURNACE_POS);
        ServerLevel level = helper.getLevel();
        BlockPos furnace = helper.absolutePos(FURNACE_POS);

        helper.assertTrue(!ContainerAccess.isWorkshopPart(level, furnace), "An unmarked furnace is not a workshop part");
        helper.assertTrue(ContainerAccess.usableSide(level, furnace, null) != null, "An unmarked furnace is a container for the stylus");
        helper.assertTrue(ContainerAccess.itemHandler(level, new ContainerLink(furnace, Direction.UP, ContainerRole.BOTH)) != null,
                "An unmarked furnace has an item handler for a golem");
        helper.succeed();
    }

    /**
     * Marking a furnace that the golem already uses as a container removes that container link: the furnace is a machine now, not a container.
     */
    public static void markingRemovesTheContainerLink(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        placeFurnace(helper, FURNACE_POS);
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, GOLEM_POS);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos furnace = helper.absolutePos(FURNACE_POS);
        WorkshopLinkGameTests.connectForTest(player, level, board, golem);
        golem.updateWorkplace(current -> current.withLinks(List.of(new ContainerLink(furnace, Direction.UP, ContainerRole.BOTH))));

        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, furnace, golem) == PartResult.LINKED, "The furnace is marked");
        Workplace after = golem.getWorkplace(level).orElseThrow();
        helper.assertTrue(after.links().stream().noneMatch(link -> link.pos().equals(furnace)), "The container link of the furnace is gone");
        helper.succeed();
    }

    /**
     * A part saved before machines existed loads as a shelf with no machine data, and saves the same way again.
     */
    public static void oldWorkshopPartLoadsAsShelf(GameTestHelper helper) {
        BlockPos shelf = helper.absolutePos(new BlockPos(8, 2, 0));
        Tag encoded = WorkshopPart.CODEC.encodeStart(NbtOps.INSTANCE, new WorkshopPart(shelf, PartKind.SHELF)).getOrThrow();
        helper.assertTrue(!(encoded instanceof CompoundTag tag && tag.contains("machine")), "A shelf saves no machine data");

        WorkshopPart loaded = WorkshopPart.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();
        helper.assertTrue(loaded.kind() == PartKind.SHELF && loaded.pos().equals(shelf), "The old part loads as the shelf it was");
        helper.succeed();
    }
}
