// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.AxiomItem;
import com.klikli_dev.principiamagica.content.golem.job.GolemDrops;
import com.klikli_dev.principiamagica.content.golem.job.GolemJob;
import com.klikli_dev.principiamagica.content.golem.job.farming.FarmingJob;
import com.klikli_dev.principiamagica.content.golem.spec.AxiomEffects;
import com.klikli_dev.principiamagica.content.golem.spec.GolemSpec;
import com.klikli_dev.principiamagica.registry.AttributeRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.GolemMaterialRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the axiom's imbuement on the golem: the attribute effects of potency and modifiers, the imbuement that comes back with
 * the axiom on removal, death and in the golem item, and the Sap and Ash effects.
 */
public class AxiomGameTests {

    private static final double EPSILON = 1.0E-6;

    /**
     * Potency two, two Silt and one Gleam: +4 max health, +10% movement speed, +25% work speed on top of the base.
     */
    private static final Imbuement IMBUED = new Imbuement(2, List.of(new Link(PrincipleRegistry.SILT, 2), new Link(PrincipleRegistry.GLEAM, 1)));

    private static GolemSpec imbuedSpec(Imbuement imbuement) {
        Holder<GolemJob> job = PrincipiaMagicaRegistries.GOLEM_JOB.get(FarmingJob.KEY).orElseThrow();
        return GolemSpec.of(GolemMaterialRegistry.WOOD).withJob(job, imbuement);
    }

    private static boolean approximately(double a, double b) {
        return Math.abs(a - b) < EPSILON;
    }

    /**
     * Installing the imbued axiom applies its attributes, taking the axiom back removes them and returns the same imbuement.
     */
    public static void imbuedAxiomAppliesAttributesAndRemovalRestoresThem(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), pos);
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));
        double health = golem.getMaxHealth();
        double movement = golem.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double work = golem.getAttributeValue(AttributeRegistry.GOLEM_WORK_SPEED);
        double baseMovement = golem.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
        double baseWork = golem.getAttributeBaseValue(AttributeRegistry.GOLEM_WORK_SPEED);

        golem.installJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(FarmingJob.KEY).orElseThrow(), IMBUED, null);

        helper.assertTrue(approximately(golem.getMaxHealth(), health + 4.0),
                "Two Silt should add 4 max health, got " + golem.getMaxHealth() + " from " + health);
        helper.assertTrue(approximately(golem.getAttributeValue(Attributes.MOVEMENT_SPEED), movement + 0.10 * baseMovement),
                "One Gleam should add 10% movement speed, got " + golem.getAttributeValue(Attributes.MOVEMENT_SPEED));
        helper.assertTrue(approximately(golem.getAttributeValue(AttributeRegistry.GOLEM_WORK_SPEED), work + (0.15 + 0.10) * baseWork),
                "Potency two and one Gleam should add 25% work speed, got " + golem.getAttributeValue(AttributeRegistry.GOLEM_WORK_SPEED));

        ItemStack axiom = golem.takeJob();
        helper.assertTrue(IMBUED.equals(axiom.get(DataComponentRegistry.IMBUEMENT.get())),
                "Taking the axiom should return the imbuement, got " + axiom.get(DataComponentRegistry.IMBUEMENT.get()));
        helper.assertTrue(approximately(golem.getMaxHealth(), health), "Removing the axiom should remove the max health, got " + golem.getMaxHealth());
        helper.assertTrue(approximately(golem.getAttributeValue(Attributes.MOVEMENT_SPEED), movement),
                "Removing the axiom should remove the movement speed, got " + golem.getAttributeValue(Attributes.MOVEMENT_SPEED));
        helper.assertTrue(approximately(golem.getAttributeValue(AttributeRegistry.GOLEM_WORK_SPEED), work),
                "Removing the axiom should remove the work speed, got " + golem.getAttributeValue(AttributeRegistry.GOLEM_WORK_SPEED));
        helper.succeed();
    }

    /**
     * Health is clamped to the max health when the bonus goes away, so a golem never has more health than its max.
     */
    public static void removingSiltClampsHealth(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), pos);
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));
        double health = golem.getMaxHealth();
        golem.installJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(FarmingJob.KEY).orElseThrow(), IMBUED, null);
        golem.setHealth(golem.getMaxHealth());

        golem.takeJob();

        helper.assertTrue(approximately(golem.getMaxHealth(), health), "Max health should return to its base, got " + golem.getMaxHealth());
        helper.assertTrue(golem.getHealth() <= golem.getMaxHealth(),
                "Health must not exceed max health, got " + golem.getHealth() + " of " + golem.getMaxHealth());
        helper.succeed();
    }

    /**
     * Death drops the axiom with the imbuement of the golem's spec.
     */
    public static void deathDropKeepsImbuement(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), pos);
        golem.setSpec(imbuedSpec(IMBUED));
        golem.setOwnerUUID(UUID.randomUUID());
        AABB area = new AABB(helper.absolutePos(pos)).inflate(4);

        golem.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1000.0F);

        helper.runAfterDelay(2, () -> {
            Optional<ItemStack> axiom = helper.getLevel().getEntitiesOfClass(ItemEntity.class, area).stream()
                    .map(ItemEntity::getItem)
                    .filter(stack -> stack.getItem() instanceof AxiomItem)
                    .findFirst();
            helper.assertTrue(axiom.isPresent(), "Death should drop the axiom");
            helper.assertTrue(IMBUED.equals(axiom.get().get(DataComponentRegistry.IMBUEMENT.get())),
                    "The dropped axiom should keep its imbuement, got " + axiom.get().get(DataComponentRegistry.IMBUEMENT.get()));
            helper.succeed();
        });
    }

    /**
     * The golem item keeps the spec with the imbuement, through the component and through its codec, so a golem picked up with a
     * stylus gets its axiom back with the imbuement when it is placed.
     */
    public static void golemItemRoundTripKeepsImbuement(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), pos);
        GolemSpec spec = imbuedSpec(IMBUED);
        golem.setSpec(spec);

        GolemSpec fromItem = golem.toItemStack().get(DataComponentRegistry.GOLEM_SPEC.get());
        helper.assertTrue(fromItem != null && IMBUED.equals(fromItem.imbuement().orElse(null)),
                "The golem item should keep the imbuement, got " + fromItem);

        Codec<GolemSpec> codec = GolemSpec.CODEC;
        RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, helper.getLevel().registryAccess());
        GolemSpec decoded = codec.parse(ops, codec.encodeStart(ops, spec).getOrThrow()).getOrThrow();
        helper.assertTrue(IMBUED.equals(decoded.imbuement().orElse(null)),
                "The golem spec codec should keep the imbuement, got " + decoded.imbuement());
        helper.succeed();
    }

    /**
     * Sap with strength seven is a sure chance: the main drop of a harvested block gets one extra unit, seeds never do.
     */
    public static void sapYieldAddsOneUnitOfTheMainDrop(GameTestHelper helper) {
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), new BlockPos(1, 2, 1));
        golem.setSpec(imbuedSpec(new Imbuement(1, List.of(new Link(PrincipleRegistry.SAP, 7)))));

        List<ItemStack> drops = GolemDrops.withSapYield(golem, List.of(new ItemStack(Items.WHEAT_SEEDS, 2), new ItemStack(Items.WHEAT, 2)));

        helper.assertTrue(drops.size() == 3 && drops.get(2).is(Items.WHEAT) && drops.get(2).getCount() == 1,
                "Sap should add one wheat after the seeds and the wheat, got " + drops);

        List<ItemStack> seedsOnly = GolemDrops.withSapYield(golem, List.of(new ItemStack(Items.WHEAT_SEEDS, 2)));
        helper.assertTrue(seedsOnly.size() == 1, "Sap should not duplicate seeds without a main drop, got " + seedsOnly);
        helper.succeed();
    }

    /**
     * Without Sap nothing is added, the drops are returned unchanged.
     */
    public static void noSapNoExtraDrop(GameTestHelper helper) {
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), new BlockPos(1, 2, 1));
        golem.setSpec(imbuedSpec(IMBUED));

        List<ItemStack> drops = GolemDrops.withSapYield(golem, List.of(new ItemStack(Items.WHEAT, 2)));
        helper.assertTrue(drops.size() == 1 && drops.get(0).getCount() == 2, "Without Sap the drops should not change, got " + drops);
        helper.succeed();
    }

    /**
     * Ash extends the reach: a target three blocks away is out of reach for a plain golem, and in reach with four Ash (reach 3.5).
     */
    public static void ashExtendsInteractionReach(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos target = origin.offset(3, 0, 0);
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), new BlockPos(1, 2, 1));
        golem.setPos(new Vec3(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5));
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));

        helper.assertTrue(!MoveToAndInteract.isInReach(golem, target), "A plain golem should not reach three blocks away");

        golem.setSpec(imbuedSpec(new Imbuement(1, List.of(new Link(PrincipleRegistry.ASH, 4)))));
        helper.assertTrue(MoveToAndInteract.isInReach(golem, target), "Four Ash should reach three blocks away");
        helper.assertTrue(approximately(AxiomEffects.ashReach(golem.getSpec()), 2.0), "Four Ash should give 2 blocks of reach");
        helper.succeed();
    }

    /**
     * A compound modifier counts its multiplicity for each of its two component primals.
     */
    public static void compoundCountsForBothPrimals(GameTestHelper helper) {
        Imbuement imbuement = new Imbuement(1, List.of(new Link(PrincipleRegistry.LOAM, 2), new Link(PrincipleRegistry.SAP, 1)));

        helper.assertTrue(AxiomEffects.strength(imbuement, AxiomEffects.SILT) == 2, "Loam² should give Silt strength 2");
        helper.assertTrue(AxiomEffects.strength(imbuement, AxiomEffects.SAP) == 3, "Loam² and Sap should give Sap strength 3");
        helper.assertTrue(AxiomEffects.strength(imbuement, AxiomEffects.ASH) == 0, "Loam should not give Ash strength");
        helper.succeed();
    }
}
