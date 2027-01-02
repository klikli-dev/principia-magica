// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusItem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Captures the real rendered position of the Casting Stylus lens from the same item transform the item is drawn with:
 * the first-person hand pass and the third-person held item layer. The capture hook runs inside the item render state
 * after the display transform has been applied, so FOV, view bobbing, use pose, off-hand, left-handedness and
 * third-person arm poses all come out right without hand-tuned screen offsets.
 */
public final class StylusLensTracker {

    // Lens centre in the 16x16 stylus atlas (pixel 13, 2.5 from the top-left), mapped to the unit item model.
    private static final float LENS_MODEL_X = 13.0F / 16.0F;
    private static final float LENS_MODEL_Y = 1.0F - 2.5F / 16.0F;
    private static final float LENS_MODEL_Z = 0.5F;

    private enum Kind {
        NONE,
        FIRST_PERSON,
        THIRD_PERSON
    }

    private static final class Capture {
        Kind kind = Kind.NONE;
        boolean left;
        int entityId;
        final Vector3f lens = new Vector3f();
        final Quaternionf invRotation = new Quaternionf();
    }

    private static final ThreadLocal<Capture> CAPTURE = ThreadLocal.withInitial(Capture::new);
    private static final Vector3f SCRATCH = new Vector3f();

    private static final Vector3f FIRST_PERSON_RIGHT_VIEW = new Vector3f();
    private static final Vector3f FIRST_PERSON_LEFT_VIEW = new Vector3f();
    private static boolean firstPersonRightValid;
    private static boolean firstPersonLeftValid;
    private static final Map<Long, Vector3f> THIRD_PERSON = new ConcurrentHashMap<>();

    private StylusLensTracker() {
    }

    public static void beginFirstPerson(boolean leftHand) {
        Capture capture = CAPTURE.get();
        capture.kind = Kind.FIRST_PERSON;
        capture.left = leftHand;
        capture.entityId = -1;
    }

    public static void beginThirdPerson(int entityId, boolean leftHand) {
        Capture capture = CAPTURE.get();
        capture.kind = Kind.THIRD_PERSON;
        capture.left = leftHand;
        capture.entityId = entityId;
    }

    public static void endCapture() {
        CAPTURE.get().kind = Kind.NONE;
    }

    /**
     * Called from the item render state right after the display transform was applied to the pose. The pose is in
     * camera-relative world-aligned coordinates for both first- and third-person rendering paths.
     */
    public static void capture(Matrix4fc pose) {
        Capture capture = CAPTURE.get();
        if (capture.kind == Kind.NONE) {
            return;
        }
        Vector3f lens = capture.lens.set(LENS_MODEL_X, LENS_MODEL_Y, LENS_MODEL_Z).mulPosition(pose);
        if (capture.kind == Kind.FIRST_PERSON) {
            // Store in view space so the world-space origin rotates with the camera without a frame of turning lag.
            Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
            lens.rotate(camera.rotation().conjugate(capture.invRotation));
            if (capture.left) {
                FIRST_PERSON_LEFT_VIEW.set(lens);
                firstPersonLeftValid = true;
            } else {
                FIRST_PERSON_RIGHT_VIEW.set(lens);
                firstPersonRightValid = true;
            }
        } else {
            long key = thirdPersonKey(capture.entityId, capture.left);
            Vector3f stored = THIRD_PERSON.get(key);
            if (stored == null) {
                THIRD_PERSON.put(key, new Vector3f(lens));
            } else {
                stored.set(lens);
            }
        }
    }

    /**
     * @return the local first-person lens origin in camera-relative world coordinates, or null if not captured yet.
     */
    public static @Nullable Vec3 firstPersonLensRelative(Player player, InteractionHand usedHand) {
        HumanoidArm arm = usedHand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        boolean left = arm == HumanoidArm.LEFT;
        if (left ? !firstPersonLeftValid : !firstPersonRightValid) {
            return null;
        }
        Vector3f view = left ? FIRST_PERSON_LEFT_VIEW : FIRST_PERSON_RIGHT_VIEW;
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        SCRATCH.set(view).rotate(camera.rotation());
        return new Vec3(SCRATCH.x, SCRATCH.y, SCRATCH.z);
    }

    /**
     * @return the last captured third-person item lens position in camera-relative world coordinates for the entity
     * and arm, so a stylus in the off hand or a left-handed player uses the matching hand.
     */
    public static @Nullable Vec3 thirdPersonLensRelative(int entityId, boolean leftArm) {
        Vector3f stored = THIRD_PERSON.get(thirdPersonKey(entityId, leftArm));
        return stored == null ? null : new Vec3(stored.x, stored.y, stored.z);
    }

    private static long thirdPersonKey(int entityId, boolean leftArm) {
        return ((long) entityId << 1) | (leftArm ? 1L : 0L);
    }

    public static Vec3 fallbackOrigin(Player player, InteractionHand hand, Vec3 cameraPos) {
        return CastingStylusItem.stylusTip(player, hand).subtract(cameraPos);
    }

    public static void reset() {
        firstPersonRightValid = false;
        firstPersonLeftValid = false;
        THIRD_PERSON.clear();
        CAPTURE.get().kind = Kind.NONE;
    }

}
