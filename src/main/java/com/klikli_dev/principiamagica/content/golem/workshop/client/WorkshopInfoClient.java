// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.client;

import com.klikli_dev.principiamagica.ClientConfig;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopParts;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.WorldPickMode;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.ScribalOrreryBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.WaterClockBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.mat.WorkMatBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfGeometry;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveBlock;
import com.klikli_dev.principiamagica.content.seal.SealBlock;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopInfoRequest;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Asks the server for the snapshot of the block under the crosshair, while either the HUD or Jade info is on: at once when the target
 * changes, subject to the minimum gap the server enforces, then on the timing of {@link WorkshopInfoTiming}, so a block that becomes a
 * machine is picked up without asking every tick. Client side only.
 */
public final class WorkshopInfoClient {

    private WorkshopInfoClient() {
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!ClientConfig.BLOCK_HUD.get() && !ClientConfig.JADE_INFO.get()) {
            WorkshopInfoCache.drop();
            return;
        }
        if (minecraft.player == null || minecraft.level == null || minecraft.screen != null || minecraft.options.hideGui
                || WorldPickMode.isActive()) {
            return;
        }
        if (!(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            WorkshopInfoCache.drop();
            return;
        }
        BlockPos pos = hit.getBlockPos();
        if (!shouldAsk(minecraft.level, pos)) {
            WorkshopInfoCache.drop();
            return;
        }
        long now = minecraft.level.getGameTime();
        Vec3 location = hit.getLocation();
        int slot = -1;
        BlockState state = minecraft.level.getBlockState(pos);
        if (state.getBlock() instanceof TabletShelfBlock) {
            // The tablets lie three pixels behind the plate's front face: from above, the slot under the hit on the front face need not be
            // the one seen at the tablets' depth. Continue the view ray to the tablets' plane; the server re-checks the plane depth, so a
            // hit that was not a front-face hit still gives no slot.
            var facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            location = TabletShelfGeometry.projectToTabletPlane(facing, minecraft.player.getEyePosition(), location, pos);
            slot = TabletShelfGeometry.slotAt(facing, location, pos).orElse(-1);
        }
        BlockPos target = WorkshopInfoCache.target();
        if (target == null || !target.equals(pos)) {
            // The newest target goes out when the minimum gap is over, not before: a fast sweep asks once, for the last block
            if (WorkshopInfoTiming.gapOver(now, WorkshopInfoCache.lastAskGameTime())) {
                ask(pos, location, slot, now);
            }
            return;
        }
        if (WorkshopInfoTiming.slotChanged(slot, WorkshopInfoCache.lastSlot())) {
            WorkshopInfoCache.clearShelfAim(pos, slot);
        }
        if (WorkshopInfoTiming.shouldAskSameTarget(now, WorkshopInfoCache.lastAskGameTime(), WorkshopInfoCache.answered(),
                WorkshopInfoCache.hasSnapshot(), slot, WorkshopInfoCache.lastSlot())) {
            ask(pos, location, slot, now);
        }
    }

    private static void ask(BlockPos pos, Vec3 location, int slot, long now) {
        WorkshopInfoCache.markAsked(pos, now, slot);
        Networking.sendToServer(new MessageWorkshopInfoRequest(pos.immutable(), location));
    }

    /**
     * Whether the block may show a snapshot: a built part, a board or a seal, or a block a golem may mark as a machine.
     */
    static boolean shouldAsk(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof TabletShelfBlock || state.getBlock() instanceof ArchiveBlock
                || state.getBlock() instanceof WorkMatBlock || state.getBlock() instanceof ScribalOrreryBlock
                || state.getBlock() instanceof WaterClockBlock || state.getBlock() instanceof OrderBoardBlock
                || state.getBlock() instanceof SealBlock
                || WorkshopParts.markable(state, false);
    }
}
