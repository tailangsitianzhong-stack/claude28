package com.overbuilt.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** It flies there in a bow, and whoever has thrown it is there too. */
final class Pearl implements Role {
	private final float from;
	private final float to;
	private final Vec3 hand;
	private final Vec3 there;

	Pearl(float from, float to, Vec3 hand, Vec3 there) {
		this.from = from;
		this.to = to;
		this.hand = hand;
		this.there = there;
	}

	@Override
	public Vec3 at(float t) {
		float u = (t - from) / (to - from);
		return u < 0 || u >= 1 ? null : hand.lerp(there, u).add(0, 7 * u * (1 - u), 0);
	}

	@Override
	public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
		poses.pushPose();
		poses.mulPose(camera.orientation);
		Hand.item(new ItemStack(Items.ENDER_PEARL), ItemDisplayContext.GROUND).submit(poses, nodes, light, OverlayTexture.NO_OVERLAY, 0);
		poses.popPose();
	}
}
