package com.delversrealm.client;

import com.delversrealm.dungeon.SealedGate;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;

/** Draws the gate under the throne. Until its own model is there it borrows the doors of fate, as large as it will be. */
public class SealedGateRenderer extends PropRenderer<SealedGate, SealedGateRenderer.State> {
	private static final float SCALE = 7.0f / 3.0f;

	public static class State extends EntityRenderState {
		float yaw;
		float risen;
		SealedGate.State what = SealedGate.State.SHUT;
		float ticks;
	}

	public SealedGateRenderer(EntityRendererProvider.Context context) {
		super(context, "fate_door", geometry -> {
			KeyframeAnimation open = geometry.animation("open", (part, channel) -> true);
			KeyframeAnimation shake = geometry.animation("shake", (part, channel) -> true);
			float shakes = geometry.length("shake") * 20.0f;
			ModelPart seal = geometry.find("fx_seal");
			return state -> {
				if (state.what == SealedGate.State.OPEN) {
					seal.xScale = seal.yScale = seal.zScale = 1.0f;
					open.apply((long) (state.ticks * 50.0f), 1.0f);
				} else if (state.what == SealedGate.State.UNLOCKING) {
					shake.apply((long) (state.ticks % shakes * 50.0f), 1.0f);
				}
			};
		});
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(SealedGate gate, State state, float partialTick) {
		super.extractRenderState(gate, state, partialTick);
		state.yaw = gate.getYRot();
		state.risen = gate.risen(partialTick);
		state.what = gate.state();
		state.ticks = Math.max(gate.ticks(partialTick), 0.0f);
	}

	@Override
	public boolean shouldRender(SealedGate gate, Frustum culler, double camX, double camY, double camZ) {
		return true; // it is wider than the box around it
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		poses.pushPose();
		poses.translate(0.0f, -7.2f * (1.0f - Mth.sin(state.risen * Mth.HALF_PI)), 0.0f);
		poses.mulPose(Axis.YP.rotationDegrees(180.0f - state.yaw));
		poses.scale(SCALE, SCALE, SCALE);
		toModel(poses);
		draw(state, poses, collector, true);
		poses.popPose();
		super.submit(state, poses, collector, camera);
	}
}
