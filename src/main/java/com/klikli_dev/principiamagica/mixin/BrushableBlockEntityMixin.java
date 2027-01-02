// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin;

import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BrushableBlockEntity.class)
public abstract class BrushableBlockEntityMixin extends BlockEntity {

    @Shadow
    private @Nullable Direction hitDirection;

    protected BrushableBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(method = "brush", at = @At("HEAD"), cancellable = true)
    private void principiamagica$preventWardedBrush(long gameTime, ServerLevel level, LivingEntity user,
                                                    Direction direction, ItemStack brush,
                                                    CallbackInfoReturnable<Boolean> cir) {
        BlockPos pos = this.getBlockPos();
        if (!WardedBlocksData.hasWards(level) || !WardedBlocksData.isWarded(level, pos)) {
            return;
        }
        WardedBlocksData.onWardStopped(level, pos, direction, null);
        cir.setReturnValue(false);
    }

    @Inject(method = "brushingCompleted", at = @At("HEAD"), cancellable = true)
    private void principiamagica$preventWardedBrushComplete(ServerLevel level, LivingEntity user, ItemStack brush,
                                                            CallbackInfo ci) {
        BlockPos pos = this.getBlockPos();
        if (!WardedBlocksData.hasWards(level) || !WardedBlocksData.isWarded(level, pos)) {
            return;
        }
        Direction face = this.hitDirection != null ? this.hitDirection : Direction.UP;
        WardedBlocksData.onWardStopped(level, pos, face, null);
        ci.cancel();
    }
}
