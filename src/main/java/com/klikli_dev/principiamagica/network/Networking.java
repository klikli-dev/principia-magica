// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.network.messages.MessageClearContainerLinks;
import com.klikli_dev.principiamagica.network.messages.MessageCycleScarabTarget;
import com.klikli_dev.principiamagica.network.messages.MessageCycleStylusLens;
import com.klikli_dev.principiamagica.network.messages.MessagePouchAutoSlip;
import com.klikli_dev.principiamagica.network.messages.MessageStylusBeam;
import com.klikli_dev.principiamagica.network.messages.MessageStylusCut;
import com.klikli_dev.principiamagica.network.messages.MessageStylusPulse;
import com.klikli_dev.principiamagica.network.messages.MessageStylusSiphon;
import com.klikli_dev.principiamagica.network.messages.MessageStylusRevealPulse;
import com.klikli_dev.principiamagica.network.messages.MessageSyncWardedBlocks;
import com.klikli_dev.principiamagica.network.messages.MessageWardHit;
import com.klikli_dev.principiamagica.network.messages.MessageWardHitRequest;
import com.klikli_dev.principiamagica.network.messages.MessagePassageAnchorDelta;
import com.klikli_dev.principiamagica.network.messages.MessagePassageAnchorElevator;
import com.klikli_dev.principiamagica.network.messages.MessagePassageAnchorTeleport;
import com.klikli_dev.principiamagica.network.messages.MessagePassageAnchorUse;
import com.klikli_dev.principiamagica.network.messages.MessageSyncPassageAnchors;
import com.klikli_dev.principiamagica.network.messages.MessageUpdatePassageAnchor;
import com.klikli_dev.principiamagica.network.messages.MessageToggleStylusMode;
import com.klikli_dev.principiamagica.network.messages.MessageEraseZone;
import com.klikli_dev.principiamagica.network.messages.MessageLeaveSharedStorage;
import com.klikli_dev.principiamagica.network.messages.MessageLiftPending;
import com.klikli_dev.principiamagica.network.messages.MessageStepOpticPitch;
import com.klikli_dev.principiamagica.network.messages.MessagePickUpCorner;
import com.klikli_dev.principiamagica.network.messages.MessageResizeCorner;
import com.klikli_dev.principiamagica.network.messages.MessageScarabFeedback;
import com.klikli_dev.principiamagica.network.messages.MessageSealAction;
import com.klikli_dev.principiamagica.network.messages.MessageSealConfig;
import com.klikli_dev.principiamagica.network.messages.MessageSetGaugeFilter;
import com.klikli_dev.principiamagica.network.messages.MessageSyncGaugeFilter;
import com.klikli_dev.principiamagica.network.messages.MessageMachineTabletAction;
import com.klikli_dev.principiamagica.network.messages.MessageTabletAction;
import com.klikli_dev.principiamagica.network.messages.MessageSetCraftTarget;
import com.klikli_dev.principiamagica.network.messages.MessageSetGolemMode;
import com.klikli_dev.principiamagica.network.messages.MessageSetJobOption;
import com.klikli_dev.principiamagica.network.messages.MessageSightPreview;
import com.klikli_dev.principiamagica.network.messages.MessageOpenOrderBoard;
import com.klikli_dev.principiamagica.network.messages.MessageOrreryPlace;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopAction;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopHighlights;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopMoveResult;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopOutcome;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopInfo;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopInfoRequest;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopPlace;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopPlaceResult;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopPreview;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopPreviewRequest;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopSnapshot;
import com.klikli_dev.principiamagica.network.messages.MessageSightPreviewRequest;
import com.klikli_dev.principiamagica.network.messages.MessageSightRead;
import com.klikli_dev.principiamagica.network.messages.MessageScribesDeskAction;
import com.klikli_dev.principiamagica.network.messages.MessageScribesDeskView;
import com.klikli_dev.principiamagica.network.messages.MessageSyncReadings;
import com.klikli_dev.principiamagica.network.messages.MessageTargetLink;
import com.klikli_dev.principiamagica.network.messages.MessageSyncGolemWorkplace;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public class Networking {

    public static void register(final RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(PrincipiaMagica.MODID);

        //to client
        registrar.playToClient(MessageSyncGolemWorkplace.TYPE, MessageSyncGolemWorkplace.STREAM_CODEC, MessageHandler::handle);
        registrar.playToClient(MessageSyncReadings.TYPE, MessageSyncReadings.STREAM_CODEC, MessageHandler::handle);
        registrar.playToClient(MessageScribesDeskView.TYPE, MessageScribesDeskView.STREAM_CODEC, MessageHandler::handle);
        registrar.playToClient(MessageScarabFeedback.TYPE, MessageScarabFeedback.STREAM_CODEC, MessageHandler::handle);
        registrar.playToClient(MessageSightPreview.TYPE, MessageSightPreview.STREAM_CODEC, MessageHandler::handle);
        registrar.playToClient(MessageWorkshopHighlights.TYPE, MessageWorkshopHighlights.STREAM_CODEC, MessageHandler::handle);
        registrar.playToClient(MessageWorkshopSnapshot.TYPE, MessageWorkshopSnapshot.STREAM_CODEC, MessageHandler::handle);
        registrar.playToClient(MessageWorkshopOutcome.TYPE, MessageWorkshopOutcome.STREAM_CODEC, MessageHandler::handle);
        registrar.playToClient(MessageWorkshopMoveResult.TYPE, MessageWorkshopMoveResult.STREAM_CODEC, MessageHandler::handle);
        registrar.playToClient(MessageWorkshopPlaceResult.TYPE, MessageWorkshopPlaceResult.STREAM_CODEC, MessageHandler::handle);
        registrar.playToClient(MessageWorkshopPreview.TYPE, MessageWorkshopPreview.STREAM_CODEC, MessageHandler::handle);
        registrar.playToClient(MessageWorkshopInfo.TYPE, MessageWorkshopInfo.STREAM_CODEC, MessageHandler::handle);
        registrar.playToClient(MessageStylusBeam.TYPE, MessageStylusBeam.STREAM_CODEC, MessageHandler::handle);
        registrar.playToClient(MessageStylusPulse.TYPE, MessageStylusPulse.STREAM_CODEC, MessageHandler::handle);
        registrar.playToClient(MessageStylusSiphon.TYPE, MessageStylusSiphon.STREAM_CODEC, MessageHandler::handle);
        registrar.playToClient(MessageStylusCut.TYPE, MessageStylusCut.STREAM_CODEC, MessageHandler::handle);
        registrar.playToClient(MessageStylusRevealPulse.TYPE, MessageStylusRevealPulse.STREAM_CODEC, MessageHandler::handle);
        registrar.playToClient(MessageSyncWardedBlocks.TYPE, MessageSyncWardedBlocks.STREAM_CODEC, MessageHandler::handle);
        registrar.playToClient(MessageWardHit.TYPE, MessageWardHit.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageWardHitRequest.TYPE, MessageWardHitRequest.STREAM_CODEC, MessageHandler::handle);
        registrar.playToClient(MessageSyncPassageAnchors.TYPE, MessageSyncPassageAnchors.STREAM_CODEC, MessageHandler::handle);
        registrar.playToClient(MessagePassageAnchorDelta.TYPE, MessagePassageAnchorDelta.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessagePassageAnchorTeleport.TYPE, MessagePassageAnchorTeleport.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessagePassageAnchorElevator.TYPE, MessagePassageAnchorElevator.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessagePassageAnchorUse.TYPE, MessagePassageAnchorUse.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageUpdatePassageAnchor.TYPE, MessageUpdatePassageAnchor.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageScribesDeskAction.TYPE, MessageScribesDeskAction.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageCycleStylusLens.TYPE, MessageCycleStylusLens.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageToggleStylusMode.TYPE, MessageToggleStylusMode.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessagePouchAutoSlip.TYPE, MessagePouchAutoSlip.STREAM_CODEC, MessageHandler::handle);

        //to server
        registrar.playToServer(MessageSetGolemMode.TYPE, MessageSetGolemMode.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageSetCraftTarget.TYPE, MessageSetCraftTarget.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageSetJobOption.TYPE, MessageSetJobOption.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageClearContainerLinks.TYPE, MessageClearContainerLinks.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageLeaveSharedStorage.TYPE, MessageLeaveSharedStorage.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageTargetLink.TYPE, MessageTargetLink.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageEraseZone.TYPE, MessageEraseZone.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageLiftPending.TYPE, MessageLiftPending.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageStepOpticPitch.TYPE, MessageStepOpticPitch.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageResizeCorner.TYPE, MessageResizeCorner.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessagePickUpCorner.TYPE, MessagePickUpCorner.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageSightRead.TYPE, MessageSightRead.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageSightPreviewRequest.TYPE, MessageSightPreviewRequest.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageCycleScarabTarget.TYPE, MessageCycleScarabTarget.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageSealAction.TYPE, MessageSealAction.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageTabletAction.TYPE, MessageTabletAction.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageMachineTabletAction.TYPE, MessageMachineTabletAction.STREAM_CODEC, MessageHandler::handle);
        registrar.playToClient(MessageSealConfig.TYPE, MessageSealConfig.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageSetGaugeFilter.TYPE, MessageSetGaugeFilter.STREAM_CODEC, MessageHandler::handle);
        registrar.playToClient(MessageSyncGaugeFilter.TYPE, MessageSyncGaugeFilter.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageWorkshopAction.TYPE, MessageWorkshopAction.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageWorkshopPlace.TYPE, MessageWorkshopPlace.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageOpenOrderBoard.TYPE, MessageOpenOrderBoard.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageOrreryPlace.TYPE, MessageOrreryPlace.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageWorkshopPreviewRequest.TYPE, MessageWorkshopPreviewRequest.STREAM_CODEC, MessageHandler::handle);
        registrar.playToServer(MessageWorkshopInfoRequest.TYPE, MessageWorkshopInfoRequest.STREAM_CODEC, MessageHandler::handle);
    }

    public static <T extends Message> void sendTo(ServerPlayer player, T message) {
        if (player.connection != null && player.connection.hasChannel(message)) {
            PacketDistributor.sendToPlayer(player, message);
        }
    }

    public static <T extends Message> void sendToServer(T message) {
        ClientPacketDistributor.sendToServer(message);
    }
}
