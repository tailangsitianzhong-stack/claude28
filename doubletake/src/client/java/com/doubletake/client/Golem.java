package com.doubletake.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.function.Function;
import net.minecraft.client.model.animal.golem.IronGolemModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The village's iron golem, as the game has it, only that it can lift one arm alone. */
final class Golem implements Role {
	private static final Identifier SKIN = Identifier.withDefaultNamespace("textures/entity/iron_golem/iron_golem.png");
	private static Model model;

	/** The right arm forward, in degrees. */
	private static final class Model extends IronGolemModel {
		private final ModelPart arm;
		private float lifted;

		private Model(ModelPart root) {
			super(root);
			arm = root.getChild("right_arm");
		}

		@Override
		public void setupAnim(IronGolemRenderState state) {
			super.setupAnim(state);
			arm.xRot -= lifted * Mth.DEG_TO_RAD;
		}
	}

	private final Way way;
	private final Function<Float, Float> lifts;

	Golem(Way way, Function<Float, Float> lifts) {
		this.way = way;
		this.lifts = lifts;
	}

	@Override
	public Vec3 at(float t) {
		return way.at(t).at();
	}

	@Override
	public float shadow() {
		return 0.7f;
	}

	@Override
	public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
		if (model == null) {
			model = new Model(IronGolemModel.createBodyLayer().bakeRoot());
		}
		Way.Now now = way.at(t);
		IronGolemRenderState state = new IronGolemRenderState();
		state.walkAnimationPos = now.legs();
		state.walkAnimationSpeed = now.brisk();
		state.yRot = Mth.clamp(Mth.wrapDegrees(now.head() - now.body()), -45, 45);
		state.xRot = now.pitch();
		model.lifted = lifts.apply(t);
		poses.pushPose();
		poses.mulPose(Axis.YP.rotationDegrees(180 - now.body()));
		if (state.walkAnimationSpeed >= 0.01) {
			poses.mulPose(Axis.ZP.rotationDegrees(6.5f * (Math.abs((state.walkAnimationPos + 6) % 13 - 6.5f) - 3.25f) / 3.25f));
		}
		poses.scale(-1, -1, 1);
		poses.translate(0, -1.501f, 0);
		nodes.submitModel(model, state, poses, SKIN, light, OverlayTexture.NO_OVERLAY, 0, null);
		poses.popPose();
	}
}
