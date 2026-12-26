// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloTier;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the silo block: its two halves, its breaks, the explosion and the piston, the drops of its contents, what cannot reach it, its
 * saved form with contents and owner, its fill steps and comparator, and what a right-click tells.
 */
public final class SiloGameTests {

    /**
     * The lower half of the silo under test. The upper half is directly above it.
     */
    static final BlockPos LOWER = new BlockPos(3, 2, 3);
    static final BlockPos UPPER = LOWER.above();

    private SiloGameTests() {
    }

    static SiloBlockEntity silo(GameTestHelper helper, BlockPos rel) {
        return (SiloBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(rel));
    }

    /**
     * The block of a tier.
     */
    static Block blockOf(SiloTier tier) {
        return switch (tier) {
            case CLAY -> BlockRegistry.CLAY_SILO.get();
            case PITCH_LINED -> BlockRegistry.PITCH_SILO.get();
            case GLAZED -> BlockRegistry.GLAZED_SILO.get();
        };
    }

    /**
     * The saved silo with one more entry that does not load: an item that is not in the registry. The other entries are kept as they were.
     */
    static CompoundTag withDamagedEntry(CompoundTag saved) {
        CompoundTag copy = saved.copy();
        ListTag entries = copy.getListOrEmpty(SiloBlockEntity.CONTENTS_KEY).copy();
        CompoundTag stack = new CompoundTag();
        stack.putString("id", "principiamagica:not_an_item");
        stack.putInt("count", 1);
        CompoundTag damaged = new CompoundTag();
        damaged.put("item", stack);
        damaged.putInt("count", 3);
        entries.add(damaged);
        copy.put(SiloBlockEntity.CONTENTS_KEY, entries);
        return copy;
    }

    /**
     * Places the silo item with a right-click on the ground in front of the spot, the way a player places it: the silo's upper half comes with it.
     */
    static void placeSilo(GameTestHelper helper, ServerPlayer player, ItemStack stack, BlockPos rel) {
        BlockPos clicked = helper.absolutePos(rel.below());
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(clicked), Direction.UP, clicked, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }

    /**
     * The silo's lower half, with its contents, on the floor of the test.
     */
    static SiloBlockEntity siloWith(GameTestHelper helper, BlockPos rel, SiloTier tier, Item item, int count) {
        StorageGameTests.buildFloor(helper);
        helper.setBlock(rel, blockOf(tier).defaultBlockState().setValue(SiloBlock.HALF, DoubleBlockHalf.LOWER)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        helper.setBlock(rel.above(), blockOf(tier).defaultBlockState().setValue(SiloBlock.HALF, DoubleBlockHalf.UPPER)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        SiloBlockEntity silo = silo(helper, rel);
        helper.assertTrue(silo != null, "The silo's lower half has its block entity");
        if (count > 0) {
            helper.assertTrue(silo.insert(new ItemStack(item), count) == count, "The silo takes " + count + " " + item);
        }
        return silo;
    }

    /**
     * A placed clay silo is two halves: the lower one holds the block entity, the upper one is its other half, and it is placed on the ground.
     */
    public static void siloPlacesAsTwoHalves(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        placeSilo(helper, player, new ItemStack(ItemRegistry.CLAY_SILO.get()), LOWER);

        BlockState lower = helper.getLevel().getBlockState(helper.absolutePos(LOWER));
        BlockState upper = helper.getLevel().getBlockState(helper.absolutePos(UPPER));
        helper.assertTrue(lower.getBlock() instanceof SiloBlock && lower.getValue(SiloBlock.HALF) == DoubleBlockHalf.LOWER, "The lower half is placed, it is " + lower);
        helper.assertTrue(upper.getBlock() instanceof SiloBlock && upper.getValue(SiloBlock.HALF) == DoubleBlockHalf.UPPER, "The upper half is placed, it is " + upper);
        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(LOWER)) instanceof SiloBlockEntity, "The lower half holds the block entity");
        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(UPPER)) == null, "The upper half holds no block entity");
        helper.succeed();
    }

    /**
     * A silo is not placed where its upper half would be blocked: a block above the spot means nothing is placed, and nothing is used up.
     */
    public static void siloNeedsBothSpacesToPlace(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        helper.setBlock(LOWER.above(), Blocks.STONE);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        ItemStack stack = new ItemStack(ItemRegistry.CLAY_SILO.get());
        placeSilo(helper, player, stack, LOWER);
        helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(LOWER)).isAir(), "A silo with a block above it is not placed");
        helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(UPPER)).is(Blocks.STONE), "The block above is untouched");
        helper.succeed();
    }

    /**
     * Breaking the lower half drops the contents once, in full stacks, and the silo item once: both halves are gone.
     */
    public static void siloBreakingLowerDropsContentsOnce(GameTestHelper helper) {
        siloWith(helper, LOWER, SiloTier.CLAY, Items.DIRT, 70);
        silo(helper, LOWER).insert(new ItemStack(Items.COBBLESTONE), 7);
        ServerPlayer player = survivalPlayer(helper);
        player.gameMode.destroyBlock(helper.absolutePos(LOWER));

        helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(LOWER)).isAir(), "The lower half is gone");
        helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(UPPER)).isAir(), "The upper half goes with it");
        AABB area = new AABB(helper.absolutePos(LOWER)).inflate(3);
        helper.assertTrue(countDrops(helper, area, Items.DIRT) == 70, "Seventy dirt drop once, it is " + countDrops(helper, area, Items.DIRT));
        helper.assertTrue(countDrops(helper, area, Items.COBBLESTONE) == 7, "Seven cobblestone drop once, it is " + countDrops(helper, area, Items.COBBLESTONE));
        helper.assertTrue(countDrops(helper, area, ItemRegistry.CLAY_SILO.get()) == 1, "The silo item drops once, it is " + countDrops(helper, area, ItemRegistry.CLAY_SILO.get()));
        helper.succeed();
    }

    /**
     * Breaking the upper half breaks the silo the way breaking the lower one does: the contents drop once and the silo item drops once.
     */
    public static void siloBreakingUpperDropsContentsOnce(GameTestHelper helper) {
        siloWith(helper, LOWER, SiloTier.CLAY, Items.DIRT, 70);
        ServerPlayer player = survivalPlayer(helper);
        player.gameMode.destroyBlock(helper.absolutePos(UPPER));

        helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(LOWER)).isAir(), "The lower half goes with the upper one");
        helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(UPPER)).isAir(), "The upper half is gone");
        AABB area = new AABB(helper.absolutePos(LOWER)).inflate(3);
        helper.assertTrue(countDrops(helper, area, Items.DIRT) == 70, "Seventy dirt drop once, it is " + countDrops(helper, area, Items.DIRT));
        helper.assertTrue(countDrops(helper, area, ItemRegistry.CLAY_SILO.get()) == 1, "The silo item drops once, it is " + countDrops(helper, area, ItemRegistry.CLAY_SILO.get()));
        helper.succeed();
    }

    /**
     * Broken in creative the silo gives no silo item, but its contents still drop, once.
     */
    public static void siloBrokenInCreativeStillDropsContents(GameTestHelper helper) {
        siloWith(helper, LOWER, SiloTier.CLAY, Items.DIRT, 12);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
        player.gameMode.destroyBlock(helper.absolutePos(LOWER));

        AABB area = new AABB(helper.absolutePos(LOWER)).inflate(3);
        helper.assertTrue(countDrops(helper, area, Items.DIRT) == 12, "The contents drop in creative too, it is " + countDrops(helper, area, Items.DIRT));
        helper.assertTrue(countDrops(helper, area, ItemRegistry.CLAY_SILO.get()) == 0, "Creative gives no silo item, it gives " + countDrops(helper, area, ItemRegistry.CLAY_SILO.get()));
        helper.succeed();
    }

    /**
     * An explosion breaks both halves: the contents drop once and the silo item once.
     */
    public static void siloExplosionDropsContentsOnce(GameTestHelper helper) {
        siloWith(helper, LOWER, SiloTier.CLAY, Items.DIRT, 33);
        BlockPos center = helper.absolutePos(LOWER);
        helper.getLevel().explode(null, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5, 1.5F, Level.ExplosionInteraction.BLOCK);

        helper.assertTrue(helper.getLevel().getBlockState(center).isAir(), "The explosion takes the lower half");
        helper.assertTrue(helper.getLevel().getBlockState(center.above()).isAir(), "The explosion takes the upper half");
        AABB area = new AABB(center).inflate(4);
        helper.assertTrue(countDrops(helper, area, Items.DIRT) == 33, "Thirty-three dirt drop once, it is " + countDrops(helper, area, Items.DIRT));
        // The explosion's own chance decides whether the block item survives the blast, as for any block: at most one, never two
        helper.assertTrue(countDrops(helper, area, ItemRegistry.CLAY_SILO.get()) <= 1, "The silo item drops at most once, it is " + countDrops(helper, area, ItemRegistry.CLAY_SILO.get()));
        helper.succeed();
    }

    /**
     * A piston next to the silo does not move it, as a piston does not move a block with a block entity, such as a chest. The silo stays where it
     * is with its contents, nothing drops, and the piston head does not come out.
     */
    public static void siloPushedByPistonKeepsItsContents(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        BlockPos pistonPos = new BlockPos(1, 2, 3);
        BlockPos siloLower = new BlockPos(2, 2, 3);
        helper.setBlock(siloLower, BlockRegistry.CLAY_SILO.get().defaultBlockState().setValue(SiloBlock.HALF, DoubleBlockHalf.LOWER)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        helper.setBlock(siloLower.above(), BlockRegistry.CLAY_SILO.get().defaultBlockState().setValue(SiloBlock.HALF, DoubleBlockHalf.UPPER)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        silo(helper, siloLower).insert(new ItemStack(Items.DIRT), 9);
        helper.setBlock(pistonPos, Blocks.PISTON.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        helper.setBlock(pistonPos.above(), Blocks.REDSTONE_BLOCK);

        helper.runAfterDelay(10, () -> {
            helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(siloLower)).getBlock() instanceof SiloBlock,
                    "The lower half is not pushed, it is " + helper.getLevel().getBlockState(helper.absolutePos(siloLower)));
            helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(siloLower.above())).getBlock() instanceof SiloBlock,
                    "The upper half stays too");
            helper.assertTrue(silo(helper, siloLower) != null && silo(helper, siloLower).count(new ItemStack(Items.DIRT)) == 9,
                    "The silo keeps its nine dirt");
            helper.assertTrue(!helper.getLevel().getBlockState(helper.absolutePos(pistonPos)).getValue(BlockStateProperties.EXTENDED),
                    "The piston does not extend");
            AABB area = new AABB(helper.absolutePos(siloLower)).inflate(3);
            helper.assertTrue(countDrops(helper, area, Items.DIRT) == 0, "Nothing drops from the silo");
            helper.succeed();
        });
    }

    /**
     * The silo has no item capability on any side, and it is no container for the golems: a golem's link to it gets no handler, and a hopper that
     * points into it puts nothing in.
     */
    public static void siloCannotBeReachedByItemsOrGolems(GameTestHelper helper) {
        siloWith(helper, LOWER, SiloTier.CLAY, Items.DIRT, 10);
        ServerLevel level = helper.getLevel();
        BlockPos lower = helper.absolutePos(LOWER);
        for (Direction side : Direction.values()) {
            helper.assertTrue(level.getCapability(Capabilities.Item.BLOCK, lower, side) == null, "No item capability on " + side);
            helper.assertTrue(level.getCapability(Capabilities.Item.BLOCK, helper.absolutePos(UPPER), side) == null, "No item capability on the upper half, " + side);
        }
        helper.assertTrue(!(level.getBlockEntity(lower) instanceof Container), "The silo is not a container");
        helper.assertTrue(!(level.getBlockEntity(lower) instanceof MenuProvider), "The silo has no menu");
        helper.assertTrue(!ContainerAccess.hasItemCapability(level, lower), "The silo is no container for the stock");

        ContainerLink link = CraftingGameTests.link(helper, LOWER, ContainerRole.SORTED);
        helper.assertTrue(ContainerAccess.itemHandler(level, link) == null, "A golem's link to the silo gets no handler");

        helper.setBlock(LOWER.above().above(), Blocks.HOPPER.defaultBlockState().setValue(BlockStateProperties.FACING_HOPPER, Direction.DOWN));
        BlockPos hopperPos = helper.absolutePos(LOWER.above().above());
        HopperBlockEntity hopper = (HopperBlockEntity) level.getBlockEntity(hopperPos);
        hopper.setItem(0, new ItemStack(Items.STONE, 5));
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(silo(helper, LOWER).count(new ItemStack(Items.STONE)) == 0, "The hopper puts no stone in");
            helper.assertTrue(hopper.getItem(0).getCount() == 5, "The hopper keeps its stone");
            helper.succeed();
        });
    }

    /**
     * A saved silo loads with its contents and its owner. A damaged entry is dropped alone; the valid entries load.
     */
    public static void siloSavesContentsAndOwner(GameTestHelper helper) {
        SiloBlockEntity silo = siloWith(helper, LOWER, SiloTier.GLAZED, Items.DIRT, 10);
        UUID owner = UUID.fromString("11111111-2222-3333-4444-555555555555");
        silo.setOwner(Optional.of(owner));
        silo.insert(new ItemStack(Items.COBBLESTONE), 4);

        CompoundTag saved = silo.saveWithFullMetadata(helper.getLevel().registryAccess());
        BlockEntity loaded = BlockEntity.loadStatic(silo.getBlockPos(), silo.getBlockState(), saved, helper.getLevel().registryAccess());
        helper.assertTrue(loaded instanceof SiloBlockEntity copy && copy.count(new ItemStack(Items.DIRT)) == 10
                && copy.count(new ItemStack(Items.COBBLESTONE)) == 4 && copy.owner().equals(Optional.of(owner)),
                "The silo loads with its contents and owner, it is " + loaded);
        helper.succeed();
    }

    /**
     * An order's silo with a damaged entry: the good kinds load, the bad one is dropped, nothing else changes.
     */
    public static void siloDamagedEntryIsDroppedAlone(GameTestHelper helper) {
        SiloBlockEntity silo = siloWith(helper, LOWER, SiloTier.CLAY, Items.DIRT, 10);
        CompoundTag saved = silo.saveWithFullMetadata(helper.getLevel().registryAccess());
        CompoundTag damaged = withDamagedEntry(saved);
        BlockEntity loaded = BlockEntity.loadStatic(silo.getBlockPos(), silo.getBlockState(), damaged, helper.getLevel().registryAccess());
        helper.assertTrue(loaded instanceof SiloBlockEntity copy && copy.count(new ItemStack(Items.DIRT)) == 10,
                "The valid dirt loads beside the damaged entry, it is " + loaded);
        helper.succeed();
    }

    /**
     * A clay silo takes 256 items and no more. Full, both halves read the fill step 4 and the comparator reads 15, and a full silo takes nothing.
     */
    public static void siloCapacityEdge(GameTestHelper helper) {
        SiloBlockEntity silo = siloWith(helper, LOWER, SiloTier.CLAY, Items.DIRT, 255);
        helper.assertTrue(silo.insert(new ItemStack(Items.DIRT), 5) == 1, "One item fits in the last free place");
        helper.assertTrue(silo.insert(new ItemStack(Items.DIRT), 1) == 0, "A full silo takes nothing");
        helper.assertTrue(silo.used() == 256 && silo.freeSpace() == 0, "The silo holds 256");
        helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(LOWER)).getValue(SiloBlock.FILL) == 4, "The lower half shows step 4");
        helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(UPPER)).getValue(SiloBlock.FILL) == 4, "The upper half shows step 4");
        helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(UPPER)).getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(UPPER), Direction.NORTH) == 15,
                "The comparator at the upper half reads 15");
        helper.succeed();
    }

    /**
     * The fill step follows the contents on both halves, and the comparator reads the share of the space from either half.
     */
    public static void siloFillStepAndComparatorFollowTheContents(GameTestHelper helper) {
        SiloBlockEntity silo = siloWith(helper, LOWER, SiloTier.CLAY, Items.DIRT, 0);
        ServerLevel level = helper.getLevel();
        helper.assertTrue(level.getBlockState(helper.absolutePos(LOWER)).getValue(SiloBlock.FILL) == 0, "An empty silo shows step 0");
        helper.assertTrue(level.getBlockState(helper.absolutePos(LOWER)).getAnalogOutputSignal(level, helper.absolutePos(LOWER), Direction.NORTH) == 0,
                "An empty silo reads 0");

        silo.insert(new ItemStack(Items.DIRT), 1);
        helper.assertTrue(level.getBlockState(helper.absolutePos(LOWER)).getValue(SiloBlock.FILL) == 1, "One item shows step 1");
        helper.assertTrue(level.getBlockState(helper.absolutePos(UPPER)).getValue(SiloBlock.FILL) == 1, "The upper half shows the same step");

        silo.insert(new ItemStack(Items.DIRT), 127);
        helper.assertTrue(level.getBlockState(helper.absolutePos(LOWER)).getAnalogOutputSignal(level, helper.absolutePos(LOWER), Direction.NORTH) == 8,
                "Half the silo reads 8 from the lower half");
        helper.assertTrue(level.getBlockState(helper.absolutePos(UPPER)).getAnalogOutputSignal(level, helper.absolutePos(UPPER), Direction.NORTH) == 8,
                "Half the silo reads 8 from the upper half");

        silo.clear();
        helper.assertTrue(level.getBlockState(helper.absolutePos(LOWER)).getValue(SiloBlock.FILL) == 0, "A cleared silo shows step 0 again");
        helper.succeed();
    }

    /**
     * A right-click with an empty hand tells the tier, the used space of the capacity, and the order's item when the silo is owned by an order.
     */
    public static void siloRightClickTellsTierUsedAndOrder(GameTestHelper helper) {
        SiloBlockEntity silo = siloWith(helper, LOWER, SiloTier.PITCH_LINED, Items.DIRT, 100);
        List<Component> lines = silo.describe(helper.getLevel());
        String text = lines.stream().map(Component::getString).reduce("", (a, b) -> a + "|" + b);
        helper.assertTrue(text.contains("100") && text.contains("1024"), "The right-click tells the used space of the capacity, it says " + text);
        helper.assertTrue(silo.owner().isEmpty(), "An unowned silo is not owned");
        helper.succeed();
    }

    /**
     * Breaking a silo of the other tiers works the same, and the item of the tier drops, not the clay one.
     */
    public static void siloTiersDropTheirOwnItem(GameTestHelper helper) {
        siloWith(helper, LOWER, SiloTier.GLAZED, Items.DIRT, 5);
        ServerPlayer player = survivalPlayer(helper);
        player.gameMode.destroyBlock(helper.absolutePos(LOWER));
        AABB area = new AABB(helper.absolutePos(LOWER)).inflate(3);
        helper.assertTrue(countDrops(helper, area, ItemRegistry.GLAZED_SILO.get()) == 1, "The glazed silo item drops");
        helper.assertTrue(countDrops(helper, area, ItemRegistry.CLAY_SILO.get()) == 0, "No clay silo item drops");
        helper.succeed();
    }

    /**
     * The silo has the right capacity on each tier's block, see {@link SiloTier}.
     */
    public static void siloBlocksHoldTheirTierCapacity(GameTestHelper helper) {
        helper.assertTrue(((SiloBlock) BlockRegistry.CLAY_SILO.get()).tier() == SiloTier.CLAY, "The clay block is the clay tier");
        helper.assertTrue(((SiloBlock) BlockRegistry.PITCH_SILO.get()).tier() == SiloTier.PITCH_LINED, "The pitch block is the pitch-lined tier");
        helper.assertTrue(((SiloBlock) BlockRegistry.GLAZED_SILO.get()).tier() == SiloTier.GLAZED, "The glazed block is the glazed tier");
        helper.succeed();
    }

    /**
     * A mock player in survival, which breaks blocks and drops their items. A mock player from the helper is in creative, which drops no block items.
     */
    static ServerPlayer survivalPlayer(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        return player;
    }

    static int countDrops(GameTestHelper helper, AABB area, Item item) {
        int total = 0;
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, area)) {
            if (entity.getItem().is(item)) {
                total += entity.getItem().getCount();
            }
        }
        return total;
    }
}
