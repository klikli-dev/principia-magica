// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica;

import com.klikli_dev.principiamagica.book.page.PrincipiaBookPageTypes;
import com.klikli_dev.principiamagica.datagen.PrincipiaMagicaDataGenerators;
import com.klikli_dev.principiamagica.content.archaeology.scarab.ScarabVisitedSites;
import com.klikli_dev.principiamagica.content.golem.entity.CourierDouble;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemWipeProtection;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.content.readings.Readings;
import com.klikli_dev.principiamagica.content.readings.ReadingsCommands;
import com.klikli_dev.principiamagica.content.sight.KohlPerks;
import com.klikli_dev.principiamagica.content.libation.drying.DryingSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.gauge.PrincipleGaugeBlockEntity;
import com.klikli_dev.principiamagica.content.libation.incense.CenserBlockEntity;
import com.klikli_dev.principiamagica.content.libation.seep.SeepJarBlockEntity;
import com.klikli_dev.principiamagica.content.libation.seep.SeepJarIndex;
import com.klikli_dev.principiamagica.content.item.SandalsItem;
import com.klikli_dev.principiamagica.content.libation.item.ClayPhialItem;
import com.klikli_dev.principiamagica.content.libation.lamp.KilnBoost;
import com.klikli_dev.principiamagica.content.libation.lift.FireLiftBlockEntity;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.LensStandBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.LibationPrismBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.MeridianDaisBlockEntity;
import com.klikli_dev.principiamagica.content.principle.recipe.CrystallisationAudit;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.CelestialCollectorIndex;
import com.klikli_dev.principiamagica.content.meridian.block.CelestialLampIndex;
import com.klikli_dev.principiamagica.content.meridian.block.MoonveilLampBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.SunfireLampBlockEntity;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusItem;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusEvents;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusRecharge;
import com.klikli_dev.principiamagica.content.stylus.lens.LensCasting;
import com.klikli_dev.principiamagica.content.stylus.lens.CleavingLens;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorEvents;
import com.klikli_dev.principiamagica.content.stylus.world.WardedBlockInteractions;
import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import com.klikli_dev.principiamagica.network.Networking;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import com.klikli_dev.principiamagica.content.golem.workshop.info.WorkshopInfoBuilder;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopInfoRequest;
import com.klikli_dev.principiamagica.gametest.GameTestRegistry;
import com.klikli_dev.principiamagica.registry.ActivityRegistry;
import com.klikli_dev.principiamagica.registry.AttachmentTypeRegistry;
import com.klikli_dev.principiamagica.registry.AttributeRegistry;
import com.klikli_dev.principiamagica.content.coffer.CofferBlockEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.RunChooser;
import com.klikli_dev.principiamagica.content.golem.workshop.Couriers;
import com.klikli_dev.principiamagica.content.golem.workshop.CraftableCounts;
import com.klikli_dev.principiamagica.content.golem.workshop.CraftableKeeper;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPartWatch;
import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecords;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWalls;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopResearch;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSelection;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardMenu;
import com.klikli_dev.principiamagica.content.golem.workshop.StockConflicts;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopRecipes;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlockEntity;
import com.klikli_dev.principiamagica.content.seal.SealBlock;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ConditionRegistry;
import com.klikli_dev.principiamagica.registry.CreativeModeTabRegistry;
import com.klikli_dev.principiamagica.registry.CriterionTriggerRegistry;
import com.klikli_dev.principiamagica.registry.CropHandlerRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.DataMapTypeRegistry;
import com.klikli_dev.principiamagica.registry.EntityDataSerializerRegistry;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import com.klikli_dev.principiamagica.registry.GolemJobRegistry;
import com.klikli_dev.principiamagica.registry.ArchaeologyLootRegistry;
import com.klikli_dev.principiamagica.registry.AuraNodePresetRegistry;
import com.klikli_dev.principiamagica.registry.RelicPayloadTypeRegistry;
import com.klikli_dev.principiamagica.registry.GolemMaterialRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import com.klikli_dev.principiamagica.registry.MenuRegistry;
import com.klikli_dev.principiamagica.registry.MobEffectRegistry;
import com.klikli_dev.principiamagica.registry.ParticleTypeRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import com.klikli_dev.principiamagica.registry.RecipeSerializerRegistry;
import com.klikli_dev.principiamagica.registry.RecipeTypeRegistry;
import com.klikli_dev.principiamagica.registry.ResearchTriggerTypeRegistry;
import com.klikli_dev.principiamagica.registry.SensorTypeRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@Mod(PrincipiaMagica.MODID)
public class PrincipiaMagica {
    public static final String MODID = "principiamagica";

    public PrincipiaMagica(IEventBus modEventBus, ModContainer modContainer) {
        ConfigMigration.migrateFile(
                FMLPaths.CONFIGDIR.get().resolve(ConfigMigration.COMMON_FILE_NAME),
                ConfigMigration.COMMON_MAPPINGS,
                Config.SPEC
        );
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);

        ResearchTriggerTypeRegistry.bootstrap();
        PrincipiaBookPageTypes.bootstrap();

        BlockRegistry.BLOCKS.register(modEventBus);
        FluidRegistry.FLUID_TYPES.register(modEventBus);
        FluidRegistry.FLUIDS.register(modEventBus);
        ItemRegistry.ITEMS.register(modEventBus);
        MobEffectRegistry.MOB_EFFECTS.register(modEventBus);
        BlockEntityTypeRegistry.BLOCK_ENTITY_TYPES.register(modEventBus);
        SoundRegistry.SOUND_EVENTS.register(modEventBus);
        ParticleTypeRegistry.PARTICLE_TYPES.register(modEventBus);
        AuraNodePresetRegistry.PRESETS.register(modEventBus);
        EntityTypeRegistry.ENTITY_TYPES.register(modEventBus);
        DataComponentRegistry.DATA_COMPONENTS.register(modEventBus);
        AttachmentTypeRegistry.ATTACHMENT_TYPES.register(modEventBus);
        AttributeRegistry.ATTRIBUTES.register(modEventBus);
        CreativeModeTabRegistry.CREATIVE_MODE_TABS.register(modEventBus);
        EntityDataSerializerRegistry.ENTITY_DATA_SERIALIZERS.register(modEventBus);
        MenuRegistry.MENU_TYPES.register(modEventBus);
        MemoryModuleTypeRegistry.MEMORY_MODULE_TYPES.register(modEventBus);
        SensorTypeRegistry.SENSOR_TYPES.register(modEventBus);
        ActivityRegistry.ACTIVITIES.register(modEventBus);
        GameTestRegistry.TEST_FUNCTIONS.register(modEventBus);
        GameTestRegistry.TEST_ENVIRONMENT_DEFINITION_TYPES.register(modEventBus);

        GolemMaterialRegistry.GOLEM_MATERIALS.register(modEventBus);
        GolemJobRegistry.GOLEM_JOBS.register(modEventBus);
        RelicPayloadTypeRegistry.PAYLOAD_TYPES.register(modEventBus);
        ArchaeologyLootRegistry.GLOBAL_LOOT_MODIFIERS.register(modEventBus);
        CropHandlerRegistry.CROP_HANDLERS.register(modEventBus);
        PrincipleRegistry.PRINCIPLES.register(modEventBus);
        CriterionTriggerRegistry.CRITERION_TRIGGERS.register(modEventBus);
        RecipeSerializerRegistry.RECIPE_SERIALIZERS.register(modEventBus);
        ConditionRegistry.CONDITIONS.register(modEventBus);
        RecipeTypeRegistry.RECIPE_TYPES.register(modEventBus);

        modEventBus.addListener(PrincipiaMagicaRegistries::onRegisterRegistries);
        modEventBus.addListener(DataMapTypeRegistry::onRegisterDataMapTypes);
        modEventBus.addListener(PrincipiaMagicaRegistries::onRegisterDataPackRegistries);
        modEventBus.addListener(GolemEntity::onEntityAttributeCreation);
        modEventBus.addListener(CourierDouble::onEntityAttributeCreation);
        modEventBus.addListener(Networking::register);
        NeoForge.EVENT_BUS.addListener(PrincipiaMagica::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(WorkshopRecipes::onAddServerReloadListeners);
        NeoForge.EVENT_BUS.addListener(WorkshopRecipes::onServerStopped);
        NeoForge.EVENT_BUS.addListener(WorkshopRecipes::onEntityJoinLevel);
        NeoForge.EVENT_BUS.addListener(WorkshopRecipes::onEntityLeaveLevel);
        NeoForge.EVENT_BUS.addListener(StockConflicts::onServerStopped);
        NeoForge.EVENT_BUS.addListener(CraftableCounts::onServerTick);
        NeoForge.EVENT_BUS.addListener(MachineBatches::onServerTick);
        NeoForge.EVENT_BUS.addListener(WorkshopPartWatch::onServerTick);
        NeoForge.EVENT_BUS.addListener(OrderBoardMenu::onServerTick);
        NeoForge.EVENT_BUS.addListener(CraftableCounts::onServerStopped);
        NeoForge.EVENT_BUS.addListener(CraftableKeeper::onServerTick);
        NeoForge.EVENT_BUS.addListener(CraftableKeeper::onServerStopped);
        NeoForge.EVENT_BUS.addListener(CraftableCounts::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(DeliveryRecords::onServerTick);
        NeoForge.EVENT_BUS.addListener(Productions::onServerTick);
        NeoForge.EVENT_BUS.addListener(WorkshopResearch::onServerTick);
        NeoForge.EVENT_BUS.addListener(Couriers::onServerTick);
        NeoForge.EVENT_BUS.addListener(Couriers::onServerStopped);
        NeoForge.EVENT_BUS.addListener(GolemWipeProtection::onCommand);
        NeoForge.EVENT_BUS.addListener(GolemWipeProtection::onServerTickPre);
        NeoForge.EVENT_BUS.addListener(GolemWipeProtection::onServerTickPost);
        NeoForge.EVENT_BUS.addListener(GolemWipeProtection::onServerStopped);
        NeoForge.EVENT_BUS.addListener(WorkshopSelection::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(WorkshopSelection::onServerStopped);
        NeoForge.EVENT_BUS.addListener(RunChooser::onServerStopped);
        NeoForge.EVENT_BUS.addListener(MessageWorkshopInfoRequest::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(MessageWorkshopInfoRequest::onServerStopped);
        NeoForge.EVENT_BUS.addListener(WorkshopInfoBuilder::onServerStopped);
        NeoForge.EVENT_BUS.addListener(SandalsItem::onItemAttributeModifier);
        NeoForge.EVENT_BUS.addListener(StylusItem::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(RecipeTabletItem::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(PrincipleGaugeBlockEntity::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(ScarabVisitedSites::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, SealBlock::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(SeepJarIndex::onEntityPlace);
        NeoForge.EVENT_BUS.addListener(SeepJarIndex::onBreakBlock);
        NeoForge.EVENT_BUS.addListener(SeepJarIndex::onChunkUnload);
        NeoForge.EVENT_BUS.addListener(ArchiveWalls::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(ArchiveWalls::onTicketLevel);
        NeoForge.EVENT_BUS.addListener(Readings::onOfferingDissolved);
        NeoForge.EVENT_BUS.addListener(Readings::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(Readings::onPlayerRespawn);
        NeoForge.EVENT_BUS.addListener(Readings::onPlayerChangedDimension);
        NeoForge.EVENT_BUS.addListener(ReadingsCommands::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(RecipeTypeRegistry::onDatapackSync);
        NeoForge.EVENT_BUS.addListener(CrystallisationAudit::onDatapackSync);
        NeoForge.EVENT_BUS.addListener(CrystallisationAudit::onServerStarted);
        NeoForge.EVENT_BUS.addListener(KilnBoost::onServerStopped);
        NeoForge.EVENT_BUS.addListener(CelestialCollectorIndex::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(CelestialCollectorIndex::onChunkUnload);
        NeoForge.EVENT_BUS.addListener(CelestialCollectorIndex::onServerStopped);
        NeoForge.EVENT_BUS.addListener(CelestialLampIndex::onChunkUnload);
        NeoForge.EVENT_BUS.addListener(CelestialLampIndex::onServerStopped);
        NeoForge.EVENT_BUS.addListener(CastingStylusEvents::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(CastingStylusEvents::onItemPickup);
        NeoForge.EVENT_BUS.addListener(WardedBlocksData::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(WardedBlocksData::onChunkWatch);
        NeoForge.EVENT_BUS.addListener(WardedBlocksData::onBreakSpeed);
        NeoForge.EVENT_BUS.addListener(WardedBlocksData::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(WardedBlocksData::onExplosionDetonate);
        NeoForge.EVENT_BUS.addListener(WardedBlocksData::onLivingDestroyBlock);
        NeoForge.EVENT_BUS.addListener(WardedBlocksData::onProjectileImpact);
        NeoForge.EVENT_BUS.addListener(WardedBlockInteractions::onBlockToolModification);
        NeoForge.EVENT_BUS.addListener(WardedBlockInteractions::onBonemeal);
        NeoForge.EVENT_BUS.addListener(WardedBlockInteractions::onUseItemOnBlock);
        NeoForge.EVENT_BUS.addListener(WardedBlockInteractions::onEntityPlace);
        NeoForge.EVENT_BUS.addListener(WardedBlockInteractions::onFluidPlaceBlock);
        NeoForge.EVENT_BUS.addListener(WardedBlockInteractions::onAlterGround);
        NeoForge.EVENT_BUS.addListener(WardedBlockInteractions::onFarmlandTrample);
        NeoForge.EVENT_BUS.addListener(WardedBlockInteractions::onRightClickItem);
        NeoForge.EVENT_BUS.addListener(PassageAnchorEvents::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(PassageAnchorEvents::onPlayerRespawn);
        NeoForge.EVENT_BUS.addListener(PassageAnchorEvents::onPlayerChangedDimension);
        NeoForge.EVENT_BUS.addListener(PassageAnchorEvents::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(PassageAnchorEvents::onServerTick);
        NeoForge.EVENT_BUS.addListener(PassageAnchorEvents::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(PassageAnchorEvents::onRightClickItem);
        NeoForge.EVENT_BUS.addListener(PassageAnchorEvents::onLivingJump);
        NeoForge.EVENT_BUS.addListener(PassageAnchorEvents::onPlayerTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer sp) {
                CastingStylusItem.clearPlayerState(sp.getUUID());
                CleavingLens.stop(sp);
            }
        });
        modEventBus.addListener(GameTestRegistry::onRegisterGameTests);
        modEventBus.addListener(LibationSlabBlockEntity::onRegisterCapabilities);
        modEventBus.addListener(DryingSlabBlockEntity::onRegisterCapabilities);
        modEventBus.addListener(CenserBlockEntity::onRegisterCapabilities);
        modEventBus.addListener(SeepJarBlockEntity::onRegisterCapabilities);
        modEventBus.addListener(VesselBlockEntity::onRegisterCapabilities);
        modEventBus.addListener(ImbuingTroughBlockEntity::onRegisterCapabilities);
        modEventBus.addListener(MeridianDaisBlockEntity::onRegisterCapabilities);
        modEventBus.addListener(LensStandBlockEntity::onRegisterCapabilities);
        modEventBus.addListener(LibationPrismBlockEntity::onRegisterCapabilities);
        modEventBus.addListener(SunfireLampBlockEntity::onRegisterCapabilities);
        modEventBus.addListener(MoonveilLampBlockEntity::onRegisterCapabilities);
        modEventBus.addListener(CofferBlockEntity::onRegisterCapabilities);
        modEventBus.addListener(TabletShelfBlockEntity::onRegisterCapabilities);
        modEventBus.addListener(ClayPhialItem::onRegisterCapabilities);
        modEventBus.addListener(FireLiftBlockEntity::onRegisterCapabilities);
        modEventBus.addListener(PrincipiaMagicaDataGenerators::onGatherData);
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            StylusItem.onPlayerTick(serverPlayer);
            CastingStylusRecharge.onPlayerTick(serverPlayer);
            LensCasting.onPlayerTick(serverPlayer);
            WorkshopSelection.onPlayerTick(serverPlayer);
            KohlPerks.onPlayerTick(serverPlayer);
        }
    }

    public static Identifier loc(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
