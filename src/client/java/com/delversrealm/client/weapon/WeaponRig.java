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
	private static final Set<String> WHOLE = Set.of("flurry", "fissure", "whirl_start", "whirl", "whirl_throw", "sandstorm", "backstep", "spin_start", "spin_loop", "spin_end", "flame_ring");

	/** What comes before the name of a motion for somebody who lies in the water; the game goes on laying them down, the motion does not. */
	public static final String SWIM = "swim_";
	/** The legs of a swimmer take so many ticks from their own strokes to a motion and back. */
	private static final float LEGS_EASE = 3.0f;

	/** Where everything is at one moment; the weapon relative to the arm that leads it, and what the other arm holds, if anything, relative to that; the flame on the weapon relative to the weapon. {@code legs} is how far the legs go along, {@code swims} how much of it is a swimmer's. */
	public record Pose(Matrix4f body, Matrix4f head, Matrix4f rightArm, Matrix4f leftArm, Matrix4f rightLeg, Matrix4f leftLeg, Matrix4f weapon, Matrix4f other, Matrix4f flame,
			float legs, boolean whole, float swims) {
		/** Partway from this pose ({@code share} 0) to another (1). */
		Pose towards(Pose to, float share) {
			return mixed(to, share, Math.max(legs, to.legs), to.whole);
		}

		/** Partway from this pose, on one's feet, to that of a swimmer. */
		Pose laid(Pose swimmer, float share) {
			// legs that only one of them has are taken from that one
			Pose from = legs == 0.0f ? new Pose(body, head, rightArm, leftArm, swimmer.rightLeg, swimmer.leftLeg, weapon, other, flame, legs, whole, swims) : this;
			Pose to = swimmer.legs == 0.0f ? new Pose(swimmer.body, swimmer.head, swimmer.rightArm, swimmer.leftArm, rightLeg, leftLeg, swimmer.weapon, swimmer.other, swimmer.flame, 0.0f, whole, 1.0f) : swimmer;
			return from.mixed(to, share, legs + (to.legs - legs) * share, whole);
		}

		private Pose mixed(Pose to, float share, float legs, boolean whole) {
			return new Pose(mix(body, to.body, share), mix(head, to.head, share), mix(rightArm, to.rightArm, share), mix(leftArm, to.leftArm, share),
					mix(rightLeg, to.rightLeg, share), mix(leftLeg, to.leftLeg, share), mix(weapon, to.weapon, share), mix(other, to.other, share), mix(flame, to.flame, share), legs, whole, swims + (to.swims - swims) * share);
		}

		private static Matrix4f mix(Matrix4f a, Matrix4f b, float share) {
			Vector3f at = a.getTranslation(new Vector3f()).lerp(b.getTranslation(new Vector3f()), share);
			return new Matrix4f().translationRotate(at, a.getNormalizedRotation(new Quaternionf()).slerp(b.getNormalizedRotation(new Quaternionf()), share));
		}

		/** The same for somebody who leads with the left hand. */
		Pose mirrored() {
			return new Pose(mirror(body), mirror(head), mirror(leftArm), mirror(rightArm), mirror(leftLeg), mirror(rightLeg), mirror(weapon), mirror(other), mirror(flame), legs, whole, swims);
		}

		private static Matrix4f mirror(Matrix4f m) {
			return new Matrix4f().scaling(-1.0f, 1.0f, 1.0f).mul(m).scale(-1.0f, 1.0f, 1.0f);
		}
	}

	private final CompanionGeometry geometry;
	private final Map<String, KeyframeAnimation> motions = new HashMap<>();
	private final Set<String> withLegs = new HashSet<>();
	/** Motions of swimmers whose legs begin or end at rest: what comes before or after leaves them to the game. */
	private final Set<String> legsFromRest = new HashSet<>();
	private final Set<String> legsToRest = new HashSet<>();
	/** The size of the item's model in the hand, and the height in it (in pixels) of the middle of the leading fist. */
	private final float size;
	private final float grip;
	/** Whether both hands are on it, so that there is no room for anything in the other hand. */
	private final boolean twoHanded;
	/** Whether there is a second weapon, in the other hand. */
	private final boolean pair;
	/** Whether there is a bone for a flame that always burns upwards. */
	private final boolean flaming;

	public WeaponRig(String name, float size, float grip, boolean twoHanded) {
		this.twoHanded = twoHanded;
		this.geometry = CompanionGeometry.weapon("motion", name);
		this.size = size;
		this.grip = grip;
		this.pair = geometry.find("weapon_left") != null;
		this.flaming = geometry.find("staff_flame") != null;
		for (String motion : geometry.animations()) {
			motions.put(motion, geometry.animation(motion, (part, channel) -> {
				if (part.endsWith("_leg")) {
					withLegs.add(motion);
				}
				return true;
			}));
			if (motion.startsWith(SWIM) && withLegs.contains(motion)) {
				if (atRest(motion, 0.0f)) {
					legsFromRest.add(motion);
				}
				if (atRest(motion, length(motion) - 0.01f)) {
					legsToRest.add(motion);
				}
			}
		}
	}

	private boolean atRest(String motion, float ticks) {
		geometry.root().getAllParts().forEach(ModelPart::resetPose);
		motions.get(motion).apply((long) (ticks * 50.0f), 1.0f);
		return Math.abs(geometry.find("right_leg").xRot) < 0.02f;
	}

	/** How far the legs go along with a motion so many ticks in. */
	private float legs(String motion, float ticks) {
		if (!withLegs.contains(motion)) {
			return 0.0f;
		}
		float share = 1.0f;
		if (legsFromRest.contains(motion)) {
			share = Math.min(share, ticks / LEGS_EASE);
		}
		if (legsToRest.contains(motion)) {
			share = Math.min(share, (length(motion) - ticks) / LEGS_EASE);
		}
		return Math.max(share, 0.0f);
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
				place(base, "right_leg"), place(base, "left_leg"), place(new Matrix4f(), "weapon"), pair ? place(new Matrix4f(), "weapon_left") : new Matrix4f(),
				flaming ? place(new Matrix4f(), "staff_flame") : new Matrix4f(), legs(motion, Math.max(ticks, 0.0f)),
				WHOLE.contains(motion), motion.startsWith(SWIM) ? 1.0f : 0.0f);
	}

	private Matrix4f place(Matrix4f parent, String name) {
		ModelPart part = geometry.find(name);
		return new Matrix4f(parent).translate(part.x, part.y, part.z).rotateZYX(part.zRot, part.yRot, part.xRot);
	}

	/** From the leading arm, or from the other one, to where an item drawn without a display transform is the weapon: blade forward, one edge down. */
	public void toWeapon(PoseStack poseStack, Pose pose, boolean other) {
		poseStack.mulPose(blocks(other ? pose.other() : pose.weapon()));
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
