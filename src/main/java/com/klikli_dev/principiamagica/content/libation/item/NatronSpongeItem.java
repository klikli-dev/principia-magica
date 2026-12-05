// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.item;

import com.klikli_dev.principiamagica.content.KeyCombo;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.PrincipleSplashOptions;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.resource.ResourceStack;

import java.util.function.Consumer;

/**
 * Reusable mineral-salt purification sponge. Right-clicking a vessel pours out its whole libation, the libation is discarded.
 * Refuses a vessel while a pass is in progress, the same as taps and phials, while still removing raw input and all other libations.
 */
public class NatronSpongeItem extends Item {

    public NatronSpongeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockEntity blockEntity = level.getBlockEntity(pos);
        // A container that does not accept hand tools (the libation channel) passes the sponge by
        if (blockEntity instanceof LibationContainer container && !container.acceptsHandTools()) {
            return InteractionResult.PASS;
        }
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
        if (blockEntity instanceof VesselBlockEntity vessel
                && !vessel.libationTank().isEmpty()
                && vessel.drainHold() == VesselBlockEntity.DrainHold.PASS_IN_PROGRESS) {
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendOverlayMessage(Component.translatable("message.principiamagica.natron_sponge.pass_in_progress"));
            }
            return InteractionResult.FAIL;
        }

        Libation poured = pourOut(blockHandler);
        if (poured.isEmpty()) {
            return InteractionResult.PASS;
        }

        serverLevel.playSound(null, pos, SoundRegistry.NATRON_SPONGE_BLOT.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        serverLevel.sendParticles(new PrincipleSplashOptions(poured.chain().representativeColor()),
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
