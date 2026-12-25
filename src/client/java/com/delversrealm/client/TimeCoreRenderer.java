package com.delversrealm.client;

import com.delversrealm.dungeon.TimeCore;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;

/** Draws the cores that fly around the regent, bright as day; when one is shot it trembles and bursts. */
public class TimeCoreRenderer extends PropRenderer<TimeCore, TimeCoreRenderer.State> {
	public static class State extends EntityRenderState {
		float shot;
	}

	public TimeCoreRenderer(EntityRendererProvider.Context context) {
		super(context, "time_core", geometry -> {
			KeyframeAnimation idle = geometry.animation("idle", (part, channel) -> !part.startsWith("fx_"));
			KeyframeAnimation hit = geometry.animation("hit", (part, channel) -> true);
			return state -> {
				if (state.shot < 0.0f) {
					idle.apply((long) (state.ageInTicks * 50.0f), 1.0f);
				} else {
					geometry.find("fx_burst").xScale = geometry.find("fx_burst").yScale = geometry.find("fx_burst").zScale = 1.0f; // the animation adds to that
					hit.apply((long) (Math.min(state.shot, 11.9f) * 50.0f), 1.0f);
				}
			};
		});
	}

	@Override
	protected int getBlockLightLevel(TimeCore core, BlockPos pos) {
		return 15;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(TimeCore core, State state, float partialTick) {
		super.extractRenderState(core, state, partialTick);
		state.shot = core.shotTicks(partialTick);
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		poses.pushPose();
		toModel(poses);
		draw(state, poses, collector, true);
		poses.popPose();
		super.submit(state, poses, collector, camera);
	}
}
