// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.MenuProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * Holds the configuration of a seal, and the display it shows. The display is refreshed on the server every {@link #REFRESH_INTERVAL_TICKS}
 * ticks, because a container can change without a notification to the seal. The display is only sent when it changed.
 * <p>
 * The configuration is saved with the world and is kept on the item when the seal breaks, see {@link #collectImplicitComponents}.
 */
public class SealBlockEntity extends BlockEntity implements MenuProvider {

    /**
     * How often the server checks the support's contents for the display.
     */
    public static final int REFRESH_INTERVAL_TICKS = 10;

    private static final String CONFIG_KEY = "config";
    private static final String DISPLAY_KEY = "display";

    private SealConfig config;
    private SealDisplay display = SealDisplay.EMPTY;
    private int ticksUntilRefresh = 0;

    public SealBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.SEAL.get(), pos, state);
        this.config = SealConfig.defaultOf(SealBlock.kindOf(state));
    }

    /**
     * @return the kind of this seal, which is the kind of its block. The config is always of this kind.
     */
    public SealKind kind() {
        return SealBlock.kindOf(this.getBlockState());
    }

    public SealConfig config() {
        return this.config;
    }

    public SealDisplay display() {
        return this.display;
    }

    /**
     * Replaces the configuration on the server and refreshes the display at once. A config of another kind is refused.
     */
    public void setConfig(SealConfig newConfig) {
        if (newConfig.kind() != this.kind()) {
            return;
        }

        this.config = newConfig;
        this.setChanged();
        this.refreshDisplay();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SealBlockEntity seal) {
        if (--seal.ticksUntilRefresh > 0) {
            return;
        }

        seal.ticksUntilRefresh = REFRESH_INTERVAL_TICKS;
        seal.refreshDisplay();
    }

    /**
     * The item handler behind the seal, or null if there is none or its chunk is not loaded. Seals never load chunks.
     */
    public static @Nullable ResourceHandler<ItemResource> supportHandler(Level level, BlockPos sealPos, BlockState state) {
        BlockPos support = SealBlock.supportPos(state, sealPos);
        if (!level.isLoaded(support)) {
            return null;
        }

        return level.getCapability(Capabilities.Item.BLOCK, support, state.getValue(BlockStateProperties.HORIZONTAL_FACING));
    }

    /**
     * Recomputes the display from the support. If it changed, the seal's block is marked as updated, which sends the display to the
     * clients that track the chunk, see {@link #getUpdatePacket}.
     *
     * @return true if the display changed
     */
    public boolean refreshDisplay() {
        if (this.level == null || this.level.isClientSide()) {
            return false;
        }

        BlockState state = this.getBlockState();
        SealDisplay next = SealDisplay.of(this.config, this.level, supportHandler(this.level, this.worldPosition, state));
        // The more mark and the inverted badge are part of the model, so they are block states. Both are set in one update, and a seal whose
        // display did not change still gets them, so seals placed before a block state existed pick it up at the next refresh.
        BlockState updated = state.setValue(SealBlock.MORE, next.more());
        if (state.hasProperty(SealBlock.INVERTED)) {
            updated = updated.setValue(SealBlock.INVERTED, next.inverted());
        }
        boolean changed = !next.equals(this.display);
        if (!changed && updated == state) {
            return false;
        }

        if (changed) {
            this.display = next;
            this.setChanged();
        }
        // Updating only the clients does not notify neighbours, so the block state is set with the block update.
        if (updated != state) {
            this.level.setBlock(this.worldPosition, updated, Block.UPDATE_CLIENTS);
        }
        if (changed) {
            // Both calls mark the same position, and the chunk collects positions in a set: one change sends one block entity packet per tick,
            // built from the display at that time.
            this.level.sendBlockUpdated(this.worldPosition, updated, updated, Block.UPDATE_CLIENTS);
        }
        return changed;
    }

    /**
     * The settings menu, opened by the stylus. The menu is given the config, so the screen shows it at once.
     */
    /**
     * Opens the settings for the player, the menu's target and config are sent with the open. The caller checks that the player may use the seal.
     */
    public void openSettings(ServerPlayer player) {
        SealTarget target = new SealTarget.Placed(this.worldPosition);
        SealConfig current = this.config();
        player.openMenu(this, buf -> {
            SealTarget.STREAM_CODEC.encode(buf, target);
            SealConfig.STREAM_CODEC.encode(buf, current);
        });
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new SealMenu(containerId, playerInventory, new SealTarget.Placed(this.worldPosition), this.config, this);
    }

    @Override
    public Component getDisplayName() {
        return this.kind().displayName();
    }

    /**
     * Only the display is sent to the clients. The configuration is sent when the menu opens.
     * <p>
     * The display key is always present, even when the display is empty, so the tag is never empty: an empty tag is not sent with the chunk.
     */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        output.store(DISPLAY_KEY, SealDisplay.CODEC, this.display);
        return output.buildResult();
    }

    /**
     * Sent when the display changed, see {@link #refreshDisplay}. The packet carries the same tag as the chunk, so only the display is sent.
     */
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.read(CONFIG_KEY, SealConfig.codecOf(this.kind())).ifPresent(config -> this.config = config);
        input.read(DISPLAY_KEY, SealDisplay.CODEC).ifPresent(display -> this.display = display);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!this.config.equals(SealConfig.defaultOf(this.kind()))) {
            output.store(CONFIG_KEY, SealConfig.codecOf(this.kind()), this.config);
        }
    }

    /**
     * A broken seal keeps its configuration in its item, so placing the item again restores it.
     */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        if (!this.config.equals(SealConfig.defaultOf(this.kind()))) {
            components.set(SealItem.componentOf(this.kind()), this.config);
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        this.config = components.getOrDefault(SealItem.componentOf(this.kind()), SealConfig.defaultOf(this.kind()));
    }
}
