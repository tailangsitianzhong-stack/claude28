package com.lastvillager.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.animal.golem.IronGolemModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The village's iron golem, as the game draws it. */
final class Golem implements Role {
	private static final Identifier SKIN = picture("iron_golem");
	private static final Identifier[] CRACKS = {picture("iron_golem_crackiness_low"), picture("iron_golem_crackiness_medium"), picture("iron_golem_crackiness_high")};
	private static IronGolemModel model;
	private final Track track;
	private final float[] swings;
	private final float[] hurt;
	private final float dies;

	/** It strikes at some times and is struck at others, and the last one of those is its end. */
	Golem(Track track, float[] swings, float... hurt) {
		this.track = track;
		this.swings = swings;
		this.hurt = hurt;
		dies = hurt[hurt.length - 1];
	}

	static void make() {
		model = new IronGolemModel(IronGolemModel.createBodyLayer().bakeRoot());
	}

	private static Identifier picture(String name) {
		return Identifier.withDefaultNamespace("textures/entity/iron_golem/" + name + ".png");
	}

	@Override
	public Vec3 at(float t) {
		Track.Now now = t >= dies + 1 ? null : track.at(t);
		return now == null ? null : now.at();
	}

	@Override
	public float shadow() {
		return 0.7f;
	}

	@Override
	public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
		Track.Now now = track.at(t);
		IronGolemRenderState state = new IronGolemRenderState();
		state.walkAnimationPos = now.legs();
		state.walkAnimationSpeed = t >= dies ? 0 : now.brisk();
		state.yRot = Mth.clamp(Mth.wrapDegrees(now.headYaw() - now.yaw()), -45, 45);
		state.xRot = now.pitch();
		for (float swing : swings) {
			if (t >= swing && t < swing + 0.5f) {
				state.attackTicksRemaining = 10 - (t - swing) * 20;
			}
		}
		poses.pushPose();
		poses.mulPose(Axis.YP.rotationDegrees(180 - now.yaw()));
		poses.mulPose(Axis.ZP.rotationDegrees(Person.fallen(t - dies)));
		if (state.walkAnimationSpeed >= 0.01) {
			poses.mulPose(Axis.ZP.rotationDegrees(6.5f * (Math.abs((state.walkAnimationPos + 6) % 13 - 6.5f) - 3.25f) / 3.25f));
		}
		poses.scale(-1, -1, 1);
		poses.translate(0, -1.501f, 0);
		int red = Person.red(t, dies, hurt);
		nodes.submitModel(model, state, poses, SKIN, light, red, 0, null);
		int blows = 0;
		for (float when : hurt) {
			blows += t >= when ? 1 : 0;
		}
		int cracks = blows * 4 / hurt.length;
		if (cracks > 0) {
			nodes.order(1).submitModel(model, state, poses, CRACKS[Math.min(cracks, 3) - 1], light, OverlayTexture.NO_OVERLAY, 0, null);
		}
		poses.popPose();
	}
}
