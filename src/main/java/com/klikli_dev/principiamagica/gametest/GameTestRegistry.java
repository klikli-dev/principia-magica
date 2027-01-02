// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

public class GameTestRegistry {

    public static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS =
            DeferredRegister.create(BuiltInRegistries.TEST_FUNCTION, PrincipiaMagica.MODID);

    /**
     * The codecs of the test environment definitions of this mod. A definition is saved and synced by its codec, and the codec is found by
     * identity in this registry, so each definition returns one codec registered here.
     */
    public static final DeferredRegister<MapCodec<? extends TestEnvironmentDefinition<?>>> TEST_ENVIRONMENT_DEFINITION_TYPES =
            DeferredRegister.create(BuiltInRegistries.TEST_ENVIRONMENT_DEFINITION_TYPE, PrincipiaMagica.MODID);

    /**
     * The ids of the test functions a {@code registerTest} call has wired to a test in this JVM. Checked at the end of
     * {@link #onRegisterGameTests} by {@link #assertEveryTestFunctionIsRegistered}, so a {@link #TEST_FUNCTIONS} entry
     * without its {@code registerTest} call fails registration loudly instead of silently never running.
     */
    private static final Set<Identifier> REGISTERED_TESTS = new HashSet<>();

    // --- Golem ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COUNTS_FOLLOW_THE_BOARDS_DIMENSION =
            TEST_FUNCTIONS.register("counts_follow_the_boards_dimension", () -> WorkshopCountsGameTests::countsFollowTheBoardsDimension);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> OPEN_NETHER_BOARD_IS_COUNTED =
            TEST_FUNCTIONS.register("open_nether_board_is_counted", () -> WorkshopCountsGameTests::openNetherBoardIsCounted);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOLEM_SWING_REACHES_TRACKING_MOCK_PLAYER =
            TEST_FUNCTIONS.register("golem_swing_reaches_tracking_mock_player", () -> GolemAnimationGameTests::swingReachesTrackingMockPlayer);

    // --- Refinement (PRINCIPIA-100) ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REFINEMENT_LIGHT_EXALTED_UNIONS =
            TEST_FUNCTIONS.register("refinement_light_exalted_unions", () -> RefinementGameTests::lightExaltedUnions);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REFINEMENT_DARK_EXALTED_UNIONS =
            TEST_FUNCTIONS.register("refinement_dark_exalted_unions", () -> RefinementGameTests::darkExaltedUnions);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REFINEMENT_FERMENTATION_FLIPS_FIRST_LINK =
            TEST_FUNCTIONS.register("refinement_fermentation_flips_first_link", () -> RefinementGameTests::fermentationFlipsFirstLink);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REFINEMENT_LUSTRAL_BASIN_NEEDS_SOLAR_BEAM =
            TEST_FUNCTIONS.register("refinement_lustral_basin_needs_solar_beam", () -> RefinementGameTests::lustralBasinNeedsSolarBeam);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REFINEMENT_ABZU_BASIN_NEEDS_LUNAR_BEAM =
            TEST_FUNCTIONS.register("refinement_abzu_basin_needs_lunar_beam", () -> RefinementGameTests::abzuBasinNeedsLunarBeam);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REFINEMENT_FERMENTING_VAT_EMITS_ISFET =
            TEST_FUNCTIONS.register("refinement_fermenting_vat_emits_isfet", () -> RefinementGameTests::fermentingVatEmitsIsfet);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REFINEMENT_T2_VESSELS_HOLD_FULL_T2_CHAINS =
            TEST_FUNCTIONS.register("refinement_t2_vessels_hold_full_t2_chains", () -> RefinementGameTests::t2VesselsHoldFullT2Chains);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REFINEMENT_MERIDIAN_BOOK_GATED_ON_BRASS =
            TEST_FUNCTIONS.register("refinement_meridian_book_gated_on_brass", () -> RefinementGameTests::meridianBookGatedOnBrass);

    // --- Great Work (PRINCIPIA-101) ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GREAT_WORK_ELECTRUM_APERTURE_UPGRADES_AND_GATES =
            TEST_FUNCTIONS.register("great_work_electrum_aperture_upgrades_and_gates", () -> GreatWorkGameTests::electrumApertureUpgradesAndGates);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GREAT_WORK_ELECTRUM_OBELISKS_BOOST_BALANCE =
            TEST_FUNCTIONS.register("great_work_electrum_obelisks_boost_balance", () -> GreatWorkGameTests::electrumObelisksBoostBalance);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GREAT_WORK_ELECTRUM_RELAY_MIRROR_LOW_LOSS =
            TEST_FUNCTIONS.register("great_work_electrum_relay_mirror_low_loss", () -> GreatWorkGameTests::electrumRelayMirrorLowLoss);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GREAT_WORK_ELECTRUM_LIBATION_PRISM_HOLDS_T3_LIMITS =
            TEST_FUNCTIONS.register("great_work_electrum_libation_prism_holds_t3_limits", () -> GreatWorkGameTests::electrumLibationPrismHoldsT3Limits);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GREAT_WORK_STACK_PROJECTION_AND_BYPRODUCT =
            TEST_FUNCTIONS.register("great_work_stack_projection_and_byproduct", () -> GreatWorkGameTests::stackProjectionAndByproduct);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GREAT_WORK_SIX_STEP_RITE =
            TEST_FUNCTIONS.register("great_work_six_step_rite", () -> GreatWorkGameTests::sixStepGreatWorkRite);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GREAT_WORK_SOLAR_AND_LUNAR_REJECTS_SOLAR_ONLY =
            TEST_FUNCTIONS.register("great_work_solar_and_lunar_rejects_solar_only", () -> GreatWorkGameTests::solarAndLunarRejectsSolarOnly);

    // --- Casting Stylus (PRINCIPIA-104) ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_CRAFT_AND_UPGRADE_PRESERVES_STATE =
            TEST_FUNCTIONS.register("stylus_casting_craft_and_upgrade_preserves_state", () -> CastingStylusGameTests::craftAndUpgradePreservesState);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_SHAFT_CAPS_AND_SKY_RATES =
            TEST_FUNCTIONS.register("stylus_casting_shaft_caps_and_sky_rates", () -> CastingStylusGameTests::shaftCapsAndSkyRates);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_PURE_PHIAL_RECHARGE_AND_REJECTION =
            TEST_FUNCTIONS.register("stylus_casting_pure_phial_recharge_and_rejection", () -> CastingStylusGameTests::purePhialRechargeAndRejection);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_OPEN_SKY_RECHARGE =
            TEST_FUNCTIONS.register("stylus_casting_open_sky_recharge", () -> CastingStylusGameTests::openSkyRecharge);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_LAMP_CONVERSION_AND_REMOTE_RECHARGE =
            TEST_FUNCTIONS.register("stylus_casting_lamp_conversion_and_remote_recharge", () -> CastingStylusGameTests::lampConversionAndRemoteRecharge);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_SIPPING_AND_KA_ACCOUNTING =
            TEST_FUNCTIONS.register("stylus_casting_sipping_and_ka_accounting", () -> CastingStylusGameTests::sippingAndKaAccounting);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_FULL_TANK_FALLTHROUGH =
            TEST_FUNCTIONS.register("stylus_casting_full_tank_fallthrough", () -> CastingStylusGameTests::fullTankFallthrough);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_REJECTS_MULTI_PRINCIPLE_CHAINS =
            TEST_FUNCTIONS.register("stylus_casting_rejects_multi_principle_chains", () -> CastingStylusGameTests::rejectsMultiPrincipleChains);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_LENS_POUCH_AND_SCROLLING =
            TEST_FUNCTIONS.register("stylus_casting_lens_pouch_and_scrolling", () -> CastingStylusGameTests::lensPouchAndScrolling);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_POUCH_NINE_SLOTS_AND_TOLERANCE =
            TEST_FUNCTIONS.register("stylus_casting_pouch_nine_slots_and_tolerance", () -> CastingStylusGameTests::pouchNineSlotsAndTolerance);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_POUCH_AUTO_SLIP =
            TEST_FUNCTIONS.register("stylus_casting_pouch_auto_slip", () -> CastingStylusGameTests::pouchAutoSlip);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_POUCH_LAYOUT =
            TEST_FUNCTIONS.register("stylus_casting_pouch_layout", () -> CastingStylusGameTests::pouchLayout);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_PHIAL_DUPE_PROTECTION =
            TEST_FUNCTIONS.register("stylus_casting_phial_dupe_protection", () -> CastingStylusGameTests::phialDupeProtection);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_COPPER_STYLUS_UNAFFECTED =
            TEST_FUNCTIONS.register("stylus_casting_copper_stylus_unaffected", () -> CastingStylusGameTests::copperStylusUnaffected);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_CLEAVING_SMELT_AND_SILK =
            TEST_FUNCTIONS.register("stylus_casting_cleaving_smelt_and_silk", () -> CastingStylusGameTests::cleavingSmeltAndSilk);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_SEARING_LANCE_AND_CRESCENT =
            TEST_FUNCTIONS.register("stylus_casting_searing_lance_and_crescent", () -> CastingStylusGameTests::searingLanceAndCrescent);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_PASSAGE_BLINK =
            TEST_FUNCTIONS.register("stylus_casting_passage_blink", () -> CastingStylusGameTests::passageBlink);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARDING_FLARE_AND_SEAL =
            TEST_FUNCTIONS.register("stylus_casting_warding_flare_and_seal", () -> CastingStylusGameTests::wardingFlareAndSeal);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_MENDING_VITAL_AND_WITHERING =
            TEST_FUNCTIONS.register("stylus_casting_mending_vital_and_withering", () -> CastingStylusGameTests::mendingVitalAndWithering);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_LENS_ORDER_AND_IMBUING_RECIPES =
            TEST_FUNCTIONS.register("stylus_casting_lens_order_and_imbuing_recipes", () -> CastingStylusGameTests::lensOrderAndImbuingRecipes);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_ILLUMINATION_SUN_MOTE =
            TEST_FUNCTIONS.register("stylus_casting_illumination_sun_mote", () -> CastingStylusGameTests::illuminationSunMote);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_ILLUMINATION_REVEAL_PULSE =
            TEST_FUNCTIONS.register("stylus_casting_illumination_reveal_pulse", () -> CastingStylusGameTests::illuminationRevealPulse);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_VERDURE_SUN_BLOOM =
            TEST_FUNCTIONS.register("stylus_casting_verdure_sun_bloom", () -> CastingStylusGameTests::verdureSunBloom);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_VERDURE_REAPING_ARC =
            TEST_FUNCTIONS.register("stylus_casting_verdure_reaping_arc", () -> CastingStylusGameTests::verdureReapingArc);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_SYNC_SCOPE =
            TEST_FUNCTIONS.register("stylus_casting_ward_sync_scope", () -> CastingStylusGameTests::wardSyncScope);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_MENDING_TARGETS_AND_SELF_HEAL =
            TEST_FUNCTIONS.register("stylus_casting_mending_targets_and_self_heal", () -> CastingStylusGameTests::mendingTargetsAndSelfHeal);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_ILLUMINATION_REVEAL_PULSE_NEAREST_FIRST =
            TEST_FUNCTIONS.register("stylus_casting_illumination_reveal_pulse_nearest_first", () -> PassageAnchorGameTests::revealPulseNearestFirst);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_BREAK_PREVENTION =
            TEST_FUNCTIONS.register("stylus_casting_ward_break_prevention", () -> WardedBlocksGameTests::wardBreakPrevention);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_EXPLOSION_AND_FIRE =
            TEST_FUNCTIONS.register("stylus_casting_ward_explosion_and_fire", () -> WardedBlocksGameTests::wardExplosionAndFire);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_PISTON_PUSH_AND_DESTROY_REACTION =
            TEST_FUNCTIONS.register("stylus_casting_ward_piston_push_and_destroy_reaction", () -> WardedBlocksGameTests::wardPistonPushAndDestroyReaction);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_PISTON_STICKY_PULL =
            TEST_FUNCTIONS.register("stylus_casting_ward_piston_sticky_pull", () -> WardedBlocksGameTests::wardPistonStickyPull);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_MOBS_GOLEMS_AND_CLEAVING =
            TEST_FUNCTIONS.register("stylus_casting_ward_mobs_golems_and_cleaving", () -> WardedBlocksGameTests::wardMobsGolemsAndCleaving);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_MULTIPART_AND_STATE_CHANGES =
            TEST_FUNCTIONS.register("stylus_casting_ward_multipart_and_state_changes", () -> WardedBlocksGameTests::wardMultipartAndStateChanges);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_HIT_BROADCAST_THROTTLE =
            TEST_FUNCTIONS.register("stylus_casting_ward_hit_broadcast_throttle", () -> WardedBlocksGameTests::wardHitBroadcastThrottle);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_SILVERFISH_NOT_MERGING =
            TEST_FUNCTIONS.register("stylus_casting_ward_silverfish_not_merging", () -> WardedBlocksGameTests::wardSilverfishDoesNotMerge);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_SEAL_COST_PER_BLOCK =
            TEST_FUNCTIONS.register("stylus_casting_ward_seal_cost_per_block", () -> WardedBlocksGameTests::wardSealCostPerBlock);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_PROTECTS_HOE =
            TEST_FUNCTIONS.register("stylus_casting_ward_protects_hoe", () -> WardedBlocksGameTests::wardProtectsHoe);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_PROTECTS_SHOVEL =
            TEST_FUNCTIONS.register("stylus_casting_ward_protects_shovel", () -> WardedBlocksGameTests::wardProtectsShovel);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_PROTECTS_AXE =
            TEST_FUNCTIONS.register("stylus_casting_ward_protects_axe", () -> WardedBlocksGameTests::wardProtectsAxe);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_PROTECTS_BONE_MEAL =
            TEST_FUNCTIONS.register("stylus_casting_ward_protects_bone_meal", () -> WardedBlocksGameTests::wardProtectsBoneMeal);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_PROTECTS_HONEYCOMB =
            TEST_FUNCTIONS.register("stylus_casting_ward_protects_honeycomb", () -> WardedBlocksGameTests::wardProtectsHoneycomb);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_PROTECTS_BUCKET =
            TEST_FUNCTIONS.register("stylus_casting_ward_protects_bucket", () -> WardedBlocksGameTests::wardProtectsBucket);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_PROTECTS_CREATIVE_TOOLS =
            TEST_FUNCTIONS.register("stylus_casting_ward_protects_creative_tools", () -> WardedBlocksGameTests::wardProtectsCreativeTools);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_ALLOWS_DOOR_USE =
            TEST_FUNCTIONS.register("stylus_casting_ward_allows_door_use", () -> WardedBlocksGameTests::wardAllowsDoorUse);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_SURVIVES_TYPE_CHANGE =
            TEST_FUNCTIONS.register("stylus_casting_ward_survives_type_change", () -> WardedBlocksGameTests::wardSurvivesTypeChange);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_REMOVED_ON_AIR =
            TEST_FUNCTIONS.register("stylus_casting_ward_removed_on_air", () -> WardedBlocksGameTests::wardRemovedOnAir);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_PROTECTS_OTHER_RIGHT_CLICKS =
            TEST_FUNCTIONS.register("stylus_casting_ward_protects_other_right_clicks",
                    () -> WardedBlocksGameTests::wardProtectsOtherRightClicks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_PROTECTS_DRAGON_EGG =
            TEST_FUNCTIONS.register("stylus_casting_ward_protects_dragon_egg",
                    () -> WardedBlocksGameTests::wardProtectsDragonEgg);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_PROTECTS_TNT =
            TEST_FUNCTIONS.register("stylus_casting_ward_protects_tnt",
                    () -> WardedBlocksGameTests::wardProtectsTnt);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_PROTECTS_DISPENSER_ACTIONS =
            TEST_FUNCTIONS.register("stylus_casting_ward_protects_dispenser_actions",
                    () -> WardedBlocksGameTests::wardProtectsDispenserActions);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_ALLOWS_HARMLESS_DISPENSE =
            TEST_FUNCTIONS.register("stylus_casting_ward_allows_harmless_dispense",
                    () -> WardedBlocksGameTests::wardAllowsHarmlessDispense);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_AREA_GROWTH =
            TEST_FUNCTIONS.register("stylus_casting_ward_area_growth",
                    () -> WardedBlocksGameTests::wardAreaGrowth);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_TREE_GROUND =
            TEST_FUNCTIONS.register("stylus_casting_ward_tree_ground",
                    () -> WardedBlocksGameTests::wardTreeGround);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_SCULK_SPREAD =
            TEST_FUNCTIONS.register("stylus_casting_ward_sculk_spread",
                    () -> WardedBlocksGameTests::wardSculkSpread);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_BRUSHABLE =
            TEST_FUNCTIONS.register("stylus_casting_ward_brushable",
                    () -> WardedBlocksGameTests::wardBrushable);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_TRIDENT_DRIPSTONE =
            TEST_FUNCTIONS.register("stylus_casting_ward_trident_dripstone",
                    () -> WardedBlocksGameTests::wardTridentDripstone);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_TURTLE_EGG =
            TEST_FUNCTIONS.register("stylus_casting_ward_turtle_egg",
                    () -> WardedBlocksGameTests::wardTurtleEgg);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_ENDER_EYE_FRAME =
            TEST_FUNCTIONS.register("stylus_casting_ward_ender_eye_frame",
                    () -> WardedBlocksGameTests::wardEnderEyeFrame);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_SPONGE =
            TEST_FUNCTIONS.register("stylus_casting_ward_sponge",
                    () -> WardedBlocksGameTests::wardSponge);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_BED_AND_ANCHOR_EXPLODE =
            TEST_FUNCTIONS.register("stylus_casting_ward_bed_and_anchor_explode",
                    () -> WardedBlocksGameTests::wardBedAndAnchorExplode);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_WARD_FULL_CUBE_GEOMETRY =
            TEST_FUNCTIONS.register("stylus_casting_ward_full_cube_geometry",
                    () -> WardedBlocksGameTests::wardFullCubeGeometry);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_CLEAVING_PROTECTION_AND_SPECIAL_DROPS =
            TEST_FUNCTIONS.register("stylus_casting_cleaving_protection_and_special_drops", () -> CastingStylusGameTests::cleavingProtectionAndSpecialDrops);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_CHANNEL_PERSISTS_AND_CONSUMES_ONLY_ON_EFFECT =
            TEST_FUNCTIONS.register("stylus_casting_channel_persists_and_consumes_only_on_effect", () -> CastingStylusGameTests::channelPersistsAndConsumesOnlyOnEffect);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_SOLAR_LANCE_DAMAGE_RATE =
            TEST_FUNCTIONS.register("stylus_casting_solar_lance_damage_rate", () -> CastingStylusGameTests::solarLanceDamageRateAndInvulnerabilityFrames);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_CLEAVING_TIME_AND_CONTINUATION =
            TEST_FUNCTIONS.register("stylus_casting_cleaving_time_and_continuation", () -> CastingStylusGameTests::cleavingTimeAndChannelContinuation);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_CLEAVING_BALANCE =
            TEST_FUNCTIONS.register("stylus_casting_cleaving_balance", () -> CastingStylusGameTests::cleavingBalanceAndExactDiscount);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_MENDING_FULL_HEALTH_SELF_HEAL =
            TEST_FUNCTIONS.register("stylus_casting_mending_full_health_self_heal", () -> CastingStylusGameTests::mendingFullHealthSelfHealConsumesNothing);    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_DRAG_RECHARGE_AND_NO_WORLD_RECHARGE =
            TEST_FUNCTIONS.register("stylus_casting_drag_recharge_and_no_world_recharge", () -> CastingStylusGameTests::dragRechargeBothDirectionsAndNoWorldRecharge);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_EFFECT_GEOMETRY_BOUNDS_AND_HANDEDNESS =
            TEST_FUNCTIONS.register("stylus_casting_effect_geometry_bounds_and_handedness", () -> CastingStylusGameTests::effectGeometryBoundsAndHandedness);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_PHIAL_PARTIAL_RECHARGE_KEEPS_REMAINDER =
            TEST_FUNCTIONS.register("stylus_casting_phial_partial_recharge_keeps_remainder", () -> CastingStylusGameTests::phialPartialRechargeKeepsRemainder);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_LAMP_SIPHON_AND_PLAIN_LENS_CAST =
            TEST_FUNCTIONS.register("stylus_casting_lamp_siphon_and_plain_lens_cast", () -> CastingStylusGameTests::lampSiphonAndPlainLensCast);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_COOLDOWN_CHECKS_AND_SEAL_COOLDOWN =
            TEST_FUNCTIONS.register("stylus_casting_cooldown_checks_and_seal_cooldown", () -> CastingStylusGameTests::cooldownChecksAndSealCooldown);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_GOLEM_DROPS_PLAYER_HARVESTER_IGNORES_MAIN_HAND =
            TEST_FUNCTIONS.register("stylus_casting_golem_drops_player_harvester_ignores_main_hand", () -> CastingStylusGameTests::golemDropsPlayerHarvesterIgnoresMainHand);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_DAMAGE_ATTRIBUTION_AND_PVP_RULES =
            TEST_FUNCTIONS.register("stylus_casting_damage_attribution_and_pvp_rules", () -> CastingStylusGameTests::damageAttributionAndPvpRules);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_VERDURE_AND_WARDING_PROTECTION =
            TEST_FUNCTIONS.register("stylus_casting_verdure_and_warding_protection", () -> CastingStylusGameTests::verdureAndWardingRespectProtection);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_INPUT_STATE_MACHINE =
            TEST_FUNCTIONS.register("stylus_casting_input_state_machine", () -> CastingStylusGameTests::inputStateMachineTransitions);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_HUD_LAYOUT =
            TEST_FUNCTIONS.register("stylus_casting_hud_layout", () -> CastingStylusGameTests::hudLayoutInvariants);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_ACTION_HINTS_LAYOUT =
            TEST_FUNCTIONS.register("stylus_casting_action_hints_layout", () -> CastingStylusGameTests::actionHintsLayoutInvariants);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CASTING_ACTION_PLAN =
            TEST_FUNCTIONS.register("stylus_casting_action_plan", () -> CastingStylusGameTests::actionPlanRows);

    // --- Travel Anchors and Passage (PRINCIPIA-104 step 2b) ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PASSAGE_ANCHOR_REGISTRATION_AND_NAMING =
            TEST_FUNCTIONS.register("passage_anchor_registration_and_naming", () -> PassageAnchorGameTests::registrationAndNaming);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PASSAGE_ANCHOR_SYNC_AND_CODEC_VALIDATION =
            TEST_FUNCTIONS.register("passage_anchor_sync_and_codec_validation", () -> PassageAnchorGameTests::syncAndCodecValidation);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PASSAGE_ANCHOR_STALE_PRUNING_AND_BLOCKED_HEADROOM =
            TEST_FUNCTIONS.register("passage_anchor_stale_pruning_and_blocked_headroom", () -> PassageAnchorGameTests::stalePruningAndBlockedHeadroom);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PASSAGE_ANCHOR_RANGES_AND_COST =
            TEST_FUNCTIONS.register("passage_anchor_ranges_and_cost", () -> PassageAnchorGameTests::rangesAndCost);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PASSAGE_ANCHOR_ANCHOR_STEP_SUCCESS_RANGE_AND_COST =
            TEST_FUNCTIONS.register("passage_anchor_anchor_step_success_range_and_cost", () -> PassageAnchorGameTests::anchorStepSuccessRangeAndCost);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PASSAGE_ANCHOR_STANDALONE_USE =
            TEST_FUNCTIONS.register("passage_anchor_standalone_use", () -> PassageAnchorGameTests::standaloneUse);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PASSAGE_ANCHOR_AIM_FUNCTION =
            TEST_FUNCTIONS.register("passage_anchor_aim_function", () -> PassageAnchorGameTests::aimFunction);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PASSAGE_ANCHOR_MOON_STEP_SAFETY =
            TEST_FUNCTIONS.register("passage_anchor_moon_step_safety", () -> PassageAnchorGameTests::moonStepSafety);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PASSAGE_ANCHOR_SYNC_BATCHES_ABOVE_4096_ANCHORS =
            TEST_FUNCTIONS.register("passage_anchor_sync_batches_above_4096_anchors", () -> PassageAnchorGameTests::syncBatchesAbove4096Anchors);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PASSAGE_ANCHOR_MOON_STEP_KEEPS_HEIGHT_AND_STEPS_UP =
            TEST_FUNCTIONS.register("passage_anchor_moon_step_keeps_height_and_steps_up", () -> PassageAnchorGameTests::moonStepKeepsHeightAndStepsUp);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PASSAGE_ANCHOR_TELEPORT_CHEAP_CHECKS_AND_FAILURE_RATE_LIMIT =
            TEST_FUNCTIONS.register("passage_anchor_teleport_cheap_checks_and_failure_rate_limit", () -> PassageAnchorGameTests::teleportCheapChecksAndFailureRateLimit);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PASSAGE_ANCHOR_LIST_FILTER_SORT_AND_STATUS =
            TEST_FUNCTIONS.register("passage_anchor_list_filter_sort_and_status", () -> PassageAnchorGameTests::listFilterSortAndStatus);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PASSAGE_ANCHOR_TELEPORT_REQUEST_VALIDATION =
            TEST_FUNCTIONS.register("passage_anchor_teleport_request_validation", () -> PassageAnchorGameTests::teleportRequestValidation);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PASSAGE_ANCHOR_ICON_CODEC_AND_LEGACY_LOAD =
            TEST_FUNCTIONS.register("passage_anchor_icon_codec_and_legacy_load", () -> PassageAnchorGameTests::iconCodecAndLegacyLoad);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PASSAGE_ANCHOR_UPDATE_VALIDATION =
            TEST_FUNCTIONS.register("passage_anchor_update_validation", () -> PassageAnchorGameTests::updateValidation);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PASSAGE_ANCHOR_DELTA_AND_DROP_ICON =
            TEST_FUNCTIONS.register("passage_anchor_delta_and_drop_icon", () -> PassageAnchorGameTests::deltaAndDropIcon);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PASSAGE_ANCHOR_OPENING_PRIORITY =
            TEST_FUNCTIONS.register("passage_anchor_opening_priority", () -> PassageAnchorGameTests::openingPriority);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PASSAGE_ANCHOR_COLOR_CODEC_AND_VALIDATION =
            TEST_FUNCTIONS.register("passage_anchor_color_codec_and_validation", () -> PassageAnchorGameTests::colorCodecAndValidation);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PASSAGE_ANCHOR_COLOR_HEX_PARSING =
            TEST_FUNCTIONS.register("passage_anchor_color_hex_parsing", () -> PassageAnchorGameTests::colorHexParsing);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PASSAGE_ANCHOR_EDIT_LAYOUT =
            TEST_FUNCTIONS.register("passage_anchor_edit_layout", () -> PassageAnchorGameTests::editLayoutGeometry);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PASSAGE_ANCHOR_ELEVATOR_UP_DOWN_NEAREST_AND_OFFSET =
            TEST_FUNCTIONS.register("passage_anchor_elevator_up_down_nearest_and_offset", () -> PassageAnchorGameTests::elevatorUpDownNearestAndOffset);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PASSAGE_ANCHOR_ELEVATOR_BLOCKED_SEALED_RANGE_AND_ELIGIBILITY =
            TEST_FUNCTIONS.register("passage_anchor_elevator_blocked_sealed_range_and_eligibility", () -> PassageAnchorGameTests::elevatorBlockedSealedRangeAndEligibility);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOLEM_SPAWNS_WITH_BRAIN =
            TEST_FUNCTIONS.register("golem_spawns_with_brain", () -> GolemGameTests::spawnsWithBrain);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> QUICKENED_CLAY_HEALS_GOLEM =
            TEST_FUNCTIONS.register("quickened_clay_heals_golem", () -> GolemGameTests::quickenedClayHealsGolem);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WOOD_GOLEM_REGENERATES =
            TEST_FUNCTIONS.register("wood_golem_regenerates", () -> GolemGameTests::woodGolemRegenerates);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORK_ZONE_CONTAINS_AND_ITERATES =
            TEST_FUNCTIONS.register("work_zone_contains_and_iterates", () -> GolemGameTests::workZoneContainsAndIterates);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FLAT_AND_VOLUME_ZONES =
            TEST_FUNCTIONS.register("flat_and_volume_zones", () -> GolemGameTests::flatAndVolumeZones);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BREAKING_GLYPH_KEEPS_FOOTPRINT =
            TEST_FUNCTIONS.register("breaking_glyph_keeps_footprint", () -> GolemGameTests::breakingGlyphKeepsFootprint);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONTAINER_ROLE_CYCLES =
            TEST_FUNCTIONS.register("container_role_cycles", () -> GolemGameTests::containerRoleCycles);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKPLACE_CODEC_ROUND_TRIPS =
            TEST_FUNCTIONS.register("workplace_codec_round_trips", () -> GolemGameTests::workplaceCodecRoundTrips);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORK_RESERVATIONS_ARE_EXCLUSIVE =
            TEST_FUNCTIONS.register("work_reservations_are_exclusive", () -> GolemGameTests::workReservationsAreExclusive);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STALE_DEPOSIT_LINK_MAKES_GOLEM_WAIT =
            TEST_FUNCTIONS.register("stale_deposit_link_makes_golem_wait", () -> GolemGameTests::staleDepositLinkMakesGolemWait);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKPLACE_DEFAULTS_LINK_ADJACENT_CHEST =
            TEST_FUNCTIONS.register("workplace_defaults_link_adjacent_chest", () -> GolemGameTests::workplaceDefaultsLinkAdjacentChest);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PURPOSELESS_GOLEM_STAYS_AND_CANNOT_WORK =
            TEST_FUNCTIONS.register("purposeless_golem_stays_and_cannot_work", () -> GolemGameTests::purposelessGolemStaysAndCannotWork);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AXIOM_ENABLES_WORK_AND_REMOVAL_RETURNS_TO_STAY =
            TEST_FUNCTIONS.register("axiom_enables_work_and_removal_returns_to_stay", () -> GolemGameTests::axiomEnablesWorkAndRemovalReturnsToStay);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLACED_GOLEM_WITHOUT_AXIOM_IS_PURPOSELESS =
            TEST_FUNCTIONS.register("placed_golem_without_axiom_is_purposeless", () -> GolemGameTests::placedGolemWithoutAxiomIsPurposeless);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DEFAULTS_KEEP_CONFIGURED_WORKPLACE =
            TEST_FUNCTIONS.register("defaults_keep_configured_workplace", () -> GolemGameTests::defaultsKeepConfiguredWorkplace);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REMOVING_AXIOM_KEEPS_FOLLOW =
            TEST_FUNCTIONS.register("removing_axiom_keeps_follow", () -> GolemGameTests::removingAxiomKeepsFollow);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AXIOM_GIVEN_STARTS_WORK_IN_DEFAULT_AREA =
            TEST_FUNCTIONS.register("axiom_given_starts_work_in_default_area", () -> GolemGameTests::axiomGivenStartsWorkInDefaultArea);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AXIOM_GIVEN_KEEPS_CONFIGURED_WORKPLACE =
            TEST_FUNCTIONS.register("axiom_given_keeps_configured_workplace", () -> GolemGameTests::axiomGivenKeepsConfiguredWorkplace);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NON_OWNER_CANNOT_GIVE_AXIOM =
            TEST_FUNCTIONS.register("non_owner_cannot_give_axiom", () -> GolemGameTests::nonOwnerCannotGiveAxiom);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AXIOM_GIVEN_HARVESTS_FIELD =
            TEST_FUNCTIONS.register("axiom_given_harvests_field", () -> GolemGameTests::axiomGivenHarvestsField);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IN_WORLD_TOOL_EQUIP_SWAPS_TOOLS =
            TEST_FUNCTIONS.register("in_world_tool_equip_swaps_tools", () -> GolemGameTests::inWorldToolEquipSwapsTools);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CARRY_IS_ONLY_NON_TOOL_ITEMS =
            TEST_FUNCTIONS.register("carry_is_only_non_tool_items", () -> GolemGameTests::carryIsOnlyNonToolItems);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AXIOM_GIVEN_LUMBERJACK_WITHOUT_AXE_REPORTS_MISSING_TOOL =
            TEST_FUNCTIONS.register("axiom_given_lumberjack_without_axe_reports_missing_tool", () -> GolemGameTests::axiomGivenLumberjackWithoutAxeReportsMissingTool);

    // --- Golem removal ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DEATH_DROPS_CONTENTS_EQUIPMENT_AND_AXIOM =
            TEST_FUNCTIONS.register("death_drops_contents_equipment_and_axiom", () -> GolemRemovalGameTests::deathDropsContentsEquipmentAndAxiom);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DEATH_WITHOUT_AXIOM_DROPS_NO_AXIOM =
            TEST_FUNCTIONS.register("death_without_axiom_drops_no_axiom", () -> GolemRemovalGameTests::deathWithoutAxiomDropsNoAxiom);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DISCARDED_GOLEM_DROPS_NOTHING =
            TEST_FUNCTIONS.register("discarded_golem_drops_nothing", () -> GolemRemovalGameTests::discardedGolemDropsNothing);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_PICKUP_KEEPS_INVENTORY_ON_GOLEM_ITEM =
            TEST_FUNCTIONS.register("stylus_pickup_keeps_inventory_on_golem_item", () -> GolemRemovalGameTests::stylusPickupKeepsInventoryOnGolemItem);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_PICKUP_AND_PLACE_AT_NEW_LOCATION_KEEPS_WORKPLACE =
            TEST_FUNCTIONS.register("stylus_pickup_and_place_at_new_location_keeps_workplace", () -> GolemRemovalGameTests::stylusPickupAndPlaceAtNewLocationKeepsWorkplace);

    // --- Golem wipe protection ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOLEM_WIPE_BROAD_KILL_SPARES_GOLEMS =
            TEST_FUNCTIONS.register("golem_wipe_broad_kill_spares_golems", () -> GolemWipeProtectionGameTests::broadKillSparesGolems);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOLEM_WIPE_EXECUTE_AS_BROAD_KILL_SPARES_GOLEMS =
            TEST_FUNCTIONS.register("golem_wipe_execute_as_broad_kill_spares_golems", () -> GolemWipeProtectionGameTests::executeAsBroadKillSparesGolems);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOLEM_WIPE_TARGETED_TYPE_KILL_REMOVES_GOLEM =
            TEST_FUNCTIONS.register("golem_wipe_targeted_type_kill_removes_golem", () -> GolemWipeProtectionGameTests::targetedTypeKillRemovesGolem);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOLEM_WIPE_TARGETED_UUID_AND_SINGLE_KILL_REMOVES_GOLEM =
            TEST_FUNCTIONS.register("golem_wipe_targeted_uuid_and_single_kill_removes_golem", () -> GolemWipeProtectionGameTests::targetedUuidAndSingleKillRemovesGolem);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOLEM_WIPE_TARGETED_NAME_AND_TAG_KILL_REMOVES_GOLEM =
            TEST_FUNCTIONS.register("golem_wipe_targeted_name_and_tag_kill_removes_golem", () -> GolemWipeProtectionGameTests::targetedNameAndTagKillRemovesGolem);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOLEM_WIPE_DIRECT_KILL_API_BLOCKED_WHILE_NORMAL_DAMAGE_KILLS =
            TEST_FUNCTIONS.register("golem_wipe_direct_kill_api_blocked_while_normal_damage_kills", () -> GolemWipeProtectionGameTests::directKillApiBlockedWhileNormalDamageKills);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOLEM_WIPE_CONFIG_DISABLED_ALLOWS_BROAD_KILL =
            TEST_FUNCTIONS.register("golem_wipe_config_disabled_allows_broad_kill", () -> GolemWipeProtectionGameTests::configDisabledAllowsBroadKill);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOLEM_WIPE_IMPLEMENTS_OWNABLE_ENTITY =
            TEST_FUNCTIONS.register("golem_wipe_implements_ownable_entity", () -> GolemWipeProtectionGameTests::implementsOwnableEntity);

    // --- Golem stylus ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONTAINER_LINK_CYCLES =
            TEST_FUNCTIONS.register("container_link_cycles", () -> StylusGameTests::containerLinkCycles);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REMOVE_LINK_KEEPS_FOOTPRINT =
            TEST_FUNCTIONS.register("remove_link_keeps_footprint", () -> StylusGameTests::removeLinkKeepsFootprint);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> OVERSIZED_FOOTPRINT_IS_REJECTED =
            TEST_FUNCTIONS.register("oversized_footprint_is_rejected", () -> StylusGameTests::oversizedFootprintIsRejected);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ERASE_REMOVES_ONLY_THE_CHOSEN_BOUNDARY =
            TEST_FUNCTIONS.register("erase_removes_only_the_chosen_boundary", () -> StylusGameTests::eraseRemovesOnlyTheChosenBoundary);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COPY_AND_PASTE_KEEPS_RELATIVE_LAYOUT =
            TEST_FUNCTIONS.register("copy_and_paste_keeps_relative_layout", () -> StylusGameTests::copyAndPasteKeepsRelativeLayout);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> 
ZONE_BOX_TARGETING_PICKS_NEAREST_AND_FLOATING_BOXES =
            TEST_FUNCTIONS.register("zone_box_targeting_picks_nearest_and_floating_boxes", () -> StylusGameTests::zoneBoxTargetingPicksNearestAndFloatingBoxes);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> 
RIGHT_CLICK_BLOCK_SUPPRESSES_BLOCK_USE_WHEN_GOLEM_SELECTED =
            TEST_FUNCTIONS.register("right_click_block_suppresses_block_use_when_golem_selected", () -> StylusGameTests::rightClickBlockSuppressesBlockUseWhenGolemSelected);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COPPER_STYLUS_RETURNED_BY_CRAFTING_RECIPES =
            TEST_FUNCTIONS.register("copper_stylus_returned_by_crafting_recipes", () -> StylusGameTests::copperStylusReturnedByCraftingRecipes);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> EIGHT_CORNERS_RAYCAST_AND_OCCLUSION =
            TEST_FUNCTIONS.register("eight_corners_raycast_and_occlusion", () -> StylusGameTests::eightCornersRaycastAndOcclusion);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CORNER_RESIZE_MOVES_COPLANAR_CORNERS_AND_PUSHES_FLAT_BOX =
            TEST_FUNCTIONS.register("corner_resize_moves_coplanar_corners_and_pushes_flat_box", () -> StylusGameTests::cornerResizeMovesCoplanarCornersAndPushesFlatBox);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PICK_UP_MOVE_AND_CANCEL_CORNER =
            TEST_FUNCTIONS.register("pick_up_move_and_cancel_corner", () -> StylusGameTests::pickUpMoveAndCancelCorner);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CORNER_MOVE_PRESERVES_PLANTING_MEMORY =
            TEST_FUNCTIONS.register("corner_move_preserves_planting_memory", () -> StylusGameTests::cornerMovePreservesPlantingMemory);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CROUCH_RIGHT_CLICK_DISCARDS_STUCK_CORNER_MOVE =
            TEST_FUNCTIONS.register("crouch_right_click_discards_stuck_corner_move", () -> StylusGameTests::crouchRightClickDiscardsStuckCornerMove);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CANCEL_MOVE_KEPT_UNTIL_GOLEM_IS_REACHABLE =
            TEST_FUNCTIONS.register("cancel_move_kept_until_golem_is_reachable", () -> StylusGameTests::cancelMoveKeptUntilGolemIsReachable);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_PLACEMENT_REJECTS_SHARED_CORNER_BLOCK =
            TEST_FUNCTIONS.register("production_placement_rejects_shared_corner_block", () -> StylusGameTests::productionPlacementRejectsSharedCornerBlock);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RESIZE_REJECTS_SHARED_CORNER_BLOCK =
            TEST_FUNCTIONS.register("production_resize_rejects_shared_corner_block", () -> StylusGameTests::productionResizeRejectsSharedCornerBlock);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_PICK_UP_REFUSED_WHILE_CORNER_PENDING =
            TEST_FUNCTIONS.register("stylus_pick_up_refused_while_corner_pending", () -> StylusGameTests::pickUpRefusedWhileCornerPending);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_PICK_UP_CLEARS_STALE_SELECTION =
            TEST_FUNCTIONS.register("stylus_pick_up_clears_stale_selection", () -> StylusGameTests::pickUpClearsStaleSelection);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_EMPTIED_WORKPLACE_STAYS_EMPTY =
            TEST_FUNCTIONS.register("stylus_emptied_workplace_stays_empty", () -> StylusGameTests::emptiedWorkplaceStaysEmptyOnNewAxiom);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_PASTE_KEEPS_OTHER_DIMENSIONS =
            TEST_FUNCTIONS.register("stylus_paste_keeps_other_dimensions", () -> StylusGameTests::pasteKeepsFootprintsOfOtherDimensions);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SNEAK_RIGHT_CLICK_INSIDE_FOOTPRINT_KEEPS_FOOTPRINT =
            TEST_FUNCTIONS.register("sneak_right_click_inside_footprint_keeps_footprint", () -> StylusGameTests::sneakRightClickInsideFootprintKeepsFootprint);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IMPRINT_TABLET_COPIES_PASTES_AND_CLEARS =
            TEST_FUNCTIONS.register("imprint_tablet_copies_pastes_and_clears", () -> StylusGameTests::imprintTabletCopiesPastesAndClears);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CREATIVE_STYLUS_SELECTS_GOLEM =
            TEST_FUNCTIONS.register("creative_stylus_selects_golem", () -> StylusGameTests::creativeStylusSelectsGolem);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_UNLINKS_BROKEN_CONTAINER =
            TEST_FUNCTIONS.register("stylus_unlinks_broken_container", () -> StylusGameTests::stylusUnlinksBrokenContainer);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NEW_LINK_PRUNES_BROKEN_CONTAINER_LINKS =
            TEST_FUNCTIONS.register("new_link_prunes_broken_container_links", () -> StylusGameTests::newLinkPrunesBrokenContainerLinks);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LINK_TARGET_PICKS_NEAREST_BOX_AND_YIELDS_TO_BLOCKS =
            TEST_FUNCTIONS.register("link_target_picks_nearest_box_and_yields_to_blocks", () -> StylusGameTests::linkTargetPicksNearestBoxAndYieldsToBlocks);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TARGETED_CONTAINER_LINKS_ON_CLICKED_FACE =
            TEST_FUNCTIONS.register("targeted_container_links_on_clicked_face", () -> StylusGameTests::targetedContainerLinksOnClickedFace);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_CLICK_OUTCOMES_AND_ROLE_CYCLE =
            TEST_FUNCTIONS.register("stylus_click_outcomes_and_role_cycle", () -> StylusGameTests::stylusClickOutcomesAndRoleCycle);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TARGETED_AIR_LINK_CYCLES_AND_REMOVES =
            TEST_FUNCTIONS.register("targeted_air_link_cycles_and_removes", () -> StylusGameTests::targetedAirLinkCyclesAndRemoves);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LINK_SIDE_FALLS_BACK_TO_EXPOSED_FACE =
            TEST_FUNCTIONS.register("link_side_falls_back_to_exposed_face", () -> StylusGameTests::linkSideFallsBackToExposedFace);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRUNE_KEEPS_LINKS_IT_CANNOT_JUDGE =
            TEST_FUNCTIONS.register("prune_keeps_links_it_cannot_judge", () -> StylusGameTests::pruneKeepsLinksItCannotJudge);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORK_AREA_DIMENSION_PREVENTS_CROSS_DIMENSION_WEIRDNESS =
            TEST_FUNCTIONS.register("work_area_dimension_prevents_cross_dimension_weirdness", () -> StylusGameTests::workAreaDimensionPreventsCrossDimensionWeirdness);

    // --- Golem menu ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> JOB_OPTIONS_ONLY_ACCEPT_DECLARED_KEYS =
            TEST_FUNCTIONS.register("job_options_only_accept_declared_keys", () -> GolemMenuGameTests::jobOptionsOnlyAcceptDeclaredKeys);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ZONE_AND_LINK_INDICES_ARE_VALIDATED =
            TEST_FUNCTIONS.register("zone_and_link_indices_are_validated", () -> GolemMenuGameTests::linkIndicesAreValidated);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CLEAR_LINKS_KEEPS_FOOTPRINTS_AND_REFUSES_EMPTY =
            TEST_FUNCTIONS.register("clear_links_keeps_footprints_and_refuses_empty", () -> GolemMenuGameTests::clearLinksKeepsFootprintsAndRefusesEmpty);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AXIOM_SLOT_INSTALLS_JOB =
            TEST_FUNCTIONS.register("axiom_slot_installs_job", () -> GolemMenuGameTests::axiomSlotInstallsJob);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AXIOM_SLOT_PICKUP_RETURNS_AXIOM_ONCE =
            TEST_FUNCTIONS.register("axiom_slot_pickup_returns_axiom_once", () -> GolemMenuGameTests::axiomSlotPickupReturnsAxiomOnce);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AXIOM_SLOT_SWAP_RETURNS_PREVIOUS_AXIOM =
            TEST_FUNCTIONS.register("axiom_slot_swap_returns_previous_axiom", () -> GolemMenuGameTests::axiomSlotSwapReturnsPreviousAxiom);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AXIOM_SHIFT_CLICK_INSTALLS_JOB =
            TEST_FUNCTIONS.register("axiom_shift_click_installs_job", () -> GolemMenuGameTests::axiomShiftClickInstallsJob);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOOL_SLOT_ACCEPTS_TOOL_WITHOUT_JOB =
            TEST_FUNCTIONS.register("tool_slot_accepts_tool_without_job", () -> GolemMenuGameTests::toolSlotAcceptsToolWithoutJob);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOLEM_SIDE_SLOTS_INACTIVE_ON_JOB_TAB =
            TEST_FUNCTIONS.register("golem_side_slots_inactive_on_job_tab", () -> GolemMenuGameTests::golemSideSlotsInactiveOnJobTab);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHIFT_CLICK_ON_JOB_TAB_DOES_NOT_ENTER_GOLEM_INVENTORY =
            TEST_FUNCTIONS.register("shift_click_on_job_tab_does_not_enter_golem_inventory", () -> GolemMenuGameTests::shiftClickOnJobTabDoesNotEnterGolemInventory);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> JOB_TAB_NEEDS_AXIOM =
            TEST_FUNCTIONS.register("job_tab_needs_axiom", () -> GolemMenuGameTests::jobTabNeedsAxiom);

    // --- Farming ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FARMING_HARVEST_AND_REPLANT =
            TEST_FUNCTIONS.register("farming_harvest_and_replant", () -> FarmingGameTests::harvestAndReplant);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> 
STACKED_FARM_VOLUME_COVERS_EVERY_LAYER =
            TEST_FUNCTIONS.register("stacked_farm_volume_covers_every_layer", () -> FarmingGameTests::stackedFarmVolumeCoversEveryLayer);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FARMING_DEPOSIT_FULL_INVENTORY =
            TEST_FUNCTIONS.register("farming_deposit_full_inventory", () -> FarmingGameTests::depositFullInventory);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FARMING_DEPOSIT_SKIPS_FULL_CHEST =
            TEST_FUNCTIONS.register("farming_deposit_skips_full_chest", () -> FarmingGameTests::depositSkipsFullChest);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FARMING_RESTOCK_AND_PLANT =
            TEST_FUNCTIONS.register("farming_restock_and_plant", () -> FarmingGameTests::restockAndPlant);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FARMING_RESTOCK_AND_PLANT_WITH_HOE =
            TEST_FUNCTIONS.register("farming_restock_and_plant_with_hoe", () -> FarmingGameTests::restockAndPlantWithHoe);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FARMING_TILLS_THEN_RESTOCKS_AND_PLANTS =
            TEST_FUNCTIONS.register("farming_tills_then_restocks_and_plants", () -> FarmingGameTests::tillsThenRestocksAndPlants);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FARMING_CLEARS_GRASS_THEN_TILLS_AND_PLANTS =
            TEST_FUNCTIONS.register("farming_clears_grass_then_tills_and_plants", () -> FarmingGameTests::clearsGrassThenTillsAndPlants);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FARMING_ENABLING_TILL_AFTER_IDLE_STARTS_TILLING =
            TEST_FUNCTIONS.register("farming_enabling_till_after_idle_starts_tilling", () -> FarmingGameTests::enablingTillAfterIdleStartsTilling);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FARMING_STACKED_PLANT_KEEPS_BASE =
            TEST_FUNCTIONS.register("farming_stacked_plant_keeps_base", () -> FarmingGameTests::stackedPlantKeepsBase);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FARMING_GOURD_HARVEST_KEEPS_STEM =
            TEST_FUNCTIONS.register("farming_gourd_harvest_keeps_stem", () -> FarmingGameTests::gourdHarvestKeepsStem);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FARMING_BERRY_BUSH_RESETS =
            TEST_FUNCTIONS.register("farming_berry_bush_resets", () -> FarmingGameTests::berryBushResets);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FARMING_TILLS_DIRT_WITH_HOE =
            TEST_FUNCTIONS.register("farming_tills_dirt_with_hoe", () -> FarmingGameTests::tillsDirtWithHoe);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FARMING_TILL_WITHOUT_HOE_REPORTS_MISSING_TOOL =
            TEST_FUNCTIONS.register("farming_till_without_hoe_reports_missing_tool", () -> FarmingGameTests::tillWithoutHoeReportsMissingTool);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FARMING_PLANTING_WITHOUT_SEEDS_REPORTS_NEEDS_SUPPLIES =
            TEST_FUNCTIONS.register("farming_planting_without_seeds_reports_needs_supplies", () -> FarmingGameTests::plantingWithoutSeedsReportsNeedsSupplies);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FARMING_BONEMEAL_GROWS_CROPS =
            TEST_FUNCTIONS.register("farming_bonemeal_grows_crops", () -> FarmingGameTests::bonemealGrowsCrops);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FARMING_TWO_GOLEMS_SHARE_FIELD =
            TEST_FUNCTIONS.register("farming_two_golems_share_field", () -> FarmingGameTests::twoGolemsShareField);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FARMING_TASK_SHOWS_HARVEST =
            TEST_FUNCTIONS.register("farming_task_shows_harvest", () -> FarmingGameTests::taskShowsHarvestWhileHarvesting);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FARMING_AXIOM_ROUND_TRIPS =
            TEST_FUNCTIONS.register("farming_axiom_round_trips", () -> FarmingGameTests::farmingAxiomRoundTrips);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FARMING_FIELD_MEMORY_PRUNES_STALE_SPOTS =
            TEST_FUNCTIONS.register("farming_field_memory_prunes_stale_spots", () -> FarmingGameTests::fieldMemoryPrunesStaleSpots);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FARMING_CLEARS_OBSTRUCTIONS_FOR_PLANTING =
            TEST_FUNCTIONS.register("farming_clears_obstructions_for_planting", () -> FarmingGameTests::clearsObstructionsForPlanting);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FARMING_OBSTRUCTIONS_STAY_WHEN_OPTION_OFF =
            TEST_FUNCTIONS.register("farming_obstructions_stay_when_option_off", () -> FarmingGameTests::obstructionsStayWhenOptionOff);

    // --- Seal ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_SORTED_ACCEPTS_MATCHING_WHEN_EMPTY =
            TEST_FUNCTIONS.register("seal_sorted_accepts_matching_when_empty", () -> SealGameTests::sealSortedAcceptsMatchingWhenEmpty);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_SORTED_REJECTS_NON_MATCHING =
            TEST_FUNCTIONS.register("seal_sorted_rejects_non_matching", () -> SealGameTests::sealSortedRejectsNonMatching);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_MISPLACED_MOVES_TO_CATCH_ALL =
            TEST_FUNCTIONS.register("seal_misplaced_moves_to_catch_all", () -> SealGameTests::sealMisplacedMovesToCatchAll);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_MISPLACED_MOVES_TO_MATCHING_SEALED_HOME =
            TEST_FUNCTIONS.register("seal_misplaced_moves_to_matching_sealed_home", () -> SealGameTests::sealMisplacedMovesToMatchingSealedHome);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_MISPLACED_STAYS_WITHOUT_DESTINATION =
            TEST_FUNCTIONS.register("seal_misplaced_stays_without_destination", () -> SealGameTests::sealMisplacedStaysWithoutDestination);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_DOUBLE_CHEST_HALVES_COMBINE_WITH_ANY =
            TEST_FUNCTIONS.register("seal_double_chest_halves_combine_with_any", () -> SealGameTests::sealDoubleChestHalvesCombineWithAny);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_TWO_MATCHING_SEALED_CONTAINERS_DO_NOT_LOOP =
            TEST_FUNCTIONS.register("seal_two_matching_sealed_containers_do_not_loop", () -> SealGameTests::sealTwoMatchingSealedContainersDoNotLoop);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_UNCONFIGURED_DOES_NOT_FILTER =
            TEST_FUNCTIONS.register("seal_unconfigured_does_not_filter", () -> SealGameTests::sealUnconfiguredDoesNotFilter);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_CATCH_ALL_SEAL_IS_LABEL_ONLY =
            TEST_FUNCTIONS.register("seal_catch_all_seal_is_label_only", () -> SealGameTests::sealCatchAllSealIsLabelOnly);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_POPS_OFF_WHEN_SUPPORT_LOSES_HANDLER =
            TEST_FUNCTIONS.register("seal_pops_off_when_support_loses_handler", () -> SealBlockGameTests::sealPopsOffWhenSupportLosesHandler);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_BREAK_KEEPS_CONFIG_ON_ITEM =
            TEST_FUNCTIONS.register("seal_break_keeps_config_on_item", () -> SealBlockGameTests::sealBreakKeepsConfigOnItem);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_DEFAULT_DROP_STACKS =
            TEST_FUNCTIONS.register("seal_default_drop_stacks", () -> SealBlockGameTests::sealDefaultDropStacks);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_PLACEMENT_RESTORES_CONFIG =
            TEST_FUNCTIONS.register("seal_placement_restores_config", () -> SealBlockGameTests::sealPlacementRestoresConfig);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_CLICK_OPENS_SINGLE_CHEST =
            TEST_FUNCTIONS.register("seal_click_opens_single_chest", () -> SealBlockGameTests::sealClickOpensSingleChest);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_CLICK_OPENS_DOUBLE_CHEST =
            TEST_FUNCTIONS.register("seal_click_opens_double_chest", () -> SealBlockGameTests::sealClickOpensDoubleChest);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_COMPONENT_OPTION_IS_RESPECTED =
            TEST_FUNCTIONS.register("seal_component_option_is_respected", () -> SealBlockGameTests::sealComponentOptionIsRespected);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_DENY_ADMITS_ONLY_UNLISTED =
            TEST_FUNCTIONS.register("seal_deny_admits_only_unlisted", () -> SealBlockGameTests::sealDenyAdmitsOnlyUnlisted);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_ITEMS_DENY_ADMITS_ONLY_LISTED =
            TEST_FUNCTIONS.register("seal_items_deny_admits_only_listed", () -> SealBlockGameTests::sealItemsDenyAdmitsOnlyListed);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_ICONS_ARE_FLAT_AND_FACE_OUT_ON_EVERY_FACING =
            TEST_FUNCTIONS.register("seal_icons_are_flat_and_face_out_on_every_facing", () -> SealIconGameTests::sealIconsAreFlatAndFaceOutOnEveryFacing);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_ICONS_FIT_THE_RECESS_WITH_AND_WITHOUT_MORE =
            TEST_FUNCTIONS.register("seal_icons_fit_the_recess_with_and_without_more", () -> SealIconGameTests::sealIconsFitTheRecessWithAndWithoutMore);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_BLOCK_PICTURE_IS_THE_INVENTORY_PICTURE =
            TEST_FUNCTIONS.register("seal_block_picture_is_the_inventory_picture", () -> SealIconGameTests::sealBlockPictureIsTheInventoryPictureSeenFromOutside);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_FLAT_ITEM_TEXTURE_TOP_LEFT_IS_TOP_LEFT =
            TEST_FUNCTIONS.register("seal_flat_item_texture_top_left_is_top_left", () -> SealIconGameTests::sealFlatItemTextureTopLeftIsTopLeft);


    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_ICON_DEPTH_STAYS_IN_THE_RECESS =
            TEST_FUNCTIONS.register("seal_icon_depth_stays_in_the_recess", () -> SealIconGameTests::sealIconDepthStaysInTheRecess);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_PHIAL_LAYERS_KEEP_THEIR_GAP_IN_THE_WORLD =
            TEST_FUNCTIONS.register("seal_phial_layers_keep_their_gap_in_the_world", () -> SealIconGameTests::phialLayersKeepTheirGapInTheWorld);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_SHIFT_VIEW_IS_OFF_ONLY_INSIDE_ITS_SCOPE =
            TEST_FUNCTIONS.register("seal_shift_view_is_off_only_inside_its_scope", () -> SealIconGameTests::shiftViewIsOffOnlyInsideItsScope);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_CHOOSER_MESSAGE_IS_DRAWN_ALONE =
            TEST_FUNCTIONS.register("seal_chooser_message_is_drawn_alone", () -> SealDisplayGameTests::sealChooserMessageIsDrawnAlone);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_CHOOSER_MESSAGE_FOLLOWS_THE_MATCHES =
            TEST_FUNCTIONS.register("seal_chooser_message_follows_the_matches", () -> SealDisplayGameTests::sealChooserMessageFollowsTheMatches);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_KEY_ROUTING_KEEPS_TYPING_IN_THE_SEARCH =
            TEST_FUNCTIONS.register("seal_key_routing_keeps_typing_in_the_search", () -> SealDisplayGameTests::sealKeyRoutingKeepsTypingInTheSearch);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_CHOOSER_MATCHING_FILLS_AND_ENDS =
            TEST_FUNCTIONS.register("seal_chooser_matching_fills_and_ends", () -> SealDisplayGameTests::sealChooserMatchingFillsAndEnds);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_UNCONFIGURED_MODES_COUNT_AS_CONTENTS =
            TEST_FUNCTIONS.register("seal_unconfigured_modes_count_as_contents", () -> SealBlockGameTests::sealUnconfiguredModesCountAsContents);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_DISPLAY_SHOWS_FIRST_KINDS_OF_CONTENTS =
            TEST_FUNCTIONS.register("seal_display_shows_first_kinds_of_contents", () -> SealBlockGameTests::sealDisplayShowsFirstKindsOfContents);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_INVERTED_BADGE_FOLLOWS_DENY_MODE =
            TEST_FUNCTIONS.register("seal_inverted_badge_follows_deny_mode", () -> SealBlockGameTests::sealInvertedBadgeFollowsDenyMode);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_INVERTED_BADGE_NOT_FOR_EMPTY_OR_ATTRIBUTES =
            TEST_FUNCTIONS.register("seal_inverted_badge_not_for_empty_or_attributes", () -> SealBlockGameTests::sealInvertedBadgeNotForEmptyOrAttributes);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_MORE_AND_BADGE_CHANGE_IN_ONE_UPDATE =
            TEST_FUNCTIONS.register("seal_more_and_badge_change_in_one_update", () -> SealBlockGameTests::sealMoreAndBadgeChangeInOneUpdate);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_BADGE_IS_SET_ON_UNCHANGED_DISPLAY =
            TEST_FUNCTIONS.register("seal_badge_is_set_on_unchanged_display", () -> SealBlockGameTests::sealBadgeIsSetOnUnchangedDisplay);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_DISPLAY_FOLLOWS_ENTRIES =
            TEST_FUNCTIONS.register("seal_display_follows_entries", () -> SealBlockGameTests::sealDisplayFollowsEntries);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_DISPLAY_FOLLOWS_CONTAINER_CHANGES =
            TEST_FUNCTIONS.register("seal_display_follows_container_changes", () -> SealBlockGameTests::sealDisplayFollowsContainerChanges);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_UPDATE_TAG_CARRIES_ONLY_DISPLAY =
            TEST_FUNCTIONS.register("seal_update_tag_carries_only_display", () -> SealBlockGameTests::sealUpdateTagCarriesOnlyDisplay);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_UPDATE_TAG_IS_NEVER_EMPTY =
            TEST_FUNCTIONS.register("seal_update_tag_is_never_empty", () -> SealBlockGameTests::sealUpdateTagIsNeverEmpty);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_UPDATE_PACKET_CARRIES_ONLY_DISPLAY =
            TEST_FUNCTIONS.register("seal_update_packet_carries_only_display", () -> SealBlockGameTests::sealUpdatePacketCarriesOnlyDisplay);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_UPDATE_PACKET_FOLLOWS_NEW_KIND_AND_CONFIG =
            TEST_FUNCTIONS.register("seal_update_packet_follows_new_kind_and_config", () -> SealBlockGameTests::sealUpdatePacketFollowsNewKindAndConfig);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_UPDATE_PACKET_CLEARS_WHEN_EMPTIED =
            TEST_FUNCTIONS.register("seal_update_packet_clears_when_emptied", () -> SealBlockGameTests::sealUpdatePacketClearsWhenEmptied);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_REFRESH_SENDS_ONLY_DISPLAY_CHANGES =
            TEST_FUNCTIONS.register("seal_refresh_sends_only_display_changes", () -> SealBlockGameTests::sealRefreshSendsOnlyDisplayChanges);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_HELD_EDITS_WRITE_THE_ITEM =
            TEST_FUNCTIONS.register("seal_held_edits_write_the_item", () -> SealSettingsGameTests::sealHeldEditsWriteTheItem);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_HELD_CONFIG_CARRIED_ONTO_PLACEMENT =
            TEST_FUNCTIONS.register("seal_held_config_carried_onto_placement", () -> SealSettingsGameTests::sealHeldConfigCarriedOntoPlacement);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_HELD_DEFAULT_STACKS_AGAIN =
            TEST_FUNCTIONS.register("seal_held_default_stacks_again", () -> SealSettingsGameTests::sealHeldDefaultStacksAgain);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_OPEN_DATA_ROUND_TRIPS =
        TEST_FUNCTIONS.register("seal_open_data_round_trips", () -> SealSettingsGameTests::sealOpenDataRoundTrips);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_HELD_CLOSES_WHEN_STACK_IS_GONE =
            TEST_FUNCTIONS.register("seal_held_closes_when_stack_is_gone", () -> SealSettingsGameTests::sealHeldClosesWhenStackIsGone);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_HELD_SLOT_IS_LOCKED =
            TEST_FUNCTIONS.register("seal_held_slot_is_locked", () -> SealSettingsGameTests::sealHeldSlotIsLocked);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_HELD_OFFHAND_SWAP_IS_REFUSED =
            TEST_FUNCTIONS.register("seal_held_offhand_swap_is_refused", () -> SealSettingsGameTests::sealHeldOffhandSwapIsRefused);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_HELD_PLAIN_USE_IS_PASSED =
            TEST_FUNCTIONS.register("seal_held_plain_use_is_passed", () -> SealSettingsGameTests::sealHeldPlainUseIsPassed);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_HELD_MENU_SHOWS_ITS_OWN_CONFIG =
            TEST_FUNCTIONS.register("seal_held_menu_shows_its_own_config", () -> SealSettingsGameTests::sealHeldMenuShowsItsOwnConfig);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_SNEAK_ON_PLACED_MAY_OPEN_SETTINGS =
            TEST_FUNCTIONS.register("seal_sneak_on_placed_may_open_settings", () -> SealClickGameTests::sneakOnPlacedSealMayOpenSettings);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_SNEAK_DENIED_BY_PROTECTION_OPENS_NOTHING =
            TEST_FUNCTIONS.register("seal_sneak_denied_by_protection_opens_nothing", () -> SealClickGameTests::sneakDeniedByProtectionOpensNothing);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_SNEAK_OFFHAND_OPENS_SETTINGS =
            TEST_FUNCTIONS.register("seal_sneak_offhand_opens_settings", () -> SealClickGameTests::sneakWithOffhandItemOpensSettings);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_SNEAK_OFFHAND_DENIED_OPENS_NOTHING =
            TEST_FUNCTIONS.register("seal_sneak_offhand_denied_opens_nothing", () -> SealClickGameTests::sneakWithOffhandItemDeniedOpensNothing);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_SNEAK_MAIN_HAND_ITEM_IS_UNAFFECTED =
            TEST_FUNCTIONS.register("seal_sneak_main_hand_item_is_unaffected", () -> SealClickGameTests::sneakWithMainHandItemIsUnaffected);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_PLAIN_CLICK_OFFHAND_OPENS_CHEST =
            TEST_FUNCTIONS.register("seal_plain_click_offhand_opens_chest", () -> SealClickGameTests::plainClickWithOffhandItemStillOpensChest);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_CONFIG_CODEC_ROUND_TRIP =
            TEST_FUNCTIONS.register("seal_config_codec_round_trip", () -> SealBlockGameTests::sealConfigCodecRoundTrip);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_MENU_EDITS_APPLY_ON_SERVER =
            TEST_FUNCTIONS.register("seal_menu_edits_apply_on_server", () -> SealSettingsGameTests::sealMenuEditsApplyOnServer);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_MENU_REJECTS_INVALID_EDITS =
            TEST_FUNCTIONS.register("seal_menu_rejects_invalid_edits", () -> SealSettingsGameTests::sealMenuRejectsInvalidEdits);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_MENU_REJECTS_INVALID_ATTRIBUTE_EDITS =
            TEST_FUNCTIONS.register("seal_menu_rejects_invalid_attribute_edits", () -> SealSettingsGameTests::sealMenuRejectsInvalidAttributeEdits);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_ATTRIBUTE_SEAL_HAS_NO_BADGE =
            TEST_FUNCTIONS.register("seal_attribute_seal_has_no_badge", () -> SealBlockGameTests::sealAttributeSealHasNoBadge);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_ATTRIBUTE_SORTED_ACCEPTS_MATCHING_RULES =
            TEST_FUNCTIONS.register("seal_attribute_sorted_accepts_matching_rules", () -> SealGameTests::sealAttributeSortedAcceptsMatchingRules);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_CONVERSIONS_SWAP_KIND_WITH_FRESH_SEAL =
            TEST_FUNCTIONS.register("seal_conversions_swap_kind_with_fresh_seal", () -> SealConversionGameTests::sealConversionsSwapKindWithFreshSeal);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_MENU_REFUSES_FAR_PLAYER =
            TEST_FUNCTIONS.register("seal_menu_refuses_far_player", () -> SealSettingsGameTests::sealMenuRefusesFarPlayer);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_MENU_ATTRIBUTE_RULES_ARE_THE_LIBRARYS_OWN =
            TEST_FUNCTIONS.register("seal_menu_attribute_rules_are_the_librarys_own", () -> SealSettingsGameTests::sealMenuAttributeRulesAreTheLibrarysOwn);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_MENU_ENTRY_LIMIT_IS_EIGHTEEN =
            TEST_FUNCTIONS.register("seal_menu_entry_limit_is_eighteen", () -> SealSettingsGameTests::sealMenuEntryLimitIsEighteen);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_MENU_RULE_LIMIT_IS_SIXTEEN =
            TEST_FUNCTIONS.register("seal_menu_rule_limit_is_sixteen", () -> SealSettingsGameTests::sealMenuRuleLimitIsSixteen);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_DISPLAY_PICK_IS_ACCEPTED_WHEN_IT_PASSES =
            TEST_FUNCTIONS.register("seal_display_pick_is_accepted_when_it_passes", () -> SealDisplayGameTests::sealDisplayPickIsAcceptedWhenItPasses);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_DISPLAY_PICK_IS_REJECTED_WHEN_IT_FAILS =
            TEST_FUNCTIONS.register("seal_display_pick_is_rejected_when_it_fails", () -> SealDisplayGameTests::sealDisplayPickIsRejectedWhenItFails);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_DISPLAY_PICK_NEEDS_RULES =
            TEST_FUNCTIONS.register("seal_display_pick_needs_rules", () -> SealDisplayGameTests::sealDisplayPickNeedsRules);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_DISPLAY_IS_INDEPENDENT_OF_REFERENCE =
            TEST_FUNCTIONS.register("seal_display_is_independent_of_reference", () -> SealDisplayGameTests::sealDisplayIsIndependentOfReference);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_DISPLAY_FALLS_BACK_AFTER_RULE_CHANGE =
            TEST_FUNCTIONS.register("seal_display_falls_back_after_rule_change", () -> SealDisplayGameTests::sealDisplayFallsBackAfterRuleChange);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_CLEAR_RULES_REMOVES_EVERY_RULE =
            TEST_FUNCTIONS.register("seal_clear_rules_removes_every_rule", () -> SealDisplayGameTests::sealClearRulesRemovesEveryRule);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_DISPLAY_PAYLOAD_CARRIES_ONLY_THE_PICK =
            TEST_FUNCTIONS.register("seal_display_payload_carries_only_the_pick", () -> SealDisplayGameTests::sealDisplayPayloadCarriesOnlyThePick);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_FRESH_STACKS_STACK =
            TEST_FUNCTIONS.register("seal_fresh_stacks_stack", () -> SealDisplayGameTests::sealFreshStacksStack);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_DISPLAY_MATCHING_COST =
            TEST_FUNCTIONS.register("seal_display_matching_cost", () -> SealDisplayGameTests::sealDisplayMatchingCost);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_KEPT_SCROLLING_KEEPS_ITS_PLACE =
        TEST_FUNCTIONS.register("seal_kept_scrolling_keeps_its_place", () -> SealScrollGameTests::keptScrollingWidgetKeepsItsPlace);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_ITEM_GRID_KEEPS_ITS_SCROLL =
        TEST_FUNCTIONS.register("seal_item_grid_keeps_its_scroll", () -> SealScrollGameTests::itemGridKeepsItsScrollWhenItsEntriesChange);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_ITEM_GRID_PICKS_ON_DISPATCH =
        TEST_FUNCTIONS.register("seal_item_grid_picks_on_dispatch", () -> SealScrollGameTests::itemGridPicksWhenTheScreenDispatchesTheClick);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_HELD_SNEAK_ON_GRASS_OPENS_SETTINGS =
            TEST_FUNCTIONS.register("seal_held_sneak_on_grass_opens_settings", () -> SealHeldClickGameTests::sealHeldSneakOnGrassOpensSettings);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_HELD_SNEAK_ON_CONTAINER_SIDE_PLACES_SEAL =
            TEST_FUNCTIONS.register("seal_held_sneak_on_container_side_places_seal", () -> SealHeldClickGameTests::sealHeldSneakOnContainerSidePlacesSeal);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_HELD_SNEAK_ON_CONTAINER_TOP_DOES_NOT_OPEN =
            TEST_FUNCTIONS.register("seal_held_sneak_on_container_top_does_not_open", () -> SealHeldClickGameTests::sealHeldSneakOnContainerTopDoesNotOpen);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_HELD_SNEAK_ON_OCCUPIED_CONTAINER_SIDE_DOES_NOT_OPEN =
            TEST_FUNCTIONS.register("seal_held_sneak_on_occupied_container_side_does_not_open",
                    () -> SealHeldClickGameTests::sealHeldSneakOnOccupiedContainerSideDoesNotOpen);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_HELD_NOT_SNEAKING_ON_GRASS_DOES_NOT_OPEN =
            TEST_FUNCTIONS.register("seal_held_not_sneaking_on_grass_does_not_open", () -> SealHeldClickGameTests::sealHeldNotSneakingOnGrassDoesNotOpen);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_HELD_SNEAK_ON_PLACED_SEAL_IS_UNCHANGED =
            TEST_FUNCTIONS.register("seal_held_sneak_on_placed_seal_is_unchanged", () -> SealHeldClickGameTests::sealHeldSneakOnPlacedSealIsUnchanged);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_STYLUS_OUTCOMES_ON_BLOCKS =
            TEST_FUNCTIONS.register("seal_stylus_never_opens_settings", () -> SealClickGameTests::stylusNeverOpensSettings);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_FORWARDED_CLICK_REACHES_CONTAINER =
            TEST_FUNCTIONS.register("seal_forwarded_click_reaches_container", () -> SealClickGameTests::forwardedClickReachesTheContainerBehindTheSeal);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_PROTECTION_AT_CONTAINER_STOPS_CLICK =
            TEST_FUNCTIONS.register("seal_protection_at_container_stops_click", () -> SealClickGameTests::protectionAtTheContainerStopsForwardedClick);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_UNPROTECTED_CLICK_OPENS_CHEST =
            TEST_FUNCTIONS.register("seal_unprotected_click_opens_chest", () -> SealClickGameTests::unprotectedForwardedClickOpensTheChest);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_CONTENT_HAS_EQUAL_PADDING =
            TEST_FUNCTIONS.register("seal_content_has_equal_padding", () -> SealLayoutGameTests::sealContentHasEqualPadding);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_SCREEN_FITS_THE_SMALLEST_GUI =
            TEST_FUNCTIONS.register("seal_screen_fits_the_smallest_gui", () -> SealLayoutGameTests::sealScreenFitsTheSmallestGui);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_PAGES_FIT_AND_DO_NOT_OVERLAP =
            TEST_FUNCTIONS.register("seal_pages_fit_and_do_not_overlap", () -> SealLayoutGameTests::sealPagesFitAndDoNotOverlap);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_TITLES_STOP_BEFORE_THEIR_BUTTONS =
            TEST_FUNCTIONS.register("seal_titles_stop_before_their_buttons", () -> SealLayoutGameTests::sealTitlesStopBeforeTheirButtons);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_BOXES_KEEP_PADDING =
            TEST_FUNCTIONS.register("seal_boxes_keep_padding", () -> SealLayoutGameTests::sealBoxesKeepPadding);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOLEM_SWING_REACHES_MOCK_PLAYER_IN_RANGE =
            TEST_FUNCTIONS.register("golem_swing_reaches_mock_player_in_range", () -> GolemAnimationGameTests::golemSwingReachesMockPlayerInRange);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_FONT_WIDTHS_MATCH_THE_DEFAULT_FONT =
            TEST_FUNCTIONS.register("seal_font_widths_match_the_default_font", () -> SealFontGameTests::sealFontWidthsMatchTheDefaultFont);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_HELD_DISPLAY_WORDING_SAYS_ONCE_PLACED =
            TEST_FUNCTIONS.register("seal_held_display_wording_says_once_placed", () -> SealFontGameTests::sealHeldDisplayWordingSaysOnceTheSealIsPlaced);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_LABELS_FIT_THEIR_BOXES_IN_ENGLISH =
            TEST_FUNCTIONS.register("seal_labels_fit_their_boxes_in_english", () -> SealFontGameTests::sealLabelsFitTheirBoxesInEnglish);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_ITEMS_COLUMN_IS_CENTRED_AND_STACKED =
            TEST_FUNCTIONS.register("seal_items_column_is_centred_and_stacked", () -> SealLayoutGameTests::sealItemsColumnIsCentredAndStacked);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_ATTRIBUTE_COLUMNS_FIT_THEIR_BUTTONS =
            TEST_FUNCTIONS.register("seal_attribute_columns_fit_their_buttons", () -> SealLayoutGameTests::sealAttributeColumnsFitTheirButtons);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_COLUMNS_ARE_BALANCED_AND_READABLE =
            TEST_FUNCTIONS.register("seal_columns_are_balanced_and_readable", () -> SealLayoutGameTests::sealColumnsAreBalancedAndReadable);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_REFERENCE_PANEL_FITS =
            TEST_FUNCTIONS.register("seal_reference_panel_fits", () -> SealLayoutGameTests::sealReferencePanelFits);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_GRIDS_FILL_THEIR_PAGE =
            TEST_FUNCTIONS.register("seal_grids_fill_their_page", () -> SealLayoutGameTests::sealGridsFillTheirPage);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_CHOOSER_PAGE_FITS =
            TEST_FUNCTIONS.register("seal_chooser_page_fits", () -> SealLayoutGameTests::sealChooserPageFits);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_BUTTONS_FIT_THEIR_BOXES =
            TEST_FUNCTIONS.register("seal_buttons_fit_their_boxes", () -> SealLayoutGameTests::sealButtonsFitTheirBoxes);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TAB_ICONS_OF_ANY_KIND_CENTRE_ALIKE =
        TEST_FUNCTIONS.register("tab_icons_of_any_kind_centre_alike", () -> SealLayoutGameTests::tabIconsOfAnyKindCentreAlike);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_SPRITES_ARE_REGISTERED_AND_EXIST =
            TEST_FUNCTIONS.register("seal_sprites_are_registered_and_exist", () -> SealLayoutGameTests::sealSpritesAreRegisteredAndExist);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AMOUNT_FIELD_STEPS_AND_CLAMPS =
            TEST_FUNCTIONS.register("amount_field_steps_and_clamps", () -> AmountFieldGameTests::amountFieldStepsAndClamps);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AMOUNT_FIELD_TYPED_RANGE =
            TEST_FUNCTIONS.register("amount_field_typed_range", () -> AmountFieldGameTests::amountFieldTypedRange);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_COFFER_IS_FORWARD_TARGET =
            TEST_FUNCTIONS.register("seal_coffer_is_forward_target", () -> SealClickGameTests::cofferBehindSealIsTheForwardTarget);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_TOOLTIP_SHOWS_CONFIGURATION =
            TEST_FUNCTIONS.register("seal_tooltip_shows_configuration", () -> SealSettingsGameTests::sealTooltipShowsConfiguration);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_STYLUS_WITH_GOLEM_ACTS_ON_CONTAINER =
            TEST_FUNCTIONS.register("seal_stylus_with_golem_acts_on_container", () -> SealSettingsGameTests::stylusOnSealWithGolemActsOnContainer);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_STYLUS_REDIRECT_DENIED_LINKS_NOTHING =
            TEST_FUNCTIONS.register("seal_stylus_redirect_denied_links_nothing", () -> SealSettingsGameTests::stylusRedirectDeniedByProtectionLinksNothing);

    // --- Crafting ---
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_KEEP_TORCHES_ONE_GOLEM_ONE_CHEST =
            TEST_FUNCTIONS.register("craft_keep_torches_one_golem_one_chest", () -> CraftingGameTests::keepTorchesOneGolemOneChest);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_KEEP_TORCHES_ONE_GOLEM_TWO_CHESTS =
            TEST_FUNCTIONS.register("craft_keep_torches_one_golem_two_chests", () -> CraftingGameTests::keepTorchesOneGolemTwoChests);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_TAG_INGREDIENT_ACCEPTS_ANY_PLANKS =
            TEST_FUNCTIONS.register("craft_tag_ingredient_accepts_any_planks", () -> CraftingGameTests::tagIngredientAcceptsAnyPlanks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_BUCKET_REMAINDERS_RETURN_TO_STORAGE =
            TEST_FUNCTIONS.register("craft_bucket_remainders_return_to_storage", () -> CraftingGameTests::bucketRemaindersReturnToStorage);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_TWO_SHARING_GOLEMS_NEVER_OVERSHOOT =
            TEST_FUNCTIONS.register("craft_two_sharing_golems_never_overshoot", () -> CraftingGameTests::twoSharingGolemsNeverOvershoot);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_SURPLUS_INGOT_BLOCK_SETTLES =
            TEST_FUNCTIONS.register("craft_surplus_ingot_block_settles", () -> CraftingGameTests::surplusIngotBlockSettles);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_SURPLUS_NEVER_TAKES_BELOW_STOCK =
            TEST_FUNCTIONS.register("craft_surplus_never_takes_below_stock", () -> CraftingGameTests::surplusNeverTakesBelowStock);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_DENY_LIST_KEEPS_NOTHING =
            TEST_FUNCTIONS.register("craft_deny_list_keeps_nothing", () -> CraftingGameTests::denyListKeepsNothing);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_SUPPLY_TARGET_IS_IGNORED =
            TEST_FUNCTIONS.register("craft_supply_target_is_ignored", () -> CraftingGameTests::supplyTargetIsIgnored);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_STUCK_NO_RECIPE =
            TEST_FUNCTIONS.register("craft_stuck_no_recipe", () -> CraftingGameTests::stuckNoRecipe);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_STUCK_RECIPE_GONE =
            TEST_FUNCTIONS.register("craft_stuck_recipe_gone", () -> CraftingGameTests::stuckRecipeGone);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_STUCK_NO_TARGET =
            TEST_FUNCTIONS.register("craft_stuck_no_target", () -> CraftingGameTests::stuckNoTarget);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_STUCK_MISSING_INGREDIENT =
            TEST_FUNCTIONS.register("craft_stuck_missing_ingredient", () -> CraftingGameTests::stuckMissingIngredient);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_STUCK_MISSING_INGREDIENT_NAMES_THE_ITEM =
            TEST_FUNCTIONS.register("craft_stuck_missing_ingredient_names_the_item", () -> CraftingGameTests::stuckMissingIngredientNamesTheItem);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_TABLET_RESULT_FOLLOWS_THE_TABLET =
            TEST_FUNCTIONS.register("craft_tablet_result_follows_the_tablet", () -> CraftingGameTests::tabletResultFollowsTheTablet);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TABLET_SLOT_GOLEM_CONSERVES_TABLETS =
            TEST_FUNCTIONS.register("tablet_slot_golem_conserves_tablets", () -> TabletSlotGameTests::golemTabletSlotConservesTablets);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TABLET_SLOT_LOCKED_CONSERVES_TABLETS =
            TEST_FUNCTIONS.register("tablet_slot_locked_conserves_tablets", () -> TabletSlotGameTests::lockedTabletSlotConservesTablets);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_MISSING_INGREDIENT_DESCRIPTION_NAMES_ITEMS =
            TEST_FUNCTIONS.register("craft_missing_ingredient_description_names_items", () -> CraftingGameTests::missingIngredientDescriptionNamesItems);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_STUCK_NO_ROOM =
            TEST_FUNCTIONS.register("craft_stuck_no_room", () -> CraftingGameTests::stuckNoRoom);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_CONTAINER_BROKEN_MID_RUN_CONSERVES =
            TEST_FUNCTIONS.register("craft_container_broken_mid_run_conserves", () -> CraftingGameTests::containerBrokenMidRunConserves);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_STORAGE_GOLEM_DOES_NOT_CARRY_STOCK_OUT =
            TEST_FUNCTIONS.register("craft_storage_golem_does_not_carry_stock_out", () -> CraftingGameTests::storageGolemDoesNotCarryStockOut);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_SAVE_LOAD_KEEPS_RUN_IN_EVERY_STAGE =
            TEST_FUNCTIONS.register("craft_save_load_keeps_run_in_every_stage", () -> CraftingGameTests::saveLoadKeepsRunInEveryStage);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_PICKUP_RESTORE_CARRIES_STATE =
            TEST_FUNCTIONS.register("craft_pickup_restore_carries_state", () -> CraftingGameTests::pickupRestoreCarriesState);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_DEATH_DROPS_TABLET_AND_POUCH =
            TEST_FUNCTIONS.register("craft_death_drops_tablet_and_pouch", () -> CraftingGameTests::deathDropsTabletAndPouch);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_TABLET_SWAP_KEEPS_POUCH_UNTIL_WALKED_BACK =
            TEST_FUNCTIONS.register("craft_tablet_swap_keeps_pouch_until_walked_back", () -> CraftingGameTests::tabletSwapKeepsPouchUntilWalkedBack);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_TABLET_SWAP_ACCEPTED_WITHOUT_STORAGE =
            TEST_FUNCTIONS.register("craft_tablet_swap_accepted_without_storage", () -> CraftingGameTests::tabletSwapAcceptedWithoutStorage);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_CAKE_STOCK_OF_FOUR_FINISHES =
            TEST_FUNCTIONS.register("craft_cake_stock_of_four_finishes", () -> CraftingGameTests::cakeStockOfFourFinishes);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_IRON_BLOCK_STOCK_OF_SIXTY_FOUR_FINISHES =
            TEST_FUNCTIONS.register("craft_iron_block_stock_of_sixty_four_finishes", () -> CraftingGameTests::ironBlockStockOfSixtyFourFinishes);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_NO_WALKING_WITHOUT_COAL =
            TEST_FUNCTIONS.register("craft_no_walking_without_coal", () -> CraftingGameTests::noWalkingWithoutCoal);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_CRAFTING_GOLEM_AT_CHEST_DOES_NOT_BLOCK_SECOND =
            TEST_FUNCTIONS.register("craft_crafting_golem_at_chest_does_not_block_second", () -> CraftingGameTests::craftingGolemAtChestDoesNotBlockSecond);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CODEC_SHARED_STORAGE_WITH_CLAIM_ROUND_TRIPS =
            TEST_FUNCTIONS.register("codec_shared_storage_with_claim_round_trips", () -> CodecGameTests::sharedStorageWithClaimRoundTrips);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CODEC_CRAFT_CLAIM_WITH_EMPTY_RESULT_ROUND_TRIPS =
            TEST_FUNCTIONS.register("codec_craft_claim_with_empty_result_round_trips", () -> CodecGameTests::craftClaimWithEmptyResultRoundTrips);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CODEC_CRAFT_CLAIM_REMAINING_BEYOND_RANGE_ROUND_TRIPS =
            TEST_FUNCTIONS.register("codec_craft_claim_remaining_beyond_range_round_trips", () -> CodecGameTests::craftClaimRemainingBeyondRangeRoundTrips);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CODEC_CRAFT_POUCH_ROUND_TRIPS =
            TEST_FUNCTIONS.register("codec_craft_pouch_round_trips", () -> CodecGameTests::craftPouchRoundTrips);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CODEC_CRAFT_RUN_ROUND_TRIPS =
            TEST_FUNCTIONS.register("codec_craft_run_round_trips", () -> CodecGameTests::craftRunRoundTrips);


    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CODEC_CRAFT_PURPOSE_KEEPS_CONTAINER =
            TEST_FUNCTIONS.register("codec_craft_purpose_keeps_container", () -> CodecGameTests::craftPurposeKeepsItsContainer);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CODEC_CRAFT_RUN_ROUND_TRIPS_EXTREMES =
            TEST_FUNCTIONS.register("codec_craft_run_round_trips_extremes", () -> CodecGameTests::craftRunRoundTripsExtremes);


    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CODEC_ORDER_PURPOSE_AND_CLAIM =
            TEST_FUNCTIONS.register("codec_order_purpose_and_claim", () -> CodecGameTests::orderPurposeAndClaimRoundTrip);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CODEC_TABLET_RECIPE_ROUND_TRIPS =
            TEST_FUNCTIONS.register("codec_tablet_recipe_round_trips", () -> CodecGameTests::tabletRecipeRoundTrips);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CODEC_GOLEM_STORAGE_WITH_BLANK_TABLET_ROUND_TRIPS =
            TEST_FUNCTIONS.register("codec_golem_storage_with_blank_tablet_round_trips", () -> CodecGameTests::golemStorageWithBlankTabletRoundTrips);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TABLET_WRITE_NEEDS_STYLUS =
            TEST_FUNCTIONS.register("tablet_write_needs_stylus", () -> RecipeTabletGameTests::tabletWriteNeedsStylus);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TABLET_WRITE_RESOLVES_THE_RECIPE =
            TEST_FUNCTIONS.register("tablet_write_resolves_the_recipe", () -> RecipeTabletGameTests::tabletWriteResolvesTheRecipe);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TABLET_CLEAR_BLANKS_AND_STACKS =
            TEST_FUNCTIONS.register("tablet_clear_blanks_and_stacks", () -> RecipeTabletGameTests::tabletClearBlanksAndStacks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TABLET_WRITE_CHANGES_ONE_OF_A_STACK =
            TEST_FUNCTIONS.register("tablet_write_changes_one_of_a_stack", () -> RecipeTabletGameTests::tabletWriteChangesOneOfAStack);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TABLET_WRITE_KEEPS_THE_WRITTEN_TABLET_BOUND =
            TEST_FUNCTIONS.register("tablet_write_keeps_the_written_tablet_bound", () -> RecipeTabletGameTests::tabletWriteKeepsTheWrittenTabletBound);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TABLET_WRITE_KEEPS_THE_TABLET_WITH_A_FULL_INVENTORY =
            TEST_FUNCTIONS.register("tablet_write_keeps_the_tablet_with_a_full_inventory", () -> RecipeTabletGameTests::tabletWriteKeepsTheTabletWithAFullInventory);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TABLET_LOCK_REFUSES_MOVES_OF_THE_TABLET =
            TEST_FUNCTIONS.register("tablet_lock_refuses_moves_of_the_tablet", () -> RecipeTabletGameTests::tabletLockRefusesMovesOfTheTablet);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TABLET_STATUS_TELLS_BLANK_FROM_MAKES_NOTHING =
            TEST_FUNCTIONS.register("tablet_status_tells_blank_from_makes_nothing", () -> RecipeTabletGameTests::tabletStatusTellsBlankFromMakesNothing);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TABLET_LAYOUT_FITS_THE_SCREEN =
            TEST_FUNCTIONS.register("tablet_layout_fits_the_screen", () -> RecipeTabletGameTests::tabletLayoutFitsTheScreen);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TABLET_WRITE_IGNORES_A_STALE_SLOT =
            TEST_FUNCTIONS.register("tablet_write_ignores_a_stale_slot", () -> RecipeTabletGameTests::tabletWriteIgnoresAStaleSlot);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_TABLET_SLOT_TAKES_OUT_AND_ENDS_RUN =
            TEST_FUNCTIONS.register("craft_tablet_slot_takes_out_and_ends_run", () -> CraftingGameTests::tabletSlotTakesTheTabletOutAndEndsTheRun);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_TABLET_SLOT_PUT_IN_REPLACES =
            TEST_FUNCTIONS.register("craft_tablet_slot_put_in_replaces", () -> CraftingGameTests::tabletSlotPutInReplacesWithoutDuplicating);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_TABLET_RETRIEVABLE_WITHOUT_AXIOM =
            TEST_FUNCTIONS.register("craft_tablet_retrievable_without_axiom", () -> CraftingGameTests::tabletRetrievableWithoutCraftingAxiom);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_COUNT_MISMATCH_PICK_IS_MISSING_NOT_GONE =
            TEST_FUNCTIONS.register("craft_count_mismatch_pick_is_missing_not_gone", () -> CraftingGameTests::countMismatchPickIsMissingNotGone);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_SPECIAL_RECIPE_CELL_MATCHES_COMPONENTS =
            TEST_FUNCTIONS.register("craft_special_recipe_cell_matches_components", () -> CraftingGameTests::specialRecipeCellMatchesComponents);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_PICK_BACKTRACKS_OVERLAPPING_CELLS =
            TEST_FUNCTIONS.register("craft_pick_backtracks_overlapping_cells", () -> CraftingGameTests::pickBacktracksOverlappingCells);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_PICK_FAILURE_LEAVES_POOL_UNCHANGED =
            TEST_FUNCTIONS.register("craft_pick_failure_leaves_pool_unchanged", () -> CraftingGameTests::pickFailureLeavesPoolUnchanged);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_POOL_LEAVES_OUT_THE_RUNS_RESULTS =
            TEST_FUNCTIONS.register("craft_pool_leaves_out_the_runs_results", () -> CraftingGameTests::poolLeavesOutTheRunsResults);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_STOCK_STATE_DISTINGUISHES_PAUSED_FROM_GONE =
            TEST_FUNCTIONS.register("craft_stock_state_distinguishes_paused_from_gone", () -> CraftingGameTests::stockStateDistinguishesPausedFromGone);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_DELIVER_WITHOUT_CONTAINER_REPORTS_UNREACHABLE =
            TEST_FUNCTIONS.register("craft_deliver_without_container_reports_unreachable", () -> CraftingGameTests::deliverWithoutContainerReportsUnreachable);


    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_AXIOM_REMOVAL_ENDS_RUN_KEEPS_ITEMS =
            TEST_FUNCTIONS.register("craft_axiom_removal_ends_run_keeps_items", () -> CraftingGameTests::axiomRemovalEndsRunDropsThePouch);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_CLAIMS_FOLLOW_RUN_AND_MEMBERSHIP =
            TEST_FUNCTIONS.register("craft_claims_follow_run_and_membership", () -> CraftingGameTests::claimsFollowTheRunAndTheMembership);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_GOLEM_STORAGE_REJECTS_BROKEN_RUN =
            TEST_FUNCTIONS.register("craft_golem_storage_rejects_broken_run", () -> CraftingGameTests::golemStorageRejectsBrokenRun);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_STOCK_FOLLOWS_ITS_ENTRY =
            TEST_FUNCTIONS.register("craft_stock_follows_its_entry", () -> CraftingGameTests::stockFollowsItsEntry);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_POUCH_MERGES_AND_HOLDS_NINE_STACKS =
            TEST_FUNCTIONS.register("craft_pouch_merges_and_holds_nine_stacks", () -> CraftingGameTests::pouchMergesAndHoldsNineStacks);

    // --- Storage ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_SORTS_INTO_SORTED_CONTAINER =
            TEST_FUNCTIONS.register("storage_sorts_into_sorted_container", () -> StorageGameTests::storageSortsIntoSortedContainer);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COFFER_TIERS_HAVE_THEIR_SLOTS_AND_ITEM_HANDLER =
            TEST_FUNCTIONS.register("coffer_tiers_have_their_slots_and_item_handler", () -> CofferGameTests::cofferTiersHaveTheirSlotsAndItemHandler);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COFFER_LAYOUT_FITS_EVERY_TIER =
            TEST_FUNCTIONS.register("coffer_layout_fits_every_tier", () -> CofferGameTests::cofferLayoutFitsEveryTier);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COFFER_DROPS_CONTENTS_ONCE_ON_BREAK =
            TEST_FUNCTIONS.register("coffer_drops_contents_once_on_break", () -> CofferGameTests::cofferDropsContentsOnceOnBreak);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COFFER_OPENS_FOR_PLAYER_AND_CLOSES =
            TEST_FUNCTIONS.register("coffer_opens_for_player_and_closes", () -> CofferGameTests::cofferOpensForPlayerAndCloses);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COFFER_OPENS_WITH_SOLID_BLOCK_ABOVE_AND_IN_FRONT =
            TEST_FUNCTIONS.register("coffer_opens_with_solid_block_above_and_in_front", () -> CofferGameTests::cofferOpensWithSolidBlockAboveAndInFront);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COFFER_OPEN_WITH_GOLEM_RECHECKS_STALE_OPENERS =
            TEST_FUNCTIONS.register("coffer_open_with_golem_rechecks_stale_openers", () -> CofferGameTests::cofferOpenWithGolemRechecksStaleOpeners);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COFFER_COMPARATOR_READS_FULLNESS =
            TEST_FUNCTIONS.register("coffer_comparator_reads_fullness", () -> CofferGameTests::cofferComparatorReadsFullness);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NEIGHBOURING_COFFERS_STAY_SEPARATE =
            TEST_FUNCTIONS.register("neighbouring_coffers_stay_separate", () -> CofferGameTests::neighbouringCoffersStaySeparate);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COFFER_MENU_SHIFT_CLICK_KEEPS_EVERY_STACK =
            TEST_FUNCTIONS.register("coffer_menu_shift_click_keeps_every_stack", () -> CofferGameTests::cofferMenuShiftClickKeepsEveryStack);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOLEM_SORTS_INTO_COFFER =
            TEST_FUNCTIONS.register("golem_sorts_into_coffer", () -> CofferGameTests::golemSortsIntoCoffer);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COFFER_RECIPES_HAVE_THEIR_CHAINS =
            TEST_FUNCTIONS.register("coffer_recipes_have_their_chains", () -> CofferGameTests::cofferRecipesHaveTheirChains);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PITCH_LINED_COFFER_FROM_GRAVEL_THROUGH_STEEPING_JAR =
            TEST_FUNCTIONS.register("pitch_lined_coffer_from_gravel_through_steeping_jar", () -> CofferGameTests::pitchLinedCofferFromGravelThroughSteepingJar);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LOAM_FROM_DIRT_IN_WABET_BASIN =
            TEST_FUNCTIONS.register("loam_from_dirt_in_wabet_basin", () -> CofferGameTests::loamFromDirtInWabetBasin);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BITUMEN_FROM_FLINT_IN_STEEPING_JAR =
            TEST_FUNCTIONS.register("bitumen_from_flint_in_steeping_jar", () -> CofferGameTests::bitumenFromFlintInSteepingJar);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZE_FROM_FEATHER_IN_WABET_BASIN =
            TEST_FUNCTIONS.register("glaze_from_feather_in_wabet_basin", () -> CofferGameTests::glazeFromFeatherInWabetBasin);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEMA_TABLE_JOINS_LOAM_BITUMEN_GLAZE_IN_ORDER =
            TEST_FUNCTIONS.register("sema_table_joins_loam_bitumen_glaze_in_order", () -> CofferGameTests::semaTableJoinsLoamBitumenGlazeInOrder);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_COFFER_FROM_LOAM_BITUMEN_GLAZE =
            TEST_FUNCTIONS.register("glazed_coffer_from_loam_bitumen_glaze", () -> CofferGameTests::glazedCofferFromLoamBitumenGlaze);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COFFER_KEEPS_ITS_NAME_ON_PLACE_AND_BREAK =
            TEST_FUNCTIONS.register("coffer_keeps_its_name_on_place_and_break", () -> CofferGameTests::cofferKeepsItsNameOnPlaceAndBreak);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COFFER_FRONT_FACES_PLACING_PLAYER =
            TEST_FUNCTIONS.register("coffer_front_faces_placing_player", () -> CofferGameTests::cofferFrontFacesPlacingPlayer);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PITCH_LINED_COFFER_KEEPS_NAME_WHEN_IMBUED =
            TEST_FUNCTIONS.register("pitch_lined_coffer_keeps_name_when_imbued", () -> CofferGameTests::pitchLinedCofferKeepsNameWhenImbued);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOLEM_SORTS_MIXED_ITEMS_INTO_COFFERS_OF_THEIR_TIER =
            TEST_FUNCTIONS.register("golem_sorts_mixed_items_into_coffers_of_their_tier", () -> CofferGameTests::golemSortsMixedItemsIntoCoffersOfTheirTier);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_COFFER_FROM_REAL_OPERATIONS =
            TEST_FUNCTIONS.register("glazed_coffer_from_real_operations", () -> CofferGameTests::glazedCofferFromRealOperations);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_LEAVES_UNMATCHED_ITEMS =
            TEST_FUNCTIONS.register("storage_leaves_unmatched_items", () -> StorageGameTests::storageLeavesUnmatchedItems);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_EMPTY_SORTED_TAKES_NOTHING =
            TEST_FUNCTIONS.register("storage_empty_sorted_takes_nothing", () -> StorageGameTests::storageEmptySortedTakesNothing);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_FULL_SORTED_LEAVES_ITEMS =
            TEST_FUNCTIONS.register("storage_full_sorted_leaves_items", () -> StorageGameTests::storageFullSortedLeavesItems);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_DOUBLE_CHEST_HALVES_STAY_ONE_CONTAINER =
            TEST_FUNCTIONS.register("storage_double_chest_halves_stay_one_container", () -> StorageGameTests::storageDoubleChestHalvesStayOneContainer);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_DOUBLE_CHEST_BOTH_HALVES_LINKED_DOES_NOT_LOOP =
            TEST_FUNCTIONS.register("storage_double_chest_both_halves_linked_does_not_loop", () -> StorageGameTests::storageDoubleChestBothHalvesLinkedDoesNotLoop);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_TWO_GOLEMS_KEEP_EVERY_ITEM =
            TEST_FUNCTIONS.register("storage_two_golems_keep_every_item", () -> StorageGameTests::storageTwoGolemsKeepEveryItem);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_RETURNS_UNSORTED_CARRY_TO_CATCH_ALL =
            TEST_FUNCTIONS.register("storage_returns_unsorted_carry_to_catch_all", () -> StorageGameTests::storageReturnsUnsortedCarryToCatchAll);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_FARMING_RESTOCK_CONTROL =
            TEST_FUNCTIONS.register("farming_restock_control", () -> h -> WorkReachGameTests.farmingRestocksFrom(h, WorkReachGameTests.Layout.CONTROL));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_FARMING_RESTOCK_BETWEEN_SOLIDS =
            TEST_FUNCTIONS.register("farming_restock_between_solids", () -> h -> WorkReachGameTests.farmingRestocksFrom(h, WorkReachGameTests.Layout.BETWEEN_SOLIDS));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_FARMING_RESTOCK_WALL_FRONT =
            TEST_FUNCTIONS.register("farming_restock_wall_front", () -> h -> WorkReachGameTests.farmingRestocksFrom(h, WorkReachGameTests.Layout.WALL_FRONT));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_FARMING_RESTOCK_WALL_BOTTOM =
            TEST_FUNCTIONS.register("farming_restock_wall_bottom", () -> h -> WorkReachGameTests.farmingRestocksFrom(h, WorkReachGameTests.Layout.WALL_BOTTOM));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_FARMING_RESTOCK_WALL_MIDDLE =
            TEST_FUNCTIONS.register("farming_restock_wall_middle", () -> h -> WorkReachGameTests.farmingRestocksFrom(h, WorkReachGameTests.Layout.WALL_MIDDLE));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_FARMING_RESTOCK_WALL_TOP =
            TEST_FUNCTIONS.register("farming_restock_wall_top", () -> h -> WorkReachGameTests.farmingRestocksFrom(h, WorkReachGameTests.Layout.WALL_TOP));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_FARMING_DEPOSIT_CONTROL =
            TEST_FUNCTIONS.register("farming_deposit_control", () -> h -> WorkReachGameTests.farmingDepositsInto(h, WorkReachGameTests.Layout.CONTROL));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_FARMING_DEPOSIT_BETWEEN_SOLIDS =
            TEST_FUNCTIONS.register("farming_deposit_between_solids", () -> h -> WorkReachGameTests.farmingDepositsInto(h, WorkReachGameTests.Layout.BETWEEN_SOLIDS));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_FARMING_DEPOSIT_WALL_FRONT =
            TEST_FUNCTIONS.register("farming_deposit_wall_front", () -> h -> WorkReachGameTests.farmingDepositsInto(h, WorkReachGameTests.Layout.WALL_FRONT));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_FARMING_DEPOSIT_WALL_BOTTOM =
            TEST_FUNCTIONS.register("farming_deposit_wall_bottom", () -> h -> WorkReachGameTests.farmingDepositsInto(h, WorkReachGameTests.Layout.WALL_BOTTOM));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_FARMING_DEPOSIT_WALL_MIDDLE =
            TEST_FUNCTIONS.register("farming_deposit_wall_middle", () -> h -> WorkReachGameTests.farmingDepositsInto(h, WorkReachGameTests.Layout.WALL_MIDDLE));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_FARMING_DEPOSIT_WALL_TOP =
            TEST_FUNCTIONS.register("farming_deposit_wall_top", () -> h -> WorkReachGameTests.farmingDepositsInto(h, WorkReachGameTests.Layout.WALL_TOP));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_LUMBERJACK_RESTOCK_CONTROL =
            TEST_FUNCTIONS.register("lumberjack_restock_control", () -> h -> WorkReachGameTests.lumberjackRestocksFrom(h, WorkReachGameTests.Layout.CONTROL));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_LUMBERJACK_RESTOCK_BETWEEN_SOLIDS =
            TEST_FUNCTIONS.register("lumberjack_restock_between_solids", () -> h -> WorkReachGameTests.lumberjackRestocksFrom(h, WorkReachGameTests.Layout.BETWEEN_SOLIDS));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_LUMBERJACK_RESTOCK_WALL_FRONT =
            TEST_FUNCTIONS.register("lumberjack_restock_wall_front", () -> h -> WorkReachGameTests.lumberjackRestocksFrom(h, WorkReachGameTests.Layout.WALL_FRONT));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_LUMBERJACK_RESTOCK_WALL_BOTTOM =
            TEST_FUNCTIONS.register("lumberjack_restock_wall_bottom", () -> h -> WorkReachGameTests.lumberjackRestocksFrom(h, WorkReachGameTests.Layout.WALL_BOTTOM));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_LUMBERJACK_RESTOCK_WALL_MIDDLE =
            TEST_FUNCTIONS.register("lumberjack_restock_wall_middle", () -> h -> WorkReachGameTests.lumberjackRestocksFrom(h, WorkReachGameTests.Layout.WALL_MIDDLE));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_LUMBERJACK_RESTOCK_WALL_TOP =
            TEST_FUNCTIONS.register("lumberjack_restock_wall_top", () -> h -> WorkReachGameTests.lumberjackRestocksFrom(h, WorkReachGameTests.Layout.WALL_TOP));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_LUMBERJACK_DEPOSIT_CONTROL =
            TEST_FUNCTIONS.register("lumberjack_deposit_control", () -> h -> WorkReachGameTests.lumberjackDepositsInto(h, WorkReachGameTests.Layout.CONTROL));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_LUMBERJACK_DEPOSIT_BETWEEN_SOLIDS =
            TEST_FUNCTIONS.register("lumberjack_deposit_between_solids", () -> h -> WorkReachGameTests.lumberjackDepositsInto(h, WorkReachGameTests.Layout.BETWEEN_SOLIDS));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_LUMBERJACK_DEPOSIT_WALL_FRONT =
            TEST_FUNCTIONS.register("lumberjack_deposit_wall_front", () -> h -> WorkReachGameTests.lumberjackDepositsInto(h, WorkReachGameTests.Layout.WALL_FRONT));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_LUMBERJACK_DEPOSIT_WALL_BOTTOM =
            TEST_FUNCTIONS.register("lumberjack_deposit_wall_bottom", () -> h -> WorkReachGameTests.lumberjackDepositsInto(h, WorkReachGameTests.Layout.WALL_BOTTOM));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_LUMBERJACK_DEPOSIT_WALL_MIDDLE =
            TEST_FUNCTIONS.register("lumberjack_deposit_wall_middle", () -> h -> WorkReachGameTests.lumberjackDepositsInto(h, WorkReachGameTests.Layout.WALL_MIDDLE));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REACH_LUMBERJACK_DEPOSIT_WALL_TOP =
            TEST_FUNCTIONS.register("lumberjack_deposit_wall_top", () -> h -> WorkReachGameTests.lumberjackDepositsInto(h, WorkReachGameTests.Layout.WALL_TOP));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_MIXED_INTAKE_SORTS_EVERY_KIND =
            TEST_FUNCTIONS.register("storage_mixed_intake_sorts_every_kind", () -> StorageCombinedGameTests::mixedIntakeSortsIntoEveryKind);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_TWO_GOLEMS_SHARE_INTAKE =
            TEST_FUNCTIONS.register("storage_two_golems_share_intake", () -> StorageCombinedGameTests::twoGolemsShareIntake);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_MISPLACED_STAYS_WITH_ONLY_INTAKE =
            TEST_FUNCTIONS.register("storage_misplaced_stays_with_only_intake", () -> StorageCombinedGameTests::misplacedStaysWhenOnlyIntakeIsAlternative);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_SEALED_COFFER_WALL_THREE_HIGH =
            TEST_FUNCTIONS.register("storage_sealed_coffer_wall_three_high", () -> StorageCombinedGameTests::sealedCofferWallThreeHigh);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_INTAKE_SORTS_INTO_SORTED_HOME =
            TEST_FUNCTIONS.register("storage_intake_sorts_into_sorted_home", () -> StorageGameTests::storageIntakeSortsIntoSortedHome);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_INTAKE_FALLS_BACK_TO_CATCH_ALL =
            TEST_FUNCTIONS.register("storage_intake_falls_back_to_catch_all", () -> StorageGameTests::storageIntakeFallsBackToCatchAll);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_INTAKE_STAYS_WITHOUT_DESTINATION =
            TEST_FUNCTIONS.register("storage_intake_stays_without_destination", () -> StorageGameTests::storageIntakeStaysWithoutDestination);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_NEVER_RETURNS_CARRY_TO_INTAKE =
            TEST_FUNCTIONS.register("storage_never_returns_carry_to_intake", () -> StorageGameTests::storageNeverReturnsCarryToIntake);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HAUL_WALK_WORK_SPEED =
            TEST_FUNCTIONS.register("haul_walk_thirty_two_work_speed", () -> HaulGameTests::walkThirtyTwoBlocksAtWorkSpeed);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HAUL_WALK_FULL_SPEED =
            TEST_FUNCTIONS.register("haul_walk_thirty_two_full_speed", () -> HaulGameTests::walkThirtyTwoBlocksAtFullSpeed);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HAUL_WALK_MID_SPEED =
            TEST_FUNCTIONS.register("haul_walk_thirty_two_mid_speed", () -> HaulGameTests::walkThirtyTwoBlocksAtMidSpeed);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HAUL_OPEN =
            TEST_FUNCTIONS.register("haul_thirty_two_open", () -> HaulGameTests::haulThirtyTwoBlocksOpen);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HAUL_AROUND_WALL =
            TEST_FUNCTIONS.register("haul_thirty_two_around_wall", () -> HaulGameTests::haulThirtyTwoBlocksAroundWall);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HAUL_CHEST_WALL_BOTTOM =
            TEST_FUNCTIONS.register("haul_chest_wall_bottom_row", () -> HaulGameTests::haulToBottomRowOfChestWall);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HAUL_CHEST_WALL_MIDDLE =
            TEST_FUNCTIONS.register("haul_chest_wall_middle_row", () -> HaulGameTests::haulToMiddleRowOfChestWall);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HAUL_CHEST_WALL_TOP =
            TEST_FUNCTIONS.register("haul_chest_wall_top_row", () -> HaulGameTests::haulToTopRowOfChestWall);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HAUL_PAST_LOTUS_VASE_RIM =
            TEST_FUNCTIONS.register("haul_past_lotus_vase_rim", () -> HaulGameTests::pathAroundLotusVaseRim);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HAUL_PATH_THROUGH_LOW_BLOCKS =
            TEST_FUNCTIONS.register("haul_path_through_low_blocks", () -> HaulGameTests::pathThroughLowBlocks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HAUL_UNREACHABLE_INTAKE_REPORTED =
            TEST_FUNCTIONS.register("haul_unreachable_intake_reported", () -> HaulGameTests::reportsUnreachableIntakeThatHoldsItems);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HAUL_EMPTY_UNREACHABLE_INTAKE_NOT_REPORTED =
            TEST_FUNCTIONS.register("haul_empty_unreachable_intake_not_reported", () -> HaulGameTests::emptyUnreachableIntakeIsNotReported);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HAUL_STANDS_ON_FREE_SIDE =
            TEST_FUNCTIONS.register("haul_stands_on_free_side", () -> HaulGameTests::standsBesideContainerOnFreeSide);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HAUL_STANDS_NOT_ON_LADDER =
            TEST_FUNCTIONS.register("haul_stands_not_on_ladder", () -> HaulGameTests::standsBesideContainerNotOnLadder);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PATHING_TALL_BLOCKS_NOT_PATHABLE =
            TEST_FUNCTIONS.register("pathing_tall_blocks_not_pathable", () -> PathingGameTests::tallModBlocksAreNotPathable);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PATHING_VANILLA_MOB_AROUND_LOTUS_VASE =
            TEST_FUNCTIONS.register("pathing_vanilla_mob_around_lotus_vase", () -> PathingGameTests::vanillaMobPathsAroundLotusVase);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_ERASE_REFUSED_WITHOUT_WORK_AREA =
            TEST_FUNCTIONS.register("storage_erase_refused_without_work_area", () -> StorageGameTests::storageEraseRefusedWithoutWorkArea);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_INTAKE_RETURNS_CARRY_ONCE =
            TEST_FUNCTIONS.register("storage_intake_returns_carry_once_without_looping", () -> StorageGameTests::storageIntakeReturnsCarryOnceWithoutLooping);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_REPORTS_NO_STORAGE =
            TEST_FUNCTIONS.register("storage_reports_no_storage", () -> StorageGameTests::storageReportsNoStorage);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_CARRIES_ACROSS_AXIOM_REMOVAL =
            TEST_FUNCTIONS.register("storage_carries_across_axiom_removal", () -> StorageGameTests::storageCarriesAcrossAxiomRemoval);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_DEATH_DROPS_EXTRA_STACKS =
            TEST_FUNCTIONS.register("storage_death_drops_extra_stacks", () -> StorageGameTests::storageDeathDropsExtraStacks);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_SAP_WIDENS_CARRY_WITHOUT_DUPLICATING =
            TEST_FUNCTIONS.register("storage_sap_widens_carry_without_duplicating", () -> StorageGameTests::storageSapWidensCarryWithoutDuplicating);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_SAVE_LOAD_KEEPS_EXTRA_STACKS =
            TEST_FUNCTIONS.register("storage_save_load_keeps_extra_stacks", () -> StorageGameTests::storageSaveLoadKeepsExtraStacks);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_STYLUS_CYCLES_STORAGE_ROLES =
            TEST_FUNCTIONS.register("storage_stylus_cycles_storage_roles", () -> StorageGameTests::storageStylusCyclesStorageRoles);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_AXIOM_RECIPE_CHAIN =
            TEST_FUNCTIONS.register("storage_axiom_recipe_chain", () -> StorageGameTests::storageAxiomRecipeChain);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_JOIN_STORES_LINKS_ON_BOTH =
            TEST_FUNCTIONS.register("shared_join_stores_links_on_both", () -> SharedStorageGameTests::sharedJoinStoresLinksOnBoth);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_EDIT_THROUGH_EITHER_MEMBER_APPLIES_TO_BOTH =
            TEST_FUNCTIONS.register("shared_edit_through_either_member_applies_to_both", () -> SharedStorageGameTests::sharedEditThroughEitherMemberAppliesToBoth);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_THIRD_GOLEM_JOINS_THROUGH_ANY_MEMBER =
            TEST_FUNCTIONS.register("shared_third_golem_joins_through_any_member", () -> SharedStorageGameTests::sharedThirdGolemJoinsThroughAnyMember);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_DISCONNECT_KEEPS_A_COPY =
            TEST_FUNCTIONS.register("shared_disconnect_keeps_a_copy", () -> SharedStorageGameTests::sharedDisconnectKeepsACopy);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_MERGE_KEEPS_THE_SELECTED_MODES =
            TEST_FUNCTIONS.register("shared_merge_keeps_the_selected_modes", () -> SharedStorageGameTests::sharedMergeKeepsTheSelectedModes);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_REFUSES_GOLEM_WITHOUT_STORAGE =
            TEST_FUNCTIONS.register("shared_refuses_golem_without_storage", () -> SharedStorageGameTests::sharedRefusesGolemWithoutStorage);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_DEATH_OF_ONE_MEMBER_LEAVES_OTHERS =
            TEST_FUNCTIONS.register("shared_death_of_one_member_leaves_others", () -> SharedStorageGameTests::sharedDeathOfOneMemberLeavesOthers);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_PICK_UP_AND_PLACE_KEEPS_MEMBERSHIP =
            TEST_FUNCTIONS.register("shared_pick_up_and_place_keeps_membership", () -> SharedStorageGameTests::sharedPickUpAndPlaceKeepsMembership);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_SAVE_LOAD_KEEPS_MEMBERSHIP =
            TEST_FUNCTIONS.register("shared_save_load_keeps_membership", () -> SharedStorageGameTests::sharedSaveLoadKeepsMembership);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_AXIOM_REMOVAL_KEEPS_MEMBERSHIP =
            TEST_FUNCTIONS.register("shared_axiom_removal_keeps_membership", () -> SharedStorageGameTests::sharedAxiomRemovalKeepsMembership);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_UNKNOWN_STORAGE_FALLS_BACK_TO_COPY =
            TEST_FUNCTIONS.register("shared_unknown_storage_falls_back_to_copy", () -> SharedStorageGameTests::sharedUnknownStorageFallsBackToCopy);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_TWO_MEMBERS_EMPTY_ONE_CATCH_ALL =
            TEST_FUNCTIONS.register("shared_two_members_empty_one_catch_all", () -> SharedStorageGameTests::sharedTwoMembersEmptyOneCatchAll);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_IMPRINT_PASTE_DISCONNECTS =
            TEST_FUNCTIONS.register("shared_imprint_paste_disconnects", () -> SharedStorageGameTests::sharedImprintPasteDisconnects);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_STYLUS_SNEAK_REMOVES_STORAGE_LINK =
            TEST_FUNCTIONS.register("shared_stylus_sneak_removes_storage_link", () -> SharedStorageGameTests::sharedStylusSneakRemovesStorageLink);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_MEMBER_COUNT_FOLLOWS_JOIN_LEAVE_DEATH_AND_PLACEMENT =
            TEST_FUNCTIONS.register("shared_member_count_follows_join_leave_death_and_placement", () -> SharedStorageGameTests::sharedMemberCountFollowsJoinLeaveDeathAndPlacement);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_EMPTY_STORAGE_IS_DELETED =
            TEST_FUNCTIONS.register("shared_empty_storage_is_deleted", () -> SharedStorageGameTests::sharedEmptyStorageIsDeleted);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_PLACED_AFTER_DELETE_FALLS_BACK_TO_COPY =
            TEST_FUNCTIONS.register("shared_placed_after_delete_falls_back_to_copy", () -> SharedStorageGameTests::sharedPlacedAfterDeleteFallsBackToCopy);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_MENU_DATA_UPDATES_AFTER_EDIT_THROUGH_OTHER_MEMBER =
            TEST_FUNCTIONS.register("shared_menu_data_updates_after_edit_through_other_member", () -> SharedStorageGameTests::sharedMenuDataUpdatesAfterEditThroughOtherMember);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_LEAVE_BUTTON_ACTION =
            TEST_FUNCTIONS.register("shared_leave_button_action", () -> SharedStorageGameTests::sharedLeaveButtonAction);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_OTHER_DIMENSION_MEMBER_DOES_NOT_TOUCH_CONTAINERS =
            TEST_FUNCTIONS.register("shared_other_dimension_member_does_not_touch_containers", () -> SharedStorageGameTests::sharedOtherDimensionMemberDoesNotTouchContainers);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RESERVATION_OF_DEAD_GOLEM_EXPIRES =
            TEST_FUNCTIONS.register("reservation_of_dead_golem_expires", () -> SharedStorageGameTests::reservationOfDeadGolemExpires);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_STORAGE_CODEC_ROUND_TRIP =
            TEST_FUNCTIONS.register("shared_storage_codec_round_trip", () -> SharedStorageGameTests::sharedStorageCodecRoundTrip);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REAL_PATH_USER_CASE =
            TEST_FUNCTIONS.register("storage_real_path_user_case", () -> StorageRealPathGameTests::storageRealPathUserCase);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REAL_PATH_LINKS_DURING_COOLDOWN =
            TEST_FUNCTIONS.register("storage_real_path_links_during_cooldown", () -> StorageRealPathGameTests::storageRealPathLinksDuringCooldown);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REAL_PATH_FULL_CARRY =
            TEST_FUNCTIONS.register("storage_real_path_full_carry", () -> StorageRealPathGameTests::storageRealPathFullCarry);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REAL_PATH_RELOAD_AFTER_LINKS =
            TEST_FUNCTIONS.register("storage_real_path_reload_after_links", () -> StorageRealPathGameTests::storageRealPathReloadAfterLinks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REAL_PATH_RELOAD_BEFORE_LINKS =
            TEST_FUNCTIONS.register("storage_real_path_reload_before_links", () -> StorageRealPathGameTests::storageRealPathReloadBeforeLinks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REAL_PATH_FAR_CONTAINERS =
            TEST_FUNCTIONS.register("storage_real_path_far_containers", () -> StorageRealPathGameTests::storageRealPathFarContainers);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REAL_PATH_ENCLOSED_CATCH_ALL =
            TEST_FUNCTIONS.register("storage_real_path_enclosed_catch_all", () -> StorageRealPathGameTests::storageRealPathEnclosedCatchAll);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REAL_PATH_NO_ANCHOR =
            TEST_FUNCTIONS.register("storage_real_path_no_anchor", () -> StorageRealPathGameTests::storageRealPathNoAnchor);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REAL_PATH_UNREACHABLE_MEMORY =
            TEST_FUNCTIONS.register("storage_real_path_unreachable_memory", () -> StorageRealPathGameTests::storageRealPathUnreachableMemory);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REAL_PATH_CLAY_COFFERS =
            TEST_FUNCTIONS.register("storage_real_path_clay_coffers", () -> StorageRealPathGameTests::storageRealPathClayCoffers);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REAL_PATH_STALE_LINK_DIMENSION =
            TEST_FUNCTIONS.register("storage_real_path_stale_link_dimension", () -> StorageRealPathGameTests::storageRealPathStaleLinkDimension);

    // --- Lumberjack ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_FELLS_NATURAL_TREE =
            TEST_FUNCTIONS.register("lumberjack_fells_natural_tree", () -> LumberjackGameTests::fellsNaturalTree);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_AXE_BREAKING_STOPS_FELLING =
            TEST_FUNCTIONS.register("lumberjack_axe_breaking_stops_felling", () -> LumberjackGameTests::axeBreakingStopsFelling);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_FELLING_CHARGES_ONE_USE_PER_LOG =
            TEST_FUNCTIONS.register("lumberjack_felling_charges_one_use_per_log", () -> LumberjackGameTests::fellingChargesOneUsePerLog);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_REPLANTS_SAPLING =
            TEST_FUNCTIONS.register("lumberjack_replants_sapling", () -> LumberjackGameTests::replantsSapling);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_IGNORES_PLAYER_LEAVES =
            TEST_FUNCTIONS.register("lumberjack_ignores_player_leaves", () -> LumberjackGameTests::ignoresPlayerLeaves);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_IGNORES_BARE_LOG_PILLAR =
            TEST_FUNCTIONS.register("lumberjack_ignores_bare_log_pillar", () -> LumberjackGameTests::ignoresBareLogPillar);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_IGNORES_WALL_TOUCHING_NATURAL_LEAVES =
            TEST_FUNCTIONS.register("lumberjack_ignores_wall_touching_natural_leaves", () -> LumberjackGameTests::ignoresWallTouchingNaturalLeaves);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_FELLS_2X2_AND_REPLANTS_FOUR =
            TEST_FUNCTIONS.register("lumberjack_fells_2x2_and_replants_four", () -> LumberjackGameTests::fells2x2AndReplantsFour);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_FELLS_TREE_ENCLOSED_BY_LOW_LEAVES =
            TEST_FUNCTIONS.register("lumberjack_fells_tree_enclosed_by_low_leaves", () -> LumberjackGameTests::fellsTreeEnclosedByLowLeaves);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_PERSISTENT_LEAVES_ARE_NOT_CLEARED =
            TEST_FUNCTIONS.register("lumberjack_persistent_leaves_are_not_cleared", () -> LumberjackGameTests::persistentLeavesAreNotCleared);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_CLEAR_LEAVES_OFF_KEEPS_LEAVES =
            TEST_FUNCTIONS.register("lumberjack_clear_leaves_off_keeps_leaves", () -> LumberjackGameTests::clearLeavesOffKeepsLeaves);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_FELLS_BUSH_FROM_FAR_SIDE_THROUGH_GAP =
            TEST_FUNCTIONS.register("lumberjack_fells_bush_from_far_side_through_gap", () -> LumberjackGameTests::fellsBushFromFarSideThroughGap);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_FELLS_TREE_AROUND_UNREACHABLE_OPENING =
            TEST_FUNCTIONS.register("lumberjack_fells_tree_around_unreachable_opening", () -> LumberjackGameTests::fellsTreeAroundUnreachableOpening);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_GOLEM_ON_LEAVES_COMES_DOWN =
            TEST_FUNCTIONS.register("lumberjack_golem_on_leaves_comes_down", () -> LumberjackGameTests::golemOnLeavesComesDown);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_FELLS_JUNGLE_BUSH =
            TEST_FUNCTIONS.register("lumberjack_fells_jungle_bush", () -> LumberjackGameTests::fellsJungleBush);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_FELLS_GROWN_OAK =
            TEST_FUNCTIONS.register("lumberjack_fells_grown_oak", () -> LumberjackGameTests::fellsGrownOak);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_FELLS_GROWN_FANCY_OAK =
            TEST_FUNCTIONS.register("lumberjack_fells_grown_fancy_oak", () -> LumberjackGameTests::fellsGrownFancyOak);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_FELLS_GROWN_SPRUCE =
            TEST_FUNCTIONS.register("lumberjack_fells_grown_spruce", () -> LumberjackGameTests::fellsGrownSpruce);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_CARVES_ON_OWN_SIDE =
            TEST_FUNCTIONS.register("lumberjack_carves_on_own_side_not_around_gap", () -> LumberjackGameTests::carvesOnOwnSideNotAroundGap);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_TALLER_THAN_ZONE =
            TEST_FUNCTIONS.register("lumberjack_taller_than_zone", () -> LumberjackGameTests::tallerThanZone);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_IGNORES_STUMP_OUTSIDE_FOOTPRINT =
            TEST_FUNCTIONS.register("lumberjack_ignores_stump_outside_footprint", () -> LumberjackGameTests::ignoresStumpOutsideFootprint);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_MISSING_AXE_REPORTS_STATUS =
            TEST_FUNCTIONS.register("lumberjack_missing_axe_reports_status", () -> LumberjackGameTests::missingAxeReportsStatus);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_RESTOCKS_SAPLINGS_FROM_SUPPLY =
            TEST_FUNCTIONS.register("lumberjack_restocks_saplings_from_supply", () -> LumberjackGameTests::restocksSaplingsFromSupply);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_BACK_SLOT_HOLDS_TOOL =
            TEST_FUNCTIONS.register("lumberjack_back_slot_holds_tool", () -> LumberjackGameTests::backSlotHoldsToolWhileCarrying);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_DETECTOR_FINDS_DIAGONAL_BRANCHES =
            TEST_FUNCTIONS.register("lumberjack_detector_finds_diagonal_branches", () -> LumberjackGameTests::detectorFindsDiagonalBranches);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_AXIOM_ROUND_TRIPS =
            TEST_FUNCTIONS.register("lumberjack_axiom_round_trips", () -> LumberjackGameTests::lumberjackAxiomRoundTrips);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_BREAK_TICKS_FOLLOW_THE_TOOL =
            TEST_FUNCTIONS.register("lumberjack_break_ticks_follow_the_tool", () -> LumberjackGameTests::breakTicksFollowTheTool);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_BONEMEAL_GROWS_SAPLING =
            TEST_FUNCTIONS.register("lumberjack_bonemeal_grows_sapling", () -> LumberjackGameTests::bonemealGrowsSapling);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_BONEMEAL_OFF_LEAVES_SAPLING =
            TEST_FUNCTIONS.register("lumberjack_bonemeal_off_leaves_sapling", () -> LumberjackGameTests::bonemealOffLeavesSapling);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_RESTOCKS_BONEMEAL_FROM_SUPPLY =
            TEST_FUNCTIONS.register("lumberjack_restocks_bonemeal_from_supply", () -> LumberjackGameTests::restocksBonemealFromSupply);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_RESTOCKS_BONEMEAL_WITH_AXE =
            TEST_FUNCTIONS.register("lumberjack_restocks_bonemeal_with_axe", () -> LumberjackGameTests::restocksBonemealWithAxe);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_STALLED_SAPLING_STOPS_BONEMEAL =
            TEST_FUNCTIONS.register("lumberjack_stalled_sapling_stops_bonemeal", () -> LumberjackGameTests::stalledSaplingStopsTakingBonemeal);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_CARVING_LEAF_DROPS_DO_NOT_STALL_FELLING =
            TEST_FUNCTIONS.register("lumberjack_carving_leaf_drops_do_not_stall_felling", () -> LumberjackGameTests::carvingLeafDropsDoNotStallFelling);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUMBERJACK_STRAY_ITEMS_DO_NOT_INTERRUPT_FELLING =
            TEST_FUNCTIONS.register("lumberjack_stray_items_do_not_interrupt_felling", () -> LumberjackGameTests::strayItemsDoNotInterruptFelling);

    // --- Libation ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_SPOUT_OPENS_HOLE_IN_SLAB =
            TEST_FUNCTIONS.register("libation_spout_opens_hole_in_slab", () -> LibationGameTests::spoutOpensHoleInSlab);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_SPOUT_POPS_OFF_WHEN_HOST_IS_REMOVED =
            TEST_FUNCTIONS.register("libation_spout_pops_off_when_host_is_removed", () -> LibationGameTests::spoutPopsOffWhenHostIsRemoved);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_SPOUT_IS_PLACED_OPEN =
            TEST_FUNCTIONS.register("libation_spout_is_placed_open", () -> LibationGameTests::spoutIsPlacedOpen);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_SPOUT_CLOSES_FROM_REDSTONE =
            TEST_FUNCTIONS.register("libation_spout_closes_from_redstone", () -> LibationGameTests::spoutClosesFromRedstone);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_SPOUT_REOPENS_WHEN_UNPOWERED =
            TEST_FUNCTIONS.register("libation_spout_reopens_when_unpowered", () -> LibationGameTests::spoutReopensWhenUnpowered);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_HAND_OPENED_SPOUT_SURVIVES_NEIGHBOUR_UPDATE =
            TEST_FUNCTIONS.register("libation_hand_opened_spout_survives_neighbour_update", () -> LibationGameTests::handOpenedSpoutSurvivesNeighbourUpdate);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SLAB_SPOUT_PLACES_FROM_HAND =
            TEST_FUNCTIONS.register("libation_slab_spout_places_from_hand", () -> LibationGameTests::spoutPlacesOnSlabFromHand);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TROUGH_DOES_NOT_TAKE_TAP =
            TEST_FUNCTIONS.register("libation_trough_does_not_take_tap", () -> LibationGameTests::tapIsNotTakenByTrough);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NEMSET_TAKES_IDENTICAL_CHAIN_ONLY =
            TEST_FUNCTIONS.register("nemset_takes_identical_chain_only", () -> NemsetJarGameTests::takesIdenticalChainOnly);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NEMSET_CAPACITY_IS_2000 =
            TEST_FUNCTIONS.register("nemset_capacity_is_2000", () -> NemsetJarGameTests::capacityIs2000);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NEMSET_DRAINS_THROUGH_OPEN_TAP =
            TEST_FUNCTIONS.register("nemset_drains_through_open_tap", () -> NemsetJarGameTests::drainsThroughOpenTap);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NEMSET_COMPARATOR_SHOWS_FILL_LEVEL =
            TEST_FUNCTIONS.register("nemset_comparator_shows_fill_level", () -> NemsetJarGameTests::comparatorShowsFillLevel);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NEMSET_CAPABILITY_DRAINS_POOL =
            TEST_FUNCTIONS.register("nemset_capability_drains_pool", () -> NemsetJarGameTests::capabilityDrainsPool);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NEMSET_EMPTY_PHIAL_TAKES_FROM_JAR =
            TEST_FUNCTIONS.register("nemset_empty_phial_takes_from_jar", () -> NemsetJarGameTests::emptyPhialTakesFromJar);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NEMSET_BROKEN_KEEPS_CONTENTS =
            TEST_FUNCTIONS.register("nemset_broken_keeps_contents", () -> NemsetJarGameTests::brokenJarKeepsContents);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NEMSET_SLAB_CLAY_POOLS_SILT =
            TEST_FUNCTIONS.register("nemset_slab_clay_pools_silt", () -> NemsetJarGameTests::slabClayPoolsSiltInJar);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> VASE_LOTUS_CAPACITY_IS_1000 =
            TEST_FUNCTIONS.register("vase_lotus_capacity_is_1000", () -> VaseGameTests::lotusVaseCapacityIs1000);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> VASE_PAPYRUS_KEEPS_CONTENTS_WHEN_BROKEN =
            TEST_FUNCTIONS.register("vase_papyrus_keeps_contents_when_broken", () -> VaseGameTests::papyrusVaseKeepsContentsWhenBroken);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> VASE_LOTUS_DRAINS_THROUGH_OPEN_TAP =
            TEST_FUNCTIONS.register("vase_lotus_drains_through_open_tap", () -> VaseGameTests::lotusVaseDrainsThroughOpenTap);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEMA_SILT_ASH_JOINS =
            TEST_FUNCTIONS.register("sema_silt_ash_joins", () -> SemaTableGameTests::siltAshJoinsIntoOutput);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEMA_SILT_TWICE_STACKS =
            TEST_FUNCTIONS.register("sema_silt_twice_stacks", () -> SemaTableGameTests::siltTwiceStacks);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEMA_ASH_STACKS_AT_CONTACT =
            TEST_FUNCTIONS.register("sema_ash_stacks_at_contact", () -> SemaTableGameTests::ashStacksAtContact);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEMA_DIFFERENT_CHAIN_APPENDS =
            TEST_FUNCTIONS.register("sema_different_chain_appends", () -> SemaTableGameTests::differentChainAppends);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEMA_OPPOSED_PRINCIPLES_SIT_SIDE_BY_SIDE =
            TEST_FUNCTIONS.register("sema_opposed_principles_sit_side_by_side", () -> SemaTableGameTests::opposedPrinciplesSitSideBySide);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEMA_OPPOSITES_JOIN_INTO_OUTPUT =
            TEST_FUNCTIONS.register("sema_opposites_join_into_output", () -> SemaTableGameTests::oppositesJoinIntoOutput);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEMA_LIMIT_BLOCKS_JOIN =
            TEST_FUNCTIONS.register("sema_limit_blocks_join", () -> SemaTableGameTests::limitBlocksJoin);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEMA_OTHER_CHAIN_IN_OUTPUT_BLOCKS =
            TEST_FUNCTIONS.register("sema_other_chain_in_output_blocks", () -> SemaTableGameTests::otherChainInOutputBlocks);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEMA_FULL_OUTPUT_BLOCKS_JOIN =
            TEST_FUNCTIONS.register("sema_full_output_blocks_join", () -> SemaTableGameTests::fullOutputBlocksJoin);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEMA_REDSTONE_PAUSES_CYCLE =
            TEST_FUNCTIONS.register("sema_redstone_pauses_cycle", () -> SemaTableGameTests::redstonePausesCycle);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEMA_TWO_BASE_VASES_INVALID =
            TEST_FUNCTIONS.register("sema_two_base_vases_invalid", () -> SemaTableGameTests::twoBaseVasesAreInvalid);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEMA_SHORT_VASE_WAITS =
            TEST_FUNCTIONS.register("sema_short_vase_waits", () -> SemaTableGameTests::vaseWithoutMeasureWaits);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEMA_SHARED_BASE_FEEDS_TWO_TABLES =
            TEST_FUNCTIONS.register("sema_shared_base_feeds_two_tables", () -> SemaTableGameTests::sharedBaseVaseFeedsTwoTables);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEMA_OUTPUT_DRAINS_THROUGH_TAP =
            TEST_FUNCTIONS.register("sema_output_drains_through_tap", () -> SemaTableGameTests::outputDrainsThroughTap);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEMA_COMPARATOR_SHOWS_CYCLES =
            TEST_FUNCTIONS.register("sema_comparator_shows_cycles", () -> SemaTableGameTests::comparatorShowsCycles);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEMA_TAKES_NO_INPUT =
            TEST_FUNCTIONS.register("sema_takes_no_input", () -> SemaTableGameTests::takesNoInput);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_SLAB_DISSOLVES_WITHOUT_SPOUT =
            TEST_FUNCTIONS.register("libation_slab_dissolves_without_spout", () -> LibationGameTests::slabDissolvesWithoutSpout);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_SLAB_BREAK_KEEPS_CONTENTS =
            TEST_FUNCTIONS.register("libation_slab_break_keeps_contents", () -> LibationGameTests::slabBreakKeepsContentsAcrossReplace);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_SLAB_DRAINS_ONLY_THROUGH_OPEN_SPOUT =
            TEST_FUNCTIONS.register("libation_slab_drains_only_through_open_spout", () -> LibationGameTests::slabDrainsOnlyThroughOpenSpout);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_SLAB_WATER_BUCKET_TOPS_OFF =
            TEST_FUNCTIONS.register("libation_slab_water_bucket_tops_off", () -> LibationGameTests::waterBucketTopsOffPartlyFilledSlab);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_SLAB_PIPE_WATER_INSERT_IS_EXACT =
            TEST_FUNCTIONS.register("libation_slab_pipe_water_insert_is_exact", () -> LibationGameTests::pipeWaterInsertIsExact);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_SLAB_EMPTY_BUCKET_TAKES_FULL_WATER =
            TEST_FUNCTIONS.register("libation_slab_empty_bucket_takes_full_water", () -> LibationGameTests::emptyBucketTakesWaterFromFullSlab);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_SLAB_EMPTY_BUCKET_POURS_OUT_PARTIAL_WATER =
            TEST_FUNCTIONS.register("libation_slab_empty_bucket_pours_out_partial_water", () -> LibationGameTests::emptyBucketPoursOutPartialWater);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_SLAB_CREATIVE_KEEPS_BUCKETS =
            TEST_FUNCTIONS.register("libation_slab_creative_keeps_buckets", () -> LibationGameTests::creativeKeepsBucketsOnSlab);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_SLAB_EMPTYING_KEEPS_LIBATION_AND_QUEUE =
            TEST_FUNCTIONS.register("libation_slab_emptying_keeps_libation_and_queue", () -> LibationGameTests::emptyingKeepsLibationAndQueue);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_SLAB_EMPTYING_DURING_DISSOLUTION_KEEPS_ITEM =
            TEST_FUNCTIONS.register("libation_slab_emptying_during_dissolution_keeps_item", () -> LibationGameTests::emptyingDuringDissolutionKeepsItemUntilWaterIsBack);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_DRAIN_STOPS_WHEN_STORAGE_IS_EMPTY =
            TEST_FUNCTIONS.register("libation_drain_stops_when_storage_is_empty", () -> LibationGameTests::drainStopsWhenStorageIsEmpty);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_SYNC_THROTTLE_FLUSHES_AT_THE_INTERVAL =
            TEST_FUNCTIONS.register("libation_sync_throttle_flushes_at_the_interval", () -> LibationGameTests::syncThrottleFlushesRequestsAtTheInterval);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_DISPLAYED_AMOUNT_EASES_TOWARDS_SYNCED_AMOUNT =
            TEST_FUNCTIONS.register("libation_displayed_amount_eases_towards_synced_amount", () -> LibationGameTests::displayedAmountEasesTowardsSyncedAmount);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TROUGH_IS_PROCESSING_ONLY_WHILE_IT_WORKS =
            TEST_FUNCTIONS.register("trough_is_processing_only_while_it_works", () -> ImbuingGameTests::troughIsProcessingOnlyWhileItWorks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IMBUING_TROUGH_TWO_BLOCK_LIFECYCLE =
            TEST_FUNCTIONS.register("imbuing_trough_two_block_lifecycle_and_upper_capability", () -> ImbuingGameTests::troughTwoBlockLifecycleAndUpperCapability);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IMBUING_TROUGH_LOADS_SHORT_ITEMS_LIST =
            TEST_FUNCTIONS.register("imbuing_trough_loads_short_items_list", () -> ImbuingGameTests::imbuingTroughLoadsShortItemsList);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IMBUING_TROUGH_LOADS_OVERLONG_ITEMS_LIST =
            TEST_FUNCTIONS.register("imbuing_trough_loads_overlong_items_list", () -> ImbuingGameTests::imbuingTroughLoadsOverlongItemsList);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FIXED_SIZE_STACK_HANDLERS_LOAD_SHORT_AND_OVERLONG_LISTS =
            TEST_FUNCTIONS.register("fixed_size_stack_handlers_load_short_and_overlong_lists", () -> ImbuingGameTests::fixedSizeStackHandlersLoadShortAndOverlongLists);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DRYING_SLAB_HOLDS_NO_LIBATION =
            TEST_FUNCTIONS.register("drying_slab_holds_no_libation", () -> ImbuingGameTests::dryingSlabHoldsNoLibation);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DRYING_CLAY_PHIAL_DRIES =
            TEST_FUNCTIONS.register("drying_clay_phial_dries", () -> ImbuingGameTests::clayPhialDriesOnSlab);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_DRYING_SLAB_DRIES_INTO_OUTPUT =
            TEST_FUNCTIONS.register("libation_drying_slab_dries_into_output", () -> LibationGameTests::dryingSlabDriesIntoOutput);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_DRYING_SLAB_DRIES_SUGAR_CANE_INTO_TWO_PAPER =
            TEST_FUNCTIONS.register("libation_drying_slab_dries_sugar_cane_into_two_paper", () -> LibationGameTests::dryingSlabDriesSugarCaneIntoTwoPaper);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_DRYING_SLAB_DRIES_BY_TORCHLIGHT =
            TEST_FUNCTIONS.register("libation_drying_slab_dries_by_torchlight", () -> LibationGameTests::dryingSlabDriesByTorchlight);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_DRYING_RATE_SCALES_WITH_LIGHT =
            TEST_FUNCTIONS.register("libation_drying_rate_scales_with_light", () -> LibationGameTests::dryingRateScalesWithLightUpToTorchlight);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_DRYING_SLAB_STALLS_WHEN_OUTPUT_IS_FULL =
            TEST_FUNCTIONS.register("libation_drying_slab_stalls_when_output_is_full", () -> LibationGameTests::dryingSlabStallsWhenOutputIsFull);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_DRYING_SLAB_HOPPER_INSERTS_AND_EXTRACTS =
            TEST_FUNCTIONS.register("libation_drying_slab_hopper_inserts_and_extracts", () -> LibationGameTests::dryingSlabHopperInsertsInputAndExtractsOutput);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_SLAB_HOPPER_INSERTS_WASHABLE_ONLY =
            TEST_FUNCTIONS.register("libation_slab_hopper_inserts_washable_only", () -> LibationGameTests::libationSlabHopperInsertsWashableItemOnly);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_DRYING_SLAB_TOP_UP_KEEPS_PROGRESS =
            TEST_FUNCTIONS.register("libation_drying_slab_top_up_keeps_progress", () -> LibationGameTests::dryingSlabTopUpKeepsProgress);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_CLAY_PHIAL_RECIPE_PRODUCES_EIGHT =
            TEST_FUNCTIONS.register("libation_clay_phial_recipe_produces_eight", () -> LibationGameTests::clayPhialRecipeProducesEight);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_ALEMBIC_RECIPE_TAKES_ONLY_EMPTY_PHIAL =
            TEST_FUNCTIONS.register("libation_alembic_recipe_takes_only_empty_phial", () -> LibationGameTests::alembicRecipeTakesOnlyEmptyPhial);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_CLAY_PHIAL_FIRES_INTO_PHIAL =
            TEST_FUNCTIONS.register("libation_clay_phial_fires_into_phial", () -> LibationGameTests::clayPhialFiresIntoPhial);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_NATRON_SPONGE_RECIPE_PRODUCES_ONE =
            TEST_FUNCTIONS.register("libation_natron_sponge_recipe_produces_one", () -> LibationGameTests::natronSpongeRecipeProducesOne);

    // --- Seep jar ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEEP_JAR_SUPPLIES_BLOCK_BELOW =
            TEST_FUNCTIONS.register("seep_jar_supplies_block_below", () -> SeepJarGameTests::suppliesBlockBelow);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEEP_JAR_SUPPLIES_NEARBY_SLAB_WITHIN_RANGE =
            TEST_FUNCTIONS.register("seep_jar_supplies_nearby_slab_within_range", () -> SeepJarGameTests::suppliesNearbySlabWithinRange);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEEP_JAR_OUT_OF_RANGE_GETS_NOTHING =
            TEST_FUNCTIONS.register("seep_jar_out_of_range_gets_nothing", () -> SeepJarGameTests::outOfRangeGetsNothing);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEEP_JAR_MULTIPLE_TARGETS_SHARE =
            TEST_FUNCTIONS.register("seep_jar_multiple_targets_share", () -> SeepJarGameTests::multipleTargetsShare);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEEP_JAR_TARGET_PLACED_AFTER_JAR_IS_PICKED_UP =
            TEST_FUNCTIONS.register("seep_jar_target_placed_after_jar_is_picked_up", () -> SeepJarGameTests::targetPlacedAfterJarIsPickedUp);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEEP_JAR_REMOVED_TARGET_IS_DROPPED =
            TEST_FUNCTIONS.register("seep_jar_removed_target_is_dropped", () -> SeepJarGameTests::removedTargetIsDropped);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEEP_JAR_OTHER_SEEP_JAR_IS_NOT_A_TARGET =
            TEST_FUNCTIONS.register("seep_jar_other_seep_jar_is_not_a_target", () -> SeepJarGameTests::otherSeepJarIsNotATarget);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEEP_JAR_STREAM_ARCS_FROM_JAR_TO_RECEIVER =
            TEST_FUNCTIONS.register("seep_jar_stream_arcs_from_jar_to_receiver", () -> SeepJarGameTests::streamArcsFromJarToReceiver);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEEP_JAR_WATER_LEVEL_FOLLOWS_TANK_FILL =
            TEST_FUNCTIONS.register("seep_jar_water_level_follows_tank_fill", () -> SeepJarGameTests::waterLevelFollowsTankFill);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEEP_JAR_DELIVERY_WAITS_FOR_STREAM_TRAVEL =
            TEST_FUNCTIONS.register("seep_jar_delivery_waits_for_stream_travel", () -> SeepJarGameTests::deliveryWaitsForStreamTravel);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEEP_JAR_HYSTERESIS_AFTER_RUNNING_DRY =
            TEST_FUNCTIONS.register("seep_jar_hysteresis_after_running_dry", () -> SeepJarGameTests::hysteresisAfterRunningDry);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEEP_JAR_IN_FLIGHT_RETURNS_WHEN_RECEIVER_REMOVED =
            TEST_FUNCTIONS.register("seep_jar_in_flight_returns_when_receiver_removed", () -> SeepJarGameTests::inFlightReturnsWhenReceiverRemoved);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEEP_JAR_STREAM_RADIUS_FOLLOWS_FLOW =
            TEST_FUNCTIONS.register("seep_jar_stream_radius_follows_flow", () -> SeepJarGameTests::streamRadiusFollowsFlow);

    // --- Censer ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CENSER_DOUSED_CONE_KEEPS_REMAINING_BURN =
            TEST_FUNCTIONS.register("censer_doused_cone_keeps_remaining_burn", () -> CenserGameTests::dousedConeKeepsRemainingBurn);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CENSER_SNEAK_CLICK_KEEPS_THE_CONE_BURNING =
            TEST_FUNCTIONS.register("censer_sneak_click_keeps_the_cone_burning", () -> CenserGameTests::sneakClickKeepsTheConeBurning);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CENSER_HEALING_FOLLOWS_SAP =
            TEST_FUNCTIONS.register("censer_healing_follows_sap", () -> CenserGameTests::healingFollowsSap);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CENSER_SAP_GLEAM_SILT_KEEP_THEIR_EFFECTS =
            TEST_FUNCTIONS.register("censer_sap_gleam_silt_keep_their_effects", () -> CenserGameTests::sapGleamSiltKeepTheirEffects);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CENSER_ASH_RUNS_HARMFUL_EFFECTS_OUT_FASTER =
            TEST_FUNCTIONS.register("censer_ash_runs_harmful_effects_out_faster", () -> CenserGameTests::ashRunsHarmfulEffectsOutFaster);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CENSER_ASH_RUNS_HIDDEN_HARMFUL_EFFECTS_OUT_FASTER =
            TEST_FUNCTIONS.register("censer_ash_runs_hidden_harmful_effects_out_faster", () -> CenserGameTests::ashRunsHiddenHarmfulEffectsOutFaster);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CENSER_ASH_LEAVES_OTHER_EFFECTS_ALONE =
            TEST_FUNCTIONS.register("censer_ash_leaves_other_effects_alone", () -> CenserGameTests::ashLeavesOtherEffectsAlone);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CENSER_ASH_KEEPS_AMPLIFIER_AND_FLAGS =
            TEST_FUNCTIONS.register("censer_ash_keeps_amplifier_and_flags", () -> CenserGameTests::ashKeepsAmplifierAndFlags);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CENSER_ASH_DOES_NOT_REACH_OUT_OF_RANGE =
            TEST_FUNCTIONS.register("censer_ash_does_not_reach_out_of_range", () -> CenserGameTests::ashDoesNotReachPlayersOutOfRange);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CENSER_SEVERANCES_DO_NOT_STACK =
            TEST_FUNCTIONS.register("censer_severances_do_not_stack", () -> CenserGameTests::severancesOfSeveralCensersDoNotStack);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CENSER_ASH_DEALS_NO_MORE_DAMAGE_WITH_POISON =
            TEST_FUNCTIONS.register("censer_ash_deals_no_more_damage_with_poison", () -> CenserGameTests::ashDealsNoMoreDamageWithPoison);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CENSER_EXTINGUISHED_CUTS_NOTHING =
            TEST_FUNCTIONS.register("censer_extinguished_cuts_nothing", () -> CenserGameTests::extinguishedCenserCutsNothing);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CENSER_LIT_WITH_ASH_CUTS_HARMFUL_EFFECT =
            TEST_FUNCTIONS.register("censer_lit_with_ash_cuts_harmful_effect", () -> CenserGameTests::litCenserWithAshCutsHarmfulEffect);

    // --- Workshop ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_ROUND_TRIP_KEEPS_EVERYTHING =
            TEST_FUNCTIONS.register("workshop_round_trip_keeps_everything", () -> WorkshopGameTests::workshopRoundTripKeepsEverything);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_ORDER_ROUND_TRIP_KEEPS_ITEM_AND_AMOUNT =
            TEST_FUNCTIONS.register("workshop_order_round_trip_keeps_item_and_amount", () -> WorkshopGameTests::orderRoundTripKeepsItemAndAmount);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_PARTS_ARE_BOUNDED_ON_DECODE =
            TEST_FUNCTIONS.register("workshop_parts_are_bounded_on_decode", () -> WorkshopGameTests::partsAreBoundedOnDecode);


    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_EMPTY_WORLD_AND_DUPLICATE_IDS_LOAD =
            TEST_FUNCTIONS.register("workshop_empty_world_and_duplicate_ids_load", () -> WorkshopGameTests::emptyWorldAndDuplicateIdsLoad);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_ORDER_LIST_KEEPS_PRIORITY =
            TEST_FUNCTIONS.register("workshop_order_list_keeps_priority", () -> WorkshopGameTests::orderListKeepsPriority);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_ORDER_DELIVERED_NEVER_EXCEEDS_AMOUNT =
            TEST_FUNCTIONS.register("workshop_order_delivered_never_exceeds_amount", () -> WorkshopGameTests::orderDeliveredNeverExceedsAmount);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_FAVOURITES_KEEP_COMPONENTS =
            TEST_FUNCTIONS.register("workshop_favourites_keep_components", () -> WorkshopGameTests::favouritesKeepComponents);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_FAVOURITES_PIN_AND_UNPIN =
            TEST_FUNCTIONS.register("workshop_favourites_pin_and_unpin", () -> WorkshopGameTests::favouritesPinAndUnpin);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORDER_AMOUNT_ROUNDS_TO_CRAFTS =
            TEST_FUNCTIONS.register("order_amount_rounds_to_crafts", () -> WorkshopOrderGameTests::amountRoundsToWholeCrafts);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORDER_PLACING_NEEDS_RECIPE_AND_ROOM =
            TEST_FUNCTIONS.register("order_placing_needs_recipe_and_room", () -> WorkshopOrderGameTests::placingNeedsARecipeAndRoom);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORDER_MOVE_TO_TOP_AND_CANCEL =
            TEST_FUNCTIONS.register("order_move_to_top_and_cancel", () -> WorkshopOrderGameTests::moveToTopAndCancelKeepTheOthers);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORDER_CLAIMS_TAKE_THEIR_SHARE =
            TEST_FUNCTIONS.register("order_claims_take_their_share", () -> WorkshopOrderGameTests::claimsTakeTheirShareOfTheFreeAmount);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORDER_DISCONNECT_RELEASES_CLAIM =
            TEST_FUNCTIONS.register("order_disconnect_releases_claim", () -> WorkshopOrderGameTests::disconnectingReleasesTheClaim);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORDER_FINISHED_LEAVE_OPEN_LIST =
            TEST_FUNCTIONS.register("order_finished_leave_open_list", () -> WorkshopOrderGameTests::finishedOrdersLeaveTheOpenList);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORDER_STATE_NAMES_THE_REASON =
            TEST_FUNCTIONS.register("order_state_names_the_reason", () -> WorkshopOrderGameTests::stateNamesTheReason);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORDER_CANCEL_RETURNS_THE_POUCH =
            TEST_FUNCTIONS.register("order_cancel_returns_the_pouch", () -> WorkshopOrderGameTests::cancelReturnsThePouchToStorage);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORDER_RUN_DELIVERS_EXACTLY =
            TEST_FUNCTIONS.register("order_run_delivers_exactly", () -> WorkshopOrderGameTests::orderRunDeliversExactlyTheAmount);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> QUERY_CRAFTABLE_COUNTS_STEP =
            TEST_FUNCTIONS.register("query_craftable_counts_step", () -> WorkshopQueryGameTests::craftableCountsStepWithinBudget);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> QUERY_ACTIVE_ORDERS_AND_PREVIEW =
            TEST_FUNCTIONS.register("query_active_orders_and_preview", () -> WorkshopQueryGameTests::activeOrdersNameTheirStateAndPreview);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> QUERY_STANDING_ORDERS =
            TEST_FUNCTIONS.register("query_standing_orders", () -> WorkshopQueryGameTests::standingOrdersListTheSealTargets);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CANDIDATE_TABLETLESS_SECOND_AND_FIFTH =
            TEST_FUNCTIONS.register("candidate_tabletless_second_and_fifth", () -> WorkshopCandidateGameTests::tabletlessGolemCraftsSecondAndFifthShelfRecipe);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CANDIDATE_OWN_TABLET_ORDERS_SHELF =
            TEST_FUNCTIONS.register("candidate_own_tablet_orders_shelf", () -> WorkshopCandidateGameTests::ownTabletGolemDoesOrderFromShelf);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CANDIDATE_FIRST_ORDER_DOES_NOT_BLOCK =
            TEST_FUNCTIONS.register("candidate_first_order_does_not_block", () -> WorkshopCandidateGameTests::orderWithoutIngredientsDoesNotBlockTheNext);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_DISCONNECT_KEEPS_GROUP =
            TEST_FUNCTIONS.register("storage_disconnect_keeps_group", () -> WorkshopStorageGameTests::disconnectKeepsTheSharingGroup);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORAGE_BOARD_BREAK_KEEPS_GROUP =
            TEST_FUNCTIONS.register("storage_board_break_keeps_group", () -> WorkshopStorageGameTests::boardBreakKeepsTheSharingGroup);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PICKUP_ORDER_RUN_TRIMMED =
            TEST_FUNCTIONS.register("pickup_order_run_trimmed", () -> WorkshopStorageGameTests::pickedUpOrderRunIsTrimmedWhenPlacedAgain);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PICKUP_STOCK_RUN_ENDS =
            TEST_FUNCTIONS.register("pickup_stock_run_ends", () -> WorkshopStorageGameTests::pickedUpStockRunEndsWhenTheTargetIsMet);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORDER_DELIVERS_INTO_CATCH_ALL =
            TEST_FUNCTIONS.register("order_delivers_into_catch_all", () -> WorkshopCandidateGameTests::orderDeliversIntoCatchAllChest);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PREVIEW_INGREDIENTS_SURPLUS =
            TEST_FUNCTIONS.register("preview_ingredients_surplus", () -> WorkshopCandidateGameTests::previewListsIngredientsRespectingSurplus);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORDER_WAITING_INGREDIENTS =
            TEST_FUNCTIONS.register("order_waiting_ingredients", () -> WorkshopCandidateGameTests::orderWaitingForIngredientsNamesTheMissingItems);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORDER_FULL_NO_ROOM =
            TEST_FUNCTIONS.register("order_full_no_room", () -> WorkshopCandidateGameTests::fullDeliveryContainerSaysNoRoom);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COUNTS_ANY_VIEWER =
            TEST_FUNCTIONS.register("counts_any_viewer", () -> WorkshopQueryGameTests::countedWhileAnyViewerHasItOpen);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONSERVE_BOARD_BREAK =
            TEST_FUNCTIONS.register("conserve_board_break", () -> WorkshopConservationGameTests::boardBreakKeepsBalanceAndItems);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONSERVE_SAVE_LOAD =
            TEST_FUNCTIONS.register("conserve_save_load", () -> WorkshopConservationGameTests::saveAndLoadMidOrderKeepsBalance);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHELF_BREAK_NINE_TABLETS =
            TEST_FUNCTIONS.register("shelf_break_nine_tablets", () -> WorkshopCandidateGameTests::shelfBreakDropsItsNineTablets);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHELF_UPDATE_TAG_ROUND_TRIPS =
            TEST_FUNCTIONS.register("shelf_update_tag_round_trips", () -> TabletShelfGameTests::shelfUpdateTagRoundTripsSlotContents);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHELF_SAME_COUNT_SWAP_SENDS_UPDATE =
            TEST_FUNCTIONS.register("shelf_same_count_swap_sends_update", () -> TabletShelfGameTests::shelfSameCountSwapSendsUpdate);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHELF_TABLETS_FILL_THEIR_SLOTS =
            TEST_FUNCTIONS.register("shelf_tablets_fill_their_slots", () -> TabletShelfGameTests::shelfTabletsFillTheirSlots);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHELF_TABLETS_FACE_OUT =
            TEST_FUNCTIONS.register("shelf_tablets_face_out", () -> TabletShelfGameTests::shelfTabletsFaceOutOnEveryFacing);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RELEASE_JOB_CHANGE =
            TEST_FUNCTIONS.register("release_job_change", () -> WorkshopConservationGameTests::jobChangeReleasesThePouchOnTheGround);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RELEASE_AXIOM_REMOVAL =
            TEST_FUNCTIONS.register("release_axiom_removal", () -> WorkshopConservationGameTests::axiomRemovalReleasesThePouchOnTheGround);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHELF_CREATIVE_KEEPS_HAND =
            TEST_FUNCTIONS.register("shelf_creative_keeps_hand", () -> WorkshopGapGameTests::shelfCreativeKeepsTheHandsTablet);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHELF_PASSES_ON_STACK =
            TEST_FUNCTIONS.register("shelf_passes_on_stack_in_hand", () -> WorkshopGapGameTests::shelfPassesOnAStackInHand);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHELF_FULL_INVENTORY_DROPS =
            TEST_FUNCTIONS.register("shelf_full_inventory_drops_tablet", () -> WorkshopGapGameTests::shelfDropsTheLastTabletWithAFullInventory);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DELIVERY_WAITS_FOR_ROOM =
            TEST_FUNCTIONS.register("delivery_waits_for_room_then_finishes", () -> WorkshopGapGameTests::deliveryWaitsForRoomThenFinishes);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORDER_ONLY_STORAGE_GOLEM =
            TEST_FUNCTIONS.register("order_waits_with_only_storage_golem", () -> WorkshopGapGameTests::orderWaitsWithOnlyAStorageGolem);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SECOND_RECIPE_INGREDIENTS =
            TEST_FUNCTIONS.register("second_recipe_with_ingredients_crafts", () -> WorkshopGapGameTests::secondRecipeWithIngredientsCraftsWhenTheFirstHasNone);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COUNTS_PAUSE_THEN_RESCAN =
            TEST_FUNCTIONS.register("counts_pause_then_rescan", () -> WorkshopGapGameTests::countsPauseAfterAScanThenRescan);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COUNTS_UNREACHABLE =
            TEST_FUNCTIONS.register("counts_unloaded_container_unreachable", () -> WorkshopGapGameTests::unloadedContainerIsCountedUnreachable);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONSERVATION_GOLEM_DEATH =
            TEST_FUNCTIONS.register("conservation_golem_death", () -> WorkshopConservationGameTests::golemDeathKeepsBalanceAndItems);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELECTION_BOARD_CLICK =
            TEST_FUNCTIONS.register("selection_board_click", () -> WorkshopSelectionGameTests::boardClickSelectsAndClears);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ACTION_ORDER_TARGET =
            TEST_FUNCTIONS.register("action_order_target_linked", () -> WorkshopActionGameTests::orderTargetMustBeLinked);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ACTION_OWNER_ONLY =
            TEST_FUNCTIONS.register("action_delivery_owner_only", () -> WorkshopActionGameTests::deliveryAndPriorityAreOwnerOnly);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ACTION_FAVOURITES =
            TEST_FUNCTIONS.register("action_favourites_bounded", () -> WorkshopActionGameTests::favouritesAreBoundedAndCraftable);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ACTION_STALE_AND_REACH =
            TEST_FUNCTIONS.register("action_stale_ids_and_reach", () -> WorkshopActionGameTests::staleIdsAndReachAreRefused);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ACTION_STANDING_AMOUNT =
            TEST_FUNCTIONS.register("action_standing_amount_checked", () -> WorkshopActionGameTests::standingAmountIsCheckedAgainstTheSeal);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STATE_FULL_TARGET =
            TEST_FUNCTIONS.register("state_full_target_waits", () -> WorkshopStateGameTests::fullExplicitTargetWaitsEvenWithRoomElsewhere);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ASLEEP_SHOWS_CACHED =
            TEST_FUNCTIONS.register("asleep_shows_cached", () -> WorkshopAsleepGameTests::asleepBoardShowsCachedCounts);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ASLEEP_CACHE_SAVED =
            TEST_FUNCTIONS.register("asleep_cache_bounded_saved", () -> WorkshopAsleepGameTests::cacheIsBoundedAndSaved);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ASLEEP_KEEPER_COUNTS =
            TEST_FUNCTIONS.register("asleep_keeper_counts_unopened", () -> WorkshopAsleepGameTests::keeperCountsAnUnopenedWorkshop);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ASLEEP_KEEPER_QUIET =
            TEST_FUNCTIONS.register("asleep_keeper_quiet_unchanged", () -> WorkshopAsleepGameTests::keeperWritesNothingWhenUnchanged);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ASLEEP_KEEPER_FULL =
            TEST_FUNCTIONS.register("asleep_keeper_keeps_full", () -> WorkshopAsleepGameTests::keeperKeepsFullListWhenAsleep);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ASLEEP_ORDER_CALM =
            TEST_FUNCTIONS.register("asleep_order_accepted_calm", () -> WorkshopAsleepGameTests::asleepOrderIsAcceptedAndCalm);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ASLEEP_BLOCK_REFUSED =
            TEST_FUNCTIONS.register("asleep_block_action_refused", () -> WorkshopAsleepGameTests::blockActionRefusedWhileUnloaded);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ASLEEP_MENU_OPEN =
            TEST_FUNCTIONS.register("asleep_menu_stays_open", () -> WorkshopAsleepGameTests::menuOfSleepingBoardStaysOpen);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ASLEEP_OPEN_SHOWS_NEW_ORDER =
            TEST_FUNCTIONS.register("asleep_open_board_shows_new_order", () -> WorkshopAsleepGameTests::asleepOpenBoardShowsNewOrder);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> JEI_DROP_SELECTS =
            TEST_FUNCTIONS.register("jei_drop_selects_made", () -> WorkshopAsleepGameTests::jeiDropSelectsOnlyMadeCraftables);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BUTTON_GATE =
            TEST_FUNCTIONS.register("button_gate", () -> WorkshopButtonGameTests::buttonShownOnlyWhileHeldAndDisabledOnlyOnARefusal);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_BROKEN_CLOSES =
            TEST_FUNCTIONS.register("board_broken_closes_screen", () -> WorkshopAsleepGameTests::brokenBoardClosesOpenScreen);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MISSING_MEMBERS_SLEEP =
            TEST_FUNCTIONS.register("missing_members_sleep", () -> WorkshopAsleepGameTests::missingMembersSleepOnlyWhenTheyMayBeUnloaded);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LOADED_NOT_TICKING_SLEEPS =
            TEST_FUNCTIONS.register("loaded_not_ticking_sleeps", () -> WorkshopAsleepGameTests::loadedButNotTickingIsAsleep);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SLEEP_EXPLAINS =
            TEST_FUNCTIONS.register("sleep_explains_only_part_causes", () -> WorkshopAsleepGameTests::sleepExplainsOnlyWhatAPartCanCause);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> UNCHANGED_COUNTS_CLEAN =
            TEST_FUNCTIONS.register("unchanged_counts_not_dirty", () -> WorkshopAsleepGameTests::unchangedCountsDoNotDirtyTheSave);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COPIED_ORDER_CLEAN =
            TEST_FUNCTIONS.register("copied_order_not_dirty", () -> WorkshopAsleepGameTests::copiedOrderDoesNotDirtyTheSave);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PORTABLE_CLICK_GAME_MODE =
            TEST_FUNCTIONS.register("portable_click_game_mode", () -> WorkshopPortableGameTests::clickBindsThroughGameMode);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PORTABLE_GROUND_PLAIN =
            TEST_FUNCTIONS.register("portable_ground_plain_use", () -> WorkshopPortableGameTests::groundClickPassesToPlainUse);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TO_PLAYER_NAMES_PLAYER =
            TEST_FUNCTIONS.register("to_player_names_player", () -> WorkshopToPlayerGameTests::toPlayerOrderNamesThePlayerAndNoContainer);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TO_PLAYER_FLAG_NEEDS_PLAYER =
            TEST_FUNCTIONS.register("to_player_flag_needs_player", () -> WorkshopToPlayerGameTests::toPlayerFlagNeedsAPlayerAndNoContainer);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TO_PLAYER_STOCK_FETCHED =
            TEST_FUNCTIONS.register("to_player_stock_fetched", () -> WorkshopToPlayerGameTests::stockIsFetchedNotCrafted);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TO_PLAYER_STOCK_TARGET =
            TEST_FUNCTIONS.register("to_player_stock_target_protected", () -> WorkshopToPlayerGameTests::stockTargetIsProtected);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TO_PLAYER_MIXED =
            TEST_FUNCTIONS.register("to_player_mixed_stock_craft", () -> WorkshopToPlayerGameTests::mixedStockAndCraftFinishes);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TO_PLAYER_SAVES =
            TEST_FUNCTIONS.register("to_player_saves_and_loads", () -> WorkshopToPlayerGameTests::toPlayerOrderSavesAndLoads);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TO_PLAYER_NOT_CRAFTED =
            TEST_FUNCTIONS.register("to_player_not_crafted_into_container", () -> WorkshopToPlayerGameTests::toPlayerOrderIsCraftedIntoTheRecord);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TO_PLAYER_WAITS_FOR_PICKUP =
            TEST_FUNCTIONS.register("to_player_record_waits_for_pickup", () -> WorkshopToPlayerGameTests::collectedRecordWaitsForPickup);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TO_PLAYER_JOIN_ONE_RECORD =
            TEST_FUNCTIONS.register("to_player_complete_orders_join", () -> WorkshopToPlayerGameTests::completeOrdersOfOnePlayerJoinOneRecord);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PICKUP_CHEST_TAKES =
            TEST_FUNCTIONS.register("pickup_chest_takes_record", () -> WorkshopPickupGameTests::pickupChestTakesWaitingRecord);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PICKUP_CHEST_FULL =
            TEST_FUNCTIONS.register("pickup_chest_full_then_room", () -> WorkshopPickupGameTests::pickupChestFullKeepsItemsThenRoom);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PICKUP_NO_CHEST_TAKE =
            TEST_FUNCTIONS.register("pickup_no_chest_take", () -> WorkshopPickupGameTests::noChestTakeGivesItems);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PICKUP_TAKE_FULL =
            TEST_FUNCTIONS.register("pickup_take_full_inventory", () -> WorkshopPickupGameTests::takeWithFullInventoryKeepsRecord);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PICKUP_OWNER_LINKED =
            TEST_FUNCTIONS.register("pickup_setting_owner_linked", () -> WorkshopPickupGameTests::pickupChestIsOwnerOnlyAndLinked);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PICKUP_CANCEL_STORAGE =
            TEST_FUNCTIONS.register("pickup_cancel_to_storage", () -> WorkshopPickupGameTests::cancelReturnsCollectedToStorage);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PICKUP_CANCEL_NO_ROOM =
            TEST_FUNCTIONS.register("pickup_cancel_no_room_waits", () -> WorkshopPickupGameTests::cancelKeepsWhatHasNoRoomAsWaiting);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PICKUP_BOARD_BROKEN =
            TEST_FUNCTIONS.register("pickup_board_broken_keeps", () -> WorkshopPickupGameTests::boardBrokenKeepsRecord);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STATE_COLLECTING =
            TEST_FUNCTIONS.register("state_to_player_collecting", () -> WorkshopPickupNoticeGameTests::orderToPlayerIsCollecting);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STATE_WAITING_PICKUP =
            TEST_FUNCTIONS.register("state_waiting_for_pickup", () -> WorkshopPickupNoticeGameTests::waitingForPickupIsItsOwnState);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NOTICE_ONCE =
            TEST_FUNCTIONS.register("pickup_notice_once", () -> WorkshopPickupNoticeGameTests::pickupNoticeIsSentOnce);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NOTICE_NONE =
            TEST_FUNCTIONS.register("pickup_notice_none_when_taken", () -> WorkshopPickupNoticeGameTests::pickupNoticeNotSentWhenChestTakesAll);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PROMISED_CHEST_TAKES_ALL =
            TEST_FUNCTIONS.register("promised_chest_takes_all", () -> WorkshopPickupNoticeGameTests::promisedRecordGoesToChestWhenCourierGivesUp);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PROMISED_CHEST_PARTLY_FULL =
            TEST_FUNCTIONS.register("promised_chest_partly_full", () -> WorkshopPickupNoticeGameTests::promisedRecordPartlyFitsChest);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PROMISED_NO_CHEST =
            TEST_FUNCTIONS.register("promised_no_chest", () -> WorkshopPickupNoticeGameTests::promisedRecordWaitsWithoutChest);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_SNAPSHOT_PICKUP_RECORDS =
            TEST_FUNCTIONS.register("board_snapshot_carries_pickup_and_records", () -> WorkshopRecordsOnBoardGameTests::snapshotCarriesPickupAndRecords);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_RECORDS_OWNER_AND_PLAYER =
            TEST_FUNCTIONS.register("board_records_for_player_and_owner", () -> WorkshopRecordsOnBoardGameTests::recordsShowOnlyToTheirPlayerAndTheOwner);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_PLACE_TO_PLAYER =
            TEST_FUNCTIONS.register("board_place_to_player_flag", () -> WorkshopRecordsOnBoardGameTests::placeToPlayerFlagMakesAnOrderToThePlayer);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEDGER_STOCK_ONLY =
            TEST_FUNCTIONS.register("ledger_stock_only", () -> WorkshopLedgerGameTests::stockOnlyDeliversWithoutCrafting);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEDGER_MIXED =
            TEST_FUNCTIONS.register("ledger_mixed_stock_then_craft", () -> WorkshopLedgerGameTests::mixedUsesStockThenCraftsOnce);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEDGER_TWO_PLAYERS =
            TEST_FUNCTIONS.register("ledger_two_players", () -> WorkshopLedgerGameTests::twoPlayersGetTheirOwnRecords);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEDGER_TWO_ORDERS =
            TEST_FUNCTIONS.register("ledger_two_orders_one_record", () -> WorkshopLedgerGameTests::twoOrdersOfOnePlayerShareOneRecord);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEDGER_CANCEL_CRAFTING =
            TEST_FUNCTIONS.register("ledger_cancel_crafting", () -> WorkshopLedgerGameTests::cancelWhileCraftingReturnsItems);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEDGER_CANCEL_WAITING =
            TEST_FUNCTIONS.register("ledger_cancel_waiting", () -> WorkshopLedgerGameTests::cancelWhileWaitingForIngredients);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEDGER_SAVE_LOAD =
            TEST_FUNCTIONS.register("ledger_save_load_record", () -> WorkshopLedgerGameTests::saveAndLoadWhileRecordWaits);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEDGER_BOARD_BREAK =
            TEST_FUNCTIONS.register("ledger_board_break_record", () -> WorkshopLedgerGameTests::boardBreakKeepsWaitingRecord);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEDGER_TWO_GOLEMS =
            TEST_FUNCTIONS.register("ledger_two_golems", () -> WorkshopLedgerGameTests::twoGolemsOneOrderConserve);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORPHAN_BREAK_COLLECTING =
            TEST_FUNCTIONS.register("orphan_break_collecting", () -> WorkshopOrphanGameTests::breakWhileCollectingTakenAtAnotherBoard);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORPHAN_BREAK_WAITING =
            TEST_FUNCTIONS.register("orphan_break_waiting", () -> WorkshopOrphanGameTests::breakWhileWaitingTakenAtAnotherBoard);

    // --- Courier ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_NEAR_HANDS_OVER =
            TEST_FUNCTIONS.register("courier_near_hands_over", () -> CourierGameTests::nearCourierHandsOver);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_WAITS_FOR_ROOM =
            TEST_FUNCTIONS.register("courier_waits_for_room", () -> CourierGameTests::courierWaitsForRoomThenHandsOver);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_NO_ROOM_PICKUP =
            TEST_FUNCTIONS.register("courier_no_room_pickup", () -> CourierGameTests::courierGivesUpWhenNoRoomThenPickup);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_OFFLINE_NOT_SENT =
            TEST_FUNCTIONS.register("courier_offline_not_sent", () -> CourierGameTests::offlinePlayersRecordIsNeverSent);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_LOGOUT =
            TEST_FUNCTIONS.register("courier_logout", () -> CourierGameTests::courierGivesUpWhenPlayerLogsOut);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_DIMENSION =
            TEST_FUNCTIONS.register("courier_dimension", () -> CourierGameTests::courierGivesUpWhenPlayerChangesDimension);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_WALKS_AWAY =
            TEST_FUNCTIONS.register("courier_walks_away", () -> CourierGameTests::courierStopsWhenPlayerWalksAway);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_GOLEM_KILLED =
            TEST_FUNCTIONS.register("courier_golem_killed", () -> CourierGameTests::courierGolemKilledLeavesRecordWaiting);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_JOB_TAKEN =
            TEST_FUNCTIONS.register("courier_job_taken", () -> CourierGameTests::courierJobTakenAwayLeavesRecordWaiting);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_DOUBLE_SHOWS_GOLEM =
            TEST_FUNCTIONS.register("courier_double_shows_the_golem", () -> CourierGameTests::courierDoubleShowsTheGolem);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_TWO_PLAYERS =
            TEST_FUNCTIONS.register("courier_two_players_each_get_their_order", () -> CourierGameTests::courierTwoPlayersEachGetTheirOrder);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_TWO_GOLEMS =
            TEST_FUNCTIONS.register("courier_two_golems_one_run_per_order", () -> CourierGameTests::courierTwoGolemsOneRunPerOrder);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_STYLUS_HIDDEN =
            TEST_FUNCTIONS.register("courier_stylus_passes_on_hidden_golem", () -> CourierGameTests::courierStylusPassesOnHiddenGolem);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_FAR_HANDS_OVER =
            TEST_FUNCTIONS.register("courier_far_hands_over", () -> CourierGameTests::courierFarDoubleHandsOver);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_FAR_UNTOUCHABLE =
            TEST_FUNCTIONS.register("courier_far_untouchable", () -> CourierGameTests::courierFarHiddenGolemIsUntouchable);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_FAR_NEVER_SAVED =
            TEST_FUNCTIONS.register("courier_far_never_saved", () -> CourierGameTests::courierFarDoubleIsNeverSaved);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_FAR_LOGOUT =
            TEST_FUNCTIONS.register("courier_far_logout", () -> CourierGameTests::courierFarLogoutRestoresGolem);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_FAR_NO_ROOM =
            TEST_FUNCTIONS.register("courier_far_no_room", () -> CourierGameTests::courierFarNoRoomGivesUpAfterTenSeconds);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_FAR_RETRY_WITHIN_LIFE =
            TEST_FUNCTIONS.register("courier_far_retry_within_life", () -> CourierGameTests::courierFarRetryWithinLifeHandsOver);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_FAR_DOUBLE_STAYS =
            TEST_FUNCTIONS.register("courier_far_double_stays", () -> CourierGameTests::courierFarDoubleStaysAfterHandOver);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_DOUBLE_READS_LIKE_GOLEM =
            TEST_FUNCTIONS.register("courier_double_reads_like_golem", () -> CourierGameTests::courierDoubleReadsLikeTheGolem);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_DOUBLE_KEEPS_NAME =
            TEST_FUNCTIONS.register("courier_double_keeps_name", () -> CourierGameTests::courierDoubleKeepsTheGolemsName);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_NEAR_NO_PATH =
            TEST_FUNCTIONS.register("courier_near_without_path_uses_double", () -> CourierGameTests::courierNearWithoutPathUsesDouble);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_STUCK_WALK =
            TEST_FUNCTIONS.register("courier_stuck_walk_switches_to_double", () -> CourierGameTests::courierStuckWalkSwitchesToDouble);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_FAR_STEP =
            TEST_FUNCTIONS.register("courier_far_on_a_step_gets_a_double", () -> CourierGameTests::courierFarOnAStepGetsADouble);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_SAFE_SPOT_HARMFUL =
            TEST_FUNCTIONS.register("courier_safe_spot_avoids_harmful_ground", () -> CourierGameTests::courierSafeSpotAvoidsHarmfulGround);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_SAFE_SPOT_SIDE =
            TEST_FUNCTIONS.register("courier_safe_spot_at_the_side_of_view", () -> CourierGameTests::courierSafeSpotIsAtTheSideOfView);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_NO_SPOT_GRACE =
            TEST_FUNCTIONS.register("courier_no_spot_keeps_record_ten_seconds", () -> CourierGameTests::courierNoSpotKeepsRecordTenSeconds);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_MOVING =
            TEST_FUNCTIONS.register("courier_moving_player_gets_no_double", () -> CourierGameTests::courierMovingPlayerGetsNoDouble);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_THREE_RELEASES =
            TEST_FUNCTIONS.register("courier_three_releases_give_up", () -> CourierGameTests::courierThreeReleasesGiveUp);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_JOINED_FRESH_TRY =
            TEST_FUNCTIONS.register("courier_joined_order_gets_a_fresh_try", () -> CourierGameTests::courierJoinedOrderGetsAFreshTry);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_COST =
            TEST_FUNCTIONS.register("courier_cost_stays_small", () -> CourierGameTests::courierCostStaysSmall);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_FAR_NO_SAFE_SPOT =
            TEST_FUNCTIONS.register("courier_far_no_safe_spot", () -> CourierGameTests::courierFarNoSafeSpotHasNoCourier);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_ASLEEP =
            TEST_FUNCTIONS.register("courier_asleep", () -> CourierGameTests::courierWaitsWhileWorkshopAsleep);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_CONFIG_OFF =
            TEST_FUNCTIONS.register("courier_config_off", () -> CourierGameTests::courierConfigOffKeepsRecordForPickup);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_FAR_DEATH =
            TEST_FUNCTIONS.register("courier_far_death", () -> CourierGameTests::courierFarDeathGivesUp);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COURIER_SAVE_LOAD =
            TEST_FUNCTIONS.register("courier_save_load", () -> CourierGameTests::courierSaveAndLoadOnTheWay);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORPHAN_SPECTATOR =
            TEST_FUNCTIONS.register("orphan_spectator_take", () -> WorkshopOrphanGameTests::spectatorTakeIsRefusedAsSpectator);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEDGER_CREATIVE =
            TEST_FUNCTIONS.register("ledger_creative_take", () -> WorkshopLedgerMoreGameTests::creativePlayerTakesRecord);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEDGER_STOCK_TARGET =
            TEST_FUNCTIONS.register("ledger_stock_target_untouched", () -> WorkshopLedgerMoreGameTests::keepInStockTargetIsUntouchedByOrderToPlayer);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEDGER_CANCEL_COLLECTING =
            TEST_FUNCTIONS.register("ledger_cancel_collecting", () -> WorkshopLedgerMoreGameTests::cancelWhileCollectingLeavesNoRecord);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEDGER_DEATH_RESULTS =
            TEST_FUNCTIONS.register("ledger_death_with_results", () -> WorkshopLedgerMoreGameTests::deathWithResultsKeepsItems);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEDGER_DEATH_INGREDIENTS =
            TEST_FUNCTIONS.register("ledger_death_with_ingredients", () -> WorkshopLedgerMoreGameTests::deathWithIngredientsKeepsItems);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEDGER_PICKUP_RESULTS =
            TEST_FUNCTIONS.register("ledger_pickup_with_results", () -> WorkshopLedgerMoreGameTests::pickUpWithResultsKeepsItems);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEDGER_FURNACE_GLASS =
            TEST_FUNCTIONS.register("ledger_furnace_glass_to_player", () -> WorkshopLedgerMoreGameTests::furnaceGlassToPlayerConserves);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RECORD_DEPOSIT_ONE_PER_PLAYER =
            TEST_FUNCTIONS.register("record_deposit_one_per_player", () -> WorkshopRecordGameTests::depositKeepsOneRecordPerOrder);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RECORD_HAND_OVER_PART =
            TEST_FUNCTIONS.register("record_hand_over_part", () -> WorkshopRecordGameTests::handOverGivesWhatFitsAndKeepsTheRest);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RECORD_HAND_OVER_ALL =
            TEST_FUNCTIONS.register("record_hand_over_all", () -> WorkshopRecordGameTests::handOverGivesAllAndRemovesTheRecord);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RECORD_STRANGER =
            TEST_FUNCTIONS.register("record_stranger_refused", () -> WorkshopRecordGameTests::strangerCannotTakeTheRecord);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RECORD_OWNER_TAKES =
            TEST_FUNCTIONS.register("record_owner_takes", () -> WorkshopRecordGameTests::workshopOwnerMayTakeAnothersRecord);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RECORD_CREATIVE =
            TEST_FUNCTIONS.register("record_creative_never_loses", () -> WorkshopRecordGameTests::creativeHandOverNeverLoses);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RECORD_CREATIVE_EMPTY_OFFHAND =
            TEST_FUNCTIONS.register("record_creative_empty_offhand_never_loses", () -> WorkshopRecordGameTests::creativeHandOverWithEmptyOffhandNeverLoses);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RECORD_SPECTATOR =
            TEST_FUNCTIONS.register("record_spectator_unavailable", () -> WorkshopRecordGameTests::spectatorIsUnavailable);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RECORD_STACKS_BOUNDED =
            TEST_FUNCTIONS.register("record_stacks_bounded", () -> WorkshopRecordGameTests::recordStacksAreBounded);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RECORD_SERVER_BOUNDED =
            TEST_FUNCTIONS.register("record_server_bounded", () -> WorkshopRecordGameTests::recordsAreBoundedPerServer);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RECORD_SAVES =
            TEST_FUNCTIONS.register("record_saves_and_loads", () -> WorkshopRecordGameTests::recordSavesAndLoads);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ASLEEP_CARRIED_OUT =
            TEST_FUNCTIONS.register("asleep_order_carried_out", () -> WorkshopAsleepGameTests::asleepOrderIsCarriedOutOnLoad);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WAKE_NO_DELIVERY =
            TEST_FUNCTIONS.register("wake_no_delivery_place", () -> WorkshopWakeGameTests::wakeWithNoDeliveryPlace);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WAKE_BOTH_DELIVERY =
            TEST_FUNCTIONS.register("wake_both_delivery_place", () -> WorkshopWakeGameTests::wakeWithBothDeliveryPlace);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WAKE_SORTED_DELIVERY =
            TEST_FUNCTIONS.register("wake_sorted_delivery_place", () -> WorkshopWakeGameTests::wakeWithSortedDeliveryPlace);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WAKE_DEPOSIT_DELIVERY =
            TEST_FUNCTIONS.register("wake_deposit_delivery_place", () -> WorkshopWakeGameTests::wakeWithDepositDeliveryPlace);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AWAKE_BOTH_DELIVERY =
            TEST_FUNCTIONS.register("awake_both_delivery_place", () -> WorkshopWakeGameTests::awakeBothDeliveryPlace);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TAKE_ASLEEP_CARRIED =
            TEST_FUNCTIONS.register("take_asleep_from_carried_board", () -> WorkshopWakeGameTests::takeWhileAsleepFromCarriedBoard);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REMOTE_FAR_PLACES =
            TEST_FUNCTIONS.register("remote_far_places_order", () -> WorkshopRemoteGameTests::carriedFarPlacesOrder);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REMOTE_STRANGER_NOT_OWNER =
            TEST_FUNCTIONS.register("remote_stranger_orders_not_owns", () -> WorkshopRemoteGameTests::strangerWithItemOrdersButNotOwns);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REMOTE_DROPPED_REFUSES =
            TEST_FUNCTIONS.register("remote_dropped_refuses", () -> WorkshopRemoteGameTests::droppedItemRefusesActions);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REMOTE_REBOUND_REFUSES =
            TEST_FUNCTIONS.register("remote_rebound_refuses", () -> WorkshopRemoteGameTests::reboundItemRefusesOldAccess);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REMOTE_OTHER_DIMENSION_REFUSES =
            TEST_FUNCTIONS.register("remote_other_dimension_refuses", () -> WorkshopRemoteGameTests::otherDimensionRefusesActions);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REMOTE_FORGED_REFUSED =
            TEST_FUNCTIONS.register("remote_forged_order_refused", () -> WorkshopRemoteGameTests::forgedOrderIdRefused);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REMOTE_PREVIEW_REACHES =
            TEST_FUNCTIONS.register("remote_preview_reaches_carried", () -> WorkshopRemoteGameTests::previewReachesCarriedBoard);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PORTABLE_CLICK_BINDS =
            TEST_FUNCTIONS.register("portable_click_binds", () -> WorkshopPortableGameTests::clickBindsToBoard);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PORTABLE_OPENS_IN_AIR =
            TEST_FUNCTIONS.register("portable_opens_in_air", () -> WorkshopPortableGameTests::useInAirOpensBoundBoard);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PORTABLE_UNBOUND_OPENS_NOTHING =
            TEST_FUNCTIONS.register("portable_unbound_opens_nothing", () -> WorkshopPortableGameTests::unboundUseOpensNothing);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PORTABLE_DROP_CLOSES =
            TEST_FUNCTIONS.register("portable_drop_closes", () -> WorkshopPortableGameTests::screenClosesWhenItemIsDropped);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PORTABLE_GONE_BOARD_CLEARS =
            TEST_FUNCTIONS.register("portable_gone_board_clears", () -> WorkshopPortableGameTests::goneBoardClearsBinding);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PORTABLE_OTHER_DIMENSION_KEEPS =
            TEST_FUNCTIONS.register("portable_other_dimension_keeps", () -> WorkshopPortableGameTests::otherDimensionKeepsBinding);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PORTABLE_REPLACED_WORKSHOP_CLEARS =
            TEST_FUNCTIONS.register("portable_replaced_workshop_clears", () -> WorkshopPortableGameTests::replacedWorkshopClearsBinding);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MENU_VIEWER =
            TEST_FUNCTIONS.register("menu_counts_while_open", () -> WorkshopMenuGameTests::menuCountsTheWorkshopWhileOpen);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MENU_REACH =
            TEST_FUNCTIONS.register("menu_ends_out_of_reach", () -> WorkshopMenuGameTests::menuEndsOutOfReach);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MENU_SNAPSHOT =
            TEST_FUNCTIONS.register("menu_snapshot_bounded_round_trip", () -> WorkshopMenuGameTests::snapshotIsBoundedAndSurvivesTheNetwork);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MENU_UNCHANGED_SENT_ONCE =
            TEST_FUNCTIONS.register("menu_unchanged_board_sent_once", () -> WorkshopMenuGameTests::unchangedBoardIsSentOnce);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MENU_NEW_AND_CANCELLED_SHOW_AT_ONCE =
            TEST_FUNCTIONS.register("menu_new_and_cancelled_show_at_once", () -> WorkshopMenuGameTests::newAndCancelledOrdersShowAtOnce);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MENU_ROWS_MARK_TO_PLAYER =
            TEST_FUNCTIONS.register("menu_rows_mark_to_player", () -> WorkshopMenuGameTests::rowsMarkOrdersToPlayer);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MENU_CACHED_SHOWS_NEW_ORDER =
            TEST_FUNCTIONS.register("menu_cached_shows_new_order", () -> WorkshopMenuGameTests::cachedSnapshotShowsNewOrderWithinInterval);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MENU_FINISHED_ORDER_NOT_LISTED =
            TEST_FUNCTIONS.register("menu_finished_order_is_not_listed", () -> WorkshopMenuGameTests::finishedOrderIsNotListed);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MENU_MOVE_TO_TOP_REORDERS_THE_LIST =
            TEST_FUNCTIONS.register("menu_move_to_top_reorders_the_list", () -> WorkshopMenuGameTests::moveToTopReordersTheList);



    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELECTION_NEEDS_A_HAND =
            TEST_FUNCTIONS.register("selection_shows_only_for_a_stylus_in_a_hand", () -> WorkshopMenuGameTests::selectionShowsOnlyForAStylusInAHand);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_LAYOUT_CONTENT =
            TEST_FUNCTIONS.register("board_layout_content", () -> WorkshopBoardLayoutGameTests::pageBoxesLieInsideTheContent);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_LAYOUT_OVERLAP =
            TEST_FUNCTIONS.register("board_layout_overlap", () -> WorkshopBoardLayoutGameTests::gridSearchAndQueueDoNotOverlap);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_LAYOUT_CELLS =
            TEST_FUNCTIONS.register("board_layout_cells", () -> WorkshopBoardLayoutGameTests::gridCellsFitTheGrid);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_LAYOUT_SCROLL =
            TEST_FUNCTIONS.register("board_layout_scroll", () -> WorkshopBoardLayoutGameTests::scrollsStayInTheirRange);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_LAYOUT_GRID_ROWS =
            TEST_FUNCTIONS.register("board_layout_grid_rows", () -> WorkshopBoardLayoutGameTests::gridScrollsByWholeRows);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_LAYOUT_ROW_CONTENTS =
            TEST_FUNCTIONS.register("board_layout_row_contents", () -> WorkshopBoardLayoutGameTests::rowContentsFitTheirRows);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_LAYOUT_SCROLL_BARS =
            TEST_FUNCTIONS.register("board_layout_scroll_bars", () -> WorkshopBoardLayoutGameTests::scrollBarsLieBesideTheirViews);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_LAYOUT_STATUS =
            TEST_FUNCTIONS.register("board_layout_status", () -> WorkshopBoardLayoutGameTests::statusLineLiesBelowTheViews);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_LAYOUT_PREVIEW =
            TEST_FUNCTIONS.register("board_layout_preview", () -> WorkshopBoardLayoutGameTests::previewLiesBetweenGridAndStatus);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_LAYOUT_PREVIEW_REQUESTS =
            TEST_FUNCTIONS.register("board_layout_preview_requests", () -> WorkshopBoardLayoutGameTests::previewRequestsAskAfterDebounceAndAgainAfterEmpty);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_LAYOUT_ACCEPTANCE_OLDER_IDENTICAL =
            TEST_FUNCTIONS.register("board_layout_acceptance_older_identical", () -> WorkshopBoardLayoutGameTests::olderIdenticalOrderIsNotAcceptance);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_LAYOUT_ACCEPTANCE_NEW =
            TEST_FUNCTIONS.register("board_layout_acceptance_new", () -> WorkshopBoardLayoutGameTests::newOrderIsAcceptance);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_LAYOUT_QUEUE_SCROLL_NO_RECORDS =
            TEST_FUNCTIONS.register("board_layout_queue_scroll_no_records", () -> WorkshopBoardLayoutGameTests::queueScrollShowsRowsWithoutRecords);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_LAYOUT_QUEUE_SCROLL_WITH_RECORDS =
            TEST_FUNCTIONS.register("board_layout_queue_scroll_with_records", () -> WorkshopBoardLayoutGameTests::queueScrollShowsRowsWithRecords);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_LAYOUT_PAGE_STATES =
            TEST_FUNCTIONS.register("board_layout_page_states", () -> WorkshopBoardLayoutGameTests::pageStatesDoNotOverlap);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_LAYOUT_CHOICE_SWITCH =
            TEST_FUNCTIONS.register("board_layout_choice_switch", () -> WorkshopBoardLayoutGameTests::choiceSwitchZonesAndClicks);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_LAYOUT_INGREDIENT_OVERFLOW =
            TEST_FUNCTIONS.register("board_layout_ingredient_overflow", () -> WorkshopBoardLayoutGameTests::ingredientOverflowCounts);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_PICK_SERVER_CHECKS =
            TEST_FUNCTIONS.register("board_pick_server_checks", () -> WorkshopPlacePickGameTests::serverChecksAndOrdinaryReach);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_PICK_AIMING =
            TEST_FUNCTIONS.register("board_pick_aiming", () -> WorkshopPlacePickGameTests::pureAimingFunction);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_PICK_MARKER_ROW =
            TEST_FUNCTIONS.register("board_pick_marker_row", () -> WorkshopPlacePickGameTests::markerRowLayout);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_PICK_HIGHLIGHTS =
            TEST_FUNCTIONS.register("board_pick_highlights", () -> WorkshopPlacePickGameTests::highlightsCarryPlaces);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_PICK_CODECS =
            TEST_FUNCTIONS.register("board_pick_codecs", () -> WorkshopPlacePickGameTests::codecRoundTrips);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_PICK_FEEDBACK =
            TEST_FUNCTIONS.register("board_pick_feedback", () -> WorkshopPlacePickGameTests::pickFeedbackDecisions);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_PICK_DOUBLE_CHEST =
            TEST_FUNCTIONS.register("board_pick_double_chest", () -> WorkshopPlacePickGameTests::doubleChestSameContainer);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_PICK_DOUBLE_CHEST_BOX =
            TEST_FUNCTIONS.register("board_pick_double_chest_box", () -> WorkshopPlacePickGameTests::doubleChestContainerBox);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_PICK_FAR_UNLOADED_BOARD =
            TEST_FUNCTIONS.register("board_pick_far_unloaded_board", () -> WorkshopPlacePickGameTests::farUnloadedBoardStaysUnloaded);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_PICK_FRESH_TIME =
            TEST_FUNCTIONS.register("board_pick_fresh_time", () -> WorkshopPlacePickGameTests::requestFreshnessChecks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_PICK_CLEAR_SNAPSHOT =
            TEST_FUNCTIONS.register("board_pick_clear_snapshot", () -> WorkshopPlacePickGameTests::clearByWorldPickUpdatesSnapshot);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_PICK_APPLY_ACCEPTED =
            TEST_FUNCTIONS.register("board_pick_apply_accepted", () -> WorkshopPlacePickGameTests::applyAcceptedPlaceUpdatesSnapshot);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_INSET_CONTRAST =
            TEST_FUNCTIONS.register("board_inset_contrast", () -> WorkshopBoardLayoutGameTests::insetTextContrastMeetsMinimum);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_PREVIEW_PLAN =
            TEST_FUNCTIONS.register("production_preview_plan", () -> ProductionPreviewGameTests::previewShowsThePlanAndReservesNothing);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_PREVIEW_MISSING =
            TEST_FUNCTIONS.register("production_preview_missing", () -> ProductionPreviewGameTests::previewMarksWhatIsMissing);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_PREVIEW_HINT =
            TEST_FUNCTIONS.register("production_preview_hint", () -> ProductionPreviewGameTests::previewWithoutPartsOnlyHints);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_PREVIEW_ONE_STEP =
            TEST_FUNCTIONS.register("production_preview_one_step", () -> ProductionPreviewGameTests::previewIsEmptyWhenOneStepCovers);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_PREVIEW_BLOCKERS =
            TEST_FUNCTIONS.register("production_preview_blockers", () -> ProductionPreviewGameTests::previewNamesWhyItCannotStart);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_START_DEPTH =
            TEST_FUNCTIONS.register("production_start_depth", () -> ProductionStartGameTests::depthFollowsDesksAndResearch);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_START_ON_BY_DEFAULT =
            TEST_FUNCTIONS.register("production_start_on_by_default", () -> ProductionStartGameTests::isOnByDefault);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_START_SWITCH_OFF =
            TEST_FUNCTIONS.register("production_start_switch_off_returns", () -> ProductionStartGameTests::switchingOffReturnsTheItems);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_START_SAYS_WHY =
            TEST_FUNCTIONS.register("production_start_refused_says_why", () -> ProductionStartGameTests::refusedOrdersSayWhy);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_START_NEEDS_MAT =
            TEST_FUNCTIONS.register("production_start_order_needs_mat", () -> ProductionStartGameTests::orderWithoutAMatSaysSo);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_START_NEEDS_ARCHIVE =
            TEST_FUNCTIONS.register("production_start_broken_archive_says_so", () -> ProductionStartGameTests::brokenArchiveIsNamedUntilANewOneIsLinked);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_START_LOST_ARCHIVE =
            TEST_FUNCTIONS.register("production_start_lost_archive_keeps_missing", () -> ProductionStartGameTests::lostArchiveDoesNotHideWhatElseIsMissing);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_PREVIEW_ALL_CELLS =
            TEST_FUNCTIONS.register("production_preview_all_cells", () -> ProductionPreviewGameTests::previewCountsWhatAllCellsLack);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_PREVIEW_IN_DEPOSIT =
            TEST_FUNCTIONS.register("production_preview_in_deposit", () -> ProductionPreviewGameTests::previewCountsMissingInDepositChest);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOLEM_TRANSLATION_KEYS_PRESENT =
            TEST_FUNCTIONS.register("golem_translation_keys_present", () -> BoardFontGameTests::golemTranslationKeysPresent);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_FONT_LABELS =
            TEST_FUNCTIONS.register("board_font_labels", () -> BoardFontGameTests::boardLabelsFitTheirBoxesInEnglish);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STATE_SHELF_CACHE =
            TEST_FUNCTIONS.register("state_shelf_cache_decision", () -> WorkshopStateGameTests::shelfCacheAnswersOnlyForTheShelvesItWasResolvedWith);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELECTION_ONLY_HOLDERS =
            TEST_FUNCTIONS.register("selection_only_holders", () -> WorkshopSelectionGameTests::onlyHoldersGetTheSelection);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELECTION_BOARD_WITHOUT_WORKSHOP =
            TEST_FUNCTIONS.register("selection_board_without_workshop", () -> WorkshopSelectionGameTests::boardWithoutWorkshopSelectsNothing);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELECTION_HIGHLIGHT_CONTENTS =
            TEST_FUNCTIONS.register("selection_highlight_contents", () -> WorkshopSelectionGameTests::highlightCarriesBoardAndParts);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELECTION_SHOWN_WHEN_STYLUS_COMES_INTO_HAND =
            TEST_FUNCTIONS.register("selection_shown_when_stylus_comes_into_hand", () -> WorkshopSelectionGameTests::selectionShownWhenStylusComesIntoHand);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELECTION_FOLLOWS_THE_STYLUS_IN_HAND =
            TEST_FUNCTIONS.register("selection_follows_the_stylus_in_hand", () -> WorkshopSelectionGameTests::selectionFollowsTheStylusInHand);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELECTION_SENT_AGAIN_AFTER_RELOG =
            TEST_FUNCTIONS.register("selection_sent_again_after_relog", () -> WorkshopSelectionGameTests::selectionIsSentAgainAfterRelog);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELECTION_CLEARS_WHEN_WORKSHOP_IS_GONE =
            TEST_FUNCTIONS.register("selection_clears_when_workshop_is_gone", () -> WorkshopSelectionGameTests::selectionClearsWhenWorkshopIsGone);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELECTION_HIGHLIGHT_ONLY_IN_BOARD_DIMENSION =
            TEST_FUNCTIONS.register("selection_highlight_only_in_board_dimension", () -> WorkshopSelectionGameTests::highlightShowsOnlyInTheBoardsDimension);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELECTION_BOARD_HINTS_MATCH_CLICK =
            TEST_FUNCTIONS.register("selection_board_hints_match_click", () -> WorkshopSelectionGameTests::boardHintsMatchTheClick);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELECTION_GOLEM_SHOWS_WORKSHOP =
            TEST_FUNCTIONS.register("selection_golem_shows_its_workshop", () -> WorkshopSelectionGameTests::golemSelectionShowsItsWorkshop);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELECTION_NON_OWNER_DENIED =
            TEST_FUNCTIONS.register("selection_non_owner_denied", () -> WorkshopSelectionGameTests::nonOwnerCannotSelectOrSeeWorkshop);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELECTION_GOLEM_OVERRIDES_STALE_BOARD =
            TEST_FUNCTIONS.register("selection_golem_overrides_stale_board", () -> WorkshopSelectionGameTests::golemSelectionOverridesStaleWorkshop);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELECTION_CHANGES_UPDATE_HIGHLIGHT =
            TEST_FUNCTIONS.register("selection_changes_update_highlight", () -> WorkshopSelectionGameTests::workshopChangesUpdateHighlightData);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIDE_SNEAK_CYCLES =
            TEST_FUNCTIONS.register("side_sneak_cycles_and_keeps_link", () -> WorkshopSideGameTests::sneakCyclesTheClickedFaceAndKeepsTheLink);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIDE_PLAIN_UNLINKS =
            TEST_FUNCTIONS.register("side_plain_click_unlinks_sneak_links", () -> WorkshopSideGameTests::plainClickStillUnlinksAndSneakLinks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIDE_GOLEM_SNEAK =
            TEST_FUNCTIONS.register("side_golem_sneak_cycles_and_plain_unlinks", () -> WorkshopSideGameTests::golemSelectedSneakCyclesAndPlainClickUnlinks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIDE_TARGETED_CLICK =
            TEST_FUNCTIONS.register("side_targeted_click_is_workshop_click", () -> WorkshopSideGameTests::targetedClickOnMachineIsTheWorkshopsClick);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIDE_NON_OWNER =
            TEST_FUNCTIONS.register("side_non_owner_sneak_changes_nothing", () -> WorkshopSideGameTests::nonOwnerSneakChangesNothing);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIDE_BOARD_SENT =
            TEST_FUNCTIONS.register("side_board_set_is_sent_to_holders", () -> WorkshopSideGameTests::boardSetSideIsSentToTheHolders);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIDE_CLIENT_LOOKUP =
            TEST_FUNCTIONS.register("side_client_looks_up_roles", () -> WorkshopSideGameTests::clientLooksUpFaceRoles);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_MACHINE_ROW =
            TEST_FUNCTIONS.register("board_machine_row_carries_block_and_sides", () -> BoardMachinesGameTests::machineRowCarriesBlockAndSides);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIDE_HINT_FONT =
            TEST_FUNCTIONS.register("side_hint_wraps_in_english", () -> SideHintFontGameTests::machineSideHintWrapsInEnglish);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIDE_TOGGLE_HINT_FONT =
            TEST_FUNCTIONS.register("side_toggle_hint_wraps_in_english", () -> SideHintFontGameTests::machineToggleHintWrapsInEnglish);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_CLEAR_WITHOUT_BATCH =
            TEST_FUNCTIONS.register("board_clear_without_batch_changes_nothing", () -> BoardMachinesGameTests::clearWithoutBatchChangesNothing);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_LINK_BOARD_CONNECTS_AND_DISCONNECTS =
            TEST_FUNCTIONS.register("workshop_link_board_connects_and_disconnects", () -> WorkshopLinkGameTests::boardConnectsAndDisconnectsAGolem);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_LINK_TWO_BOARDS_NEVER_MERGE =
            TEST_FUNCTIONS.register("workshop_link_two_boards_never_merge", () -> WorkshopLinkGameTests::twoBoardsNeverMerge);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_LINK_GROUP_WITHOUT_BOARD_JOINS =
            TEST_FUNCTIONS.register("workshop_link_group_without_board_joins", () -> WorkshopLinkGameTests::groupWithoutBoardJoinsTheBoard);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_LINK_PARTS_RANGE_AND_DIMENSION =
            TEST_FUNCTIONS.register("workshop_link_parts_range_and_dimension", () -> WorkshopLinkGameTests::partsLinkWithinRangeAndDimension);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_MACHINE_MARKS_FURNACE_REFUSES_CHEST =
            TEST_FUNCTIONS.register("workshop_machine_marks_furnace_refuses_chest", () -> WorkshopMachineGameTests::furnaceMarksAsMachineAndChestIsRefused);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_MACHINE_NO_STORAGE_CONTAINER =
            TEST_FUNCTIONS.register("workshop_machine_no_storage_container", () -> WorkshopMachineGameTests::markedMachineIsNoStorageContainer);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_MACHINE_UNMARKED_FURNACE_ORDINARY =
            TEST_FUNCTIONS.register("workshop_machine_unmarked_furnace_ordinary", () -> WorkshopMachineGameTests::unmarkedFurnaceStaysAnOrdinaryContainer);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_MACHINE_MARKING_REMOVES_CONTAINER_LINK =
            TEST_FUNCTIONS.register("workshop_machine_marking_removes_container_link", () -> WorkshopMachineGameTests::markingRemovesTheContainerLink);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_PART_OLD_LOADS_AS_SHELF =
            TEST_FUNCTIONS.register("workshop_part_old_loads_as_shelf", () -> WorkshopMachineGameTests::oldWorkshopPartLoadsAsShelf);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_RECIPE_ROUND_TRIPS =
            TEST_FUNCTIONS.register("machine_recipe_round_trips", () -> MachineRecipeGameTests::machineRecipeRoundTrips);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_RECIPE_REJECTS_BROKEN_FORMS =
            TEST_FUNCTIONS.register("machine_recipe_rejects_broken_forms", () -> MachineRecipeGameTests::machineRecipeRejectsBrokenForms);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_RECIPE_ONLY_MACHINE_BLOCKS =
            TEST_FUNCTIONS.register("machine_recipe_only_machine_blocks", () -> MachineRecipeGameTests::onlyAMachineBlockIsAMachine);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_TABLET_CARRIES_FORM =
            TEST_FUNCTIONS.register("machine_tablet_carries_form", () -> MachineRecipeGameTests::tabletCarriesTheMachineForm);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_SHELF_HOLDS_TABLET =
            TEST_FUNCTIONS.register("machine_shelf_holds_tablet", () -> MachineRecipeGameTests::shelfHoldsMachineTablet);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_RECIPE_EXTREMES =
            TEST_FUNCTIONS.register("machine_recipe_extremes", () -> MachineRecipeGameTests::extremesEncodeAndLoad);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_RECIPE_NETWORK_VALUES =
            TEST_FUNCTIONS.register("machine_recipe_network_values", () -> MachineRecipeGameTests::networkValuesAreRefusedWhenUsed);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_TABLET_FORM_BUILT =
            TEST_FUNCTIONS.register("machine_tablet_form_built", () -> MachineTabletGameTests::machineFormIsBuiltFromEdits);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_TABLET_BAD_VALUES =
            TEST_FUNCTIONS.register("machine_tablet_bad_values", () -> MachineTabletGameTests::badMachineValuesAreRefused);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_TABLET_NEEDS_STYLUS =
            TEST_FUNCTIONS.register("machine_tablet_needs_stylus", () -> MachineTabletGameTests::machineEditNeedsStylus);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_TABLET_DRAFT_KEPT =
            TEST_FUNCTIONS.register("machine_tablet_draft_kept", () -> MachineTabletGameTests::draftWithoutInputsIsKept);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_TABLET_VANILLA_FILL =
            TEST_FUNCTIONS.register("machine_tablet_vanilla_fill", () -> MachineTabletGameTests::vanillaOutputFillsOnlyWhenEmpty);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_TABLET_TIE_DROPS =
            TEST_FUNCTIONS.register("machine_tablet_tie_drops", () -> MachineTabletGameTests::changingTheMachineDropsTheTie);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_TABLET_ONE_FORM =
            TEST_FUNCTIONS.register("machine_tablet_one_form", () -> MachineTabletGameTests::aTabletHoldsOneForm);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_TABLET_CLEAR =
            TEST_FUNCTIONS.register("machine_tablet_clear", () -> MachineTabletGameTests::clearingTheMachineFormBlanksTheTablet);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_TABLET_REFUSED_CURRENT =
            TEST_FUNCTIONS.register("machine_tablet_refused_current", () -> MachineTabletGameTests::editsReturnTheCurrentFormWhenRefused);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_TABLET_PROBLEM_WORDS =
            TEST_FUNCTIONS.register("machine_tablet_problem_words", () -> MachineTabletGameTests::everyProblemHasItsWords);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_TABLET_BLOCK_ITEM =
            TEST_FUNCTIONS.register("machine_tablet_block_item", () -> MachineTabletGameTests::blockItemNamesItsBlock);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_TABLET_SHORTCUT_WRITES =
            TEST_FUNCTIONS.register("machine_tablet_shortcut_writes", () -> MachineTabletGameTests::tabletShortcutWritesTheMachine);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_TABLET_SHORTCUT_SPARES =
            TEST_FUNCTIONS.register("machine_tablet_shortcut_spares", () -> MachineTabletGameTests::tabletShortcutSparesWhatIsNotAMachine);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_TABLET_USE_RULE =
            TEST_FUNCTIONS.register("machine_tablet_use_rule", () -> MachineTabletGameTests::tabletUseTakesABlockOnlyForAMachineWithAStylus);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RECIPE_TABLET_TRANSFER_GRID =
            TEST_FUNCTIONS.register("recipe_tablet_transfer_grid", () -> RecipeTabletTransferGameTests::transferGridPlacesEachShownSlotInItsCell);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RECIPE_TABLET_TRANSFER_MACHINE_REQUIRES =
            TEST_FUNCTIONS.register("recipe_tablet_transfer_machine_requires", () -> RecipeTabletTransferGameTests::transferMachineNeedsAnInputAndAnOutput);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RECIPE_TABLET_TRANSFER_MACHINE_WRITES =
            TEST_FUNCTIONS.register("recipe_tablet_transfer_machine_writes", () -> RecipeTabletTransferGameTests::transferMachineIsWrittenAsTheScreenSendsIt);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RECIPE_TABLET_TRANSFER_CRAFTING =
            TEST_FUNCTIONS.register("recipe_tablet_transfer_crafting", () -> RecipeTabletTransferGameTests::transferCraftingSetsEveryCell);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_TABLET_LAYOUT =
            TEST_FUNCTIONS.register("machine_tablet_layout", () -> RecipeTabletMachineLayoutGameTests::machineFormFitsItsBoxes);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_TABLET_LABELS =
            TEST_FUNCTIONS.register("machine_tablet_labels", () -> RecipeTabletMachineLayoutGameTests::machineLabelsFitTheirBoxesInEnglish);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BATCH_EXTREMES =
            TEST_FUNCTIONS.register("batch_extremes", () -> WorkshopBatchGameTests::batchExtremesSaveAndClamp);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MARK_NOTHING_SELECTED =
            TEST_FUNCTIONS.register("mark_nothing_selected", () -> WorkshopMarkingGameTests::nothingSelectedLeavesAnUnmarkedFurnaceUsable);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MARK_LINKED_IS_CLICK =
            TEST_FUNCTIONS.register("mark_linked_is_click", () -> WorkshopMarkingGameTests::linkedMachineIsTheStylusClick);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MARK_BOARD_UNNAMED =
            TEST_FUNCTIONS.register("mark_board_unnamed", () -> WorkshopMarkingGameTests::boardMarksAnUnnamedBlockButGolemDoesNot);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MARK_DENIED_NEVER =
            TEST_FUNCTIONS.register("mark_denied_never", () -> WorkshopMarkingGameTests::deniedBlocksAreNeverMarked);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MARK_TROUGH_ALLOWED =
            TEST_FUNCTIONS.register("mark_trough_allowed", () -> WorkshopMarkingGameTests::imbuingTroughIsAnAllowedMachine);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MARK_ALLOWED_GOLEM_BOARD =
            TEST_FUNCTIONS.register("mark_allowed_golem_board", () -> WorkshopMarkingGameTests::allowedMachineIsMarkedWithGolemOrBoard);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LOAD_WORKSHOPS_LENIENT =
            TEST_FUNCTIONS.register("load_workshops_lenient", () -> WorkshopLoadingGameTests::workshopsDropOnlyTheUnreadableEntries);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LOAD_STORAGES_LENIENT =
            TEST_FUNCTIONS.register("load_storages_lenient", () -> WorkshopLoadingGameTests::sharedStoragesDropOnlyTheUnreadableEntries);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BATCH_FROZEN_NO_POLL =
            TEST_FUNCTIONS.register("batch_frozen_no_poll", () -> WorkshopBatchGameTests::frozenTickDoesNotPollBatch);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BATCH_TICKS_QUIET =
            TEST_FUNCTIONS.register("batch_ticks_quiet", () -> WorkshopBatchGameTests::ticksDoNotNotifyAndPartIndexStaysPut);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NO_FUEL_GOLEMS_NEVER_FUEL =
            TEST_FUNCTIONS.register("no_fuel_golems_never_fuel", () -> WorkshopNoFuelGameTests::golemsNeverFuelAFurnace);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NO_FUEL_LOGS_NOT_IN_FUEL_SLOT =
            TEST_FUNCTIONS.register("no_fuel_logs_not_in_fuel_slot", () -> WorkshopNoFuelGameTests::logsAsIngredientNeverEnterTheFuelSlot);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NO_FUEL_WAITS_AND_RESUMES =
            TEST_FUNCTIONS.register("no_fuel_waits_and_resumes", () -> WorkshopNoFuelGameTests::unfuelledFurnaceWaitsAndResumes);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NO_FUEL_OTHER_KEEPS_WORKING =
            TEST_FUNCTIONS.register("no_fuel_other_keeps_working", () -> WorkshopNoFuelGameTests::otherMachineKeepsWorkingWhileOneWaitsForFuel);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NO_FUEL_HOPPER_ENDS_WAIT =
            TEST_FUNCTIONS.register("no_fuel_hopper_ends_wait", () -> WorkshopNoFuelGameTests::hopperFedFuelEndsTheWait);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NO_FUEL_RUNS_OUT_MIDBATCH =
            TEST_FUNCTIONS.register("no_fuel_runs_out_midbatch", () -> WorkshopNoFuelGameTests::fuelRunningOutMidBatchWaitsAndResumes);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NO_FUEL_CANCEL_KEEPS_ITEMS =
            TEST_FUNCTIONS.register("no_fuel_cancel_keeps_items", () -> WorkshopNoFuelGameTests::cancelWhileWaitingKeepsEveryItem);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NO_FUEL_STOCK_WAITS =
            TEST_FUNCTIONS.register("no_fuel_stock_waits", () -> WorkshopNoFuelGameTests::stockTargetWaitsForFuelAndResumes);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NO_FUEL_BUCKET_IN_FUEL_SLOT =
            TEST_FUNCTIONS.register("no_fuel_bucket_in_fuel_slot", () -> WorkshopNoFuelGameTests::bucketInFuelSlotWaitsAndIsUntouched);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NO_FUEL_CANCEL_THEN_CLEAR =
            TEST_FUNCTIONS.register("no_fuel_cancel_then_clear", () -> WorkshopNoFuelGameTests::cancelLeavesBatchThenClearFreesMachine);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NO_FUEL_LONG_WAIT_NOT_RESTARTED =
            TEST_FUNCTIONS.register("no_fuel_long_wait_not_restarted", () -> WorkshopNoFuelGameTests::longWaitingBatchIsNotStartedAgain);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NO_FUEL_OTHER_ORDERS_CONTINUE =
            TEST_FUNCTIONS.register("no_fuel_other_orders_continue", () -> WorkshopNoFuelGameTests::golemDoesOtherOrdersWhileOneMachineWaits);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NO_FUEL_ORDER_INTERRUPTED =
            TEST_FUNCTIONS.register("no_fuel_order_interrupted", () -> WorkshopNoFuelGameTests::orderInterruptedByTimeLimit);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NO_FUEL_PARTIAL_KEPT =
            TEST_FUNCTIONS.register("no_fuel_partial_kept", () -> WorkshopNoFuelGameTests::timeLimitInterruptionKeepsPartialResults);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NO_FUEL_STOCK_BACKOFF =
            TEST_FUNCTIONS.register("no_fuel_stock_backoff", () -> WorkshopNoFuelGameTests::stockTargetBacksOffAndUsesOtherMachine);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NO_FUEL_FULL_STORAGE =
            TEST_FUNCTIONS.register("no_fuel_full_storage", () -> WorkshopNoFuelGameTests::timeLimitInterruptionWithFullStorageKeepsIngredients);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NO_FUEL_SLOW_WITHIN_LIMIT =
            TEST_FUNCTIONS.register("no_fuel_slow_within_limit", () -> WorkshopNoFuelGameTests::slowMachineWithinTimeLimitIsNotInterrupted);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NO_FUEL_UNLOADED_NOT_COUNTED =
            TEST_FUNCTIONS.register("no_fuel_unloaded_not_counted", () -> WorkshopNoFuelGameTests::unloadedMachineDoesNotCountTowardTimeLimit);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BATCH_UNREADABLE_DROPPED =
            TEST_FUNCTIONS.register("batch_unreadable_dropped", () -> WorkshopBatchGameTests::unreadableBatchIsDroppedAloneYetOthersLoad);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BATCH_SAVES_WITH_WORKSHOP =
            TEST_FUNCTIONS.register("batch_saves_with_workshop", () -> WorkshopBatchGameTests::batchSavesWithItsWorkshop);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BATCH_CLAIM_COUNTED_ONCE =
            TEST_FUNCTIONS.register("batch_claim_counted_once", () -> WorkshopBatchGameTests::batchClaimIsCountedOnce);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_LINK_ONLY_OWNER_CONNECTS =
            TEST_FUNCTIONS.register("workshop_link_only_owner_connects", () -> WorkshopLinkGameTests::onlyTheOwnerConnectsAndLinks);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_LINK_OTHER_DIMENSION_LINKS_REFUSED =
            TEST_FUNCTIONS.register("workshop_link_other_dimension_links_refused", () -> WorkshopLinkGameTests::linksFromAnotherDimensionAreRefused);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_LINK_SHELF_IS_NEVER_A_CONTAINER =
            TEST_FUNCTIONS.register("workshop_link_shelf_is_never_a_container", () -> WorkshopLinkGameTests::shelfIsNeverAStorageContainer);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_LINK_SHELF_TAKES_WRITTEN_TABLETS =
            TEST_FUNCTIONS.register("workshop_link_shelf_takes_written_tablets", () -> WorkshopLinkGameTests::shelfTakesWrittenTabletsThroughUse);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_LINK_SHELF_DROPS_TABLETS =
            TEST_FUNCTIONS.register("workshop_link_shelf_drops_tablets", () -> WorkshopLinkGameTests::shelfDropsItsTabletsWhenBroken);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_LINK_BOARD_BREAK_ENDS =
            TEST_FUNCTIONS.register("workshop_link_board_break_ends", () -> WorkshopLinkGameTests::boardBreakEndsTheWorkshop);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_LINK_ALL_GONE_THEN_NEW_CONNECTS =
            TEST_FUNCTIONS.register("workshop_link_all_gone_then_new_connects", () -> WorkshopLinkGameTests::allGolemsGoneThenNewOneConnects);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_LINK_SAVE_KEEPS_LINKS =
            TEST_FUNCTIONS.register("workshop_link_save_keeps_links", () -> WorkshopLinkGameTests::workshopSaveKeepsItsLinks);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_RECIPE_OWN_THEN_SHELF =
            TEST_FUNCTIONS.register("workshop_recipe_own_then_shelf", () -> WorkshopRecipeGameTests::ownTabletThenShelf);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_RECIPE_WITHOUT_TABLET_CRAFTS_FROM_SHELF =
            TEST_FUNCTIONS.register("workshop_recipe_without_tablet_crafts_from_shelf", () -> WorkshopRecipeGameTests::golemWithoutTabletCraftsFromItsShelf);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_RECIPE_NO_TABLET_IS_NO_RECIPE =
            TEST_FUNCTIONS.register("workshop_recipe_no_tablet_is_no_recipe", () -> WorkshopRecipeGameTests::noTabletIsNoRecipe);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_RECIPE_SHELF_TAKEN_MID_RUN =
            TEST_FUNCTIONS.register("workshop_recipe_shelf_taken_mid_run", () -> WorkshopRecipeGameTests::shelfTabletTakenMidRunKeepsTheRun);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_RECIPE_CACHE_FOLLOWS =
            TEST_FUNCTIONS.register("workshop_recipe_cache_follows", () -> WorkshopRecipeGameTests::cacheFollowsShelfAndLinks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_MACHINE_RECIPE_ORDERABLE_AND_PREVIEWED =
            TEST_FUNCTIONS.register("workshop_machine_recipe_orderable_and_previewed", () -> WorkshopMachineRecipeGameTests::machineOnlyItemIsOrderableAndPreviewed);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_MACHINE_RECIPE_OWN_TABLET_COUNTS =
            TEST_FUNCTIONS.register("workshop_machine_recipe_own_tablet_counts", () -> WorkshopMachineRecipeGameTests::machineTabletInTheGolemCountsLikeAShelf);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_MACHINE_RECIPE_RUN_ROUND_TRIP =
            TEST_FUNCTIONS.register("workshop_machine_recipe_run_round_trip", () -> WorkshopMachineRecipeGameTests::craftRunKeepsItsRecipeFormThroughSaveAndNetwork);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_MACHINE_RUN_END_TO_END =
            TEST_FUNCTIONS.register("workshop_machine_run_end_to_end", () -> WorkshopMachineRunGameTests::machineRunDeliversAnOrderEndToEnd);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_MACHINE_RUN_WAITING_CLEARED =
            TEST_FUNCTIONS.register("workshop_machine_run_waiting_cleared", () -> WorkshopMachineRunGameTests::waitingBatchIsClearedAndFreesItsClaim);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_MACHINE_RUN_CLEARED_RUNNING =
            TEST_FUNCTIONS.register("workshop_machine_run_cleared_running", () -> WorkshopMachineRunGameTests::runningBatchIsClearedThroughTheBoardAndConserved);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_MACHINE_RUN_CLEAR_RELEASES =
            TEST_FUNCTIONS.register("workshop_machine_run_clear_releases", () -> WorkshopMachineRunGameTests::clearRemovesReservationAndInterruptionBackoff);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_MACHINE_RUN_BATCH_SAVED =
            TEST_FUNCTIONS.register("workshop_machine_run_batch_saved", () -> WorkshopMachineRunGameTests::batchKeepsItsProgressThroughSave);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_MACHINE_RUN_TIMER_SAVED =
            TEST_FUNCTIONS.register("workshop_machine_run_timer_saved", () -> WorkshopMachineRunGameTests::timerKeepsItsProgressThroughSave);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_FEED_COUNTS_ENTRIES =
            TEST_FUNCTIONS.register("machine_feed_counts_entries", () -> WorkshopMachineFeedGameTests::feedCountsEveryIngredientEntryOnce);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_FEED_TRIES_SIDES =
            TEST_FUNCTIONS.register("machine_feed_tries_sides", () -> WorkshopMachineFeedGameTests::feedTriesEverySideOfTheInputRole);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_COLLECT_IS_PROGRESS =
            TEST_FUNCTIONS.register("machine_collect_is_progress", () -> WorkshopMachineFeedGameTests::collectingMoreThanSeenIsProgress);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_PARTIAL_WAIT_FIXED =
            TEST_FUNCTIONS.register("machine_partial_wait_fixed", () -> WorkshopMachineFeedGameTests::partialWaitIsFixedAndRestartsOnNewOutput);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_ACCESS_FACE_ORDER =
            TEST_FUNCTIONS.register("machine_access_face_order", () -> MachineAccessGameTests::faceOrderPicksTopForInputAndBottomForOutput);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_ACCESS_FULL_NO_SPILL =
            TEST_FUNCTIONS.register("machine_access_full_no_spill", () -> MachineAccessGameTests::fullChosenFaceDoesNotSpillToAnotherFace);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_ACCESS_MARKS_OVERRIDE =
            TEST_FUNCTIONS.register("machine_access_marks_override", () -> MachineAccessGameTests::markedSidesOverrideTheFaceOrder);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_ACCESS_TWO_INGREDIENTS =
            TEST_FUNCTIONS.register("machine_access_two_ingredients", () -> MachineAccessGameTests::differentIngredientsUseDifferentFaces);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_ACCESS_SIDE_ONLY =
            TEST_FUNCTIONS.register("machine_access_side_only", () -> MachineAccessGameTests::machineWithOnlySideFacesWorks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_ACCESS_EMPTY_BOTTOM =
            TEST_FUNCTIONS.register("machine_access_empty_bottom", () -> MachineAccessGameTests::emptyBottomFaceDoesNotFallThroughToSide);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_CAPABILITY_CHARCOAL_FUEL_BOARD =
            TEST_FUNCTIONS.register("machine_capability_charcoal_fuel_board", () -> MachineCapabilityGameTests::charcoalFuelOnBoardIsNotCollected);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_CAPABILITY_CHARCOAL_FUEL_LONE =
            TEST_FUNCTIONS.register("machine_capability_charcoal_fuel_lone", () -> MachineCapabilityGameTests::charcoalFuelWithoutBoardIsNotCollected);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_CAPABILITY_CHARCOAL_FUEL_FREE =
            TEST_FUNCTIONS.register("machine_capability_charcoal_fuel_free", () -> MachineCapabilityGameTests::idleFurnaceWithCharcoalFuelIsFreeForCharcoalRecipe);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_CAPABILITY_CLEAR_FUEL_LOGS =
            TEST_FUNCTIONS.register("machine_capability_clear_fuel_logs", () -> MachineCapabilityGameTests::clearNeverTakesFuelLogs);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_CAPABILITY_CHARCOAL_RELOAD =
            TEST_FUNCTIONS.register("machine_capability_charcoal_reload", () -> MachineCapabilityGameTests::charcoalLogsStayInInputAcrossReload);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_CAPABILITY_CHARCOAL_FULL =
            TEST_FUNCTIONS.register("machine_capability_charcoal_full", () -> MachineCapabilityGameTests::charcoalLogsDoNotEnterFuelWhenInputIsFull);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_CAPABILITY_NOT_COLLECTED =
            TEST_FUNCTIONS.register("machine_capability_not_collected", () -> MachineCapabilityGameTests::emptyBucketAndForeignItemsAreNotCollected);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_CAPABILITY_MARKS_OVERRIDE =
            TEST_FUNCTIONS.register("machine_capability_marks_override", () -> MachineCapabilityGameTests::marksOverrideFurnaceFaceOrder);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_CAPABILITY_NON_FURNACE =
            TEST_FUNCTIONS.register("machine_capability_non_furnace", () -> MachineCapabilityGameTests::nonFurnaceMachineThroughCapabilities);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_CAPABILITY_PLAYER_EMPTIES =
            TEST_FUNCTIONS.register("machine_capability_player_empties", () -> MachineCapabilityGameTests::playerEmptyingFurnaceKeepsBatchAndConserves);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_KNOWN_OUTPUT_SLAB_FINISHED =
            TEST_FUNCTIONS.register("machine_known_output_slab_finished", () -> MachineKnownOutputGameTests::dryingSlabFinishedOutputCollectedBeforeFeed);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_KNOWN_OUTPUT_SLAB_OTHER =
            TEST_FUNCTIONS.register("machine_known_output_slab_other", () -> MachineKnownOutputGameTests::dryingSlabOutputOfAnotherKnownRecipe);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_KNOWN_OUTPUT_TROUGH_OTHER =
            TEST_FUNCTIONS.register("machine_known_output_trough_other", () -> MachineKnownOutputGameTests::troughOutputOfAnotherKnownRecipe);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_KNOWN_OUTPUT_EMPTY_BUCKET =
            TEST_FUNCTIONS.register("machine_known_output_empty_bucket", () -> MachineKnownOutputGameTests::emptyBucketInFuelSlotDoesNotBlockNewBatch);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_KNOWN_OUTPUT_UNKNOWN_ITEM =
            TEST_FUNCTIONS.register("machine_known_output_unknown_item", () -> MachineKnownOutputGameTests::unknownItemInOutputIsFreeAndNotTaken);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_KNOWN_OUTPUT_LONE_LEFTOVER =
            TEST_FUNCTIONS.register("machine_known_output_lone_leftover", () -> MachineKnownOutputGameTests::loneGolemCollectsOwnLeftoverBeforeFeeding);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_KNOWN_OUTPUT_LONE_TABLET =
            TEST_FUNCTIONS.register("machine_known_output_lone_tablet", () -> MachineKnownOutputGameTests::loneGolemTabletChangedLeavesOldResultUntouched);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_KNOWN_OUTPUT_FULL_STORAGE =
            TEST_FUNCTIONS.register("machine_known_output_full_storage", () -> MachineKnownOutputGameTests::fullStorageContinuesOnceRoomAppears);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_OLD_OUTPUT_EMPTIED =
            TEST_FUNCTIONS.register("machine_old_output_emptied", () -> WorkshopMachineRunGameTests::oldOutputIsEmptiedBeforeAnyBatch);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_FREE_SKIPS_BLOCKED =
            TEST_FUNCTIONS.register("machine_free_skips_blocked", () -> WorkshopMachineRunGameTests::freeMachineSkipsAMachineThatTakesNoCraft);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_COLLECT_PARTIAL =
            TEST_FUNCTIONS.register("machine_collect_partial", () -> WorkshopMachineRunGameTests::partlyFinishedBatchIsCollectedWhenNothingElseStarts);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_COLLECT_FINISHED_FIRST =
            TEST_FUNCTIONS.register("machine_collect_finished_first", () -> WorkshopMachineRunGameTests::finishedBatchIsCollectedBeforeAnotherRunStarts);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_SURPLUS_TO_STORAGE =
            TEST_FUNCTIONS.register("machine_surplus_to_storage", () -> WorkshopMachineRunGameTests::orderGetsExactlyItsGlassWhenTheFurnaceMakesMore);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_TWO_FURNACES =
            TEST_FUNCTIONS.register("machine_two_furnaces", () -> WorkshopMachineRunGameTests::oneGolemTwoFurnacesRunBothAtOnce);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_TWO_GOLEMS =
            TEST_FUNCTIONS.register("machine_two_golems", () -> WorkshopMachineRunGameTests::twoGolemsShareOneFurnace);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_GOLEM_DIES =
            TEST_FUNCTIONS.register("machine_golem_dies", () -> WorkshopMachineRunGameTests::anotherGolemCollectsAfterOneDies);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_WAITS_FUEL_RECOVERS =
            TEST_FUNCTIONS.register("machine_waits_fuel_recovers", () -> WorkshopMachineRunGameTests::waitsForFuelAndRecoversWhenFuelIsAdded);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_COUNTS_ONE_GROUP =
            TEST_FUNCTIONS.register("machine_counts_one_group_each", () -> WorkshopMachineRunGameTests::machineCountsPutEachMachineInOneGroup);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_CANCEL_RUNS =
            TEST_FUNCTIONS.register("machine_cancel_runs", () -> WorkshopMachineRunGameTests::orderCancelledWhileTheBatchRuns);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_CANCEL_GATHERING =
            TEST_FUNCTIONS.register("machine_cancel_gathering", () -> WorkshopMachineRunGameTests::orderCancelledWhileGathering);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_CANCEL_CARRYING =
            TEST_FUNCTIONS.register("machine_cancel_carrying", () -> WorkshopMachineRunGameTests::orderCancelledWhileCarryingResults);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_CLEAR_BY_PLAYER =
            TEST_FUNCTIONS.register("machine_clear_by_player", () -> WorkshopMachineRunGameTests::clearIsAPlayersActionWithReach);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_BLOCKED_GIVES_UP =
            TEST_FUNCTIONS.register("machine_blocked_gives_up", () -> WorkshopMachineRunGameTests::blockedMachineEndsTheRunAfterTenSeconds);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_FLOW_STOCK_SURPLUS =
            TEST_FUNCTIONS.register("machine_flow_stock_surplus", () -> WorkshopMachineFlowGameTests::stockSurplusFromTheFurnaceStartsNoNewRun);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_FLOW_PICKUP_MID_BATCH =
            TEST_FUNCTIONS.register("machine_flow_pickup_mid_batch", () -> WorkshopMachineFlowGameTests::pickedUpGolemMidBatchIsPlacedAgain);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_FLOW_SAVE_MID_BATCH =
            TEST_FUNCTIONS.register("machine_flow_save_mid_batch", () -> WorkshopMachineFlowGameTests::savedAndLoadedMidBatchKeepsBatchAndGolem);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_FLOW_FULL_CHEST =
            TEST_FUNCTIONS.register("machine_flow_full_chest", () -> WorkshopMachineFlowGameTests::fullOutputChestKeepsGlassThenTakesItWhenRoomAppears);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_FLOW_DRYING_SLAB =
            TEST_FUNCTIONS.register("machine_flow_drying_slab", () -> WorkshopMachineFlowGameTests::dryingSlabWithLightFromOrderToDelivery);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_GONE_UNMARK_RUNNING =
            TEST_FUNCTIONS.register("machine_gone_unmark_running", () -> helper -> WorkshopMachineGoneGameTests.machineGoes(helper, WorkshopMachineGoneGameTests.Gone.UNMARK, WorkshopMachineGoneGameTests.Moment.RUNNING));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_GONE_UNMARK_INGREDIENTS =
            TEST_FUNCTIONS.register("machine_gone_unmark_ingredients", () -> helper -> WorkshopMachineGoneGameTests.machineGoes(helper, WorkshopMachineGoneGameTests.Gone.UNMARK, WorkshopMachineGoneGameTests.Moment.WITH_INGREDIENTS));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_GONE_UNMARK_CARRYING =
            TEST_FUNCTIONS.register("machine_gone_unmark_carrying", () -> helper -> WorkshopMachineGoneGameTests.machineGoes(helper, WorkshopMachineGoneGameTests.Gone.UNMARK, WorkshopMachineGoneGameTests.Moment.CARRYING_RESULTS));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_GONE_BREAK_RUNNING =
            TEST_FUNCTIONS.register("machine_gone_break_running", () -> helper -> WorkshopMachineGoneGameTests.machineGoes(helper, WorkshopMachineGoneGameTests.Gone.BREAK, WorkshopMachineGoneGameTests.Moment.RUNNING));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_GONE_BREAK_INGREDIENTS =
            TEST_FUNCTIONS.register("machine_gone_break_ingredients", () -> helper -> WorkshopMachineGoneGameTests.machineGoes(helper, WorkshopMachineGoneGameTests.Gone.BREAK, WorkshopMachineGoneGameTests.Moment.WITH_INGREDIENTS));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_GONE_BREAK_CARRYING =
            TEST_FUNCTIONS.register("machine_gone_break_carrying", () -> helper -> WorkshopMachineGoneGameTests.machineGoes(helper, WorkshopMachineGoneGameTests.Gone.BREAK, WorkshopMachineGoneGameTests.Moment.CARRYING_RESULTS));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_GONE_REPLACE_RUNNING =
            TEST_FUNCTIONS.register("machine_gone_replace_running", () -> helper -> WorkshopMachineGoneGameTests.machineGoes(helper, WorkshopMachineGoneGameTests.Gone.REPLACE, WorkshopMachineGoneGameTests.Moment.RUNNING));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_GONE_REPLACE_INGREDIENTS =
            TEST_FUNCTIONS.register("machine_gone_replace_ingredients", () -> helper -> WorkshopMachineGoneGameTests.machineGoes(helper, WorkshopMachineGoneGameTests.Gone.REPLACE, WorkshopMachineGoneGameTests.Moment.WITH_INGREDIENTS));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_GONE_REPLACE_CARRYING =
            TEST_FUNCTIONS.register("machine_gone_replace_carrying", () -> helper -> WorkshopMachineGoneGameTests.machineGoes(helper, WorkshopMachineGoneGameTests.Gone.REPLACE, WorkshopMachineGoneGameTests.Moment.CARRYING_RESULTS));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_GONE_BOARD_RUNNING =
            TEST_FUNCTIONS.register("machine_gone_board_running", () -> helper -> WorkshopMachineGoneGameTests.machineGoes(helper, WorkshopMachineGoneGameTests.Gone.BOARD_BREAK, WorkshopMachineGoneGameTests.Moment.RUNNING));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_GONE_BOARD_INGREDIENTS =
            TEST_FUNCTIONS.register("machine_gone_board_ingredients", () -> helper -> WorkshopMachineGoneGameTests.machineGoes(helper, WorkshopMachineGoneGameTests.Gone.BOARD_BREAK, WorkshopMachineGoneGameTests.Moment.WITH_INGREDIENTS));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_GONE_BOARD_CARRYING =
            TEST_FUNCTIONS.register("machine_gone_board_carrying", () -> helper -> WorkshopMachineGoneGameTests.machineGoes(helper, WorkshopMachineGoneGameTests.Gone.BOARD_BREAK, WorkshopMachineGoneGameTests.Moment.CARRYING_RESULTS));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NO_FUEL_DOES_NOT_BLOCK_OTHER_WORK =
            TEST_FUNCTIONS.register("no_fuel_does_not_block_other_work", () -> WorkshopNoFuelGameTests::unfuelledMachineDoesNotBlockOtherWork);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORDER_SAYS_NO_MACHINE_UNTIL_MARKED =
            TEST_FUNCTIONS.register("order_says_no_machine_until_marked", () -> WorkshopOrderStateGameTests::orderSaysNoMachineUntilOneIsMarked);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORDER_WAITS_FOR_FREE_MARKED_MACHINE =
            TEST_FUNCTIONS.register("order_waits_for_free_marked_machine", () -> WorkshopOrderStateGameTests::orderWaitsForAFreeMarkedMachine);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORDER_WAITS_WITHOUT_FUEL =
            TEST_FUNCTIONS.register("order_waits_without_fuel", () -> WorkshopOrderStateGameTests::orderWaitsWithoutFuelThenFinishes);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORDER_WITH_RESULTS_MADE_FINISHES =
            TEST_FUNCTIONS.register("order_with_results_made_finishes", () -> WorkshopOrderStateGameTests::orderWithResultsMadeFinishes);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PREVIEW_NAMES_MACHINE_AND_MARKED =
            TEST_FUNCTIONS.register("preview_names_machine_and_marked", () -> WorkshopOrderStateGameTests::previewNamesTheMachineAndWhetherItIsMarked);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_ROW_SHOWS_BATCH =
            TEST_FUNCTIONS.register("machine_row_shows_batch", () -> WorkshopMachineRowsGameTests::machineRowShowsItsBatch);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_LIST_BOUNDED_ROUND_TRIPS =
            TEST_FUNCTIONS.register("machine_list_bounded_round_trips", () -> WorkshopMachineRowsGameTests::machineListIsBoundedAndTheSnapshotRoundTrips);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_NOT_RESENT_WHILE_BATCH_RUNS =
            TEST_FUNCTIONS.register("machine_not_resent_while_batch_runs", () -> WorkshopMachineRowsGameTests::machineIsNotResentWhileItsBatchOnlyRuns);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOLEM_SHOWS_NO_MACHINE =
            TEST_FUNCTIONS.register("golem_shows_no_machine", () -> GolemMachineStatusGameTests::golemShowsNoMachineUntilOneIsMarked);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOLEM_SHOWS_NO_FREE_MACHINE =
            TEST_FUNCTIONS.register("golem_shows_no_free_machine", () -> GolemMachineStatusGameTests::golemShowsNoFreeMachineWhileItsMachineIsBusy);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOLEM_WAITS_FOR_MACHINE_WITHOUT_ERROR =
            TEST_FUNCTIONS.register("golem_waits_for_machine_without_error", () -> GolemMachineStatusGameTests::golemWaitsForMachineWithoutError);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> UNKNOWN_STATES_REJECTED =
            TEST_FUNCTIONS.register("unknown_states_rejected", () -> WorkshopOrderStateGameTests::unknownStatesAreRejectedOnTheWire);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORDER_SHOWS_PROCESSING =
            TEST_FUNCTIONS.register("order_shows_processing", () -> WorkshopOrderStateGameTests::orderShowsProcessingWhileTheFurnaceSmelts);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_GONE_NOT_FED_WHILE_GATHERED =
            TEST_FUNCTIONS.register("machine_gone_not_fed_while_gathered", () -> WorkshopMachineGoneGameTests::goneMachineIsNotFedWhileTheIngredientsAreGathered);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_ACTION_OWNER_ONLY =
            TEST_FUNCTIONS.register("machine_action_owner_only", () -> WorkshopMachineActionGameTests::sidesAreTheOwnersAndValidated);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_GONE_LIT_KEEPS_BATCH =
            TEST_FUNCTIONS.register("machine_gone_lit_keeps_batch", () -> helper -> WorkshopMachineGoneGameTests.machineGoes(helper, WorkshopMachineGoneGameTests.Gone.LIT, WorkshopMachineGoneGameTests.Moment.RUNNING));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_GONE_WAITING_UNMARKED =
            TEST_FUNCTIONS.register("machine_gone_waiting_unmarked", () -> WorkshopMachineGoneGameTests::waitingUnfuelledMachineUnmarked);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_GONE_WAITING_BROKEN =
            TEST_FUNCTIONS.register("machine_gone_waiting_broken", () -> WorkshopMachineGoneGameTests::waitingUnfuelledMachineBroken);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MACHINE_GONE_WAITING_REPLACED =
            TEST_FUNCTIONS.register("machine_gone_waiting_replaced", () -> WorkshopMachineGoneGameTests::waitingUnfuelledMachineReplaced);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_LINK_STYLUS_CLICKS =
            TEST_FUNCTIONS.register("workshop_link_stylus_clicks", () -> WorkshopLinkGameTests::stylusClicksConnectBoardAndLinkParts);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ACTION_STANDING_ZERO_REMOVES_TARGET =
            TEST_FUNCTIONS.register("action_standing_zero_removes_target", () -> WorkshopActionGameTests::standingZeroRemovesTheTarget);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ACTION_STANDING_REFUSED_FOR_STRANGER =
            TEST_FUNCTIONS.register("action_standing_refused_for_stranger", () -> WorkshopActionGameTests::standingAmountRefusedForStranger);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COUNT_STANDING_STOCK_BOTH_HALVES =
            TEST_FUNCTIONS.register("count_standing_stock_both_halves", () -> WorkshopCountGameTests::standingStockCountsBothHalves);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COUNT_DOUBLE_CHEST_BOTH_LINKED_ONCE =
            TEST_FUNCTIONS.register("count_double_chest_both_linked_once", () -> WorkshopCountGameTests::doubleChestBothHalvesLinkedCountOnce);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COUNT_DOUBLE_CHEST_TWO_RANKS_ONCE =
            TEST_FUNCTIONS.register("count_double_chest_two_ranks_once", () -> WorkshopCountGameTests::doubleChestHalvesInTwoRanksCountOnce);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORDER_NO_ACCEPTOR =
            TEST_FUNCTIONS.register("order_no_acceptor", () -> WorkshopCountGameTests::orderWithNoAcceptorIsNoAcceptor);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORDER_NO_TARGET =
            TEST_FUNCTIONS.register("order_no_target", () -> WorkshopCountGameTests::orderWithUnusableChosenPlaceIsNoTarget);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MENU_FOLLOWS_CONNECT =
            TEST_FUNCTIONS.register("menu_follows_connect_while_open", () -> WorkshopMenuFollowGameTests::menuFollowsConnectWhileOpen);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MENU_STOPS_COUNTING_REMOVED =
            TEST_FUNCTIONS.register("menu_stops_counting_removed", () -> WorkshopMenuFollowGameTests::menuStopsCountingRemovedWorkshop);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MENU_MOVES_COUNT_TO_REPLACED =
            TEST_FUNCTIONS.register("menu_moves_count_to_replaced", () -> WorkshopMenuFollowGameTests::menuMovesCountToReplacedWorkshop);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> VIEWERS_END_ON_CLOSE =
            TEST_FUNCTIONS.register("viewers_end_on_close", () -> WorkshopMenuFollowGameTests::viewerCountEndsOnClose);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> VIEWERS_END_ON_REPLACE =
            TEST_FUNCTIONS.register("viewers_end_on_replace", () -> WorkshopMenuFollowGameTests::viewerCountEndsOnReplaceByAnotherMenu);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> VIEWERS_END_ON_LOGOUT =
            TEST_FUNCTIONS.register("viewers_end_on_logout", () -> WorkshopMenuFollowGameTests::viewerCountEndsOnLogout);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> VIEWERS_END_ON_DEATH =
            TEST_FUNCTIONS.register("viewers_end_on_death", () -> WorkshopMenuFollowGameTests::viewerCountEndsOnDeath);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> VIEWERS_END_ON_DIMENSION =
            TEST_FUNCTIONS.register("viewers_end_on_dimension", () -> WorkshopMenuFollowGameTests::viewerCountEndsOnDimensionChange);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_BUILD_SCANS_BOUNDED =
            TEST_FUNCTIONS.register("board_build_scans_bounded", () -> WorkshopBoundedWorkGameTests::buildScansDoNotGrowWithOrders);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHOOSE_IDLE_WAITS =
            TEST_FUNCTIONS.register("choose_idle_waits", () -> WorkshopChooseGameTests::idleGolemWaitsBeforeNextScan);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHOOSE_WAKES_ON_ORDER =
            TEST_FUNCTIONS.register("choose_wakes_on_order", () -> WorkshopChooseGameTests::placedOrderWakesIdleGolem);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHOOSE_64TH_REACHED =
            TEST_FUNCTIONS.register("choose_64th_reached", () -> WorkshopChooseGameTests::sixtyFourthOrderIsReachedWhileFirstBlocked);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHOOSE_SCANS_BOUNDED =
            TEST_FUNCTIONS.register("choose_scans_bounded", () -> WorkshopChooseGameTests::choiceScansDoNotGrowWithOrders);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHOOSE_FIRST_ORDER_FIRST =
            TEST_FUNCTIONS.register("choose_first_order_first", () -> WorkshopChooseGameTests::firstOrderIsServedBeforeSecond);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHOOSE_MOVED_NEXT =
            TEST_FUNCTIONS.register("choose_moved_order_next", () -> WorkshopChooseGameTests::movedOrderIsChosenNext);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHOOSE_ORDER_SETTING =
            TEST_FUNCTIONS.register("choose_order_setting_decides", () -> WorkshopChooseGameTests::orderSettingDecidesTheFirstGroup);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHOOSE_WAKES_NO_STARVE =
            TEST_FUNCTIONS.register("choose_wakes_do_not_starve", () -> WorkshopChooseGameTests::wakesDoNotStarveLaterPlaces);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHOOSE_SECOND_HELPS =
            TEST_FUNCTIONS.register("choose_second_golem_helps", () -> WorkshopChooseGameTests::secondGolemHelpsWithFirstOrder);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHOOSE_SECOND_TAKES =
            TEST_FUNCTIONS.register("choose_second_golem_takes_second", () -> WorkshopChooseGameTests::secondGolemTakesSecondOrderWhenFirstIsClaimed);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHOOSE_WAKE_SCOPE =
            TEST_FUNCTIONS.register("choose_wake_reaches_only_its_scope", () -> WorkshopChooseGameTests::wakeReachesOnlyItsScope);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHOOSE_STATE_REMOVED =
            TEST_FUNCTIONS.register("choose_state_removed", () -> WorkshopChooseGameTests::stateIsRemovedWithItsGolemAndWorkshop);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STALL_SORTED_WITHOUT_ITEM =
            TEST_FUNCTIONS.register("stall_sorted_chest_without_item", () -> WorkshopChooseGameTests::stallSortedChestWithoutItem);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STALL_SORTED_REFUSING_SEAL =
            TEST_FUNCTIONS.register("stall_sorted_chest_refusing_seal", () -> WorkshopChooseGameTests::stallSortedChestRefusingSeal);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STALL_SORTED_HOLDING_ITEM =
            TEST_FUNCTIONS.register("stall_sorted_chest_holding_item", () -> WorkshopChooseGameTests::stallSortedChestHoldingItem);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STALL_FULL_CHEST =
            TEST_FUNCTIONS.register("stall_full_chest_says_no_room", () -> WorkshopChooseGameTests::stallFullChestSaysNoRoomThenDelivers);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STALL_DOUBLE_CHEST =
            TEST_FUNCTIONS.register("stall_double_chest_other_half", () -> WorkshopChooseGameTests::stallDoubleChestOtherHalf);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_PART_LINKS =
            TEST_FUNCTIONS.register("stylus_part_links_through_workshop", () -> StylusPartGameTests::partLinksAndUnlinksThroughSelectedWorkshop);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_PART_STRANGER =
            TEST_FUNCTIONS.register("stylus_part_stranger_refused", () -> StylusPartGameTests::strangerIsRefused);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_PART_FAR =
            TEST_FUNCTIONS.register("stylus_part_far_and_other_dimension", () -> StylusPartGameTests::farPartAndOtherDimensionAreRefused);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_PART_GONE =
            TEST_FUNCTIONS.register("stylus_part_gone_workshop_clears", () -> StylusPartGameTests::goneWorkshopClearsTheSelection);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_PART_SHELF =
            TEST_FUNCTIONS.register("stylus_part_shelf_not_used", () -> StylusPartGameTests::shelfIsNotUsedByTheClick);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_PART_HINTS =
            TEST_FUNCTIONS.register("stylus_part_hint_table", () -> StylusPartGameTests::partHintTable);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_PART_SHARED =
            TEST_FUNCTIONS.register("stylus_part_golem_and_workshop_share", () -> StylusPartGameTests::golemAndWorkshopShareTheRule);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AUTO_SEAL_MOVES_DELIVERY =
            TEST_FUNCTIONS.register("auto_seal_change_moves_delivery", () -> AutomaticDeliveryGameTests::sealChangeMidRunMovesDeliveryToAnotherPlace);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AUTO_SEAL_RETURNS_TO_STORAGE =
            TEST_FUNCTIONS.register("auto_seal_change_returns_to_storage", () -> AutomaticDeliveryGameTests::sealChangeMidRunWithNoPlaceReturnsToStorage);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CLAIMS_BALANCED_WHILE_FULL =
            TEST_FUNCTIONS.register("claims_balanced_while_full", () -> WorkshopClaimGameTests::claimsStayBalancedWhileFull);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CLAIMS_BALANCED_AFTER_RESTORE =
            TEST_FUNCTIONS.register("claims_balanced_after_pickup_restore", () -> WorkshopClaimGameTests::claimsStayBalancedAfterPickupAndRestore);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DELIVERY_OUTSIDE_WORKSHOP =
            TEST_FUNCTIONS.register("delivery_outside_workshop_ends_run", () -> CraftDeliveryGameTests::deliveryOutsideWorkshopEndsTheRun);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DELIVERY_OVERSHOOT =
            TEST_FUNCTIONS.register("delivery_overshoot_delivers_owed_first", () -> CraftDeliveryGameTests::overshootDeliversOwedBeforeRunEnds);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DELIVERY_FINISHED_ORDER =
            TEST_FUNCTIONS.register("delivery_finished_order_ends_run", () -> CraftDeliveryGameTests::deliveryToFinishedOrderEndsTheRun);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DELIVERY_SETTLING =
            TEST_FUNCTIONS.register("delivery_settling_waits", () -> CraftDeliveryGameTests::deliveryWhileMembershipSettlesWaits);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DELIVERY_WITH_ROOM =
            TEST_FUNCTIONS.register("delivery_with_room_moves", () -> CraftDeliveryGameTests::deliveryWithRoomMoves);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DELIVERY_FULL_NO_ROOM =
            TEST_FUNCTIONS.register("delivery_full_container_no_room", () -> CraftDeliveryGameTests::deliveryIntoFullContainerIsNoRoom);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHOOSE_SCOPE_CHANGE_WAKES =
            TEST_FUNCTIONS.register("choose_scope_change_wakes", () -> WorkshopChooseGameTests::scopeChangeCountsAsAWake);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CANCEL_RETURNS_EVERYTHING =
            TEST_FUNCTIONS.register("cancel_returns_everything", () -> WorkshopChooseGameTests::cancelReturnsEverythingExactly);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHOOSE_INCOMPLETE_PASS =
            TEST_FUNCTIONS.register("choose_incomplete_pass", () -> WorkshopChooseGameTests::incompletePassLooksAgainNextTick);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_TYPED_AMOUNT_CLAMPED =
            TEST_FUNCTIONS.register("board_typed_amount_clamped", () -> BoardAmountRulesGameTests::typedAmountIsClampedAndEmptyIsNoAmount);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_CLIENT_SERVER_MAXIMUMS =
            TEST_FUNCTIONS.register("board_client_server_maximums", () -> BoardAmountRulesGameTests::clientAndServerShareTheMaximums);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ACTION_COMPONENTS_DECIDE_THE_ITEM =
            TEST_FUNCTIONS.register("action_components_decide_the_item", () -> WorkshopActionGameTests::componentsDecideTheItem);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PREVIEW_VALIDATES_REACH_ITEM_AND_AMOUNT =
            TEST_FUNCTIONS.register("preview_validates_reach_item_and_amount", () -> WorkshopPreviewGameTests::previewValidatesReachItemAndAmount);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PREVIEW_ANSWER_REPEATS_THE_REQUEST =
            TEST_FUNCTIONS.register("preview_answer_repeats_the_request", () -> WorkshopPreviewGameTests::previewAnswerRepeatsTheRequest);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PREVIEW_IS_RATE_LIMITED =
            TEST_FUNCTIONS.register("preview_is_rate_limited", () -> WorkshopPreviewGameTests::previewIsRateLimited);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PREVIEW_WITHOUT_CRAFTING_GOLEM_SAYS_SO =
            TEST_FUNCTIONS.register("preview_without_crafting_golem_says_so", () -> WorkshopPreviewGameTests::previewWithoutCraftingGolemSaysSo);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PREVIEW_LISTS_MISSING_INGREDIENTS =
            TEST_FUNCTIONS.register("preview_lists_missing_ingredients", () -> WorkshopPreviewGameTests::previewListsMissingIngredients);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PREVIEW_MERGES_REPEATED_INGREDIENTS =
            TEST_FUNCTIONS.register("preview_merges_repeated_ingredients", () -> WorkshopPreviewGameTests::previewMergesRepeatedIngredients);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PREVIEW_MERGED_INGREDIENT_SUMS_AVAILABLE =
            TEST_FUNCTIONS.register("preview_merged_ingredient_sums_available", () -> WorkshopPreviewGameTests::previewMergedIngredientSumsAvailable);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PREVIEW_COUNTS_PLANKS_IN_DEPOSIT =
            TEST_FUNCTIONS.register("preview_counts_planks_in_deposit", () -> WorkshopPreviewGameTests::previewCountsPlanksOnlyInDepositChest);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PREVIEW_BOTH_CHEST_IS_NOT_DEPOSIT_ONLY =
            TEST_FUNCTIONS.register("preview_both_chest_is_not_deposit_only", () -> WorkshopPreviewGameTests::previewBothChestIsNotDepositOnly);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PREVIEW_DEPOSIT_STOCK_TARGET_SURPLUS =
            TEST_FUNCTIONS.register("preview_deposit_stock_target_surplus", () -> WorkshopPreviewGameTests::previewDepositStockTargetLeavesOnlySurplus);

    // --- Test environments ---

    public static final DeferredHolder<MapCodec<? extends TestEnvironmentDefinition<?>>, MapCodec<? extends TestEnvironmentDefinition<?>>> GLAZED_LAMP_MIDNIGHT_ENVIRONMENT =
            TEST_ENVIRONMENT_DEFINITION_TYPES.register("glazed_lamp_midnight", () -> GlazedLampGameTests.Midnight.CODEC);

    public static final DeferredHolder<MapCodec<? extends TestEnvironmentDefinition<?>>, MapCodec<? extends TestEnvironmentDefinition<?>>> GLAZED_LAMP_MIDDAY_ENVIRONMENT =
            TEST_ENVIRONMENT_DEFINITION_TYPES.register("glazed_lamp_midday", () -> GlazedLampGameTests.Midday.CODEC);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TEST_ENVIRONMENTS_ENCODE =
            TEST_FUNCTIONS.register("test_environments_encode", () -> TestEnvironmentGameTests::everyEnvironmentEncodes);

    // --- Glazed lamp ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_LAMP_RIGHT_CLICK_TOGGLES =
            TEST_FUNCTIONS.register("glazed_lamp_right_click_toggles", () -> GlazedLampGameTests::glazedLampRightClickToggles);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_LAMP_GLEAM_REPELS_WITHIN_EIGHT_BLOCKS =
            TEST_FUNCTIONS.register("glazed_lamp_gleam_repels_within_eight_blocks", () -> GlazedLampGameTests::glazedLampGleamRepelsWithinEightBlocks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_LAMP_GLEAM_TWO_REPELS_WITHIN_TEN_BLOCKS =
            TEST_FUNCTIONS.register("glazed_lamp_gleam_two_repels_within_ten_blocks", () -> GlazedLampGameTests::glazedLampGleamTwoRepelsWithinTenBlocks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_LAMP_KEEPS_ZOMBIE_OUT =
            TEST_FUNCTIONS.register("glazed_lamp_keeps_zombie_out", () -> GlazedLampGameTests::glazedLampKeepsZombieOut);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_LAMP_UNLIT_LETS_ZOMBIE_IN =
            TEST_FUNCTIONS.register("glazed_lamp_unlit_lets_zombie_in", () -> GlazedLampGameTests::glazedLampUnlitLetsZombieIn);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_LAMP_KEEPS_BABY_ZOMBIE_OUT =
            TEST_FUNCTIONS.register("glazed_lamp_keeps_baby_zombie_out", () -> GlazedLampGameTests::glazedLampKeepsBabyZombieOut);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_LAMP_UNLIT_LETS_BABY_ZOMBIE_IN =
            TEST_FUNCTIONS.register("glazed_lamp_unlit_lets_baby_zombie_in", () -> GlazedLampGameTests::glazedLampUnlitLetsBabyZombieIn);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_LAMP_KEEPS_SPIDER_OUT =
            TEST_FUNCTIONS.register("glazed_lamp_keeps_spider_out", () -> GlazedLampGameTests::glazedLampKeepsSpiderOut);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_LAMP_UNLIT_LETS_SPIDER_IN =
            TEST_FUNCTIONS.register("glazed_lamp_unlit_lets_spider_in", () -> GlazedLampGameTests::glazedLampUnlitLetsSpiderIn);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_LAMP_MOVES_MOB_INSIDE_OUT =
            TEST_FUNCTIONS.register("glazed_lamp_moves_mob_inside_out", () -> GlazedLampGameTests::glazedLampMovesMobInsideOut);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SUNFIRE_LAMP_RIGHT_CLICK_TOGGLES =
            TEST_FUNCTIONS.register("sunfire_lamp_right_click_toggles", () -> GlazedLampGameTests::sunfireLampRightClickToggles);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SUNFIRE_LAMP_BURNS_UNDEAD_AT_NIGHT =
            TEST_FUNCTIONS.register("sunfire_lamp_burns_undead_at_night", () -> GlazedLampGameTests::sunfireLampBurnsUndeadAtNight);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_LAMP_UNLIT_DOES_NOT_REPEL =
            TEST_FUNCTIONS.register("glazed_lamp_unlit_does_not_repel", () -> GlazedLampGameTests::glazedLampUnlitDoesNotRepel);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_LAMP_WITHOUT_GLEAM_DOES_NOT_REPEL =
            TEST_FUNCTIONS.register("glazed_lamp_without_gleam_does_not_repel", () -> GlazedLampGameTests::glazedLampWithoutGleamDoesNotRepel);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_LAMP_DOES_NOT_REPEL_TAGGED_OR_PASSIVE_MOBS =
            TEST_FUNCTIONS.register("glazed_lamp_does_not_repel_tagged_or_passive_mobs", () -> GlazedLampGameTests::glazedLampDoesNotRepelTaggedOrPassiveMobs);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_LAMP_DOES_NOT_PUSH_RIDERS =
            TEST_FUNCTIONS.register("glazed_lamp_does_not_push_riders", () -> GlazedLampGameTests::glazedLampDoesNotPushRiders);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_LAMP_DOES_NOT_DEFLECT_ARROWS =
            TEST_FUNCTIONS.register("glazed_lamp_does_not_deflect_arrows", () -> GlazedLampGameTests::glazedLampDoesNotDeflectArrows);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_LAMP_DOES_NOT_PUSH_PLAYERS =
            TEST_FUNCTIONS.register("glazed_lamp_does_not_push_players", () -> GlazedLampGameTests::glazedLampDoesNotPushPlayers);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_LAMP_REPEL_HANDLES_MOB_AT_THE_CENTRE =
            TEST_FUNCTIONS.register("glazed_lamp_repel_handles_mob_at_the_centre", () -> GlazedLampGameTests::glazedLampRepelHandlesMobAtTheCentre);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SUNFIRE_LAMP_BURNS_UNDEAD_IN_RANGE =
            TEST_FUNCTIONS.register("sunfire_lamp_burns_undead_in_range", () -> GlazedLampGameTests::sunfireLampBurnsUndeadInRange);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_LAMP_EXALTED_ASH_DOES_NOT_BURN_UNDEAD =
            TEST_FUNCTIONS.register("glazed_lamp_exalted_ash_does_not_burn_undead", () -> GlazedLampGameTests::glazedLampExaltedAshDoesNotBurnUndead);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SUNFIRE_LAMP_HELMET_PROTECTS =
            TEST_FUNCTIONS.register("sunfire_lamp_helmet_protects", () -> GlazedLampGameTests::sunfireLampHelmetProtects);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SUNFIRE_LAMP_UNLIT_DOES_NOT_BURN =
            TEST_FUNCTIONS.register("sunfire_lamp_unlit_does_not_burn", () -> GlazedLampGameTests::sunfireLampUnlitDoesNotBurn);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SUNFIRE_LAMP_POWERS_COLLECTOR_AND_GLAZED_LAMP_DOES_NOT =
            TEST_FUNCTIONS.register("sunfire_lamp_powers_collector_and_glazed_lamp_does_not", () -> GlazedLampGameTests::sunfireLampPowersCollectorAndGlazedLampDoesNot);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SUNFIRE_LAMP_OVERRIDES_SKY_AND_UPDATES_ON_EVENTS =
            TEST_FUNCTIONS.register("sunfire_lamp_overrides_sky_and_updates_on_events", () -> GlazedLampGameTests::sunfireLampOverridesSkyAndUpdatesOnEvents);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SUNFIRE_LAMP_OVERRIDES_NIGHT_SKY =
            TEST_FUNCTIONS.register("sunfire_lamp_overrides_night_sky", () -> GlazedLampGameTests::sunfireLampOverridesNightSky);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_LAMP_NAMES_BY_TYPE =
            TEST_FUNCTIONS.register("glazed_lamp_names_by_type", () -> GlazedLampGameTests::glazedLampNamesByType);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_LAMP_TOOLTIP_BY_TYPE =
            TEST_FUNCTIONS.register("glazed_lamp_tooltip_by_type", () -> GlazedLampGameTests::glazedLampTooltipByType);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_LAMP_ANVIL_NAME_WINS =
            TEST_FUNCTIONS.register("glazed_lamp_anvil_name_wins", () -> GlazedLampGameTests::glazedLampAnvilNameWins);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_LAMP_PICK_NAMES_PLACED_LAMP =
            TEST_FUNCTIONS.register("glazed_lamp_pick_names_placed_lamp", () -> GlazedLampGameTests::glazedLampPickNamesPlacedLamp);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLAZED_LAMP_KEEPS_TYPE_WHEN_BROKEN_AND_PICKED_UP =
            TEST_FUNCTIONS.register("glazed_lamp_keeps_type_when_broken_and_picked_up", () -> GlazedLampGameTests::glazedLampKeepsTypeWhenBrokenAndPickedUp);

    // --- Kiln boost of the Ash lamps on the timed alchemy ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KILN_BOOST_SPEEDS_UP_DRYING_SLAB =
            TEST_FUNCTIONS.register("kiln_boost_speeds_up_drying_slab", () -> KilnBoostGameTests::kilnBoostSpeedsUpDryingSlab);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KILN_BOOST_SPEEDS_UP_LIBATION_SLAB =
            TEST_FUNCTIONS.register("kiln_boost_speeds_up_libation_slab", () -> KilnBoostGameTests::kilnBoostSpeedsUpLibationSlab);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KILN_BOOST_SPEEDS_UP_WABET_BASIN =
            TEST_FUNCTIONS.register("kiln_boost_speeds_up_wabet_basin", () -> KilnBoostGameTests::kilnBoostSpeedsUpWabetBasin);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KILN_BOOST_SPEEDS_UP_STEEPING_JAR =
            TEST_FUNCTIONS.register("kiln_boost_speeds_up_steeping_jar", () -> KilnBoostGameTests::kilnBoostSpeedsUpSteepingJar);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KILN_BOOST_SPEEDS_UP_NATRON_BED =
            TEST_FUNCTIONS.register("kiln_boost_speeds_up_natron_bed", () -> KilnBoostGameTests::kilnBoostSpeedsUpNatronBed);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KILN_BOOST_SPEEDS_UP_ALEMBIC =
            TEST_FUNCTIONS.register("kiln_boost_speeds_up_alembic", () -> KilnBoostGameTests::kilnBoostSpeedsUpAlembic);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KILN_BOOST_SPEEDS_UP_IMBUING_TROUGH_IMBUING =
            TEST_FUNCTIONS.register("kiln_boost_speeds_up_imbuing_trough_imbuing", () -> KilnBoostGameTests::kilnBoostSpeedsUpImbuingTroughImbuing);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KILN_BOOST_SPEEDS_UP_IMBUING_TROUGH_CRYSTALLISATION =
            TEST_FUNCTIONS.register("kiln_boost_speeds_up_imbuing_trough_crystallisation", () -> KilnBoostGameTests::kilnBoostSpeedsUpImbuingTroughCrystallisation);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KILN_BOOST_STACKS_LAMPS_BY_SUM =
            TEST_FUNCTIONS.register("kiln_boost_stacks_lamps_by_sum", () -> KilnBoostGameTests::kilnBoostStacksLampsBySum);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KILN_BOOST_CAPS_AT_TWICE =
            TEST_FUNCTIONS.register("kiln_boost_caps_at_twice", () -> KilnBoostGameTests::kilnBoostCapsAtTwice);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KILN_BOOST_NEEDS_LIT_LAMP =
            TEST_FUNCTIONS.register("kiln_boost_needs_lit_lamp", () -> KilnBoostGameTests::kilnBoostNeedsLitLamp);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KILN_BOOST_STOPS_WHEN_LAMP_IS_REMOVED =
            TEST_FUNCTIONS.register("kiln_boost_stops_when_lamp_is_removed", () -> KilnBoostGameTests::kilnBoostStopsWhenLampIsRemoved);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KILN_BOOST_DOES_NOT_REPLACE_DARKNESS =
            TEST_FUNCTIONS.register("kiln_boost_does_not_replace_darkness", () -> KilnBoostGameTests::kilnBoostDoesNotReplaceDarkness);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KILN_BOOST_LOOKS_AT_AT_MOST_FOUR_CHUNKS =
            TEST_FUNCTIONS.register("kiln_boost_looks_at_at_most_four_chunks", () -> KilnBoostGameTests::kilnBoostLooksAtAtMostFourChunks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KILN_BOOST_DOES_NOT_REPLACE_DARKNESS_IN_BASIN =
            TEST_FUNCTIONS.register("kiln_boost_does_not_replace_darkness_in_basin", () -> KilnBoostGameTests::kilnBoostDoesNotReplaceDarknessInBasin);

    // --- Principle gauge ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GAUGE_FILLED_PHIAL_SETS_FILTER_SNEAK_EMPTY_CLEARS =
            TEST_FUNCTIONS.register("gauge_filled_phial_sets_filter_sneak_empty_clears", () -> GaugeGameTests::filledPhialSetsFilterSneakEmptyClears);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GAUGE_SNEAK_CLEAR_WITH_ITEM_IN_OFFHAND =
            TEST_FUNCTIONS.register("gauge_sneak_clear_with_item_in_offhand", () -> GaugeGameTests::sneakClearWithItemInOffhand);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GAUGE_SIGNAL_FILL_LEVEL_AND_FILTER_SHARE =
            TEST_FUNCTIONS.register("gauge_signal_fill_level_and_filter_share", () -> GaugeGameTests::signalFillLevelAndFilterShare);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GAUGE_EMPTY_HAND_OPENS_MENU_AND_SETS_OR_CLEARS_FILTER =
            TEST_FUNCTIONS.register("gauge_empty_hand_opens_menu_and_sets_or_clears_filter", () -> GaugeGameTests::emptyHandOpensMenuAndSetsOrClearsFilter);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GAUGE_HELD_ITEM_OPENS_MENU_AND_STORES_FILTER =
            TEST_FUNCTIONS.register("gauge_held_item_opens_menu_and_stores_filter", () -> GaugeGameTests::heldItemOpensMenuAndStoresFilter);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GAUGE_PRINCIPLE_GROUPING_AND_SEARCH_FILTER =
            TEST_FUNCTIONS.register("gauge_principle_grouping_and_search_filter", () -> GaugeGameTests::principleGroupingAndSearchFilter);

    // --- Sherds ---
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHERD_EVERY_SHERD_HAS_AN_OFFERING =
            TEST_FUNCTIONS.register("sherd_every_sherd_has_an_offering", () -> SherdGameTests::everySherdHasAnOffering);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHERD_CHAINS_ARE_UNIQUE =
            TEST_FUNCTIONS.register("sherd_chains_are_unique", () -> SherdGameTests::sherdChainsAreUnique);

    // --- Readings ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> READINGS_READ_RECORDS_TAG_EQUIVALENTS =
            TEST_FUNCTIONS.register("readings_read_records_tag_equivalents", () -> ReadingsGameTests::readRecordsTagEquivalents);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> READINGS_EQUIVALENTS_NEED_THE_SAME_OFFERING =
            TEST_FUNCTIONS.register("readings_equivalents_need_the_same_offering", () -> ReadingsGameTests::equivalentsNeedTheSameOffering);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> READINGS_READ_REFUSES_PROFANE =
            TEST_FUNCTIONS.register("readings_read_refuses_profane", () -> ReadingsGameTests::readRefusesProfane);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> READINGS_CREATIVE_RECORDS_NOTHING =
            TEST_FUNCTIONS.register("readings_creative_records_nothing", () -> ReadingsGameTests::creativeRecordsNothing);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> READINGS_KNOWN_CHAINS_FOLLOW_READINGS =
            TEST_FUNCTIONS.register("readings_known_chains_follow_readings", () -> ReadingsGameTests::knownChainsFollowReadings);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> READINGS_DATA_ROUND_TRIPS =
            TEST_FUNCTIONS.register("readings_data_round_trips", () -> ReadingsGameTests::readingsDataRoundTrips);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> READINGS_DATA_WITHOUT_SPENT_LOADS =
            TEST_FUNCTIONS.register("readings_data_without_spent_loads", () -> ReadingsGameTests::readingsDataWithoutSpentChainsLoads);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> READINGS_HAND_PLACED_DISSOLVE_READS_FOR_OWNER =
            TEST_FUNCTIONS.register("readings_hand_placed_dissolve_reads_for_owner", () -> ReadingsGameTests::handPlacedDissolveReadsForOwner);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> READINGS_HOPPER_FED_DISSOLVE_READS_NOTHING =
            TEST_FUNCTIONS.register("readings_hopper_fed_dissolve_reads_nothing", () -> ReadingsGameTests::hopperFedDissolveReadsNothing);

    // --- Sight ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_READ_NEEDS_SIGHT =
            TEST_FUNCTIONS.register("sight_read_needs_sight", () -> SightGameTests::readNeedsSight);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_READ_SLOT_OF_OPEN_MENU =
            TEST_FUNCTIONS.register("sight_read_slot_of_open_menu", () -> SightGameTests::readSlotOfOpenMenu);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_READ_REFUSES_OTHER_CONTAINER =
            TEST_FUNCTIONS.register("sight_read_refuses_other_container", () -> SightGameTests::readRefusesOtherContainer);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_READ_REFUSES_BAD_SLOT =
            TEST_FUNCTIONS.register("sight_read_refuses_bad_slot", () -> SightGameTests::readRefusesBadSlot);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_READ_REFUSES_PROFANE_SLOT =
            TEST_FUNCTIONS.register("sight_read_refuses_profane_slot", () -> SightGameTests::readRefusesProfaneSlot);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_READ_NEAR_BLOCK =
            TEST_FUNCTIONS.register("sight_read_near_block", () -> SightGameTests::readNearBlock);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_READ_REFUSES_FAR_BLOCK =
            TEST_FUNCTIONS.register("sight_read_refuses_far_block", () -> SightGameTests::readRefusesFarBlock);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_READ_NEAR_ITEM_ENTITY =
            TEST_FUNCTIONS.register("sight_read_near_item_entity", () -> SightGameTests::readNearItemEntity);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_READ_REFUSES_FAR_ENTITY =
            TEST_FUNCTIONS.register("sight_read_refuses_far_entity", () -> SightGameTests::readRefusesFarEntity);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_MESSAGE_READS_OPEN_SLOT =
            TEST_FUNCTIONS.register("sight_message_reads_open_slot", () -> SightGameTests::messageReadsOpenSlot);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_KOHL_GLEAM_GRANTS_NIGHT_VISION =
            TEST_FUNCTIONS.register("sight_kohl_gleam_grants_night_vision", () -> SightGameTests::kohlGleamGrantsNightVision);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_KOHL_WITHOUT_EXTRA_LINKS_GRANTS_ONLY_SIGHT =
            TEST_FUNCTIONS.register("sight_kohl_without_extra_links_grants_only_sight", () -> SightGameTests::kohlWithoutExtraLinksGrantsOnlySight);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_CRUDE_KOHL_GRANTS_ONLY_SIGHT =
            TEST_FUNCTIONS.register("sight_crude_kohl_grants_only_sight", () -> SightGameTests::crudeKohlGrantsOnlySight);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_KOHL_SAP_EXTENDS_BLOCK_REACH =
            TEST_FUNCTIONS.register("sight_kohl_sap_extends_block_reach", () -> SightGameTests::kohlSapExtendsBlockReach);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_KOHL_SAP_EXTENDS_ENTITY_REACH =
            TEST_FUNCTIONS.register("sight_kohl_sap_extends_entity_reach", () -> SightGameTests::kohlSapExtendsEntityReach);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_KOHL_PERKS_CLEAR_WHEN_SIGHT_ENDS =
            TEST_FUNCTIONS.register("sight_kohl_perks_clear_when_sight_ends", () -> SightGameTests::kohlPerksClearWhenSightEnds);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_KOHL_PERKS_EXPIRE_WITH_SIGHT =
            TEST_FUNCTIONS.register("sight_kohl_perks_expire_with_sight", () -> SightGameTests::kohlPerksExpireWithSight);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_KOHL_PERK_REACH_AND_RADIUS_SCALE =
            TEST_FUNCTIONS.register("sight_kohl_perk_reach_and_radius_scale", () -> SightGameTests::kohlPerkReachAndRadiusScale);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_ORE_SENSE_FINDS_ORES_WITHIN_RADIUS =
            TEST_FUNCTIONS.register("sight_ore_sense_finds_ores_within_radius", () -> SightGameTests::oreSenseFindsOresWithinRadius);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_ORE_SENSE_FINDS_ORES_ACROSS_MIXED_SECTIONS =
            TEST_FUNCTIONS.register("sight_ore_sense_finds_ores_across_mixed_sections", () -> SightGameTests::oreSenseFindsOresAcrossMixedSections);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_ORE_SENSE_SCANNER_STAGGERS_ACROSS_TICKS =
            TEST_FUNCTIONS.register("sight_ore_sense_scanner_staggers_across_ticks", () -> SightGameTests::oreSenseScannerStaggersAcrossTicks);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_ORE_SENSE_KEEPS_ONLY_NEAREST_ORES =
            TEST_FUNCTIONS.register("sight_ore_sense_keeps_only_nearest_ores", () -> SightGameTests::oreSenseKeepsOnlyNearestOres);

    // --- Sight preview ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_PREVIEW_FAVOURS_FIRST_FOCUS =
            TEST_FUNCTIONS.register("sight_preview_favours_first_focus", () -> SightPreviewGameTests::leanFavoursTheFirstFocusWithoutAGap);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_PREVIEW_PICKS_EXACT_GAP =
            TEST_FUNCTIONS.register("sight_preview_picks_exact_gap", () -> SightPreviewGameTests::leanPicksTheExactGap);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_PREVIEW_PICKS_TWIN_OVER_KIN =
            TEST_FUNCTIONS.register("sight_preview_picks_twin_over_kin", () -> SightPreviewGameTests::leanPicksTheTwinOverKin);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_PREVIEW_EMPTY_FOCUS =
            TEST_FUNCTIONS.register("sight_preview_empty_focus", () -> SightPreviewGameTests::emptyFocusGivesNoLean);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_PREVIEW_SITE_TABLES =
            TEST_FUNCTIONS.register("sight_preview_site_tables", () -> SightPreviewGameTests::siteTablesMapToTheirProfiles);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_PREVIEW_REFUSED_WITHOUT_SIGHT =
            TEST_FUNCTIONS.register("sight_preview_refused_without_sight", () -> SightPreviewGameTests::previewIsRefusedWithoutSight);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_PREVIEW_LEANS_TOWARD_SITE =
            TEST_FUNCTIONS.register("sight_preview_leans_toward_site", () -> SightPreviewGameTests::previewLeansTowardTheSiteWithSight);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_PREVIEW_REFUSES_FAR_AND_PLAIN =
            TEST_FUNCTIONS.register("sight_preview_refuses_far_and_plain", () -> SightPreviewGameTests::previewRefusesFarAndPlainBlocks);

    // --- Sight glint ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_GLINT_EXPOSED_GLINTS_ABOVE_ITSELF =
            TEST_FUNCTIONS.register("sight_glint_exposed_glints_above_itself", () -> SightGlintGameTests::exposedSuspiciousBlockGlintsAboveItself);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_GLINT_ONE_AND_TWO_COVER_GLINT =
            TEST_FUNCTIONS.register("sight_glint_one_and_two_cover_glint", () -> SightGlintGameTests::oneAndTwoBlocksOfCoverGlintOnTheSurface);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_GLINT_THREE_COVER_DOES_NOT_GLINT =
            TEST_FUNCTIONS.register("sight_glint_three_cover_does_not_glint", () -> SightGlintGameTests::threeBlocksOfCoverDoNotGlint);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_GLINT_PLAIN_BLOCK_NEVER_GLINTS =
            TEST_FUNCTIONS.register("sight_glint_plain_block_never_glints", () -> SightGlintGameTests::plainBlockNeverGlints);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_GLINT_TAG_HOLDS_SUSPICIOUS_BLOCKS =
            TEST_FUNCTIONS.register("sight_glint_tag_holds_suspicious_blocks", () -> SightGlintGameTests::glintTagHoldsSuspiciousSandAndGravel);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_GLINT_SCAN_FINDS_SUSPICIOUS_ACROSS_MIXED_SECTIONS =
            TEST_FUNCTIONS.register("sight_glint_scan_finds_suspicious_across_mixed_sections", () -> SightGlintGameTests::glintScanFindsSuspiciousAcrossMixedSections);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_GLINT_SPARKLE_SLOTS_ON_SHELL =
            TEST_FUNCTIONS.register("sight_glint_sparkle_slots_in_cube", () -> SightGlintGameTests::sparkleSlotsSitInTheCube);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_GLINT_SPARKLE_DETERMINISTIC_PER_BLOCK =
            TEST_FUNCTIONS.register("sight_glint_sparkle_deterministic_per_block", () -> SightGlintGameTests::sparkleSlotsAreDeterministicPerBlock);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_GLINT_SPARKLE_STAGGER_AND_LOOP =
            TEST_FUNCTIONS.register("sight_glint_sparkle_stagger_and_loop", () -> SightGlintGameTests::sparkleSlotsStaggerAndLoop);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SIGHT_GLINT_SPARKLE_ENVELOPE =
            TEST_FUNCTIONS.register("sight_glint_sparkle_envelope", () -> SightGlintGameTests::sparkleEnvelopeTwinklesInAndOut);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SLAB_QUEUE_KEEPS_INSERTION_ORDER_ACROSS_OWNERS =
            TEST_FUNCTIONS.register("slab_queue_keeps_insertion_order_across_owners", () -> ReadingsGameTests::queueKeepsInsertionOrderAcrossOwners);

    // --- Alchemy ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ALCHEMY_SLAB_DISSOLVES_FRONT_FIRST =
            TEST_FUNCTIONS.register("alchemy_slab_dissolves_front_first", () -> AlchemyGameTests::slabDissolvesFrontFirst);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ALCHEMY_SLAB_DISSOLVES_COAL_FIRST =
            TEST_FUNCTIONS.register("alchemy_slab_dissolves_coal_first", () -> AlchemyGameTests::slabDissolvesCoalFirst);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ALCHEMY_SLAB_QUEUE_MERGES_ONLY_INTO_LAST_STACK =
            TEST_FUNCTIONS.register("alchemy_slab_queue_merges_only_into_last_stack", () -> AlchemyGameTests::slabQueueMergesOnlyIntoLastStack);


    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ALCHEMY_SLAB_WAITS_FOR_WATER =
            TEST_FUNCTIONS.register("alchemy_slab_waits_for_water", () -> AlchemyGameTests::slabWaitsForWater);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ALCHEMY_CREATIVE_BREAK_DROPS_FILLED_SLAB =
            TEST_FUNCTIONS.register("alchemy_creative_break_drops_filled_slab", () -> AlchemyGameTests::creativeBreakDropsFilledSlab);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ALCHEMY_CREATIVE_BREAK_DROPS_NOTHING_FROM_EMPTY_SLAB =
            TEST_FUNCTIONS.register("alchemy_creative_break_drops_nothing_from_empty_slab", () -> AlchemyGameTests::creativeBreakDropsNothingFromEmptySlab);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ALCHEMY_BASIN_UNIONS_IN_LIGHT =
            TEST_FUNCTIONS.register("alchemy_basin_unions_in_light", () -> AlchemyGameTests::basinUnionsInLight);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ALCHEMY_BASIN_IDLES_IN_DARKNESS =
            TEST_FUNCTIONS.register("alchemy_basin_idles_in_darkness", () -> AlchemyGameTests::basinIdlesInDarkness);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ALCHEMY_STEEPING_JAR_UNIONS_IN_DARKNESS =
            TEST_FUNCTIONS.register("alchemy_steeping_jar_unions_in_darkness", () -> AlchemyGameTests::steepingJarUnionsInDarkness);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ALCHEMY_STEEPING_JAR_UNIONS_LEAVES_INTO_UNGUENT =
            TEST_FUNCTIONS.register("alchemy_steeping_jar_unions_leaves_into_unguent", () -> AlchemyGameTests::leavesUnionIntoUnguentInSteepingJar);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ALCHEMY_ALEMBIC_DISTILLS =
            TEST_FUNCTIONS.register("alchemy_alembic_distills", () -> AlchemyGameTests::alembicDistills);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ALCHEMY_NATRON_BED_PURIFIES_INTO_BYPRODUCT =
            TEST_FUNCTIONS.register("alchemy_natron_bed_purifies_into_byproduct", () -> AlchemyGameTests::natronBedPurifiesIntoByproduct);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ALCHEMY_NATRON_BED_LOSES_BYPRODUCT_WITHOUT_DREGS_JAR =
            TEST_FUNCTIONS.register("alchemy_natron_bed_loses_byproduct_without_dregs_jar", () -> AlchemyGameTests::natronBedLosesByproductWithoutDregsJar);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ALCHEMY_DREGS_JAR_REFUSES_OTHER_CHAIN =
            TEST_FUNCTIONS.register("alchemy_dregs_jar_refuses_other_chain", () -> AlchemyGameTests::dregsJarRefusesOtherChain);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_LINE_CARRIES_TO_FAR_EXIT =
            TEST_FUNCTIONS.register("channel_line_carries_to_far_exit", () -> ChannelGameTests::channelLineCarriesToFarExit);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_CORNER_CARRIES_TO_EXIT =
            TEST_FUNCTIONS.register("channel_corner_carries_to_exit", () -> ChannelGameTests::channelCornerCarriesToExit);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_JUNCTION_SPLITS_TO_TWO_EXITS =
            TEST_FUNCTIONS.register("channel_junction_splits_to_two_exits", () -> ChannelGameTests::channelJunctionSplitsToTwoExits);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_SEALED_SIDE_STOPS_FLOW =
            TEST_FUNCTIONS.register("channel_sealed_side_stops_flow", () -> ChannelGameTests::channelSealedSideStopsFlow);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_DIFFERENT_CHAINS_DO_NOT_MIX =
            TEST_FUNCTIONS.register("channel_different_chains_do_not_mix", () -> ChannelGameTests::channelDifferentChainsDoNotMix);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_EXIT_FOLLOWS_BLOCK_BELOW =
            TEST_FUNCTIONS.register("channel_exit_follows_block_below", () -> ChannelGameTests::channelExitFollowsBlockBelow);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_PLACED_BY_ITEM_CONNECTS_SIDEWAYS =
            TEST_FUNCTIONS.register("channel_placed_by_item_connects_sideways", () -> ChannelGameTests::channelPlacedByItemConnectsSideways);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_SEALED_SIDE_HAS_PLUG =
            TEST_FUNCTIONS.register("channel_sealed_side_has_plug", () -> ChannelGameTests::channelSealedSideHasPlug);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_TWO_PAIR_SEALED_RUN_KEEPS_SEAL =
            TEST_FUNCTIONS.register("channel_two_pair_sealed_run_keeps_seal", () -> ChannelGameTests::channelTwoPairSealedRunKeepsSeal);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_THREE_PAIR_SEALED_RUN_BECOMES_PARTED =
            TEST_FUNCTIONS.register("channel_three_pair_sealed_run_becomes_parted", () -> ChannelGameTests::channelThreePairSealedRunBecomesParted);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_PARTED_RUN_REVERTS_WHEN_MIDDLE_PAIR_OPENS =
            TEST_FUNCTIONS.register("channel_parted_run_reverts_when_middle_pair_opens", () -> ChannelGameTests::channelPartedRunRevertsWhenMiddlePairOpens);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_PARTED_RUN_REVERTS_WHEN_END_PAIR_OPENS =
            TEST_FUNCTIONS.register("channel_parted_run_reverts_when_end_pair_opens", () -> ChannelGameTests::channelPartedRunRevertsWhenEndPairOpens);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_PARTED_SIDE_STOPS_FLOW =
            TEST_FUNCTIONS.register("channel_parted_side_stops_flow", () -> ChannelGameTests::channelPartedSideStopsFlow);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_SNEAK_USE_TOGGLES_SIDE =
            TEST_FUNCTIONS.register("channel_sneak_use_toggles_side", () -> ChannelGameTests::channelSneakUseTogglesSide);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_TAP_FEEDS_EXIT_STRAIGHT_DOWN =
            TEST_FUNCTIONS.register("channel_tap_feeds_exit_straight_down", () -> ChannelGameTests::channelTapFeedsExitStraightDown);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_HOLDS_WHEN_RECEIVER_REFUSES =
            TEST_FUNCTIONS.register("channel_holds_when_receiver_refuses", () -> ChannelGameTests::channelHoldsWhenReceiverRefuses);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_REFUSES_OTHER_CHAIN_AND_HOLDS =
            TEST_FUNCTIONS.register("channel_refuses_other_chain_and_holds", () -> ChannelGameTests::channelRefusesOtherChainAndHolds);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_IGNORES_EMPTY_CLAY_PHIAL =
            TEST_FUNCTIONS.register("channel_ignores_empty_clay_phial", () -> ChannelGameTests::channelIgnoresEmptyClayPhial);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_IGNORES_FILLED_CLAY_PHIAL =
            TEST_FUNCTIONS.register("channel_ignores_filled_clay_phial", () -> ChannelGameTests::channelIgnoresFilledClayPhial);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_IGNORES_NATRON_SPONGE =
            TEST_FUNCTIONS.register("channel_ignores_natron_sponge", () -> ChannelGameTests::channelIgnoresNatronSponge);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_SAVE_ROUND_TRIP_KEEPS_CONTENTS =
            TEST_FUNCTIONS.register("channel_save_round_trip_keeps_contents", () -> ChannelGameTests::channelSaveRoundTripKeepsContents);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_KEEPS_DRAIN_COLOUR_ACROSS_SAVE =
            TEST_FUNCTIONS.register("channel_keeps_drain_colour_across_save", () -> ChannelGameTests::channelKeepsDrainColourAcrossSave);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_BREAK_KEEPS_CONTENTS =
            TEST_FUNCTIONS.register("channel_break_keeps_contents", () -> ChannelGameTests::channelBreakKeepsContents);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIFT_DELIVERS_TO_DOWNSTREAM_EXIT =
            TEST_FUNCTIONS.register("lift_delivers_to_downstream_exit", () -> LiftGameTests::liftDeliversToDownstreamExit);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIFT_SPLITS_AT_DIFFERENT_HEIGHTS =
            TEST_FUNCTIONS.register("lift_splits_at_different_heights", () -> LiftGameTests::liftSplitsToOutletsAtDifferentHeights);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIFT_SKIPS_OUTLETS_ABOVE_EIGHTH_RISER =
            TEST_FUNCTIONS.register("lift_skips_outlets_above_eighth_riser", () -> LiftGameTests::liftSkipsOutletsAboveEighthRiser);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIFT_TOP_OUTPUT_FILLS_VESSEL_ABOVE =
            TEST_FUNCTIONS.register("lift_top_output_fills_vessel_above", () -> LiftGameTests::liftTopOutputFillsVesselAbove);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIFT_WITHOUT_FUEL_DOES_NOT_MOVE =
            TEST_FUNCTIONS.register("lift_without_fuel_does_not_move", () -> LiftGameTests::liftWithoutFuelDoesNotMove);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIFT_FUEL_BURNS_ONLY_WHILE_MOVING =
            TEST_FUNCTIONS.register("lift_fuel_burns_only_while_moving", () -> LiftGameTests::liftFuelBurnsOnlyWhileMoving);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIFT_REDSTONE_PAUSES_IT =
            TEST_FUNCTIONS.register("lift_redstone_pauses_it", () -> LiftGameTests::liftRedstonePausesIt);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIFT_REFUSES_OTHER_CHAIN =
            TEST_FUNCTIONS.register("lift_refuses_other_chain", () -> LiftGameTests::liftRefusesOtherChain);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIFT_PLACED_FROM_ITEM_IS_UNLIT_AT_ONCE =
            TEST_FUNCTIONS.register("lift_placed_from_item_is_unlit_at_once", () -> LiftGameTests::liftPlacedFromItemIsUnlitAtOnce);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RISER_PLACED_FROM_ITEM_IS_SETTLED_AT_ONCE =
            TEST_FUNCTIONS.register("riser_placed_from_item_is_settled_at_once", () -> LiftGameTests::riserPlacedFromItemIsSettledAtOnce);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIFT_SKIPS_REFUSING_OUTLET =
            TEST_FUNCTIONS.register("lift_skips_refusing_outlet", () -> LiftGameTests::liftSkipsRefusingOutlet);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIFT_IGNORES_STALE_OUTLET_BESIDE_AIR =
            TEST_FUNCTIONS.register("lift_ignores_stale_outlet_beside_air", () -> LiftGameTests::liftIgnoresStaleOutletBesideAir);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHANNEL_DEFAULT_STATE_IS_SETTLED =
            TEST_FUNCTIONS.register("channel_default_state_is_settled", () -> ChannelGameTests::channelDefaultStateIsSettled);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIFT_SKIPS_LOOPING_OUTLET_AND_RECOVERS =
            TEST_FUNCTIONS.register("lift_skips_looping_outlet_and_recovers", () -> LiftGameTests::liftSkipsLoopingOutletAndRecovers);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IMBUING_QUICKENED_CLAY_CONSUMES_EXACT_KA =
            TEST_FUNCTIONS.register("imbuing_quickened_clay_consumes_exact_ka", () -> ImbuingGameTests::imbuingQuickenedClayConsumesExactKa);

    // --- Meridian ---
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_OPTIC_AIM_SNAPS_AND_LOCKS =
            TEST_FUNCTIONS.register("meridian_optic_aim_snaps_and_locks", () -> MeridianGameTests::opticAimSnapsAndLocks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_OPTIC_EMPTY_HAND_LEVEL_AND_PITCH_STEPS =
            TEST_FUNCTIONS.register("meridian_optic_empty_hand_level_and_pitch_steps", () -> MeridianGameTests::opticEmptyHandKeepsLevelAndPitchSteps);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_STYLUS_AUTO_AIMS_AT_TARGET_OPTIC_AND_DAIS =
            TEST_FUNCTIONS.register("meridian_stylus_auto_aims_at_target_optic_and_dais", () -> MeridianGameTests::stylusAutoAimsAtTargetOpticAndDais);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_CHAIN_ROUTING_SOLAR_CRAFT =
            TEST_FUNCTIONS.register("meridian_chain_routing_solar_craft", () -> MeridianGameTests::chainRoutingSolarCraft);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_LUNAR_SETUP_CRAFTS_SHARED_RECIPE =
            TEST_FUNCTIONS.register("meridian_lunar_setup_crafts_shared_recipe_with_dark_discount", () -> MeridianGameTests::lunarSetupCraftsSharedRecipeWithDarkDiscount);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_WRONG_ITEM_ORDER_REFUSES_RECIPE =
            TEST_FUNCTIONS.register("meridian_wrong_item_order_refuses_recipe", () -> MeridianGameTests::wrongItemOrderRefusesRecipe);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_SYMMETRY_AND_OBELISKS_IMPROVE_MAAT =
            TEST_FUNCTIONS.register("meridian_symmetry_and_obelisks_improve_maat", () -> MeridianGameTests::symmetryAndObelisksImproveMaat);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_REFRACTION_SLIP_STALLS_AND_RESUMES =
            TEST_FUNCTIONS.register("meridian_refraction_slip_stalls_and_resumes_when_reaimed", () -> MeridianGameTests::refractionSlipStallsAndResumesWhenReaimed);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_DAIS_BALANCE_SYNCS_THROUGH_UPDATE_TAG =
            TEST_FUNCTIONS.register("meridian_dais_balance_syncs_through_update_tag", () -> MeridianGameTests::daisBalanceSyncsThroughUpdateTag);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_RAY_STRAIGHT_LINE_THROUGH_TWO_INGREDIENTS_FAILS =
            TEST_FUNCTIONS.register("meridian_ray_straight_line_through_two_ingredients_fails", () -> MeridianRayGameTests::straightLineThroughTwoIngredientsFails);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_RAY_LAST_INGREDIENT_STRAIGHT_TO_DAIS_FAILS =
            TEST_FUNCTIONS.register("meridian_ray_last_ingredient_straight_to_dais_fails", () -> MeridianRayGameTests::lastIngredientStraightToDaisFails);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_RAY_STRAIGHT_MIRROR_DOES_NOT_COUNT =
            TEST_FUNCTIONS.register("meridian_ray_straight_mirror_does_not_count", () -> MeridianRayGameTests::straightMirrorDoesNotCount);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_RAY_ADJACENT_NODES_FAIL =
            TEST_FUNCTIONS.register("meridian_ray_adjacent_nodes_fail", () -> MeridianRayGameTests::adjacentNodesFail);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_RAY_DIAGONAL_ADJACENT_NODES_FAIL =
            TEST_FUNCTIONS.register("meridian_ray_diagonal_adjacent_nodes_fail", () -> MeridianRayGameTests::diagonalAdjacentNodesFail);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_RAY_ONE_BLOCK_GAP_WORKS =
            TEST_FUNCTIONS.register("meridian_ray_one_block_gap_works", () -> MeridianRayGameTests::oneBlockGapWorks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_RAY_ONE_RAY_CANNOT_SERVE_TWO_PHASES =
            TEST_FUNCTIONS.register("meridian_ray_one_ray_cannot_serve_two_phases", () -> MeridianRayGameTests::oneRayCannotServeTwoPhases);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_RAY_TWO_PHASE_SPLITTER_CRAFTS =
            TEST_FUNCTIONS.register("meridian_ray_two_phase_splitter_crafts", () -> MeridianRayGameTests::twoPhaseSplitterCrafts);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_RAY_TWO_PHASE_SEPARATE_COLLECTORS_CRAFTS =
            TEST_FUNCTIONS.register("meridian_ray_two_phase_separate_collectors_crafts", () -> MeridianRayGameTests::twoPhaseSeparateCollectorsCrafts);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_RAY_ASSIGNMENT_ORDER_INDEPENDENT =
            TEST_FUNCTIONS.register("meridian_ray_assignment_order_independent", () -> MeridianRayGameTests::assignmentOrderIndependent);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_RAY_TRUNK_CONTENT_BEFORE_SPLITTER_DOES_NOT_COUNT =
            TEST_FUNCTIONS.register("meridian_ray_trunk_content_before_splitter_does_not_count", () -> MeridianRayGameTests::trunkContentBeforeSplitterDoesNotCount);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_RAY_LOOP_SAFE =
            TEST_FUNCTIONS.register("meridian_ray_loop_safe", () -> MeridianRayGameTests::loopSafe);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_RAY_COMBINER_MERGES_INTO_ONE_RAY =
            TEST_FUNCTIONS.register("meridian_ray_combiner_merges_into_one_ray_and_resets_trunk", () -> MeridianRayGameTests::combinerMergesIntoOneRayAndResetsTrunk);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_RAY_GEOMETRY_ENDPOINTS_PINNED =
            TEST_FUNCTIONS.register("meridian_ray_geometry_endpoints_pinned", () -> MeridianRayGeometryGameTests::endpointsPinned);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_RAY_GEOMETRY_FINITE_DEGENERATE =
            TEST_FUNCTIONS.register("meridian_ray_geometry_finite_degenerate", () -> MeridianRayGeometryGameTests::finiteForDegenerateSegments);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_RAY_GEOMETRY_BOUNDED_VERTICES =
            TEST_FUNCTIONS.register("meridian_ray_geometry_bounded_vertices", () -> MeridianRayGeometryGameTests::boundedVertices);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_RAY_GEOMETRY_MOTION_CONTINUOUS =
            TEST_FUNCTIONS.register("meridian_ray_geometry_motion_continuous", () -> MeridianRayGeometryGameTests::motionContinuous);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_RAY_GEOMETRY_PULSES_TRAVEL =
            TEST_FUNCTIONS.register("meridian_ray_geometry_pulses_travel_from_to", () -> MeridianRayGeometryGameTests::pulsesTravelFromTo);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_RAY_GEOMETRY_INTENSITY =
            TEST_FUNCTIONS.register("meridian_ray_geometry_intensity_width_brightness", () -> MeridianRayGeometryGameTests::intensityDrivesWidthAndBrightness);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_RAY_GEOMETRY_ERROR_FLICKER =
            TEST_FUNCTIONS.register("meridian_ray_geometry_error_flicker", () -> MeridianRayGeometryGameTests::errorFlickerNotOnlyColour);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_OBELISK_FORMS_TRANSITION =
            TEST_FUNCTIONS.register("meridian_obelisk_forms_transition", () -> MeridianObeliskGameTests::formsTransitionAtOneTwoThreeAndFiveHigh);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_OBELISK_BREAKING_MIDDLE =
            TEST_FUNCTIONS.register("meridian_obelisk_breaking_middle_splits_runs", () -> MeridianObeliskGameTests::breakingMiddleSplitsRuns);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_OBELISK_STACK_EXTENDS_WITH_ITEM =
            TEST_FUNCTIONS.register("meridian_obelisk_stack_extends_with_item", () -> MeridianObeliskGameTests::stackExtendsWithSameItem);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_OBELISK_INCOMPLETE_NEUTRAL =
            TEST_FUNCTIONS.register("meridian_obelisk_incomplete_stacks_are_neutral", () -> MeridianObeliskGameTests::incompleteStacksAreNeutral);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_OBELISK_PAIR_EQUAL_HEIGHT_KIND =
            TEST_FUNCTIONS.register("meridian_obelisk_pair_needs_equal_height_and_kind", () -> MeridianObeliskGameTests::pairNeedsEqualHeightAndKind);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_OBELISK_FORMS_BLOCK_BEAMS =
            TEST_FUNCTIONS.register("meridian_obelisk_forms_block_beams", () -> MeridianObeliskGameTests::formsBlockBeams);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MERIDIAN_OBELISK_ITEM_DESCRIPTION =
            TEST_FUNCTIONS.register("meridian_obelisk_item_uses_block_description", () -> MeridianObeliskGameTests::obeliskItemsUseBlockDescriptionId);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IMBUING_PITCH_FROM_CHARCOAL =
            TEST_FUNCTIONS.register("imbuing_pitch_from_charcoal", () -> ImbuingGameTests::imbuingPitchFromCharcoal);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IMBUING_AXIOM_TAKES_FIXED_KA_FROM_RICH_LIBATION =
            TEST_FUNCTIONS.register("imbuing_axiom_takes_fixed_ka_from_rich_libation", () -> ImbuingGameTests::imbuingAxiomTakesFixedKaFromRichLibation);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IMBUING_AXIOM_TAKES_FIXED_KA =
            TEST_FUNCTIONS.register("imbuing_axiom_takes_fixed_ka", () -> ImbuingGameTests::imbuingAxiomTakesFixedKa);

    // --- Axiom effects ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AXIOM_IMBUED_APPLIES_ATTRIBUTES_AND_REMOVAL_RESTORES_THEM =
            TEST_FUNCTIONS.register("axiom_imbued_applies_attributes_and_removal_restores_them", () -> AxiomGameTests::imbuedAxiomAppliesAttributesAndRemovalRestoresThem);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AXIOM_REMOVING_SILT_CLAMPS_HEALTH =
            TEST_FUNCTIONS.register("axiom_removing_silt_clamps_health", () -> AxiomGameTests::removingSiltClampsHealth);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AXIOM_DEATH_DROP_KEEPS_IMBUEMENT =
            TEST_FUNCTIONS.register("axiom_death_drop_keeps_imbuement", () -> AxiomGameTests::deathDropKeepsImbuement);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AXIOM_GOLEM_ITEM_ROUND_TRIP_KEEPS_IMBUEMENT =
            TEST_FUNCTIONS.register("axiom_golem_item_round_trip_keeps_imbuement", () -> AxiomGameTests::golemItemRoundTripKeepsImbuement);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AXIOM_SAP_YIELDS_ONE_UNIT_OF_MAIN_DROP =
            TEST_FUNCTIONS.register("axiom_sap_yields_one_unit_of_main_drop", () -> AxiomGameTests::sapYieldAddsOneUnitOfTheMainDrop);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AXIOM_NO_SAP_NO_EXTRA_DROP =
            TEST_FUNCTIONS.register("axiom_no_sap_no_extra_drop", () -> AxiomGameTests::noSapNoExtraDrop);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AXIOM_ASH_EXTENDS_INTERACTION_REACH =
            TEST_FUNCTIONS.register("axiom_ash_extends_interaction_reach", () -> AxiomGameTests::ashExtendsInteractionReach);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AXIOM_COMPOUND_COUNTS_FOR_BOTH_PRIMALS =
            TEST_FUNCTIONS.register("axiom_compound_counts_for_both_primals", () -> AxiomGameTests::compoundCountsForBothPrimals);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IMBUING_GLEAM_VARIANT_KEEPS_EXTRA_LINK =
            TEST_FUNCTIONS.register("imbuing_gleam_variant_keeps_extra_link", () -> ImbuingGameTests::imbuingGleamVariantKeepsExtraLink);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IMBUING_REFUSES_WRONG_CHAIN =
            TEST_FUNCTIONS.register("imbuing_refuses_wrong_chain", () -> ImbuingGameTests::imbuingRefusesWrongChain);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IMBUING_KOHL_ASH_CRAFTS_NOTHING =
            TEST_FUNCTIONS.register("imbuing_kohl_ash_crafts_nothing", () -> ImbuingGameTests::imbuingKohlAshCraftsNothing);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IMBUING_KOHL_GLEAM_CRAFTS_GLEAM_VARIANT =
            TEST_FUNCTIONS.register("imbuing_kohl_gleam_crafts_gleam_variant", () -> ImbuingGameTests::imbuingKohlGleamCraftsGleamVariant);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IMBUING_BASE_KOHL_CRAFTS_BASE =
            TEST_FUNCTIONS.register("imbuing_base_kohl_crafts_base", () -> ImbuingGameTests::imbuingBaseKohlCraftsBase);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IMBUING_DRYING_COPIES_IMBUEMENT =
            TEST_FUNCTIONS.register("imbuing_drying_copies_imbuement", () -> ImbuingGameTests::dryingCopiesImbuement);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IMBUING_CRYSTALLISATION_IRON_WITH_SEED =
            TEST_FUNCTIONS.register("imbuing_crystallisation_iron_with_seed", () -> ImbuingGameTests::crystallisationIronWithSeed);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IMBUING_CRYSTALLISATION_REFUSES_WRONG_CHAIN =
            TEST_FUNCTIONS.register("imbuing_crystallisation_refuses_wrong_chain", () -> ImbuingGameTests::crystallisationRefusesWrongChain);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IMBUING_CRYSTALLISATION_NEEDS_LIGHT =
            TEST_FUNCTIONS.register("imbuing_crystallisation_needs_light", () -> ImbuingGameTests::crystallisationNeedsLight);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IMBUING_CRYSTALLISATION_NATRON_FROM_SAND =
            TEST_FUNCTIONS.register("imbuing_crystallisation_natron_from_sand", () -> ImbuingGameTests::crystallisationNatronFromSand);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IMBUING_CRYSTALLISATION_BRASS_FROM_COPPER =
            TEST_FUNCTIONS.register("imbuing_crystallisation_brass_from_copper", () -> ImbuingGameTests::crystallisationBrassFromCopper);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IMBUING_CRYSTALLISATION_COPPER_WITH_LOAM_AND_ASH =
            TEST_FUNCTIONS.register("imbuing_crystallisation_copper_with_loam_and_ash", () -> ImbuingGameTests::crystallisationCopperWithLoamAndAsh);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IMBUING_CRYSTALLISATION_GOLD_WITH_GLAZE_AND_GLEAM =
            TEST_FUNCTIONS.register("imbuing_crystallisation_gold_with_glaze_and_gleam", () -> ImbuingGameTests::crystallisationGoldWithGlazeAndGleam);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> METAL_FREE_IRON_ROUTE =
            TEST_FUNCTIONS.register("metal_free_iron_route", () -> MetalRefiningGameTests::metalFreeIronRouteCrystallisesIron);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> METAL_FREE_COPPER_ROUTE =
            TEST_FUNCTIONS.register("metal_free_copper_route", () -> MetalRefiningGameTests::metalFreeCopperRouteCrystallisesCopper);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> METAL_FREE_GOLD_ROUTE =
            TEST_FUNCTIONS.register("metal_free_gold_route", () -> MetalRefiningGameTests::metalFreeGoldRouteCrystallisesGold);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IMBUING_VESSEL_BREAK_KEEPS_PROCESSED =
            TEST_FUNCTIONS.register("imbuing_vessel_break_keeps_processed", () -> ImbuingGameTests::vesselBreakKeepsProcessed);

    // --- Seeking Scarab ---

    // --- Scribe's brush ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCRIBES_BRUSH_IS_A_BRUSH =
            TEST_FUNCTIONS.register("scribes_brush_is_a_brush", () -> ScribesBrushGameTests::isABrush);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCRIBES_BRUSH_FINISHES_BLOCK_IN_THIRTY_TICKS =
            TEST_FUNCTIONS.register("scribes_brush_finishes_block_in_thirty_ticks", () -> ScribesBrushGameTests::strokesFinishBlockInThirtyTicks);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCRIBES_BRUSH_STROKES_IGNORE_BLOCK_COOLDOWN =
            TEST_FUNCTIONS.register("scribes_brush_strokes_ignore_block_cooldown", () -> ScribesBrushGameTests::strokesIgnoreTheBlockCooldown);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCRIBES_BRUSH_USE_TICKS_FINISH_BLOCK =
            TEST_FUNCTIONS.register("scribes_brush_use_ticks_finish_block", () -> ScribesBrushGameTests::useTicksFinishBlockInThirtyTicks);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> VANILLA_BRUSH_KEEPS_ITS_COOLDOWN =
            TEST_FUNCTIONS.register("vanilla_brush_keeps_its_cooldown", () -> ScribesBrushGameTests::vanillaBrushKeepsItsCooldown);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCRIBES_BRUSH_STROKE_ON_PLAIN_BLOCK_DOES_NOTHING =
            TEST_FUNCTIONS.register("scribes_brush_stroke_on_plain_block_does_nothing", () -> ScribesBrushGameTests::strokeOnBlockWithoutEntityDoesNothing);

    // --- Encrusted relics ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RELIC_DRIES_INTO_ITS_PAYLOAD =
            TEST_FUNCTIONS.register("relic_dries_into_its_payload", () -> RelicGameTests::relicDriesIntoItsPayload);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RELIC_WITHOUT_PAYLOAD_DOES_NOT_DRY =
            TEST_FUNCTIONS.register("relic_without_payload_does_not_dry", () -> RelicGameTests::relicWithoutPayloadDoesNotDry);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TEACHING_OSTRACON_RECORDS_ITS_ITEM =
            TEST_FUNCTIONS.register("teaching_ostracon_records_its_item", () -> RelicGameTests::teachingOstraconRecordsItsItem);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FORMULA_OSTRACON_FILLS_A_FITTING_GAP =
            TEST_FUNCTIONS.register("formula_ostracon_fills_a_fitting_gap", () -> RelicGameTests::formulaOstraconFillsAFittingGap);


    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FORMULA_OSTRACON_THAT_DOES_NOT_FIT_PROBES =
            TEST_FUNCTIONS.register("formula_ostracon_that_does_not_fit_probes", () -> RelicGameTests::formulaOstraconThatDoesNotFitProbes);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RELIC_PAYLOADS_ROUND_TRIP_THEIR_CODEC =
            TEST_FUNCTIONS.register("relic_payloads_round_trip_their_codec", () -> RelicGameTests::payloadsRoundTripTheirCodec);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CYLINDER_SEAL_CROSSES_OUT_INCONSISTENT_CANDIDATES =
            TEST_FUNCTIONS.register("cylinder_seal_crosses_out_inconsistent_candidates", () -> CylinderSealGameTests::sealCrossesOutInconsistentCandidates);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CYLINDER_SEAL_REFUSES_WHEN_NOTHING_NEW_TO_CROSS =
            TEST_FUNCTIONS.register("cylinder_seal_refuses_when_nothing_new_to_cross", () -> CylinderSealGameTests::sealRefusesWhenNothingNewToCross);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CYLINDER_SEAL_SPENT_IS_REFUSED =
            TEST_FUNCTIONS.register("cylinder_seal_spent_is_refused", () -> CylinderSealGameTests::spentSealIsRefused);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CYLINDER_SEAL_PAYLOADS_ROUND_TRIP =
            TEST_FUNCTIONS.register("cylinder_seal_payloads_round_trip", () -> CylinderSealGameTests::cylinderSealPayloadsRoundTrip);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CYLINDER_SEAL_POOL_IS_OPEN_AND_FOLLOWS_FOCUS =
            TEST_FUNCTIONS.register("cylinder_seal_pool_is_open_and_follows_focus", () -> CylinderSealGameTests::cylinderSealPoolIsOpenAndFollowsFocus);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CYLINDER_SEAL_CRUMBLES_AFTER_LAST_CHARGE =
            TEST_FUNCTIONS.register("cylinder_seal_crumbles_after_last_charge", () -> CylinderSealGameTests::sealCrumblesAfterItsLastCharge);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FRESH_PLAYER_FINDS_A_RELIC_OF_AN_OSTRACON =
            TEST_FUNCTIONS.register("fresh_player_finds_ostraca_and_seals", () -> RelicGameTests::freshPlayerFindsOstraconsAndSeals);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> EMPTY_POOLS_FALL_BACK_TO_A_TEACHING_OSTRACON =
            TEST_FUNCTIONS.register("empty_pools_fall_back_to_a_teaching_ostracon", () -> RelicGameTests::emptyPoolsFallBackToATeachingOstracon);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DISCOVERY_UNLOCKS_THE_ENCRUSTED_RELICS_ENTRY =
            TEST_FUNCTIONS.register("discovery_unlocks_the_encrusted_relics_entry", () -> RelicGameTests::discoveryUnlocksTheEncrustedRelicsEntry);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SOLVED_SESHTA_IS_CLOSED =
            TEST_FUNCTIONS.register("solved_seshta_is_closed", () -> RelicGameTests::solvedSeshtaIsClosed);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WEATHERED_SESHTA_IS_PARTLY_FILLED =
            TEST_FUNCTIONS.register("weathered_seshta_is_partly_filled", () -> RelicGameTests::weatheredSeshtaIsPartlyFilled);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BRUSH_FIND_REPLACES_VANILLA_LOOT =
            TEST_FUNCTIONS.register("brush_find_replaces_vanilla_loot", () -> RelicGameTests::brushFindReplacesVanillaLoot);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BRUSHED_DESERT_WELL_YIELDS_RELIC_TO_A_FRESH_PLAYER =
            TEST_FUNCTIONS.register("brushed_desert_well_yields_relic_to_a_fresh_player", () -> RelicGameTests::brushedDesertWellYieldsRelicToAFreshPlayer);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RELIC_FIND_MODIFIERS_ARE_LOADED_INTO_THE_LOOT_PIPELINE =
            TEST_FUNCTIONS.register("relic_find_modifiers_are_loaded_into_the_loot_pipeline", () -> RelicGameTests::relicFindModifiersAreLoadedIntoTheLootPipeline);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COMPLETE_SESHTA_IS_SOLVED_AND_GRANTS_ITS_FACT =
            TEST_FUNCTIONS.register("complete_seshta_is_solved_and_grants_its_fact", () -> RelicGameTests::completeSeshtaIsSolvedAndGrantsItsFact);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FOCUS_SCALES_CHAINS_BY_THEIR_FOCUS_PRINCIPLES =
            TEST_FUNCTIONS.register("focus_scales_chains_by_their_focus_principles", () -> RelicGameTests::focusScalesChainsByTheirFocusPrinciples);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FOCUSED_PROFILE_RAISES_THE_TEACHING_CANDIDATES =
            TEST_FUNCTIONS.register("focused_profile_raises_the_teaching_candidates", () -> RelicGameTests::focusedProfileRaisesTheTeachingCandidates);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FIND_PROFILES_ROUND_TRIP_THEIR_CODEC =
            TEST_FUNCTIONS.register("find_profiles_round_trip_their_codec", () -> RelicGameTests::findProfilesRoundTripTheirCodec);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PROFILE_CHANCE_GATES_THE_FIND =
            TEST_FUNCTIONS.register("profile_chance_gates_the_find", () -> RelicGameTests::profileChanceGatesTheFind);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCARAB_CHARGES_WITH_PURE_GLEAM =
            TEST_FUNCTIONS.register("scarab_charges_with_pure_gleam", () -> SeekingScarabGameTests::chargesWithPureGleam);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCARAB_CHARGE_CAPS_AT_MAX =
            TEST_FUNCTIONS.register("scarab_charge_caps_at_max", () -> SeekingScarabGameTests::chargeCapsAtMaxAndLeavesExcessKa);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCARAB_REFUSES_NON_PURE_GLEAM =
            TEST_FUNCTIONS.register("scarab_refuses_non_pure_gleam", () -> SeekingScarabGameTests::refusesNonPureGleam);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCARAB_FULL_REFUSED_BY_TROUGH =
            TEST_FUNCTIONS.register("scarab_full_refused_by_trough", () -> SeekingScarabGameTests::fullScarabRefusedByTrough);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCARAB_TARGET_CYCLES_AND_PERSISTS =
            TEST_FUNCTIONS.register("scarab_target_cycles_and_persists", () -> SeekingScarabGameTests::targetCyclesAndPersists);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCARAB_VISITED_SITES_SKIPS_AND_PERSISTS =
            TEST_FUNCTIONS.register("scarab_visited_sites_skips_and_persists", () -> SeekingScarabGameTests::visitedSitesSkipsAndPersists);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCARAB_NONE_IN_RANGE_KEEPS_CHARGE =
            TEST_FUNCTIONS.register("scarab_none_in_range_keeps_charge", () -> SeekingScarabGameTests::noneInRangeDoesNotSpendCharge);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCARAB_ENTITY_FLIES_AND_DISSOLVES =
            TEST_FUNCTIONS.register("scarab_entity_flies_and_dissolves", () -> SeekingScarabGameTests::entityFliesAndDissolves);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCARAB_SEARCH_SESSION_REFUNDS_WHEN_EMPTY =
            TEST_FUNCTIONS.register("scarab_search_session_refunds_when_empty", () -> SeekingScarabGameTests::searchSessionRefundsWhenEmpty);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCARAB_SWIMS_UNDERWATER_TOWARD_TARGET =
            TEST_FUNCTIONS.register("scarab_swims_underwater_toward_target", () -> SeekingScarabGameTests::swimsUnderwaterTowardTarget);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCARAB_FALLING_INTO_WATER_SWIMS =
            TEST_FUNCTIONS.register("scarab_falling_into_water_swims", () -> SeekingScarabGameTests::fallingIntoWaterSwims);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCARAB_SWIM_LEASH_HOLDS_NEAR_OWNER =
            TEST_FUNCTIONS.register("scarab_swim_leash_holds_near_owner", () -> SeekingScarabGameTests::swimLeashHoldsScarabNearOwner);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCARAB_SWIM_DISSOLVES_ON_ARRIVAL =
            TEST_FUNCTIONS.register("scarab_swim_dissolves_on_arrival", () -> SeekingScarabGameTests::swimDissolvesOnArrivalUnderwater);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCARAB_LAUNCHED_IN_WATER_SWIMS_AHEAD_THEN_TURNS =
            TEST_FUNCTIONS.register("scarab_launched_in_water_swims_ahead_then_turns", () -> SeekingScarabGameTests::launchedInWaterSwimsAheadThenTurns);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCARAB_WALK_INTO_WATER_SWIMS_AHEAD =
            TEST_FUNCTIONS.register("scarab_walk_into_water_swims_ahead", () -> SeekingScarabGameTests::walkIntoWaterSwimsAhead);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCARAB_SWIM_BEACHES_AND_TAKES_OFF =
            TEST_FUNCTIONS.register("scarab_swim_beaches_and_takes_off", () -> SeekingScarabGameTests::swimBeachesAndTakesOff);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCARAB_TARGET_ABOVE_WATER_CRUISES_THEN_FLIES_OUT =
            TEST_FUNCTIONS.register("scarab_target_above_water_cruises_then_flies_out", () -> SeekingScarabGameTests::targetAboveWaterCruisesNearSurfaceThenFliesOut);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCARAB_STUCK_DISSOLVES_WITHOUT_PROGRESS =
            TEST_FUNCTIONS.register("scarab_stuck_dissolves_without_progress", () -> SeekingScarabGameTests::stuckScarabDissolvesWithoutProgress);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCARAB_WATER_TRIP_DISSOLVES_AT_LIFETIME_CAP =
            TEST_FUNCTIONS.register("scarab_water_trip_dissolves_at_lifetime_cap", () -> SeekingScarabGameTests::waterTripDissolvesAtLifetimeCap);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCARAB_LAND_TURN_TO_WATER_TARGET_SWIMS =
            TEST_FUNCTIONS.register("scarab_land_turn_to_water_target_swims", () -> SeekingScarabGameTests::landTurnToWaterTargetSwims);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCARAB_SWIM_AHEAD_STAYS_BELOW_SURFACE =
            TEST_FUNCTIONS.register("scarab_swim_ahead_stays_below_surface", () -> SeekingScarabGameTests::swimAheadStaysBelowSurface);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ALCHEMY_DREGS_JAR_SUPPORTS_VESSEL_ABOVE =
            TEST_FUNCTIONS.register("alchemy_dregs_jar_supports_vessel_above", () -> AlchemyGameTests::dregsJarSupportsVesselAbove);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ALCHEMY_PROCESSED_VESSEL_REJECTS_INPUT =
            TEST_FUNCTIONS.register("alchemy_processed_vessel_rejects_input", () -> AlchemyGameTests::processedVesselRejectsInput);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ALCHEMY_STORAGE_JAR_HOLDS_WITHOUT_OPERATION =
            TEST_FUNCTIONS.register("alchemy_storage_jar_holds_without_operation", () -> AlchemyGameTests::storageJarHoldsWithoutOperation);

    // --- Containers: the slab and the vessel tap ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONTAINER_SLAB_REFUSES_DIFFERENT_LIBATION =
            TEST_FUNCTIONS.register("container_slab_refuses_different_libation", () -> ContainerGameTests::slabRefusesDifferentLibation);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONTAINER_SLAB_TAKES_IDENTICAL_CHAIN =
            TEST_FUNCTIONS.register("container_slab_takes_identical_chain", () -> ContainerGameTests::slabTakesIdenticalChainAndAddsKa);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONTAINER_TAP_RESULTS_HOLDS_RAW =
            TEST_FUNCTIONS.register("container_tap_results_holds_raw_input", () -> ContainerGameTests::tapHoldsRawInput);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONTAINER_TAP_RESULTS_DRAINS =
            TEST_FUNCTIONS.register("container_tap_results_drains_result", () -> ContainerGameTests::tapDrainsResult);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONTAINER_STEEPING_MID_CURE =
            TEST_FUNCTIONS.register("container_steeping_jar_mid_cure_does_not_drain", () -> ContainerGameTests::steepingJarMidCureDoesNotDrain);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONTAINER_PHIAL_REFUSED_MID_PASS =
            TEST_FUNCTIONS.register("container_phial_refused_mid_pass", () -> ContainerGameTests::phialRefusedMidPass);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONTAINER_PHIAL_REFUSED_ON_RAW =
            TEST_FUNCTIONS.register("container_phial_refused_on_raw_input", () -> ContainerGameTests::phialRefusedOnRawInput);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONTAINER_PHIAL_TAKES_RESULT =
            TEST_FUNCTIONS.register("container_phial_takes_result", () -> ContainerGameTests::phialTakesResult);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONTAINER_TAP_HOLDS_AT_REFUSING =
            TEST_FUNCTIONS.register("container_tap_holds_at_refusing_vessel", () -> ContainerGameTests::tapHoldsAtRefusingVessel);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONTAINER_STUCK_CONTENTS_DRAIN =
            TEST_FUNCTIONS.register("container_stuck_contents_drain", () -> ContainerGameTests::stuckContentsDrain);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONTAINER_CHANNEL_NETWORK_ACCEPTING_EXIT =
            TEST_FUNCTIONS.register("container_channel_network_reaches_accepting_exit", () -> ContainerGameTests::channelNetworkReachesAcceptingExit);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONTAINER_ALEMBIC_REFUSES_SINGLE_LINK =
            TEST_FUNCTIONS.register("container_alembic_refuses_single_link", () -> ContainerGameTests::alembicRefusesSingleLink);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONTAINER_WABET_REFUSES_NO_PAIR =
            TEST_FUNCTIONS.register("container_wabet_refuses_chain_without_pair", () -> ContainerGameTests::wabetRefusesChainWithoutPair);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONTAINER_NATRON_REFUSES_SINGLE_ONE =
            TEST_FUNCTIONS.register("container_natron_bed_refuses_single_link_of_one", () -> ContainerGameTests::natronBedRefusesSingleLinkOfOne);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONTAINER_PHIAL_POUR_REFUSED =
            TEST_FUNCTIONS.register("container_phial_pour_refused_by_vessel", () -> ContainerGameTests::phialPourRefusedByVessel);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPONGE_EMPTIES_STORAGE_JAR =
            TEST_FUNCTIONS.register("natron_sponge_empties_storage_jar", () -> NatronSpongeGameTests::spongeEmptiesStorageJar);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPONGE_IS_REUSABLE =
            TEST_FUNCTIONS.register("natron_sponge_is_reusable", () -> NatronSpongeGameTests::spongeIsReusable);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPONGE_IGNORES_EMPTY_CONTAINER =
            TEST_FUNCTIONS.register("natron_sponge_ignores_empty_container", () -> NatronSpongeGameTests::spongeIgnoresEmptyContainer);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPONGE_REFUSED_MID_PASS =
            TEST_FUNCTIONS.register("natron_sponge_refused_mid_pass", () -> NatronSpongeGameTests::spongeRefusedMidPass);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPONGE_DRAINS_RAW_INPUT =
            TEST_FUNCTIONS.register("natron_sponge_drains_raw_input", () -> NatronSpongeGameTests::spongeDrainsRawInput);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPONGE_EMPTIES_FINISHED_RESULT =
            TEST_FUNCTIONS.register("natron_sponge_empties_finished_result", () -> NatronSpongeGameTests::spongeEmptiesFinishedResult);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPONGE_EMPTIES_TROUGH =
            TEST_FUNCTIONS.register("natron_sponge_empties_trough_tank", () -> NatronSpongeGameTests::spongeEmptiesTroughTank);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPOUT_DRAINS_TROUGH_LEFTOVER =
            TEST_FUNCTIONS.register("spout_drains_trough_leftover", () -> SpoutHostGameTests::spoutDrainsLeftoverFromTrough);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPOUT_HOLDS_TROUGH_USABLE =
            TEST_FUNCTIONS.register("spout_holds_trough_usable_libation", () -> SpoutHostGameTests::spoutHoldsUsableTroughLibation);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPOUT_PLACEMENT_FOLLOWS_HOST =
            TEST_FUNCTIONS.register("spout_placement_follows_host", () -> SpoutHostGameTests::spoutPlacementFollowsHost);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TROUGH_NOTCH_FOLLOWS_SPOUTS =
            TEST_FUNCTIONS.register("trough_notch_follows_spouts", () -> SpoutHostGameTests::troughNotchFollowsSpouts);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPOUT_FOLLOWS_REPLACED_HOST =
            TEST_FUNCTIONS.register("spout_follows_replaced_host", () -> SpoutHostGameTests::spoutFollowsReplacedHost);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_TANK_ONLY_ACCEPTS_IDENTICAL_CHAINS_WITHIN_LIMITS =
            TEST_FUNCTIONS.register("libation_tank_only_accepts_identical_chains_within_limits", () -> LibationGameTests::libationTankOnlyAcceptsIdenticalChainsWithinLimits);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_TANK_SURVIVES_RELOAD =
            TEST_FUNCTIONS.register("libation_tank_survives_reload", () -> LibationGameTests::libationTankSurvivesReload);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_FULL_TRANSFER_KEEPS_REMAINDER =
            TEST_FUNCTIONS.register("libation_full_transfer_keeps_remainder", () -> LibationGameTests::fullTransferKeepsRemainder);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIBATION_EXTERNAL_CAPABILITY_WORKS_IN_MB =
            TEST_FUNCTIONS.register("libation_external_capability_works_in_mb", () -> LibationGameTests::externalCapabilityWorksInMb);

    // --- Chain math (pure) ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAIN_SETTLING_VAULT_EXAMPLES =
            TEST_FUNCTIONS.register("chain_settling_vault_examples", () -> ChainGameTests::settlingVaultExamples);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAIN_SETTLING_COAL_APPENDS_AFTER_SAP =
            TEST_FUNCTIONS.register("chain_settling_coal_appends_after_sap", () -> ChainGameTests::settlingCoalAppendsAfterSap);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAIN_SETTLING_FLINT_THEN_SAPLING_SIT_SIDE_BY_SIDE =
            TEST_FUNCTIONS.register("chain_settling_flint_then_sapling_sit_side_by_side", () -> ChainGameTests::settlingFlintThenSaplingSitSideBySide);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAIN_SETTLING_DIRT_TWICE_THEN_COAL_APPENDS =
            TEST_FUNCTIONS.register("chain_settling_dirt_twice_then_coal_appends", () -> ChainGameTests::settlingDirtTwiceThenCoalAppends);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAIN_ROUTE_CHARCOAL_TWICE =
            TEST_FUNCTIONS.register("chain_route_charcoal_twice_basin_imbuing", () -> ChainGameTests::routeCharcoalTwiceBasinImbuing);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAIN_DISTILL_OAK_LOG_KEEPS_EVERY_PRINCIPLE =
            TEST_FUNCTIONS.register("chain_distill_oak_log_keeps_every_principle", () -> ChainGameTests::distillOakLogKeepsEveryPrinciple);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAIN_UNION_KEEPS_OPPOSITE_COMPOUNDS =
            TEST_FUNCTIONS.register("chain_union_keeps_opposite_compounds", () -> ChainGameTests::unionKeepsOppositeCompounds);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAIN_ROUTE_OAK_LOG_TWICE =
            TEST_FUNCTIONS.register("chain_route_oak_log_twice_union_alembic_imbuing", () -> ChainGameTests::routeOakLogTwiceUnionAlembicImbuing);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAIN_ROUTE_FLINT_FOUR_TIMES =
            TEST_FUNCTIONS.register("chain_route_flint_four_times_basin_sapling_imbuing", () -> ChainGameTests::routeFlintFourTimesBasinSaplingImbuing);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAIN_SETTLING_ADJACENT_LINKS_STACK =
            TEST_FUNCTIONS.register("chain_settling_adjacent_links_stack", () -> ChainGameTests::settlingAdjacentLinksStack);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAIN_SETTLING_LIMITS_BLOCK_OFFERS =
            TEST_FUNCTIONS.register("chain_settling_limits_block_offers", () -> ChainGameTests::settlingLimitsBlockOffers);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAIN_UNION_EXAMPLES =
            TEST_FUNCTIONS.register("chain_union_examples", () -> ChainGameTests::unionExamples);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAIN_DISTILLATION_EXAMPLES =
            TEST_FUNCTIONS.register("chain_distillation_examples", () -> ChainGameTests::distillationExamples);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAIN_PURIFICATION_EXAMPLES =
            TEST_FUNCTIONS.register("chain_purification_examples", () -> ChainGameTests::purificationExamples);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAIN_CONSUMPTION_IS_EXACT =
            TEST_FUNCTIONS.register("chain_consumption_is_exact", () -> ChainGameTests::consumptionIsExact);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAIN_DISSIPATION_ROUNDS_KA_DOWN =
            TEST_FUNCTIONS.register("chain_dissipation_rounds_ka_down", () -> ChainGameTests::dissipationRoundsKaDown);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAIN_PARTIAL_AND_FULL_PORTIONS_RULE =
            TEST_FUNCTIONS.register("chain_partial_and_full_portions_rule", () -> ChainGameTests::partialAndFullPortionsRule);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAIN_CODEC_SHORTHAND_AND_ROUND_TRIP =
            TEST_FUNCTIONS.register("chain_codec_shorthand_and_round_trip", () -> ChainGameTests::chainCodecShorthandAndRoundTrip);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAIN_PRINCIPLE_RULES_AND_UNION_TABLE =
            TEST_FUNCTIONS.register("chain_principle_rules_and_union_table", () -> ChainGameTests::principleRulesAndUnionTable);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAIN_FILLED_PHIAL_PER_PRINCIPLE =
            TEST_FUNCTIONS.register("chain_filled_phial_per_principle", () -> ChainGameTests::filledPhialPerPrinciple);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAIN_FILLED_PHIAL_JOINS_PRINCIPLES =
            TEST_FUNCTIONS.register("chain_filled_phial_joins_principles", () -> ChainGameTests::filledPhialJoinsPrinciples);

    // --- Persistence ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PERSISTENCE_SAVE_AND_LOAD_KEEPS_EVERYTHING =
            TEST_FUNCTIONS.register("persistence_save_and_load_keeps_everything", () -> PersistenceGameTests::saveAndLoadKeepsEverything);

    // --- Progression ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRINCIPIA_RECIPE_EXISTS =
            TEST_FUNCTIONS.register("principia_recipe_exists", () -> ProgressionGameTests::principiaRecipeExists);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRINCIPIA_BOOK_AND_FIRST_ENTRY_LOAD =
            TEST_FUNCTIONS.register("principia_book_and_first_entry_load", () -> ProgressionGameTests::principiaBookAndFirstEntryLoad);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WEDGE_OF_COPPER_STYLUS_RECIPE_EXISTS =
            TEST_FUNCTIONS.register("wedge_of_copper_stylus_recipe_exists", () -> ProgressionGameTests::wedgeOfCopperStylusRecipeExists);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLUS_ENTRY_LOADS =
            TEST_FUNCTIONS.register("stylus_entry_loads", () -> ProgressionGameTests::stylusEntryLoads);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AXIOM_TABLET_RECIPE_AND_ENTRY_EXIST =
            TEST_FUNCTIONS.register("axiom_tablet_recipe_and_entry_exist", () -> ProgressionGameTests::axiomTabletRecipeAndEntryExist);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AXIOM_RECIPES_AND_ENTRY_EXIST =
            TEST_FUNCTIONS.register("axiom_recipes_and_entry_exist", () -> ProgressionGameTests::axiomRecipesAndEntryExist);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> QUICKENED_RECIPE_AND_ENTRY_EXIST =
            TEST_FUNCTIONS.register("quickened_recipe_and_entry_exist", () -> ProgressionGameTests::quickenedRecipeAndEntryExist);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOLEM_BODY_RECIPE_AND_ENTRY_EXIST =
            TEST_FUNCTIONS.register("golem_body_recipe_and_entry_exist", () -> ProgressionGameTests::golemBodyRecipeAndEntryExist);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PURPOSE_ENTRY_EXISTS =
            TEST_FUNCTIONS.register("purpose_entry_exists", () -> ProgressionGameTests::purposeEntryExists);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOLEM_PLACEMENT_GRANTS_RESEARCH_FACT =
            TEST_FUNCTIONS.register("golem_placement_grants_research_fact", () -> ProgressionGameTests::golemPlacementGrantsResearchFact);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AXIOM_GIVEN_GRANTS_RESEARCH_FACT =
            TEST_FUNCTIONS.register("axiom_given_grants_research_fact", () -> ProgressionGameTests::axiomGivenGrantsResearchFact);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KUDURRU_ENTRY_EXISTS =
            TEST_FUNCTIONS.register("kudurru_entry_exists", () -> ProgressionGameTests::kudurruEntryExists);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOLEM_MILESTONES_ARE_HIDDEN_ROOTS =
            TEST_FUNCTIONS.register("golem_milestones_are_hidden_roots", () -> ProgressionGameTests::golemMilestonesAreHiddenRoots);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOOK_CATEGORIES_AND_MOVED_ENTRIES_LOAD =
            TEST_FUNCTIONS.register("book_categories_and_moved_entries_load", () -> ProgressionGameTests::bookCategoriesAndMovedEntriesLoad);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LOST_KNOWLEDGE_ROOTS_LOCKED_UNTIL_DISCOVERY_STAGES =
            TEST_FUNCTIONS.register("lost_knowledge_roots_locked_until_discovery_stages", () -> ProgressionGameTests::lostKnowledgeRootsLockedUntilDiscoveryStages);



    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_GAPS_FILL_THE_COUNT =
            TEST_FUNCTIONS.register("seshta_gaps_fill_the_count", () -> SeshtaGameTests::seshtaGapsFillTheCountOnEligiblePositions);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_GAPS_ARE_DETERMINISTIC =
            TEST_FUNCTIONS.register("seshta_gaps_are_deterministic", () -> SeshtaGameTests::seshtaGapsAreDeterministicPerSeed);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_GAPS_FAVOUR_LINKING =
            TEST_FUNCTIONS.register("seshta_gaps_favour_linking", () -> SeshtaGameTests::seshtaGapsFavourLinkingPositions);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_GAPS_SKIP_EXALTED =
            TEST_FUNCTIONS.register("seshta_gaps_skip_exalted", () -> SeshtaGameTests::seshtaGapsSkipExaltedAtT1);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_GAPS_AVOID_SHARED_ANSWERS =
            TEST_FUNCTIONS.register("seshta_gaps_avoid_shared_answers", () -> SeshtaGameTests::seshtaGapsAvoidSharedAnswers);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_SEED_PER_PLAYER =
            TEST_FUNCTIONS.register("seshta_seed_per_player", () -> SeshtaGameTests::seshtaSeedDiffersPerPlayer);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_NETWORK_CODEC_KNOWN_PACK =
            TEST_FUNCTIONS.register("seshta_network_codec_known_pack", () -> SeshtaGameTests::networkCodecDecodesKnownPackWithoutGaps);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_MARKS_EXACT_TWIN_KIN_NONE =
            TEST_FUNCTIONS.register("seshta_marks_exact_twin_kin_none", () -> SeshtaGameTests::marksExactTwinKinNone);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_MARKS_BEST =
            TEST_FUNCTIONS.register("seshta_marks_best", () -> SeshtaGameTests::marksBestIsStrongestOverProbes);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_FIT_SINGLE_LINK =
            TEST_FUNCTIONS.register("seshta_fit_single_link", () -> SeshtaGameTests::fitSingleLinkFillsItsAnswer);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_FIT_NEEDS_UNFILLED_GAP =
            TEST_FUNCTIONS.register("seshta_fit_needs_unfilled_gap", () -> SeshtaGameTests::fitNeedsAnUnfilledGap);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_FIT_INSIDE =
            TEST_FUNCTIONS.register("seshta_fit_inside", () -> SeshtaGameTests::fitMustLieInsideTheSeshta);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_FIT_ALL_PLACEMENTS =
            TEST_FUNCTIONS.register("seshta_fit_all_placements", () -> SeshtaGameTests::fitEnumeratesEveryPlacement);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_FIT_MULTIPLICITY =
            TEST_FUNCTIONS.register("seshta_fit_multiplicity", () -> SeshtaGameTests::fitMultiplicityCountsConsecutiveLinks);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_FIT_REJECTS_MISMATCH =
            TEST_FUNCTIONS.register("seshta_fit_rejects_mismatch", () -> SeshtaGameTests::fitRejectsMismatch);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_FIT_CHOOSES_ONE_PLACEMENT =
            TEST_FUNCTIONS.register("seshta_fit_chooses_one_placement", () -> SeshtaGameTests::fitChoosesOnePlacement);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_VALIDATION =
            TEST_FUNCTIONS.register("seshta_validation", () -> SeshtaGameTests::seshtaValidationRejectsImpossibleSeshtas);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_DEFAULT_GAPS =
            TEST_FUNCTIONS.register("seshta_default_gaps", () -> SeshtaGameTests::seshtaDefaultGapsHideEveryPositionButTheAnchors);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_DEFAULT_ANCHORS =
            TEST_FUNCTIONS.register("seshta_default_anchors", () -> SeshtaGameTests::seshtaDefaultAnchorsAreMostlyNonLinking);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PAPYRUS_NEEDS_THE_ENTRY_READ =
            TEST_FUNCTIONS.register("note_needs_the_entry_read", () -> SeshtaPapyrusGameTests::papyrusNeedsTheEntryRead);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PAPYRUS_COSTS_ONE_SUGAR_CANE =
            TEST_FUNCTIONS.register("papyrus_costs_one_sugar_cane", () -> SeshtaPapyrusGameTests::papyrusCostsOneSugarCaneAndGivesOneUnboundPapyrus);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PAPYRUS_FAILS_WITHOUT_SUGAR_CANE =
            TEST_FUNCTIONS.register("papyrus_fails_without_sugar_cane", () -> SeshtaPapyrusGameTests::papyrusFailsWithoutSugarCane);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PAPYRUS_IS_REPEATABLE =
            TEST_FUNCTIONS.register("papyrus_is_repeatable_for_each_sugar_cane", () -> SeshtaPapyrusGameTests::papyrusIsRepeatableForEverySugarCane);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PAPYRUS_DOES_NOT_SOLVE_THE_SESHTA =
            TEST_FUNCTIONS.register("note_does_not_solve_the_seshta", () -> SeshtaPapyrusGameTests::papyrusDoesNotSolveTheSeshta);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SOLVING_COMPLETES_THE_SESHTA_STAGE =
            TEST_FUNCTIONS.register("solving_completes_the_seshta_stage", () -> SeshtaPapyrusGameTests::solvingCompletesTheSeshtaStage);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RESET_RETURNS_TO_THE_PAPYRUS_STAGE =
            TEST_FUNCTIONS.register("reset_returns_to_the_papyrus_stage", () -> SeshtaPapyrusGameTests::resetReturnsToThePapyrusStage);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PAPYRUS_BINDS_ON_FIRST_USE =
            TEST_FUNCTIONS.register("note_binds_on_first_use", () -> SeshtaPapyrusGameTests::unboundPapyrusBindsOnFirstUse);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PAPYRUS_BIND_IS_ONCE =
            TEST_FUNCTIONS.register("note_bind_is_once", () -> SeshtaPapyrusGameTests::bindIsOnceAndNeedsAKnownSeshta);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_PAPYRUS_FILLS_AND_SOLVES =
            TEST_FUNCTIONS.register("seshta_papyrus_fills_and_solves", () -> SeshtaGameTests::seshtaPapyrusFillsAndSolves);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_PAPYRUS_KEEPS_EVERY_PROBE_ROW =
            TEST_FUNCTIONS.register("seshta_papyrus_keeps_every_probe_row", () -> SeshtaGameTests::seshtaPapyrusKeepsEveryProbeRowWithItsGap);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NATRON_SESHTA_IS_REGISTERED =
            TEST_FUNCTIONS.register("natron_seshta_is_registered", () -> DeskGameTests::natronSeshtaIsRegistered);


    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SACRIFICE_PROBES_THE_SELECTED_GAP =
            TEST_FUNCTIONS.register("sacrifice_probes_the_selected_gap", () -> DeskGameTests::sacrificeProbesTheSelectedGap);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PROBE_NEEDS_AN_OPEN_SELECTED_GAP =
            TEST_FUNCTIONS.register("probe_needs_an_open_selected_gap", () -> DeskGameTests::probeNeedsAnOpenSelectedGap);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NONE_PROBE_RULES_OUT_RELATED_CANDIDATES =
            TEST_FUNCTIONS.register("none_probe_rules_out_related_candidates", () -> DeskGameTests::noneProbeRulesOutRelatedCandidates);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RELATED_PROBE_RULES_OUT_NOTHING =
            TEST_FUNCTIONS.register("related_probe_rules_out_nothing", () -> DeskGameTests::relatedProbeRulesOutNothing);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> OFFERING_ACTION_IS_DECIDED_BY_ITS_CONTENTS =
            TEST_FUNCTIONS.register("offering_action_is_decided_by_its_contents", () -> DeskGameTests::offeringActionIsDecidedByItsContents);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SACRIFICE_REFUSES_PROFANE_ITEMS =
            TEST_FUNCTIONS.register("sacrifice_refuses_profane_items", () -> DeskGameTests::sacrificeRefusesProfaneItems);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> POUR_FILLS_ON_FIT_OR_HINTS_BY_CHAIN =
            TEST_FUNCTIONS.register("pour_fills_on_fit_or_hints_by_chain", () -> DeskGameTests::pourFillsOnFitOrHintsByChain);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> READING_FILLS_ONLY_KNOWN_FITTING_CHAINS =
            TEST_FUNCTIONS.register("reading_fills_only_known_fitting_chains", () -> DeskGameTests::readingFillsOnlyKnownFittingChains);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> POUR_FILLS_ONLY_AT_THE_SELECTED_GAP =
            TEST_FUNCTIONS.register("pour_fills_only_at_the_selected_gap", () -> DeskGameTests::pourFillsOnlyAtTheSelectedGap);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REPEAT_POUR_REFUSED_WITHOUT_SPENDING =
            TEST_FUNCTIONS.register("repeat_pour_refused_without_spending", () -> DeskGameTests::repeatPourRefusedWithoutSpending);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REPEAT_SACRIFICE_REFUSED_WITHOUT_CONSUMING =
            TEST_FUNCTIONS.register("repeat_sacrifice_refused_without_consuming", () -> DeskGameTests::repeatSacrificeRefusedWithoutConsuming);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CANDIDATES_MUST_BE_ELIGIBLE_AND_UNFILLED =
            TEST_FUNCTIONS.register("candidates_must_be_eligible_and_unfilled", () -> DeskGameTests::candidatesMustBeEligibleAndUnfilled);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> VIEW_NEVER_REVEALS_OPEN_GAPS =
            TEST_FUNCTIONS.register("view_never_reveals_open_gaps", () -> DeskGameTests::viewNeverRevealsOpenGaps);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SOLVED_PAPYRUS_READ_GRANTS_THE_FACT =
            TEST_FUNCTIONS.register("solved_papyrus_read_grants_the_fact", () -> DeskGameTests::solvedPapyrusReadGrantsTheFact);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SOLVED_PAPYRUS_READ_TWICE_REPORTS_THE_KNOWN_FACT =
            TEST_FUNCTIONS.register("solved_papyrus_read_twice_reports_the_known_fact", () -> DeskGameTests::solvedPapyrusReadTwiceReportsTheKnownFact);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DESK_LAYOUT_FITS_AND_ALIGNS_SLOTS =
            TEST_FUNCTIONS.register("desk_layout_fits_and_aligns_slots", () -> DeskGameTests::deskLayoutFitsAndAlignsSlots);


    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCRIBES_DESK_PLACES_BOTH_HALVES_FOR_EVERY_FACING =
            TEST_FUNCTIONS.register("scribes_desk_places_both_halves_for_every_facing", () -> DeskGameTests::scribesDeskPlacesBothHalvesForEveryFacing);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCRIBES_DESK_REFUSES_BLOCKED_OFFERING_SIDE =
            TEST_FUNCTIONS.register("scribes_desk_refuses_blocked_offering_side", () -> DeskGameTests::scribesDeskRefusesPlacementWhenOfferingSideIsBlocked);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BREAKING_OFFERING_HALF_DROPS_ONE_DESK_AND_PAPYRUS =
            TEST_FUNCTIONS.register("breaking_offering_half_drops_one_desk_and_papyrus", () -> DeskGameTests::breakingOfferingHalfDropsOneDeskAndThePapyrus);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BREAKING_SCRIBE_HALF_DROPS_ONE_DESK_AND_PAPYRUS =
            TEST_FUNCTIONS.register("breaking_scribe_half_drops_one_desk_and_papyrus", () -> DeskGameTests::breakingScribeHalfDropsOneDeskAndThePapyrus);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CREATIVE_BREAK_DROPS_NOTHING =
            TEST_FUNCTIONS.register("creative_break_drops_nothing", () -> DeskGameTests::creativeBreakDropsNothing);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> OFFERING_HALF_OPENS_THE_SCRIBE_MENU =
            TEST_FUNCTIONS.register("offering_half_opens_the_scribe_menu", () -> DeskGameTests::offeringHalfOpensTheScribeMenu);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCRIBES_DESK_IS_QUICK_WITH_AXE_AND_PICKAXE =
            TEST_FUNCTIONS.register("scribes_desk_is_quick_with_axe_and_pickaxe", () -> DeskGameTests::scribesDeskIsQuickWithAxeAndPickaxe);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_GIVE_GIVES_FRESH_UNSOLVED_PAPYRUS =
            TEST_FUNCTIONS.register("seshta_give_gives_fresh_unsolved_papyrus", () -> SeshtaCommandGameTests::giveGivesAFreshUnsolvedPapyrus);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_GIVE_RANDOM_USES_ANOTHER_SEED =
            TEST_FUNCTIONS.register("seshta_give_random_uses_another_seed", () -> SeshtaCommandGameTests::giveRandomUsesAnotherSeed);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SESHTA_RESET_REWINDS_ENTRY =
            TEST_FUNCTIONS.register("seshta_reset_rewinds_entry", () -> SeshtaCommandGameTests::resetRevokesTheFactAndRewindsTheEntry);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RELIC_GIVE_HOLDS_TEACHING_OSTRACON =
            TEST_FUNCTIONS.register("relic_give_holds_teaching_ostracon", () -> RelicCommandGameTests::giveRelicHoldsATeachingOstraconForAFreshPlayer);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RELIC_GIVE_OF_EMPTY_TYPE_GIVES_NOTHING =
            TEST_FUNCTIONS.register("relic_give_of_empty_type_gives_nothing", () -> RelicCommandGameTests::giveRelicOfAnEmptyTypeGivesNothing);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RELIC_GIVE_OF_SEAL_NEEDS_NO_OPEN_SESHTA =
            TEST_FUNCTIONS.register("relic_give_of_seal_needs_no_open_seshta", () -> RelicCommandGameTests::giveRelicOfASealNeedsNoOpenSeshta);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RELIC_GIVE_SESHTA_NEEDS_OPEN_SESHTA =
            TEST_FUNCTIONS.register("relic_give_seshta_needs_open_seshta", () -> RelicCommandGameTests::giveRelicOfASeshtaTypeNeedsAnOpenSeshta);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RELIC_GIVE_RANDOM_ALWAYS_GIVES_A_RELIC =
            TEST_FUNCTIONS.register("relic_give_random_always_gives_a_relic", () -> RelicCommandGameTests::giveRandomAlwaysGivesARelic);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RELIC_GIVE_DISCOVERS_THE_RELIC =
            TEST_FUNCTIONS.register("relic_give_discovers_the_relic", () -> RelicCommandGameTests::giveRelicDiscoversTheRelic);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RELIC_GIVE_REVEALED_GIVES_UNWRAPPED_PAYLOAD =
            TEST_FUNCTIONS.register("relic_give_revealed_gives_unwrapped_payload", () -> RelicCommandGameTests::giveRevealedGivesTheUnwrappedPayload);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RELIC_GIVE_REVEALED_OF_EMPTY_TYPE_GIVES_NOTHING =
            TEST_FUNCTIONS.register("relic_give_revealed_of_empty_type_gives_nothing", () -> RelicCommandGameTests::giveRevealedOfAnEmptyTypeGivesNothing);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_GIVE_IS_ATTUNED_WITH_ITS_CHARGES =
            TEST_FUNCTIONS.register("seal_give_is_attuned_with_its_charges", () -> SealCommandGameTests::giveSealIsAttunedWithItsCharges);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RELIC_COMMAND_GIVES_THROUGH_THE_TREE =
            TEST_FUNCTIONS.register("relic_command_gives_through_the_tree", () -> RelicCommandGameTests::commandGivesRelicThroughTheTree);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_COMMAND_GIVES_THROUGH_THE_TREE =
            TEST_FUNCTIONS.register("seal_command_gives_through_the_tree", () -> SealCommandGameTests::commandGivesSealThroughTheTree);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_GIVE_DEFAULTS_TO_ALL_CHARGES =
            TEST_FUNCTIONS.register("seal_give_defaults_to_all_charges", () -> SealCommandGameTests::giveSealDefaultsToAllCharges);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_COMMAND_REFUSES_ZERO_CHARGES =
            TEST_FUNCTIONS.register("seal_command_refuses_zero_charges", () -> SealCommandGameTests::commandRefusesZeroCharges);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> READINGS_RESET_CLEARS_READINGS_AND_SESHTAS =
            TEST_FUNCTIONS.register("readings_reset_clears_readings_and_seshta", () -> SeshtaCommandGameTests::readingsResetClearsReadingsAndSeshtas);

    // --- Production planning (pure) ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STICKS_AND_TORCHES_FROM_LOGS_AND_COAL =
            TEST_FUNCTIONS.register("production_sticks_and_torches_from_logs_and_coal", () -> ProductionPlannerGameTests::productionSticksAndTorchesFromLogsAndCoal);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STICKS_FROM_LOGS =
            TEST_FUNCTIONS.register("production_sticks_from_logs", () -> ProductionPlannerGameTests::productionSticksFromLogs);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_TORCH_NEEDS_THREE_LEVELS =
            TEST_FUNCTIONS.register("production_torch_needs_three_levels", () -> ProductionPlannerGameTests::productionTorchNeedsThreeLevels);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_CHEST_FROM_LOGS =
            TEST_FUNCTIONS.register("production_chest_from_logs", () -> ProductionPlannerGameTests::productionChestFromLogs);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_IRON_CIRCLE_BOTH_DIRECTIONS =
            TEST_FUNCTIONS.register("production_iron_circle_both_directions", () -> ProductionPlannerGameTests::productionIronCircleBothDirections);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_FIRST_RECIPE_IMPOSSIBLE_IS_SKIPPED =
            TEST_FUNCTIONS.register("production_first_recipe_impossible_is_skipped", () -> ProductionPlannerGameTests::productionFirstRecipeImpossibleIsSkipped);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_LEAST_MISSING_RECIPE_IS_REPORTED =
            TEST_FUNCTIONS.register("production_least_missing_recipe_is_reported", () -> ProductionPlannerGameTests::productionLeastMissingRecipeIsReported);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_TAG_PLANKS_FROM_LOGS_WITH_MIXED_STOCK =
            TEST_FUNCTIONS.register("production_tag_planks_from_logs_with_mixed_stock", () -> ProductionPlannerGameTests::productionTagPlanksFromLogsWithMixedStock);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_SHARED_INTERMEDIATE_IS_ONE_STEP =
            TEST_FUNCTIONS.register("production_shared_intermediate_is_one_step", () -> ProductionPlannerGameTests::productionSharedIntermediateIsOneStep);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_ROUNDING_LEAVES_SURPLUS =
            TEST_FUNCTIONS.register("production_rounding_leaves_surplus", () -> ProductionPlannerGameTests::productionRoundingLeavesSurplus);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_BUCKETS_NEED_REFILL_RECIPE =
            TEST_FUNCTIONS.register("production_buckets_need_refill_recipe", () -> ProductionPlannerGameTests::productionBucketsNeedRefillRecipe);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_REMAINDERS_COUNT_AFTER_THEIR_STEP =
            TEST_FUNCTIONS.register("production_remainders_count_after_their_step", () -> ProductionPlannerGameTests::productionRemaindersCountAfterTheirStep);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_REMAINDERS_REUSED_BY_LATER_STEP =
            TEST_FUNCTIONS.register("production_remainders_reused_by_later_step", () -> ProductionPlannerGameTests::productionRemaindersReusedByLaterStep);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_SMELTING_IS_A_STEP =
            TEST_FUNCTIONS.register("production_smelting_is_a_step", () -> ProductionPlannerGameTests::productionSmeltingIsAStep);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_NOTHING_IN_STOCK_IS_MISSING =
            TEST_FUNCTIONS.register("production_nothing_in_stock_is_missing", () -> ProductionPlannerGameTests::productionNothingInStockIsMissing);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_NO_RECIPE_IS_MISSING =
            TEST_FUNCTIONS.register("production_no_recipe_is_missing", () -> ProductionPlannerGameTests::productionNoRecipeIsMissing);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_HUGE_AMOUNT_IS_TOO_LARGE =
            TEST_FUNCTIONS.register("production_huge_amount_is_too_large", () -> ProductionPlannerGameTests::productionHugeAmountIsTooLarge);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_WORK_BOUND_IS_TOO_LARGE =
            TEST_FUNCTIONS.register("production_work_bound_is_too_large", () -> ProductionPlannerGameTests::productionWorkBoundIsTooLarge);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_HUNDRED_RECIPES_WITHIN_WORK_BOUND =
            TEST_FUNCTIONS.register("production_hundred_recipes_within_work_bound", () -> ProductionPlannerGameTests::productionHundredRecipesWithinWorkBound);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_IS_DETERMINISTIC =
            TEST_FUNCTIONS.register("production_is_deterministic", () -> ProductionPlannerGameTests::productionIsDeterministic);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_CODEC_ROUND_TRIP =
            TEST_FUNCTIONS.register("production_codec_round_trip", () -> ProductionPlannerGameTests::productionCodecRoundTrip);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_DAMAGED_PLANS_ARE_REFUSED =
            TEST_FUNCTIONS.register("production_damaged_plans_are_refused", () -> ProductionPlannerGameTests::productionDamagedPlansAreRefused);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_SUMMARY_MATCHES_PLAN =
            TEST_FUNCTIONS.register("production_summary_matches_plan", () -> ProductionPlannerGameTests::productionSummaryMatchesPlan);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MANY_CRAFTING_CHECK_CELLS =
            TEST_FUNCTIONS.register("production_many_crafting_check_cells_do_not_overflow", () -> ProductionPlannerGameTests::productionManyCraftingCheckCellsDoNotOverflow);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RANDOM_PLANS_HOLD_THEIR_RULES =
            TEST_FUNCTIONS.register("production_random_plans_hold_their_rules", () -> ProductionPropertyGameTests::randomPlansHoldTheirRules);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_WORKSHOP_SINGLE_STEP_MATCHES_INGREDIENTS =
            TEST_FUNCTIONS.register("production_workshop_single_step_matches_ingredients", () -> WorkshopProductionGameTests::workshopSingleStepMatchesIngredients);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_CRAFTING_MATCHES_CRAFT_PLANNER =
            TEST_FUNCTIONS.register("production_crafting_matches_craft_planner", () -> ProductionCraftingGameTests::craftingMatchesCraftPlanner);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_REMAINDERS_FOLLOW_THE_PICK =
            TEST_FUNCTIONS.register("production_remainders_follow_the_pick", () -> ProductionCraftingGameTests::productionRemaindersFollowThePick);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MISSING_NAMES_THE_LOWEST_ITEMS =
            TEST_FUNCTIONS.register("production_missing_names_the_lowest_items", () -> ProductionPlannerGameTests::productionMissingNamesTheLowestItems);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_WORK_UNITS_OF_TYPICAL_PLANS =
            TEST_FUNCTIONS.register("production_work_units_of_typical_plans", () -> ProductionPlannerGameTests::productionWorkUnitsOfTypicalPlans);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_WORKSHOP_TWO_STEPS_FROM_LOGS_TO_CHEST =
            TEST_FUNCTIONS.register("production_workshop_two_steps_from_logs_to_chest", () -> WorkshopProductionGameTests::workshopTwoStepsFromLogsToChest);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_WORKSHOP_TAG_CELL_TAKES_ANY_PLANKS =
            TEST_FUNCTIONS.register("production_workshop_tag_cell_takes_any_planks", () -> WorkshopProductionGameTests::workshopTagCellTakesAnyPlanks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_WORKSHOP_MACHINE_NEEDS_MARKED_FURNACE =
            TEST_FUNCTIONS.register("production_workshop_machine_needs_marked_furnace", () -> WorkshopProductionGameTests::workshopMachineRecipeNeedsMarkedFurnace);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_WORKSHOP_UNLOADED_SHELF_IS_NOT_READ =
            TEST_FUNCTIONS.register("production_workshop_unloaded_shelf_is_not_read", () -> WorkshopProductionGameTests::workshopUnloadedShelfIsNotRead);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_WORKSHOP_MISSING_ITEM_IS_NAMED =
            TEST_FUNCTIONS.register("production_workshop_missing_item_is_named", () -> WorkshopProductionGameTests::workshopMissingItemIsNamed);

    // --- Productions: the saved form and the record operations ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RECORD_CODEC_ROUND_TRIPS =
            TEST_FUNCTIONS.register("production_record_codec_round_trips", () -> ProductionRecordGameTests::productionCodecRoundTrips);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RECORD_DAMAGED_IS_DROPPED =
            TEST_FUNCTIONS.register("production_record_damaged_is_dropped", () -> ProductionRecordGameTests::damagedProductionIsDroppedAlone);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RECORD_COLLECT_STOPS_AT_PLAN =
            TEST_FUNCTIONS.register("production_record_collect_stops_at_plan", () -> ProductionRecordGameTests::collectStopsAtThePlanAndEndKeepsItems);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_PROGRESS_CODEC_ROUND_TRIPS =
            TEST_FUNCTIONS.register("production_progress_codec_round_trips", () -> ProductionProgressGameTests::progressCodecRoundTrips);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_PROGRESS_KEEPS_ITS_RULES =
            TEST_FUNCTIONS.register("production_progress_keeps_its_rules", () -> ProductionProgressGameTests::progressKeepsItsRules);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_CRAFT_CLAIM_AT_A_MAT =
            TEST_FUNCTIONS.register("production_craft_claim_at_a_mat", () -> ProductionCraftClaimGameTests::golemClaimsReadyCraftsAtAMat);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_CRAFT_PLANKS_INTO_ARCHIVE =
            TEST_FUNCTIONS.register("production_craft_planks_into_archive", () -> ProductionCraftClaimGameTests::golemCraftsThePlanksIntoTheArchive);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_CRAFT_TARGET_TO_CHEST =
            TEST_FUNCTIONS.register("production_craft_target_to_chest", () -> ProductionCraftFlowGameTests::craftedTargetGoesToTheOrdersChest);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_CRAFT_SEATED_AT_MAT =
            TEST_FUNCTIONS.register("production_craft_seated_at_mat", () -> ProductionCraftFlowGameTests::seatedOnlyWhileCraftingAtMat);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_CRAFT_UNREACHABLE_MAT =
            TEST_FUNCTIONS.register("production_craft_unreachable_mat", () -> ProductionCraftFlowGameTests::unreachableMatMarksUnreachable);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_CRAFT_FLOATING_MAT =
            TEST_FUNCTIONS.register("production_craft_floating_mat", () -> ProductionCraftFlowGameTests::floatingMatCraftsBesideIt);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_CRAFT_POUCH_FULL =
            TEST_FUNCTIONS.register("production_craft_pouch_full", () -> ProductionCraftFlowGameTests::pouchFullStoresMidBatch);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_CRAFT_CANCEL_MID_BATCH =
            TEST_FUNCTIONS.register("production_craft_cancel_mid_batch", () -> ProductionCraftFlowGameTests::cancelMidBatchConservesItems);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_CRAFT_BROKEN_MAT_MID_BATCH =
            TEST_FUNCTIONS.register("production_craft_broken_mat_mid_batch", () -> ProductionCraftFlowGameTests::brokenMatMidBatchConservesItems);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_CRAFT_TWO_GOLEMS_BATCH =
            TEST_FUNCTIONS.register("production_craft_two_golems_batch", () -> ProductionCraftFlowGameTests::twoGolemsWaitForBatchResults);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_CRAFT_TARGET_TO_SEALED =
            TEST_FUNCTIONS.register("production_craft_target_to_sealed", () -> ProductionCraftFlowGameTests::craftedTargetGoesToASealedTarget);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_CRAFT_GOLEM_KILLED =
            TEST_FUNCTIONS.register("production_craft_golem_killed", () -> ProductionCraftFlowGameTests::golemKilledWithInputsLosesItsWork);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_CRAFT_CANCEL =
            TEST_FUNCTIONS.register("production_craft_cancel", () -> ProductionCraftFlowGameTests::cancelWhileCrafting);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_CRAFT_SAVE_LOAD =
            TEST_FUNCTIONS.register("production_craft_save_load", () -> ProductionCraftFlowGameTests::saveAndLoadWhileCrafting);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_CRAFT_RECIPE_GONE =
            TEST_FUNCTIONS.register("production_craft_recipe_gone", () -> ProductionCraftFlowGameTests::recipeGoneEndsTheWork);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_CRAFT_WAITS_IN_ARCHIVE =
            TEST_FUNCTIONS.register("production_craft_waits_in_archive", () -> ProductionCraftFlowGameTests::targetWaitsInArchiveForAPlace);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_CRAFT_TWO_MATS =
            TEST_FUNCTIONS.register("production_craft_two_mats", () -> ProductionCraftFlowGameTests::threeGolemsTwoMatsCraftTogether);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_CRAFT_MAT_TAKEN_AWAY =
            TEST_FUNCTIONS.register("production_craft_mat_taken_away", () -> ProductionCraftFlowGameTests::matTakenAwayThenPlacedAgain);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_CRAFT_FULL_PLACE_AND_ARCHIVE =
            TEST_FUNCTIONS.register("production_craft_full_place_and_archive", () -> ProductionCraftFlowGameTests::fullPlaceAndArchiveEndTheProduction);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_UNION_OTHER_TABLET =
            TEST_FUNCTIONS.register("production_union_other_tablet", () -> ProductionUnionGameTests::anotherGolemsTabletIsCraftedFrom);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_UNION_ONE_STEP =
            TEST_FUNCTIONS.register("production_union_one_step", () -> ProductionUnionGameTests::anyGolemCoversOneStep);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_UNION_TABLET_GONE =
            TEST_FUNCTIONS.register("production_union_tablet_gone", () -> ProductionUnionGameTests::tabletGoneEndsTheProduction);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_UNION_LARGE_STEP =
            TEST_FUNCTIONS.register("production_union_large_step", () -> ProductionUnionGameTests::largeStepGetsItsPicks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_PICKAXE =
            TEST_FUNCTIONS.register("production_machine_pickaxe", () -> ProductionMachineGameTests::pickaxeFromRawIronAndLogs);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_FINAL_SMELTING =
            TEST_FUNCTIONS.register("production_machine_final_smelting", () -> ProductionMachineGameTests::finalStepSmelts);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_TWO_FURNACES =
            TEST_FUNCTIONS.register("production_machine_two_furnaces", () -> ProductionMachineGameTests::twoFurnacesInParallel);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_SMOKER =
            TEST_FUNCTIONS.register("production_machine_smoker", () -> ProductionMachineGameTests::smokerStep);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_BLAST_FURNACE =
            TEST_FUNCTIONS.register("production_machine_blast_furnace", () -> ProductionMachineGameTests::blastFurnaceStep);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_MARKED_LATER =
            TEST_FUNCTIONS.register("production_machine_marked_later", () -> ProductionMachineGameTests::noFurnaceThenOneMarked);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_BROKEN =
            TEST_FUNCTIONS.register("production_machine_broken", () -> ProductionMachineGameTests::furnaceBrokenWhileSmelting);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_RESULT_TAKEN =
            TEST_FUNCTIONS.register("production_machine_result_taken", () -> ProductionMachineGameTests::playerTakesTheResult);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_ALL_RESULTS_TAKEN =
            TEST_FUNCTIONS.register("production_machine_all_results_taken", () -> ProductionMachineGameTests::playerTakesAllResultsReleasesTheSpentBatch);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_CANCEL =
            TEST_FUNCTIONS.register("production_machine_cancel", () -> ProductionMachineGameTests::cancelWhileSmelting);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_SAVED_ASLEEP =
            TEST_FUNCTIONS.register("production_machine_saved_asleep", () -> ProductionMachineGameTests::savedAndAsleepWhileSmelting);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_WAITS_FOR_FUEL =
            TEST_FUNCTIONS.register("production_waits_for_fuel_then_finishes", () -> ProductionMachineGameTests::waitsForFuelThenFinishes);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_TIME_LIMIT_IGNORED =
            TEST_FUNCTIONS.register("production_machine_time_limit_ignored", () -> ProductionMachineGameTests::timeLimitDoesNotInterruptProduction);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_FOREIGN_OUTPUT =
            TEST_FUNCTIONS.register("production_machine_foreign_output", () -> ProductionMachineGameTests::foreignOutputDoesNotBlockTheOrder);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_RANDOM_0 =
            TEST_FUNCTIONS.register("production_machine_random_0", () -> (Consumer<GameTestHelper>) helper -> ProductionMachineGameTests.randomRun(helper, 0L));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_RANDOM_1 =
            TEST_FUNCTIONS.register("production_machine_random_1", () -> (Consumer<GameTestHelper>) helper -> ProductionMachineGameTests.randomRun(helper, 1L));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_RANDOM_2 =
            TEST_FUNCTIONS.register("production_machine_random_2", () -> (Consumer<GameTestHelper>) helper -> ProductionMachineGameTests.randomRun(helper, 2L));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_RANDOM_3 =
            TEST_FUNCTIONS.register("production_machine_random_3", () -> (Consumer<GameTestHelper>) helper -> ProductionMachineGameTests.randomRun(helper, 3L));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_RANDOM_4 =
            TEST_FUNCTIONS.register("production_machine_random_4", () -> (Consumer<GameTestHelper>) helper -> ProductionMachineGameTests.randomRun(helper, 4L));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_RANDOM_5 =
            TEST_FUNCTIONS.register("production_machine_random_5", () -> (Consumer<GameTestHelper>) helper -> ProductionMachineGameTests.randomRun(helper, 5L));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_RANDOM_6 =
            TEST_FUNCTIONS.register("production_machine_random_6", () -> (Consumer<GameTestHelper>) helper -> ProductionMachineGameTests.randomRun(helper, 6L));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_RANDOM_7 =
            TEST_FUNCTIONS.register("production_machine_random_7", () -> (Consumer<GameTestHelper>) helper -> ProductionMachineGameTests.randomRun(helper, 7L));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_RANDOM_8 =
            TEST_FUNCTIONS.register("production_machine_random_8", () -> (Consumer<GameTestHelper>) helper -> ProductionMachineGameTests.randomRun(helper, 8L));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_RANDOM_9 =
            TEST_FUNCTIONS.register("production_machine_random_9", () -> (Consumer<GameTestHelper>) helper -> ProductionMachineGameTests.randomRun(helper, 9L));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_JOB_TAKEN =
            TEST_FUNCTIONS.register("production_machine_job_taken", () -> ProductionMachineGameTests::jobTakenWhileWorking);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_UNLOADED_ARCHIVE =
            TEST_FUNCTIONS.register("production_machine_unloaded_archive", () -> ProductionMachineGameTests::endWithUnloadedArchive);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STALL_WALLED_IN =
            TEST_FUNCTIONS.register("production_stall_walled_in", () -> ProductionStallGameTests::walledInWhileCarrying);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STALL_STAY =
            TEST_FUNCTIONS.register("production_stall_stay", () -> ProductionStallGameTests::stayWithAMachineClaimed);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STALL_FINISHED_MACHINE =
            TEST_FUNCTIONS.register("production_stall_finished_machine", () -> ProductionStallGameTests::finishedMachineIsNotKeptForAGolemThatCannotCome);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STALL_MAT_WALLED =
            TEST_FUNCTIONS.register("production_stall_mat_walled", () -> ProductionStallGameTests::walledOffMatIsNamed);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STALL_MAT_ONE =
            TEST_FUNCTIONS.register("production_stall_mat_one", () -> ProductionStallGameTests::matUnreachableForOneGolem);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STALL_UNLOADED =
            TEST_FUNCTIONS.register("production_stall_unloaded", () -> ProductionStallGameTests::unloadedWithInputs);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STALL_PIT =
            TEST_FUNCTIONS.register("production_stall_pit", () -> ProductionStallGameTests::noStandingSpotWithoutAWayBack);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STALL_ARCHIVE_NO_SPOT =
            TEST_FUNCTIONS.register("production_stall_archive_no_spot", () -> ProductionStallGameTests::archiveWithoutStandableSpotIsNamedWithoutAnyFailure);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MACHINE_INNER_STEP_UNMARKED =
            TEST_FUNCTIONS.register("production_machine_inner_step_unmarked", () -> ProductionMachineGameTests::noFurnaceForAnInnerStep);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_TICK_COST =
            TEST_FUNCTIONS.register("production_tick_cost", () -> ProductionTickCostGameTests::aFullWorkshopCostsLittle);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RECIPE_SHARED_PLANKS =
            TEST_FUNCTIONS.register("production_recipe_shared_planks", () -> ProductionRecipeGameTests::sharedPlanksMakeThePickaxeAndSurplusReturns);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RECIPE_CAKE_BUCKETS =
            TEST_FUNCTIONS.register("production_recipe_cake_buckets", () -> ProductionRecipeGameTests::cakeReturnsItsBuckets);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RECIPE_STOCK_INTERMEDIATE =
            TEST_FUNCTIONS.register("production_recipe_stock_intermediate", () -> ProductionRecipeGameTests::stockOfAnIntermediateStaysUntouched);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RECIPE_PLANKS_PARTLY_STOCK =
            TEST_FUNCTIONS.register("production_recipe_planks_partly_stock", () -> ProductionRecipeGameTests::planksPartlyInStockPartlyCrafted);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RECIPE_TWO_INDEPENDENT_STEPS =
            TEST_FUNCTIONS.register("production_recipe_two_independent_steps", () -> ProductionRecipeGameTests::twoIndependentStepsRunInParallel);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RECIPE_ORDER_TO_PLAYER =
            TEST_FUNCTIONS.register("production_recipe_order_to_player", () -> ProductionRecipeGameTests::orderToThePlayerGoesThroughTheRecord);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RECIPE_SLEEP_WHILE_DELIVERING =
            TEST_FUNCTIONS.register("production_recipe_sleep_while_delivering", () -> ProductionRecipeGameTests::sleepWhileDeliveringKeepsTheLedger);

    // --- Productions: the loads of the golems and the items they carry for a production ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_FETCH_NOT_RESERVED =
            TEST_FUNCTIONS.register("production_fetch_not_reserved", () -> ProductionLoadGameTests::fetchedItemsAreNotReserved);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_FETCH_WITHIN_PLAN =
            TEST_FUNCTIONS.register("production_fetch_within_plan", () -> ProductionLoadGameTests::fetchedStaysWithinPlan);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_DIRECT_MAT =
            TEST_FUNCTIONS.register("production_direct_mat", () -> ProductionDirectGameTests::directFetchForMatStepKeepsRawsOutOfArchive);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_DIRECT_MACHINE =
            TEST_FUNCTIONS.register("production_direct_machine", () -> ProductionDirectGameTests::directFetchForMachineStepKeepsRawsOutOfArchive);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_CHAINING =
            TEST_FUNCTIONS.register("production_chaining", () -> ProductionDirectGameTests::chainingCraftsNextHandStepWithoutVesselRoundTrip);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_PLAYER_TAKES_MIDWAY =
            TEST_FUNCTIONS.register("production_player_takes_midway", () -> ProductionDirectGameTests::playerTakesRawMidwayThenReturnsIt);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MIXED_KIND =
            TEST_FUNCTIONS.register("production_mixed_kind", () -> ProductionDirectGameTests::mixedRawAndIntermediateKindUsesBothSources);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_SAVE_LOAD_MID_FETCH =
            TEST_FUNCTIONS.register("production_save_load_mid_fetch", () -> ProductionDirectGameTests::saveAndLoadInMidFetch);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_MULTI_VESSEL_FRAGMENTATION =
            TEST_FUNCTIONS.register("production_multi_vessel_fragmentation", () -> ProductionDirectGameTests::multiVesselFragmentationBound);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_SINGLE_GOLEM_TWO_ORDERS =
            TEST_FUNCTIONS.register("production_single_golem_two_orders", () -> ProductionDirectGameTests::singleGolemFinishesTwoParallelOrders);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_REVIEW_PROVENANCE =
            TEST_FUNCTIONS.register("production_review_provenance", () -> ProductionReviewGameTests::craftedAndVesselItemsKeepTheirProvenance);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_REVIEW_PARTIAL_RETURN =
            TEST_FUNCTIONS.register("production_review_partial_return", () -> ProductionReviewGameTests::rawsStayTrackedUntilStorageHasRoom);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_REVIEW_SUPPLY_ONLY =
            TEST_FUNCTIONS.register("production_review_supply_only", () -> ProductionReviewGameTests::rawsOnlyReturnToSupplyContainers);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_REVIEW_WAITING =
            TEST_FUNCTIONS.register("production_review_waiting", () -> ProductionReviewGameTests::waitingForIngredientsDoesNotBlacklistMat);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_REVIEW_PARTIAL_STACK =
            TEST_FUNCTIONS.register("production_review_partial_stack", () -> ProductionReviewGameTests::partialStackInArchiveAcceptsOutput);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_REVIEW_CHARGES =
            TEST_FUNCTIONS.register("production_review_charges", () -> ProductionReviewGameTests::chargesCacheFollowsContainerChangesWithinTick);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_REVIEW_DIMENSION =
            TEST_FUNCTIONS.register("production_review_dimension", () -> ProductionReviewGameTests::resolvedCacheIsPerDimension);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_REVIEW_BOUNDED =
            TEST_FUNCTIONS.register("production_review_bounded", () -> ProductionReviewGameTests::reservationCachesAreBounded);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_REVIEW_UNREACHABLE =
            TEST_FUNCTIONS.register("production_review_unreachable", () -> ProductionReviewGameTests::unreachableVesselDoesNotBlockRawFallback);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_REVIEW_RESERVED_VESSEL =
            TEST_FUNCTIONS.register("production_review_reserved_vessel", () -> ProductionReviewGameTests::reservedVesselSpotWaitsInsteadOfRawFetch);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_REVIEW_CHEST_AGAINST_WALL =
            TEST_FUNCTIONS.register("production_review_chest_against_wall", () -> ProductionReviewGameTests::chestAgainstWallStillSupplies);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_REVIEW_STRANDED =
            TEST_FUNCTIONS.register("production_review_stranded", () -> ProductionReviewGameTests::strandedOnlyWhenSlatesLackRoom);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_REVIEW_PARTIAL_INPUTS =
            TEST_FUNCTIONS.register("production_review_partial_inputs", () -> ProductionReviewGameTests::twoGolemsHoldingPartialInputsWaitAndFinish);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_REVIEW_UNLOADED_SUPPLY =
            TEST_FUNCTIONS.register("production_review_unloaded_supply", () -> ProductionReviewGameTests::unloadedSupplyContainerSleepsThenResumes);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_HANDOVER_KILLED_TAKING =
            TEST_FUNCTIONS.register("production_handover_killed_taking", () -> ProductionHandoverGameTests::killedWhenTakingFromAChest);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_HANDOVER_KILLED_FROM_VESSEL =
            TEST_FUNCTIONS.register("production_handover_killed_from_vessel", () -> ProductionHandoverGameTests::killedWhenTakingFromAVessel);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_HANDOVER_KILLED_RETURNING =
            TEST_FUNCTIONS.register("production_handover_killed_returning", () -> ProductionHandoverGameTests::killedWhenReturningToAChest);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_HANDOVER_DOUBLE_CHEST =
            TEST_FUNCTIONS.register("production_handover_double_chest", () -> ProductionHandoverGameTests::doubleChestCollectsFromBothHalves);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_HANDOVER_SEALED =
            TEST_FUNCTIONS.register("production_handover_sealed", () -> ProductionHandoverGameTests::sortedContainerKeepsItsStockTarget);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_HANDOVER_SAVE_RETURNING =
            TEST_FUNCTIONS.register("production_handover_save_returning", () -> ProductionHandoverGameTests::saveAndLoadWhileReturning);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_HANDOVER_THREE_RETURN =
            TEST_FUNCTIONS.register("production_handover_three_return", () -> ProductionHandoverGameTests::threeGolemsReturnAtOnce);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_LIFE_DEATH =
            TEST_FUNCTIONS.register("production_life_death_releases", () -> ProductionLifeGameTests::deathReleasesTheWork);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_LIFE_JOB_CHANGE =
            TEST_FUNCTIONS.register("production_life_job_change_releases", () -> ProductionLifeGameTests::jobChangeReleasesTheWork);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_LIFE_PICKUP =
            TEST_FUNCTIONS.register("production_life_pickup_leftovers", () -> ProductionLifeGameTests::pickupMakesTheWorkLeftovers);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_LIFE_UNLOAD =
            TEST_FUNCTIONS.register("production_life_unload_drops_claim", () -> ProductionLifeGameTests::unloadKeepsWorkUntilOrphaned);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_LIFE_ORPHAN =
            TEST_FUNCTIONS.register("production_life_orphan_forgotten", () -> ProductionLifeGameTests::orphanWorkEndsAfterAMinute);

    // --- Productions: the golems' claims on the raw items, in memory ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_COLLECT_INTO_ARCHIVE =
            TEST_FUNCTIONS.register("production_collect_into_archive", () -> ProductionCollectGameTests::golemCollectsTheReservedLogsIntoTheArchive);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_SCENE_THREE_GOLEMS =
            TEST_FUNCTIONS.register("production_scene_three_golems", () -> ProductionScenesGameTests::threeGolemsCollectTheLogsOnce);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_SCENE_PLAYER_TAKES_LOGS =
            TEST_FUNCTIONS.register("production_scene_player_takes_logs", () -> ProductionScenesGameTests::playerTakesReservedLogsAndPutsThemBack);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_SCENE_TWO_ORDERS_TWO_ARCHIVES =
            TEST_FUNCTIONS.register("production_scene_two_orders_two_archives", () -> ProductionScenesGameTests::twoOrdersShareTheArchivesOfTwoDesks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STOCK_ORDER_IS_HIDDEN =
            TEST_FUNCTIONS.register("production_stock_order_is_hidden", () -> ProductionStockSavingGameTests::isFoundAndInNoList);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STOCK_ORDER_SAVES =
            TEST_FUNCTIONS.register("production_stock_order_saves", () -> ProductionStockSavingGameTests::savesWithItsProduction);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STOCK_KEEPS_STICKS =
            TEST_FUNCTIONS.register("production_stock_keeps_sticks", () -> ProductionStockGameTests::keepsSticksFromLogs);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STOCK_TWO_TARGETS =
            TEST_FUNCTIONS.register("production_stock_two_targets", () -> ProductionStockGameTests::twoTargetsOneAtATime);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STOCK_SINGLE_STEP =
            TEST_FUNCTIONS.register("production_stock_single_step", () -> ProductionStockGameTests::singleStepMakesNoProduction);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STOCK_GAP_ONCE =
            TEST_FUNCTIONS.register("production_stock_gap_once", () -> ProductionStockGameTests::stockRunAndProductionFillTheGapOnce);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STOCK_MISSING_RAW =
            TEST_FUNCTIONS.register("production_stock_missing_raw", () -> ProductionStockGameTests::missingRawMaterialDoesNotLoop);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STOCK_FEATURE_OFF =
            TEST_FUNCTIONS.register("production_stock_feature_off", () -> ProductionStockGameTests::featureOffDoesNothing);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STOCK_ORDER_COLLECTING =
            TEST_FUNCTIONS.register("production_stock_order_collecting", () -> ProductionStockEndGameTests::orderTakesThePlaceWhileCollecting);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STOCK_ORDER_CRAFTING =
            TEST_FUNCTIONS.register("production_stock_order_crafting", () -> ProductionStockEndGameTests::orderWaitsForACraftingProduction);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STOCK_LOWERED =
            TEST_FUNCTIONS.register("production_stock_lowered", () -> ProductionStockEndGameTests::loweredTargetEndsTheProduction);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STOCK_SEAL_REMOVED =
            TEST_FUNCTIONS.register("production_stock_seal_removed", () -> ProductionStockEndGameTests::removedSealEndsTheProduction);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STOCK_CHEST_BROKEN =
            TEST_FUNCTIONS.register("production_stock_chest_broken", () -> ProductionStockEndGameTests::brokenContainerEndsTheProduction);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STOCK_BOARD =
            TEST_FUNCTIONS.register("production_stock_board", () -> ProductionStockGameTests::boardShowsTheProductionInItsRow);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STOCK_RELOAD_STAGES =
            TEST_FUNCTIONS.register("production_stock_reload_stages", () -> ProductionStockLifeGameTests::savedAndLoadedInEveryStage);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STOCK_RELOAD_RETURNING =
            TEST_FUNCTIONS.register("production_stock_reload_returning", () -> ProductionStockLifeGameTests::savedAndLoadedWhileReturning);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STOCK_KILLED_COLLECTING =
            TEST_FUNCTIONS.register("production_stock_killed_collecting", () -> ProductionStockLifeGameTests::golemKilledWhileCollecting);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_STOCK_KILLED_CRAFTING =
            TEST_FUNCTIONS.register("production_stock_killed_crafting", () -> ProductionStockLifeGameTests::golemKilledWhileCrafting);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_COLLECT_PROGRESS =
            TEST_FUNCTIONS.register("production_collect_progress", () -> ProductionCollectGameTests::progressCountsCollectedAndNeeded);

    // --- Productions: the start, its checks in order, the archives and the places ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_START_OFF_WITHOUT_FEATURE =
            TEST_FUNCTIONS.register("production_start_off_without_feature", () -> ProductionStartGameTests::startIsOffWithoutTheFeature);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_START_NEEDS_ARCHIVE_AND_MAT =
            TEST_FUNCTIONS.register("production_start_needs_archive_and_mat", () -> ProductionStartGameTests::startNeedsAnArchiveAndAMat);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_START_SINGLE_STEP_NOT_NEEDED =
            TEST_FUNCTIONS.register("production_start_single_step_not_needed", () -> ProductionStartGameTests::singleStepCoveredIsNotNeeded);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_START_MISSING =
            TEST_FUNCTIONS.register("production_start_missing", () -> ProductionStartGameTests::missingItemsAreMissing);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_START_HUGE_IS_TOO_LARGE =
            TEST_FUNCTIONS.register("production_start_huge_is_too_large", () -> ProductionStartGameTests::hugeAmountIsTooLarge);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_START_PLACES_FOLLOW_DESKS =
            TEST_FUNCTIONS.register("production_start_places_follow_desks", () -> ProductionStartGameTests::placesFollowTheDesks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_START_SECOND_NO_PLACE =
            TEST_FUNCTIONS.register("production_start_second_order_no_place", () -> ProductionStartGameTests::secondOrderWithoutAPlaceIsNoPlace);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_START_SAVES_AND_OWNS =
            TEST_FUNCTIONS.register("production_start_saves_and_owns_archives", () -> ProductionStartGameTests::startSavesAndOwnsArchives);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_START_NO_ARCHIVE_TWO_OWNERS =
            TEST_FUNCTIONS.register("production_start_no_archive_two_owners", () -> ProductionStartGameTests::noArchiveHasTwoOwners);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_START_ARCHIVE_CHOICE =
            TEST_FUNCTIONS.register("production_start_archive_choice", () -> ProductionStartGameTests::archiveChoiceTakesTheFewest);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_START_SINGLE_CLICK_STICKS =
            TEST_FUNCTIONS.register("production_start_single_click_sticks", () -> ProductionStartGameTests::singleStylusClickLinksChestForSticksOrder);

    // --- Productions: the reservation of raw materials in the storage ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RESERVED_NOT_TAKEABLE =
            TEST_FUNCTIONS.register("production_reserved_not_takeable", () -> ProductionReservationGameTests::reservedLogsAreNotTakeable);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RESERVED_NOT_IN_POOL =
            TEST_FUNCTIONS.register("production_reserved_not_in_pool", () -> ProductionReservationGameTests::reservedLogsAreNotInThePool);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RESERVED_PLAYER_TAKES =
            TEST_FUNCTIONS.register("production_reserved_player_takes", () -> ProductionReservationGameTests::playerTakesAndPutsBackReservedLogs);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RESERVED_IS_OUTSTANDING =
            TEST_FUNCTIONS.register("production_reserved_is_outstanding", () -> ProductionReservationGameTests::reservedIsTheOutstanding);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RESERVED_SECOND_WAITS =
            TEST_FUNCTIONS.register("production_reserved_second_waits", () -> ProductionReservationGameTests::secondOrderWaitsForTheReservedLogs);

    // --- Productions: the accounting and the state of an order with a production ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_ACCOUNTING_BUSY_COLLECTING =
            TEST_FUNCTIONS.register("production_accounting_busy_collecting", () -> ProductionAccountingGameTests::startedOrderIsBusyAndCollecting);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_ACCOUNTING_MISSING_WAITS =
            TEST_FUNCTIONS.register("production_accounting_missing_waits", () -> ProductionAccountingGameTests::missingReservedItemsAreWaiting);

    // --- Productions: resolving each second, and the planning cost ---

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RESOLVE_ORDER_GONE =
            TEST_FUNCTIONS.register("production_resolve_order_gone", () -> ProductionResolveGameTests::orderGoneEndsAnEmptyProduction);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RESOLVE_ARCHIVE_GONE_FORGETS =
            TEST_FUNCTIONS.register("production_resolve_archive_gone_forgets", () -> ProductionResolveGameTests::goneArchiveWithItemsEndsAndForgetsThem);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RESOLVE_ARCHIVE_GONE_ENDS =
            TEST_FUNCTIONS.register("production_resolve_archive_gone_ends", () -> ProductionResolveGameTests::goneArchiveWithoutItemsEnds);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RESOLVE_OWNER_RELEASED =
            TEST_FUNCTIONS.register("production_resolve_owner_released", () -> ProductionResolveGameTests::ownerWithoutProductionIsReleased);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RESOLVE_UNLOADED_ARCHIVE =
            TEST_FUNCTIONS.register("production_resolve_unloaded_archive", () -> ProductionResolveGameTests::unloadedArchiveIsLeftAlone);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RESOLVE_UNLOADED_BOARD =
            TEST_FUNCTIONS.register("production_resolve_unloaded_board", () -> ProductionResolveGameTests::unloadedBoardIsLeftAlone);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RESOLVE_STAGGERED =
            TEST_FUNCTIONS.register("production_resolve_staggered", () -> ProductionResolveGameTests::resolvingIsStaggeredOverASecond);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RESOLVE_BREAK_INDEX =
            TEST_FUNCTIONS.register("production_resolve_breaking_index_returns_from_unformed", () -> ProductionResolveGameTests::breakingIndexReturnsItemsFromAnUnformedSlate);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RESOLVE_SHRINKING_WALL =
            TEST_FUNCTIONS.register("production_resolve_shrinking_wall_keeps_order", () -> ProductionResolveGameTests::shrinkingWallKeepsAnOrderInItsStillValidWall);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RESOLVE_PARTIAL_UNLOAD =
            TEST_FUNCTIONS.register("production_resolve_partial_unload_left_alone", () -> ProductionResolveGameTests::partiallyUnloadedWallIsLeftAlone);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_RESOLVE_RETURN_SCOPED =
            TEST_FUNCTIONS.register("production_resolve_return_scoped_to_workshop", () -> ProductionResolveGameTests::returningOnlyTouchesTheGolemsWorkshop);
    // --- Production ending: cancel, archive broken, storage full, order again at once, golem killed while returning ---
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_END_CANCEL_EARLY =
            TEST_FUNCTIONS.register("production_end_cancel_early", () -> ProductionEndingGameTests::cancelEarlyReturnsAll);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_END_CANCEL_MID =
            TEST_FUNCTIONS.register("production_end_cancel_mid", () -> ProductionEndingGameTests::cancelMidReturnsAll);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_END_CANCEL_LATE =
            TEST_FUNCTIONS.register("production_end_cancel_late", () -> ProductionEndingGameTests::cancelLateReturnsAll);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_END_CANCEL_AT_60 =
            TEST_FUNCTIONS.register("production_end_cancel_at_60", () -> (GameTestHelper helper) -> ProductionEndingGameTests.cancelAt(helper, 60));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_END_CANCEL_AT_100 =
            TEST_FUNCTIONS.register("production_end_cancel_at_100", () -> (GameTestHelper helper) -> ProductionEndingGameTests.cancelAt(helper, 100));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_END_CANCEL_AT_200 =
            TEST_FUNCTIONS.register("production_end_cancel_at_200", () -> (GameTestHelper helper) -> ProductionEndingGameTests.cancelAt(helper, 200));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_END_CANCEL_AT_250 =
            TEST_FUNCTIONS.register("production_end_cancel_at_250", () -> (GameTestHelper helper) -> ProductionEndingGameTests.cancelAt(helper, 250));
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_END_ARCHIVE_BROKEN =
            TEST_FUNCTIONS.register("production_end_archive_broken", () -> ProductionEndingGameTests::archiveBrokenWhileCollectingEndsTheProduction);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_END_ARCHIVE_BREAK_DROPS_CLAIM =
            TEST_FUNCTIONS.register("production_end_archive_break_drops_claim", () -> ProductionEndingGameTests::archiveBreakDropsTheClaim);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_END_STORAGE_FULL =
            TEST_FUNCTIONS.register("production_end_storage_full", () -> ProductionEndingGameTests::storageFullKeepsTheArchiveUntilRoom);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_END_ORDER_AGAIN =
            TEST_FUNCTIONS.register("production_end_order_again", () -> ProductionEndingGameTests::cancelAndOrderAgainAtOnceWaitsForTheArchive);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_END_GOLEM_KILLED =
            TEST_FUNCTIONS.register("production_end_golem_killed", () -> ProductionEndingGameTests::golemKilledWhileReturningKeepsTheArchive);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_ASK_ONCE_PER_SECOND =
            TEST_FUNCTIONS.register("production_ask_once_per_second", () -> ProductionResolveGameTests::planningIsAskedOncePerSecond);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_ASK_NO_ARCHIVE_NEVER_PLANS =
            TEST_FUNCTIONS.register("production_ask_no_archive_never_plans", () -> ProductionResolveGameTests::workshopWithoutArchiveNeverPlans);

    // --- Productions: the faults of the collecting slice (dimensions, refusals, places, reservation cost and kinds) ---
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_FAULT_OTHER_DIMENSION =
            TEST_FUNCTIONS.register("production_fault_other_dimension", () -> ProductionFaultGameTests::otherDimensionDoesNotEndTheProduction);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_FAULT_PLACES_LEVEL =
            TEST_FUNCTIONS.register("production_fault_places_level", () -> ProductionFaultGameTests::placesAreTheDesksOfTheWorkshopsLevel);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_FAULT_RESERVATION_DIMENSION =
            TEST_FUNCTIONS.register("production_fault_reservation_dimension", () -> ProductionFaultGameTests::reservationIsOnlyForTheStoragesDimension);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_FAULT_ASK_NO_PLACE =
            TEST_FUNCTIONS.register("production_fault_ask_no_place", () -> ProductionFaultGameTests::noPlaceIsAskedAgainAfterTheProductionEnds);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_FAULT_ASK_MISSING =
            TEST_FUNCTIONS.register("production_fault_ask_missing", () -> ProductionFaultGameTests::missingIsAskedAgainWhenTheItemsArrive);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_FAULT_ASK_NO_PARTS =
            TEST_FUNCTIONS.register("production_fault_ask_no_parts", () -> ProductionFaultGameTests::noPartsIsAskedAgainAfterTheArchiveIsLinked);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_FAULT_ASK_NO_ARCHIVE_SPACE =
            TEST_FUNCTIONS.register("production_fault_ask_no_archive_space", () -> ProductionFaultGameTests::noArchiveSpaceIsAskedAgainAfterTheOwnerEnds);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_FAULT_ASK_BUSY =
            TEST_FUNCTIONS.register("production_fault_ask_busy", () -> ProductionFaultGameTests::busyIsAskedAgainAfterTheClaimEnds);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_FAULT_ASK_CAP =
            TEST_FUNCTIONS.register("production_fault_ask_cap", () -> ProductionFaultGameTests::changesAreSeenAtMostOncePerSecond);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_FAULT_CRAFTING_PLACE =
            TEST_FUNCTIONS.register("production_fault_crafting_place", () -> ProductionFaultGameTests::craftingProductionTakesThePlace);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_FAULT_RETURNING_PLACE =
            TEST_FUNCTIONS.register("production_fault_returning_place", () -> ProductionFaultGameTests::returningProductionTakesNoPlace);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_FAULT_INDEX_ONCE =
            TEST_FUNCTIONS.register("production_fault_index_once", () -> ProductionFaultGameTests::reservationIndexesTheStorageOnce);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_FAULT_EXACT_COMPONENTS =
            TEST_FUNCTIONS.register("production_fault_exact_components", () -> ProductionFaultGameTests::reservationUsesTheExactComponents);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_COLLECT_STARTS_ON_SCAN =
            TEST_FUNCTIONS.register("production_collect_starts_on_scan", () -> ProductionCollectGameTests::productionStartsByItselfOnTheScan);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_FAULT_NAMED_STACK =
            TEST_FUNCTIONS.register("production_fault_named_stack", () -> ProductionFaultGameTests::namedStackIsNotThePlainOne);


    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_REHOME_ITEMS =
            TEST_FUNCTIONS.register("production_rehome_items", () -> ProductionRehomingGameTests::archiveWithItemsIsNotChosenUntilEmpty);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_DISSOLVE_COLLECTING =
            TEST_FUNCTIONS.register("production_dissolve_collecting", () -> ProductionDissolveGameTests::dissolvedWhileCollectingEndsAndFreesTheArchive);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_DISSOLVE_RETURNING =
            TEST_FUNCTIONS.register("production_dissolve_returning", () -> ProductionDissolveGameTests::dissolvedWhileReturningEndsAndKeepsItsItems);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_ROW_RETURNING =
            TEST_FUNCTIONS.register("production_row_returning", () -> ProductionOrderRowGameTests::returningRowKeepsItsCountAndReorderAddsARow);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRODUCTION_IDLE_COSTS_NO_PLAN =
            TEST_FUNCTIONS.register("production_idle_costs_no_plan", () -> ProductionResolveGameTests::idleWorkshopCostsNoPlan);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_CODEC =
            TEST_FUNCTIONS.register("workshop_info_codec", () -> WorkshopInfoGameTests::codecRoundTripsEveryVariant);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_SLOT_AT =
            TEST_FUNCTIONS.register("workshop_info_slot_at", () -> WorkshopInfoGameTests::slotAtFollowsTheFacing);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHELF_PROJECTION_ABOVE =
            TEST_FUNCTIONS.register("shelf_projection_from_above", () -> WorkshopInfoGameTests::shelfProjectionFromAbove);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHELF_PROJECTION_FACINGS =
            TEST_FUNCTIONS.register("shelf_projection_all_facings", () -> WorkshopInfoGameTests::shelfProjectionForAllFacings);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_ROWS =
            TEST_FUNCTIONS.register("workshop_info_rows", () -> WorkshopInfoGameTests::rowsOfAnUnlinkedBlock);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_TIMING =
            TEST_FUNCTIONS.register("workshop_info_timing", () -> WorkshopInfoGameTests::timingRules);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_CACHE =
            TEST_FUNCTIONS.register("workshop_info_cache", () -> WorkshopInfoGameTests::cacheRules);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_REQUEST_GUARDS =
            TEST_FUNCTIONS.register("workshop_info_request_guards", () -> WorkshopInfoGameTests::requestGuards);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_REQUEST_HANDLER =
            TEST_FUNCTIONS.register("workshop_info_request_handler", () -> WorkshopInfoGameTests::requestHandlerGuards);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_STATE_LABELS =
            TEST_FUNCTIONS.register("workshop_info_state_labels", () -> WorkshopInfoGameTests::orderStateLabelsAndNeedsAction);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_ROW_COLOURS =
            TEST_FUNCTIONS.register("workshop_info_row_colours", () -> WorkshopInfoGameTests::rowsColourFirstOrderByNeed);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_UNMARKED =
            TEST_FUNCTIONS.register("workshop_info_unmarked", () -> WorkshopInfoGameTests::builderUnmarkedMachineAndUnlinkedBoard);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_SEAL =
            TEST_FUNCTIONS.register("workshop_info_seal", () -> WorkshopInfoGameTests::builderSeal);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_SHELF =
            TEST_FUNCTIONS.register("workshop_info_shelf", () -> WorkshopInfoGameTests::builderLinkedShelfAimedSlot);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_DESK_AND_MAT =
            TEST_FUNCTIONS.register("workshop_info_desk_and_mat", () -> WorkshopInfoGameTests::builderLinkedDeskAndMat);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_ORRERY_ROWS =
            TEST_FUNCTIONS.register("workshop_info_orrery_rows", () -> WorkshopInfoGameTests::orreryRowsShowCapacityAndResearchCap);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_WATER_CLOCK_ROWS =
            TEST_FUNCTIONS.register("workshop_info_water_clock_rows", () -> WorkshopInfoGameTests::waterClockRowsShowStates);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_ARCHIVE_ORDER =
            TEST_FUNCTIONS.register("workshop_info_archive_order", () -> WorkshopInfoGameTests::builderArchiveHalvesWithOrder);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_ARCHIVE_NO_ORDER =
            TEST_FUNCTIONS.register("workshop_info_archive_no_order", () -> WorkshopInfoGameTests::builderArchiveWithoutOrder);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_ARCHIVE_UNLINKED =
            TEST_FUNCTIONS.register("workshop_info_archive_unlinked", () -> WorkshopInfoGameTests::builderArchiveNotLinked);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_MACHINE_IDLE =
            TEST_FUNCTIONS.register("workshop_info_machine_idle", () -> WorkshopInfoGameTests::builderMachineIdle);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_MACHINE_RUNNING =
            TEST_FUNCTIONS.register("workshop_info_machine_running", () -> WorkshopInfoGameTests::builderMachineRunningBatch);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_MACHINE_UNMARKED =
            TEST_FUNCTIONS.register("workshop_info_machine_unmarked", () -> WorkshopInfoGameTests::builderMachineAfterUnmarking);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_BOARD_FIRST_ACTIVE =
            TEST_FUNCTIONS.register("workshop_info_board_first_active", () -> WorkshopInfoGameTests::builderBoardFirstActiveOrder);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_MAT_PRODUCTION_STEP =
            TEST_FUNCTIONS.register("workshop_info_mat_production_step", () -> WorkshopInfoGameTests::builderMatOnProductionStep);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_INFO_FIRST_ORDER_CACHE =
            TEST_FUNCTIONS.register("workshop_info_first_order_cache", () -> WorkshopInfoGameTests::builderFirstOrderCacheTtl);

    /** The random runs of machine batches outside productions, one test for each seed, see {@link MachineRandomGameTests}. */
    public static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> MACHINE_RANDOM = randomMachineRuns();

    private static List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> randomMachineRuns() {
        List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> runs = new ArrayList<>();
        for (int seed = 0; seed < MachineRandomGameTests.RUNS; seed++) {
            long value = seed;
            runs.add(TEST_FUNCTIONS.register("machine_random_" + String.format("%02d", seed),
                    () -> (Consumer<GameTestHelper>) helper -> MachineRandomGameTests.randomRun(helper, value)));
        }
        return runs;
    }

    /** The random runs of the production, one test for each seed, see {@link ProductionRandomGameTests}. */
    public static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> PRODUCTION_RANDOM = randomProductionRuns();

    private static List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> randomProductionRuns() {
        List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> runs = new ArrayList<>();
        for (int seed = 0; seed < ProductionRandomGameTests.RUNS; seed++) {
            long value = seed;
            runs.add(TEST_FUNCTIONS.register("production_random_" + String.format("%02d", seed),
                    () -> (Consumer<GameTestHelper>) helper -> ProductionRandomGameTests.run(helper, value)));
        }
        // The same seeds with the golems crafting: the ledger and the settled checks hold with the crafts in the counts
        for (int seed = 0; seed < ProductionRandomGameTests.CRAFT_RUNS; seed++) {
            long value = seed;
            runs.add(TEST_FUNCTIONS.register("production_random_craft_" + String.format("%02d", seed),
                    () -> (Consumer<GameTestHelper>) helper -> ProductionRandomGameTests.runCrafting(helper, value)));
        }
        for (int seed = 0; seed < ProductionRandomGameTests.HAZARD_RUNS; seed++) {
            long value = seed;
            runs.add(TEST_FUNCTIONS.register("production_random_hazard_" + String.format("%02d", seed),
                    () -> (Consumer<GameTestHelper>) helper -> ProductionRandomGameTests.runHazard(helper, value)));
        }
        return runs;
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_CONTENTS_SLOTS =
            TEST_FUNCTIONS.register("archive_contents_slots", () -> ArchiveContentsGameTests::slateHasNineSlots);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_CONTENTS_EXTRACT =
            TEST_FUNCTIONS.register("archive_contents_extract", () -> ArchiveContentsGameTests::extractTakesExactlyWhatIsThere);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_CONTENTS_COMPONENTS =
            TEST_FUNCTIONS.register("archive_contents_components", () -> ArchiveContentsGameTests::kindsKeepTheirComponents);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_CONTENTS_STACKS =
            TEST_FUNCTIONS.register("archive_contents_stacks", () -> ArchiveContentsGameTests::slotsUseStackSizesAndMergeWithinTheSlate);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_CONTENTS_OVERFULL =
            TEST_FUNCTIONS.register("archive_contents_overfull", () -> ArchiveContentsGameTests::overfullSavedContentsAreKeptExtractableAndBlockInserts);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_CONTENTS_DRAIN =
            TEST_FUNCTIONS.register("archive_contents_drain", () -> ArchiveContentsGameTests::drainsInFullStacks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_CONTENTS_TRANSACTION =
            TEST_FUNCTIONS.register("archive_contents_transaction", () -> ArchiveContentsGameTests::transactionRollsBackUnlessCommitted);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_CONTENTS_LOAD =
            TEST_FUNCTIONS.register("archive_contents_load", () -> ArchiveContentsGameTests::loadDropsOnlyTheBadEntries);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_CONTENTS_COMPARATOR =
            TEST_FUNCTIONS.register("archive_contents_comparator", () -> ArchiveContentsGameTests::comparatorReadsTheShare);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_CONTENTS_MERGE =
            TEST_FUNCTIONS.register("archive_contents_merge", () -> ArchiveContentsGameTests::vesselMergesPartialStacksAcrossSlates);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_STRUCTURE_SIZES =
            TEST_FUNCTIONS.register("archive_structure_sizes", () -> ArchiveStructureGameTests::validSizesAndTooSmall);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_STRUCTURE_HOLES =
            TEST_FUNCTIONS.register("archive_structure_holes", () -> ArchiveStructureGameTests::holesAndMixedFacingAreNotFilledRectangles);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_STRUCTURE_INDEXES =
            TEST_FUNCTIONS.register("archive_structure_indexes", () -> ArchiveStructureGameTests::indexesMustBeExactlyOne);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_STRUCTURE_TOO_LARGE =
            TEST_FUNCTIONS.register("archive_structure_too_large", () -> ArchiveStructureGameTests::tooLargeIsRefused);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_STRUCTURE_GROWTH =
            TEST_FUNCTIONS.register("archive_structure_growth", () -> ArchiveStructureGameTests::growthNeedsALargerFilledRectangleContainingTheCurrentOne);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_STRUCTURE_TOUCHING =
            TEST_FUNCTIONS.register("archive_structure_touching", () -> ArchiveStructureGameTests::touchingAndBackToBackWallsAreSeparate);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_STRUCTURE_SHRINKING =
            TEST_FUNCTIONS.register("archive_structure_shrinking", () -> ArchiveStructureGameTests::shrinkingRecomputesTheRemainingGroup);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_STRUCTURE_MISSING =
            TEST_FUNCTIONS.register("archive_structure_missing", () -> ArchiveStructureGameTests::missingCellsSuggestTheNextRectangle);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_BREAK_SLATE =
            TEST_FUNCTIONS.register("archive_breaking_slate_drops_own_contents", () -> ArchiveGameTests::breakingSlateDropsOnlyItsOwnContents);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_CREATIVE_DROPS =
            TEST_FUNCTIONS.register("archive_slate_broken_in_creative_drops_contents", () -> ArchiveGameTests::slateBrokenInCreativeStillDropsContents);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_EXPLOSION =
            TEST_FUNCTIONS.register("archive_explosion_drops_contents_once", () -> ArchiveGameTests::explosionDropsContentsOnce);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_PISTON =
            TEST_FUNCTIONS.register("archive_piston_keeps_contents", () -> ArchiveGameTests::pistonDoesNotMoveSlateWithContents);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_NO_CONTAINER =
            TEST_FUNCTIONS.register("archive_cannot_be_reached_by_items_or_golems", () -> ArchiveGameTests::archiveCannotBeReachedByItemsOrGolems);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_SLATE_SAVES =
            TEST_FUNCTIONS.register("archive_slate_saves_contents_owner_and_wall", () -> ArchiveGameTests::slateSavesContentsOwnerAndWall);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_DAMAGED_ENTRY =
            TEST_FUNCTIONS.register("archive_damaged_entry_is_dropped_alone", () -> ArchiveGameTests::damagedEntryIsDroppedAlone);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_BAD_SHAPE =
            TEST_FUNCTIONS.register("archive_inconsistent_shape_unformed", () -> ArchiveGameTests::inconsistentWallShapeDegradesToUnformed);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_SLATE_MASK =
            TEST_FUNCTIONS.register("archive_slate_syncs_used_mask", () -> ArchiveGameTests::slateSyncsUsedMaskNotItems);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_UNLOADED_RECONCILE =
            TEST_FUNCTIONS.register("archive_wall_across_unloaded_chunk_reconciles", () -> ArchiveGameTests::wallAcrossUnloadedChunkReconcilesOnLoadAndRefill);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_ACTIVE_RELOAD =
            TEST_FUNCTIONS.register("archive_index_active_clears_on_slate_load", () -> ArchiveGameTests::indexActiveClearsWhenUnloadedSlateLoads);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_BROKEN_REASON =
            TEST_FUNCTIONS.register("archive_broken_wall_hud_stylus_reason", () -> ArchiveGameTests::stylusAndHudReportBrokenWallReason);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_COMPARATOR_LIGHT =
            TEST_FUNCTIONS.register("archive_comparator_and_light", () -> ArchiveGameTests::comparatorAndLightFollowWallUsage);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_WALL_FORMS =
            TEST_FUNCTIONS.register("archive_wall_forms_with_frame_flags", () -> ArchiveGameTests::wallFormsWithFrameFlagsAndRejectsIncomplete);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_WALL_GROWS =
            TEST_FUNCTIONS.register("archive_wall_grows_and_shrinks", () -> ArchiveGameTests::wallGrowsWhenLargerRectangleCompletedAndShrinksWhenLost);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_REASONS =
            TEST_FUNCTIONS.register("archive_reasons", () -> ArchiveGameTests::twoIndexesHoleTooLargeAndMixedFacingGiveReasons);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_TOUCHING =
            TEST_FUNCTIONS.register("archive_touching_and_back_to_back", () -> ArchiveGameTests::touchingAndBackToBackWallsStaySeparate);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_FACING =
            TEST_FUNCTIONS.register("archive_placed_block_takes_over_facing", () -> ArchiveGameTests::placedBlockTakesOverWallFacing);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_UNFORMED_LINK =
            TEST_FUNCTIONS.register("archive_unformed_link_gives_reason", () -> ArchiveGameTests::unformedWallIndexGivesReasonOnStylusLinking);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_ROUND_TRIP =
            TEST_FUNCTIONS.register("archive_wall_and_claims_round_trip", () -> ArchiveGameTests::formedWallAndClaimsRoundTrip);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_VESSEL_MERGE =
            TEST_FUNCTIONS.register("archive_wall_stores_as_one_vessel", () -> ArchiveGameTests::wallStoresAcrossItsSlatesAsOneVessel);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_TWO_WALLS =
            TEST_FUNCTIONS.register("archive_two_walls_stay_separate", () -> ArchiveGameTests::twoWallsKeepTheirContentsAndVesselsSeparate);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_BREAK_UNUSED_SLATE =
            TEST_FUNCTIONS.register("archive_breaking_unused_slate_drops_only_itself", () -> ArchiveGameTests::breakingAnUnusedSlateDropsOnlyItself);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_BREAK_INDEX =
            TEST_FUNCTIONS.register("archive_breaking_index_keeps_slate_contents", () -> ArchiveGameTests::breakingTheIndexUnformsTheWallAndKeepsSlateContents);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_TALL_TOP_ROW =
            TEST_FUNCTIONS.register("archive_tall_wall_top_row_accessed", () -> ArchiveGameTests::tallWallTopRowIsAccessedFromAFrontFloorSpot);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_BLOCKED_FRONT =
            TEST_FUNCTIONS.register("archive_blocked_front_has_no_spot", () -> ArchiveGameTests::blockedFrontLeavesNoAccessSpot);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_SPREAD_SPOTS =
            TEST_FUNCTIONS.register("archive_golems_take_different_front_spots", () -> ArchiveGameTests::severalGolemsTakeDifferentFrontSpots);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARCHIVE_OCCUPIED_FRONT =
            TEST_FUNCTIONS.register("archive_occupied_front_not_access_spot", () -> ArchiveGameTests::occupiedFrontCellsAreNotAccessSpots);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MAT_FLAT_AND_WALKABLE =
            TEST_FUNCTIONS.register("work_mat_is_flat_and_walkable", () -> WorkMatGameTests::workMatIsFlatAndWalkable);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MAT_LONG_SIDE =
            TEST_FUNCTIONS.register("work_mat_long_side_follows_its_facing", () -> WorkMatGameTests::workMatLongSideFollowsItsFacing);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MAT_SEAT_HELD =
            TEST_FUNCTIONS.register("work_mat_seat_is_held_by_one_golem", () -> WorkMatGameTests::workMatSeatIsHeldByOneGolem);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORRERY_CAPACITY_TABLE =
            TEST_FUNCTIONS.register("orrery_capacity_table", () -> OrreryCapacityGameTests::capacityTableIncludesSymmetryAndCaps);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORRERY_SCAN_RANGE =
            TEST_FUNCTIONS.register("orrery_scan_range", () -> OrreryCapacityGameTests::scanIsBoundedByRangeAndLoads);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORRERY_MIRRORED_PAIRS =
            TEST_FUNCTIONS.register("orrery_mirrored_pairs", () -> OrreryCapacityGameTests::mirroredPairsNeedSameKindAndHeight);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORRERY_STRONGEST =
            TEST_FUNCTIONS.register("orrery_strongest", () -> OrreryCapacityGameTests::strongestOrreryCountsNotTheSum);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORRERY_ASSIGN_CLOCKS =
            TEST_FUNCTIONS.register("orrery_assign_clocks", () -> OrreryCapacityGameTests::assignmentsStayStableAndDeterministic);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORRERY_PLACEMENT_SUGGESTIONS =
            TEST_FUNCTIONS.register("orrery_placement_suggestions", () -> OrreryPlacementGameTests::suggestionsFollowThePattern);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORRERY_PLACEMENT_GHOSTS =
            TEST_FUNCTIONS.register("orrery_placement_ghosts", () -> OrreryPlacementGameTests::ghostListMirrorsAndSkipsObstructions);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORRERY_PLACEMENT_SELECTION =
            TEST_FUNCTIONS.register("orrery_placement_selection", () -> OrreryPlacementGameTests::selectionAndFreePlacementMath);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORRERY_PLACEMENT_PREVIEW =
            TEST_FUNCTIONS.register("orrery_placement_preview", () -> OrreryPlacementGameTests::previewUsesCapacityWithHypotheticalPlacement);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORRERY_PLACEMENT_NEAREST =
            TEST_FUNCTIONS.register("orrery_placement_nearest", () -> OrreryPlacementGameTests::nearestOrreryAndRingCounts);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORRERY_PLACEMENT_ANIMATION =
            TEST_FUNCTIONS.register("orrery_placement_animation", () -> OrreryPlacementGameTests::animationIsSmoothAndPhased);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORRERY_PLACEMENT_SERVER_ACCEPT =
            TEST_FUNCTIONS.register("orrery_placement_server_accept", () -> OrreryPlacementGameTests::serverAcceptsGhostOnFloorAndFacesOrrery);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORRERY_PLACEMENT_SERVER_NO_FLOOR =
            TEST_FUNCTIONS.register("orrery_placement_server_no_floor", () -> OrreryPlacementGameTests::serverRefusesClockWithoutFloor);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORRERY_PLACEMENT_SERVER_REFUSE =
            TEST_FUNCTIONS.register("orrery_placement_server_refuse", () -> OrreryPlacementGameTests::serverRefusesInvalidPlacements);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORRERY_PLACEMENT_SERVER_OFFHAND_CREATIVE =
            TEST_FUNCTIONS.register("orrery_placement_server_offhand_creative", () -> OrreryPlacementGameTests::serverOffhandAndCreative);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORRERY_BLOCK_ENTITY_SHAPE =
            TEST_FUNCTIONS.register("orrery_block_entity_shape", () -> ScribalOrreryGameTests::scribalOrreryHasBlockEntityAndShape);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CLOCK_RING_SHAPES =
            TEST_FUNCTIONS.register("clock_ring_shapes_standing", () -> ScribalOrreryGameTests::clockAndRingShapesAndStanding);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORRERY_SAVE_LOAD =
            TEST_FUNCTIONS.register("orrery_save_load", () -> ScribalOrreryGameTests::orrerySavesAndLoadsBlockEntity);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CLOCK_PLACED_REMOVED =
            TEST_FUNCTIONS.register("clock_placed_removed_updates", () -> ScribalOrreryGameTests::clockPlacedAndRemovedUpdatesOrreryAtOnce);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CLOCK_TRACKING =
            TEST_FUNCTIONS.register("clock_tracking_and_dark", () -> ScribalOrreryGameTests::clockTrackingAndGoingDark);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORDERS_SURVIVE_CLOCK_LOSS =
            TEST_FUNCTIONS.register("orders_survive_clock_loss", () -> ScribalOrreryGameTests::ordersContinueAfterLosingAClock);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STALE_CLOCK =
            TEST_FUNCTIONS.register("stale_clock_goes_dark", () -> ScribalOrreryGameTests::staleClockLightGoesDark);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WATER_CLOCK_STABLE_ASSIGNMENT =
            TEST_FUNCTIONS.register("water_clock_stable_assignment", () -> ScribalOrreryGameTests::stableAssignmentWhenFirstOrderEnds);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WATER_CLOCK_MORE_ORDERS =
            TEST_FUNCTIONS.register("water_clock_more_orders_than_clocks", () -> ScribalOrreryGameTests::moreOrdersThanClocks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WATER_CLOCK_PROGRESS =
            TEST_FUNCTIONS.register("water_clock_progress_rises_to_one", () -> ScribalOrreryGameTests::clockProgressRisesToOne);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WATER_CLOCK_CANCEL_UNLINK =
            TEST_FUNCTIONS.register("water_clock_cancel_and_unlink", () -> ScribalOrreryGameTests::clockGoesDarkOnCancelAndUnlink);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WATER_CLOCK_RELOAD =
            TEST_FUNCTIONS.register("water_clock_assignment_reload", () -> ScribalOrreryGameTests::clockAssignmentSurvivesReload);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOLEM_COUNT_INDEPENDENCE =
            TEST_FUNCTIONS.register("golem_count_independence", () -> ScribalOrreryGameTests::golemCountDoesNotMatter);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RECIPES_AND_LOOT =
            TEST_FUNCTIONS.register("recipes_and_loot", () -> ScribalOrreryGameTests::recipesAndLoot);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SLATE_RELIEF_RECIPES =
            TEST_FUNCTIONS.register("slate_relief_recipes", () -> ScribalOrreryGameTests::slateReliefRecipes);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DECORATIVE_SHAPES =
            TEST_FUNCTIONS.register("decorative_shapes_connections", () -> ScribalOrreryGameTests::decorativeShapesAndConnections);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BUILT_ARCHIVE_LINKS =
            TEST_FUNCTIONS.register("archive_links_and_unlinks_by_any_wall_block", () -> WorkshopBuiltPartsGameTests::archiveLinksAndUnlinksByAnyWallBlock);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BUILT_ARCHIVE_ONE_BOARD =
            TEST_FUNCTIONS.register("archive_index_links_to_one_board_only", () -> WorkshopBuiltPartsGameTests::archiveIndexLinksToOneBoardOnly);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BUILT_MAT_DESK_LINK =
            TEST_FUNCTIONS.register("mat_and_orrery_link_as_their_own_kinds", () -> WorkshopBuiltPartsGameTests::matAndOrreryLinkAsTheirOwnKinds);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BUILT_KIND_NAMES =
            TEST_FUNCTIONS.register("part_kinds_keep_their_saved_names", () -> WorkshopBuiltPartsGameTests::partKindsKeepTheirSavedNames);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BUILT_LINK_RULES =
            TEST_FUNCTIONS.register("built_parts_follow_the_link_rules", () -> WorkshopBuiltPartsGameTests::builtPartsFollowTheLinkRules);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BUILT_BROKEN_LEAVE =
            TEST_FUNCTIONS.register("broken_built_parts_leave_the_workshop", () -> WorkshopBuiltPartsGameTests::brokenBuiltPartsLeaveTheWorkshop);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BUILT_BOARD_COUNTS =
            TEST_FUNCTIONS.register("board_counts_every_built_part_kind", () -> WorkshopBuiltPartsGameTests::boardCountsEveryBuiltPartKind);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PAVING_FULL_CUBE =
            TEST_FUNCTIONS.register("courtyard_paving_is_a_full_cube", () -> CourtyardPavingGameTests::courtyardPavingIsAFullCube);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_ROLE_SUPPLY_TO_DEPOSIT =
            TEST_FUNCTIONS.register("craft_role_supply_to_deposit", () -> CraftRoleGameTests::resultsGoFromSupplyToDeposit);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_ROLE_DEPOSIT_IS_NO_SOURCE =
            TEST_FUNCTIONS.register("craft_role_deposit_is_no_source", () -> CraftRoleGameTests::depositIsNoSource);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_ROLE_STATUS =
            TEST_FUNCTIONS.register("craft_role_status", () -> CraftRoleGameTests::statusNamesTheMissingRole);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_ROLE_AUTOMATIC_PLACES =
            TEST_FUNCTIONS.register("craft_role_automatic_places", () -> CraftRoleGameTests::automaticPlacesFollowRolesAndSeals);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_ROLE_STOCK_COUNT =
            TEST_FUNCTIONS.register("craft_role_stock_count", () -> CraftRoleGameTests::stockCountLeavesTargets);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_ROLE_LEFTOVERS =
            TEST_FUNCTIONS.register("craft_role_leftovers", () -> CraftRoleGameTests::leftoversGoBackDespiteTheSeal);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_GROUP_NO_MIXING =
            TEST_FUNCTIONS.register("craft_group_no_mixing", () -> GroupKindGameTests::storageAndCraftingGolemsDoNotShare);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_GROUP_AXIOM_CHANGE =
            TEST_FUNCTIONS.register("craft_group_axiom_change", () -> GroupKindGameTests::axiomChangeLeavesTheGroup);



    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_MAT_SINGLE =
            TEST_FUNCTIONS.register("craft_mat_single", () -> SingleCraftMatGameTests::singleCraftAtTheMat);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_MAT_NONE =
            TEST_FUNCTIONS.register("craft_mat_none", () -> SingleCraftMatGameTests::singleCraftWithoutAMat);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_MAT_TWO_GOLEMS =
            TEST_FUNCTIONS.register("craft_mat_two_golems", () -> SingleCraftMatGameTests::twoGolemsShareOneMat);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_MAT_BROKEN =
            TEST_FUNCTIONS.register("craft_mat_broken", () -> SingleCraftMatGameTests::brokenMatMovesTheCraft);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_MAT_PRODUCTION =
            TEST_FUNCTIONS.register("craft_mat_production", () -> SingleCraftMatGameTests::productionAndSingleCraftShareTheMat);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_MAT_SEATED_CONTINUOUS =
            TEST_FUNCTIONS.register("craft_mat_seated_continuous", () -> SingleCraftMatGameTests::seatedWithoutBreakOverThreeCrafts);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_MAT_NOT_SEATED_WALKING =
            TEST_FUNCTIONS.register("craft_mat_not_seated_walking", () -> SingleCraftMatGameTests::notSeatedWhileWalkingToMat);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_MAT_UNREACHABLE =
            TEST_FUNCTIONS.register("craft_mat_unreachable", () -> SingleCraftMatGameTests::unreachableMatFallsBackToChest);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_MAT_STANDS_AFTER_FINISH =
            TEST_FUNCTIONS.register("craft_mat_stands_after_finish", () -> SingleCraftMatGameTests::standsUpAfterLastCraft);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_MAT_STANDS_AFTER_CANCEL =
            TEST_FUNCTIONS.register("craft_mat_stands_after_cancel", () -> SingleCraftMatGameTests::standsUpAfterCancel);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFT_PART_HINTS =
            TEST_FUNCTIONS.register("craft_part_hints", () -> WorkshopPartHintGameTests::deskAndMatSayWhatTheyDo);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOLEM_JOB_TAB_LAYOUT =
            TEST_FUNCTIONS.register("golem_job_tab_layout", () -> JobTabLayoutGameTests::headerControlsDoNotOverlap);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_STOCK_SAVE_RELOAD =
            TEST_FUNCTIONS.register("workshop_stock_save_reload", () -> WorkshopStockGameTests::stockTargetsSaveAndReload);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_STOCK_CONFLICTS =
            TEST_FUNCTIONS.register("workshop_stock_conflicts", () -> WorkshopStockGameTests::conflictDetectionDirectMultiStepAndOneWay);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_STOCK_TOTAL_CHESTS =
            TEST_FUNCTIONS.register("workshop_stock_total_chests", () -> WorkshopStockGameTests::totalCountsAcrossSeveralChestsOnce);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_STOCK_NO_FLOOR =
            TEST_FUNCTIONS.register("workshop_stock_no_floor", () -> WorkshopStockGameTests::takeableHasNoPerContainerStockFloor);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_STOCK_DESTINATION =
            TEST_FUNCTIONS.register("workshop_stock_destination", () -> WorkshopStockGameTests::destinationUsesDeliveryOrAutomaticDeposit);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_STOCK_NO_RECIPE =
            TEST_FUNCTIONS.register("workshop_stock_no_recipe", () -> WorkshopStockGameTests::targetWithoutRecipeShowsNoRecipe);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_STOCK_PAUSED_UNLOADED =
            TEST_FUNCTIONS.register("workshop_stock_paused_unloaded", () -> WorkshopStockGameTests::stockPausesWhileLinkUnloaded);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_STOCK_SIM_TWO_GOLEMS =
            TEST_FUNCTIONS.register("workshop_stock_sim_two_golems", () -> WorkshopStockSimGameTests::twoGolemsRefillOneTarget);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_STOCK_SIM_THREE_GOLEMS =
            TEST_FUNCTIONS.register("workshop_stock_sim_three_golems", () -> WorkshopStockSimGameTests::threeGolemsRefillOneTarget);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_STOCK_SIM_INGREDIENT_REFILL =
            TEST_FUNCTIONS.register("workshop_stock_sim_ingredient_refill", () -> WorkshopStockSimGameTests::keptItemUsedAsIngredientAndRefilled);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_STOCK_SIM_DOUBLE_CHEST =
            TEST_FUNCTIONS.register("workshop_stock_sim_double_chest", () -> WorkshopStockSimGameTests::realDoubleChestCountsOnce);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_STOCK_SIM_UNLOADED_RESUME =
            TEST_FUNCTIONS.register("workshop_stock_sim_unloaded_resume", () -> WorkshopStockSimGameTests::unloadedChestPausesThenResumes);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_STOCK_SIM_ORDERS_FIRST_ON =
            TEST_FUNCTIONS.register("workshop_stock_sim_orders_first_on", () -> WorkshopStockSimGameTests::ordersBeforeStockOn);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_STOCK_SIM_ORDERS_FIRST_OFF =
            TEST_FUNCTIONS.register("workshop_stock_sim_orders_first_off", () -> WorkshopStockSimGameTests::ordersBeforeStockOff);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_STOCK_SIM_DEST_FULL =
            TEST_FUNCTIONS.register("workshop_stock_sim_dest_full", () -> WorkshopStockSimGameTests::destinationFullWaitsThenResumes);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_STOCK_SIM_BAD_DELIVERY =
            TEST_FUNCTIONS.register("workshop_stock_sim_bad_delivery", () -> WorkshopStockSimGameTests::unlinkedDeliveryPlaceStopsAndShowsStatus);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_STOCK_SIM_TABLET_REMOVED =
            TEST_FUNCTIONS.register("workshop_stock_sim_tablet_removed", () -> WorkshopStockSimGameTests::tabletRemovedThenRestored);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_STOCK_SIM_PERMS_LIMITS =
            TEST_FUNCTIONS.register("workshop_stock_sim_perms_limits", () -> WorkshopStockSimGameTests::permissionsLimitsAndUnmakeableAlsoPortable);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_STOCK_SIM_CONFLICT_CONSERVED =
            TEST_FUNCTIONS.register("workshop_stock_sim_conflict_conserved", () -> WorkshopStockSimGameTests::conflictingTargetsWarnConserveAndOrdersFinish);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORKSHOP_STOCK_SIM_LOWER_MID_CRAFT =
            TEST_FUNCTIONS.register("workshop_stock_sim_lower_mid_craft", () -> WorkshopStockSimGameTests::lowerOrRemoveTargetMidCraft);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_POOL_CRAFTS_OTHER_TABLET =
            TEST_FUNCTIONS.register("shared_pool_crafts_other_tablet", () -> WorkshopSharedPoolGameTests::golemACraftsGolemBTablet);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_POOL_MACHINE_RECIPE =
            TEST_FUNCTIONS.register("shared_pool_machine_recipe", () -> WorkshopSharedPoolGameTests::golemACraftsGolemBMachineRecipe);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_POOL_INTERMEDIATE_STEP =
            TEST_FUNCTIONS.register("shared_pool_intermediate_step", () -> WorkshopSharedPoolGameTests::golemBTabletAsIntermediateStep);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_POOL_REMOVAL_EVENTS =
            TEST_FUNCTIONS.register("shared_pool_removal_events", () -> WorkshopSharedPoolGameTests::removalEventsUpdatePoolAndResume);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_POOL_MID_CRAFT_CONSERVED =
            TEST_FUNCTIONS.register("shared_pool_mid_craft_conserved", () -> WorkshopSharedPoolGameTests::removalMidCraftNoItemLoss);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_POOL_UNLOADED_MEMBER =
            TEST_FUNCTIONS.register("shared_pool_unloaded_member", () -> WorkshopSharedPoolGameTests::unloadedMemberExcludedUntilLoad);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_POOL_PRIORITY_AND_DEDUP =
            TEST_FUNCTIONS.register("shared_pool_priority_and_dedup", () -> WorkshopSharedPoolGameTests::priorityShelfBeforeGolemAndStableOrder);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_POOL_STOCK_CONFLICT =
            TEST_FUNCTIONS.register("shared_pool_stock_conflict", () -> WorkshopSharedPoolGameTests::stockConflictUpdatesWithPool);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_POOL_BOARDLESS_UNAFFECTED =
            TEST_FUNCTIONS.register("shared_pool_boardless_unaffected", () -> WorkshopSharedPoolGameTests::boardlessGolemUnaffected);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_POOL_LIST_PREVIEW_AGREE =
            TEST_FUNCTIONS.register("shared_pool_list_preview_agree", () -> WorkshopSharedPoolGameTests::boardPreviewAndCraftingAgree);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED_POOL_TWO_BOARDS_ISOLATED =
            TEST_FUNCTIONS.register("shared_pool_two_boards_isolated", () -> WorkshopSharedPoolGameTests::twoBoardsIsolated);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MOVE_TABLETS_ALL_FIT =
            TEST_FUNCTIONS.register("move_tablets_all_fit", () -> WorkshopMoveTabletsGameTests::allFit);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MOVE_TABLETS_PARTLY_FIT =
            TEST_FUNCTIONS.register("move_tablets_partly_fit", () -> WorkshopMoveTabletsGameTests::partlyFit);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MOVE_TABLETS_SEVERAL_SHELVES =
            TEST_FUNCTIONS.register("move_tablets_several_shelves", () -> WorkshopMoveTabletsGameTests::severalShelves);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MOVE_TABLETS_DUPLICATES_SKIPPED =
            TEST_FUNCTIONS.register("move_tablets_duplicates_skipped", () -> WorkshopMoveTabletsGameTests::duplicatesSkipped);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MOVE_TABLETS_NO_SHELF =
            TEST_FUNCTIONS.register("move_tablets_no_shelf", () -> WorkshopMoveTabletsGameTests::noShelf);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MOVE_TABLETS_NO_TABLETS =
            TEST_FUNCTIONS.register("move_tablets_no_tablets", () -> WorkshopMoveTabletsGameTests::noTablets);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MOVE_TABLETS_UNLOADED_SKIPPED =
            TEST_FUNCTIONS.register("move_tablets_unloaded_skipped", () -> WorkshopMoveTabletsGameTests::unloadedSkipped);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MOVE_TABLETS_ALL_SHELVES_UNLOADED =
            TEST_FUNCTIONS.register("move_tablets_all_shelves_unloaded", () -> WorkshopMoveTabletsGameTests::allShelvesUnloadedNotFull);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHECKLIST_LONE_OPEN_AND_DONE =
            TEST_FUNCTIONS.register("checklist_lone_open_and_done", () -> CraftingChecklistGameTests::loneEachItemOpenAndDone);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHECKLIST_WRONG_WORKSTATION =
            TEST_FUNCTIONS.register("checklist_wrong_workstation", () -> CraftingChecklistGameTests::wrongWorkstationKinds);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHECKLIST_BOARD_POOL_VARIANTS =
            TEST_FUNCTIONS.register("checklist_board_pool_variants", () -> CraftingChecklistGameTests::boardRecipePoolVariants);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHECKLIST_UNLOADED =
            TEST_FUNCTIONS.register("checklist_unloaded", () -> CraftingChecklistGameTests::unloadedNotClaimedMissing);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHECKLIST_MISSING_AMOUNTS =
            TEST_FUNCTIONS.register("checklist_missing_amounts", () -> CraftingChecklistGameTests::missingAmountsExact);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHECKLIST_SYNC_ROUND_TRIP =
            TEST_FUNCTIONS.register("checklist_sync_round_trip", () -> CraftingChecklistGameTests::syncRoundTrip);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHECKLIST_LAYOUT_AND_LANG =
            TEST_FUNCTIONS.register("checklist_layout_and_lang", () -> CraftingChecklistGameTests::layoutAndLangChecks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MOVE_TABLETS_NON_OWNER_REFUSED =
            TEST_FUNCTIONS.register("move_tablets_non_owner_refused", () -> WorkshopMoveTabletsGameTests::nonOwnerRefused);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MOVE_TABLETS_PORTABLE_BOARD =
            TEST_FUNCTIONS.register("move_tablets_portable_board", () -> WorkshopMoveTabletsGameTests::portableBoard);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MOVE_TABLETS_ITEM_DATA_KEPT =
            TEST_FUNCTIONS.register("move_tablets_item_data_kept", () -> WorkshopMoveTabletsGameTests::itemDataKept);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MOVE_TABLETS_MID_CRAFT =
            TEST_FUNCTIONS.register("move_tablets_mid_craft", () -> WorkshopMoveTabletsGameTests::midCraftMove);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MOVE_TABLETS_ORDER_AND_STOCK =
            TEST_FUNCTIONS.register("move_tablets_order_and_stock", () -> WorkshopMoveTabletsGameTests::waitingOrderAndStockContinue);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_JOIN_DISCARDS_AND_KEEPS_ITEMS =
            TEST_FUNCTIONS.register("board_join_discards_and_keeps_items", () -> BoardStorageGameTests::joinDiscardsLinksAndKeepsItems);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_LEAVE_NO_CHESTS_KEEPS_CARRIED =
            TEST_FUNCTIONS.register("board_leave_no_chests_keeps_carried", () -> BoardStorageGameTests::leaveHasNoChestsAndKeepsCarried);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_AND_GOLEM_EDIT_LINKS =
            TEST_FUNCTIONS.register("board_and_golem_edit_links", () -> BoardStorageGameTests::boardAndGolemEditWorkshopLinks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_BREAK_AND_RESTORE_LINKS =
            TEST_FUNCTIONS.register("board_break_and_restore_links", () -> BoardStorageGameTests::boardBreakAndRestoreLinks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_PICKUP_AND_REPLACE_GOLEM =
            TEST_FUNCTIONS.register("board_pickup_and_replace_golem", () -> BoardStorageGameTests::pickupAndReplaceBoardGolem);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_SIMULATED_DROP_REFUSED =
            TEST_FUNCTIONS.register("board_simulated_drop_refused", () -> BoardStorageGameTests::simulatedDropRefusedWhileBoardExists);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_RESTORE_DIM_AND_CONFLICT =
            TEST_FUNCTIONS.register("board_restore_dim_and_conflict", () -> BoardStorageGameTests::restoreOtherDimensionAndConflictSkipped);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_STORAGE_GOLEM_REGRESSION =
            TEST_FUNCTIONS.register("board_storage_golem_regression", () -> BoardStorageGameTests::storageGolemsUnchangedAndCannotJoinBoard);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_MEMBER_CAP_ENFORCED =
            TEST_FUNCTIONS.register("board_member_cap_enforced", () -> BoardStorageGameTests::memberCapEnforced);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_REAL_PATH_ORDER =
            TEST_FUNCTIONS.register("board_real_path_order", () -> BoardStorageGameTests::realPathOrderWithoutConnectForTest);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_PARALLEL_TWO_MATS =
            TEST_FUNCTIONS.register("board_parallel_two_mats", () -> BoardStorageGameTests::parallelCraftingOnTwoMats);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOARD_REFUSE_PLACE_NOTHING_RESTORABLE =
            TEST_FUNCTIONS.register("board_refuse_place_nothing_restorable", () -> BoardStorageGameTests::refusePlaceWhenNothingRestorable);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_COUNTS_DOWN_TO_ZERO =
            TEST_FUNCTIONS.register("self_craft_counts_down_to_zero", () -> SelfCraftingGameTests::countsDownToZero);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_UNLIMITED =
            TEST_FUNCTIONS.register("self_craft_unlimited", () -> SelfCraftingGameTests::unlimitedCraftsUntilEmpty);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_WAITS_INGREDIENTS =
            TEST_FUNCTIONS.register("self_craft_waits_ingredients", () -> SelfCraftingGameTests::waitsAndResumesOnIngredients);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_REQUIRES_MAT =
            TEST_FUNCTIONS.register("self_craft_requires_mat", () -> SelfCraftingGameTests::requiresWorkMatWithoutBoard);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_MAT_BUSY =
            TEST_FUNCTIONS.register("self_craft_mat_busy", () -> SelfCraftingGameTests::waitsWhenMatBusy);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_CHEST_FULL =
            TEST_FUNCTIONS.register("self_craft_chest_full", () -> SelfCraftingGameTests::waitsWhenChestFull);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_MACHINE_NO_FUEL =
            TEST_FUNCTIONS.register("self_craft_machine_no_fuel", () -> SelfCraftingGameTests::machineWaitsForFuelThenCompletes);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_CLEARING_RULES =
            TEST_FUNCTIONS.register("self_craft_clearing_rules", () -> SelfCraftingGameTests::clearingRules);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_SAVE_PICKUP =
            TEST_FUNCTIONS.register("self_craft_save_pickup", () -> SelfCraftingGameTests::saveReloadAndPickupPreserveState);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_SERVER_VALIDATION =
            TEST_FUNCTIONS.register("self_craft_server_validation", () -> SelfCraftingGameTests::serverValidationRejectsBadTargets);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_BEFORE_SEAL_STOCK =
            TEST_FUNCTIONS.register("self_craft_before_seal_stock", () -> SelfCraftingGameTests::selfAmountRunsBeforeSealStock);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_OUTPUT_STEPS =
            TEST_FUNCTIONS.register("self_craft_output_steps", () -> SelfCraftingGameTests::outputStepsAndBounds);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_FURNACE_HAPPY_PATH =
            TEST_FUNCTIONS.register("self_craft_furnace_happy_path", () -> SelfCraftingGameTests::machineFurnaceHappyPath);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_DEATH_DROPS =
            TEST_FUNCTIONS.register("self_craft_death_drops", () -> SelfCraftingGameTests::deathMidRunDropsItems);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_TWO_LONE_FURNACE =
            TEST_FUNCTIONS.register("self_craft_two_lone_furnace", () -> SelfCraftingGameTests::twoLoneGolemsDoNotShareActiveFurnace);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_WORKSHOP_FURNACE =
            TEST_FUNCTIONS.register("self_craft_workshop_furnace", () -> SelfCraftingGameTests::loneGolemRespectsWorkshopFurnace);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_EMPTIED_FURNACE =
            TEST_FUNCTIONS.register("self_craft_emptied_furnace", () -> SelfCraftingGameTests::emptiedFurnaceClearsOwnBatch);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_STYLUS_LINKS =
            TEST_FUNCTIONS.register("self_craft_stylus_links", () -> SelfCraftingGameTests::stylusLinksReplacesUnlinks);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_IDLE_ZERO =
            TEST_FUNCTIONS.register("self_craft_idle_zero", () -> SelfCraftingGameTests::idleZeroWithWorkstation);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_RELEASE_UNLINK =
            TEST_FUNCTIONS.register("self_craft_release_unlink", () -> SelfCraftingGameTests::loneGolemWaitingNamesMachineAndReleasesOnUnlink);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_RELEASE_RELINK =
            TEST_FUNCTIONS.register("self_craft_release_relink", () -> SelfCraftingGameTests::loneGolemBatchReleasesOnRelink);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_RELEASE_AMOUNT_ZERO =
            TEST_FUNCTIONS.register("self_craft_release_amount_zero", () -> SelfCraftingGameTests::loneGolemBatchReleasesWhenPlayerSetsAmountZero);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_COUNTDOWN_KEEPS_BATCH =
            TEST_FUNCTIONS.register("self_craft_countdown_keeps_batch", () -> SelfCraftingGameTests::loneGolemCountdownToZeroDoesNotReleaseBatch);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_PICKUP_NO_BLOCK =
            TEST_FUNCTIONS.register("self_craft_pickup_no_block", () -> SelfCraftingGameTests::pickedUpLoneGolemDoesNotBlockMachine);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_KILLED_RELEASE =
            TEST_FUNCTIONS.register("self_craft_killed_release", () -> SelfCraftingGameTests::killedLoneGolemReleasesMachine);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_TIME_LIMIT =
            TEST_FUNCTIONS.register("self_craft_time_limit", () -> SelfCraftingGameTests::loneGolemTimeLimitReturnsIngredientsAndBacksOff);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SELF_CRAFT_RELEASED_NOT_COUNTED =
            TEST_FUNCTIONS.register("self_craft_released_not_counted", () -> SelfCraftingGameTests::releasedBatchResultNotCountedAfterRelink);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONFIG_MAPPINGS_MATCH_SPECS =
            TEST_FUNCTIONS.register("config_mappings_match_specs", () -> ConfigGameTests::mappingsMatchSpecs);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONFIG_MIGRATION_PRESERVES_NON_DEFAULTS =
            TEST_FUNCTIONS.register("config_migration_preserves_non_defaults", () -> ConfigGameTests::migrationPreservesNonDefaults);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONFIG_MIGRATION_NEW_VALUE_WINS =
            TEST_FUNCTIONS.register("config_migration_new_value_wins", () -> ConfigGameTests::migrationNewValueWins);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONFIG_MIGRATION_INVALID_VALUES_FALL_BACK_TO_DEFAULT =
            TEST_FUNCTIONS.register("config_migration_invalid_values_fall_back_to_default", () -> ConfigGameTests::migrationInvalidValuesFallBackToDefault);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONFIG_MIGRATION_MISSING_AND_UNREADABLE_FILES =
            TEST_FUNCTIONS.register("config_migration_missing_and_unreadable_files", () -> ConfigGameTests::migrationMissingAndUnreadableFiles);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONFIG_MIGRATION_IDEMPOTENT_AND_KEEPS_UNRELATED =
            TEST_FUNCTIONS.register("config_migration_idempotent_and_keeps_unrelated", () -> ConfigGameTests::migrationIdempotentAndKeepsUnrelated);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONFIG_TRANSLATIONS_EXIST =
            TEST_FUNCTIONS.register("config_translations_exist", () -> ConfigGameTests::translationsExist);

    public static void onRegisterGameTests(RegisterGameTestsEvent event) {
        registerGolemTests(event);
        registerGlazedLampNightTests(event);
        registerGlazedLampDayTests(event);
        registerTestEnvironmentTests(event);
        registerProgressionTests(event);
        registerChainTests(event);
        registerReadingsTests(event);
        registerSherdTests(event);
        registerSightTests(event);
        registerSeshtaTests(event);
        registerDeskTests(event);
        registerProductionTests(event);
        registerArchiveTests(event);
        registerMatTests(event);
        registerSelfCraftingTests(event);
        registerConfigTests(event);
        assertEveryTestFunctionIsRegistered();
    }

    private static void registerConfigTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(PrincipiaMagica.loc("config"));
        var structure = PrincipiaMagica.loc("golem_test");

        registerTest(event, CONFIG_MAPPINGS_MATCH_SPECS, environment, structure, 20, 0);
        registerTest(event, CONFIG_MIGRATION_PRESERVES_NON_DEFAULTS, environment, structure, 20, 0);
        registerTest(event, CONFIG_MIGRATION_NEW_VALUE_WINS, environment, structure, 20, 0);
        registerTest(event, CONFIG_MIGRATION_INVALID_VALUES_FALL_BACK_TO_DEFAULT, environment, structure, 20, 0);
        registerTest(event, CONFIG_MIGRATION_MISSING_AND_UNREADABLE_FILES, environment, structure, 20, 0);
        registerTest(event, CONFIG_MIGRATION_IDEMPOTENT_AND_KEEPS_UNRELATED, environment, structure, 20, 0);
        registerTest(event, CONFIG_TRANSLATIONS_EXIST, environment, structure, 20, 0);
    }

    private static void registerArchiveTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(PrincipiaMagica.loc("archive"));
        var structure = PrincipiaMagica.loc("golem_test");

        registerTest(event, ARCHIVE_CONTENTS_SLOTS, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_CONTENTS_EXTRACT, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_CONTENTS_COMPONENTS, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_CONTENTS_STACKS, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_CONTENTS_OVERFULL, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_CONTENTS_DRAIN, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_CONTENTS_TRANSACTION, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_CONTENTS_LOAD, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_CONTENTS_COMPARATOR, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_CONTENTS_MERGE, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_STRUCTURE_SIZES, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_STRUCTURE_HOLES, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_STRUCTURE_INDEXES, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_STRUCTURE_TOO_LARGE, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_STRUCTURE_GROWTH, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_STRUCTURE_TOUCHING, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_STRUCTURE_SHRINKING, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_STRUCTURE_MISSING, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_BREAK_SLATE, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_CREATIVE_DROPS, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_EXPLOSION, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_PISTON, environment, structure, 60, 0);
        registerTest(event, ARCHIVE_NO_CONTAINER, environment, structure, 100, 0);
        registerTest(event, ARCHIVE_SLATE_SAVES, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_DAMAGED_ENTRY, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_BAD_SHAPE, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_SLATE_MASK, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_UNLOADED_RECONCILE, environment, structure, 400, 0);
        registerTest(event, ARCHIVE_ACTIVE_RELOAD, environment, structure, 400, 0);
        registerTest(event, ARCHIVE_BROKEN_REASON, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_COMPARATOR_LIGHT, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_WALL_FORMS, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_WALL_GROWS, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_REASONS, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_TOUCHING, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_FACING, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_UNFORMED_LINK, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_ROUND_TRIP, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_VESSEL_MERGE, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_TWO_WALLS, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_BREAK_UNUSED_SLATE, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_BREAK_INDEX, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_TALL_TOP_ROW, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_BLOCKED_FRONT, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_SPREAD_SPOTS, environment, structure, 40, 0);
        registerTest(event, ARCHIVE_OCCUPIED_FRONT, environment, structure, 40, 0);
    }

    private static void registerMatTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(PrincipiaMagica.loc("mat"));
        var structure = PrincipiaMagica.loc("golem_test");
        registerTest(event, MAT_FLAT_AND_WALKABLE, environment, structure, 40, 0);
        registerTest(event, MAT_LONG_SIDE, environment, structure, 40, 0);
        registerTest(event, MAT_SEAT_HELD, environment, structure, 40, 0);
        var claySlateEnvironment = event.registerEnvironment(PrincipiaMagica.loc("clay_slate_library"));
        registerTest(event, ORRERY_CAPACITY_TABLE, claySlateEnvironment, structure, 40, 0);
        registerTest(event, ORRERY_SCAN_RANGE, claySlateEnvironment, structure, 40, 0);
        registerTest(event, ORRERY_MIRRORED_PAIRS, claySlateEnvironment, structure, 40, 0);
        registerTest(event, ORRERY_STRONGEST, claySlateEnvironment, structure, 40, 0);
        registerTest(event, ORRERY_ASSIGN_CLOCKS, claySlateEnvironment, structure, 40, 0);
        var orreryPlacementEnvironment = event.registerEnvironment(PrincipiaMagica.loc("orrery_placement"));
        registerTest(event, ORRERY_PLACEMENT_SUGGESTIONS, orreryPlacementEnvironment, structure, 40, 0);
        registerTest(event, ORRERY_PLACEMENT_GHOSTS, orreryPlacementEnvironment, structure, 40, 0);
        registerTest(event, ORRERY_PLACEMENT_SELECTION, orreryPlacementEnvironment, structure, 40, 0);
        registerTest(event, ORRERY_PLACEMENT_PREVIEW, orreryPlacementEnvironment, structure, 40, 0);
        registerTest(event, ORRERY_PLACEMENT_NEAREST, orreryPlacementEnvironment, structure, 40, 0);
        registerTest(event, ORRERY_PLACEMENT_ANIMATION, orreryPlacementEnvironment, structure, 40, 0);
        registerTest(event, ORRERY_PLACEMENT_SERVER_ACCEPT, orreryPlacementEnvironment, structure, 60, 0);
        registerTest(event, ORRERY_PLACEMENT_SERVER_NO_FLOOR, orreryPlacementEnvironment, structure, 60, 0);
        registerTest(event, ORRERY_PLACEMENT_SERVER_REFUSE, orreryPlacementEnvironment, structure, 60, 0);
        registerTest(event, ORRERY_PLACEMENT_SERVER_OFFHAND_CREATIVE, orreryPlacementEnvironment, structure, 60, 0);
        registerTest(event, ORRERY_BLOCK_ENTITY_SHAPE, claySlateEnvironment, structure, 60, 0);
        registerTest(event, ORRERY_SAVE_LOAD, claySlateEnvironment, structure, 60, 0);
        registerTest(event, CLOCK_RING_SHAPES, claySlateEnvironment, structure, 120, 0);
        registerTest(event, CLOCK_PLACED_REMOVED, claySlateEnvironment, structure, 120, 0);
        registerTest(event, CLOCK_TRACKING, claySlateEnvironment, structure, 160, 0);
        registerTest(event, ORDERS_SURVIVE_CLOCK_LOSS, claySlateEnvironment, structure, 120, 0);
        registerTest(event, STALE_CLOCK, claySlateEnvironment, structure, 120, 0);
        registerTest(event, WATER_CLOCK_STABLE_ASSIGNMENT, claySlateEnvironment, structure, 200, 0);
        registerTest(event, WATER_CLOCK_MORE_ORDERS, claySlateEnvironment, structure, 200, 0);
        registerTest(event, WATER_CLOCK_PROGRESS, claySlateEnvironment, structure, 200, 0);
        registerTest(event, WATER_CLOCK_CANCEL_UNLINK, claySlateEnvironment, structure, 200, 0);
        registerTest(event, WATER_CLOCK_RELOAD, claySlateEnvironment, structure, 200, 0);
        registerTest(event, GOLEM_COUNT_INDEPENDENCE, claySlateEnvironment, structure, 120, 0);
        registerTest(event, RECIPES_AND_LOOT, claySlateEnvironment, structure, 120, 0);
        registerTest(event, SLATE_RELIEF_RECIPES, claySlateEnvironment, structure, 40, 0);
        registerTest(event, DECORATIVE_SHAPES, claySlateEnvironment, structure, 160, 0);
        var pavingEnvironment = event.registerEnvironment(PrincipiaMagica.loc("courtyard_paving"));
        registerTest(event, PAVING_FULL_CUBE, pavingEnvironment, structure, 40, 0);
        var builtPartsEnvironment = event.registerEnvironment(PrincipiaMagica.loc("built_parts"));
        registerTest(event, BUILT_ARCHIVE_LINKS, builtPartsEnvironment, structure, 60, 0);
        registerTest(event, BUILT_ARCHIVE_ONE_BOARD, builtPartsEnvironment, structure, 60, 0);
        registerTest(event, BUILT_MAT_DESK_LINK, builtPartsEnvironment, structure, 60, 0);
        registerTest(event, BUILT_KIND_NAMES, builtPartsEnvironment, structure, 40, 0);
        registerTest(event, BUILT_LINK_RULES, builtPartsEnvironment, structure, 60, 0);
        registerTest(event, BUILT_BROKEN_LEAVE, builtPartsEnvironment, structure, 60, 0);
        registerTest(event, BUILT_BOARD_COUNTS, builtPartsEnvironment, structure, 40, 0);
    }

    private static void registerSelfCraftingTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(PrincipiaMagica.loc("self_crafting"));
        var structure = PrincipiaMagica.loc("golem_test");
        registerTest(event, SELF_CRAFT_COUNTS_DOWN_TO_ZERO, environment, structure, 700, 0);
        registerTest(event, SELF_CRAFT_UNLIMITED, environment, structure, 700, 0);
        registerTest(event, SELF_CRAFT_WAITS_INGREDIENTS, environment, structure, 700, 0);
        registerTest(event, SELF_CRAFT_REQUIRES_MAT, environment, structure, 200, 0);
        registerTest(event, SELF_CRAFT_MAT_BUSY, environment, structure, 200, 0);
        registerTest(event, SELF_CRAFT_CHEST_FULL, environment, structure, 700, 0);
        registerTest(event, SELF_CRAFT_MACHINE_NO_FUEL, environment, structure, 800, 0);
        registerTest(event, SELF_CRAFT_CLEARING_RULES, environment, structure, 60, 0);
        registerTest(event, SELF_CRAFT_SAVE_PICKUP, environment, structure, 60, 0);
        registerTest(event, SELF_CRAFT_SERVER_VALIDATION, environment, structure, 60, 0);
        registerTest(event, SELF_CRAFT_BEFORE_SEAL_STOCK, environment, structure, 700, 0);
        registerTest(event, SELF_CRAFT_OUTPUT_STEPS, environment, structure, 40, 0);
        registerTest(event, SELF_CRAFT_FURNACE_HAPPY_PATH, environment, structure, 650, 0);
        registerTest(event, SELF_CRAFT_DEATH_DROPS, environment, structure, 60, 0);
        registerTest(event, SELF_CRAFT_TWO_LONE_FURNACE, environment, structure, 40, 0);
        registerTest(event, SELF_CRAFT_WORKSHOP_FURNACE, environment, structure, 60, 0);
        registerTest(event, SELF_CRAFT_EMPTIED_FURNACE, environment, structure, 60, 0);
        registerTest(event, SELF_CRAFT_STYLUS_LINKS, environment, structure, 40, 0);
        registerTest(event, SELF_CRAFT_IDLE_ZERO, environment, structure, 120, 0);
        registerTest(event, SELF_CRAFT_RELEASE_UNLINK, environment, structure, 400, 0);
        registerTest(event, SELF_CRAFT_RELEASE_RELINK, environment, structure, 400, 0);
        registerTest(event, SELF_CRAFT_RELEASE_AMOUNT_ZERO, environment, structure, 500, 0);
        registerTest(event, SELF_CRAFT_COUNTDOWN_KEEPS_BATCH, environment, structure, 500, 0);
        registerTest(event, SELF_CRAFT_PICKUP_NO_BLOCK, environment, structure, 400, 0);
        registerTest(event, SELF_CRAFT_KILLED_RELEASE, environment, structure, 400, 0);
        registerTest(event, SELF_CRAFT_TIME_LIMIT, environment, structure, 800, 0);
        registerTest(event, SELF_CRAFT_RELEASED_NOT_COUNTED, environment, structure, 1200, 0);
    }

    private static void registerProductionTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(PrincipiaMagica.loc("production"));
        var structure = PrincipiaMagica.loc("golem_test");

        registerTest(event, PRODUCTION_STICKS_AND_TORCHES_FROM_LOGS_AND_COAL, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_STICKS_FROM_LOGS, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_TORCH_NEEDS_THREE_LEVELS, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_CHEST_FROM_LOGS, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_IRON_CIRCLE_BOTH_DIRECTIONS, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_FIRST_RECIPE_IMPOSSIBLE_IS_SKIPPED, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_LEAST_MISSING_RECIPE_IS_REPORTED, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_TAG_PLANKS_FROM_LOGS_WITH_MIXED_STOCK, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_SHARED_INTERMEDIATE_IS_ONE_STEP, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_ROUNDING_LEAVES_SURPLUS, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_BUCKETS_NEED_REFILL_RECIPE, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_REMAINDERS_COUNT_AFTER_THEIR_STEP, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_REMAINDERS_REUSED_BY_LATER_STEP, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_SMELTING_IS_A_STEP, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_NOTHING_IN_STOCK_IS_MISSING, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_NO_RECIPE_IS_MISSING, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_HUGE_AMOUNT_IS_TOO_LARGE, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_WORK_BOUND_IS_TOO_LARGE, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_HUNDRED_RECIPES_WITHIN_WORK_BOUND, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_IS_DETERMINISTIC, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_CODEC_ROUND_TRIP, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_DAMAGED_PLANS_ARE_REFUSED, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_SUMMARY_MATCHES_PLAN, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_MANY_CRAFTING_CHECK_CELLS, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_RANDOM_PLANS_HOLD_THEIR_RULES, environment, structure, 200, 0);
        registerTest(event, PRODUCTION_CRAFTING_MATCHES_CRAFT_PLANNER, environment, structure, 200, 0);
        registerTest(event, PRODUCTION_REMAINDERS_FOLLOW_THE_PICK, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_MISSING_NAMES_THE_LOWEST_ITEMS, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_WORKSHOP_TWO_STEPS_FROM_LOGS_TO_CHEST, environment, structure, 200, 0);
        registerTest(event, PRODUCTION_WORK_UNITS_OF_TYPICAL_PLANS, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_WORKSHOP_TAG_CELL_TAKES_ANY_PLANKS, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_WORKSHOP_MACHINE_NEEDS_MARKED_FURNACE, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_WORKSHOP_UNLOADED_SHELF_IS_NOT_READ, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_RECORD_CODEC_ROUND_TRIPS, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_RECORD_DAMAGED_IS_DROPPED, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_RECORD_COLLECT_STOPS_AT_PLAN, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_PROGRESS_CODEC_ROUND_TRIPS, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_PROGRESS_KEEPS_ITS_RULES, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_CRAFT_CLAIM_AT_A_MAT, environment, structure, 520, 0);
        registerTest(event, PRODUCTION_CRAFT_PLANKS_INTO_ARCHIVE, environment, structure, 1800, 0);
        registerTest(event, PRODUCTION_CRAFT_TARGET_TO_CHEST, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_CRAFT_SEATED_AT_MAT, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_CRAFT_UNREACHABLE_MAT, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_CRAFT_FLOATING_MAT, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_CRAFT_POUCH_FULL, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_CRAFT_CANCEL_MID_BATCH, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_CRAFT_BROKEN_MAT_MID_BATCH, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_CRAFT_TWO_GOLEMS_BATCH, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_CRAFT_TARGET_TO_SEALED, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_CRAFT_GOLEM_KILLED, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_CRAFT_CANCEL, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_CRAFT_SAVE_LOAD, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_CRAFT_RECIPE_GONE, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_CRAFT_WAITS_IN_ARCHIVE, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_CRAFT_TWO_MATS, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_CRAFT_MAT_TAKEN_AWAY, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_CRAFT_FULL_PLACE_AND_ARCHIVE, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_UNION_OTHER_TABLET, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_UNION_ONE_STEP, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_UNION_TABLET_GONE, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_UNION_LARGE_STEP, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_MACHINE_PICKAXE, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_FINAL_SMELTING, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_TWO_FURNACES, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_SMOKER, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_BLAST_FURNACE, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_MARKED_LATER, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_BROKEN, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_RESULT_TAKEN, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_ALL_RESULTS_TAKEN, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_CANCEL, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_SAVED_ASLEEP, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_WAITS_FOR_FUEL, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_TIME_LIMIT_IGNORED, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_FOREIGN_OUTPUT, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_RANDOM_0, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_RANDOM_1, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_RANDOM_2, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_RANDOM_3, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_RANDOM_4, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_RANDOM_5, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_RANDOM_6, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_RANDOM_7, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_RANDOM_8, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_RANDOM_9, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_JOB_TAKEN, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_MACHINE_UNLOADED_ARCHIVE, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_STALL_WALLED_IN, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_STALL_STAY, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_STALL_FINISHED_MACHINE, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_STALL_MAT_WALLED, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_STALL_MAT_ONE, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_STALL_UNLOADED, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_STALL_PIT, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_STALL_ARCHIVE_NO_SPOT, environment, structure, 60, 0);
        registerTest(event, PRODUCTION_MACHINE_INNER_STEP_UNMARKED, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_TICK_COST, event.registerEnvironment(PrincipiaMagica.loc("production_tick_cost")), structure, 400, 0);
        registerTest(event, PRODUCTION_RECIPE_SHARED_PLANKS, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_RECIPE_CAKE_BUCKETS, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_RECIPE_STOCK_INTERMEDIATE, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_RECIPE_PLANKS_PARTLY_STOCK, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_RECIPE_TWO_INDEPENDENT_STEPS, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_RECIPE_ORDER_TO_PLAYER, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_RECIPE_SLEEP_WHILE_DELIVERING, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_FETCH_NOT_RESERVED, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_FETCH_WITHIN_PLAN, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_DIRECT_MAT, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_DIRECT_MACHINE, environment, structure, 3600, 0);
        registerTest(event, PRODUCTION_CHAINING, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_PLAYER_TAKES_MIDWAY, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_MIXED_KIND, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_SAVE_LOAD_MID_FETCH, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_MULTI_VESSEL_FRAGMENTATION, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_SINGLE_GOLEM_TWO_ORDERS, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_REVIEW_PROVENANCE, environment, structure, 5400, 0);
        registerTest(event, PRODUCTION_REVIEW_PARTIAL_RETURN, environment, structure, 3800, 0);
        registerTest(event, PRODUCTION_REVIEW_SUPPLY_ONLY, environment, structure, 2900, 0);
        registerTest(event, PRODUCTION_REVIEW_WAITING, environment, structure, 1300, 0);
        registerTest(event, PRODUCTION_REVIEW_PARTIAL_STACK, environment, structure, 2100, 0);
        registerTest(event, PRODUCTION_REVIEW_CHARGES, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_REVIEW_DIMENSION, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_REVIEW_BOUNDED, environment, structure, 200, 0);
        registerTest(event, PRODUCTION_REVIEW_UNREACHABLE, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_REVIEW_RESERVED_VESSEL, environment, structure, 60, 0);
        registerTest(event, PRODUCTION_REVIEW_CHEST_AGAINST_WALL, environment, structure, 60, 0);
        registerTest(event, PRODUCTION_REVIEW_STRANDED, environment, structure, 60, 0);
        registerTest(event, PRODUCTION_REVIEW_PARTIAL_INPUTS, environment, structure, 1900, 0);
        registerTest(event, PRODUCTION_REVIEW_UNLOADED_SUPPLY, environment, structure, 1400, 0);
        registerTest(event, PRODUCTION_HANDOVER_KILLED_TAKING, environment, structure, ProductionHandoverGameTests.FINISH + 100, 0);
        registerTest(event, PRODUCTION_HANDOVER_KILLED_FROM_VESSEL, environment, structure, ProductionHandoverGameTests.FINISH + 100, 0);
        registerTest(event, PRODUCTION_HANDOVER_KILLED_RETURNING, environment, structure, ProductionHandoverGameTests.FINISH + 100, 0);
        registerTest(event, PRODUCTION_HANDOVER_DOUBLE_CHEST, environment, structure, ProductionCraftFlowGameTests.END + 100, 0);
        registerTest(event, PRODUCTION_HANDOVER_SEALED, environment, structure, ProductionCraftFlowGameTests.END + 100, 0);
        registerTest(event, PRODUCTION_HANDOVER_SAVE_RETURNING, environment, structure, ProductionHandoverGameTests.FINISH + 100, 0);
        registerTest(event, PRODUCTION_HANDOVER_THREE_RETURN, environment, structure, ProductionHandoverGameTests.FINISH + 100, 0);
        registerTest(event, PRODUCTION_LIFE_DEATH, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_LIFE_JOB_CHANGE, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_LIFE_PICKUP, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_LIFE_UNLOAD, environment, structure, 1400, 0);
        registerTest(event, PRODUCTION_LIFE_ORPHAN, environment, structure, 1400, 0);
        registerTest(event, PRODUCTION_COLLECT_INTO_ARCHIVE, environment, structure, 400, 0);
        registerTest(event, PRODUCTION_STOCK_ORDER_IS_HIDDEN, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_STOCK_ORDER_SAVES, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_STOCK_KEEPS_STICKS, environment, structure, 1800, 0);
        registerTest(event, PRODUCTION_STOCK_TWO_TARGETS, environment, structure, 1800, 0);
        registerTest(event, PRODUCTION_STOCK_SINGLE_STEP, environment, structure, 1800, 0);
        registerTest(event, PRODUCTION_STOCK_GAP_ONCE, environment, structure, 1800, 0);
        registerTest(event, PRODUCTION_STOCK_MISSING_RAW, environment, structure, 1800, 0);
        registerTest(event, PRODUCTION_STOCK_FEATURE_OFF, environment, structure, 400, 0);
        registerTest(event, PRODUCTION_STOCK_ORDER_COLLECTING, environment, structure, 2400, 0);
        registerTest(event, PRODUCTION_STOCK_ORDER_CRAFTING, environment, structure, 1800, 0);
        registerTest(event, PRODUCTION_STOCK_LOWERED, environment, structure, 2400, 0);
        registerTest(event, PRODUCTION_STOCK_SEAL_REMOVED, environment, structure, 1800, 0);
        registerTest(event, PRODUCTION_STOCK_CHEST_BROKEN, environment, structure, 1800, 0);
        registerTest(event, PRODUCTION_STOCK_BOARD, environment, structure, 1800, 0);
        registerTest(event, PRODUCTION_STOCK_RELOAD_STAGES, environment, structure, 2800, 0);
        registerTest(event, PRODUCTION_STOCK_RELOAD_RETURNING, environment, structure, 2800, 0);
        registerTest(event, PRODUCTION_STOCK_KILLED_COLLECTING, environment, structure, 2800, 0);
        registerTest(event, PRODUCTION_STOCK_KILLED_CRAFTING, environment, structure, 2800, 0);
        registerTest(event, PRODUCTION_COLLECT_PROGRESS, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_SCENE_THREE_GOLEMS, environment, structure, 1400, 0);
        registerTest(event, PRODUCTION_SCENE_PLAYER_TAKES_LOGS, environment, structure, 1400, 0);
        registerTest(event, PRODUCTION_SCENE_TWO_ORDERS_TWO_ARCHIVES, environment, structure, 1600, 0);
        registerTest(event, PRODUCTION_START_OFF_WITHOUT_FEATURE, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_START_NEEDS_ARCHIVE_AND_MAT, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_START_SINGLE_STEP_NOT_NEEDED, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_START_MISSING, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_START_HUGE_IS_TOO_LARGE, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_START_PLACES_FOLLOW_DESKS, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_START_SECOND_NO_PLACE, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_START_SAVES_AND_OWNS, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_START_NO_ARCHIVE_TWO_OWNERS, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_START_ARCHIVE_CHOICE, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_START_SINGLE_CLICK_STICKS, environment, structure, 3100, 0);
        registerTest(event, PRODUCTION_PREVIEW_ALL_CELLS, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_PREVIEW_IN_DEPOSIT, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_START_DEPTH, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_START_ON_BY_DEFAULT, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_START_SWITCH_OFF, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_START_SAYS_WHY, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_START_NEEDS_MAT, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_START_NEEDS_ARCHIVE, environment, structure, 2000, 0);
        registerTest(event, PRODUCTION_START_LOST_ARCHIVE, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_PREVIEW_PLAN, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_PREVIEW_MISSING, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_PREVIEW_HINT, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_PREVIEW_ONE_STEP, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_PREVIEW_BLOCKERS, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_RESERVED_NOT_TAKEABLE, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_RESERVED_NOT_IN_POOL, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_RESERVED_PLAYER_TAKES, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_RESERVED_IS_OUTSTANDING, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_RESERVED_SECOND_WAITS, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_ACCOUNTING_BUSY_COLLECTING, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_ACCOUNTING_MISSING_WAITS, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_RESOLVE_ORDER_GONE, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_RESOLVE_ARCHIVE_GONE_FORGETS, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_RESOLVE_ARCHIVE_GONE_ENDS, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_RESOLVE_OWNER_RELEASED, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_RESOLVE_UNLOADED_ARCHIVE, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_RESOLVE_UNLOADED_BOARD, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_RESOLVE_STAGGERED, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_RESOLVE_BREAK_INDEX, environment, structure, 400, 0);
        registerTest(event, PRODUCTION_RESOLVE_SHRINKING_WALL, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_RESOLVE_PARTIAL_UNLOAD, environment, structure, 400, 0);
        registerTest(event, PRODUCTION_RESOLVE_RETURN_SCOPED, environment, structure, 60, 0);
        registerTest(event, PRODUCTION_END_CANCEL_EARLY, environment, structure, 1400, 0);
        registerTest(event, PRODUCTION_END_CANCEL_MID, environment, structure, 1400, 0);
        registerTest(event, PRODUCTION_END_CANCEL_LATE, environment, structure, 1400, 0);
        registerTest(event, PRODUCTION_END_CANCEL_AT_60, environment, structure, 1400, 0);
        registerTest(event, PRODUCTION_END_CANCEL_AT_100, environment, structure, 1400, 0);
        registerTest(event, PRODUCTION_END_CANCEL_AT_200, environment, structure, 1400, 0);
        registerTest(event, PRODUCTION_END_CANCEL_AT_250, environment, structure, 1400, 0);
        registerTest(event, PRODUCTION_END_ARCHIVE_BROKEN, environment, structure, 1400, 0);
        registerTest(event, PRODUCTION_END_ARCHIVE_BREAK_DROPS_CLAIM, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_END_STORAGE_FULL, environment, structure, 1400, 0);
        registerTest(event, PRODUCTION_END_ORDER_AGAIN, environment, structure, 1400, 0);
        registerTest(event, PRODUCTION_END_GOLEM_KILLED, environment, structure, 1400, 0);
        registerTest(event, PRODUCTION_ASK_ONCE_PER_SECOND, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_ASK_NO_ARCHIVE_NEVER_PLANS, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_FAULT_OTHER_DIMENSION, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_FAULT_PLACES_LEVEL, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_FAULT_RESERVATION_DIMENSION, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_FAULT_ASK_NO_PLACE, environment, structure, 200, 0);
        registerTest(event, PRODUCTION_FAULT_ASK_MISSING, environment, structure, 200, 0);
        registerTest(event, PRODUCTION_FAULT_ASK_NO_PARTS, environment, structure, 200, 0);
        registerTest(event, PRODUCTION_FAULT_ASK_NO_ARCHIVE_SPACE, environment, structure, 200, 0);
        registerTest(event, PRODUCTION_FAULT_ASK_BUSY, environment, structure, 200, 0);
        registerTest(event, PRODUCTION_FAULT_ASK_CAP, environment, structure, 200, 0);
        registerTest(event, PRODUCTION_FAULT_CRAFTING_PLACE, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_FAULT_RETURNING_PLACE, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_FAULT_EXACT_COMPONENTS, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_FAULT_NAMED_STACK, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_FAULT_INDEX_ONCE, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_COLLECT_STARTS_ON_SCAN, environment, structure, 200, 0);
        for (var run : PRODUCTION_RANDOM) {
            registerTest(event, run, environment, structure, ProductionRandomGameTests.FINISH + 100, 0);
        }
        for (var run : MACHINE_RANDOM) {
            registerTest(event, run, environment, structure, MachineRandomGameTests.END + 200, 0);
        }
        registerTest(event, PRODUCTION_WORKSHOP_SINGLE_STEP_MATCHES_INGREDIENTS, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_WORKSHOP_MISSING_ITEM_IS_NAMED, environment, structure, 100, 0);
        registerTest(event, PRODUCTION_REHOME_ITEMS, environment, structure, 200, 0);
        registerTest(event, PRODUCTION_DISSOLVE_COLLECTING, environment, structure, 200, 0);
        registerTest(event, PRODUCTION_DISSOLVE_RETURNING, environment, structure, 200, 0);
        registerTest(event, PRODUCTION_ROW_RETURNING, environment, structure, 200, 0);
        registerTest(event, PRODUCTION_IDLE_COSTS_NO_PLAN, environment, structure, 200, 0);
        registerTest(event, WORKSHOP_INFO_CODEC, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_INFO_SLOT_AT, environment, structure, 100, 0);
        registerTest(event, SHELF_PROJECTION_ABOVE, environment, structure, 100, 0);
        registerTest(event, SHELF_PROJECTION_FACINGS, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_INFO_ROWS, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_INFO_TIMING, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_INFO_CACHE, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_INFO_REQUEST_GUARDS, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_INFO_REQUEST_HANDLER, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_INFO_STATE_LABELS, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_INFO_ROW_COLOURS, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_INFO_UNMARKED, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_INFO_SEAL, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_INFO_SHELF, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_INFO_DESK_AND_MAT, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_INFO_ORRERY_ROWS, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_INFO_WATER_CLOCK_ROWS, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_INFO_ARCHIVE_ORDER, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_INFO_ARCHIVE_NO_ORDER, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_INFO_ARCHIVE_UNLINKED, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_INFO_MACHINE_IDLE, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_INFO_MACHINE_RUNNING, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_INFO_MACHINE_UNMARKED, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_INFO_BOARD_FIRST_ACTIVE, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_INFO_MAT_PRODUCTION_STEP, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_INFO_FIRST_ORDER_CACHE, environment, structure, 100, 0);
    }

    /**
     * Fails registration, listing every {@link #TEST_FUNCTIONS} entry that no {@code registerTest} call wired to a test.
     * A test function without a registered test is never run and never missed, so its absence must be loud here instead.
     */
    private static void assertEveryTestFunctionIsRegistered() {
        List<String> missing = new ArrayList<>();
        for (var entry : TEST_FUNCTIONS.getEntries()) {
            Identifier id = entry.getId();
            if (!REGISTERED_TESTS.contains(id)) {
                missing.add(String.valueOf(id));
            }
        }
        if (!missing.isEmpty()) {
            Collections.sort(missing);
            throw new IllegalStateException(
                    "GameTest functions without a registered test (missing registerTest call in GameTestRegistry): " + missing);
        }
    }

    private static void registerCofferTests(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment, Identifier structure) {
        registerTest(event, COFFER_TIERS_HAVE_THEIR_SLOTS_AND_ITEM_HANDLER, environment, structure, 40, 0);
        registerTest(event, COFFER_LAYOUT_FITS_EVERY_TIER, environment, structure, 40, 0);
        registerTest(event, COFFER_DROPS_CONTENTS_ONCE_ON_BREAK, environment, structure, 40, 0);
        registerTest(event, COFFER_OPENS_FOR_PLAYER_AND_CLOSES, environment, structure, 40, 0);
        registerTest(event, COFFER_OPENS_WITH_SOLID_BLOCK_ABOVE_AND_IN_FRONT, environment, structure, 40, 0);
        registerTest(event, COFFER_OPEN_WITH_GOLEM_RECHECKS_STALE_OPENERS, environment, structure, 120, 0);
        registerTest(event, COFFER_COMPARATOR_READS_FULLNESS, environment, structure, 40, 0);
        registerTest(event, NEIGHBOURING_COFFERS_STAY_SEPARATE, environment, structure, 40, 0);
        registerTest(event, COFFER_MENU_SHIFT_CLICK_KEEPS_EVERY_STACK, environment, structure, 40, 0);
        registerTest(event, GOLEM_SORTS_INTO_COFFER, environment, structure, 800, 0);
        registerTest(event, COFFER_RECIPES_HAVE_THEIR_CHAINS, environment, structure, 40, 0);
        registerTest(event, PITCH_LINED_COFFER_FROM_GRAVEL_THROUGH_STEEPING_JAR, environment, structure, 800, 0);
        registerTest(event, LOAM_FROM_DIRT_IN_WABET_BASIN, environment, structure, 600, 0);
        registerTest(event, BITUMEN_FROM_FLINT_IN_STEEPING_JAR, environment, structure, 400, 0);
        registerTest(event, GLAZE_FROM_FEATHER_IN_WABET_BASIN, environment, structure, 600, 0);
        registerTest(event, SEMA_TABLE_JOINS_LOAM_BITUMEN_GLAZE_IN_ORDER, environment, structure, 400, 0);
        registerTest(event, GLAZED_COFFER_FROM_LOAM_BITUMEN_GLAZE, environment, structure, 600, 0);
        registerTest(event, COFFER_KEEPS_ITS_NAME_ON_PLACE_AND_BREAK, environment, structure, 40, 0);
        registerTest(event, COFFER_FRONT_FACES_PLACING_PLAYER, environment, structure, 40, 0);
        registerTest(event, PITCH_LINED_COFFER_KEEPS_NAME_WHEN_IMBUED, environment, structure, 600, 0);
        registerTest(event, GOLEM_SORTS_MIXED_ITEMS_INTO_COFFERS_OF_THEIR_TIER, environment, structure, 800, 0);
        registerTest(event, GLAZED_COFFER_FROM_REAL_OPERATIONS, environment, structure, 1600, 0);
    }

    private static void registerDeskTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(PrincipiaMagica.loc("desk"));
        var structure = PrincipiaMagica.loc("golem_test");

        registerTest(event, NATRON_SESHTA_IS_REGISTERED, environment, structure, 40, 0);
        registerTest(event, SACRIFICE_PROBES_THE_SELECTED_GAP, environment, structure, 40, 0);
        registerTest(event, PROBE_NEEDS_AN_OPEN_SELECTED_GAP, environment, structure, 40, 0);
        registerTest(event, NONE_PROBE_RULES_OUT_RELATED_CANDIDATES, environment, structure, 40, 0);
        registerTest(event, RELATED_PROBE_RULES_OUT_NOTHING, environment, structure, 40, 0);
        registerTest(event, SACRIFICE_REFUSES_PROFANE_ITEMS, environment, structure, 40, 0);
        registerTest(event, OFFERING_ACTION_IS_DECIDED_BY_ITS_CONTENTS, environment, structure, 40, 0);
        registerTest(event, POUR_FILLS_ON_FIT_OR_HINTS_BY_CHAIN, environment, structure, 40, 0);
        registerTest(event, READING_FILLS_ONLY_KNOWN_FITTING_CHAINS, environment, structure, 40, 0);
        registerTest(event, POUR_FILLS_ONLY_AT_THE_SELECTED_GAP, environment, structure, 40, 0);
        registerTest(event, REPEAT_POUR_REFUSED_WITHOUT_SPENDING, environment, structure, 40, 0);
        registerTest(event, REPEAT_SACRIFICE_REFUSED_WITHOUT_CONSUMING, environment, structure, 40, 0);
        registerTest(event, CANDIDATES_MUST_BE_ELIGIBLE_AND_UNFILLED, environment, structure, 40, 0);
        registerTest(event, VIEW_NEVER_REVEALS_OPEN_GAPS, environment, structure, 40, 0);
        registerTest(event, SOLVED_PAPYRUS_READ_GRANTS_THE_FACT, environment, structure, 40, 0);
        registerTest(event, SOLVED_PAPYRUS_READ_TWICE_REPORTS_THE_KNOWN_FACT, environment, structure, 40, 0);
        registerTest(event, DESK_LAYOUT_FITS_AND_ALIGNS_SLOTS, environment, structure, 40, 0);
        registerTest(event, SCRIBES_DESK_PLACES_BOTH_HALVES_FOR_EVERY_FACING, environment, structure, 40, 0);
        registerTest(event, SCRIBES_DESK_REFUSES_BLOCKED_OFFERING_SIDE, environment, structure, 40, 0);
        registerTest(event, BREAKING_OFFERING_HALF_DROPS_ONE_DESK_AND_PAPYRUS, environment, structure, 40, 0);
        registerTest(event, BREAKING_SCRIBE_HALF_DROPS_ONE_DESK_AND_PAPYRUS, environment, structure, 40, 0);
        registerTest(event, CREATIVE_BREAK_DROPS_NOTHING, environment, structure, 40, 0);
        registerTest(event, OFFERING_HALF_OPENS_THE_SCRIBE_MENU, environment, structure, 40, 0);
        registerTest(event, SCRIBES_DESK_IS_QUICK_WITH_AXE_AND_PICKAXE, environment, structure, 40, 0);

        var commands = event.registerEnvironment(PrincipiaMagica.loc("seshta_commands"));
        registerTest(event, SESHTA_GIVE_GIVES_FRESH_UNSOLVED_PAPYRUS, commands, structure, 40, 0);
        registerTest(event, SESHTA_GIVE_RANDOM_USES_ANOTHER_SEED, commands, structure, 40, 0);
        registerTest(event, SESHTA_RESET_REWINDS_ENTRY, commands, structure, 40, 0);
        registerTest(event, RELIC_GIVE_HOLDS_TEACHING_OSTRACON, commands, structure, 40, 0);
        registerTest(event, RELIC_GIVE_OF_EMPTY_TYPE_GIVES_NOTHING, commands, structure, 40, 0);
        registerTest(event, RELIC_GIVE_OF_SEAL_NEEDS_NO_OPEN_SESHTA, commands, structure, 40, 0);
        registerTest(event, RELIC_GIVE_SESHTA_NEEDS_OPEN_SESHTA, commands, structure, 40, 0);
        registerTest(event, RELIC_GIVE_RANDOM_ALWAYS_GIVES_A_RELIC, commands, structure, 40, 0);
        registerTest(event, RELIC_GIVE_DISCOVERS_THE_RELIC, commands, structure, 40, 0);
        registerTest(event, RELIC_GIVE_REVEALED_GIVES_UNWRAPPED_PAYLOAD, commands, structure, 40, 0);
        registerTest(event, RELIC_GIVE_REVEALED_OF_EMPTY_TYPE_GIVES_NOTHING, commands, structure, 40, 0);
        registerTest(event, SEAL_GIVE_IS_ATTUNED_WITH_ITS_CHARGES, commands, structure, 40, 0);
        registerTest(event, SEAL_GIVE_DEFAULTS_TO_ALL_CHARGES, commands, structure, 40, 0);
        registerTest(event, SEAL_COMMAND_REFUSES_ZERO_CHARGES, commands, structure, 40, 0);
        registerTest(event, RELIC_COMMAND_GIVES_THROUGH_THE_TREE, commands, structure, 40, 0);
        registerTest(event, SEAL_COMMAND_GIVES_THROUGH_THE_TREE, commands, structure, 40, 0);
        registerTest(event, READINGS_RESET_CLEARS_READINGS_AND_SESHTAS, commands, structure, 40, 0);
    }

    private static void registerSeshtaTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(PrincipiaMagica.loc("seshta"));
        var structure = PrincipiaMagica.loc("golem_test");

        registerTest(event, SESHTA_GAPS_FILL_THE_COUNT, environment, structure, 40, 0);
        registerTest(event, SESHTA_GAPS_ARE_DETERMINISTIC, environment, structure, 40, 0);
        registerTest(event, SESHTA_GAPS_FAVOUR_LINKING, environment, structure, 40, 0);
        registerTest(event, SESHTA_GAPS_SKIP_EXALTED, environment, structure, 40, 0);
        registerTest(event, SESHTA_SEED_PER_PLAYER, environment, structure, 40, 0);
        registerTest(event, SESHTA_NETWORK_CODEC_KNOWN_PACK, environment, structure, 40, 0);
        registerTest(event, SESHTA_GAPS_AVOID_SHARED_ANSWERS, environment, structure, 40, 0);
        registerTest(event, SESHTA_MARKS_EXACT_TWIN_KIN_NONE, environment, structure, 40, 0);
        registerTest(event, SESHTA_MARKS_BEST, environment, structure, 40, 0);
        registerTest(event, SESHTA_FIT_SINGLE_LINK, environment, structure, 40, 0);
        registerTest(event, SESHTA_FIT_NEEDS_UNFILLED_GAP, environment, structure, 40, 0);
        registerTest(event, SESHTA_FIT_INSIDE, environment, structure, 40, 0);
        registerTest(event, SESHTA_FIT_ALL_PLACEMENTS, environment, structure, 40, 0);
        registerTest(event, SESHTA_FIT_MULTIPLICITY, environment, structure, 40, 0);
        registerTest(event, SESHTA_FIT_REJECTS_MISMATCH, environment, structure, 40, 0);
        registerTest(event, SESHTA_FIT_CHOOSES_ONE_PLACEMENT, environment, structure, 40, 0);
        registerTest(event, SESHTA_VALIDATION, environment, structure, 40, 0);
        registerTest(event, SESHTA_DEFAULT_GAPS, environment, structure, 40, 0);
        registerTest(event, SESHTA_DEFAULT_ANCHORS, environment, structure, 40, 0);
        registerTest(event, PAPYRUS_NEEDS_THE_ENTRY_READ, environment, structure, 40, 0);
        registerTest(event, PAPYRUS_COSTS_ONE_SUGAR_CANE, environment, structure, 40, 0);
        registerTest(event, PAPYRUS_FAILS_WITHOUT_SUGAR_CANE, environment, structure, 40, 0);
        registerTest(event, PAPYRUS_IS_REPEATABLE, environment, structure, 40, 0);
        registerTest(event, PAPYRUS_DOES_NOT_SOLVE_THE_SESHTA, environment, structure, 40, 0);
        registerTest(event, SOLVING_COMPLETES_THE_SESHTA_STAGE, environment, structure, 40, 0);
        registerTest(event, RESET_RETURNS_TO_THE_PAPYRUS_STAGE, environment, structure, 40, 0);
        registerTest(event, PAPYRUS_BINDS_ON_FIRST_USE, environment, structure, 40, 0);
        registerTest(event, PAPYRUS_BIND_IS_ONCE, environment, structure, 40, 0);
        registerTest(event, SESHTA_PAPYRUS_FILLS_AND_SOLVES, environment, structure, 40, 0);
        registerTest(event, SESHTA_PAPYRUS_KEEPS_EVERY_PROBE_ROW, environment, structure, 40, 0);
    }

    private static void registerSightTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(PrincipiaMagica.loc("sight"));
        var structure = PrincipiaMagica.loc("golem_test");

        registerTest(event, SIGHT_READ_NEEDS_SIGHT, environment, structure, 40, 0);
        registerTest(event, SIGHT_READ_SLOT_OF_OPEN_MENU, environment, structure, 40, 0);
        registerTest(event, SIGHT_READ_REFUSES_OTHER_CONTAINER, environment, structure, 40, 0);
        registerTest(event, SIGHT_READ_REFUSES_BAD_SLOT, environment, structure, 40, 0);
        registerTest(event, SIGHT_READ_REFUSES_PROFANE_SLOT, environment, structure, 40, 0);
        registerTest(event, SIGHT_READ_NEAR_BLOCK, environment, structure, 40, 0);
        registerTest(event, SIGHT_READ_REFUSES_FAR_BLOCK, environment, structure, 40, 0);
        registerTest(event, SIGHT_READ_NEAR_ITEM_ENTITY, environment, structure, 40, 0);
        registerTest(event, SIGHT_READ_REFUSES_FAR_ENTITY, environment, structure, 40, 0);
        registerTest(event, SIGHT_MESSAGE_READS_OPEN_SLOT, environment, structure, 40, 0);

        registerTest(event, SIGHT_KOHL_GLEAM_GRANTS_NIGHT_VISION, environment, structure, 40, 0);
        registerTest(event, SIGHT_KOHL_WITHOUT_EXTRA_LINKS_GRANTS_ONLY_SIGHT, environment, structure, 40, 0);
        registerTest(event, SIGHT_CRUDE_KOHL_GRANTS_ONLY_SIGHT, environment, structure, 40, 0);
        registerTest(event, SIGHT_KOHL_SAP_EXTENDS_BLOCK_REACH, environment, structure, 40, 0);
        registerTest(event, SIGHT_KOHL_SAP_EXTENDS_ENTITY_REACH, environment, structure, 40, 0);
        registerTest(event, SIGHT_KOHL_PERKS_CLEAR_WHEN_SIGHT_ENDS, environment, structure, 40, 0);
        registerTest(event, SIGHT_KOHL_PERKS_EXPIRE_WITH_SIGHT, environment, structure, 40, 0);
        registerTest(event, SIGHT_KOHL_PERK_REACH_AND_RADIUS_SCALE, environment, structure, 40, 0);
        registerTest(event, SIGHT_ORE_SENSE_FINDS_ORES_WITHIN_RADIUS, environment, structure, 40, 0);
        registerTest(event, SIGHT_ORE_SENSE_FINDS_ORES_ACROSS_MIXED_SECTIONS, environment, structure, 40, 0);
        registerTest(event, SIGHT_ORE_SENSE_SCANNER_STAGGERS_ACROSS_TICKS, environment, structure, 40, 0);
        registerTest(event, SIGHT_ORE_SENSE_KEEPS_ONLY_NEAREST_ORES, environment, structure, 40, 0);

        registerTest(event, SIGHT_GLINT_EXPOSED_GLINTS_ABOVE_ITSELF, environment, structure, 40, 0);
        registerTest(event, SIGHT_GLINT_ONE_AND_TWO_COVER_GLINT, environment, structure, 40, 0);
        registerTest(event, SIGHT_GLINT_THREE_COVER_DOES_NOT_GLINT, environment, structure, 40, 0);
        registerTest(event, SIGHT_GLINT_PLAIN_BLOCK_NEVER_GLINTS, environment, structure, 40, 0);
        registerTest(event, SIGHT_GLINT_TAG_HOLDS_SUSPICIOUS_BLOCKS, environment, structure, 40, 0);
        registerTest(event, SIGHT_GLINT_SCAN_FINDS_SUSPICIOUS_ACROSS_MIXED_SECTIONS, environment, structure, 40, 0);
        registerTest(event, SIGHT_GLINT_SPARKLE_SLOTS_ON_SHELL, environment, structure, 40, 0);
        registerTest(event, SIGHT_GLINT_SPARKLE_DETERMINISTIC_PER_BLOCK, environment, structure, 40, 0);
        registerTest(event, SIGHT_GLINT_SPARKLE_STAGGER_AND_LOOP, environment, structure, 40, 0);
        registerTest(event, SIGHT_GLINT_SPARKLE_ENVELOPE, environment, structure, 40, 0);

        registerTest(event, SIGHT_PREVIEW_FAVOURS_FIRST_FOCUS, environment, structure, 40, 0);
        registerTest(event, SIGHT_PREVIEW_PICKS_EXACT_GAP, environment, structure, 40, 0);
        registerTest(event, SIGHT_PREVIEW_PICKS_TWIN_OVER_KIN, environment, structure, 40, 0);
        registerTest(event, SIGHT_PREVIEW_EMPTY_FOCUS, environment, structure, 40, 0);
        registerTest(event, SIGHT_PREVIEW_SITE_TABLES, environment, structure, 40, 0);
        registerTest(event, SIGHT_PREVIEW_REFUSED_WITHOUT_SIGHT, environment, structure, 40, 0);
        registerTest(event, SIGHT_PREVIEW_LEANS_TOWARD_SITE, environment, structure, 40, 0);
        registerTest(event, SIGHT_PREVIEW_REFUSES_FAR_AND_PLAIN, environment, structure, 40, 0);
    }

    private static void registerSherdTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(PrincipiaMagica.loc("sherd"));
        var structure = PrincipiaMagica.loc("golem_test");

        registerTest(event, SHERD_EVERY_SHERD_HAS_AN_OFFERING, environment, structure, 40, 0);
        registerTest(event, SHERD_CHAINS_ARE_UNIQUE, environment, structure, 40, 0);
    }

    private static void registerReadingsTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(PrincipiaMagica.loc("readings"));
        var structure = PrincipiaMagica.loc("golem_test");

        registerTest(event, READINGS_READ_RECORDS_TAG_EQUIVALENTS, environment, structure, 40, 0);
        registerTest(event, READINGS_EQUIVALENTS_NEED_THE_SAME_OFFERING, environment, structure, 40, 0);
        registerTest(event, READINGS_READ_REFUSES_PROFANE, environment, structure, 40, 0);
        registerTest(event, READINGS_CREATIVE_RECORDS_NOTHING, environment, structure, 40, 0);
        registerTest(event, READINGS_KNOWN_CHAINS_FOLLOW_READINGS, environment, structure, 40, 0);
        registerTest(event, READINGS_DATA_ROUND_TRIPS, environment, structure, 40, 0);
        registerTest(event, READINGS_DATA_WITHOUT_SPENT_LOADS, environment, structure, 40, 0);
        registerTest(event, READINGS_HAND_PLACED_DISSOLVE_READS_FOR_OWNER, environment, structure, 200, 0);
        registerTest(event, READINGS_HOPPER_FED_DISSOLVE_READS_NOTHING, environment, structure, 200, 0);
        registerTest(event, SLAB_QUEUE_KEEPS_INSERTION_ORDER_ACROSS_OWNERS, environment, structure, 600, 0);
    }

    private static void registerChainTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(PrincipiaMagica.loc("chain"));
        var structure = PrincipiaMagica.loc("golem_test");

        registerTest(event, CHAIN_SETTLING_VAULT_EXAMPLES, environment, structure, 40, 0);
        registerTest(event, CHAIN_SETTLING_COAL_APPENDS_AFTER_SAP, environment, structure, 40, 0);
        registerTest(event, CHAIN_SETTLING_FLINT_THEN_SAPLING_SIT_SIDE_BY_SIDE, environment, structure, 40, 0);
        registerTest(event, CHAIN_SETTLING_DIRT_TWICE_THEN_COAL_APPENDS, environment, structure, 40, 0);
        registerTest(event, CHAIN_ROUTE_CHARCOAL_TWICE, environment, structure, 40, 0);
        registerTest(event, CHAIN_DISTILL_OAK_LOG_KEEPS_EVERY_PRINCIPLE, environment, structure, 40, 0);
        registerTest(event, CHAIN_UNION_KEEPS_OPPOSITE_COMPOUNDS, environment, structure, 40, 0);
        registerTest(event, CHAIN_ROUTE_OAK_LOG_TWICE, environment, structure, 40, 0);
        registerTest(event, CHAIN_ROUTE_FLINT_FOUR_TIMES, environment, structure, 40, 0);
        registerTest(event, CHAIN_SETTLING_ADJACENT_LINKS_STACK, environment, structure, 40, 0);
        registerTest(event, CHAIN_SETTLING_LIMITS_BLOCK_OFFERS, environment, structure, 40, 0);
        registerTest(event, CHAIN_UNION_EXAMPLES, environment, structure, 40, 0);
        registerTest(event, CHAIN_DISTILLATION_EXAMPLES, environment, structure, 40, 0);
        registerTest(event, CHAIN_PURIFICATION_EXAMPLES, environment, structure, 40, 0);
        registerTest(event, CHAIN_CONSUMPTION_IS_EXACT, environment, structure, 40, 0);
        registerTest(event, CHAIN_DISSIPATION_ROUNDS_KA_DOWN, environment, structure, 40, 0);
        registerTest(event, CHAIN_PARTIAL_AND_FULL_PORTIONS_RULE, environment, structure, 40, 0);
        registerTest(event, CHAIN_CODEC_SHORTHAND_AND_ROUND_TRIP, environment, structure, 40, 0);
        registerTest(event, CHAIN_PRINCIPLE_RULES_AND_UNION_TABLE, environment, structure, 40, 0);
        registerTest(event, CHAIN_FILLED_PHIAL_PER_PRINCIPLE, environment, structure, 40, 0);
        registerTest(event, CHAIN_FILLED_PHIAL_JOINS_PRINCIPLES, environment, structure, 40, 0);
    }

    private static void registerProgressionTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(PrincipiaMagica.loc("progression"));
        var structure = PrincipiaMagica.loc("golem_test");

        registerTest(event, PRINCIPIA_RECIPE_EXISTS, environment, structure, 40, 0);
        registerTest(event, PRINCIPIA_BOOK_AND_FIRST_ENTRY_LOAD, environment, structure, 40, 0);
        registerTest(event, WEDGE_OF_COPPER_STYLUS_RECIPE_EXISTS, environment, structure, 40, 0);
        registerTest(event, STYLUS_ENTRY_LOADS, environment, structure, 40, 0);
        registerTest(event, AXIOM_TABLET_RECIPE_AND_ENTRY_EXIST, environment, structure, 40, 0);
        registerTest(event, AXIOM_RECIPES_AND_ENTRY_EXIST, environment, structure, 40, 0);
        registerTest(event, QUICKENED_RECIPE_AND_ENTRY_EXIST, environment, structure, 40, 0);
        registerTest(event, GOLEM_BODY_RECIPE_AND_ENTRY_EXIST, environment, structure, 40, 0);
        registerTest(event, PURPOSE_ENTRY_EXISTS, environment, structure, 40, 0);
        registerTest(event, GOLEM_PLACEMENT_GRANTS_RESEARCH_FACT, environment, structure, 40, 0);
        registerTest(event, AXIOM_GIVEN_GRANTS_RESEARCH_FACT, environment, structure, 40, 0);
        registerTest(event, KUDURRU_ENTRY_EXISTS, environment, structure, 40, 0);
        registerTest(event, GOLEM_MILESTONES_ARE_HIDDEN_ROOTS, environment, structure, 40, 0);
        registerTest(event, BOOK_CATEGORIES_AND_MOVED_ENTRIES_LOAD, environment, structure, 40, 0);
        registerTest(event, LOST_KNOWLEDGE_ROOTS_LOCKED_UNTIL_DISCOVERY_STAGES, environment, structure, 40, 0);
    }

    /**
     * The night test runs in its own batch, whose environment sets the overworld clock to midnight and restores it afterwards.
     */
    private static void registerGlazedLampNightTests(RegisterGameTestsEvent event) {
        var midnight = event.registerEnvironment(PrincipiaMagica.loc("glazed_lamp_midnight"), new GlazedLampGameTests.Midnight());
        var structure = PrincipiaMagica.loc("golem_test");

        registerTest(event, SUNFIRE_LAMP_BURNS_UNDEAD_AT_NIGHT, midnight, structure, 1600, 0);
        registerTest(event, SUNFIRE_LAMP_OVERRIDES_NIGHT_SKY, midnight, structure, 120, 0);
    }

    /**
     * The daytime sky test runs in its own batch, whose environment pins the overworld clock to midday and restores it
     * afterwards, so it does not depend on how much test time earlier batches consumed.
     */
    private static void registerGlazedLampDayTests(RegisterGameTestsEvent event) {
        var midday = event.registerEnvironment(PrincipiaMagica.loc("glazed_lamp_midday"), new GlazedLampGameTests.Midday());
        var structure = PrincipiaMagica.loc("golem_test");

        registerTest(event, SUNFIRE_LAMP_OVERRIDES_SKY_AND_UPDATES_ON_EVENTS, midday, structure, 120, 0);
    }

    private static void registerTestEnvironmentTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(PrincipiaMagica.loc("test_environments"));
        var structure = PrincipiaMagica.loc("golem_test");

        registerTest(event, TEST_ENVIRONMENTS_ENCODE, environment, structure, 40, 0);
    }

    private static void registerGolemTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(PrincipiaMagica.loc("golem"));
        var structure = PrincipiaMagica.loc("golem_test");

        registerOrphanDigestTest(event, structure);
        registerCourierTests(event, structure);
        registerGolemCoreTests(event, environment, structure);
        registerStylusTests(event, environment, structure);
        registerMenuTests(event, environment, structure);
        registerAxiomTests(event, environment, structure);
        registerRemovalTests(event, environment, structure);
        registerFarmingTests(event, environment, structure);
        registerLumberjackTests(event, environment, structure);
        registerStorageTests(event, environment, structure);
        registerCraftingTests(event, environment, structure);
        registerLibationTests(event, environment, structure);
        registerAlchemyTests(event, environment, structure);
        registerImbuingTests(event, environment, structure);
        registerScarabTests(event, environment, structure);
        registerScribesBrushTests(event, environment, structure);
        registerRelicTests(event, environment, structure);
        registerCofferTests(event, environment, structure);
        registerWorkshopTests(event, environment, structure);
        registerHaulTests(event);
    }

    private static void registerWorkshopTests(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment, Identifier structure) {
        registerTest(event, WORKSHOP_ROUND_TRIP_KEEPS_EVERYTHING, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_ORDER_ROUND_TRIP_KEEPS_ITEM_AND_AMOUNT, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_PARTS_ARE_BOUNDED_ON_DECODE, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_EMPTY_WORLD_AND_DUPLICATE_IDS_LOAD, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_ORDER_LIST_KEEPS_PRIORITY, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_ORDER_DELIVERED_NEVER_EXCEEDS_AMOUNT, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_FAVOURITES_PIN_AND_UNPIN, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_FAVOURITES_KEEP_COMPONENTS, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_LINK_BOARD_CONNECTS_AND_DISCONNECTS, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_LINK_TWO_BOARDS_NEVER_MERGE, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_LINK_GROUP_WITHOUT_BOARD_JOINS, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_LINK_PARTS_RANGE_AND_DIMENSION, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_MACHINE_MARKS_FURNACE_REFUSES_CHEST, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_MACHINE_NO_STORAGE_CONTAINER, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_MACHINE_UNMARKED_FURNACE_ORDINARY, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_MACHINE_MARKING_REMOVES_CONTAINER_LINK, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_PART_OLD_LOADS_AS_SHELF, environment, structure, 40, 0);
        registerTest(event, MACHINE_RECIPE_ROUND_TRIPS, environment, structure, 40, 0);
        registerTest(event, MACHINE_RECIPE_REJECTS_BROKEN_FORMS, environment, structure, 40, 0);
        registerTest(event, MACHINE_RECIPE_ONLY_MACHINE_BLOCKS, environment, structure, 40, 0);
        registerTest(event, MACHINE_TABLET_CARRIES_FORM, environment, structure, 40, 0);
        registerTest(event, MACHINE_SHELF_HOLDS_TABLET, environment, structure, 40, 0);
        registerTest(event, MACHINE_RECIPE_EXTREMES, environment, structure, 40, 0);
        registerTest(event, MACHINE_RECIPE_NETWORK_VALUES, environment, structure, 40, 0);
        registerTest(event, MACHINE_TABLET_FORM_BUILT, environment, structure, 40, 0);
        registerTest(event, MACHINE_TABLET_BAD_VALUES, environment, structure, 40, 0);
        registerTest(event, MACHINE_TABLET_NEEDS_STYLUS, environment, structure, 40, 0);
        registerTest(event, MACHINE_TABLET_DRAFT_KEPT, environment, structure, 40, 0);
        registerTest(event, MACHINE_TABLET_VANILLA_FILL, environment, structure, 40, 0);
        registerTest(event, MACHINE_TABLET_TIE_DROPS, environment, structure, 40, 0);
        registerTest(event, MACHINE_TABLET_ONE_FORM, environment, structure, 40, 0);
        registerTest(event, MACHINE_TABLET_CLEAR, environment, structure, 40, 0);
        registerTest(event, MACHINE_TABLET_REFUSED_CURRENT, environment, structure, 40, 0);
        registerTest(event, MACHINE_TABLET_PROBLEM_WORDS, environment, structure, 40, 0);
        registerTest(event, MACHINE_TABLET_BLOCK_ITEM, environment, structure, 40, 0);
        registerTest(event, MACHINE_TABLET_SHORTCUT_WRITES, environment, structure, 40, 0);
        registerTest(event, MACHINE_TABLET_SHORTCUT_SPARES, environment, structure, 40, 0);
        registerTest(event, MACHINE_TABLET_USE_RULE, environment, structure, 40, 0);
        registerTest(event, RECIPE_TABLET_TRANSFER_GRID, environment, structure, 40, 0);
        registerTest(event, RECIPE_TABLET_TRANSFER_MACHINE_REQUIRES, environment, structure, 40, 0);
        registerTest(event, RECIPE_TABLET_TRANSFER_MACHINE_WRITES, environment, structure, 40, 0);
        registerTest(event, RECIPE_TABLET_TRANSFER_CRAFTING, environment, structure, 40, 0);
        registerTest(event, MACHINE_TABLET_LAYOUT, environment, structure, 40, 0);
        registerTest(event, MACHINE_TABLET_LABELS, environment, structure, 40, 0);
        registerTest(event, BATCH_EXTREMES, environment, structure, 40, 0);
        registerTest(event, MARK_NOTHING_SELECTED, environment, structure, 40, 0);
        registerTest(event, MARK_LINKED_IS_CLICK, environment, structure, 40, 0);
        registerTest(event, MARK_BOARD_UNNAMED, environment, structure, 40, 0);
        registerTest(event, MARK_DENIED_NEVER, environment, structure, 40, 0);
        registerTest(event, MARK_TROUGH_ALLOWED, environment, structure, 40, 0);
        registerTest(event, MARK_ALLOWED_GOLEM_BOARD, environment, structure, 40, 0);
        registerTest(event, LOAD_WORKSHOPS_LENIENT, environment, structure, 40, 0);
        registerTest(event, LOAD_STORAGES_LENIENT, environment, structure, 40, 0);
        registerTest(event, BATCH_FROZEN_NO_POLL, environment, structure, 40, 0);
        registerTest(event, BATCH_TICKS_QUIET, environment, structure, 40, 0);
        registerTest(event, BATCH_UNREADABLE_DROPPED, environment, structure, 40, 0);
        registerTest(event, NO_FUEL_GOLEMS_NEVER_FUEL, environment, structure, 900, 0);
        registerTest(event, NO_FUEL_LOGS_NOT_IN_FUEL_SLOT, environment, structure, 2000, 0);
        registerTest(event, NO_FUEL_WAITS_AND_RESUMES, environment, structure, 2000, 0);
        registerTest(event, NO_FUEL_OTHER_KEEPS_WORKING, environment, structure, 3400, 0);
        registerTest(event, NO_FUEL_HOPPER_ENDS_WAIT, environment, structure, 1500, 0);
        registerTest(event, NO_FUEL_RUNS_OUT_MIDBATCH, environment, structure, 1500, 0);
        registerTest(event, NO_FUEL_CANCEL_KEEPS_ITEMS, environment, structure, 1500, 0);
        registerTest(event, NO_FUEL_STOCK_WAITS, environment, structure, 1200, 0);
        registerTest(event, NO_FUEL_BUCKET_IN_FUEL_SLOT, environment, structure, 2400, 0);
        registerTest(event, NO_FUEL_CANCEL_THEN_CLEAR, environment, structure, 500, 0);
        registerTest(event, NO_FUEL_LONG_WAIT_NOT_RESTARTED, environment, structure, 2400, 0);
        registerTest(event, NO_FUEL_OTHER_ORDERS_CONTINUE, environment, structure, 1800, 0);
        registerTest(event, NO_FUEL_ORDER_INTERRUPTED, environment, structure, 1000, 0);
        registerTest(event, NO_FUEL_PARTIAL_KEPT, environment, structure, 1200, 0);
        registerTest(event, NO_FUEL_STOCK_BACKOFF, environment, structure, 900, 0);
        registerTest(event, NO_FUEL_FULL_STORAGE, environment, structure, 700, 0);
        registerTest(event, NO_FUEL_SLOW_WITHIN_LIMIT, environment, structure, 1600, 0);
        registerTest(event, NO_FUEL_UNLOADED_NOT_COUNTED, environment, structure, 400, 0);
        registerTest(event, BATCH_SAVES_WITH_WORKSHOP, environment, structure, 40, 0);
        registerTest(event, BATCH_CLAIM_COUNTED_ONCE, environment, structure, 200, 0);
        registerTest(event, WORKSHOP_LINK_ONLY_OWNER_CONNECTS, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_LINK_OTHER_DIMENSION_LINKS_REFUSED, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_LINK_SHELF_IS_NEVER_A_CONTAINER, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_LINK_SHELF_TAKES_WRITTEN_TABLETS, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_LINK_SHELF_DROPS_TABLETS, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_LINK_BOARD_BREAK_ENDS, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_LINK_ALL_GONE_THEN_NEW_CONNECTS, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_LINK_SAVE_KEEPS_LINKS, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_LINK_STYLUS_CLICKS, environment, structure, 40, 0);
        registerTest(event, ACTION_COMPONENTS_DECIDE_THE_ITEM, environment, structure, 40, 0);
        registerTest(event, ACTION_STANDING_ZERO_REMOVES_TARGET, environment, structure, 40, 0);
        registerTest(event, ACTION_STANDING_REFUSED_FOR_STRANGER, environment, structure, 40, 0);
        registerTest(event, COUNT_STANDING_STOCK_BOTH_HALVES, environment, structure, 40, 0);
        registerTest(event, COUNT_DOUBLE_CHEST_BOTH_LINKED_ONCE, environment, structure, 40, 0);
        registerTest(event, COUNT_DOUBLE_CHEST_TWO_RANKS_ONCE, environment, structure, 40, 0);
        registerTest(event, ORDER_NO_ACCEPTOR, environment, structure, 40, 0);
        registerTest(event, ORDER_NO_TARGET, environment, structure, 40, 0);
        registerTest(event, MENU_FOLLOWS_CONNECT, environment, structure, 100, 0);
        registerTest(event, MENU_STOPS_COUNTING_REMOVED, environment, structure, 100, 0);
        registerTest(event, PORTABLE_CLICK_BINDS, environment, structure, 100, 0);
        registerTest(event, PORTABLE_OPENS_IN_AIR, environment, structure, 100, 0);
        registerTest(event, PORTABLE_UNBOUND_OPENS_NOTHING, environment, structure, 100, 0);
        registerTest(event, PORTABLE_DROP_CLOSES, environment, structure, 100, 0);
        registerTest(event, PORTABLE_GONE_BOARD_CLEARS, environment, structure, 100, 0);
        registerTest(event, PORTABLE_OTHER_DIMENSION_KEEPS, environment, structure, 100, 0);
        registerTest(event, PORTABLE_REPLACED_WORKSHOP_CLEARS, environment, structure, 100, 0);
        registerTest(event, ASLEEP_SHOWS_CACHED, environment, structure, 100, 0);
        registerTest(event, ASLEEP_CACHE_SAVED, environment, structure, 100, 0);
        registerTest(event, ASLEEP_KEEPER_COUNTS, environment, structure, 300, 0);
        registerTest(event, ASLEEP_KEEPER_QUIET, environment, structure, 300, 0);
        registerTest(event, ASLEEP_KEEPER_FULL, environment, structure, 200, 0);
        registerTest(event, ASLEEP_ORDER_CALM, environment, structure, 100, 0);
        registerTest(event, ASLEEP_BLOCK_REFUSED, environment, structure, 100, 0);
        registerTest(event, ASLEEP_MENU_OPEN, environment, structure, 100, 0);
        registerTest(event, ASLEEP_OPEN_SHOWS_NEW_ORDER, environment, structure, 100, 0);
        registerTest(event, ASLEEP_CARRIED_OUT, environment, structure, 800, 0);
        registerTest(event, WAKE_NO_DELIVERY, environment, structure, 3400, 0);
        registerTest(event, WAKE_BOTH_DELIVERY, environment, structure, 3400, 0);
        registerTest(event, WAKE_SORTED_DELIVERY, environment, structure, 3400, 0);
        registerTest(event, WAKE_DEPOSIT_DELIVERY, environment, structure, 3400, 0);
        registerTest(event, AWAKE_BOTH_DELIVERY, environment, structure, 3400, 0);
        registerTest(event, TAKE_ASLEEP_CARRIED, environment, structure, 400, 0);
        registerTest(event, JEI_DROP_SELECTS, environment, structure, 100, 0);
        registerTest(event, BOARD_BROKEN_CLOSES, environment, structure, 100, 0);
        registerTest(event, MISSING_MEMBERS_SLEEP, environment, structure, 100, 0);
        registerTest(event, LOADED_NOT_TICKING_SLEEPS, environment, structure, 100, 0);
        registerTest(event, SLEEP_EXPLAINS, environment, structure, 100, 0);
        registerTest(event, UNCHANGED_COUNTS_CLEAN, environment, structure, 100, 0);
        registerTest(event, COPIED_ORDER_CLEAN, environment, structure, 100, 0);
        registerTest(event, PORTABLE_CLICK_GAME_MODE, environment, structure, 100, 0);
        registerTest(event, PORTABLE_GROUND_PLAIN, environment, structure, 100, 0);
        registerTest(event, TO_PLAYER_NAMES_PLAYER, environment, structure, 100, 0);
        registerTest(event, TO_PLAYER_FLAG_NEEDS_PLAYER, environment, structure, 100, 0);
        registerTest(event, TO_PLAYER_STOCK_FETCHED, environment, structure, 500, 0);
        registerTest(event, TO_PLAYER_STOCK_TARGET, environment, structure, 500, 0);
        registerTest(event, TO_PLAYER_MIXED, environment, structure, 700, 0);
        registerTest(event, TO_PLAYER_SAVES, environment, structure, 100, 0);
        registerTest(event, TO_PLAYER_NOT_CRAFTED, environment, structure, 500, 0);
        registerTest(event, TO_PLAYER_WAITS_FOR_PICKUP, environment, structure, 500, 0);
        registerTest(event, TO_PLAYER_JOIN_ONE_RECORD, environment, structure, 1200, 0);
        registerTest(event, PICKUP_CHEST_TAKES, environment, structure, 300, 0);
        registerTest(event, PICKUP_CHEST_FULL, environment, structure, 300, 0);
        registerTest(event, PICKUP_NO_CHEST_TAKE, environment, structure, 200, 0);
        registerTest(event, PICKUP_TAKE_FULL, environment, structure, 200, 0);
        registerTest(event, PICKUP_OWNER_LINKED, environment, structure, 200, 0);
        registerTest(event, PROMISED_CHEST_TAKES_ALL, environment, structure, 400, 0);
        registerTest(event, PROMISED_CHEST_PARTLY_FULL, environment, structure, 400, 0);
        registerTest(event, PROMISED_NO_CHEST, environment, structure, 400, 0);
        registerTest(event, PICKUP_CANCEL_STORAGE, environment, structure, 200, 0);
        registerTest(event, PICKUP_CANCEL_NO_ROOM, environment, structure, 200, 0);
        registerTest(event, PICKUP_BOARD_BROKEN, environment, structure, 200, 0);
        registerTest(event, STATE_COLLECTING, environment, structure, 100, 0);
        registerTest(event, STATE_WAITING_PICKUP, environment, structure, 100, 0);
        registerTest(event, NOTICE_ONCE, environment, structure, 200, 0);
        registerTest(event, NOTICE_NONE, environment, structure, 200, 0);
        registerTest(event, BOARD_SNAPSHOT_PICKUP_RECORDS, environment, structure, 100, 0);
        registerTest(event, BOARD_RECORDS_OWNER_AND_PLAYER, environment, structure, 200, 0);
        registerTest(event, BOARD_PLACE_TO_PLAYER, environment, structure, 100, 0);
        registerTest(event, LEDGER_STOCK_ONLY, environment, structure, 800, 0);
        registerTest(event, LEDGER_MIXED, environment, structure, 800, 0);
        registerTest(event, LEDGER_TWO_PLAYERS, environment, structure, 800, 0);
        registerTest(event, LEDGER_TWO_ORDERS, environment, structure, 800, 0);
        registerTest(event, LEDGER_CANCEL_CRAFTING, environment, structure, 800, 0);
        registerTest(event, LEDGER_CANCEL_WAITING, environment, structure, 800, 0);
        registerTest(event, LEDGER_SAVE_LOAD, environment, structure, 800, 0);
        registerTest(event, LEDGER_BOARD_BREAK, environment, structure, 800, 0);
        registerTest(event, LEDGER_TWO_GOLEMS, environment, structure, 800, 0);
        registerTest(event, ORPHAN_BREAK_COLLECTING, environment, structure, 800, 0);
        registerTest(event, ORPHAN_SPECTATOR, environment, structure, 800, 0);
        registerTest(event, LEDGER_CREATIVE, environment, structure, 800, 0);
        registerTest(event, LEDGER_STOCK_TARGET, environment, structure, 800, 0);
        registerTest(event, LEDGER_CANCEL_COLLECTING, environment, structure, 800, 0);
        registerTest(event, LEDGER_DEATH_RESULTS, environment, structure, 800, 0);
        registerTest(event, LEDGER_DEATH_INGREDIENTS, environment, structure, 800, 0);
        registerTest(event, LEDGER_PICKUP_RESULTS, environment, structure, 800, 0);
        registerTest(event, LEDGER_FURNACE_GLASS, environment, structure, 1200, 0);
        registerTest(event, RECORD_DEPOSIT_ONE_PER_PLAYER, environment, structure, 100, 0);
        registerTest(event, RECORD_HAND_OVER_PART, environment, structure, 100, 0);
        registerTest(event, RECORD_HAND_OVER_ALL, environment, structure, 100, 0);
        registerTest(event, RECORD_STRANGER, environment, structure, 100, 0);
        registerTest(event, RECORD_OWNER_TAKES, environment, structure, 100, 0);
        registerTest(event, RECORD_CREATIVE, environment, structure, 100, 0);
        registerTest(event, RECORD_CREATIVE_EMPTY_OFFHAND, environment, structure, 100, 0);
        registerTest(event, RECORD_SPECTATOR, environment, structure, 100, 0);
        registerTest(event, RECORD_STACKS_BOUNDED, environment, structure, 100, 0);
        registerTest(event, RECORD_SERVER_BOUNDED, environment, structure, 100, 0);
        registerTest(event, RECORD_SAVES, environment, structure, 100, 0);
        registerTest(event, BUTTON_GATE, environment, structure, 100, 0);
        registerTest(event, REMOTE_FAR_PLACES, environment, structure, 100, 0);
        registerTest(event, REMOTE_STRANGER_NOT_OWNER, environment, structure, 100, 0);
        registerTest(event, REMOTE_DROPPED_REFUSES, environment, structure, 100, 0);
        registerTest(event, REMOTE_REBOUND_REFUSES, environment, structure, 100, 0);
        registerTest(event, REMOTE_OTHER_DIMENSION_REFUSES, environment, structure, 100, 0);
        registerTest(event, REMOTE_FORGED_REFUSED, environment, structure, 100, 0);
        registerTest(event, REMOTE_PREVIEW_REACHES, environment, structure, 100, 0);
        registerTest(event, MENU_MOVES_COUNT_TO_REPLACED, environment, structure, 100, 0);
        registerTest(event, VIEWERS_END_ON_CLOSE, environment, structure, 100, 0);
        registerTest(event, VIEWERS_END_ON_REPLACE, environment, structure, 100, 0);
        registerTest(event, VIEWERS_END_ON_LOGOUT, environment, structure, 100, 0);
        registerTest(event, VIEWERS_END_ON_DEATH, environment, structure, 100, 0);
        registerTest(event, VIEWERS_END_ON_DIMENSION, environment, structure, 100, 0);
        registerTest(event, BOARD_BUILD_SCANS_BOUNDED, environment, structure, 40, 0);
        registerTest(event, CHOOSE_IDLE_WAITS, environment, structure, 200, 0);
        registerTest(event, CHOOSE_WAKES_ON_ORDER, environment, structure, 200, 0);
        registerTest(event, CHOOSE_64TH_REACHED, environment, structure, 600, 0);
        registerTest(event, CHOOSE_SCANS_BOUNDED, environment, structure, 200, 0);
        registerTest(event, CHOOSE_INCOMPLETE_PASS, environment, structure, 200, 0);
        registerTest(event, CANCEL_RETURNS_EVERYTHING, environment, structure, 500, 0);
        registerTest(event, CLAIMS_BALANCED_WHILE_FULL, environment, structure, 1000, 0);
        registerTest(event, CLAIMS_BALANCED_AFTER_RESTORE, environment, structure, 1000, 0);
        registerTest(event, DELIVERY_OUTSIDE_WORKSHOP, environment, structure, 40, 0);
        registerTest(event, DELIVERY_OVERSHOOT, environment, structure, 800, 0);
        registerTest(event, DELIVERY_FINISHED_ORDER, environment, structure, 40, 0);
        registerTest(event, DELIVERY_SETTLING, environment, structure, 40, 0);
        registerTest(event, DELIVERY_WITH_ROOM, environment, structure, 40, 0);
        registerTest(event, DELIVERY_FULL_NO_ROOM, environment, structure, 40, 0);
        registerTest(event, CHOOSE_SCOPE_CHANGE_WAKES, environment, structure, 200, 0);
        registerTest(event, AUTO_SEAL_MOVES_DELIVERY, environment, structure, 900, 0);
        registerTest(event, AUTO_SEAL_RETURNS_TO_STORAGE, environment, structure, 900, 0);
        registerTest(event, STYLUS_PART_LINKS, environment, structure, 120, 0);
        registerTest(event, STYLUS_PART_STRANGER, environment, structure, 120, 0);
        registerTest(event, STYLUS_PART_FAR, environment, structure, 120, 0);
        registerTest(event, STYLUS_PART_GONE, environment, structure, 120, 0);
        registerTest(event, STYLUS_PART_SHELF, environment, structure, 120, 0);
        registerTest(event, STYLUS_PART_HINTS, environment, structure, 120, 0);
        registerTest(event, STYLUS_PART_SHARED, environment, structure, 120, 0);
        registerTest(event, STALL_SORTED_WITHOUT_ITEM, environment, structure, 600, 0);
        registerTest(event, STALL_SORTED_REFUSING_SEAL, environment, structure, 600, 0);
        registerTest(event, STALL_SORTED_HOLDING_ITEM, environment, structure, 600, 0);
        registerTest(event, STALL_FULL_CHEST, environment, structure, 900, 0);
        registerTest(event, STALL_DOUBLE_CHEST, environment, structure, 600, 0);
        registerTest(event, CHOOSE_WAKE_SCOPE, environment, structure, 60, 0);
        // It forgets the state of every golem and workshop on the server, so it has a batch of its own: beside another test it starts that test's
        // golems over in the middle of a pass
        registerTest(event, CHOOSE_STATE_REMOVED, event.registerEnvironment(PrincipiaMagica.loc("golem_forget_all")), structure, 60, 0);
        registerTest(event, CHOOSE_FIRST_ORDER_FIRST, environment, structure, 700, 0);
        registerTest(event, CHOOSE_MOVED_NEXT, environment, structure, 40, 0);
        registerTest(event, CHOOSE_ORDER_SETTING, environment, structure, 40, 0);
        registerTest(event, CHOOSE_WAKES_NO_STARVE, environment, structure, 60, 0);
        registerTest(event, CHOOSE_SECOND_HELPS, environment, structure, 700, 0);
        registerTest(event, CHOOSE_SECOND_TAKES, environment, structure, 700, 0);
        registerTest(event, BOARD_TYPED_AMOUNT_CLAMPED, environment, structure, 40, 0);
        registerTest(event, BOARD_CLIENT_SERVER_MAXIMUMS, environment, structure, 40, 0);
        registerTest(event, PREVIEW_VALIDATES_REACH_ITEM_AND_AMOUNT, environment, structure, 40, 0);
        registerTest(event, PREVIEW_ANSWER_REPEATS_THE_REQUEST, environment, structure, 40, 0);
        registerTest(event, PREVIEW_IS_RATE_LIMITED, environment, structure, 40, 0);
        registerTest(event, PREVIEW_WITHOUT_CRAFTING_GOLEM_SAYS_SO, environment, structure, 40, 0);
        registerTest(event, PREVIEW_LISTS_MISSING_INGREDIENTS, environment, structure, 40, 0);
        registerTest(event, PREVIEW_MERGES_REPEATED_INGREDIENTS, environment, structure, 40, 0);
        registerTest(event, PREVIEW_MERGED_INGREDIENT_SUMS_AVAILABLE, environment, structure, 40, 0);
        registerTest(event, PREVIEW_COUNTS_PLANKS_IN_DEPOSIT, environment, structure, 40, 0);
        registerTest(event, PREVIEW_BOTH_CHEST_IS_NOT_DEPOSIT_ONLY, environment, structure, 40, 0);
        registerTest(event, PREVIEW_DEPOSIT_STOCK_TARGET_SURPLUS, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_RECIPE_OWN_THEN_SHELF, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_RECIPE_WITHOUT_TABLET_CRAFTS_FROM_SHELF, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_RECIPE_NO_TABLET_IS_NO_RECIPE, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_RECIPE_SHELF_TAKEN_MID_RUN, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_RECIPE_CACHE_FOLLOWS, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_MACHINE_RECIPE_ORDERABLE_AND_PREVIEWED, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_MACHINE_RECIPE_OWN_TABLET_COUNTS, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_MACHINE_RECIPE_RUN_ROUND_TRIP, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_MACHINE_RUN_END_TO_END, environment, structure, 1600, 0);
        registerTest(event, WORKSHOP_MACHINE_RUN_WAITING_CLEARED, environment, structure, 1600, 0);
        registerTest(event, WORKSHOP_MACHINE_RUN_CLEARED_RUNNING, environment, structure, 1200, 0);
        registerTest(event, WORKSHOP_MACHINE_RUN_CLEAR_RELEASES, environment, structure, 200, 0);
        registerTest(event, SIDE_GOLEM_SNEAK, environment, structure, 40, 0);
        registerTest(event, SIDE_TARGETED_CLICK, environment, structure, 40, 0);
        registerTest(event, SIDE_TOGGLE_HINT_FONT, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_MACHINE_RUN_BATCH_SAVED, environment, structure, 40, 0);
        registerTest(event, WORKSHOP_MACHINE_RUN_TIMER_SAVED, environment, structure, 40, 0);
        registerTest(event, MACHINE_FEED_COUNTS_ENTRIES, environment, structure, 40, 0);
        registerTest(event, MACHINE_FEED_TRIES_SIDES, environment, structure, 40, 0);
        registerTest(event, MACHINE_COLLECT_IS_PROGRESS, environment, structure, 40, 0);
        registerTest(event, MACHINE_PARTIAL_WAIT_FIXED, environment, structure, 40, 0);
        registerTest(event, MACHINE_ACCESS_FACE_ORDER, environment, structure, 40, 0);
        registerTest(event, MACHINE_ACCESS_FULL_NO_SPILL, environment, structure, 40, 0);
        registerTest(event, MACHINE_ACCESS_MARKS_OVERRIDE, environment, structure, 40, 0);
        registerTest(event, MACHINE_ACCESS_TWO_INGREDIENTS, environment, structure, 40, 0);
        registerTest(event, MACHINE_ACCESS_SIDE_ONLY, environment, structure, 40, 0);
        registerTest(event, MACHINE_ACCESS_EMPTY_BOTTOM, environment, structure, 40, 0);
        registerTest(event, MACHINE_CAPABILITY_CHARCOAL_FUEL_BOARD, environment, structure, 2000, 0);
        registerTest(event, MACHINE_CAPABILITY_CHARCOAL_FUEL_LONE, environment, structure, 2000, 0);
        registerTest(event, MACHINE_CAPABILITY_CHARCOAL_FUEL_FREE, environment, structure, 40, 0);
        registerTest(event, MACHINE_CAPABILITY_CLEAR_FUEL_LOGS, environment, structure, 40, 0);
        registerTest(event, MACHINE_CAPABILITY_CHARCOAL_RELOAD, environment, structure, 2000, 0);
        registerTest(event, MACHINE_CAPABILITY_CHARCOAL_FULL, environment, structure, 40, 0);
        registerTest(event, MACHINE_CAPABILITY_NOT_COLLECTED, environment, structure, 40, 0);
        registerTest(event, MACHINE_CAPABILITY_MARKS_OVERRIDE, environment, structure, 40, 0);
        registerTest(event, MACHINE_CAPABILITY_NON_FURNACE, environment, structure, 40, 0);
        registerTest(event, MACHINE_CAPABILITY_PLAYER_EMPTIES, environment, structure, 1600, 0);
        registerTest(event, MACHINE_KNOWN_OUTPUT_SLAB_FINISHED, environment, structure, 2000, 0);
        registerTest(event, MACHINE_KNOWN_OUTPUT_SLAB_OTHER, environment, structure, 2000, 0);
        registerTest(event, MACHINE_KNOWN_OUTPUT_TROUGH_OTHER, environment, structure, 2000, 0);
        registerTest(event, MACHINE_KNOWN_OUTPUT_EMPTY_BUCKET, environment, structure, 40, 0);
        registerTest(event, MACHINE_KNOWN_OUTPUT_UNKNOWN_ITEM, environment, structure, 40, 0);
        registerTest(event, MACHINE_KNOWN_OUTPUT_LONE_LEFTOVER, environment, structure, 2500, 0);
        registerTest(event, MACHINE_KNOWN_OUTPUT_LONE_TABLET, environment, structure, 800, 0);
        registerTest(event, MACHINE_KNOWN_OUTPUT_FULL_STORAGE, environment, structure, 4000, 0);
        registerTest(event, MACHINE_OLD_OUTPUT_EMPTIED, environment, structure, 1600, 0);
        registerTest(event, MACHINE_FREE_SKIPS_BLOCKED, environment, structure, 40, 0);
        registerTest(event, MACHINE_COLLECT_PARTIAL, environment, structure, 300, 0);
        registerTest(event, MACHINE_COLLECT_FINISHED_FIRST, environment, structure, 600, 0);
        registerTest(event, MACHINE_SURPLUS_TO_STORAGE, environment, structure, 900, 0);
        registerTest(event, MACHINE_TWO_FURNACES, environment, structure, 1500, 0);
        registerTest(event, MACHINE_TWO_GOLEMS, environment, structure, 1500, 0);
        registerTest(event, MACHINE_GOLEM_DIES, environment, structure, 1500, 0);
        registerTest(event, MACHINE_WAITS_FUEL_RECOVERS, environment, structure, 2500, 0);
        registerTest(event, MACHINE_COUNTS_ONE_GROUP, environment, structure, 600, 0);
        registerTest(event, MACHINE_CANCEL_RUNS, environment, structure, 1000, 0);
        registerTest(event, MACHINE_CANCEL_GATHERING, environment, structure, 1000, 0);
        registerTest(event, MACHINE_CANCEL_CARRYING, environment, structure, 1000, 0);
        registerTest(event, MACHINE_CLEAR_BY_PLAYER, environment, structure, 40, 0);
        registerTest(event, MACHINE_BLOCKED_GIVES_UP, environment, structure, 600, 0);
        registerTest(event, MACHINE_FLOW_STOCK_SURPLUS, environment, structure, 1600, 0);
        registerTest(event, MACHINE_FLOW_PICKUP_MID_BATCH, environment, structure, 1500, 0);
        registerTest(event, MACHINE_FLOW_SAVE_MID_BATCH, environment, structure, 1500, 0);
        registerTest(event, MACHINE_FLOW_FULL_CHEST, environment, structure, 900, 0);
        registerTest(event, MACHINE_FLOW_DRYING_SLAB, environment, structure, 1500, 0);
        registerTest(event, MACHINE_GONE_UNMARK_RUNNING, environment, structure, 600, 0);
        registerTest(event, MACHINE_GONE_UNMARK_INGREDIENTS, environment, structure, 600, 0);
        registerTest(event, MACHINE_GONE_UNMARK_CARRYING, environment, structure, 600, 0);
        registerTest(event, MACHINE_GONE_BREAK_RUNNING, environment, structure, 600, 0);
        registerTest(event, MACHINE_GONE_BREAK_INGREDIENTS, environment, structure, 600, 0);
        registerTest(event, MACHINE_GONE_BREAK_CARRYING, environment, structure, 600, 0);
        registerTest(event, MACHINE_GONE_REPLACE_RUNNING, environment, structure, 600, 0);
        registerTest(event, MACHINE_GONE_REPLACE_INGREDIENTS, environment, structure, 600, 0);
        registerTest(event, MACHINE_GONE_REPLACE_CARRYING, environment, structure, 600, 0);
        registerTest(event, MACHINE_GONE_BOARD_RUNNING, environment, structure, 600, 0);
        registerTest(event, MACHINE_GONE_BOARD_INGREDIENTS, environment, structure, 600, 0);
        registerTest(event, MACHINE_GONE_BOARD_CARRYING, environment, structure, 600, 0);
        registerTest(event, MACHINE_GONE_LIT_KEEPS_BATCH, environment, structure, 600, 0);
        registerTest(event, MACHINE_GONE_WAITING_UNMARKED, environment, structure, 400, 0);
        registerTest(event, MACHINE_GONE_WAITING_BROKEN, environment, structure, 400, 0);
        registerTest(event, MACHINE_GONE_WAITING_REPLACED, environment, structure, 400, 0);
        registerTest(event, NO_FUEL_DOES_NOT_BLOCK_OTHER_WORK, environment, structure, 1600, 0);
        registerTest(event, MACHINE_ACTION_OWNER_ONLY, environment, structure, 400, 0);
        registerTest(event, MACHINE_GONE_NOT_FED_WHILE_GATHERED, environment, structure, 500, 0);
        registerTest(event, ORDER_SAYS_NO_MACHINE_UNTIL_MARKED, environment, structure, 300, 0);
        registerTest(event, ORDER_WAITS_FOR_FREE_MARKED_MACHINE, environment, structure, 300, 0);
        registerTest(event, ORDER_WAITS_WITHOUT_FUEL, environment, structure, 2400, 0);
        registerTest(event, ORDER_WITH_RESULTS_MADE_FINISHES, environment, structure, 400, 0);
        registerTest(event, ORDER_SHOWS_PROCESSING, environment, structure, 1000, 0);
        registerTest(event, PREVIEW_NAMES_MACHINE_AND_MARKED, environment, structure, 100, 0);
        registerTest(event, UNKNOWN_STATES_REJECTED, environment, structure, 20, 0);
        registerTest(event, MACHINE_ROW_SHOWS_BATCH, environment, structure, 600, 0);
        registerTest(event, MACHINE_LIST_BOUNDED_ROUND_TRIPS, environment, structure, 100, 0);
        registerTest(event, MACHINE_NOT_RESENT_WHILE_BATCH_RUNS, environment, structure, 300, 0);
        registerTest(event, GOLEM_SHOWS_NO_MACHINE, environment, structure, 600, 0);
        registerTest(event, GOLEM_SHOWS_NO_FREE_MACHINE, environment, structure, 600, 0);
        registerTest(event, GOLEM_WAITS_FOR_MACHINE_WITHOUT_ERROR, environment, structure, 2000, 0);
    }

    /**
     * Hauling over 32 blocks, in the larger structure {@code haul_test}. The walks take about 200 to 400 ticks, so the limits are generous.
     */
    private static void registerHaulTests(RegisterGameTestsEvent event) {
        // Its own environment, so the haul tests run in a batch of their own. Golems in the neighbouring test plots of the golem environment
        // would otherwise run in the same batch and share the world's timing.
        var environment = event.registerEnvironment(PrincipiaMagica.loc("haul"));
        var structure = PrincipiaMagica.loc("haul_test");
        registerTest(event, GOLEM_SWING_REACHES_MOCK_PLAYER_IN_RANGE, environment, structure, 100, 0);
        registerTest(event, HAUL_WALK_WORK_SPEED, environment, structure, 900, 0);
        registerTest(event, HAUL_WALK_MID_SPEED, environment, structure, 900, 0);
        registerTest(event, HAUL_WALK_FULL_SPEED, environment, structure, 900, 0);
        registerTest(event, HAUL_OPEN, environment, structure, 3000, 0);
        registerTest(event, HAUL_AROUND_WALL, environment, structure, 3000, 0);
        registerTest(event, HAUL_CHEST_WALL_BOTTOM, environment, structure, 3000, 0);
        registerTest(event, HAUL_CHEST_WALL_MIDDLE, environment, structure, 3000, 0);
        registerTest(event, HAUL_CHEST_WALL_TOP, environment, structure, 3000, 0);
        registerTest(event, HAUL_PAST_LOTUS_VASE_RIM, environment, structure, 3000, 0);
        registerTest(event, HAUL_PATH_THROUGH_LOW_BLOCKS, environment, structure, 3000, 0);
        registerTest(event, HAUL_UNREACHABLE_INTAKE_REPORTED, environment, structure, 3000, 0);
        registerTest(event, HAUL_EMPTY_UNREACHABLE_INTAKE_NOT_REPORTED, environment, structure, 3000, 0);
        registerTest(event, HAUL_STANDS_ON_FREE_SIDE, environment, structure, 3000, 0);
        registerTest(event, HAUL_STANDS_NOT_ON_LADDER, environment, structure, 3000, 0);
        registerTest(event, PATHING_TALL_BLOCKS_NOT_PATHABLE, environment, structure, 3000, 0);
        registerTest(event, PATHING_VANILLA_MOB_AROUND_LOTUS_VASE, environment, structure, 3000, 0);
    }

    /**
     * The offline digest is one save-wide store, which every test of a batch fills with the messages of its own mock placers. The test runs in an environment
     * of its own, so its batch holds nothing else: no other test can push the offline player's digest out before it is taken.
     */
    private static void registerOrphanDigestTest(RegisterGameTestsEvent event, Identifier structure) {
        var environment = event.registerEnvironment(PrincipiaMagica.loc("orphan_digest"));
    }

    /**
     * The courier tests run in an environment of their own: the courier's shared state (the save and the courier runs) is then never shared with the
     * golem tests of a batch.
     */
    private static void registerCourierTests(RegisterGameTestsEvent event, Identifier structure) {
        var environment = event.registerEnvironment(PrincipiaMagica.loc("courier"));
        registerTest(event, COURIER_NEAR_HANDS_OVER, environment, structure, 800, 0);
        registerTest(event, COURIER_WAITS_FOR_ROOM, environment, structure, 800, 0);
        registerTest(event, COURIER_NO_ROOM_PICKUP, environment, structure, 800, 0);
        registerTest(event, COURIER_OFFLINE_NOT_SENT, environment, structure, 800, 0);
        registerTest(event, COURIER_LOGOUT, environment, structure, 800, 0);
        registerTest(event, COURIER_JOINED_FRESH_TRY, environment, structure, 800, 0);
        registerTest(event, COURIER_DIMENSION, environment, structure, 800, 0);
        registerIsolated(event, COURIER_WALKS_AWAY, "walks_away", structure);
        registerTest(event, COURIER_GOLEM_KILLED, environment, structure, 800, 0);
        registerTest(event, COURIER_JOB_TAKEN, environment, structure, 800, 0);
        registerIsolated(event, COURIER_FAR_HANDS_OVER, "far_hands_over", structure);
        registerIsolated(event, COURIER_DOUBLE_SHOWS_GOLEM, "double_shows_golem", structure);
        registerIsolated(event, COURIER_TWO_PLAYERS, "two_players", structure);
        registerIsolated(event, COURIER_TWO_GOLEMS, "two_golems", structure);
        registerIsolated(event, ORPHAN_BREAK_WAITING, "orphan_break_waiting", structure);
        registerIsolated(event, COURIER_STYLUS_HIDDEN, "stylus_hidden", structure);
        registerIsolated(event, COURIER_FAR_UNTOUCHABLE, "far_untouchable", structure);
        registerIsolated(event, COURIER_FAR_NEVER_SAVED, "far_never_saved", structure);
        registerIsolated(event, COURIER_FAR_LOGOUT, "far_logout", structure);
        registerIsolated(event, COURIER_FAR_NO_ROOM, "far_no_room", structure);
        registerIsolated(event, COURIER_FAR_NO_SAFE_SPOT, "far_no_safe_spot", structure);
        registerIsolated(event, COURIER_FAR_RETRY_WITHIN_LIFE, "far_retry_within_life", structure);
        registerIsolated(event, COURIER_FAR_DOUBLE_STAYS, "far_double_stays", structure);
        registerIsolated(event, COURIER_DOUBLE_READS_LIKE_GOLEM, "double_reads_like_golem", structure);
        registerIsolated(event, COURIER_DOUBLE_KEEPS_NAME, "double_keeps_name", structure);
        registerIsolated(event, COURIER_NEAR_NO_PATH, "near_no_path", structure);
        registerIsolated(event, COURIER_STUCK_WALK, "stuck_walk", structure);
        registerIsolated(event, COURIER_FAR_STEP, "far_step", structure);
        registerIsolated(event, COURIER_SAFE_SPOT_HARMFUL, "safe_spot_harmful", structure);
        registerIsolated(event, COURIER_SAFE_SPOT_SIDE, "safe_spot_side", structure);
        registerIsolated(event, COURIER_NO_SPOT_GRACE, "no_spot_grace", structure);
        registerIsolated(event, COURIER_MOVING, "moving", structure);
        registerIsolated(event, COURIER_THREE_RELEASES, "three_releases", structure);
        registerIsolated(event, COURIER_COST, "cost", structure);
        registerIsolated(event, COURIER_FAR_DEATH, "far_death", structure);
        registerIsolated(event, COURIER_CONFIG_OFF, "config_off", structure);
        registerTest(event, COURIER_ASLEEP, environment, structure, 800, 0);
        registerTest(event, COURIER_SAVE_LOAD, environment, structure, 800, 0);
    }

    /**
     * A far scene moves its player 40 blocks away, where other scenes may stand: it runs alone, in an environment of its own, so no other scene shares
     * its blocks or its couriers.
     */
    private static void registerIsolated(RegisterGameTestsEvent event, DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test, String name,
                                         Identifier structure) {
        var environment = event.registerEnvironment(PrincipiaMagica.loc("courier_" + name));
        registerTest(event, test, environment, structure, 800, 0);
    }

    private static void registerGolemCoreTests(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment, Identifier structure) {
        registerTest(event, GOLEM_SPAWNS_WITH_BRAIN, environment, structure, 40, 0);
        registerTest(event, GOLEM_SWING_REACHES_TRACKING_MOCK_PLAYER, environment, structure, 200, 0);
        registerTest(event, COUNTS_FOLLOW_THE_BOARDS_DIMENSION, environment, structure, 40, 0);
        registerTest(event, OPEN_NETHER_BOARD_IS_COUNTED, environment, structure, 40, 0);
        registerTest(event, QUICKENED_CLAY_HEALS_GOLEM, environment, structure, 40, 0);
        registerTest(event, WOOD_GOLEM_REGENERATES, environment, structure, 300, 0);
        registerTest(event, WORK_ZONE_CONTAINS_AND_ITERATES, environment, structure, 40, 0);
        registerTest(event, FLAT_AND_VOLUME_ZONES, environment, structure, 40, 0);
        registerTest(event, BREAKING_GLYPH_KEEPS_FOOTPRINT, environment, structure, 40, 0);
        registerTest(event, CONTAINER_ROLE_CYCLES, environment, structure, 40, 0);
        registerTest(event, WORKPLACE_CODEC_ROUND_TRIPS, environment, structure, 40, 0);
        registerTest(event, WORK_RESERVATIONS_ARE_EXCLUSIVE, environment, structure, 40, 0);
        registerTest(event, WORKPLACE_DEFAULTS_LINK_ADJACENT_CHEST, environment, structure, 40, 0);
        registerTest(event, STALE_DEPOSIT_LINK_MAKES_GOLEM_WAIT, environment, structure, 40, 0);
        registerTest(event, PERSISTENCE_SAVE_AND_LOAD_KEEPS_EVERYTHING, environment, structure, 40, 0);
    }

    private static void registerStylusTests(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment, Identifier structure) {
        registerTest(event, CONTAINER_LINK_CYCLES, environment, structure, 40, 0);
        registerTest(event, REMOVE_LINK_KEEPS_FOOTPRINT, environment, structure, 40, 0);
        registerTest(event, OVERSIZED_FOOTPRINT_IS_REJECTED, environment, structure, 40, 0);
        registerTest(event, ERASE_REMOVES_ONLY_THE_CHOSEN_BOUNDARY, environment, structure, 40, 0);
        registerTest(event, COPY_AND_PASTE_KEEPS_RELATIVE_LAYOUT, environment, structure, 40, 0);
        registerTest(event, ZONE_BOX_TARGETING_PICKS_NEAREST_AND_FLOATING_BOXES, environment, structure, 40, 0);
        registerTest(event, RIGHT_CLICK_BLOCK_SUPPRESSES_BLOCK_USE_WHEN_GOLEM_SELECTED, environment, structure, 40, 0);
        registerTest(event, COPPER_STYLUS_RETURNED_BY_CRAFTING_RECIPES, environment, structure, 40, 0);
        registerTest(event, EIGHT_CORNERS_RAYCAST_AND_OCCLUSION, environment, structure, 40, 0);
        registerTest(event, CORNER_RESIZE_MOVES_COPLANAR_CORNERS_AND_PUSHES_FLAT_BOX, environment, structure, 40, 0);
        registerTest(event, PICK_UP_MOVE_AND_CANCEL_CORNER, environment, structure, 40, 0);
        registerTest(event, CANCEL_MOVE_KEPT_UNTIL_GOLEM_IS_REACHABLE, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_PLACEMENT_REJECTS_SHARED_CORNER_BLOCK, environment, structure, 40, 0);
        registerTest(event, PRODUCTION_RESIZE_REJECTS_SHARED_CORNER_BLOCK, environment, structure, 40, 0);
        registerTest(event, STYLUS_PICK_UP_REFUSED_WHILE_CORNER_PENDING, environment, structure, 40, 0);
        registerTest(event, STYLUS_PICK_UP_CLEARS_STALE_SELECTION, environment, structure, 40, 0);
        registerTest(event, STYLUS_EMPTIED_WORKPLACE_STAYS_EMPTY, environment, structure, 40, 0);
        registerTest(event, STYLUS_PASTE_KEEPS_OTHER_DIMENSIONS, environment, structure, 40, 0);
        registerTest(event, CORNER_MOVE_PRESERVES_PLANTING_MEMORY, environment, structure, 40, 0);
        registerTest(event, CROUCH_RIGHT_CLICK_DISCARDS_STUCK_CORNER_MOVE, environment, structure, 40, 0);
        registerTest(event, SNEAK_RIGHT_CLICK_INSIDE_FOOTPRINT_KEEPS_FOOTPRINT, environment, structure, 40, 0);
        registerTest(event, IMPRINT_TABLET_COPIES_PASTES_AND_CLEARS, environment, structure, 40, 0);
        registerTest(event, CREATIVE_STYLUS_SELECTS_GOLEM, environment, structure, 40, 0);
        registerTest(event, STYLUS_UNLINKS_BROKEN_CONTAINER, environment, structure, 40, 0);
        registerTest(event, NEW_LINK_PRUNES_BROKEN_CONTAINER_LINKS, environment, structure, 40, 0);
        registerTest(event, PRUNE_KEEPS_LINKS_IT_CANNOT_JUDGE, environment, structure, 40, 0);
        registerTest(event, LINK_SIDE_FALLS_BACK_TO_EXPOSED_FACE, environment, structure, 40, 0);
        registerTest(event, TARGETED_AIR_LINK_CYCLES_AND_REMOVES, environment, structure, 40, 0);
        registerTest(event, TARGETED_CONTAINER_LINKS_ON_CLICKED_FACE, environment, structure, 40, 0);
        registerTest(event, STYLUS_CLICK_OUTCOMES_AND_ROLE_CYCLE, environment, structure, 40, 0);
        registerTest(event, LINK_TARGET_PICKS_NEAREST_BOX_AND_YIELDS_TO_BLOCKS, environment, structure, 40, 0);
        registerTest(event, WORK_AREA_DIMENSION_PREVENTS_CROSS_DIMENSION_WEIRDNESS, environment, structure, 40, 0);
    }

    private static void registerMenuTests(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment, Identifier structure) {
        registerTest(event, JOB_OPTIONS_ONLY_ACCEPT_DECLARED_KEYS, environment, structure, 40, 0);
        registerTest(event, ZONE_AND_LINK_INDICES_ARE_VALIDATED, environment, structure, 40, 0);
        registerTest(event, AXIOM_SLOT_INSTALLS_JOB, environment, structure, 40, 0);
        registerTest(event, AXIOM_SLOT_PICKUP_RETURNS_AXIOM_ONCE, environment, structure, 40, 0);
        registerTest(event, AXIOM_SLOT_SWAP_RETURNS_PREVIOUS_AXIOM, environment, structure, 40, 0);
        registerTest(event, AXIOM_SHIFT_CLICK_INSTALLS_JOB, environment, structure, 40, 0);
        registerTest(event, TOOL_SLOT_ACCEPTS_TOOL_WITHOUT_JOB, environment, structure, 40, 0);
        registerTest(event, GOLEM_SIDE_SLOTS_INACTIVE_ON_JOB_TAB, environment, structure, 40, 0);
        registerTest(event, SHIFT_CLICK_ON_JOB_TAB_DOES_NOT_ENTER_GOLEM_INVENTORY, environment, structure, 40, 0);
        registerTest(event, JOB_TAB_NEEDS_AXIOM, environment, structure, 40, 0);
        registerTest(event, CLEAR_LINKS_KEEPS_FOOTPRINTS_AND_REFUSES_EMPTY, environment, structure, 40, 0);
    }

    private static void registerAxiomTests(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment, Identifier structure) {
        registerTest(event, PURPOSELESS_GOLEM_STAYS_AND_CANNOT_WORK, environment, structure, 80, 0);
        registerTest(event, AXIOM_ENABLES_WORK_AND_REMOVAL_RETURNS_TO_STAY, environment, structure, 40, 0);
        registerTest(event, PLACED_GOLEM_WITHOUT_AXIOM_IS_PURPOSELESS, environment, structure, 40, 0);
        registerTest(event, DEFAULTS_KEEP_CONFIGURED_WORKPLACE, environment, structure, 40, 0);
        registerTest(event, REMOVING_AXIOM_KEEPS_FOLLOW, environment, structure, 40, 0);
        registerTest(event, AXIOM_GIVEN_STARTS_WORK_IN_DEFAULT_AREA, environment, structure, 40, 0);
        registerTest(event, AXIOM_GIVEN_KEEPS_CONFIGURED_WORKPLACE, environment, structure, 40, 0);
        registerTest(event, NON_OWNER_CANNOT_GIVE_AXIOM, environment, structure, 40, 0);
        registerTest(event, AXIOM_GIVEN_HARVESTS_FIELD, environment, structure, 2400, 0);
        registerTest(event, IN_WORLD_TOOL_EQUIP_SWAPS_TOOLS, environment, structure, 40, 0);
        registerTest(event, CARRY_IS_ONLY_NON_TOOL_ITEMS, environment, structure, 40, 0);
        registerTest(event, AXIOM_GIVEN_LUMBERJACK_WITHOUT_AXE_REPORTS_MISSING_TOOL, environment, structure, 80, 0);
        registerTest(event, AXIOM_IMBUED_APPLIES_ATTRIBUTES_AND_REMOVAL_RESTORES_THEM, environment, structure, 40, 0);
        registerTest(event, AXIOM_REMOVING_SILT_CLAMPS_HEALTH, environment, structure, 40, 0);
        registerTest(event, AXIOM_DEATH_DROP_KEEPS_IMBUEMENT, environment, structure, 40, 0);
        registerTest(event, AXIOM_GOLEM_ITEM_ROUND_TRIP_KEEPS_IMBUEMENT, environment, structure, 40, 0);
        registerTest(event, AXIOM_SAP_YIELDS_ONE_UNIT_OF_MAIN_DROP, environment, structure, 40, 0);
        registerTest(event, AXIOM_NO_SAP_NO_EXTRA_DROP, environment, structure, 40, 0);
        registerTest(event, AXIOM_ASH_EXTENDS_INTERACTION_REACH, environment, structure, 40, 0);
        registerTest(event, AXIOM_COMPOUND_COUNTS_FOR_BOTH_PRIMALS, environment, structure, 40, 0);
    }

    private static void registerRemovalTests(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment, Identifier structure) {
        registerTest(event, DEATH_DROPS_CONTENTS_EQUIPMENT_AND_AXIOM, environment, structure, 40, 0);
        registerTest(event, DEATH_WITHOUT_AXIOM_DROPS_NO_AXIOM, environment, structure, 40, 0);
        registerTest(event, DISCARDED_GOLEM_DROPS_NOTHING, environment, structure, 40, 0);
        registerTest(event, STYLUS_PICKUP_KEEPS_INVENTORY_ON_GOLEM_ITEM, environment, structure, 40, 0);
        registerTest(event, STYLUS_PICKUP_AND_PLACE_AT_NEW_LOCATION_KEEPS_WORKPLACE, environment, structure, 40, 0);
        registerTest(event, GOLEM_WIPE_BROAD_KILL_SPARES_GOLEMS, environment, structure, 40, 0);
        registerTest(event, GOLEM_WIPE_EXECUTE_AS_BROAD_KILL_SPARES_GOLEMS, environment, structure, 40, 0);
        registerTest(event, GOLEM_WIPE_TARGETED_TYPE_KILL_REMOVES_GOLEM, environment, structure, 40, 0);
        registerTest(event, GOLEM_WIPE_TARGETED_UUID_AND_SINGLE_KILL_REMOVES_GOLEM, environment, structure, 40, 0);
        registerTest(event, GOLEM_WIPE_TARGETED_NAME_AND_TAG_KILL_REMOVES_GOLEM, environment, structure, 40, 0);
        registerTest(event, GOLEM_WIPE_DIRECT_KILL_API_BLOCKED_WHILE_NORMAL_DAMAGE_KILLS, environment, structure, 40, 0);
        registerTest(event, GOLEM_WIPE_CONFIG_DISABLED_ALLOWS_BROAD_KILL, environment, structure, 40, 0);
        registerTest(event, GOLEM_WIPE_IMPLEMENTS_OWNABLE_ENTITY, environment, structure, 40, 0);
    }

    private static void registerFarmingTests(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment, Identifier structure) {
        registerTest(event, REACH_FARMING_RESTOCK_CONTROL, environment, structure, 1000, 0);
        registerTest(event, REACH_FARMING_RESTOCK_BETWEEN_SOLIDS, environment, structure, 1000, 0);
        registerTest(event, REACH_FARMING_RESTOCK_WALL_FRONT, environment, structure, 1000, 0);
        registerTest(event, REACH_FARMING_RESTOCK_WALL_BOTTOM, environment, structure, 1000, 0);
        registerTest(event, REACH_FARMING_RESTOCK_WALL_MIDDLE, environment, structure, 1000, 0);
        registerTest(event, REACH_FARMING_RESTOCK_WALL_TOP, environment, structure, 1000, 0);
        registerTest(event, REACH_FARMING_DEPOSIT_CONTROL, environment, structure, 1000, 0);
        registerTest(event, REACH_FARMING_DEPOSIT_BETWEEN_SOLIDS, environment, structure, 1000, 0);
        registerTest(event, REACH_FARMING_DEPOSIT_WALL_FRONT, environment, structure, 1000, 0);
        registerTest(event, REACH_FARMING_DEPOSIT_WALL_BOTTOM, environment, structure, 1000, 0);
        registerTest(event, REACH_FARMING_DEPOSIT_WALL_MIDDLE, environment, structure, 1000, 0);
        registerTest(event, REACH_FARMING_DEPOSIT_WALL_TOP, environment, structure, 1000, 0);
        registerTest(event, FARMING_HARVEST_AND_REPLANT, environment, structure, 4800, 0);
        registerTest(event, STACKED_FARM_VOLUME_COVERS_EVERY_LAYER, environment, structure, 40, 0);
        registerTest(event, FARMING_DEPOSIT_FULL_INVENTORY, environment, structure, 800, 0);
        registerTest(event, FARMING_DEPOSIT_SKIPS_FULL_CHEST, environment, structure, 800, 0);
        registerTest(event, FARMING_RESTOCK_AND_PLANT, environment, structure, 800, 0);
        registerTest(event, FARMING_RESTOCK_AND_PLANT_WITH_HOE, environment, structure, 800, 0);
        registerTest(event, FARMING_TILLS_THEN_RESTOCKS_AND_PLANTS, environment, structure, 1200, 0);
        registerTest(event, FARMING_CLEARS_GRASS_THEN_TILLS_AND_PLANTS, environment, structure, 1200, 0);
        registerTest(event, FARMING_ENABLING_TILL_AFTER_IDLE_STARTS_TILLING, environment, structure, 1200, 0);
        registerTest(event, FARMING_STACKED_PLANT_KEEPS_BASE, environment, structure, 800, 0);
        registerTest(event, FARMING_GOURD_HARVEST_KEEPS_STEM, environment, structure, 800, 0);
        registerTest(event, FARMING_BERRY_BUSH_RESETS, environment, structure, 800, 0);
        registerTest(event, FARMING_TILLS_DIRT_WITH_HOE, environment, structure, 800, 0);
        registerTest(event, FARMING_TILL_WITHOUT_HOE_REPORTS_MISSING_TOOL, environment, structure, 800, 0);
        registerTest(event, FARMING_PLANTING_WITHOUT_SEEDS_REPORTS_NEEDS_SUPPLIES, environment, structure, 800, 0);
        registerTest(event, FARMING_BONEMEAL_GROWS_CROPS, environment, structure, 800, 0);
        registerTest(event, FARMING_TWO_GOLEMS_SHARE_FIELD, environment, structure, 2400, 0);
        registerTest(event, FARMING_TASK_SHOWS_HARVEST, environment, structure, 800, 0);
        registerTest(event, FARMING_AXIOM_ROUND_TRIPS, environment, structure, 40, 0);
        registerTest(event, FARMING_FIELD_MEMORY_PRUNES_STALE_SPOTS, environment, structure, 800, 0);
        registerTest(event, FARMING_CLEARS_OBSTRUCTIONS_FOR_PLANTING, environment, structure, 800, 0);
        registerTest(event, FARMING_OBSTRUCTIONS_STAY_WHEN_OPTION_OFF, environment, structure, 400, 0);
    }

    private static void registerLumberjackTests(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment, Identifier structure) {
        registerTest(event, REACH_LUMBERJACK_RESTOCK_CONTROL, environment, structure, 1000, 0);
        registerTest(event, REACH_LUMBERJACK_RESTOCK_BETWEEN_SOLIDS, environment, structure, 1000, 0);
        registerTest(event, REACH_LUMBERJACK_RESTOCK_WALL_FRONT, environment, structure, 1000, 0);
        registerTest(event, REACH_LUMBERJACK_RESTOCK_WALL_BOTTOM, environment, structure, 1000, 0);
        registerTest(event, REACH_LUMBERJACK_RESTOCK_WALL_MIDDLE, environment, structure, 1000, 0);
        registerTest(event, REACH_LUMBERJACK_RESTOCK_WALL_TOP, environment, structure, 1000, 0);
        registerTest(event, REACH_LUMBERJACK_DEPOSIT_CONTROL, environment, structure, 1000, 0);
        registerTest(event, REACH_LUMBERJACK_DEPOSIT_BETWEEN_SOLIDS, environment, structure, 1000, 0);
        registerTest(event, REACH_LUMBERJACK_DEPOSIT_WALL_FRONT, environment, structure, 1000, 0);
        registerTest(event, REACH_LUMBERJACK_DEPOSIT_WALL_BOTTOM, environment, structure, 1000, 0);
        registerTest(event, REACH_LUMBERJACK_DEPOSIT_WALL_MIDDLE, environment, structure, 1000, 0);
        registerTest(event, REACH_LUMBERJACK_DEPOSIT_WALL_TOP, environment, structure, 1000, 0);
        registerTest(event, LUMBERJACK_FELLS_NATURAL_TREE, environment, structure, 800, 0);
        registerTest(event, LUMBERJACK_AXE_BREAKING_STOPS_FELLING, environment, structure, 800, 0);
        registerTest(event, LUMBERJACK_FELLING_CHARGES_ONE_USE_PER_LOG, environment, structure, 800, 0);
        registerTest(event, LUMBERJACK_REPLANTS_SAPLING, environment, structure, 800, 0);
        registerTest(event, LUMBERJACK_IGNORES_PLAYER_LEAVES, environment, structure, 400, 0);
        registerTest(event, LUMBERJACK_IGNORES_BARE_LOG_PILLAR, environment, structure, 400, 0);
        registerTest(event, LUMBERJACK_IGNORES_WALL_TOUCHING_NATURAL_LEAVES, environment, structure, 400, 0);
        registerTest(event, LUMBERJACK_FELLS_2X2_AND_REPLANTS_FOUR, environment, structure, 800, 0);
        registerTest(event, LUMBERJACK_TALLER_THAN_ZONE, environment, structure, 800, 0);
        registerTest(event, LUMBERJACK_IGNORES_STUMP_OUTSIDE_FOOTPRINT, environment, structure, 800, 0);
        registerTest(event, LUMBERJACK_FELLS_TREE_ENCLOSED_BY_LOW_LEAVES, environment, structure, 800, 0);
        registerTest(event, LUMBERJACK_PERSISTENT_LEAVES_ARE_NOT_CLEARED, environment, structure, 400, 0);
        registerTest(event, LUMBERJACK_CLEAR_LEAVES_OFF_KEEPS_LEAVES, environment, structure, 400, 0);
        registerTest(event, LUMBERJACK_FELLS_BUSH_FROM_FAR_SIDE_THROUGH_GAP, environment, structure, 800, 0);
        registerTest(event, LUMBERJACK_FELLS_TREE_AROUND_UNREACHABLE_OPENING, environment, structure, 800, 0);
        registerTest(event, LUMBERJACK_GOLEM_ON_LEAVES_COMES_DOWN, environment, structure, 800, 0);
        registerTest(event, LUMBERJACK_FELLS_JUNGLE_BUSH, environment, structure, 1200, 0);
        registerTest(event, LUMBERJACK_FELLS_GROWN_OAK, environment, structure, 1200, 0);
        registerTest(event, LUMBERJACK_FELLS_GROWN_FANCY_OAK, environment, structure, 1200, 0);
        registerTest(event, LUMBERJACK_FELLS_GROWN_SPRUCE, environment, structure, 1200, 0);
        registerTest(event, LUMBERJACK_CARVES_ON_OWN_SIDE, environment, structure, 800, 0);
        registerTest(event, LUMBERJACK_MISSING_AXE_REPORTS_STATUS, environment, structure, 400, 0);
        registerTest(event, LUMBERJACK_RESTOCKS_SAPLINGS_FROM_SUPPLY, environment, structure, 800, 0);
        registerTest(event, LUMBERJACK_BACK_SLOT_HOLDS_TOOL, environment, structure, 800, 0);
        registerTest(event, LUMBERJACK_DETECTOR_FINDS_DIAGONAL_BRANCHES, environment, structure, 40, 0);
        registerTest(event, LUMBERJACK_AXIOM_ROUND_TRIPS, environment, structure, 40, 0);
        registerTest(event, LUMBERJACK_BREAK_TICKS_FOLLOW_THE_TOOL, environment, structure, 40, 0);
        registerTest(event, LUMBERJACK_BONEMEAL_GROWS_SAPLING, environment, structure, 800, 0);
        registerTest(event, LUMBERJACK_BONEMEAL_OFF_LEAVES_SAPLING, environment, structure, 400, 0);
        registerTest(event, LUMBERJACK_RESTOCKS_BONEMEAL_FROM_SUPPLY, environment, structure, 800, 0);
        registerTest(event, LUMBERJACK_RESTOCKS_BONEMEAL_WITH_AXE, environment, structure, 800, 0);
        registerTest(event, LUMBERJACK_STALLED_SAPLING_STOPS_BONEMEAL, environment, structure, 1000, 0);
        registerTest(event, LUMBERJACK_CARVING_LEAF_DROPS_DO_NOT_STALL_FELLING, environment, structure, 800, 0);
        registerTest(event, LUMBERJACK_STRAY_ITEMS_DO_NOT_INTERRUPT_FELLING, environment, structure, 800, 0);
    }

    private static void registerCraftingTests(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment, Identifier structure) {
        registerTest(event, CRAFT_KEEP_TORCHES_ONE_GOLEM_ONE_CHEST, environment, structure, 2400, 0);
        registerTest(event, ORDER_AMOUNT_ROUNDS_TO_CRAFTS, environment, structure, 40, 0);
        registerTest(event, ORDER_PLACING_NEEDS_RECIPE_AND_ROOM, environment, structure, 40, 0);
        registerTest(event, ORDER_MOVE_TO_TOP_AND_CANCEL, environment, structure, 40, 0);
        registerTest(event, ORDER_CLAIMS_TAKE_THEIR_SHARE, environment, structure, 40, 0);
        registerTest(event, ORDER_STATE_NAMES_THE_REASON, environment, structure, 40, 0);
        registerTest(event, ORDER_DISCONNECT_RELEASES_CLAIM, environment, structure, 40, 0);
        registerTest(event, ORDER_FINISHED_LEAVE_OPEN_LIST, environment, structure, 40, 0);
        registerTest(event, ORDER_CANCEL_RETURNS_THE_POUCH, environment, structure, 2400, 0);
        registerTest(event, ORDER_RUN_DELIVERS_EXACTLY, environment, structure, 2400, 0);
        registerTest(event, QUERY_CRAFTABLE_COUNTS_STEP, environment, structure, 40, 0);
        registerTest(event, QUERY_ACTIVE_ORDERS_AND_PREVIEW, environment, structure, 40, 0);
        registerTest(event, QUERY_STANDING_ORDERS, environment, structure, 40, 0);
        registerTest(event, CANDIDATE_TABLETLESS_SECOND_AND_FIFTH, environment, structure, 2400, 0);
        registerTest(event, CANDIDATE_OWN_TABLET_ORDERS_SHELF, environment, structure, 2400, 0);
        registerTest(event, CANDIDATE_FIRST_ORDER_DOES_NOT_BLOCK, environment, structure, 2400, 0);
        registerTest(event, STORAGE_DISCONNECT_KEEPS_GROUP, environment, structure, 40, 0);
        registerTest(event, STORAGE_BOARD_BREAK_KEEPS_GROUP, environment, structure, 40, 0);
        registerTest(event, PICKUP_ORDER_RUN_TRIMMED, environment, structure, 2400, 0);
        registerTest(event, PICKUP_STOCK_RUN_ENDS, environment, structure, 2400, 0);
        registerTest(event, ORDER_DELIVERS_INTO_CATCH_ALL, environment, structure, 2400, 0);
        registerTest(event, PREVIEW_INGREDIENTS_SURPLUS, environment, structure, 40, 0);
        registerTest(event, ORDER_WAITING_INGREDIENTS, environment, structure, 40, 0);
        registerTest(event, ORDER_FULL_NO_ROOM, environment, structure, 40, 0);
        registerTest(event, COUNTS_ANY_VIEWER, environment, structure, 400, 0);
        registerTest(event, CONSERVE_BOARD_BREAK, environment, structure, 600, 0);
        registerTest(event, CONSERVE_SAVE_LOAD, environment, structure, 600, 0);
        registerTest(event, SHELF_BREAK_NINE_TABLETS, environment, structure, 200, 0);
        registerTest(event, SHELF_UPDATE_TAG_ROUND_TRIPS, environment, structure, 40, 0);
        registerTest(event, SHELF_SAME_COUNT_SWAP_SENDS_UPDATE, environment, structure, 40, 0);
        registerTest(event, SHELF_TABLETS_FILL_THEIR_SLOTS, environment, structure, 40, 0);
        registerTest(event, SHELF_TABLETS_FACE_OUT, environment, structure, 40, 0);
        registerTest(event, SHELF_CREATIVE_KEEPS_HAND, environment, structure, 200, 0);
        registerTest(event, SHELF_PASSES_ON_STACK, environment, structure, 200, 0);
        registerTest(event, SHELF_FULL_INVENTORY_DROPS, environment, structure, 200, 0);
        registerTest(event, DELIVERY_WAITS_FOR_ROOM, environment, structure, 400, 0);
        registerTest(event, ORDER_ONLY_STORAGE_GOLEM, environment, structure, 200, 0);
        registerTest(event, SECOND_RECIPE_INGREDIENTS, environment, structure, 400, 0);
        registerTest(event, COUNTS_PAUSE_THEN_RESCAN, environment, structure, 200, 0);
        registerTest(event, COUNTS_UNREACHABLE, environment, structure, 200, 0);
        registerTest(event, RELEASE_JOB_CHANGE, environment, structure, 500, 0);
        registerTest(event, RELEASE_AXIOM_REMOVAL, environment, structure, 500, 0);
        registerTest(event, CONSERVATION_GOLEM_DEATH, environment, structure, 500, 0);
        registerTest(event, SELECTION_BOARD_CLICK, environment, structure, 40, 0);
        registerTest(event, ACTION_ORDER_TARGET, environment, structure, 40, 0);
        registerTest(event, ACTION_OWNER_ONLY, environment, structure, 40, 0);
        registerTest(event, ACTION_FAVOURITES, environment, structure, 40, 0);
        registerTest(event, ACTION_STALE_AND_REACH, environment, structure, 60, 0);
        registerTest(event, ACTION_STANDING_AMOUNT, environment, structure, 40, 0);
        registerTest(event, STATE_FULL_TARGET, environment, structure, 400, 0);
        registerTest(event, STATE_SHELF_CACHE, environment, structure, 40, 0);
        registerTest(event, MENU_VIEWER, environment, structure, 60, 0);
        registerTest(event, MENU_REACH, environment, structure, 60, 0);
        registerTest(event, MENU_SNAPSHOT, environment, structure, 60, 0);
        registerTest(event, MENU_UNCHANGED_SENT_ONCE, environment, structure, 60, 0);
        registerTest(event, MENU_NEW_AND_CANCELLED_SHOW_AT_ONCE, environment, structure, 60, 0);
        registerTest(event, MENU_ROWS_MARK_TO_PLAYER, environment, structure, 60, 0);
        registerTest(event, MENU_CACHED_SHOWS_NEW_ORDER, environment, structure, 60, 0);
        registerTest(event, MENU_FINISHED_ORDER_NOT_LISTED, environment, structure, 60, 0);
        registerTest(event, MENU_MOVE_TO_TOP_REORDERS_THE_LIST, environment, structure, 60, 0);
        registerTest(event, SELECTION_NEEDS_A_HAND, environment, structure, 60, 0);
        registerTest(event, BOARD_LAYOUT_CONTENT, environment, structure, 20, 0);
        registerTest(event, BOARD_LAYOUT_OVERLAP, environment, structure, 20, 0);
        registerTest(event, BOARD_LAYOUT_CELLS, environment, structure, 20, 0);
        registerTest(event, BOARD_LAYOUT_SCROLL, environment, structure, 20, 0);
        registerTest(event, BOARD_LAYOUT_GRID_ROWS, environment, structure, 20, 0);
        registerTest(event, BOARD_LAYOUT_ROW_CONTENTS, environment, structure, 20, 0);
        registerTest(event, BOARD_LAYOUT_SCROLL_BARS, environment, structure, 20, 0);
        registerTest(event, BOARD_LAYOUT_STATUS, environment, structure, 20, 0);
        registerTest(event, BOARD_LAYOUT_PREVIEW, environment, structure, 20, 0);
        registerTest(event, BOARD_LAYOUT_PREVIEW_REQUESTS, environment, structure, 20, 0);
        registerTest(event, BOARD_LAYOUT_ACCEPTANCE_OLDER_IDENTICAL, environment, structure, 20, 0);
        registerTest(event, BOARD_LAYOUT_ACCEPTANCE_NEW, environment, structure, 20, 0);
        registerTest(event, BOARD_LAYOUT_QUEUE_SCROLL_NO_RECORDS, environment, structure, 20, 0);
        registerTest(event, BOARD_LAYOUT_QUEUE_SCROLL_WITH_RECORDS, environment, structure, 20, 0);
        registerTest(event, BOARD_LAYOUT_PAGE_STATES, environment, structure, 20, 0);
        registerTest(event, BOARD_LAYOUT_CHOICE_SWITCH, environment, structure, 20, 0);
        registerTest(event, BOARD_LAYOUT_INGREDIENT_OVERFLOW, environment, structure, 20, 0);
        registerTest(event, BOARD_PICK_SERVER_CHECKS, environment, structure, 20, 0);
        registerTest(event, BOARD_PICK_AIMING, environment, structure, 20, 0);
        registerTest(event, BOARD_PICK_MARKER_ROW, environment, structure, 20, 0);
        registerTest(event, BOARD_PICK_HIGHLIGHTS, environment, structure, 20, 0);
        registerTest(event, BOARD_PICK_CODECS, environment, structure, 20, 0);
        registerTest(event, BOARD_PICK_FEEDBACK, environment, structure, 20, 0);
        registerTest(event, BOARD_PICK_DOUBLE_CHEST, environment, structure, 20, 0);
        registerTest(event, BOARD_PICK_DOUBLE_CHEST_BOX, environment, structure, 20, 0);
        registerTest(event, BOARD_PICK_FAR_UNLOADED_BOARD, environment, structure, 20, 0);
        registerTest(event, BOARD_PICK_FRESH_TIME, environment, structure, 20, 0);
        registerTest(event, BOARD_PICK_CLEAR_SNAPSHOT, environment, structure, 20, 0);
        registerTest(event, BOARD_PICK_APPLY_ACCEPTED, environment, structure, 20, 0);
        registerTest(event, BOARD_INSET_CONTRAST, environment, structure, 20, 0);
        registerTest(event, GOLEM_TRANSLATION_KEYS_PRESENT, environment, structure, 20, 0);
        registerTest(event, BOARD_FONT_LABELS, environment, structure, 20, 0);
        registerTest(event, SELECTION_ONLY_HOLDERS, environment, structure, 40, 0);
        registerTest(event, SELECTION_BOARD_WITHOUT_WORKSHOP, environment, structure, 40, 0);
        registerTest(event, SELECTION_HIGHLIGHT_CONTENTS, environment, structure, 40, 0);
        registerTest(event, SELECTION_SHOWN_WHEN_STYLUS_COMES_INTO_HAND, environment, structure, 40, 0);
        registerTest(event, SELECTION_FOLLOWS_THE_STYLUS_IN_HAND, environment, structure, 40, 0);
        registerTest(event, SELECTION_SENT_AGAIN_AFTER_RELOG, environment, structure, 40, 0);
        registerTest(event, SELECTION_CLEARS_WHEN_WORKSHOP_IS_GONE, environment, structure, 40, 0);
        registerTest(event, SELECTION_HIGHLIGHT_ONLY_IN_BOARD_DIMENSION, environment, structure, 40, 0);
        registerTest(event, SELECTION_BOARD_HINTS_MATCH_CLICK, environment, structure, 40, 0);
        registerTest(event, SELECTION_GOLEM_SHOWS_WORKSHOP, environment, structure, 40, 0);
        registerTest(event, SELECTION_NON_OWNER_DENIED, environment, structure, 40, 0);
        registerTest(event, SELECTION_GOLEM_OVERRIDES_STALE_BOARD, environment, structure, 40, 0);
        registerTest(event, SELECTION_CHANGES_UPDATE_HIGHLIGHT, environment, structure, 40, 0);
        registerTest(event, SIDE_SNEAK_CYCLES, environment, structure, 40, 0);
        registerTest(event, SIDE_PLAIN_UNLINKS, environment, structure, 40, 0);
        registerTest(event, SIDE_NON_OWNER, environment, structure, 40, 0);
        registerTest(event, SIDE_BOARD_SENT, environment, structure, 40, 0);
        registerTest(event, SIDE_CLIENT_LOOKUP, environment, structure, 40, 0);
        registerTest(event, BOARD_MACHINE_ROW, environment, structure, 40, 0);
        registerTest(event, BOARD_CLEAR_WITHOUT_BATCH, environment, structure, 40, 0);
        registerTest(event, SIDE_HINT_FONT, environment, structure, 40, 0);
        registerTest(event, CRAFT_KEEP_TORCHES_ONE_GOLEM_TWO_CHESTS, environment, structure, 2400, 0);
        registerTest(event, CRAFT_TAG_INGREDIENT_ACCEPTS_ANY_PLANKS, environment, structure, 1200, 0);
        registerTest(event, CRAFT_BUCKET_REMAINDERS_RETURN_TO_STORAGE, environment, structure, 2400, 0);
        registerTest(event, CRAFT_TWO_SHARING_GOLEMS_NEVER_OVERSHOOT, environment, structure, 4600, 0);
        registerTest(event, CRAFT_SURPLUS_INGOT_BLOCK_SETTLES, environment, structure, 4600, 0);
        registerTest(event, CRAFT_SURPLUS_NEVER_TAKES_BELOW_STOCK, environment, structure, 4600, 0);
        registerTest(event, CRAFT_DENY_LIST_KEEPS_NOTHING, environment, structure, 400, 0);
        registerTest(event, CRAFT_SUPPLY_TARGET_IS_IGNORED, environment, structure, 400, 0);
        registerTest(event, CRAFT_STUCK_NO_RECIPE, environment, structure, 400, 0);
        registerTest(event, CRAFT_STUCK_RECIPE_GONE, environment, structure, 400, 0);
        registerTest(event, CRAFT_STUCK_NO_TARGET, environment, structure, 400, 0);
        registerTest(event, CRAFT_STUCK_MISSING_INGREDIENT, environment, structure, 600, 0);
        registerTest(event, CRAFT_STUCK_MISSING_INGREDIENT_NAMES_THE_ITEM, environment, structure, 600, 0);
        registerTest(event, CRAFT_TABLET_RESULT_FOLLOWS_THE_TABLET, environment, structure, 40, 0);
        registerTest(event, CRAFT_MISSING_INGREDIENT_DESCRIPTION_NAMES_ITEMS, environment, structure, 40, 0);
        registerTest(event, TABLET_SLOT_GOLEM_CONSERVES_TABLETS, environment, structure, 40, 0);
        registerTest(event, TABLET_SLOT_LOCKED_CONSERVES_TABLETS, environment, structure, 40, 0);
        registerTest(event, CRAFT_STUCK_NO_ROOM, environment, structure, 800, 0);
        registerTest(event, CRAFT_CONTAINER_BROKEN_MID_RUN_CONSERVES, environment, structure, 800, 0);
        registerTest(event, CRAFT_STORAGE_GOLEM_DOES_NOT_CARRY_STOCK_OUT, environment, structure, 1000, 0);
        registerTest(event, CRAFT_SAVE_LOAD_KEEPS_RUN_IN_EVERY_STAGE, environment, structure, 200, 0);
        registerTest(event, CRAFT_PICKUP_RESTORE_CARRIES_STATE, environment, structure, 100, 0);
        registerTest(event, CRAFT_DEATH_DROPS_TABLET_AND_POUCH, environment, structure, 100, 0);
        registerTest(event, CRAFT_TABLET_SWAP_KEEPS_POUCH_UNTIL_WALKED_BACK, environment, structure, 600, 0);
        registerTest(event, CRAFT_TABLET_SWAP_ACCEPTED_WITHOUT_STORAGE, environment, structure, 100, 0);
        registerTest(event, CRAFT_CAKE_STOCK_OF_FOUR_FINISHES, environment, structure, 6000, 0);
        registerTest(event, CRAFT_IRON_BLOCK_STOCK_OF_SIXTY_FOUR_FINISHES, environment, structure, 12000, 0);
        registerTest(event, CRAFT_NO_WALKING_WITHOUT_COAL, environment, structure, 500, 0);
        registerTest(event, CRAFT_CRAFTING_GOLEM_AT_CHEST_DOES_NOT_BLOCK_SECOND, environment, structure, 4000, 0);
        registerTest(event, TABLET_WRITE_NEEDS_STYLUS, environment, structure, 40, 0);
        registerTest(event, TABLET_WRITE_RESOLVES_THE_RECIPE, environment, structure, 40, 0);
        registerTest(event, TABLET_CLEAR_BLANKS_AND_STACKS, environment, structure, 40, 0);
        registerTest(event, TABLET_WRITE_CHANGES_ONE_OF_A_STACK, environment, structure, 40, 0);
        registerTest(event, TABLET_WRITE_KEEPS_THE_WRITTEN_TABLET_BOUND, environment, structure, 40, 0);
        registerTest(event, TABLET_WRITE_KEEPS_THE_TABLET_WITH_A_FULL_INVENTORY, environment, structure, 40, 0);
        registerTest(event, TABLET_LOCK_REFUSES_MOVES_OF_THE_TABLET, environment, structure, 40, 0);
        registerTest(event, TABLET_LAYOUT_FITS_THE_SCREEN, environment, structure, 40, 0);
        registerTest(event, TABLET_STATUS_TELLS_BLANK_FROM_MAKES_NOTHING, environment, structure, 40, 0);
        registerTest(event, TABLET_WRITE_IGNORES_A_STALE_SLOT, environment, structure, 40, 0);
        registerTest(event, CRAFT_TABLET_SLOT_TAKES_OUT_AND_ENDS_RUN, environment, structure, 40, 0);
        registerTest(event, CRAFT_TABLET_SLOT_PUT_IN_REPLACES, environment, structure, 40, 0);
        registerTest(event, CRAFT_TABLET_RETRIEVABLE_WITHOUT_AXIOM, environment, structure, 40, 0);
        registerTest(event, CRAFT_COUNT_MISMATCH_PICK_IS_MISSING_NOT_GONE, environment, structure, 40, 0);
        registerTest(event, CRAFT_SPECIAL_RECIPE_CELL_MATCHES_COMPONENTS, environment, structure, 40, 0);
        registerTest(event, CRAFT_PICK_BACKTRACKS_OVERLAPPING_CELLS, environment, structure, 40, 0);
        registerTest(event, CRAFT_PICK_FAILURE_LEAVES_POOL_UNCHANGED, environment, structure, 40, 0);
        registerTest(event, CRAFT_POOL_LEAVES_OUT_THE_RUNS_RESULTS, environment, structure, 40, 0);
        registerTest(event, CODEC_SHARED_STORAGE_WITH_CLAIM_ROUND_TRIPS, environment, structure, 40, 0);
        registerTest(event, CODEC_CRAFT_CLAIM_WITH_EMPTY_RESULT_ROUND_TRIPS, environment, structure, 40, 0);
        registerTest(event, CODEC_CRAFT_CLAIM_REMAINING_BEYOND_RANGE_ROUND_TRIPS, environment, structure, 40, 0);
        registerTest(event, CODEC_CRAFT_POUCH_ROUND_TRIPS, environment, structure, 40, 0);
        registerTest(event, CODEC_CRAFT_RUN_ROUND_TRIPS, environment, structure, 40, 0);
        registerTest(event, CODEC_CRAFT_PURPOSE_KEEPS_CONTAINER, environment, structure, 40, 0);
        registerTest(event, CODEC_CRAFT_RUN_ROUND_TRIPS_EXTREMES, environment, structure, 40, 0);
        registerTest(event, CODEC_ORDER_PURPOSE_AND_CLAIM, environment, structure, 40, 0);
        registerTest(event, CODEC_TABLET_RECIPE_ROUND_TRIPS, environment, structure, 40, 0);
        registerTest(event, CODEC_GOLEM_STORAGE_WITH_BLANK_TABLET_ROUND_TRIPS, environment, structure, 40, 0);
        registerTest(event, CRAFT_STOCK_STATE_DISTINGUISHES_PAUSED_FROM_GONE, environment, structure, 40, 0);
        registerTest(event, CRAFT_DELIVER_WITHOUT_CONTAINER_REPORTS_UNREACHABLE, environment, structure, 200, 0);
        registerTest(event, CRAFT_AXIOM_REMOVAL_ENDS_RUN_KEEPS_ITEMS, environment, structure, 100, 0);
        registerTest(event, CRAFT_CLAIMS_FOLLOW_RUN_AND_MEMBERSHIP, environment, structure, 100, 0);
        registerTest(event, CRAFT_GOLEM_STORAGE_REJECTS_BROKEN_RUN, environment, structure, 40, 0);
        registerTest(event, CRAFT_STOCK_FOLLOWS_ITS_ENTRY, environment, structure, 40, 0);
        registerTest(event, CRAFT_POUCH_MERGES_AND_HOLDS_NINE_STACKS, environment, structure, 40, 0);
    }

    private static void registerStorageTests(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment, Identifier structure) {
        registerTest(event, STORAGE_SORTS_INTO_SORTED_CONTAINER, environment, structure, 600, 0);
        registerTest(event, STORAGE_LEAVES_UNMATCHED_ITEMS, environment, structure, 600, 0);
        registerTest(event, STORAGE_EMPTY_SORTED_TAKES_NOTHING, environment, structure, 300, 0);
        registerTest(event, STORAGE_FULL_SORTED_LEAVES_ITEMS, environment, structure, 300, 0);
        registerTest(event, STORAGE_DOUBLE_CHEST_HALVES_STAY_ONE_CONTAINER, environment, structure, 300, 0);
        registerTest(event, STORAGE_DOUBLE_CHEST_BOTH_HALVES_LINKED_DOES_NOT_LOOP, environment, structure, 500, 0);
        registerTest(event, STORAGE_TWO_GOLEMS_KEEP_EVERY_ITEM, environment, structure, 600, 0);
        registerTest(event, STORAGE_RETURNS_UNSORTED_CARRY_TO_CATCH_ALL, environment, structure, 400, 0);
        registerTest(event, SEAL_SORTED_ACCEPTS_MATCHING_WHEN_EMPTY, environment, structure, 600, 0);
        registerTest(event, SEAL_SORTED_REJECTS_NON_MATCHING, environment, structure, 600, 0);
        registerTest(event, SEAL_MISPLACED_MOVES_TO_CATCH_ALL, environment, structure, 600, 0);
        registerTest(event, SEAL_MISPLACED_MOVES_TO_MATCHING_SEALED_HOME, environment, structure, 700, 0);
        registerTest(event, SEAL_MISPLACED_STAYS_WITHOUT_DESTINATION, environment, structure, 600, 0);
        registerTest(event, SEAL_DOUBLE_CHEST_HALVES_COMBINE_WITH_ANY, environment, structure, 700, 0);
        registerTest(event, SEAL_TWO_MATCHING_SEALED_CONTAINERS_DO_NOT_LOOP, environment, structure, 800, 0);
        registerTest(event, SEAL_UNCONFIGURED_DOES_NOT_FILTER, environment, structure, 600, 0);
        registerTest(event, SEAL_CATCH_ALL_SEAL_IS_LABEL_ONLY, environment, structure, 600, 0);
        registerTest(event, SEAL_POPS_OFF_WHEN_SUPPORT_LOSES_HANDLER, environment, structure, 100, 0);
        registerTest(event, SEAL_BREAK_KEEPS_CONFIG_ON_ITEM, environment, structure, 100, 0);
        registerTest(event, SEAL_DEFAULT_DROP_STACKS, environment, structure, 100, 0);
        registerTest(event, SEAL_PLACEMENT_RESTORES_CONFIG, environment, structure, 100, 0);
        registerTest(event, SEAL_CLICK_OPENS_SINGLE_CHEST, environment, structure, 100, 0);
        registerTest(event, SEAL_CLICK_OPENS_DOUBLE_CHEST, environment, structure, 100, 0);
        registerTest(event, SEAL_COMPONENT_OPTION_IS_RESPECTED, environment, structure, 100, 0);
        registerTest(event, SEAL_DENY_ADMITS_ONLY_UNLISTED, environment, structure, 100, 0);
        registerTest(event, SEAL_ITEMS_DENY_ADMITS_ONLY_LISTED, environment, structure, 100, 0);
        registerTest(event, SEAL_CHOOSER_MATCHING_FILLS_AND_ENDS, environment, structure, 100, 0);
        registerTest(event, SEAL_CHOOSER_MESSAGE_FOLLOWS_THE_MATCHES, environment, structure, 100, 0);
        registerTest(event, SEAL_CHOOSER_MESSAGE_IS_DRAWN_ALONE, environment, structure, 100, 0);
        registerTest(event, SEAL_ICONS_ARE_FLAT_AND_FACE_OUT_ON_EVERY_FACING, environment, structure, 100, 0);
        registerTest(event, SEAL_ICONS_FIT_THE_RECESS_WITH_AND_WITHOUT_MORE, environment, structure, 100, 0);
        registerTest(event, SEAL_BLOCK_PICTURE_IS_THE_INVENTORY_PICTURE, environment, structure, 100, 0);
        registerTest(event, SEAL_FLAT_ITEM_TEXTURE_TOP_LEFT_IS_TOP_LEFT, environment, structure, 100, 0);
        registerTest(event, SEAL_ICON_DEPTH_STAYS_IN_THE_RECESS, environment, structure, 100, 0);
        registerTest(event, SEAL_PHIAL_LAYERS_KEEP_THEIR_GAP_IN_THE_WORLD, environment, structure, 100, 0);
        registerTest(event, SEAL_SHIFT_VIEW_IS_OFF_ONLY_INSIDE_ITS_SCOPE, environment, structure, 100, 0);
        registerTest(event, SEAL_KEY_ROUTING_KEEPS_TYPING_IN_THE_SEARCH, environment, structure, 100, 0);
        registerTest(event, SEAL_UNCONFIGURED_MODES_COUNT_AS_CONTENTS, environment, structure, 100, 0);
        registerTest(event, SEAL_DISPLAY_SHOWS_FIRST_KINDS_OF_CONTENTS, environment, structure, 200, 0);
        registerTest(event, SEAL_INVERTED_BADGE_FOLLOWS_DENY_MODE, environment, structure, 200, 0);
        registerTest(event, SEAL_INVERTED_BADGE_NOT_FOR_EMPTY_OR_ATTRIBUTES, environment, structure, 200, 0);
        registerTest(event, SEAL_MORE_AND_BADGE_CHANGE_IN_ONE_UPDATE, environment, structure, 200, 0);
        registerTest(event, SEAL_BADGE_IS_SET_ON_UNCHANGED_DISPLAY, environment, structure, 200, 0);
        registerTest(event, SEAL_DISPLAY_FOLLOWS_ENTRIES, environment, structure, 200, 0);
        registerTest(event, SEAL_DISPLAY_FOLLOWS_CONTAINER_CHANGES, environment, structure, 300, 0);
        registerTest(event, SEAL_UPDATE_TAG_CARRIES_ONLY_DISPLAY, environment, structure, 100, 0);
        registerTest(event, SEAL_UPDATE_TAG_IS_NEVER_EMPTY, environment, structure, 100, 0);
        registerTest(event, SEAL_UPDATE_PACKET_CARRIES_ONLY_DISPLAY, environment, structure, 100, 0);
        registerTest(event, SEAL_UPDATE_PACKET_FOLLOWS_NEW_KIND_AND_CONFIG, environment, structure, 100, 0);
        registerTest(event, SEAL_UPDATE_PACKET_CLEARS_WHEN_EMPTIED, environment, structure, 100, 0);
        registerTest(event, SEAL_REFRESH_SENDS_ONLY_DISPLAY_CHANGES, environment, structure, 100, 0);
        registerTest(event, SEAL_HELD_EDITS_WRITE_THE_ITEM, environment, structure, 100, 0);
        registerTest(event, SEAL_HELD_CONFIG_CARRIED_ONTO_PLACEMENT, environment, structure, 100, 0);
        registerTest(event, SEAL_HELD_DEFAULT_STACKS_AGAIN, environment, structure, 100, 0);
        registerTest(event, SEAL_OPEN_DATA_ROUND_TRIPS, environment, structure, 100, 0);
        registerTest(event, SEAL_HELD_CLOSES_WHEN_STACK_IS_GONE, environment, structure, 100, 0);
        registerTest(event, SEAL_HELD_SLOT_IS_LOCKED, environment, structure, 100, 0);
        registerTest(event, SEAL_HELD_OFFHAND_SWAP_IS_REFUSED, environment, structure, 100, 0);
        registerTest(event, SEAL_HELD_PLAIN_USE_IS_PASSED, environment, structure, 100, 0);
        registerTest(event, SEAL_HELD_MENU_SHOWS_ITS_OWN_CONFIG, environment, structure, 100, 0);
        registerTest(event, SEAL_SNEAK_ON_PLACED_MAY_OPEN_SETTINGS, environment, structure, 100, 0);
        registerTest(event, SEAL_SNEAK_DENIED_BY_PROTECTION_OPENS_NOTHING, environment, structure, 100, 0);
        registerTest(event, SEAL_SNEAK_OFFHAND_OPENS_SETTINGS, environment, structure, 100, 0);
        registerTest(event, SEAL_SNEAK_OFFHAND_DENIED_OPENS_NOTHING, environment, structure, 100, 0);
        registerTest(event, SEAL_SNEAK_MAIN_HAND_ITEM_IS_UNAFFECTED, environment, structure, 100, 0);
        registerTest(event, SEAL_PLAIN_CLICK_OFFHAND_OPENS_CHEST, environment, structure, 100, 0);
        registerTest(event, SEAL_HELD_SNEAK_ON_GRASS_OPENS_SETTINGS, environment, structure, 100, 0);
        registerTest(event, SEAL_HELD_SNEAK_ON_CONTAINER_SIDE_PLACES_SEAL, environment, structure, 100, 0);
        registerTest(event, SEAL_HELD_SNEAK_ON_CONTAINER_TOP_DOES_NOT_OPEN, environment, structure, 100, 0);
        registerTest(event, SEAL_HELD_SNEAK_ON_OCCUPIED_CONTAINER_SIDE_DOES_NOT_OPEN, environment, structure, 100, 0);
        registerTest(event, SEAL_HELD_NOT_SNEAKING_ON_GRASS_DOES_NOT_OPEN, environment, structure, 100, 0);
        registerTest(event, SEAL_HELD_SNEAK_ON_PLACED_SEAL_IS_UNCHANGED, environment, structure, 100, 0);
        registerTest(event, SEAL_CONFIG_CODEC_ROUND_TRIP, environment, structure, 100, 0);
        registerTest(event, SEAL_MENU_EDITS_APPLY_ON_SERVER, environment, structure, 100, 0);
        registerTest(event, SEAL_MENU_REJECTS_INVALID_EDITS, environment, structure, 100, 0);
        registerTest(event, SEAL_MENU_REJECTS_INVALID_ATTRIBUTE_EDITS, environment, structure, 100, 0);
        registerTest(event, SEAL_ATTRIBUTE_SEAL_HAS_NO_BADGE, environment, structure, 100, 0);
        registerTest(event, SEAL_ATTRIBUTE_SORTED_ACCEPTS_MATCHING_RULES, environment, structure, 600, 0);
        registerTest(event, SEAL_CONVERSIONS_SWAP_KIND_WITH_FRESH_SEAL, environment, structure, 100, 0);
        registerTest(event, SEAL_MENU_REFUSES_FAR_PLAYER, environment, structure, 100, 0);
        registerTest(event, SEAL_MENU_ATTRIBUTE_RULES_ARE_THE_LIBRARYS_OWN, environment, structure, 100, 0);
        registerTest(event, SEAL_MENU_ENTRY_LIMIT_IS_EIGHTEEN, environment, structure, 100, 0);
        registerTest(event, SEAL_MENU_RULE_LIMIT_IS_SIXTEEN, environment, structure, 100, 0);
        registerTest(event, SEAL_DISPLAY_PICK_IS_ACCEPTED_WHEN_IT_PASSES, environment, structure, 100, 0);
        registerTest(event, SEAL_DISPLAY_PICK_IS_REJECTED_WHEN_IT_FAILS, environment, structure, 100, 0);
        registerTest(event, SEAL_DISPLAY_PICK_NEEDS_RULES, environment, structure, 100, 0);
        registerTest(event, SEAL_DISPLAY_IS_INDEPENDENT_OF_REFERENCE, environment, structure, 100, 0);
        registerTest(event, SEAL_DISPLAY_FALLS_BACK_AFTER_RULE_CHANGE, environment, structure, 100, 0);
        registerTest(event, SEAL_CLEAR_RULES_REMOVES_EVERY_RULE, environment, structure, 100, 0);
        registerTest(event, SEAL_DISPLAY_PAYLOAD_CARRIES_ONLY_THE_PICK, environment, structure, 100, 0);
        registerTest(event, SEAL_FRESH_STACKS_STACK, environment, structure, 100, 0);
        registerTest(event, SEAL_DISPLAY_MATCHING_COST, environment, structure, 600, 0);
        registerTest(event, SEAL_KEPT_SCROLLING_KEEPS_ITS_PLACE, environment, structure, 100, 0);
        registerTest(event, SEAL_ITEM_GRID_KEEPS_ITS_SCROLL, environment, structure, 100, 0);
        registerTest(event, SEAL_ITEM_GRID_PICKS_ON_DISPATCH, environment, structure, 100, 0);
        registerTest(event, SEAL_STYLUS_OUTCOMES_ON_BLOCKS, environment, structure, 100, 0);
        registerTest(event, SEAL_FORWARDED_CLICK_REACHES_CONTAINER, environment, structure, 100, 0);
        registerTest(event, SEAL_PROTECTION_AT_CONTAINER_STOPS_CLICK, environment, structure, 100, 0);
        registerTest(event, SEAL_UNPROTECTED_CLICK_OPENS_CHEST, environment, structure, 100, 0);
        registerTest(event, SEAL_COFFER_IS_FORWARD_TARGET, environment, structure, 100, 0);
        registerTest(event, SEAL_CONTENT_HAS_EQUAL_PADDING, environment, structure, 100, 0);
        registerTest(event, SEAL_SCREEN_FITS_THE_SMALLEST_GUI, environment, structure, 100, 0);
        registerTest(event, SEAL_PAGES_FIT_AND_DO_NOT_OVERLAP, environment, structure, 100, 0);
        registerTest(event, SEAL_TITLES_STOP_BEFORE_THEIR_BUTTONS, environment, structure, 100, 0);
        registerTest(event, SEAL_BOXES_KEEP_PADDING, environment, structure, 100, 0);
        registerTest(event, SEAL_ITEMS_COLUMN_IS_CENTRED_AND_STACKED, environment, structure, 100, 0);
        registerTest(event, SEAL_FONT_WIDTHS_MATCH_THE_DEFAULT_FONT, environment, structure, 100, 0);
        registerTest(event, SEAL_HELD_DISPLAY_WORDING_SAYS_ONCE_PLACED, environment, structure, 100, 0);
        registerTest(event, SEAL_LABELS_FIT_THEIR_BOXES_IN_ENGLISH, environment, structure, 100, 0);
        registerTest(event, SEAL_ATTRIBUTE_COLUMNS_FIT_THEIR_BUTTONS, environment, structure, 100, 0);
        registerTest(event, SEAL_COLUMNS_ARE_BALANCED_AND_READABLE, environment, structure, 100, 0);
        registerTest(event, SEAL_REFERENCE_PANEL_FITS, environment, structure, 100, 0);
        registerTest(event, SEAL_GRIDS_FILL_THEIR_PAGE, environment, structure, 100, 0);
        registerTest(event, SEAL_CHOOSER_PAGE_FITS, environment, structure, 100, 0);
        registerTest(event, SEAL_BUTTONS_FIT_THEIR_BOXES, environment, structure, 100, 0);
        registerTest(event, TAB_ICONS_OF_ANY_KIND_CENTRE_ALIKE, environment, structure, 100, 0);
        registerTest(event, SEAL_SPRITES_ARE_REGISTERED_AND_EXIST, environment, structure, 100, 0);
        registerTest(event, AMOUNT_FIELD_STEPS_AND_CLAMPS, environment, structure, 100, 0);
        registerTest(event, AMOUNT_FIELD_TYPED_RANGE, environment, structure, 100, 0);
        registerTest(event, SEAL_STYLUS_WITH_GOLEM_ACTS_ON_CONTAINER, environment, structure, 100, 0);
        registerTest(event, SEAL_STYLUS_REDIRECT_DENIED_LINKS_NOTHING, environment, structure, 100, 0);
        registerTest(event, SEAL_TOOLTIP_SHOWS_CONFIGURATION, environment, structure, 100, 0);
        registerTest(event, STORAGE_INTAKE_SORTS_INTO_SORTED_HOME, environment, structure, 600, 0);
        registerTest(event, STORAGE_MIXED_INTAKE_SORTS_EVERY_KIND, environment, structure, 1200, 0);
        registerTest(event, STORAGE_TWO_GOLEMS_SHARE_INTAKE, environment, structure, 3000, 0);
        registerTest(event, STORAGE_MISPLACED_STAYS_WITH_ONLY_INTAKE, environment, structure, 800, 0);
        registerTest(event, STORAGE_SEALED_COFFER_WALL_THREE_HIGH, environment, structure, 3000, 0);
        registerTest(event, STORAGE_INTAKE_FALLS_BACK_TO_CATCH_ALL, environment, structure, 600, 0);
        registerTest(event, STORAGE_INTAKE_STAYS_WITHOUT_DESTINATION, environment, structure, 400, 0);
        registerTest(event, STORAGE_NEVER_RETURNS_CARRY_TO_INTAKE, environment, structure, 600, 0);
        registerTest(event, STORAGE_INTAKE_RETURNS_CARRY_ONCE, environment, structure, 400, 0);
        registerTest(event, STORAGE_ERASE_REFUSED_WITHOUT_WORK_AREA, environment, structure, 20, 0);
        registerTest(event, STORAGE_REPORTS_NO_STORAGE, environment, structure, 60, 0);
        registerTest(event, STORAGE_CARRIES_ACROSS_AXIOM_REMOVAL, environment, structure, 40, 0);
        registerTest(event, STORAGE_DEATH_DROPS_EXTRA_STACKS, environment, structure, 60, 0);
        registerTest(event, STORAGE_SAP_WIDENS_CARRY_WITHOUT_DUPLICATING, environment, structure, 600, 0);
        registerTest(event, STORAGE_SAVE_LOAD_KEEPS_EXTRA_STACKS, environment, structure, 40, 0);
        registerTest(event, STORAGE_STYLUS_CYCLES_STORAGE_ROLES, environment, structure, 40, 0);
        registerTest(event, STORAGE_AXIOM_RECIPE_CHAIN, environment, structure, 40, 0);
        registerSharedStorageTests(event, environment, structure);
    }

    private static void registerSharedStorageTests(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment, Identifier structure) {
        registerTest(event, SHARED_JOIN_STORES_LINKS_ON_BOTH, environment, structure, 40, 0);
        registerTest(event, SHARED_EDIT_THROUGH_EITHER_MEMBER_APPLIES_TO_BOTH, environment, structure, 40, 0);
        registerTest(event, SHARED_THIRD_GOLEM_JOINS_THROUGH_ANY_MEMBER, environment, structure, 40, 0);
        registerTest(event, SHARED_DISCONNECT_KEEPS_A_COPY, environment, structure, 40, 0);
        registerTest(event, SHARED_MERGE_KEEPS_THE_SELECTED_MODES, environment, structure, 40, 0);
        registerTest(event, SHARED_REFUSES_GOLEM_WITHOUT_STORAGE, environment, structure, 40, 0);
        registerTest(event, SHARED_DEATH_OF_ONE_MEMBER_LEAVES_OTHERS, environment, structure, 60, 0);
        registerTest(event, SHARED_PICK_UP_AND_PLACE_KEEPS_MEMBERSHIP, environment, structure, 40, 0);
        registerTest(event, SHARED_SAVE_LOAD_KEEPS_MEMBERSHIP, environment, structure, 40, 0);
        registerTest(event, SHARED_AXIOM_REMOVAL_KEEPS_MEMBERSHIP, environment, structure, 40, 0);
        registerTest(event, SHARED_UNKNOWN_STORAGE_FALLS_BACK_TO_COPY, environment, structure, 40, 0);
        registerTest(event, SHARED_TWO_MEMBERS_EMPTY_ONE_CATCH_ALL, environment, structure, 800, 0);
        registerTest(event, SHARED_IMPRINT_PASTE_DISCONNECTS, environment, structure, 40, 0);
        registerTest(event, SHARED_STYLUS_SNEAK_REMOVES_STORAGE_LINK, environment, structure, 40, 0);
        registerTest(event, SHARED_MEMBER_COUNT_FOLLOWS_JOIN_LEAVE_DEATH_AND_PLACEMENT, environment, structure, 80, 0);
        registerTest(event, SHARED_EMPTY_STORAGE_IS_DELETED, environment, structure, 60, 0);
        registerTest(event, SHARED_PLACED_AFTER_DELETE_FALLS_BACK_TO_COPY, environment, structure, 60, 0);
        registerTest(event, SHARED_MENU_DATA_UPDATES_AFTER_EDIT_THROUGH_OTHER_MEMBER, environment, structure, 40, 0);
        registerTest(event, SHARED_LEAVE_BUTTON_ACTION, environment, structure, 40, 0);
        registerTest(event, SHARED_OTHER_DIMENSION_MEMBER_DOES_NOT_TOUCH_CONTAINERS, environment, structure, 40, 0);
        registerTest(event, RESERVATION_OF_DEAD_GOLEM_EXPIRES, environment, structure, 80, 0);
        registerTest(event, SHARED_STORAGE_CODEC_ROUND_TRIP, environment, structure, 40, 0);
        registerTest(event, REAL_PATH_USER_CASE, environment, structure, 900, 0);
        registerTest(event, REAL_PATH_LINKS_DURING_COOLDOWN, environment, structure, 900, 0);
        registerTest(event, REAL_PATH_FULL_CARRY, environment, structure, 900, 0);
        registerTest(event, REAL_PATH_RELOAD_AFTER_LINKS, environment, structure, 900, 0);
        registerTest(event, REAL_PATH_RELOAD_BEFORE_LINKS, environment, structure, 900, 0);
        registerTest(event, REAL_PATH_FAR_CONTAINERS, environment, structure, 900, 0);
        registerTest(event, REAL_PATH_ENCLOSED_CATCH_ALL, environment, structure, 900, 0);
        registerTest(event, REAL_PATH_NO_ANCHOR, environment, structure, 900, 0);
        registerTest(event, REAL_PATH_UNREACHABLE_MEMORY, environment, structure, 900, 0);
        registerTest(event, REAL_PATH_CLAY_COFFERS, environment, structure, 900, 0);
        registerTest(event, REAL_PATH_STALE_LINK_DIMENSION, environment, structure, 900, 0);
    }

    private static void registerLibationTests(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment, Identifier structure) {
        registerTest(event, LIBATION_SPOUT_OPENS_HOLE_IN_SLAB, environment, structure, 40, 0);
        registerTest(event, LIBATION_SPOUT_POPS_OFF_WHEN_HOST_IS_REMOVED, environment, structure, 40, 0);
        registerTest(event, LIBATION_SPOUT_IS_PLACED_OPEN, environment, structure, 40, 0);
        registerTest(event, LIBATION_SPOUT_CLOSES_FROM_REDSTONE, environment, structure, 40, 0);
        registerTest(event, LIBATION_SPOUT_REOPENS_WHEN_UNPOWERED, environment, structure, 40, 0);
        registerTest(event, LIBATION_HAND_OPENED_SPOUT_SURVIVES_NEIGHBOUR_UPDATE, environment, structure, 40, 0);
        registerTest(event, SLAB_SPOUT_PLACES_FROM_HAND, environment, structure, 40, 0);
        registerTest(event, TROUGH_DOES_NOT_TAKE_TAP, environment, structure, 40, 0);
        registerTest(event, NEMSET_TAKES_IDENTICAL_CHAIN_ONLY, environment, structure, 40, 0);
        registerTest(event, NEMSET_CAPACITY_IS_2000, environment, structure, 40, 0);
        registerTest(event, NEMSET_DRAINS_THROUGH_OPEN_TAP, environment, structure, 160, 0);
        registerTest(event, NEMSET_COMPARATOR_SHOWS_FILL_LEVEL, environment, structure, 40, 0);
        registerTest(event, NEMSET_CAPABILITY_DRAINS_POOL, environment, structure, 40, 0);
        registerTest(event, NEMSET_EMPTY_PHIAL_TAKES_FROM_JAR, environment, structure, 40, 0);
        registerTest(event, NEMSET_BROKEN_KEEPS_CONTENTS, environment, structure, 100, 0);
        registerTest(event, NEMSET_SLAB_CLAY_POOLS_SILT, environment, structure, 500, 0);
        registerTest(event, VASE_LOTUS_CAPACITY_IS_1000, environment, structure, 40, 0);
        registerTest(event, VASE_PAPYRUS_KEEPS_CONTENTS_WHEN_BROKEN, environment, structure, 100, 0);
        registerTest(event, VASE_LOTUS_DRAINS_THROUGH_OPEN_TAP, environment, structure, 160, 0);
        registerTest(event, SEMA_SILT_ASH_JOINS, environment, structure, 80, 0);
        registerTest(event, SEMA_SILT_TWICE_STACKS, environment, structure, 80, 0);
        registerTest(event, SEMA_ASH_STACKS_AT_CONTACT, environment, structure, 80, 0);
        registerTest(event, SEMA_DIFFERENT_CHAIN_APPENDS, environment, structure, 80, 0);
        registerTest(event, SEMA_OPPOSED_PRINCIPLES_SIT_SIDE_BY_SIDE, environment, structure, 80, 0);
        registerTest(event, SEMA_OPPOSITES_JOIN_INTO_OUTPUT, environment, structure, 80, 0);
        registerTest(event, SEMA_LIMIT_BLOCKS_JOIN, environment, structure, 80, 0);
        registerTest(event, SEMA_OTHER_CHAIN_IN_OUTPUT_BLOCKS, environment, structure, 80, 0);
        registerTest(event, SEMA_FULL_OUTPUT_BLOCKS_JOIN, environment, structure, 80, 0);
        registerTest(event, SEMA_REDSTONE_PAUSES_CYCLE, environment, structure, 160, 0);
        registerTest(event, SEMA_TWO_BASE_VASES_INVALID, environment, structure, 80, 0);
        registerTest(event, SEMA_SHORT_VASE_WAITS, environment, structure, 80, 0);
        registerTest(event, SEMA_SHARED_BASE_FEEDS_TWO_TABLES, environment, structure, 80, 0);
        registerTest(event, SEMA_OUTPUT_DRAINS_THROUGH_TAP, environment, structure, 260, 0);
        registerTest(event, SEMA_COMPARATOR_SHOWS_CYCLES, environment, structure, 40, 0);
        registerTest(event, SEMA_TAKES_NO_INPUT, environment, structure, 40, 0);
        registerTest(event, LIBATION_SLAB_DISSOLVES_WITHOUT_SPOUT, environment, structure, 300, 0);
        registerTest(event, LIBATION_SLAB_BREAK_KEEPS_CONTENTS, environment, structure, 100, 0);
        registerTest(event, LIBATION_SLAB_DRAINS_ONLY_THROUGH_OPEN_SPOUT, environment, structure, 600, 0);
        registerTest(event, LIBATION_SLAB_WATER_BUCKET_TOPS_OFF, environment, structure, 40, 0);
        registerTest(event, LIBATION_SLAB_PIPE_WATER_INSERT_IS_EXACT, environment, structure, 40, 0);
        registerTest(event, LIBATION_SLAB_EMPTY_BUCKET_TAKES_FULL_WATER, environment, structure, 40, 0);
        registerTest(event, LIBATION_SLAB_EMPTY_BUCKET_POURS_OUT_PARTIAL_WATER, environment, structure, 40, 0);
        registerTest(event, LIBATION_SLAB_CREATIVE_KEEPS_BUCKETS, environment, structure, 40, 0);
        registerTest(event, LIBATION_SLAB_EMPTYING_KEEPS_LIBATION_AND_QUEUE, environment, structure, 120, 0);
        registerTest(event, LIBATION_SLAB_EMPTYING_DURING_DISSOLUTION_KEEPS_ITEM, environment, structure, 300, 0);
        registerTest(event, LIBATION_DRAIN_STOPS_WHEN_STORAGE_IS_EMPTY, environment, structure, 600, 0);
        registerTest(event, LIBATION_SYNC_THROTTLE_FLUSHES_AT_THE_INTERVAL, environment, structure, 40, 0);
        registerTest(event, LIBATION_DISPLAYED_AMOUNT_EASES_TOWARDS_SYNCED_AMOUNT, environment, structure, 40, 0);
        registerTest(event, LIBATION_DRYING_SLAB_DRIES_INTO_OUTPUT, environment, structure, 600 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, LIBATION_DRYING_SLAB_DRIES_BY_TORCHLIGHT, environment, structure, 600 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, LIBATION_DRYING_SLAB_DRIES_SUGAR_CANE_INTO_TWO_PAPER, environment, structure, 600 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, LIBATION_DRYING_RATE_SCALES_WITH_LIGHT, environment, structure, 40, 0);
        registerTest(event, DRYING_CLAY_PHIAL_DRIES, environment, structure, 600 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, DRYING_SLAB_HOLDS_NO_LIBATION, environment, structure, 40, 0);
        registerTest(event, TROUGH_IS_PROCESSING_ONLY_WHILE_IT_WORKS, environment, structure, 40, 0);
        registerTest(event, IMBUING_TROUGH_TWO_BLOCK_LIFECYCLE, environment, structure, 40, 0);
        registerTest(event, LIBATION_DRYING_SLAB_STALLS_WHEN_OUTPUT_IS_FULL, environment, structure, 1000 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, LIBATION_DRYING_SLAB_HOPPER_INSERTS_AND_EXTRACTS, environment, structure, 600 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, LIBATION_SLAB_HOPPER_INSERTS_WASHABLE_ONLY, environment, structure, 40, 0);
        registerTest(event, LIBATION_DRYING_SLAB_TOP_UP_KEEPS_PROGRESS, environment, structure, 600 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, LIBATION_TANK_ONLY_ACCEPTS_IDENTICAL_CHAINS_WITHIN_LIMITS, environment, structure, 40, 0);
        registerTest(event, LIBATION_TANK_SURVIVES_RELOAD, environment, structure, 40, 0);
        registerTest(event, LIBATION_FULL_TRANSFER_KEEPS_REMAINDER, environment, structure, 40, 0);
        registerTest(event, LIBATION_EXTERNAL_CAPABILITY_WORKS_IN_MB, environment, structure, 40, 0);
        registerTest(event, LIBATION_CLAY_PHIAL_RECIPE_PRODUCES_EIGHT, environment, structure, 40, 0);
        registerTest(event, LIBATION_ALEMBIC_RECIPE_TAKES_ONLY_EMPTY_PHIAL, environment, structure, 40, 0);
        registerTest(event, LIBATION_CLAY_PHIAL_FIRES_INTO_PHIAL, environment, structure, 40, 0);
        registerTest(event, LIBATION_NATRON_SPONGE_RECIPE_PRODUCES_ONE, environment, structure, 40, 0);
        registerTest(event, GAUGE_FILLED_PHIAL_SETS_FILTER_SNEAK_EMPTY_CLEARS, environment, structure, 40, 0);
        registerTest(event, GAUGE_SNEAK_CLEAR_WITH_ITEM_IN_OFFHAND, environment, structure, 40, 0);
        registerTest(event, GAUGE_SIGNAL_FILL_LEVEL_AND_FILTER_SHARE, environment, structure, 40, 0);
        registerTest(event, GAUGE_EMPTY_HAND_OPENS_MENU_AND_SETS_OR_CLEARS_FILTER, environment, structure, 40, 0);
        registerTest(event, GAUGE_HELD_ITEM_OPENS_MENU_AND_STORES_FILTER, environment, structure, 40, 0);
        registerTest(event, GAUGE_PRINCIPLE_GROUPING_AND_SEARCH_FILTER, environment, structure, 40, 0);
        registerTest(event, CENSER_DOUSED_CONE_KEEPS_REMAINING_BURN, environment, structure, 200, 0);
        registerTest(event, CENSER_SNEAK_CLICK_KEEPS_THE_CONE_BURNING, environment, structure, 40, 0);
        registerTest(event, CENSER_HEALING_FOLLOWS_SAP, environment, structure, 40, 0);
        registerTest(event, CENSER_SAP_GLEAM_SILT_KEEP_THEIR_EFFECTS, environment, structure, 40, 0);
        registerTest(event, CENSER_ASH_RUNS_HARMFUL_EFFECTS_OUT_FASTER, environment, structure, 40, 0);
        registerTest(event, CENSER_ASH_RUNS_HIDDEN_HARMFUL_EFFECTS_OUT_FASTER, environment, structure, 40, 0);
        registerTest(event, CENSER_ASH_LEAVES_OTHER_EFFECTS_ALONE, environment, structure, 40, 0);
        registerTest(event, CENSER_ASH_KEEPS_AMPLIFIER_AND_FLAGS, environment, structure, 40, 0);
        registerTest(event, CENSER_ASH_DOES_NOT_REACH_OUT_OF_RANGE, environment, structure, 40, 0);
        registerTest(event, CENSER_SEVERANCES_DO_NOT_STACK, environment, structure, 40, 0);
        registerTest(event, CENSER_ASH_DEALS_NO_MORE_DAMAGE_WITH_POISON, environment, structure, 40, 0);
        registerTest(event, CENSER_EXTINGUISHED_CUTS_NOTHING, environment, structure, 100, 0);
        registerTest(event, CENSER_LIT_WITH_ASH_CUTS_HARMFUL_EFFECT, environment, structure, 100, 0);
        registerTest(event, GLAZED_LAMP_RIGHT_CLICK_TOGGLES, environment, structure, 40, 0);
        registerTest(event, GLAZED_LAMP_GLEAM_REPELS_WITHIN_EIGHT_BLOCKS, environment, structure, 120, 0);
        registerTest(event, GLAZED_LAMP_GLEAM_TWO_REPELS_WITHIN_TEN_BLOCKS, environment, structure, 120, 0);
        registerTest(event, GLAZED_LAMP_KEEPS_ZOMBIE_OUT, environment, structure, 260, 0);
        registerTest(event, GLAZED_LAMP_UNLIT_LETS_ZOMBIE_IN, environment, structure, 260, 0);
        registerTest(event, GLAZED_LAMP_KEEPS_BABY_ZOMBIE_OUT, environment, structure, 260, 0);
        registerTest(event, GLAZED_LAMP_UNLIT_LETS_BABY_ZOMBIE_IN, environment, structure, 260, 0);
        registerTest(event, GLAZED_LAMP_KEEPS_SPIDER_OUT, environment, structure, 260, 0);
        registerTest(event, GLAZED_LAMP_UNLIT_LETS_SPIDER_IN, environment, structure, 260, 0);
        registerTest(event, GLAZED_LAMP_MOVES_MOB_INSIDE_OUT, environment, structure, 120, 0);
        registerTest(event, GLAZED_LAMP_UNLIT_DOES_NOT_REPEL, environment, structure, 120, 0);
        registerTest(event, GLAZED_LAMP_WITHOUT_GLEAM_DOES_NOT_REPEL, environment, structure, 120, 0);
        registerTest(event, GLAZED_LAMP_DOES_NOT_REPEL_TAGGED_OR_PASSIVE_MOBS, environment, structure, 120, 0);
        registerTest(event, GLAZED_LAMP_DOES_NOT_PUSH_RIDERS, environment, structure, 120, 0);
        registerTest(event, GLAZED_LAMP_DOES_NOT_DEFLECT_ARROWS, environment, structure, 120, 0);
        registerTest(event, GLAZED_LAMP_DOES_NOT_PUSH_PLAYERS, environment, structure, 120, 0);
        registerTest(event, GLAZED_LAMP_REPEL_HANDLES_MOB_AT_THE_CENTRE, environment, structure, 120, 0);
        registerTest(event, SUNFIRE_LAMP_RIGHT_CLICK_TOGGLES, environment, structure, 40, 0);
        registerTest(event, SUNFIRE_LAMP_BURNS_UNDEAD_IN_RANGE, environment, structure, 1600, 0);
        registerTest(event, GLAZED_LAMP_EXALTED_ASH_DOES_NOT_BURN_UNDEAD, environment, structure, 400, 0);
        registerTest(event, SUNFIRE_LAMP_HELMET_PROTECTS, environment, structure, 1600, 0);
        registerTest(event, SUNFIRE_LAMP_UNLIT_DOES_NOT_BURN, environment, structure, 400, 0);
        registerTest(event, SUNFIRE_LAMP_POWERS_COLLECTOR_AND_GLAZED_LAMP_DOES_NOT, environment, structure, 120, 0);
        registerTest(event, GLAZED_LAMP_NAMES_BY_TYPE, environment, structure, 40, 0);
        registerTest(event, GLAZED_LAMP_TOOLTIP_BY_TYPE, environment, structure, 40, 0);
        registerTest(event, GLAZED_LAMP_ANVIL_NAME_WINS, environment, structure, 40, 0);
        registerTest(event, GLAZED_LAMP_PICK_NAMES_PLACED_LAMP, environment, structure, 40, 0);
        registerTest(event, GLAZED_LAMP_KEEPS_TYPE_WHEN_BROKEN_AND_PICKED_UP, environment, structure, 40, 0);
        registerTest(event, KILN_BOOST_SPEEDS_UP_DRYING_SLAB, environment, structure, 600 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, KILN_BOOST_SPEEDS_UP_LIBATION_SLAB, environment, structure, 80, 0);
        registerTest(event, KILN_BOOST_SPEEDS_UP_WABET_BASIN, environment, structure, 300 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, KILN_BOOST_SPEEDS_UP_STEEPING_JAR, environment, structure, 400, 0);
        registerTest(event, KILN_BOOST_SPEEDS_UP_NATRON_BED, environment, structure, 300, 0);
        registerTest(event, KILN_BOOST_SPEEDS_UP_ALEMBIC, environment, structure, 200, 0);
        registerTest(event, KILN_BOOST_SPEEDS_UP_IMBUING_TROUGH_IMBUING, environment, structure, 400, 0);
        registerTest(event, KILN_BOOST_SPEEDS_UP_IMBUING_TROUGH_CRYSTALLISATION, environment, structure, 500 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, KILN_BOOST_STACKS_LAMPS_BY_SUM, environment, structure, 600 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, KILN_BOOST_CAPS_AT_TWICE, environment, structure, 600 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, KILN_BOOST_NEEDS_LIT_LAMP, environment, structure, 900 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, KILN_BOOST_STOPS_WHEN_LAMP_IS_REMOVED, environment, structure, 900 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, KILN_BOOST_DOES_NOT_REPLACE_DARKNESS, environment, structure, 600 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, KILN_BOOST_DOES_NOT_REPLACE_DARKNESS_IN_BASIN, environment, structure, 300 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, KILN_BOOST_LOOKS_AT_AT_MOST_FOUR_CHUNKS, environment, structure, 40, 0);
        registerTest(event, SEEP_JAR_SUPPLIES_BLOCK_BELOW, environment, structure, 200, 0);
        registerTest(event, SEEP_JAR_SUPPLIES_NEARBY_SLAB_WITHIN_RANGE, environment, structure, 400, 0);
        registerTest(event, SEEP_JAR_OUT_OF_RANGE_GETS_NOTHING, environment, structure, 300, 0);
        registerTest(event, SEEP_JAR_MULTIPLE_TARGETS_SHARE, environment, structure, 500, 0);
        registerTest(event, SEEP_JAR_TARGET_PLACED_AFTER_JAR_IS_PICKED_UP, environment, structure, 500, 0);
        registerTest(event, SEEP_JAR_REMOVED_TARGET_IS_DROPPED, environment, structure, 500, 0);
        registerTest(event, SEEP_JAR_OTHER_SEEP_JAR_IS_NOT_A_TARGET, environment, structure, 200, 0);
        registerTest(event, SEEP_JAR_STREAM_ARCS_FROM_JAR_TO_RECEIVER, environment, structure, 40, 0);
        registerTest(event, SEEP_JAR_WATER_LEVEL_FOLLOWS_TANK_FILL, environment, structure, 40, 0);
        registerTest(event, SEEP_JAR_DELIVERY_WAITS_FOR_STREAM_TRAVEL, environment, structure, 500, 0);
        registerTest(event, SEEP_JAR_HYSTERESIS_AFTER_RUNNING_DRY, environment, structure, 400, 0);
        registerTest(event, SEEP_JAR_IN_FLIGHT_RETURNS_WHEN_RECEIVER_REMOVED, environment, structure, 500, 0);
        registerTest(event, SEEP_JAR_STREAM_RADIUS_FOLLOWS_FLOW, environment, structure, 40, 0);
    }

    private static void registerAlchemyTests(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment, Identifier structure) {
        registerTest(event, ALCHEMY_SLAB_DISSOLVES_FRONT_FIRST, environment, structure, 300, 0);
        registerTest(event, ALCHEMY_SLAB_DISSOLVES_COAL_FIRST, environment, structure, 300, 0);
        registerTest(event, ALCHEMY_SLAB_QUEUE_MERGES_ONLY_INTO_LAST_STACK, environment, structure, 40, 0);
        registerTest(event, ALCHEMY_CREATIVE_BREAK_DROPS_FILLED_SLAB, environment, structure, 40, 0);
        registerTest(event, ALCHEMY_CREATIVE_BREAK_DROPS_NOTHING_FROM_EMPTY_SLAB, environment, structure, 40, 0);
        registerTest(event, ALCHEMY_SLAB_WAITS_FOR_WATER, environment, structure, 200, 0);
        registerTest(event, ALCHEMY_BASIN_UNIONS_IN_LIGHT, environment, structure, 300 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, ALCHEMY_BASIN_IDLES_IN_DARKNESS, environment, structure, 300 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, ALCHEMY_STEEPING_JAR_UNIONS_IN_DARKNESS, environment, structure, 400, 0);
        registerTest(event, ALCHEMY_STEEPING_JAR_UNIONS_LEAVES_INTO_UNGUENT, environment, structure, 600, 0);
        registerTest(event, ALCHEMY_ALEMBIC_DISTILLS, environment, structure, 300, 0);
        registerTest(event, ALCHEMY_NATRON_BED_PURIFIES_INTO_BYPRODUCT, environment, structure, 400, 0);
        registerTest(event, ALCHEMY_NATRON_BED_LOSES_BYPRODUCT_WITHOUT_DREGS_JAR, environment, structure, 400, 0);
        registerTest(event, ALCHEMY_DREGS_JAR_REFUSES_OTHER_CHAIN, environment, structure, 400, 0);
        registerTest(event, CHANNEL_LINE_CARRIES_TO_FAR_EXIT, environment, structure, 800, 0);
        registerTest(event, CHANNEL_CORNER_CARRIES_TO_EXIT, environment, structure, 1000, 0);
        registerTest(event, CHANNEL_JUNCTION_SPLITS_TO_TWO_EXITS, environment, structure, 800, 0);
        registerTest(event, CHANNEL_SEALED_SIDE_STOPS_FLOW, environment, structure, 500, 0);
        registerTest(event, CHANNEL_DIFFERENT_CHAINS_DO_NOT_MIX, environment, structure, 300, 0);
        registerTest(event, CHANNEL_EXIT_FOLLOWS_BLOCK_BELOW, environment, structure, 40, 0);
        registerTest(event, CHANNEL_PLACED_BY_ITEM_CONNECTS_SIDEWAYS, environment, structure, 40, 0);
        registerTest(event, CHANNEL_SNEAK_USE_TOGGLES_SIDE, environment, structure, 40, 0);
        registerTest(event, CHANNEL_SEALED_SIDE_HAS_PLUG, environment, structure, 40, 0);
        registerTest(event, CHANNEL_TWO_PAIR_SEALED_RUN_KEEPS_SEAL, environment, structure, 40, 0);
        registerTest(event, CHANNEL_THREE_PAIR_SEALED_RUN_BECOMES_PARTED, environment, structure, 40, 0);
        registerTest(event, CHANNEL_PARTED_RUN_REVERTS_WHEN_MIDDLE_PAIR_OPENS, environment, structure, 100, 0);
        registerTest(event, CHANNEL_PARTED_RUN_REVERTS_WHEN_END_PAIR_OPENS, environment, structure, 60, 0);
        registerTest(event, CHANNEL_PARTED_SIDE_STOPS_FLOW, environment, structure, 300, 0);
        registerTest(event, CHANNEL_TAP_FEEDS_EXIT_STRAIGHT_DOWN, environment, structure, 300, 0);
        registerTest(event, CHANNEL_HOLDS_WHEN_RECEIVER_REFUSES, environment, structure, 400, 0);
        registerTest(event, CHANNEL_REFUSES_OTHER_CHAIN_AND_HOLDS, environment, structure, 300, 0);
        registerTest(event, CHANNEL_IGNORES_EMPTY_CLAY_PHIAL, environment, structure, 40, 0);
        registerTest(event, CHANNEL_IGNORES_FILLED_CLAY_PHIAL, environment, structure, 40, 0);
        registerTest(event, CHANNEL_IGNORES_NATRON_SPONGE, environment, structure, 40, 0);
        registerTest(event, CHANNEL_SAVE_ROUND_TRIP_KEEPS_CONTENTS, environment, structure, 40, 0);
        registerTest(event, CHANNEL_KEEPS_DRAIN_COLOUR_ACROSS_SAVE, environment, structure, 200, 0);
        registerTest(event, CHANNEL_BREAK_KEEPS_CONTENTS, environment, structure, 60, 0);
        registerTest(event, LIFT_DELIVERS_TO_DOWNSTREAM_EXIT, environment, structure, 500, 0);
        registerTest(event, LIFT_SPLITS_AT_DIFFERENT_HEIGHTS, environment, structure, 500, 0);
        registerTest(event, LIFT_SKIPS_OUTLETS_ABOVE_EIGHTH_RISER, environment, structure, 500, 0);
        registerTest(event, LIFT_TOP_OUTPUT_FILLS_VESSEL_ABOVE, environment, structure, 500, 0);
        registerTest(event, LIFT_WITHOUT_FUEL_DOES_NOT_MOVE, environment, structure, 300, 0);
        registerTest(event, LIFT_FUEL_BURNS_ONLY_WHILE_MOVING, environment, structure, 500, 0);
        registerTest(event, LIFT_REDSTONE_PAUSES_IT, environment, structure, 600, 0);
        registerTest(event, LIFT_REFUSES_OTHER_CHAIN, environment, structure, 250, 0);
        registerTest(event, LIFT_SKIPS_LOOPING_OUTLET_AND_RECOVERS, environment, structure, 600, 0);
        registerTest(event, LIFT_PLACED_FROM_ITEM_IS_UNLIT_AT_ONCE, environment, structure, 40, 0);
        registerTest(event, RISER_PLACED_FROM_ITEM_IS_SETTLED_AT_ONCE, environment, structure, 40, 0);
        registerTest(event, CHANNEL_DEFAULT_STATE_IS_SETTLED, environment, structure, 40, 0);
        registerTest(event, LIFT_IGNORES_STALE_OUTLET_BESIDE_AIR, environment, structure, 40, 0);
        registerTest(event, LIFT_SKIPS_REFUSING_OUTLET, environment, structure, 120, 0);
        registerTest(event, ALCHEMY_DREGS_JAR_SUPPORTS_VESSEL_ABOVE, environment, structure, 40, 0);
        registerTest(event, ALCHEMY_PROCESSED_VESSEL_REJECTS_INPUT, environment, structure, 300 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, ALCHEMY_STORAGE_JAR_HOLDS_WITHOUT_OPERATION, environment, structure, 300, 0);
        registerTest(event, CONTAINER_SLAB_REFUSES_DIFFERENT_LIBATION, environment, structure, 200, 0);
        registerTest(event, CONTAINER_SLAB_TAKES_IDENTICAL_CHAIN, environment, structure, 200, 0);
        registerTest(event, CONTAINER_TAP_RESULTS_HOLDS_RAW, environment, structure, 100 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, CONTAINER_TAP_RESULTS_DRAINS, environment, structure, 400 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, CONTAINER_STEEPING_MID_CURE, environment, structure, 150, 0);
        registerTest(event, CONTAINER_PHIAL_REFUSED_MID_PASS, environment, structure, 60, 0);
        registerTest(event, CONTAINER_PHIAL_REFUSED_ON_RAW, environment, structure, 60 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, CONTAINER_PHIAL_TAKES_RESULT, environment, structure, 400 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, CONTAINER_TAP_HOLDS_AT_REFUSING, environment, structure, 260, 0);
        registerTest(event, CONTAINER_STUCK_CONTENTS_DRAIN, environment, structure, 260, 0);
        registerTest(event, CONTAINER_CHANNEL_NETWORK_ACCEPTING_EXIT, environment, structure, 460, 0);
        registerTest(event, CONTAINER_ALEMBIC_REFUSES_SINGLE_LINK, environment, structure, 60, 0);
        registerTest(event, CONTAINER_WABET_REFUSES_NO_PAIR, environment, structure, 60, 0);
        registerTest(event, CONTAINER_NATRON_REFUSES_SINGLE_ONE, environment, structure, 60, 0);
        registerTest(event, CONTAINER_PHIAL_POUR_REFUSED, environment, structure, 60, 0);
        registerTest(event, SPONGE_EMPTIES_STORAGE_JAR, environment, structure, 60, 0);
        registerTest(event, SPONGE_IS_REUSABLE, environment, structure, 60, 0);
        registerTest(event, SPONGE_IGNORES_EMPTY_CONTAINER, environment, structure, 60, 0);
        registerTest(event, SPONGE_REFUSED_MID_PASS, environment, structure, 60, 0);
        registerTest(event, SPONGE_DRAINS_RAW_INPUT, environment, structure, 60 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, SPONGE_EMPTIES_FINISHED_RESULT, environment, structure, 280, 0);
        registerTest(event, SPONGE_EMPTIES_TROUGH, environment, structure, 60, 0);
        registerTest(event, SPOUT_DRAINS_TROUGH_LEFTOVER, environment, structure, 400, 0);
        registerTest(event, SPOUT_HOLDS_TROUGH_USABLE, environment, structure, 400, 0);
        registerTest(event, SPOUT_PLACEMENT_FOLLOWS_HOST, environment, structure, 60, 0);
        registerTest(event, SPOUT_FOLLOWS_REPLACED_HOST, environment, structure, 60, 0);
        registerTest(event, TROUGH_NOTCH_FOLLOWS_SPOUTS, environment, structure, 60, 0);
    }

    private static void registerImbuingTests(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment, Identifier structure) {
        registerTest(event, IMBUING_QUICKENED_CLAY_CONSUMES_EXACT_KA, environment, structure, 300, 0);
        registerTest(event, IMBUING_TROUGH_LOADS_SHORT_ITEMS_LIST, environment, structure, 80, 0);
        registerTest(event, IMBUING_TROUGH_LOADS_OVERLONG_ITEMS_LIST, environment, structure, 80, 0);
        registerTest(event, FIXED_SIZE_STACK_HANDLERS_LOAD_SHORT_AND_OVERLONG_LISTS, environment, structure, 60, 0);
        registerTest(event, MERIDIAN_OPTIC_AIM_SNAPS_AND_LOCKS, environment, structure, 100, 0);
        registerTest(event, MERIDIAN_OPTIC_EMPTY_HAND_LEVEL_AND_PITCH_STEPS, environment, structure, 100, 0);
        registerTest(event, MERIDIAN_STYLUS_AUTO_AIMS_AT_TARGET_OPTIC_AND_DAIS, environment, structure, 100, 0);
        registerTest(event, MERIDIAN_CHAIN_ROUTING_SOLAR_CRAFT, environment, structure, 200, 0);
        registerTest(event, MERIDIAN_LUNAR_SETUP_CRAFTS_SHARED_RECIPE, environment, structure, 200, 0);
        registerTest(event, MERIDIAN_WRONG_ITEM_ORDER_REFUSES_RECIPE, environment, structure, 100, 0);
        registerTest(event, MERIDIAN_SYMMETRY_AND_OBELISKS_IMPROVE_MAAT, environment, structure, 100, 0);
        registerTest(event, MERIDIAN_REFRACTION_SLIP_STALLS_AND_RESUMES, environment, structure, 220, 0);
        registerTest(event, MERIDIAN_DAIS_BALANCE_SYNCS_THROUGH_UPDATE_TAG, environment, structure, 100, 0);
        registerTest(event, MERIDIAN_RAY_STRAIGHT_LINE_THROUGH_TWO_INGREDIENTS_FAILS, environment, structure, 100, 0);
        registerTest(event, MERIDIAN_RAY_LAST_INGREDIENT_STRAIGHT_TO_DAIS_FAILS, environment, structure, 100, 0);
        registerTest(event, MERIDIAN_RAY_STRAIGHT_MIRROR_DOES_NOT_COUNT, environment, structure, 100, 0);
        registerTest(event, MERIDIAN_RAY_ADJACENT_NODES_FAIL, environment, structure, 100, 0);
        registerTest(event, MERIDIAN_RAY_DIAGONAL_ADJACENT_NODES_FAIL, environment, structure, 100, 0);
        registerTest(event, MERIDIAN_RAY_ONE_BLOCK_GAP_WORKS, environment, structure, 100, 0);
        registerTest(event, MERIDIAN_RAY_ONE_RAY_CANNOT_SERVE_TWO_PHASES, environment, structure, 100, 0);
        registerTest(event, MERIDIAN_RAY_TWO_PHASE_SPLITTER_CRAFTS, environment, structure, 360, 0);
        registerTest(event, MERIDIAN_RAY_TWO_PHASE_SEPARATE_COLLECTORS_CRAFTS, environment, structure, 360, 0);
        registerTest(event, MERIDIAN_RAY_ASSIGNMENT_ORDER_INDEPENDENT, environment, structure, 100, 0);
        registerTest(event, MERIDIAN_RAY_TRUNK_CONTENT_BEFORE_SPLITTER_DOES_NOT_COUNT, environment, structure, 100, 0);
        registerTest(event, MERIDIAN_RAY_LOOP_SAFE, environment, structure, 100, 0);
        registerTest(event, MERIDIAN_RAY_COMBINER_MERGES_INTO_ONE_RAY, environment, structure, 100, 0);
        registerTest(event, MERIDIAN_RAY_GEOMETRY_ENDPOINTS_PINNED, environment, structure, 20, 0);
        registerTest(event, MERIDIAN_RAY_GEOMETRY_FINITE_DEGENERATE, environment, structure, 20, 0);
        registerTest(event, MERIDIAN_RAY_GEOMETRY_BOUNDED_VERTICES, environment, structure, 20, 0);
        registerTest(event, MERIDIAN_RAY_GEOMETRY_MOTION_CONTINUOUS, environment, structure, 20, 0);
        registerTest(event, MERIDIAN_RAY_GEOMETRY_PULSES_TRAVEL, environment, structure, 20, 0);
        registerTest(event, MERIDIAN_RAY_GEOMETRY_INTENSITY, environment, structure, 20, 0);
        registerTest(event, MERIDIAN_RAY_GEOMETRY_ERROR_FLICKER, environment, structure, 20, 0);
        registerTest(event, MERIDIAN_OBELISK_FORMS_TRANSITION, environment, structure, 60, 0);
        registerTest(event, MERIDIAN_OBELISK_BREAKING_MIDDLE, environment, structure, 60, 0);
        registerTest(event, MERIDIAN_OBELISK_STACK_EXTENDS_WITH_ITEM, environment, structure, 60, 0);
        registerTest(event, MERIDIAN_OBELISK_INCOMPLETE_NEUTRAL, environment, structure, 60, 0);
        registerTest(event, MERIDIAN_OBELISK_PAIR_EQUAL_HEIGHT_KIND, environment, structure, 60, 0);
        registerTest(event, MERIDIAN_OBELISK_FORMS_BLOCK_BEAMS, environment, structure, 60, 0);
        registerTest(event, MERIDIAN_OBELISK_ITEM_DESCRIPTION, environment, structure, 60, 0);
        registerTest(event, IMBUING_PITCH_FROM_CHARCOAL, environment, structure, 300, 0);
        registerTest(event, IMBUING_AXIOM_TAKES_FIXED_KA_FROM_RICH_LIBATION, environment, structure, 300, 0);
        registerTest(event, IMBUING_AXIOM_TAKES_FIXED_KA, environment, structure, 300, 0);
        registerTest(event, IMBUING_GLEAM_VARIANT_KEEPS_EXTRA_LINK, environment, structure, 300, 0);
        registerTest(event, IMBUING_REFUSES_WRONG_CHAIN, environment, structure, 400, 0);
        registerTest(event, IMBUING_KOHL_ASH_CRAFTS_NOTHING, environment, structure, 400, 0);
        registerTest(event, IMBUING_KOHL_GLEAM_CRAFTS_GLEAM_VARIANT, environment, structure, 300, 0);
        registerTest(event, IMBUING_BASE_KOHL_CRAFTS_BASE, environment, structure, 300, 0);
        registerTest(event, IMBUING_DRYING_COPIES_IMBUEMENT, environment, structure, 500 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, IMBUING_CRYSTALLISATION_IRON_WITH_SEED, environment, structure, 500 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, IMBUING_CRYSTALLISATION_REFUSES_WRONG_CHAIN, environment, structure, 550 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, IMBUING_CRYSTALLISATION_NEEDS_LIGHT, environment, structure, 550 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, IMBUING_CRYSTALLISATION_NATRON_FROM_SAND, environment, structure, 500 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, IMBUING_CRYSTALLISATION_BRASS_FROM_COPPER, environment, structure, 500 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, IMBUING_CRYSTALLISATION_COPPER_WITH_LOAM_AND_ASH, environment, structure, 500 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, IMBUING_CRYSTALLISATION_GOLD_WITH_GLAZE_AND_GLEAM, environment, structure, 500 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, METAL_FREE_IRON_ROUTE, environment, structure, 600 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, METAL_FREE_COPPER_ROUTE, environment, structure, 600 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, METAL_FREE_GOLD_ROUTE, environment, structure, 600 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, IMBUING_VESSEL_BREAK_KEEPS_PROCESSED, environment, structure, 500, 0);

        registerTest(event, REFINEMENT_LIGHT_EXALTED_UNIONS, environment, structure, 40, 0);
        registerTest(event, REFINEMENT_DARK_EXALTED_UNIONS, environment, structure, 40, 0);
        registerTest(event, REFINEMENT_FERMENTATION_FLIPS_FIRST_LINK, environment, structure, 40, 0);
        registerTest(event, REFINEMENT_LUSTRAL_BASIN_NEEDS_SOLAR_BEAM, environment, structure, 360 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, REFINEMENT_ABZU_BASIN_NEEDS_LUNAR_BEAM, environment, structure, 400 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, REFINEMENT_FERMENTING_VAT_EMITS_ISFET, environment, structure, 360, 0);
        registerTest(event, REFINEMENT_T2_VESSELS_HOLD_FULL_T2_CHAINS, environment, structure, 40, 0);
        registerTest(event, REFINEMENT_MERIDIAN_BOOK_GATED_ON_BRASS, environment, structure, 40, 0);

        registerTest(event, GREAT_WORK_ELECTRUM_APERTURE_UPGRADES_AND_GATES, environment, structure, 80 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, GREAT_WORK_ELECTRUM_OBELISKS_BOOST_BALANCE, environment, structure, 60, 0);
        registerTest(event, GREAT_WORK_ELECTRUM_RELAY_MIRROR_LOW_LOSS, environment, structure, 60, 0);
        registerTest(event, GREAT_WORK_ELECTRUM_LIBATION_PRISM_HOLDS_T3_LIMITS, environment, structure, 40, 0);
        registerTest(event, GREAT_WORK_STACK_PROJECTION_AND_BYPRODUCT, environment, structure, 600 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, GREAT_WORK_SIX_STEP_RITE, environment, structure, 1000 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, GREAT_WORK_SOLAR_AND_LUNAR_REJECTS_SOLAR_ONLY, environment, structure, 80 + LightSettle.MAX_WAIT_TICKS, 0);
    }

    private static void registerScribesBrushTests(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment, Identifier structure) {
        registerTest(event, SCRIBES_BRUSH_IS_A_BRUSH, environment, structure, 40, 0);
        registerTest(event, SCRIBES_BRUSH_FINISHES_BLOCK_IN_THIRTY_TICKS, environment, structure, 60, 0);
        registerTest(event, SCRIBES_BRUSH_USE_TICKS_FINISH_BLOCK, environment, structure, 60, 0);
        registerTest(event, SCRIBES_BRUSH_STROKES_IGNORE_BLOCK_COOLDOWN, environment, structure, 40, 0);
        registerTest(event, VANILLA_BRUSH_KEEPS_ITS_COOLDOWN, environment, structure, 40, 0);
        registerTest(event, SCRIBES_BRUSH_STROKE_ON_PLAIN_BLOCK_DOES_NOTHING, environment, structure, 40, 0);
    }

    private static void registerRelicTests(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment, Identifier structure) {
        registerTest(event, RELIC_DRIES_INTO_ITS_PAYLOAD, environment, structure, 1300 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, RELIC_WITHOUT_PAYLOAD_DOES_NOT_DRY, environment, structure, 1300 + LightSettle.MAX_WAIT_TICKS, 0);
        registerTest(event, TEACHING_OSTRACON_RECORDS_ITS_ITEM, environment, structure, 40, 0);
        registerTest(event, FORMULA_OSTRACON_FILLS_A_FITTING_GAP, environment, structure, 40, 0);
        registerTest(event, FORMULA_OSTRACON_THAT_DOES_NOT_FIT_PROBES, environment, structure, 40, 0);
        registerTest(event, RELIC_PAYLOADS_ROUND_TRIP_THEIR_CODEC, environment, structure, 40, 0);
        registerTest(event, FRESH_PLAYER_FINDS_A_RELIC_OF_AN_OSTRACON, environment, structure, 40, 0);
        registerTest(event, EMPTY_POOLS_FALL_BACK_TO_A_TEACHING_OSTRACON, environment, structure, 40, 0);
        registerTest(event, DISCOVERY_UNLOCKS_THE_ENCRUSTED_RELICS_ENTRY, environment, structure, 40, 0);
        registerTest(event, SOLVED_SESHTA_IS_CLOSED, environment, structure, 40, 0);
        registerTest(event, WEATHERED_SESHTA_IS_PARTLY_FILLED, environment, structure, 40, 0);
        registerTest(event, COMPLETE_SESHTA_IS_SOLVED_AND_GRANTS_ITS_FACT, environment, structure, 40, 0);
        registerTest(event, BRUSH_FIND_REPLACES_VANILLA_LOOT, environment, structure, 40, 0);
        registerTest(event, BRUSHED_DESERT_WELL_YIELDS_RELIC_TO_A_FRESH_PLAYER, environment, structure, 40, 0);
        registerTest(event, RELIC_FIND_MODIFIERS_ARE_LOADED_INTO_THE_LOOT_PIPELINE, environment, structure, 40, 0);
        registerTest(event, FOCUS_SCALES_CHAINS_BY_THEIR_FOCUS_PRINCIPLES, environment, structure, 40, 0);
        registerTest(event, FOCUSED_PROFILE_RAISES_THE_TEACHING_CANDIDATES, environment, structure, 40, 0);
        registerTest(event, FIND_PROFILES_ROUND_TRIP_THEIR_CODEC, environment, structure, 40, 0);
        registerTest(event, PROFILE_CHANCE_GATES_THE_FIND, environment, structure, 40, 0);
        registerTest(event, CYLINDER_SEAL_CROSSES_OUT_INCONSISTENT_CANDIDATES, environment, structure, 40, 0);
        registerTest(event, CYLINDER_SEAL_REFUSES_WHEN_NOTHING_NEW_TO_CROSS, environment, structure, 40, 0);
        registerTest(event, CYLINDER_SEAL_CRUMBLES_AFTER_LAST_CHARGE, environment, structure, 40, 0);
        registerTest(event, CYLINDER_SEAL_SPENT_IS_REFUSED, environment, structure, 40, 0);
        registerTest(event, CYLINDER_SEAL_PAYLOADS_ROUND_TRIP, environment, structure, 40, 0);
        registerTest(event, CYLINDER_SEAL_POOL_IS_OPEN_AND_FOLLOWS_FOCUS, environment, structure, 40, 0);
    }

    private static void registerScarabTests(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment, Identifier structure) {
        registerTest(event, SCARAB_CHARGES_WITH_PURE_GLEAM, environment, structure, 300, 0);
        registerTest(event, SCARAB_CHARGE_CAPS_AT_MAX, environment, structure, 300, 0);
        registerTest(event, SCARAB_REFUSES_NON_PURE_GLEAM, environment, structure, 300, 0);
        registerTest(event, SCARAB_FULL_REFUSED_BY_TROUGH, environment, structure, 40, 0);
        registerTest(event, SCARAB_TARGET_CYCLES_AND_PERSISTS, environment, structure, 40, 0);
        registerTest(event, SCARAB_VISITED_SITES_SKIPS_AND_PERSISTS, environment, structure, 40, 0);
        registerTest(event, SCARAB_NONE_IN_RANGE_KEEPS_CHARGE, environment, structure, 40, 0);
        registerTest(event, SCARAB_ENTITY_FLIES_AND_DISSOLVES, environment, structure, 240, 0);
        registerTest(event, SCARAB_SEARCH_SESSION_REFUNDS_WHEN_EMPTY, environment, structure, 40, 0);
        registerTest(event, SCARAB_SWIMS_UNDERWATER_TOWARD_TARGET, environment, structure, 100, 0);
        registerTest(event, SCARAB_FALLING_INTO_WATER_SWIMS, environment, structure, 100, 0);
        registerTest(event, SCARAB_SWIM_LEASH_HOLDS_NEAR_OWNER, environment, structure, 200, 0);
        registerTest(event, SCARAB_SWIM_DISSOLVES_ON_ARRIVAL, environment, structure, 40, 0);
        registerTest(event, SCARAB_LAUNCHED_IN_WATER_SWIMS_AHEAD_THEN_TURNS, environment, structure, 200, 0);
        registerTest(event, SCARAB_WALK_INTO_WATER_SWIMS_AHEAD, environment, structure, 120, 0);
        registerTest(event, SCARAB_SWIM_BEACHES_AND_TAKES_OFF, environment, structure, 200, 0);
        registerTest(event, SCARAB_TARGET_ABOVE_WATER_CRUISES_THEN_FLIES_OUT, environment, structure, 160, 0);
        registerTest(event, SCARAB_STUCK_DISSOLVES_WITHOUT_PROGRESS, environment, structure, 600, 0);
        registerTest(event, SCARAB_WATER_TRIP_DISSOLVES_AT_LIFETIME_CAP, environment, structure, 1900, 0);
        registerTest(event, SCARAB_LAND_TURN_TO_WATER_TARGET_SWIMS, environment, structure, 100, 0);
        registerTest(event, SCARAB_SWIM_AHEAD_STAYS_BELOW_SURFACE, environment, structure, 80, 0);
        registerTest(event, CRAFT_ROLE_SUPPLY_TO_DEPOSIT, environment, structure, 2400, 0);
        registerTest(event, CRAFT_ROLE_DEPOSIT_IS_NO_SOURCE, environment, structure, 400, 0);
        registerTest(event, CRAFT_ROLE_STATUS, environment, structure, 100, 0);
        registerTest(event, CRAFT_ROLE_AUTOMATIC_PLACES, environment, structure, 100, 0);
        registerTest(event, CRAFT_ROLE_STOCK_COUNT, environment, structure, 100, 0);
        registerTest(event, CRAFT_ROLE_LEFTOVERS, environment, structure, 1200, 0);
        registerTest(event, CRAFT_GROUP_NO_MIXING, environment, structure, 100, 0);
        registerTest(event, CRAFT_GROUP_AXIOM_CHANGE, environment, structure, 100, 0);
        registerTest(event, CRAFT_MAT_SINGLE, environment, structure, 600, 0);
        registerTest(event, CRAFT_MAT_NONE, environment, structure, 600, 0);
        registerTest(event, CRAFT_MAT_TWO_GOLEMS, environment, structure, 600, 0);
        registerTest(event, CRAFT_MAT_BROKEN, environment, structure, 600, 0);
        registerTest(event, CRAFT_MAT_PRODUCTION, environment, structure, 600, 0);
        registerTest(event, CRAFT_MAT_SEATED_CONTINUOUS, environment, structure, 600, 0);
        registerTest(event, CRAFT_MAT_NOT_SEATED_WALKING, environment, structure, 600, 0);
        registerTest(event, CRAFT_MAT_UNREACHABLE, environment, structure, 900, 0);
        registerTest(event, CRAFT_MAT_STANDS_AFTER_FINISH, environment, structure, 600, 0);
        registerTest(event, CRAFT_MAT_STANDS_AFTER_CANCEL, environment, structure, 600, 0);
        registerTest(event, CRAFT_PART_HINTS, environment, structure, 100, 0);
        registerTest(event, GOLEM_JOB_TAB_LAYOUT, environment, structure, 100, 0);
        registerTest(event, BOARD_JOIN_DISCARDS_AND_KEEPS_ITEMS, environment, structure, 100, 0);
        registerTest(event, BOARD_LEAVE_NO_CHESTS_KEEPS_CARRIED, environment, structure, 100, 0);
        registerTest(event, BOARD_AND_GOLEM_EDIT_LINKS, environment, structure, 100, 0);
        registerTest(event, BOARD_BREAK_AND_RESTORE_LINKS, environment, structure, 100, 0);
        registerTest(event, BOARD_PICKUP_AND_REPLACE_GOLEM, environment, structure, 100, 0);
        registerTest(event, BOARD_SIMULATED_DROP_REFUSED, environment, structure, 100, 0);
        registerTest(event, BOARD_RESTORE_DIM_AND_CONFLICT, environment, structure, 100, 0);
        registerTest(event, BOARD_STORAGE_GOLEM_REGRESSION, environment, structure, 100, 0);
        registerTest(event, BOARD_MEMBER_CAP_ENFORCED, environment, structure, 100, 0);
        registerTest(event, BOARD_REAL_PATH_ORDER, environment, structure, 600, 0);
        registerTest(event, BOARD_PARALLEL_TWO_MATS, environment, structure, 800, 0);
        registerTest(event, BOARD_REFUSE_PLACE_NOTHING_RESTORABLE, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_STOCK_SAVE_RELOAD, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_STOCK_CONFLICTS, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_STOCK_TOTAL_CHESTS, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_STOCK_NO_FLOOR, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_STOCK_DESTINATION, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_STOCK_NO_RECIPE, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_STOCK_PAUSED_UNLOADED, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_STOCK_SIM_TWO_GOLEMS, environment, structure, 700, 0);
        registerTest(event, WORKSHOP_STOCK_SIM_THREE_GOLEMS, environment, structure, 700, 0);
        registerTest(event, WORKSHOP_STOCK_SIM_INGREDIENT_REFILL, environment, structure, 800, 0);
        registerTest(event, WORKSHOP_STOCK_SIM_DOUBLE_CHEST, environment, structure, 600, 0);
        registerTest(event, WORKSHOP_STOCK_SIM_UNLOADED_RESUME, environment, structure, 700, 0);
        registerTest(event, WORKSHOP_STOCK_SIM_ORDERS_FIRST_ON, environment, structure, 600, 0);
        registerTest(event, WORKSHOP_STOCK_SIM_ORDERS_FIRST_OFF, environment, structure, 600, 0);
        registerTest(event, WORKSHOP_STOCK_SIM_DEST_FULL, environment, structure, 700, 0);
        registerTest(event, WORKSHOP_STOCK_SIM_BAD_DELIVERY, environment, structure, 750, 0);
        registerTest(event, WORKSHOP_STOCK_SIM_TABLET_REMOVED, environment, structure, 700, 0);
        registerTest(event, WORKSHOP_STOCK_SIM_PERMS_LIMITS, environment, structure, 100, 0);
        registerTest(event, WORKSHOP_STOCK_SIM_CONFLICT_CONSERVED, environment, structure, 600, 0);
        registerTest(event, WORKSHOP_STOCK_SIM_LOWER_MID_CRAFT, environment, structure, 700, 0);
        registerTest(event, SHARED_POOL_CRAFTS_OTHER_TABLET, environment, structure, 600, 0);
        registerTest(event, SHARED_POOL_MACHINE_RECIPE, environment, structure, 800, 0);
        registerTest(event, SHARED_POOL_INTERMEDIATE_STEP, environment, structure, 800, 0);
        registerTest(event, SHARED_POOL_REMOVAL_EVENTS, environment, structure, 100, 0);
        registerTest(event, SHARED_POOL_MID_CRAFT_CONSERVED, environment, structure, 100, 0);
        registerTest(event, SHARED_POOL_UNLOADED_MEMBER, environment, structure, 100, 0);
        registerTest(event, SHARED_POOL_PRIORITY_AND_DEDUP, environment, structure, 100, 0);
        registerTest(event, SHARED_POOL_STOCK_CONFLICT, environment, structure, 100, 0);
        registerTest(event, SHARED_POOL_BOARDLESS_UNAFFECTED, environment, structure, 100, 0);
        registerTest(event, SHARED_POOL_LIST_PREVIEW_AGREE, environment, structure, 100, 0);
        registerTest(event, SHARED_POOL_TWO_BOARDS_ISOLATED, environment, structure, 100, 0);
        registerTest(event, MOVE_TABLETS_ALL_FIT, environment, structure, 100, 0);
        registerTest(event, MOVE_TABLETS_PARTLY_FIT, environment, structure, 100, 0);
        registerTest(event, MOVE_TABLETS_SEVERAL_SHELVES, environment, structure, 100, 0);
        registerTest(event, MOVE_TABLETS_DUPLICATES_SKIPPED, environment, structure, 100, 0);
        registerTest(event, MOVE_TABLETS_NO_SHELF, environment, structure, 100, 0);
        registerTest(event, MOVE_TABLETS_NO_TABLETS, environment, structure, 100, 0);
        registerTest(event, MOVE_TABLETS_UNLOADED_SKIPPED, environment, structure, 100, 0);
        registerTest(event, MOVE_TABLETS_ALL_SHELVES_UNLOADED, environment, structure, 100, 0);
        registerTest(event, CHECKLIST_LONE_OPEN_AND_DONE, environment, structure, 100, 0);
        registerTest(event, CHECKLIST_WRONG_WORKSTATION, environment, structure, 100, 0);
        registerTest(event, CHECKLIST_BOARD_POOL_VARIANTS, environment, structure, 100, 0);
        registerTest(event, CHECKLIST_UNLOADED, environment, structure, 100, 0);
        registerTest(event, CHECKLIST_MISSING_AMOUNTS, environment, structure, 100, 0);
        registerTest(event, CHECKLIST_SYNC_ROUND_TRIP, environment, structure, 100, 0);
        registerTest(event, CHECKLIST_LAYOUT_AND_LANG, environment, structure, 100, 0);
        registerTest(event, MOVE_TABLETS_NON_OWNER_REFUSED, environment, structure, 100, 0);
        registerTest(event, MOVE_TABLETS_PORTABLE_BOARD, environment, structure, 100, 0);
        registerTest(event, MOVE_TABLETS_ITEM_DATA_KEPT, environment, structure, 100, 0);
        registerTest(event, MOVE_TABLETS_MID_CRAFT, environment, structure, 100, 0);
        registerTest(event, MOVE_TABLETS_ORDER_AND_STOCK, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_CRAFT_AND_UPGRADE_PRESERVES_STATE, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_SHAFT_CAPS_AND_SKY_RATES, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_PURE_PHIAL_RECHARGE_AND_REJECTION, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_OPEN_SKY_RECHARGE, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_LAMP_CONVERSION_AND_REMOTE_RECHARGE, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_SIPPING_AND_KA_ACCOUNTING, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_FULL_TANK_FALLTHROUGH, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_REJECTS_MULTI_PRINCIPLE_CHAINS, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_LENS_POUCH_AND_SCROLLING, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_POUCH_NINE_SLOTS_AND_TOLERANCE, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_POUCH_AUTO_SLIP, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_PHIAL_DUPE_PROTECTION, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_COPPER_STYLUS_UNAFFECTED, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_CLEAVING_SMELT_AND_SILK, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_SEARING_LANCE_AND_CRESCENT, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_PASSAGE_BLINK, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARDING_FLARE_AND_SEAL, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_MENDING_VITAL_AND_WITHERING, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_LENS_ORDER_AND_IMBUING_RECIPES, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_ILLUMINATION_SUN_MOTE, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_ILLUMINATION_REVEAL_PULSE, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_VERDURE_SUN_BLOOM, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_VERDURE_REAPING_ARC, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_SYNC_SCOPE, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_MENDING_TARGETS_AND_SELF_HEAL, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_ILLUMINATION_REVEAL_PULSE_NEAREST_FIRST, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_BREAK_PREVENTION, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_EXPLOSION_AND_FIRE, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_PISTON_PUSH_AND_DESTROY_REACTION, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_PISTON_STICKY_PULL, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_MOBS_GOLEMS_AND_CLEAVING, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_MULTIPART_AND_STATE_CHANGES, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_HIT_BROADCAST_THROTTLE, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_SILVERFISH_NOT_MERGING, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_SEAL_COST_PER_BLOCK, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_PROTECTS_HOE, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_PROTECTS_SHOVEL, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_PROTECTS_AXE, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_PROTECTS_BONE_MEAL, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_PROTECTS_HONEYCOMB, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_PROTECTS_BUCKET, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_PROTECTS_CREATIVE_TOOLS, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_ALLOWS_DOOR_USE, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_SURVIVES_TYPE_CHANGE, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_REMOVED_ON_AIR, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_PROTECTS_OTHER_RIGHT_CLICKS, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_PROTECTS_DRAGON_EGG, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_PROTECTS_TNT, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_PROTECTS_DISPENSER_ACTIONS, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_ALLOWS_HARMLESS_DISPENSE, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_AREA_GROWTH, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_TREE_GROUND, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_SCULK_SPREAD, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_BRUSHABLE, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_TRIDENT_DRIPSTONE, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_TURTLE_EGG, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_ENDER_EYE_FRAME, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_SPONGE, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_BED_AND_ANCHOR_EXPLODE, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_WARD_FULL_CUBE_GEOMETRY, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_CLEAVING_PROTECTION_AND_SPECIAL_DROPS, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_PHIAL_PARTIAL_RECHARGE_KEEPS_REMAINDER, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_DRAG_RECHARGE_AND_NO_WORLD_RECHARGE, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_EFFECT_GEOMETRY_BOUNDS_AND_HANDEDNESS, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_CHANNEL_PERSISTS_AND_CONSUMES_ONLY_ON_EFFECT, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_SOLAR_LANCE_DAMAGE_RATE, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_CLEAVING_TIME_AND_CONTINUATION, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_CLEAVING_BALANCE, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_MENDING_FULL_HEALTH_SELF_HEAL, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_LAMP_SIPHON_AND_PLAIN_LENS_CAST, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_COOLDOWN_CHECKS_AND_SEAL_COOLDOWN, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_GOLEM_DROPS_PLAYER_HARVESTER_IGNORES_MAIN_HAND, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_DAMAGE_ATTRIBUTION_AND_PVP_RULES, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_VERDURE_AND_WARDING_PROTECTION, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_INPUT_STATE_MACHINE, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_HUD_LAYOUT, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_ACTION_HINTS_LAYOUT, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_ACTION_PLAN, environment, structure, 100, 0);
        registerTest(event, STYLUS_CASTING_POUCH_LAYOUT, environment, structure, 100, 0);
        registerTest(event, PASSAGE_ANCHOR_REGISTRATION_AND_NAMING, environment, structure, 100, 0);
        registerTest(event, PASSAGE_ANCHOR_SYNC_AND_CODEC_VALIDATION, environment, structure, 100, 0);
        registerTest(event, PASSAGE_ANCHOR_STALE_PRUNING_AND_BLOCKED_HEADROOM, environment, structure, 100, 0);
        registerTest(event, PASSAGE_ANCHOR_RANGES_AND_COST, environment, structure, 100, 0);
        registerTest(event, PASSAGE_ANCHOR_ANCHOR_STEP_SUCCESS_RANGE_AND_COST, environment, structure, 100, 0);
        registerTest(event, PASSAGE_ANCHOR_STANDALONE_USE, environment, structure, 100, 0);
        registerTest(event, PASSAGE_ANCHOR_AIM_FUNCTION, environment, structure, 100, 0);
        registerTest(event, PASSAGE_ANCHOR_MOON_STEP_SAFETY, environment, structure, 100, 0);
        registerTest(event, PASSAGE_ANCHOR_SYNC_BATCHES_ABOVE_4096_ANCHORS, environment, structure, 100, 0);
        registerTest(event, PASSAGE_ANCHOR_MOON_STEP_KEEPS_HEIGHT_AND_STEPS_UP, environment, structure, 100, 0);
        registerTest(event, PASSAGE_ANCHOR_TELEPORT_CHEAP_CHECKS_AND_FAILURE_RATE_LIMIT, environment, structure, 100, 0);
        registerTest(event, PASSAGE_ANCHOR_LIST_FILTER_SORT_AND_STATUS, environment, structure, 100, 0);
        registerTest(event, PASSAGE_ANCHOR_TELEPORT_REQUEST_VALIDATION, environment, structure, 100, 0);
        registerTest(event, PASSAGE_ANCHOR_ICON_CODEC_AND_LEGACY_LOAD, environment, structure, 100, 0);
        registerTest(event, PASSAGE_ANCHOR_UPDATE_VALIDATION, environment, structure, 100, 0);
        registerTest(event, PASSAGE_ANCHOR_DELTA_AND_DROP_ICON, environment, structure, 100, 0);
        registerTest(event, PASSAGE_ANCHOR_OPENING_PRIORITY, environment, structure, 100, 0);
        registerTest(event, PASSAGE_ANCHOR_COLOR_CODEC_AND_VALIDATION, environment, structure, 100, 0);
        registerTest(event, PASSAGE_ANCHOR_COLOR_HEX_PARSING, environment, structure, 100, 0);
        registerTest(event, PASSAGE_ANCHOR_EDIT_LAYOUT, environment, structure, 100, 0);
        registerTest(event, PASSAGE_ANCHOR_ELEVATOR_UP_DOWN_NEAREST_AND_OFFSET, environment, structure, 100, 0);
        registerTest(event, PASSAGE_ANCHOR_ELEVATOR_BLOCKED_SEALED_RANGE_AND_ELIGIBILITY, environment, structure, 100, 0);
        registerBoardConservationSuite(event, environment, structure);
    }

    private static void registerTest(
            RegisterGameTestsEvent event,
            DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test,
            Holder<TestEnvironmentDefinition<?>> environment,
            Identifier structure,
            int maxTicks,
            int setupTicks
    ) {
        var testData = new TestData<>(environment, structure, maxTicks, setupTicks, true);
        REGISTERED_TESTS.add(test.getId());
        event.registerTest(test.getId(), new FunctionGameTestInstance(test.getKey(), testData));
    }

    private record DynamicTest(DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> holder, int maxTicks) {
    }

    private static final List<DynamicTest> BOARD_CONSERVATION_TESTS = createBoardConservationTests();

    private static List<DynamicTest> createBoardConservationTests() {
        List<DynamicTest> list = new ArrayList<>();
        for (BoardConservationGameTests.Action action : BoardConservationGameTests.Action.values()) {
            for (BoardConservationGameTests.Stage stage : BoardConservationGameTests.Stage.values()) {
                String name = "board_conserve_" + action.name().toLowerCase() + "_" + stage.name().toLowerCase();
                list.add(new DynamicTest(TEST_FUNCTIONS.register(name, () -> helper -> BoardConservationGameTests.runMatrix(helper, action, stage)), 120));
            }
        }
        for (BoardConservationGameTests.Action action : List.of(
                BoardConservationGameTests.Action.LEAVE,
                BoardConservationGameTests.Action.BOARD_BREAK,
                BoardConservationGameTests.Action.GOLEM_DEATH,
                BoardConservationGameTests.Action.PICKUP)) {
            String prodName = "board_conserve_production_" + action.name().toLowerCase();
            list.add(new DynamicTest(TEST_FUNCTIONS.register(prodName, () -> helper -> BoardConservationGameTests.multiStepProduction(helper, action)), 100));
            String courierName = "board_conserve_courier_" + action.name().toLowerCase();
            list.add(new DynamicTest(TEST_FUNCTIONS.register(courierName, () -> helper -> BoardConservationGameTests.courierDelivery(helper, action)), 100));
        }
        for (int breakTick : new int[]{10, 20, 40, 80, 100, 120, 150, 200}) {
            String name = "conserve_board_break_t" + breakTick;
            list.add(new DynamicTest(TEST_FUNCTIONS.register(name, () -> helper -> WorkshopConservationGameTests.boardBreakAt(helper, breakTick)), 600));
        }
        return list;
    }

    private static void registerBoardConservationSuite(
            RegisterGameTestsEvent event,
            Holder<TestEnvironmentDefinition<?>> environment,
            Identifier structure
    ) {
        for (DynamicTest test : BOARD_CONSERVATION_TESTS) {
            registerTest(event, test.holder(), environment, structure, test.maxTicks(), 0);
        }
    }
}
