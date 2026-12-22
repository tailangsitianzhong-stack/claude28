package com.delversrealm.client.monster;

import com.delversrealm.DelversRealm;
import com.delversrealm.client.CompanionGeometry;
import com.delversrealm.enemy.DungeonMonster;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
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
			this.addLayer(new LivingEntityEmissiveLayer<>(this, state -> glow, (state, age) -> 1.0f, this.getModel(),
					RenderTypes::entityTranslucentEmissive, false));
		}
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
