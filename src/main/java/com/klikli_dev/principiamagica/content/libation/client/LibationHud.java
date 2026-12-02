// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.chain.Technique;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.libation.drying.DryingSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.sema.SemaTableBlockEntity;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.spout.SpoutBlock;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselProperties;
import com.klikli_dev.principiamagica.content.principle.recipe.CrystallisationRecipe;
import com.klikli_dev.principiamagica.content.principle.recipe.DryingRecipe;
import com.klikli_dev.principiamagica.content.principle.recipe.ImbuingRecipe;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Crosshair panel for the libation blocks. Vessels, troughs and the slab show their libation with the chain, the volume and the
 * Ka, the slab also shows its water and whether it dissolves, the drying slab shows the drying progress of its input. Spouts show
 * whether they are open, and the machines with an attached spout show the state of that spout.
 * <p>
 * The libation bar sits directly below the libation line, the crafting progress bars sit below their progress lines.
 * <p>
 * Hidden with F1 and while a screen is open.
 */
public class LibationHud {

    private static final int OFFSET_X = 10;
    private static final int OFFSET_Y = 6;
    private static final int PADDING = 3;
    private static final int LINE_HEIGHT = 9;
    private static final int BAR_GAP = 2;
    private static final int BAR_WIDTH = 60;
    private static final int BAR_HEIGHT = 3;
    private static final int BACKGROUND_COLOR = 0xA0000000;
    private static final int BAR_TRACK_COLOR = 0xFF303030;
    /**
     * The gold of the crafting progress bars, the libation bar is in the color of its chain.
     */
    private static final int PROGRESS_COLOR = 0xFFFFD36B;
    private static final int TEXT_COLOR = 0xFFFFFFFF;

    public void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(PrincipiaMagica.loc("libation_hud"), this::render);
    }

    private void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (minecraft.player == null || level == null || minecraft.options.hideGui || minecraft.screen != null) {
            return;
        }
        if (!(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }

        BlockPos pos = hit.getBlockPos();
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
        List<Row> rows = new ArrayList<>();

        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof DryingSlabBlockEntity drying) {
            rows.addAll(dryingRows(drying, level.getGameTime(), partialTick));
        } else if (blockEntity instanceof LibationSlabBlockEntity slab) {
            Libation stored = slab.getStored();
            rows.add(libationRow(stored, stored.volume() / (float) LibationSlabBlockEntity.WATER_CAPACITY));
            rows.add(Row.plain(Component.translatable("hud.principiamagica.water", slab.getWater())));
            if (slab.isDissolving()) {
                rows.add(Row.plain(Component.translatable("hud.principiamagica.slab.dissolving")));
            } else if (slab.blockedReason() != null) {
                rows.add(Row.plain(blockedLine(slab.blockedReason())));
            }
        } else if (blockEntity instanceof ImbuingTroughBlockEntity trough) {
            Libation libation = trough.getLibation();
            rows.add(libationRow(libation, libation.volume() / (float) trough.libationTank().limits().maxVolume()));
            rows.addAll(imbuingRows(trough, libation, level.getGameTime(), partialTick));
        } else if (blockEntity instanceof SemaTableBlockEntity sema) {
            Libation libation = sema.getLibation();
            rows.add(libationRow(libation, libation.volume() / (float) sema.libationTank().limits().maxVolume()));
            rows.addAll(semaRows(sema, level, level.getGameTime(), partialTick));
        } else if (blockEntity instanceof VesselBlockEntity vessel) {
            Libation libation = vessel.getLibation();
            rows.add(libationRow(libation, libation.volume() / (float) vessel.libationTank().limits().maxVolume()));
            if (vessel.properties().hasTechniques()) {
                rows.add(Row.plain(techniqueLine(vessel.technique())));
                if (vessel.technique() == Technique.DIRECTED) {
                    rows.add(Row.plain(filterLine(vessel)));
                }
            }
            Row pass = passRow(vessel, level.getGameTime(), partialTick);
            if (pass != null) {
                rows.add(pass);
            }
        } else if (blockEntity instanceof LibationContainer container) {
            Libation libation = container.getLibation();
            rows.add(libationRow(libation, libation.volume() / (float) container.libationTank().limits().maxVolume()));
        }

        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof SpoutBlock) {
            rows.add(Row.plain(spoutLine(state)));
        } else {
            Direction spoutSide = LibationUtils.spoutSide(level, pos);
            if (spoutSide != null) {
                rows.add(Row.plain(spoutLine(level.getBlockState(pos.relative(spoutSide)))));
            }
        }

        if (rows.isEmpty()) {
            return;
        }
        this.renderPanel(graphics, minecraft.font, rows, minecraft.getWindow().getGuiScaledWidth() / 2 + OFFSET_X,
                minecraft.getWindow().getGuiScaledHeight() / 2 + OFFSET_Y);
    }

    /**
     * @return the rows of the Sema Table after its output: the two vases and the join they make, then the progress of the cycle or the
     * reason it waits. The Jade plugin shows the text of these rows.
     */
    public static List<Row> semaRows(SemaTableBlockEntity sema, Level level, long gameTime, float partialTick) {
        List<Row> rows = new ArrayList<>();
        SemaTableBlockEntity.Plan plan = sema.plan(level);
        rows.add(Row.plain(Component.translatable("hud.principiamagica.sema.recipe",
                vaseText(plan.vases().base(), plan.base()),
                vaseText(plan.vases().addition(), plan.addition()),
                resultText(plan))));

        Outcome.Reason reason = plan.blocked() != null ? plan.blocked() : sema.blockedReason();
        if (reason != null) {
            rows.add(Row.plain(blockedLine(reason)));
        } else {
            rows.add(progressRow("hud.principiamagica.sema.progress",
                    sema.getCycleProgress(gameTime, partialTick) / SemaTableBlockEntity.CYCLE_TICKS));
        }
        return rows;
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
     * @return the chain the join makes, or a dash if it makes none.
     */
    private static Component resultText(SemaTableBlockEntity.Plan plan) {
        return plan.result().isEmpty() ? Component.translatable("hud.principiamagica.sema.none") : plan.result().chain().text();
    }

    /**
     * @return the chain, the volume and the Ka of the libation, or the empty line. Shared with the Jade plugin.
     */
    public static Component libationLine(Libation libation) {
        if (libation.isEmpty()) {
            return Component.translatable("hud.principiamagica.libation.empty");
        }
        return Component.translatable("hud.principiamagica.libation", libation.chain().text(), libation.volume(), libation.ka());
    }

    /**
     * @return the rows of the drying slab: its libation if it holds any, the drying or crystallising progress, or the reason it waits.
     * Shared with the Jade plugin.
     */
    public static List<Row> dryingRows(DryingSlabBlockEntity drying, long gameTime, float partialTick) {
        List<Row> rows = new ArrayList<>();
        Libation libation = drying.getLibation();
        if (!libation.isEmpty()) {
            rows.add(libationRow(libation, libation.volume() / (float) drying.libationTank().limits().maxVolume()));
        }
        Optional<DryingRecipe> recipe = drying.getInput().isEmpty() ? Optional.empty() : LibationRecipes.drying(drying.getInput());
        Optional<CrystallisationRecipe> crystallisation = recipe.isPresent()
                ? Optional.empty()
                : LibationRecipes.crystallisation(drying.getInput(), libation);
        if (recipe.isPresent()) {
            rows.add(progressRow("hud.principiamagica.drying", drying.getDisplayProgress(gameTime, partialTick) / recipe.get().time()));
        } else if (crystallisation.isPresent()) {
            rows.add(progressRow("hud.principiamagica.crystallising",
                    drying.getDisplayProgress(gameTime, partialTick) / crystallisation.get().time()));
        }
        if (drying.blockedReason() != null) {
            rows.add(Row.plain(blockedLine(drying.blockedReason())));
        }
        return rows;
    }

    /**
     * @return the rows of the imbuing trough: the potency the item would get, its progress, or the reason it waits.
     */
    private static List<Row> imbuingRows(ImbuingTroughBlockEntity trough, Libation libation, long gameTime, float partialTick) {
        List<Row> rows = new ArrayList<>();
        ItemStack input = trough.getInput();
        if (input.isEmpty()) {
            return rows;
        }
        if (trough.previewPotency() > 0) {
            rows.add(Row.plain(Component.translatable("hud.principiamagica.imbuing.potency", Imbuement.roman(trough.previewPotency()))));
        }
        Optional<ImbuingRecipe> recipe = LibationRecipes.imbuing(input, libation);
        if (recipe.isPresent() && trough.blockedReason() == null) {
            rows.add(progressRow("hud.principiamagica.imbuing.progress",
                    trough.getDisplayProgress(gameTime, partialTick) / recipe.get().time()));
        }
        if (trough.blockedReason() != null) {
            rows.add(Row.plain(blockedLine(trough.blockedReason())));
        }
        return rows;
    }

    /**
     * @return the row of the pass: processed, the reason it waits, or the progress with its bar. Null while the vessel is empty.
     */
    private static @Nullable Row passRow(VesselBlockEntity vessel, long gameTime, float partialTick) {
        if (vessel.properties().operation() == VesselProperties.Operation.NONE) {
            return null;
        }
        if (vessel.isProcessed()) {
            return Row.plain(Component.translatable("hud.principiamagica.vessel.processed"));
        }
        if (vessel.blockedReason() != null) {
            return Row.plain(blockedLine(vessel.blockedReason()));
        }
        if (vessel.getLibation().isEmpty()) {
            return null;
        }
        return progressRow("hud.principiamagica.vessel.processing", vessel.getPassProgress(gameTime, partialTick) / vessel.currentPassTime());
    }

    /**
     * @return the row with the technique the machine runs.
     */
    private static Component techniqueLine(Technique technique) {
        return Component.translatable("hud.principiamagica.technique",
                Component.translatable("technique.principiamagica." + technique.key()));
    }

    /**
     * @return the line with the filter principle of the Directed technique, or that none is set.
     */
    private static Component filterLine(VesselBlockEntity vessel) {
        return vessel.filter()
                .<Component>map(principle -> Component.translatable("hud.principiamagica.filter", principle.value().name()))
                .orElseGet(() -> Component.translatable("hud.principiamagica.filter.none"));
    }

    /**
     * @return the line with whether the spout is open or closed.
     */
    private static Component spoutLine(BlockState spout) {
        String state = spout.getValue(BlockStateProperties.OPEN) ? "hud.principiamagica.spout.open" : "hud.principiamagica.spout.closed";
        return Component.translatable("hud.principiamagica.spout", Component.translatable(state));
    }

    /**
     * @return the line that says why a slab or vessel waits.
     */
    private static Component blockedLine(Outcome.Reason reason) {
        return Component.translatable("hud.principiamagica.blocked",
                Component.translatable("hud.principiamagica.blocked." + reason.name().toLowerCase(Locale.ROOT)));
    }

    /**
     * @return the row of a libation: its chain, volume and Ka, with the fill of the tank below it in the color of the chain.
     */
    private static Row libationRow(Libation libation, float fraction) {
        return new Row(libationLine(libation), fraction, libation.chain().color());
    }

    /**
     * @return the row of a crafting progress, with its progress bar below the text.
     */
    private static Row progressRow(String key, float progress) {
        float clamped = Mth.clamp(progress, 0.0F, 1.0F);
        return new Row(Component.translatable(key, (int) (clamped * 100)), clamped, PROGRESS_COLOR);
    }

    private void renderPanel(GuiGraphicsExtractor graphics, Font font, List<Row> rows, int x, int y) {
        int width = 0;
        int height = 0;
        for (Row row : rows) {
            width = Math.max(width, font.width(row.text()));
            if (row.hasBar()) {
                width = Math.max(width, BAR_WIDTH);
            }
            height += row.height();
        }
        graphics.fill(x, y, x + width + 2 * PADDING, y + height + 2 * PADDING, BACKGROUND_COLOR);

        int rowX = x + PADDING;
        int rowY = y + PADDING;
        for (Row row : rows) {
            graphics.text(font, row.text(), rowX, rowY, TEXT_COLOR, true);
            if (row.hasBar()) {
                int barY = rowY + LINE_HEIGHT;
                graphics.fill(rowX, barY, rowX + BAR_WIDTH, barY + BAR_HEIGHT, BAR_TRACK_COLOR);
                graphics.fill(rowX, barY, rowX + Math.round(BAR_WIDTH * Mth.clamp(row.barFraction(), 0.0F, 1.0F)), barY + BAR_HEIGHT,
                        ARGB.opaque(row.barColor()));
            }
            rowY += row.height();
        }
    }

    /**
     * A line of the panel, with an optional bar directly below it.
     *
     * @param text        the text of the line.
     * @param barFraction the fill of the bar in [0, 1], negative if the line has no bar.
     * @param barColor    the color of the fill of the bar.
     */
    public record Row(Component text, float barFraction, int barColor) {

        /**
         * @return a line without a bar.
         */
        public static Row plain(Component text) {
            return new Row(text, -1.0F, TEXT_COLOR);
        }

        boolean hasBar() {
            return this.barFraction >= 0.0F;
        }

        int height() {
            return LINE_HEIGHT + (this.hasBar() ? BAR_HEIGHT + BAR_GAP : 0);
        }
    }
}
