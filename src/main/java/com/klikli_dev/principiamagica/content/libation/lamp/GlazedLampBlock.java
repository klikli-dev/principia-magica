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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The Glazed Lamp: a small oil lamp imbued from a fired clay lamp with a Glaze core. A right-click switches it on or off. Lit, it
 * lights at level 12 or more, see {@link GlazedLampBlockEntity#lightLevel(Imbuement)}. The light level is a block state, set from the
 * imbuement of the placed item, so the emission needs no block-entity lookup. Unlit, it emits no light, see the light level of the block.
 */
public class GlazedLampBlock extends BaseEntityBlock {
    public static final MapCodec<GlazedLampBlock> CODEC = simpleCodec(GlazedLampBlock::new);

    /**
     * The light level the lit lamp emits, 12 to 15.
     */
    public static final IntegerProperty LIGHT = IntegerProperty.create("light", 12, 15);

    /**
     * The spout points north. The shape and the particles at the spout are for that facing.
     */
    private static final VoxelShape SHAPE = Block.box(3.5, 0, 0.5, 12.5, 7, 15);

    public GlazedLampBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(LIGHT, 12).setValue(BlockStateProperties.LIT, true));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIGHT, BlockStateProperties.LIT);
    }

    /**
     * A placed lamp is lit at the light level of its imbuement.
     */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        ItemStack held = context.getItemInHand();
        Imbuement imbuement = Imbuement.of(held.get(DataComponentRegistry.IMBUEMENT.get()));
        return this.defaultBlockState()
                .setValue(LIGHT, GlazedLampBlockEntity.lightLevel(imbuement))
                .setValue(BlockStateProperties.LIT, true);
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
     * An unlit lamp emits no light, a lit one emits its light level.
     */
    public static int emittedLight(BlockState state) {
        return state.getValue(BlockStateProperties.LIT) ? state.getValue(LIGHT) : 0;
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

    /**
     * @return the light the placed item with this imbuement would emit if placed as a lamp; used by tests and the kiln scan helpers.
     */
    public static int lightFor(Imbuement imbuement) {
        return GlazedLampBlockEntity.lightLevel(imbuement);
    }
}
