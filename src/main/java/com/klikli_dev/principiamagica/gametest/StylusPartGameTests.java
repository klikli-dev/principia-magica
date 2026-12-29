// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.StylusClick;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards.PartResult;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopParts;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSelection;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlockEntity;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.TriState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of a stylus click on a workshop part with no golem selected: the part links to or unlinks from the workshop the stylus has selected. The
 * click works with no golem loaded, a stranger is refused, a workshop that is gone clears the selection, the shelf is not used by the click, and
 * the hints say what the click does.
 */
public class StylusPartGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos SHELF_POS = new BlockPos(6, 2, 4);

    /**
     * What a scene holds: the level, the owner, the golem (kept or discarded by the test), the workshop's id, and the board and shelf positions.
     */
    private record Scene(ServerLevel level, ServerPlayer owner, GolemEntity golem, UUID workshopId, BlockPos board, BlockPos shelf) {
    }

    /**
     * The selected workshop links the shelf on a click and unlinks it on the next click, with the golem discarded: the workshop does not need a golem.
     * The glow shows the part at once.
     */
    public static void partLinksAndUnlinksThroughSelectedWorkshop(GameTestHelper helper) {
        Scene scene = setUp(helper);
        helper.assertTrue(workshop(scene).parts().isEmpty(), "The workshop has no parts to start with");
        scene.golem().discard();

        ItemStack stylus = selectedStylus(helper, scene);
        click(scene.owner(), stylus, scene.shelf());
        helper.assertTrue(workshop(scene).partAt(scene.shelf()).isPresent(), "The shelf is linked to the selected workshop with no golem loaded");
        helper.assertTrue(!WorkshopSelection.highlight(workshop(scene)).parts().isEmpty(), "The glow shows the linked part at once");

        click(scene.owner(), stylus, scene.shelf());
        helper.assertTrue(workshop(scene).partAt(scene.shelf()).isEmpty(), "The next click unlinks the shelf");
        helper.succeed();
    }

    /**
     * A stranger with a stylus that has the workshop selected is refused: nothing is linked. Only the owner of the workshop links parts.
     */
    public static void strangerIsRefused(GameTestHelper helper) {
        Scene scene = setUp(helper);
        ServerPlayer stranger = MockPlayers.serverPlayer(helper);
        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        stylus.set(DataComponentRegistry.STYLUS_WORKSHOP.get(), scene.workshopId());
        stranger.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        click(stranger, stylus, scene.shelf());
        helper.assertTrue(workshop(scene).partAt(scene.shelf()).isEmpty(), "A stranger's click links nothing");
        helper.succeed();
    }

    /**
     * A part beyond the range of the board is refused by the same rule as with a golem, and a workshop whose board is in another dimension links no
     * part.
     */
    public static void farPartAndOtherDimensionAreRefused(GameTestHelper helper) {
        Scene scene = setUp(helper);
        BlockPos far = scene.board().offset(WorkshopParts.range() + 8, 0, 0);
        helper.assertTrue(WorkshopBoards.togglePart(scene.owner(), scene.level(), scene.board(), far, null) == PartResult.OUT_OF_RANGE,
                "A part beyond the range is refused with no golem");

        ItemStack stylus = selectedStylus(helper, scene);
        Workshops.of(scene.level()).put(workshop(scene).withBoard(Optional.of(GlobalPos.of(Level.NETHER, scene.board()))));
        click(scene.owner(), stylus, scene.shelf());
        helper.assertTrue(workshop(scene).partAt(scene.shelf()).isEmpty(), "A workshop whose board is in another dimension links no part");
        helper.succeed();
    }

    /**
     * The selected workshop is gone: the stylus forgets it, and the click links nothing.
     */
    public static void goneWorkshopClearsTheSelection(GameTestHelper helper) {
        Scene scene = setUp(helper);
        ItemStack stylus = selectedStylus(helper, scene);
        Workshops.of(scene.level()).remove(scene.workshopId());
        click(scene.owner(), stylus, scene.shelf());
        helper.assertTrue(!stylus.has(DataComponentRegistry.STYLUS_WORKSHOP.get()), "A gone workshop is forgotten by the stylus");
        helper.succeed();
    }

    /**
     * The click does not use the shelf: the right-click on a part with the stylus is suppressed for its block use, so the tablets stay where they are,
     * and the click still links the part.
     */
    public static void shelfIsNotUsedByTheClick(GameTestHelper helper) {
        Scene scene = setUp(helper);
        TabletShelfBlockEntity shelf = (TabletShelfBlockEntity) scene.level().getBlockEntity(scene.shelf());
        shelf.addTablet(CraftingGameTests.torchTablet(helper));
        int before = shelf.tabletCount();

        ItemStack stylus = selectedStylus(helper, scene);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(scene.shelf()), Direction.UP, scene.shelf(), false);
        PlayerInteractEvent.RightClickBlock event = new PlayerInteractEvent.RightClickBlock(scene.owner(), InteractionHand.MAIN_HAND, scene.shelf(), hit);
        StylusItem.onRightClickBlock(event);
        helper.assertTrue(event.getUseBlock() == TriState.FALSE, "The shelf's block use is suppressed for the stylus");

        click(scene.owner(), stylus, scene.shelf());
        helper.assertTrue(shelf.tabletCount() == before, "The click leaves the shelf's tablets where they are");
        helper.assertTrue(workshop(scene).partAt(scene.shelf()).isPresent(), "The click still links the shelf");
        helper.succeed();
    }

    /**
     * The hints of a part: with a golem the golem's workshop, with only a workshop selected the selected workshop, with neither the hint asks for one.
     */
    public static void partHintTable(GameTestHelper helper) {
        helper.assertTrue(StylusClick.partHint(false, false) == StylusClick.TargetHint.SELECT_GOLEM, "Neither selected asks for a golem or a workshop");
        helper.assertTrue(StylusClick.partHint(false, true) == StylusClick.TargetHint.TOGGLE_PART_OF_WORKSHOP, "A workshop selected says link or unlink");
        helper.assertTrue(StylusClick.partHint(true, false) == StylusClick.TargetHint.TOGGLE_PART, "A golem selected says link or unlink");
        helper.assertTrue(StylusClick.partHint(true, true) == StylusClick.TargetHint.TOGGLE_PART, "The golem's workshop wins over the selected one");
        helper.succeed();
    }

    /**
     * The golem's click and the workshop's click go through one rule: the golem links the shelf, and the workshop's click on the same shelf unlinks it.
     */
    public static void golemAndWorkshopShareTheRule(GameTestHelper helper) {
        Scene scene = setUp(helper);
        helper.assertTrue(WorkshopBoards.togglePart(scene.owner(), scene.level(), scene.board(), scene.shelf(), scene.golem()) == PartResult.LINKED,
                "The golem's click links the shelf");
        helper.assertTrue(WorkshopBoards.togglePart(scene.owner(), scene.level(), scene.board(), scene.shelf(), null) == PartResult.UNLINKED,
                "The workshop's click on the same shelf unlinks it: one rule");
        helper.succeed();
    }

    private static Scene setUp(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, GOLEM_POS);
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        WorkshopLinkGameTests.placeShelf(helper, SHELF_POS);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(owner, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects to the board");
        UUID workshopId = WorkshopBoards.at(level, board).orElseThrow().id();
        return new Scene(level, owner, golem, workshopId, board, helper.absolutePos(SHELF_POS));
    }

    /**
     * A stylus in the owner's hand with the scene's workshop selected, the way a click on its board selects it.
     */
    private static ItemStack selectedStylus(GameTestHelper helper, Scene scene) {
        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        scene.owner().setItemInHand(InteractionHand.MAIN_HAND, stylus);
        helper.assertTrue(WorkshopSelection.toggle(scene.level(), scene.owner(), stylus, scene.board()).equals(Optional.of(scene.workshopId())),
                "The board click selects the workshop");
        return stylus;
    }

    private static Workshop workshop(Scene scene) {
        return Workshops.of(scene.level()).get(scene.workshopId()).orElseThrow();
    }

    private static void click(ServerPlayer player, ItemStack stylus, BlockPos pos) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        stylus.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }
}
