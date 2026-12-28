package com.fastest.client;

import com.fastest.Runner;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

/** Draws Steve as the script has them, and the wind behind them. */
final class SteveRenderer extends EntityRenderer<Runner, SteveRenderer.State> {
	static final class State extends EntityRenderState {
		private Pose pose;
		private float time;
		private Vec3 off = Vec3.ZERO;
		private Wind wind;
	}


	private final SteveModel model = new SteveModel();

	SteveRenderer(EntityRendererProvider.Context context) {
		super(context);
		shadowRadius = 0.45f;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public boolean shouldRender(Runner entity, Frustum culler, double camX, double camY, double camZ) {
		return Scene.steve(entity, 0) != null;
	}

	@Override
	public void extractRenderState(Runner entity, State state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.pose = Scene.steve(entity, partialTicks);
		state.time = Scene.time(partialTicks);
		if (state.pose != null) {
			Vec3 here = new Vec3(state.x, state.y, state.z);
			state.off = state.pose.at.subtract(here);
			state.wind = state.pose.wind < 0.01f ? null : new Wind(state.time, state.pose.windStays, here);
		}
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector nodes, CameraRenderState camera) {
		Pose pose = state.pose;
		if (pose == null) {
			return;
		}
		poses.pushPose();
		poses.translate(state.off.x, state.off.y + Pose.HIPS, state.off.z);
		poses.mulPose(Axis.YP.rotationDegrees(180 - pose.yaw));
		poses.mulPose(Axis.ZP.rotationDegrees(pose.roll));
		poses.mulPose(Axis.XP.rotationDegrees(-pose.lean));
		poses.mulPose(Axis.YP.rotationDegrees(pose.twist));
		poses.scale(-1, -1, 1);
		poses.translate(0, Pose.HIPS, 0);
		poses.scale(0.9375f, 0.9375f, 0.9375f);
		poses.translate(0, -1.501f, 0);
		nodes.submitModel(model, pose, poses, pose.rests ? Skins.REST : Skins.RUNS, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
		poses.popPose();
		if (state.wind != null) {
			Vec3 eye = camera.pos.subtract(state.x, state.y, state.z);
			nodes.order(2).submitCustomGeometry(poses, RenderTypes.debugQuads(), (last, buffer) -> state.wind.draw(last, buffer, eye));
		}
		super.submit(state, poses, nodes, camera);
	}
}
