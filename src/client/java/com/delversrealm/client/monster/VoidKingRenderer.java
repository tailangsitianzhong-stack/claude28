package com.delversrealm.client.monster;

import com.delversrealm.DelversRealm;
import com.delversrealm.client.LightQuads;
import com.delversrealm.client.RealmGeometry;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.VoidGiant;
import com.delversrealm.enemy.VoidKing;
import com.delversrealm.enemy.VoidTitan;
import com.mojang.blaze3d.vertex.PoseStack;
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
		}
	}

	@Override
	public void submit(MonsterRenderState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submit(state, poses, collector, camera);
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
}
