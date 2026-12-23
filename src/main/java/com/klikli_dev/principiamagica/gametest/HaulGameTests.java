// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageCarry;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageJob;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageRank;
import com.klikli_dev.principiamagica.content.golem.spec.GolemSpec;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.GolemMaterialRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Walking and hauling over distances the storage job has to cover: 32 blocks on open floor, around a wall with a gap, and to sorted
 * containers in the bottom, middle and top row of a three-high wall of chests with only its front free.
 * <p>
 * The structure {@code haul_test} is 40 by 8 by 16 blocks. The floor is stone at y 1, the golem stands at y 2.
 * Every measurement is logged with the prefix {@code HAUL} so the numbers can be read from the test log.
 */
public class HaulGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final BlockPos GOLEM_POS = new BlockPos(2, 2, 8);
    private static final BlockPos INTAKE = new BlockPos(4, 2, 8);
    private static final BlockPos VASE = new BlockPos(2, 2, 8);
    /** The sorted container is 32 blocks east of the intake. */
    private static final int SORTED_X = 36;
    private static final int LOGS = 20;
    private static final int SETTLE_TICKS = 300;
    private static final int SIZE_X = 40;
    private static final int SIZE_Z = 16;

    /**
     * How the containers are laid out.
     */
    private enum Layout {
        OPEN,
        WALL_WITH_GAP,
        CHEST_WALL
    }

    /**
     * Walks the golem 32 blocks in a straight line on open floor, with the given speed of the walk target, and logs the ticks it takes.
     */
    public static void walkThirtyTwoBlocksAtWorkSpeed(GameTestHelper helper) {
        walkThirtyTwoBlocks(helper, 0.6F);
    }

    /**
     * The same walk at the golem's full speed, for comparison with the work speed.
     */
    public static void walkThirtyTwoBlocksAtFullSpeed(GameTestHelper helper) {
        walkThirtyTwoBlocks(helper, 1.0F);
    }

    /**
     * The same walk at speed 0.8, between the work speed and the full speed.
     */
    public static void walkThirtyTwoBlocksAtMidSpeed(GameTestHelper helper) {
        walkThirtyTwoBlocks(helper, 0.8F);
    }

    /**
     * One item trip of 32 blocks from the intake to the sorted container on open floor, then a second trip back to the intake and on to the
     * sorted container again. The round trip is the second delivery.
     */
    public static void haulThirtyTwoBlocksOpen(GameTestHelper helper) {
        haul(helper, Layout.OPEN, SORTED_X, 2, "open");
    }

    /**
     * The same haul around a wall that has a gap at z 12, four blocks to one side of the straight line.
     */
    public static void haulThirtyTwoBlocksAroundWall(GameTestHelper helper) {
        haul(helper, Layout.WALL_WITH_GAP, SORTED_X, 2, "wall_with_gap");
    }

    /**
     * The sorted container is the bottom chest of a three-high wall of chests. Only its front cell is free.
     */
    public static void haulToBottomRowOfChestWall(GameTestHelper helper) {
        haul(helper, Layout.CHEST_WALL, SORTED_X, 2, "chest_wall_bottom");
    }

    /**
     * The sorted container is the middle chest of the wall. The golem reaches it from the floor in front of the wall.
     */
    public static void haulToMiddleRowOfChestWall(GameTestHelper helper) {
        haul(helper, Layout.CHEST_WALL, SORTED_X, 3, "chest_wall_middle");
    }

    /**
     * The sorted container is the top chest of the wall, two blocks above the floor the golem stands on.
     */
    public static void haulToTopRowOfChestWall(GameTestHelper helper) {
        haul(helper, Layout.CHEST_WALL, SORTED_X, 4, "chest_wall_top");
    }

    /**
     * The golem of a save stood with its north face on the rim of a lotus vase, and the vase lay on the shortest path to its intake.
     * The planned path must not step onto the rim: it has to go around the vase.
     */
    public static void pathAroundLotusVaseRim(GameTestHelper helper) {
        buildFloor(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        GolemEntity golem = placeGolem(helper, player);
        // The rim of the vase reaches z 8.9375 at most. A golem 0.7 wide at z 9.2875 has its north face at z 8.9375, on the rim.
        golem.setPos(helper.absoluteVec(new Vec3(2.5, 2, 9.2875)));
        helper.setBlock(VASE, BlockRegistry.LOTUS_VASE.get());

        BlockPos vase = helper.absolutePos(VASE);
        BlockPos stand = helper.absolutePos(new BlockPos(2, 2, 5));
        helper.runAfterDelay(20, () -> {
            Path path = golem.getNavigation().createPath(stand, 0);
            String state = path == null ? "no path" : path.getNodeCount() + " nodes, reaches " + path.canReach() + ", on ground " + golem.onGround();
            LOGGER.info("HAUL path around vase: {}", state);
            helper.assertTrue(path != null && path.canReach(), "The golem should find a path to the intake past the vase, " + state);
            for (int i = 0; i < path.getNodeCount(); i++) {
                Node node = path.getNode(i);
                helper.assertTrue(node.x != vase.getX() || node.y != vase.getY() || node.z != vase.getZ(),
                        "The path should not step onto the rim of the vase at " + vase + ", " + state);
            }
            helper.succeed();
        });
    }

    private static final BlockPos WALLED_INTAKE = new BlockPos(6, 2, 8);
    private static final BlockPos WALLED_SORTED = new BlockPos(10, 2, 4);

    /**
     * An intake holding logs that the golem cannot reach. The walls around it leave no cell beside the chest to stand on, so the walk falls
     * back to the chest, the golem gives up, and the status has to say that the intake is unreachable. Opening the walls makes it reachable,
     * and the status clears once the golem tries again.
     */
    public static void reportsUnreachableIntakeThatHoldsItems(GameTestHelper helper) {
        GolemEntity golem = walledIntakeSetup(helper, LOGS);
        helper.runAfterDelay(200, () -> {
            helper.assertTrue(golem.getStatus() == GolemStatus.CONTAINER_UNREACHABLE,
                    "The golem should report the unreachable intake, it reports " + describe(helper, golem));
            setIntakeWalls(helper, Blocks.AIR.defaultBlockState());
        });
        helper.runAfterDelay(800, () -> helper.assertTrue(golem.getStatus() != GolemStatus.CONTAINER_UNREACHABLE,
                "The status should clear once the intake is reachable again, it reports " + describe(helper, golem)));
        helper.succeedWhen(() -> helper.assertTrue(count(helper, WALLED_SORTED) == LOGS + 1,
                "The golem should carry the logs to the sorted container once the intake is reachable"));
    }

    /**
     * The same unreachable intake, but empty. Nothing is waiting there, so the golem must not report a problem.
     */
    public static void emptyUnreachableIntakeIsNotReported(GameTestHelper helper) {
        GolemEntity golem = walledIntakeSetup(helper, 0);
        helper.runAfterDelay(300, () -> {
            helper.assertTrue(golem.getStatus() != GolemStatus.CONTAINER_UNREACHABLE,
                    "An empty intake should not be reported as unreachable, it reports " + describe(helper, golem));
            helper.succeed();
        });
    }

    /**
     * A chest with a lotus vase on its north side, the side nearest the golem. The golem must stand on another side, not on the vase.
     */
    public static void standsBesideContainerOnFreeSide(GameTestHelper helper) {
        standsBesideContainerNotOnBlocker(helper, BlockRegistry.LOTUS_VASE.get().defaultBlockState(), "the vase");
    }

    /**
     * The same with a vanilla ladder on the north side. A ladder is a plate as tall as a block, and vanilla leaves it pathable, so only the
     * step-height rule keeps the golem off it.
     */
    public static void standsBesideContainerNotOnLadder(GameTestHelper helper) {
        standsBesideContainerNotOnBlocker(helper, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH), "the ladder");
    }

    private static void standsBesideContainerNotOnBlocker(GameTestHelper helper, BlockState blocker, String name) {
        buildFloor(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        GolemEntity golem = placeGolem(helper, player);
        BlockPos chest = new BlockPos(6, 2, 8);
        helper.setBlock(chest, Blocks.CHEST);
        helper.setBlock(new BlockPos(6, 2, 7), blocker);
        golem.setPos(helper.absoluteVec(new Vec3(6.5, 2, 5.5)));

        BlockPos stand = ContainerAccess.standBeside(helper.getLevel(), golem, helper.absolutePos(chest));
        BlockPos blocked = helper.absolutePos(new BlockPos(6, 2, 7));
        helper.assertTrue(!stand.equals(blocked) && !stand.equals(helper.absolutePos(chest)),
                "The golem should stand on a free side of the chest, not on " + name + ", it picked " + stand);
        helper.succeed();
    }

    private static GolemEntity walledIntakeSetup(GameTestHelper helper, int logs) {
        buildFloor(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(20, 2, 15))));
        GolemEntity golem = placeGolem(helper, player);
        golem.installJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(StorageJob.KEY).orElseThrow(), null, player);
        helper.setBlock(WALLED_INTAKE, Blocks.CHEST);
        helper.setBlock(WALLED_SORTED, Blocks.CHEST);

        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        ((StylusItem) stylus.getItem()).interactLivingEntity(player.getMainHandItem(), player, golem, InteractionHand.MAIN_HAND);
        click(helper, player, WALLED_INTAKE, ContainerRole.INTAKE);
        click(helper, player, WALLED_SORTED, ContainerRole.SORTED);

        if (logs > 0) {
            // The sorted chest holds a log, so the logs in the intake have a destination and the golem tries to move them.
            ContainerAccess.containerAt(helper.getLevel(), helper.absolutePos(WALLED_SORTED)).setItem(0, new ItemStack(Items.OAK_LOG, 1));
            ContainerAccess.containerAt(helper.getLevel(), helper.absolutePos(WALLED_INTAKE)).setItem(0, new ItemStack(Items.OAK_LOG, logs));
        }

        setIntakeWalls(helper, Blocks.STONE.defaultBlockState());
        return golem;
    }

    /**
     * Sets the two-high ring of cells around the intake chest, except the chest itself.
     */
    private static void setIntakeWalls(GameTestHelper helper, BlockState walls) {
        for (int x = 5; x <= 7; x++) {
            for (int y = 2; y <= 3; y++) {
                for (int z = 7; z <= 9; z++) {
                    if (x == WALLED_INTAKE.getX() && y == WALLED_INTAKE.getY() && z == WALLED_INTAKE.getZ()) {
                        continue;
                    }

                    helper.setBlock(new BlockPos(x, y, z), walls);
                }
            }
        }
    }

    private record Lane(String name, BlockState block, BlockState above, BlockState ground, boolean passable) {
    }

    /**
     * Twelve sealed corridors, each with one low block in its middle cell, on the path a golem takes from one end to the other. The path
     * must cross the middle of every block a job walks over. For the lotus vase it must not stand in the vase's cell; jumping over its rim is
     * allowed, like a chest.
     */
    public static void pathThroughLowBlocks(GameTestHelper helper) {
        buildFloor(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        GolemEntity golem = placeGolem(helper, player);
        Lane[] lanes = lanes();
        for (int i = 0; i < lanes.length; i++) {
            buildLane(helper, 6 + 12 * (i % 3), 2 + 4 * (i / 3), lanes[i]);
        }

        helper.runAfterDelay(20, () -> {
            Set<String> failed = new HashSet<>();
            for (int i = 0; i < lanes.length; i++) {
                Lane lane = lanes[i];
                int x = 6 + 12 * (i % 3);
                int z = 2 + 4 * (i / 3);
                golem.setPos(helper.absoluteVec(new Vec3(x - 3 + 0.5, 2, z + 0.5)));
                Path path = golem.getNavigation().createPath(helper.absolutePos(new BlockPos(x + 3, 2, z)), 0);
                BlockPos middle = helper.absolutePos(new BlockPos(x, 2, z));
                boolean reaches = path != null && path.canReach();
                boolean crosses = false;
                boolean standsInMiddle = false;
                for (int n = 0; path != null && n < path.getNodeCount(); n++) {
                    Node node = path.getNode(n);
                    if (node.x == middle.getX() && node.z == middle.getZ()) {
                        crosses = true;
                        standsInMiddle |= node.y == middle.getY();
                    }
                }

                // A walkable block is crossed. A block mobs cannot stand in may still be jumped over, so for it only the feet cell matters.
                boolean passes = reaches && (lane.passable() ? crosses : !standsInMiddle);
                if (!passes) {
                    failed.add(lane.name() + " (expected passable " + lane.passable() + ", reaches " + reaches + ", crosses " + crosses
                            + ", stands in " + standsInMiddle + ")");
                }
            }

            helper.assertTrue(failed.isEmpty(), "Wrong paths through " + failed);
            helper.succeed();
        });
    }

    private static Lane[] lanes() {
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        return new Lane[]{
                new Lane("bottom slab", Blocks.OAK_SLAB.defaultBlockState(), null, stone, true),
                new Lane("stairs", Blocks.OAK_STAIRS.defaultBlockState(), null, stone, true),
                new Lane("carpet", Blocks.WHITE_CARPET.defaultBlockState(), null, stone, true),
                new Lane("snow layer 1", Blocks.SNOW.defaultBlockState(), null, stone, true),
                new Lane("snow layer 3", Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 3), null, stone, true),
                new Lane("farmland", air, null, Blocks.FARMLAND.defaultBlockState(), true),
                new Lane("dirt path", air, null, Blocks.DIRT_PATH.defaultBlockState(), true),
                new Lane("wheat", Blocks.WHEAT.defaultBlockState(), null, Blocks.FARMLAND.defaultBlockState(), true),
                new Lane("short grass", Blocks.SHORT_GRASS.defaultBlockState(), null, Blocks.GRASS_BLOCK.defaultBlockState(), true),
                new Lane("open door", Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.OPEN, true),
                        Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.OPEN, true).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), stone, true),
                new Lane("open fence gate", Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.OPEN, true), null, stone, true),
                new Lane("lotus vase", BlockRegistry.LOTUS_VASE.get().defaultBlockState(), null, stone, false),
        };
    }

    private static void buildLane(GameTestHelper helper, int x, int z, Lane lane) {
        BlockState stone = Blocks.STONE.defaultBlockState();
        for (int dx = -4; dx <= 4; dx++) {
            for (int y = 2; y <= 3; y++) {
                helper.setBlock(new BlockPos(x + dx, y, z - 1), stone);
                helper.setBlock(new BlockPos(x + dx, y, z + 1), stone);
            }
        }
        for (int y = 2; y <= 3; y++) {
            helper.setBlock(new BlockPos(x - 4, y, z), stone);
            helper.setBlock(new BlockPos(x + 4, y, z), stone);
        }
        helper.setBlock(new BlockPos(x, 1, z), lane.ground());
        helper.setBlock(new BlockPos(x, 2, z), lane.block());
        if (lane.above() != null) {
            helper.setBlock(new BlockPos(x, 3, z), lane.above());
        }
    }

    private static void walkThirtyTwoBlocks(GameTestHelper helper, float speed) {
        buildFloor(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(20, 2, 15))));
        GolemEntity golem = placeGolem(helper, player);

        Vec3 target = Vec3.atCenterOf(helper.absolutePos(new BlockPos(34, 2, 8)));
        // A golem spawns in the air and only walks once it is on the ground, so the walk starts after it has landed.
        // Navigation at the same speed the work behaviours use: the speed multiplies the golem's movement speed attribute.
        long[] start = {-1};
        long[] arrival = {-1};
        helper.runAfterDelay(20, () -> {
            boolean started = golem.getNavigation().moveTo(target.x, target.y, target.z, speed);
            LOGGER.info("HAUL walk started {} on ground {} at {}", started, golem.onGround(), golem.position());
            start[0] = level.getGameTime();
        });
        helper.succeedWhen(() -> {
            if (start[0] < 0) {
                helper.assertTrue(false, "waiting for the golem to land");
            }

            // The golem stops within its reach of the end cell, which is up to two blocks from the centre of the target block
            if (arrival[0] < 0 && golem.position().multiply(1, 0, 1).distanceTo(target.multiply(1, 0, 1)) < 2.0) {
                arrival[0] = level.getGameTime() - start[0];
                LOGGER.info("HAUL walk 32 blocks at speed {} took {} ticks ({} blocks per tick)", speed, arrival[0], 32.0 / arrival[0]);
            }

            helper.assertTrue(arrival[0] >= 0, "The golem should reach the target 32 blocks away, it is at " + golem.position() + " status " + golem.getStatus());
        });
    }

    private static void haul(GameTestHelper helper, Layout layout, int sortedX, int sortedY, String name) {
        buildFloor(helper);
        buildLayout(helper, layout);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(20, 2, 15))));

        BlockPos sorted = new BlockPos(sortedX, sortedY, 8);
        helper.setBlock(sorted, Blocks.CHEST);
        ContainerAccess.containerAt(level, helper.absolutePos(sorted)).setItem(0, new ItemStack(Items.OAK_LOG, 1));
        helper.setBlock(INTAKE, Blocks.CHEST);

        GolemEntity golem = placeGolem(helper, player);
        golem.installJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(StorageJob.KEY).orElseThrow(), null, player);

        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        ((StylusItem) stylus.getItem()).interactLivingEntity(player.getMainHandItem(), player, golem, InteractionHand.MAIN_HAND);
        click(helper, player, INTAKE, ContainerRole.INTAKE);
        click(helper, player, sorted, ContainerRole.SORTED);

        long[] marks = {-1, -1};
        // The golem settles for a while after the links are made, as in the real-path tests, before the logs arrive
        helper.runAfterDelay(SETTLE_TICKS, () -> insertLogs(helper, INTAKE));
        long[] firstStartHolder = {-1};
        helper.runAfterDelay(SETTLE_TICKS, () -> firstStartHolder[0] = level.getGameTime());
        helper.succeedWhen(() -> {
            if (firstStartHolder[0] < 0) {
                helper.assertTrue(false, name + ": waiting for the logs");
            }

            long firstStart = firstStartHolder[0];
            int delivered = count(helper, sorted);
            if (marks[0] < 0) {
                helper.assertTrue(delivered == LOGS + 1, name + ": the first 20 logs should reach the sorted container, it holds " + delivered
                        + ", intake holds " + count(helper, INTAKE) + ", " + describe(helper, golem));
                marks[0] = level.getGameTime() - firstStart;
                LOGGER.info("HAUL {} first delivery {} ticks", name, marks[0]);
                insertLogs(helper, INTAKE);
                marks[1] = level.getGameTime();
            }

            helper.assertTrue(delivered == 2 * LOGS + 1, name + ": the second 20 logs should reach the sorted container, it holds " + delivered
                    + ", " + describe(helper, golem));
            LOGGER.info("HAUL {} second delivery (round trip) {} ticks", name, level.getGameTime() - marks[1]);
        });
    }

    /**
     * Builds the wall or the wall of chests. The open layout builds nothing.
     */
    private static void buildLayout(GameTestHelper helper, Layout layout) {
        if (layout == Layout.WALL_WITH_GAP) {
            for (int z = 0; z < SIZE_Z; z++) {
                if (z == 12) {
                    continue;
                }

                for (int y = 2; y <= 4; y++) {
                    helper.setBlock(new BlockPos(20, y, z), Blocks.STONE);
                }
            }
        }

        if (layout == Layout.CHEST_WALL) {
            // Chests on x 36, z 4 to 12, three high. Stone at the back and at the sides, so the front cell at x 35 is the only free one.
            for (int y = 2; y <= 4; y++) {
                for (int z = 3; z <= 13; z++) {
                    helper.setBlock(new BlockPos(37, y, z), Blocks.STONE);
                }

                helper.setBlock(new BlockPos(SORTED_X, y, 3), Blocks.STONE);
                helper.setBlock(new BlockPos(SORTED_X, y, 13), Blocks.STONE);
                for (int z = 4; z <= 12; z++) {
                    helper.setBlock(new BlockPos(SORTED_X, y, z), Blocks.CHEST);
                }
            }
        }
    }

    private static void buildFloor(GameTestHelper helper) {
        for (int x = 0; x < SIZE_X; x++) {
            for (int z = 0; z < SIZE_Z; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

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
     * Clicks the container with the stylus until it has the wanted role, the way a player clicks.
     */
    private static void click(GameTestHelper helper, ServerPlayer player, BlockPos pos, ContainerRole wanted) {
        BlockPos abs = helper.absolutePos(pos);
        for (int i = 0; i < 3; i++) {
            ItemStack stylus = player.getMainHandItem();
            stylus.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false)));
            GolemEntity golem = golemOf(helper);
            if (golem != null && golem.getWorkplace(helper.getLevel()).orElseThrow().links().stream().anyMatch(link -> link.pos().equals(abs) && link.role() == wanted)) {
                return;
            }
        }

        helper.assertTrue(false, "The container at " + pos + " should be linked as " + wanted);
    }

    private static GolemEntity golemOf(GameTestHelper helper) {
        List<GolemEntity> golems = helper.getLevel().getEntitiesOfClass(GolemEntity.class, new AABB(helper.absolutePos(GOLEM_POS)).inflate(1));
        return golems.isEmpty() ? null : golems.getFirst();
    }

    private static void insertLogs(GameTestHelper helper, BlockPos rel) {
        Container container = ContainerAccess.containerAt(helper.getLevel(), helper.absolutePos(rel));
        container.setItem(0, new ItemStack(Items.OAK_LOG, LOGS));
    }

    private static int count(GameTestHelper helper, BlockPos rel) {
        Container container = ContainerAccess.containerAt(helper.getLevel(), helper.absolutePos(rel));
        int count = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (container.getItem(slot).is(Items.OAK_LOG)) {
                count += container.getItem(slot).getCount();
            }
        }

        return count;
    }

    private static String describe(GameTestHelper helper, GolemEntity golem) {
        return "golem at " + golem.blockPosition() + " on ground " + golem.onGround() + " task " + golem.getTask().type() + " status " + golem.getStatus()
                + " mode " + golem.getMode() + " anchor " + golem.getAnchor().isPresent()
                + " activity " + golem.getBrain().getActiveNonCoreActivity().map(Object::toString).orElse("none")
                + " intake cooldown " + golem.getBrain().getMemory(MemoryModuleTypeRegistry.STORAGE_INTAKE_COOLDOWN.value()).orElse(-1)
                + " collect cooldown " + golem.getBrain().getMemory(MemoryModuleTypeRegistry.STORAGE_COLLECT_COOLDOWN.value()).orElse(-1)
                + " deliver cooldown " + golem.getBrain().getMemory(MemoryModuleTypeRegistry.STORAGE_DELIVER_COOLDOWN.value()).orElse(-1)
                + " pause " + golem.getBrain().getMemory(MemoryModuleTypeRegistry.STORAGE_PAUSE.value()).orElse(-1)
                + " unreachable " + golem.getBrain().getMemory(MemoryModuleTypeRegistry.UNREACHABLE_TARGETS.value()).map(Set::size).orElse(0)
                + " links " + golem.getWorkplace(helper.getLevel()).map(w -> w.links().stream().map(l -> l.role() + "@" + l.pos()).toList()).orElse(List.of())
                + " link dimension " + golem.linkDimension() + " links active " + golem.linksActive()
                + " carried logs " + carriedLogs(golem) + diagnose(helper, golem);
    }

    /**
     * What the storage job sees from the golem: the containers of each rank, whether the logs have a destination, and the carry room.
     */
    private static String diagnose(GameTestHelper helper, GolemEntity golem) {
        ServerLevel level = helper.getLevel();
        return golem.getWorkplace(level).map(workplace -> {
            ItemStack logs = new ItemStack(Items.OAK_LOG, LOGS);
            StringBuilder perIntake = new StringBuilder();
            for (var container : StorageItems.containers(level, workplace, StorageRank.INTAKE)) {
                perIntake.append(" [intake ").append(container.pos()).append(" available ")
                        .append(MoveToAndInteract.isAvailable(level, golem, container.pos()))
                        .append(" slot0 ").append(container.handler().getResource(0).isEmpty() ? "empty" : container.handler().getResource(0).toStack())
                        .append(" x").append(container.handler().getAmountAsInt(0))
                        .append(" destination ").append(StorageItems.destination(level, golem, workplace, new ItemStack(Items.OAK_LOG), 20, container.key(), true).isPresent())
                        .append(']');
            }

            return perIntake + " containers intake " + StorageItems.containers(level, workplace, StorageRank.INTAKE).size()
                    + " sorted " + StorageItems.containers(level, workplace, StorageRank.SORTED).size()
                    + " catch-all " + StorageItems.containers(level, workplace, StorageRank.CATCH_ALL).size()
                    + " destination " + StorageItems.destination(level, golem, workplace, logs, LOGS, null, true).isPresent()
                    + " carry room " + StorageCarry.room(golem, logs) + " free slot " + StorageCarry.hasFreeSlot(golem);
        }).orElse(" no workplace");
    }

    private static int carriedLogs(GolemEntity golem) {
        int count = 0;
        for (int slot = 0; slot < golem.carrySlotCount(); slot++) {
            if (golem.getCarriedSlot(slot).is(Items.OAK_LOG)) {
                count += golem.getCarriedSlot(slot).getCount();
            }
        }

        return count;
    }
}
