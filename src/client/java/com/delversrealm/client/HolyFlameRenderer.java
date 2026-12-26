package com.delversrealm.client;

import com.delversrealm.dungeon.HolyFlame;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Draws the flame over the head of whoever carries it; they themselves see it at the edge of their sight, as if they held it up. */
public class HolyFlameRenderer extends PropRenderer<HolyFlame, HolyFlameRenderer.State> {
	/** For whoever carries it: how far before their eyes, to the left and below, and how large. */
	private static final double AHEAD = 1.0;
	private static final double LEFT = 0.72;
	private static final double DOWN = 0.62;
	private static final float SMALL = 0.38f;
	/** The colour of the holy fire in the dark. */
	static final int WARM = 0xFFFFDF98;

	public static class State extends EntityRenderState {
		/** Ticks since it began to go out, or -1. */
		float fades;
		float size;
	}

	public HolyFlameRenderer(EntityRendererProvider.Context context) {
		super(context, "holy_flame", geometry -> {
			KeyframeAnimation idle = geometry.animation("idle", (part, channel) -> true);
			KeyframeAnimation fade = geometry.animation("fade", (part, channel) -> true);
			float length = geometry.length("fade") * 20.0f;
			ModelPart flame = geometry.find("fx_flame");
			return state -> {
				flame.xScale = flame.yScale = flame.zScale = 1.0f; // animations add to how a part rests
				if (state.fades >= 0.0f) {
					fade.apply((long) (Math.min(state.fades, length) * 50.0f), 1.0f);
				} else {
					idle.apply((long) (state.ageInTicks * 50.0f), 1.0f);
				}
			};
		});
		this.burns("holy_flame");
	}

	@Override
	protected int tint(State state) {
		return WARM;
	}

	private static boolean isOwn(HolyFlame flame) {
		Minecraft client = Minecraft.getInstance();
		return client.options.getCameraType().isFirstPerson() && flame.carrier() != null && flame.carrier() == client.getCameraEntity();
	}

	@Override
	public boolean shouldRender(HolyFlame flame, Frustum frustum, double x, double y, double z) {
		return isOwn(flame) || super.shouldRender(flame, frustum, x, y, z);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(HolyFlame flame, State state, float partialTick) {
		super.extractRenderState(flame, state, partialTick);
		state.fades = flame.isFading() ? flame.fadingTicks(partialTick) : -1.0f;
		state.size = 1.0f;
		Entity carrier = flame.carrier();
		if (carrier == null) {
			return;
		}
		Vec3 at = HolyFlame.over(carrier.getPosition(partialTick), carrier);
		if (isOwn(flame)) {
			Vec3 ahead = carrier.getViewVector(partialTick);
			Vec3 up = carrier.getUpVector(partialTick);
			at = carrier.getEyePosition(partialTick).add(ahead.scale(AHEAD)).add(up.cross(ahead).scale(LEFT)).subtract(up.scale(DOWN));
			state.size = SMALL;
		}
		state.x = at.x;
		state.y = at.y;
		state.z = at.z;
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		poses.pushPose();
		poses.scale(state.size, state.size, state.size);
		toModel(poses);
		draw(state, poses, collector, true);
		poses.popPose();
		super.submit(state, poses, collector, camera);
	}
}
