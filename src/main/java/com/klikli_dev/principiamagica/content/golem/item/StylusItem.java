// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item;

import com.klikli_dev.principiamagica.content.KeyCombo;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingChecklist;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingJob;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopParts;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSelection;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.GlyphTargeting;
import com.klikli_dev.principiamagica.content.golem.workplace.PendingGlyph;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedMembership;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorageActions;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticHelper;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticNode;
import com.klikli_dev.principiamagica.content.seal.SealBlock;
import com.klikli_dev.principiamagica.content.seal.SealClicks;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageSyncGolemWorkplace;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.TriState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Copper stylus: a crafting tool that is never consumed, and the tool used to configure golems. See the tooltip for the controls.
 * Clicks are dispatched to {@link StylusEntityInteraction} and {@link StylusBlockInteraction}.
 */
public class StylusItem extends Item {

    /**
     * The squared distance within which the selected golem can be reached with the stylus.
     */
    public static final double MAX_DISTANCE_SQR = 64.0 * 64.0;

    public StylusItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof GolemEntity golem)) {
            return InteractionResult.PASS;
        }

        if (!(player instanceof ServerPlayer serverPlayer) || !(golem.level() instanceof ServerLevel)) {
            return InteractionResult.SUCCESS;
        }

        if (!player.getUUID().equals(golem.getOwnerUUID())) {
            serverPlayer.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.not_owner"));
            return InteractionResult.FAIL;
        }

        // The held stack, not the one passed in: in creative vanilla passes a copy, and changes to it are lost
        ItemStack held = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            // Sneaking on another golem while one is selected shares storage with it, see SharedStorageActions
            Optional<GolemEntity> selected = findSelectedGolem(serverPlayer, held);
            if (selected.isPresent() && !selected.get().getUUID().equals(golem.getUUID())) {
                return SharedStorageActions.toggle(serverPlayer, selected.get(), golem);
            }
        }

        return StylusEntityInteraction.interact(held, serverPlayer, golem);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }

        if (!(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.FAIL;
        }

        ItemStack stack = context.getItemInHand();
        BlockPos clicked = context.getClickedPos();

        // A seal is the container behind it: a stylus click on it acts on that container, with a golem selected or not
        boolean onSeal = serverLevel.getBlockState(clicked).getBlock() instanceof SealBlock;
        boolean golemSelected = stack.get(DataComponentRegistry.STYLUS_SELECTION.get()) != null;

        // A board with no golem selected selects its workshop, so the parts of the workshop glow for the holder
        if (!golemSelected && serverLevel.getBlockState(clicked).getBlock() instanceof OrderBoardBlock && WorkshopBoards.at(serverLevel, clicked).isPresent()) {
            WorkshopSelection.toggle(serverLevel, player, stack, clicked);
            return InteractionResult.SUCCESS;
        }
        // A workshop part with no golem selected acts for the workshop the stylus has selected, see StylusWorkshopInteraction
        if (!golemSelected && StylusWorkshopInteraction.partWithoutGolem(serverLevel, player, stack, clicked, context.getClickedFace(), player.isShiftKeyDown())) {
            return InteractionResult.SUCCESS;
        }
        // A container clicked with a workshop selected (and no golem) cycles or removes its link for the workshop
        if (!golemSelected && stack.has(DataComponentRegistry.STYLUS_WORKSHOP.get())) {
            BlockPos containerPos = clicked;
            Direction containerFace = context.getClickedFace();
            if (onSeal) {
                containerFace = serverLevel.getBlockState(clicked).getValue(BlockStateProperties.HORIZONTAL_FACING);
                containerPos = SealClicks.supportOf(clicked, containerFace);
            }
            if (StylusWorkshopInteraction.containerWithoutGolem(serverLevel, player, stack, containerPos, containerFace, player.isShiftKeyDown())) {
                return InteractionResult.SUCCESS;
            }
        }

        // Meridian Dais & aimable optics: when no golem is selected, clicking an optic selects it for auto-aim,
        // aims the previously selected optic at the clicked target, locks on sneak-click, or activates the Dais.
        if (!golemSelected && serverLevel.getBlockEntity(clicked) instanceof OpticNode optic) {
            interactOptic(serverLevel, player, stack, clicked, optic);
            return InteractionResult.SUCCESS;
        }

        if (!golemSelected && stack.has(DataComponentRegistry.STYLUS_OPTIC.get())) {
            serverLevel.playSound(null, context.getClickedPos(), SoundRegistry.STYLUS_FAIL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.optic_select_target"));
            return InteractionResult.FAIL;
        }

        if (!golemSelected) {
            serverLevel.playSound(null, context.getClickedPos(), SoundRegistry.STYLUS_FAIL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.no_golem_selected"));
            return InteractionResult.FAIL;
        }

        Optional<GolemEntity> selected = findSelectedGolem(player, stack);
        if (selected.isEmpty()) {
            // A pending corner move still owes its footprint to the golem, so the selection is kept until it can be restored
            if (!hasPendingMove(stack)) {
                stack.remove(DataComponentRegistry.STYLUS_SELECTION.get());
                stack.remove(DataComponentRegistry.STYLUS_PENDING_GLYPH.get());
            }
            serverLevel.playSound(null, context.getClickedPos(), SoundRegistry.STYLUS_FAIL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.golem_not_found"));
            return InteractionResult.FAIL;
        }

        GolemEntity golem = selected.get();
        if (!player.getUUID().equals(golem.getOwnerUUID())) {
            serverLevel.playSound(null, context.getClickedPos(), SoundRegistry.STYLUS_FAIL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.not_owner"));
            return InteractionResult.FAIL;
        }

        BlockPos target = clicked;
        Direction face = context.getClickedFace();
        if (onSeal) {
            // The click acts on the container behind the seal, which must allow the click like a click on the container itself
            face = serverLevel.getBlockState(clicked).getValue(BlockStateProperties.HORIZONTAL_FACING);
            target = SealClicks.supportOf(clicked, face);
            BlockHitResult containerHit = SealClicks.supportHit(clicked, face,
                    new BlockHitResult(context.getClickLocation(), context.getClickedFace(), clicked, context.isInside()));
            if (!SealClicks.mayForward(serverLevel, player, context.getHand(), containerHit)) {
                serverLevel.playSound(null, clicked, SoundRegistry.STYLUS_FAIL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                return InteractionResult.FAIL;
            }

            showSealHint(stack, player);
        }

        // A board connects the golem's group to its workshop, a workshop part is linked or unlinked; both come before the corner and container logic
        if (!onSeal && StylusWorkshopInteraction.interact(serverLevel, player, golem, clicked, context.getClickedFace(), player.isShiftKeyDown())) {
            return InteractionResult.SUCCESS;
        }

        StylusBlockInteraction.interact(serverLevel, player, stack, golem, target, face);
        return InteractionResult.SUCCESS;
    }

    /**
     * Handles a Copper Stylus right-click on a Meridian {@link OpticNode} when no golem is selected:
     * selects an aimable optic on the first click, auto-aims the selected optic at the clicked target on the second
     * click, toggles lock on sneak-click, or activates the Meridian Dais when no optic is selected.
     */
    public static void interactOptic(ServerLevel level, ServerPlayer player, ItemStack stack, BlockPos clicked, OpticNode optic) {
        GlobalPos pending = stack.get(DataComponentRegistry.STYLUS_OPTIC.get());
        boolean sneaking = player.isShiftKeyDown();

        if (pending != null && pending.dimension().equals(level.dimension())) {
            if (pending.pos().equals(clicked)) {
                stack.remove(DataComponentRegistry.STYLUS_OPTIC.get());
                if (sneaking) {
                    optic.onAimClicked(player, true);
                } else {
                    level.playSound(null, clicked, SoundRegistry.STYLUS_DESELECT.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                    player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.optic_deselected"));
                }
                return;
            }
            if (level.isLoaded(pending.pos())
                    && level.getBlockEntity(pending.pos()) instanceof OpticNode source
                    && source.isAimable()) {
                stack.remove(DataComponentRegistry.STYLUS_OPTIC.get());
                OpticHelper.handleAutoAim(level, pending.pos(), source, optic, player);
                return;
            }
            stack.remove(DataComponentRegistry.STYLUS_OPTIC.get());
        } else if (pending != null) {
            stack.remove(DataComponentRegistry.STYLUS_OPTIC.get());
        }

        if (!optic.isAimable()) {
            optic.onAimClicked(player, sneaking);
            return;
        }

        if (sneaking) {
            optic.onAimClicked(player, true);
            return;
        }

        if (optic.aim().locked() && !optic.isSlipped()) {
            optic.onAimClicked(player, false);
            return;
        }

        stack.set(DataComponentRegistry.STYLUS_OPTIC.get(), GlobalPos.of(level.dimension(), clicked));
        level.playSound(null, clicked, SoundRegistry.STYLUS_SELECT.get(), SoundSource.BLOCKS, 0.85F, 1.15F);
        player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.optic_selected"));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS;
        }

        if (stack.remove(DataComponentRegistry.STYLUS_OPTIC.get()) != null) {
            level.playSound(null, player.blockPosition(), SoundRegistry.STYLUS_DESELECT.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            serverPlayer.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.optic_deselected"));
            return InteractionResult.SUCCESS;
        }

        switch (cancelPending(stack, serverPlayer)) {
            case CORNER_CANCELLED -> {
                level.playSound(null, player.blockPosition(), SoundRegistry.STYLUS_DESELECT.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
                serverPlayer.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.corner_cancelled"));
            }
            case MOVE_CANCELLED -> {
                level.playSound(null, player.blockPosition(), SoundRegistry.STYLUS_DESELECT.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
                serverPlayer.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.corner_move_cancelled"));
            }
            case MOVE_KEPT -> {
                if (player.isShiftKeyDown()) {
                    // Escape hatch for a move whose golem can never be reached again: the moved work area is lost
                    stack.remove(DataComponentRegistry.STYLUS_PENDING_GLYPH.get());
                    stack.remove(DataComponentRegistry.STYLUS_SELECTION.get());
                    level.playSound(null, player.blockPosition(), SoundRegistry.STYLUS_DESELECT.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
                    serverPlayer.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.corner_move_discarded"));
                } else {
                    level.playSound(null, player.blockPosition(), SoundRegistry.STYLUS_FAIL.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
                    serverPlayer.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.corner_move_golem_not_found"));
                }
            }
            case NONE -> {
                if (player.isShiftKeyDown() && stack.remove(DataComponentRegistry.STYLUS_SELECTION.get()) != null) {
                    WorkshopSelection.onPlayerTick(serverPlayer);
                    level.playSound(null, player.blockPosition(), SoundRegistry.STYLUS_DESELECT.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
                    serverPlayer.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.cleared"));
                }
            }
        }

        return InteractionResult.SUCCESS;
    }

    /**
     * What {@link #cancelPending(ItemStack, ServerPlayer)} did with the pending corner.
     */
    public enum CancelOutcome {
        /** There was no pending corner. */
        NONE,
        /** A pending corner that did not move a footprint was removed. */
        CORNER_CANCELLED,
        /** A pending corner move was cancelled and its original footprint restored to the selected golem. */
        MOVE_CANCELLED,
        /** A pending corner move could not be restored because the selected golem is not reachable, so it stays on the stack. */
        MOVE_KEPT
    }

    private static boolean hasPendingMove(ItemStack stack) {
        PendingGlyph pending = stack.get(DataComponentRegistry.STYLUS_PENDING_GLYPH.get());
        return pending != null && pending.original().isPresent();
    }

    /**
     * Cancels the pending corner on the stack. A pending corner move is only removed once its original footprint has been
     * restored to the selected golem. If the golem is not reachable, the move stays on the stack, so the footprint is not lost.
     */
    public static CancelOutcome cancelPending(ItemStack stack, ServerPlayer player) {
        PendingGlyph pending = stack.get(DataComponentRegistry.STYLUS_PENDING_GLYPH.get());
        if (pending == null) {
            return CancelOutcome.NONE;
        }

        if (pending.original().isEmpty()) {
            stack.remove(DataComponentRegistry.STYLUS_PENDING_GLYPH.get());
            return CancelOutcome.CORNER_CANCELLED;
        }

        Optional<GolemEntity> golem = findSelectedGolem(player, stack);
        if (golem.isEmpty()) {
            return CancelOutcome.MOVE_KEPT;
        }

        ServerLevel level = (ServerLevel) golem.get().level();
        Workplace current = golem.get().getWorkplace(level).orElse(Workplace.EMPTY);
        applyWorkplaceEdit(player, golem.get(), StylusActions.restoreFootprint(current, pending.original().get(), pending.originalMemory()));
        stack.remove(DataComponentRegistry.STYLUS_PENDING_GLYPH.get());
        return CancelOutcome.MOVE_CANCELLED;
    }

    /**
     * Suppresses block interaction (e.g. opening chests) when right-clicking a block with a stylus that has a golem selected,
     * so container linking works with a plain right-click. A board with a workshop is the same: a plain right-click selects its workshop,
     * and the board's screen only opens with an empty hand (or sneaking).
     */
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof StylusItem)) {
            return;
        }
        boolean golemSelected = stack.has(DataComponentRegistry.STYLUS_SELECTION.get());
        boolean boardWithWorkshop = event.getLevel().getBlockEntity(event.getPos()) instanceof OrderBoardBlockEntity board
                && board.workshop().isPresent();
        boolean workshopSelected = stack.has(DataComponentRegistry.STYLUS_WORKSHOP.get());
        if (suppressesBlockUse(event.getLevel(), event.getPos(), golemSelected, boardWithWorkshop, workshopSelected)) {
            event.setUseBlock(TriState.FALSE);
        }
    }

    /**
     * Whether a right-click with a stylus on the block is the stylus's click, so the block's own use does not happen: a golem or a workshop board
     * with a selection always is; a tablet shelf is always a part; a linked machine is a part, and so is an unlinked machine that the selected workshop
     * would mark. Any other block, such as an unmarked furnace with nothing selected, keeps its own use.
     * <p>
     * Only the server knows the links and the capability, so on the client a linked machine is left to the server, which cancels the use there.
     *
     * @return true if the block's use is suppressed
     */
    public static boolean suppressesBlockUse(Level level, BlockPos pos, boolean golemSelected, boolean boardWithWorkshop, boolean workshopSelected) {
        if (golemSelected || boardWithWorkshop) {
            return true;
        }

        if (WorkshopParts.isBuiltPart(level.getBlockState(pos))) {
            return true;
        }

        if (level.getBlockEntity(pos) instanceof OpticNode) {
            return true;
        }

        if (!(level instanceof ServerLevel server)) {
            return false;
        }

        return Workshops.of(server).isLinkedPart(server.dimension(), pos)
                || (workshopSelected && (WorkshopParts.canMark(server, pos, true) || ContainerAccess.hasItemCapability(server, pos)));
    }

    /**
     * Tells the player once per golem selection that the click acts on the container behind the seal. The golem remembered on the stylus is the
     * one already told, so the hint does not repeat on every click.
     */
    private static void showSealHint(ItemStack stack, ServerPlayer player) {
        UUID selected = stack.get(DataComponentRegistry.STYLUS_SELECTION.get());
        if (selected == null || selected.equals(stack.get(DataComponentRegistry.STYLUS_SEAL_HINT.get()))) {
            return;
        }

        player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.seal_container"));
        stack.set(DataComponentRegistry.STYLUS_SEAL_HINT.get(), selected);
    }

    /**
     * Applies a workplace edit, clears stale brain cooldowns so the golem reacts immediately, and syncs to the player.
     */
    public static void applyWorkplaceEdit(ServerPlayer player, GolemEntity golem, Workplace updated) {
        golem.updateWorkplace(current -> updated);
        golem.getBrain().eraseMemory(MemoryModuleTypeRegistry.RESTOCK_COOLDOWN.value());
        golem.getBrain().eraseMemory(MemoryModuleTypeRegistry.UNREACHABLE_TARGETS.value());
        syncWorkplace(player, golem);
    }

    /**
     * Cycles (plain) or removes (sneaking) the container at pos, for a container the client targeted, e.g. in the air or with the link
     * already there. Validates the same things as the other stylus edits: the player owns the golem, holds its selection in range, the
     * stylus has no pending corner, and the position is in reach of the player's eyes.
     *
     * @return whether the container was acted on
     */
    public static boolean targetLink(ServerPlayer player, GolemEntity golem, BlockPos pos, Direction face, boolean remove) {
        if (!player.getUUID().equals(golem.getOwnerUUID()) || !isWithinRange(player, golem) || !holdsSelection(player, golem)) {
            return false;
        }

        // A pending corner in another dimension does not block the click, the same as on the client and in StylusBlockInteraction
        ServerLevel level = (ServerLevel) golem.level();
        Optional<ItemStack> stylus = heldSelectionStylus(player, golem);
        PendingGlyph pending = stylus.map(held -> held.get(DataComponentRegistry.STYLUS_PENDING_GLYPH.get())).orElse(null);
        if (stylus.isEmpty() || (pending != null && pending.pos().dimension().equals(level.dimension()))) {
            return false;
        }

        if (!GlyphTargeting.isInReach(player.getEyePosition(), pos) || !isLinkVisible(player, level, pos)) {
            return false;
        }

        // The client sends a machine or a board as a targeted container, so it takes the workshop's click here, as useOn does
        if (StylusWorkshopInteraction.interact(level, player, golem, pos, face, remove)) {
            return true;
        }

        return StylusBlockInteraction.targetLink(level, player, golem, pos, face, remove);
    }

    private static final double VISIBILITY_EPSILON = 1.0E-3;

    /**
     * A solid block between the player and the container's box hides it, the same as on the client. The container's own shape lies inside
     * its box, so it does not hide its own link. Air links are visible through empty space.
     */
    private static boolean isLinkVisible(ServerPlayer player, ServerLevel level, BlockPos pos) {
        Vec3 eye = player.getEyePosition();
        AABB box = GlyphTargeting.linkHitBox(pos);
        if (box.contains(eye)) {
            return true;
        }

        Optional<Vec3> entry = box.clip(eye, box.getCenter());
        if (entry.isEmpty()) {
            return false;
        }

        double distance = eye.distanceTo(entry.get());
        if (distance <= VISIBILITY_EPSILON) {
            return true;
        }

        // Stop just short of the box, so a block exactly on the box's surface does not count as hiding it
        Vec3 end = eye.add(entry.get().subtract(eye).scale((distance - VISIBILITY_EPSILON) / distance));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS;
    }

    public static boolean isWithinRange(ServerPlayer player, GolemEntity golem) {
        return golem.distanceToSqr(player) <= maxDistanceSqr(player);
    }

    protected double selectionRange() {
        return Math.sqrt(MAX_DISTANCE_SQR);
    }

    public static double maxDistanceSqr(ItemStack stack) {
        double range = stack.getItem() instanceof StylusItem stylus ? stylus.selectionRange() : Math.sqrt(MAX_DISTANCE_SQR);
        return range * range;
    }

    private static double maxDistanceSqr(ServerPlayer player) {
        double best = MAX_DISTANCE_SQR;
        for (ItemStack held : new ItemStack[]{player.getMainHandItem(), player.getOffhandItem()}) {
            if (held.getItem() instanceof StylusItem) {
                best = Math.max(best, maxDistanceSqr(held));
            }
        }
        return best;
    }

    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity entity) {
        if (!player.isShiftKeyDown() || !(entity instanceof GolemEntity golem) || !player.getUUID().equals(golem.getOwnerUUID())) {
            return false;
        }

        if (!player.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
            pickUp(serverPlayer, golem);
        }

        return true;
    }

    /**
     * Picks the golem up: it becomes a golem item with its workplace and its inventory and equipment, which are kept
     * on the item instead of being dropped. Placing the item again restores them.
     */
    /**
     * Picks the golem up, unless a corner move is pending on a held stylus: the move must be placed or cancelled first, or it would be
     * orphaned. Once the golem is picked up, no held stylus keeps its selection, since the golem it pointed at is gone.
     *
     * @return whether the golem was picked up
     */
    public static boolean pickUp(ServerPlayer player, GolemEntity golem) {
        if (heldPendingStylus(player).isPresent()) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.pick_up_blocked"));
            return false;
        }

        ServerLevel level = (ServerLevel) golem.level();
        // The full workplace is carried along, so links that are inactive in this dimension are not lost by the pickup
        Workplace workplace = golem.resolvedWorkplace(level).orElse(Workplace.EMPTY);
        if (golem.workshop().isPresent()) {
            // A board golem's container links belong to the board, not the golem item
            workplace = workplace.withLinks(List.of());
        }

        // The golem's load becomes leftovers before its pouch goes into the item: see GolemEntity#releaseFromProduction
        golem.releaseFromProduction();
        ItemStack stack = golem.toItemStack();
        stack.set(DataComponentRegistry.GOLEM_WORKPLACE.get(), StylusActions.stampDimension(workplace, level.dimension()));
        if (golem.linkDimension() != null) {
            stack.set(DataComponentRegistry.GOLEM_LINK_DIMENSION.get(), golem.linkDimension());
        }
        golem.workshop().ifPresent(workshop -> stack.set(DataComponentRegistry.GOLEM_WORKSHOP.get(), new SharedMembership(workshop, golem.getUUID())));
        golem.sharedStorage().ifPresent(storage -> stack.set(DataComponentRegistry.GOLEM_SHARED_STORAGE.get(), new SharedMembership(storage, golem.getUUID())));

        level.playSound(null, golem.blockPosition(), golem.getSpec().material().value().sounds().pickUp().value(), SoundSource.NEUTRAL, 1.0F, 1.0F);
        golem.markPickedUp();
        golem.discard();
        for (ItemStack held : new ItemStack[]{player.getMainHandItem(), player.getOffhandItem()}) {
            if (held.getItem() instanceof StylusItem && golem.getUUID().equals(held.get(DataComponentRegistry.STYLUS_SELECTION.get()))) {
                held.remove(DataComponentRegistry.STYLUS_SELECTION.get());
            }
        }
        player.getInventory().placeItemBackInInventory(stack);
        player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.picked_up"));
        return true;
    }

    /**
     * Resolves the golem selected on the stack, if it still exists in the player's level and is near the player.
     */
    public static Optional<GolemEntity> findSelectedGolem(ServerPlayer player, ItemStack stack) {
        UUID selected = stack.get(DataComponentRegistry.STYLUS_SELECTION.get());
        if (selected == null || !(player.level() instanceof ServerLevel level)) {
            return Optional.empty();
        }

        if (!(level.getEntity(selected) instanceof GolemEntity golem) || golem.distanceToSqr(player) > maxDistanceSqr(stack)) {
            return Optional.empty();
        }

        return Optional.of(golem);
    }

    /**
     * @return whether the player holds a stylus that has this golem selected
     */
    public static boolean holdsSelection(ServerPlayer player, GolemEntity golem) {
        return heldStylus(player, stack -> golem.getUUID().equals(stack.get(DataComponentRegistry.STYLUS_SELECTION.get()))).isPresent();
    }

    /**
     * @return the stylus the player holds that has this golem selected, if any. Its pending corner can be changed on the server.
     */
    public static Optional<ItemStack> heldSelectionStylus(ServerPlayer player, GolemEntity golem) {
        return heldStylus(player, stack -> golem.getUUID().equals(stack.get(DataComponentRegistry.STYLUS_SELECTION.get())));
    }

    /**
     * @return the stylus the player holds that has a pending corner, if any
     */
    public static Optional<ItemStack> heldPendingStylus(ServerPlayer player) {
        return heldStylus(player, stack -> stack.has(DataComponentRegistry.STYLUS_PENDING_GLYPH.get()));
    }

    private static Optional<ItemStack> heldStylus(ServerPlayer player, Predicate<ItemStack> predicate) {
        for (ItemStack stack : new ItemStack[]{player.getMainHandItem(), player.getOffhandItem()}) {
            if (stack.getItem() instanceof StylusItem && predicate.test(stack)) {
                return Optional.of(stack);
            }
        }

        return Optional.empty();
    }

    /**
     * Sends the golem workplace to the player. Called whenever the player's stylus selection changes or is modified.
     */
    public static void syncWorkplace(ServerPlayer player, GolemEntity golem) {
        ServerLevel level = (ServerLevel) golem.level();
        Workplace workplace = golem.getWorkplace(level).orElse(Workplace.EMPTY);
        Optional<BlockPos> target = golem.getBrain().getMemory(MemoryModuleTypeRegistry.WORK_TARGET.value());
        Optional<CraftingChecklist> checklist = golem.getJob().filter(job -> job instanceof CraftingJob)
                .map(job -> CraftingChecklist.evaluate(level, golem));
        Networking.sendTo(player, new MessageSyncGolemWorkplace(golem.getId(), workplace, golem.getAnchor(), target,
                golem.sharedStorage(), golem.sharedMembers(level), Optional.ofNullable(golem.getWorkstation()),
                WorkshopBoards.boardWorkshopOf(level, golem).isPresent(), checklist, golem.getMissingItems()));
    }

    /**
     * Periodically refreshes the workplace of the golem selected on a held stylus, so the client overlay stays current.
     */
    public static void onPlayerTick(ServerPlayer player) {
        if (player.tickCount % 10 != 0) {
            return;
        }

        for (ItemStack stack : new ItemStack[]{player.getMainHandItem(), player.getOffhandItem()}) {
            if (stack.getItem() instanceof StylusItem) {
                findSelectedGolem(player, stack).ifPresent(golem -> syncWorkplace(player, golem));
            }
        }
    }

    /**
     * @return the block the golem is anchored to, or its current block if it has no anchor
     */
    static BlockPos anchorOf(GolemEntity golem) {
        return golem.getAnchor().map(GlobalPos::pos).orElse(golem.blockPosition());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> adder, TooltipFlag flag) {
        boolean selected = stack.has(DataComponentRegistry.STYLUS_SELECTION.get());
        adder.accept(Component.translatable("tooltip.principiamagica.copper_stylus.selected", selected
                ? Component.translatable("tooltip.principiamagica.copper_stylus.yes")
                : Component.translatable("tooltip.principiamagica.copper_stylus.none")).withStyle(ChatFormatting.GRAY));

        PendingGlyph pending = stack.get(DataComponentRegistry.STYLUS_PENDING_GLYPH.get());
        if (pending != null) {
            BlockPos pos = pending.pos().pos();
            adder.accept(Component.translatable("tooltip.principiamagica.copper_stylus.pending_corner",
                    pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.GRAY));
        }

        GlobalPos selectedOptic = stack.get(DataComponentRegistry.STYLUS_OPTIC.get());
        if (selectedOptic != null) {
            BlockPos pos = selectedOptic.pos();
            adder.accept(Component.translatable("tooltip.principiamagica.copper_stylus.selected_optic",
                    pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.GRAY));
        }

        adder.accept(Component.translatable("tooltip.principiamagica.copper_stylus.hint_select", KeyCombo.RIGHT_CLICK.component()).withStyle(ChatFormatting.DARK_GRAY));
        adder.accept(Component.translatable("tooltip.principiamagica.copper_stylus.hint_pickup", KeyCombo.CROUCH_LEFT_CLICK.component()).withStyle(ChatFormatting.DARK_GRAY));
        adder.accept(Component.translatable("tooltip.principiamagica.copper_stylus.hint_share", KeyCombo.CROUCH_RIGHT_CLICK.component()).withStyle(ChatFormatting.DARK_GRAY));
    }
}
