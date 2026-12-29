package com.dreamhouse.client;

import com.dreamhouse.Terrain;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Something somebody has let go of. */
final class Thrown implements Role {
	private final ItemStack what;
	private final float when;
	private final List<Vec3> way = new ArrayList<>();

	Thrown(ItemStack what, double when, Vec3 from, Vec3 fast) {
		this.what = what;
		this.when = (float) when;
		for (int i = 0; i < 200; i++) {
			way.add(from);
			fast = fast.add(0, -0.04, 0);
			from = from.add(fast);
			double floor = Terrain.floor(from.x, from.z, from.y);
			boolean lies = from.y <= floor;
			from = lies ? new Vec3(from.x, floor, from.z) : from;
			fast = lies ? new Vec3(fast.x * 0.588, 0, fast.z * 0.588) : fast.scale(0.98);
		}
	}

	@Override
	public Vec3 at(float t) {
		if (t < when) {
			return null;
		}
		float ticks = Math.min((t - when) * 20, way.size() - 2);
		return way.get((int) ticks).lerp(way.get((int) ticks + 1), ticks - (int) ticks);
	}

	@Override
	public float shadow() {
		return 0.15f;
	}

	@Override
	public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
		float age = (t - when) * 20;
		poses.pushPose();
		poses.translate(0, 0.35f + Mth.sin(age / 10) * 0.1f, 0);
		poses.mulPose(Axis.YP.rotation(age / 20 + 1));
		Hand.item(what, ItemDisplayContext.GROUND).submit(poses, nodes, light, OverlayTexture.NO_OVERLAY, 0);
		poses.popPose();
	}
}
