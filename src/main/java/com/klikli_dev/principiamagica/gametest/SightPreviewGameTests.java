// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.relic.FindProfiles;
import com.klikli_dev.principiamagica.content.archaeology.scriptoria.BuriedScriptoria;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.research.decree.Mark;
import com.klikli_dev.principiamagica.content.sight.SightPreview;
import com.klikli_dev.principiamagica.content.sight.SightPreview.Lean;
import com.klikli_dev.principiamagica.registry.MobEffectRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;

import java.util.List;
import java.util.Optional;

/**
 * GameTests of the Sight's preview of a suspicious block: the lean toward a site focus, given the open gaps; the site of a loot table; and the
 * server's refusals. The client label is not tested here, see {@code SightPreviews}.
 */
public final class SightPreviewGameTests {

    /**
     * The suspicious block. It stands on a stone floor, and the player stands two blocks in front of it, within reach.
     */
    private static final BlockPos ORIGIN = new BlockPos(3, 2, 3);

    private SightPreviewGameTests() {
    }

    /**
     * Without an open gap, the lean is the first principle of the focus, with no mark.
     */
    public static void leanFavoursTheFirstFocusWithoutAGap(GameTestHelper helper) {
        List<Holder<Principle>> focus = List.of(principle(helper, "silt"), principle(helper, "ash"), principle(helper, "gleam"));
        Optional<Lean> lean = SightPreview.lean(focus, List.of());
        helper.assertTrue(lean.isPresent() && lean.get().principle().equals(PrincipiaMagica.loc("silt")) && lean.get().mark() == Mark.NONE,
                "Without a gap the lean should be the first focus principle with no mark, got " + lean);
        helper.succeed();
    }

    /**
     * A focus principle that is the answer of an open gap leans with the exact mark, over the others.
     */
    public static void leanPicksTheExactGap(GameTestHelper helper) {
        List<Holder<Principle>> focus = List.of(principle(helper, "silt"), principle(helper, "gleam"));
        Optional<Lean> lean = SightPreview.lean(focus, List.of(principle(helper, "gleam")));
        helper.assertTrue(lean.isPresent() && lean.get().principle().equals(PrincipiaMagica.loc("gleam")) && lean.get().mark() == Mark.EXACT,
                "A focus principle that answers an open gap should lean with the exact mark, got " + lean);
        helper.succeed();
    }

    /**
     * A twin of the answer outranks a principle that only shares a primal, even when that one comes first in the focus.
     */
    public static void leanPicksTheTwinOverKin(GameTestHelper helper) {
        List<Holder<Principle>> focus = List.of(principle(helper, "silt"), principle(helper, "loam"));
        Optional<Lean> lean = SightPreview.lean(focus, List.of(principle(helper, "mire")));
        helper.assertTrue(lean.isPresent() && lean.get().principle().equals(PrincipiaMagica.loc("loam")) && lean.get().mark() == Mark.TWIN,
                "Loam is the twin of the open answer mire, and should lean with the twin mark over silt, got " + lean);
        helper.succeed();
    }

    /**
     * An empty focus gives no lean.
     */
    public static void emptyFocusGivesNoLean(GameTestHelper helper) {
        helper.assertTrue(SightPreview.lean(List.of(), List.of(principle(helper, "silt"))).isEmpty(), "An empty focus should give no lean");
        helper.succeed();
    }

    /**
     * Each site table maps to the profile of its site, and a table that is not a site maps to nothing.
     */
    public static void siteTablesMapToTheirProfiles(GameTestHelper helper) {
        helper.assertTrue(FindProfiles.forTable(Identifier.withDefaultNamespace("archaeology/desert_well")).equals(Optional.of(FindProfiles.DESERT)),
                "The desert well should map to the desert profile");
        helper.assertTrue(FindProfiles.forTable(Identifier.withDefaultNamespace("archaeology/trail_ruins_rare")).equals(Optional.of(FindProfiles.TRAIL)),
                "The rare trail ruins should map to the trail profile");
        helper.assertTrue(FindProfiles.forTable(BuriedScriptoria.LOOT_TABLE.identifier()).equals(Optional.of(FindProfiles.SCRIPTORIA)),
                "The buried scriptoria should map to the scriptoria profile");
        helper.assertTrue(FindProfiles.forTable(PrincipiaMagica.loc("archaeology/unknown")).isEmpty(), "A table that is not a site should map to nothing");
        helper.succeed();
    }

    /**
     * A player without the Sight is refused the preview, so nothing is leaked.
     */
    public static void previewIsRefusedWithoutSight(GameTestHelper helper) {
        ServerPlayer player = LexiconGameTests.survivalPlayer(helper);
        placeDesertSand(helper, player);
        helper.assertTrue(SightPreview.read(player, helper.absolutePos(ORIGIN)).isEmpty(), "A player without the Sight should get no preview");
        helper.succeed();
    }

    /**
     * With the Sight, a suspicious block of the desert well leans toward the focus of the desert: silt, with no mark while the player has no gap.
     */
    public static void previewLeansTowardTheSiteWithSight(GameTestHelper helper) {
        ServerPlayer player = LexiconGameTests.survivalPlayer(helper);
        player.addEffect(new MobEffectInstance(MobEffectRegistry.SIGHT, 200));
        placeDesertSand(helper, player);

        Optional<Lean> lean = SightPreview.read(player, helper.absolutePos(ORIGIN));
        helper.assertTrue(lean.isPresent(), "A suspicious block of the desert well should get a preview with the Sight");
        helper.assertTrue(lean.get().principle().equals(PrincipiaMagica.loc("silt")) && lean.get().mark() == Mark.NONE,
                "The desert preview should lean to silt with no mark, got " + lean);
        helper.succeed();
    }

    /**
     * A suspicious block out of reach is refused, and a block that is not suspicious gives nothing.
     */
    public static void previewRefusesFarAndPlainBlocks(GameTestHelper helper) {
        ServerPlayer player = LexiconGameTests.survivalPlayer(helper);
        player.addEffect(new MobEffectInstance(MobEffectRegistry.SIGHT, 200));
        placeDesertSand(helper, player);
        player.setPos(helper.absolutePos(ORIGIN).getX() + 40.5D, helper.absolutePos(ORIGIN).getY(), helper.absolutePos(ORIGIN).getZ() + 0.5D);
        helper.assertTrue(SightPreview.read(player, helper.absolutePos(ORIGIN)).isEmpty(), "A block out of reach should be refused");

        helper.setBlock(ORIGIN, Blocks.STONE);
        standNear(helper, player);
        helper.assertTrue(SightPreview.read(player, helper.absolutePos(ORIGIN)).isEmpty(), "A plain stone block should give no preview");
        helper.succeed();
    }

    /**
     * Places suspicious sand of the desert well on a stone floor, and stands the player within reach of it.
     */
    private static void placeDesertSand(GameTestHelper helper, ServerPlayer player) {
        helper.setBlock(ORIGIN.below(), Blocks.STONE);
        helper.setBlock(ORIGIN, Blocks.SUSPICIOUS_SAND);
        BrushableBlockEntity brushable = (BrushableBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(ORIGIN));
        brushable.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.withDefaultNamespace("archaeology/desert_well")), 0L);
        standNear(helper, player);
    }

    private static void standNear(GameTestHelper helper, ServerPlayer player) {
        BlockPos abs = helper.absolutePos(ORIGIN);
        player.setPos(abs.getX() + 0.5D, abs.getY(), abs.getZ() + 2.5D);
    }

    private static Holder<Principle> principle(GameTestHelper helper, String name) {
        return helper.getLevel().registryAccess().lookupOrThrow(PrincipiaMagicaRegistries.Keys.PRINCIPLE)
                .getOrThrow(ResourceKey.create(PrincipiaMagicaRegistries.Keys.PRINCIPLE, PrincipiaMagica.loc(name)));
    }
}
