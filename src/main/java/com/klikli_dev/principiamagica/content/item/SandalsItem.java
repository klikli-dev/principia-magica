// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.item;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.ImbuementStrength;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;

import java.util.EnumMap;
import java.util.Map;

/**
 * Sandals, imbued at the Imbuing Trough from leather boots with a Sap chain. They are leather boots in protection and durability
 * under their own equipment asset, and even unimbued they give {@link #BASE_SPEED} movement speed. The extra principles of their imbuement
 * add more: Sap more speed, Gleam step height and Silt safe fall distance, see {@link #onItemAttributeModifier}.
 */
public class SandalsItem extends Item {

    /**
     * The equipment asset of the sandals, its worn layers are drawn from {@code textures/entity/equipment/humanoid/sandals}. The worn model is not
     * the vanilla boots mesh but a closed sandal at the foot, see the client side in {@code SandalsArmor}.
     */
    public static final ResourceKey<EquipmentAsset> ASSET = ResourceKey.create(EquipmentAssets.ROOT_ID, PrincipiaMagica.loc("sandals"));

    /**
     * Leather in every number, under the sandals' own asset.
     */
    public static final ArmorMaterial MATERIAL = new ArmorMaterial(5, defense(), 15, ArmorMaterials.LEATHER.equipSound(), 0.0F, 0.0F,
            ItemTags.REPAIRS_LEATHER_ARMOR, ASSET);

    public static final double BASE_SPEED = 0.05;
    public static final double SPEED_PER_SAP = 0.05;
    public static final double STEP_HEIGHT_PER_GLEAM = 0.5;
    public static final double STEP_HEIGHT_CAP = 1.5;
    public static final double SAFE_FALL_PER_SILT = 1.5;
    public static final double SAFE_FALL_CAP = 12.0;

    public SandalsItem(Properties properties) {
        super(properties);
    }

    private static Map<ArmorType, Integer> defense() {
        Map<ArmorType, Integer> defense = new EnumMap<>(ArmorType.class);
        defense.put(ArmorType.BOOTS, 1);
        defense.put(ArmorType.LEGGINGS, 2);
        defense.put(ArmorType.CHESTPLATE, 3);
        defense.put(ArmorType.HELMET, 1);
        defense.put(ArmorType.BODY, 3);
        return defense;
    }

    /**
     * The speed of the sandals themselves and of their imbuement. The base speed applies to every pair; the rest scales with the
     * strength of the primal in the imbuement.
     */
    public static void onItemAttributeModifier(ItemAttributeModifierEvent event) {
        if (!event.getItemStack().is(ItemRegistry.SANDALS.get())) {
            return;
        }

        var stack = event.getItemStack();
        event.addModifier(Attributes.MOVEMENT_SPEED,
                new AttributeModifier(PrincipiaMagica.loc("sandals/base_speed"), BASE_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
                EquipmentSlotGroup.FEET);

        int sap = ImbuementStrength.strength(stack, ImbuementStrength.SAP);
        if (sap > 0) {
            event.addModifier(Attributes.MOVEMENT_SPEED,
                    new AttributeModifier(PrincipiaMagica.loc("sandals/sap_speed"), SPEED_PER_SAP * sap, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
                    EquipmentSlotGroup.FEET);
        }

        int gleam = ImbuementStrength.strength(stack, ImbuementStrength.GLEAM);
        if (gleam > 0) {
            event.addModifier(Attributes.STEP_HEIGHT,
                    new AttributeModifier(PrincipiaMagica.loc("sandals/gleam_step"), Math.min(STEP_HEIGHT_PER_GLEAM * gleam, STEP_HEIGHT_CAP),
                            AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.FEET);
        }

        int silt = ImbuementStrength.strength(stack, ImbuementStrength.SILT);
        if (silt > 0) {
            event.addModifier(Attributes.SAFE_FALL_DISTANCE,
                    new AttributeModifier(PrincipiaMagica.loc("sandals/silt_safe_fall"), Math.min(SAFE_FALL_PER_SILT * silt, SAFE_FALL_CAP),
                            AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.FEET);
        }
    }
}
