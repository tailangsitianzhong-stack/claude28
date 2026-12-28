package com.fastest.client;

import com.fastest.Runner;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.object.equipment.ElytraModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Draws Steve and the other people as the script has them, and the wind behind him. */
final class SteveRenderer extends EntityRenderer<Runner, SteveRenderer.State> {
	static final class State extends EntityRenderState {
		private Pose pose;
		private float time;
		private Vec3 off = Vec3.ZERO;
		private Wind wind;
		private Blast blast;
		private Identifier skin;
	}


	/** The game's own wings, spread. */
	private static final class Wings extends Model<Pose> {
		private Wings() {
			super(ElytraModel.createLayer().bakeRoot(), RenderTypes::entityCutout);
		}

		@Override
		public void setupAnim(Pose pose) {
			super.setupAnim(pose);
			for (int side = -1; side <= 1; side += 2) {
				ModelPart wing = root.getChild(side < 0 ? "left_wing" : "right_wing");
				wing.xRot = 20 * Mth.DEG_TO_RAD;
				wing.zRot = 84 * side * Mth.DEG_TO_RAD;
			}
		}
	}

	private final SteveModel model = new SteveModel();
	private final Wings wings = new Wings();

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
		return true; // the scene has decided that already
	}

	@Override
	public void extractRenderState(Runner entity, State state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.pose = Scene.pose(entity, partialTicks);
		state.time = Scene.time(partialTicks);
		if (state.pose != null) {
			Vec3 here = new Vec3(state.x, state.y, state.z);
			state.off = state.pose.at.subtract(here);
			state.wind = state.pose.wind < 0.01f ? null : new Wind(state.time, state.pose, here);
			state.skin = Scene.skin(entity, state.pose);
			state.blast = Scene.isSteve(entity) ? new Blast(state.time, state.pose.at, here) : null;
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
		nodes.submitModel(model, pose, poses, state.skin, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
		if (pose.wings) {
			poses.translate(0, 0, 0.125f);
			nodes.submitModel(wings, pose, poses, Skins.ELYTRA, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
		}
		poses.popPose();
		if (state.blast != null && state.blast.any()) {
			nodes.order(2).submitCustomGeometry(poses, RenderTypes.debugQuads(), (last, buffer) -> state.blast.draw(last, buffer, camera.pos.subtract(state.x, state.y, state.z)));
		}
		if (state.wind != null) {
			Vec3 eye = camera.pos.subtract(state.x, state.y, state.z);
			nodes.order(2).submitCustomGeometry(poses, RenderTypes.debugQuads(), (last, buffer) -> state.wind.draw(last, buffer, eye));
		}
		super.submit(state, poses, nodes, camera);
	}
}
