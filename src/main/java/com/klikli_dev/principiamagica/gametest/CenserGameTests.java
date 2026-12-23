// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.libation.incense.CenserBlockEntity;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class CenserGameTests {

    private static final BlockPos CENSER = new BlockPos(3, 2, 3);
    private static final int BURN_TICKS = 100;

    /**
     * A doused cone keeps the burn time it has left. Lighting it again burns only that time, not a full burn, so the cone cannot be reused
     * for free.
     */
    public static void dousedConeKeepsRemainingBurn(GameTestHelper helper) {
        var censer = placeCenser(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        useOnCenser(helper, player, new ItemStack(ItemRegistry.INCENSE_CONE.get()), false);
        helper.assertTrue(censer.isBurning(), "A cone should light the censer");

        helper.runAfterDelay(BURN_TICKS, () -> {
            int burned = CenserBlockEntity.BASE_BURN_TICKS - censer.burnTicks();
            helper.assertTrue(burned >= BURN_TICKS - 5, "The cone should burn while lit, burned " + burned);

            useOnCenser(helper, player, ItemStack.EMPTY, false);
            helper.assertTrue(!censer.isBurning(), "An empty-hand click should douse the censer");
            ItemStack cone = coneInInventory(player);
            helper.assertTrue(!cone.isEmpty(), "The doused cone should return to the player");
            int remaining = CenserBlockEntity.remainingTicks(cone);
            helper.assertTrue(remaining > 0 && remaining <= CenserBlockEntity.BASE_BURN_TICKS - BURN_TICKS + 5,
                    "The cone should keep the time it has left, got " + remaining);

            useOnCenser(helper, player, cone.copy(), false);
            helper.assertTrue(censer.isBurning() && censer.burnTicks() == remaining,
                    "Lighting the cone again should burn only what is left (" + remaining + "), burns " + censer.burnTicks());
            helper.succeed();
        });
    }

    /**
     * A shift-click on the burning censer shows its area on the client and changes nothing: the cone keeps burning and stays in the censer.
     */
    public static void sneakClickKeepsTheConeBurning(GameTestHelper helper) {
        var censer = placeCenser(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        useOnCenser(helper, player, new ItemStack(ItemRegistry.INCENSE_CONE.get()), false);
        int burnTicks = censer.burnTicks();

        var sneak = useOnCenser(helper, player, ItemStack.EMPTY, true);
        helper.assertTrue(sneak.consumesAction(), "A shift-click on the censer should be consumed, it shows the area");
        helper.assertTrue(censer.isBurning() && !censer.getCone().isEmpty() && censer.burnTicks() == burnTicks,
                "A shift-click should not douse the censer or take the cone");
        helper.succeed();
    }

    /**
     * Regeneration I comes from every burning cone, and Sap makes it II with two links. Ash does not change the regeneration.
     */
    public static void healingFollowsSap(GameTestHelper helper) {
        helper.assertTrue(CenserBlockEntity.regenAmplifier(new ItemStack(ItemRegistry.INCENSE_CONE.get())) == 0,
                "A plain cone should give Regeneration I");
        helper.assertTrue(CenserBlockEntity.regenAmplifier(cone(sap(1))) == 0, "One Sap should give Regeneration I");
        helper.assertTrue(CenserBlockEntity.regenAmplifier(cone(sap(2))) == 1, "Two Sap should give Regeneration II");
        helper.assertTrue(CenserBlockEntity.regenAmplifier(cone(ash(1))) == 0, "One Ash should give Regeneration I");
        helper.assertTrue(CenserBlockEntity.regenAmplifier(cone(ash(2))) == 0,
                "Two Ash should not change the regeneration, got " + CenserBlockEntity.regenAmplifier(cone(ash(2))));
        helper.succeed();
    }

    /**
     * Sap still adds crop attempts, Gleam still widens the radius and Silt still lengthens the burn.
     */
    public static void sapGleamSiltKeepTheirEffects(GameTestHelper helper) {
        ItemStack plain = new ItemStack(ItemRegistry.INCENSE_CONE.get());
        helper.assertTrue(CenserBlockEntity.cropAttempts(plain) == 3, "A plain cone should try 3 crops, got " + CenserBlockEntity.cropAttempts(plain));
        helper.assertTrue(CenserBlockEntity.cropAttempts(cone(sap(1))) == 4, "One Sap should try 4 crops");
        helper.assertTrue(CenserBlockEntity.cropAttempts(cone(sap(2))) == 5, "Two Sap should try 5 crops");

        helper.assertTrue(CenserBlockEntity.radius(plain) == 4, "A plain cone should have radius 4, got " + CenserBlockEntity.radius(plain));
        helper.assertTrue(CenserBlockEntity.radius(cone(gleam(1))) == 5, "One Gleam should have radius 5");
        helper.assertTrue(CenserBlockEntity.radius(cone(gleam(2))) == 6, "Two Gleam should have radius 6");

        helper.assertTrue(CenserBlockEntity.burnDuration(plain) == 2400, "A plain cone should burn 2400 ticks, got " + CenserBlockEntity.burnDuration(plain));
        helper.assertTrue(CenserBlockEntity.burnDuration(cone(silt(1))) == 3600, "One Silt should burn 3600 ticks");
        helper.assertTrue(CenserBlockEntity.burnDuration(cone(silt(2))) == 4800, "Two Silt should burn 4800 ticks");
        helper.succeed();
    }

    /**
     * Ash makes a harmful effect run out one more time as fast per link: no Ash runs the 600 ticks out in full, one Ash in half, two Ash
     * in a third. A cut never makes the effect end early: a 25 tick effect with two Ash ends on the cut tick, where vanilla leaves it at one.
     */
    public static void ashRunsHarmfulEffectsOutFaster(GameTestHelper helper) {
        ServerPlayer plain = helper.makeMockServerPlayerInLevel();
        int none = runOut(helper, plain, new MobEffectInstance(MobEffects.SLOWNESS, SLOWNESS_TICKS, 0), 0, 1000);
        helper.assertTrue(none == SLOWNESS_TICKS, "Without Ash the effect should run out at 600, ran out at " + none);

        int one = runOut(helper, helper.makeMockServerPlayerInLevel(), new MobEffectInstance(MobEffects.SLOWNESS, SLOWNESS_TICKS, 0), 1, 1000);
        helper.assertTrue(one == 300, "One Ash should run the effect out at 300, ran out at " + one);

        int two = runOut(helper, helper.makeMockServerPlayerInLevel(), new MobEffectInstance(MobEffects.SLOWNESS, SLOWNESS_TICKS, 0), 2, 1000);
        helper.assertTrue(two == 200, "Two Ash should run the effect out at 200, ran out at " + two);

        int short25 = runOut(helper, helper.makeMockServerPlayerInLevel(), new MobEffectInstance(MobEffects.SLOWNESS, 25, 0), 2, 1000);
        helper.assertTrue(short25 == 20, "A cut should stop at one tick, the 25 tick effect with two Ash should end on the cut tick 20, ended on " + short25);
        helper.succeed();
    }

    /**
     * The hidden, weaker effect of a harmful effect counts down with it and is cut the same way: a 100 tick effect with a hidden 300 tick
     * effect under it, with one Ash, changes to the hidden one around tick 50 and runs out around tick 150, not at 300.
     */
    public static void ashRunsHiddenHarmfulEffectsOutFaster(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        MobEffectInstance hidden = new MobEffectInstance(MobEffects.SLOWNESS, 300, 0);
        MobEffectInstance top = new MobEffectInstance(MobEffects.SLOWNESS, 100, 1, false, true, true, hidden);
        player.addEffect(top);
        MobEffectInstance active = player.getEffect(MobEffects.SLOWNESS);
        Vec3 center = player.position();
        int downgradedAt = -1;
        int expiredAt = -1;
        for (int tick = 1; tick <= 1000 && expiredAt < 0; tick++) {
            CenserBlockEntity.severAilments(List.of(player), center, CenserBlockEntity.BASE_RADIUS, BASE_TIME + tick, 1);
            boolean alive = active.tickServer(helper.getLevel(), player, () -> {});
            if (downgradedAt < 0 && active.getAmplifier() == 0) {
                downgradedAt = tick;
            }
            if (!alive) {
                expiredAt = tick;
            }
        }
        helper.assertTrue(downgradedAt >= 40 && downgradedAt <= 60, "The hidden effect should take over around tick 50, took over at " + downgradedAt);
        helper.assertTrue(expiredAt >= 140 && expiredAt <= 160, "The hidden effect should run out around tick 150, ran out at " + expiredAt);
        helper.succeed();
    }

    /**
     * Ash cuts only harmful effects: a beneficial effect, a neutral one and an infinite harmful effect keep their duration.
     */
    public static void ashLeavesOtherEffectsAlone(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 600, 0));
        player.addEffect(new MobEffectInstance(MobEffects.GLOWING, 600, 0));
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, MobEffectInstance.INFINITE_DURATION, 0));
        CenserBlockEntity.severAilments(List.of(player), player.position(), CenserBlockEntity.BASE_RADIUS, BASE_TIME + 20, 2);

        helper.assertTrue(player.getEffect(MobEffects.REGENERATION).getDuration() == 600, "Regeneration should not be cut, is "
                + player.getEffect(MobEffects.REGENERATION).getDuration());
        helper.assertTrue(player.getEffect(MobEffects.GLOWING).getDuration() == 600, "Glowing should not be cut, is "
                + player.getEffect(MobEffects.GLOWING).getDuration());
        helper.assertTrue(player.getEffect(MobEffects.SLOWNESS).isInfiniteDuration(), "An infinite harmful effect should not be cut");
        helper.succeed();
    }

    /**
     * A cut keeps the amplifier and the flags of the effect: only its duration changes.
     */
    public static void ashKeepsAmplifierAndFlags(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 600, 2, true, false, false));
        CenserBlockEntity.severAilments(List.of(player), player.position(), CenserBlockEntity.BASE_RADIUS, BASE_TIME + 20, 1);

        MobEffectInstance effect = player.getEffect(MobEffects.SLOWNESS);
        helper.assertTrue(effect.getDuration() == 580, "One Ash should cut 20 ticks, the effect has " + effect.getDuration());
        helper.assertTrue(effect.getAmplifier() == 2, "The amplifier should stay III, is " + effect.getAmplifier());
        helper.assertTrue(effect.isAmbient() && !effect.isVisible() && !effect.showIcon(), "The flags should stay as they were");
        helper.succeed();
    }

    /**
     * A player beyond the radius of the censer keeps the duration of the effect.
     */
    public static void ashDoesNotReachPlayersOutOfRange(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 600, 0));
        Vec3 center = player.position();
        player.setPos(center.x + CenserBlockEntity.BASE_RADIUS + 2, center.y, center.z);
        CenserBlockEntity.severAilments(List.of(player), center, CenserBlockEntity.BASE_RADIUS, BASE_TIME + 20, 2);

        helper.assertTrue(player.getEffect(MobEffects.SLOWNESS).getDuration() == 600, "A player out of range should keep the duration, is "
                + player.getEffect(MobEffects.SLOWNESS).getDuration());
        helper.succeed();
    }

    /**
     * Censers do not stack their Ash on a player in the same game time: the strongest Ash counts, so two Ash and one Ash together cut 40
     * ticks, not 60. The next game time cuts again from its own count.
     */
    public static void severancesOfSeveralCensersDoNotStack(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 600, 0));
        MobEffectInstance effect = player.getEffect(MobEffects.SLOWNESS);
        Vec3 center = player.position();
        long time = BASE_TIME + 20;
        CenserBlockEntity.severAilments(List.of(player), center, CenserBlockEntity.BASE_RADIUS, time, 1);
        CenserBlockEntity.severAilments(List.of(player), center, CenserBlockEntity.BASE_RADIUS, time, 1);
        CenserBlockEntity.severAilments(List.of(player), center, CenserBlockEntity.BASE_RADIUS, time, 2);
        CenserBlockEntity.severAilments(List.of(player), center, CenserBlockEntity.BASE_RADIUS, time, 1);
        helper.assertTrue(effect.getDuration() == 560, "The strongest Ash should cut 40 ticks once, the effect has " + effect.getDuration());

        CenserBlockEntity.severAilments(List.of(player), center, CenserBlockEntity.BASE_RADIUS, time + 20, 1);
        helper.assertTrue(effect.getDuration() == 540, "The next game time should cut again, the effect has " + effect.getDuration());
        helper.succeed();
    }

    /**
     * Poison deals no more damage with Ash than without: the cut only skips its ticks, so the damage ticks are at most the unshortened ones.
     * Without Ash the 600 tick poison has its 24 damage ticks, one at every 25 ticks of duration.
     */
    public static void ashDealsNoMoreDamageWithPoison(GameTestHelper helper) {
        int plainHits = poisonDamageTicks(helper, 0);
        int ashHits = poisonDamageTicks(helper, 1);
        helper.assertTrue(plainHits == 24, "600 ticks of poison should have 24 damage ticks, has " + plainHits);
        helper.assertTrue(ashHits <= plainHits, "Ash should not add damage ticks, has " + ashHits + " against " + plainHits);
        helper.assertTrue(ashHits > 0, "Poison with Ash should still have damage ticks");
        helper.succeed();
    }

    /**
     * An extinguished censer cuts nothing: the harmful effect of a player beside it keeps its duration.
     */
    public static void extinguishedCenserCutsNothing(GameTestHelper helper) {
        placeCenser(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(Vec3.atCenterOf(helper.absolutePos(CENSER)));
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 600, 0));
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(player.getEffect(MobEffects.SLOWNESS).getDuration() == 600,
                    "An unlit censer should not cut the effect, it has " + player.getEffect(MobEffects.SLOWNESS).getDuration());
            helper.succeed();
        });
    }

    /**
     * A burning censer with an Ash cone cuts the harmful effect of a player beside it, in its own game tick.
     */
    public static void litCenserWithAshCutsHarmfulEffect(GameTestHelper helper) {
        var censer = placeCenser(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(Vec3.atCenterOf(helper.absolutePos(CENSER)));
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 600, 0));
        useOnCenser(helper, player, cone(ash(1)), false);
        helper.assertTrue(censer.isBurning(), "The Ash cone should light the censer");
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(player.getEffect(MobEffects.SLOWNESS).getDuration() == 540,
                    "A burning Ash censer should cut the effect by 20 ticks in each of the 3 intervals of 60 ticks, it has "
                            + player.getEffect(MobEffects.SLOWNESS).getDuration());
            helper.succeed();
        });
    }

    private static final int SLOWNESS_TICKS = 600;
    /**
     * A game time that is a multiple of the severance interval, so the cuts fall on the ticks of the simulations.
     */
    private static final long BASE_TIME = 1000L;

    /**
     * Counts a harmful effect down the way vanilla does, a tick at a time through its own server tick, and cuts it with the Ash at every
     * severance interval.
     *
     * @return the tick the effect runs out on, or -1 if it does not run out within the limit.
     */
    private static int runOut(GameTestHelper helper, ServerPlayer player, MobEffectInstance effect, int ash, int limit) {
        player.addEffect(effect);
        MobEffectInstance active = player.getEffect(effect.getEffect());
        Vec3 center = player.position();
        for (int tick = 1; tick <= limit; tick++) {
            CenserBlockEntity.severAilments(List.of(player), center, CenserBlockEntity.BASE_RADIUS, BASE_TIME + tick, ash);
            if (!active.tickServer(helper.getLevel(), player, () -> {})) {
                return tick;
            }
        }
        return -1;
    }

    /**
     * Counts the ticks of a 600 tick poison with the given Ash cutting it on which the poison deals its damage: the ticks its own
     * {@link net.minecraft.world.effect.MobEffect#shouldApplyEffectTickThisTick} accepts at the duration it has then. The mock player does
     * not take the poison damage in the test world, so the ticks are counted instead of the health.
     */
    private static int poisonDamageTicks(GameTestHelper helper, int ash) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.addEffect(new MobEffectInstance(MobEffects.POISON, SLOWNESS_TICKS, 0));
        MobEffectInstance active = player.getEffect(MobEffects.POISON);
        Vec3 center = player.position();
        int hits = 0;
        for (int tick = 1; tick <= 1000; tick++) {
            CenserBlockEntity.severAilments(List.of(player), center, CenserBlockEntity.BASE_RADIUS, BASE_TIME + tick, ash);
            if (MobEffects.POISON.value().shouldApplyEffectTickThisTick(active.getDuration(), active.getAmplifier())) {
                hits++;
            }
            if (!active.tickServer(helper.getLevel(), player, () -> {})) {
                break;
            }
        }
        return hits;
    }

    /**
     * A myrrh cone with the given extra principles.
     */
    private static ItemStack cone(Imbuement imbuement) {
        ItemStack stack = new ItemStack(ItemRegistry.MYRRH_INCENSE_CONE.get());
        stack.set(DataComponentRegistry.IMBUEMENT.get(), imbuement);
        return stack;
    }

    private static Imbuement sap(int multiplicity) {
        return new Imbuement(List.of(new Link(PrincipleRegistry.SAP, multiplicity)));
    }

    private static Imbuement ash(int multiplicity) {
        return new Imbuement(List.of(new Link(PrincipleRegistry.ASH, multiplicity)));
    }

    private static Imbuement gleam(int multiplicity) {
        return new Imbuement(List.of(new Link(PrincipleRegistry.GLEAM, multiplicity)));
    }

    private static Imbuement silt(int multiplicity) {
        return new Imbuement(List.of(new Link(PrincipleRegistry.SILT, multiplicity)));
    }

    private static CenserBlockEntity placeCenser(GameTestHelper helper) {
        helper.setBlock(CENSER, BlockRegistry.CENSER.get().defaultBlockState());
        return (CenserBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(CENSER));
    }

    /**
     * Uses the main hand on the censer the way vanilla dispatches a block click: the item use first, and only an empty-hand try
     * falls through to the empty-hand use.
     */
    private static InteractionResult useOnCenser(GameTestHelper helper, Player player, ItemStack held, boolean sneaking) {
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.setShiftKeyDown(sneaking);
        BlockPos clicked = helper.absolutePos(CENSER);
        var hit = new BlockHitResult(Vec3.atCenterOf(clicked), Direction.NORTH, clicked, false);
        var state = helper.getLevel().getBlockState(clicked);
        InteractionResult result = state.useItemOn(player.getItemInHand(InteractionHand.MAIN_HAND), helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        if (result.consumesAction()) {
            return result;
        }
        if (result instanceof InteractionResult.TryEmptyHandInteraction) {
            return state.useWithoutItem(helper.getLevel(), player, hit);
        }
        return result;
    }

    private static ItemStack coneInInventory(Player player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (CenserBlockEntity.isCone(stack)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }
}
