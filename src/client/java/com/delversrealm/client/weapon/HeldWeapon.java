package com.delversrealm.client.weapon;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** A weapon with motions of its own in the hands of a player who is about to be drawn, as others see it. {@code item} is null while it has left them, or if there is a {@code lash} instead; {@code other} is what the other hand holds, or null. */
public record HeldWeapon(WeaponRig rig, WeaponRig.Pose pose, ItemStackRenderState item, ItemStackRenderState other, List<Attached> attached, Lash lash) {
	/** Something glowing on the weapon: which of its animations and how far in, in ticks; how far ahead of the grip and towards the cutting edge (in blocks) and how large; {@code tip} if it is where the rig has a bone of its own for it instead. */
	public record Attached(String model, String motion, float time, float ahead, float down, float size, boolean tip) {
		Attached(String model, String motion, float time, float ahead, float down, float size) {
			this(model, motion, time, ahead, down, size, false);
		}

		/** How the flames of the sun greatsword look so long after it was set alight: they grow, then burn on. */
		static Attached flames(float ticks) {
			return ticks < GROWING ? new Attached("sun_flame", "grow", ticks, 0.0f, 0.0f, 1.0f) : new Attached("sun_flame", "burn", ticks - GROWING, 0.0f, 0.0f, 1.0f);
		}

		private static final float GROWING = 16.0f;

		/** From the leading arm: after the weapon, so that it shows through. */
		void submit(PoseStack poseStack, SubmitNodeCollector collector, WeaponRig.Pose pose) {
			poseStack.pushPose();
			poseStack.mulPose(WeaponRig.blocks(pose.weapon()));
			if (tip) {
				poseStack.mulPose(WeaponRig.blocks(pose.flame()));
			}
			poseStack.translate(0.0f, down, -ahead);
			poseStack.scale(size, size, size);
			WeaponEffects.submitOnWeapon(model, motion, time, poseStack, collector);
			poseStack.popPose();
		}
	}

	/** A whip bends, which no item can: a model in its place that moves along with the player. {@code stretch} is how much longer it is than it is made, {@code swims} how much of its motion is that for a swimmer. */
	public record Lash(String motion, float time, float swims, float stretch, boolean left, boolean glint) {
		void submit(PoseStack poseStack, SubmitNodeCollector collector, WeaponRig.Pose pose, int light, int outline) {
			poseStack.pushPose();
			poseStack.mulPose(WeaponRig.blocks(pose.weapon()));
			poseStack.scale(left ? -1.0f : 1.0f, 1.0f, stretch);
			WeaponEffects.submitLash("verdant_whip_body", motion, time, swims, glint, poseStack, collector, light, outline);
			poseStack.popPose();
		}
	}

	public static final RenderStateDataKey<HeldWeapon> KEY = RenderStateDataKey.create(() -> "delversrealm:held_weapon");

	/** Puts the player's model (or armour, which is posed the same way) into the pose, after the game has posed it. */
	public void apply(HumanoidModel<?> model, HumanoidRenderState state) {
		Matrix4f bend = new Matrix4f();
		if (state.isCrouching) {
			bend.translate(0.0f, 3.2f, 0.0f).rotateX(0.5f);
		}
		set(model.body, new Matrix4f(bend).mul(pose.body()));
		set(model.rightArm, new Matrix4f(bend).mul(pose.rightArm()));
		set(model.leftArm, new Matrix4f(bend).mul(pose.leftArm()));

		// the head goes along with the body, but goes on looking where the player looks
		Matrix4f look = new Matrix4f().rotationZYX(model.head.zRot, model.head.yRot, model.head.xRot);
		if (pose.swims() > 0.0f) {
			// but for swimmers, whose motions raise the head themselves
			float share = (1.0f - pose.swims()) * Mth.DEG_TO_RAD;
			look = new Matrix4f().rotationZYX(0.0f, state.yRot * share, state.xRot * share);
		}
		Vector3f neck = new Matrix4f(bend).mul(pose.head()).getTranslation(new Vector3f());
		set(model.head, look.mul(new Matrix4f(pose.head()).setTranslation(0.0f, 0.0f, 0.0f)));
		model.head.setPos(neck.x, neck.y + (state.isCrouching ? 1.0f : 0.0f), neck.z);

		if (pose.legs() > 0.0f && !state.isPassenger && (pose.whole() || !state.isCrouching)) {
			// lunges, unless the legs are busy walking
			float share = pose.whole() ? 1.0f : 1.0f - Mth.clamp(state.walkAnimationSpeed * 1.5f, 0.0f, 1.0f);
			share = pose.legs() * Mth.lerp(pose.swims(), share, 1.0f);
			blend(model.rightLeg, pose.rightLeg(), share);
			blend(model.leftLeg, pose.leftLeg(), share);
		}
	}

	/** What {@code rotationZYX} makes that turn of. Of somebody turned right to the side only the sum of two of the angles is known, so one of them is 0 then. */
	public static Vector3f angles(Matrix4f turn) {
		if (Math.abs(turn.m02()) > 0.99999f) {
			float side = -Math.signum(turn.m02());
			return new Vector3f((float) Math.atan2(side * turn.m10(), turn.m11()), side * Mth.HALF_PI, 0.0f);
		}
		return turn.getEulerAnglesZYX(new Vector3f());
	}

	private static void set(ModelPart part, Matrix4f pose) {
		Vector3f at = pose.getTranslation(new Vector3f());
		Vector3f turn = angles(pose);
		part.setPos(at.x, at.y, at.z);
		part.setRotation(turn.x, turn.y, turn.z);
	}

	private static void blend(ModelPart part, Matrix4f pose, float share) {
		Vector3f at = pose.getTranslation(new Vector3f());
		Vector3f turn = angles(pose);
		part.setPos(Mth.lerp(share, part.x, at.x), Mth.lerp(share, part.y, at.y), Mth.lerp(share, part.z, at.z));
		part.setRotation(Mth.lerp(share, part.xRot, turn.x), Mth.lerp(share, part.yRot, turn.y), Mth.lerp(share, part.zRot, turn.z));
	}

	/** Draws the weapon, starting from the leading arm. */
	public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, int outline) {
		if (lash != null) {
			lash.submit(poseStack, collector, pose, light, outline);
		}
		if (item == null) {
			return;
		}
		poseStack.pushPose();
		rig.toWeapon(poseStack, pose, false);
		item.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, outline);
		poseStack.popPose();
		attached.forEach(glowing -> glowing.submit(poseStack, collector, pose));
	}

	/** Draws the second weapon, if there is one, starting from the other arm. */
	public void submitOther(PoseStack poseStack, SubmitNodeCollector collector, int light, int outline) {
		if (other != null) {
			rig.toWeapon(poseStack, pose, true);
			other.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, outline);
		}
	}
}
