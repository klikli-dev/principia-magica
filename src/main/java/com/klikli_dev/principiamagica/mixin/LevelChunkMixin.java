// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.mixin;

import com.klikli_dev.principiamagica.content.stylus.world.WardedBlockGuard;
import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
public abstract class LevelChunkMixin {

    @Shadow
    public abstract Level getLevel();

    @Shadow
    public abstract BlockState getBlockState(BlockPos pos);

    @Inject(method = "setBlockState", at = @At("HEAD"), cancellable = true)
    private void principiamagica$guardWardedBlock(BlockPos pos, BlockState state, int flags,
                                                 CallbackInfoReturnable<BlockState> cir) {
        Level level = this.getLevel();
        if (level == null) {
            return;
        }
        BlockState oldState = this.getBlockState(pos);
        if (!WardedBlockGuard.allowSetBlock(level, pos, oldState, state)) {
            // A null old state tells Level.setBlock that the change failed, so no side effects or notifications run.
            cir.setReturnValue(null);
            cir.cancel();
        }
    }

    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void principiamagica$onBlockReplaced(BlockPos pos, BlockState state, int flags,
                                                 CallbackInfoReturnable<BlockState> cir) {
        BlockState oldState = cir.getReturnValue();
        if (oldState == null || oldState.getBlock() == state.getBlock()) {
            return;
        }
        Level level = this.getLevel();
        if (level instanceof ServerLevel serverLevel && WardedBlocksData.hasWards(serverLevel)) {
            WardedBlocksData.onBlockReplaced(serverLevel, pos, oldState, state);
        }
    }
}
