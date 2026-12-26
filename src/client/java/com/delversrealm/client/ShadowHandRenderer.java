package com.delversrealm.client;

import com.delversrealm.enemy.ShadowHand;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Draws the shadow that gathers on the floor, and the hand that reaches out of it and closes. */
public class ShadowHandRenderer extends PropRenderer<ShadowHand, ShadowHandRenderer.State> {
	private static final String NAME = "shadow_hand";
	private static final float BEFORE_EYES = 1.1f;
	private static final int LIGHT = 0xC07BFF;

	public static class State extends EntityRenderState {
		/** Ticks since it was marked. */
		float time;
		float yRot;
		/** How far it is drawn from where it is, away from its palm. */
		float behind;
	}

	public ShadowHandRenderer(EntityRendererProvider.Context context) {
		super(context, NAME, geometry -> {
			KeyframeAnimation grasp = geometry.animation("grasp", (part, channel) -> true);
			return state -> grasp.apply((long) ((state.time - ShadowHand.COMES) * 50.0f), 1.0f);
		});
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ShadowHand hand, State state, float partialTick) {
		super.extractRenderState(hand, state, partialTick);
		state.time = hand.tickCount + partialTick;
		state.yRot = hand.getYRot();
		state.behind = 0.0f;
		Minecraft client = Minecraft.getInstance();
		if (client.options.getCameraType().isFirstPerson() && client.getCameraEntity() != null) {
			// whoever it takes would only see the inside of its palm: before their eyes instead
			Vec3 eyes = client.getCameraEntity().getEyePosition(partialTick);
			state.behind = BEFORE_EYES * Mth.clamp((ShadowHand.RADIUS - (float) Math.hypot(eyes.x - hand.getX(), eyes.z - hand.getZ())) / 0.6f, 0.0f, 1.0f);
		}
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		float ripe = Mth.clamp(state.time / ShadowHand.CLOSES, 0.0f, 1.0f);
		float left = Mth.clamp((ShadowHand.COMES + ShadowHand.STAYS - state.time) / 8.0f, 0.0f, 1.0f);
		collector.submitCustomGeometry(poses, LightQuads.TYPE, (pose, buffer) -> {
			Vec3 floor = new Vec3(0.0, 0.05, 0.0);
			LightQuads.ring(pose, buffer, floor, 0.0f, ShadowHand.RADIUS * ripe, LightQuads.shade(0x1A0A2E, 0.85f * left));
			LightQuads.ring(pose, buffer, floor.add(0.0, 0.01, 0.0), ShadowHand.RADIUS - 0.12f, ShadowHand.RADIUS, LightQuads.shade(LIGHT, 0.95f * left));
		});
		if (state.time >= ShadowHand.COMES && state.time < ShadowHand.COMES + ShadowHand.STAYS) { // after its motion it would stand open again
			poses.pushPose();
			poses.mulPose(Axis.YP.rotationDegrees(180.0f - state.yRot));
			poses.translate(0.0f, 0.0f, state.behind);
			toModel(poses);
			draw(state, poses, collector, true);
			poses.popPose();
		}
		super.submit(state, poses, collector, camera);
	}
}
