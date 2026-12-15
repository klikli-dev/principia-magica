// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.item.client;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.jspecify.annotations.Nullable;

import java.util.Set;

/**
 * The worn model of the sandals, see {@code SandalsItem}: a closed sandal at the foot instead of the vanilla boots mesh, whose inflated leg cube
 * runs to the hip and whose sole sits under the floor. Per leg there are two boxes and nothing more: a sole at the very bottom of the leg (its
 * bottom face on the floor level, never below it) and a strap over the front of the foot, closed on top at ankle height, leaving the back of the
 * foot open. The rest of the humanoid mesh is emptied with {@link PartDefinition#retainExactParts}, as the vanilla armor meshes do for the feet
 * slot, so only the sandal boxes draw, and they follow the leg part like any armor.
 * <p>
 * Adult, in the leg part's space (pivot at the hip, y down, the leg box is 4 wide, 12 long and 4 deep, front toward -Z): the sole is
 * {@code addBox(-2.5, 11, -3, 5, 1, 5)}, 1 thick with its bottom at the floor and a toe 1 past the leg at the front; the strap is
 * {@code addBox(-2.5, 9, -3, 5, 2, 3)}, its top 3 above the floor over the front 3 of the foot. The left leg mirrors the right, as the vanilla leg
 * does. Baby, in the foot part's space (child of the baby leg part): the sole is {@code addBox(-2.5, 3, -2, 4, 1, 4)} and the strap
 * {@code addBox(-2.5, 2, -2, 4, 1, 2)} of the right foot, and mirrored at x {@code -1.5} for the left foot, whose leg sits half a unit further right.
 * <p>
 * Texture layout on {@code textures/entity/equipment/humanoid/sandals.png} (64x32), both legs sharing the regions, the left leg mirrored: the sole
 * at texOffs (0, 0), 5x1x5: top x 5-10, y 0-5; bottom x 10-15, y 0-5; the four sides at y 5-6 (x 0-5, 5-10, 10-15, 15-20). The strap at texOffs
 * (0, 8), 5x2x3: top x 3-8, y 8-11; bottom x 8-13, y 8-11; sides at y 11-13 (x 0-3, 3-8, 8-11, 11-16). On the baby texture (64x64): the sole at
 * (0, 0), 4x1x4: top x 4-8, y 0-4; bottom x 8-12, y 0-4; sides at y 4-5 (x 0-4, 4-8, 8-12, 12-16). The strap at (0, 8), 4x1x2: top x 2-6, y 8-10;
 * bottom x 6-10, y 8-10; sides at y 10-11 (x 0-2, 2-6, 6-8, 8-12). The placeholder textures fill the sole dark and the strap tan, like the old boots
 * texture had them.
 * <p>
 * Client only. The caller copies the leg part's transform from the vanilla armor model onto these, see
 * {@link IClientItemExtensions#getHumanoidArmorModel}.
 */
public final class SandalsArmor {

    private static final ModelLayerLocation ADULT_LAYER = new ModelLayerLocation(PrincipiaMagica.loc("sandals"), "main");
    private static final ModelLayerLocation BABY_LAYER = new ModelLayerLocation(PrincipiaMagica.loc("sandals_baby"), "main");

    private SandalsArmor() {
    }

    public static void onRegisterLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ADULT_LAYER, SandalsArmor::createAdultLayer);
        event.registerLayerDefinition(BABY_LAYER, SandalsArmor::createBabyLayer);
    }

    public static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new Extensions(), ItemRegistry.SANDALS.get());
    }

    private static LayerDefinition createAdultLayer() {
        return LayerDefinition.create(adultMesh(), 64, 32);
    }

    private static LayerDefinition createBabyLayer() {
        return LayerDefinition.create(babyMesh(), 64, 64);
    }

    /**
     * The adult humanoid mesh of {@link HumanoidModel#createMesh} with the leg boxes replaced by the sandal boxes, emptied down to the legs.
     */
    private static MeshDefinition adultMesh() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-2.5F, 11.0F, -3.0F, 5.0F, 1.0F, 5.0F)
                        .texOffs(0, 8).addBox(-2.5F, 9.0F, -3.0F, 5.0F, 2.0F, 3.0F),
                PartPose.offset(-1.9F, 12.0F, 0.0F));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().mirror()
                        .texOffs(0, 0).addBox(-2.5F, 11.0F, -3.0F, 5.0F, 1.0F, 5.0F)
                        .texOffs(0, 8).addBox(-2.5F, 9.0F, -3.0F, 5.0F, 2.0F, 3.0F),
                PartPose.offset(1.9F, 12.0F, 0.0F));
        root.retainExactParts(Set.of("left_leg", "right_leg"));
        return mesh;
    }

    /**
     * The baby humanoid mesh, shaped like the vanilla baby armor mesh, with the foot boxes replaced by the sandal boxes and emptied down to the
     * feet. The part names keep the vanilla baby mesh's own, swapped legs included.
     */
    private static MeshDefinition babyMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.5F, -7.0F, -4.5F, 9.0F, 8.0F, 8.0F), PartPose.offset(0.0F, 15.0F, 0.0F));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 17).addBox(-3.0F, -3.0F, -1.5F, 6.0F, 5.0F, 3.0F), PartPose.offset(0.0F, 18.0F, 0.0F));
        root.addOrReplaceChild("waist", CubeListBuilder.create()
                .texOffs(0, 36).addBox(-3.0F, -1.2F, -1.49F, 5.9F, 2.0F, 2.9F), PartPose.offset(0.0F, 19.0F, 0.0F));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(30, 25).addBox(-1.0F, 0.0F, -1.53F, 2.0F, 5.0F, 3.0F), PartPose.offset(-3.5F, 15.5F, 0.0F));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(30, 17).addBox(-1.0F, 0.0F, -1.53F, 2.0F, 5.0F, 3.0F), PartPose.offset(3.5F, 15.5F, 0.0F));
        root.addOrReplaceChild("inner_body", CubeListBuilder.create()
                .texOffs(0, 17).addBox(-3.0F, -3.0F, -1.5F, 6.0F, 5.0F, 3.0F), PartPose.offset(0.0F, 18.0F, 0.0F));
        PartDefinition leftLeg = root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(18, 24).addBox(-2.0F, -0.2F, -2.0F, 3.0F, 4.0F, 3.0F), PartPose.offset(1.5F, 20.0F, 0.5F));
        PartDefinition rightLeg = root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(18, 17).addBox(-1.0F, -0.2F, -2.0F, 3.0F, 4.0F, 3.0F), PartPose.offset(-1.5F, 20.0F, 0.5F));
        leftLeg.addOrReplaceChild("right_foot", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-2.5F, 3.0F, -2.0F, 4.0F, 1.0F, 4.0F)
                        .texOffs(0, 8).addBox(-2.5F, 2.0F, -2.0F, 4.0F, 1.0F, 2.0F),
                PartPose.ZERO);
        rightLeg.addOrReplaceChild("left_foot", CubeListBuilder.create().mirror()
                        .texOffs(0, 0).addBox(-1.5F, 3.0F, -2.0F, 4.0F, 1.0F, 4.0F)
                        .texOffs(0, 8).addBox(-1.5F, 2.0F, -2.0F, 4.0F, 1.0F, 2.0F),
                PartPose.ZERO);
        head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.retainExactParts(Set.of("left_foot", "right_foot"));
        return mesh;
    }

    /**
     * Hands out the baked sandal models for the humanoid layers and leaves every other layer with the vanilla model.
     */
    private static final class Extensions implements IClientItemExtensions {

        private @Nullable HumanoidModel<HumanoidRenderState> adult;
        private @Nullable HumanoidModel<HumanoidRenderState> baby;

        @Override
        public Model getHumanoidArmorModel(ItemStack stack, EquipmentClientInfo.LayerType layerType, Model original) {
            return switch (layerType) {
                case HUMANOID -> {
                    if (this.adult == null) {
                        this.adult = bake(ADULT_LAYER);
                    }
                    yield this.adult;
                }
                case HUMANOID_BABY -> {
                    if (this.baby == null) {
                        this.baby = bake(BABY_LAYER);
                    }
                    yield this.baby;
                }
                default -> original;
            };
        }

        private static HumanoidModel<HumanoidRenderState> bake(ModelLayerLocation layer) {
            return new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(layer));
        }
    }
}
