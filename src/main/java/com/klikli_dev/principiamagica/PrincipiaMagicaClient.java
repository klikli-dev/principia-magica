// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica;

import com.klikli_dev.modonomicon.client.render.page.PageRendererRegistry;
import com.klikli_dev.principiamagica.book.page.BookCrystallisationRecipePage;
import com.klikli_dev.principiamagica.book.page.BookDryingRecipePage;
import com.klikli_dev.principiamagica.book.page.BookImbuingRecipePage;
import com.klikli_dev.principiamagica.book.page.BookLibationRecipePage;
import com.klikli_dev.principiamagica.book.page.BookMultiRecipePage;
import com.klikli_dev.principiamagica.client.book.page.BookCrystallisationRecipePageRenderer;
import com.klikli_dev.principiamagica.client.book.page.BookDryingRecipePageRenderer;
import com.klikli_dev.principiamagica.client.book.page.BookImbuingRecipePageRenderer;
import com.klikli_dev.principiamagica.client.book.page.BookLibationRecipePageRenderer;
import com.klikli_dev.principiamagica.client.book.page.BookMultiRecipePageRenderer;
import com.klikli_dev.principiamagica.client.hud.CrosshairHud;
import com.klikli_dev.principiamagica.client.render.GlowRenderTypes;
import com.klikli_dev.principiamagica.content.archaeology.scarab.client.ScarabClientState;
import com.klikli_dev.principiamagica.content.archaeology.scarab.client.ScarabEntityRenderer;
import com.klikli_dev.principiamagica.content.archaeology.scarab.client.ScarabInput;
import com.klikli_dev.principiamagica.content.golem.client.ClientGolemWorkplaceCache;
import com.klikli_dev.principiamagica.content.golem.client.CourierDoubleRenderer;
import com.klikli_dev.principiamagica.content.golem.client.GolemRenderer;
import com.klikli_dev.principiamagica.content.golem.client.gui.GolemScreen;
import com.klikli_dev.principiamagica.content.golem.item.client.RecipeTabletScreen;
import com.klikli_dev.principiamagica.content.coffer.client.CofferScreen;
import com.klikli_dev.principiamagica.content.research.desk.client.ScribesDeskScreen;
import com.klikli_dev.principiamagica.content.readings.client.ClientReadings;
import com.klikli_dev.principiamagica.content.sight.ClientSight;
import com.klikli_dev.principiamagica.content.sight.client.EyeSlot;
import com.klikli_dev.principiamagica.content.sight.client.EyeReader;
import com.klikli_dev.principiamagica.content.sight.client.SightGlints;
import com.klikli_dev.principiamagica.content.sight.client.SightOres;
import com.klikli_dev.principiamagica.content.sight.client.SightRenderTypes;
import com.klikli_dev.principiamagica.content.sight.client.SightSparkleRenderer;
import com.klikli_dev.principiamagica.content.sight.client.EyeScreenMode;
import com.klikli_dev.principiamagica.content.sight.client.EyeSlotHud;
import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceInput;
import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceOverlayRenderer;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.client.ArchiveBuildHelpClient;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.client.ArchiveBuildHelpRenderer;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.client.ArchiveIndexRenderer;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.client.ArchiveSlateRenderer;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.client.ArchiveStandaloneModels;
import com.klikli_dev.principiamagica.content.golem.workshop.client.WorkshopInfoClient;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.ClientOrderBoard;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.OrderBoardScreen;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.WorldPickMode;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.client.AstrolabeRingRenderer;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.client.WaterClockRenderer;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.client.OrreryClientRenderer;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.client.OrreryPlacementClient;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.client.OrreryStandaloneModels;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.client.ScribalOrreryRenderer;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.client.TabletShelfRenderer;
import com.klikli_dev.principiamagica.content.golem.workshop.client.WorkshopHighlights;
import com.klikli_dev.principiamagica.content.golem.workshop.client.WorkshopRenderer;
import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceRenderTypes;
import com.klikli_dev.principiamagica.content.item.client.SandalsArmor;
import com.klikli_dev.principiamagica.content.libation.LibationClientEffects;
import com.klikli_dev.principiamagica.content.libation.client.AnointingPourParticleGroup;
import com.klikli_dev.principiamagica.content.libation.client.AnointingPourParticleProvider;
import com.klikli_dev.principiamagica.content.libation.client.AnointingPourRenderTypes;
import com.klikli_dev.principiamagica.content.libation.client.CenserRangeRenderer;
import com.klikli_dev.principiamagica.content.libation.client.ImbuingTroughRenderer;
import com.klikli_dev.principiamagica.content.libation.client.ClayPhialRenderer;
import com.klikli_dev.principiamagica.content.libation.client.BeamVesselRenderer;
import com.klikli_dev.principiamagica.content.libation.client.VesselRenderer;
import com.klikli_dev.principiamagica.content.libation.client.DryingSlabRenderer;
import com.klikli_dev.principiamagica.content.seal.client.SealRenderer;
import com.klikli_dev.principiamagica.content.seal.client.SealScreen;
import com.klikli_dev.principiamagica.content.libation.client.LibationEffects;
import com.klikli_dev.principiamagica.content.libation.client.LibationSlabRenderer;
import com.klikli_dev.principiamagica.content.libation.client.ChannelRenderer;
import com.klikli_dev.principiamagica.content.libation.client.SeepJarRenderer;
import com.klikli_dev.principiamagica.content.libation.client.FireLiftRenderer;
import com.klikli_dev.principiamagica.content.libation.client.FireRiserRenderer;
import com.klikli_dev.principiamagica.content.libation.client.LibationSpoutRenderer;
import com.klikli_dev.principiamagica.content.libation.client.PrincipleDripParticle;
import com.klikli_dev.principiamagica.content.libation.client.PrincipleSplashParticle;
import com.klikli_dev.principiamagica.client.tooltip.TooltipHandler;
import com.klikli_dev.principiamagica.client.recipe.ClientRecipes;
import com.klikli_dev.principiamagica.content.libation.client.LibationTint;
import com.klikli_dev.principiamagica.content.libation.gauge.client.PrincipleGaugeScreen;
import com.klikli_dev.principiamagica.content.meridian.client.MeridianAimInput;
import com.klikli_dev.principiamagica.content.meridian.client.MeridianDaisRenderer;
import com.klikli_dev.principiamagica.content.meridian.client.MeridianRenderTypes;
import com.klikli_dev.principiamagica.content.meridian.client.MeridianSightingRenderer;
import com.klikli_dev.principiamagica.content.meridian.client.MeridianStandaloneModels;
import com.klikli_dev.principiamagica.content.meridian.client.OpticHeadRenderer;
import com.klikli_dev.principiamagica.content.stylus.client.CastingStylusHud;
import com.klikli_dev.principiamagica.content.stylus.client.CastingStylusInput;
import com.klikli_dev.principiamagica.content.stylus.client.PassageAnchorElevatorInput;
import com.klikli_dev.principiamagica.content.stylus.client.ClientPassageAnchors;
import com.klikli_dev.principiamagica.content.stylus.client.ClientWardHits;
import com.klikli_dev.principiamagica.content.stylus.client.ClientWardedBlocks;
import com.klikli_dev.principiamagica.content.stylus.client.PassageAnchorEditScreen;
import com.klikli_dev.principiamagica.content.stylus.client.PassageAnchorRenderer;
import com.klikli_dev.principiamagica.content.stylus.client.WardedBlocksRenderer;
import com.klikli_dev.principiamagica.content.stylus.client.LunarCrescentRenderer;
import com.klikli_dev.principiamagica.content.stylus.client.StylusBeamRenderer;
import com.klikli_dev.principiamagica.content.stylus.client.StylusChannelRenderer;
import com.klikli_dev.principiamagica.content.stylus.client.StylusChargeProperty;
import com.klikli_dev.principiamagica.content.stylus.client.StylusPulseRenderer;
import com.klikli_dev.principiamagica.content.stylus.client.SunMoteNodes;
import com.klikli_dev.principiamagica.content.stylus.pouch.LensPouchScreen;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorClientHooks;
import com.klikli_dev.principiamagica.content.stylus.world.SunMoteClientHooks;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import net.neoforged.neoforge.client.event.RegisterSelectItemModelPropertyEvent;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import com.klikli_dev.principiamagica.registry.MenuRegistry;
import com.klikli_dev.principiamagica.registry.ParticleTypeRegistry;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleGroupsEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(value = PrincipiaMagica.MODID, dist = Dist.CLIENT)
public class PrincipiaMagicaClient {
    public PrincipiaMagicaClient(IEventBus modEventBus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        ConfigMigration.migrateFile(
                FMLPaths.CONFIGDIR.get().resolve(ConfigMigration.CLIENT_FILE_NAME),
                ConfigMigration.CLIENT_MAPPINGS,
                ClientConfig.SPEC
        );
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        GuiStyles.register();
        ClientWardedBlocks.install();
        SunMoteClientHooks.install(SunMoteNodes.INSTANCE);
        PassageAnchorClientHooks.install(PassageAnchorEditScreen::open);
        PageRendererRegistry.registerPageRenderer(BookImbuingRecipePage.ID, page -> new BookImbuingRecipePageRenderer((BookImbuingRecipePage) page));
        PageRendererRegistry.registerPageRenderer(BookDryingRecipePage.ID, page -> new BookDryingRecipePageRenderer((BookDryingRecipePage) page));
        PageRendererRegistry.registerPageRenderer(BookCrystallisationRecipePage.ID, page -> new BookCrystallisationRecipePageRenderer((BookCrystallisationRecipePage) page));
        PageRendererRegistry.registerPageRenderer(BookLibationRecipePage.ID, page -> new BookLibationRecipePageRenderer((BookLibationRecipePage) page));
        PageRendererRegistry.registerPageRenderer(BookMultiRecipePage.ID, page -> new BookMultiRecipePageRenderer((BookMultiRecipePage) page));

        modEventBus.addListener(SandalsArmor::onRegisterLayerDefinitions);
        modEventBus.addListener(SandalsArmor::onRegisterClientExtensions);
        modEventBus.addListener(PrincipiaMagicaClient::onRegisterEntityRenderers);
        modEventBus.addListener(PrincipiaMagicaClient::onRegisterMenuScreens);
        modEventBus.addListener(PrincipiaMagicaClient::onRegisterParticleProviders);
        modEventBus.addListener(PrincipiaMagicaClient::onRegisterParticleGroups);
        modEventBus.addListener(PrincipiaMagicaClient::onRegisterSpecialModelRenderers);
        modEventBus.addListener(PrincipiaMagicaClient::onRegisterFluidModels);
        modEventBus.addListener(OrreryStandaloneModels::onRegisterStandalone);
        modEventBus.addListener(ArchiveStandaloneModels::onRegisterStandalone);
        modEventBus.addListener(MeridianStandaloneModels::onRegisterStandalone);
        modEventBus.addListener(WorkplaceRenderTypes::onRegisterRenderPipelines);
        modEventBus.addListener(MeridianRenderTypes::onRegisterRenderPipelines);
        modEventBus.addListener(SightRenderTypes::onRegisterRenderPipelines);
        modEventBus.addListener(GlowRenderTypes::onRegisterRenderPipelines);
        modEventBus.addListener(EyeSlot::onRegisterKeyMappings);
        modEventBus.addListener(EyeSlotHud::onRegisterGuiLayers);
        modEventBus.addListener(CastingStylusInput::onRegisterKeyMappings);
        modEventBus.addListener(CastingStylusHud::onRegisterGuiLayers);
        modEventBus.addListener((RegisterSelectItemModelPropertyEvent event) ->
                event.register(PrincipiaMagica.loc("stylus_charge"), StylusChargeProperty.TYPE));
        LibationClientEffects.install(new LibationEffects());
        WorkplaceOverlayRenderer workplaceOverlay = new WorkplaceOverlayRenderer();
        WorkshopRenderer workshopRenderer = new WorkshopRenderer();
        ArchiveBuildHelpRenderer archiveBuildHelpRenderer = new ArchiveBuildHelpRenderer();
        CrosshairHud crosshairHud = new CrosshairHud();
        modEventBus.addListener(crosshairHud::onRegisterGuiLayers);
        OrreryClientRenderer orreryClientRenderer = new OrreryClientRenderer();
        NeoForge.EVENT_BUS.addListener(workplaceOverlay::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(workshopRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(CenserRangeRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(MeridianSightingRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(MeridianAimInput::onMouseScrolling);
        NeoForge.EVENT_BUS.addListener(StylusBeamRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(StylusBeamRenderer::onLoggingIn);
        NeoForge.EVENT_BUS.addListener(StylusBeamRenderer::onClone);
        NeoForge.EVENT_BUS.addListener(StylusBeamRenderer::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(StylusBeamRenderer::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(StylusChannelRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(StylusChannelRenderer::onLoggingIn);
        NeoForge.EVENT_BUS.addListener(StylusChannelRenderer::onClone);
        NeoForge.EVENT_BUS.addListener(StylusChannelRenderer::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(StylusChannelRenderer::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(StylusPulseRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(StylusPulseRenderer::onLoggingIn);
        NeoForge.EVENT_BUS.addListener(StylusPulseRenderer::onClone);
        NeoForge.EVENT_BUS.addListener(StylusPulseRenderer::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(StylusPulseRenderer::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(SunMoteNodes::onClientTick);
        NeoForge.EVENT_BUS.addListener(SunMoteNodes::onLoggingIn);
        NeoForge.EVENT_BUS.addListener(SunMoteNodes::onClone);
        NeoForge.EVENT_BUS.addListener(SunMoteNodes::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(SunMoteNodes::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(ClientWardedBlocks::onLoggingIn);
        NeoForge.EVENT_BUS.addListener(ClientWardedBlocks::onClone);
        NeoForge.EVENT_BUS.addListener(ClientWardedBlocks::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(ClientWardedBlocks::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(ClientWardedBlocks::onChunkUnload);
        NeoForge.EVENT_BUS.addListener(ClientWardHits::onLoggingIn);
        NeoForge.EVENT_BUS.addListener(ClientWardHits::onClone);
        NeoForge.EVENT_BUS.addListener(ClientWardHits::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(ClientWardHits::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(WardedBlocksRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(WardedBlocksRenderer::onLoggingIn);
        NeoForge.EVENT_BUS.addListener(WardedBlocksRenderer::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(WardedBlocksRenderer::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(ClientPassageAnchors::onLoggingIn);
        NeoForge.EVENT_BUS.addListener(ClientPassageAnchors::onClone);
        NeoForge.EVENT_BUS.addListener(ClientPassageAnchors::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(ClientPassageAnchors::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(PassageAnchorRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(PassageAnchorRenderer::onLoggingIn);
        NeoForge.EVENT_BUS.addListener(PassageAnchorRenderer::onClone);
        NeoForge.EVENT_BUS.addListener(PassageAnchorRenderer::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(PassageAnchorRenderer::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(PassageAnchorElevatorInput::onMovementInputUpdate);
        NeoForge.EVENT_BUS.addListener(PassageAnchorElevatorInput::onLoggingIn);
        NeoForge.EVENT_BUS.addListener(PassageAnchorElevatorInput::onClone);
        NeoForge.EVENT_BUS.addListener(PassageAnchorElevatorInput::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(PassageAnchorElevatorInput::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(CastingStylusHud::onLoggingIn);
        NeoForge.EVENT_BUS.addListener(CastingStylusHud::onClone);
        NeoForge.EVENT_BUS.addListener(CastingStylusHud::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(CastingStylusHud::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(CastingStylusInput::onClientTick);
        NeoForge.EVENT_BUS.addListener(CastingStylusInput::onLoggingIn);
        NeoForge.EVENT_BUS.addListener(CastingStylusInput::onClone);
        NeoForge.EVENT_BUS.addListener(CastingStylusInput::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(CastingStylusInput::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, CastingStylusInput::onMouseScrolling);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, CastingStylusInput::onInteractionKeyMapping);
        NeoForge.EVENT_BUS.addListener(workplaceOverlay::onClientTick);
        NeoForge.EVENT_BUS.addListener(WorkshopInfoClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(ArchiveBuildHelpClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(ArchiveBuildHelpClient::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(archiveBuildHelpRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(WorkplaceInput::onMouseScrolling);
        NeoForge.EVENT_BUS.addListener(WorkplaceInput::onInteractionKeyMapping);
        NeoForge.EVENT_BUS.addListener(WorldPickMode::onClientTick);
        NeoForge.EVENT_BUS.addListener(WorldPickMode::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, WorldPickMode::onInteractionKeyMapping);
        NeoForge.EVENT_BUS.addListener(WorldPickMode::onScreenOpening);
        NeoForge.EVENT_BUS.addListener(WorldPickMode::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(OrreryPlacementClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(OrreryPlacementClient::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, OrreryPlacementClient::onMouseScrolling);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, OrreryPlacementClient::onInteractionKeyMapping);
        NeoForge.EVENT_BUS.addListener(orreryClientRenderer::onClientTick);
        NeoForge.EVENT_BUS.addListener(orreryClientRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, EyeSlot::onInteractionKeyMapping);
        NeoForge.EVENT_BUS.addListener(EyeSlot::onMouseScrolling);
        NeoForge.EVENT_BUS.addListener(EyeSlot::onKeyInput);
        NeoForge.EVENT_BUS.addListener(EyeSlot::onClientTick);
        NeoForge.EVENT_BUS.addListener(EyeReader::onClientTick);
        NeoForge.EVENT_BUS.addListener(EyeScreenMode::onForeground);
        NeoForge.EVENT_BUS.addListener(EyeScreenMode::onRender);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, EyeScreenMode::onMouseButtonPressed);
        NeoForge.EVENT_BUS.addListener(EyeScreenMode::onMouseButtonReleased);
        NeoForge.EVENT_BUS.addListener(EyeScreenMode::onMouseDragged);
        NeoForge.EVENT_BUS.addListener(EyeScreenMode::onGatherTooltip);
        NeoForge.EVENT_BUS.addListener(EyeScreenMode::onClosing);
        NeoForge.EVENT_BUS.addListener(EyeScreenMode::onClientTick);
        NeoForge.EVENT_BUS.addListener(ClientRecipes::onRecipesReceived);
        NeoForge.EVENT_BUS.addListener(ClientRecipes::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(ClientGolemWorkplaceCache::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(ClientGolemWorkplaceCache::onEntityLeaveLevel);
        NeoForge.EVENT_BUS.addListener(ClientReadings::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(ClientSight::onClientTick);
        NeoForge.EVENT_BUS.addListener(ClientSight::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(SightGlints::onClientTick);
        SightSparkleRenderer sightSparkleRenderer = new SightSparkleRenderer();
        NeoForge.EVENT_BUS.addListener(sightSparkleRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(SightOres::onClientTick);
        NeoForge.EVENT_BUS.addListener(ScarabInput::onMouseScrolling);
        NeoForge.EVENT_BUS.addListener(ScarabClientState::onClientTick);
        NeoForge.EVENT_BUS.addListener(ScarabClientState::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(WorkshopHighlights::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(ClientOrderBoard::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(TooltipHandler::onItemTooltip);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> AnointingPourParticleProvider.clear());
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload event) -> {
            if (event.getLevel().isClientSide()) {
                AnointingPourParticleProvider.clear();
            }
        });
    }

    public static void onRegisterEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(EntityTypeRegistry.GOLEM.get(), GolemRenderer::new);
        event.registerEntityRenderer(EntityTypeRegistry.COURIER_DOUBLE.get(), CourierDoubleRenderer::new);
        event.registerEntityRenderer(EntityTypeRegistry.SEEKING_SCARAB.get(), ScarabEntityRenderer::new);
        event.registerEntityRenderer(EntityTypeRegistry.LUNAR_CRESCENT.get(), LunarCrescentRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.LIBATION_SLAB.get(), LibationSlabRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.LIBATION_SPOUT.get(), LibationSpoutRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.DRYING_SLAB.get(), DryingSlabRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.SEAL.get(), SealRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.IMBUING_TROUGH.get(), ImbuingTroughRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.WABET_BASIN.get(), VesselRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.STEEPING_JAR.get(), VesselRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.ALEMBIC.get(), VesselRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.NATRON_BED.get(), VesselRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.STORAGE_JAR.get(), VesselRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.NEMSET_JAR.get(), VesselRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.LOTUS_VASE.get(), VesselRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.PAPYRUS_VASE.get(), VesselRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.SEMA_TABLE.get(), VesselRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.DREGS_JAR.get(), VesselRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.LUSTRAL_BASIN.get(), BeamVesselRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.ABZU_BASIN.get(), BeamVesselRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.FERMENTING_VAT.get(), VesselRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.ALABASTER_AMPHORA.get(), VesselRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.ALABASTER_LOTUS_VASE.get(), VesselRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.ALABASTER_PAPYRUS_VASE.get(), VesselRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.LIBATION_CHANNEL.get(), ChannelRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.FIRE_LIFT.get(), FireLiftRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.FIRE_RISER.get(), FireRiserRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.SEEP_JAR.get(), SeepJarRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.TABLET_SHELF.get(), TabletShelfRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.MERIDIAN_DAIS.get(), MeridianDaisRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.CELESTIAL_COLLECTOR.get(), OpticHeadRenderer::collector);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.RELAY_MIRROR.get(), OpticHeadRenderer::mirror);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.LENS_STAND.get(), OpticHeadRenderer::lens);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.LIBATION_PRISM.get(), OpticHeadRenderer::libationPrism);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.SPLITTER_PRISM.get(), OpticHeadRenderer::splitter);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.SCRIBAL_ORRERY.get(), ScribalOrreryRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.WATER_CLOCK.get(), WaterClockRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.ASTROLABE_RING.get(), AstrolabeRingRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.ARCHIVE_SLATE.get(), ArchiveSlateRenderer::new);
        event.registerBlockEntityRenderer(BlockEntityTypeRegistry.ARCHIVE_INDEX.get(), ArchiveIndexRenderer::new);
    }

    public static void onRegisterMenuScreens(RegisterMenuScreensEvent event) {
        event.register(MenuRegistry.GOLEM.get(), GolemScreen::new);
        event.register(MenuRegistry.SCRIBES_DESK.get(), ScribesDeskScreen::new);
        event.register(MenuRegistry.COFFER.get(), CofferScreen::new);
        event.register(MenuRegistry.SEAL.get(), SealScreen::new);
        event.register(MenuRegistry.ORDER_BOARD.get(), OrderBoardScreen::new);
        event.register(MenuRegistry.RECIPE_TABLET.get(), RecipeTabletScreen::new);
        event.register(MenuRegistry.PRINCIPLE_GAUGE.get(), PrincipleGaugeScreen::new);
        event.register(MenuRegistry.LENS_POUCH.get(), LensPouchScreen::new);
    }

    public static void onRegisterParticleProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ParticleTypeRegistry.PRINCIPLE_DRIP.get(), PrincipleDripParticle.Provider::new);
        event.registerSpriteSet(ParticleTypeRegistry.PRINCIPLE_SPLASH.get(), PrincipleSplashParticle.Provider::new);
        event.registerSpecial(ParticleTypeRegistry.ANOINTING_POUR.get(), new AnointingPourParticleProvider());
    }

    public static void onRegisterParticleGroups(RegisterParticleGroupsEvent event) {
        event.register(AnointingPourRenderTypes.GROUP, AnointingPourParticleGroup::new);
    }

    public static void onRegisterSpecialModelRenderers(RegisterSpecialModelRendererEvent event) {
        event.register(PrincipiaMagica.loc("clay_phial"), ClayPhialRenderer.Unbaked.MAP_CODEC);
    }

    public static void onRegisterFluidModels(RegisterFluidModelsEvent event) {
        Identifier waterStill = Identifier.withDefaultNamespace("block/water_still");
        Identifier waterFlow = Identifier.withDefaultNamespace("block/water_flow");
        event.register(new FluidModel.Unbaked(
                new Material(waterStill),
                new Material(waterFlow),
                null,
                LibationTint.INSTANCE
        ), FluidRegistry.LIBATION.get());
    }
}
