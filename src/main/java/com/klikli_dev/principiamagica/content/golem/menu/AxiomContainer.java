// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.menu;

import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.AxiomItem;
import com.klikli_dev.principiamagica.content.golem.job.GolemJob;
import com.klikli_dev.principiamagica.content.golem.spec.GolemSpec;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * Exposes the golem's job as a single axiom. The job and its imbuement in the golem's spec are the only state: the axiom stack is derived
 * from them, and changes go through {@link GolemEntity#installJob} and {@link GolemEntity#takeJob} on the server. The client only reads
 * the synced spec.
 * <p>
 * The stack is cached per spec, so vanilla can hold on to it. Every change drops the cache, so a stack that left the slot is never returned again.
 * The axiom is never destroyed by clearing: it can only leave the slot by being taken.
 */
final class AxiomContainer implements Container {
    private final GolemEntity golem;
    private final Player player;
    private @Nullable GolemSpec cachedSpec;
    private ItemStack cachedStack = ItemStack.EMPTY;

    AxiomContainer(GolemEntity golem, Player player) {
        this.golem = golem;
        this.player = player;
    }

    @Override
    public int getContainerSize() {
        return 1;
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public boolean isEmpty() {
        return this.golem.getSpec().job().isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        GolemSpec spec = this.golem.getSpec();
        Optional<Holder<GolemJob>> job = spec.job();
        if (job.isEmpty()) {
            this.invalidate();
            return ItemStack.EMPTY;
        }

        if (!spec.equals(this.cachedSpec) || this.cachedStack.isEmpty()) {
            this.cachedSpec = spec;
            this.cachedStack = AxiomItem.createStack(job.get(), spec.imbuement().orElse(null));
        }

        return this.cachedStack;
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        return this.takeAxiom();
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return this.takeAxiom();
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (this.golem.level().isClientSide()) {
            return;
        }

        this.invalidate();
        if (stack.isEmpty()) {
            ItemStack taken = this.golem.takeJob(this.player);
            if (!taken.isEmpty()) {
                this.golem.level().playSound(null, this.golem.blockPosition(), SoundRegistry.GOLEM_AXIOM_REMOVE.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
            }
            return;
        }

        Imbuement imbuement = stack.get(DataComponentRegistry.IMBUEMENT.get());
        AxiomItem.jobOf(stack).ifPresent(job -> {
            this.golem.installJob(job, imbuement, this.player instanceof ServerPlayer serverPlayer ? serverPlayer : null);
            this.golem.level().playSound(null, this.golem.blockPosition(), SoundRegistry.GOLEM_AXIOM_INSERT.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
        });
    }

    @Override
    public void setChanged() {
    }

    @Override
    public boolean stillValid(Player player) {
        return this.golem.isAlive();
    }

    @Override
    public void clearContent() {
    }

    private ItemStack takeAxiom() {
        if (this.golem.level().isClientSide()) {
            return ItemStack.EMPTY;
        }

        this.invalidate();
        ItemStack taken = this.golem.takeJob(this.player);
        if (!taken.isEmpty()) {
            this.golem.level().playSound(null, this.golem.blockPosition(), SoundRegistry.GOLEM_AXIOM_REMOVE.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
        }
        return taken;
    }

    private void invalidate() {
        this.cachedSpec = null;
        this.cachedStack = ItemStack.EMPTY;
    }
}
