// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.GolemJob;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * One axiom per job. Right-click an owned golem to give it the job. Right-clicking a golem that has a different job
 * swaps the axioms: the previous job's axiom is returned to the player. Remove a job with an empty hand and shift-right-click.
 */
public class AxiomItem extends Item {
    public static final TagKey<Item> AXIOMS = TagKey.create(Registries.ITEM, PrincipiaMagica.loc("axioms"));

    private final ResourceKey<GolemJob> job;

    public AxiomItem(Properties properties, ResourceKey<GolemJob> job) {
        super(properties);
        this.job = job;
    }

    public ResourceKey<GolemJob> getJob() {
        return this.job;
    }

    /**
     * Creates the axiom item for the given job, or an empty stack if no axiom item is registered for it. The stack carries the imbuement
     * of the axiom, so an axiom taken from a golem is the same axiom it was installed as.
     *
     * @param imbuement the imbuement of the axiom, or null if it has none (potency one, no modifiers)
     */
    public static ItemStack createStack(Holder<GolemJob> job, @Nullable Imbuement imbuement) {
        ResourceKey<GolemJob> key = job.unwrapKey().orElse(null);
        if (key == null) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = BuiltInRegistries.ITEM.stream()
                .filter(item -> item instanceof AxiomItem axiom && axiom.getJob().equals(key))
                .findFirst()
                .map(ItemStack::new)
                .orElse(ItemStack.EMPTY);
        if (!stack.isEmpty() && imbuement != null) {
            stack.set(DataComponentRegistry.IMBUEMENT.get(), imbuement);
        }
        return stack;
    }

    /**
     * @return the job the axiom stack gives, or empty if the stack is not an axiom or its job is not registered
     */
    public static Optional<Holder<GolemJob>> jobOf(ItemStack stack) {
        if (!(stack.getItem() instanceof AxiomItem axiom)) {
            return Optional.empty();
        }

        return PrincipiaMagicaRegistries.GOLEM_JOB.get(axiom.getJob()).map(holder -> holder);
    }

    /**
     * Installs the axiom into an owned golem. A purposeless golem gets the default work area around its position (unless it already has zones)
     * and switches to Work. Right-clicking a golem that has a different job swaps the axioms: the previous job's axiom is returned to the player.
     */
    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof GolemEntity golem)) {
            return InteractionResult.PASS;
        }

        if (!(golem.level() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }

        if (!player.getUUID().equals(golem.getOwnerUUID())) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.golem.not_owner"));
            return InteractionResult.FAIL;
        }

        Holder<GolemJob> holder = PrincipiaMagicaRegistries.GOLEM_JOB.get(this.job).orElse(null);
        if (holder == null) {
            return InteractionResult.FAIL;
        }

        Holder<GolemJob> current = golem.getSpec().job().orElse(null);
        if (this.job.equals(current != null ? current.unwrapKey().orElse(null) : null)) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.golem.job_already_set"));
            return InteractionResult.FAIL;
        }

        ItemStack previousAxiom = current != null ? createStack(current, golem.getSpec().imbuement().orElse(null)) : ItemStack.EMPTY;
        Imbuement imbuement = stack.get(DataComponentRegistry.IMBUEMENT.get());

        stack.consume(1, player);
        golem.installJob(holder, imbuement, player instanceof ServerPlayer serverPlayer ? serverPlayer : null);

        if (!previousAxiom.isEmpty()) {
            player.getInventory().placeItemBackInInventory(previousAxiom);
            player.sendOverlayMessage(Component.translatable("message.principiamagica.golem.job_swapped"));
        }

        level.sendParticles(ParticleTypes.ENCHANT, golem.getX(), golem.getY(0.5), golem.getZ(), 30, 0.4, 0.5, 0.4, 0.2);
        level.playSound(null, golem.blockPosition(), SoundRegistry.GOLEM_AXIOM_INSERT.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
        player.swing(hand);

        return InteractionResult.SUCCESS;
    }
}

