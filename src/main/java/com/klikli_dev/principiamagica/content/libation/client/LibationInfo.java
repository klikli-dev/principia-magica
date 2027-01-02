// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.client.hud.InfoRow;
import com.klikli_dev.principiamagica.content.KeyCombo;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlock;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlockEntity;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelSide;
import com.klikli_dev.principiamagica.content.libation.incense.CenserBlockEntity;
import com.klikli_dev.principiamagica.content.libation.lamp.GlazedLampBlockEntity;
import com.klikli_dev.principiamagica.content.libation.lamp.KilnBoost;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.lift.FireLiftBlockEntity;
import com.klikli_dev.principiamagica.content.libation.lift.LiftStatus;
import com.klikli_dev.principiamagica.content.libation.lift.FireRiserBlock;
import com.klikli_dev.principiamagica.content.libation.drying.DryingSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.gauge.PrincipleGaugeBlockEntity;
import com.klikli_dev.principiamagica.content.libation.item.ClayPhialItem;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.content.libation.sema.SemaTableBlockEntity;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.spout.SpoutBlock;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlock;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.CelestialCollectorBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.CelestialLampBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.LensStandBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.LibationPrismBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.MeridianDaisBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.optics.MeridianBalance;
import com.klikli_dev.principiamagica.content.meridian.optics.MeridianFault;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticNode;
import com.klikli_dev.principiamagica.content.meridian.optics.SkyLightKind;
import com.klikli_dev.principiamagica.content.libation.vessel.BeamVesselBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.FermentingVatBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselProperties;
import com.klikli_dev.principiamagica.content.principle.recipe.CrystallisationRecipe;
import com.klikli_dev.principiamagica.content.principle.recipe.DryingRecipe;
import com.klikli_dev.principiamagica.content.readings.client.ClientReadings;
import com.klikli_dev.principiamagica.content.principle.recipe.ImbuingRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The single source of truth for what the libation blocks show: the rows of a block, for the crosshair HUD and for the Jade tooltip alike.
 * Each renderer only draws the rows, so both always show the same content.
 */
public final class LibationInfo {

    private LibationInfo() {
    }

    /**
     * @param level        the level of the block.
     * @param pos          the position of the block.
     * @param state        the state of the block.
     * @param blockEntity  the block entity at the position, may be null.
     * @param partialTick  the partial tick for the interpolated progress, zero on the server side of a tooltip.
     * @param hitLocation  the location the player's crosshair hits on the block. The channel hint picks the side from it, the same way the
     *                     sneak-use does, so every caller must pass the hit: the crosshair HUD and Jade both do.
     * @param held         the item in the player's main hand, or null if there is none. The gauge hints name the filter a filled
     *                     clay phial in hand would set.
     * @return the rows of the block, empty if it shows nothing.
     */
    public static List<InfoRow> rows(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity blockEntity, float partialTick,
                                     Vec3 hitLocation, @Nullable ItemStack held) {
        List<InfoRow> rows = new ArrayList<>();
        long gameTime = level.getGameTime();

        // A riser has no block entity: its row points to the lift it belongs to
        if (state.getBlock() instanceof FireRiserBlock) {
            rows.add(riserRow(level, pos));
        }

        // The upper half of the 1×2 Imbuing Trough delegates HUD/Jade info to the lower half's block entity
        if (state.getBlock() instanceof ImbuingTroughBlock && blockEntity == null) {
            BlockPos lower = ImbuingTroughBlock.lowerOf(state, pos);
            blockEntity = level.getBlockEntity(lower);
            pos = lower;
            state = level.getBlockState(lower);
        }

        if (blockEntity instanceof DryingSlabBlockEntity drying) {
            rows.addAll(dryingRows(drying, gameTime, partialTick));
        } else if (blockEntity instanceof LibationSlabBlockEntity slab) {
            Libation stored = slab.getStored();
            rows.add(libationRow(stored, stored.volume() / (float) LibationSlabBlockEntity.WATER_CAPACITY));
            rows.add(InfoRow.plain(Component.translatable("hud.principiamagica.water", slab.getWater())));
            if (slab.isDissolving()) {
                rows.add(dissolvingRow(slab, gameTime, partialTick));
            } else if (slab.blockedReason() != null) {
                rows.add(InfoRow.plain(blockedLine(slab.blockedReason())));
            }
            rows.addAll(slabHintRows(slab));
        } else if (blockEntity instanceof ImbuingTroughBlockEntity trough) {
            Libation libation = trough.getLibation();
            ItemStack input = trough.getInput();
            ItemStack output = trough.getOutput();
            rows.add(libationRow(libation, libation.volume() / (float) trough.libationTank().limits().maxVolume()));
            if (!input.isEmpty()) {
                rows.add(InfoRow.withItem(input, Component.translatable("hud.principiamagica.trough.input", input.getHoverName())));
            }
            rows.addAll(imbuingRows(trough, libation, level, pos, gameTime, partialTick));
            if (!output.isEmpty()) {
                rows.add(InfoRow.withItem(output, Component.translatable("hud.principiamagica.trough.result", output.getHoverName()), READY_COLOR));
            }
            rows.addAll(troughHintRows(input, output));
        } else if (blockEntity instanceof SemaTableBlockEntity sema) {
            Libation libation = sema.getLibation();
            rows.add(libationRow(libation, libation.volume() / (float) sema.libationTank().limits().maxVolume()));
            rows.addAll(semaRows(sema, level, gameTime, partialTick));
        } else if (blockEntity instanceof VesselBlockEntity vessel) {
            Libation libation = vessel.getLibation();
            rows.add(libationRow(libation, libation.volume() / (float) vessel.libationTank().limits().maxVolume()));
            BlockPos spout = LibationUtils.openSpout(level, pos);
            if (spout != null && !libation.isEmpty()) {
                VesselBlockEntity.DrainHold hold = vessel.drainHold();
                if (hold != null) {
                    rows.add(InfoRow.colored(drainHoldText(hold), InfoRow.NEUTRAL_COLOR));
                }
            }
            InfoRow pass = passRow(vessel, gameTime, partialTick);
            if (pass != null) {
                rows.add(pass);
            }
            if (vessel instanceof BeamVesselBlockEntity beamVessel) {
                if (beamVessel.isBeamPowered()) {
                    rows.add(InfoRow.plain(Component.translatable("hud.principiamagica.vessel.beam_powered",
                            beamVessel.requiredSky().displayName(), Math.round(beamVessel.beamIntensity() * 100.0F))));
                } else {
                    rows.add(InfoRow.colored(Component.translatable("hud.principiamagica.vessel.beam_missing",
                            beamVessel.requiredSky().displayName()), InfoRow.NEUTRAL_COLOR));
                }
            }
            if (vessel instanceof FermentingVatBlockEntity vat && vat.isEmittingIsfet()) {
                rows.add(InfoRow.colored(Component.translatable("hud.principiamagica.vessel.isfet_residue"), BURN_COLOR));
            }
        } else if (blockEntity instanceof FireLiftBlockEntity lift) {
            Libation libation = lift.getLibation();
            rows.add(libationRow(libation, libation.volume() / (float) lift.libationTank().limits().maxVolume()));
            rows.addAll(liftRows(lift, level, pos));
        } else if (blockEntity instanceof ChannelBlockEntity channel) {
            Libation libation = channel.getLibation();
            rows.add(libationRow(libation, libation.volume() / (float) channel.libationTank().limits().maxVolume()));
            InfoRow sideHint = channelSideHint(state, pos, hitLocation);
            if (sideHint != null) {
                rows.add(sideHint);
            }
        } else if (blockEntity instanceof PrincipleGaugeBlockEntity gauge) {
            rows.addAll(gaugeRows(gauge, held));
        } else if (blockEntity instanceof CenserBlockEntity censer) {
            rows.addAll(censerRows(censer, held));
        } else if (blockEntity instanceof GlazedLampBlockEntity lamp) {
            rows.addAll(lampRows(lamp, state));
        } else if (blockEntity instanceof CelestialLampBlockEntity lamp) {
            Libation libation = lamp.getLibation();
            if (!libation.isEmpty()) {
                rows.add(libationRow(libation, libation.volume() / (float) lamp.libationTank().limits().maxVolume()));
            }
            rows.add(InfoRow.withBar(
                    Component.translatable("hud.principiamagica.stylus.lamp_buffer",
                            lamp.lightMode().displayName(), lamp.lightBuffer(), CelestialLampBlockEntity.MAX_LIGHT_BUFFER),
                    lamp.lightBuffer() / (float) CelestialLampBlockEntity.MAX_LIGHT_BUFFER,
                    lamp.lightMode().color()));
        } else if (blockEntity instanceof MeridianDaisBlockEntity dais) {
            rows.addAll(meridianDaisRows(dais));
        } else if (blockEntity instanceof LibationPrismBlockEntity prism) {
            Libation libation = prism.getLibation();
            rows.add(libationRow(libation, libation.volume() / (float) prism.libationTank().limits().maxVolume()));
            rows.add(InfoRow.plain(Component.translatable("hud.principiamagica.meridian.aim", prism.aim().describe())));
            addFaultRows(rows, prism.rayFailure());
        } else if (blockEntity instanceof OpticNode optic) {
            rows.addAll(opticRows(level, blockEntity, optic));
        } else if (blockEntity instanceof LibationContainer container) {
            Libation libation = container.getLibation();
            rows.add(libationRow(libation, libation.volume() / (float) container.libationTank().limits().maxVolume()));
        }

        // A holder whose drain target refuses its libation says why: the block below a channel exit, or below the open spout of a host
        if (blockEntity instanceof LibationContainer container && !container.getLibation().isEmpty()) {
            boolean exit = state.getBlock() instanceof ChannelBlock && state.getValue(ChannelBlock.EXIT);
            BlockPos spout = exit ? null : LibationUtils.openSpout(level, pos);
            BlockPos target = exit ? pos.below() : spout == null ? null : spout.below();
            if (target != null && level.getBlockEntity(target) instanceof LibationContainer receiver) {
                receiver.refusal(container.getLibation()).ifPresent(reason -> rows.add(InfoRow.plain(Component.translatable(
                        "hud.principiamagica.refused_below", level.getBlockState(target).getBlock().getName(), LibationContainer.refusalText(reason)))));
            }
        }
        if (state.getBlock() instanceof SpoutBlock) {
            rows.add(InfoRow.plain(spoutLine(state)));

        } else {
            Direction spoutSide = LibationUtils.spoutSide(level, pos);
            if (spoutSide != null) {
                rows.add(InfoRow.plain(spoutLine(level.getBlockState(pos.relative(spoutSide)))));
            }
        }
        return rows;
    }

    private static List<InfoRow> meridianDaisRows(MeridianDaisBlockEntity dais) {
        List<InfoRow> rows = new ArrayList<>();
        ItemStack held = dais.getItem();
        if (!held.isEmpty()) {
            Component label = held.getCount() > 1
                    ? Component.translatable("hud.principiamagica.meridian.input_stack", held.getCount(), held.getHoverName())
                    : Component.translatable("hud.principiamagica.trough.input", held.getHoverName());
            rows.add(InfoRow.withItem(held, label));
        }
        if (dais.isGreatWork()) {
            rows.add(InfoRow.colored(Component.translatable("hud.principiamagica.meridian.great_work"), READY_COLOR));
        }
        rows.add(InfoRow.plain(Component.translatable("hud.principiamagica.meridian.sky", dais.syncedSky().displayName())));
        MeridianBalance bal = dais.balance();
        rows.add(InfoRow.plain(Component.translatable("hud.principiamagica.meridian.balance",
                String.format(Locale.ROOT, "%.1f", bal.maat()),
                String.format(Locale.ROOT, "%.1f", bal.netIsfet()))));
        for (MeridianFault fault : dais.faults()) {
            addFaultRows(rows, fault);
        }
        if (dais.isRunning()) {
            rows.add(InfoRow.plain(Component.translatable("hud.principiamagica.meridian.status." + dais.status().name().toLowerCase(Locale.ROOT),
                    dais.stepIndex() + 1)));
            if (dais.isfetGauge() > 0.0F) {
                rows.add(InfoRow.withBar(Component.translatable("hud.principiamagica.meridian.isfet", (int) dais.isfetGauge()),
                        Mth.clamp(dais.isfetGauge() / 100.0F, 0.0F, 1.0F), BURN_COLOR));
            }
        }
        return rows;
    }

    private static List<InfoRow> opticRows(Level level, BlockEntity be, OpticNode optic) {
        List<InfoRow> rows = new ArrayList<>();
        if (be instanceof CelestialCollectorBlockEntity collector) {
            SkyLightKind sky = collector.currentSkyLight(level);
            int pct = Math.round(collector.currentIntensity(level, sky) * 100.0F);
            rows.add(InfoRow.plain(Component.translatable("hud.principiamagica.meridian.collector", sky.displayName(), pct)));
        } else if (be instanceof LensStandBlockEntity lens && !lens.getItem().isEmpty()) {
            rows.add(InfoRow.withItem(lens.getItem(), Component.translatable("hud.principiamagica.trough.input", lens.getItem().getHoverName())));
        }
        if (optic.isAimable()) {
            rows.add(InfoRow.plain(Component.translatable("hud.principiamagica.meridian.aim", optic.aim().describe())));
        }
        if (optic.isSlipped()) {
            rows.add(InfoRow.colored(Component.translatable("hud.principiamagica.meridian.slipped"), BURN_COLOR));
        }
        addFaultRows(rows, optic.rayFailure());
        return rows;
    }

    private static void addFaultRows(List<InfoRow> rows, @Nullable MeridianFault fault) {
        if (fault != null) {
            rows.add(InfoRow.colored(fault.description(), InfoRow.PROBLEM_COLOR));
        }
    }

    /**
     * @return the rows of the drying slab: its input, the drying progress of the input or the reason it waits, its result, and the hints of
     * what a right-click does. The slab holds no libation. An empty slab and a finished result both get rows, so the slab always shows
     * something under the crosshair.
     */
    public static List<InfoRow> dryingRows(DryingSlabBlockEntity drying, long gameTime, float partialTick) {
        List<InfoRow> rows = new ArrayList<>();
        ItemStack input = drying.getInput();
        ItemStack output = drying.getOutput();
        if (!input.isEmpty()) {
            rows.add(InfoRow.withItem(input, Component.translatable("hud.principiamagica.drying.input", input.getHoverName())));
        }
        Optional<DryingRecipe> recipe = input.isEmpty() ? Optional.empty() : LibationRecipes.drying(input);
        if (recipe.isPresent()) {
            rows.add(progressRow("hud.principiamagica.drying", drying.getDisplayProgress(gameTime, partialTick) / recipe.get().time()));
        }
        if (drying.blockedReason() != null) {
            rows.add(InfoRow.plain(blockedLine(drying.blockedReason())));
        }
        if (!output.isEmpty()) {
            rows.add(InfoRow.withItem(output, Component.translatable("hud.principiamagica.drying.result", output.getHoverName()), READY_COLOR));
        }
        rows.addAll(dryingHintRows(input, output));
        return rows;
    }

    /**
     * The rows of the Principle Gauge: what it reads (the fill level, or the principle it is filtered to, marked square in that
     * principle's colour), its comparator output with its bar, and the hints of its interactions. A filled clay phial in hand
     * names the filter it would set; the clear hint only shows while a filter is set, the way the sneak-use has an effect only then.
     *
     * @return the rows of the gauge.
     */
    private static List<InfoRow> gaugeRows(PrincipleGaugeBlockEntity gauge, @Nullable ItemStack held) {
        List<InfoRow> rows = new ArrayList<>();
        Chain filter = gauge.getFilter();
        int signal = gauge.comparatorSignal();
        int barColor = !filter.isEmpty() ? 0xFF000000 | filter.representativeColor() : PROGRESS_COLOR;
        if (filter.isEmpty()) {
            rows.add(InfoRow.plain(Component.translatable("hud.principiamagica.gauge.reading_fill")));
        } else {
            rows.add(InfoRow.plain(Component.translatable("hud.principiamagica.gauge.reading_filter", filter.text())).marked(barColor));
        }
        rows.add(InfoRow.withBar(Component.translatable("hud.principiamagica.gauge.signal", signal), signal / 15.0F, barColor));

        Libation phial = held != null && held.is(ItemRegistry.CLAY_PHIAL.get()) ? ClayPhialItem.getStored(held) : Libation.EMPTY;
        if (!phial.isEmpty()) {
            rows.add(InfoRow.plain(Component.translatable("hud.principiamagica.gauge.hint.set_filter_to", KeyCombo.RIGHT_CLICK.component(),
                    phial.chain().text())));
        } else {
            rows.add(InfoRow.colored(Component.translatable("hud.principiamagica.gauge.hint.set_filter", KeyCombo.RIGHT_CLICK.component()), InfoRow.NEUTRAL_COLOR));
        }
        if (!filter.isEmpty()) {
            rows.add(InfoRow.colored(Component.translatable("hud.principiamagica.gauge.hint.clear_filter", KeyCombo.CROUCH_RIGHT_CLICK.component()), InfoRow.NEUTRAL_COLOR));
        }
        return rows;
    }

    /**
     * The rows of the censer: the cone it burns with the time the cone has left, counting down while it burns, and its range. An empty
     * censer says so and names the way to light it. Then its effects while it burns: the Regeneration it gives the players in range, the
     * crop growth tries of Sap and, with Ash, how much faster the harmful effects of the players run out. Unlit, each effect says it is
     * off, the way the lamp does. The hints name the right-click that douses it and the shift-click that shows its range.
     * The shift-click only reaches the censer with an empty hand, as vanilla skips the use of a block on a sneak-click with an item in hand.
     *
     * @param held the item in the player's main hand, or null if there is none.
     * @return the rows of the censer.
     */
    private static List<InfoRow> censerRows(CenserBlockEntity censer, @Nullable ItemStack held) {
        List<InfoRow> rows = new ArrayList<>();
        ItemStack cone = censer.getCone();
        boolean lit = censer.isBurning();
        if (cone.isEmpty()) {
            rows.add(InfoRow.plain(Component.translatable("hud.principiamagica.censer.empty")));
            rows.add(InfoRow.colored(Component.translatable("hud.principiamagica.censer.hint.light", KeyCombo.RIGHT_CLICK.component()), InfoRow.NEUTRAL_COLOR));
        } else {
            rows.add(InfoRow.withItem(cone, cone.getHoverName()));
            int remaining = censer.burnTicks();
            if (lit) {
                float fraction = remaining / (float) CenserBlockEntity.burnDuration(cone);
                int seconds = (remaining + 19) / 20;
                rows.add(InfoRow.withBar(Component.translatable("hud.principiamagica.censer.burning", seconds), Mth.clamp(fraction, 0.0F, 1.0F), BURN_COLOR));
            } else {
                rows.add(InfoRow.plain(Component.translatable("hud.principiamagica.censer.unlit")));
            }
            rows.add(InfoRow.colored(Component.translatable("hud.principiamagica.censer.hint.douse", KeyCombo.RIGHT_CLICK.component()), InfoRow.NEUTRAL_COLOR));
        }
        rows.add(InfoRow.plain(Component.translatable("hud.principiamagica.censer.radius", censer.radius())));
        if (!cone.isEmpty()) {
            rows.add(InfoRow.plain(lit
                    ? Component.translatable("hud.principiamagica.censer.regen", Component.translatable("enchantment.level." + (censer.regenAmplifier() + 1)))
                    : Component.translatable("hud.principiamagica.censer.regen_off")));
            rows.add(InfoRow.plain(lit
                    ? Component.translatable("hud.principiamagica.censer.crops", CenserBlockEntity.cropAttempts(cone))
                    : Component.translatable("hud.principiamagica.censer.crops_off")));
            int ash = censer.ashStrength();
            if (ash > 0) {
                rows.add(InfoRow.plain(lit
                        ? Component.translatable("hud.principiamagica.censer.ash", ash + 1)
                        : Component.translatable("hud.principiamagica.censer.ash_off")));
            }
        }
        if (held == null || held.isEmpty()) {
            rows.add(InfoRow.colored(Component.translatable("hud.principiamagica.censer.hint.range", KeyCombo.CROUCH_RIGHT_CLICK.component()), InfoRow.NEUTRAL_COLOR));
        }
        return rows;
    }

    /**
     * The rows of the Glazed Lamp: whether it is on or off, and its active effects: the repel range of Gleam and the alchemy boost of Ash.
     * Unlit, each effect says it is off too. The right-click that switches the lamp is the last row.
     *
     * @return the rows of the lamp.
     */
    private static List<InfoRow> lampRows(GlazedLampBlockEntity lamp, BlockState state) {
        List<InfoRow> rows = new ArrayList<>();
        boolean lit = state.getValue(BlockStateProperties.LIT);
        rows.add(InfoRow.plain(Component.translatable(lit ? "hud.principiamagica.lamp.lit" : "hud.principiamagica.lamp.unlit")));

        int range = lamp.repelRange();
        if (range > 0) {
            rows.add(InfoRow.plain(lit
                    ? Component.translatable("hud.principiamagica.lamp.repel", range)
                    : Component.translatable("hud.principiamagica.lamp.repel_off")));
        }
        int ash = Math.min(lamp.ashStrength(), KilnBoost.MAX_ASH);
        if (ash > 0) {
            rows.add(InfoRow.plain(lit
                    ? Component.translatable("hud.principiamagica.lamp.kiln", ash * 25, KilnBoost.RANGE)
                    : Component.translatable("hud.principiamagica.lamp.kiln_off")));
        }
        rows.add(InfoRow.colored(Component.translatable(lit
                ? "hud.principiamagica.lamp.hint.switch_off"
                : "hud.principiamagica.lamp.hint.switch_on", KeyCombo.RIGHT_CLICK.component()), InfoRow.NEUTRAL_COLOR));
        return rows;
    }

    /**
     * @return the rows of the Sema Table after its output: the two vases and the join they make, then the progress of the cycle or the
     * reason it waits.
     */
    public static List<InfoRow> semaRows(SemaTableBlockEntity sema, Level level, long gameTime, float partialTick) {
        List<InfoRow> rows = new ArrayList<>();
        SemaTableBlockEntity.Plan plan = sema.plan(level);
        rows.add(InfoRow.plain(Component.translatable("hud.principiamagica.sema.recipe",
                vaseText(plan.vases().base(), plan.base()),
                vaseText(plan.vases().addition(), plan.addition()))));

        Outcome.Reason reason = plan.blocked() != null ? plan.blocked() : sema.blockedReason();
        if (reason != null) {
            rows.add(InfoRow.plain(semaBlockedText(plan, reason)));
        } else {
            rows.add(progressRow("hud.principiamagica.sema.progress",
                    sema.getCycleProgress(gameTime, partialTick) / SemaTableBlockEntity.CYCLE_TICKS));
        }
        return rows;
    }

    /**
     * The reason the Sema Table waits, in words that say what is missing. The vases are named by their block, the measure is the amount
     * each vase must hold.
     *
     * @return the line for the reason, or the generic blocked line for a reason the table does not name.
     */
    private static Component semaBlockedText(SemaTableBlockEntity.Plan plan, Outcome.Reason reason) {
        return switch (reason) {
            case NO_BASE_VASE -> Component.translatable("hud.principiamagica.sema.blocked.no_base_vase");
            case TOO_MANY_BASE_VASES -> Component.translatable("hud.principiamagica.sema.blocked.too_many_base_vases");
            case NO_ADDITION_VASE -> Component.translatable("hud.principiamagica.sema.blocked.no_addition_vase");
            case TOO_MANY_ADDITION_VASES -> Component.translatable("hud.principiamagica.sema.blocked.too_many_addition_vases");
            case NO_MEASURE -> measureText(plan);
            case TOO_MANY_LINKS -> Component.translatable("hud.principiamagica.sema.blocked.too_many_links");
            case TOO_HIGH_MULTIPLICITY -> Component.translatable("hud.principiamagica.sema.blocked.too_high_multiplicity");
            case TOO_MUCH_VOLUME -> Component.translatable("hud.principiamagica.sema.blocked.too_much_volume");
            case OUTPUT_FULL -> Component.translatable("hud.principiamagica.sema.blocked.output_full");
            case OUTPUT_OTHER_CHAIN -> Component.translatable("hud.principiamagica.sema.blocked.output_other_chain");
            case PAUSED_BY_REDSTONE -> Component.translatable("hud.principiamagica.sema.blocked.paused_by_redstone");
            default -> blockedLine(reason);
        };
    }

    /**
     * @return the line for the vases that hold less than a measure: the one that is short, or both.
     */
    private static Component measureText(SemaTableBlockEntity.Plan plan) {
        boolean baseShort = plan.base().volume() < Libation.MEASURE;
        boolean additionShort = plan.addition().volume() < Libation.MEASURE;
        if (baseShort && additionShort) {
            return Component.translatable("hud.principiamagica.sema.blocked.measure_both", Libation.MEASURE);
        }
        Component vase = Component.translatable(baseShort ? "block.principiamagica.lotus_vase" : "block.principiamagica.papyrus_vase");
        return Component.translatable("hud.principiamagica.sema.blocked.measure_one", vase, Libation.MEASURE);
    }

    /**
     * @return the vase as its chain and volume, or that it is missing or empty.
     */
    private static Component vaseText(@Nullable VesselBlockEntity vase, Libation libation) {
        if (vase == null) {
            return Component.translatable("hud.principiamagica.sema.vase_missing");
        }
        if (libation.isEmpty()) {
            return Component.translatable("hud.principiamagica.sema.vase_empty");
        }
        return Component.translatable("hud.principiamagica.sema.vase", libation.chain().text(), libation.volume());
    }

    /**
     * @return the chain, the volume and the Ka of the libation, or the empty line.
     */
    public static Component libationLine(Libation libation) {
        if (libation.isEmpty()) {
            return Component.translatable("hud.principiamagica.libation.empty");
        }
        return Component.translatable("hud.principiamagica.libation", libation.chain().text(), libation.volume(), libation.ka());
    }

    /**
     * @return the rows of the imbuing trough: its progress, or the reason it waits.
     */
    private static List<InfoRow> imbuingRows(ImbuingTroughBlockEntity trough, Libation libation, Level level, BlockPos pos, long gameTime, float partialTick) {
        List<InfoRow> rows = new ArrayList<>();
        ItemStack input = trough.getInput();
        if (input.isEmpty()) {
            return rows;
        }
        Optional<ImbuingRecipe> recipe = LibationRecipes.imbuing(input, libation);
        Optional<CrystallisationRecipe> crystallisation = recipe.isPresent() ? Optional.empty() : LibationRecipes.crystallisation(input, libation);
        if (recipe.isPresent() && trough.blockedReason() == null) {
            rows.add(progressRow("hud.principiamagica.imbuing.progress",
                    trough.getDisplayProgress(gameTime, partialTick) / recipe.get().time()));
        } else if (crystallisation.isPresent() && trough.blockedReason() == null) {
            rows.add(progressRow("hud.principiamagica.crystallising",
                    trough.getDisplayProgress(gameTime, partialTick) / crystallisation.get().time()));
        }
        if (trough.holdsOtherLibation()) {
            rows.add(InfoRow.plain(otherLibationLine(level, pos)));
        } else if (trough.blockedReason() != null) {
            rows.add(InfoRow.plain(blockedLine(trough.blockedReason())));
        }
        return rows;
    }

    /**
     * @return the row of the item that dissolves: its name, the chain it dissolves into once the player has read the item, and the
     * dissolve progress with its bar, in the gold of the crafting bars.
     */
    private static InfoRow dissolvingRow(LibationSlabBlockEntity slab, long gameTime, float partialTick) {
        float progress = Mth.clamp(slab.getDissolveProgress(gameTime, partialTick) / LibationSlabBlockEntity.DISSOLVE_TIME, 0.0F, 1.0F);
        int percent = (int) (progress * 100);
        List<ItemStack> queue = slab.getQueue();
        if (queue.isEmpty()) {
            return InfoRow.withBar(Component.translatable("hud.principiamagica.slab.dissolving", percent), progress, PROGRESS_COLOR);
        }
        ItemStack front = queue.getFirst();
        Component text = ClientReadings.chainText(front.getItem())
                .map(chain -> Component.translatable("hud.principiamagica.slab.dissolving_item", front.getHoverName(), chain, percent))
                .orElseGet(() -> Component.translatable("hud.principiamagica.slab.dissolving_unread", front.getHoverName(), percent));
        return InfoRow.withBar(text, progress, PROGRESS_COLOR);
    }

    /**
     * The hints of the libation slab, for a right-click with a container of water or with an empty bucket. A water container fills the slab
     * while it is not full. An empty bucket takes the water of a full slab, and pours out the water of a partly filled one.
     */
    private static List<InfoRow> slabHintRows(LibationSlabBlockEntity slab) {
        List<InfoRow> hints = new ArrayList<>();
        int water = slab.getWater();
        if (water < LibationSlabBlockEntity.WATER_CAPACITY) {
            hints.add(InfoRow.colored(Component.translatable("hud.principiamagica.slab.hint.fill", KeyCombo.RIGHT_CLICK.component()), InfoRow.NEUTRAL_COLOR));
        }
        if (water >= LibationSlabBlockEntity.WATER_CAPACITY) {
            hints.add(InfoRow.colored(Component.translatable("hud.principiamagica.slab.hint.take_water", KeyCombo.RIGHT_CLICK.component()), InfoRow.NEUTRAL_COLOR));
        } else if (water > 0) {
            hints.add(InfoRow.colored(Component.translatable("hud.principiamagica.slab.hint.pour_out", KeyCombo.RIGHT_CLICK.component()), InfoRow.NEUTRAL_COLOR));
        }
        return hints;
    }

    /**
     * The hints of the drying slab, for a right-click with an empty hand or with an item to dry. They follow the interaction of the slab,
     * as the trough hints do: an empty hand takes the result first, and only when there is none it takes the input, which cancels the
     * drying. An item to dry goes into the input, only while the input is empty.
     */
    private static List<InfoRow> dryingHintRows(ItemStack input, ItemStack output) {
        List<InfoRow> hints = new ArrayList<>();
        if (!output.isEmpty()) {
            hints.add(InfoRow.colored(Component.translatable("hud.principiamagica.drying.hint.take_result", KeyCombo.RIGHT_CLICK.component()), InfoRow.NEUTRAL_COLOR));
        } else if (!input.isEmpty()) {
            hints.add(InfoRow.colored(Component.translatable("hud.principiamagica.drying.hint.take_input", KeyCombo.RIGHT_CLICK.component()), InfoRow.NEUTRAL_COLOR));
        }
        if (input.isEmpty()) {
            hints.add(InfoRow.colored(Component.translatable("hud.principiamagica.drying.hint.put_in", KeyCombo.RIGHT_CLICK.component()), InfoRow.NEUTRAL_COLOR));
        }
        return hints;
    }

    /**
     * The hints of the imbuing trough, for a right-click with an empty hand or with an item. They follow the interaction of the trough: an
     * empty hand takes the result first, and only when there is none it takes the input, which cancels the imbuing. An item goes into the
     * input, only while the input is empty.
     */
    private static List<InfoRow> troughHintRows(ItemStack input, ItemStack output) {
        List<InfoRow> hints = new ArrayList<>();
        if (!output.isEmpty()) {
            hints.add(InfoRow.colored(Component.translatable("hud.principiamagica.trough.hint.take_result", KeyCombo.RIGHT_CLICK.component()), InfoRow.NEUTRAL_COLOR));
        } else if (!input.isEmpty()) {
            hints.add(InfoRow.colored(Component.translatable("hud.principiamagica.trough.hint.take_input", KeyCombo.RIGHT_CLICK.component()), InfoRow.NEUTRAL_COLOR));
        }
        if (input.isEmpty()) {
            hints.add(InfoRow.colored(Component.translatable("hud.principiamagica.trough.hint.put_in", KeyCombo.RIGHT_CLICK.component()), InfoRow.NEUTRAL_COLOR));
        }
        return hints;
    }

    /**
     * @return the row of the pass: processed, the reason it waits, or the progress with its bar. Null while the vessel is empty.
     */
    private static @Nullable InfoRow passRow(VesselBlockEntity vessel, long gameTime, float partialTick) {
        if (vessel.properties().operation() == VesselProperties.Operation.NONE) {
            return null;
        }
        if (vessel.isProcessed()) {
            return InfoRow.plain(Component.translatable("hud.principiamagica.vessel.processed"));
        }
        if (vessel.blockedReason() != null) {
            return InfoRow.plain(blockedLine(vessel.blockedReason()));
        }
        if (vessel.getLibation().isEmpty()) {
            return null;
        }
        return progressRow("hud.principiamagica.vessel.processing", vessel.getPassProgress(gameTime, partialTick) / vessel.currentPassTime());
    }

    /**
     * The rows of the Fire Lift after its libation: the fuel, the burn in progress, the status, the column and the hints. The statuses
     * follow the order the lift checks in its tick, see {@link FireLiftBlockEntity}.
     */
    private static List<InfoRow> liftRows(FireLiftBlockEntity lift, Level level, BlockPos pos) {
        List<InfoRow> rows = new ArrayList<>();
        ItemStack fuel = lift.getFuel();
        if (!fuel.isEmpty()) {
            rows.add(InfoRow.withItem(fuel, Component.translatable("hud.principiamagica.lift.fuel", fuel.getHoverName(), fuel.getCount())));
        }
        int burnRemaining = lift.getBurnRemaining();
        if (burnRemaining > 0) {
            float fraction = lift.getBurnDuration() > 0 ? burnRemaining / (float) lift.getBurnDuration() : 0.0F;
            int seconds = (burnRemaining + 19) / 20;
            rows.add(InfoRow.withBar(Component.translatable("hud.principiamagica.lift.burning", seconds), fraction, BURN_COLOR));
        }

        // The status only adds information when the lift is lifting or waits for a reason the other rows do not show. Empty is the tank row,
        // and no fuel is the add-fuel hint below, so neither gets a status row.
        LiftStatus status = lift.getStatus();
        if (status == LiftStatus.LIFTING || status == LiftStatus.PAUSED || status == LiftStatus.NO_OUTLET) {
            rows.add(InfoRow.plain(liftStatusText(lift)));
        }
        int height = columnHeight(level, pos);
        if (height > 0) {
            rows.add(InfoRow.plain(Component.translatable("hud.principiamagica.lift.column", height, FireLiftBlockEntity.TIER.maxRisers(), lift.outletCount())));
        }

        // One hint for the firebox: add fuel while it has none, both while it has some but is not full, take fuel once it is full.
        if (fuel.isEmpty()) {
            rows.add(InfoRow.colored(Component.translatable("hud.principiamagica.lift.hint.add_fuel", KeyCombo.RIGHT_CLICK.component()),
                    InfoRow.NEUTRAL_COLOR));
        } else if (fuel.getCount() < fuel.getMaxStackSize()) {
            rows.add(InfoRow.colored(Component.translatable("hud.principiamagica.lift.hint.add_and_take_fuel", KeyCombo.RIGHT_CLICK.component()),
                    InfoRow.NEUTRAL_COLOR));
        } else {
            rows.add(InfoRow.colored(Component.translatable("hud.principiamagica.lift.hint.take_fuel", KeyCombo.RIGHT_CLICK.component()),
                    InfoRow.NEUTRAL_COLOR));
        }
        return rows;
    }

    /**
     * The status of the lift as the server computed it and synced it. The HUD does not look at the column or the neighbours.
     */
    private static Component liftStatusText(FireLiftBlockEntity lift) {
        return switch (lift.getStatus()) {
            case EMPTY -> Component.translatable("hud.principiamagica.lift.status.empty");
            case PAUSED -> Component.translatable("hud.principiamagica.lift.status.paused");
            case NO_FUEL -> Component.translatable("hud.principiamagica.lift.status.no_fuel");
            case NO_OUTLET -> Component.translatable("hud.principiamagica.lift.status.no_outlet");
            case LIFTING -> Component.translatable("hud.principiamagica.lift.status.lifting");
        };
    }

    /**
     * @return the number of risers stacked on the lift at the position, not counting the lift. Stops at the first block that is not a riser.
     */
    private static int columnHeight(Level level, BlockPos pos) {
        int height = 0;
        while (level.getBlockState(pos.above(height + 1)).getBlock() instanceof FireRiserBlock) {
            height++;
        }
        return height;
    }

    /**
     * The row of a riser: the status of the lift it belongs to and its place in the column, or why it is not served.
     */
    private static InfoRow riserRow(Level level, BlockPos pos) {
        int maxRisers = FireLiftBlockEntity.TIER.maxRisers();
        int distance = 1;
        BlockPos cursor = pos.below();
        while (level.getBlockState(cursor).getBlock() instanceof FireRiserBlock) {
            distance++;
            cursor = cursor.below();
        }
        if (!(level.getBlockEntity(cursor) instanceof FireLiftBlockEntity lift)) {
            return InfoRow.colored(Component.translatable("hud.principiamagica.riser.no_lift"), InfoRow.NEUTRAL_COLOR);
        }
        if (distance > maxRisers) {
            return InfoRow.colored(Component.translatable("hud.principiamagica.riser.over_limit", maxRisers), InfoRow.NEUTRAL_COLOR);
        }
        return InfoRow.plain(Component.translatable("hud.principiamagica.riser.served", liftStatusText(lift), distance, maxRisers));
    }

    /**
     * The hint of the sneak-use on a channel. It names the one action the click performs on the targeted side: seal a connected side, or
     * unseal a sealed one. The side is picked by {@link ChannelBlock#sideAt}, the same function the server uses. A side without a channel
     * does nothing, so it gets no hint.
     *
     * @return the hint row, or null when the click would do nothing.
     */
    private static @Nullable InfoRow channelSideHint(BlockState channel, BlockPos pos, Vec3 hitLocation) {
        if (!(channel.getBlock() instanceof ChannelBlock)) {
            return null;
        }
        ChannelSide side = channel.getValue(ChannelBlock.sideProperty(ChannelBlock.sideAt(pos, hitLocation)));
        return switch (side) {
            case CONNECTED -> InfoRow.colored(Component.translatable("hud.principiamagica.channel.hint.seal", KeyCombo.CROUCH_RIGHT_CLICK.component()),
                    InfoRow.NEUTRAL_COLOR);
            case SEALED, PARTED -> InfoRow.colored(Component.translatable("hud.principiamagica.channel.hint.unseal", KeyCombo.CROUCH_RIGHT_CLICK.component()),
                    InfoRow.NEUTRAL_COLOR);
            case NONE -> null;
        };
    }

    /**
     * @return the line that says why the spout of a vessel holds its libation back.
     */
    private static Component drainHoldText(VesselBlockEntity.DrainHold hold) {
        return Component.translatable(hold == VesselBlockEntity.DrainHold.PASS_IN_PROGRESS
                ? "hud.principiamagica.vessel.holds.pass"
                : "hud.principiamagica.vessel.holds.result");
    }


    /**
     * @return the line with whether the spout is open or closed.
     */
    private static Component spoutLine(BlockState spout) {
        String state = spout.getValue(BlockStateProperties.OPEN) ? "hud.principiamagica.spout.open" : "hud.principiamagica.spout.closed";
        return Component.translatable("hud.principiamagica.spout", Component.translatable(state));
    }

    /**
     * @return the line of a trough or drying slab that holds libation its item cannot use, with the way to empty it. Shown in place of the
     * waiting reason, see {@link ImbuingTroughBlockEntity#holdsOtherLibation}.
     */
    private static Component otherLibationLine(Level level, BlockPos pos) {
        if (LibationUtils.openSpout(level, pos) != null) {
            return Component.translatable("hud.principiamagica.other_libation.spout_open");
        }
        if (LibationUtils.spoutSide(level, pos) != null) {
            return Component.translatable("hud.principiamagica.other_libation.spout_closed");
        }
        return Component.translatable("hud.principiamagica.other_libation.no_spout");
    }

    /**
     * @return the line that says why a slab, trough or vessel waits.
     */
    public static Component blockedLine(Outcome.Reason reason) {
        return Component.translatable("hud.principiamagica.blocked",
                Component.translatable("hud.principiamagica.blocked." + reason.name().toLowerCase(Locale.ROOT)));
    }

    /**
     * @return the row of a libation: its chain, volume and Ka, with the fill of the tank below it in the color of the chain.
     */
    public static InfoRow libationRow(Libation libation, float fraction) {
        return InfoRow.withBar(libationLine(libation), fraction, ChainColors.colorAt(libation.chain(), ChainColors.currentTime()));
    }

    /**
     * @return the row of a crafting progress, with its progress bar below the text.
     */
    public static InfoRow progressRow(String key, float progress) {
        float clamped = Mth.clamp(progress, 0.0F, 1.0F);
        return InfoRow.withBar(Component.translatable(key, (int) (clamped * 100)), clamped, PROGRESS_COLOR);
    }

    /**
     * The gold of the crafting progress bars, the libation bar is in the color of its chain.
     */
    public static final int PROGRESS_COLOR = 0xFFFFD36B;

    /**
     * The green of a finished result that waits in an output.
     */
    private static final int READY_COLOR = 0xFF55DD55;

    /**
     * The orange of the burn bar of the Fire Lift, distinct from the gold of the crafting bars and the chain color of the libation bar.
     */
    private static final int BURN_COLOR = 0xFFE8743B;
}
