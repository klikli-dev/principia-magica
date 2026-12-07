// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.relic.FindProfiles;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicFind;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayload;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayloadType;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayloads;
import com.klikli_dev.principiamagica.content.archaeology.relic.payload.CylinderSeal;
import com.klikli_dev.principiamagica.content.archaeology.seal.Attunement;
import com.klikli_dev.principiamagica.content.archaeology.seal.CylinderSealData;
import com.klikli_dev.principiamagica.content.archaeology.seal.CylinderSealItem;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlockEntity;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.principle.recipe.ImbuingRecipe;
import com.klikli_dev.principiamagica.content.research.decree.Decree;
import com.klikli_dev.principiamagica.content.research.decree.DecreeGaps;
import com.klikli_dev.principiamagica.content.research.decree.DecreeNoteData;
import com.klikli_dev.principiamagica.content.research.decree.DecreeNoteItem;
import com.klikli_dev.principiamagica.content.research.desk.DeskActions;
import com.klikli_dev.principiamagica.datagen.decree.PrincipiaDecrees;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The cylinder seals: one charge probes every open gap of the note, crosses out what it rules out, is refused when it rules out nothing new,
 * and is recharged with clay Ka in the Imbuing Trough.
 */
public final class CylinderSealGameTests {

    private static final BlockPos ORIGIN = new BlockPos(3, 2, 3);
    private static final Chain CLAY = Chain.of(new Link(PrincipleRegistry.SAP, 1), new Link(PrincipleRegistry.SILT, 1));

    private CylinderSealGameTests() {
    }

    /**
     * A seal probes every open gap at once. Each eligible candidate of each gap that gives the other answer to the attunement is crossed out,
     * and nothing else is. The gap's own principle is never crossed out, and one charge is spent.
     */
    public static void sealCrossesOutInconsistentCandidates(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack note = RelicGameTests.natronNote(player);
        DecreeNoteData before = DecreeNoteItem.data(note).orElseThrow();
        Decree decree = RelicGameTests.natron(helper);

        SimpleContainer noteSlot = new SimpleContainer(1);
        noteSlot.setItem(0, note);
        SimpleContainer sealSlot = new SimpleContainer(1);
        sealSlot.setItem(0, CylinderSealItem.create(Attunement.SILT));

        helper.assertTrue(DeskActions.seal(player, noteSlot, sealSlot), "A seal with charges should probe the note");
        DecreeNoteData after = DecreeNoteItem.data(noteSlot.getItem(0)).orElseThrow();

        int crossed = 0;
        for (int gap : before.unfilledPositions()) {
            Holder<Principle> own = decree.principles().get(gap);
            boolean answer = Attunement.SILT.holds(own);
            List<Identifier> crossedOut = after.gap(gap).orElseThrow().crossedOut();
            helper.assertTrue(!crossedOut.contains(own.unwrapKey().orElseThrow().identifier()),
                    "The gap's own principle should never be crossed out");
            for (Identifier id : crossedOut) {
                helper.assertTrue(Attunement.SILT.holds(principle(id)) != answer,
                        "A crossed out candidate must give the other answer, got " + id + " at gap " + gap);
                crossed++;
            }
            for (Holder.Reference<Principle> candidate : PrincipiaMagicaRegistries.PRINCIPLE.listElements().toList()) {
                if (!Decree.isEligible(decree.tier(), candidate) || Attunement.SILT.holds(candidate) == answer) {
                    continue;
                }
                Identifier id = candidate.unwrapKey().orElseThrow().identifier();
                helper.assertTrue(crossedOut.contains(id), "The seal should cross out " + id + " at gap " + gap);
            }
        }
        helper.assertTrue(crossed > 0, "A seal should rule out some candidate of the natron note");
        helper.assertTrue(CylinderSealItem.data(sealSlot.getItem(0)).orElseThrow().charges() == CylinderSealData.MAX_CHARGES - 1,
                "One probe should spend one charge");
        helper.succeed();
    }

    /**
     * A seal that rules out nothing new is refused, and keeps its charge and the note unchanged.
     */
    public static void sealRefusesWhenNothingNewToCross(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack note = RelicGameTests.natronNote(player);

        SimpleContainer noteSlot = new SimpleContainer(1);
        noteSlot.setItem(0, note);
        SimpleContainer sealSlot = new SimpleContainer(1);
        sealSlot.setItem(0, CylinderSealItem.create(Attunement.SILT));

        helper.assertTrue(DeskActions.seal(player, noteSlot, sealSlot), "The first probe should cross out candidates");
        DecreeNoteData afterFirst = DecreeNoteItem.data(noteSlot.getItem(0)).orElseThrow();

        helper.assertTrue(!DeskActions.seal(player, noteSlot, sealSlot), "A second probe with the same attunement rules out nothing new");
        helper.assertTrue(DecreeNoteItem.data(noteSlot.getItem(0)).orElseThrow().equals(afterFirst), "A refused probe leaves the note alone");
        helper.assertTrue(CylinderSealItem.data(sealSlot.getItem(0)).orElseThrow().charges() == CylinderSealData.MAX_CHARGES - 1,
                "A refused probe keeps its charge");
        helper.succeed();
    }

    /**
     * A seal without charges is refused and is shown as spent at the desk.
     */
    public static void spentSealIsRefused(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack note = RelicGameTests.natronNote(player);
        DecreeNoteData before = DecreeNoteItem.data(note).orElseThrow();

        SimpleContainer noteSlot = new SimpleContainer(1);
        noteSlot.setItem(0, note);
        ItemStack spent = ItemRegistry.CYLINDER_SEAL.get().withCharges(CylinderSealItem.create(Attunement.SILT), 0);
        SimpleContainer sealSlot = new SimpleContainer(1);
        sealSlot.setItem(0, spent);

        helper.assertTrue(DeskActions.modeOf(spent) == DeskActions.Mode.IDLE_SPENT_SEAL, "A spent seal should be shown as spent");
        helper.assertTrue(!DeskActions.seal(player, noteSlot, sealSlot), "A spent seal should be refused");
        helper.assertTrue(DecreeNoteItem.data(noteSlot.getItem(0)).orElseThrow().equals(before), "A refused seal leaves the note alone");
        helper.succeed();
    }

    /**
     * Every attunement round-trips through the payload codec, and the payload unwraps into a seal with all its charges.
     */
    public static void cylinderSealPayloadsRoundTrip(GameTestHelper helper) {
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        for (Attunement attunement : Attunement.values()) {
            RelicPayload payload = new CylinderSeal(attunement);
            Tag encoded = RelicPayloads.CODEC.encodeStart(ops, payload).getOrThrow();
            RelicPayload decoded = RelicPayloads.CODEC.parse(ops, encoded).getOrThrow();
            helper.assertTrue(decoded.equals(payload), "The seal payload should round-trip, got " + decoded + " for " + payload);

            CylinderSealData data = CylinderSealItem.data(payload.unwrap()).orElseThrow();
            helper.assertTrue(data.attunement() == attunement, "The unwrapped seal keeps its attunement, got " + data.attunement());
            helper.assertTrue(data.charges() == CylinderSealData.MAX_CHARGES, "A found seal has all its charges, got " + data.charges());
        }
        helper.succeed();
    }

    /**
     * A seal is only a find while an open decree has a gap, and a family the site focuses on weighs more than the others.
     */
    public static void cylinderSealPoolFollowsOpenGapsAndFocus(GameTestHelper helper) {
        Decree decree = RelicGameTests.natron(helper);
        Identifier id = PrincipiaDecrees.NATRON.identifier();
        long seed = 1L;
        List<Holder<Principle>> principles = decree.principles();

        RelicFind.OpenDecree withGaps = new RelicFind.OpenDecree(id, decree, seed, principles, DecreeGaps.positions(decree, seed));
        RelicFind.OpenDecree noGaps = new RelicFind.OpenDecree(id, decree, seed, principles, List.of());

        RelicFind closed = new RelicFind(Set.of(), Set.of(), List.of(noGaps), FindProfiles.TRAIL);
        helper.assertTrue(CylinderSeal.pool(closed).candidates().isEmpty(), "A seal needs an open gap to probe");

        RelicFind open = new RelicFind(Set.of(), Set.of(), List.of(withGaps), FindProfiles.TRAIL);
        RelicPayloadType.Pool pool = CylinderSeal.pool(open);
        helper.assertTrue(pool.weight() == CylinderSeal.TYPE_WEIGHT, "The seal type should weigh its base weight, got " + pool.weight());
        helper.assertTrue(pool.candidates().size() == Attunement.values().length, "Each attunement is a candidate, got " + pool.candidates().size());

        // The trail focuses on loam, sap, silt, shard and mire, so silt weighs up by the focus boost and gleam does not.
        double silt = weightOf(pool, Attunement.SILT, helper);
        double gleam = weightOf(pool, Attunement.GLEAM, helper);
        helper.assertTrue(silt == 1.0 + FindProfiles.TRAIL.focusBoost(), "The focused family should weigh up, got " + silt);
        helper.assertTrue(gleam == 1.0, "An unfocused family should keep its weight, got " + gleam);
        helper.succeed();
    }

    /**
     * A clay libation recharges a spent seal at the Imbuing Trough: each charge takes 100 Ka, the seal keeps its attunement, and it caps at the
     * maximum.
     */
    public static void cylinderSealRechargesAtTheTrough(GameTestHelper helper) {
        ImbuingTroughBlockEntity trough = trough(helper, ORIGIN);
        // 250 Ka of clay takes 2 charges at 100 Ka, leaving 50 Ka.
        trough.libationTank().set(Libation.fromKa(CLAY, 250));

        ItemStack seal = ItemRegistry.CYLINDER_SEAL.get().withCharges(CylinderSealItem.create(Attunement.DARK), 0);
        insert(helper, ORIGIN, seal);

        helper.runAfterDelay(imbuingTime(helper) + 10, () -> {
            ItemStack output = trough.getOutput();
            helper.assertTrue(output.is(ItemRegistry.CYLINDER_SEAL.get()), "Output should be a cylinder seal, got " + output);
            CylinderSealData data = CylinderSealItem.data(output).orElseThrow();
            helper.assertTrue(data.charges() == 2, "250 Ka of clay should add 2 charges, got " + data.charges());
            helper.assertTrue(data.attunement() == Attunement.DARK, "Recharging should keep the attunement, got " + data.attunement());
            helper.assertTrue(trough.getLibation().ka() == 50, "2 charges should leave 50 Ka, got " + trough.getLibation().ka());
            helper.succeed();
        });
    }

    /**
     * @return the principle with the identifier, failing the test if it is unknown.
     */
    private static Holder<Principle> principle(Identifier id) {
        return PrincipiaMagicaRegistries.PRINCIPLE.get(ResourceKey.create(PrincipiaMagicaRegistries.Keys.PRINCIPLE, id)).orElseThrow();
    }

    /**
     * @return the weight of the candidate of the pool that rolls the attunement.
     */
    private static double weightOf(RelicPayloadType.Pool pool, Attunement attunement, GameTestHelper helper) {
        List<Double> weights = new ArrayList<>();
        for (RelicPayloadType.Candidate candidate : pool.candidates()) {
            RelicPayload payload = candidate.make().apply(RandomSource.create(1L));
            if (payload instanceof CylinderSeal seal && seal.attunement() == attunement) {
                weights.add(candidate.weight());
            }
        }
        helper.assertTrue(weights.size() == 1, "Each attunement should be one candidate, got " + weights.size() + " for " + attunement);
        return weights.get(0);
    }

    private static ImbuingTroughBlockEntity trough(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, BlockRegistry.IMBUING_TROUGH.get().defaultBlockState());
        BlockEntity blockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        helper.assertTrue(blockEntity instanceof ImbuingTroughBlockEntity, "An imbuing trough should be at " + pos);
        return (ImbuingTroughBlockEntity) blockEntity;
    }

    private static void insert(GameTestHelper helper, BlockPos pos, ItemStack stack) {
        ResourceHandler<ItemResource> handler = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(pos), Direction.UP);
        helper.assertTrue(handler != null, "Trough should expose item capability");
        try (Transaction tx = Transaction.open(null)) {
            int accepted = handler.insert(ItemResource.of(stack), stack.getCount(), tx);
            helper.assertTrue(accepted == stack.getCount(), "Trough should accept " + stack + ", accepted=" + accepted);
            tx.commit();
        }
    }

    private static int imbuingTime(GameTestHelper helper) {
        Recipe<?> recipe = helper.getLevel().getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, PrincipiaMagica.loc("imbuing/cylinder_seal")))
                .orElseThrow()
                .value();
        return ((ImbuingRecipe) recipe).time();
    }
}
