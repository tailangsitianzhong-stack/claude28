package com.delversrealm.client.monster;

import com.delversrealm.DelversRealm;
import com.delversrealm.client.CompanionGeometry;
import com.delversrealm.enemy.DungeonMonster;
import java.util.function.ToDoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.AABB;

/** Draws a monster with the model and texture of its name. */
public class MonsterRenderer<E extends DungeonMonster> extends MobRenderer<E, MonsterRenderState, MonsterModel> {
	private final Identifier texture;
	/** How far wings, swords and effects reach beyond the hitbox, in blocks. */
	private final double overhang;

	public MonsterRenderer(EntityRendererProvider.Context context, String name, float shadow, double overhang) {
		super(context, new MonsterModel(CompanionGeometry.monster(name)), shadow);
		this.texture = DelversRealm.id("textures/entity/monster/" + name + ".png");
		this.overhang = overhang;
		Identifier glow = DelversRealm.id("textures/entity/monster/" + name + "_glow.png");
		if (Minecraft.getInstance().getResourceManager().getResource(glow).isPresent()) {
			// eyes, crystals and embers that shine in the dark
			if (this.getModel().glowChanges()) {
				glow(glow, new MonsterModel(CompanionGeometry.monster(name), MonsterModel.Show.MONSTER), state -> state.glow);
				glow(glow, new MonsterModel(CompanionGeometry.monster(name), MonsterModel.Show.EFFECTS), state -> 1.0f);
			} else {
				glow(glow, this.getModel(), state -> 1.0f);
			}
		}
	}

	private void glow(Identifier texture, MonsterModel model, ToDoubleFunction<MonsterRenderState> brightness) {
		this.addLayer(new LivingEntityEmissiveLayer<>(this, state -> texture, (state, age) -> (float) brightness.applyAsDouble(state), model,
				RenderTypes::entityTranslucentEmissive, false));
	}

	@Override
	public MonsterRenderState createRenderState() {
		return new MonsterRenderState();
	}

	@Override
	public void extractRenderState(E entity, MonsterRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.action = entity.shownAction();
		state.actionTime = entity.shownActionTicks(partialTick);
		state.hurtTime = entity.hurtTime > 0 ? entity.hurtDuration - entity.hurtTime + partialTick : -1;
		state.dyingTime = -1;
		if (state.deathTime > 0 && this.getModel().hasDeath()) {
			// neither tipped over nor red all the time
			state.dyingTime = state.deathTime;
			state.deathTime = 0;
			state.hasRedOverlay = entity.hurtTime > 0;
		}
		this.getModel().light(state);
	}

	/** Where the light goes out, the stone and the armour are dull as well. */
	@Override
	protected int getModelTint(MonsterRenderState state) {
		return state.glow >= 1 ? -1 : ARGB.gray(0.65f + 0.35f * state.glow);
	}

	@Override
	protected float getShadowStrength(MonsterRenderState state) {
		return super.getShadowStrength(state) * state.shadow;
	}

	@Override
	protected AABB getBoundingBoxForCulling(E entity) {
		return super.getBoundingBoxForCulling(entity).inflate(overhang);
	}

	@Override
	public Identifier getTextureLocation(MonsterRenderState state) {
		return texture;
	}
}
