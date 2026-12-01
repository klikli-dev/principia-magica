// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.item;

import com.klikli_dev.principiamagica.content.KeyCombo;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.libation.PrincipleSplashOptions;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.resource.ResourceStack;

import java.util.function.Consumer;

/**
 * Reusable mineral-salt purification sponge. Right-clicking a vessel pours out its whole libation, the libation is discarded.
 */
public class NatronSpongeItem extends Item {

    public NatronSpongeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        ResourceHandler<FluidResource> blockHandler = level.getCapability(Capabilities.Fluid.BLOCK, pos, context.getClickedFace());
        if (blockHandler == null) {
            return InteractionResult.PASS;
        }
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }

        Libation poured = pourOut(blockHandler);
        // A natron bed is discarded as a whole, whatever face is used. From the bottom face only its byproduct is exposed, so pouring
        // out yields nothing while the main tank is full: the main libation is then taken from the bed and shown as poured.
        boolean discarded = false;
        if (level.getBlockEntity(pos) instanceof VesselBlockEntity vessel) {
            Libation remaining = vessel.libationTank().libation();
            if (poured.isEmpty()) {
                poured = remaining;
            }
            if (!remaining.isEmpty() || !vessel.getByproduct().isEmpty()) {
                vessel.discardBed();
                discarded = true;
            }
        }
        if (poured.isEmpty() && !discarded) {
            return InteractionResult.PASS;
        }

        serverLevel.playSound(null, pos, SoundRegistry.NATRON_SPONGE_BLOT.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        serverLevel.sendParticles(new PrincipleSplashOptions(poured.chain().color()),
                pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5,
                8, 0.2, 0.1, 0.2, 0.05);
        return InteractionResult.SUCCESS;
    }

    /**
     * @return the libation that was extracted and discarded, empty if the handler held none.
     */
    private static Libation pourOut(ResourceHandler<FluidResource> handler) {
        ResourceStack<FluidResource> extracted = ResourceHandlerUtil.extractFirst(handler, FluidRegistry::isLibation, Integer.MAX_VALUE, null);
        if (extracted == null) {
            return Libation.EMPTY;
        }
        // The sponge discards the libation, the amount is the volume that the capability extracted (all of its Ka)
        return Libation.ofVolume(FluidRegistry.chainOf(extracted.resource()), extracted.amount());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> adder, TooltipFlag flag) {
        adder.accept(Component.translatable("tooltip.principiamagica.natron_sponge.hint_pour", KeyCombo.RIGHT_CLICK.component()).withStyle(ChatFormatting.DARK_GRAY));
    }
}
