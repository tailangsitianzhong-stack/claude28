package com.delversrealm.client.weapon;

import com.delversrealm.client.CompanionGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * How the player's body, arms and weapon move with one weapon. For each motion there is a second one, "_fp", for the
 * player's own view. Matrices are in the space of the game's player model: pixels, y down, front -z, the neck at 0.
 */
public final class WeaponRig {
	/** The rig has its waist here; the game turns the body about the neck. */
	private static final float WAIST = 12.0f;
	/** Motions that take the whole body off the ground or around, where the legs have to go too, even in the middle of a step. */
	private static final Set<String> WHOLE = Set.of("flurry", "fissure", "whirl_start", "whirl", "whirl_throw");

	/** Where everything is at one moment; the weapon relative to the arm that leads it. */
	public record Pose(Matrix4f body, Matrix4f head, Matrix4f rightArm, Matrix4f leftArm, Matrix4f rightLeg, Matrix4f leftLeg, Matrix4f weapon,
			boolean legs, boolean whole) {
		/** Partway from this pose ({@code share} 0) to another (1). */
		Pose towards(Pose to, float share) {
			return new Pose(mix(body, to.body, share), mix(head, to.head, share), mix(rightArm, to.rightArm, share), mix(leftArm, to.leftArm, share),
					mix(rightLeg, to.rightLeg, share), mix(leftLeg, to.leftLeg, share), mix(weapon, to.weapon, share), legs || to.legs, to.whole);
		}

		private static Matrix4f mix(Matrix4f a, Matrix4f b, float share) {
			Vector3f at = a.getTranslation(new Vector3f()).lerp(b.getTranslation(new Vector3f()), share);
			return new Matrix4f().translationRotate(at, a.getNormalizedRotation(new Quaternionf()).slerp(b.getNormalizedRotation(new Quaternionf()), share));
		}

		/** The same for somebody who leads with the left hand. */
		Pose mirrored() {
			return new Pose(mirror(body), mirror(head), mirror(leftArm), mirror(rightArm), mirror(leftLeg), mirror(rightLeg), mirror(weapon), legs, whole);
		}

		private static Matrix4f mirror(Matrix4f m) {
			return new Matrix4f().scaling(-1.0f, 1.0f, 1.0f).mul(m).scale(-1.0f, 1.0f, 1.0f);
		}
	}

	private final CompanionGeometry geometry;
	private final Map<String, KeyframeAnimation> motions = new HashMap<>();
	private final Set<String> withLegs = new HashSet<>();
	/** The size of the item's model in the hand, and the height in it (in pixels) of the middle of the leading fist. */
	private final float size;
	private final float grip;
	/** Whether both hands are on it, so that there is no room for anything in the other hand. */
	private final boolean twoHanded;

	public WeaponRig(String name, float size, float grip, boolean twoHanded) {
		this.twoHanded = twoHanded;
		this.geometry = CompanionGeometry.weapon("motion", name);
		this.size = size;
		this.grip = grip;
		for (String motion : geometry.animations()) {
			motions.put(motion, geometry.animation(motion, (part, channel) -> {
				if (part.endsWith("_leg")) {
					withLegs.add(motion);
				}
				return true;
			}));
		}
	}

	public boolean twoHanded() {
		return twoHanded;
	}

	public boolean has(String motion) {
		return motions.containsKey(motion);
	}

	/** Length of a motion in ticks. */
	public float length(String motion) {
		return geometry.length(motion) * 20.0f;
	}

	public Pose pose(String motion, float ticks) {
		geometry.root().getAllParts().forEach(ModelPart::resetPose);
		motions.get(motion).apply((long) (Math.max(ticks, 0.0f) * 50.0f), 1.0f);
		Matrix4f base = place(new Matrix4f(), "base");
		Matrix4f body = place(base, "body");
		return new Pose(new Matrix4f(body).translate(0.0f, -WAIST, 0.0f), place(body, "head"), place(body, "right_arm"), place(body, "left_arm"),
				place(base, "right_leg"), place(base, "left_leg"), place(new Matrix4f(), "weapon"), withLegs.contains(motion), WHOLE.contains(motion));
	}

	private Matrix4f place(Matrix4f parent, String name) {
		ModelPart part = geometry.find(name);
		return new Matrix4f(parent).translate(part.x, part.y, part.z).rotateZYX(part.zRot, part.yRot, part.xRot);
	}

	/** From the leading arm to where an item drawn without a display transform is the weapon: blade forward, one edge down. */
	public void toWeapon(PoseStack poseStack, Pose pose) {
		poseStack.mulPose(blocks(pose.weapon()));
		placeItem(poseStack);
	}

	/** The same from where it is held, with the front at -z and y down. */
	void placeItem(PoseStack poseStack) {
		poseStack.mulPose(Axis.XP.rotationDegrees(-90.0f));
		poseStack.mulPose(Axis.YP.rotationDegrees(90.0f));
		poseStack.scale(size, size, size);
		poseStack.translate(0.0f, (8.0f - grip) / 16.0f, 0.0f);
	}

	/** The same in blocks, the unit things are drawn in. */
	static Matrix4f blocks(Matrix4f pixels) {
		return new Matrix4f(pixels).setTranslation(pixels.m30() / 16.0f, pixels.m31() / 16.0f, pixels.m32() / 16.0f);
	}
}
