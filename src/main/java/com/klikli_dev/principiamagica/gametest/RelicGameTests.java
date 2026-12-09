// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.modonomicon.research.ResearchServices;
import com.klikli_dev.modonomicon.research.state.ResearchStateManager;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.relic.EncrustedRelicItem;
import com.klikli_dev.principiamagica.content.archaeology.relic.FindProfile;
import com.klikli_dev.principiamagica.content.archaeology.relic.FindProfiles;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicFind;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicFindModifier;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicFinds;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayload;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayloadType;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayloads;
import com.klikli_dev.principiamagica.content.archaeology.relic.payload.CompleteSeshta;
import com.klikli_dev.principiamagica.content.archaeology.relic.payload.CylinderSeal;
import com.klikli_dev.principiamagica.content.archaeology.relic.payload.WeatheredSeshta;
import com.klikli_dev.principiamagica.content.archaeology.relic.ostracon.FormulaOstraconItem;
import com.klikli_dev.principiamagica.content.archaeology.relic.ostracon.TeachingOstraconItem;
import com.klikli_dev.principiamagica.content.archaeology.relic.payload.FormulaOstracon;
import com.klikli_dev.principiamagica.content.archaeology.relic.payload.TeachingOstracon;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.readings.Readings;
import com.klikli_dev.principiamagica.content.libation.drying.DryingSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationFlow;
import com.klikli_dev.principiamagica.content.principle.recipe.DryingRecipe;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.research.seshta.Seshta;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusData;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusItem;
import com.klikli_dev.principiamagica.content.research.desk.DeskActions;
import com.klikli_dev.principiamagica.datagen.seshta.PrincipiaSeshta;
import com.klikli_dev.principiamagica.datagen.research.PrincipiaResearch;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifierManager;
import net.neoforged.neoforge.resource.NeoForgeReloadListeners;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The encrusted relics and their payloads: the drying unwraps the payload, the ostraca record and pour, and the find is gated and weighted.
 */
public final class RelicGameTests {

    private static final Identifier SAND_ID = Identifier.fromNamespaceAndPath("minecraft", "sand");

    /**
     * The modifiers that {@code PrincipiaMagicaGlobalLootModifierProvider} writes, one per archaeology site.
     */
    private static final List<Identifier> RELIC_FIND_MODIFIERS = List.of(
            PrincipiaMagica.loc("relic_find_archaeology_desert_well"),
            PrincipiaMagica.loc("relic_find_archaeology_desert_pyramid"),
            PrincipiaMagica.loc("relic_find_archaeology_ocean_ruin_cold"),
            PrincipiaMagica.loc("relic_find_archaeology_ocean_ruin_warm"),
            PrincipiaMagica.loc("relic_find_archaeology_trail_ruins_common"),
            PrincipiaMagica.loc("relic_find_archaeology_trail_ruins_rare")
    );

    private RelicGameTests() {
    }

    /**
     * A relic with a teaching payload dries in the light into the ostracon that carries the payload, and the slab holds the ostracon.
     */
    public static void relicDriesIntoItsPayload(GameTestHelper helper) {
        int time = relicDryingTime(helper);
        BlockPos slab = new BlockPos(3, 2, 3);
        DryingSlabBlockEntity be = LibationGameTests.dryingSlabPlaced(helper, slab);
        ItemStack relic = EncrustedRelicItem.create(new TeachingOstracon(SAND_ID));

        LightSettle.then(helper, slab.above(), LibationFlow.FULL_LIGHT, () -> {
            LibationGameTests.holdAndUse(helper.makeMockServerPlayerInLevel(), relic, be);
            helper.runAfterDelay(time + 10, () -> {
                helper.assertTrue(be.getOutput().is(ItemRegistry.TEACHING_OSTRACON.get()),
                        "The relic should dry into the teaching ostracon, output is " + be.getOutput());
                helper.assertTrue(TeachingOstraconItem.item(be.getOutput()).filter(SAND_ID::equals).isPresent(),
                        "The ostracon should carry the sand, output is " + be.getOutput());
                helper.succeed();
            });
        });
    }

    /**
     * A relic without a payload does not match the unwrapping recipe, so the slab refuses it and nothing dries.
     */
    public static void relicWithoutPayloadDoesNotDry(GameTestHelper helper) {
        int time = relicDryingTime(helper);
        BlockPos slab = new BlockPos(3, 2, 3);
        DryingSlabBlockEntity be = LibationGameTests.dryingSlabPlaced(helper, slab);
        ItemStack relic = new ItemStack(ItemRegistry.ENCRUSTED_RELIC.get());

        LightSettle.then(helper, slab.above(), LibationFlow.FULL_LIGHT, () -> {
            LibationGameTests.holdAndUse(helper.makeMockServerPlayerInLevel(), relic, be);
            helper.runAfterDelay(time + 10, () -> {
                helper.assertTrue(be.getOutput().isEmpty(), "A relic without a payload should not dry, output is " + be.getOutput());
                helper.succeed();
            });
        });
    }

    /**
     * Reading a teaching ostracon records its item and uses it up. Reading one of a chain already held in the readings is refused, and the
     * ostracon is kept.
     */
    public static void teachingOstraconRecordsItsItem(GameTestHelper helper) {
        // A mock player is creative, and creative players record nothing, so the reader is a survival player.
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        ItemStack ostracon = TeachingOstraconItem.create(SAND_ID);
        player.setItemInHand(InteractionHand.MAIN_HAND, ostracon);

        InteractionResult result = ostracon.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(result == InteractionResult.SUCCESS, "Reading a new ostracon should succeed, got " + result);
        helper.assertTrue(Readings.isRead(player, Items.SAND),
                "The readings should hold the sand after the reading");
        helper.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty(), "A new reading uses the ostracon up");

        ItemStack again = TeachingOstraconItem.create(SAND_ID);
        player.setItemInHand(InteractionHand.MAIN_HAND, again);
        InteractionResult refused = again.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(refused == InteractionResult.FAIL, "A known chain is refused, got " + refused);
        helper.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).is(ItemRegistry.TEACHING_OSTRACON.get()),
                "A refused reading keeps the ostracon");
        helper.succeed();
    }

    /**
     * A formula ostracon poured at the desk fills the gap its chain fits, and is used up.
     */
    public static void formulaOstraconFillsAFittingGap(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack papyrus = natronPapyrus(player);
        int gap = SeshtaPapyrusItem.data(papyrus).orElseThrow().unfilledPositions().iterator().next();
        Holder<Principle> answer = natron(helper).principles().get(gap);

        SimpleContainer papyrusSlot = new SimpleContainer(1);
        papyrusSlot.setItem(0, papyrus);
        SimpleContainer offering = new SimpleContainer(1);
        offering.setItem(0, FormulaOstraconItem.create(Chain.of(new Link(answer, 1))));

        helper.assertTrue(DeskActions.pour(player, papyrusSlot, offering, gap), "A formula ostracon should pour at the desk");
        SeshtaPapyrusData after = SeshtaPapyrusItem.data(papyrusSlot.getItem(0)).orElseThrow();
        helper.assertTrue(after.gap(gap).orElseThrow().isFilled(), "The fitting formula should fill its gap");
        helper.assertTrue(offering.getItem(0).isEmpty(), "A formula ostracon is used up by the pour");
        helper.succeed();
    }

    /**
     * A formula that does not fit any gap is a probe of the selected gap, see {@link DeskActions}: the gap stays open and one probe is made.
     */
    public static void formulaOstraconThatDoesNotFitProbes(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack papyrus = natronPapyrus(player);
        int gap = SeshtaPapyrusItem.data(papyrus).orElseThrow().unfilledPositions().iterator().next();

        SimpleContainer papyrusSlot = new SimpleContainer(1);
        papyrusSlot.setItem(0, papyrus);
        SimpleContainer offering = new SimpleContainer(1);
        Holder<Principle> gleam = PrincipleRegistry.GLEAM;
        offering.setItem(0, FormulaOstraconItem.create(Chain.of(new Link(gleam, 1), new Link(gleam, 1))));

        helper.assertTrue(DeskActions.pour(player, papyrusSlot, offering, gap), "A non-fitting formula still pours as a probe");
        SeshtaPapyrusData after = SeshtaPapyrusItem.data(papyrusSlot.getItem(0)).orElseThrow();
        helper.assertTrue(!after.gap(gap).orElseThrow().isFilled(), "A probe does not fill the gap");
        helper.assertTrue(after.probes().size() == 1, "The pour makes one probe, got " + after.probes().size());
        helper.succeed();
    }

    /**
     * The payloads round-trip through their codec, with the registered type as the dispatch key.
     */
    public static void payloadsRoundTripTheirCodec(GameTestHelper helper) {
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        List<RelicPayload> payloads = List.of(
                new TeachingOstracon(SAND_ID),
                new FormulaOstracon(Chain.of(new Link(PrincipleRegistry.GLEAM, 1))));
        for (RelicPayload payload : payloads) {
            Tag encoded = RelicPayloads.CODEC.encodeStart(ops, payload).getOrThrow();
            RelicPayload decoded = RelicPayloads.CODEC.parse(ops, encoded).getOrThrow();
            helper.assertTrue(decoded.equals(payload), "The payload should round-trip, got " + decoded + " for " + payload);
        }
        helper.succeed();
    }

    /**
     * A fresh player, with no seshta and no chain, finds a relic with no gate. The ostraca and the cylinder seals have candidates, the seals
     * with no seshta open too, so a player can stockpile them. Only the seshta tablets need an open seshta, so they never turn up.
     */
    public static void freshPlayerFindsOstraconsAndSeals(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        FindProfile always = new FindProfile(1.0, Map.of());
        RandomSource random = RandomSource.create(7L);

        RelicFind find = RelicFind.of(player);
        helper.assertTrue(find.openSeshtas().isEmpty(), "A fresh player has no open seshta");
        helper.assertTrue(WeatheredSeshta.pool(find).candidates().isEmpty(), "A fresh player has no weathered tablet");
        helper.assertTrue(CompleteSeshta.pool(find).candidates().isEmpty(), "A fresh player has no complete tablet");
        helper.assertTrue(!CylinderSeal.pool(find).candidates().isEmpty(), "A fresh player has seals to probe with");
        helper.assertTrue(!TeachingOstracon.pool(find).candidates().isEmpty(), "A fresh player has teaching ostraca");
        helper.assertTrue(!FormulaOstracon.pool(find).candidates().isEmpty(), "A fresh player has formula ostraca");

        boolean teaching = false;
        boolean formula = false;
        boolean seal = false;
        for (int attempt = 0; attempt < 200; attempt++) {
            RelicPayload payload = RelicFinds.roll(player, always, random).orElseThrow();
            helper.assertTrue(payload instanceof TeachingOstracon || payload instanceof FormulaOstracon || payload instanceof CylinderSeal,
                    "A fresh player finds only ostraca and seals, got " + payload);
            teaching |= payload instanceof TeachingOstracon;
            formula |= payload instanceof FormulaOstracon;
            seal |= payload instanceof CylinderSeal;
        }
        helper.assertTrue(teaching && formula && seal, "A fresh player finds ostraca and seals in 200 finds");
        helper.succeed();
    }

    /**
     * A find always holds a payload: with every pool empty, the find falls back to a teaching ostracon, and the fallback names a chain.
     */
    public static void emptyPoolsFallBackToATeachingOstracon(GameTestHelper helper) {
        RandomSource random = RandomSource.create(13L);
        RelicPayload payload = TeachingOstracon.fallback(random).orElseThrow();
        helper.assertTrue(payload instanceof TeachingOstracon teaching && !teaching.item().getPath().isEmpty(),
                "The fallback should be a teaching ostracon of a chain, got " + payload);
        helper.succeed();
    }

    /**
     * A discovery grants the fact that unlocks the Encrusted Relics entry, once, and a second find does not grant it again.
     */
    public static void discoveryUnlocksTheEncrustedRelicsEntry(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        var state = ResearchStateManager.get();
        helper.assertTrue(!state.getStateFor(player).hasFact(RelicFind.DRYING_SLAB_VIEWED_FACT), "A new player has not discovered a relic");
        RelicFind.discover(player);
        helper.assertTrue(state.getStateFor(player).hasFact(RelicFind.DRYING_SLAB_VIEWED_FACT), "Finding a relic unlocks the entry");
        RelicFind.discover(player);
        helper.assertTrue(state.getStateFor(player).hasFact(RelicFind.DRYING_SLAB_VIEWED_FACT), "A second discovery keeps the fact");
        helper.succeed();
    }

    /**
     * A solved seshta is closed: it is not an open seshta of the find, so its papyrus and tablets carry no weight.
     */
    public static void solvedSeshtaIsClosed(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        grant(player, RelicFind.papyrusFactOf(PrincipiaResearch.SESHTA_NATRON.id()));
        helper.assertTrue(RelicFind.of(player).openSeshtas().size() == 1, "A taken up, unsolved seshta is open");

        grant(player, PrincipiaResearch.SESHTA_NATRON.id());
        helper.assertTrue(RelicFind.of(player).openSeshtas().isEmpty(), "A solved seshta is not open");
        helper.succeed();
    }

    /**
     * @return the ticks the encrusted relic takes to dry at full light, from its recipe.
     */
    private static int relicDryingTime(GameTestHelper helper) {
        DryingRecipe recipe = (DryingRecipe) helper.getLevel().getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, PrincipiaMagica.loc("drying/encrusted_relic"))).orElseThrow().value();
        return recipe.time();
    }

    /**
     * A weathered tablet of a taken up seshta has a third of its gaps filled, at least one, with their true principles, and is not solved.
     */
    public static void weatheredSeshtaIsPartlyFilled(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        grant(player, RelicFind.papyrusFactOf(PrincipiaResearch.SESHTA_NATRON.id()));
        RelicPayloadType.Pool pool = WeatheredSeshta.pool(RelicFind.of(player));
        helper.assertTrue(!pool.candidates().isEmpty(), "A taken up seshta with gaps can weather into a tablet");

        WeatheredSeshta tablet = (WeatheredSeshta) pool.candidates().get(0).make().apply(RandomSource.create(3L));
        SeshtaPapyrusData data = tablet.data();
        Seshta natron = natron(helper);
        long filled = data.gaps().stream().filter(SeshtaPapyrusData.Gap::isFilled).count();
        helper.assertTrue(filled >= 1, "A weathered tablet has at least one gap filled, got " + filled);
        helper.assertTrue(!data.solved(), "A weathered tablet is not solved");
        for (SeshtaPapyrusData.Gap gap : data.gaps()) {
            gap.filled().ifPresent(principle -> helper.assertTrue(principle.equals(natron.principles().get(gap.position())),
                    "A filled gap holds its true principle, position " + gap.position()));
        }
        helper.succeed();
    }

    /**
     * A complete tablet is solved, and reading it in the hand grants the seshta's fact, as a papyrus solved at the desk does.
     */
    public static void completeSeshtaIsSolvedAndGrantsItsFact(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        grant(player, RelicFind.papyrusFactOf(PrincipiaResearch.SESHTA_NATRON.id()));
        RelicPayloadType.Pool pool = CompleteSeshta.pool(RelicFind.of(player));
        helper.assertTrue(!pool.candidates().isEmpty(), "A taken up seshta can give a complete tablet");

        ItemStack tablet = pool.candidates().get(0).make().apply(RandomSource.create(5L)).unwrap();
        helper.assertTrue(SeshtaPapyrusItem.data(tablet).orElseThrow().solved(), "A complete tablet is solved");

        player.setItemInHand(InteractionHand.MAIN_HAND, tablet);
        InteractionResult result = tablet.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(result == InteractionResult.SUCCESS, "Reading a complete tablet should succeed, got " + result);
        helper.assertTrue(ResearchServices.state().getStateFor(player).hasFact(PrincipiaResearch.SESHTA_NATRON.id()),
                "Reading the complete tablet grants the seshta's fact");
        helper.succeed();
    }

    /**
     * The find replaces the vanilla find of a brushed block only when a brush dug it. For any other tool the vanilla loot stays exactly as it
     * is, and a fresh player's brush finds relics like anyone's.
     */
    public static void brushFindReplacesVanillaLoot(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        RelicFindModifier modifier = new RelicFindModifier(new LootItemCondition[0], IGlobalLootModifier.DEFAULT_PRIORITY, FindProfile.DEFAULT);
        ItemStack brush = new ItemStack(Items.BRUSH);
        ItemStack pickaxe = new ItemStack(Items.WOODEN_PICKAXE);

        boolean found = false;
        for (int attempt = 0; attempt < 200; attempt++) {
            List<ItemStack> loot = applyFind(helper, modifier, player, brush);
            helper.assertTrue(loot.size() == 1, "A brushed block gives one item, got " + loot.size());
            found |= loot.get(0).is(ItemRegistry.ENCRUSTED_RELIC.get());
        }
        helper.assertTrue(found, "A brush on a fresh player finds a relic in 200 digs");

        for (int attempt = 0; attempt < 20; attempt++) {
            List<ItemStack> other = applyFind(helper, modifier, player, pickaxe);
            helper.assertTrue(other.size() == 1 && other.get(0).is(Items.BRICK), "A tool that is not a brush leaves the vanilla loot, got " + other);
        }
        helper.succeed();
    }

    /**
     * The desert well table, rolled as brushing rolls it, gives relics to a fresh player through the global loot modifiers. This checks the
     * datagen activation and the modifier together.
     */
    public static void brushedDesertWellYieldsRelicToAFreshPlayer(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        LootTable table = helper.getLevel().getServer().reloadableRegistries()
                .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("minecraft", "archaeology/desert_well")));
        ItemStack brush = new ItemStack(Items.BRUSH);

        boolean found = false;
        for (long seed = 1; seed <= 200; seed++) {
            found |= table.getRandomItems(brushParams(helper, player, brush), seed).stream().anyMatch(stack -> stack.is(ItemRegistry.ENCRUSTED_RELIC.get()));
        }
        helper.assertTrue(found, "A fresh player's desert well yields a relic through the loot modifier");
        helper.succeed();
    }

    /**
     * The relic find modifiers reach the live loot pipeline: the server's loot modifier manager holds the modifier of every archaeology site,
     * and the desert well table, rolled as brushing rolls it, gives relics to a fresh player through them.
     */
    public static void relicFindModifiersAreLoadedIntoTheLootPipeline(GameTestHelper helper) {
        LootModifierManager manager = (LootModifierManager) helper.getLevel().getServer().getServerResources().managers()
                .getListener(NeoForgeReloadListeners.LOOT_MODIFIERS_KEY);
        for (Identifier id : RELIC_FIND_MODIFIERS) {
            helper.assertTrue(manager.getModifier(id) instanceof RelicFindModifier,
                    "The relic find modifier " + id + " should be loaded into the loot pipeline, got " + manager.getModifier(id));
        }

        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        LootTable desertWell = helper.getLevel().getServer().reloadableRegistries()
                .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("minecraft", "archaeology/desert_well")));
        ItemStack brush = new ItemStack(Items.BRUSH);
        boolean found = false;
        for (long seed = 1; seed <= 200; seed++) {
            found |= desertWell.getRandomItems(brushParams(helper, player, brush), seed).stream().anyMatch(stack -> stack.is(ItemRegistry.ENCRUSTED_RELIC.get()));
        }
        helper.assertTrue(found, "The desert well yields a relic through the loot modifier");
        helper.succeed();
    }

    /**
     * A focus scales a chain by the share of its principles in the focus: all in the focus weighs up to {@code 1 + focusBoost}, none keeps
     * the weight, and a profile with no focus does not scale at all.
     */
    public static void focusScalesChainsByTheirFocusPrinciples(GameTestHelper helper) {
        List<Holder<Principle>> silt = List.of(PrincipleRegistry.SILT);
        List<Holder<Principle>> sapSilt = List.of(PrincipleRegistry.SAP, PrincipleRegistry.SILT);
        List<Holder<Principle>> sap = List.of(PrincipleRegistry.SAP);
        FindProfile focused = new FindProfile(1.0, Map.of(), List.of(PrincipiaMagica.loc("silt")), 1.0);

        helper.assertTrue(focused.focusScale(silt) == 2.0, "A chain of the focus principle weighs 1 + boost, got " + focused.focusScale(silt));
        helper.assertTrue(focused.focusScale(sapSilt) == 1.5, "A half focus chain weighs halfway, got " + focused.focusScale(sapSilt));
        helper.assertTrue(focused.focusScale(sap) == 1.0, "A chain with no focus principle keeps its weight, got " + focused.focusScale(sap));
        helper.assertTrue(FindProfile.DEFAULT.focusScale(silt) == 1.0, "A profile with no focus does not scale");
        helper.succeed();
    }

    /**
     * The desert focus raises the teaching candidates over the default profile, since the desert focus shares its principles with most chains.
     */
    public static void focusedProfileRaisesTheTeachingCandidates(GameTestHelper helper) {
        RelicFind desert = new RelicFind(Set.of(), Set.of(), List.of(), FindProfiles.DESERT);
        RelicFind plain = new RelicFind(Set.of(), Set.of(), List.of(), FindProfile.DEFAULT);
        double focused = totalWeight(TeachingOstracon.pool(desert));
        double unfocused = totalWeight(TeachingOstracon.pool(plain));
        helper.assertTrue(focused > unfocused, "The desert focus should raise the candidates, got " + focused + " against " + unfocused);
        helper.succeed();
    }

    /**
     * The find profiles of the sites round-trip through their codec, the same codec the loot modifiers read their inline profile with.
     */
    public static void findProfilesRoundTripTheirCodec(GameTestHelper helper) {
        for (FindProfile profile : List.of(FindProfiles.DESERT, FindProfiles.OCEAN, FindProfiles.TRAIL, FindProfile.DEFAULT)) {
            Tag encoded = FindProfile.CODEC.encodeStart(NbtOps.INSTANCE, profile).getOrThrow();
            FindProfile decoded = FindProfile.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();
            helper.assertTrue(decoded.equals(profile), "The profile should round-trip, got " + decoded + " for " + profile);
        }
        helper.succeed();
    }

    /**
     * The chance of a profile decides whether a brush finds a relic: a zero chance never finds one, a full chance always does.
     */
    public static void profileChanceGatesTheFind(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        RandomSource random = RandomSource.create(11L);
        FindProfile never = new FindProfile(0.0, Map.of());
        FindProfile always = new FindProfile(1.0, Map.of());

        for (int attempt = 0; attempt < 50; attempt++) {
            helper.assertTrue(RelicFinds.roll(player, never, random).isEmpty(), "A zero chance never finds a relic");
        }
        helper.assertTrue(RelicFinds.roll(player, always, random).isPresent(), "A full chance always finds a relic");
        helper.succeed();
    }

    /**
     * @return the total weight of the candidates of a pool.
     */
    private static double totalWeight(RelicPayloadType.Pool pool) {
        double total = 0.0;
        for (RelicPayloadType.Candidate candidate : pool.candidates()) {
            total += candidate.weight();
        }
        return total;
    }

    /**
     * Runs the modifier on one vanilla find of a brushed archaeology block, with the tool and the player as brushing gives them.
     *
     * @return the loot after the modifier. The vanilla find is one brick.
     */
    private static List<ItemStack> applyFind(GameTestHelper helper, RelicFindModifier modifier, ServerPlayer player, ItemStack tool) {
        LootContext context = new LootContext.Builder(brushParams(helper, player, tool)).create(Optional.empty());
        ObjectArrayList<ItemStack> loot = new ObjectArrayList<>();
        loot.add(new ItemStack(Items.BRICK));
        return modifier.apply(loot, context);
    }

    /**
     * The loot parameters of a brushed archaeology block: the origin, the brushing player, the brush and the player's luck, as
     * {@code BrushableBlockEntity} gives them.
     */
    private static LootParams brushParams(GameTestHelper helper, ServerPlayer player, ItemStack tool) {
        return new LootParams.Builder(helper.getLevel())
                .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                .withParameter(LootContextParams.THIS_ENTITY, player)
                .withParameter(LootContextParams.TOOL, tool)
                .withLuck(0.0F)
                .create(LootContextParamSets.ARCHAEOLOGY);
    }

    static ItemStack natronPapyrus(ServerPlayer player) {
        ItemStack papyrus = SeshtaPapyrusItem.unboundTemplate(PrincipiaSeshta.NATRON.identifier()).create();
        SeshtaPapyrusItem.bind(papyrus, player);
        return papyrus;
    }

    static Seshta natron(GameTestHelper helper) {
        return helper.getLevel().registryAccess().lookupOrThrow(PrincipiaMagicaRegistries.Keys.SESHTA)
                .get(ResourceKey.create(PrincipiaMagicaRegistries.Keys.SESHTA, PrincipiaSeshta.NATRON.identifier()))
                .orElseThrow().value();
    }

    private static void grant(ServerPlayer player, Identifier fact) {
        ResearchServices.hooks().applyStateChange(player, () -> ResearchStateManager.get().grantFact(player, fact));
    }
}
