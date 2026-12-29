// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.menu;

import com.klikli_dev.codedefinedgui.api.layout.LayoutMenuView;
import com.klikli_dev.codedefinedgui.api.layout.LayoutSpec;
import com.klikli_dev.codedefinedgui.api.layout.MenuBindingRegistry;
import com.klikli_dev.codedefinedgui.api.layout.MenuLayoutController;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.AxiomItem;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingChecklist;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingJob;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MissingItem;
import com.klikli_dev.principiamagica.registry.MenuRegistry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Golem GUI. Slots: the axiom (the golem's job), the hand (the tool while working, or the carried item), the back (the tool while the
 * golem carries something), the Recipe Tablet (only on the job tab of a crafting golem), then the player inventory. The golem-side slots are
 * only active on the golem tab. The player inventory is always active. The slot classes are in this package: {@link AxiomSlot},
 * {@link GolemCarrySlot}, {@link GolemTabletSlot}.
 */
public class GolemMenu extends AbstractContainerMenu implements LayoutMenuView {

    private static final int AXIOM_SLOT = 0;
    private static final int HAND_SLOT = 1;
    private static final int BACK_SLOT = 2;
    private static final int TABLET_SLOT = 3;
    private static final int PLAYER_SLOT_START = 4;
    private static final int HOTBAR_SLOT_START = PLAYER_SLOT_START + GolemMenuLayout.PLAYER_MAIN_ROWS * GolemMenuLayout.PLAYER_COLUMNS;
    private static final int PLAYER_SLOT_END = HOTBAR_SLOT_START + GolemMenuLayout.PLAYER_COLUMNS;

    private final int golemId;
    private final @Nullable GolemEntity golem;
    private final Player player;
    private final Inventory playerInventory;
    private final Container axiomContainer;
    private final Container carryContainer;
    private final Container tabletContainer;
    private final MenuLayoutController layoutController = new MenuLayoutController(this);
    private GolemMenuTab activeTab = GolemMenuTab.GOLEM;
    private @Nullable SharedSnapshot sharedSent;
    private @Nullable Optional<CraftingChecklist> checklistSent;
    private @Nullable List<MissingItem> missingSent;

    public GolemMenu(int containerId, Inventory playerInventory, int golemId) {
        super(MenuRegistry.GOLEM.get(), containerId);
        this.golemId = golemId;
        this.player = playerInventory.player;
        this.playerInventory = playerInventory;

        Entity entity = playerInventory.player.level().getEntity(golemId);
        this.golem = entity instanceof GolemEntity found ? found : null;
        this.axiomContainer = this.golem != null ? new AxiomContainer(this.golem, this.player) : new SimpleContainer(1);
        this.carryContainer = this.golem != null ? new GolemCarryContainer(this.golem) : new SimpleContainer(2);
        this.tabletContainer = this.golem != null ? new GolemTabletContainer(this.golem) : new SimpleContainer(1);

        this.layoutController.bind();
    }

    public int getGolemId() {
        return this.golemId;
    }

    /**
     * What the menu last sent about the golem's shared storage: the storage and its revision.
     *
     * @param storage  the shared storage, if the golem is a member
     * @param revision the revision of that storage, 0 if the golem is not a member
     */
    public record SharedSnapshot(Optional<UUID> storage, long revision) {
    }

    /**
     * @return the golem's shared storage and its current revision
     */
    public static SharedSnapshot sharedSnapshot(GolemEntity golem, ServerLevel level) {
        Optional<UUID> storage = golem.sharedStorage();
        return new SharedSnapshot(storage, storage.isPresent() ? golem.sharedRevision(level) : 0L);
    }

    /**
     * @return whether the client must be sent the golem's workplace again: the first time, and whenever the storage or its revision changed.
     * Edits through any member bump the revision, so the menu of every member is kept up to date.
     */
    public static boolean sharedSyncNeeded(@Nullable SharedSnapshot sent, SharedSnapshot now) {
        return !now.equals(sent);
    }

    /**
     * Sends the golem's workplace to the player when the golem's shared storage changed, so the open menu shows the current links and members.
     * Costs one lookup per tick, and a sync only when something changed.
     */
    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (this.golem != null && this.player instanceof ServerPlayer serverPlayer && this.golem.level() instanceof ServerLevel level) {
            SharedSnapshot now = sharedSnapshot(this.golem, level);
            boolean needSync = sharedSyncNeeded(this.sharedSent, now);
            Optional<CraftingChecklist> checklistNow = null;
            List<MissingItem> missingNow = null;
            if (needSync || serverPlayer.tickCount % 10 == 0 || this.checklistSent == null) {
                checklistNow = this.golem.getJob().filter(job -> job instanceof CraftingJob)
                        .map(job -> CraftingChecklist.evaluate(level, this.golem));
                missingNow = this.golem.getMissingItems();
                if (!checklistNow.equals(this.checklistSent) || !MissingItem.sameList(missingNow, this.missingSent)) {
                    needSync = true;
                }
            }
            if (needSync) {
                this.sharedSent = now;
                if (checklistNow == null) {
                    checklistNow = this.golem.getJob().filter(job -> job instanceof CraftingJob)
                            .map(job -> CraftingChecklist.evaluate(level, this.golem));
                }
                if (missingNow == null) {
                    missingNow = this.golem.getMissingItems();
                }
                this.checklistSent = checklistNow;
                this.missingSent = missingNow;
                StylusItem.syncWorkplace(serverPlayer, this.golem);
            }
        }
    }

    /**
     * @return the tab shown in the menu. The job tab falls back to the golem tab while the golem has no axiom, so a job tab that was open
     * when the axiom was taken is closed without waiting for the client.
     */
    public GolemMenuTab activeTab() {
        if (this.activeTab == GolemMenuTab.JOB && !this.hasAxiom()) {
            this.activeTab = GolemMenuTab.GOLEM;
        }
        return this.activeTab;
    }

    /**
     * @return true if the golem has an axiom, i.e. a job. The job is part of the golem's synced spec, so the client knows it too.
     */
    public boolean hasAxiom() {
        return this.golem != null && this.golem.getSpec().job().isPresent();
    }

    /**
     * The client sends the tab ordinal as button id whenever the player switches tabs. The server rejects unknown ids and the job tab
     * while the golem has no axiom.
     */
    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (buttonId < 0 || buttonId >= GolemMenuTab.values().length) {
            return false;
        }

        GolemMenuTab tab = GolemMenuTab.values()[buttonId];
        if (tab == GolemMenuTab.JOB && !this.hasAxiom()) {
            return false;
        }

        this.activeTab = tab;
        return true;
    }

    /**
     * Ignores clicks on slots that are not active or while the golem is out of reach, so neither can be used from the server either.
     */
    @Override
    public void clicked(int slotIndex, int buttonNum, ContainerInput containerInput, Player player) {
        if (slotIndex >= 0 && slotIndex < this.slots.size() && (!this.slots.get(slotIndex).isActive() || !this.stillValid(player))) {
            return;
        }

        super.clicked(slotIndex, buttonNum, containerInput, player);
    }

    /**
     * @return true if the golem-side slots (axiom, hand and back) are shown and usable.
     */
    boolean isGolemSideActive() {
        return this.activeTab() == GolemMenuTab.GOLEM;
    }

    /**
     * @return true if the golem has the crafting job. The job is part of the golem's synced spec, so client and server agree.
     */
    public boolean isCraftingJob() {
        return this.golem != null && this.golem.getSpec().job().map(job -> job.value() instanceof CraftingJob).orElse(false);
    }

    /**
     * @return true if the Recipe Tablet slot is shown and usable: only on the job tab of a crafting golem.
     */
    public boolean isTabletSlotActive() {
        return this.activeTab() == GolemMenuTab.JOB && this.isCraftingJob();
    }

    @Override
    public LayoutSpec layoutSpec() {
        return GolemMenuLayout.LAYOUT;
    }

    @Override
    public void registerBindings(MenuBindingRegistry registry) {
        registry.bind("main.axiom", ctx -> this.addSlot(new AxiomSlot(this, this.axiomContainer, 0, ctx.node().x(), ctx.node().y())));
        registry.bind("main.hand", ctx -> this.addSlot(new GolemCarrySlot(this, this.carryContainer, GolemCarryContainer.HAND, ctx.node().x(), ctx.node().y())));
        registry.bind("main.back", ctx -> this.addSlot(new GolemCarrySlot(this, this.carryContainer, GolemCarryContainer.BACK, ctx.node().x(), ctx.node().y())));
        registry.bind("main.tablet", ctx -> this.addSlot(new GolemTabletSlot(this, this.tabletContainer, ctx.node().x(), ctx.node().y())));

        for (int i = 0; i < GolemMenuLayout.PLAYER_MAIN_ROWS * GolemMenuLayout.PLAYER_COLUMNS; i++) {
            int slot = i + GolemMenuLayout.PLAYER_COLUMNS;
            registry.bind("player.slot_" + slot, ctx -> this.addSlot(new Slot(this.playerInventory, slot, ctx.node().x(), ctx.node().y())));
        }

        for (int column = 0; column < GolemMenuLayout.PLAYER_COLUMNS; column++) {
            int slot = column;
            registry.bind("player.hotbar_" + column, ctx -> this.addSlot(new Slot(this.playerInventory, slot, ctx.node().x(), ctx.node().y())));
        }
    }

    /**
     * @return the axiom slot, which holds the golem's job
     */
    public Slot axiomSlot() {
        return this.slots.get(AXIOM_SLOT);
    }

    /**
     * @return the hand slot, the tool while working or the carried item
     */
    public Slot handSlot() {
        return this.slots.get(HAND_SLOT);
    }

    /**
     * @return the back slot, the tool while the golem carries something
     */
    public Slot backSlot() {
        return this.slots.get(BACK_SLOT);
    }

    /**
     * @return the golem's Recipe Tablet slot, active only on the job tab of a crafting golem
     */
    public Slot tabletSlot() {
        return this.slots.get(TABLET_SLOT);
    }

    /**
     * @return true if the player may give the golem this tablet: the golem is theirs, it has the crafting job, and the stack is a Recipe Tablet
     */
    boolean canPlaceTablet(ItemStack stack) {
        return this.golem != null
                && this.golem.isAlive()
                && this.player.getUUID().equals(this.golem.getOwnerUUID())
                && this.isCraftingJob()
                && stack.getItem() instanceof RecipeTabletItem;
    }

    /**
     * @return all player inventory and hotbar slots
     */
    public List<Slot> playerSlots() {
        return this.slots.subList(PLAYER_SLOT_START, PLAYER_SLOT_END);
    }

    boolean isAxiom(ItemStack stack) {
        return AxiomItem.jobOf(stack).isPresent();
    }

    boolean canPlaceAxiom(ItemStack stack) {
        return this.golem != null
                && this.golem.isAlive()
                && this.player.getUUID().equals(this.golem.getOwnerUUID())
                && this.isAxiom(stack);
    }

    /**
     * The back accepts any tool, the job's tool or not, with or without a job. A tool that is not the job's tool stays on the back and is
     * never swapped into the hand for work.
     */
    boolean canPlaceTool(ItemStack stack) {
        return this.golem != null && this.golem.isHeldTool(stack);
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getEntity(this.golemId) instanceof GolemEntity golem
                && golem.isAlive()
                && player.getUUID().equals(golem.getOwnerUUID())
                && golem.distanceToSqr(player) <= GolemCommands.MAX_DISTANCE * GolemCommands.MAX_DISTANCE;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (!slot.hasItem() || !slot.isActive()) {
            return result;
        }

        ItemStack stack = slot.getItem();
        result = stack.copy();

        if (index < PLAYER_SLOT_START) {
            if (!this.moveItemStackTo(stack, PLAYER_SLOT_START, PLAYER_SLOT_END, true)) {
                return ItemStack.EMPTY;
            }
        } else if (!this.moveToGolemSide(stack)) {
            if (index < HOTBAR_SLOT_START) {
                if (!this.moveItemStackTo(stack, HOTBAR_SLOT_START, PLAYER_SLOT_END, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.moveItemStackTo(stack, PLAYER_SLOT_START, HOTBAR_SLOT_START, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }

        if (stack.getCount() == result.getCount()) {
            return ItemStack.EMPTY;
        }

        slot.onTake(player, stack);
        return result;
    }

    /**
     * Moves a stack from the player inventory to the golem side. Vanilla merges into matching stacks without checking the target, so every
     * target is gated here: on the crafting job tab only a Recipe Tablet may move to the tablet slot; on the golem tab axioms go to the axiom
     * slot, tools to hand/back, and other items (not Recipe Tablets) to the hand.
     */
    private boolean moveToGolemSide(ItemStack stack) {
        if (this.isTabletSlotActive()) {
            return this.canPlaceTablet(stack) && this.moveItemStackTo(stack, TABLET_SLOT, TABLET_SLOT + 1, false);
        }

        if (!this.isGolemSideActive()) {
            return false;
        }

        if (stack.getItem() instanceof RecipeTabletItem) {
            return false;
        }

        if (this.canPlaceAxiom(stack) && this.moveItemStackTo(stack, AXIOM_SLOT, AXIOM_SLOT + 1, false)) {
            return true;
        }

        if (this.golem != null && this.golem.isTool(stack)) {
            return this.moveItemStackTo(stack, HAND_SLOT, HAND_SLOT + 1, false)
                    || this.moveItemStackTo(stack, BACK_SLOT, BACK_SLOT + 1, false);
        }

        if (this.canPlaceTool(stack)) {
            return this.moveItemStackTo(stack, BACK_SLOT, BACK_SLOT + 1, false)
                    || this.moveItemStackTo(stack, HAND_SLOT, HAND_SLOT + 1, false);
        }

        return this.moveItemStackTo(stack, HAND_SLOT, HAND_SLOT + 1, false);
    }
}
