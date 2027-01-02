// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.registry;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayload;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayloads;
import net.minecraft.resources.Identifier;
import com.klikli_dev.principiamagica.content.archaeology.scarab.ScarabData;
import com.klikli_dev.principiamagica.content.archaeology.seal.CylinderSealData;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStorage;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardBinding;
import com.klikli_dev.principiamagica.content.golem.workshop.board.SavedBoardLinks;
import com.klikli_dev.principiamagica.content.golem.spec.GolemSpec;
import com.klikli_dev.principiamagica.content.golem.workplace.PendingGlyph;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedMembership;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.libation.gauge.PrincipleGaugeChain;
import com.klikli_dev.principiamagica.content.libation.slab.QueuedOffering;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselPass;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusData;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealKind;
import com.klikli_dev.principiamagica.content.stylus.item.StylusCollet;
import com.klikli_dev.principiamagica.content.stylus.item.StylusHandle;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.klikli_dev.principiamagica.content.stylus.item.StylusShaft;
import com.mojang.serialization.Codec;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.UUID;

public class DataComponentRegistry {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, PrincipiaMagica.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GolemSpec>> GOLEM_SPEC = DATA_COMPONENTS.registerComponentType("golem_spec", builder -> builder
            .persistent(GolemSpec.CODEC)
            .networkSynchronized(GolemSpec.STREAM_CODEC)
            .cacheEncoding()
    );

    /**
     * Absolute workplace (world positions with dimension-stamped footprints) of a golem picked up with the stylus.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Workplace>> GOLEM_WORKPLACE = DATA_COMPONENTS.registerComponentType("golem_workplace", builder -> builder
            .persistent(Workplace.CODEC)
            .networkSynchronized(Workplace.STREAM_CODEC)
    );

    /**
     * The shared storage a golem picked up with the stylus was a member of, and the id it was listed under. Placing the item again replaces
     * that id with the new golem's id, so the golem stays a member.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SharedMembership>> GOLEM_SHARED_STORAGE = DATA_COMPONENTS.registerComponentType("golem_shared_storage", builder -> builder
            .persistent(SharedMembership.CODEC)
            .networkSynchronized(SharedMembership.STREAM_CODEC)
    );

    /**
     * The workshop a picked-up crafting golem belonged to, and the entity id it was listed under. Placing the golem back replaces that id
     * with the new golem's id if the workshop still exists; otherwise the golem is placed with no chests.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SharedMembership>> GOLEM_WORKSHOP = DATA_COMPONENTS.registerComponentType("golem_workshop", builder -> builder
            .persistent(SharedMembership.CODEC)
            .networkSynchronized(SharedMembership.STREAM_CODEC)
    );

    /**
     * The links, parts, and settings remembered by a broken order board item.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SavedBoardLinks>> ORDER_BOARD_LINKS = DATA_COMPONENTS.registerComponentType("order_board_links", builder -> builder
            .persistent(SavedBoardLinks.CODEC)
            .networkSynchronized(SavedBoardLinks.STREAM_CODEC)
    );

    /**
     * The dimension a picked up golem's own container links are in. A golem placed in another dimension keeps them, but they are inactive there.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceKey<Level>>> GOLEM_LINK_DIMENSION = DATA_COMPONENTS.registerComponentType("golem_link_dimension", builder -> builder
            .persistent(Level.RESOURCE_KEY_CODEC)
            .networkSynchronized(ResourceKey.streamCodec(Registries.DIMENSION))
    );

    /**
     * Inventory and equipment of a golem that died or was picked up, restored when the golem is placed again.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GolemStorage>> GOLEM_STORAGE = DATA_COMPONENTS.registerComponentType("golem_storage", builder -> builder
            .persistent(GolemStorage.CODEC)
            .networkSynchronized(GolemStorage.STREAM_CODEC)
    );

    /**
     * Progress of a seshta papyrus: its gaps, what is filled, the probe log and the crossed out candidates.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SeshtaPapyrusData>> SESHTA_PAPYRUS = DATA_COMPONENTS.registerComponentType("seshta_papyrus", builder -> builder
            .persistent(SeshtaPapyrusData.CODEC)
            .networkSynchronized(SeshtaPapyrusData.STREAM_CODEC)
    );

    /**
     * The seshta of a papyrus that was handed out by the book and is not bound to a player yet. Such a papyrus has no {@link #SESHTA_PAPYRUS} data:
     * its gaps depend on the player who binds it, see {@code SeshtaPapyrusItem#bind}.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Identifier>> UNBOUND_SESHTA = DATA_COMPONENTS.registerComponentType("unbound_seshta", builder -> builder
            .persistent(Identifier.CODEC)
            .networkSynchronized(Identifier.STREAM_CODEC)
    );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> STYLUS_SELECTION = DATA_COMPONENTS.registerComponentType("stylus_selection", builder -> builder
            .persistent(UUIDUtil.CODEC)
            .networkSynchronized(UUIDUtil.STREAM_CODEC)
    );

    /**
     * The workshop the stylus has selected on a board. The holder sees its parts glow, see WorkshopSelection.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> STYLUS_WORKSHOP = DATA_COMPONENTS.registerComponentType("stylus_workshop", builder -> builder
            .persistent(UUIDUtil.CODEC)
            .networkSynchronized(UUIDUtil.STREAM_CODEC)
    );

    /**
     * The board a portable order board is bound to, see {@link BoardBinding}. Kept on the item, so it survives a drop and a pickup.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BoardBinding>> ORDER_BOARD_BINDING = DATA_COMPONENTS.registerComponentType("order_board_binding", builder -> builder
            .persistent(BoardBinding.CODEC)
            .networkSynchronized(BoardBinding.STREAM_CODEC)
    );

    /**
     * The golem whose seal hint the stylus has shown, so the hint shows once per selection. Server side only.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> STYLUS_SEAL_HINT = DATA_COMPONENTS.registerComponentType("stylus_seal_hint", builder -> builder
            .persistent(UUIDUtil.CODEC)
    );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<PendingGlyph>> STYLUS_PENDING_GLYPH = DATA_COMPONENTS.registerComponentType("stylus_pending_glyph", builder -> builder
            .persistent(PendingGlyph.CODEC)
            .networkSynchronized(PendingGlyph.STREAM_CODEC)
    );

    /**
     * The aimable Meridian optic currently selected on the stylus for target-to-target auto-aiming.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlobalPos>> STYLUS_OPTIC = DATA_COMPONENTS.registerComponentType("stylus_optic", builder -> builder
            .persistent(GlobalPos.CODEC)
            .networkSynchronized(GlobalPos.STREAM_CODEC)
    );

    /**
     * Relative workplace copied from a golem with the imprint tablet (positions relative to the source golem's anchor).
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Workplace>> IMPRINT_CLIPBOARD = DATA_COMPONENTS.registerComponentType("imprint_clipboard", builder -> builder
            .persistent(Workplace.CODEC)
            .networkSynchronized(Workplace.STREAM_CODEC)
    );

    /**
     * The principle structure of a libation. Identifies the libation fluid resources: only libations of the identical chain merge.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Chain>> CHAIN = DATA_COMPONENTS.registerComponentType("chain", builder -> builder
            .persistent(Chain.CODEC)
            .networkSynchronized(Chain.STREAM_CODEC)
    );

    /**
     * The imbuement of an item made at the Imbuing Trough: its extra principles. Copied through drying, read by golems.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Imbuement>> IMBUEMENT = DATA_COMPONENTS.registerComponentType("imbuement", builder -> builder
            .persistent(Imbuement.CODEC)
            .networkSynchronized(Imbuement.STREAM_CODEC)
    );

    /**
     * The pass state of a vessel when it was broken: whether the pass ran on its contents. Restored with the libation when placed.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<VesselPass>> STORED_PASS = DATA_COMPONENTS.registerComponentType("stored_pass", builder -> builder
            .persistent(VesselPass.CODEC)
            .networkSynchronized(VesselPass.STREAM_CODEC)
    );

    /**
     * The libation held by a vessel (vessel, slab, trough, Wabet Basin, Steeping Jar) when it was broken, restored when the item is placed.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Libation>> STORED_LIBATION = DATA_COMPONENTS.registerComponentType("stored_libation", builder -> builder
            .persistent(Libation.CODEC)
            .networkSynchronized(Libation.STREAM_CODEC)
    );

    /**
     * The water in mB of a libation slab when it was broken, restored when the item is placed.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> STORED_WATER = DATA_COMPONENTS.registerComponentType("stored_water", builder -> builder
            .persistent(Codec.INT)
            .networkSynchronized(ByteBufCodecs.VAR_INT)
    );

    /**
     * The queued stacks of a libation slab when it was broken, front first. Restored when the item is placed.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<QueuedOffering>>> STORED_QUEUE = DATA_COMPONENTS.registerComponentType("stored_queue", builder -> builder
            .persistent(QueuedOffering.CODEC.listOf())
            .networkSynchronized(QueuedOffering.STREAM_CODEC.apply(ByteBufCodecs.list()))
    );

    /**
     * Target site type and remaining Gleam charges of a Seeking Scarab.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ScarabData>> SCARAB_DATA = DATA_COMPONENTS.registerComponentType("scarab_data", builder -> builder
            .persistent(ScarabData.CODEC)
            .networkSynchronized(ScarabData.STREAM_CODEC)
    );

    /**
     * The hidden payload of an encrusted relic, rolled at excavation. It is revealed when the relic is dried, see {@link RelicPayload}.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<RelicPayload>> RELIC_PAYLOAD = DATA_COMPONENTS.registerComponentType("relic_payload", builder -> builder
            .persistent(RelicPayloads.CODEC)
            .networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(RelicPayloads.CODEC))
    );

    /**
     * The item a teaching ostracon records when it is read.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Identifier>> OSTRACON_ITEM = DATA_COMPONENTS.registerComponentType("ostracon_item", builder -> builder
            .persistent(Identifier.CODEC)
            .networkSynchronized(Identifier.STREAM_CODEC)
    );

    /**
     * The chain a formula ostracon carries to the Scribe's Desk.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Chain>> OSTRACON_CHAIN = DATA_COMPONENTS.registerComponentType("ostracon_chain", builder -> builder
            .persistent(Chain.CODEC)
            .networkSynchronized(Chain.STREAM_CODEC)
    );

    /**
     * The attunement and the remaining charges of a cylinder seal.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CylinderSealData>> CYLINDER_SEAL_DATA = DATA_COMPONENTS.registerComponentType("cylinder_seal_data", builder -> builder
            .persistent(CylinderSealData.CODEC)
            .networkSynchronized(CylinderSealData.STREAM_CODEC)
    );

    /**
     * The chain a Principle Gauge is filtered to, kept on its item when it is broken and restored when placed.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Chain>> GAUGE_FILTER = DATA_COMPONENTS.registerComponentType("gauge_filter", builder -> builder
            .persistent(PrincipleGaugeChain.FILTER_CODEC)
            .networkSynchronized(Chain.STREAM_CODEC)
    );

    /**
     * The burn time in ticks an incense cone has left, stored when a censer douses or drops it. A cone without it burns its full time.
     */
    /**
     * The configuration of an item seal, kept on the item when a configured seal breaks. Default seals have no component and stack. Each kind of
     * seal has its own component, so the component holds the config of its kind only.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SealConfig>> ITEMS_SEAL_CONFIG = DATA_COMPONENTS.registerComponentType("items_seal_config", builder -> builder
            .persistent(SealConfig.codecOf(SealKind.ITEMS))
            .networkSynchronized(SealConfig.streamCodecOf(SealKind.ITEMS))
    );

    /**
     * The configuration of an attribute seal, see {@link #ITEMS_SEAL_CONFIG}.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SealConfig>> ATTRIBUTES_SEAL_CONFIG = DATA_COMPONENTS.registerComponentType("attributes_seal_config", builder -> builder
            .persistent(SealConfig.codecOf(SealKind.ATTRIBUTES))
            .networkSynchronized(SealConfig.streamCodecOf(SealKind.ATTRIBUTES))
    );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> INCENSE_REMAINING = DATA_COMPONENTS.registerComponentType("incense_remaining", builder -> builder
            .persistent(Codec.INT)
            .networkSynchronized(ByteBufCodecs.VAR_INT)
    );

    /**
     * The pattern of a recipe tablet and the recipe it makes. A blank tablet has no component, so it stacks and looks blank.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<TabletRecipe>> RECIPE_TABLET = DATA_COMPONENTS.registerComponentType("recipe_tablet", builder -> builder
            .persistent(TabletRecipe.CODEC)
            .networkSynchronized(TabletRecipe.STREAM_CODEC)
    );

    /**
     * The machine form of a recipe tablet: the machine, its inputs and its output, see {@link MachineRecipe}. A tablet holds one form: the crafting
     * form, {@link #RECIPE_TABLET}, or this one.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<MachineRecipe>> RECIPE_MACHINE = DATA_COMPONENTS.registerComponentType("recipe_machine", builder -> builder
            .persistent(MachineRecipe.CODEC)
            .networkSynchronized(MachineRecipe.STREAM_CODEC)
    );

    // --- Casting Stylus & Lens Pouch ---

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<StylusShaft>> STYLUS_SHAFT = DATA_COMPONENTS.registerComponentType("stylus_shaft", builder -> builder
            .persistent(StylusShaft.CODEC)
            .networkSynchronized(StylusShaft.STREAM_CODEC)
    );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<StylusCollet>> STYLUS_COLLET = DATA_COMPONENTS.registerComponentType("stylus_collet", builder -> builder
            .persistent(StylusCollet.CODEC)
            .networkSynchronized(StylusCollet.STREAM_CODEC)
    );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<StylusHandle>> STYLUS_HANDLE = DATA_COMPONENTS.registerComponentType("stylus_handle", builder -> builder
            .persistent(StylusHandle.CODEC)
            .networkSynchronized(StylusHandle.STREAM_CODEC)
    );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<StylusLightMode>> STYLUS_MODE = DATA_COMPONENTS.registerComponentType("stylus_mode", builder -> builder
            .persistent(StylusLightMode.CODEC)
            .networkSynchronized(StylusLightMode.STREAM_CODEC)
            .ignoreSwapAnimation()
    );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> STYLUS_SOLAR_LIGHT = DATA_COMPONENTS.registerComponentType("stylus_solar_light", builder -> builder
            .persistent(Codec.INT)
            .networkSynchronized(ByteBufCodecs.VAR_INT)
            .ignoreSwapAnimation()
    );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> STYLUS_LUNAR_LIGHT = DATA_COMPONENTS.registerComponentType("stylus_lunar_light", builder -> builder
            .persistent(Codec.INT)
            .networkSynchronized(ByteBufCodecs.VAR_INT)
            .ignoreSwapAnimation()
    );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Identifier>> STYLUS_ACTIVE_LENS = DATA_COMPONENTS.registerComponentType("stylus_active_lens", builder -> builder
            .persistent(Identifier.CODEC)
            .networkSynchronized(Identifier.STREAM_CODEC)
            .ignoreSwapAnimation()
    );

    static {
        // Legacy registration kept solely so saved Casting Stylus items written before tap-to-swap was removed
        // still decode without DFU errors or data loss. Nothing reads or writes this component.
        DATA_COMPONENTS.<Identifier>registerComponentType("stylus_last_lens", builder -> builder
                .persistent(Identifier.CODEC)
                .networkSynchronized(Identifier.STREAM_CODEC)
                .ignoreSwapAnimation()
        );
    }

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> LENS_POUCH_CONTENTS = DATA_COMPONENTS.registerComponentType("lens_pouch_contents", builder -> builder
            .persistent(ItemContainerContents.CODEC)
            .networkSynchronized(ItemContainerContents.STREAM_CODEC)
    );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> LENS_POUCH_AUTO_SLIP = DATA_COMPONENTS.registerComponentType("lens_pouch_auto_slip", builder -> builder
            .persistent(Codec.BOOL)
            .networkSynchronized(ByteBufCodecs.BOOL)
    );

    /**
     * The non-default icon id of a Travel Anchor item, kept when broken and restored when placed.
     * Absent for the default {@code "anchor"} icon so plain anchors still stack.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> ANCHOR_ICON = DATA_COMPONENTS.registerComponentType("anchor_icon", builder -> builder
            .persistent(Codec.STRING)
            .networkSynchronized(ByteBufCodecs.stringUtf8(32))
    );

    /**
     * The non-default RGB colour of a Travel Anchor item, kept when broken and restored when placed.
     * Absent for the default Solar colour so plain anchors still stack.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> ANCHOR_COLOR = DATA_COMPONENTS.registerComponentType("anchor_color", builder -> builder
            .persistent(Codec.INT)
            .networkSynchronized(ByteBufCodecs.INT)
    );
}
