// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems.StorageContainer;
import com.klikli_dev.principiamagica.content.golem.job.crafting.StorageIndex;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Start;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Carry;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionLoad;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlan;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import java.util.List;
import java.util.UUID;

/**
 * The loads of the golems, and the items they carry for a production: the record keeps what each golem carries, a carried item is not in the storage
 * so it is not reserved there, and a golem saves its load with itself.
 */
public final class ProductionLoadGameTests {

    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos SECOND_GOLEM_POS = new BlockPos(2, 2, 0);

    private ProductionLoadGameTests() {
    }

    private static List<StorageContainer> containers(ServerLevel level, ProductionStartGameTests.Scene scene) {
        List<ContainerLink> links = SharedStorages.of(level).links(WorkshopBoards.liveStorage(level, scene.workshop()).orElseThrow()).orElseThrow();
        return new StorageIndex(level, Workplace.EMPTY.withLinks(links)).linked();
    }

    private static int reserved(ServerLevel level, List<StorageContainer> containers, ItemStack kind) {
        int sum = 0;
        for (StorageContainer container : containers) {
            sum += Productions.reservedAt(level, container, kind);
        }
        return sum;
    }

    /**
     * A started chest production of two logs: when a golem carries one of them, one is reserved in the storage and both are still in it, and the
     * production still has what it needs in the storage.
     */
    public static void carriedItemsAreNotReserved(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ServerLevel level = scene.level();
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");
        List<StorageContainer> containers = containers(level, scene);
        ItemStack log = new ItemStack(Items.OAK_LOG);
        helper.assertTrue(reserved(level, containers, log) == 2, "Two logs are reserved at the start, got " + reserved(level, containers, log));

        helper.assertTrue(Productions.setCarry(level, order.id(), scene.golem().getUUID(), log, 1), "The golem carries one log");
        helper.assertTrue(reserved(level, containers, log) == 1, "A carried log is not reserved in the storage, got " + reserved(level, containers, log));
        helper.assertTrue(Productions.missingOf(level, Productions.of(level, order.id()).orElseThrow()).isEmpty(),
                "The storage holds what the production still needs");
        Workshops.of(level).removeProduction(order.id());
        helper.succeed();
    }

    /**
     * The record never holds more than its plan takes: two golems cannot carry three logs of two, a golem's entry is replaced rather than added to, and
     * a count of zero clears it.
     */
    public static void carryStaysWithinThePlan(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ServerLevel level = scene.level();
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");
        ItemStack log = new ItemStack(Items.OAK_LOG);
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        helper.assertTrue(!Productions.setCarry(level, order.id(), first, log, 3), "Three logs are more than the plan takes");
        helper.assertTrue(Productions.setCarry(level, order.id(), first, log, 2), "Two logs fit the plan");
        helper.assertTrue(!Productions.setCarry(level, order.id(), second, log, 1), "No log is left for a second golem");
        helper.assertTrue(Productions.setCarry(level, order.id(), first, log, 1), "The first golem's entry is replaced");
        helper.assertTrue(Productions.setCarry(level, order.id(), second, log, 1), "The second golem fits once the first holds one");
        helper.assertTrue(Productions.of(level, order.id()).orElseThrow().carriedOf(log) == 2, "Both carry one log");

        helper.assertTrue(Productions.setCarry(level, order.id(), first, log, 0), "Zero clears the entry");
        helper.assertTrue(Productions.setCarry(level, order.id(), second, log, 0), "Zero clears the other entry");
        helper.assertTrue(Productions.of(level, order.id()).orElseThrow().carried().isEmpty(), "Nothing is carried any more");
        Workshops.of(level).removeProduction(order.id());
        helper.succeed();
    }

    /**
     * A golem's load is saved with the golem and comes back on load, as its pouch does.
     */
    public static void loadSavesWithTheGolem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(), CraftingGameTests.torchTablet(helper));
        ProductionLoad load = new ProductionLoad(UUID.randomUUID(), new ItemStack(Items.OAK_LOG), 2);
        golem.setLoad(load);

        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        golem.saveWithoutId(output);
        GolemEntity loaded = helper.spawn(EntityTypeRegistry.GOLEM.get(), SECOND_GOLEM_POS);
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), output.buildResult()));

        ProductionLoad back = loaded.getLoad();
        helper.assertTrue(back != null && back.order().equals(load.order()) && back.count() == load.count()
                && ItemStack.isSameItemSameComponents(back.item(), load.item()), "The load comes back with the golem, saved " + load + ", got " + back);
        loaded.discard();
        golem.discard();
        helper.succeed();
    }

    /**
     * The record saves what each golem carries; a save from before it loads with nothing carried.
     */
    public static void carriedItemsSaveAndOldSaveLoads(GameTestHelper helper) {
        UUID order = UUID.randomUUID();
        UUID golem = UUID.randomUUID();
        ProductionPlan plan = ProductionRecordGameTests.planksPlan();
        Production production = new Production(order, UUID.randomUUID(), UUID.randomUUID(), plan, Production.Stage.COLLECTING, List.of(),
                List.of()).withCarried(List.of(new Carry(golem, new ItemStack(Items.OAK_LOG), 1)));

        Tag saved = Production.CODEC.encodeStart(NbtOps.INSTANCE, production).getOrThrow();
        Production back = Production.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        helper.assertTrue(back.carried().size() == 1 && back.carried().get(0).golem().equals(golem) && back.carried().get(0).count() == 1
                && ItemStack.isSameItemSameComponents(back.carried().get(0).item(), new ItemStack(Items.OAK_LOG)),
                "The carried items come back, got " + back.carried());

        CompoundTag old = (CompoundTag) Production.CODEC.encodeStart(NbtOps.INSTANCE,
                new Production(order, production.workshop(), production.storage(), plan, Production.Stage.COLLECTING, List.of(), List.of())).getOrThrow();
        old.remove("carried");
        Production loaded = Production.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow();
        helper.assertTrue(loaded.carried().isEmpty(), "A save without carried items loads with none");
        helper.succeed();
    }
}
