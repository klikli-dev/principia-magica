// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.JobOptionValues;
import com.klikli_dev.principiamagica.content.golem.job.farming.FarmingJob;
import com.klikli_dev.principiamagica.content.golem.job.lumberjack.LumberjackJob;
import com.klikli_dev.principiamagica.content.golem.spec.GolemSpec;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkFootprint;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.GolemMaterialRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.UUID;

/**
 * Restocking and depositing of the farming and lumberjack jobs at containers in six layouts: a free-standing chest (control), a chest
 * between two solid blocks, a chest in a wall with only its front free, and the bottom, middle and top chest of a wall three high. Only the
 * target chest is linked; the other chests of the wall stay empty.
 * <p>
 * Each test passes when the work is done from the target chest: every farm spot is planted from seeds in it, the sapling is replanted from it,
 * or the golem's wheat or logs end up in it.
 */
public class WorkReachGameTests {

    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos ZONE_MIN = new BlockPos(0, 1, 0);
    private static final BlockPos GROUND_MAX = new BlockPos(7, 1, 7);
    /** Where the layouts stand: outside the work zone, so the golem walks to them. */
    private static final BlockPos LAYOUT = new BlockPos(9, 2, 8);

    /**
     * The layouts of the containers. The chest of a test is {@link #chest()}.
     */
    public enum Layout {
        /** A free-standing chest on open floor. */
        CONTROL(LAYOUT),
        /** A chest with solid blocks on both sides, open front and back. */
        BETWEEN_SOLIDS(LAYOUT),
        /** A chest in a wall with only its front free. */
        WALL_FRONT(LAYOUT),
        /** The bottom chest of a wall three high, front free. */
        WALL_BOTTOM(LAYOUT),
        /** The middle chest of a wall three high, front free. */
        WALL_MIDDLE(LAYOUT.above()),
        /** The top chest of a wall three high, front free. */
        WALL_TOP(LAYOUT.above(2));

        private final BlockPos chest;

        Layout(BlockPos chest) {
            this.chest = chest;
        }

        public BlockPos chest() {
            return this.chest;
        }
    }

    private static List<BlockPos> farmSpots() {
        return List.of(
                new BlockPos(2, 2, 2), new BlockPos(3, 2, 2), new BlockPos(4, 2, 2),
                new BlockPos(2, 2, 3), new BlockPos(3, 2, 3), new BlockPos(4, 2, 3),
                new BlockPos(2, 2, 4), new BlockPos(3, 2, 4), new BlockPos(4, 2, 4)
        );
    }

    /**
     * Solid ground under the layouts too: the shared test floor ends at x 7.
     */
    private static void buildLayoutFloor(GameTestHelper helper) {
        for (int x = 8; x <= 11; x++) {
            for (int z = 0; z <= 11; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    private static void buildLayout(GameTestHelper helper, Layout layout) {
        buildLayoutFloor(helper);
        switch (layout) {
            case CONTROL -> helper.setBlock(LAYOUT, Blocks.CHEST);
            case BETWEEN_SOLIDS -> {
                helper.setBlock(LAYOUT.north(), Blocks.STONE);
                helper.setBlock(LAYOUT.south(), Blocks.STONE);
                helper.setBlock(LAYOUT, Blocks.CHEST);
            }
            case WALL_FRONT -> {
                helper.setBlock(LAYOUT.north(), Blocks.STONE);
                helper.setBlock(LAYOUT.south(), Blocks.STONE);
                helper.setBlock(LAYOUT.east(), Blocks.STONE);
                helper.setBlock(LAYOUT.above(), Blocks.STONE);
                helper.setBlock(LAYOUT, Blocks.CHEST);
            }
            case WALL_BOTTOM, WALL_MIDDLE, WALL_TOP -> {
                for (int y = 0; y < 3; y++) {
                    BlockPos row = LAYOUT.above(y);
                    helper.setBlock(row.north(), Blocks.STONE);
                    helper.setBlock(row.south(), Blocks.STONE);
                    helper.setBlock(row.east(), Blocks.STONE);
                    helper.setBlock(row, Blocks.CHEST);
                }
            }
        }
    }

    private static ContainerLink link(GameTestHelper helper, BlockPos rel, ContainerRole role) {
        return new ContainerLink(helper.absolutePos(rel), Direction.UP, role);
    }

    private static void fillChest(GameTestHelper helper, BlockPos rel, ItemStack stack) {
        helper.setBlock(rel, Blocks.CHEST);
        Container chest = ContainerAccess.containerAt(helper.getLevel(), helper.absolutePos(rel));
        chest.setItem(0, stack);
    }

    private static int countInChest(GameTestHelper helper, BlockPos rel, Item item) {
        Container chest = ContainerAccess.containerAt(helper.getLevel(), helper.absolutePos(rel));
        int count = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            ItemStack stack = chest.getItem(slot);
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static GolemEntity spawnFarmer(GameTestHelper helper, List<ContainerLink> links) {
        ServerLevel level = helper.getLevel();
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), GOLEM_POS);
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD).withJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(FarmingJob.KEY).orElseThrow()));
        golem.setOwnerUUID(UUID.randomUUID());
        golem.setAnchor(GlobalPos.of(level.dimension(), helper.absolutePos(GOLEM_POS)));
        WorkFootprint footprint = WorkFootprint.ofBox(helper.absolutePos(ZONE_MIN), helper.absolutePos(GROUND_MAX));
        golem.updateWorkplace(workplace -> workplace
                .withFootprints(List.of(footprint))
                .withLinks(links)
                .withOptions(JobOptionValues.EMPTY)
                .markInitialized());
        return golem;
    }

    private static GolemEntity spawnLumberjack(GameTestHelper helper, List<ContainerLink> links) {
        ServerLevel level = helper.getLevel();
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), GOLEM_POS);
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD).withJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(LumberjackJob.KEY).orElseThrow()));
        golem.setOwnerUUID(UUID.randomUUID());
        golem.setAnchor(GlobalPos.of(level.dimension(), helper.absolutePos(GOLEM_POS)));
        WorkFootprint footprint = WorkFootprint.ofBox(helper.absolutePos(ZONE_MIN), helper.absolutePos(GROUND_MAX));
        golem.updateWorkplace(workplace -> workplace
                .withFootprints(List.of(footprint))
                .withLinks(links)
                .withOptions(JobOptionValues.EMPTY)
                .markInitialized());
        golem.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
        return golem;
    }

    /**
     * Farming restocks wheat seeds from the chest and plants every farm spot with them.
     */
    public static void farmingRestocksFrom(GameTestHelper helper, Layout layout) {
        FarmingGameTests.buildFarmland(helper);
        buildLayout(helper, layout);
        fillChest(helper, layout.chest(), new ItemStack(Items.WHEAT_SEEDS, 16));
        spawnFarmer(helper, List.of(link(helper, layout.chest(), ContainerRole.SUPPLY)));

        helper.succeedWhen(() -> {
            long planted = farmSpots().stream().filter(spot -> helper.getBlockState(spot).is(Blocks.WHEAT)).count();
            helper.assertTrue(planted >= 9, layout + ": every farm spot should be planted from the seeds in the chest, planted " + planted
                    + ", chest holds " + countInChest(helper, layout.chest(), Items.WHEAT_SEEDS));
        });
    }

    /**
     * A farmer holding a full stack of wheat deposits it into the chest.
     */
    public static void farmingDepositsInto(GameTestHelper helper, Layout layout) {
        FarmingGameTests.buildFarmland(helper);
        buildLayout(helper, layout);
        GolemEntity golem = spawnFarmer(helper, List.of(link(helper, layout.chest(), ContainerRole.DEPOSIT)));
        golem.setHandItem(new ItemStack(Items.WHEAT, 64));

        helper.succeedWhen(() -> helper.assertTrue(countInChest(helper, layout.chest(), Items.WHEAT) >= 64,
                layout + ": the farmer should deposit the wheat into the chest, chest holds " + countInChest(helper, layout.chest(), Items.WHEAT)
                        + ", golem holds " + golem.getHandItem()));
    }

    /**
     * Lumberjack restocks a sapling from the chest and replants the felled tree with it.
     */
    public static void lumberjackRestocksFrom(GameTestHelper helper, Layout layout) {
        LumberjackGameTests.buildGround(helper);
        LumberjackGameTests.buildTree(helper, List.of(LumberjackGameTests.TREE), 5, Blocks.OAK_LOG,
                LumberjackGameTests.naturalLeaves(Blocks.OAK_LEAVES));
        buildLayout(helper, layout);
        fillChest(helper, layout.chest(), new ItemStack(Items.OAK_SAPLING, 4));
        spawnLumberjack(helper, List.of(link(helper, layout.chest(), ContainerRole.BOTH)));

        helper.succeedWhen(() -> helper.assertTrue(helper.getBlockState(LumberjackGameTests.TREE).is(Blocks.OAK_SAPLING),
                layout + ": the stump should be replanted with a sapling from the chest, got " + helper.getBlockState(LumberjackGameTests.TREE)));
    }

    /**
     * A lumberjack holding a full stack of logs deposits them into the chest.
     */
    public static void lumberjackDepositsInto(GameTestHelper helper, Layout layout) {
        LumberjackGameTests.buildGround(helper);
        buildLayout(helper, layout);
        GolemEntity golem = spawnLumberjack(helper, List.of(link(helper, layout.chest(), ContainerRole.DEPOSIT)));
        golem.setHandItem(new ItemStack(Items.OAK_LOG, 64));

        helper.succeedWhen(() -> helper.assertTrue(countInChest(helper, layout.chest(), Items.OAK_LOG) >= 64,
                layout + ": the lumberjack should deposit the logs into the chest, chest holds " + countInChest(helper, layout.chest(), Items.OAK_LOG)
                        + ", golem holds " + golem.getHandItem()));
    }
}
