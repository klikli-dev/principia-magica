// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftStage;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.RunChooser;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.CraftableCounts;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopRecipes;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlockEntity;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the machine tablets in a workshop: an item that only a machine tablet makes can be ordered, previewed with its inputs, and listed as
 * craftable, and a golem does not start a machine run before the machines are run by golems.
 */
public class WorkshopMachineRecipeGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 0);
    private static final BlockPos SHELF_POS = new BlockPos(6, 2, 0);
    private static final BlockPos CHEST_POS = new BlockPos(6, 2, 2);

    private static final Identifier FURNACE = Identifier.fromNamespaceAndPath("minecraft", "furnace");

    /**
     * A golem connected to a board, with a shelf linked as a part of its workshop. The player owns both.
     */
    private static Workshop workshopWithShelf(GameTestHelper helper, GolemEntity golem, ServerPlayer player) {
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        WorkshopLinkGameTests.placeShelf(helper, SHELF_POS);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects to the board");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, helper.absolutePos(SHELF_POS), golem) == WorkshopBoards.PartResult.LINKED,
                "The shelf links");
        return WorkshopBoards.at(level, board).orElseThrow();
    }

    private static TabletShelfBlockEntity shelf(GameTestHelper helper) {
        return (TabletShelfBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(SHELF_POS));
    }

    /**
     * Two sand in a furnace make one glass. Only a machine makes glass here, there is no crafting recipe for it.
     */
    private static MachineRecipe glassRecipe() {
        return new MachineRecipe(FURNACE, List.of(new MachineRecipe.Input(new ItemStack(Items.SAND), 2)),
                new ItemStack(Items.GLASS), Optional.empty(), Optional.empty());
    }

    /**
     * A tablet that holds the glass machine recipe.
     */
    private static ItemStack glassTablet(GameTestHelper helper) {
        ItemStack tablet = new ItemStack(ItemRegistry.RECIPE_TABLET.get());
        helper.assertTrue(RecipeTabletItem.writeMachine(tablet, glassRecipe()), "The machine recipe is valid and written");
        return tablet;
    }

    /**
     * A golem connected to a board of its owner, with no shelf: the golem's own tablet is its only recipe source.
     */
    private static Workshop connectedBoard(GameTestHelper helper, GolemEntity golem, ServerPlayer player) {
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects to the board");
        return WorkshopBoards.at(level, board).orElseThrow();
    }

    /**
     * A machine tablet in the golem's own slot counts like one on a shelf: the glass is ordered and previewed from it, with its sand.
     */
    public static void machineTabletInTheGolemCountsLikeAShelf(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        StorageGameTests.chest(helper, CHEST_POS, new ItemStack(Items.SAND, 6));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, glassTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = connectedBoard(helper, golem, player);

        WorkshopRecipes.Source own = WorkshopRecipes.sourceFor(level, golem).orElseThrow();
        helper.assertTrue(own.shelf().isEmpty() && own.recipe().result().is(Items.GLASS), "The golem's own machine tablet is its source, it is " + own);

        WorkshopOrders.Placement placed = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 1, Optional.empty(),
                Optional.of(player.getUUID()));
        helper.assertTrue(placed.result() == WorkshopOrders.PlaceResult.PLACED, "Glass is orderable from the golem's machine tablet, it is " + placed.result());
        Optional<WorkshopOrders.Preview> preview = WorkshopOrders.preview(level, workshop, new ItemStack(Items.GLASS), 1);
        helper.assertTrue(preview.isPresent() && preview.get().ingredients().get(0).needed() == 2,
                "The preview asks for the two sand of one craft, it is " + preview);
        helper.succeed();
    }

    /**
     * A machine run is saved under its machine key and reads back as it was written, and a crafting run keeps its tablet key. Both survive the network
     * form, as a client receives them.
     */
    public static void craftRunKeepsItsRecipeFormThroughSaveAndNetwork(GameTestHelper helper) {
        CraftPurpose purpose = new CraftPurpose.Stock(helper.absolutePos(SHELF_POS));
        CraftRun machineRun = new CraftRun(CraftStage.GATHER, purpose, glassRecipe(), 2);
        Tag saved = CraftRun.CODEC.encodeStart(NbtOps.INSTANCE, machineRun).getOrThrow();
        helper.assertTrue(saved instanceof CompoundTag map && map.contains("machine") && !map.contains("tablet"),
                "A machine run is saved under its machine key, it is " + saved);
        helper.assertTrue(CraftRun.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().equals(machineRun), "A machine run loads as it was saved");

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        CraftRun.STREAM_CODEC.encode(buf, machineRun);
        helper.assertTrue(CraftRun.STREAM_CODEC.decode(buf).equals(machineRun), "A machine run survives the network form");

        CraftRun craftingRun = new CraftRun(CraftStage.CRAFT, purpose, TabletRecipe.withResult(new ItemStack(Items.TORCH, 4)), 3);
        Tag written = CraftRun.CODEC.encodeStart(NbtOps.INSTANCE, craftingRun).getOrThrow();
        helper.assertTrue(written instanceof CompoundTag map && map.contains("tablet") && !map.contains("machine"),
                "A crafting run is saved under its tablet key, it is " + written);
        RegistryFriendlyByteBuf craftingBuf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        CraftRun.STREAM_CODEC.encode(craftingBuf, craftingRun);
        helper.assertTrue(CraftRun.STREAM_CODEC.decode(craftingBuf).equals(craftingRun), "A crafting run survives the network form");
        helper.succeed();
    }

    /**
     * An item only a machine tablet makes: it is ordered, its preview names the sand of the crafts, and it is listed as craftable. The golem does
     * not start a machine run yet, so the order waits and nothing is taken from storage.
     */
    public static void machineOnlyItemIsOrderableAndPreviewed(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        StorageGameTests.chest(helper, CHEST_POS, new ItemStack(Items.SAND, 6));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, ItemStack.EMPTY);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = workshopWithShelf(helper, golem, player);
        helper.assertTrue(shelf(helper).addTablet(glassTablet(helper)), "The shelf takes the machine tablet");
        UUID owner = player.getUUID();

        WorkshopOrders.Placement placed = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 2, Optional.empty(), Optional.of(owner));
        helper.assertTrue(placed.result() == WorkshopOrders.PlaceResult.PLACED, "Glass has a machine recipe, the placement is " + placed.result());

        Optional<WorkshopOrders.Preview> preview = WorkshopOrders.preview(level, workshop, new ItemStack(Items.GLASS), 2);
        helper.assertTrue(preview.isPresent(), "The preview names the machine's recipe");
        helper.assertTrue(preview.get().perCraft() == 1 && preview.get().crafts() == 2, "Two glass are two crafts of one, it is " + preview.get());
        List<CraftPlanning.Ingredient> sand = preview.get().ingredients();
        helper.assertTrue(sand.size() == 1 && sand.get(0).example().is(Items.SAND), "The preview lists the sand input, it is " + sand);
        helper.assertTrue(sand.get(0).needed() == 4 && sand.get(0).available() == 4,
                "Two crafts of two sand need four sand, and the chest holds them, it is " + sand);

        helper.assertTrue(CraftableCounts.results(level, Workshops.of(level).get(workshop.id()).orElseThrow()).stream()
                        .anyMatch(result -> result.is(Items.GLASS)),
                "Glass is listed as craftable");

        helper.assertTrue(RunChooser.choose(level, golem, golem.getWorkplace(level).orElseThrow()).choice().isEmpty(),
                "A golem does not start a machine run before the machines are run by golems");
        helper.succeed();
    }
}
