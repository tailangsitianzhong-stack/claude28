package com.delversrealm.client.monster;

import com.delversrealm.client.LightQuads;
import com.delversrealm.enemy.ShadowHand;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.effects.EvokerFangsModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EvokerFangsRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Draws the shadow that gathers on the floor, and what reaches out of it: jaws of the game, dark, until the hand has a model of its own. */
public class ShadowHandRenderer extends EntityRenderer<ShadowHand, ShadowHandRenderer.State> {
	private static final Identifier FANGS = Identifier.withDefaultNamespace("textures/entity/illager/evoker_fangs.png");
	private static final int DARK = 0xFFB48CF0;
	private static final int LIGHT = 0xC07BFF;
	private static final float SIZE = 1.5f;

	public static class State extends EvokerFangsRenderState {
		/** Ticks since it was marked. */
		float time;
	}

	private final EvokerFangsModel model;

	public ShadowHandRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.model = new EvokerFangsModel(context.bakeLayer(ModelLayers.EVOKER_FANGS));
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
		float out = state.time - ShadowHand.COMES;
		state.biteProgress = out <= 0.0f ? 0.0f : out < ShadowHand.CLOSES - ShadowHand.COMES ? 0.5f * out / (ShadowHand.CLOSES - ShadowHand.COMES)
				: Math.min(1.0f, 0.5f + 0.5f * (out - 6.0f) / (ShadowHand.STAYS - 6.0f));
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
		if (state.biteProgress > 0.0f && state.biteProgress < 1.0f) {
			poses.pushPose();
			poses.mulPose(Axis.YP.rotationDegrees(90.0f - state.yRot));
			poses.scale(-SIZE, -SIZE, SIZE);
			poses.translate(0.0f, -1.501f, 0.0f);
			collector.submitModel(model, state, poses, model.renderType(FANGS), LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(state.lightCoords), 10), LightCoordsUtil.sky(state.lightCoords)), OverlayTexture.NO_OVERLAY, DARK, null, state.outlineColor, null);
			poses.popPose();
		}
		super.submit(state, poses, collector, camera);
	}
}
