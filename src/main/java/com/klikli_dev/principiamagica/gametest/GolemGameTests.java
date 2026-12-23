// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.ai.GolemAi;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemMode;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.item.GolemItem;
import com.klikli_dev.principiamagica.content.golem.job.CommonJobOptions;
import com.klikli_dev.principiamagica.content.golem.job.JobOptionValues;
import com.klikli_dev.principiamagica.content.golem.job.farming.FarmingJob;
import com.klikli_dev.principiamagica.content.golem.job.lumberjack.LumberjackJob;
import com.klikli_dev.principiamagica.content.golem.spec.GolemSpec;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkFootprint;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkReservations;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkZone;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkplaceDefaults;
import com.klikli_dev.principiamagica.datagen.advancement.PrincipiaMagicaAdvancementSubProvider;
import com.klikli_dev.principiamagica.registry.ActivityRegistry;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.GolemMaterialRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class GolemGameTests {

    public static void spawnsWithBrain(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), pos);
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));

        helper.assertTrue(golem.getMaxHealth() == 8.0F, "Wood golem should have 8 max health, got " + golem.getMaxHealth());

        UUID owner = UUID.randomUUID();
        golem.setOwnerUUID(owner);
        helper.assertTrue(owner.equals(golem.getOwnerUUID()), "Owner memory should hold the owner UUID");

        GlobalPos anchor = GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(pos));
        golem.setAnchor(anchor);
        helper.assertTrue(Optional.of(anchor).equals(golem.getAnchor()), "Anchor memory should hold the anchor position");

        golem.setMode(GolemMode.FOLLOW);
        helper.assertTrue(golem.getBrain().isActive(ActivityRegistry.FOLLOW.value()), "Follow mode should activate the follow activity");

        helper.succeed();
    }

    public static void quickenedClayHealsGolem(GameTestHelper helper) {
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), new BlockPos(1, 2, 1));
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));
        golem.setHealth(4.0F);

        Player player = helper.makeMockServerPlayerInLevel();
        player.getAbilities().instabuild = false;
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegistry.QUICKENED_CLAY.get(), 3));
        player.interactOn(golem, InteractionHand.MAIN_HAND, golem.position());

        helper.assertTrue(golem.getHealth() == 5.0F, "One clay should heal one health, golem has " + golem.getHealth());
        helper.assertTrue(player.getMainHandItem().getCount() == 2, "One clay should be used up, " + player.getMainHandItem().getCount() + " left");

        golem.setHealth(golem.getMaxHealth());
        player.interactOn(golem, InteractionHand.MAIN_HAND, golem.position());
        helper.assertTrue(player.getMainHandItem().getCount() == 2, "Clay should not be used on a golem at full health");

        golem.setHealth(4.0F);
        player.getAbilities().instabuild = true;
        player.interactOn(golem, InteractionHand.MAIN_HAND, golem.position());
        helper.assertTrue(golem.getHealth() == 5.0F, "Creative players should still heal the golem, golem has " + golem.getHealth());
        helper.assertTrue(player.getMainHandItem().getCount() == 2, "Creative players should keep their clay, " + player.getMainHandItem().getCount() + " left");

        helper.succeed();
    }

    public static void woodGolemRegenerates(GameTestHelper helper) {
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), new BlockPos(1, 2, 1));
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));
        golem.setHealth(4.0F);

        helper.succeedWhen(() -> helper.assertTrue(golem.getHealth() >= 5.0F,
                "Wood golem should regenerate one health within 300 ticks, has " + golem.getHealth()));
    }

    public static void workZoneContainsAndIterates(GameTestHelper helper) {
        WorkZone zone = WorkZone.of(new BlockPos(2, 1, 1), new BlockPos(0, 0, 0));
        helper.assertTrue(zone.min().equals(new BlockPos(0, 0, 0)) && zone.max().equals(new BlockPos(2, 1, 1)), "WorkZone.of should normalize min and max");
        helper.assertTrue(zone.volume() == 12, "Zone volume should be 12, got " + zone.volume());
        helper.assertTrue(zone.contains(new BlockPos(2, 1, 1)), "Zone should contain its max corner");
        helper.assertTrue(!zone.contains(new BlockPos(3, 0, 0)), "Zone should not contain positions outside of it");
        helper.assertTrue(zone.positionAt(0).equals(new BlockPos(0, 0, 0)), "Index 0 should map to the min corner");
        helper.assertTrue(zone.positionAt(11).equals(new BlockPos(2, 1, 1)), "Last index should map to the max corner");

        int count = 0;
        for (BlockPos pos : zone.positions()) {
            helper.assertTrue(zone.contains(pos), "Iterated position " + pos + " should be inside the zone");
            count++;
        }
        helper.assertTrue(count == zone.volume(), "Iteration should visit every position, visited " + count);

        helper.succeed();
    }

    /**
     * A golem carrying an item to deposit waits when its only deposit link points at a container that is gone, as if it had no deposit link.
     * Once a container stands there, the golem no longer waits.
     */
    public static void staleDepositLinkMakesGolemWait(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), new BlockPos(1, 2, 1));
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD).withJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(FarmingJob.KEY).orElseThrow()));
        golem.setHandItem(new ItemStack(Items.WHEAT, 64));

        BlockPos chest = helper.absolutePos(new BlockPos(2, 2, 1));
        helper.setBlock(new BlockPos(2, 2, 1), Blocks.AIR);
        golem.updateWorkplace(current -> Workplace.EMPTY
                .withLinks(List.of(new ContainerLink(chest, Direction.UP, ContainerRole.DEPOSIT)))
                .markInitialized());
        helper.assertTrue(GolemAi.isWaitingForDeposit(level, golem), "A golem with only a stale deposit link should wait with its item");

        helper.setBlock(new BlockPos(2, 2, 1), Blocks.CHEST);
        helper.assertTrue(!GolemAi.isWaitingForDeposit(level, golem), "A golem with an available deposit chest should not wait");

        helper.succeed();
    }

    public static void containerRoleCycles(GameTestHelper helper) {
        List<ContainerRole> cycle = ContainerRole.DEFAULT_CYCLE;
        helper.assertTrue(ContainerRole.cycleNext(cycle, null) == ContainerRole.SUPPLY, "No link should start at SUPPLY");
        helper.assertTrue(ContainerRole.cycleNext(cycle, ContainerRole.SUPPLY) == ContainerRole.DEPOSIT, "SUPPLY should cycle to DEPOSIT");
        helper.assertTrue(ContainerRole.cycleNext(cycle, ContainerRole.DEPOSIT) == ContainerRole.BOTH, "DEPOSIT should cycle to BOTH");
        helper.assertTrue(ContainerRole.cycleNext(cycle, ContainerRole.BOTH) == null, "BOTH should unlink");
        helper.assertTrue(ContainerRole.cycleNext(List.of(ContainerRole.SORTED, ContainerRole.CATCH_ALL), ContainerRole.SUPPLY) == ContainerRole.SORTED,
                "A role outside the job's cycle should move to the first role of the cycle");
        helper.assertTrue(ContainerRole.SUPPLY.canSupply() && !ContainerRole.SUPPLY.canDeposit(), "SUPPLY should only supply");
        helper.assertTrue(!ContainerRole.DEPOSIT.canSupply() && ContainerRole.DEPOSIT.canDeposit(), "DEPOSIT should only deposit");
        helper.assertTrue(ContainerRole.BOTH.canSupply() && ContainerRole.BOTH.canDeposit(), "BOTH should supply and deposit");
        helper.assertTrue(!ContainerRole.SORTED.canSupply() && !ContainerRole.SORTED.canDeposit(), "SORTED should neither supply nor deposit");
        helper.assertTrue(!ContainerRole.CATCH_ALL.canSupply() && !ContainerRole.CATCH_ALL.canDeposit(), "CATCH_ALL should neither supply nor deposit");

        helper.succeed();
    }

    public static void workplaceCodecRoundTrips(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        JobOptionValues options = JobOptionValues.defaults(List.of(CommonJobOptions.PICKUP_ITEMS)).with(CommonJobOptions.PICKUP_ITEMS, false);
        WorkFootprint footprint = WorkFootprint.ofBox(pos, pos.offset(4, 0, 4)).moved(3);
        Workplace workplace = new Workplace(
                List.of(footprint),
                List.of(new ContainerLink(pos.above(), Direction.UP, ContainerRole.BOTH)),
                options,
                Map.of(pos, BuiltInRegistries.ITEM.wrapAsHolder(Items.WHEAT)),
                true
        );

        Tag encoded = Workplace.CODEC.encodeStart(NbtOps.INSTANCE, workplace).getOrThrow();
        Workplace decoded = Workplace.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();
        helper.assertTrue(workplace.equals(decoded), "Workplace should survive an NBT round trip unchanged");
        helper.assertTrue(!decoded.options().get(CommonJobOptions.PICKUP_ITEMS), "Option values should survive the round trip");

        helper.succeed();
    }

    public static void workReservationsAreExclusive(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        helper.assertTrue(WorkReservations.tryReserve(level, pos, first, 100), "First golem should reserve a free position");
        helper.assertTrue(!WorkReservations.tryReserve(level, pos, second, 100), "Second golem should not reserve a claimed position");
        helper.assertTrue(WorkReservations.isReservedByOther(level, pos, second), "Position should be reported as reserved by another golem");
        helper.assertTrue(!WorkReservations.isReservedByOther(level, pos, first), "Owner should not see its own reservation as foreign");

        WorkReservations.release(level, pos, second);
        helper.assertTrue(WorkReservations.isReservedByOther(level, pos, second), "Non-owner release should not free the position");

        WorkReservations.release(level, pos, first);
        helper.assertTrue(WorkReservations.tryReserve(level, pos, second, 100), "Released position should be reservable again");

        helper.succeed();
    }

    public static void workplaceDefaultsLinkAdjacentChest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos golemPos = new BlockPos(2, 2, 2);
        BlockPos chestPos = new BlockPos(3, 2, 2);
        helper.setBlock(chestPos, Blocks.CHEST);

        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), golemPos);
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));

        WorkplaceDefaults.applyIfEmpty(golem, level);

        Workplace workplace = golem.getWorkplace(level).orElseThrow();
        helper.assertTrue(workplace.initialized(), "Defaults should mark the workplace as initialized");
        helper.assertTrue(workplace.footprints().size() == 1, "Defaults should create exactly one footprint");
        helper.assertTrue(workplace.containsInZone(FarmingJob.BELOW, FarmingJob.ABOVE, helper.absolutePos(golemPos)), "Default footprint should contain the golem");
        helper.assertTrue(golem.getAnchor().equals(Optional.of(GlobalPos.of(level.dimension(), helper.absolutePos(golemPos)))),
                "Defaults should move the anchor to the golem's position");

        BlockPos absoluteChest = helper.absolutePos(chestPos);
        helper.assertTrue(workplace.links().stream().anyMatch(link -> link.pos().equals(absoluteChest)
                        && link.role() == ContainerRole.BOTH
                        && link.side() == Direction.WEST),
                "Adjacent chest should be auto-linked as BOTH on the face towards the golem");

        helper.succeed();
    }

    public static void defaultsKeepConfiguredWorkplace(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), new BlockPos(1, 2, 1));
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));
        WorkFootprint configured = WorkFootprint.ofBox(helper.absolutePos(new BlockPos(0, 1, 0)), helper.absolutePos(new BlockPos(1, 1, 1)));
        golem.updateWorkplace(workplace -> workplace.withFootprints(List.of(configured)));

        WorkplaceDefaults.applyIfEmpty(golem, level);

        Workplace workplace = golem.getWorkplace(level).orElseThrow();
        helper.assertTrue(workplace.footprints().equals(List.of(configured)), "A configured footprint should be kept, got " + workplace.footprints());

        helper.succeed();
    }

    public static void purposelessGolemStaysAndCannotWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos anchorPos = new BlockPos(2, 2, 2);
        helper.setBlock(new BlockPos(3, 2, 2), Blocks.CHEST);

        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), new BlockPos(1, 2, 1));
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));
        golem.setAnchor(GlobalPos.of(level.dimension(), helper.absolutePos(anchorPos)));

        helper.assertTrue(golem.getMode() == GolemMode.STAY, "Purposeless golem should default to Stay, got " + golem.getMode());

        golem.setMode(GolemMode.WORK);
        helper.assertTrue(golem.getMode() == GolemMode.STAY, "Work should be rejected while purposeless, got " + golem.getMode());

        golem.setMode(GolemMode.FOLLOW);
        helper.assertTrue(golem.getMode() == GolemMode.FOLLOW, "Follow should be accepted while purposeless, got " + golem.getMode());
        helper.assertTrue(golem.getBrain().isActive(ActivityRegistry.FOLLOW.value()), "Follow mode should activate the follow activity");

        golem.setMode(GolemMode.STAY);
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(golem.getStatus() == GolemStatus.NO_PURPOSE, "Purposeless golem should report no purpose, got " + golem.getStatus());
            helper.assertTrue(!golem.getStatus().isProblem(), "No purpose should not count as a problem");
            helper.assertTrue(!golem.getBrain().isActive(Activity.WORK), "Purposeless golem should never activate its work");
            helper.succeed();
        });
    }

    public static void axiomEnablesWorkAndRemovalReturnsToStay(GameTestHelper helper) {
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), new BlockPos(1, 2, 1));
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD).withJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(FarmingJob.KEY).orElseThrow()));
        golem.setMode(GolemMode.WORK);
        helper.assertTrue(golem.getMode() == GolemMode.WORK, "Work should be accepted with an axiom, got " + golem.getMode());

        golem.takeJob();
        helper.assertTrue(golem.getMode() == GolemMode.STAY, "Removing the axiom should return the golem to Stay, got " + golem.getMode());

        helper.succeed();
    }

    public static void removingAxiomKeepsFollow(GameTestHelper helper) {
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), new BlockPos(1, 2, 1));
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD).withJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(FarmingJob.KEY).orElseThrow()));
        golem.setMode(GolemMode.FOLLOW);

        ItemStack axiom = golem.takeJob();
        helper.assertTrue(axiom.is(ItemRegistry.AXIOM_OF_HARVEST.get()), "Removing the job should return the harvest axiom");
        helper.assertTrue(golem.getMode() == GolemMode.FOLLOW, "Removing the axiom should keep Follow, got " + golem.getMode());

        helper.succeed();
    }

    public static void axiomGivenStartsWorkInDefaultArea(GameTestHelper helper) {
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), new BlockPos(1, 2, 1));
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));
        helper.setBlock(new BlockPos(2, 2, 1), Blocks.CHEST);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        golem.setOwnerUUID(player.getUUID());
        ItemStack axiom = ItemRegistry.AXIOM_OF_HARVEST.get().getDefaultInstance();
        player.setItemInHand(InteractionHand.MAIN_HAND, axiom);

        InteractionResult result = axiom.interactLivingEntity(player, golem, InteractionHand.MAIN_HAND);
        helper.assertTrue(result.consumesAction(), "Giving an axiom to an owned golem should succeed, got " + result);
        helper.assertTrue(axiom.isEmpty(), "The axiom should be consumed by the golem");
        helper.assertTrue(golem.getSpec().job().isPresent(), "The golem should have the farming job");
        helper.assertTrue(golem.getMode() == GolemMode.WORK, "The golem should switch to Work, got " + golem.getMode());

        ServerLevel level = helper.getLevel();
        Workplace workplace = golem.getWorkplace(level).orElseThrow();
        helper.assertTrue(workplace.footprints().size() == 1, "Giving an axiom should create the default footprint");
        WorkFootprint footprint = workplace.footprints().getFirst();
        WorkZone zone = footprint.zone(FarmingJob.BELOW, FarmingJob.ABOVE);
        helper.assertTrue(zone.min().equals(helper.absolutePos(new BlockPos(-3, 1, -3))) && zone.max().equals(helper.absolutePos(new BlockPos(5, 4, 5))),
                "Default footprint should be 9x9 around the golem, got " + zone.min() + " to " + zone.max());
        BlockPos absoluteChest = helper.absolutePos(new BlockPos(2, 2, 1));
        helper.assertTrue(workplace.links().stream().anyMatch(link -> link.pos().equals(absoluteChest) && link.role() == ContainerRole.BOTH),
                "The adjacent chest should be linked as BOTH");

        helper.succeed();
    }

    public static void axiomGivenKeepsConfiguredWorkplace(GameTestHelper helper) {
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), new BlockPos(1, 2, 1));
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));
        WorkFootprint configured = WorkFootprint.ofBox(helper.absolutePos(new BlockPos(0, 1, 0)), helper.absolutePos(new BlockPos(1, 1, 1)));
        golem.updateWorkplace(workplace -> workplace.withFootprints(List.of(configured)));

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        golem.setOwnerUUID(player.getUUID());
        ItemStack axiom = ItemRegistry.AXIOM_OF_HARVEST.get().getDefaultInstance();
        player.setItemInHand(InteractionHand.MAIN_HAND, axiom);

        axiom.interactLivingEntity(player, golem, InteractionHand.MAIN_HAND);
        helper.assertTrue(golem.getWorkplace(helper.getLevel()).orElseThrow().footprints().equals(List.of(configured)),
                "Giving an axiom should keep the configured work area");

        helper.succeed();
    }

    /**
     * A flat footprint reaches the job's span from its level, and moving it keeps it flat. A volume reaches the job's span
     * beyond its box, the same way, so the zone is the same formula for both.
     */
    public static void flatAndVolumeZones(GameTestHelper helper) {
        WorkFootprint flat = WorkFootprint.centered(helper.absolutePos(new BlockPos(0, 2, 0)), 2, helper.absolutePos(new BlockPos(0, 1, 0)).getY());
        WorkZone ground = flat.zone(FarmingJob.BELOW, FarmingJob.ABOVE);
        helper.assertTrue(flat.isFlat() && ground.min().getY() == flat.minY() - FarmingJob.BELOW && ground.max().getY() == flat.minY() + FarmingJob.ABOVE,
                "A flat footprint should reach the job's span from its level, got " + ground.min() + " to " + ground.max());

        WorkFootprint moved = flat.moved(2);
        WorkZone lifted = moved.zone(FarmingJob.BELOW, FarmingJob.ABOVE);
        helper.assertTrue(moved.isFlat() && moved.minY() == flat.minY() + 2, "Moving a flat footprint should keep it flat at the new level");
        helper.assertTrue(lifted.min().getY() == ground.min().getY() + 2 && lifted.max().getY() == ground.max().getY() + 2,
                "A moved footprint should move its box up by the move, got " + lifted.min() + " to " + lifted.max());

        BlockPos bottom = helper.absolutePos(new BlockPos(0, 1, 0));
        WorkFootprint volume = WorkFootprint.ofBox(bottom, helper.absolutePos(new BlockPos(4, 1, 4)).offset(0, 5, 0));
        helper.assertTrue(!volume.isFlat() && volume.minY() == bottom.getY() && volume.maxY() == bottom.getY() + 5,
                "A lifted corner should make a volume spanning both corners, got " + volume.minY() + " to " + volume.maxY());
        WorkZone box = volume.zone(FarmingJob.BELOW, FarmingJob.ABOVE);
        helper.assertTrue(box.min().getY() == bottom.getY() - FarmingJob.BELOW && box.max().getY() == bottom.getY() + 5 + FarmingJob.ABOVE,
                "A volume footprint should be its box padded by the job's reach, got " + box.min() + " to " + box.max());

        helper.succeed();
    }

    /**
     * Breaking the block a glyph is carved into keeps its footprint. Only the stylus erases glyphs, and other footprints are untouched.
     */
    public static void breakingGlyphKeepsFootprint(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), new BlockPos(1, 2, 1));
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));

        BlockPos glyphPos = helper.absolutePos(new BlockPos(0, 1, 0));
        WorkFootprint carved = WorkFootprint.ofBox(glyphPos, helper.absolutePos(new BlockPos(2, 1, 2)));
        WorkFootprint other = WorkFootprint.centered(helper.absolutePos(new BlockPos(8, 2, 8)), 1, glyphPos.getY());
        golem.updateWorkplace(workplace -> workplace.withFootprints(List.of(carved, other)));

        helper.setBlock(new BlockPos(0, 1, 0), Blocks.STONE);
        helper.destroyBlock(new BlockPos(0, 1, 0));
        helper.assertTrue(helper.getBlockState(new BlockPos(0, 1, 0)).isAir(), "The glyph block should be broken");

        Workplace workplace = golem.getWorkplace(level).orElseThrow();
        helper.assertTrue(workplace.footprints().equals(List.of(carved, other)), "Breaking a glyph block should keep every footprint, got " + workplace.footprints());

        helper.succeed();
    }

    public static void nonOwnerCannotGiveAxiom(GameTestHelper helper) {
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), new BlockPos(1, 2, 1));
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));
        golem.setOwnerUUID(UUID.randomUUID());

        Player stranger = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack axiom = ItemRegistry.AXIOM_OF_HARVEST.get().getDefaultInstance();
        stranger.setItemInHand(InteractionHand.MAIN_HAND, axiom);

        InteractionResult result = axiom.interactLivingEntity(stranger, golem, InteractionHand.MAIN_HAND);
        helper.assertTrue(result == InteractionResult.FAIL, "A non-owner should be refused, got " + result);
        helper.assertTrue(golem.getSpec().job().isEmpty(), "A non-owner should not give the golem a job");
        helper.assertTrue(!axiom.isEmpty(), "A refused axiom should not be consumed");

        helper.succeed();
    }

    /**
     * Right-clicking the owned golem with a tool puts it into the golem's slots: into the hand first, and a tool already there goes back
     * to the player when the next tool is put in.
     */
    public static void inWorldToolEquipSwapsTools(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), pos);
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD).withJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(LumberjackJob.KEY).orElseThrow()));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        golem.setOwnerUUID(player.getUUID());

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        golem.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(golem.getHandItem().is(Items.IRON_AXE), "The axe should go into the golem's hand, got " + golem.getHandItem());
        helper.assertTrue(player.getMainHandItem().isEmpty(), "The axe should leave the player's hand, got " + player.getMainHandItem());

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE_AXE));
        golem.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(golem.getHandItem().is(Items.STONE_AXE), "The new axe should replace the one in the hand, got " + golem.getHandItem());
        helper.assertTrue(player.getInventory().contains(stack -> stack.is(Items.IRON_AXE)), "The axe it replaced should go back to the player");
        helper.succeed();
    }

    /**
     * Tools in the hand are held, not carried, so only non-tool items make the golem carry. A tool that is not the job's tool stays on the back.
     */
    public static void carryIsOnlyNonToolItems(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), pos);
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD).withJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(LumberjackJob.KEY).orElseThrow()));

        golem.setHandItem(new ItemStack(Items.IRON_AXE));
        helper.assertTrue(!golem.isCarrying(), "A job tool in the hand should be held, not carried");

        golem.setHandItem(new ItemStack(Items.IRON_SWORD));
        helper.assertTrue(!golem.isCarrying(), "A tool that is not the job's tool should be held, not carried");

        golem.setHandItem(new ItemStack(Items.STONE));
        helper.assertTrue(golem.isCarrying(), "A block in the hand should be carried");

        golem.setHandItem(ItemStack.EMPTY);
        golem.setBackItem(new ItemStack(Items.IRON_PICKAXE));
        helper.assertTrue(!golem.swapToolIntoHand(), "A tool that is not the job's tool should not be swapped into the hand");
        helper.assertTrue(golem.getBackItem().is(Items.IRON_PICKAXE), "A tool that is not the job's tool should stay on the back");
        helper.succeed();
    }

    public static void axiomGivenHarvestsField(GameTestHelper helper) {
        for (int x = 1; x <= 5; x++) {
            for (int z = 1; z <= 5; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        for (int x = 2; x <= 4; x++) {
            for (int z = 2; z <= 4; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.FARMLAND);
                helper.setBlock(new BlockPos(x, 2, z), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));
            }
        }
        helper.setBlock(new BlockPos(2, 2, 1), Blocks.CHEST);

        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), new BlockPos(1, 2, 1));
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        golem.setOwnerUUID(player.getUUID());
        ItemStack axiom = ItemRegistry.AXIOM_OF_HARVEST.get().getDefaultInstance();
        player.setItemInHand(InteractionHand.MAIN_HAND, axiom);
        axiom.interactLivingEntity(player, golem, InteractionHand.MAIN_HAND);

        helper.succeedWhen(() -> {
            for (int x = 2; x <= 4; x++) {
                for (int z = 2; z <= 4; z++) {
                    BlockState state = helper.getBlockState(new BlockPos(x, 2, z));
                    helper.assertTrue(!(state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) == 7), "Mature wheat at " + x + "," + z + " should be harvested");
                }
            }
            // The chest touching the golem is linked as both: the golem deposits the harvest into it, so count the chest too.
            int chestWheat = 0;
            if (helper.getLevel().getBlockEntity(helper.absolutePos(new BlockPos(2, 2, 1))) instanceof Container chest) {
                for (int i = 0; i < chest.getContainerSize(); i++) {
                    if (chest.getItem(i).is(Items.WHEAT)) {
                        chestWheat += chest.getItem(i).getCount();
                    }
                }
            }
            int wheat = golem.countCarried(Items.WHEAT) + chestWheat;
            helper.assertTrue(wheat >= 9, "The harvested wheat should be carried or deposited into the linked chest, got " + wheat);
        });
    }

    public static void axiomGivenLumberjackWithoutAxeReportsMissingTool(GameTestHelper helper) {
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), new BlockPos(1, 2, 1));
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        golem.setOwnerUUID(player.getUUID());
        ItemStack axiom = ItemRegistry.AXIOM_OF_FELLING.get().getDefaultInstance();
        player.setItemInHand(InteractionHand.MAIN_HAND, axiom);
        axiom.interactLivingEntity(player, golem, InteractionHand.MAIN_HAND);

        helper.runAfterDelay(40, () -> {
            helper.assertTrue(golem.getMode() == GolemMode.WORK, "The lumberjack should be in Work, got " + golem.getMode());
            helper.assertTrue(golem.getStatus() == GolemStatus.MISSING_TOOL, "Without an axe the lumberjack should report a missing tool, got " + golem.getStatus());
            helper.succeed();
        });
    }

    public static void placedGolemWithoutAxiomIsPurposeless(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        BlockPos clicked = helper.absolutePos(new BlockPos(1, 1, 1));
        ItemStack stack = GolemItem.createStack(GolemSpec.of(GolemMaterialRegistry.WOOD));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);

        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(clicked), Direction.UP, clicked, false)));

        List<GolemEntity> golems = level.getEntitiesOfClass(GolemEntity.class, new AABB(clicked.above()).inflate(1));
        helper.assertTrue(golems.size() == 1, "Placing the golem should spawn exactly one golem, found " + golems.size());
        GolemEntity golem = golems.getFirst();
        helper.assertTrue(golem.getSpec().job().isEmpty(), "A placed golem should have no axiom");
        helper.assertTrue(golem.getMode() == GolemMode.STAY, "A placed golem without axiom should be in Stay, got " + golem.getMode());
        helper.assertTrue(!golem.removeWhenFarAway(128.0), "A placed golem should never despawn");
        helper.assertTrue(golem.getWorkplace(level).orElseThrow().footprints().isEmpty(), "A placed golem should not create a work area before it is given an axiom");

        AdvancementHolder milestone = level.getServer().getAdvancements().get(PrincipiaMagicaAdvancementSubProvider.GOLEM_PLACED);
        helper.assertTrue(milestone != null, "Advancement golem_placed is missing");
        helper.assertTrue(milestone.value().criteria().containsKey("golem_placed"), "The golem_placed advancement should be triggered by golem_placed");

        helper.succeed();
    }
}
