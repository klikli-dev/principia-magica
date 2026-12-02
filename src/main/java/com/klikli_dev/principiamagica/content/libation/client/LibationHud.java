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
 * Hidden with F1 and while a screen is open.
 */
public class LibationHud {

    private static final int OFFSET_X = 10;
    private static final int OFFSET_Y = 6;
    private static final int PADDING = 3;
    private static final int LINE_HEIGHT = 9;
    private static final int BAR_GAP = 3;
    private static final int BAR_WIDTH = 60;
    private static final int BAR_HEIGHT = 3;
    private static final int BACKGROUND_COLOR = 0xA0000000;
    private static final int BAR_TRACK_COLOR = 0xFF303030;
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
        List<Component> lines = new ArrayList<>();
        float barFraction = -1.0F;
        int barColor = TEXT_COLOR;

        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof DryingSlabBlockEntity drying) {
            Libation libation = drying.getLibation();
            if (!libation.isEmpty()) {
                lines.add(libationLine(libation));
                barFraction = libation.volume() / (float) drying.libationTank().limits().maxVolume();
                barColor = libation.chain().color();
            }
            Optional<DryingRecipe> recipe = drying.getInput().isEmpty() ? Optional.empty() : LibationRecipes.drying(drying.getInput());
            Optional<CrystallisationRecipe> crystallisation = recipe.isPresent()
                    ? Optional.empty()
                    : LibationRecipes.crystallisation(drying.getInput(), libation);
            if (recipe.isPresent()) {
                float progress = drying.getDisplayProgress(level.getGameTime(), partialTick) / recipe.get().time();
                lines.add(Component.translatable("hud.principiamagica.drying", (int) (Mth.clamp(progress, 0.0F, 1.0F) * 100)));
            } else if (crystallisation.isPresent()) {
                float progress = drying.getDisplayProgress(level.getGameTime(), partialTick) / crystallisation.get().time();
                lines.add(Component.translatable("hud.principiamagica.crystallising", (int) (Mth.clamp(progress, 0.0F, 1.0F) * 100)));
            }
            if (drying.blockedReason() != null) {
                lines.add(blockedLine(drying.blockedReason()));
            }
        } else if (blockEntity instanceof LibationSlabBlockEntity slab) {
            Libation stored = slab.getStored();
            lines.add(libationLine(stored));
            barFraction = stored.volume() / (float) LibationSlabBlockEntity.WATER_CAPACITY;
            barColor = stored.chain().color();
            lines.add(Component.translatable("hud.principiamagica.water", slab.getWater()));
            if (slab.isDissolving()) {
                lines.add(Component.translatable("hud.principiamagica.slab.dissolving"));
            } else if (slab.blockedReason() != null) {
                lines.add(blockedLine(slab.blockedReason()));
            }
        } else if (blockEntity instanceof ImbuingTroughBlockEntity trough) {
            Libation libation = trough.getLibation();
            lines.add(libationLine(libation));
            barFraction = libation.volume() / (float) trough.libationTank().limits().maxVolume();
            barColor = libation.chain().color();
            lines.addAll(imbuingLines(trough, libation, level.getGameTime(), partialTick));
        } else if (blockEntity instanceof SemaTableBlockEntity sema) {
            Libation libation = sema.getLibation();
            lines.add(libationLine(libation));
            barFraction = libation.volume() / (float) sema.libationTank().limits().maxVolume();
            barColor = libation.chain().color();
            lines.addAll(semaLines(sema, level, level.getGameTime(), partialTick));
        } else if (blockEntity instanceof VesselBlockEntity vessel) {
            Libation libation = vessel.getLibation();
            lines.add(libationLine(libation));
            barFraction = libation.volume() / (float) vessel.libationTank().limits().maxVolume();
            barColor = libation.chain().color();
            if (vessel.properties().hasTechniques()) {
                lines.add(techniqueLine(vessel.technique()));
                if (vessel.technique() == Technique.DIRECTED) {
                    lines.add(filterLine(vessel));
                }
            }
            Component pass = passLine(vessel, level.getGameTime(), partialTick);
            if (pass != null) {
                lines.add(pass);
            }
        } else if (blockEntity instanceof LibationContainer container) {
            Libation libation = container.getLibation();
            lines.add(libationLine(libation));
            barFraction = libation.volume() / (float) container.libationTank().limits().maxVolume();
            barColor = libation.chain().color();
        }

        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof SpoutBlock) {
            lines.add(spoutLine(state));
        } else {
            Direction spoutSide = LibationUtils.spoutSide(level, pos);
            if (spoutSide != null) {
                lines.add(spoutLine(level.getBlockState(pos.relative(spoutSide))));
            }
        }

        if (lines.isEmpty()) {
            return;
        }
        this.renderPanel(graphics, minecraft.font, lines, barFraction, barColor, minecraft.getWindow().getGuiScaledWidth() / 2 + OFFSET_X,
                minecraft.getWindow().getGuiScaledHeight() / 2 + OFFSET_Y);
    }

    /**
     * @return the lines of the Sema Table after its output: the two vases and the join they make, then the progress of the cycle or the
     * reason it waits. Shared with the Jade plugin.
     */
    public static List<Component> semaLines(SemaTableBlockEntity sema, Level level, long gameTime, float partialTick) {
        List<Component> lines = new ArrayList<>();
        SemaTableBlockEntity.Plan plan = sema.plan(level);
        lines.add(Component.translatable("hud.principiamagica.sema.recipe",
                vaseText(plan.vases().base(), plan.base()),
                vaseText(plan.vases().addition(), plan.addition()),
                resultText(plan)));

        Outcome.Reason reason = plan.blocked() != null ? plan.blocked() : sema.blockedReason();
        if (reason != null) {
            lines.add(blockedLine(reason));
        } else {
            float progress = sema.getCycleProgress(gameTime, partialTick) / SemaTableBlockEntity.CYCLE_TICKS;
            lines.add(Component.translatable("hud.principiamagica.sema.progress", (int) (Mth.clamp(progress, 0.0F, 1.0F) * 100)));
        }
        return lines;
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
     * @return the lines of the imbuing trough: the potency the item would get, its progress, or the reason it waits.
     */
    private static List<Component> imbuingLines(ImbuingTroughBlockEntity trough, Libation libation, long gameTime, float partialTick) {
        List<Component> lines = new ArrayList<>();
        ItemStack input = trough.getInput();
        if (input.isEmpty()) {
            return lines;
        }
        if (trough.previewPotency() > 0) {
            lines.add(Component.translatable("hud.principiamagica.imbuing.potency", Imbuement.roman(trough.previewPotency())));
        }
        Optional<ImbuingRecipe> recipe = LibationRecipes.imbuing(input, libation);
        if (recipe.isPresent() && trough.blockedReason() == null) {
            float progress = trough.getDisplayProgress(gameTime, partialTick) / recipe.get().time();
            lines.add(Component.translatable("hud.principiamagica.imbuing.progress", (int) (Mth.clamp(progress, 0.0F, 1.0F) * 100)));
        }
        if (trough.blockedReason() != null) {
            lines.add(blockedLine(trough.blockedReason()));
        }
        return lines;
    }

    /**
     * @return the status of the pass: processed, the reason it waits, or the progress in percent. Null while the vessel is empty.
     */
    private static @Nullable Component passLine(VesselBlockEntity vessel, long gameTime, float partialTick) {
        if (vessel.properties().operation() == VesselProperties.Operation.NONE) {
            return null;
        }
        if (vessel.isProcessed()) {
            return Component.translatable("hud.principiamagica.vessel.processed");
        }
        if (vessel.blockedReason() != null) {
            return blockedLine(vessel.blockedReason());
        }
        if (vessel.getLibation().isEmpty()) {
            return null;
        }
        float progress = vessel.getPassProgress(gameTime, partialTick) / vessel.currentPassTime();
        return Component.translatable("hud.principiamagica.vessel.processing", (int) (Mth.clamp(progress, 0.0F, 1.0F) * 100));
    }

    /**
     * @return the line with the technique the machine runs.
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

    private void renderPanel(GuiGraphicsExtractor graphics, Font font, List<Component> lines, float barFraction, int barColor, int x, int y) {
        int width = 0;
        for (Component line : lines) {
            width = Math.max(width, font.width(line));
        }
        if (barFraction >= 0.0F) {
            width = Math.max(width, BAR_WIDTH);
        }
        int height = lines.size() * LINE_HEIGHT + (barFraction >= 0.0F ? BAR_GAP + BAR_HEIGHT : 0);
        graphics.fill(x, y, x + width + 2 * PADDING, y + height + 2 * PADDING, BACKGROUND_COLOR);

        int textX = x + PADDING;
        int textY = y + PADDING;
        for (int index = 0; index < lines.size(); index++) {
            graphics.text(font, lines.get(index), textX, textY + index * LINE_HEIGHT, TEXT_COLOR, true);
        }
        if (barFraction >= 0.0F) {
            int barY = textY + lines.size() * LINE_HEIGHT + BAR_GAP;
            graphics.fill(textX, barY, textX + BAR_WIDTH, barY + BAR_HEIGHT, BAR_TRACK_COLOR);
            graphics.fill(textX, barY, textX + Math.round(BAR_WIDTH * Mth.clamp(barFraction, 0.0F, 1.0F)), barY + BAR_HEIGHT,
                    ARGB.opaque(barColor));
        }
    }
}
