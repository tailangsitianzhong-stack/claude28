package com.delversrealm.client;

import com.delversrealm.dungeon.SpiritLantern;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;

/** Draws the lanterns of the mist corridor: dark, then "light" once and "lit" from then on. */
public class SpiritLanternRenderer extends PropRenderer<SpiritLantern, SpiritLanternRenderer.State> {
	public static class State extends EntityRenderState {
		float yaw;
		/** Ticks since it was lit, or -1. */
		float lit;
	}

	public SpiritLanternRenderer(EntityRendererProvider.Context context) {
		super(context, "spirit_lantern", geometry -> {
			KeyframeAnimation light = geometry.animation("light", (part, channel) -> true);
			KeyframeAnimation lit = geometry.animation("lit", (part, channel) -> true);
			float length = geometry.length("light") * 20.0f;
			return state -> {
				if (state.lit >= 0.0f) {
					for (String name : new String[] {"fx_flame", "fx_sun", "fx_ring"}) { // animations add to how a part rests
						ModelPart part = geometry.find(name);
						part.xScale = part.yScale = part.zScale = 1.0f;
					}
				}
				if (state.lit >= length) {
					lit.apply((long) ((state.lit - length) * 50.0f), 1.0f);
				} else if (state.lit >= 0.0f) {
					light.apply((long) (state.lit * 50.0f), 1.0f);
				}
			};
		});
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(SpiritLantern lantern, State state, float partialTick) {
		super.extractRenderState(lantern, state, partialTick);
		state.yaw = lantern.getYRot();
		state.lit = lantern.isLit() ? lantern.litTicks(partialTick) : -1.0f;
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
