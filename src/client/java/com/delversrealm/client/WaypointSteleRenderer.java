package com.delversrealm.client;

import com.delversrealm.DelversRealm;
import com.delversrealm.dungeon.WaypointStele;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;

/** Draws the steles at the checkpoints: dark at first, then "light" once and "lit" from then on. */
public class WaypointSteleRenderer extends EntityRenderer<WaypointStele, WaypointSteleRenderer.State> {
	private static final String NAME = "waypoint_stele";

	public static class State extends EntityRenderState {
		float yaw;
		/** Ticks since it was lit, or -1. */
		float lit;
	}

	private static class SteleModel extends EntityModel<State> {
		private final KeyframeAnimation light;
		private final KeyframeAnimation lit;
		private final float length;

		SteleModel(boolean glowing) {
			this(CompanionGeometry.wildMonster(NAME, glowing));
		}

		private SteleModel(CompanionGeometry geometry) {
			super(geometry.root(), RenderTypes::entityCutout);
			this.light = geometry.animation("light", (part, channel) -> true);
			this.lit = geometry.animation("lit", (part, channel) -> true);
			this.length = geometry.length("light") * 20.0f;
		}

		@Override
		public void setupAnim(State state) {
			super.setupAnim(state);
			if (state.lit >= length) {
				lit.apply((long) ((state.lit - length) * 50.0f), 1.0f);
			} else if (state.lit >= 0.0f) {
				light.apply((long) (state.lit * 50.0f), 1.0f);
			}
		}
	}

	private final SteleModel stone = new SteleModel(false);
	private final SteleModel glow = new SteleModel(true);
	private final RenderType solid = RenderTypes.entityCutout(DelversRealm.id("textures/entity/monster/" + NAME + ".png"));
	private final RenderType shining = RenderTypes.entityTranslucentEmissive(DelversRealm.id("textures/entity/monster/" + NAME + "_glow.png"));

	public WaypointSteleRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(WaypointStele stele, State state, float partialTick) {
		super.extractRenderState(stele, state, partialTick);
		state.yaw = stele.getYRot();
		state.lit = stele.isLit() ? stele.litTicks(partialTick) : -1.0f;
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		poses.pushPose();
		poses.mulPose(Axis.YP.rotationDegrees(180.0f - state.yaw));
		poses.scale(-1.0f, -1.0f, 1.0f);
		poses.translate(0.0f, -1.501f, 0.0f);
		collector.submitModel(stone, state, poses, solid, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
		if (state.lit >= 0.0f) {
			collector.submitModel(glow, state, poses, shining, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
		}
		poses.popPose();
		super.submit(state, poses, collector, camera);
	}
}
