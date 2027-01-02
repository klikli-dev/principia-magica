// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.item;

import com.klikli_dev.principiamagica.content.KeyCombo;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.chain.Settling;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.LibationTank;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.ResourceStack;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.function.Consumer;

/**
 * Small terracotta unguentarium that holds up to {@value #CAPACITY} mB of a single {@link Libation}. The contents are stored as Ka.
 * Empty phials and phials holding the exact same libation stack up to {@value #STACK_SIZE}.
 * <p>
 * Fills, pours and top-ups with our own blocks ({@link LibationContainer}) move the Ka directly, a full move keeps the sub-mB
 * remainder. Other fluid blocks are served through their fluid capability in mB, see {@link ClayPhialResourceHandler}.
 */
public class ClayPhialItem extends Item {

    public static final int CAPACITY = 250;
    public static final int STACK_SIZE = 16;

    public ClayPhialItem(Properties properties) {
        super(properties);
    }

    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.registerItem(Capabilities.Fluid.ITEM,
                (stack, access) -> new ClayPhialResourceHandler(access),
                ItemRegistry.CLAY_PHIAL.get());
    }

    /**
     * @return the libation in the phial, or empty if the phial is empty.
     */
    public static Libation getStored(ItemStack stack) {
        Libation libation = stack.get(DataComponentRegistry.STORED_LIBATION.get());
        return libation == null ? Libation.EMPTY : libation;
    }

    public static boolean isEmpty(ItemStack stack) {
        return getStored(stack).isEmpty();
    }

    public static boolean isFull(ItemStack stack) {
        return getStored(stack).volume() >= CAPACITY;
    }

    /**
     * @return a phial holding the chain at the given volume in mB, clamped to {@link #CAPACITY}.
     */
    public static ItemStack createFilled(Chain chain, int amount) {
        return ofLibation(Libation.ofVolume(chain, Math.min(amount, CAPACITY)));
    }

    /**
     * @return a full phial of a single principle: a chain of one link, at the capacity of the phial. Its Ka is the volume times the weight of
     * the chain, so the libation is valid. Used by the creative tab and by the JEI cheat give.
     */
    public static ItemStack createFilled(Holder<Principle> principle) {
        return createFilled(Chain.of(new Link(principle, 1)), CAPACITY);
    }

    /**
     * Joins one measure of the principle onto the end of the libation of a phial, the way the Sema Table joins a measure, see
     * {@link Settling#combine}: the principle stacks on the same principle, or is appended. The measure is
     * {@link #CAPACITY} mB of the principle, so an appended phial stays at its capacity. The phial is not changed.
     * <p>
     * Used by the JEI cheat give, to join a principle onto the phial on the cursor.
     *
     * @param phial     the phial to join onto. A phial that holds nothing takes the principle as a fresh phial.
     * @param principle the principle to join.
     * @return the phial holding the joined libation. Empty if the join exceeds the limits of {@link VesselLimits#T3}.
     */
    public static Optional<ItemStack> withAppended(ItemStack phial, Holder<Principle> principle) {
        Libation base = getStored(phial).portion(CAPACITY);
        Libation addition = Libation.ofVolume(Chain.of(new Link(principle, 1)), CAPACITY);
        return switch (Settling.combine(base, addition, VesselLimits.T3)) {
            case Outcome.Blocked<Settling.Settled> blocked -> Optional.empty();
            case Outcome.Ok<Settling.Settled> ok -> Optional.of(ofLibation(ok.value().libation()));
        };
    }

    /**
     * @return a phial holding the libation, or an empty phial if the libation is empty.
     */
    private static ItemStack ofLibation(Libation libation) {
        ItemStack stack = new ItemStack(ItemRegistry.CLAY_PHIAL.get());
        if (!libation.isEmpty()) {
            stack.set(DataComponentRegistry.STORED_LIBATION.get(), libation);
        }
        return stack;
    }

    @Override
    public Component getName(ItemStack stack) {
        Libation stored = getStored(stack);
        if (!stored.isEmpty()) {
            return Component.translatable("item.principiamagica.clay_phial.filled", stored.chain().text());
        }
        return super.getName(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        // A container of ours moves Ka directly through its tank. Other blocks take mB through their fluid capability.
        // A container that does not accept hand tools (the libation channel) passes the phial by, with no fallback.
        if (level.getBlockEntity(pos) instanceof LibationContainer container) {
            if (!container.acceptsHandTools()) {
                return InteractionResult.PASS;
            }
            if (level.isClientSide()) {
                return InteractionResult.SUCCESS;
            }
            return this.useOnContainer(level, pos, container, container.libationTank(), player, context.getHand());
        }

        ResourceHandler<FluidResource> blockHandler = level.getCapability(Capabilities.Fluid.BLOCK, pos, context.getClickedFace());
        if (blockHandler == null) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        InteractionHand hand = context.getHand();
        ItemAccess itemAccess = ItemAccess.forPlayerInteraction(player, hand).oneByOne();
        ResourceHandler<FluidResource> phialHandler = itemAccess.getCapability(Capabilities.Fluid.ITEM);
        if (phialHandler == null) {
            return InteractionResult.PASS;
        }

        FluidResource phialResource = phialHandler.getResource(0);
        int phialAmount = phialHandler.getAmountAsInt(0);

        if (phialResource.isEmpty() || phialAmount <= 0) {
            ResourceStack<FluidResource> moved = ResourceHandlerUtil.moveFirst(blockHandler, phialHandler, FluidRegistry::isLibation, CAPACITY, null);
            if (moved == null) {
                return InteractionResult.PASS;
            }
            level.playSound(null, pos, SoundRegistry.PHIAL_FILL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            return InteractionResult.SUCCESS;
        }

        // Normal click pours into the block; crouch-click tops up, unless the phial is full.
        if (!player.isShiftKeyDown() || phialAmount >= CAPACITY) {
            ResourceStack<FluidResource> poured = ResourceHandlerUtil.moveFirst(
                    phialHandler, blockHandler, FluidRegistry::isLibation, CAPACITY, null);
            if (poured != null) {
                level.playSound(null, pos, SoundRegistry.PHIAL_EMPTY.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                return InteractionResult.SUCCESS;
            }
        }

        if (phialAmount < CAPACITY) {
            ResourceStack<FluidResource> toppedUp = ResourceHandlerUtil.moveFirst(
                    blockHandler, phialHandler, phialResource::equals, CAPACITY - phialAmount, null);
            if (toppedUp != null) {
                level.playSound(null, pos, SoundRegistry.PHIAL_FILL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                return InteractionResult.SUCCESS;
            }
        }

        return InteractionResult.PASS;
    }

    /**
     * Uses the phial on one of our containers, moving Ka directly. Normal click pours into the container, crouch-click tops up from
     * it. Pouring into an empty phial is a fill. A vessel holds back what a results tap holds back, see
     * {@link VesselBlockEntity#drainHold()}: a phial that is refused says why in the overlay, and does not fall through.
     */
    private InteractionResult useOnContainer(Level level, BlockPos pos, LibationContainer container, LibationTank tank, Player player, InteractionHand hand) {
        ItemAccess itemAccess = ItemAccess.forPlayerInteraction(player, hand).oneByOne();
        if (!itemAccess.getResource().is(ItemRegistry.CLAY_PHIAL.get())) {
            return InteractionResult.PASS;
        }
        Libation phial = stored(itemAccess.getResource());
        Optional<Outcome.Reason> refused = phial.isEmpty() ? Optional.empty() : container.refusal(phial);
        if (refused.isPresent()) {
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendOverlayMessage(Component.translatable("message.principiamagica.phial.refused", LibationContainer.refusalText(refused.get())));
            }
            return InteractionResult.FAIL;
        }

        if (!phial.isEmpty() && (!player.isShiftKeyDown() || phial.volume() >= CAPACITY)) {
            if (pour(itemAccess, phial, container)) {
                level.playSound(null, pos, SoundRegistry.PHIAL_EMPTY.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                return InteractionResult.SUCCESS;
            }
        }
        if (phial.volume() < CAPACITY) {
            VesselBlockEntity.DrainHold hold = drainHold(container);
            if (hold != null && !tank.libation().isEmpty()) {
                if (player instanceof ServerPlayer serverPlayer) {
                    serverPlayer.sendOverlayMessage(holdText(hold));
                }
                return InteractionResult.FAIL;
            }
            if (fill(itemAccess, phial, tank)) {
                level.playSound(null, pos, SoundRegistry.PHIAL_FILL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.PASS;
    }

    /**
     * @return why a phial may not take the libation of the container now, or null if it may. Only a vessel holds libation back, and the
     * phial takes what a results tap takes.
     */
    private static VesselBlockEntity.@Nullable DrainHold drainHold(LibationContainer container) {
        return container instanceof VesselBlockEntity vessel ? vessel.drainHold() : null;
    }

    /**
     * @return the overlay line that says why the phial is refused.
     */
    private static Component holdText(VesselBlockEntity.DrainHold hold) {
        return Component.translatable(hold == VesselBlockEntity.DrainHold.PASS_IN_PROGRESS
                ? "message.principiamagica.phial.pass_in_progress"
                : "message.principiamagica.phial.awaiting_result");
    }

    /**
     * Pours the whole phial into the container's tank, what the tank takes. Writes the phial first, so the Ka is never duplicated.
     */
    private static boolean pour(ItemAccess itemAccess, Libation phial, LibationContainer container) {
        LibationTank tank = container.libationTank();
        Libation moved = tank.accepting(phial);
        if (moved.isEmpty() || !store(itemAccess, phial.minus(moved))) {
            return false;
        }
        tank.receive(moved);
        return true;
    }

    /**
     * Fills the phial from the tank up to its capacity, the portion the phial takes, see {@link Libation#accepted}.
     */
    private static boolean fill(ItemAccess itemAccess, Libation phial, LibationTank tank) {
        Libation moved = Libation.accepted(phial, tank.libation().portion(CAPACITY - phial.volume()), CAPACITY);
        if (moved.isEmpty() || !store(itemAccess, phial.plus(moved))) {
            return false;
        }
        tank.release(moved);
        return true;
    }

    /**
     * @return the libation stored in the phial item, empty if it holds none.
     */
    public static Libation stored(ItemResource resource) {
        if (!resource.is(ItemRegistry.CLAY_PHIAL.get())) {
            return Libation.EMPTY;
        }
        Libation libation = resource.get(DataComponentRegistry.STORED_LIBATION.get());
        return libation == null ? Libation.EMPTY : libation;
    }

    /**
     * Writes the libation of the phial in the access, by exchanging the held phial for one with the new contents.
     *
     * @return whether the phial was written.
     */
    public static boolean store(ItemAccess itemAccess, Libation libation) {
        ItemResource current = itemAccess.getResource();
        ItemResource next = libation.isEmpty()
                ? current.without(DataComponentRegistry.STORED_LIBATION.get())
                : current.with(DataComponentRegistry.STORED_LIBATION.get(), libation);
        try (Transaction transaction = Transaction.open(null)) {
            if (itemAccess.exchange(next, 1, transaction) == 1) {
                transaction.commit();
                return true;
            }
        }
        return false;
    }


    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> adder, TooltipFlag flag) {
        adder.accept(Component.translatable("tooltip.principiamagica.clay_phial.hint_use", KeyCombo.RIGHT_CLICK.component()).withStyle(ChatFormatting.DARK_GRAY));
        adder.accept(Component.translatable("tooltip.principiamagica.clay_phial.hint_stylus").withStyle(ChatFormatting.DARK_GRAY));
    }
}
