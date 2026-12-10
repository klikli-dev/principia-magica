// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.lamp;

import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The Glazed Lamp: a small oil lamp imbued from a fired clay lamp with a Glaze core. It lights at level 12 or more,
 * see {@link GlazedLampBlockEntity#lightLevel(Imbuement)}. The light level is a block state, set from the imbuement of
 * the placed item, so the emission needs no block-entity lookup.
 */
public class GlazedLampBlock extends BaseEntityBlock {
    public static final MapCodec<GlazedLampBlock> CODEC = simpleCodec(GlazedLampBlock::new);

    /**
     * The emitted light level, 12 to 15.
     */
    public static final IntegerProperty LIGHT = IntegerProperty.create("light", 12, 15);

    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 6, 14);

    public GlazedLampBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(LIGHT, 12));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIGHT);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        ItemStack held = context.getItemInHand();
        Imbuement imbuement = Imbuement.of(held.get(DataComponentRegistry.IMBUEMENT.get()));
        return this.defaultBlockState().setValue(LIGHT, GlazedLampBlockEntity.lightLevel(imbuement));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GlazedLampBlockEntity(pos, state);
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

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(6) == 0) {
            double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.2;
            double y = pos.getY() + 0.42;
            double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.2;
            level.addParticle(ParticleTypes.FLAME, x, y, z, 0.0, 0.03, 0.0);
        }
        if (random.nextInt(24) == 0) {
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.55, pos.getZ() + 0.5, 0.0, 0.04, 0.0);
        }
    }

    /**
     * @return the light the placed item with this imbuement would emit if placed as a lamp; used by tests and the kiln scan helpers.
     */
    public static int lightFor(Imbuement imbuement) {
        return GlazedLampBlockEntity.lightLevel(imbuement);
    }
}
