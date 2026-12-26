// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineSide;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards.PartResult;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSelection;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.content.golem.workshop.client.WorkshopHighlights;
import com.klikli_dev.principiamagica.content.golem.workshop.client.WorkshopRenderer;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopHighlights;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The faces of a marked machine: a sneak-click with a stylus that has the workshop selected cycles the clicked face's role, the owner only, and the
 * link stays; a plain click still links or unlinks the part; the board sets a face the same way; and the copy the holders are sent carries every face
 * with its role.
 */
public class WorkshopSideGameTests {

    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos FURNACE_POS = new BlockPos(6, 2, 4);

    /**
     * What a test works with: the owner, the level, the furnace, the workshop, and the stylus the owner holds with the workshop selected.
     */
    private record Scene(ServerLevel level, ServerPlayer owner, BlockPos board, BlockPos furnace, UUID workshop, ItemStack stylus, GolemEntity golem) {
    }

    /**
     * A sneak-click on a face cycles its role: the furnace's top starts as input, then fuel, output, any and input again. The furnace stays linked.
     */
    public static void sneakCyclesTheClickedFaceAndKeepsTheLink(GameTestHelper helper) {
        Scene scene = setUp(helper);
        helper.assertTrue(role(scene, Direction.UP) == MachineSide.INPUT, "The top of a furnace starts as input");

        helper.assertTrue(stylusClick(scene, Direction.UP, true) == InteractionResult.SUCCESS, "A sneak-click on a marked face is used");
        helper.assertTrue(role(scene, Direction.UP) == MachineSide.FUEL, "The first sneak-click makes the top fuel");
        helper.assertTrue(linked(scene), "The furnace stays linked after a sneak-click");

        stylusClick(scene, Direction.UP, true);
        helper.assertTrue(role(scene, Direction.UP) == MachineSide.OUTPUT, "The second sneak-click makes the top output");
        stylusClick(scene, Direction.UP, true);
        helper.assertTrue(role(scene, Direction.UP) == MachineSide.ANY, "The third sneak-click makes the top any");
        stylusClick(scene, Direction.UP, true);
        helper.assertTrue(role(scene, Direction.UP) == MachineSide.INPUT, "The fourth sneak-click wraps around to input");
        helper.assertTrue(role(scene, Direction.DOWN) == MachineSide.OUTPUT, "The other faces keep their roles");
        helper.succeed();
    }

    /**
     * A plain click on a linked machine unlinks it, as before, and a sneak-click on the unlinked machine links it again: the sneak only cycles a face of
     * a machine that is marked.
     */
    public static void plainClickStillUnlinksAndSneakLinks(GameTestHelper helper) {
        Scene scene = setUp(helper);
        stylusClick(scene, Direction.UP, false);
        helper.assertTrue(!linked(scene), "A plain click on a linked machine unlinks it");

        stylusClick(scene, Direction.UP, true);
        helper.assertTrue(linked(scene), "A sneak-click on an unlinked machine links it, as a plain click does");
        helper.assertTrue(role(scene, Direction.UP) == MachineSide.INPUT, "A new link keeps the machine's sides");
        helper.succeed();
    }

    /**
     * With a golem selected instead of the workshop, the sneak-click cycles a face of its machine the same way, and a plain click unlinks the machine.
     * A sneak-click on the unlinked machine links it again.
     */
    public static void golemSelectedSneakCyclesAndPlainClickUnlinks(GameTestHelper helper) {
        Scene scene = setUp(helper);
        ItemStack golemStylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        golemStylus.set(DataComponentRegistry.STYLUS_SELECTION.get(), scene.golem().getUUID());
        scene.owner().setItemInHand(InteractionHand.MAIN_HAND, golemStylus);
        scene.owner().setPos(scene.golem().position());

        helper.assertTrue(stylusClick(scene, Direction.UP, true) == InteractionResult.SUCCESS, "A sneak-click on a marked face is used with a golem selected");
        helper.assertTrue(role(scene, Direction.UP) == MachineSide.FUEL, "With a golem selected the first sneak-click makes the top fuel");
        helper.assertTrue(linked(scene), "The machine stays linked after a sneak-click with a golem selected");

        stylusClick(scene, Direction.UP, false);
        helper.assertTrue(!linked(scene), "A plain click unlinks the machine with a golem selected, as with the workshop selected");

        stylusClick(scene, Direction.UP, true);
        helper.assertTrue(linked(scene), "A sneak-click on the unlinked machine links it, as a plain click does");
        helper.succeed();
    }

    /**
     * The client sends a click on a container it targets as a targeted-link message, not as a use of the block, and a machine is such a container.
     * Through that message the machine's click is the workshop's click too: a sneak cycles the clicked face, a plain click unlinks the machine, and
     * neither adds a container link to the golem's storage.
     */
    public static void targetedClickOnMachineIsTheWorkshopsClick(GameTestHelper helper) {
        Scene scene = setUp(helper);
        ItemStack golemStylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        golemStylus.set(DataComponentRegistry.STYLUS_SELECTION.get(), scene.golem().getUUID());
        scene.owner().setItemInHand(InteractionHand.MAIN_HAND, golemStylus);
        scene.owner().setPos(scene.golem().position());

        BlockPos furnace = scene.furnace();
        helper.assertTrue(StylusItem.targetLink(scene.owner(), scene.golem(), furnace, Direction.UP, true),
                "A sneak-click on a targeted marked machine is taken");
        helper.assertTrue(role(scene, Direction.UP) == MachineSide.FUEL, "A targeted sneak-click makes the top fuel");
        helper.assertTrue(linked(scene), "The machine stays linked after a targeted sneak-click");

        helper.assertTrue(StylusItem.targetLink(scene.owner(), scene.golem(), furnace, Direction.UP, false),
                "A plain targeted click on a marked machine is taken");
        helper.assertTrue(!linked(scene), "A plain targeted click unlinks the machine");

        helper.assertTrue(StylusItem.targetLink(scene.owner(), scene.golem(), furnace, Direction.UP, true),
                "A sneak-click on the unlinked machine is taken");
        helper.assertTrue(linked(scene), "A targeted sneak-click on the unlinked machine links it");

        Workplace workplace = scene.golem().getWorkplace(scene.level()).orElse(Workplace.EMPTY);
        helper.assertTrue(workplace.links().stream().noneMatch(link -> link.pos().equals(furnace)),
                "A machine of the workshop is no container link of the golem's storage");
        helper.succeed();
    }

    /**
     * Only the workshop's owner changes a face: another player's sneak-click is refused and changes nothing.
     */
    public static void nonOwnerSneakChangesNothing(GameTestHelper helper) {
        Scene scene = setUp(helper);
        ServerPlayer other = MockPlayers.serverPlayer(helper);
        other.setItemInHand(InteractionHand.MAIN_HAND, scene.stylus());
        other.setShiftKeyDown(true);
        other.getMainHandItem().useOn(new UseOnContext(other, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(scene.furnace()), Direction.UP, scene.furnace(), false)));
        other.setShiftKeyDown(false);

        helper.assertTrue(role(scene, Direction.UP) == MachineSide.INPUT, "Another player's sneak-click does not change the face");
        helper.assertTrue(linked(scene), "Another player's sneak-click does not unlink the machine");
        helper.succeed();
    }

    /**
     * The board sets a face the same way: the owner's change is done, a position that is no marked machine is not found, and the copy the holders are
     * sent carries the new role of the face.
     */
    public static void boardSetSideIsSentToTheHolders(GameTestHelper helper) {
        Scene scene = setUp(helper);
        Workshop workshop = Workshops.of(scene.level()).get(scene.workshop()).orElseThrow();

        helper.assertTrue(WorkshopBoardActions.setSide(scene.owner(), scene.level(), workshop, scene.furnace(), Direction.NORTH, MachineSide.OUTPUT)
                == WorkshopBoardActions.Outcome.DONE, "The owner sets a face of a marked machine");
        helper.assertTrue(WorkshopBoardActions.setSide(scene.owner(), scene.level(), workshop, scene.board(), Direction.NORTH, MachineSide.FUEL)
                == WorkshopBoardActions.Outcome.NOT_FOUND, "A position that is no marked machine has no face to set");

        MessageWorkshopHighlights shown = WorkshopSelection.current(scene.level(), scene.workshop());
        helper.assertTrue(shown.faces().contains(new MessageWorkshopHighlights.Face(scene.furnace(), Direction.NORTH, MachineSide.OUTPUT)),
                "The holders are sent the new role of the face");
        helper.assertTrue(shown.faces().stream().filter(face -> face.machine().equals(scene.furnace())).count() == Direction.values().length,
                "Every face of the machine is sent, with its role");
        helper.succeed();
    }

    /**
     * The client keeps the faces with the board in its dimension, and looks a face's role up by its machine and side. The four roles have four colours.
     */
    public static void clientLooksUpFaceRoles(GameTestHelper helper) {
        BlockPos board = new BlockPos(3, 60, 3);
        BlockPos furnace = new BlockPos(5, 60, 3);
        List<MessageWorkshopHighlights.Face> faces = List.of(new MessageWorkshopHighlights.Face(furnace, Direction.UP, MachineSide.FUEL));
        WorkshopHighlights.receive(Optional.of(GlobalPos.of(Level.NETHER, board)), List.of(furnace), faces);

        helper.assertTrue(WorkshopHighlights.role(Level.NETHER, furnace, Direction.UP).equals(Optional.of(MachineSide.FUEL)),
                "The role of a face is shown in the board's dimension");
        helper.assertTrue(WorkshopHighlights.role(Level.OVERWORLD, furnace, Direction.UP).isEmpty(), "No face is shown in another dimension");
        helper.assertTrue(WorkshopHighlights.role(Level.NETHER, furnace, Direction.DOWN).isEmpty(), "A face with no role entry shows nothing");
        WorkshopHighlights.clear();

        long colours = List.of(MachineSide.values()).stream().map(WorkshopRenderer::roleColour).distinct().count();
        helper.assertTrue(colours == MachineSide.values().length, "Each role has its own colour");
        helper.succeed();
    }

    /**
     * A floor with a board whose workshop has a furnace linked to it through the golem, and the owner holding a stylus with the workshop selected and no
     * golem. The furnace's sides start as the vanilla layout gives them.
     */
    private static Scene setUp(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        WorkshopMachineGameTests.placeFurnace(helper, FURNACE_POS);
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, GOLEM_POS);
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos furnace = helper.absolutePos(FURNACE_POS);
        helper.assertTrue(WorkshopBoards.connect(owner, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects to the board");
        helper.assertTrue(WorkshopBoards.togglePart(owner, level, board, furnace, golem) == PartResult.LINKED, "The furnace is marked");
        UUID workshop = WorkshopBoards.at(level, board).orElseThrow().id();

        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        WorkshopSelection.toggle(level, owner, stylus, board);
        owner.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        return new Scene(level, owner, board, furnace, workshop, stylus, golem);
    }

    /**
     * A stylus click on the block's face, as the game makes it: the stylus's own use of the block, with the sneak state of the player.
     */
    private static InteractionResult stylusClick(Scene scene, Direction face, boolean sneaking) {
        ServerPlayer player = scene.owner();
        player.setShiftKeyDown(sneaking);
        try {
            return player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(scene.furnace()), face, scene.furnace(), false)));
        } finally {
            player.setShiftKeyDown(false);
        }
    }

    private static Optional<WorkshopPart> part(Scene scene) {
        return Workshops.of(scene.level()).get(scene.workshop()).flatMap(workshop -> workshop.partAt(scene.furnace()));
    }

    private static boolean linked(Scene scene) {
        return part(scene).isPresent();
    }

    private static MachineSide role(Scene scene, Direction face) {
        return part(scene).flatMap(WorkshopPart::machine).orElseThrow().sideOf(face);
    }
}
