package com.delversrealm.client.monster;

import com.delversrealm.client.LightQuads;
import com.delversrealm.enemy.VoidMark;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;

/** Draws on the floor what the Void King is about to hit: the edge is there at once, the middle fills until he does. */
public class VoidMarkRenderer extends EntityRenderer<VoidMark, VoidMarkRenderer.State> {
	static final int LIGHT = 0xB04CFF;
	static final int BRIGHT = 0xE9D2FF;
	private static final int SAFE = 0xBFF6FF;
	private static final int DARK = 0x07030F;
	private static final double LINE = 0.18;

	public static class State extends EntityRenderState {
		VoidMark.Shape shape;
		float a;
		float b;
		float c;
		float d;
		float ripe;
		float left;
		float since;
	}

	public VoidMarkRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public boolean shouldRender(VoidMark mark, Frustum frustum, double x, double y, double z) {
		return true;
	}

	@Override
	public void extractRenderState(VoidMark mark, State state, float partialTick) {
		super.extractRenderState(mark, state, partialTick);
		state.shape = mark.shape();
		state.a = mark.a();
		state.b = mark.b();
		state.c = mark.c();
		state.d = mark.d();
		state.ripe = mark.ripe(partialTick);
		state.left = mark.left(partialTick);
		state.since = mark.since(partialTick);
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		collector.submitCustomGeometry(poses, LightQuads.TYPE, (pose, buffer) -> {
			switch (state.shape) {
				case CIRCLE -> circle(pose, buffer, state.a, state.ripe, state.left);
				case SECTOR -> sector(pose, buffer, state);
				case BAND -> band(pose, buffer, state);
				case CRACK -> crack(pose, buffer, state);
				case WAVE -> wave(pose, buffer, state);
				case SAFE -> safe(pose, buffer, state);
				case WALL -> dark(pose, buffer, state);
			}
		});
		super.submit(state, poses, collector, camera);
	}

	static void circle(PoseStack.Pose pose, VertexConsumer buffer, float radius, float ripe, float left) {
		LightQuads.ring(pose, buffer, new Vec3(0.0, 0.05, 0.0), 0.0, radius, LightQuads.shade(LIGHT, 0.22f * left));
		LightQuads.ring(pose, buffer, new Vec3(0.0, 0.07, 0.0), 0.0, radius * ripe, LightQuads.shade(LIGHT, 0.4f * left));
		LightQuads.ring(pose, buffer, new Vec3(0.0, 0.09, 0.0), radius - LINE, radius, LightQuads.shade(BRIGHT, 0.9f * left));
	}

	private static void sector(PoseStack.Pose pose, VertexConsumer buffer, State state) {
		int pieces = 34;
		double full = state.ripe * pieces;
		for (int i = 0; i < pieces; i++) {
			Vec3 one = way(state.c + (state.d - state.c) * i / pieces);
			Vec3 two = way(state.c + (state.d - state.c) * (i + 1) / pieces);
			int inside = LightQuads.shade(LIGHT, (i < full ? 0.5f : 0.2f) * state.left);
			int edge = LightQuads.shade(BRIGHT, 0.9f * state.left);
			LightQuads.light(pose, buffer, up(one, state.a, 0.05), up(two, state.a, 0.05), up(two, state.b, 0.05), up(one, state.b, 0.05), inside, inside);
			LightQuads.light(pose, buffer, up(one, state.a, 0.08), up(two, state.a, 0.08), up(two, state.a + LINE, 0.08), up(one, state.a + LINE, 0.08), edge, edge);
		}
	}

	private static Vec3 way(double degrees) {
		return new Vec3(Math.sin(Math.toRadians(degrees)), 0.0, -Math.cos(Math.toRadians(degrees)));
	}

	private static Vec3 up(Vec3 way, double far, double up) {
		return way.scale(far).add(0.0, up, 0.0);
	}

	private static void band(PoseStack.Pose pose, VertexConsumer buffer, State state) {
		int inside = LightQuads.shade(LIGHT, 0.2f * state.left);
		int filled = LightQuads.shade(LIGHT, 0.4f * state.left);
		int edge = LightQuads.shade(BRIGHT, 0.9f * state.left);
		strip(pose, buffer, state.a, -state.b, state.b, 0.05, inside);
		strip(pose, buffer, state.a, -state.b * state.ripe, state.b * state.ripe, 0.07, filled);
		strip(pose, buffer, state.a, -state.b, -state.b + LINE, 0.09, edge);
		strip(pose, buffer, state.a, state.b - LINE, state.b, 0.09, edge);
	}

	private static void strip(PoseStack.Pose pose, VertexConsumer buffer, double aside, double from, double to, double up, int colour) {
		LightQuads.light(pose, buffer, new Vec3(-aside, up, from), new Vec3(aside, up, from), new Vec3(aside, up, to), new Vec3(-aside, up, to), colour, colour);
	}

	/** A line on the floor, and then light that breaks out of it, further and further away. */
	private static void crack(PoseStack.Pose pose, VertexConsumer buffer, State state) {
		Vec3 way = way(state.c);
		Vec3 side = new Vec3(-way.z, 0.0, way.x);
		float left = state.since < 0.0f ? 1.0f : Math.max(0.0f, 1.0f - (state.since - (state.b - state.a) / VoidMark.CRACK_FAST) / VoidMark.CRACK_LASTS);
		double wide = VoidMark.CRACK_WIDE;
		flat(pose, buffer, way, side, state.a, state.b, -wide, wide, 0.05, LightQuads.shade(LIGHT, 0.2f * left));
		flat(pose, buffer, way, side, state.a, state.b, -wide * state.ripe, wide * state.ripe, 0.07, LightQuads.shade(LIGHT, 0.4f * left));
		flat(pose, buffer, way, side, state.a, state.b, -wide, -wide + LINE, 0.09, LightQuads.shade(BRIGHT, 0.8f * left));
		flat(pose, buffer, way, side, state.a, state.b, wide - LINE, wide, 0.09, LightQuads.shade(BRIGHT, 0.8f * left));
		if (state.since < 0.0f) {
			return;
		}
		int pieces = (int) Math.ceil((state.b - state.a) / VoidMark.CRACK_FAST);
		for (int i = 0; i < pieces; i++) {
			float age = state.since - i;
			if (age <= 0.0f || age >= VoidMark.CRACK_LASTS) {
				continue;
			}
			double from = state.a + i * VoidMark.CRACK_FAST;
			double to = Math.min(state.b, from + VoidMark.CRACK_FAST);
			float shown = 1.0f - age / VoidMark.CRACK_LASTS;
			double high = 5.0 * Math.min(1.0, age / 2.0) * (0.75 + 0.25 * Math.sin(i * 2.4));
			for (double aside : new double[] {-wide * 0.6, 0.0, wide * 0.6}) {
				Vec3 one = way.scale(from).add(side.scale(aside));
				Vec3 two = way.scale(to).add(side.scale(aside));
				LightQuads.light(pose, buffer, one, one.add(0.0, high, 0.0), two.add(0.0, high, 0.0), two, LightQuads.shade(aside == 0.0 ? BRIGHT : LIGHT, 0.8f * shown), LightQuads.shade(LIGHT, 0.0f));
			}
		}
	}

	private static void flat(PoseStack.Pose pose, VertexConsumer buffer, Vec3 way, Vec3 side, double near, double far, double from, double to, double up, int colour) {
		LightQuads.light(pose, buffer, way.scale(near).add(side.scale(from)).add(0.0, up, 0.0), way.scale(far).add(side.scale(from)).add(0.0, up, 0.0),
				way.scale(far).add(side.scale(to)).add(0.0, up, 0.0), way.scale(near).add(side.scale(to)).add(0.0, up, 0.0), colour, colour);
	}

	/** White, with a pillar of light on it; one that lies has none, and flickers. */
	private static void safe(PoseStack.Pose pose, VertexConsumer buffer, State state) {
		boolean real = state.b > 0.0f;
		float shown = Math.min(1.0f, state.ripe * 8.0f) * state.left;
		if (!real && ((int) (state.ageInTicks / 2.0f) * 7) % 5 < 2) {
			shown *= 0.25f;
		}
		LightQuads.ring(pose, buffer, new Vec3(0.0, 0.11, 0.0), 0.0, state.a, LightQuads.shade(SAFE, 0.55f * shown));
		LightQuads.ring(pose, buffer, new Vec3(0.0, 0.13, 0.0), state.a - 0.25, state.a, LightQuads.shade(0xFFFFFF, 0.95f * shown));
		if (real) {
			int pieces = 28;
			for (int i = 0; i < pieces; i++) {
				Vec3 one = way(360.0 * i / pieces);
				Vec3 two = way(360.0 * (i + 1) / pieces);
				LightQuads.light(pose, buffer, up(one, state.a, 0.0), up(one, state.a, 7.0), up(two, state.a, 7.0), up(two, state.a, 0.0), LightQuads.shade(SAFE, 0.5f * shown), LightQuads.shade(SAFE, 0.0f));
			}
		}
	}

	/** A wall that hardly any light comes through, with wisps that rise in it. */
	private static void dark(PoseStack.Pose pose, VertexConsumer buffer, State state) {
		float high = 18.0f * (state.b > 0.0f ? 1.0f - state.ripe : state.ripe);
		if (high < 0.05f) {
			return;
		}
		int pieces = 60;
		double radius = state.a + 0.25;
		for (int i = 0; i < pieces; i++) {
			Vec3 one = way(360.0 * i / pieces);
			Vec3 two = way(360.0 * (i + 1) / pieces);
			double top = high * (0.86 + 0.14 * Math.sin(i * 1.9 + state.ageInTicks * 0.05));
			LightQuads.light(pose, buffer, up(one, radius, 0.0), up(one, radius, high * 0.45), up(two, radius, high * 0.45), up(two, radius, 0.0), LightQuads.shade(DARK, 0.97f), LightQuads.shade(DARK, 0.9f));
			LightQuads.light(pose, buffer, up(one, radius, high * 0.45), up(one, radius, top), up(two, radius, top), up(two, radius, high * 0.45), LightQuads.shade(DARK, 0.9f), LightQuads.shade(DARK, 0.0f));
			double rises = (state.ageInTicks * 0.012 + i * 0.37) % 1.0;
			double from = rises * high * 0.7;
			Vec3 thin = way(360.0 * (i + 0.12) / pieces);
			float wisp = (float) Math.sin(Math.PI * rises);
			LightQuads.light(pose, buffer, up(one, radius - 0.06, from), up(one, radius - 0.06, from + 2.4), up(thin, radius - 0.06, from + 2.4), up(thin, radius - 0.06, from), LightQuads.shade(LIGHT, 0.75f * wisp), LightQuads.shade(LIGHT, 0.0f));
		}
		LightQuads.ring(pose, buffer, new Vec3(0.0, 0.06, 0.0), state.a - 0.35, state.a, LightQuads.shade(LIGHT, 0.8f * Math.min(1.0f, high / 4.0f)));
	}

	/** A low wall of light: one sees that it can be jumped over. */
	private static void wave(PoseStack.Pose pose, VertexConsumer buffer, State state) {
		double radius = state.a + (state.b - state.a) * state.ripe;
		float shown = Math.min(1.0f, (1.0f - state.ripe) * 4.0f);
		int low = LightQuads.shade(BRIGHT, 0.85f * shown);
		int high = LightQuads.shade(LIGHT, 0.0f);
		int pieces = 48;
		for (int i = 0; i < pieces; i++) {
			Vec3 one = way(360.0 * i / pieces);
			Vec3 two = way(360.0 * (i + 1) / pieces);
			LightQuads.light(pose, buffer, up(one, radius, 0.0), up(one, radius, 0.8), up(two, radius, 0.8), up(two, radius, 0.0), low, high);
		}
		LightQuads.ring(pose, buffer, new Vec3(0.0, 0.06, 0.0), Math.max(0.0, radius - 0.9), radius, LightQuads.shade(LIGHT, 0.6f * shown));
	}
}
