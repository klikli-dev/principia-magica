// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.readings.Readings;
import com.klikli_dev.principiamagica.content.readings.Readings.ReadResult;
import com.klikli_dev.principiamagica.content.sight.KohlPerks;
import com.klikli_dev.principiamagica.content.sight.OreSense;
import com.klikli_dev.principiamagica.content.sight.SightEffect;
import com.klikli_dev.principiamagica.content.sight.SightReading;
import com.klikli_dev.principiamagica.network.messages.MessageSightRead;
import com.klikli_dev.principiamagica.network.messages.MessageSightRead.Target.BlockTarget;
import com.klikli_dev.principiamagica.network.messages.MessageSightRead.Target.EntityTarget;
import com.klikli_dev.principiamagica.network.messages.MessageSightRead.Target.SlotTarget;
import com.klikli_dev.principiamagica.registry.AttachmentTypeRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.MobEffectRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Tests of the server side of a sight reading: the Sight effect, the reach, the slots of the open menu, and the message that carries a reading.
 * The players are survival players, see {@link ReadingsGameTests#survivalPlayer}.
 */
public class SightGameTests {

    /**
     * The first slot of the hotbar in the inventory menu of a player.
     */
    private static final int HOTBAR_SLOT = 36;

    /**
     * A block and an item entity near the player, relative to the test structure.
     */
    private static final BlockPos NEAR = new BlockPos(2, 2, 2);

    public static void readNeedsSight(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        player.getInventory().setItem(0, new ItemStack(Items.OAK_LOG));
        Optional<ReadResult> result = SightReading.read(player, slotTarget(player, HOTBAR_SLOT));
        helper.assertTrue(result.isEmpty(), "A player without the Sight should be refused, got " + result);
        helper.assertTrue(!Readings.isRead(player, Items.OAK_LOG), "A refused reading should record nothing");
        helper.succeed();
    }

    public static void readSlotOfOpenMenu(GameTestHelper helper) {
        ServerPlayer player = withSight(helper);
        player.getInventory().setItem(0, new ItemStack(Items.OAK_LOG));
        assertRead(helper, SightReading.read(player, slotTarget(player, HOTBAR_SLOT)), ReadResult.NEW, "A log in the open menu should be read");
        helper.assertTrue(Readings.isRead(player, Items.OAK_LOG), "Reading the log in the open menu should record it");
        helper.succeed();
    }

    public static void readRefusesOtherContainer(GameTestHelper helper) {
        ServerPlayer player = withSight(helper);
        player.getInventory().setItem(0, new ItemStack(Items.OAK_LOG));
        SlotTarget wrong = new SlotTarget(player.containerMenu.containerId + 1, HOTBAR_SLOT);
        helper.assertTrue(SightReading.read(player, wrong).isEmpty(), "A slot of a menu that is not open should be refused");
        helper.assertTrue(!Readings.isRead(player, Items.OAK_LOG), "A refused reading should record nothing");
        helper.succeed();
    }

    public static void readRefusesBadSlot(GameTestHelper helper) {
        ServerPlayer player = withSight(helper);
        helper.assertTrue(SightReading.read(player, slotTarget(player, -1)).isEmpty(), "A negative slot should be refused");
        helper.assertTrue(SightReading.read(player, slotTarget(player, 999)).isEmpty(), "A slot beyond the menu should be refused");
        helper.succeed();
    }

    public static void readRefusesProfaneSlot(GameTestHelper helper) {
        ServerPlayer player = withSight(helper);
        player.getInventory().setItem(0, new ItemStack(Items.STONE));
        assertRead(helper, SightReading.read(player, slotTarget(player, HOTBAR_SLOT)), ReadResult.PROFANE, "Stone has no offering, so it is profane");
        helper.assertTrue(Readings.data(player).readItems().isEmpty(), "A profane reading should record nothing");
        helper.succeed();
    }

    public static void readNearBlock(GameTestHelper helper) {
        ServerPlayer player = withSight(helper);
        helper.setBlock(NEAR, Blocks.GRAVEL);
        standNear(helper, player, NEAR);
        BlockPos pos = helper.absolutePos(NEAR);
        assertRead(helper, SightReading.read(player, new BlockTarget(pos)), ReadResult.NEW, "A gravel block within reach should be read");
        helper.assertTrue(Readings.isRead(player, Items.GRAVEL), "Reading the gravel block should record gravel");
        helper.succeed();
    }

    public static void readRefusesFarBlock(GameTestHelper helper) {
        ServerPlayer player = withSight(helper);
        helper.setBlock(NEAR, Blocks.GRAVEL);
        standFar(helper, player, NEAR);
        BlockPos pos = helper.absolutePos(NEAR);
        helper.assertTrue(SightReading.read(player, new BlockTarget(pos)).isEmpty(), "A block out of reach should be refused");
        helper.assertTrue(!Readings.isRead(player, Items.GRAVEL), "A refused reading should record nothing");
        helper.succeed();
    }

    public static void readNearItemEntity(GameTestHelper helper) {
        ServerPlayer player = withSight(helper);
        ItemEntity item = dropGravel(helper);
        standNear(helper, player, NEAR);
        assertRead(helper, SightReading.read(player, new EntityTarget(item.getId())), ReadResult.NEW, "An item entity within reach should be read");
        helper.assertTrue(Readings.isRead(player, Items.GRAVEL), "Reading the item entity should record its item");
        helper.succeed();
    }

    public static void readRefusesFarEntity(GameTestHelper helper) {
        ServerPlayer player = withSight(helper);
        ItemEntity item = dropGravel(helper);
        standFar(helper, player, NEAR);
        helper.assertTrue(SightReading.read(player, new EntityTarget(item.getId())).isEmpty(), "An entity out of reach should be refused");
        helper.assertTrue(!Readings.isRead(player, Items.GRAVEL), "A refused reading should record nothing");
        helper.succeed();
    }

    public static void messageReadsOpenSlot(GameTestHelper helper) {
        ServerPlayer player = withSight(helper);
        player.getInventory().setItem(0, new ItemStack(Items.OAK_LOG));
        new MessageSightRead(slotTarget(player, HOTBAR_SLOT)).onServerReceived(helper.getLevel().getServer(), player);
        helper.assertTrue(Readings.isRead(player, Items.OAK_LOG), "The sight read message should read the slot the server resolves");
        helper.succeed();
    }

    public static void kohlGleamGrantsNightVision(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        applyKohl(helper, player, imbuedKohl(new Link(PrincipleRegistry.GLEAM, 1)));
        helper.assertTrue(player.hasEffect(MobEffectRegistry.SIGHT), "Imbued kohl should give the Sight");
        helper.assertTrue(player.hasEffect(MobEffects.NIGHT_VISION), "Gleam in the kohl should also give Night Vision");
        int sight = player.getEffect(MobEffectRegistry.SIGHT).getDuration();
        int nightVision = player.getEffect(MobEffects.NIGHT_VISION).getDuration();
        helper.assertTrue(sight == SightEffect.KOHL_MAKEUP_DURATION_TICKS, "Kohl makeup should give the Sight for its full duration, got " + sight);
        helper.assertTrue(nightVision == sight, "Night Vision should last as long as the Sight, got " + nightVision + " against " + sight);
        KohlPerks perks = KohlPerks.active(player);
        helper.assertTrue(perks.gleam() == 1 && perks.sap() == 0 && perks.silt() == 0, "Only the Gleam perk should be stored, got " + perks);
        helper.assertTrue(perks.expiresAt() == helper.getLevel().getGameTime() + sight,
                "The perks should expire when the Sight ends, got expiry " + perks.expiresAt());
        helper.succeed();
    }

    public static void kohlWithoutExtraLinksGrantsOnlySight(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        applyKohl(helper, player, new ItemStack(ItemRegistry.KOHL_MAKEUP.get()));
        helper.assertTrue(player.hasEffect(MobEffectRegistry.SIGHT), "Plain kohl makeup should give the Sight");
        helper.assertTrue(!player.hasEffect(MobEffects.NIGHT_VISION), "Plain kohl makeup should not give Night Vision");
        helper.assertTrue(KohlPerks.active(player).isEmpty(), "Plain kohl makeup should store no perks");
        helper.succeed();
    }

    public static void crudeKohlGrantsOnlySight(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        ItemStack crude = new ItemStack(ItemRegistry.CRUDE_KOHL.get());
        crude.getItem().finishUsingItem(crude, helper.getLevel(), player);
        helper.assertTrue(player.hasEffect(MobEffectRegistry.SIGHT), "Crude kohl should give the Sight");
        int sight = player.getEffect(MobEffectRegistry.SIGHT).getDuration();
        helper.assertTrue(sight == SightEffect.CRUDE_KOHL_DURATION_TICKS, "Crude kohl should give the Sight for its minute, got " + sight);
        helper.assertTrue(!player.hasEffect(MobEffects.NIGHT_VISION), "Crude kohl should not give Night Vision");
        helper.assertTrue(KohlPerks.active(player).isEmpty(), "Crude kohl should store no perks");
        helper.succeed();
    }

    public static void kohlSapExtendsBlockReach(GameTestHelper helper) {
        ServerPlayer player = withSight(helper);
        helper.setBlock(NEAR, Blocks.GRAVEL);
        standMid(helper, player, NEAR);
        BlockPos pos = helper.absolutePos(NEAR);
        helper.assertTrue(SightReading.read(player, new BlockTarget(pos)).isEmpty(),
                "A block beyond the plain reach should be refused without the Sap perk");
        applyKohl(helper, player, imbuedKohl(new Link(PrincipleRegistry.SAP, 2)));
        assertRead(helper, SightReading.read(player, new BlockTarget(pos)), ReadResult.NEW,
                "Sap in the kohl should let the read reach the block");
        helper.assertTrue(Readings.isRead(player, Items.GRAVEL), "Reading the extended block should record gravel");
        helper.succeed();
    }

    public static void kohlSapExtendsEntityReach(GameTestHelper helper) {
        ServerPlayer player = withSight(helper);
        ItemEntity item = dropGravel(helper);
        standMid(helper, player, NEAR);
        helper.assertTrue(SightReading.read(player, new EntityTarget(item.getId())).isEmpty(),
                "An entity beyond the plain reach should be refused without the Sap perk");
        applyKohl(helper, player, imbuedKohl(new Link(PrincipleRegistry.SAP, 3)));
        assertRead(helper, SightReading.read(player, new EntityTarget(item.getId())), ReadResult.NEW,
                "Sap in the kohl should let the read reach the entity");
        helper.assertTrue(Readings.isRead(player, Items.GRAVEL), "Reading the extended entity should record gravel");
        helper.succeed();
    }

    public static void kohlPerksClearWhenSightEnds(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        applyKohl(helper, player, imbuedKohl(new Link(PrincipleRegistry.GLEAM, 1), new Link(PrincipleRegistry.SAP, 1)));
        helper.assertTrue(!KohlPerks.active(player).isEmpty(), "The imbued kohl should store its perks");
        player.removeEffect(MobEffectRegistry.SIGHT);
        KohlPerks.onPlayerTick(player);
        helper.assertTrue(player.getData(AttachmentTypeRegistry.KOHL_PERKS.get()).isEmpty(),
                "The perks should be cleared when the Sight ends");
        helper.succeed();
    }

    public static void kohlPerksExpireWithSight(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        applyKohl(helper, player, imbuedKohl(new Link(PrincipleRegistry.SAP, 1)));
        KohlPerks.grant(player, new KohlPerks(0, 1, 0, helper.getLevel().getGameTime()));
        helper.assertTrue(KohlPerks.active(player).isEmpty(), "Expired perks should not be active");
        KohlPerks.onPlayerTick(player);
        helper.assertTrue(player.getData(AttachmentTypeRegistry.KOHL_PERKS.get()).isEmpty(),
                "Expired perks should be cleared on the tick");
        helper.succeed();
    }

    public static void kohlPerkReachAndRadiusScale(GameTestHelper helper) {
        helper.assertTrue(new KohlPerks(0, 0, 0, 0).gazeReachBonus() == 0, "No Sap should add no reach");
        helper.assertTrue(new KohlPerks(0, 2, 0, 0).gazeReachBonus() == 4, "Two Sap should add four blocks of reach");
        helper.assertTrue(new KohlPerks(0, 0, 0, 0).oreSenseRadius() == 0, "No Silt should give no ore sense");
        helper.assertTrue(new KohlPerks(0, 0, 1, 0).oreSenseRadius() == 6, "One Silt should sense ores to six blocks");
        helper.assertTrue(new KohlPerks(0, 0, 2, 0).oreSenseRadius() == 8, "Two Silt should sense ores to eight blocks");
        helper.assertTrue(new KohlPerks(0, 0, 4, 0).oreSenseRadius() == 12, "Four Silt should sense ores to twelve blocks");
        helper.assertTrue(new KohlPerks(0, 0, 9, 0).oreSenseRadius() == OreSense.MAX_RADIUS, "The ore sense should cap at twelve blocks");
        helper.succeed();
    }

    public static void oreSenseFindsOresWithinRadius(GameTestHelper helper) {
        BlockPos centre = new BlockPos(5, 2, 5);
        BlockPos nearOre = centre.offset(2, 0, 0);
        BlockPos farOre = centre.offset(8, 0, 0);
        BlockPos stone = centre.offset(1, 0, 0);
        helper.setBlock(nearOre, Blocks.DIAMOND_ORE);
        helper.setBlock(farOre, Blocks.DIAMOND_ORE);
        helper.setBlock(stone, Blocks.STONE);
        helper.assertTrue(OreSense.isOre(Blocks.DIAMOND_ORE.defaultBlockState()), "Diamond ore should be in the ore sense tag");
        helper.assertTrue(!OreSense.isOre(Blocks.STONE.defaultBlockState()), "Stone should not be in the ore sense tag");

        int radius = new KohlPerks(0, 0, 1, 0).oreSenseRadius();
        List<BlockPos> found = OreSense.find(helper.getLevel(), helper.absolutePos(centre), radius);
        helper.assertTrue(found.contains(helper.absolutePos(nearOre)), "The near ore should be sensed, got " + found);
        helper.assertTrue(!found.contains(helper.absolutePos(farOre)), "The far ore should be outside the radius, got " + found);
        helper.assertTrue(!found.contains(helper.absolutePos(stone)), "Stone should never be sensed, got " + found);
        helper.assertTrue(found.getFirst().equals(helper.absolutePos(nearOre)), "The sensed ores should be nearest first, got " + found);
        helper.succeed();
    }

    public static void oreSenseFindsOresAcrossMixedSections(GameTestHelper helper) {
        BlockPos base = helper.absolutePos(new BlockPos(5, 2, 5));
        int boundaryX = ((base.getX() >> 4) + 1) << 4;
        BlockPos centre = new BlockPos(boundaryX, base.getY(), base.getZ());
        BlockPos leftOre = new BlockPos(boundaryX - 1, base.getY(), base.getZ());
        BlockPos rightOre = new BlockPos(boundaryX + 2, base.getY(), base.getZ());
        helper.setBlock(relativeTo(helper, leftOre), Blocks.DIAMOND_ORE);
        helper.setBlock(relativeTo(helper, rightOre), Blocks.DIAMOND_ORE);
        helper.setBlock(relativeTo(helper, leftOre.below()), Blocks.STONE);
        helper.setBlock(relativeTo(helper, rightOre.below()), Blocks.STONE);
        helper.setBlock(relativeTo(helper, leftOre.above()), Blocks.AIR);
        helper.setBlock(relativeTo(helper, rightOre.above()), Blocks.AIR);

        List<BlockPos> found = OreSense.find(helper.getLevel(), centre, 6);
        helper.assertTrue(found.contains(leftOre), "The ore in the left section should be sensed across the boundary, got " + found);
        helper.assertTrue(found.contains(rightOre), "The ore in the right section should be sensed across the boundary, got " + found);
        helper.assertTrue(!found.contains(leftOre.below()), "Stone in a mixed section should never be sensed, got " + found);
        helper.assertTrue(!found.contains(rightOre.below()), "Stone in a mixed section should never be sensed, got " + found);

        List<BlockPos> far = OreSense.find(helper.getLevel(), centre.offset(64, 0, 0), 6);
        helper.assertTrue(far.isEmpty(), "A scan over unloaded and air-only sections should find nothing, got " + far);
        helper.succeed();
    }

    public static void oreSenseKeepsOnlyNearestOres(GameTestHelper helper) {
        BlockPos centreAbs = helper.absolutePos(new BlockPos(5, 2, 5));
        int radius = 12;
        List<BlockPos> candidates = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    BlockPos offset = new BlockPos(dx, dy, dz);
                    if (offset.distSqr(BlockPos.ZERO) <= (double) radius * radius) {
                        candidates.add(offset);
                    }
                }
            }
        }
        candidates.sort(Comparator.comparingInt(offset -> (int) offset.distSqr(BlockPos.ZERO)));
        List<BlockPos> placed = new ArrayList<>();
        Set<Integer> usedDistances = new HashSet<>();
        for (BlockPos offset : candidates) {
            if (!usedDistances.add((int) offset.distSqr(BlockPos.ZERO))) {
                continue;
            }
            BlockPos ore = centreAbs.offset(offset);
            helper.setBlock(relativeTo(helper, ore), Blocks.DIAMOND_ORE);
            placed.add(ore);
            if (placed.size() == OreSense.MAX_RESULTS + 8) {
                break;
            }
        }
        helper.assertTrue(placed.size() == OreSense.MAX_RESULTS + 8,
                "The test should place eight more ores than the scan keeps, placed " + placed.size());

        List<BlockPos> found = OreSense.find(helper.getLevel(), centreAbs, radius);
        List<BlockPos> expected = placed.subList(0, OreSense.MAX_RESULTS);
        helper.assertTrue(found.size() == OreSense.MAX_RESULTS,
                "The scan should keep only the nearest " + OreSense.MAX_RESULTS + " ores, got " + found.size() + ": " + found);
        helper.assertTrue(found.equals(expected),
                "The scan should keep the nearest ores, nearest first, got " + found + ", expected " + expected);
        helper.assertTrue(!found.contains(placed.get(OreSense.MAX_RESULTS)),
                "The next-nearest ore should be dropped, got " + found);
        helper.succeed();
    }

    public static void oreSenseScannerStaggersAcrossTicks(GameTestHelper helper) {
        BlockPos centre = new BlockPos(5, 2, 5);
        BlockPos nearOre = centre.offset(2, 0, 0);
        helper.setBlock(nearOre, Blocks.DIAMOND_ORE);
        BlockPos centreAbs = helper.absolutePos(centre);
        int radius = new KohlPerks(0, 0, 4, 0).oreSenseRadius();

        OreSense.Scanner scanner = new OreSense.Scanner(centreAbs, radius);
        helper.assertTrue(!scanner.advance(helper.getLevel(), 1),
                "A budget of one should not finish a pass over the whole volume");
        helper.assertTrue(!scanner.isFinished(), "The pass should still be running after one budgeted tick");
        int guard = 0;
        while (!scanner.advance(helper.getLevel(), 16) && guard++ < 100000) {
            // Small budgets resume the same section on the next call.
        }
        helper.assertTrue(scanner.isFinished(), "The pass should finish once its budget is spent across ticks");
        helper.assertTrue(scanner.results().contains(helper.absolutePos(nearOre)),
                "The staggered pass should still find the ore, got " + scanner.results());
        helper.assertTrue(!scanner.movedBeyond(centreAbs.offset(radius, 0, 0)),
                "Exactly the radius from the snapshot centre should not restart the pass");
        helper.assertTrue(scanner.movedBeyond(centreAbs.offset(radius + 1, 0, 0)),
                "Further than the radius from the snapshot centre should restart the pass");
        helper.succeed();
    }

    /**
     * The position relative to the test structure of an absolute position, for placing blocks across a section boundary.
     */
    private static BlockPos relativeTo(GameTestHelper helper, BlockPos absolute) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        return new BlockPos(absolute.getX() - origin.getX(), absolute.getY() - origin.getY(), absolute.getZ() - origin.getZ());
    }

    /**
     * A survival player with the Sight, with the inventory menu open.
     */
    private static ServerPlayer withSight(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        player.addEffect(new MobEffectInstance(MobEffectRegistry.SIGHT, 200));
        return player;
    }

    private static SlotTarget slotTarget(ServerPlayer player, int slot) {
        return new SlotTarget(player.containerMenu.containerId, slot);
    }

    private static ItemEntity dropGravel(GameTestHelper helper) {
        BlockPos abs = helper.absolutePos(NEAR);
        ItemEntity item = new ItemEntity(helper.getLevel(), abs.getX() + 0.5D, abs.getY(), abs.getZ() + 0.5D, new ItemStack(Items.GRAVEL));
        helper.getLevel().addFreshEntity(item);
        return item;
    }

    /**
     * Puts the player two blocks from the position, well within reach.
     */
    private static void standNear(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        BlockPos abs = helper.absolutePos(pos);
        player.setPos(abs.getX() + 0.5D, abs.getY(), abs.getZ() + 2.5D);
    }

    /**
     * Applies a stack of kohl makeup to the player, as finishing its use does.
     */
    private static void applyKohl(GameTestHelper helper, ServerPlayer player, ItemStack stack) {
        stack.getItem().finishUsingItem(stack, helper.getLevel(), player);
    }

    /**
     * A stack of kohl makeup carrying the given extra principles as its imbuement.
     */
    private static ItemStack imbuedKohl(Link... links) {
        ItemStack stack = new ItemStack(ItemRegistry.KOHL_MAKEUP.get());
        if (links.length > 0) {
            stack.set(DataComponentRegistry.IMBUEMENT.get(), new Imbuement(List.of(links)));
        }
        return stack;
    }

    /**
     * Puts the player about eight blocks from the position: out of the plain reach, within a Sap-lengthened one.
     */
    private static void standMid(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        BlockPos abs = helper.absolutePos(pos);
        player.setPos(abs.getX() + 0.5D, abs.getY(), abs.getZ() + 8.5D);
    }

    /**
     * Puts the player forty blocks from the position, out of reach.
     */
    private static void standFar(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        BlockPos abs = helper.absolutePos(pos);
        player.setPos(abs.getX() + 40.5D, abs.getY(), abs.getZ() + 0.5D);
    }

    private static void assertRead(GameTestHelper helper, Optional<ReadResult> result, ReadResult expected, String message) {
        helper.assertTrue(result.isPresent() && result.get() == expected, message + ", it was " + result);
    }
}
