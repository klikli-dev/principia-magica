// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.util.GeckoLibUtil;
import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.golem.ai.GolemAi;
import com.klikli_dev.principiamagica.content.golem.ai.GolemPathNavigation;
import com.klikli_dev.principiamagica.content.golem.item.AxiomItem;
import com.klikli_dev.principiamagica.content.golem.item.GolemItem;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipes;
import com.klikli_dev.principiamagica.content.golem.job.crafting.RunChooser;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.content.golem.job.GolemJob;
import com.klikli_dev.principiamagica.content.golem.job.SupplyWantCache;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPouch;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingJob;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftClaim;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionFlow;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionStall;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopProductions;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionLoad;
import com.klikli_dev.principiamagica.content.golem.menu.GolemMenu;
import com.klikli_dev.principiamagica.content.golem.progression.GolemProgression;
import com.klikli_dev.principiamagica.content.golem.spec.AxiomEffects;
import com.klikli_dev.principiamagica.content.golem.spec.GolemSpec;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.Couriers;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkplaceDefaults;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkplaceSource;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.GroupKind;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.registry.AttributeRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.EntityDataSerializerRegistry;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.GolemMaterialRegistry;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;

public class GolemEntity extends AbstractGolem implements GeoEntity, ContainerUser {
    private static final EntityDataAccessor<GolemSpec> DATA_SPEC = SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializerRegistry.GOLEM_SPEC.get());
    private static final EntityDataAccessor<Integer> DATA_STATUS = SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.INT);
    /**
     * One example item of the ingredient the golem is short of, empty unless the status is {@link GolemStatus#MISSING_INGREDIENT}.
     */
    private static final EntityDataAccessor<ItemStack> DATA_MISSING = SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.ITEM_STACK);
    /**
     * The result of the golem's tablet, empty without a tablet or a recipe. Set when the tablet changes.
     */
    private static final EntityDataAccessor<ItemStack> DATA_RESULT = SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> DATA_MODE = SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<ItemStack> DATA_BACK = SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<GolemTask> DATA_TASK = SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializerRegistry.GOLEM_TASK.get());
    /** Whether the golem is hidden on a courier run: drawn nowhere, no target, no use. Synced, and never saved, see Couriers. */
    private static final EntityDataAccessor<Boolean> DATA_HIDDEN = SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.BOOLEAN);
    private static final GolemSpec DEFAULT_SPEC = GolemSpec.of(GolemMaterialRegistry.WOOD);
    private static final int WORKPLACE_SYNC_TICKS = 10;

    private final AnimatableInstanceCache animatableInstanceCache = GeckoLibUtil.createInstanceCache(this);
    private final GolemSpecModifiers specModifiers = new GolemSpecModifiers();
    private final GolemBlockers blockers = new GolemBlockers();
    private final SupplyWantCache supplyWants = new SupplyWantCache();
    private WorkplaceSource workplaceSource = new WorkplaceSource.Inline(Workplace.EMPTY);
    private @Nullable BlockPos openedContainerPos;
    /**
     * The dimension the golem's own container links were made in. Links are inactive in any other dimension. Null for links saved before this existed.
     */
    private @Nullable ResourceKey<Level> linkDimension;
    /**
     * Set while the golem is picked up with the stylus. A picked up golem is still a member of its shared storage.
     */
    private boolean pickedUp;
    /**
     * The member id a loaded golem was listed under. If the golem's id changed since (e.g. a dimension change), the storage is updated on the next tick.
     */
    private @Nullable UUID listedMember;
    /**
     * The wake scope of the last tick, with its number, see {@link RunChooser#scope}.
     */
    private RunChooser.Scope seenWakeScope;
    /**
     * The Recipe Tablet in the golem's tablet slot, a stack of one, or empty. Server state, saved with the golem, not synced. It is not carried
     * in the hand, the back or the extra stacks, so it never competes with the storage job.
     */
    private ItemStack tablet = ItemStack.EMPTY;
    /**
     * The example item the missing-ingredient status names, kept on the server. Its synced copy is {@link #DATA_MISSING}.
     */
    private ItemStack missingExample = ItemStack.EMPTY;
    /**
     * The crafting pouch: the ingredients, results and remainders of the crafting golem. Server state, saved with the golem.
     */
    private final CraftPouch pouch = new CraftPouch();
    /**
     * The crafting run the golem is in, or null. Server state, saved with the golem.
     */
    private @Nullable CraftRun craftRun;
    /**
     * The part of the pouch that a production takes: the items collected for its silos. Server state, saved with the golem next to the pouch.
     */
    private @Nullable ProductionLoad load;

    public GolemEntity(EntityType<? extends GolemEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.getNavigation().setCanOpenDoors(true);
        this.getNavigation().setRequiredPathLength(48.0F);
        this.setPathfindingMalus(GolemPathNavigation.ON_LEAVES, GolemPathNavigation.ON_LEAVES_MALUS);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new GolemPathNavigation(this, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(AttributeRegistry.GOLEM_WORK_SPEED);
    }

    public static void onEntityAttributeCreation(EntityAttributeCreationEvent event) {
        event.put(EntityTypeRegistry.GOLEM.get(), createAttributes().build());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
        super.defineSynchedData(entityData);
        entityData.define(DATA_SPEC, DEFAULT_SPEC);
        entityData.define(DATA_STATUS, GolemStatus.OK.ordinal());
        entityData.define(DATA_MISSING, ItemStack.EMPTY);
        entityData.define(DATA_RESULT, ItemStack.EMPTY);
        entityData.define(DATA_MODE, GolemMode.WORK.ordinal());
        entityData.define(DATA_BACK, ItemStack.EMPTY);
        entityData.define(DATA_TASK, GolemTask.IDLE);
        entityData.define(DATA_HIDDEN, false);
    }

    /**
     * @return whether the golem is hidden on a courier run, see {@link Couriers}
     */
    public boolean isCourierHidden() {
        return this.entityData.get(DATA_HIDDEN);
    }

    public void setCourierHidden(boolean hidden) {
        this.entityData.set(DATA_HIDDEN, hidden);
    }

    /**
     * A hidden golem is invisible: tooltips such as Jade's skip an invisible entity, and they do not skip one that is only not pickable.
     */
    @Override
    public boolean isInvisible() {
        return this.isCourierHidden() || super.isInvisible();
    }

    /**
     * A hidden golem is invulnerable: no mob sees it as an enemy, and no attack lands on it.
     */
    @Override
    public boolean isInvulnerable() {
        return this.isCourierHidden() || super.isInvulnerable();
    }

    /**
     * A hidden golem takes no damage: the invulnerable flag alone does not stop every source, so the hurt is refused here.
     */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.isCourierHidden()) {
            return false;
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public boolean isPickable() {
        return !this.isCourierHidden() && super.isPickable();
    }

    @Override
    public boolean isPushable() {
        return !this.isCourierHidden() && super.isPushable();
    }

    @Override
    public boolean canBeCollidedWith(Entity other) {
        return !this.isCourierHidden() && super.canBeCollidedWith(other);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        GolemAnimations.registerControllers(controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animatableInstanceCache;
    }

    /**
     * The stow and unstow animations move the tool at 0.25 s, so the client draws the tool on its old slot until then.
     */
    private static final int TOOL_SWITCH_TICKS = 5;

    /**
     * Client only. The tool's place on the screen, which lags the synced state by {@link #TOOL_SWITCH_TICKS} after a stow or unstow.
     */
    private boolean toolDrawnOnBack;
    private int toolSwitchTicks;
    private boolean toolWasInHand;
    private boolean toolWasOnBack;

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.updateToolDisplay();
        } else {
            this.regenerate();
            // A change of a workshop wakes the idle golems. A gather cooldown that an earlier idle pass set would otherwise hold this golem back
            // for up to 40 ticks, so the wake ends it too.
            if (this.load != null && this.tickCount % Productions.TICKS_PER_SECOND == 0 && this.level() instanceof ServerLevel loadLevel) {
                // A load the record does not hold is leftovers: checked once a second, and only while the golem carries one
                Productions.reconcileLoad(loadLevel, this);
            }
            if (this.level() instanceof ServerLevel serverLevel) {
                RunChooser.Scope scope = RunChooser.scope(serverLevel, this);
                if (!scope.equals(this.seenWakeScope)) {
                    this.seenWakeScope = scope;
                    this.getBrain().eraseMemory(MemoryModuleTypeRegistry.CRAFT_GATHER_COOLDOWN.value());
                }
            }
            this.reconcileSharedMember();
            // Where the golem is, while it is loaded: a workshop whose golem is not loaded then knows whether the golem is in an unloaded chunk
            if (this.tickCount % SPOT_SEEN_TICKS == 0 && this.sharedStorage().isPresent() && this.level() instanceof ServerLevel serverLevel) {
                SharedStorages.of(serverLevel).seen(this.sharedStorage().get(), this.getUUID(), this.blockPosition());
            }
            // A run restored from a save or a pickup gets its claim back here: the claim is keyed by the golem's id.
            if (this.craftRun != null && this.tickCount % CLAIM_SYNC_TICKS == 0) {
                this.syncCraftClaim();
            }
        }
    }

    /**
     * How often a running golem re-writes its claim, so a claim restored from a save or a pickup is back in its storage.
     */
    private static final int CLAIM_SYNC_TICKS = 20;
    /** How often a loaded golem records where it is, for its workshop to know whether it may be asleep, see {@link SharedStorages#seen}. */
    private static final int SPOT_SEEN_TICKS = 20;

    /**
     * A golem that was listed as a member under another id, e.g. because it came through a dimension change with a new id, is listed under its
     * current id. Runs once after loading.
     */
    private void reconcileSharedMember() {
        if (this.listedMember == null) {
            return;
        }

        UUID listed = this.listedMember;
        this.listedMember = null;
        if (!listed.equals(this.getUUID()) && this.sharedStorage().isPresent() && this.level() instanceof ServerLevel level) {
            SharedStorages.of(level).replaceMember(this.sharedStorage().get(), listed, this.getUUID());
        }
        this.settleGroupKind();
    }

    /**
     * @return the kind of link group of the golem's job, see {@link GolemJob#groupKind()}
     */
    public Optional<GroupKind> groupKind() {
        return this.getJob().flatMap(GolemJob::groupKind);
    }

    /**
     * Keeps a group to one kind of golem. A group without a kind, as one saved before kinds existed, takes the golem's, or crafting if a workshop
     * uses it, and its links are read as that kind reads them. A golem of the other kind then leaves it for a group of its own kind, with its own
     * copy of the links: so a mixed group is split, and the workshop stays with its crafting golems.
     */
    private void settleGroupKind() {
        Optional<GroupKind> kind = this.groupKind();
        Optional<UUID> storage = this.sharedStorage();
        if (kind.isEmpty() || storage.isEmpty() || !(this.level() instanceof ServerLevel level)) {
            return;
        }

        SharedStorages data = SharedStorages.of(level);
        if (!data.contains(storage.get())) {
            return;
        }
        if (data.kind(storage.get()).isEmpty()) {
            GroupKind adopted = Workshops.of(level).byStorage(storage.get()).isPresent() ? GroupKind.CRAFTING : kind.get();
            data.setKind(storage.get(), adopted);
            data.links(storage.get()).ifPresent(links -> data.setLinks(storage.get(), adopted.upgrade(links)));
        }
        if (data.kind(storage.get()).equals(kind)) {
            return;
        }

        this.leaveSharedStorage();
        UUID split = kind.get().splitOf(storage.get());
        List<ContainerLink> own = this.workplaceSource.own().links();
        if (!data.contains(split)) {
            data.create(split, this.linkDimension != null ? this.linkDimension : level.dimension(), own, this.getUUID());
        }
        data.setKind(split, kind.get());
        this.attachSharedStorage(split, data.links(split).orElse(own));
    }

    /**
     * Heals one health every {@link GolemMaterial#regenInterval()} ticks, if the material regenerates. Healing caps at max health.
     */
    private void regenerate() {
        int interval = this.getSpec().material().value().regenInterval();
        if (interval > 0 && this.isAlive() && this.tickCount > 0 && this.tickCount % interval == 0) {
            this.heal(1.0F);
        }
    }

    /**
     * Client only: starts the stow or unstow animation when the tool moves between hand and back, and switches the drawn slot at the
     * animation's switch point. A tool that appears or disappears in one slot is not moved, so it gets no animation.
     */
    private void updateToolDisplay() {
        boolean inHand = this.isHeldTool(this.getHandItem());
        boolean onBack = !this.getBackItem().isEmpty();

        if (this.toolSwitchTicks > 0 && --this.toolSwitchTicks == 0) {
            this.toolDrawnOnBack = onBack;
        }

        if (onBack && this.toolWasInHand && !inHand) {
            this.toolSwitchTicks = TOOL_SWITCH_TICKS;
            this.triggerAnim(GolemAnimations.WORK_CONTROLLER, GolemAnimations.STOW);
            this.level().playLocalSound(this.getX(), this.getY(), this.getZ(), SoundRegistry.GOLEM_TOOL_STOW.get(), SoundSource.NEUTRAL, 1.0F, 1.0F, false);
        } else if (inHand && this.toolWasOnBack && !onBack) {
            this.toolSwitchTicks = TOOL_SWITCH_TICKS;
            this.triggerAnim(GolemAnimations.WORK_CONTROLLER, GolemAnimations.UNSTOW);
            this.level().playLocalSound(this.getX(), this.getY(), this.getZ(), SoundRegistry.GOLEM_TOOL_UNSTOW.get(), SoundSource.NEUTRAL, 1.0F, 1.0F, false);
        } else if (this.toolSwitchTicks == 0) {
            this.toolDrawnOnBack = onBack;
        }

        this.toolWasInHand = inHand;
        this.toolWasOnBack = onBack;
    }

    /**
     * Client only, for rendering. On the server the synced state is the state.
     *
     * @return true if the tool is drawn on the back, false if it is drawn in the hand
     */
    public boolean isToolDrawnOnBack() {
        return this.toolDrawnOnBack;
    }

    /**
     * Plays the work swing matching the held tool.
     */
    public void swingWorkArm() {
        this.triggerAnim(GolemAnimations.WORK_CONTROLLER, GolemAnimations.workAnimation(this.getMainHandItem()));
    }

    public GolemSpec getSpec() {
        return this.entityData.get(DATA_SPEC);
    }

    public Optional<GolemJob> getJob() {
        return this.getSpec().job().map(Holder::value);
    }

    public void setSpec(GolemSpec spec) {
        // The own copy of a shared storage is refreshed while the old job still decides whether the links are shared
        this.refreshSharedCopy();
        boolean jobChanged = !this.getSpec().job().equals(spec.job());
        this.entityData.set(DATA_SPEC, spec);
        this.applySpec();
        this.fitExtraCarry(true);

        if (jobChanged) {
            this.supplyWants.clear();
            // A craft run belongs to the crafting job: a golem that changes its job drops the run, its pouch stays with it
            this.endCraftRun();
        }

        if (jobChanged && this.level() instanceof ServerLevel serverLevel) {
            this.refreshBrain(serverLevel);
        }
    }

    /**
     * @return the golem's answers to whether its job wants a supply item, see {@link SupplyWantCache}
     */
    public SupplyWantCache supplyWants() {
        return this.supplyWants;
    }

    private void applySpec() {
        this.specModifiers.apply(this, this.getSpec());
        this.setHealth(Math.min(this.getHealth(), this.getMaxHealth()));
    }

    public @Nullable UUID getOwnerUUID() {
        return this.getBrain().getMemory(MemoryModuleTypeRegistry.OWNER.value()).orElse(null);
    }

    public void setOwnerUUID(@Nullable UUID owner) {
        this.getBrain().setMemory(MemoryModuleTypeRegistry.OWNER.value(), owner);
    }

    public void setOwner(Player player) {
        this.setOwnerUUID(player.getUUID());
    }

    public Optional<Player> getOwner(ServerLevel level) {
        UUID owner = this.getOwnerUUID();
        return owner == null ? Optional.empty() : Optional.ofNullable(level.getPlayerByUUID(owner));
    }

    public Optional<GlobalPos> getAnchor() {
        return this.getBrain().getMemory(MemoryModuleTypeRegistry.ANCHOR.value());
    }

    public void setAnchor(@Nullable GlobalPos anchor) {
        this.getBrain().setMemory(MemoryModuleTypeRegistry.ANCHOR.value(), anchor);
    }

    /**
     * @return the workplace the golem works with. A member of a shared storage reads the storage's links, but only if its job shares storage.
     * Other jobs keep their own links. Outside the dimension the links were made in, the container links are empty, see {@link #linksActive()}.
     */
    public Optional<Workplace> getWorkplace(ServerLevel level) {
        return this.resolvedWorkplace(level).map(workplace -> this.linksActive() ? workplace : workplace.withLinks(List.of()));
    }

    /**
     * @return the workplace with all its container links, active or not. Used to carry the golem's links along, e.g. when it is picked up.
     */
    public Optional<Workplace> resolvedWorkplace(ServerLevel level) {
        if (this.workplaceSource instanceof WorkplaceSource.Shared shared && !this.usesSharedLinks()) {
            return Optional.of(shared.workplace());
        }
        return this.workplaceSource.resolve(level);
    }

    /**
     * @return whether the golem's container links are active where it is. Links belong to the dimension they were made in: in another dimension
     * the shared coordinates would name unrelated blocks, so the links stay stored but are not used until the golem is back.
     */
    public boolean linksActive() {
        return this.linkDimension == null || this.linkDimension.equals(this.level().dimension());
    }

    /**
     * @return the dimension the golem's container links were made in, or null if unknown
     */
    public @Nullable ResourceKey<Level> linkDimension() {
        return this.linkDimension;
    }

    public void setLinkDimension(@Nullable ResourceKey<Level> dimension) {
        this.linkDimension = dimension;
    }

    /**
     * Applies an edit. For a member whose job shares storage, the container links are written to the shared storage, so every member sees
     * them, and the golem's own copy keeps them too. Everything else is written to the golem's own copy.
     */
    public void updateWorkplace(UnaryOperator<Workplace> operator) {
        // Edits see all links, active or not. While the links are inactive, an edit cannot change them, so a workplace built from the empty
        // links of getWorkplace keeps the stored ones.
        boolean active = this.linksActive();
        if (this.workplaceSource instanceof WorkplaceSource.Shared shared && this.usesSharedLinks() && this.level() instanceof ServerLevel level) {
            Workplace current = shared.resolve(level).orElse(shared.workplace());
            Workplace updated = operator.apply(current);
            if (active) {
                SharedStorages.of(level).setLinks(shared.storage(), updated.links());
            } else {
                updated = updated.withLinks(current.links());
            }
            this.workplaceSource = new WorkplaceSource.Shared(shared.storage(), updated);
            return;
        }

        this.workplaceSource = this.workplaceSource.update(current -> {
            Workplace updated = operator.apply(current);
            return active ? updated : updated.withLinks(current.links());
        });

        // Links made here belong to this dimension. Without links the dimension is free to take, so the golem adopts the current one.
        if (this.linkDimension == null || this.workplaceSource.own().links().isEmpty()) {
            this.linkDimension = this.level().dimension();
        }
    }

    /**
     * Reads the golem's own copy of the links as its job reads them, for a golem saved or picked up with older roles, see {@link GroupKind#upgrade}.
     */
    public void upgradeOwnLinks() {
        this.groupKind().ifPresent(kind -> this.workplaceSource = this.workplaceSource.update(
                current -> current.withLinks(kind.upgrade(current.links()))));
    }

    /**
     * @return whether the golem's job reads and writes the container links of its shared storage, see {@link GolemJob#groupKind()}
     */
    public boolean usesSharedLinks() {
        return this.groupKind().isPresent();
    }

    /**
     * @return the id of the shared storage this golem is a member of, if any
     */
    public Optional<UUID> sharedStorage() {
        return this.workplaceSource instanceof WorkplaceSource.Shared shared ? Optional.of(shared.storage()) : Optional.empty();
    }

    /**
     * Makes this golem a member of the shared storage. Its own copy of the links becomes the given links, and its links take the storage's
     * dimension. Does nothing to the member list if the storage is unknown, so the golem falls back to its copy.
     */
    public void attachSharedStorage(UUID storage, List<ContainerLink> lastKnownLinks) {
        this.workplaceSource = new WorkplaceSource.Shared(storage, this.workplaceSource.own().withLinks(lastKnownLinks));
        if (this.level() instanceof ServerLevel level) {
            SharedStorages data = SharedStorages.of(level);
            data.dimension(storage).ifPresent(dimension -> this.linkDimension = dimension);
            data.addMember(storage, this.getUUID());
            this.settleGroupKind();
        }
    }

    /**
     * Disconnects this golem from its shared storage and removes it from the member list. It keeps its own copy of the links, as the storage last
     * had them, and its other state, so it keeps working with the same container links on its own. A storage whose last member leaves is deleted.
     */
    public void leaveSharedStorage() {
        if (this.workplaceSource instanceof WorkplaceSource.Shared shared) {
            this.refreshSharedCopy();
            if (this.level() instanceof ServerLevel level) {
                SharedStorages.of(level).removeMember(shared.storage(), this.getUUID());
            }
            this.workplaceSource = new WorkplaceSource.Inline(this.workplaceSource.own());
        }
    }

    /**
     * @return the ids of all members of this golem's shared storage, including this golem. Empty if it is not a member.
     */
    public List<UUID> sharedMembers(ServerLevel level) {
        return this.sharedStorage().map(storage -> SharedStorages.of(level).members(storage)).orElse(List.of());
    }

    /**
     * @return true while the golem is loaded under an id that its shared storage still lists under another one: the storage is updated on the next
     * tick, and until then the golem's membership is not settled
     */
    public boolean membershipSettling() {
        return this.listedMember != null;
    }

    /**
     * @return the revision of this golem's shared storage, which changes on every edit of its links or members. 0 if it is not a member.
     */
    public long sharedRevision(ServerLevel level) {
        return this.sharedStorage().map(storage -> SharedStorages.of(level).revision(storage)).orElse(0L);
    }

    /**
     * Marks the golem as picked up with the stylus. Discarding it then does not count as a permanent removal, so it stays a member.
     */
    public void markPickedUp() {
        this.pickedUp = true;
    }

    /**
     * Death and permanent removal end the membership. Unloading, a dimension change and a stylus pickup do not: the golem stays a member.
     */
    @Override
    public void die(DamageSource source) {
        this.releaseFromProduction();
        this.leaveSharedStorage();
        super.die(source);
    }

    /**
     * Leaves the production the golem works for: its claim is dropped and its load becomes leftovers, see {@link Productions#releaseGolem}. A stylus
     * pickup calls it before the golem's pouch goes into its item.
     */
    public void releaseFromProduction() {
        if (this.level() instanceof ServerLevel level) {
            Productions.releaseGolem(level, this);
            ProductionFlow.loseWork(level, this);
        }
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        boolean permanent = reason == Entity.RemovalReason.KILLED || (reason == Entity.RemovalReason.DISCARDED && !this.pickedUp);
        // The golem's place in the order rotation goes with it: a golem that comes back starts from the first candidate
        RunChooser.forget(this.getUUID());
        MachineBatches.release(this.getUUID());
        // A claim is in memory only, and the golem's load stays with it: an unloaded golem gives up what it was about to take
        Productions.dropClaim(this.getUUID());
        if (permanent) {
            this.leaveSharedStorage();
            // A killed golem loses its work, as a dead one does, see releaseFromProduction
            if (this.level() instanceof ServerLevel level) {
                ProductionFlow.loseWork(level, this);
            }
        } else if (this.level() instanceof ServerLevel) {
            ProductionStall.unloading(this);
        }
        if (!permanent && this.pickedUp && this.level() instanceof ServerLevel level) {
            // A picked up golem keeps its membership, and its run goes with it into the golem item. Its claim is keyed by this id, so it is released here.
            this.sharedStorage().ifPresent(storage -> SharedStorages.of(level).clearClaim(storage, this.getUUID()));
        }
        super.remove(reason);
    }

    private long lastWorked = -1;

    /**
     * The golem finished or gave up something just now, see {@link #lastWorked}.
     */
    public void worked() {
        this.lastWorked = this.level().getGameTime();
    }

    /**
     * @return the game time at which the golem last finished or gave up something, or minus one
     */
    public long lastWorked() {
        return this.lastWorked;
    }

    /**
     * @return a copy of the Recipe Tablet in the tablet slot, or empty if the golem holds none
     */
    public ItemStack getTablet() {
        return this.tablet.copy();
    }

    /**
     * Sets the tablet slot to one tablet of the stack, or empties it. A stack of several tablets keeps the rest with the caller.
     */
    public void setTablet(ItemStack stack) {
        this.tablet = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
        WorkshopProductions.tabletsChanged();
        this.refreshTabletResult();
    }

    /**
     * Takes the tablet out of the golem's slot, as the golem menu does. The run ends and the pouch stays with the golem, the same as a swap by
     * right-click. The caller gives the returned stack to the player.
     *
     * @return the tablet taken, empty if the golem held none
     */
    public ItemStack takeTablet() {
        ItemStack taken = this.tablet.copy();
        if (taken.isEmpty()) {
            return ItemStack.EMPTY;
        }

        this.endCraftRun();
        this.setTablet(ItemStack.EMPTY);
        return taken;
    }

    /**
     * Puts a tablet into the golem's slot, as the golem menu does, and ends a run of the tablet it replaces. The replaced tablet is not returned
     * here: the menu's slot hands it to the cursor, so it is never kept twice.
     */
    public void putTablet(ItemStack stack) {
        this.endCraftRun();
        this.setTablet(stack);
    }

    /**
     * @return the crafting pouch. The pouch is the golem's own state: changes to it are seen by the golem at once.
     */
    public CraftPouch getPouch() {
        return this.pouch;
    }

    /**
     * @return the crafting run the golem is in, or null
     */
    public @Nullable CraftRun getCraftRun() {
        return this.craftRun;
    }

    /**
     * @return the production load the golem carries, or null: the items of the pouch that a production takes, see {@link ProductionLoad}
     */
    public @Nullable ProductionLoad getLoad() {
        return this.load;
    }

    /**
     * Sets the production load, or clears it with null. The record of the production is changed by the caller, in the same step, see
     * {@link Productions#setCarry}.
     */
    public void setLoad(@Nullable ProductionLoad load) {
        this.load = load;
    }

    /**
     * Sets the crafting run, or ends it with null. The golem's claim in its shared storage follows the run, see {@link #syncCraftClaim}.
     */
    public void setCraftRun(@Nullable CraftRun run) {
        boolean ended = this.craftRun != null && run == null;
        this.craftRun = run;
        this.syncCraftClaim();
        if (ended && this.level() instanceof ServerLevel level) {
            // A run that ends frees its claim and its results: the idle golems of the workshop look again
            RunChooser.wakeScope(level, this);
        }
    }

    /**
     * Ends the crafting run, if any. The items of the run stay in the pouch, which the golem returns to storage.
     */
    public void endCraftRun() {
        this.setCraftRun(null);
    }

    /**
     * Writes the golem's claim into its shared storage: the run's claim while a run is open, nothing once it ends. A golem that is not a member of a
     * shared storage keeps its claim in its run only, so this does nothing for it.
     */
    public void syncCraftClaim() {
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }

        this.sharedStorage().ifPresent(storage -> {
            SharedStorages data = SharedStorages.of(level);
            if (this.craftRun == null) {
                data.clearClaim(storage, this.getUUID());
            } else {
                data.setClaim(storage, this.getUUID(), this.cappedClaim(level, this.craftRun.claim(this.pouch)));
            }
        });
    }

    /**
     * An order's claim never asks for more than the order still owes beside the other golems' claims. A craft makes whole batches, so the last one
     * may make more than is owed: the surplus stays in the pouch, and goes back to storage with the leftovers, see
     * CraftPlanning#deliveryLimit. Claims of other purposes are not capped.
     */
    private CraftClaim cappedClaim(ServerLevel level, CraftClaim claim) {
        if (!(this.craftRun.purpose() instanceof CraftPurpose.Order order)) {
            return claim;
        }

        return WorkshopBoards.boardWorkshopOf(level, this)
                .flatMap(workshop -> workshop.order(order.order()).map(found -> {
                    int owed = Math.max(0, found.remaining() - OrderAccounting.claimedByOthers(level, workshop, found.id(), this.getUUID()));
                    return new CraftClaim(claim.purpose(), claim.result(), Math.min(claim.remaining(), owed));
                }))
                .orElse(claim);
    }

    /**
     * Copies the storage's links into the golem's own copy while it is a member that shares storage. The copy is what the golem falls back to
     * when the storage is unknown, so it is refreshed before the golem saves, changes job or leaves. The links of a group of another kind are never
     * copied.
     */
    public void refreshSharedCopy() {
        if (this.workplaceSource instanceof WorkplaceSource.Shared shared && this.usesSharedLinks() && this.level() instanceof ServerLevel level
                && SharedStorages.of(level).kind(shared.storage()).map(kind -> this.groupKind().equals(Optional.of(kind))).orElse(true)) {
            this.workplaceSource = new WorkplaceSource.Shared(shared.storage(), shared.resolve(level).orElse(shared.workplace()));
        }
    }

    public GolemStatus getStatus() {
        return GolemStatus.values()[this.entityData.get(DATA_STATUS)];
    }

    public void setStatus(GolemStatus status) {
        this.entityData.set(DATA_STATUS, status.ordinal());
        if (status != GolemStatus.MISSING_INGREDIENT) {
            this.missingExample = ItemStack.EMPTY;
        }
        this.syncMissing();
    }

    /**
     * @return one example item of the ingredient the golem is short of, or empty if it is not short of one. Synced to the client.
     */
    public ItemStack getMissing() {
        return this.entityData.get(DATA_MISSING).copy();
    }

    /**
     * @return the result of the golem's tablet, or empty without a tablet or recipe. Synced to the client.
     */
    public ItemStack getTabletResult() {
        return this.entityData.get(DATA_RESULT).copy();
    }

    /**
     * Reports the golem short of an ingredient, with one example item of it, the item its tablet's cell holds. The status shows it until the
     * status changes, see {@link #setStatus}.
     */
    public void reportMissing(ItemStack example) {
        this.missingExample = example.isEmpty() ? ItemStack.EMPTY : example.copyWithCount(1);
        this.syncMissing();
        this.reportBlocker(GolemStatus.MISSING_INGREDIENT);
    }

    /**
     * Syncs the example only when it differs from the synced one, so the client gets it once per change.
     */
    private void syncMissing() {
        if (!ItemStack.isSameItemSameComponents(this.entityData.get(DATA_MISSING), this.missingExample)) {
            this.entityData.set(DATA_MISSING, this.missingExample.copy());
        }
    }

    /**
     * Syncs the tablet's result, resolved from the tablet's recipe on the server. Only a change is sent. Called when the tablet is set, and by the
     * crafting job's scan, so a datapack reload that renames the result shows up without re-setting the tablet.
     */
    public void refreshTabletResult() {
        ItemStack result = ItemStack.EMPTY;
        if (this.level() instanceof ServerLevel level && !this.tablet.isEmpty()) {
            result = TabletRecipes.resolve(level, RecipeTabletItem.recipeOf(this.tablet)).result();
        }
        // The open run's result is what the golem makes now, whichever tablet it crafts from
        if (this.craftRun != null) {
            result = this.craftRun.result();
        }

        if (!ItemStack.isSameItemSameComponents(this.entityData.get(DATA_RESULT), result)) {
            this.entityData.set(DATA_RESULT, result.copy());
        }
    }

    /**
     * @return what the golem is doing right now. Synced to the client, so the GUI can show it live.
     */
    public GolemTask getTask() {
        return this.entityData.get(DATA_TASK);
    }

    public void setTask(GolemTask task) {
        this.entityData.set(DATA_TASK, task);
    }

    /**
     * Records that a behaviour or sensor found the golem blocked by the given status.
     */
    public void reportBlocker(GolemStatus status) {
        this.blockers.report(status, this.level().getGameTime());
    }

    /**
     * @return the highest priority blocker that was reported recently, or OK if there is none
     */
    public GolemStatus activeBlocker() {
        return this.blockers.active(this.level().getGameTime());
    }

    public void setOpenedContainerPos(@Nullable BlockPos pos) {
        this.openedContainerPos = pos;
    }

    @Override
    public boolean hasContainerOpen(ContainerOpenersCounter container, BlockPos pos) {
        return pos.equals(this.openedContainerPos);
    }

    @Override
    public double getContainerInteractionRange() {
        return 3.0;
    }

    /**
     * @return the mode of the golem. A purposeless golem (without an axiom) can never work, so it reports Stay instead of Work.
     */
    public GolemMode getMode() {
        GolemMode mode = GolemMode.values()[this.entityData.get(DATA_MODE)];
        return mode == GolemMode.WORK && this.getSpec().job().isEmpty() ? GolemMode.STAY : mode;
    }

    /**
     * Sets the mode. Work is ignored while the golem has no axiom, as it has nothing to work on.
     */
    public void setMode(GolemMode mode) {
        if (mode == GolemMode.WORK && this.getSpec().job().isEmpty()) {
            return;
        }

        this.entityData.set(DATA_MODE, mode.ordinal());

        if (this.level() instanceof ServerLevel) {
            GolemAi.updateActivity(this);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public Brain<GolemEntity> getBrain() {
        return (Brain<GolemEntity>) super.getBrain();
    }

    @Override
    protected Brain<GolemEntity> makeBrain(Brain.Packed packed) {
        return GolemAi.createBrain(this, packed);
    }

    public void refreshBrain(ServerLevel level) {
        Brain<GolemEntity> oldBrain = this.getBrain();
        oldBrain.stopAll(level, this);
        this.brain = this.makeBrain(oldBrain.pack());
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        // A golem on a courier run takes no job: its brain waits until the run ends, see Couriers
        if (!Couriers.busy(this)) {
            this.getBrain().tick(level, this);
        }
        // An idle golem looks for a waiting record on a steady beat too: its job's own wait may be long, see Couriers.idleLook
        Couriers.idleLook(level, this);
        GolemAi.updateActivity(this);
        super.customServerAiStep(level);

        // The golem GUI shows the workplace live, so players with it open get the workplace every few ticks.
        if (this.tickCount % WORKPLACE_SYNC_TICKS == 0) {
            for (ServerPlayer player : level.players()) {
                if (player.containerMenu instanceof GolemMenu menu && menu.getGolemId() == this.getId()) {
                    StylusItem.syncWorkplace(player, this);
                }
            }
        }
    }

    /**
     * The golem has two item slots. The hand is the main hand equipment: the tool while working, or the carried item.
     * The back is synced to the client and holds the tool while the golem carries something.
     *
     * @return the hand item, the tool or the carried item
     */
    public ItemStack getHandItem() {
        return this.getMainHandItem();
    }

    public void setHandItem(ItemStack stack) {
        this.setItemSlot(EquipmentSlot.MAINHAND, stack);
    }

    /**
     * @return the back item, the tool while the golem carries something
     */
    public ItemStack getBackItem() {
        return this.entityData.get(DATA_BACK);
    }

    /**
     * The extra carried stacks a Sap-widened job gives the golem beyond its hand and back, see {@link AxiomEffects#extraCarrySlots}.
     * Server state: it is saved with the golem and kept on the golem item, not synced to the client.
     */
    private final List<ItemStack> extraCarry = new ArrayList<>();

    /**
     * @return the number of carry slots: slot 0 is the hand, slot 1 the back, the rest are the extra stacks, see {@link #getCarriedSlot}
     */
    public int carrySlotCount() {
        return 2 + this.extraCarry.size();
    }

    /**
     * @return the stack in a carry slot: 0 the hand, 1 the back, 2 and up the extra stacks. Empty stacks are empty, never null.
     */
    public ItemStack getCarriedSlot(int slot) {
        return switch (slot) {
            case 0 -> this.getHandItem();
            case 1 -> this.getBackItem();
            default -> this.extraCarry.get(slot - 2);
        };
    }

    /**
     * Sets a carry slot, see {@link #getCarriedSlot}. The stack is copied.
     */
    public void setCarriedSlot(int slot, ItemStack stack) {
        switch (slot) {
            case 0 -> this.setHandItem(stack.copy());
            case 1 -> this.setBackItem(stack.copy());
            default -> this.extraCarry.set(slot - 2, stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
        }
    }

    /**
     * @return the extra carry stacks, see {@link #extraCarry}. The list is a snapshot, use {@link #setCarriedSlot} to change a stack.
     */
    public List<ItemStack> getExtraCarry() {
        return List.copyOf(this.extraCarry);
    }

    /**
     * Replaces the extra carry stacks, fitted to the capacity of the job: stacks beyond it are spilled at the golem.
     */
    public void setExtraCarry(List<ItemStack> stacks) {
        this.extraCarry.clear();
        stacks.forEach(stack -> this.extraCarry.add(stack.copy()));
        this.fitExtraCarry(true);
    }

    /**
     * Fits the extra carry to the capacity of the spec: missing stacks are added empty, surplus stacks are removed, from the end. A removed
     * stack is dropped at the golem if spill is true and the golem is in a server level, otherwise it is lost, which only happens without a level.
     */
    private void fitExtraCarry(boolean spill) {
        int capacity = AxiomEffects.extraCarrySlots(this.getSpec());
        while (this.extraCarry.size() > capacity) {
            ItemStack surplus = this.extraCarry.removeLast();
            if (spill && !surplus.isEmpty() && this.level() instanceof ServerLevel level) {
                this.spawnAtLocation(level, surplus);
            }
        }

        while (this.extraCarry.size() < capacity) {
            this.extraCarry.add(ItemStack.EMPTY);
        }
    }

    public void setBackItem(ItemStack stack) {
        this.entityData.set(DATA_BACK, stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
    }

    /**
     * @return true if the stack is a tool the golem's job accepts. Without a job, nothing is a tool.
     */
    public boolean isTool(ItemStack stack) {
        return !stack.isEmpty() && this.getJob().map(job -> job.isTool(stack)).orElse(false);
    }

    /**
     * A held tool is any tool, the job's tool or not. The golem's job decides which tool it works with ({@link #isTool}), the hand and
     * the back hold any tool.
     *
     * @return true if the stack is a tool the golem can hold in its hand or on its back
     */
    public boolean isHeldTool(ItemStack stack) {
        return !stack.isEmpty() && (this.isTool(stack) || stack.has(DataComponents.TOOL));
    }

    /**
     * @return true if the hand holds an item that is not a tool, i.e. the golem carries something between its hands. A tool in the hand is
     * held like a tool, its arms do not carry anything.
     */
    public boolean isCarrying() {
        ItemStack hand = this.getHandItem();
        return !hand.isEmpty() && !this.isHeldTool(hand);
    }

    /**
     * @return the number of items of the given type in the hand, 0 if the hand holds the tool or another item
     */
    public int countCarried(Item item) {
        ItemStack hand = this.getHandItem();
        return hand.is(item) && !this.isTool(hand) ? hand.getCount() : 0;
    }

    /**
     * @return how many items matching the template fit into the golem's slots. Tools never fit, they go in via {@link #equipTool}.
     */
    public int carryFitAmount(ItemStack template) {
        if (template.isEmpty() || this.isTool(template)) {
            return 0;
        }

        ItemStack hand = this.getHandItem();
        if (hand.isEmpty()) {
            return template.getMaxStackSize();
        }

        if (this.isTool(hand)) {
            return this.getBackItem().isEmpty() ? template.getMaxStackSize() : 0;
        }

        return ItemStack.isSameItemSameComponents(hand, template) ? hand.getMaxStackSize() - hand.getCount() : 0;
    }

    /**
     * Puts as much of the stack into the hand as fits. A tool in the hand moves to the back first, so the golem carries
     * the item in hand and keeps the tool on its back. Shrinks the given stack in place and returns it.
     */
    public ItemStack insertCarried(ItemStack stack) {
        if (stack.isEmpty() || this.carryFitAmount(stack) == 0) {
            return stack;
        }

        if (this.isTool(this.getHandItem())) {
            this.setBackItem(this.getHandItem());
            this.setHandItem(ItemStack.EMPTY);
        }

        ItemStack hand = this.getHandItem();
        if (hand.isEmpty()) {
            int amount = Math.min(stack.getCount(), stack.getMaxStackSize());
            this.setHandItem(stack.copyWithCount(amount));
            stack.shrink(amount);
        } else {
            int amount = Math.min(stack.getCount(), hand.getMaxStackSize() - hand.getCount());
            hand.grow(amount);
            stack.shrink(amount);
            this.setHandItem(hand);
        }

        return stack;
    }

    /**
     * Removes items of the given type from the hand, e.g. a seed that was planted.
     */
    public void consumeCarried(Item item, int count) {
        ItemStack hand = this.getHandItem();
        if (!hand.is(item) || this.isTool(hand)) {
            return;
        }

        hand.shrink(count);
        this.setHandItem(hand.isEmpty() ? ItemStack.EMPTY : hand);
    }

    /**
     * Moves the tool from the back into the hand, if the hand is free. Used once the golem has nothing else to hold.
     *
     * @return true if the tool was moved
     */
    public boolean swapToolIntoHand() {
        ItemStack back = this.getBackItem();
        if (!this.getHandItem().isEmpty() || !this.isTool(back)) {
            return false;
        }

        this.setHandItem(back);
        this.setBackItem(ItemStack.EMPTY);
        return true;
    }

    /**
     * Puts a tool into the golem's slots, following the slot rules: the back slot's tool is replaced first, then the hand's tool, then the
     * free hand, then the free back.
     *
     * @return the item displaced from the slot, which goes back to the player. The tool itself if no slot can take it.
     */
    public ItemStack equipTool(ItemStack tool) {
        ItemStack back = this.getBackItem();
        if (this.isTool(back)) {
            this.setBackItem(tool);
            return back;
        }

        ItemStack hand = this.getHandItem();
        if (this.isTool(hand)) {
            this.setHandItem(tool);
            return hand;
        }

        if (hand.isEmpty()) {
            this.setHandItem(tool);
            return ItemStack.EMPTY;
        }

        if (back.isEmpty()) {
            this.setBackItem(tool);
            return ItemStack.EMPTY;
        }

        return tool;
    }

    public ItemStack toItemStack() {
        ItemStack stack = GolemItem.createStack(this.getSpec());
        GolemStorage storage = GolemStorage.capture(this);
        if (storage.hasContents()) {
            stack.set(DataComponentRegistry.GOLEM_STORAGE.get(), storage);
        }
        return stack;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundRegistry.GOLEM_HURT.get();
    }

    @Override
    protected MovementEmission getMovementEmission() {
        return MovementEmission.EVENTS;
    }

    /**
     * On death the golem drops everything it carries: its inventory, its equipment and its axiom item. The vanilla loot
     * table is replaced, so nothing else is dropped. Discarding the golem (e.g. stylus pickup) does not get here.
     */
    @Override
    protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
        this.dropCarriedItems(level);
        this.dropExperience(level, source.getEntity());

        Vec3 center = this.position().add(0.0, this.getBbHeight() / 2.0, 0.0);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CLAY.defaultBlockState()),
                center.x, center.y, center.z, 40, this.getBbWidth() / 2.0, this.getBbHeight() / 2.0, this.getBbWidth() / 2.0, 0.0);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundRegistry.GOLEM_DEATH.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);

        Component golemName = GolemItem.createStack(this.getSpec()).getHoverName();
        this.getOwner(level).ifPresent(owner -> owner.sendSystemMessage(Component.translatable("message.principiamagica.golem.destroyed",
                golemName, this.getBlockX(), this.getBlockY(), this.getBlockZ())));
    }

    /**
     * Drops the inventory, the equipment and the axiom on the ground. The golem is dying, so the stored items are removed from it.
     */
    private void dropCarriedItems(ServerLevel level) {
        List<ItemStack> drops = new ArrayList<>();
        drops.add(this.getBackItem());
        this.setBackItem(ItemStack.EMPTY);

        // The hand is the main hand equipment, so the loop over the equipment slots drops it together with the armour.
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            drops.add(this.getItemBySlot(slot));
            this.setItemSlot(slot, ItemStack.EMPTY);
        }

        drops.addAll(this.extraCarry);
        this.extraCarry.replaceAll(stack -> ItemStack.EMPTY);

        // The tablet and the pouch are kept by the golem until now, so death returns them too. The run ends: its claim goes with the golem.
        this.endCraftRun();
        drops.add(this.tablet);
        this.setTablet(ItemStack.EMPTY);
        drops.addAll(this.pouch.stacks());
        this.pouch.clear();

        this.getSpec().job().ifPresent(job -> drops.add(AxiomItem.createStack(job, this.getSpec().imbuement().orElse(null))));

        for (ItemStack stack : drops) {
            if (!stack.isEmpty()) {
                this.spawnAtLocation(level, stack);
            }
        }
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    /**
     * Gives the golem a job, with the imbuement of its axiom. A purposeless golem gets the default work area around its position (unless it
     * already has zones) and switches to Work. The previous job, if any, is replaced without returning its axiom: callers handle that.
     *
     * @param imbuement the imbuement of the axiom, or null if it has none
     */
    public void installJob(Holder<GolemJob> job, @Nullable Imbuement imbuement, @Nullable ServerPlayer player) {
        boolean wasPurposeless = this.getSpec().job().isEmpty();
        // A run belongs to the crafting job: a new job ends it, and the pouch stays with the golem.
        this.endCraftRun();
        this.setSpec(this.getSpec().withJob(job, imbuement));
        if (!(job.value() instanceof CraftingJob)) {
            this.releaseCraftStock();
        }
        this.fitLinksToJob(job.value());

        if (wasPurposeless && this.level() instanceof ServerLevel level) {
            WorkplaceDefaults.applyIfEmpty(this, level);
            // The work activity needs an anchor, and a job without a zone (storage) gets none from the defaults. The golem's place is its anchor, as when it was placed.
            if (this.getAnchor().isEmpty()) {
                this.setAnchor(GlobalPos.of(level.dimension(), this.blockPosition()));
            }

            this.setMode(GolemMode.WORK);
        }

        if (player != null) {
            GolemProgression.onAxiomGiven(player);
        }
    }

    /**
     * A golem whose new job shares links of another kind than its group's leaves the group, and keeps no link of a role the new job does not know.
     */
    private void fitLinksToJob(GolemJob job) {
        if (this.level() instanceof ServerLevel level && job.groupKind().isPresent()
                && this.sharedStorage().flatMap(storage -> SharedStorages.of(level).kind(storage))
                .map(kind -> !job.groupKind().equals(Optional.of(kind))).orElse(false)) {
            this.leaveSharedStorage();
        }

        List<ContainerRole> roles = job.linkRoles();
        if (this.workplaceSource.own().links().stream().anyMatch(link -> !roles.contains(link.role()))) {
            this.updateWorkplace(current -> current.withLinks(current.links().stream().filter(link -> roles.contains(link.role())).toList()));
        }
    }

    /**
     * Removes the job and returns its axiom item, or an empty stack if there was no job or no axiom item for it.
     * The golem is purposeless afterwards: it stays, unless it was set to follow.
     */
    public ItemStack takeJob() {
        Optional<Holder<GolemJob>> job = this.getSpec().job();
        if (job.isEmpty()) {
            return ItemStack.EMPTY;
        }

        ItemStack axiom = AxiomItem.createStack(job.get(), this.getSpec().imbuement().orElse(null));
        // Removing the axiom ends a crafting run. The tablet and the pouch stay with the golem, so no item is lost.
        this.endCraftRun();
        this.setSpec(this.getSpec().withoutJob());
        this.releaseCraftStock();
        if (this.getMode() != GolemMode.FOLLOW) {
            this.setMode(GolemMode.STAY);
        }
        return axiom;
    }

    /**
     * Leaving the crafting job: the pouch has no job left to walk it back to storage, and the player has no way to take it from the golem, so it is
     * dropped at the golem, as a death drops it. The drop never despawns, so the player can pick it up at any time. The tablet stays: the golem's menu
     * shows its slot without an axiom, so the player takes it from there.
     */
    private void releaseCraftStock() {
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }

        // The pouch's raw items of a production drop with it: the production gets them back in its storage. A golem's work ends here too, while the
        // pouch still shows what it holds
        this.releaseFromProduction();
        List<ItemStack> drops = new ArrayList<>(this.pouch.stacks());
        this.pouch.clear();
        for (ItemStack stack : drops) {
            if (!stack.isEmpty()) {
                var dropped = this.spawnAtLocation(level, stack);
                if (dropped != null) {
                    dropped.setUnlimitedLifetime();
                }
            }
        }
    }

    private void removeJob(Player player) {
        if (this.getSpec().job().isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.golem.no_job"));
            return;
        }

        ItemStack axiom = this.takeJob();
        if (!axiom.isEmpty()) {
            player.getInventory().placeItemBackInInventory(axiom);
        }
        this.level().playSound(null, this.blockPosition(), SoundRegistry.GOLEM_AXIOM_REMOVE.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
        player.sendOverlayMessage(Component.translatable("message.principiamagica.golem.job_removed"));
    }

    /**
     * Gives the golem a Recipe Tablet. A tablet already in the slot is replaced at once: the run ends, and the pouch stays with the golem, which
     * walks its leftovers back to the storage before it starts a new run. The old tablet goes back to the player.
     */
    private void giveTablet(ServerPlayer player, ItemStack held) {
        ItemStack previous = this.tablet;
        this.endCraftRun();
        this.setTablet(held.split(1));
        if (!previous.isEmpty()) {
            player.getInventory().placeItemBackInInventory(previous);
        }
        player.sendOverlayMessage(Component.translatable("message.principiamagica.golem.tablet_given"));
    }

    private void openGolemMenu(ServerPlayer player) {
        player.openMenu(
                new SimpleMenuProvider((containerId, inventory, menuPlayer) -> new GolemMenu(containerId, inventory, this.getId()), this.getDisplayName()),
                buf -> buf.writeVarInt(this.getId())
        );
        StylusItem.syncWorkplace(player, this);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        // A hidden golem can not be used: no tablet, tool or menu
        if (this.isCourierHidden()) {
            return InteractionResult.PASS;
        }

        if (hand != InteractionHand.MAIN_HAND) {
            return super.mobInteract(player, hand);
        }

        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof RecipeTabletItem && player.getUUID().equals(this.getOwnerUUID())) {
            if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
                this.giveTablet(serverPlayer, held);
            }
            return InteractionResult.SUCCESS;
        }

        if (!held.isEmpty()) {
            if (!this.isTool(held) || !player.getUUID().equals(this.getOwnerUUID())) {
                return super.mobInteract(player, hand);
            }

            if (!this.level().isClientSide()) {
                // The tool goes into the golem's slots. A tool already in a slot comes back to the player.
                ItemStack tool = held.split(1);
                ItemStack displaced = this.equipTool(tool);
                if (displaced == tool) {
                    player.sendOverlayMessage(Component.translatable("message.principiamagica.golem.slots_full"));
                } else {
                    this.level().playSound(null, this.blockPosition(), SoundRegistry.GOLEM_EQUIP_TOOL.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
                }

                if (!displaced.isEmpty()) {
                    player.getInventory().placeItemBackInInventory(displaced);
                }
            }
            return InteractionResult.SUCCESS;
        }

        if (!player.getUUID().equals(this.getOwnerUUID())) {
            if (!this.level().isClientSide()) {
                player.sendOverlayMessage(Component.translatable("message.principiamagica.golem.not_owner"));
            }
            return InteractionResult.FAIL;
        }

        if (player.isShiftKeyDown()) {
            if (!this.level().isClientSide()) {
                this.removeJob(player);
            }
            return InteractionResult.SUCCESS;
        }

        if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
            this.openGolemMenu(serverPlayer);
        }

        return InteractionResult.SUCCESS;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.store("Spec", GolemSpec.CODEC, this.getSpec());
        output.putString("Mode", this.getMode().name());
        this.refreshSharedCopy();
        output.store("Workplace", WorkplaceSource.CODEC, this.workplaceSource);
        this.sharedStorage().ifPresent(storage -> {
            output.store("SharedStorage", UUIDUtil.CODEC, storage);
            output.store("SharedMember", UUIDUtil.CODEC, this.listedMember != null ? this.listedMember : this.getUUID());
        });
        if (this.linkDimension != null) {
            output.store("LinkDimension", Level.RESOURCE_KEY_CODEC, this.linkDimension);
        }
        if (this.getOwnerUUID() != null) {
            output.store("Owner", UUIDUtil.CODEC, this.getOwnerUUID());
        }
        if (this.getAnchor().isPresent()) {
            output.store("Anchor", GlobalPos.CODEC, this.getAnchor().get());
        }
        if (!this.getBackItem().isEmpty()) {
            output.store("BackItem", ItemStack.CODEC, this.getBackItem());
        }
        if (this.extraCarry.stream().anyMatch(stack -> !stack.isEmpty())) {
            output.store("ExtraCarry", ItemStack.OPTIONAL_CODEC.listOf(), this.extraCarry);
        }
        if (!this.tablet.isEmpty()) {
            output.store("Tablet", ItemStack.CODEC, this.tablet);
        }
        if (!this.pouch.isEmpty()) {
            output.store("CraftPouch", CraftPouch.CODEC, this.pouch);
        }
        if (this.craftRun != null) {
            output.store("CraftRun", CraftRun.CODEC, this.craftRun);
        }
        if (this.load != null) {
            output.store("ProductionLoad", ProductionLoad.CODEC, this.load);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        // The spec goes first: its max health modifiers must be in place before vanilla restores the saved health, which is clamped to max health.
        input.read("Spec", GolemSpec.CODEC).ifPresent(this::setSpec);
        super.readAdditionalSaveData(input);
        input.read("Owner", UUIDUtil.CODEC).ifPresent(this::setOwnerUUID);
        input.read("Anchor", GlobalPos.CODEC).ifPresent(this::setAnchor);
        this.entityData.set(DATA_MODE, GolemMode.valueOf(input.getStringOr("Mode", GolemMode.WORK.name())).ordinal());
        input.read("Workplace", WorkplaceSource.CODEC).ifPresent(source -> this.workplaceSource = source);
        this.upgradeOwnLinks();
        input.read("LinkDimension", Level.RESOURCE_KEY_CODEC).ifPresent(dimension -> this.linkDimension = dimension);
        input.read("SharedStorage", UUIDUtil.CODEC).ifPresent(storage -> {
            this.workplaceSource = new WorkplaceSource.Shared(storage, this.workplaceSource.own());
            this.listedMember = input.read("SharedMember", UUIDUtil.CODEC).orElse(null);
        });
        input.read("BackItem", ItemStack.CODEC).ifPresent(this::setBackItem);
        input.read("ExtraCarry", ItemStack.OPTIONAL_CODEC.listOf()).ifPresent(this::setExtraCarry);
        // Saves from before crafting have none of these: the golem starts with an empty slot, pouch and no run.
        input.read("Tablet", ItemStack.CODEC).ifPresent(this::setTablet);
        input.read("CraftPouch", CraftPouch.CODEC).ifPresent(this.pouch::replaceWith);
        input.read("CraftRun", CraftRun.CODEC).ifPresent(run -> this.craftRun = run);
        input.read("ProductionLoad", ProductionLoad.CODEC).ifPresent(found -> this.load = found);
    }
}
