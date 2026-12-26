package com.delversrealm.client.monster;

import com.delversrealm.DelversRealm;
import com.delversrealm.client.RealmGeometry;
import com.delversrealm.enemy.Boss;
import com.delversrealm.enemy.GaolerKing;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;

/** Draws the gaoler king: all of him, or his head alone once he has outgrown the room. */
public class GaolerKingRenderer extends MonsterRenderer<Boss> {
	private static final String NAME = "gaoler_king";
	private final MonsterRenderer<Boss> head;

	public GaolerKingRenderer(EntityRendererProvider.Context context) {
		super(context, NAME, RealmGeometry.wildMonster(NAME, false), 1.3f, 16.0, 1.0f);
		this.glow(DelversRealm.id("textures/entity/monster/" + NAME + "_glow.png"), new MonsterModel(RealmGeometry.wildMonster(NAME, true)), state -> 1.0f);
		String infused = RealmGeometry.infused(NAME);
		this.infused(infused == null ? null : MonsterRenderer.wild(context, infused, 1.3f, 16.0, 1.0f));
		this.head = MonsterRenderer.wild(context, "gaoler_head", 0.0f, 9.0, GaolerKing.GIANT); // sees to its infused look itself
	}

	@Override
	public void extractRenderState(Boss king, MonsterRenderState state, float partialTick) {
		boolean grown = king instanceof GaolerKing gaoler && gaoler.isGrown();
		if (grown) {
			head.extractRenderState(king, state, partialTick);
		} else {
			super.extractRenderState(king, state, partialTick);
		}
		state.grown = grown;
	}

	@Override
	public void submit(MonsterRenderState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.grown) {
			head.submit(state, poses, collector, camera);
		} else {
			super.submit(state, poses, collector, camera);
		}
	}
}
