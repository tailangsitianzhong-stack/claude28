package com.delversrealm.client.monster;

import com.delversrealm.enemy.GearDisc;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

/** Draws the wheel that the regent has thrown: the very one that is missing on his back meanwhile. */
public class GearDiscRenderer extends EntityRenderer<GearDisc, GearDiscRenderer.State> {
	/** It is larger than on his back, so that it can be seen from afar. */
	private static final float SIZE = 1.5f;

	public static class State extends EntityRenderState {
		float yaw;
		boolean infused;
	}

	private final ModelPart wheel = ThrownPartRenderer.part("clockwork_regent", "gear_2");
	private final RenderType look = ThrownPartRenderer.look("clockwork_regent");
	private final ModelPart sunlitWheel = ThrownPartRenderer.part("sunlit_clockwork_regent", "gear_2");
	private final RenderType sunlitLook = ThrownPartRenderer.look("sunlit_clockwork_regent");

	public GearDiscRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.4f;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(GearDisc disc, State state, float partialTick) {
		super.extractRenderState(disc, state, partialTick);
		state.infused = ThrownPartRenderer.isInfused(disc);
		Vec3 way = disc.getDeltaMovement();
		state.yaw = (float) Math.toDegrees(Math.atan2(-way.z, way.x));
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		poses.pushPose();
		poses.mulPose(Axis.YP.rotationDegrees(state.yaw)); // it rolls towards positive x
		poses.mulPose(Axis.ZP.rotationDegrees(-state.ageInTicks * 55.0f));
		poses.scale(SIZE, SIZE, SIZE);
		collector.submitModelPart(state.infused ? sunlitWheel : wheel, poses, state.infused ? sunlitLook : look, state.lightCoords, OverlayTexture.NO_OVERLAY, null);
		poses.popPose();
		super.submit(state, poses, collector, camera);
	}
}
