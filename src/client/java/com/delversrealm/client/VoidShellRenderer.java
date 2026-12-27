package com.delversrealm.client;

import com.delversrealm.dungeon.VoidShell;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;

/** Draws what the cannons under the throne fire; the middle of its model lies at its feet. */
public class VoidShellRenderer extends PropRenderer<VoidShell, EntityRenderState> {
	/** It flies far: a little larger it is still seen when it arrives. */
	private static final float SIZE = 1.5f;

	public VoidShellRenderer(EntityRendererProvider.Context context) {
		super(context, "void_shell", geometry -> state -> {});
	}

	@Override
	public EntityRenderState createRenderState() {
		return new EntityRenderState();
	}

	@Override
	public void submit(EntityRenderState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		poses.pushPose();
		poses.mulPose(Axis.XP.rotationDegrees(state.ageInTicks * 25.0f));
		poses.scale(SIZE, SIZE, SIZE);
		toModel(poses);
		draw(state, poses, collector, true);
		poses.popPose();
		super.submit(state, poses, collector, camera);
	}
}
