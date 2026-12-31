// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jade;

import net.minecraft.world.level.block.Block;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlock;
import com.klikli_dev.principiamagica.content.libation.incense.CenserBlock;
import com.klikli_dev.principiamagica.content.libation.lamp.GlazedLampBlock;
import com.klikli_dev.principiamagica.content.libation.drying.DryingSlabBlock;
import com.klikli_dev.principiamagica.content.libation.lift.FireLiftBlock;
import com.klikli_dev.principiamagica.content.libation.lift.FireRiserBlock;
import com.klikli_dev.principiamagica.content.libation.spout.SpoutBlock;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlock;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlock;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlock;
import com.klikli_dev.principiamagica.content.meridian.block.CelestialCollectorBlock;
import com.klikli_dev.principiamagica.content.meridian.block.LensStandBlock;
import com.klikli_dev.principiamagica.content.meridian.block.LibationPrismBlock;
import com.klikli_dev.principiamagica.content.meridian.block.MeridianDaisBlock;
import com.klikli_dev.principiamagica.content.meridian.block.RelayMirrorBlock;
import com.klikli_dev.principiamagica.content.meridian.block.SplitterPrismBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.ScribalOrreryBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.WaterClockBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.mat.WorkMatBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveIndexBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlock;
import com.klikli_dev.principiamagica.content.seal.SealBlock;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * Jade integration: the libation hosts show their libation, and not Jade's generic fluid rows for it. Jade finds this class by its
 * annotation, so nothing loads it when Jade is absent.
 */
@WailaPlugin
public class PrincipiaMagicaJadePlugin implements IWailaPlugin {

    @Override
    public void register(IWailaCommonRegistration registration) {
        HiddenFluidStorage hidden = HiddenFluidStorage.INSTANCE;
        registration.registerFluidStorage(hidden, LibationSlabBlock.class);
        registration.registerFluidStorage(hidden, ImbuingTroughBlock.class);
        registration.registerFluidStorage(hidden, VesselBlock.class);
        registration.registerFluidStorage(hidden, ChannelBlock.class);
        registration.registerFluidStorage(hidden, FireLiftBlock.class);
        registration.registerFluidStorage(hidden, LibationPrismBlock.class);
        registration.registerItemStorage(HiddenItemStorage.INSTANCE, ImbuingTroughBlock.class);
        registration.registerItemStorage(HiddenItemStorage.INSTANCE, FireLiftBlock.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        LibationJadeProvider provider = new LibationJadeProvider();
        registration.registerBlockComponent(provider, LibationSlabBlock.class);
        registration.registerBlockComponent(provider, ImbuingTroughBlock.class);
        registration.registerBlockComponent(provider, VesselBlock.class);
        registration.registerBlockComponent(provider, ChannelBlock.class);
        registration.registerBlockComponent(provider, DryingSlabBlock.class);
        registration.registerBlockComponent(provider, SpoutBlock.class);
        registration.registerBlockComponent(provider, FireLiftBlock.class);
        registration.registerBlockComponent(provider, FireRiserBlock.class);
        registration.registerBlockComponent(provider, CenserBlock.class);
        registration.registerBlockComponent(provider, GlazedLampBlock.class);
        registration.registerBlockComponent(provider, MeridianDaisBlock.class);
        registration.registerBlockComponent(provider, CelestialCollectorBlock.class);
        registration.registerBlockComponent(provider, RelayMirrorBlock.class);
        registration.registerBlockComponent(provider, LensStandBlock.class);
        registration.registerBlockComponent(provider, LibationPrismBlock.class);
        registration.registerBlockComponent(provider, SplitterPrismBlock.class);
        registration.registerFluidStorageClient(HiddenFluidStorage.INSTANCE);
        registration.registerItemStorageClient(HiddenItemStorage.INSTANCE);
        WorkshopJadeProvider workshopJade = new WorkshopJadeProvider();
        registration.registerBlockComponent(new WorkshopMachineJadeProvider(), Block.class);
        registration.registerBlockComponent(workshopJade, SealBlock.class);
        registration.registerBlockComponent(workshopJade, OrderBoardBlock.class);
        registration.registerBlockComponent(workshopJade, ScribalOrreryBlock.class);
        registration.registerBlockComponent(workshopJade, WaterClockBlock.class);
        registration.registerBlockComponent(workshopJade, WorkMatBlock.class);
        registration.registerBlockComponent(workshopJade, TabletShelfBlock.class);
        registration.registerBlockComponent(workshopJade, ArchiveSlateBlock.class);
        registration.registerBlockComponent(workshopJade, ArchiveIndexBlock.class);
    }
}
