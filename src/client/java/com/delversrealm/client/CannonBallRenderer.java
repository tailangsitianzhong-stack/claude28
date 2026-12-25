package com.delversrealm.client;

import com.delversrealm.dungeon.CannonBall;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;

/** Draws what the cannons fire; its place is its middle. */
public class CannonBallRenderer extends PropRenderer<CannonBall, EntityRenderState> {
	private static final float MIDDLE = 0.25f;

	public CannonBallRenderer(EntityRendererProvider.Context context) {
		super(context, "cannonball", geometry -> state -> {});
	}

	@Override
	public EntityRenderState createRenderState() {
		return new EntityRenderState();
	}

	@Override
	public void submit(EntityRenderState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		poses.pushPose();
		poses.mulPose(Axis.XP.rotationDegrees(state.ageInTicks * 25.0f));
		poses.translate(0.0f, -MIDDLE, 0.0f);
		toModel(poses);
		draw(state, poses, collector, true);
		poses.popPose();
		super.submit(state, poses, collector, camera);
	}
}
