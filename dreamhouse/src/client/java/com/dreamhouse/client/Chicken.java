package com.dreamhouse.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.animal.chicken.AdultChickenModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.ChickenRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** The one that brings houses down. */
final class Chicken implements Role {
	private static final Identifier SKIN = Identifier.withDefaultNamespace("textures/entity/chicken/chicken_temperate.png");
	private static AdultChickenModel model;
	/** When, where, where to it looks, how much it flaps, how far it nods, how its legs go. */
	private final Keys keys;
	private final double from;

	Chicken(double[]... rows) {
		keys = new Keys(rows);
		from = rows[0][0];
	}

	Vec3 where(float t) {
		return new Vec3(keys.get(t, 1), keys.get(t, 2), keys.get(t, 3));
	}

	@Override
	public Vec3 at(float t) {
		return t < from ? null : where(t);
	}

	@Override
	public float shadow() {
		return 0.3f;
	}

	@Override
	public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
		if (model == null) {
			model = new AdultChickenModel(AdultChickenModel.createBodyLayer().bakeRoot());
		}
		ChickenRenderState state = new ChickenRenderState();
		state.flapSpeed = (float) keys.get(t, 5);
		state.flap = t * 38;
		state.xRot = (float) keys.get(t, 6);
		// it looks around in jerks, as they do
		double jerk = Math.floor(t * 1.9);
		state.yRot = (float) (Math.sin(jerk * 7.3) * 32 * (1 - state.flapSpeed));
		Vec3 now = where(t);
		Vec3 before = where(t - 0.05f);
		state.walkAnimationSpeed = (float) Math.min(1, now.subtract(before).horizontalDistance() * 5) * (1 - state.flapSpeed);
		state.walkAnimationPos = t * 16;
		poses.pushPose();
		poses.mulPose(Axis.YP.rotationDegrees((float) (180 - keys.get(t, 4))));
		poses.scale(-1, -1, 1);
		poses.translate(0, -1.501f, 0);
		nodes.submitModel(model, state, poses, SKIN, light, OverlayTexture.NO_OVERLAY, 0, null);
		poses.popPose();
	}
}
