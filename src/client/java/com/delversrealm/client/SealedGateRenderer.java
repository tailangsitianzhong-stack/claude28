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

/** Draws the gate under the throne: it rises, its eye opens, its chains break, and then its doors open and stay so. */
public class SealedGateRenderer extends PropRenderer<SealedGate, SealedGateRenderer.State> {
	public static class State extends EntityRenderState {
		float yaw;
		boolean rises;
		SealedGate.State what = SealedGate.State.SHUT;
		float ticks;
	}

	public SealedGateRenderer(EntityRendererProvider.Context context) {
		super(context, "sealed_gate", geometry -> {
			KeyframeAnimation rise = geometry.animation("rise", (part, channel) -> true);
			KeyframeAnimation idle = geometry.animation("idle", (part, channel) -> true);
			KeyframeAnimation unlock = geometry.animation("unlock", (part, channel) -> true);
			KeyframeAnimation open = geometry.animation("open", (part, channel) -> true);
			return state -> {
				for (String effect : new String[] {"fx_dust", "fx_shard"}) { // animations add to how a part rests
					ModelPart part = geometry.find(effect);
					part.xScale = part.yScale = part.zScale = 1.0f;
				}
				KeyframeAnimation now = switch (state.what) {
					case SHUT -> state.rises ? rise : idle;
					case UNLOCKING -> unlock;
					case OPEN -> open;
				};
				now.apply((long) (state.ticks * 50.0f), 1.0f);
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
		state.rises = gate.risen(partialTick) < 1.0f;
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
		poses.mulPose(Axis.YP.rotationDegrees(180.0f - state.yaw));
		toModel(poses);
		draw(state, poses, collector, true);
		poses.popPose();
		super.submit(state, poses, collector, camera);
	}
}
