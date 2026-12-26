package com.delversrealm.client.monster;

import com.delversrealm.DelversRealm;
import com.delversrealm.client.RealmGeometry;
import com.delversrealm.enemy.Boss;
import com.delversrealm.enemy.DungeonMonster.Action;
import com.delversrealm.enemy.LightEater;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws the light eater: his shroud is on him or not, and the light he has eaten gets less with his health. */
public class LightEaterRenderer extends MonsterRenderer<Boss> {
	private static final String NAME = "light_eater";
	/** What is left of the light in his belly when he falls. */
	private static final float LEAST = 0.45f;

	private static final class Body extends MonsterModel {
		private final ModelPart shroud;
		private final ModelPart belly;

		Body(RealmGeometry geometry) {
			super(geometry);
			shroud = geometry.find("shroud");
			belly = geometry.find("belly_light");
		}

		@Override
		public void setupAnim(MonsterRenderState state) {
			super.setupAnim(state);
			shroud.visible = state.shroud > 0.0f;
			belly.xScale *= state.belly;
			belly.yScale *= state.belly;
			belly.zScale *= state.belly;
		}
	}

	public LightEaterRenderer(EntityRendererProvider.Context context) {
		this(context, NAME);
		String infused = RealmGeometry.infused(NAME);
		this.infused(infused == null ? null : new LightEaterRenderer(context, infused));
	}

	private LightEaterRenderer(EntityRendererProvider.Context context, String name) {
		super(context, name, new Body(RealmGeometry.wildMonster(name, false)), 1.3f, 10.0, 1.0f);
		this.glow(DelversRealm.id("textures/entity/monster/" + name + "_glow.png"), new Body(RealmGeometry.wildMonster(name, true)), state -> 1.0f);
	}

	@Override
	public void extractRenderState(Boss boss, MonsterRenderState state, float partialTick) {
		super.extractRenderState(boss, state, partialTick);
		LightEater eater = (LightEater) boss;
		state.shroud = eater.isShrouded() && state.dyingTime < 0 ? 1.0f : 0.0f;
		state.belly = LEAST + (1.0f - LEAST) * (state.dyingTime >= 0 ? 0.6f : eater.getHealth() / eater.getMaxHealth());
		if (state.action == Action.VANISH) { // nothing is there to throw one
			state.shadow *= Math.max(0.0f, 1.0f - state.actionTime / 14.0f);
		} else if (state.action == Action.APPEAR) {
			state.shadow *= Math.clamp(state.actionTime / 14.0f, 0.0f, 1.0f);
		}
	}
}
