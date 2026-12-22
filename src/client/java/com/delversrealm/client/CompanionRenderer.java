package com.delversrealm.client;

import com.delversrealm.DelversRealm;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Locale;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.Identifier;

/**
 * Renders companions as chibi girls. Jobs that already have a chibi model (companion_models/<job>.json)
 * use it; the others still use the older slim player model, scaled down to the same height.
 */
public class CompanionRenderer extends HumanoidMobRenderer<CompanionEntity, CompanionRenderState, HumanoidModel<CompanionRenderState>> {
	/** Jobs that have a chibi model so far. */
	private static final boolean[] CHIBI = new boolean[CompanionJob.values().length];
	/** Player-shaped look, scaled to the 1.5-block companion height (the chibi models use their own size). */
	private static final float LEGACY_SCALE = 0.9375f * 1.5f / 1.8f;
	/**
	 * Worn armour still protects the companion, but is not drawn so that the outfit designs stay visible.
	 * (The armour layers below are kept in case a setting for this is added later.)
	 */
	public static final boolean SHOW_ARMOR = false;
	private static final Identifier[][] TEXTURES = new Identifier[CompanionJob.values().length][CompanionEntity.SKIN_COUNT];

	static {
		// The chibi redesign is on hold (PLAN.md Phase 2-5b): flip this to true once warrior_0..7.png are painted.
		CHIBI[CompanionJob.WARRIOR.ordinal()] = false;
		for (CompanionJob job : CompanionJob.values()) {
			for (int i = 0; i < CompanionEntity.SKIN_COUNT; i++) {
				TEXTURES[job.ordinal()][i] = DelversRealm.id(
						"textures/entity/companion/" + job.name().toLowerCase(Locale.ROOT) + "_" + i + ".png");
			}
		}
	}

	private final HumanoidModel<CompanionRenderState>[] models;

	@SuppressWarnings("unchecked")
	public CompanionRenderer(EntityRendererProvider.Context context) {
		super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM)), 0.4f);
		HumanoidModel<CompanionRenderState> legacy = this.model;
		this.models = new HumanoidModel[CompanionJob.values().length];
		for (CompanionJob job : CompanionJob.values()) {
			models[job.ordinal()] = CHIBI[job.ordinal()]
					? new ChibiCompanionModel(CompanionGeometry.load(job.name().toLowerCase(Locale.ROOT)))
					: legacy;
		}
		if (SHOW_ARMOR) {
			ArmorModelSet<HumanoidModel<CompanionRenderState>> legacyArmor =
					ArmorModelSet.bake(ModelLayers.PLAYER_SLIM_ARMOR, context.getModelSet(), HumanoidModel::new);
			this.addLayer(new ArmorLayer(this,
					new HumanoidArmorLayer<>(this, CompanionArmor.create(), context.getEquipmentRenderer()),
					new HumanoidArmorLayer<>(this, legacyArmor, context.getEquipmentRenderer())));
		}
	}

	private static boolean isChibi(CompanionRenderState state) {
		return CHIBI[Math.floorMod(state.job, CHIBI.length)];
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
		state.showShield = entity.getOffhandItem().isEmpty();
	}

	/**
	 * AgeableMobRenderer.submit resets {@code model} to the adult model just before drawing, so the
	 * job's model is chosen here instead: scale() runs after that reset and before the model is used.
	 */
	@Override
	protected void scale(CompanionRenderState state, PoseStack poseStack) {
		this.model = models[Math.floorMod(state.job, models.length)];
		if (!isChibi(state)) {
			poseStack.scale(LEGACY_SCALE, LEGACY_SCALE, LEGACY_SCALE);
		}
	}

	@Override
	public Identifier getTextureLocation(CompanionRenderState state) {
		Identifier[] looks = TEXTURES[Math.floorMod(state.job, TEXTURES.length)];
		return looks[Math.floorMod(state.skin, looks.length)];
	}

	/** Draws armour with the chibi or the legacy armour shapes, matching the body being drawn. */
	private static final class ArmorLayer extends RenderLayer<CompanionRenderState, HumanoidModel<CompanionRenderState>> {
		private final HumanoidArmorLayer<CompanionRenderState, HumanoidModel<CompanionRenderState>, ?> chibi;
		private final HumanoidArmorLayer<CompanionRenderState, HumanoidModel<CompanionRenderState>, ?> legacy;

		ArmorLayer(RenderLayerParent<CompanionRenderState, HumanoidModel<CompanionRenderState>> parent,
				HumanoidArmorLayer<CompanionRenderState, HumanoidModel<CompanionRenderState>, ?> chibi,
				HumanoidArmorLayer<CompanionRenderState, HumanoidModel<CompanionRenderState>, ?> legacy) {
			super(parent);
			this.chibi = chibi;
			this.legacy = legacy;
		}

		@Override
		public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CompanionRenderState state, float yRot, float xRot) {
			(isChibi(state) ? chibi : legacy).submit(poseStack, collector, light, state, yRot, xRot);
		}
	}
}
