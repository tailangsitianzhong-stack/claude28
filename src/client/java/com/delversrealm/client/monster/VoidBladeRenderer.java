package com.delversrealm.client.monster;

import com.delversrealm.DelversRealm;
import com.delversrealm.client.LightQuads;
import com.delversrealm.client.RealmGeometry;
import com.delversrealm.dungeon.Hollow;
import com.delversrealm.enemy.DungeonMonster.Action;
import com.delversrealm.enemy.VoidBlade;
import com.delversrealm.enemy.VoidLord;
import com.delversrealm.enemy.VoidShade;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;

/** The Void King in his last form with the beams that turn around him, and the shapes that look like him. */
public class VoidBladeRenderer<E extends VoidBlade> extends MonsterRenderer<E> {
	private static final String NAME = "void_king";
	/** Of a shape that only stands there until it bursts. */
	private static final int STILL = 0xFF9450F0;
	/** How high above the floor the beams are. */
	private static final double HIGH = 1.1;
	private static final double SHADOW = 1.0;

	public static class State extends MonsterRenderState {
		boolean still;
		int beams;
		boolean burn;
		float spin;
		/** Of the shadow that he alone throws: on this floor one would not see that of the game. */
		float cast;
	}

	public VoidBladeRenderer(EntityRendererProvider.Context context) {
		super(context, NAME, RealmGeometry.wildMonster(NAME, false), 0.0f, Hollow.NARROW, 1.0f);
		glow(DelversRealm.id("textures/entity/monster/" + NAME + "_glow.png"), new MonsterModel(RealmGeometry.wildMonster(NAME, true)), state -> 1.0f);
	}

	@Override
	public MonsterRenderState createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(E entity, MonsterRenderState shown, float partialTick) {
		super.extractRenderState(entity, shown, partialTick);
		State state = (State) shown;
		state.still = entity instanceof VoidShade shade && shade.isStill();
		if (state.action == Action.COMBO) { // it ends after a whole turn: blended, he would turn back again
			state.blendOut = 1.0f;
		}
		state.beams = 0;
		state.cast = 0.0f;
		if (entity instanceof VoidLord lord) {
			state.beams = lord.beams();
			state.burn = lord.beamsBurn();
			state.spin = lord.spin(partialTick);
			boolean there = !(state.action == Action.VANISH && state.actionTime > 4.0f) && !(state.action == Action.EMERGE && state.actionTime < 24.0f);
			state.cast = !there || state.dyingTime > 90.0f ? 0.0f : state.action == Action.APPEAR ? Math.min(1.0f, state.actionTime / 6.0f) : 1.0f;
		}
	}

	@Override
	protected int getModelTint(MonsterRenderState state) {
		return ((State) state).still ? STILL : super.getModelTint(state);
	}

	@Override
	public void submit(MonsterRenderState shown, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submit(shown, poses, collector, camera);
		State state = (State) shown;
		if (state.cast > 0.0f) {
			collector.submitCustomGeometry(poses, LightQuads.TYPE, (pose, buffer) -> {
				LightQuads.ring(pose, buffer, new Vec3(0.0, 0.03, 0.0), 0.0, SHADOW, LightQuads.shade(0x000000, 0.85f * state.cast));
				LightQuads.ring(pose, buffer, new Vec3(0.0, 0.035, 0.0), SHADOW, SHADOW + 0.07, LightQuads.shade(VoidMarkRenderer.LIGHT, 0.45f * state.cast));
			});
		}
		if (state.beams > 0) {
			collector.submitCustomGeometry(poses, LightQuads.TYPE, (pose, buffer) -> {
				for (int i = 0; i < state.beams; i++) {
					beam(pose, buffer, Math.toRadians(state.spin + 360.0 * i / state.beams), state);
				}
			});
		}
	}

	private static void beam(PoseStack.Pose pose, VertexConsumer buffer, double angle, State state) {
		Vec3 way = new Vec3(Math.sin(angle), 0.0, -Math.cos(angle));
		Vec3 side = new Vec3(-way.z, 0.0, way.x);
		Vec3 from = new Vec3(0.0, HIGH, 0.0);
		Vec3 to = way.scale(Hollow.NARROW).add(0.0, HIGH, 0.0);
		float beat = 0.5f + 0.5f * (float) Math.sin(state.ageInTicks * 1.3f);
		strip(pose, buffer, way, side, 0.65, 0.06, LightQuads.shade(VoidMarkRenderer.LIGHT, state.burn ? 0.6f : 0.25f + 0.2f * beat));
		if (!state.burn) {
			LightQuads.beam(pose, buffer, from, to, 0.07, LightQuads.shade(VoidMarkRenderer.BRIGHT, 0.5f + 0.5f * beat), LightQuads.shade(VoidMarkRenderer.LIGHT, 0.5f));
			return;
		}
		LightQuads.beam(pose, buffer, from, to, 0.34, LightQuads.shade(0xFFFFFF, 1.0f), LightQuads.shade(VoidMarkRenderer.BRIGHT, 1.0f));
		LightQuads.beam(pose, buffer, from, to, 0.5 + 0.05 * beat, LightQuads.shade(VoidMarkRenderer.BRIGHT, 0.55f), LightQuads.shade(VoidMarkRenderer.LIGHT, 0.55f));
		LightQuads.beam(pose, buffer, from, to, 0.72 + 0.08 * beat, LightQuads.shade(VoidMarkRenderer.LIGHT, 0.4f), LightQuads.shade(VoidMarkRenderer.LIGHT, 0.3f));
	}

	private static void strip(PoseStack.Pose pose, VertexConsumer buffer, Vec3 way, Vec3 side, double wide, double up, int colour) {
		Vec3 near = new Vec3(0.0, up, 0.0);
		Vec3 far = way.scale(Hollow.NARROW).add(0.0, up, 0.0);
		LightQuads.light(pose, buffer, near.subtract(side.scale(wide)), far.subtract(side.scale(wide)), far.add(side.scale(wide)), near.add(side.scale(wide)), colour, colour);
	}
}
