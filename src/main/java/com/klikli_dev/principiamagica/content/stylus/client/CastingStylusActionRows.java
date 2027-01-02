// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

import com.klikli_dev.principiamagica.ClientConfig;
import com.klikli_dev.principiamagica.client.hud.InfoRow;
import com.klikli_dev.principiamagica.content.KeyCombo;
import com.klikli_dev.principiamagica.content.meridian.block.CelestialLampBlockEntity;
import com.klikli_dev.principiamagica.content.stylus.client.CastingStylusActionPlan.Action;
import com.klikli_dev.principiamagica.content.stylus.client.CastingStylusActionPlan.Context;
import com.klikli_dev.principiamagica.content.stylus.client.CastingStylusActionPlan.Row;
import com.klikli_dev.principiamagica.content.stylus.client.CastingStylusActionPlan.TargetBlock;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusItem;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusRecharge;
import com.klikli_dev.principiamagica.content.stylus.item.StylusCollet;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.klikli_dev.principiamagica.content.stylus.lens.IlluminationLens;
import com.klikli_dev.principiamagica.content.stylus.lens.StylusLensBalance;
import com.klikli_dev.principiamagica.content.stylus.lens.StylusLensKind;
import com.klikli_dev.principiamagica.content.stylus.lens.VerdureLens;
import com.klikli_dev.principiamagica.content.stylus.lens.WardingLens;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorAim;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchors;
import com.klikli_dev.principiamagica.content.stylus.world.PassageTeleport;
import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Crosshair HUD row provider listing the active Casting Stylus actions.
 * Hides while actively channelling or sipping so the panel never flickers or covers the target.
 */
public final class CastingStylusActionRows {

    private static final int BLINK_BASE_COST = 35;
    private static final int FLARE_BASE_COST = 30;

    private CastingStylusActionRows() {
    }

    public static List<InfoRow> rows(Minecraft minecraft, Font font, int maxTextWidth) {
        if (!ClientConfig.STYLUS_ACTION_HINTS.get()) {
            return List.of();
        }
        Player player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null) {
            return List.of();
        }
        ItemStack stylus = CastingStylusData.heldStylus(player);
        if (stylus == null) {
            return List.of();
        }
        // Hide while holding a ray, channelling, or sipping so the panel never flickers or covers the target.
        if (player.isUsingItem() && player.getUseItem().getItem() instanceof CastingStylusItem) {
            return List.of();
        }

        StylusLensKind lens = CastingStylusData.activeLens(stylus).orElse(null);
        StylusLightMode mode = CastingStylusData.activeMode(stylus);
        StylusCollet collet = CastingStylusData.collet(stylus);
        int light = CastingStylusData.getLight(stylus, mode);
        boolean creative = player.isCreative();

        boolean canSip = false;
        TargetBlock targetBlock = TargetBlock.NONE;
        if (minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = hit.getBlockPos();
            if (level.getBlockEntity(pos) instanceof CelestialLampBlockEntity lamp) {
                canSip = lamp.lightBuffer() > 0 && CastingStylusData.canAccept(stylus, lamp.lightMode());
            } else {
                canSip = CastingStylusRecharge.hasValidSipSource(player, stylus, pos);
            }
            if (lens == StylusLensKind.WARDING && mode == StylusLightMode.LUNAR) {
                if (ClientWardedBlocks.isWarded(pos)) {
                    targetBlock = TargetBlock.SEALED;
                } else if (WardedBlocksData.isValidWardTarget(level, pos)) {
                    targetBlock = TargetBlock.SEALABLE;
                }
            }
        }

        boolean hasLight = creative || hasEnoughLight(lens, mode, collet, light);
        boolean hasSelfHealLight = creative || light >= collet.scaleCost(StylusLensBalance.MENDING_SELF_HEAL_COST);
        boolean hasAimedAnchor = false;
        if (lens == StylusLensKind.PASSAGE && mode == StylusLightMode.SOLAR) {
            BlockPos exclude = PassageAnchors.standingAnchorPos(level, player);
            hasAimedAnchor = PassageAnchorAim.pick(player.getEyePosition(), player.getViewVector(1.0F),
                    ClientPassageAnchors.all().keySet(), PassageTeleport.directRange(collet), exclude) != null;
        }

        Context context = new Context(hasLight, hasSelfHealLight, canSip, targetBlock, hasAimedAnchor);
        List<Row> plan = CastingStylusActionPlan.plan(lens, mode, context);

        Component modeKey = CastingStylusInput.modeSwitchDisplayName().copy().withStyle(ChatFormatting.GOLD);
        Component lensKey = CastingStylusInput.lensKeyDisplayName().copy().withStyle(ChatFormatting.GOLD);
        List<InfoRow> rows = new ArrayList<>(plan.size() + 1);
        for (Row row : plan) {
            addRow(rows, row, modeKey, lensKey, font, maxTextWidth);
        }
        return rows;
    }

    private static void addRow(List<InfoRow> rows, Row row, Component modeKey, Component lensKey,
                               Font font, int maxTextWidth) {
        int color = row.insufficientLight() ? InfoRow.PROBLEM_COLOR : InfoRow.NEUTRAL_COLOR;
        if (row.action() == Action.CONTROLS) {
            Component combined = formatAction(row.action(), modeKey, lensKey);
            if (font.width(combined.getString()) > maxTextWidth) {
                // Split at the separator so each control gets its own line instead of breaking
                // mid-action; a part that alone is too wide still wraps inside itself.
                rows.add(InfoRow.colored(
                        Component.translatable("hud.principiamagica.casting_stylus.hint.controls_mode", modeKey), color));
                rows.add(InfoRow.colored(
                        Component.translatable("hud.principiamagica.casting_stylus.hint.controls_lens", lensKey), color));
                return;
            }
            rows.add(InfoRow.colored(combined, color));
            return;
        }
        rows.add(InfoRow.colored(formatAction(row.action(), modeKey, lensKey), color));
    }

    private static boolean hasEnoughLight(@Nullable StylusLensKind lens, StylusLightMode mode,
                                          StylusCollet collet, int light) {
        if (lens == null) {
            return true;
        }
        return switch (lens) {
            case CLEAVING -> light >= StylusLensBalance.cleavingFirstTickCost(collet);
            case SEARING -> light >= collet.scaleCost(mode == StylusLightMode.SOLAR
                    ? StylusLensBalance.LANCE_BASE_COST : StylusLensBalance.CRESCENT_BASE_COST);
            case MENDING -> light >= collet.scaleCost(mode == StylusLightMode.SOLAR
                    ? StylusLensBalance.MENDING_VITAL_COST : StylusLensBalance.MENDING_WITHER_COST);
            case VERDURE -> light >= collet.scaleCost(mode == StylusLightMode.SOLAR
                    ? VerdureLens.BLOOM_BASE_COST : VerdureLens.REAP_BASE_COST);
            case ILLUMINATION -> light >= collet.scaleCost(mode == StylusLightMode.SOLAR
                    ? IlluminationLens.MOTE_BASE_COST : IlluminationLens.PULSE_BASE_COST);
            case PASSAGE -> mode == StylusLightMode.SOLAR
                    ? light > 0
                    : light >= collet.scaleCost(BLINK_BASE_COST);
            case WARDING -> light >= collet.scaleCost(mode == StylusLightMode.SOLAR
                    ? FLARE_BASE_COST : WardingLens.SEAL_COST_PER_BLOCK);
        };
    }

    private static Component formatAction(Action action, Component modeKey, Component lensKey) {
        return switch (action) {
            case NO_LENS -> Component.translatable("hud.principiamagica.casting_stylus.hint.no_lens", lensKey);
            case MINE_SMELT -> Component.translatable("hud.principiamagica.casting_stylus.hint.mine_smelt",
                    KeyCombo.HOLD_RIGHT_CLICK.component());
            case MINE_SILK -> Component.translatable("hud.principiamagica.casting_stylus.hint.mine_silk",
                    KeyCombo.HOLD_RIGHT_CLICK.component());
            case FIRE_LANCE -> Component.translatable("hud.principiamagica.casting_stylus.hint.fire_lance",
                    KeyCombo.HOLD_RIGHT_CLICK.component());
            case FIRE_CRESCENTS -> Component.translatable("hud.principiamagica.casting_stylus.hint.fire_crescents",
                    KeyCombo.HOLD_RIGHT_CLICK.component());
            case MEND -> Component.translatable("hud.principiamagica.casting_stylus.hint.mend",
                    KeyCombo.HOLD_RIGHT_CLICK.component());
            case HEAL_SELF -> Component.translatable("hud.principiamagica.casting_stylus.hint.heal_self",
                    KeyCombo.CROUCH_RIGHT_CLICK.component());
            case WITHER -> Component.translatable("hud.principiamagica.casting_stylus.hint.wither",
                    KeyCombo.HOLD_RIGHT_CLICK.component());
            case GROW_PLANTS -> Component.translatable("hud.principiamagica.casting_stylus.hint.grow_plants",
                    KeyCombo.RIGHT_CLICK.component());
            case HARVEST_CROPS -> Component.translatable("hud.principiamagica.casting_stylus.hint.harvest_crops",
                    KeyCombo.RIGHT_CLICK.component());
            case PLACE_MOTE -> Component.translatable("hud.principiamagica.casting_stylus.hint.place_mote",
                    KeyCombo.RIGHT_CLICK.component());
            case PLACE_MOTE_AIR -> Component.translatable("hud.principiamagica.casting_stylus.hint.place_mote_air",
                    KeyCombo.CROUCH_RIGHT_CLICK.component());
            case REVEAL_PULSE -> Component.translatable("hud.principiamagica.casting_stylus.hint.reveal_pulse",
                    KeyCombo.RIGHT_CLICK.component());
            case ANCHOR_STEP -> Component.translatable("hud.principiamagica.casting_stylus.hint.anchor_step",
                    KeyCombo.RIGHT_CLICK.component());
            case ANCHOR_CHOOSE -> Component.translatable("hud.principiamagica.casting_stylus.hint.anchor_choose",
                    KeyCombo.CROUCH_RIGHT_CLICK.component());
            case BLINK -> Component.translatable("hud.principiamagica.casting_stylus.hint.blink",
                    KeyCombo.RIGHT_CLICK.component());
            case BLINDING_FLARE -> Component.translatable("hud.principiamagica.casting_stylus.hint.blinding_flare",
                    KeyCombo.RIGHT_CLICK.component());
            case SEAL_BLOCK -> Component.translatable("hud.principiamagica.casting_stylus.hint.seal_block",
                    KeyCombo.RIGHT_CLICK.component());
            case UNSEAL_BLOCK -> Component.translatable("hud.principiamagica.casting_stylus.hint.unseal_block",
                    KeyCombo.RIGHT_CLICK.component());
            case SIP_LIGHT -> Component.translatable("hud.principiamagica.casting_stylus.hint.sip_light",
                    KeyCombo.CROUCH_RIGHT_CLICK.component());
            case CONTROLS -> Component.translatable("hud.principiamagica.casting_stylus.hint.controls",
                    modeKey, lensKey);
        };
    }
}
