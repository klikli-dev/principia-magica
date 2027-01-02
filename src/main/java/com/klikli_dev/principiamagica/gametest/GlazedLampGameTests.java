// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.libation.lamp.GlazedLampBlockEntity;
import com.klikli_dev.principiamagica.content.libation.lamp.LampType;
import com.klikli_dev.principiamagica.content.meridian.block.CelestialCollectorBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.SunfireLampBlock;
import com.klikli_dev.principiamagica.content.meridian.optics.SkyLightKind;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Gametests of the Glazed Lamp and the Sunfire Lamp: their light and switch, and their effects while lit. The Glazed Lamp repels hostile
 * mobs with Gleam, and the Sunfire Lamp burns undead as if in daylight and casts an indoor Solar ray.
 * <p>
 * The repulsion tests call the lamp's tick once and compare the velocity of each mob before and after. That is exact, while a mob that
 * walks on its own would make a position check flaky. The mobs of those tests have no AI, which does not stop a push from changing the
 * velocity. The chase tests keep the AI on: a hostile mob that is targeting a player beside the lamp walks in, and the lamp must keep it out.
 * <p>
 * The burn tests wall the area in with {@link LibationGameTests#cage}, so no sunlight reaches the mobs, and keep the mobs still, so
 * a mob cannot leave the range of the lamp.
 */
public class GlazedLampGameTests {

    private static final Logger LOG = LogUtils.getLogger();

    private static final BlockPos LAMP = new BlockPos(3, 2, 3);
    private static final int LIT_LIGHT = 14;
    /**
     * The ticks a chase test lets the mob walk in for: about 10 seconds.
     */
    private static final int CHASE_TICKS = 200;
    /**
     * The first ticks of a chase that are not measured. The mob starts outside the range and walks in, so the closest approach is only
     * measured after it has had time to reach the edge.
     */
    private static final int SETTLE_TICKS = 40;
    /**
     * A lit lamp must keep a chasing mob farther than this from its centre, in blocks, after the settle. The measured equilibrium is about
     * 7 blocks, see the report of the chase tests.
     */
    private static final double KEPT_OUT = 5.5;
    /**
     * An unlit lamp lets the chasing mob come within this distance of the lamp: the mob reaches the bait beside the lamp.
     */
    private static final double REACHES = 4.5;
    /**
     * The longest a burn test waits for the undead to catch fire. One roll in ten ticks has a one in three chance, so this never runs out.
     */
    private static final int BURN_WAIT_TICKS = 1500;

    /**
     * The midnight of the overworld clock, when vanilla's {@code monsters_burn} attribute is off.
     */
    private static final long MIDNIGHT = 18000L;
    private static final long MIDDAY = 6000L;

    /**
     * A test environment that sets the overworld clock to midday for the tests of its batch, and restores the clock afterwards. The batch
     * runs alone, so tests that need an open daytime sky do not depend on how much time earlier batches used.
     */
    public record Midday() implements TestEnvironmentDefinition<Long> {

        public static final MapCodec<Midday> CODEC = MapCodec.unit(new Midday());

        @Override
        public Long setup(ServerLevel level) {
            ServerClockManager clocks = level.clockManager();
            Holder<WorldClock> overworld = overworld(level);
            long before = clocks.getTotalTicks(overworld);
            clocks.setTotalTicks(overworld, MIDDAY);
            return before;
        }

        @Override
        public void teardown(ServerLevel level, Long before) {
            level.clockManager().setTotalTicks(overworld(level), before);
        }

        @Override
        public MapCodec<? extends TestEnvironmentDefinition<Long>> codec() {
            return CODEC;
        }

        private static Holder<WorldClock> overworld(ServerLevel level) {
            return level.registryAccess().lookupOrThrow(Registries.WORLD_CLOCK).getOrThrow(WorldClocks.OVERWORLD);
        }
    }

    /**
     * A test environment that sets the overworld clock to midnight for the tests of its batch, and restores the clock afterwards. The batch
     * runs alone, so no other test sees the night.
     */
    public record Midnight() implements TestEnvironmentDefinition<Long> {

        /**
         * One codec for every Midnight. The test environment codec finds the codec of a definition by identity in the registry of codecs,
         * see {@link GameTestRegistry}, so a new codec per call would not be found.
         */
        public static final MapCodec<Midnight> CODEC = MapCodec.unit(new Midnight());

        @Override
        public Long setup(ServerLevel level) {
            ServerClockManager clocks = level.clockManager();
            Holder<WorldClock> overworld = overworld(level);
            long before = clocks.getTotalTicks(overworld);
            clocks.setTotalTicks(overworld, MIDNIGHT);
            return before;
        }

        @Override
        public void teardown(ServerLevel level, Long before) {
            level.clockManager().setTotalTicks(overworld(level), before);
        }

        @Override
        public MapCodec<? extends TestEnvironmentDefinition<Long>> codec() {
            return CODEC;
        }

        private static Holder<WorldClock> overworld(ServerLevel level) {
            return level.registryAccess().lookupOrThrow(Registries.WORLD_CLOCK).getOrThrow(WorldClocks.OVERWORLD);
        }
    }

    /**
     * A placed lamp starts lit at light 14, the light of a torch. A right-click with an empty hand switches it off, and an unlit lamp emits
     * no light. The next right-click switches it on again at its light level.
     */
    public static void glazedLampRightClickToggles(GameTestHelper helper) {
        helper.setBlock(LAMP, BlockRegistry.GLAZED_LAMP.get().defaultBlockState());
        Player player = MockPlayers.serverPlayer(helper);
        helper.assertTrue(helper.getBlockState(LAMP).getValue(BlockStateProperties.LIT), "A placed lamp should start lit");
        helper.assertTrue(helper.getBlockState(LAMP).getLightEmission() == LIT_LIGHT,
                "A lit lamp should emit light 14, got " + helper.getBlockState(LAMP).getLightEmission());

        clickLamp(helper, player);
        helper.assertTrue(!helper.getBlockState(LAMP).getValue(BlockStateProperties.LIT), "A right-click should switch the lamp off");
        helper.assertTrue(helper.getBlockState(LAMP).getLightEmission() == 0,
                "An unlit lamp should emit no light, got " + helper.getBlockState(LAMP).getLightEmission());

        clickLamp(helper, player);
        helper.assertTrue(helper.getBlockState(LAMP).getValue(BlockStateProperties.LIT), "A second right-click should switch the lamp on again");
        helper.assertTrue(helper.getBlockState(LAMP).getLightEmission() == LIT_LIGHT,
                "A lit lamp should emit light 14 again, got " + helper.getBlockState(LAMP).getLightEmission());
        helper.succeed();
    }

    /**
     * One Gleam repels hostile mobs within 8 blocks. The zombie 4 blocks away is pushed outward, the one 7 blocks away is pushed too, and the
     * one 9 blocks away is not touched.
     */
    public static void glazedLampGleamRepelsWithinEightBlocks(GameTestHelper helper) {
        cage(helper);
        GlazedLampBlockEntity lamp = lamp(helper, gleam(1), true);
        Mob near = zombie(helper, new BlockPos(7, 2, 3));
        Mob edge = zombie(helper, new BlockPos(3, 2, 10));
        Mob far = zombie(helper, new BlockPos(3, 2, 12));
        Vec3 nearBefore = near.getDeltaMovement();
        Vec3 edgeBefore = edge.getDeltaMovement();
        Vec3 farBefore = far.getDeltaMovement();

        tick(helper, lamp);

        helper.assertTrue(outwardPush(helper, near, nearBefore) > 0.0, "A zombie 4 blocks from one Gleam lamp should be pushed");
        helper.assertTrue(outwardPush(helper, edge, edgeBefore) > 0.0, "A zombie 7 blocks from one Gleam lamp should be pushed");
        helper.assertTrue(far.getDeltaMovement().equals(farBefore), "A zombie 9 blocks from one Gleam lamp is out of range, velocity "
                + far.getDeltaMovement());
        helper.succeed();
    }

    /**
     * Two Gleam reach 10 blocks: the zombie 9 blocks away is pushed, and the one 11 blocks away is not.
     */
    public static void glazedLampGleamTwoRepelsWithinTenBlocks(GameTestHelper helper) {
        cage(helper);
        GlazedLampBlockEntity lamp = lamp(helper, gleam(2), true);
        Mob inside = zombie(helper, new BlockPos(12, 2, 3));
        Mob outside = zombie(helper, new BlockPos(3, 2, 14));
        Vec3 insideBefore = inside.getDeltaMovement();
        Vec3 outsideBefore = outside.getDeltaMovement();

        tick(helper, lamp);

        helper.assertTrue(outwardPush(helper, inside, insideBefore) > 0.0, "A zombie 9 blocks from two Gleam should be pushed");
        helper.assertTrue(outside.getDeltaMovement().equals(outsideBefore), "A zombie 11 blocks from two Gleam is out of range");
        helper.succeed();
    }

    /**
     * An unlit lamp repels nothing, even with Gleam: the zombie 4 blocks away is not touched.
     */
    public static void glazedLampUnlitDoesNotRepel(GameTestHelper helper) {
        cage(helper);
        GlazedLampBlockEntity lamp = lamp(helper, gleam(1), false);
        Mob near = zombie(helper, new BlockPos(7, 2, 3));
        Vec3 before = near.getDeltaMovement();

        tick(helper, lamp);

        helper.assertTrue(near.getDeltaMovement().equals(before), "An unlit Gleam lamp should not push, velocity " + near.getDeltaMovement());
        helper.succeed();
    }

    /**
     * A lit lamp without Gleam, with Ash only, repels nothing.
     */
    public static void glazedLampWithoutGleamDoesNotRepel(GameTestHelper helper) {
        cage(helper);
        GlazedLampBlockEntity lamp = lamp(helper, new Imbuement(List.of(new Link(PrincipleRegistry.ASH, 1))), true);
        Mob near = zombie(helper, new BlockPos(7, 2, 3));
        Vec3 before = near.getDeltaMovement();

        tick(helper, lamp);

        helper.assertTrue(near.getDeltaMovement().equals(before), "A lamp without Gleam should not push, velocity " + near.getDeltaMovement());
        helper.succeed();
    }

    /**
     * Neither a boss nor a passive mob is repelled. The elder guardian (tagged not repellable) is 4 blocks away and the cow 2 blocks away,
     * both in range.
     */
    public static void glazedLampDoesNotRepelTaggedOrPassiveMobs(GameTestHelper helper) {
        cage(helper);
        GlazedLampBlockEntity lamp = lamp(helper, gleam(1), true);
        Mob guardian = still(helper.spawnWithNoFreeWill(EntityType.ELDER_GUARDIAN, new BlockPos(7, 2, 3)));
        Mob cow = still(helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(3, 2, 5)));
        Vec3 guardianBefore = guardian.getDeltaMovement();
        Vec3 cowBefore = cow.getDeltaMovement();

        tick(helper, lamp);

        helper.assertTrue(guardian.getDeltaMovement().equals(guardianBefore), "An elder guardian should not be pushed, velocity " + guardian.getDeltaMovement());
        helper.assertTrue(cow.getDeltaMovement().equals(cowBefore), "A cow should not be pushed, velocity " + cow.getDeltaMovement());
        helper.succeed();
    }

    /**
     * A zombie riding a chicken is not pushed, and the chicken is not hostile, so neither moves.
     */
    public static void glazedLampDoesNotPushRiders(GameTestHelper helper) {
        cage(helper);
        GlazedLampBlockEntity lamp = lamp(helper, gleam(1), true);
        Mob chicken = still(helper.spawnWithNoFreeWill(EntityType.CHICKEN, new BlockPos(7, 2, 3)));
        Zombie rider = still(helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(7, 2, 3)));
        rider.startRiding(chicken, true, false);
        Vec3 riderBefore = rider.getDeltaMovement();
        Vec3 chickenBefore = chicken.getDeltaMovement();

        tick(helper, lamp);

        helper.assertTrue(rider.getDeltaMovement().equals(riderBefore), "A rider should not be pushed, velocity " + rider.getDeltaMovement());
        helper.assertTrue(chicken.getDeltaMovement().equals(chickenBefore), "A chicken should not be pushed, velocity " + chicken.getDeltaMovement());
        helper.succeed();
    }

    /**
     * Projectiles are not deflected: an arrow in range keeps its velocity.
     */
    public static void glazedLampDoesNotDeflectArrows(GameTestHelper helper) {
        cage(helper);
        GlazedLampBlockEntity lamp = lamp(helper, gleam(1), true);
        Entity arrow = helper.spawn(EntityType.ARROW, new BlockPos(7, 3, 3));
        Vec3 before = arrow.getDeltaMovement();

        tick(helper, lamp);

        helper.assertTrue(arrow.getDeltaMovement().equals(before), "An arrow should not be deflected, velocity " + arrow.getDeltaMovement());
        helper.succeed();
    }

    /**
     * A player in range is not pushed: players are never repelled.
     */
    public static void glazedLampDoesNotPushPlayers(GameTestHelper helper) {
        cage(helper);
        GlazedLampBlockEntity lamp = lamp(helper, gleam(1), true);
        Player player = MockPlayers.serverPlayer(helper);
        BlockPos spot = helper.absolutePos(new BlockPos(7, 2, 3));
        player.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        Vec3 before = player.getDeltaMovement();

        tick(helper, lamp);

        helper.assertTrue(player.getDeltaMovement().equals(before), "A player should not be pushed, velocity " + player.getDeltaMovement());
        helper.succeed();
    }

    /**
     * A zombie right at the lamp's centre has no direction to be pushed in. It takes a random one: its velocity changes and stays finite.
     */
    public static void glazedLampRepelHandlesMobAtTheCentre(GameTestHelper helper) {
        cage(helper);
        GlazedLampBlockEntity lamp = lamp(helper, gleam(1), true);
        Mob centred = zombie(helper, new BlockPos(3, 3, 3));
        Vec3 before = centred.getDeltaMovement();

        tick(helper, lamp);

        Vec3 after = centred.getDeltaMovement();
        helper.assertTrue(Double.isFinite(after.x) && Double.isFinite(after.y) && Double.isFinite(after.z),
                "A mob at the lamp should get a finite velocity, got " + after);
        helper.assertTrue(after.subtract(before).horizontalDistance() > 0.0, "A mob at the lamp should be pushed away, velocity " + after);
        helper.succeed();
    }

    /**
     * A zombie with its AI on, targeting a player that stands beside the lamp, walks in from 10 blocks. The lit lamp keeps it out: over
     * {@link #CHASE_TICKS} ticks its closest approach to the lamp stays beyond {@link #KEPT_OUT}.
     */
    public static void glazedLampKeepsZombieOut(GameTestHelper helper) {
        chase(helper, EntityType.ZOMBIE, false, true);
    }

    /**
     * Control of {@link #glazedLampKeepsZombieOut}: the same chase with the lamp unlit. The zombie reaches the bait beside the lamp, so the
     * first test measures the lamp and not the chase.
     */
    public static void glazedLampUnlitLetsZombieIn(GameTestHelper helper) {
        chase(helper, EntityType.ZOMBIE, false, false);
    }

    /**
     * A baby zombie walks 1.5 times as fast as a zombie, so the lit lamp must keep it out too.
     */
    public static void glazedLampKeepsBabyZombieOut(GameTestHelper helper) {
        chase(helper, EntityType.ZOMBIE, true, true);
    }

    /**
     * Control of {@link #glazedLampKeepsBabyZombieOut}: the unlit lamp lets the baby zombie in.
     */
    public static void glazedLampUnlitLetsBabyZombieIn(GameTestHelper helper) {
        chase(helper, EntityType.ZOMBIE, true, false);
    }

    /**
     * A spider walks at 0.30 per tick, and climbs walls, so the lit lamp must keep it out too.
     */
    public static void glazedLampKeepsSpiderOut(GameTestHelper helper) {
        chase(helper, EntityType.SPIDER, false, true);
    }

    /**
     * Control of {@link #glazedLampKeepsSpiderOut}: the unlit lamp lets the spider in.
     */
    public static void glazedLampUnlitLetsSpiderIn(GameTestHelper helper) {
        chase(helper, EntityType.SPIDER, false, false);
    }

    /**
     * A zombie already inside the range, 2 blocks from the lamp, is moved out of most of the range: after {@link #SETTLE_TICKS} it stays
     * beyond {@link #KEPT_OUT}.
     */
    public static void glazedLampMovesMobInsideOut(GameTestHelper helper) {
        cage(helper);
        lamp(helper, gleam(1), true);
        Mob zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(5, 2, 3));
        Vec3 centre = Vec3.atCenterOf(helper.absolutePos(LAMP));
        double start = horizontalDistance(zombie.position(), centre);

        track(helper, zombie, centre, SETTLE_TICKS, SETTLE_TICKS + 40, (closest, now) -> {
            LOG.info("[glazed lamp] zombie inside: start {} blocks, closest after settle {} blocks, now {} blocks",
                    start, closest, horizontalDistance(zombie.position(), centre));
            helper.assertTrue(closest > KEPT_OUT, "A zombie 2 blocks from a lit Gleam lamp should be moved out, its closest distance after the settle "
                    + closest);
            helper.succeed();
        });
    }

    /**
     * The lamp keeps the chase of a mob with its AI on, measured over {@link #CHASE_TICKS} ticks. Lit, the mob must stay beyond
     * {@link #KEPT_OUT}; unlit, it must reach within {@link #REACHES} of the lamp, so the chase itself is real.
     */
    private static void chase(GameTestHelper helper, EntityType<? extends Mob> type, boolean baby, boolean lit) {
        // Two blocks of headroom, as the golem is 2.7 tall: the cage is taller than the default one, still within the structure
        LibationGameTests.cage(helper, new BlockPos(1, 1, 1), new BlockPos(15, 5, 15));
        lamp(helper, gleam(1), lit);
        // The bait is an iron golem beside the lamp: zombies and spiders sense it as a target, and it is not hostile, so the lamp does not move
        // it. It has no AI, so it only stands there and takes the blows. A player would be the usual bait, but a mock player is not in the
        // level's player list, so no mob senses it.
        IronGolem bait = still(helper.spawn(EntityType.IRON_GOLEM, new BlockPos(4, 2, 3)));
        Mob mob = helper.spawn(type, new BlockPos(13, 2, 3));
        if (baby && mob instanceof Zombie zombie) {
            zombie.setBaby(true);
        }
        Vec3 centre = Vec3.atCenterOf(helper.absolutePos(LAMP));
        String name = (baby ? "baby " : "") + type.getDescriptionId().replace("entity.minecraft.", "") + (lit ? " lit" : " unlit");

        track(helper, mob, centre, SETTLE_TICKS, CHASE_TICKS, (closest, now) -> {
            LOG.info("[glazed lamp] chase {}: closest {} blocks over {} ticks, now {} blocks", name, closest, CHASE_TICKS,
                    horizontalDistance(mob.position(), centre));
            helper.assertTrue(mob.getTarget() == bait, name + " should target the bait at the end of the chase, target is " + mob.getTarget());
            if (lit) {
                helper.assertTrue(closest > KEPT_OUT, name + " should be kept beyond " + KEPT_OUT + " blocks of the lamp, its closest distance was "
                        + closest);
            } else {
                helper.assertTrue(closest < REACHES, name + " should reach the bait by the unlit lamp, its closest distance was " + closest);
            }
            helper.succeed();
        });
    }

    /**
     * Samples the horizontal distance of the mob from the centre every tick, from tick {@code from} to {@code until}. The closest distance
     * is handed to the done callback, with the tick count.
     */
    private static void track(GameTestHelper helper, Mob mob, Vec3 centre, int from, int until, java.util.function.BiConsumer<Double, Integer> done) {
        double[] closest = {Double.MAX_VALUE};
        trackStep(helper, mob, centre, 0, from, until, closest, done);
    }

    private static void trackStep(GameTestHelper helper, Mob mob, Vec3 centre, int tick, int from, int until, double[] closest,
                                  java.util.function.BiConsumer<Double, Integer> done) {
        if (tick >= from) {
            closest[0] = Math.min(closest[0], horizontalDistance(mob.position(), centre));
        }
        if (tick >= until) {
            done.accept(closest[0], tick);
            return;
        }
        helper.runAfterDelay(1, () -> trackStep(helper, mob, centre, tick + 1, from, until, closest, done));
    }

    /**
     * A placed Sunfire Lamp starts lit at light 15. A right-click with an empty hand switches it off, and an unlit lamp emits no light.
     * The next right-click switches it on again.
     */
    public static void sunfireLampRightClickToggles(GameTestHelper helper) {
        helper.setBlock(LAMP, BlockRegistry.SUNFIRE_LAMP.get().defaultBlockState());
        Player player = MockPlayers.serverPlayer(helper);
        helper.assertTrue(helper.getBlockState(LAMP).getValue(BlockStateProperties.LIT), "A placed Sunfire Lamp should start lit");
        helper.assertTrue(helper.getBlockState(LAMP).getLightEmission() == SunfireLampBlock.LIGHT_LEVEL,
                "A lit Sunfire Lamp should emit light 15, got " + helper.getBlockState(LAMP).getLightEmission());

        clickLamp(helper, player);
        helper.assertTrue(!helper.getBlockState(LAMP).getValue(BlockStateProperties.LIT), "A right-click should switch the Sunfire Lamp off");
        helper.assertTrue(helper.getBlockState(LAMP).getLightEmission() == 0,
                "An unlit Sunfire Lamp should emit no light, got " + helper.getBlockState(LAMP).getLightEmission());

        clickLamp(helper, player);
        helper.assertTrue(helper.getBlockState(LAMP).getValue(BlockStateProperties.LIT), "A second right-click should switch the Sunfire Lamp on again");
        helper.assertTrue(helper.getBlockState(LAMP).getLightEmission() == SunfireLampBlock.LIGHT_LEVEL,
                "A lit Sunfire Lamp should emit light 15 again, got " + helper.getBlockState(LAMP).getLightEmission());
        helper.succeed();
    }

    /**
     * A lit Sunfire Lamp burns the undead within 4 blocks as if in daylight. The zombie 4 blocks away catches fire, and the one 9 blocks
     * away does not.
     */
    public static void sunfireLampBurnsUndeadInRange(GameTestHelper helper) {
        cage(helper);
        sunfireLamp(helper, true);
        Zombie near = zombie(helper, new BlockPos(7, 2, 3));
        Zombie far = zombie(helper, new BlockPos(12, 2, 3));

        whenTrue(helper, near::isOnFire, 0, BURN_WAIT_TICKS, () -> state(helper, near, "near"), () -> {
            helper.assertTrue(!far.isOnFire(), "A zombie 9 blocks from a Sunfire Lamp should not burn");
            helper.succeed();
        });
    }

    /**
     * The undead burn at night too: the same lamp, in the midnight of its batch, where the vanilla {@code monsters_burn} attribute is off. The
     * test checks the attribute is off at the zombie first, so it proves the lamp burns without it.
     */
    public static void sunfireLampBurnsUndeadAtNight(GameTestHelper helper) {
        cage(helper);
        long clock = helper.getLevel().getOverworldClockTime();
        helper.assertTrue(clock >= 13000 && clock < 23000, "The test should run at night, the clock is " + clock);
        sunfireLamp(helper, true);
        Zombie zombie = zombie(helper, new BlockPos(7, 2, 3));
        helper.assertTrue(!helper.getLevel().environmentAttributes().getValue(EnvironmentAttributes.MONSTERS_BURN, zombie.position()),
                "The night should switch the monsters_burn attribute off at the zombie");

        whenTrue(helper, zombie::isOnFire, 0, BURN_WAIT_TICKS, () -> state(helper, zombie, "night"), () -> {
            helper.succeed();
        });
    }

    /**
     * A Glazed Lamp imbued with an Exalted principle and Ash no longer burns the undead: that role moved to the Sunfire Lamp.
     */
    public static void glazedLampExaltedAshDoesNotBurnUndead(GameTestHelper helper) {
        cage(helper);
        lamp(helper, tierTwoAsh(), true);
        Zombie zombie = zombie(helper, new BlockPos(7, 2, 3));

        helper.runAfterDelay(300, () -> {
            helper.assertTrue(!zombie.isOnFire(), "A Glazed Lamp with Exalted and Ash should not burn the undead");
            helper.succeed();
        });
    }

    /**
     * A helmet protects the zombie from the sun of a Sunfire Lamp: the helmet takes wear, and the zombie does not catch fire.
     */
    public static void sunfireLampHelmetProtects(GameTestHelper helper) {
        cage(helper);
        sunfireLamp(helper, true);
        Zombie zombie = zombie(helper, new BlockPos(7, 2, 3));
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));

        whenTrue(helper, () -> zombie.getItemBySlot(EquipmentSlot.HEAD).getDamageValue() > 0, 0, BURN_WAIT_TICKS,
                () -> state(helper, zombie, "helmeted"), () -> {
                    helper.assertTrue(!zombie.isOnFire(), "A zombie with a helmet should not catch fire from the Sunfire Lamp");
                    helper.succeed();
                });
    }

    /**
     * The Sunfire Lamp burns only while lit: an unlit lamp burns nothing, for 300 ticks.
     */
    public static void sunfireLampUnlitDoesNotBurn(GameTestHelper helper) {
        cage(helper);
        sunfireLamp(helper, false);
        Zombie zombie = zombie(helper, new BlockPos(7, 2, 3));

        helper.runAfterDelay(300, () -> {
            helper.assertTrue(!zombie.isOnFire(), "An unlit Sunfire Lamp should not burn the undead");
            helper.succeed();
        });
    }

    /**
     * Under a roof, a lit Sunfire Lamp gives a nearby Celestial Collector a Solar ray, while an unlit Sunfire Lamp or a lit Glazed Lamp
     * imbued with Exalted Faience and Ash does not.
     */
    public static void sunfireLampPowersCollectorAndGlazedLampDoesNot(GameTestHelper helper) {
        BlockPos collectorPos = new BlockPos(5, 2, 5);
        helper.setBlock(collectorPos, BlockRegistry.CELESTIAL_COLLECTOR.get());
        helper.setBlock(collectorPos.above(), Blocks.STONE);
        CelestialCollectorBlockEntity collector = helper.getBlockEntity(collectorPos, CelestialCollectorBlockEntity.class);
        ServerLevel level = helper.getLevel();
        BlockPos lampPos = collectorPos.north();

        GreatWorkGameTests.awaitNoSky(helper, List.of(collectorPos), () -> {
            helper.setBlock(lampPos, BlockRegistry.SUNFIRE_LAMP.get().defaultBlockState().setValue(BlockStateProperties.LIT, true));
            helper.assertTrue(collector.currentSkyLight(level) == SkyLightKind.SOLAR,
                    "A lit Sunfire Lamp should give the collector SOLAR light, got " + collector.currentSkyLight(level));

            helper.setBlock(lampPos, BlockRegistry.SUNFIRE_LAMP.get().defaultBlockState().setValue(BlockStateProperties.LIT, false));
            helper.assertTrue(collector.currentSkyLight(level) == SkyLightKind.NONE,
                    "An unlit Sunfire Lamp should give the collector NONE, got " + collector.currentSkyLight(level));

            helper.setBlock(lampPos, BlockRegistry.GLAZED_LAMP.get().defaultBlockState().setValue(BlockStateProperties.LIT, true));
            GlazedLampBlockEntity glazed = helper.getBlockEntity(lampPos, GlazedLampBlockEntity.class);
            glazed.setImbuement(new Imbuement(List.of(new Link(PrincipleRegistry.FAIENCE, 1), new Link(PrincipleRegistry.ASH, 1))));
            helper.assertTrue(collector.currentSkyLight(level) == SkyLightKind.NONE,
                    "A Glazed Lamp with Faience and Ash should not power the collector, got " + collector.currentSkyLight(level));
            helper.succeed();
        });
    }

    /**
     * A nearby lit lamp overrides open-sky sunlight and updates immediately via placement, toggle, and removal events.
     */
    public static void sunfireLampOverridesSkyAndUpdatesOnEvents(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos collectorPos = new BlockPos(5, 2, 5);
        helper.setBlock(collectorPos, BlockRegistry.CELESTIAL_COLLECTOR.get());
        CelestialCollectorBlockEntity collector = helper.getBlockEntity(collectorPos, CelestialCollectorBlockEntity.class);
        helper.assertTrue(level.canSeeSky(helper.absolutePos(collectorPos).above()),
                "Test collector should have open sky access");
        helper.assertTrue(collector.currentSkyLight(level) == SkyLightKind.SOLAR,
                "Open-sky collector during day should be SOLAR, got " + collector.currentSkyLight(level));
        helper.assertTrue(Math.abs(collector.currentIntensity(level, SkyLightKind.SOLAR) - 1.0F) < 1.0E-4F,
                "Open-sky daytime solar intensity should be 1.0, got " + collector.currentIntensity(level, SkyLightKind.SOLAR));

        // Moonveil at exact corner of range (±3 horizontal, +2 vertical) overrides day sky
        BlockPos farMoonPos = collectorPos.offset(3, 2, 0);
        helper.setBlock(farMoonPos, BlockRegistry.MOONVEIL_LAMP.get().defaultBlockState().setValue(BlockStateProperties.LIT, true));
        helper.assertTrue(collector.currentSkyLight(level) == SkyLightKind.LUNAR,
                "Lit Moonveil Lamp at range edge should override day sky, got " + collector.currentSkyLight(level));
        helper.assertTrue(Math.abs(collector.currentIntensity(level, SkyLightKind.LUNAR) - 0.65F) < 1.0E-4F,
                "Moonveil Lamp intensity should be 0.65, got " + collector.currentIntensity(level, SkyLightKind.LUNAR));

        // Verify update tag carries lamp_sky and restores on load
        CompoundTag tag = collector.getUpdateTag(level.registryAccess());
        CelestialCollectorBlockEntity client = new CelestialCollectorBlockEntity(helper.absolutePos(collectorPos),
                BlockRegistry.CELESTIAL_COLLECTOR.get().defaultBlockState());
        try (ProblemReporter.ScopedCollector problems = new ProblemReporter.ScopedCollector(LOG)) {
            client.loadWithComponents(TagValueInput.create(problems, level.registryAccess(), tag));
        }
        helper.assertTrue(client.lampSkyLight(level) == SkyLightKind.LUNAR || "lunar".equals(tag.getStringOr("lamp_sky", "")),
                "Update tag should carry lamp_sky=lunar, got " + tag);

        // Toggle Moonveil off -> reverts to natural sky
        helper.setBlock(farMoonPos, BlockRegistry.MOONVEIL_LAMP.get().defaultBlockState().setValue(BlockStateProperties.LIT, false));
        helper.assertTrue(collector.currentSkyLight(level) == SkyLightKind.SOLAR,
                "Unlit Moonveil Lamp should revert to day sky, got " + collector.currentSkyLight(level));
        helper.assertTrue(Math.abs(collector.currentIntensity(level, SkyLightKind.SOLAR) - 1.0F) < 1.0E-4F,
                "Reverted day sky intensity should be 1.0, got " + collector.currentIntensity(level, SkyLightKind.SOLAR));

        // Toggle Moonveil back on -> LUNAR
        helper.setBlock(farMoonPos, BlockRegistry.MOONVEIL_LAMP.get().defaultBlockState().setValue(BlockStateProperties.LIT, true));
        helper.assertTrue(collector.currentSkyLight(level) == SkyLightKind.LUNAR,
                "Re-lit Moonveil Lamp should override day sky again, got " + collector.currentSkyLight(level));

        // Closer Sunfire Lamp wins over farther Moonveil Lamp
        BlockPos nearSunPos = collectorPos.north();
        helper.setBlock(nearSunPos, BlockRegistry.SUNFIRE_LAMP.get().defaultBlockState().setValue(BlockStateProperties.LIT, true));
        helper.assertTrue(collector.currentSkyLight(level) == SkyLightKind.SOLAR,
                "Closer Sunfire Lamp should beat farther Moonveil Lamp, got " + collector.currentSkyLight(level));
        helper.assertTrue(Math.abs(collector.currentIntensity(level, SkyLightKind.SOLAR) - 0.80F) < 1.0E-4F,
                "Sunfire Lamp intensity should be 0.80 even outdoors, got " + collector.currentIntensity(level, SkyLightKind.SOLAR));

        // Break Sunfire Lamp -> falls back to farther Moonveil Lamp
        level.destroyBlock(helper.absolutePos(nearSunPos), false);
        helper.assertTrue(collector.currentSkyLight(level) == SkyLightKind.LUNAR,
                "Removing closer Sunfire Lamp should fall back to Moonveil Lamp, got " + collector.currentSkyLight(level));

        // Break Moonveil Lamp -> reverts to natural sky
        level.destroyBlock(helper.absolutePos(farMoonPos), false);
        helper.assertTrue(collector.currentSkyLight(level) == SkyLightKind.SOLAR,
                "Removing all lamps should revert to natural sky, got " + collector.currentSkyLight(level));
        helper.assertTrue(Math.abs(collector.currentIntensity(level, SkyLightKind.SOLAR) - 1.0F) < 1.0E-4F,
                "After removing all lamps intensity should be 1.0, got " + collector.currentIntensity(level, SkyLightKind.SOLAR));

        // Out-of-range Moonveil Lamp (dx = 4) has no effect
        helper.setBlock(collectorPos.offset(4, 0, 0), BlockRegistry.MOONVEIL_LAMP.get().defaultBlockState().setValue(BlockStateProperties.LIT, true));
        helper.assertTrue(collector.currentSkyLight(level) == SkyLightKind.SOLAR,
                "Out-of-range Moonveil Lamp should not affect collector, got " + collector.currentSkyLight(level));
        helper.succeed();
    }

    /**
     * Under open midnight sky (LUNAR), a lit Sunfire Lamp within range overrides it to SOLAR (0.80) and breaking it reverts to LUNAR.
     */
    public static void sunfireLampOverridesNightSky(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos collectorPos = new BlockPos(5, 2, 5);
        helper.setBlock(collectorPos, BlockRegistry.CELESTIAL_COLLECTOR.get());
        CelestialCollectorBlockEntity collector = helper.getBlockEntity(collectorPos, CelestialCollectorBlockEntity.class);
        helper.assertTrue(level.canSeeSky(helper.absolutePos(collectorPos).above()),
                "Test collector should have open sky access");
        helper.assertTrue(collector.currentSkyLight(level) == SkyLightKind.LUNAR,
                "Open-sky collector at midnight should be LUNAR, got " + collector.currentSkyLight(level));

        BlockPos sunPos = collectorPos.north();
        helper.setBlock(sunPos, BlockRegistry.SUNFIRE_LAMP.get().defaultBlockState().setValue(BlockStateProperties.LIT, true));
        helper.assertTrue(collector.currentSkyLight(level) == SkyLightKind.SOLAR,
                "Lit Sunfire Lamp should override midnight LUNAR sky, got " + collector.currentSkyLight(level));
        helper.assertTrue(Math.abs(collector.currentIntensity(level, SkyLightKind.SOLAR) - 0.80F) < 1.0E-4F,
                "Sunfire Lamp intensity at night should be 0.80, got " + collector.currentIntensity(level, SkyLightKind.SOLAR));

        level.destroyBlock(helper.absolutePos(sunPos), false);
        helper.assertTrue(collector.currentSkyLight(level) == SkyLightKind.LUNAR,
                "Breaking Sunfire Lamp at midnight should revert to LUNAR, got " + collector.currentSkyLight(level));
        helper.succeed();
    }

    /**
     * The name of each type, from the item stack: the base lamp with no extra principles, Warding and Greater Warding for one and two
     * Gleam, Kiln and Greater Kiln for one and two Ash, and Warding Kiln for both by datapack. An Exalted principle (Alabaster, which
     * carries Gleam) with Ash resolves to Warding Kiln now that the Sunfire Lamp is its own block. The names are checked by their
     * translation key, which the dedicated server does not need a language for.
     */
    public static void glazedLampNamesByType(GameTestHelper helper) {
        expectName(helper, null, "block.principiamagica.glazed_lamp");
        expectName(helper, gleam(1), "block.principiamagica.glazed_lamp.warding");
        expectName(helper, gleam(2), "block.principiamagica.glazed_lamp.greater_warding");
        expectName(helper, ash(1), "block.principiamagica.glazed_lamp.kiln");
        expectName(helper, ash(2), "block.principiamagica.glazed_lamp.greater_kiln");
        expectName(helper, new Imbuement(List.of(new Link(PrincipleRegistry.GLEAM, 1), new Link(PrincipleRegistry.ASH, 1))),
                "block.principiamagica.glazed_lamp.warding_kiln");
        expectName(helper, tierTwoAsh(), "block.principiamagica.glazed_lamp.warding_kiln");
        helper.succeed();
    }

    /**
     * The summary line of each type, from the item stack: the key of the type's name with the tooltip suffix, so a name and its summary
     * stay parallel. A lamp shows no imbuement lines, so its tooltip names no principle and shows only this one line.
     */
    public static void glazedLampTooltipByType(GameTestHelper helper) {
        expectSummary(helper, null, "block.principiamagica.glazed_lamp.tooltip");
        expectSummary(helper, gleam(1), "block.principiamagica.glazed_lamp.warding.tooltip");
        expectSummary(helper, gleam(2), "block.principiamagica.glazed_lamp.greater_warding.tooltip");
        expectSummary(helper, ash(1), "block.principiamagica.glazed_lamp.kiln.tooltip");
        expectSummary(helper, ash(2), "block.principiamagica.glazed_lamp.greater_kiln.tooltip");
        expectSummary(helper, new Imbuement(List.of(new Link(PrincipleRegistry.GLEAM, 1), new Link(PrincipleRegistry.ASH, 1))),
                "block.principiamagica.glazed_lamp.warding_kiln.tooltip");
        expectSummary(helper, tierTwoAsh(), "block.principiamagica.glazed_lamp.warding_kiln.tooltip");
        helper.assertTrue(!ItemRegistry.GLAZED_LAMP.get().showsImbuementLines(lampStack(gleam(1))),
                "A lamp should show no imbuement lines");
        helper.succeed();
    }

    /**
     * An anvil name wins over the name of the type, as on any item: a renamed lamp shows its own name in the inventory.
     */
    public static void glazedLampAnvilNameWins(GameTestHelper helper) {
        ItemStack stack = lampStack(gleam(1));
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Mine"));
        helper.assertTrue(stack.getHoverName().getString().equals("Mine"), "A renamed lamp should show its name, got " + stack.getHoverName().getString());
        helper.succeed();
    }

    /**
     * The stack a pick of a placed lamp gives, and the stack Jade names the lamp by, carries the lamp's extra principles: its name is the
     * name of its type. The lamp block entity names the same type, which the crosshair HUD titles the lamp with.
     */
    public static void glazedLampPickNamesPlacedLamp(GameTestHelper helper) {
        GlazedLampBlockEntity lamp = lamp(helper, ash(1), true);
        helper.assertTrue(lamp.type() == LampType.KILN, "A placed Ash lamp should be a Kiln Lamp, got " + lamp.type());
        ItemStack picked = helper.getBlockState(LAMP).getCloneItemStack(helper.getLevel(), helper.absolutePos(LAMP), false);
        helper.assertTrue(ash(1).equals(picked.get(DataComponentRegistry.IMBUEMENT.get())),
                "A pick of the lamp should carry its imbuement, got " + picked.get(DataComponentRegistry.IMBUEMENT.get()));
        expectKey(helper, picked.getItem().getName(picked), "block.principiamagica.glazed_lamp.kiln");
        helper.succeed();
    }

    /**
     * A lamp keeps its type when it is broken and picked up, and when it is placed again: its extra principles come back with the item.
     */
    public static void glazedLampKeepsTypeWhenBrokenAndPickedUp(GameTestHelper helper) {
        lamp(helper, gleam(2), true);
        BlockPos absolute = helper.absolutePos(LAMP);

        // The helper's destroyBlock does not drop the loot, so the level breaks the block with its drops
        helper.getLevel().destroyBlock(absolute, true);
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(absolute).inflate(2));
        helper.assertTrue(drops.size() == 1 && drops.getFirst().getItem().is(ItemRegistry.GLAZED_LAMP.get()),
                "Breaking the lamp should drop one lamp item, dropped " + drops.size() + " entities");
        ItemStack item = drops.getFirst().getItem().copy();
        drops.getFirst().discard();
        helper.assertTrue(gleam(2).equals(item.get(DataComponentRegistry.IMBUEMENT.get())),
                "The dropped lamp should keep its extra principles, got " + item.get(DataComponentRegistry.IMBUEMENT.get()));
        expectKey(helper, item.getItem().getName(item), "block.principiamagica.glazed_lamp.greater_warding");

        // A solid floor under the lamp: the lamp is placed on top of the clicked block, an air block would be replaced instead
        BlockPos floor = absolute.below();
        helper.getLevel().setBlock(floor, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        Player player = MockPlayers.serverPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, item);
        item.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(floor), Direction.UP, floor, false)));

        BlockEntity placed = helper.getLevel().getBlockEntity(absolute);
        helper.assertTrue(placed instanceof GlazedLampBlockEntity, "Placing the lamp item should place a lamp");
        helper.assertTrue(((GlazedLampBlockEntity) placed).type() == LampType.GREATER_WARDING,
                "The placed lamp should keep its type, got " + ((GlazedLampBlockEntity) placed).type());
        helper.succeed();
    }

    /**
     * Checks the name of a lamp stack with the given extra principles, by its translation key.
     */
    private static void expectName(GameTestHelper helper, Imbuement imbuement, String key) {
        expectKey(helper, lampStack(imbuement).getHoverName(), key);
    }

    /**
     * Checks the summary line key of a lamp stack with the given extra principles.
     */
    private static void expectSummary(GameTestHelper helper, Imbuement imbuement, String key) {
        String actual = ItemRegistry.GLAZED_LAMP.get().summaryKey(lampStack(imbuement));
        helper.assertTrue(key.equals(actual), "The lamp should have the summary " + key + ", got " + actual);
    }

    private static void expectKey(GameTestHelper helper, Component name, String key) {
        String actual = name.getContents() instanceof TranslatableContents translatable ? translatable.getKey() : "not translatable: " + name;
        helper.assertTrue(key.equals(actual), "The lamp should be named " + key + ", got " + actual);
    }

    /**
     * A lamp item stack with the extra principles as its imbuement, or without any for null.
     */
    private static ItemStack lampStack(Imbuement imbuement) {
        ItemStack stack = new ItemStack(ItemRegistry.GLAZED_LAMP.get());
        if (imbuement != null) {
            stack.set(DataComponentRegistry.IMBUEMENT.get(), imbuement);
        }
        return stack;
    }

    private static Imbuement ash(int multiplicity) {
        return new Imbuement(List.of(new Link(PrincipleRegistry.ASH, multiplicity)));
    }

        /**
     * Walls the test area in with stone, a floor and a roof, so no sunlight reaches the mobs, and the lamp's own light is the only light.
     */
    private static void cage(GameTestHelper helper) {
        LibationGameTests.cage(helper, new BlockPos(1, 1, 1), new BlockPos(15, 4, 15));
    }

    /**
     * Places a Sunfire Lamp at {@link #LAMP}, lit or unlit.
     */
    private static void sunfireLamp(GameTestHelper helper, boolean lit) {
        helper.setBlock(LAMP, BlockRegistry.SUNFIRE_LAMP.get().defaultBlockState().setValue(BlockStateProperties.LIT, lit));
    }

    /**
     * Places a lamp at {@link #LAMP} with the imbuement, lit or unlit.
     */
    private static GlazedLampBlockEntity lamp(GameTestHelper helper, Imbuement imbuement, boolean lit) {
        helper.setBlock(LAMP, BlockRegistry.GLAZED_LAMP.get().defaultBlockState().setValue(BlockStateProperties.LIT, lit));
        BlockEntity blockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(LAMP));
        helper.assertTrue(blockEntity instanceof GlazedLampBlockEntity, "A glazed lamp should be at " + LAMP);
        GlazedLampBlockEntity lamp = (GlazedLampBlockEntity) blockEntity;
        lamp.setImbuement(imbuement);
        return lamp;
    }

    /**
     * Runs one server tick of the lamp, as the game does it.
     */
    private static void tick(GameTestHelper helper, GlazedLampBlockEntity lamp) {
        BlockPos pos = helper.absolutePos(LAMP);
        GlazedLampBlockEntity.tick(helper.getLevel(), pos, helper.getLevel().getBlockState(pos), lamp);
    }

    private static Imbuement gleam(int multiplicity) {
        return new Imbuement(List.of(new Link(PrincipleRegistry.GLEAM, multiplicity)));
    }

    /**
     * A tier 2 imbuement: an Exalted principle, Alabaster, with one Ash link.
     */
    private static Imbuement tierTwoAsh() {
        return new Imbuement(List.of(new Link(PrincipleRegistry.ALABASTER, 1), new Link(PrincipleRegistry.ASH, 1)));
    }

    /**
     * A zombie that stands still: its AI is off, so only the lamp can move it or set it on fire.
     */
    private static Zombie zombie(GameTestHelper helper, BlockPos pos) {
        return still(helper.spawnWithNoFreeWill(EntityType.ZOMBIE, pos));
    }

    /**
     * Turns the AI of the mob off. Without it a mob walks on its own, and a walking mob can leave the range of the lamp, so the test would
     * not measure the lamp.
     */
    private static <T extends Mob> T still(T mob) {
        mob.setNoAi(true);
        return mob;
    }

    /**
     * @return the change of the velocity of the mob since the given velocity, along the horizontal direction from the lamp to the mob before
     * the change. Positive means outward.
     */
    private static double outwardPush(GameTestHelper helper, Mob mob, Vec3 before) {
        Vec3 center = Vec3.atCenterOf(helper.absolutePos(LAMP));
        double dx = mob.getX() - center.x;
        double dz = mob.getZ() - center.z;
        double length = Math.sqrt(dx * dx + dz * dz);
        Vec3 change = mob.getDeltaMovement().subtract(before);
        return (change.x * dx + change.z * dz) / length;
    }

    /**
     * @return the horizontal distance between the position and the centre, in blocks.
     */
    private static double horizontalDistance(Vec3 position, Vec3 centre) {
        double dx = position.x - centre.x;
        double dz = position.z - centre.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    /**
     * Runs the success once the condition holds, checked every tick. Fails if it does not hold within the limit, and the message of the
     * failure gives the state of the mob.
     */
    private static void whenTrue(GameTestHelper helper, BooleanSupplier condition, int waited, int limit, Supplier<String> state, Runnable success) {
        if (condition.getAsBoolean()) {
            success.run();
            return;
        }
        if (waited >= limit) {
            helper.fail("The condition did not hold within " + limit + " ticks, " + state.get());
            return;
        }
        helper.runAfterDelay(1, () -> whenTrue(helper, condition, waited + 1, limit, state, success));
    }

    /**
     * The fire and health of a mob, and the clock and the monster burn of the place, for the message of a failed wait.
     */
    private static String state(GameTestHelper helper, Mob mob, String name) {
        return name + " zombie: fire ticks " + mob.getRemainingFireTicks() + ", health " + mob.getHealth() + ", alive " + mob.isAlive()
                + ", position " + mob.position() + ", clock " + helper.getLevel().getOverworldClockTime() + ", monsters burn "
                + helper.getLevel().environmentAttributes().getValue(EnvironmentAttributes.MONSTERS_BURN, mob.position());
    }

    /**
     * Clicks the lamp with an empty hand, the way the block takes a use with nothing in hand.
     */
    private static InteractionResult clickLamp(GameTestHelper helper, Player player) {
        BlockPos clicked = helper.absolutePos(LAMP);
        var hit = new BlockHitResult(Vec3.atCenterOf(clicked), Direction.NORTH, clicked, false);
        BlockState state = helper.getLevel().getBlockState(clicked);
        return state.useWithoutItem(helper.getLevel(), player, hit);
    }
}
