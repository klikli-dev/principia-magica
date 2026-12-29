// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item;

import com.geckolib.animatable.GeoItem;
import com.geckolib.animatable.client.GeoRenderProvider;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.renderer.GeoItemRenderer;
import com.geckolib.util.GeckoLibUtil;
import com.klikli_dev.principiamagica.content.golem.client.GolemItemRenderer;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStorage;
import com.klikli_dev.principiamagica.content.golem.progression.GolemProgression;
import com.klikli_dev.principiamagica.content.golem.spec.GolemMaterial;
import com.klikli_dev.principiamagica.content.golem.spec.GolemSpec;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.GroupKind;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedMembership;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * A golem that is not placed. It is rendered with the golem model, textured by the material of its spec.
 */
public class GolemItem extends Item implements GeoItem {
    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("animation.golem.idle");

    private final AnimatableInstanceCache animatableInstanceCache = GeckoLibUtil.createInstanceCache(this);

    public GolemItem(Properties properties) {
        super(properties);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<GolemItem>("base", 5, test -> test.setAndContinue(IDLE_ANIM)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animatableInstanceCache;
    }

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        consumer.accept(new GeoRenderProvider() {
            private @Nullable GeoItemRenderer<GolemItem> renderer;

            @Override
            public GeoItemRenderer<GolemItem> getGeoItemRenderer() {
                if (this.renderer == null) {
                    this.renderer = new GolemItemRenderer();
                }
                return this.renderer;
            }
        });
    }

    public static ItemStack createStack(GolemSpec spec) {
        ItemStack stack = new ItemStack(ItemRegistry.GOLEM.get());
        stack.set(DataComponentRegistry.GOLEM_SPEC.get(), spec);
        return stack;
    }

    /**
     * Places the golem at the clicked block. A golem picked up with a stylus keeps its workplace at its original world
     * positions when placed in the same dimension, while updating its anchor to the new position and clearing
     * cross-dimension areas and links if placed in another dimension.
     */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }

        ItemStack stack = context.getItemInHand();
        GolemSpec spec = stack.get(DataComponentRegistry.GOLEM_SPEC.get());
        if (spec == null) {
            return InteractionResult.FAIL;
        }

        GolemEntity golem = EntityTypeRegistry.GOLEM.get().create(serverLevel, EntitySpawnReason.SPAWN_ITEM_USE);
        if (golem == null) {
            return InteractionResult.FAIL;
        }

        Player player = context.getPlayer();
        BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
        golem.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player != null ? player.getYRot() : 0.0F, 0.0F);
        golem.setSpec(spec);
        golem.setHealth(golem.getMaxHealth());
        golem.setAnchor(GlobalPos.of(serverLevel.dimension(), pos));

        // The links keep the dimension they were made in, so they stay inactive if the golem is placed in another one
        golem.setLinkDimension(stack.get(DataComponentRegistry.GOLEM_LINK_DIMENSION.get()));
        Workplace stored = stack.get(DataComponentRegistry.GOLEM_WORKPLACE.get());
        if (stored != null) {
            golem.updateWorkplace(current -> StylusActions.forDimension(stored, serverLevel.dimension()));
            golem.upgradeOwnLinks();
        }

        // A golem picked up from a board's workshop rejoins it under its new id if the workshop still exists.
        // If the board was broken meanwhile, it is placed with no chests.
        SharedMembership workshopMembership = stack.get(DataComponentRegistry.GOLEM_WORKSHOP.get());
        if (workshopMembership != null) {
            Workshops workshops = Workshops.of(serverLevel);
            if (workshops.get(workshopMembership.storage()).isPresent()) {
                workshops.replaceMember(workshopMembership.storage(), workshopMembership.member(), golem.getUUID());
                golem.attachWorkshop(workshopMembership.storage());
            } else {
                golem.updateWorkplace(current -> current.withLinks(List.of()));
            }
        } else {
            // A golem picked up before PRINCIPIA-80 carries GOLEM_SHARED_STORAGE. Crafting golems never rejoin SharedStorages:
            // if the legacy storage belongs to a board's workshop they join that workshop; otherwise they keep their own links.
            SharedMembership membership = stack.get(DataComponentRegistry.GOLEM_SHARED_STORAGE.get());
            if (membership != null) {
                if (golem.groupKind().equals(Optional.of(GroupKind.CRAFTING))) {
                    Workshops workshops = Workshops.of(serverLevel);
                    Optional<UUID> boardWorkshop = workshops.byStorage(membership.storage())
                            .filter(found -> found.board().isPresent())
                            .map(found -> found.id());
                    if (SharedStorages.of(serverLevel).contains(membership.storage())) {
                        SharedStorages.of(serverLevel).removeMember(membership.storage(), membership.member());
                    }
                    if (boardWorkshop.isPresent()) {
                        workshops.replaceMember(boardWorkshop.get(), membership.member(), golem.getUUID());
                        golem.attachWorkshop(boardWorkshop.get());
                    }
                } else if (SharedStorages.of(serverLevel).contains(membership.storage())) {
                    // A storage golem picked up while a member is a member again, under its new id. A storage that was deleted meanwhile is not joined, and the
                    // golem keeps its own copy of the links.
                    SharedStorages.of(serverLevel).replaceMember(membership.storage(), membership.member(), golem.getUUID());
                    golem.attachSharedStorage(membership.storage(), golem.resolvedWorkplace(serverLevel).orElse(Workplace.EMPTY).links());
                }
            }
        }

        GolemStorage storage = stack.get(DataComponentRegistry.GOLEM_STORAGE.get());
        if (storage != null) {
            storage.restoreTo(golem);
        }

        if (player != null) {
            golem.setOwner(player);
            stack.consume(1, player);
        } else {
            stack.shrink(1);
        }

        serverLevel.addFreshEntity(golem);
        serverLevel.playSound(null, pos, spec.material().value().sounds().place().value(), SoundSource.NEUTRAL, 1.0F, 1.0F);
        if (player instanceof ServerPlayer serverPlayer) {
            GolemProgression.onGolemPlaced(serverPlayer);
        }

        return InteractionResult.SUCCESS;
    }

    @Override
    public Component getName(ItemStack stack) {
        GolemSpec spec = stack.get(DataComponentRegistry.GOLEM_SPEC.get());
        if (spec == null) {
            return super.getName(stack);
        }

        return Component.translatable("item.principiamagica.golem.named", Component.translatable(spec.material().value().getDescriptionId()));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> adder, TooltipFlag flag) {
        GolemSpec spec = stack.get(DataComponentRegistry.GOLEM_SPEC.get());
        if (spec == null) {
            return;
        }

        appendSpecTooltip(spec, adder);
    }

    public static void appendSpecTooltip(GolemSpec spec, Consumer<Component> adder) {
        GolemMaterial material = spec.material().value();
        adder.accept(Component.translatable("tooltip.principiamagica.golem.material",
                Component.translatable(material.getDescriptionId())).withStyle(ChatFormatting.GRAY));
    }
}
