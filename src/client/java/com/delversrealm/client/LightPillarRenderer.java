package com.delversrealm.client;

import com.delversrealm.enemy.LightPillar;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;

/** Draws where light is going to fall, a ring that fills from its middle, and then the light itself. */
public class LightPillarRenderer extends EntityRenderer<LightPillar, LightPillarRenderer.State> {
	private static final double TALL = 16.0;

	public static class State extends EntityRenderState {
		int colour;
		float ripe;
		float fallen;
	}

	public LightPillarRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public boolean shouldRender(LightPillar pillar, Frustum frustum, double x, double y, double z) {
		return true;
	}

	@Override
	public void extractRenderState(LightPillar pillar, State state, float partialTick) {
		super.extractRenderState(pillar, state, partialTick);
		state.colour = pillar.hue().colour;
		state.ripe = pillar.ripe(partialTick);
		state.fallen = pillar.fallen(partialTick);
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		collector.submitCustomGeometry(poses, LightQuads.TYPE, (pose, buffer) -> {
			Vec3 floor = new Vec3(0.0, 0.05, 0.0);
			if (state.fallen < 0.0f) {
				LightQuads.ring(pose, buffer, floor, LightPillar.RADIUS - 0.16f, LightPillar.RADIUS, LightQuads.shade(state.colour, 0.95f));
				LightQuads.ring(pose, buffer, floor, 0.0f, (LightPillar.RADIUS - 0.16f) * state.ripe, LightQuads.shade(state.colour, 0.45f));
				return;
			}
			float left = Math.clamp(1.0f - state.fallen / LightPillar.FADES, 0.0f, 1.0f);
			Vec3 top = new Vec3(0.0, TALL, 0.0);
			LightQuads.beam(pose, buffer, floor, top, LightPillar.RADIUS * 0.45 * left, LightQuads.shade(0xFFFFFF, 0.9f * left), LightQuads.shade(0xFFFFFF, 0.0f));
			LightQuads.beam(pose, buffer, floor, top, LightPillar.RADIUS * (0.7 + 0.3 * left), LightQuads.shade(state.colour, 0.6f * left), LightQuads.shade(state.colour, 0.0f));
			LightQuads.ring(pose, buffer, floor, 0.0f, LightPillar.RADIUS, LightQuads.shade(state.colour, 0.8f * left));
		});
		super.submit(state, poses, collector, camera);
	}
}
