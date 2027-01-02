// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.world;

import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * The Travel Anchor: a low alabaster plinth with a lapis core and brass ring. Standing on it lets a player teleport
 * to another anchor by aiming and jumping or right-clicking, or by choosing one from the Shift+Right-Click screen. The
 * Lens of Passage (Solar, Anchor Step) teleports between anchors from anywhere.
 * <p>
 * The anchor has no block entity: its custom name lives in the dimension's {@link PassageAnchorData}, so the block can
 * stay a plain immovable block while unloaded anchors remain selectable.
 */
public class PassageAnchorBlock extends Block {

    public static final MapCodec<PassageAnchorBlock> CODEC = simpleCodec(PassageAnchorBlock::new);

    /**
     * The top of the plinth collision shape in blocks, where a player stands.
     */
    public static final float TOP_HEIGHT = 4.0F / 16.0F;

    /**
     * The plinth's four stacked boxes matching the block model.
     */
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(1.0, 0.0, 1.0, 15.0, 2.0, 15.0),
            Block.box(2.0, 2.0, 2.0, 14.0, 3.0, 14.0),
            Block.box(5.0, 3.0, 5.0, 11.0, 3.5, 11.0),
            Block.box(6.0, 3.5, 6.0, 10.0, 4.0, 10.0)
    );

    public PassageAnchorBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level instanceof ServerLevel serverLevel && !oldState.is(this)) {
            PassageAnchorData.of(serverLevel).addAnchor(serverLevel, pos, "");
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        PassageAnchorData.of(level).removeAnchor(level, pos);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel serverLevel) {
            Component customName = stack.get(DataComponents.CUSTOM_NAME);
            String iconId = PassageAnchorIcon.normalizeId(stack.get(DataComponentRegistry.ANCHOR_ICON.get()));
            Integer storedColor = stack.get(DataComponentRegistry.ANCHOR_COLOR.get());
            int color = storedColor == null ? PassageAnchorColor.DEFAULT : PassageAnchorColor.normalize(storedColor);
            if (customName != null || !PassageAnchorIcon.DEFAULT_ID.equals(iconId) || !PassageAnchorColor.isDefault(color)) {
                String name = customName != null ? customName.getString() : "";
                PassageAnchorData.of(serverLevel).updateAnchor(serverLevel, pos, name, iconId, color);
            }
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            PassageAnchorClientHooks.openEditScreen(pos);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Items.NAME_TAG)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        Component customName = stack.get(DataComponents.CUSTOM_NAME);
        if (customName == null) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel) {
            if (!(player instanceof ServerPlayer serverPlayer)
                    || !StylusBlockProtection.canEditBlock(serverPlayer, serverLevel, pos)) {
                return InteractionResult.FAIL;
            }
            PassageAnchorData.of(serverLevel).renameAnchor(serverLevel, pos, customName.getString());
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.6F, 1.1F);
            if (!player.isCreative()) {
                stack.shrink(1);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = super.getDrops(state, params);
        if (drops.isEmpty()) {
            return drops;
        }
        Vec3 origin = params.getOptionalParameter(LootContextParams.ORIGIN);
        if (origin == null) {
            return drops;
        }
        PassageAnchorData data = PassageAnchorData.of(params.getLevel());
        BlockPos pos = BlockPos.containing(origin);
        String customName = data.customName(pos);
        String iconId = data.icon(pos);
        int color = data.color(pos);
        boolean nonDefaultIcon = !PassageAnchorIcon.DEFAULT_ID.equals(iconId);
        boolean nonDefaultColor = !PassageAnchorColor.isDefault(color);
        if (customName != null || nonDefaultIcon || nonDefaultColor) {
            for (ItemStack drop : drops) {
                if (customName != null) {
                    drop.set(DataComponents.CUSTOM_NAME, Component.literal(customName));
                }
                if (nonDefaultIcon) {
                    drop.set(DataComponentRegistry.ANCHOR_ICON.get(), iconId);
                }
                if (nonDefaultColor) {
                    drop.set(DataComponentRegistry.ANCHOR_COLOR.get(), color);
                }
            }
        }
        return drops;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        // Subtle idle feedback: a slow lapis-blue mote over the core and the odd gold glint from the brass ring.
        if (random.nextFloat() < 0.28F) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double radius = 0.12 + random.nextDouble() * 0.16;
            double x = pos.getX() + 0.5 + Math.cos(angle) * radius;
            double y = pos.getY() + 0.34 + random.nextDouble() * 0.1;
            double z = pos.getZ() + 0.5 + Math.sin(angle) * radius;
            level.addParticle(new DustParticleOptions(StylusLightMode.LUNAR.color(), 0.45F), x, y, z, 0.0, 0.006, 0.0);
        }
        if (random.nextFloat() < 0.08F) {
            double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.45;
            double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.45;
            level.addParticle(new DustParticleOptions(StylusLightMode.SOLAR.color(), 0.4F),
                    x, pos.getY() + 0.32, z, 0.0, 0.004, 0.0);
        }
        if (random.nextFloat() < 0.04F) {
            level.addParticle(ParticleTypes.END_ROD,
                    pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 0.0, 0.004, 0.0);
        }
    }
}
