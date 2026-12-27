package com.delversrealm.client.monster;

import com.delversrealm.DelversRealm;
import com.delversrealm.client.LightQuads;
import com.delversrealm.client.RealmGeometry;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.VoidGiant;
import com.delversrealm.enemy.VoidKing;
import com.delversrealm.enemy.VoidTitan;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Draws the Void King in his pit or on his feet, with those of his seven eyes that are open or shot, and the beam from the one in his face. */
public class VoidKingRenderer<E extends VoidKing> extends MonsterRenderer<E> {
	private static final String NAME = "void_giant";
	private static final int LIGHT = 11;
	private static final int VIOLET = 0x9A3DFF;
	private static final int PALE = 0xE6CCFF;
	private static final int WHITE = 0xFFFFFF;

	/** Degrees the lids of an open eye are turned. */
	private static final float UP = 65.0f;
	private static final float LOW = 45.0f;

	public static class State extends MonsterRenderState {
		final float[] lids = new float[VoidTitan.EYES];
		final boolean[] shot = new boolean[VoidTitan.EYES];
		/** Where his great eye is and whither he aims, while he aims or fires; else null. */
		Vec3 eye;
		Vec3 target;
		float wide;
	}

	private static final class Model extends MonsterModel {
		private final ModelPart[] up = new ModelPart[VoidTitan.EYES];
		private final ModelPart[] low = new ModelPart[VoidTitan.EYES];
		private final ModelPart[] scars = new ModelPart[VoidTitan.EYES];

		Model(RealmGeometry geometry, String form) {
			super(geometry, form);
			for (int i = 0; i < VoidTitan.EYES; i++) {
				up[i] = geometry.find("lid_" + (i + 1) + "_up");
				low[i] = geometry.find("lid_" + (i + 1) + "_low");
				scars[i] = geometry.find("scar_" + (i + 1));
			}
		}

		@Override
		public void setupAnim(MonsterRenderState shown) {
			super.setupAnim(shown);
			State state = (State) shown;
			for (int i = 0; i < VoidTitan.EYES; i++) {
				up[i].xRot -= UP * state.lids[i] * Mth.DEG_TO_RAD;
				low[i].xRot += LOW * state.lids[i] * Mth.DEG_TO_RAD;
				scars[i].visible = state.shot[i];
			}
		}
	}

	/** @param form what the names of his animations begin with, and how far above his feet he stands on what he stands on */
	public VoidKingRenderer(EntityRendererProvider.Context context, String form, double up) {
		super(context, NAME, new Model(RealmGeometry.wildMonster(NAME, false), form), 0.0f, 60.0, VoidKing.SIZE);
		this.glow(DelversRealm.id("textures/entity/monster/" + NAME + "_glow.png"), new Model(RealmGeometry.wildMonster(NAME, true), form), state -> 1.0f);
		this.from(0.0, -up);
	}

	@Override
	public MonsterRenderState createRenderState() {
		return new State();
	}

	/** He is so large that he is lit by himself: otherwise all of him would be as dark as the hole he stands in. */
	@Override
	protected int getBlockLightLevel(E giant, BlockPos pos) {
		return LIGHT;
	}

	@Override
	public void extractRenderState(E giant, MonsterRenderState state, float partialTick) {
		super.extractRenderState(giant, state, partialTick);
		state.gaze = state.action == DungeonMonster.Action.PIT_LASER && giant instanceof VoidGiant sealed ? sealed.gaze(partialTick) : null;
		if (giant instanceof VoidTitan titan) {
			for (int i = 0; i < VoidTitan.EYES; i++) {
				((State) state).lids[i] = titan.lid(i, partialTick);
				((State) state).shot[i] = titan.isEyeShot(i);
			}
			boolean aims = state.action == DungeonMonster.Action.BEAM_AIM || state.action == DungeonMonster.Action.BEAM_FIRE;
			((State) state).target = aims && titan.target().lengthSqr() > 1.0 ? titan.target() : null;
			((State) state).eye = aims ? titan.greatEye(partialTick) : null;
			((State) state).wide = titan.beamWide();
		}
	}

	@Override
	public void submit(MonsterRenderState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submit(state, poses, collector, camera);
		if (((State) state).target != null) {
			collector.submitCustomGeometry(poses, LightQuads.TYPE, (pose, buffer) -> greatLight(pose, buffer, (State) state));
		}
		if (state.gaze == null) {
			return;
		}
		Vec3 end = state.gaze;
		Vec3 eye = VoidGiant.eye(end, state.actionTime);
		float fired = state.actionTime - VoidGiant.LASER_FROM;
		collector.submitCustomGeometry(poses, LightQuads.TYPE, (pose, buffer) -> {
			if (fired < 0.0f) { // where it is going to begin
				LightQuads.beam(pose, buffer, eye, end, 0.07, LightQuads.shade(VIOLET, 0.8f), LightQuads.shade(VIOLET, 0.8f));
				return;
			}
			double wide = Math.min(1.0, 0.4 + fired * 0.3) * (1.0 + 0.06 * Math.sin(state.ageInTicks * 2.1));
			LightQuads.beam(pose, buffer, eye, end, 0.5 * wide, LightQuads.shade(WHITE, 1.0f), LightQuads.shade(WHITE, 1.0f));
			LightQuads.beam(pose, buffer, eye, end, 0.9 * wide, LightQuads.shade(PALE, 0.55f), LightQuads.shade(PALE, 0.55f));
			LightQuads.beam(pose, buffer, eye, end, 1.35 * wide, LightQuads.shade(VIOLET, 0.4f), LightQuads.shade(VIOLET, 0.4f));
			LightQuads.ring(pose, buffer, end.add(0.0, 0.12, 0.0), 0.0, 2.2 * wide, LightQuads.shade(PALE, 0.6f));
			LightQuads.ring(pose, buffer, end.add(0.0, 0.10, 0.0), 2.2 * wide, 3.0 * wide, LightQuads.shade(VIOLET, 0.45f));
		});
	}

	/** What he aims at, and then the light itself. */
	private static void greatLight(PoseStack.Pose pose, VertexConsumer buffer, State state) {
		VoidTitan.Way way = VoidTitan.way(state.target);
		Vec3 along = way.to().subtract(way.from()).normalize();
		Vec3 side = new Vec3(-along.z, 0.0, along.x);
		float time = state.actionTime;
		if (state.action == DungeonMonster.Action.BEAM_AIM) {
			float left = VoidTitan.aims(state.wide) - time;
			boolean locked = left <= VoidTitan.locks(state.wide);
			float ripe = Mth.clamp(1.0f - left / VoidTitan.aims(state.wide), 0.0f, 1.0f);
			float beat = locked ? 0.75f + 0.25f * Mth.sin(time * 1.9f) : 1.0f;
			band(pose, buffer, way, side, -state.wide, state.wide, 0.06, LightQuads.shade(locked ? PALE : VIOLET, (locked ? 0.45f : 0.22f) * beat));
			band(pose, buffer, way, side, -state.wide * ripe, state.wide * ripe, 0.08, LightQuads.shade(VIOLET, 0.3f));
			for (int s = -1; s <= 1; s += 2) {
				band(pose, buffer, way, side, s * state.wide - 0.18, s * state.wide + 0.18, 0.1, LightQuads.shade(locked ? WHITE : PALE, 0.9f));
			}
			Vec3 end = state.target.length() < way.from().length() ? way.from() : state.target;
			LightQuads.beam(pose, buffer, state.eye, end, locked ? 0.3 : 0.12, LightQuads.shade(PALE, 0.9f), LightQuads.shade(VIOLET, 0.7f));
			for (int i = 0; i < 6; i++) { // light is drawn into the eye
				float t = (time * 0.06f + i / 6.0f) % 1.0f;
				double angle = i * 2.4 + time * 0.05;
				Vec3 off = new Vec3(Math.cos(angle), Math.sin(angle), -0.8).scale(9.0 * (1.0 - t));
				LightQuads.beam(pose, buffer, state.eye.add(off), state.eye.add(off.scale(0.75)), 0.12, LightQuads.shade(PALE, 0.0f), LightQuads.shade(PALE, 0.8f));
			}
			return;
		}
		if (!VoidTitan.shines(time)) {
			return;
		}
		Vec3 end = way.at(VoidTitan.run(time));
		double pulse = 1.0 + 0.05 * Math.sin(state.ageInTicks * 2.3);
		float opens = Mth.clamp((time - 1.0f) / 2.0f, 0.0f, 1.0f);
		double wide = state.wide * pulse * opens;
		Vec3 below = end.add(end.subtract(state.eye).normalize().scale(4.0)); // it goes through the floor
		LightQuads.cone(pose, buffer, state.eye, below, 0.9 * opens, wide * 0.42, 12, LightQuads.shade(WHITE, 1.0f), LightQuads.shade(WHITE, 1.0f));
		LightQuads.cone(pose, buffer, state.eye, below, 1.3 * opens, wide * 0.68, 14, LightQuads.shade(PALE, 0.55f), LightQuads.shade(PALE, 0.5f));
		LightQuads.cone(pose, buffer, state.eye, below, 1.8 * opens, wide, 16, LightQuads.shade(VIOLET, 0.45f), LightQuads.shade(VIOLET, 0.35f));
		LightQuads.ring(pose, buffer, end.add(0.0, 0.14, 0.0), 0.0, wide * 0.7, LightQuads.shade(WHITE, 0.8f));
		LightQuads.ring(pose, buffer, end.add(0.0, 0.12, 0.0), wide * 0.7, wide * 1.15, LightQuads.shade(PALE, 0.6f));
		LightQuads.ring(pose, buffer, end.add(0.0, 0.10, 0.0), wide * 1.15, wide * 1.7, LightQuads.shade(VIOLET, 0.35f));
	}

	private static void band(PoseStack.Pose pose, VertexConsumer buffer, VoidTitan.Way way, Vec3 side, double from, double to, double up, int colour) {
		Vec3 high = new Vec3(0.0, up, 0.0);
		LightQuads.light(pose, buffer, way.from().add(side.scale(from)).add(high), way.to().add(side.scale(from)).add(high), way.to().add(side.scale(to)).add(high),
				way.from().add(side.scale(to)).add(high), colour, colour);
	}
}
