package com.delversrealm.client;

import com.delversrealm.companion.CompanionEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;

/** Renders companions with the humanoid (player-shaped) model and one of the default player skins. */
public class CompanionRenderer extends HumanoidMobRenderer<CompanionEntity, CompanionRenderState, HumanoidModel<CompanionRenderState>> {
	private static final String[] SKINS = {"steve", "alex", "ari", "efe", "kai", "makena", "noor", "sunny", "zuri"};
	private static final Identifier[] TEXTURES = new Identifier[SKINS.length];

	static {
		for (int i = 0; i < SKINS.length; i++) {
			TEXTURES[i] = Identifier.withDefaultNamespace("textures/entity/player/wide/" + SKINS[i] + ".png");
		}
	}

	public CompanionRenderer(EntityRendererProvider.Context context) {
		super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.5f);
	}

	@Override
	public CompanionRenderState createRenderState() {
		return new CompanionRenderState();
	}

	@Override
	public void extractRenderState(CompanionEntity entity, CompanionRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.skin = entity.getSkin();
	}

	@Override
	public Identifier getTextureLocation(CompanionRenderState state) {
		return TEXTURES[Math.floorMod(state.skin, TEXTURES.length)];
	}
}
