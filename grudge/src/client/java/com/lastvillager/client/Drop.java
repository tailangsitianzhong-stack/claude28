package com.lastvillager.client;

import com.lastvillager.Terrain;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** An item on the ground, which has been thrown there. */
final class Drop implements Role {
	private final ItemStack item;
	private final float from;
	private final float to;
	private final Vec3[] way;
	private Vec3 taken;
	private float scale = 1;

	/** From then until then, from there, with a push in blocks a twentieth of a second. */
	Drop(ItemStack item, float from, float to, Vec3 at, double x, double up, double z) {
		this.item = item;
		this.from = from;
		this.to = to;
		way = new Vec3[60];
		Vec3 push = new Vec3(x, up, z);
		for (int i = 0; i < way.length; i++) {
			way[i] = at;
			push = push.add(0, -0.04, 0);
			at = at.add(push);
			double floor = Terrain.floor(at.x, at.z, at.y);
			boolean lies = at.y <= floor;
			if (lies) {
				at = new Vec3(at.x, floor, at.z);
				push = new Vec3(push.x, 0, push.z);
			}
			push = push.multiply(lies ? 0.588 : 0.98, 0.98, lies ? 0.588 : 0.98);
		}
	}

	/** At the end somebody picks it up, who is there. */
	Drop taken(Vec3 by) {
		taken = by;
		return this;
	}

	/** Somewhere the land knows nothing of. */
	Drop floor(double y) {
		for (int i = 0; i < way.length; i++) {
			way[i] = new Vec3(way[i].x, Math.max(way[i].y, y), way[i].z);
		}
		return this;
	}

	Drop scale(double scale) {
		this.scale = (float) scale;
		return this;
	}

	@Override
	public Vec3 at(float t) {
		if (t < from || t >= to) {
			return null;
		}
		if (taken != null && t > to - 0.15f) {
			float part = (t - to + 0.15f) / 0.15f;
			return way[way.length - 1].lerp(taken, part * part);
		}
		float ticks = Math.min((t - from) * 20, way.length - 1.001f);
		int i = (int) ticks;
		return way[i].lerp(way[i + 1], ticks - i);
	}

	@Override
	public float shadow() {
		return 0.15f;
	}

	@Override
	public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
		ItemStackRenderState state = Items.of(item, ItemDisplayContext.GROUND);
		float age = (t - from) * 20;
		float off = (float) (way[0].x * 7 + way[20].z * 13) % 6.28f;
		poses.pushPose();
		poses.translate(0, Mth.sin(age / 10 + off) * 0.1f + 0.1f - (float) state.getModelBoundingBox().minY + 0.0625f, 0);
		poses.mulPose(Axis.YP.rotation(age / 20 + off));
		poses.scale(scale, scale, scale);
		state.submit(poses, nodes, light, OverlayTexture.NO_OVERLAY, 0);
		poses.popPose();
	}
}
