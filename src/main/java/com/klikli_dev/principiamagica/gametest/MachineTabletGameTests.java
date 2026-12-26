// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.item.MachineTabletAction;
import com.klikli_dev.principiamagica.content.golem.item.MachineTabletEdits;
import com.klikli_dev.principiamagica.content.golem.item.MachineTabletHints;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletMenu;
import com.klikli_dev.principiamagica.content.golem.item.TabletAction;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipes;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.TriState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.List;
import java.util.Optional;

/**
 * The machine form of a Recipe Tablet, edited from the screen: each edit is checked on the server, a refused edit writes nothing, a vanilla cooker's
 * output is filled in, and a blank crafting edit never takes a machine form away.
 */
public class MachineTabletGameTests {

    private static final Identifier FURNACE = Identifier.fromNamespaceAndPath("minecraft", "furnace");
    private static final Identifier CHEST = Identifier.fromNamespaceAndPath("minecraft", "chest");
    private static final BlockPos FURNACE_POS = new BlockPos(1, 2, 1);
    private static final BlockPos CHEST_POS = new BlockPos(3, 2, 1);

    private static ItemStack blank() {
        return new ItemStack(ItemRegistry.RECIPE_TABLET.get());
    }

    private static ItemStack stylus() {
        return new ItemStack(ItemRegistry.COPPER_STYLUS.get());
    }

    /**
     * @return the tablet's machine form, or empty if it holds none
     */
    private static Optional<MachineRecipe> form(ServerPlayer player) {
        return RecipeTabletItem.machineOf(player.getInventory().getItem(0));
    }

    /**
     * Opens the tablet in slot 0 with a Stylus in slot 1, places a furnace and a chest in the test room, and returns the player.
     */
    private static ServerPlayer scene(GameTestHelper helper) {
        helper.setBlock(FURNACE_POS, Blocks.FURNACE);
        helper.setBlock(CHEST_POS, Blocks.CHEST);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        player.getInventory().setItem(0, blank());
        player.getInventory().setItem(1, stylus());
        return player;
    }

    /**
     * A machine form is built from the screen's edits: the furnace, its inputs and their counts, the output the vanilla smelting gives, the time
     * limit and the tie. The tied position is the furnace in the room.
     */
    public static void machineFormIsBuiltFromEdits(GameTestHelper helper) {
        ServerPlayer player = scene(helper);
        RecipeTabletMenu menu = new RecipeTabletMenu(0, player.getInventory(), 0);
        menu.applyMachine(player, MachineTabletAction.setMachine(new ItemStack(Items.FURNACE)));
        menu.applyMachine(player, MachineTabletAction.setInput(0, new ItemStack(Items.SAND)));
        menu.applyMachine(player, MachineTabletAction.setInputCount(0, 2));
        menu.applyMachine(player, MachineTabletAction.setTimeLimit(30));
        menu.applyMachine(player, MachineTabletAction.setTie(helper.absolutePos(FURNACE_POS)));

        MachineRecipe built = form(player).orElseThrow();
        helper.assertTrue(built.block().equals(FURNACE), "The machine is the furnace, it is " + built.block());
        helper.assertTrue(built.inputs().size() == 1 && built.inputs().get(0).item().is(Items.SAND) && built.inputs().get(0).count() == 2,
                "One input of two sand, it is " + built.inputs());
        helper.assertTrue(built.output().is(Items.GLASS), "The vanilla smelting fills in the glass, it is " + built.output());
        helper.assertTrue(built.timeLimit().equals(Optional.of(30)), "The time limit is thirty seconds, it is " + built.timeLimit());
        helper.assertTrue(built.tied().equals(Optional.of(helper.absolutePos(FURNACE_POS))), "The tie is the furnace in the room");
        helper.assertTrue(MachineRecipes.problem(built).isEmpty(), "The finished form is valid");
        player.discard();
        helper.succeed();
    }

    /**
     * Every bad value is refused and leaves the form as it was: a block that is not a machine, a non-block item, an input past the last one, a count or
     * time limit out of range, an output count over the largest stack, a tie to another block, and an unknown kind.
     */
    public static void badMachineValuesAreRefused(GameTestHelper helper) {
        ServerPlayer player = scene(helper);
        RecipeTabletMenu menu = new RecipeTabletMenu(0, player.getInventory(), 0);
        menu.applyMachine(player, MachineTabletAction.setMachine(new ItemStack(Items.FURNACE)));
        menu.applyMachine(player, MachineTabletAction.setInput(0, new ItemStack(Items.SAND)));
        MachineRecipe before = form(player).orElseThrow();

        menu.applyMachine(player, MachineTabletAction.setMachine(new ItemStack(Items.COAL)));
        menu.applyMachine(player, MachineTabletAction.setMachine(new ItemStack(Items.CHEST)));
        menu.applyMachine(player, MachineTabletAction.setMachine(ItemStack.EMPTY));
        menu.applyMachine(player, MachineTabletAction.setInput(0, ItemStack.EMPTY));
        menu.applyMachine(player, MachineTabletAction.setInput(5, new ItemStack(Items.SAND)));
        menu.applyMachine(player, MachineTabletAction.setInput(-1, new ItemStack(Items.SAND)));
        menu.applyMachine(player, MachineTabletAction.setInputCount(0, 0));
        menu.applyMachine(player, MachineTabletAction.setInputCount(0, 65));
        menu.applyMachine(player, MachineTabletAction.setInputCount(3, 2));
        menu.applyMachine(player, MachineTabletAction.setOutputCount(100));
        menu.applyMachine(player, MachineTabletAction.setTimeLimit(-1));
        menu.applyMachine(player, MachineTabletAction.setTimeLimit(3601));
        menu.applyMachine(player, MachineTabletAction.setTie(helper.absolutePos(CHEST_POS)));
        menu.applyMachine(player, MachineTabletAction.setTie(helper.absolutePos(new BlockPos(40, 2, 40))));
        menu.applyMachine(player, new MachineTabletAction(MachineTabletAction.Kind.NONE, 0, ItemStack.EMPTY, 0, Optional.empty()));

        helper.assertTrue(form(player).equals(Optional.of(before)), "Every refused edit leaves the form as it was, it is " + form(player));
        player.discard();
        helper.succeed();
    }

    /**
     * An edit without a Stylus does nothing, and so does one after the tablet has left its slot: the screen is read-only then, and the server refuses.
     */
    public static void machineEditNeedsStylus(GameTestHelper helper) {
        ServerPlayer player = scene(helper);
        player.getInventory().setItem(1, ItemStack.EMPTY);
        RecipeTabletMenu menu = new RecipeTabletMenu(0, player.getInventory(), 0);
        menu.applyMachine(player, MachineTabletAction.setMachine(new ItemStack(Items.FURNACE)));
        helper.assertTrue(form(player).isEmpty(), "A machine edit without a Stylus writes nothing");
        player.discard();
        helper.succeed();
    }

    /**
     * An input is refused until the machine is set: the form has no block to hold it. A machine form that lacks its inputs is a draft and is kept, and
     * the tablet still reads as a machine form.
     */
    public static void draftWithoutInputsIsKept(GameTestHelper helper) {
        ServerPlayer player = scene(helper);
        RecipeTabletMenu menu = new RecipeTabletMenu(0, player.getInventory(), 0);
        menu.applyMachine(player, MachineTabletAction.setInput(0, new ItemStack(Items.SAND)));
        helper.assertTrue(form(player).isEmpty(), "An input without a machine is refused");

        menu.applyMachine(player, MachineTabletAction.setMachine(new ItemStack(Items.FURNACE)));
        menu.applyMachine(player, MachineTabletAction.clearInput(0));
        MachineRecipe draft = form(player).orElseThrow();
        helper.assertTrue(draft.inputs().isEmpty(), "The draft has no inputs");
        helper.assertTrue(MachineRecipes.problem(draft).equals(Optional.of(MachineRecipes.Problem.NO_INPUTS)), "The draft says it has no inputs");
        helper.assertTrue(RecipeTabletItem.machineStatusOf(player.getInventory().getItem(0)).orElseThrow()
                == RecipeTabletItem.MachineStatus.INCOMPLETE, "A draft is incomplete, not made");
        player.discard();
        helper.succeed();
    }

    /**
     * The vanilla output is filled in only while the output is empty: a player's own output stays when the input changes, and clearing the output lets it
     * be filled in again from the next input.
     */
    public static void vanillaOutputFillsOnlyWhenEmpty(GameTestHelper helper) {
        ServerPlayer player = scene(helper);
        RecipeTabletMenu menu = new RecipeTabletMenu(0, player.getInventory(), 0);
        menu.applyMachine(player, MachineTabletAction.setMachine(new ItemStack(Items.FURNACE)));
        menu.applyMachine(player, MachineTabletAction.setInput(0, new ItemStack(Items.SAND)));
        helper.assertTrue(form(player).orElseThrow().output().is(Items.GLASS), "Sand fills in the glass");

        menu.applyMachine(player, MachineTabletAction.setOutput(new ItemStack(Items.STONE)));
        menu.applyMachine(player, MachineTabletAction.setInput(0, new ItemStack(Items.COBBLESTONE)));
        helper.assertTrue(form(player).orElseThrow().output().is(Items.STONE), "A player's own output is kept when the input changes");

        menu.applyMachine(player, MachineTabletAction.setOutput(ItemStack.EMPTY));
        menu.applyMachine(player, MachineTabletAction.setInput(0, new ItemStack(Items.SAND)));
        helper.assertTrue(form(player).orElseThrow().output().is(Items.GLASS), "An empty output is filled in from the next input");
        player.discard();
        helper.succeed();
    }

    /**
     * Changing the machine to another block drops the tie: the position is a machine of the old block. The same block keeps the tie.
     */
    public static void changingTheMachineDropsTheTie(GameTestHelper helper) {
        ServerPlayer player = scene(helper);
        RecipeTabletMenu menu = new RecipeTabletMenu(0, player.getInventory(), 0);
        menu.applyMachine(player, MachineTabletAction.setMachine(new ItemStack(Items.FURNACE)));
        menu.applyMachine(player, MachineTabletAction.setTie(helper.absolutePos(FURNACE_POS)));
        menu.applyMachine(player, MachineTabletAction.setMachine(new ItemStack(Items.FURNACE)));
        helper.assertTrue(form(player).orElseThrow().tied().isPresent(), "The same machine keeps its tie");

        menu.applyMachine(player, MachineTabletAction.setMachine(new ItemStack(Items.BLAST_FURNACE)));
        helper.assertTrue(form(player).orElseThrow().tied().isEmpty(), "Another machine drops the tie");
        player.discard();
        helper.succeed();
    }

    /**
     * A crafting edit that leaves the grid blank keeps a machine form; a crafting edit that writes a cell replaces it, and a machine edit replaces a
     * crafting form. A tablet holds one form.
     */
    public static void aTabletHoldsOneForm(GameTestHelper helper) {
        ServerPlayer player = scene(helper);
        RecipeTabletMenu menu = new RecipeTabletMenu(0, player.getInventory(), 0);
        menu.applyMachine(player, MachineTabletAction.setMachine(new ItemStack(Items.FURNACE)));

        menu.apply(player, new TabletAction(TabletAction.Kind.CLEAR, 0, ItemStack.EMPTY));
        helper.assertTrue(form(player).isPresent(), "A blank crafting edit keeps the machine form");

        menu.apply(player, new TabletAction(TabletAction.Kind.SET_CELL, 0, new ItemStack(Items.COAL)));
        helper.assertTrue(form(player).isEmpty(), "A crafting cell takes the machine form's place");
        helper.assertTrue(RecipeTabletItem.isWritten(player.getInventory().getItem(0)), "The crafting form is on the tablet");

        menu.applyMachine(player, MachineTabletAction.setMachine(new ItemStack(Items.FURNACE)));
        helper.assertTrue(form(player).isPresent() && !RecipeTabletItem.isWritten(player.getInventory().getItem(0)),
                "A machine edit takes the crafting form's place");
        player.discard();
        helper.succeed();
    }

    /**
     * Clearing the machine form leaves a blank tablet, which stacks again.
     */
    public static void clearingTheMachineFormBlanksTheTablet(GameTestHelper helper) {
        ServerPlayer player = scene(helper);
        RecipeTabletMenu menu = new RecipeTabletMenu(0, player.getInventory(), 0);
        menu.applyMachine(player, MachineTabletAction.setMachine(new ItemStack(Items.FURNACE)));
        menu.applyMachine(player, MachineTabletAction.clearMachine());
        helper.assertTrue(form(player).isEmpty(), "The machine form is gone");
        helper.assertTrue(ItemStack.isSameItemSameComponents(player.getInventory().getItem(0), blank()), "The tablet is blank again");
        player.discard();
        helper.succeed();
    }

    /**
     * The pure edit refuses a non-block item and leaves the current form unchanged, so a caller never writes it.
     */
    public static void editsReturnTheCurrentFormWhenRefused(GameTestHelper helper) {
        MachineRecipe furnace = new MachineRecipe(FURNACE, List.of(new MachineRecipe.Input(new ItemStack(Items.SAND), 1)),
                new ItemStack(Items.GLASS), Optional.empty(), Optional.empty());
        Optional<MachineRecipe> current = Optional.of(furnace);
        helper.assertTrue(MachineTabletEdits.apply(helper.getLevel(), current, MachineTabletAction.setMachine(new ItemStack(Items.COAL))).equals(current),
                "A non-block is refused, the form stays");
        helper.assertTrue(MachineTabletEdits.apply(helper.getLevel(), Optional.empty(), MachineTabletAction.setInput(0,
                new ItemStack(Items.SAND))).isEmpty(), "No form, no input");
        helper.succeed();
    }

    /**
     * Each problem of a machine form has its own words for the screen: a key, and a key names no empty text.
     */
    public static void everyProblemHasItsWords(GameTestHelper helper) {
        for (MachineRecipes.Problem problem : MachineRecipes.Problem.values()) {
            String key = MachineTabletHints.keyOf(problem);
            helper.assertTrue(key != null && !key.isEmpty(), "Problem " + problem + " has a key");
        }
        helper.assertTrue(MachineTabletHints.keyOf(MachineRecipes.Problem.NO_OUTPUT).endsWith("no_output"), "The output problem names the output");
        helper.succeed();
    }

    /**
     * Using a tablet on a machine block writes that block as the machine, untied; the same use with a sneak ties the machine to that block. The use is the
     * tablet's, so the furnace does not open.
     */
    public static void tabletShortcutWritesTheMachine(GameTestHelper helper) {
        ServerPlayer player = scene(helper);
        BlockPos furnace = helper.absolutePos(FURNACE_POS);
        ItemStack tablet = player.getInventory().getItem(0);
        helper.assertTrue(useOn(player, furnace).consumesAction(), "A tablet used on a machine block is used");
        helper.assertTrue(form(player).orElseThrow().block().equals(FURNACE), "The furnace is written as the machine");
        helper.assertTrue(form(player).orElseThrow().tied().isEmpty(), "A plain use leaves the machine untied");
        helper.assertTrue(tablet == player.getInventory().getItem(0), "The tablet stays in its slot");

        player.setShiftKeyDown(true);
        helper.assertTrue(useOn(player, furnace).consumesAction(), "A sneak use is used too");
        helper.assertTrue(form(player).orElseThrow().tied().equals(Optional.of(furnace)), "A sneak ties the machine to that block");
        player.setShiftKeyDown(false);
        player.discard();
        helper.succeed();
    }

    /**
     * The shortcut refuses what is not a machine: a chest keeps its own use, the shelf keeps its own use, and a tablet with no Stylus does nothing, so the
     * block's use stays as it was.
     */
    public static void tabletShortcutSparesWhatIsNotAMachine(GameTestHelper helper) {
        ServerPlayer player = scene(helper);
        BlockPos chest = helper.absolutePos(CHEST_POS);
        helper.assertTrue(!useOn(player, chest).consumesAction(), "A chest is not a machine, the tablet does nothing to it");
        helper.assertTrue(form(player).isEmpty(), "The tablet is untouched by a chest");
        helper.assertTrue(blockUseIsKept(player, chest), "A chest keeps its own use");

        WorkshopLinkGameTests.placeShelf(helper, new BlockPos(1, 2, 3));
        BlockPos shelf = helper.absolutePos(new BlockPos(1, 2, 3));
        helper.assertTrue(blockUseIsKept(player, shelf), "The tablet shelf keeps its own use");

        player.getInventory().setItem(1, ItemStack.EMPTY);
        helper.assertTrue(blockUseIsKept(player, helper.absolutePos(FURNACE_POS)), "Without a Stylus a furnace keeps its own use");
        helper.assertTrue(!useOn(player, helper.absolutePos(FURNACE_POS)).consumesAction(), "Without a Stylus the tablet writes nothing");
        helper.assertTrue(form(player).isEmpty(), "Without a Stylus no machine is written");
        player.discard();
        helper.succeed();
    }

    /**
     * The one rule for a tablet's use on a block: a furnace takes it with a Stylus, and nothing else does, neither air on the ground, nor a chest, a
     * crafting table or a tablet shelf, nor a furnace without a Stylus. The client asks the same method, so its answer is this one too.
     */
    public static void tabletUseTakesABlockOnlyForAMachineWithAStylus(GameTestHelper helper) {
        ServerPlayer player = scene(helper);
        BlockPos furnace = helper.absolutePos(FURNACE_POS);
        helper.assertTrue(RecipeTabletItem.takesBlockUse(player, helper.getLevel(), furnace), "A furnace with a Stylus takes the tablet's use");
        helper.assertTrue(!RecipeTabletItem.takesBlockUse(player, helper.getLevel(), helper.absolutePos(CHEST_POS)), "A chest passes the use");

        BlockPos table = new BlockPos(5, 2, 1);
        helper.setBlock(table, Blocks.CRAFTING_TABLE);
        helper.assertTrue(!RecipeTabletItem.takesBlockUse(player, helper.getLevel(), helper.absolutePos(table)), "A crafting table passes the use");
        helper.assertTrue(!RecipeTabletItem.takesBlockUse(player, helper.getLevel(), helper.absolutePos(new BlockPos(5, 2, 5))),
                "The ground in reach passes the use");

        WorkshopLinkGameTests.placeShelf(helper, new BlockPos(1, 2, 3));
        helper.assertTrue(!RecipeTabletItem.takesBlockUse(player, helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 3))),
                "The tablet shelf passes the use");

        player.getInventory().setItem(1, ItemStack.EMPTY);
        helper.assertTrue(!RecipeTabletItem.takesBlockUse(player, helper.getLevel(), furnace), "Without a Stylus a furnace passes the use");
        player.discard();
        helper.succeed();
    }

    /**
     * Uses the tablet in the player's main hand on the block, as the game does: the block's use is suppressed by the event for a machine, and the item
     * then writes it.
     */
    private static InteractionResult useOn(ServerPlayer player, BlockPos pos) {
        return player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
    }

    /**
     * @return true if the block's use is not suppressed for the tablet in hand, see {@link RecipeTabletItem#onRightClickBlock}
     */
    private static boolean blockUseIsKept(ServerPlayer player, BlockPos pos) {
        PlayerInteractEvent.RightClickBlock event = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, pos,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        RecipeTabletItem.onRightClickBlock(event);
        return event.getUseBlock() != TriState.FALSE;
    }

    /**
     * A block item names the block it places; any other item, or nothing, names no block.
     */
    public static void blockItemNamesItsBlock(GameTestHelper helper) {
        helper.assertTrue(MachineTabletEdits.blockOf(new ItemStack(Items.FURNACE)).equals(Optional.of(FURNACE)), "The furnace item is the furnace block");
        helper.assertTrue(MachineTabletEdits.blockOf(new ItemStack(Items.CHEST)).equals(Optional.of(CHEST)), "The chest item is the chest block");
        helper.assertTrue(MachineTabletEdits.blockOf(new ItemStack(Items.COAL)).isEmpty(), "Coal is no block");
        helper.assertTrue(MachineTabletEdits.blockOf(ItemStack.EMPTY).isEmpty(), "Nothing is no block");
        helper.succeed();
    }
}
