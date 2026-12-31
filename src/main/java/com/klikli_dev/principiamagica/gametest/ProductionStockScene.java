// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.StockOrder;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * A scene of stock targets made in steps, with its ledger. The workshop makes planks from logs, sticks from planks and chests from planks, so every
 * item has a worth in eighths of a plank pair that no craft changes: a log is 8, a plank 2, a stick 1 and a chest 16. The worth of everything in
 * the scene is the same on every tick, whoever crafts, see {@link #check}. The record of a running production is checked with it, see
 * {@link ProductionLedger#checkRecord}.
 */
final class ProductionStockScene {

    static final BlockPos LOG_CHEST = new BlockPos(2, 2, 0);
    static final BlockPos FIRST_TARGET = new BlockPos(2, 2, 2);
    static final BlockPos SECOND_TARGET = new BlockPos(2, 2, 4);
    static final BlockPos ARCHIVE = new BlockPos(8, 2, 0);
    static final BlockPos SECOND_ARCHIVE = new BlockPos(4, 2, 6);
    static final BlockPos MAT = new BlockPos(8, 2, 2);
    private static final BlockPos BOARD = new BlockPos(4, 2, 0);
    private static final BlockPos GOLEM = new BlockPos(0, 2, 0);
    private static final BlockPos SECOND_GOLEM = new BlockPos(0, 2, 4);

    private static final Map<Item, Integer> WORTH = Map.of(Items.OAK_LOG, 8, Items.OAK_PLANKS, 2, Items.STICK, 1, Items.CHEST, 16);

    /**
     * A sorted chest that keeps an amount of an item.
     */
    record Keep(BlockPos pos, Item item, int amount) {
    }

    final GameTestHelper helper;
    final ServerLevel level;
    final List<GolemEntity> golems = new ArrayList<>();
    final ServerPlayer player;
    final UUID workshop;
    private final List<Keep> keeps;
    private final List<BlockPos> archives = new ArrayList<>();
    /**
     * The stock orders seen so far, with the container of each, in the order they started.
     */
    final Map<UUID, BlockPos> started = new LinkedHashMap<>();
    /**
     * The worth of everything in the scene. A scene that adds or takes items by hand changes it.
     */
    private int worth;

    /**
     * Builds the scene: the log chest with the logs and planks, a sorted chest with a seal for each target, a golem that makes sticks, a shelf with
     * the planks and chest tablets, and an archive and a mat. The feature and its crafting are on.
     */
    ProductionStockScene(GameTestHelper helper, int logs, int planks, Keep... keeps) {
        this.helper = helper;
        this.level = helper.getLevel();
        this.keeps = List.of(keeps);
        StorageGameTests.buildFloor(helper);

        List<ItemStack> raw = new ArrayList<>();
        if (logs > 0) {
            raw.add(new ItemStack(Items.OAK_LOG, logs));
        }
        if (planks > 0) {
            raw.add(new ItemStack(Items.OAK_PLANKS, planks));
        }
        StorageGameTests.chest(helper, LOG_CHEST, raw.toArray(ItemStack[]::new));
        List<ContainerLink> links = new ArrayList<>();
        links.add(CraftingGameTests.link(helper, LOG_CHEST, ContainerRole.BOTH));
        for (Keep keep : keeps) {
            StorageGameTests.chest(helper, keep.pos());
            SealGameTests.seal(helper, keep.pos().east(), Direction.EAST, CraftingGameTests.stock(new Item[]{keep.item()}, keep.amount()));
            links.add(CraftingGameTests.link(helper, keep.pos(), ContainerRole.BOTH));
        }

        this.golems.add(CraftingGameTests.craftingGolem(helper, GOLEM, links, stickTablet(helper)));
        this.player = WorkshopLinkGameTests.owner(helper, this.golems.getFirst());
        WorkshopRecipeGameTests.workshopWithShelf(helper, this.golems.getFirst(), this.player);
        WorkshopRecipeGameTests.shelf(helper).addTablet(CraftingGameTests.tablet(helper, Items.OAK_LOG, null, null, null, null, null, null, null, null));
        WorkshopRecipeGameTests.shelf(helper).addTablet(ProductionStartGameTests.chestTablet(helper));
        this.workshop = WorkshopBoards.at(this.level, helper.absolutePos(BOARD)).orElseThrow().id();
        Workshops.of(this.level).update(this.workshop, current -> {
            Workshop updated = current;
            for (Keep keep : keeps) {
                updated = updated.withStockTarget(new ItemStack(keep.item()), keep.amount());
            }
            return updated;
        });
        Productions.enableFor(this.workshop);
        Productions.enableCraftingFor(this.workshop);
        this.linkArchive(ARCHIVE);
        helper.setBlock(MAT, BlockRegistry.WORK_MAT.get());
        this.link(MAT);
        this.worth = this.count();
    }

    static ItemStack stickTablet(GameTestHelper helper) {
        return CraftingGameTests.tablet(helper, Items.OAK_PLANKS, null, null, Items.OAK_PLANKS, null, null, null, null, null);
    }

    void addGolem() {
        List<ContainerLink> links = new ArrayList<>(this.golems.getFirst().getWorkplace(this.level).orElseThrow().links());
        GolemEntity golem = CraftingGameTests.craftingGolem(this.helper, SECOND_GOLEM, links, stickTablet(this.helper));
        golem.setOwnerUUID(this.player.getUUID());
        this.helper.assertTrue(WorkshopLinkGameTests.connectForTest(this.player, this.level, this.helper.absolutePos(BOARD), golem)
                == WorkshopBoards.ConnectResult.CONNECTED, "The second golem connects");
        this.golems.add(golem);
    }

    void linkArchive(BlockPos pos) {
        WorkshopBuiltPartsGameTests.placeArchiveWall(this.helper, pos);
        this.link(pos);
        this.archives.add(this.helper.absolutePos(pos.above()));
        this.archives.add(this.helper.absolutePos(pos.east()));
        this.archives.add(this.helper.absolutePos(pos.above().east()));
    }

    void link(BlockPos pos) {
        this.helper.assertTrue(WorkshopBoards.togglePart(this.player, this.level, this.helper.absolutePos(BOARD), this.helper.absolutePos(pos),
                this.golems.getFirst()) == WorkshopBoards.PartResult.LINKED, "The part at " + pos + " links");
    }

    Workshop workshop() {
        return Workshops.of(this.level).get(this.workshop).orElseThrow();
    }

    Optional<StockOrder> stock() {
        return this.workshop().stock();
    }

    /**
     * @return the production of the stock order, if the workshop has one
     */
    Optional<Production> production() {
        return this.stock().flatMap(stock -> Productions.of(this.level, stock.order().id()));
    }

    Container container(BlockPos rel) {
        return (Container) this.level.getBlockEntity(this.helper.absolutePos(rel));
    }

    int in(BlockPos rel, Item item) {
        return CraftingGameTests.countIn(this.helper, rel, item);
    }

    /**
     * Puts items into the log chest by hand: the ledger takes them in.
     */
    void addToLogChest(Item item, int count) {
        Container chest = this.container(LOG_CHEST);
        int slot = 0;
        while (!chest.getItem(slot).isEmpty()) {
            slot++;
        }
        chest.setItem(slot, new ItemStack(item, count));
        this.worth += WORTH.get(item) * count;
    }

    private int count() {
        int total = 0;
        for (Map.Entry<Item, Integer> entry : WORTH.entrySet()) {
            total += entry.getValue() * ProductionLedger.worldCount(this.helper, this.golems, List.of(this.player), this.workshop, entry.getKey(),
                    this.archives);
        }
        return total;
    }

    /**
     * The ledger of the tick: nothing is made or lost, the record of a running production holds, a target is never over its amount by a craft or
     * more, and the workshop has one stock production at most.
     */
    void check() {
        int now = this.count();
        this.helper.assertTrue(now == this.worth, "The ledger balances: worth " + now + " now, " + this.worth + " expected, production "
                + this.production() + ", golems " + this.golems.stream().map(golem -> golem.getPouch().stacks().toString()).toList());
        for (Keep keep : this.keeps) {
            int held = this.in(keep.pos(), keep.item());
            int craft = keep.item() == Items.STICK ? 4 : 1;
            this.helper.assertTrue(held < keep.amount() + craft, "The target of " + keep.item() + " is not overfilled: " + held + " of "
                    + keep.amount());
        }
        if (Workshops.of(this.level).get(this.workshop).isEmpty()) {
            return;
        }
        long productions = Workshops.of(this.level).productions().stream().filter(found -> found.workshop().equals(this.workshop)).count();
        this.stock().ifPresent(stock -> {
            this.started.putIfAbsent(stock.order().id(), stock.order().target().orElse(BlockPos.ZERO));
            this.helper.assertTrue(this.production().isPresent(), "A stock order never stays without its production");
        });
        long orders = this.workshop().orders().size();
        this.helper.assertTrue(productions <= orders + 1, "There is one hidden stock production at most: " + productions);
        this.production().ifPresent(production -> ProductionLedger.checkRecord(this.level, this.workshop, production, this.golems,
                this.helper::assertTrue));
    }

    /**
     * Checks the ledger on every tick before the given one.
     */
    void checkUntil(int end) {
        for (int tick = 1; tick < end; tick++) {
            this.helper.runAfterDelay(tick, this::check);
        }
    }

    /**
     * Ends the scene: the workshop is dissolved, since the saved data is shared with the other scenes.
     */
    void finish() {
        WorkshopBoards.dissolve(this.level, this.workshop);
        this.helper.succeed();
    }
}
