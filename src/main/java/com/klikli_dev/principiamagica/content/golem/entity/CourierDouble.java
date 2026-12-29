// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.entity;

import com.geckolib.animation.AnimationController;
import com.geckolib.animation.object.PlayState;
import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.util.GeckoLibUtil;
import com.klikli_dev.principiamagica.content.golem.spec.GolemSpec;
import com.klikli_dev.principiamagica.content.golem.workshop.Couriers;
import com.klikli_dev.principiamagica.registry.EntityDataSerializerRegistry;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.GolemMaterialRegistry;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;

/**
 * The double of a courier golem: the golem's look, shown beside the player while the real golem is hidden for its run, see
 * {@link Couriers}. A double is not a golem: no search for golems finds it, it holds no items,
 * takes no job, and is never saved. It is invulnerable, can not be picked or used, and does nothing but look at the player.
 */
public class CourierDouble extends Mob implements GeoEntity {

    private static final GolemSpec DEFAULT_SPEC = GolemSpec.of(GolemMaterialRegistry.WOOD);

    private static final EntityDataAccessor<GolemSpec> DATA_SPEC = SynchedEntityData.defineId(CourierDouble.class,
            EntityDataSerializerRegistry.GOLEM_SPEC.get());
    private static final EntityDataAccessor<ItemStack> DATA_BACK = SynchedEntityData.defineId(CourierDouble.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<ItemStack> DATA_TOOL = SynchedEntityData.defineId(CourierDouble.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<ItemStack> DATA_CARRIED = SynchedEntityData.defineId(CourierDouble.class, EntityDataSerializers.ITEM_STACK);

    private final AnimatableInstanceCache animatableInstanceCache = GeckoLibUtil.createInstanceCache(this);

    public CourierDouble(EntityType<? extends CourierDouble> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    /**
     * The golem's attributes: the double has the golem's max health, so Jade shows the same health.
     */
    public static AttributeSupplier.Builder createAttributes() {
        return GolemEntity.createAttributes();
    }

    /**
     * An unnamed double is called like the golem entity, not like its own type, which only the courier uses. A named golem's name is copied to the double.
     */
    @Override
    protected Component getTypeName() {
        return EntityTypeRegistry.GOLEM.get().getDescription();
    }

    public static void onEntityAttributeCreation(EntityAttributeCreationEvent event) {
        event.put(EntityTypeRegistry.COURIER_DOUBLE.get(), createAttributes().build());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
        super.defineSynchedData(entityData);
        entityData.define(DATA_SPEC, DEFAULT_SPEC);
        entityData.define(DATA_BACK, ItemStack.EMPTY);
        entityData.define(DATA_TOOL, ItemStack.EMPTY);
        entityData.define(DATA_CARRIED, ItemStack.EMPTY);
    }

    /**
     * @return the look of the golem the double stands for: its material and colours
     */
    public GolemSpec getSpec() {
        return this.entityData.get(DATA_SPEC);
    }

    public void setSpec(GolemSpec spec) {
        this.entityData.set(DATA_SPEC, spec);
    }

    /**
     * @return the item the golem wears on its back, shown as the golem shows it
     */
    public ItemStack getBackItem() {
        return this.entityData.get(DATA_BACK);
    }

    public void setBackItem(ItemStack stack) {
        this.entityData.set(DATA_BACK, stack.copy());
    }

    /**
     * @return the tool the golem holds in its hand, shown in the double's hand. A display copy: the double holds no items
     */
    public ItemStack getTool() {
        return this.entityData.get(DATA_TOOL);
    }

    public void setTool(ItemStack stack) {
        this.entityData.set(DATA_TOOL, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
    }

    /**
     * @return the item the golem hands over, shown between the double's hands while the run lasts. A display copy of one item: the real stack stays in
     * the delivery record, and this copy is never dropped, saved or given
     */
    public ItemStack getCarried() {
        return this.entityData.get(DATA_CARRIED);
    }

    public void setCarried(ItemStack stack) {
        this.entityData.set(DATA_CARRIED, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
    }

    @Override
    protected void registerGoals() {
        // Its only behaviour: it looks at the player it stands for
        this.goalSelector.addGoal(0, new LookAtPlayerGoal(this, Player.class, 8.0F));
    }

    /**
     * A double can not be hurt: mobs do not see it as an enemy, and no attack lands on it.
     */
    @Override
    public boolean isInvulnerable() {
        return true;
    }

    /**
     * A double takes no damage from any source.
     */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith(Entity other) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    /**
     * A double takes no items and gives none: a use of it does nothing.
     */
    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        return InteractionResult.PASS;
    }

    @Override
    protected boolean shouldDropLoot(ServerLevel level) {
        return false;
    }

    /**
     * The double plays the golem's body animations, the carrying ones while it holds an item between its hands, and the golem's right arm swing when it
     * reaches out to hand the items over.
     */
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(
                new AnimationController<CourierDouble>("base", 5,
                        test -> test.setAndContinue(GolemAnimations.bodyAnimation(test.isMoving(), !test.animatable().getCarried().isEmpty()))),
                new AnimationController<CourierDouble>(GolemAnimations.WORK_CONTROLLER, 0, test -> PlayState.STOP)
                        .triggerableAnim(GolemAnimations.REACH, GolemAnimations.ARM_SWING_RIGHT_ANIM)
        );
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animatableInstanceCache;
    }
}
