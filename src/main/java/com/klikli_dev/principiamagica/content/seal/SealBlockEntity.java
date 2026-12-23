// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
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

    private SealConfig config = SealConfig.DEFAULT;
    private SealDisplay display = SealDisplay.EMPTY;
    private int ticksUntilRefresh = 0;

    public SealBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.SEAL.get(), pos, state);
    }

    public SealConfig config() {
        return this.config;
    }

    public SealDisplay display() {
        return this.display;
    }

    /**
     * Replaces the configuration on the server and refreshes the display at once.
     */
    public void setConfig(SealConfig newConfig) {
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
     * Recomputes the display from the support, and sends it to the clients if it changed.
     */
    public void refreshDisplay() {
        if (this.level == null || this.level.isClientSide()) {
            return;
        }

        BlockState state = this.getBlockState();
        SealDisplay next = SealDisplay.of(this.config, supportHandler(this.level, this.worldPosition, state));
        if (next.equals(this.display)) {
            return;
        }

        this.display = next;
        this.setChanged();
        // The more mark is part of the model, so it is a block state. Updating only the clients does not notify neighbours.
        BlockState updated = state.setValue(SealBlock.MORE, next.more());
        if (updated != state) {
            this.level.setBlock(this.worldPosition, updated, Block.UPDATE_CLIENTS);
        }
        this.level.sendBlockUpdated(this.worldPosition, updated, updated, Block.UPDATE_CLIENTS);
    }

    /**
     * The settings menu, opened by the stylus. The menu is given the config, so the screen shows it at once.
     */
    /**
     * Opens the settings for the player, the menu's position and config are sent with the open.
     */
    public void openSettings(ServerPlayer player) {
        BlockPos pos = this.worldPosition;
        SealConfig current = this.config();
        player.openMenu(this, buf -> {
            buf.writeBlockPos(pos);
            SealConfig.STREAM_CODEC.encode(buf, current);
        });
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new SealMenu(containerId, playerInventory, this.worldPosition, this.config, this);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.principiamagica.clay_seal");
    }

    /**
     * Only the display is sent to the clients. The configuration is sent when the menu opens.
     */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        output.store(DISPLAY_KEY, SealDisplay.CODEC, this.display);
        return output.buildResult();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.read(CONFIG_KEY, SealConfig.CODEC).ifPresent(config -> this.config = config);
        input.read(DISPLAY_KEY, SealDisplay.CODEC).ifPresent(display -> this.display = display);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!this.config.equals(SealConfig.DEFAULT)) {
            output.store(CONFIG_KEY, SealConfig.CODEC, this.config);
        }
    }

    /**
     * A broken seal keeps its configuration in its item, so placing the item again restores it.
     */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        if (!this.config.equals(SealConfig.DEFAULT)) {
            components.set(DataComponentRegistry.SEAL_CONFIG.get(), this.config);
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        this.config = components.getOrDefault(DataComponentRegistry.SEAL_CONFIG.get(), SealConfig.DEFAULT);
    }
}
