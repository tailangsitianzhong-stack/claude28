package com.topfive.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.function.Function;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

/** A skeleton that holds itself as it is told to. */
class Skeleton implements Role {
	static BoneModel model;
	private final Bones bones;
	private final Function<Float, Pose> poses;

	Skeleton(Bones bones, Function<Float, Pose> poses) {
		this.bones = bones;
		this.poses = poses;
	}

	Pose pose(float t) {
		return poses.apply(t);
	}

	@Override
	public Vec3 at(float t) {
		Pose pose = pose(t);
		return pose == null ? null : pose.where();
	}

	@Override
	public float shadow() {
		return 0.45f;
	}

	/** From where it stands into the model. */
	static void into(Pose pose, PoseStack poses) {
		poses.translate(0, Pose.HIPS, 0);
		poses.mulPose(Axis.YP.rotationDegrees(180 - pose.yaw()));
		poses.mulPose(Axis.ZP.rotationDegrees(-pose.lean(1)));
		poses.mulPose(Axis.XP.rotationDegrees(-pose.lean(0)));
		poses.mulPose(Axis.YP.rotationDegrees(pose.lean(2)));
		poses.scale(-1, -1, 1);
		poses.translate(0, Pose.HIPS - 1.501f, 0);
	}

	@Override
	public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
		Pose pose = pose(t);
		poses.pushPose();
		into(pose, poses);
		nodes.submitModel(model, pose, poses, bones.skin, light, OverlayTexture.NO_OVERLAY, 0, null);
		wears(t, pose, poses, nodes, light);
		poses.popPose();
	}

	/** What it has on or holds. */
	void wears(float t, Pose pose, PoseStack poses, SubmitNodeCollector nodes, int light) {}
}
