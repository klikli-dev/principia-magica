// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.chain.Offering;
import com.klikli_dev.principiamagica.content.coffer.CofferBlock;
import com.klikli_dev.principiamagica.content.coffer.CofferBlockEntity;
import com.klikli_dev.principiamagica.content.coffer.CofferLayout;
import com.klikli_dev.principiamagica.content.coffer.CofferLayout.Box;
import com.klikli_dev.principiamagica.content.coffer.CofferMenu;
import com.klikli_dev.principiamagica.content.coffer.CofferTier;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageJob;
import com.klikli_dev.principiamagica.content.golem.menu.GolemMenuLayout;
import com.klikli_dev.principiamagica.content.golem.spec.GolemSpec;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.libation.LibationFlow;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.content.libation.sema.SemaTableBlockEntity;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlock;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.principle.recipe.ImbuingRecipe;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.GolemMaterialRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.List;
import java.util.UUID;

/**
 * Gametests of the clay coffers: their slots and item handler, what they drop, opening for players and golems, the comparator, neighbours,
 * the menu's shift-click, golems sorting into them, and the two imbuing chains with the operations that make them.
 */
public class CofferGameTests {

    private static final BlockPos CLAY_POS = new BlockPos(1, 2, 1);
    private static final BlockPos PITCH_POS = new BlockPos(3, 2, 1);
    private static final BlockPos GLAZED_POS = new BlockPos(5, 2, 1);
    private static final BlockPos NEIGHBOUR_POS = new BlockPos(2, 2, 1);
    private static final BlockPos GOLEM_OPEN_POS = new BlockPos(1, 2, 3);

    private static final BlockPos SORT_GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos CATCH_ALL_POS = new BlockPos(2, 2, 0);
    private static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);
    private static final BlockPos GLAZED_SORTED_POS = new BlockPos(6, 2, 0);

    private static final BlockPos LOAM_BASIN = new BlockPos(1, 2, 5);
    private static final BlockPos GLAZE_BASIN = new BlockPos(5, 2, 5);
    private static final BlockPos BITUMEN_JAR = new BlockPos(3, 2, 5);

    private static final String COFFER_NAME = "Grain Store";

    private static final BlockPos JAR = new BlockPos(3, 2, 3);
    private static final BlockPos TROUGH = new BlockPos(6, 2, 3);
    private static final BlockPos BASIN = new BlockPos(3, 2, 3);
    private static final BlockPos TABLE = new BlockPos(3, 2, 3);
    private static final BlockPos LOTUS = TABLE.west();
    private static final BlockPos PAPYRUS = TABLE.north();

    private static final Chain BITUMEN_SILT = Chain.of(new Link(PrincipleRegistry.BITUMEN, 1), new Link(PrincipleRegistry.SILT, 1));
    private static final Chain LOAM_BITUMEN_GLAZE = Chain.of(new Link(PrincipleRegistry.LOAM, 1), new Link(PrincipleRegistry.BITUMEN, 1),
            new Link(PrincipleRegistry.GLAZE, 1));
    private static final Chain LOAM = Chain.of(new Link(PrincipleRegistry.LOAM, 1));
    private static final Chain LOAM_BITUMEN = Chain.of(new Link(PrincipleRegistry.LOAM, 1), new Link(PrincipleRegistry.BITUMEN, 1));
    private static final Chain BITUMEN = Chain.of(new Link(PrincipleRegistry.BITUMEN, 1));
    private static final Chain GLAZE = Chain.of(new Link(PrincipleRegistry.GLAZE, 1));

    /**
     * Each tier has its own size: 36, 54 and 78 slots, and an item handler on every side.
     */
    public static void cofferTiersHaveTheirSlotsAndItemHandler(GameTestHelper helper) {
        for (CofferTier tier : CofferTier.values()) {
            BlockPos pos = positionOf(tier);
            CofferBlockEntity coffer = coffer(helper, pos, tier);
            int expected = switch (tier) {
                case CLAY -> 36;
                case PITCH_LINED -> 54;
                case GLAZED -> 78;
            };
            helper.assertTrue(coffer.getContainerSize() == expected, tier + " should have " + expected + " slots, has " + coffer.getContainerSize());
            for (Direction side : Direction.values()) {
                ResourceHandler<ItemResource> handler = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(pos), side);
                helper.assertTrue(handler != null, tier + " should expose an item handler on " + side);
            }
        }
        helper.succeed();
    }

    /**
     * Every tier fits the 427x240 scaled screen. The grid has the same padding on its left, right and bottom, and from the title band to its top
     * row. Each slot's frame lies inside its panel, the title band lies inside the coffer panel, and the panels have a gap and do not overlap.
     * The player inventory panel is the golem's: same size, and the same padding around its slots. Clicks outside the panels are outside.
     */
    public static void cofferLayoutFitsEveryTier(GameTestHelper helper) {
        for (CofferTier tier : CofferTier.values()) {
            String name = tier.id();
            int width = CofferLayout.width(tier);
            int height = CofferLayout.height(tier);
            helper.assertTrue(width <= 427 && height <= 240, name + " should fit 427x240, is " + width + "x" + height);

            Box grid = CofferLayout.gridPanel(tier);
            Box title = CofferLayout.titleBand(tier);
            Box inventory = CofferLayout.inventoryPanel(tier);
            int gridRight = CofferLayout.containerFrameX(tier.columns() - 1) + CofferLayout.SLOT_SIZE;
            int gridBottom = CofferLayout.containerFrameY(tier.rows() - 1) + CofferLayout.SLOT_SIZE;

            helper.assertTrue(CofferLayout.containerFrameX(0) == CofferLayout.PADDING, name + " grid should have the padding on its left");
            helper.assertTrue(grid.width() - gridRight == CofferLayout.PADDING, name + " grid should have the padding on its right");
            helper.assertTrue(grid.height() - gridBottom == CofferLayout.PADDING, name + " grid should have the padding at its bottom");
            // The plate is centred in the free rows between the border and the top row of frames.
            int plateGapAbove = title.y() - CofferLayout.BORDER;
            int plateGapBelow = CofferLayout.containerFrameY(0) - (title.y() + title.height());
            helper.assertTrue(plateGapAbove == plateGapBelow && plateGapAbove > 0,
                    name + " title plate should sit centred between the border and the grid, gaps " + plateGapAbove + " and " + plateGapBelow);

            for (int column = 0; column < tier.columns(); column++) {
                for (int row = 0; row < tier.rows(); row++) {
                    int frameX = CofferLayout.containerFrameX(column);
                    int frameY = CofferLayout.containerFrameY(row);
                    helper.assertTrue(CofferLayout.containerX(column) - frameX == CofferLayout.ITEM_OFFSET
                            && CofferLayout.containerY(row) - frameY == CofferLayout.ITEM_OFFSET, name + " items should sit inside their frames");
                    helper.assertTrue(frameX >= 0 && frameY >= 0 && frameX + CofferLayout.SLOT_SIZE <= grid.width()
                            && frameY + CofferLayout.SLOT_SIZE <= grid.height(), name + " frame " + column + "," + row + " should lie in the coffer panel");
                }
            }

            helper.assertTrue(title.x() >= CofferLayout.BORDER && title.x() + title.width() <= grid.width() - CofferLayout.BORDER
                    && title.y() >= CofferLayout.BORDER && title.y() + title.height() <= grid.height() - CofferLayout.BORDER,
                    name + " title band should lie inside the coffer panel's border");
            helper.assertTrue(title.width() - 2 * CofferLayout.TITLE_TEXT_PADDING >= 100, name + " title should have room for a name");
            helper.assertTrue(title.height() == CofferLayout.TITLE_HEIGHT && title.height() >= 9,
                    name + " title plate should be the golem's 17 pixel cartouche, which holds one 9 pixel line");

            helper.assertTrue(inventory.y() - (grid.y() + grid.height()) == CofferLayout.PANEL_GAP && CofferLayout.PANEL_GAP >= 2,
                    name + " panels should have a gap between them");
            helper.assertTrue(inventory.x() >= 0 && inventory.x() + inventory.width() <= width, name + " inventory panel should lie within the screen");
            helper.assertTrue(inventory.y() + inventory.height() == height, name + " inventory panel should end the screen");

            helper.assertTrue(inventory.width() == GolemMenuLayout.INVENTORY_PANEL_WIDTH && inventory.height() == GolemMenuLayout.INVENTORY_PANEL_HEIGHT,
                    name + " inventory panel should be the golem's size");
            helper.assertTrue(CofferLayout.playerX(tier) - inventory.x() == GolemMenuLayout.PLAYER_INVENTORY_X - GolemMenuLayout.INVENTORY_PANEL_X
                    && CofferLayout.playerY(tier) - inventory.y() == GolemMenuLayout.PLAYER_MAIN_Y - GolemMenuLayout.INVENTORY_PANEL_Y,
                    name + " player items should sit where the golem's do in its panel");
            helper.assertTrue(CofferLayout.hotbarY(tier) - CofferLayout.playerY(tier) == GolemMenuLayout.PLAYER_HOTBAR_Y - GolemMenuLayout.PLAYER_MAIN_Y,
                    name + " hotbar should follow the main inventory as in the golem's");

            int playerFrameLeft = CofferLayout.playerX(tier) - CofferLayout.ITEM_OFFSET;
            int playerFrameTop = CofferLayout.playerY(tier) - CofferLayout.ITEM_OFFSET;
            int playerFrameRight = CofferLayout.playerX(tier) + CofferLayout.PLAYER_COLUMNS * CofferLayout.SLOT_SIZE - CofferLayout.ITEM_OFFSET;
            int playerFrameBottom = CofferLayout.hotbarY(tier) - CofferLayout.ITEM_OFFSET + CofferLayout.SLOT_SIZE;
            helper.assertTrue(playerFrameLeft - inventory.x() == CofferLayout.PLAYER_PADDING
                    && playerFrameTop - inventory.y() == CofferLayout.PLAYER_PADDING
                    && inventory.x() + inventory.width() - playerFrameRight == CofferLayout.PLAYER_PADDING
                    && inventory.y() + inventory.height() - playerFrameBottom == CofferLayout.PLAYER_PADDING,
                    name + " player panel should pad its slots by the golem's padding on every side");

            // Clicks: the gap strip between the panels is on the screen, over the width of the narrower inventory panel. Beside it, in the gap's
            // rows, is outside.
            Box strip = CofferLayout.gapStrip(tier);
            helper.assertTrue(strip.x() == inventory.x() && strip.width() == inventory.width() && strip.y() == grid.height()
                    && strip.height() == CofferLayout.PANEL_GAP, name + " gap strip should span the inventory panel's width between the panels");
            int gapY = grid.height() + CofferLayout.PANEL_GAP / 2;
            helper.assertTrue(CofferLayout.contains(tier, inventory.x(), gapY) && CofferLayout.contains(tier, inventory.x() + inventory.width() - 1, gapY)
                    && CofferLayout.contains(tier, inventory.x() + 10, gapY), name + " the gap strip should count as inside for clicks");
            helper.assertTrue(!CofferLayout.contains(tier, inventory.x() - 1, gapY) && !CofferLayout.contains(tier, inventory.x() + inventory.width(), gapY)
                    && !CofferLayout.contains(tier, 0, gapY), name + " beside the inventory panel in the gap should be outside");
            helper.assertTrue(CofferLayout.contains(tier, 0, 0) && !CofferLayout.contains(tier, -1, 0) && !CofferLayout.contains(tier, width, 0)
                    && !CofferLayout.contains(tier, 0, height), name + " the outline's edges should be inclusive at the top left only");
        }
        helper.succeed();
    }

    /**
     * Breaking a coffer drops its items once, and the coffer item keeps no contents.
     */
    public static void cofferDropsContentsOnceOnBreak(GameTestHelper helper) {
        CofferBlockEntity coffer = coffer(helper, CLAY_POS, CofferTier.CLAY);
        coffer.setItem(0, new ItemStack(Items.DIRT, 5));
        coffer.setItem(1, new ItemStack(Items.COBBLESTONE, 7));

        helper.getLevel().destroyBlock(helper.absolutePos(CLAY_POS), true);

        AABB area = new AABB(helper.absolutePos(CLAY_POS)).inflate(3);
        int dirt = 0;
        int cobblestone = 0;
        int coffers = 0;
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, area)) {
            ItemStack stack = entity.getItem();
            if (stack.is(Items.DIRT)) {
                dirt += stack.getCount();
            } else if (stack.is(Items.COBBLESTONE)) {
                cobblestone += stack.getCount();
            } else if (stack.is(ItemRegistry.CLAY_COFFER.get())) {
                coffers += stack.getCount();
                helper.assertTrue(stack.get(DataComponents.CONTAINER) == null, "The coffer item should keep no contents");
            }
        }

        helper.assertTrue(dirt == 5, "The dirt should drop once, 5 expected, got " + dirt);
        helper.assertTrue(cobblestone == 7, "The cobblestone should drop once, 7 expected, got " + cobblestone);
        helper.assertTrue(coffers == 1, "The coffer should drop once, got " + coffers);
        helper.succeed();
    }

    /**
     * A player with the coffer's menu open turns it open, and closing the menu closes it.
     */
    public static void cofferOpensForPlayerAndCloses(GameTestHelper helper) {
        CofferBlockEntity coffer = coffer(helper, CLAY_POS, CofferTier.CLAY);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        CofferMenu menu = new CofferMenu(1, player.getInventory(), coffer, CofferTier.CLAY);
        player.containerMenu = menu;

        helper.assertTrue(isOpen(helper, CLAY_POS), "The coffer should open while the player has its menu");
        menu.removed(player);
        helper.assertTrue(!isOpen(helper, CLAY_POS), "The coffer should close when the menu closes");
        helper.succeed();
    }

    /**
     * A block above or in front of the coffer does not stop it opening: only the lid's own space matters.
     */
    public static void cofferOpensWithSolidBlockAboveAndInFront(GameTestHelper helper) {
        helper.setBlock(CLAY_POS.above(), Blocks.STONE);
        helper.setBlock(CLAY_POS.north(), Blocks.STONE);
        CofferBlockEntity coffer = coffer(helper, CLAY_POS, CofferTier.CLAY);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        CofferMenu menu = new CofferMenu(1, player.getInventory(), coffer, CofferTier.CLAY);
        player.containerMenu = menu;

        helper.assertTrue(isOpen(helper, CLAY_POS), "A solid block above and in front should not stop the coffer opening");
        menu.removed(player);
        helper.succeed();
    }

    /**
     * A golem that has the coffer open keeps it open on the recheck. A golem that stops looking, without closing, closes it on the next recheck.
     */
    public static void cofferOpenWithGolemRechecksStaleOpeners(GameTestHelper helper) {
        CofferBlockEntity coffer = coffer(helper, CLAY_POS, CofferTier.CLAY);
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), GOLEM_OPEN_POS);
        golem.setOpenedContainerPos(helper.absolutePos(CLAY_POS));
        coffer.startOpen(golem);
        helper.assertTrue(isOpen(helper, CLAY_POS), "A golem with the coffer open should open it");

        helper.runAfterDelay(12, () -> {
            helper.assertTrue(isOpen(helper, CLAY_POS), "A golem still looking at the coffer should keep it open");
            golem.setOpenedContainerPos(null);
            helper.runAfterDelay(12, () -> {
                helper.assertTrue(!isOpen(helper, CLAY_POS), "A golem that stopped looking should let the coffer close on the recheck");
                helper.succeed();
            });
        });
    }

    /**
     * The comparator reads the fullness: an empty coffer gives 0, a full one 15.
     */
    public static void cofferComparatorReadsFullness(GameTestHelper helper) {
        CofferBlockEntity coffer = coffer(helper, CLAY_POS, CofferTier.CLAY);
        int empty = signal(helper, CLAY_POS);
        helper.assertTrue(empty == 0, "An empty coffer should give no signal, gave " + empty);

        for (int slot = 0; slot < coffer.getContainerSize(); slot++) {
            coffer.setItem(slot, new ItemStack(Items.STONE, 64));
        }
        int full = signal(helper, CLAY_POS);
        helper.assertTrue(full == 15, "A full coffer should give 15, gave " + full);
        helper.succeed();
    }

    /**
     * Two coffers side by side keep their own items: neighbouring coffers never merge.
     */
    public static void neighbouringCoffersStaySeparate(GameTestHelper helper) {
        CofferBlockEntity first = coffer(helper, CLAY_POS, CofferTier.CLAY);
        CofferBlockEntity second = coffer(helper, NEIGHBOUR_POS, CofferTier.CLAY);
        helper.assertTrue(first != second, "Two coffers should be two block entities");
        first.setItem(0, new ItemStack(Items.DIRT, 3));

        helper.assertTrue(second.getItem(0).isEmpty(), "The neighbour should not receive the first coffer's items, has " + second.getItem(0));
        helper.assertTrue(first.getItem(0).is(Items.DIRT), "The first coffer should keep its items");
        helper.succeed();
    }

    /**
     * Shift-click moves a stack from the player into the coffer and back, without losing any, in every tier.
     */
    public static void cofferMenuShiftClickKeepsEveryStack(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        for (CofferTier tier : CofferTier.values()) {
            CofferBlockEntity coffer = coffer(helper, positionOf(tier), tier);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Items.DIRT, 10));

            CofferMenu menu = new CofferMenu(1, player.getInventory(), coffer, tier);
            player.containerMenu = menu;
            int hotbarZero = tier.slots() + 27;
            menu.quickMoveStack(player, hotbarZero);

            helper.assertTrue(count(coffer, Items.DIRT) == 10, tier + " should hold the 10 dirt after shift-click, holds " + count(coffer, Items.DIRT));
            helper.assertTrue(player.getInventory().getItem(0).isEmpty(), tier + " should empty the hotbar slot");

            menu.quickMoveStack(player, 0);
            helper.assertTrue(count(coffer, Items.DIRT) == 0, tier + " should empty the coffer after shift-click back");
            helper.assertTrue(countInventory(player, Items.DIRT) == 10, tier + " should return all 10 dirt, has " + countInventory(player, Items.DIRT));
            menu.removed(player);
            player.containerMenu = player.inventoryMenu;
        }
        helper.succeed();
    }

    /**
     * A golem sorts from a catch-all chest into a sorted clay coffer, every cobblestone ends in the coffer.
     */
    public static void golemSortsIntoCoffer(GameTestHelper helper) {
        buildFloor(helper);
        helper.setBlock(CATCH_ALL_POS, Blocks.CHEST);
        Container catchAll = ContainerAccess.containerAt(helper.getLevel(), helper.absolutePos(CATCH_ALL_POS));
        catchAll.setItem(0, new ItemStack(Items.COBBLESTONE, 5));

        CofferBlockEntity sorted = coffer(helper, SORTED_POS, CofferTier.CLAY);
        sorted.setItem(0, new ItemStack(Items.COBBLESTONE, 1));
        spawnStorage(helper, SORT_GOLEM_POS,
                List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), link(helper, SORTED_POS, ContainerRole.SORTED)));

        helper.succeedWhen(() -> {
            int cobblestone = count(sorted, Items.COBBLESTONE);
            helper.assertTrue(cobblestone == 6, "All 6 cobblestone should end in the sorted coffer, it holds " + cobblestone);
        });
    }

    /**
     * The pitch-lined coffer is imbued from exactly Bitumen then Silt, the glazed one from exactly Loam, Bitumen then Glaze, each from the
     * tier below. The recipes say so.
     */
    public static void cofferRecipesHaveTheirChains(GameTestHelper helper) {
        ImbuingRecipe pitch = imbuingRecipe(helper, "imbuing/pitch_lined_coffer");
        helper.assertTrue(pitch.chain().equals(BITUMEN_SILT), "The pitch-lined recipe should take Bitumen, Silt, got " + pitch.chain().text().getString());
        helper.assertTrue(pitch.cost() instanceof ImbuingRecipe.Cost.PerItem pitchCost && pitchCost.ka() == 100 && pitch.time() == 200,
                "The pitch-lined recipe should cost 100 Ka over 200 ticks");

        ImbuingRecipe glazed = imbuingRecipe(helper, "imbuing/glazed_coffer");
        helper.assertTrue(glazed.chain().equals(LOAM_BITUMEN_GLAZE), "The glazed recipe should take Loam, Bitumen, Glaze, got " + glazed.chain().text().getString());
        helper.assertTrue(glazed.cost() instanceof ImbuingRecipe.Cost.PerItem glazedCost && glazedCost.ka() == 200 && glazed.time() == 400,
                "The glazed recipe should cost 200 Ka over 400 ticks");
        helper.succeed();
    }

    /**
     * Real operations: gravel dissolves into Silt Ash Silt, and one dark union in the Steeping Jar makes Bitumen and Silt. The jar's libation
     * then imbues a clay coffer in the Imbuing Trough, into a pitch-lined coffer.
     */
    public static void pitchLinedCofferFromGravelThroughSteepingJar(GameTestHelper helper) {
        Libation gravel = Offerings.get(Items.GRAVEL).map(Offering::dissolve).orElseThrow();
        helper.setBlock(JAR, BlockRegistry.STEEPING_JAR.get().defaultBlockState());
        ImbuingGameTests.enclose(helper, JAR);
        VesselBlockEntity jar = (VesselBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(JAR));
        jar.libationTank().fill(Libation.fromKa(gravel.chain(), 2 * gravel.ka()), false);

        helper.runAfterDelay(320, () -> {
            helper.assertTrue(jar.libationTank().libation().chain().equals(BITUMEN_SILT),
                    "One pass should make Bitumen and Silt from gravel, got " + jar.libationTank().libation().chain().text().getString());
            ImbuingTroughBlockEntity trough = trough(helper, TROUGH);
            int ka = jar.libationTank().libation().ka();
            trough.libationTank().set(jar.libationTank().libation());
            insert(helper, TROUGH, new ItemStack(ItemRegistry.CLAY_COFFER.get()));

            helper.runAfterDelay(ImbuingGameTests.recipeTime(helper, "imbuing/pitch_lined_coffer") + 10, () -> {
                ItemStack output = trough.getOutput();
                helper.assertTrue(output.is(ItemRegistry.PITCH_LINED_COFFER.get()), "The clay coffer should imbue into a pitch-lined coffer, output is " + output);
                helper.assertTrue(trough.getLibation().ka() == ka - 100, "The imbuing should take 100 Ka, the trough holds " + trough.getLibation().ka());
                helper.succeed();
            });
        });
    }

    /**
     * Real operations: dirt makes Loam in a lit Wabet Basin. Silt and Sap join it under light, so Loam is the union of dirt's Silt and Sap.
     */
    public static void loamFromDirtInWabetBasin(GameTestHelper helper) {
        Libation dirt = Offerings.get(Items.DIRT).map(Offering::dissolve).orElseThrow();
        helper.setBlock(BASIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        helper.setBlock(BASIN.above(), Blocks.GLOWSTONE);
        VesselBlockEntity basin = (VesselBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(BASIN));

        LightSettle.then(helper, BASIN.above(), LibationFlow.FULL_LIGHT, () -> {
            basin.libationTank().fill(Libation.fromKa(dirt.chain(), 2 * dirt.ka()), false);
            helper.runAfterDelay(200, () -> {
                helper.assertTrue(basin.libationTank().libation().chain().equals(LOAM),
                        "Dirt should make Loam in the light, got " + basin.libationTank().libation().chain().text().getString());
                helper.succeed();
            });
        });
    }

    /**
     * Real operations: flint dissolves into Silt Ash, and the dark Steeping Jar unions it into Bitumen.
     */
    public static void bitumenFromFlintInSteepingJar(GameTestHelper helper) {
        Libation flint = Offerings.get(Items.FLINT).map(Offering::dissolve).orElseThrow();
        helper.setBlock(JAR, BlockRegistry.STEEPING_JAR.get().defaultBlockState());
        ImbuingGameTests.enclose(helper, JAR);
        VesselBlockEntity jar = (VesselBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(JAR));
        jar.libationTank().fill(flint, false);

        helper.runAfterDelay(320, () -> {
            helper.assertTrue(jar.libationTank().libation().chain().equals(BITUMEN),
                    "Flint should make Bitumen in the dark, got " + jar.libationTank().libation().chain().text().getString());
            helper.succeed();
        });
    }

    /**
     * Real operations: a feather dissolves into Gleam Ash, and the lit Wabet Basin unions it into Glaze.
     */
    public static void glazeFromFeatherInWabetBasin(GameTestHelper helper) {
        Libation feather = Offerings.get(Items.FEATHER).map(Offering::dissolve).orElseThrow();
        helper.setBlock(BASIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        helper.setBlock(BASIN.above(), Blocks.GLOWSTONE);
        VesselBlockEntity basin = (VesselBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(BASIN));

        LightSettle.then(helper, BASIN.above(), LibationFlow.FULL_LIGHT, () -> {
            basin.libationTank().fill(Libation.fromKa(feather.chain(), 2 * feather.ka()), false);
            helper.runAfterDelay(200, () -> {
                helper.assertTrue(basin.libationTank().libation().chain().equals(GLAZE),
                        "A feather should make Glaze in the light, got " + basin.libationTank().libation().chain().text().getString());
                helper.succeed();
            });
        });
    }

    /**
     * Real operations: Loam and Bitumen join at the Sema Table with the Loam first, then Glaze joins the result: Loam Bitumen Glaze.
     */
    public static void semaTableJoinsLoamBitumenGlazeInOrder(GameTestHelper helper) {
        SemaTableBlockEntity table = semaTable(helper);
        VesselBlockEntity lotus = vessel(helper, LOTUS, BlockRegistry.LOTUS_VASE.get());
        VesselBlockEntity papyrus = vessel(helper, PAPYRUS, BlockRegistry.PAPYRUS_VASE.get());
        NemsetJarGameTests.pour(helper, lotus, Libation.ofVolume(LOAM, 100));
        NemsetJarGameTests.pour(helper, papyrus, Libation.ofVolume(BITUMEN, 100));

        helper.runAfterDelay(SemaTableBlockEntity.CYCLE_TICKS + 20, () -> {
            helper.assertTrue(table.libationTank().libation().chain().equals(LOAM_BITUMEN),
                    "Loam joined with Bitumen should give Loam Bitumen, got " + table.libationTank().libation().chain().text().getString());
            Libation joined = table.libationTank().libation();
            table.libationTank().set(Libation.EMPTY);
            NemsetJarGameTests.pour(helper, lotus, joined);
            NemsetJarGameTests.pour(helper, papyrus, Libation.ofVolume(GLAZE, 100));

            helper.runAfterDelay(SemaTableBlockEntity.CYCLE_TICKS + 20, () -> {
                helper.assertTrue(table.libationTank().libation().chain().equals(LOAM_BITUMEN_GLAZE),
                        "Loam Bitumen joined with Glaze should give Loam Bitumen Glaze, got " + table.libationTank().libation().chain().text().getString());
                helper.succeed();
            });
        });
    }

    /**
     * The glazed coffer is imbued from the exact Loam, Bitumen, Glaze libation of the Sema Table, at 200 Ka.
     */
    public static void glazedCofferFromLoamBitumenGlaze(GameTestHelper helper) {
        ImbuingTroughBlockEntity trough = trough(helper, TROUGH);
        trough.libationTank().set(Libation.ofVolume(LOAM_BITUMEN_GLAZE, 100));
        insert(helper, TROUGH, new ItemStack(ItemRegistry.PITCH_LINED_COFFER.get()));
        int ka = trough.getLibation().ka();

        helper.runAfterDelay(ImbuingGameTests.recipeTime(helper, "imbuing/glazed_coffer") + 10, () -> {
            ItemStack output = trough.getOutput();
            helper.assertTrue(output.is(ItemRegistry.GLAZED_COFFER.get()), "The pitch-lined coffer should imbue into a glazed coffer, output is " + output);
            helper.assertTrue(trough.getLibation().ka() == ka - 200, "The imbuing should take 200 Ka, the trough holds " + trough.getLibation().ka());
            helper.succeed();
        });
    }

    /**
     * A named coffer keeps its name when it is placed, and when it is broken and dropped again.
     */
    public static void cofferKeepsItsNameOnPlaceAndBreak(GameTestHelper helper) {
        buildFloor(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        placeWithItem(helper, player, named(ItemRegistry.CLAY_COFFER.get(), COFFER_NAME), CLAY_POS);

        BlockEntity blockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(CLAY_POS));
        helper.assertTrue(blockEntity instanceof CofferBlockEntity coffer && coffer.getCustomName() != null
                && coffer.getCustomName().getString().equals(COFFER_NAME), "A placed coffer should keep the name, got " + blockEntity);

        helper.getLevel().destroyBlock(helper.absolutePos(CLAY_POS), true);
        int dropped = 0;
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(CLAY_POS)).inflate(3))) {
            ItemStack stack = entity.getItem();
            if (stack.is(ItemRegistry.CLAY_COFFER.get()) && stack.get(DataComponents.CUSTOM_NAME) != null
                    && stack.get(DataComponents.CUSTOM_NAME).getString().equals(COFFER_NAME)) {
                dropped += stack.getCount();
            }
        }
        helper.assertTrue(dropped == 1, "The broken coffer should drop once with its name, dropped " + dropped);
        helper.succeed();
    }

    /**
     * The front of a placed coffer faces the player who placed it: a player looking west gets the front to the east, one looking south
     * gets it to the north.
     */
    public static void cofferFrontFacesPlacingPlayer(GameTestHelper helper) {
        buildFloor(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);

        player.setYRot(90F);
        placeWithItem(helper, player, new ItemStack(ItemRegistry.CLAY_COFFER.get()), CLAY_POS);
        Direction west = facingOf(helper, CLAY_POS);
        helper.assertTrue(west == Direction.EAST, "A player looking west should get the front to the east, got " + west);

        player.setYRot(0F);
        placeWithItem(helper, player, new ItemStack(ItemRegistry.CLAY_COFFER.get()), PITCH_POS);
        Direction south = facingOf(helper, PITCH_POS);
        helper.assertTrue(south == Direction.NORTH, "A player looking south should get the front to the north, got " + south);
        helper.succeed();
    }

    /**
     * Imbuing a named coffer keeps the name on the pitch-lined coffer.
     */
    public static void pitchLinedCofferKeepsNameWhenImbued(GameTestHelper helper) {
        ImbuingTroughBlockEntity trough = trough(helper, TROUGH);
        trough.libationTank().set(Libation.ofVolume(BITUMEN_SILT, 100));
        insert(helper, TROUGH, named(ItemRegistry.CLAY_COFFER.get(), COFFER_NAME));

        helper.runAfterDelay(ImbuingGameTests.recipeTime(helper, "imbuing/pitch_lined_coffer") + 10, () -> {
            ItemStack output = trough.getOutput();
            helper.assertTrue(output.is(ItemRegistry.PITCH_LINED_COFFER.get()), "The named coffer should imbue into a pitch-lined coffer, output is " + output);
            helper.assertTrue(output.get(DataComponents.CUSTOM_NAME) != null && output.get(DataComponents.CUSTOM_NAME).getString().equals(COFFER_NAME),
                    "The imbued coffer should keep the name, got " + output.get(DataComponents.CUSTOM_NAME));
            helper.succeed();
        });
    }

    /**
     * A golem sorts mixed items into coffers of different tiers: cobblestone into the clay coffer, dirt into the glazed one, and each item
     * ends only in the coffer that sorts it.
     */
    public static void golemSortsMixedItemsIntoCoffersOfTheirTier(GameTestHelper helper) {
        buildFloor(helper);
        helper.setBlock(CATCH_ALL_POS, Blocks.CHEST);
        Container catchAll = ContainerAccess.containerAt(helper.getLevel(), helper.absolutePos(CATCH_ALL_POS));
        catchAll.setItem(0, new ItemStack(Items.COBBLESTONE, 5));
        catchAll.setItem(1, new ItemStack(Items.DIRT, 4));

        CofferBlockEntity clay = coffer(helper, SORTED_POS, CofferTier.CLAY);
        clay.setItem(0, new ItemStack(Items.COBBLESTONE, 1));
        CofferBlockEntity glazed = coffer(helper, GLAZED_SORTED_POS, CofferTier.GLAZED);
        glazed.setItem(0, new ItemStack(Items.DIRT, 1));
        spawnStorage(helper, SORT_GOLEM_POS, List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL),
                link(helper, SORTED_POS, ContainerRole.SORTED), link(helper, GLAZED_SORTED_POS, ContainerRole.SORTED)));

        helper.succeedWhen(() -> {
            int cobblestone = count(clay, Items.COBBLESTONE);
            int dirt = count(glazed, Items.DIRT);
            helper.assertTrue(cobblestone == 6 && dirt == 5,
                    "The clay coffer should hold 6 cobblestone and the glazed coffer 5 dirt, got " + cobblestone + " and " + dirt);
            helper.assertTrue(count(clay, Items.DIRT) == 0 && count(glazed, Items.COBBLESTONE) == 0,
                    "Each coffer should hold only the item it sorts");
            helper.assertTrue(count(catchAll, Items.COBBLESTONE) == 0 && count(catchAll, Items.DIRT) == 0,
                    "The catch-all should be empty");
        });
    }

    /**
     * The glazed coffer from real operations, end to end: a Wabet Basin makes Loam from dirt and one makes Glaze from a feather, a Steeping
     * Jar makes Bitumen from flint, the Sema Table joins them into Loam Bitumen Glaze, and the Imbuing Trough makes the glazed coffer from
     * the Sema output. One Sema output holds enough Ka for the 200 Ka cost.
     */
    public static void glazedCofferFromRealOperations(GameTestHelper helper) {
        Libation dirt = Offerings.get(Items.DIRT).map(Offering::dissolve).orElseThrow();
        Libation feather = Offerings.get(Items.FEATHER).map(Offering::dissolve).orElseThrow();
        Libation flint = Offerings.get(Items.FLINT).map(Offering::dissolve).orElseThrow();

        VesselBlockEntity loamBasin = wabetBasin(helper, LOAM_BASIN);
        VesselBlockEntity glazeBasin = wabetBasin(helper, GLAZE_BASIN);
        helper.setBlock(BITUMEN_JAR, BlockRegistry.STEEPING_JAR.get().defaultBlockState());
        ImbuingGameTests.enclose(helper, BITUMEN_JAR);
        VesselBlockEntity bitumenJar = (VesselBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(BITUMEN_JAR));
        SemaTableBlockEntity table = semaTable(helper);
        VesselBlockEntity lotus = vessel(helper, LOTUS, BlockRegistry.LOTUS_VASE.get());
        VesselBlockEntity papyrus = vessel(helper, PAPYRUS, BlockRegistry.PAPYRUS_VASE.get());
        ImbuingTroughBlockEntity trough = trough(helper, TROUGH);

        bitumenJar.libationTank().fill(flint, false);
        LightSettle.then(helper, LOAM_BASIN.above(), LibationFlow.FULL_LIGHT, () -> {
            loamBasin.libationTank().fill(Libation.fromKa(dirt.chain(), 2 * dirt.ka()), false);
            LightSettle.then(helper, GLAZE_BASIN.above(), LibationFlow.FULL_LIGHT, () -> {
                glazeBasin.libationTank().fill(Libation.fromKa(feather.chain(), 2 * feather.ka()), false);

                helper.runAfterDelay(450, () -> {
                    Libation loam = loamBasin.libationTank().libation();
                    Libation glaze = glazeBasin.libationTank().libation();
                    Libation bitumen = bitumenJar.libationTank().libation();
                    helper.assertTrue(loam.chain().equals(LOAM), "The basin should make Loam from dirt, got " + loam.chain().text().getString());
                    helper.assertTrue(glaze.chain().equals(GLAZE), "The basin should make Glaze from a feather, got " + glaze.chain().text().getString());
                    helper.assertTrue(bitumen.chain().equals(BITUMEN), "The jar should make Bitumen from flint, got " + bitumen.chain().text().getString());
                    loamBasin.libationTank().set(Libation.EMPTY);
                    glazeBasin.libationTank().set(Libation.EMPTY);
                    bitumenJar.libationTank().set(Libation.EMPTY);

                    // Each pour is a full measure of the real chain, the way the Sema Table test pours one.
                    NemsetJarGameTests.pour(helper, lotus, Libation.ofVolume(loam.chain(), 100));
                    NemsetJarGameTests.pour(helper, papyrus, Libation.ofVolume(bitumen.chain(), 100));
                    helper.runAfterDelay(SemaTableBlockEntity.CYCLE_TICKS + 20, () -> {
                        helper.assertTrue(table.libationTank().libation().chain().equals(LOAM_BITUMEN),
                                "Loam joined with Bitumen should give Loam Bitumen, got " + table.libationTank().libation().chain().text().getString());
                        Libation joined = table.libationTank().libation();
                        table.libationTank().set(Libation.EMPTY);
                        NemsetJarGameTests.pour(helper, lotus, joined);
                        NemsetJarGameTests.pour(helper, papyrus, Libation.ofVolume(glaze.chain(), 100));

                        helper.runAfterDelay(SemaTableBlockEntity.CYCLE_TICKS + 20, () -> {
                            Libation sema = table.libationTank().libation();
                            helper.assertTrue(sema.chain().equals(LOAM_BITUMEN_GLAZE),
                                    "The Sema output should be Loam Bitumen Glaze, got " + sema.chain().text().getString());
                            helper.assertTrue(sema.ka() >= 200, "One Sema output should hold at least the 200 Ka of the glazed coffer, holds " + sema.ka());
                            table.libationTank().set(Libation.EMPTY);
                            trough.libationTank().set(sema);
                            int ka = sema.ka();
                            insert(helper, TROUGH, new ItemStack(ItemRegistry.PITCH_LINED_COFFER.get()));

                            helper.runAfterDelay(ImbuingGameTests.recipeTime(helper, "imbuing/glazed_coffer") + 10, () -> {
                                ItemStack output = trough.getOutput();
                                helper.assertTrue(output.is(ItemRegistry.GLAZED_COFFER.get()), "The pitch-lined coffer should imbue into a glazed coffer, output is " + output);
                                helper.assertTrue(trough.getLibation().ka() == ka - 200, "The imbuing should take 200 Ka, the trough holds " + trough.getLibation().ka());
                                helper.succeed();
                            });
                        });
                    });
                });
            });
        });
    }

    // Helpers

    private static ItemStack named(Item item, String name) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    /**
     * Places the stack on the block at rel, the way a player does with a right click on the floor below it.
     */
    private static void placeWithItem(GameTestHelper helper, Player player, ItemStack stack, BlockPos rel) {
        BlockPos clicked = helper.absolutePos(rel.below());
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(clicked), Direction.UP, clicked, false);
        // The use context reads the held item, so the stack must be in the hand
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(rel)).getBlock() instanceof CofferBlock,
                "The coffer should be placed at " + rel);
    }

    private static Direction facingOf(GameTestHelper helper, BlockPos rel) {
        return helper.getLevel().getBlockState(helper.absolutePos(rel)).getValue(BlockStateProperties.HORIZONTAL_FACING);
    }

    private static VesselBlockEntity wabetBasin(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        helper.setBlock(pos.above(), Blocks.GLOWSTONE);
        BlockEntity blockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        helper.assertTrue(blockEntity instanceof VesselBlockEntity, "A Wabet Basin should be at " + pos);
        return (VesselBlockEntity) blockEntity;
    }

    private static BlockPos positionOf(CofferTier tier) {
        return switch (tier) {
            case CLAY -> CLAY_POS;
            case PITCH_LINED -> PITCH_POS;
            case GLAZED -> GLAZED_POS;
        };
    }

    private static Block blockOf(CofferTier tier) {
        return switch (tier) {
            case CLAY -> BlockRegistry.CLAY_COFFER.get();
            case PITCH_LINED -> BlockRegistry.PITCH_LINED_COFFER.get();
            case GLAZED -> BlockRegistry.GLAZED_COFFER.get();
        };
    }

    /**
     * Places a coffer of the tier, facing north, and returns its block entity.
     */
    private static CofferBlockEntity coffer(GameTestHelper helper, BlockPos pos, CofferTier tier) {
        helper.setBlock(pos, blockOf(tier).defaultBlockState());
        BlockEntity blockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        helper.assertTrue(blockEntity instanceof CofferBlockEntity, "A " + tier + " coffer should be at " + pos);
        return (CofferBlockEntity) blockEntity;
    }

    private static ImbuingTroughBlockEntity trough(GameTestHelper helper, BlockPos pos) {
        ImbuingTroughBlock.place(helper.getLevel(), helper.absolutePos(pos), Direction.NORTH);
        BlockEntity blockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        helper.assertTrue(blockEntity instanceof ImbuingTroughBlockEntity, "An imbuing trough should be at " + pos);
        return (ImbuingTroughBlockEntity) blockEntity;
    }

    private static boolean isOpen(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getBlockState(helper.absolutePos(pos)).getValue(BlockStateProperties.OPEN);
    }

    private static int signal(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getBlockState(helper.absolutePos(pos)).getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(pos), Direction.NORTH);
    }

    private static int count(Container container, Item item) {
        int count = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (container.getItem(slot).is(item)) {
                count += container.getItem(slot).getCount();
            }
        }
        return count;
    }

    private static int countInventory(ServerPlayer player, Item item) {
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (player.getInventory().getItem(slot).is(item)) {
                count += player.getInventory().getItem(slot).getCount();
            }
        }
        return count;
    }

    private static ImbuingRecipe imbuingRecipe(GameTestHelper helper, String id) {
        Recipe<?> recipe = helper.getLevel().getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, PrincipiaMagica.loc(id))).orElseThrow().value();
        helper.assertTrue(recipe instanceof ImbuingRecipe, id + " should be an imbuing recipe");
        return (ImbuingRecipe) recipe;
    }

    private static SemaTableBlockEntity semaTable(GameTestHelper helper) {
        helper.setBlock(TABLE, BlockRegistry.SEMA_TABLE.get().defaultBlockState());
        BlockEntity blockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(TABLE));
        helper.assertTrue(blockEntity instanceof SemaTableBlockEntity, "A Sema Table should be at " + TABLE);
        return (SemaTableBlockEntity) blockEntity;
    }

    private static VesselBlockEntity vessel(GameTestHelper helper, BlockPos pos, Block block) {
        helper.setBlock(pos, block.defaultBlockState());
        BlockEntity blockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        helper.assertTrue(blockEntity instanceof VesselBlockEntity, "A vessel should be at " + pos);
        return (VesselBlockEntity) blockEntity;
    }

    /**
     * Inserts the stack through the item capability of the block, the way a hopper or pipe does.
     */
    private static void insert(GameTestHelper helper, BlockPos pos, ItemStack stack) {
        ResourceHandler<ItemResource> handler = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(pos), Direction.UP);
        helper.assertTrue(handler != null, "The block should expose an item capability");
        try (Transaction tx = Transaction.open(null)) {
            int accepted = handler.insert(ItemResource.of(stack), stack.getCount(), tx);
            helper.assertTrue(accepted == stack.getCount(), "The block should take " + stack + ", accepted " + accepted);
            tx.commit();
        }
    }

    /**
     * Stone under the whole area, so the golems walk on it.
     */
    private static void buildFloor(GameTestHelper helper) {
        for (int x = 0; x <= 7; x++) {
            for (int z = 0; z <= 7; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    private static ContainerLink link(GameTestHelper helper, BlockPos rel, ContainerRole role) {
        return new ContainerLink(helper.absolutePos(rel), Direction.UP, role);
    }

    private static GolemEntity spawnStorage(GameTestHelper helper, BlockPos rel, List<ContainerLink> links) {
        ServerLevel level = helper.getLevel();
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), rel);
        Imbuement imbuement = null;
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD).withJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(StorageJob.KEY).orElseThrow(), imbuement));
        golem.setOwnerUUID(UUID.randomUUID());
        golem.setAnchor(GlobalPos.of(level.dimension(), helper.absolutePos(rel)));
        golem.updateWorkplace(workplace -> workplace.withLinks(links).markInitialized());
        return golem;
    }
}
