// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin;

import com.klikli_dev.principiamagica.content.stylus.world.WardedBlockGuard;
import com.klikli_dev.principiamagica.content.stylus.world.WardedBlockInteractions;
import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DispenserBlock.class)
public abstract class DispenserBlockMixin {

    @WrapOperation(
            method = "dispenseFrom",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/core/dispenser/DispenseItemBehavior;dispense(Lnet/minecraft/core/dispenser/BlockSource;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;"
            )
    )
    private ItemStack principiamagica$guardWardedDispense(DispenseItemBehavior behavior, BlockSource source,
                                                          ItemStack stack, Operation<ItemStack> original) {
        ServerLevel level = source.level();
        Direction facing = source.state().getValue(DispenserBlock.FACING);
        BlockPos targetPos = source.pos().relative(facing);
        if (!WardedBlocksData.isWarded(level, targetPos)) {
            return original.call(behavior, source, stack);
        }
        Direction hitFace = facing.getOpposite();
        if (WardedBlockInteractions.shouldBlockDispense(level, targetPos, facing, stack)) {
            WardedBlocksData.onWardStopped(level, targetPos, hitFace, null);
            level.levelEvent(1001, source.pos(), 0);
            return stack;
        }
        WardedBlockGuard.pushDispense(level, targetPos, hitFace, stack);
        try {
            return original.call(behavior, source, stack);
        } finally {
            WardedBlockGuard.popDispense(level);
        }
    }
}
