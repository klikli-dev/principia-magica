// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import java.util.Map;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageJob;
import com.klikli_dev.principiamagica.content.golem.spec.GolemSpec;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.GolemMaterialRegistry;

import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

/**
 * Real-path reproduction of the storage job: a golem placed with its item, given the axiom, linked with stylus clicks, left to idle,
 * and only then filled. Every variant is a separate test, so a failure names the variant. Each failure prints the golem's task, status,
 * mode, anchor and the memories the storage behaviours depend on.
 */
public class StorageRealPathGameTests {

    private static final BlockPos GOLEM_POS = new BlockPos(1, 2, 1);
    private static final BlockPos SORTED_A = new BlockPos(4, 2, 1);
    private static final BlockPos SORTED_B = new BlockPos(4, 2, 3);
    private static final BlockPos CATCH_ALL = new BlockPos(6, 2, 2);
    private static final int LOGS = 20;

    /**
     * One variant of the scenario.
     *
     * @param idleTicks      how long the golem idles after the links are made, before the logs are inserted
     * @param carryFull      whether every carry slot holds cobblestone before the storage job is given
     * @param reloadBefore   whether the golem is saved and loaded again before the links are made
     * @param reloadAfter    whether the golem is saved and loaded again after the idle time, before the logs are inserted
     * @param farDistance    the x offset of the containers from the golem: 4 is the default, larger spreads them out
     * @param enclosed       whether the catch-all sits in a pit that no golem can stand next to
     * @param noAnchor       whether the golem's anchor is removed before the job is given
     * @param blockedFor     ticks the catch-all is marked unreachable for the golem, 0 for none
     * @param coffer         whether the containers are clay coffers instead of chests
     * @param linkDimension  whether the golem's link dimension is set to the nether after the links are made
     */
    private record Variant(int idleTicks, boolean carryFull, boolean reloadBefore, boolean reloadAfter, int farDistance,
                           boolean enclosed, boolean noAnchor, int blockedFor, boolean coffer, boolean linkDimension) {

        static Variant base() {
            return new Variant(300, false, false, false, 4, false, false, 0, false, false);
        }
    }

    /**
     * The user's report: two sorted containers, one holding an oak log, a catch-all linked after the golem has been idle, then more logs go
     * into the catch-all. The logs must move to the sorted container that holds oak logs.
     */
    public static void storageRealPathUserCase(GameTestHelper helper) {
        run(helper, Variant.base());
    }

    /**
     * The logs arrive while the golem is in its idle cooldown after the links were made.
     */
    public static void storageRealPathLinksDuringCooldown(GameTestHelper helper) {
        run(helper, new Variant(5, false, false, false, 4, false, false, 0, false, false));
    }

    /**
     * The golem carries a full load of cobblestone from an earlier job and has no free carry slot.
     */
    public static void storageRealPathFullCarry(GameTestHelper helper) {
        run(helper, new Variant(300, true, false, false, 4, false, false, 0, false, false));
    }

    /**
     * The golem is saved and loaded after the links were made and after it idled.
     */
    public static void storageRealPathReloadAfterLinks(GameTestHelper helper) {
        run(helper, new Variant(300, false, false, true, 4, false, false, 0, false, false));
    }

    /**
     * The golem is saved and loaded before any link is made.
     */
    public static void storageRealPathReloadBeforeLinks(GameTestHelper helper) {
        run(helper, new Variant(300, false, true, false, 4, false, false, 0, false, false));
    }

    /**
     * The containers are 12 blocks away from the golem, and 8 blocks from each other.
     */
    public static void storageRealPathFarContainers(GameTestHelper helper) {
        run(helper, new Variant(300, false, false, false, 12, false, false, 0, false, false));
    }

    /**
     * The catch-all sits in a pit: no walkable cell next to it is in reach. The golem must show a status that says why it does not move.
     */
    public static void storageRealPathEnclosedCatchAll(GameTestHelper helper) {
        run(helper, new Variant(300, false, false, false, 4, true, false, 0, false, false));
    }

    /**
     * The golem has no anchor, which the WORK activity requires. Installing the job must give it one, or it must show why it does not work.
     */
    public static void storageRealPathNoAnchor(GameTestHelper helper) {
        run(helper, new Variant(300, false, false, false, 4, false, true, 0, false, false));
    }

    /**
     * The catch-all was marked unreachable for the golem for 600 ticks before the logs arrive.
     */
    public static void storageRealPathUnreachableMemory(GameTestHelper helper) {
        run(helper, new Variant(300, false, false, false, 4, false, false, 600, false, false));
    }

    /**
     * The containers are clay coffers.
     */
    public static void storageRealPathClayCoffers(GameTestHelper helper) {
        run(helper, new Variant(300, false, false, false, 4, false, false, 0, true, false));
    }

    /**
     * The golem's own link dimension is stale (the nether), so its links are inactive. It must show the dimension status, not idle.
     */
    public static void storageRealPathStaleLinkDimension(GameTestHelper helper) {
        run(helper, new Variant(300, false, false, false, 4, false, false, 0, false, true));
    }

    private static void run(GameTestHelper helper, Variant variant) {
        buildFloor(helper, 16, 8);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        // Out of the way: a player standing in the golem's path blocks it, which is not what these variants test
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(12, 2, 7))));

        GolemEntity[] golem = {placeGolem(helper, player)};
        if (variant.noAnchor()) {
            golem[0].setAnchor(null);
        }

        if (variant.carryFull()) {
            for (int slot = 0; slot < golem[0].carrySlotCount(); slot++) {
                golem[0].setCarriedSlot(slot, new ItemStack(Items.COBBLESTONE, 64));
            }
        }

        if (variant.reloadBefore()) {
            golem[0] = reload(helper, golem[0]);
        }

        // A job is given the way a player gives it: the golem gets the axiom of the storage job, and it starts working with it
        golem[0].installJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(StorageJob.KEY).orElseThrow(), null, player);

        int dx = variant.farDistance() - 4;
        BlockPos sortedA = SORTED_A.offset(dx, 0, 0);
        BlockPos sortedB = SORTED_B.offset(dx, 0, 0);
        BlockPos catchAll = CATCH_ALL.offset(dx, 0, 0);
        Block block = variant.coffer() ? BlockRegistry.CLAY_COFFER.get() : Blocks.CHEST;
        helper.setBlock(sortedA, block);
        helper.setBlock(sortedB, block);
        helper.setBlock(catchAll, block);
        // The user's sorted container holds one oak log, so it is the home for oak logs
        ContainerAccess.containerAt(helper.getLevel(), helper.absolutePos(sortedA)).setItem(0, new ItemStack(Items.OAK_LOG, 1));
        if (variant.enclosed()) {
            // A pit: the ring around the catch-all is three blocks high, so a golem can neither stand next to it, nor climb onto it from the
            // sorted chests beside it (their tops are one block up), nor reach over it
            for (int oy = 0; oy <= 2; oy++) {
                for (int ox = -1; ox <= 1; ox++) {
                    for (int oz = -1; oz <= 1; oz++) {
                        if (ox != 0 || oz != 0) {
                            helper.setBlock(catchAll.offset(ox, oy, oz), Blocks.STONE);
                        }
                    }
                }
            }
        }

        // Stylus clicks: a new link is Sorted, the next click makes it Catch-all
        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        ((StylusItem) stylus.getItem()).interactLivingEntity(player.getMainHandItem(), player, golem[0], InteractionHand.MAIN_HAND);
        click(helper, player, sortedA, ContainerRole.SORTED);
        click(helper, player, sortedB, ContainerRole.SORTED);
        click(helper, player, catchAll, ContainerRole.CATCH_ALL);

        if (variant.blockedFor() > 0) {
            golem[0].getBrain().setMemory(MemoryModuleTypeRegistry.UNREACHABLE_TARGETS.value(),
                    Map.of(helper.absolutePos(catchAll), helper.getLevel().getGameTime() + variant.blockedFor()));
        }

        helper.runAfterDelay(variant.idleTicks(), () -> {
            if (variant.linkDimension()) {
                golem[0].setLinkDimension(Level.NETHER);
            }

            if (variant.reloadAfter()) {
                golem[0] = reload(helper, golem[0]);
            }

            insertLogs(helper, catchAll);
            helper.succeedWhen(() -> {
                int sorted = count(helper, sortedA, Items.OAK_LOG) + count(helper, sortedB, Items.OAK_LOG);
                int catchAllCount = count(helper, catchAll, Items.OAK_LOG);
                int carried = carriedOakLogs(golem[0]);
                boolean moved = sorted == LOGS + 1 && catchAllCount == 0 && carried == 0;
                if (variant.linkDimension()) {
                    helper.assertTrue(golem[0].getStatus() == GolemStatus.OTHER_DIMENSION
                                    && catchAllCount == LOGS,
                            "A golem with inactive links must show the dimension status and keep the logs, " + describe(helper, golem[0], sorted, catchAllCount, carried));
                    return;
                }

                if (variant.enclosed()) {
                    helper.assertTrue(golem[0].getStatus() == GolemStatus.CONTAINER_UNREACHABLE && catchAllCount == LOGS,
                            "A catch-all the golem cannot reach must show the unreachable status and keep the logs, " + describe(helper, golem[0], sorted, catchAllCount, carried));
                    return;
                }

                helper.assertTrue(moved, "The oak logs should move to the sorted container, " + describe(helper, golem[0], sorted, catchAllCount, carried));
            });
        });
    }

    private static void insertLogs(GameTestHelper helper, BlockPos catchAll) {
        Container container = ContainerAccess.containerAt(helper.getLevel(), helper.absolutePos(catchAll));
        container.setItem(0, new ItemStack(Items.OAK_LOG, LOGS));
    }

    /**
     * Places a golem with the golem item on the floor, like a player.
     */
    private static GolemEntity placeGolem(GameTestHelper helper, ServerPlayer player) {
        ItemStack golemStack = new ItemStack(ItemRegistry.GOLEM.get());
        golemStack.set(DataComponentRegistry.GOLEM_SPEC.get(), GolemSpec.of(GolemMaterialRegistry.WOOD));
        player.setItemInHand(InteractionHand.MAIN_HAND, golemStack);
        BlockPos floor = helper.absolutePos(GOLEM_POS.below());
        golemStack.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(floor), Direction.UP, floor, false)));
        List<GolemEntity> placed = helper.getLevel().getEntitiesOfClass(GolemEntity.class, new AABB(helper.absolutePos(GOLEM_POS)).inflate(1));
        helper.assertTrue(placed.size() == 1, "The golem item should place one golem, placed " + placed.size());
        return placed.getFirst();
    }

    /**
     * Clicks the container with the stylus until it has the wanted role. A click cycles the role, the way a player clicks.
     */
    private static void click(GameTestHelper helper, ServerPlayer player, BlockPos pos, ContainerRole wanted) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(pos);
        for (int i = 0; i < 3; i++) {
            ItemStack stylus = player.getMainHandItem();
            stylus.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false)));
            GolemEntity golem = golemOf(helper);
            if (golem != null && golem.getWorkplace(level).orElseThrow().links().stream().anyMatch(link -> link.pos().equals(abs) && link.role() == wanted)) {
                return;
            }
        }
        helper.assertTrue(false, "The container at " + pos + " should be linked as " + wanted);
        return;
    }

    private static GolemEntity golemOf(GameTestHelper helper) {
        List<GolemEntity> golems = helper.getLevel().getEntitiesOfClass(GolemEntity.class, new AABB(helper.absolutePos(GOLEM_POS)).inflate(1));
        return golems.isEmpty() ? null : golems.getFirst();
    }

    /**
     * Saves the golem, removes it and loads it again at the same place, the way a chunk reload does.
     */
    private static GolemEntity reload(GameTestHelper helper, GolemEntity golem) {
        ServerLevel level = helper.getLevel();
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        golem.saveWithoutId(output);
        Vec3 pos = golem.position();
        golem.discard();
        GolemEntity loaded = EntityTypeRegistry.GOLEM.get().create(level, EntitySpawnReason.LOAD);
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), output.buildResult()));
        loaded.snapTo(pos.x, pos.y, pos.z, golem.getYRot(), 0.0F);
        level.addFreshEntity(loaded);
        return loaded;
    }

    private static String describe(GameTestHelper helper, GolemEntity golem, int sorted, int catchAll, int carried) {
        return "sorted logs " + sorted + " (want " + (LOGS + 1) + "), catch-all logs " + catchAll + " (want 0), carried logs " + carried
                + "; task " + golem.getTask().type() + " status " + golem.getStatus() + " mode " + golem.getMode()
                + " anchor " + golem.getAnchor().isPresent() + " activity " + golem.getBrain().getActiveNonCoreActivity().map(Object::toString).orElse("none")
                + " collect cooldown " + golem.getBrain().getMemory(MemoryModuleTypeRegistry.STORAGE_COLLECT_COOLDOWN.value()).orElse(-1)
                + " deliver cooldown " + golem.getBrain().getMemory(MemoryModuleTypeRegistry.STORAGE_DELIVER_COOLDOWN.value()).orElse(-1)
                + " pause " + golem.getBrain().getMemory(MemoryModuleTypeRegistry.STORAGE_PAUSE.value()).orElse(-1)
                + " unreachable " + golem.getBrain().getMemory(MemoryModuleTypeRegistry.UNREACHABLE_TARGETS.value()).map(Map::size).orElse(0)
                + " work target " + golem.getBrain().getMemory(MemoryModuleTypeRegistry.WORK_TARGET.value()).map(Object::toString).orElse("none")
                + " at " + golem.blockPosition() + " nav done " + golem.getNavigation().isDone()
                + " links "+ golem.getWorkplace(helper.getLevel()).map(w -> w.links().stream().map(ContainerLink::role).toList()).orElse(List.of())
                + " link dimension " + golem.linkDimension() + " links active " + golem.linksActive();
    }

    private static int carriedOakLogs(GolemEntity golem) {
        int count = 0;
        for (int slot = 0; slot < golem.carrySlotCount(); slot++) {
            ItemStack stack = golem.getCarriedSlot(slot);
            if (stack.is(Items.OAK_LOG)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static int count(GameTestHelper helper, BlockPos rel, net.minecraft.world.item.Item item) {
        Container container = ContainerAccess.containerAt(helper.getLevel(), helper.absolutePos(rel));
        int count = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (container.getItem(slot).is(item)) {
                count += container.getItem(slot).getCount();
            }
        }
        return count;
    }

    private static void buildFloor(GameTestHelper helper, int sizeX, int sizeZ) {
        for (int x = 0; x <= sizeX; x++) {
            for (int z = 0; z <= sizeZ; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }
}
