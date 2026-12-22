// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.lamp;

import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Glazed Lamp: a small oil lamp imbued from a fired clay lamp with a Glaze core. A right-click switches it on or off. Lit, it
 * gives the light of a torch, {@link #LIGHT_LEVEL}, and needs no fuel. Its extra principles add effects that only work while it is lit:
 * Gleam repels hostile mobs, Ash speeds up alchemy nearby, and an Exalted lamp with Ash also burns undead, see
 * {@link GlazedLampBlockEntity}. Unlit, it emits no light and does none of this.
 */
public class GlazedLampBlock extends BaseEntityBlock {
    public static final MapCodec<GlazedLampBlock> CODEC = simpleCodec(GlazedLampBlock::new);

    /**
     * The light level of the lit lamp, the same as a torch.
     */
    public static final int LIGHT_LEVEL = 14;

    /**
     * The spout points north. The shape and the particles at the spout are for that facing.
     */
    private static final VoxelShape SHAPE = Block.box(3.5, 0, 0.5, 12.5, 7, 15);

    public GlazedLampBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(BlockStateProperties.LIT, true));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.LIT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /**
     * A right-click, with an empty hand, switches the lamp on or off. The lamp keeps its block entity and its imbuement.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        boolean lit = !state.getValue(BlockStateProperties.LIT);
        level.setBlock(pos, state.setValue(BlockStateProperties.LIT, lit), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5F, lit ? 1.0F : 0.8F);
        return InteractionResult.SUCCESS;
    }

    /**
     * An unlit lamp emits no light, a lit one emits {@link #LIGHT_LEVEL}.
     */
    public static int emittedLight(BlockState state) {
        return state.getValue(BlockStateProperties.LIT) ? LIGHT_LEVEL : 0;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GlazedLampBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return LibationUtils.ticker(level, type, BlockEntityTypeRegistry.GLAZED_LAMP.get(), GlazedLampBlockEntity::tick, null);
    }

    /**
     * A creative player does not get the loot drop, so an imbued lamp that is broken by one drops its item here, the
     * way a libation slab does. An unimbued lamp drops nothing here and comes from the loot table in survival.
     */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && player.preventsBlockDrops() && level.getBlockEntity(pos) instanceof GlazedLampBlockEntity lamp) {
            DataComponentMap components = lamp.collectComponents();
            if (!components.isEmpty()) {
                ItemStack stack = new ItemStack(this);
                stack.applyComponents(components);
                ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
                entity.setDefaultPickUpDelay();
                level.addFreshEntity(entity);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /**
     * The stack a pick of the lamp gives, and the stack Jade names the lamp by: the lamp item with the extra principles of the placed
     * lamp, so its name is the name of its type, see {@link LampType}.
     */
    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        ItemStack stack = super.getCloneItemStack(level, pos, state, includeData);
        if (level.getBlockEntity(pos) instanceof GlazedLampBlockEntity lamp) {
            stack.applyComponents(lamp.collectComponents());
        }
        return stack;
    }

    /**
     * The flame and the smoke rise from the tip of the spout, only while the lamp is lit.
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(BlockStateProperties.LIT)) {
            return;
        }
        if (random.nextInt(6) == 0) {
            double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.02;
            level.addParticle(ParticleTypes.FLAME, x, pos.getY() + 0.58, pos.getZ() + 0.08, 0.0, 0.03, 0.0);
        }
        if (random.nextInt(24) == 0) {
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.62, pos.getZ() + 0.08, 0.0, 0.04, 0.0);
        }
    }
}
