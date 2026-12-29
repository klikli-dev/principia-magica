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
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.mat.WorkMatBlock;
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
import com.klikli_dev.principiamagica.content.golem.job.crafting.MissingItem;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionFlow;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionStall;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopProductions;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopRecipes;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSelection;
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
import com.klikli_dev.principiamagica.network.messages.MessageSyncGolemWorkplace;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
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
     * How many more of {@link #DATA_MISSING} the golem's next craft needs, 0 if unknown or not missing.
     */
    private static final EntityDataAccessor<Integer> DATA_MISSING_AMOUNT = SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.INT);
    /**
     * The result of the golem's tablet, empty without a tablet or a recipe. Set when the tablet changes.
     */
    private static final EntityDataAccessor<ItemStack> DATA_RESULT = SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.ITEM_STACK);
    /**
     * The remaining item count a lone crafting golem should make (0 = idle). Synced to the client for the Job tab.
     */
    private static final EntityDataAccessor<Integer> DATA_CRAFT_AMOUNT = SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.INT);
    /**
     * Whether a lone crafting golem crafts continuously while ingredients exist. Synced to the client for the Job tab.
     */
    private static final EntityDataAccessor<Boolean> DATA_CRAFT_UNLIMITED = SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.BOOLEAN);
    /**
     * Maximum item count allowed for a lone crafting golem's target amount.
     */
    public static final int MAX_CRAFT_AMOUNT = 4096;
    private static final EntityDataAccessor<Integer> DATA_MODE = SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<ItemStack> DATA_BACK = SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<GolemTask> DATA_TASK = SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializerRegistry.GOLEM_TASK.get());
    /** Whether the golem is hidden on a courier run: drawn nowhere, no target, no use. Synced, and never saved, see Couriers. */
    private static final EntityDataAccessor<Boolean> DATA_HIDDEN = SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.BOOLEAN);
    /** Whether the golem is seated while crafting at its place of work. Synced, and never saved. */
    private static final EntityDataAccessor<Boolean> DATA_SEATED = SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.BOOLEAN);
    /**
     * The owner's UUID as text, empty if the golem has none. The owner lives in brain memory on the server, which is not synced to the
     * client; the client HUDs read this copy to tell an own golem apart.
     */
    private static final EntityDataAccessor<String> DATA_OWNER = SynchedEntityData.defineId(GolemEntity.class, EntityDataSerializers.STRING);
    /**
     * How many ticks a seated crafting pose stays up after its last refresh, bridging the tick between one craft stopping and the next starting at
     * the same place.
     */
    private static final int SEAT_BRIDGE_TICKS = 2;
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
     * How many more of {@link #missingExample} the next craft needs, kept on the server. Its synced copy is {@link #DATA_MISSING_AMOUNT}.
     */
    private int missingAmount;
    /**
     * All ingredients the next craft is short of, with exact missing amounts. Synced to open GUIs and styluses via workplace sync.
     */
    private List<MissingItem> missingItems = List.of();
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
    /**
     * A lone crafting golem's target items left to deliver (0 = idle). Saved with the golem and synced via {@link #DATA_CRAFT_AMOUNT}.
     */
    private int craftAmount;
    /**
     * Whether a lone crafting golem crafts continuously while ingredients exist. Saved with the golem and synced via {@link #DATA_CRAFT_UNLIMITED}.
     */
    private boolean craftUnlimited;
    /**
     * A lone crafting golem's single linked work mat or machine position (in {@link #linkDimension}). Server state, saved with the golem and synced
     * in {@link MessageSyncGolemWorkplace}.
     */
    private @Nullable BlockPos workstation;
    /**
     * The active machine batch run by a lone crafting golem in its linked {@link #workstation}. Saved with the golem.
     */
    private @Nullable MachineBatch ownBatch;
    /**
     * Server only, never saved. The {@link #tickCount} at which a seated pose expires unless refreshed by {@link #keepSeated()}.
     */
    private int seatedUntil = -1;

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
        entityData.define(DATA_MISSING_AMOUNT, 0);
        entityData.define(DATA_RESULT, ItemStack.EMPTY);
        entityData.define(DATA_CRAFT_AMOUNT, 0);
        entityData.define(DATA_CRAFT_UNLIMITED, false);
        entityData.define(DATA_MODE, GolemMode.WORK.ordinal());
        entityData.define(DATA_BACK, ItemStack.EMPTY);
        entityData.define(DATA_TASK, GolemTask.IDLE);
        entityData.define(DATA_HIDDEN, false);
        entityData.define(DATA_SEATED, false);
        entityData.define(DATA_OWNER, "");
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
            // A golem loaded from an older save (or changed outside installJob/takeJob) may hold a tablet without a crafting axiom.
            if (!this.tablet.isEmpty() && !this.hasCraftingJob()) {
                this.releaseCraftStock(null);
            }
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
            if (this.tickCount % SPOT_SEEN_TICKS == 0 && this.level() instanceof ServerLevel serverLevel) {
                if (this.workshop().isPresent()) {
                    Workshops.of(serverLevel).seen(this.workshop().get(), this.getUUID(), this.blockPosition());
                } else if (this.sharedStorage().isPresent()) {
                    SharedStorages.of(serverLevel).seen(this.sharedStorage().get(), this.getUUID(), this.blockPosition());
                }
            }
            if (this.tickCount % CLAIM_SYNC_TICKS == 0 && this.level() instanceof ServerLevel serverLevel) {
                this.reconcileWorkshop(serverLevel);
            }
            // A run restored from a save or a pickup gets its claim back here: the claim is keyed by the golem's id.
            if (this.craftRun != null && this.tickCount % CLAIM_SYNC_TICKS == 0) {
                this.syncCraftClaim();
            }
            if (this.ownBatch != null && this.tickCount % CLAIM_SYNC_TICKS == 0 && this.level() instanceof ServerLevel batchLevel) {
                this.reconcileOwnBatch(batchLevel);
            }
            if (this.entityData.get(DATA_SEATED) && this.tickCount >= this.seatedUntil) {
                this.entityData.set(DATA_SEATED, false);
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
     * Keeps a board golem's membership in sync with its workshop. If the workshop was dissolved while this golem was unloaded, the golem loses the
     * workshop and keeps no chests.
     */
    private void reconcileWorkshop(ServerLevel level) {
        Optional<UUID> workshop = this.workshop();
        if (workshop.isEmpty()) {
            return;
        }
        Workshops data = Workshops.of(level);
        Optional<Workshop> found = data.get(workshop.get());
        if (found.isEmpty()) {
            this.workplaceSource = new WorkplaceSource.Inline(this.workplaceSource.own().withLinks(List.of()));
            this.endCraftRun();
            return;
        }
        if (!found.get().members().contains(this.getUUID()) && found.get().members().size() < Workshop.MAX_MEMBERS) {
            data.addMember(workshop.get(), this.getUUID());
        }
    }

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
        if (this.level() instanceof ServerLevel level) {
            if (!listed.equals(this.getUUID())) {
                if (this.workshop().isPresent()) {
                    Workshops.of(level).replaceMember(this.workshop().get(), listed, this.getUUID());
                } else if (this.sharedStorage().isPresent()) {
                    SharedStorages.of(level).replaceMember(this.sharedStorage().get(), listed, this.getUUID());
                }
            }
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
     * Keeps a group to one kind of golem. After PRINCIPIA-80, only {@link GroupKind#STORAGE} golems use {@link SharedStorages}. A crafting golem
     * loaded from an older save with a shared storage either migrates to the workshop that used that storage (if it has a board), or leaves the
     * shared storage cleanly keeping its own links.
     */
    private void settleGroupKind() {
        Optional<GroupKind> kind = this.groupKind();
        Optional<UUID> storage = this.sharedStorage();
        if (kind.isEmpty() || storage.isEmpty() || !(this.level() instanceof ServerLevel level)) {
            return;
        }

        if (kind.get() == GroupKind.CRAFTING) {
            Workshops workshops = Workshops.of(level);
            workshops.migrateLegacyStorage(level, storage.get());
            Optional<UUID> boardWorkshop = workshops.byStorage(storage.get())
                    .filter(found -> found.board().isPresent())
                    .map(found -> found.id());
            if (boardWorkshop.isPresent()) {
                SharedStorages.of(level).removeMember(storage.get(), this.getUUID());
                this.attachWorkshop(boardWorkshop.get());
                return;
            }
            // Legacy crafting group without a board: leave the shared group and keep the own copy of links
            this.refreshSharedCopy();
            SharedStorages.of(level).removeMember(storage.get(), this.getUUID());
            this.workplaceSource = new WorkplaceSource.Inline(this.workplaceSource.own());
            return;
        }

        SharedStorages data = SharedStorages.of(level);
        if (!data.contains(storage.get())) {
            return;
        }
        if (data.kind(storage.get()).isEmpty()) {
            if (Workshops.of(level).byStorage(storage.get()).isPresent()) {
                // Storage golem in a legacy workshop storage: split off to its own storage group
                this.leaveSharedStorage();
                UUID split = kind.get().splitOf(storage.get());
                List<ContainerLink> own = this.workplaceSource.own().links();
                if (!data.contains(split)) {
                    data.create(split, this.linkDimension != null ? this.linkDimension : level.dimension(), own, this.getUUID());
                }
                data.setKind(split, kind.get());
                this.attachSharedStorage(split, data.links(split).orElse(own));
                return;
            }
            data.setKind(storage.get(), kind.get());
            data.links(storage.get()).ifPresent(links -> data.setLinks(storage.get(), kind.get().upgrade(links)));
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
        if (this.level().isClientSide()) {
            String raw = this.entityData.get(DATA_OWNER);
            if (raw.isEmpty()) {
                return null;
            }
            try {
                return UUID.fromString(raw);
            } catch (IllegalArgumentException ignored) {
                return null;
            }
        }
        return this.getBrain().getMemory(MemoryModuleTypeRegistry.OWNER.value()).orElse(null);
    }

    public void setOwnerUUID(@Nullable UUID owner) {
        this.getBrain().setMemory(MemoryModuleTypeRegistry.OWNER.value(), owner);
        this.entityData.set(DATA_OWNER, owner == null ? "" : owner.toString());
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
     * Applies an edit. For a crafting golem on a board, container links are written to the board's workshop (and never copied to the golem itself).
     * For a storage golem in a shared group, container links are written to the shared storage. Everything else is written to the golem's own copy.
     */
    public void updateWorkplace(UnaryOperator<Workplace> operator) {
        // Edits see all links, active or not. While the links are inactive, an edit cannot change them, so a workplace built from the empty
        // links of getWorkplace keeps the stored ones.
        boolean active = this.linksActive();
        if (this.workplaceSource instanceof WorkplaceSource.Board board && this.level() instanceof ServerLevel level) {
            Workplace current = board.resolve(level).orElse(board.workplace());
            Workplace updated = operator.apply(current);
            if (active) {
                Workshops.of(level).setLinks(board.workshop(), updated.links());
                WorkshopSelection.sync(level, board.workshop());
            }
            this.workplaceSource = new WorkplaceSource.Board(board.workshop(), updated.withLinks(List.of()));
            return;
        }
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
     * @return whether the golem's job reads and writes the container links of its shared storage. After PRINCIPIA-80, only {@link GroupKind#STORAGE}
     * golems share storage manually; crafting golems either have their own links or join a board's workshop.
     */
    public boolean usesSharedLinks() {
        return this.groupKind().equals(Optional.of(GroupKind.STORAGE));
    }

    /**
     * @return the id of the board's workshop this crafting golem belongs to, if any
     */
    public Optional<UUID> workshop() {
        return this.workplaceSource instanceof WorkplaceSource.Board board ? Optional.of(board.workshop()) : Optional.empty();
    }

    /**
     * Attaches this crafting golem to a board's workshop. Any own container links and workstation link are discarded (never merged into the board).
     * Amount/unlimited crafting target is cleared, and an active {@link #ownBatch} is released: its items stay in its machine for the player.
     * Carried items (pouch, hand, back, extra carry) are preserved.
     */
    public void attachWorkshop(UUID workshopId) {
        if (this.workplaceSource instanceof WorkplaceSource.Board existing && !existing.workshop().equals(workshopId)) {
            this.leaveWorkshop();
        } else if (this.workplaceSource instanceof WorkplaceSource.Shared) {
            this.leaveSharedStorage();
        }
        // End any self-crafting run so the pouch items are returned to the board's storage instead of being lost
        if (this.craftRun != null && this.craftRun.purpose() instanceof CraftPurpose.Self) {
            this.endCraftRun();
        }
        this.clearSelfCrafting();
        this.workplaceSource = new WorkplaceSource.Board(workshopId, this.workplaceSource.own().withLinks(List.of()));
        if (this.level() instanceof ServerLevel level) {
            Workshops data = Workshops.of(level);
            data.get(workshopId).flatMap(found -> found.board()).ifPresent(pos -> this.linkDimension = pos.dimension());
            data.addMember(workshopId, this.getUUID());
            data.seen(workshopId, this.getUUID(), this.blockPosition());
            WorkshopSelection.sync(level, workshopId);
        }
        this.syncCraftClaim();
    }

    /**
     * Disconnects this crafting golem from its board's workshop. The golem now has NO container links. Carried items (pouch, hand, back, extra carry)
     * stay on the golem and are not lost.
     */
    public void leaveWorkshop() {
        this.leaveWorkshop(true);
    }

    /**
     * Disconnects this crafting golem without sending a highlight sync (used by {@link WorkshopBoards#dissolve}, which sends a single clear after
     * removing the workshop).
     */
    public void leaveWorkshopWithoutSync() {
        this.leaveWorkshop(false);
    }

    private void leaveWorkshop(boolean sync) {
        if (!(this.workplaceSource instanceof WorkplaceSource.Board board)) {
            return;
        }
        this.releaseFromProduction();
        this.endCraftRun();
        if (this.level() instanceof ServerLevel level) {
            boolean removed = Workshops.of(level).removeMember(board.workshop(), this.getUUID());
            if (sync && removed) {
                WorkshopSelection.sync(level, board.workshop());
            }
        }
        this.workplaceSource = new WorkplaceSource.Inline(this.workplaceSource.own().withLinks(List.of()));
    }

    /**
     * @return the id of the shared storage this storage golem is a member of, if any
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
     * @return the revision of this golem's workshop or shared storage, which changes on every edit of its links or members. 0 if neither.
     */
    public long sharedRevision(ServerLevel level) {
        if (this.workshop().isPresent()) {
            return Workshops.of(level).revision(this.workshop().get());
        }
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
        this.leaveWorkshop();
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
            this.leaveWorkshop();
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
            this.workshop().ifPresent(workshop -> Workshops.of(level).clearClaim(workshop, this.getUUID()));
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
        this.setTablet(stack, true);
    }

    /**
     * Sets the tablet slot without ending any running craft, optionally skipping per-tablet cache invalidation when moving tablets in a batch.
     */
    public void setTablet(ItemStack stack, boolean invalidate) {
        ItemStack next = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
        boolean changed = !ItemStack.isSameItemSameComponents(this.tablet, next);
        this.tablet = next;
        if (invalidate) {
            WorkshopProductions.tabletsChanged();
            if (changed && this.level() instanceof ServerLevel level) {
                this.workshop().ifPresent(id -> {
                    WorkshopRecipes.invalidatePool(id);
                    Workshops.of(level).wake(id);
                });
            }
        }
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
        this.clearCraftTarget();
        this.setTablet(ItemStack.EMPTY);
        return taken;
    }

    /**
     * Puts a tablet into the golem's slot, as the golem menu does, and ends a run of the tablet it replaces. The replaced tablet is not returned
     * here: the menu's slot hands it to the cursor, so it is never kept twice.
     */
    public void putTablet(ItemStack stack) {
        boolean changed = !ItemStack.isSameItemSameComponents(this.tablet, stack);
        this.endCraftRun();
        if (changed) {
            this.clearCraftTarget();
        }
        this.setTablet(stack);
    }

    /**
     * @return the remaining item amount for a lone crafting golem (0 = idle)
     */
    public int getCraftAmount() {
        return this.level().isClientSide() ? this.entityData.get(DATA_CRAFT_AMOUNT) : this.craftAmount;
    }

    /**
     * @return whether a lone crafting golem crafts continuously while ingredients exist
     */
    public boolean isCraftUnlimited() {
        return this.level().isClientSide() ? this.entityData.get(DATA_CRAFT_UNLIMITED) : this.craftUnlimited;
    }

    /**
     * @return the output stack size of the golem's tablet recipe (step size for craft amount), or 0 if no valid recipe is resolved
     */
    public int craftOutputStep() {
        ItemStack result = this.getTabletResult();
        return result.isEmpty() ? 0 : Math.max(1, result.getCount());
    }

    /**
     * Sets the lone crafting golem's amount and unlimited flag, syncing both to clients.
     */
    public void setCraftTarget(int amount, boolean unlimited) {
        int clamped = Math.max(0, Math.min(MAX_CRAFT_AMOUNT, amount));
        this.craftAmount = clamped;
        this.craftUnlimited = unlimited;
        this.entityData.set(DATA_CRAFT_AMOUNT, clamped);
        this.entityData.set(DATA_CRAFT_UNLIMITED, unlimited);
    }

    /**
     * Resets amount to 0 and unlimited to false and releases any active own machine batch (used when the player sets the amount to 0, the tablet
     * changes or is removed, or the crafting axiom is removed). The automatic countdown of the amount as results are delivered does not release it,
     * see {@link #recordSelfDelivered}.
     */
    public void clearCraftTarget() {
        this.setCraftTarget(0, false);
        this.releaseOwnBatch();
    }

    /**
     * Releases the active lone-golem machine batch: the golem no longer owns it and the machine is free again. The items stay in the machine for the
     * player.
     */
    public void releaseOwnBatch() {
        if (this.ownBatch != null) {
            this.setOwnBatch(null);
        }
    }

    /**
     * Decrements {@link #craftAmount} when items actually reach the deposit chest (no-op in unlimited mode).
     */
    public void recordSelfDelivered(int moved) {
        if (this.craftUnlimited || moved <= 0) {
            return;
        }
        this.setCraftTarget(Math.max(0, this.craftAmount - moved), false);
    }

    /**
     * @return the lone crafting golem's linked work mat or machine, or null if none
     */
    public @Nullable BlockPos getWorkstation() {
        return this.workstation;
    }

    /**
     * Sets or clears the lone crafting golem's linked work mat or machine. Unlinking the machine or linking another place releases any active
     * {@link #ownBatch} at once; its items stay in the old machine for the player.
     */
    public void setWorkstation(@Nullable BlockPos pos) {
        BlockPos next = pos == null ? null : pos.immutable();
        if (!Objects.equals(this.workstation, next)) {
            if (this.ownBatch != null && (next == null || !next.equals(this.ownBatch.machine().pos()))) {
                this.releaseOwnBatch();
            }
            this.workstation = next;
        }
    }

    /**
     * @return the lone crafting golem's active machine batch, or null if none
     */
    public @Nullable MachineBatch getOwnBatch() {
        return this.ownBatch;
    }

    /**
     * Sets or clears the lone crafting golem's active machine batch, keeping {@link MachineBatches}'s ownership index in sync.
     */
    public void setOwnBatch(@Nullable MachineBatch batch) {
        if (this.ownBatch != null && (batch == null || !this.ownBatch.machine().equals(batch.machine()))) {
            MachineBatches.unregisterOwnBatch(this.ownBatch.machine(), this.getUUID());
        }
        this.ownBatch = batch;
        if (batch != null) {
            MachineBatches.registerOwnBatch(batch.machine(), this.getUUID());
        }
    }

    /**
     * Keeps the active lone-golem batch registered after save/load or pickup, and clears it if its loaded machine was broken or replaced. Whether the
     * machine's inventory still holds something is not judged: only the machine's capabilities are read, and a batch goes on waiting until the machine
     * gives its results or the player frees it.
     */
    private void reconcileOwnBatch(ServerLevel level) {
        MachineBatch batch = this.ownBatch;
        if (batch == null) {
            return;
        }
        MachineBatches.registerOwnBatch(batch.machine(), this.getUUID());
        if (!batch.machine().dimension().equals(level.dimension())) {
            return;
        }
        BlockPos pos = batch.machine().pos();
        if (this.workstation == null || !this.workstation.equals(pos)) {
            this.releaseOwnBatch();
            return;
        }
        if (!level.isLoaded(pos)) {
            return;
        }
        if (!MachineBatches.blockStands(level, pos, Machine.of(batch.recipe().block()))) {
            this.releaseOwnBatch();
            return;
        }
        MachineBatches.pollOwnBatch(level, this);
    }

    /**
     * @return how many results of {@code kind} the lone golem's active machine batch still owes
     */
    public int ownBatchClaimFor(ItemStack kind) {
        if (this.ownBatch == null || kind.isEmpty()) {
            return 0;
        }
        return ItemStack.isSameItemSameComponents(this.ownBatch.recipe().result(), kind) ? this.ownBatch.claim() : 0;
    }

    /**
     * Clears lone-golem crafting target and workstation link when joining an order board, releasing any active own machine batch.
     */
    public void clearSelfCrafting() {
        this.clearCraftTarget();
        this.setWorkstation(null);
    }

    /**
     * @return true if the lone golem has a loaded {@link WorkMatBlock} linked in its active dimension
     */
    public boolean hasValidWorkMat(ServerLevel level) {
        return this.linksActive() && this.workstation != null && level.isLoaded(this.workstation)
                && level.getBlockState(this.workstation).getBlock() instanceof WorkMatBlock;
    }

    /**
     * @return true if the lone golem has a loaded machine matching {@code recipe} linked in its active dimension
     */
    public boolean hasValidMachine(ServerLevel level, MachineRecipe recipe) {
        if (!this.linksActive() || this.workstation == null || !level.isLoaded(this.workstation)) {
            return false;
        }
        return MachineBatches.blockStands(level, this.workstation, Machine.of(recipe.block()));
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
     * Writes the golem's claim into its workshop (or shared storage): the run's claim while a run is open, nothing once it ends.
     */
    public void syncCraftClaim() {
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }

        if (this.workshop().isPresent()) {
            Workshops data = Workshops.of(level);
            UUID workshop = this.workshop().get();
            if (this.craftRun == null) {
                data.clearClaim(workshop, this.getUUID());
            } else {
                data.setClaim(workshop, this.getUUID(), this.cappedClaim(level, this.craftRun.claim(this.pouch)));
            }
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
        if (this.entityData.get(DATA_STATUS) != status.ordinal()) {
            this.entityData.set(DATA_STATUS, status.ordinal());
        }
        if (status != GolemStatus.MISSING_INGREDIENT && status != GolemStatus.NO_FREE_MACHINE && status != GolemStatus.WAITING_MACHINE) {
            this.missingExample = ItemStack.EMPTY;
            this.missingAmount = 0;
            this.missingItems = List.of();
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
     * @return how many more of {@link #getMissing()} the next craft needs, or 0 if not short / unknown. Synced to the client.
     */
    public int getMissingAmount() {
        return this.entityData.get(DATA_MISSING_AMOUNT);
    }

    /**
     * @return all ingredients the next craft is short of, with exact missing amounts (server-side copy).
     */
    public List<MissingItem> getMissingItems() {
        return this.missingItems;
    }

    /**
     * @return the result of the golem's tablet, or empty without a tablet or recipe. Synced to the client.
     */
    public ItemStack getTabletResult() {
        return this.entityData.get(DATA_RESULT).copy();
    }

    /**
     * Reports the golem short of a single ingredient with count 1.
     */
    public void reportMissing(ItemStack example) {
        if (example.isEmpty()) {
            this.reportMissing(List.of());
        } else {
            this.reportMissing(List.of(new MissingItem(example.copyWithCount(1), 1)));
        }
    }

    /**
     * Reports the golem short of one or more ingredients with exact missing amounts for the next craft.
     * The status shows the first item and amount until the status changes, see {@link #setStatus}.
     */
    public void reportMissing(List<MissingItem> missing) {
        this.missingItems = List.copyOf(missing);
        if (missing.isEmpty()) {
            this.missingExample = ItemStack.EMPTY;
            this.missingAmount = 0;
        } else {
            MissingItem first = missing.getFirst();
            this.missingExample = first.item().isEmpty() ? ItemStack.EMPTY : first.item().copyWithCount(1);
            this.missingAmount = first.amount();
        }
        this.syncMissing();
        this.reportBlocker(GolemStatus.MISSING_INGREDIENT);
    }

    /**
     * Syncs the example and amount only when they differ from the synced values, so the client gets them once per change.
     */
    private void syncMissing() {
        if (!ItemStack.isSameItemSameComponents(this.entityData.get(DATA_MISSING), this.missingExample)) {
            this.entityData.set(DATA_MISSING, this.missingExample.copy());
        }
        if (this.entityData.get(DATA_MISSING_AMOUNT) != this.missingAmount) {
            this.entityData.set(DATA_MISSING_AMOUNT, this.missingAmount);
        }
    }

    /**
     * @return true if this lone crafting golem is using its own amount/unlimited mode (or has an active self-crafting run/batch)
     */
    public boolean hasSelfCraftTarget() {
        return this.craftAmount > 0 || this.craftUnlimited
                || (this.craftRun != null && this.craftRun.purpose() instanceof CraftPurpose.Self)
                || this.ownBatch != null;
    }

    /**
     * Syncs the tablet's result, resolved from the tablet's recipe on the server. Only a change is sent. Called when the tablet is set, and by the
     * crafting job's scan, so a datapack reload that renames the result shows up without re-setting the tablet.
     */
    public void refreshTabletResult() {
        ItemStack result = ItemStack.EMPTY;
        if (this.level() instanceof ServerLevel level && !this.tablet.isEmpty()) {
            result = RecipeTabletItem.machineOf(this.tablet)
                    .map(MachineRecipe::result)
                    .orElseGet(() -> TabletRecipes.resolve(level, RecipeTabletItem.recipeOf(this.tablet)).result());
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
     * @return whether the golem is seated while crafting at its place of work. Synced to the client, never saved.
     */
    public boolean isSeated() {
        return this.entityData.get(DATA_SEATED);
    }

    /**
     * Keeps the golem seated for {@link #SEAT_BRIDGE_TICKS} ticks, bridging the tick between two consecutive crafts at the same place.
     */
    public void keepSeated() {
        this.seatedUntil = this.tickCount + SEAT_BRIDGE_TICKS;
        if (!this.entityData.get(DATA_SEATED)) {
            this.entityData.set(DATA_SEATED, true);
        }
    }

    /**
     * Ends the seated pose at once.
     */
    public void standUp() {
        this.seatedUntil = -1;
        if (this.entityData.get(DATA_SEATED)) {
            this.entityData.set(DATA_SEATED, false);
        }
    }

    /**
     * Records that a behaviour or sensor found the golem blocked by the given status.
     */
    public void reportBlocker(GolemStatus status) {
        this.reportBlocker(status, ItemStack.EMPTY);
    }

    /**
     * Records that a behaviour or sensor found the golem blocked by the given status, naming the item it waits for when the status names one.
     */
    public void reportBlocker(GolemStatus status, ItemStack named) {
        if (status != GolemStatus.MISSING_INGREDIENT) {
            ItemStack example = named.isEmpty() ? ItemStack.EMPTY : named.copyWithCount(1);
            if (!ItemStack.isSameItemSameComponents(this.missingExample, example)) {
                this.missingExample = example;
                this.missingAmount = 0;
                this.missingItems = List.of();
                this.syncMissing();
            }
        }
        this.blockers.report(status, this.level().getGameTime());
    }

    /**
     * Reports that a lone crafting golem waits for its linked machine to finish its batch, naming the machine.
     */
    public void reportWaitingMachine(ItemStack machine) {
        this.reportBlocker(GolemStatus.WAITING_MACHINE, machine);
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
        this.setOwnBatch(null);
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
     * @return true if the golem currently has the crafting job
     */
    public boolean hasCraftingJob() {
        return this.getSpec().job().map(job -> job.value() instanceof CraftingJob).orElse(false);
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
            this.clearCraftTarget();
            this.releaseCraftStock(player);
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
        if (!(job instanceof CraftingJob)) {
            this.leaveWorkshop();
        }
        if (this.level() instanceof ServerLevel level && job.groupKind().isPresent()
                && this.sharedStorage().flatMap(storage -> SharedStorages.of(level).kind(storage))
                .map(kind -> !job.groupKind().equals(Optional.of(kind))).orElse(false)) {
            this.leaveSharedStorage();
        }
        if (job instanceof CraftingJob) {
            this.leaveSharedStorage();
        }

        List<ContainerRole> roles = job.linkRoles();
        if (this.workplaceSource.own().links().stream().anyMatch(link -> !roles.contains(link.role()))) {
            this.updateWorkplace(current -> current.withLinks(current.links().stream().filter(link -> roles.contains(link.role())).toList()));
        }
    }

    /**
     * Removes the job and returns its axiom item, or an empty stack if there was no job or no axiom item for it.
     * The golem is purposeless afterwards: it stays, unless it was set to follow. Any Recipe Tablet is dropped at the golem.
     */
    public ItemStack takeJob() {
        return this.takeJob(null);
    }

    /**
     * Removes the job and returns its axiom item, or an empty stack if there was no job or no axiom item for it.
     * The golem is purposeless afterwards: it stays, unless it was set to follow. Any Recipe Tablet is returned to {@code player}, or dropped at
     * the golem if there is no player or no room.
     */
    public ItemStack takeJob(@Nullable Player player) {
        Optional<Holder<GolemJob>> job = this.getSpec().job();
        if (job.isEmpty()) {
            return ItemStack.EMPTY;
        }

        ItemStack axiom = AxiomItem.createStack(job.get(), this.getSpec().imbuement().orElse(null));
        // Removing the axiom ends a crafting run and releases the tablet and pouch so nothing is stranded without a crafting job.
        this.endCraftRun();
        this.clearCraftTarget();
        this.setSpec(this.getSpec().withoutJob());
        this.releaseCraftStock(player);
        if (this.getMode() != GolemMode.FOLLOW) {
            this.setMode(GolemMode.STAY);
        }
        return axiom;
    }

    /**
     * Leaving the crafting job: the pouch has no job left to walk it back to storage, and the tablet slot is only shown on a crafting golem's job
     * tab. The tablet is returned to {@code player} when possible (otherwise dropped at the golem); the pouch is dropped at the golem as a death
     * drops it. Drops never despawn, so the player can pick them up at any time.
     */
    private void releaseCraftStock(@Nullable Player player) {
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }

        // The pouch's raw items of a production drop with it: the production gets them back in its storage. A golem's work ends here too, while the
        // pouch still shows what it holds
        this.releaseFromProduction();
        ItemStack tablet = this.takeTablet();
        if (!tablet.isEmpty() && (player == null || !player.getInventory().add(tablet))) {
            this.dropUnlimited(level, tablet);
        }
        List<ItemStack> drops = new ArrayList<>(this.pouch.stacks());
        this.pouch.clear();
        for (ItemStack stack : drops) {
            if (!stack.isEmpty()) {
                this.dropUnlimited(level, stack);
            }
        }
    }

    private void dropUnlimited(ServerLevel level, ItemStack stack) {
        var dropped = this.spawnAtLocation(level, stack);
        if (dropped != null) {
            dropped.setUnlimitedLifetime();
        }
    }

    private void removeJob(Player player) {
        if (this.getSpec().job().isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.golem.no_job"));
            return;
        }

        ItemStack axiom = this.takeJob(player);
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
        boolean changed = !ItemStack.isSameItemSameComponents(previous, held.copyWithCount(1));
        this.endCraftRun();
        if (changed) {
            this.clearCraftTarget();
        }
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
        if (held.getItem() instanceof RecipeTabletItem && player.getUUID().equals(this.getOwnerUUID()) && this.hasCraftingJob()) {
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
        this.workshop().ifPresent(workshop -> {
            output.store("Workshop", UUIDUtil.CODEC, workshop);
            output.store("WorkshopMember", UUIDUtil.CODEC, this.listedMember != null ? this.listedMember : this.getUUID());
        });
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
        if (this.craftAmount > 0) {
            output.putInt("CraftAmount", this.craftAmount);
        }
        if (this.craftUnlimited) {
            output.putBoolean("CraftUnlimited", true);
        }
        if (this.workstation != null) {
            output.store("Workstation", BlockPos.CODEC, this.workstation);
        }
        if (this.ownBatch != null) {
            output.store("OwnBatch", MachineBatch.CODEC, this.ownBatch);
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
        input.read("Workshop", UUIDUtil.CODEC).ifPresent(workshop -> {
            this.workplaceSource = new WorkplaceSource.Board(workshop, this.workplaceSource.own().withLinks(List.of()));
            this.listedMember = input.read("WorkshopMember", UUIDUtil.CODEC).orElse(null);
        });
        if (this.workshop().isEmpty()) {
            input.read("SharedStorage", UUIDUtil.CODEC).ifPresent(storage -> {
                this.workplaceSource = new WorkplaceSource.Shared(storage, this.workplaceSource.own());
                this.listedMember = input.read("SharedMember", UUIDUtil.CODEC).orElse(null);
            });
        }
        input.read("BackItem", ItemStack.CODEC).ifPresent(this::setBackItem);
        input.read("ExtraCarry", ItemStack.OPTIONAL_CODEC.listOf()).ifPresent(this::setExtraCarry);
        // Saves from before crafting have none of these: the golem starts with an empty slot, pouch and no run.
        input.read("Tablet", ItemStack.CODEC).ifPresent(this::setTablet);
        input.read("CraftPouch", CraftPouch.CODEC).ifPresent(this.pouch::replaceWith);
        input.read("CraftRun", CraftRun.CODEC).ifPresent(run -> this.craftRun = run);
        input.read("ProductionLoad", ProductionLoad.CODEC).ifPresent(found -> this.load = found);
        this.setCraftTarget(input.getIntOr("CraftAmount", 0), input.getBooleanOr("CraftUnlimited", false));
        input.read("Workstation", BlockPos.CODEC).ifPresent(pos -> this.workstation = pos.immutable());
        input.read("OwnBatch", MachineBatch.CODEC).ifPresent(batch -> this.ownBatch = batch);
    }
}
