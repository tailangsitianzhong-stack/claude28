package com.delversrealm.client;

import com.delversrealm.DelversRealm;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Locale;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.Identifier;

/**
 * Renders companions as girls: the slim-armed player model (so standard skins and armour fit),
 * scaled down to 1.5 blocks, with a skin that shows her job.
 */
public class CompanionRenderer extends HumanoidMobRenderer<CompanionEntity, CompanionRenderState, HumanoidModel<CompanionRenderState>> {
	/** Player models are drawn at 0.9375; companions are 1.5 instead of 1.8 blocks tall. */
	public static final float MODEL_SCALE = 0.9375f * 1.5f / 1.8f;
	private static final Identifier[][] TEXTURES = new Identifier[CompanionJob.values().length][CompanionEntity.SKIN_COUNT];

	static {
		for (CompanionJob job : CompanionJob.values()) {
			for (int i = 0; i < CompanionEntity.SKIN_COUNT; i++) {
				TEXTURES[job.ordinal()][i] = DelversRealm.id(
						"textures/entity/companion/" + job.name().toLowerCase(Locale.ROOT) + "_" + i + ".png");
			}
		}
	}

	public CompanionRenderer(EntityRendererProvider.Context context) {
		super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM)), 0.4f);
		this.addLayer(new HumanoidArmorLayer<>(this,
				ArmorModelSet.<HumanoidModel<CompanionRenderState>>bake(ModelLayers.PLAYER_SLIM_ARMOR, context.getModelSet(), HumanoidModel::new),
				context.getEquipmentRenderer()));
	}

	@Override
	public CompanionRenderState createRenderState() {
		return new CompanionRenderState();
	}

	@Override
	public void extractRenderState(CompanionEntity entity, CompanionRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.skin = entity.getSkin();
		state.job = entity.getJob().ordinal();
	}

	@Override
	protected void scale(CompanionRenderState state, PoseStack poseStack) {
		poseStack.scale(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE);
	}

	@Override
	public Identifier getTextureLocation(CompanionRenderState state) {
		Identifier[] looks = TEXTURES[Math.floorMod(state.job, TEXTURES.length)];
		return looks[Math.floorMod(state.skin, looks.length)];
	}
}
