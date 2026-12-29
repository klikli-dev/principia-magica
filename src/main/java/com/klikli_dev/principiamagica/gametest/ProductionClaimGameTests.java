// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Start;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.UUID;

/**
 * The claims of the golems on a production's raw items: a claim is what a golem sets out to take, and no claim is ever more than what the storage
 * still holds for the production beyond the other claims. A claim ends without progress, and when it is dropped.
 */
public final class ProductionClaimGameTests {

    private static final BlockPos CHEST_POS = new BlockPos(2, 2, 0);
    private static final BlockPos SILO_POS = new BlockPos(8, 2, 0);

    private ProductionClaimGameTests() {
    }

    /**
     * A started chest production of two logs, and the order's id.
     */
    private static Order started(GameTestHelper helper, ProductionStartGameTests.Scene scene) {
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        // The order is open in the workshop: a production whose order is gone ends at its next resolve, see Productions#resolve
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(scene.level()).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");
        return order;
    }

    /**
     * Two golems cannot claim more logs than the production has in its storage: a golem's claim is replaced by its own next one, and the others see what
     * is left.
     */
    public static void claimNeverExceedsOutstanding(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        Order order = started(helper, scene);
        ServerLevel level = scene.level();
        ItemStack log = new ItemStack(Items.OAK_LOG);
        BlockPos container = helper.absolutePos(CHEST_POS);
        BlockPos silo = helper.absolutePos(SILO_POS);
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        helper.assertTrue(Productions.claimable(level, order.id(), log, first) == 2, "Both logs are claimable at the start");
        helper.assertTrue(Productions.claim(level, first, order.id(), log, 2, container, silo), "The first golem claims both logs");
        helper.assertTrue(!Productions.claim(level, second, order.id(), log, 1, container, silo), "No log is left for the second golem");
        helper.assertTrue(Productions.claim(level, first, order.id(), log, 1, container, silo), "The first golem's claim is replaced by one log");
        helper.assertTrue(Productions.claimable(level, order.id(), log, second) == 1, "One log is claimable for the second golem");
        helper.assertTrue(Productions.claim(level, second, order.id(), log, 1, container, silo), "The second golem claims the other log");
        helper.assertTrue(!Productions.claim(level, second, order.id(), log, 2, container, silo), "The second golem's claim can not be two logs");
        helper.assertTrue(Productions.claimOf(first).isPresent() && Productions.claimOf(second).isPresent(), "Both claims are kept");

        Productions.dropClaim(first);
        Productions.dropClaim(second);
        Workshops.of(level).removeProduction(order.id());
        helper.succeed();
    }

    /**
     * A claim holds while the golem makes progress, and expires after {@link Productions#CLAIM_TICKS} without it: the logs are claimable again.
     */
    public static void claimExpiresWithoutProgress(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        Order order = started(helper, scene);
        ServerLevel level = scene.level();
        ItemStack log = new ItemStack(Items.OAK_LOG);
        UUID golem = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        helper.assertTrue(Productions.claim(level, golem, order.id(), log, 2, helper.absolutePos(CHEST_POS), helper.absolutePos(SILO_POS)),
                "The golem claims both logs");

        helper.runAfterDelay(Productions.CLAIM_TICKS + 5, () -> {
            helper.assertTrue(Productions.claimable(level, order.id(), log, other) == 2,
                    "A claim without progress expires, and the logs are claimable again");
            Workshops.of(level).removeProduction(order.id());
            helper.succeed();
        });
    }

    /**
     * Dropping a claim (the golem arrived, or is gone) makes its logs claimable again at once.
     */
    public static void droppedClaimReleasesItsLogs(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        Order order = started(helper, scene);
        ServerLevel level = scene.level();
        ItemStack log = new ItemStack(Items.OAK_LOG);
        UUID golem = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        helper.assertTrue(Productions.claim(level, golem, order.id(), log, 2, helper.absolutePos(CHEST_POS), helper.absolutePos(SILO_POS)),
                "The golem claims both logs");
        helper.assertTrue(Productions.claimable(level, order.id(), log, other) == 0, "Nothing is claimable while the claim holds");

        Productions.dropClaim(golem);
        helper.assertTrue(Productions.claimOf(golem).isEmpty(), "The claim is gone");
        helper.assertTrue(Productions.claimable(level, order.id(), log, other) == 2, "The logs are claimable again");
        Workshops.of(level).removeProduction(order.id());
        helper.succeed();
    }

    /**
     * The server stop forgets every claim. Runs alone in its own environment: it clears the claims of every production of the level.
     */
    public static void serverStopForgetsEveryClaim(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        Order order = started(helper, scene);
        ServerLevel level = scene.level();
        ItemStack log = new ItemStack(Items.OAK_LOG);
        UUID golem = UUID.randomUUID();
        helper.assertTrue(Productions.claim(level, golem, order.id(), log, 2, helper.absolutePos(CHEST_POS), helper.absolutePos(SILO_POS)),
                "The golem claims both logs");

        Productions.forgetAll();
        helper.assertTrue(Productions.claimOf(golem).isEmpty(), "The claim is forgotten with the server");
        helper.assertTrue(Productions.claimable(level, order.id(), log, UUID.randomUUID()) == 2, "The logs are claimable after the server stops");
        Workshops.of(level).removeProduction(order.id());
        helper.succeed();
    }
}
