package com.delversrealm.client.monster;

import com.delversrealm.DelversRealm;
import com.delversrealm.client.RealmGeometry;
import com.delversrealm.client.LightQuads;
import com.delversrealm.enemy.Boss;
import com.delversrealm.enemy.DungeonMonster.Action;
import com.delversrealm.enemy.Judgment;
import com.delversrealm.enemy.JudgmentArchbishop;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Draws the archbishop: of his wings only the one of the colour he shows shines, and light comes from all four of them. */
public class ArchbishopRenderer extends MonsterRenderer<Boss> {
	private static final String NAME = "judgment_archbishop";
	/** Where the rays leave his wings, in blocks to his right, up and behind him: red, violet, yellow and blue. */
	private static final double[][] ROOTS = {{0.28, 2.88, -0.25}, {0.28, 2.69, -0.25}, {-0.28, 2.69, -0.25}, {-0.28, 2.88, -0.25}};

	/** What shines of him. */
	private static final class Shine extends MonsterModel {
		private final ModelPart[] wings = new ModelPart[4];

		Shine(RealmGeometry geometry) {
			super(geometry);
			for (Judgment.Hue hue : Judgment.Hue.values()) {
				wings[hue.ordinal()] = geometry.find("wing_" + hue.id());
			}
		}

		@Override
		public void setupAnim(MonsterRenderState state) {
			super.setupAnim(state);
			for (int i = 0; i < wings.length; i++) {
				wings[i].visible = state.wing < 0 || state.wing == i;
			}
		}
	}

	public ArchbishopRenderer(EntityRendererProvider.Context context) {
		this(context, NAME);
		String infused = RealmGeometry.infused(NAME);
		this.infused(infused == null ? null : new ArchbishopRenderer(context, infused));
	}

	private ArchbishopRenderer(EntityRendererProvider.Context context, String name) {
		super(context, name, RealmGeometry.wildMonster(name, false), 1.2f, 18.0, 1.0f);
		this.glow(DelversRealm.id("textures/entity/monster/" + name + "_glow.png"), new Shine(RealmGeometry.wildMonster(name, true)), state -> state.glow);
	}

	@Override
	public void extractRenderState(Boss boss, MonsterRenderState state, float partialTick) {
		super.extractRenderState(boss, state, partialTick);
		JudgmentArchbishop archbishop = (JudgmentArchbishop) boss;
		state.wing = archbishop.wing();
		state.rays = null;
		boolean cross = state.action == Action.CROSS;
		state.raysFrom = cross ? JudgmentArchbishop.CROSS_FROM : JudgmentArchbishop.RAYS_FROM;
		state.raysTo = cross ? JudgmentArchbishop.CROSS_TO : JudgmentArchbishop.RAYS_TO;
		if ((cross || state.action == Action.RAYS) && state.deathTime <= 0 && state.dyingTime < 0 && state.actionTime > 8.0f && state.actionTime < state.raysTo + 4.0f) {
			state.rays = new Vec3[JudgmentArchbishop.FAN_HUES.length][];
			double yaw = Math.toRadians(archbishop.yBodyRot);
			Vec3 facing = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
			Vec3 right = new Vec3(-facing.z, 0.0, facing.x);
			for (int i = 0; i < state.rays.length; i++) {
				Vec3[] ray = cross ? archbishop.cross(i, state.actionTime) : archbishop.ray(i);
				double[] root = ROOTS[i];
				state.rays[i] = new Vec3[] {right.scale(root[0]).add(0.0, root[1], 0.0).add(facing.scale(root[2])), ray[0].subtract(archbishop.position()), ray[1].subtract(archbishop.position())};
			}
		}
	}

	@Override
	public void submit(MonsterRenderState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submit(state, poses, collector, camera);
		if (state.rays == null || isInfused(state)) {
			return;
		}
		float t = state.actionTime - state.raysFrom;
		boolean burns = t >= 0.0f;
		float width = burns ? 0.34f * Mth.clamp(Math.min((t + 1.0f) / 2.0f, (state.raysTo + 4.0f - state.actionTime) / 4.0f), 0.05f, 1.0f) * (1.0f + 0.1f * Mth.sin(t * 2.7f)) : 0.05f;
		collector.submitCustomGeometry(poses, LightQuads.TYPE, (pose, buffer) -> {
			for (int i = 0; i < state.rays.length; i++) {
				int colour = JudgmentArchbishop.FAN_HUES[i].colour;
				Vec3[] ray = state.rays[i];
				for (int part = 0; part < 2; part++) {
					if (burns) {
						LightQuads.beam(pose, buffer, ray[part], ray[part + 1], width * 0.5, 0xFFFFFFFF, 0xFFFFFFFF);
						LightQuads.beam(pose, buffer, ray[part], ray[part + 1], width, LightQuads.shade(colour, 0.6f), LightQuads.shade(colour, 0.6f));
					} else if (part == 1) { // where they will go: low above the floor
						Vec3 down = new Vec3(0.0, -0.9, 0.0);
						float shine = 0.35f + 0.55f * Mth.clamp((state.actionTime - 8.0f) / 16.0f, 0.0f, 1.0f);
						LightQuads.beam(pose, buffer, ray[1].add(down), ray[2].add(down), width, LightQuads.shade(colour, shine), LightQuads.shade(colour, shine));
					}
				}
			}
		});
	}
}
