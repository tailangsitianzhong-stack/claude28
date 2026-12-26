package com.delversrealm.client;

import com.delversrealm.dungeon.FirePlace;
import com.delversrealm.dungeon.FirePlace.Act;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Draws the holy braziers and the stands for their light, and on the floor how far such a stand shines. */
public class FirePlaceRenderer extends PropRenderer<FirePlace, FirePlaceRenderer.State> {
	private static final int LIGHT = 0xFFC860;
	/** Ticks until the light on the floor has its full size, or is gone. */
	private static final float SPREADS = 8.0f;

	public static class State extends EntityRenderState {
		Act act = Act.REST;
		float ticks;
		/** How far it shines, and how much of that is there, from 0 to 1. */
		float radius;
		float shines;
	}

	public FirePlaceRenderer(EntityRendererProvider.Context context, String name) {
		super(context, name, name.equals("light_stand") ? FirePlaceRenderer::stand : FirePlaceRenderer::brazier);
		this.burns(name);
	}

	@Override
	protected int tint(State state) {
		return HolyFlameRenderer.WARM;
	}

	private static KeyframeAnimation animation(CompanionGeometry geometry, String name) {
		return geometry.animation(name, (part, channel) -> true);
	}

	private static void play(KeyframeAnimation animation, float ticks, ModelPart flame) {
		flame.xScale = flame.yScale = flame.zScale = 1.0f; // animations add to how a part rests
		animation.apply((long) (ticks * 50.0f), 1.0f);
	}

	private static Pose<State> stand(CompanionGeometry geometry) {
		KeyframeAnimation light = animation(geometry, "light");
		KeyframeAnimation lit = animation(geometry, "lit");
		KeyframeAnimation douse = animation(geometry, "douse");
		float length = geometry.length("light") * 20.0f;
		float goesOut = geometry.length("douse") * 20.0f;
		ModelPart flame = geometry.find("fx_flame");
		return state -> {
			if (state.act == Act.LIT) {
				play(state.ticks < length ? light : lit, state.ticks < length ? state.ticks : state.ticks - length, flame);
			} else if (state.act == Act.DOUSED && state.ticks < goesOut) {
				play(douse, state.ticks, flame);
			}
		};
	}

	private static Pose<State> brazier(CompanionGeometry geometry) {
		KeyframeAnimation idle = animation(geometry, "idle");
		KeyframeAnimation take = animation(geometry, "take");
		float length = geometry.length("take") * 20.0f;
		ModelPart flame = geometry.find("fx_flame");
		return state -> {
			boolean taken = state.act == Act.TAKEN && state.ticks < length;
			play(taken ? take : idle, taken ? state.ticks : state.ageInTicks, flame);
		};
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(FirePlace place, State state, float partialTick) {
		super.extractRenderState(place, state, partialTick);
		state.act = place.act();
		state.ticks = Math.max(place.ticks(partialTick), 0.0f);
		state.radius = place.radius();
		float done = Mth.clamp(state.ticks / SPREADS, 0.0f, 1.0f);
		state.shines = state.act == Act.LIT ? done : state.act == Act.DOUSED ? 1.0f - done : 0.0f;
		state.lightCoords = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(state.lightCoords), place.isLit() ? 15 : place.isStand() ? 9 : 13), LightCoordsUtil.sky(state.lightCoords)); // it has to be found in the dark
	}

	/** What it lights reaches further than itself. */
	@Override
	protected AABB getBoundingBoxForCulling(FirePlace place) {
		return super.getBoundingBoxForCulling(place).inflate(place.isLit() ? place.radius() : 0.5);
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		poses.pushPose();
		toModel(poses);
		draw(state, poses, collector, true);
		poses.popPose();
		if (state.shines > 0.0f) {
			float radius = state.radius * (0.3f + 0.7f * state.shines);
			float flickers = 1.0f + 0.06f * Mth.sin(state.ageInTicks * 0.5f);
			collector.submitCustomGeometry(poses, LightQuads.TYPE, (pose, buffer) -> {
				Vec3 floor = new Vec3(0.0, 0.03, 0.0);
				int inside = LightQuads.shade(LIGHT, 0.10f * state.shines * flickers);
				LightQuads.ring(pose, buffer, floor, 0.0f, radius, inside);
				LightQuads.ring(pose, buffer, floor.add(0.0, 0.01, 0.0), radius - 0.12f, radius, LightQuads.shade(LIGHT, 0.65f * state.shines * flickers));
			});
		}
		super.submit(state, poses, collector, camera);
	}
}
