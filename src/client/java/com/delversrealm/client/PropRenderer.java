package com.delversrealm.client;

import com.delversrealm.DelversRealm;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;

/** Draws a thing that is no monster but has a model of its own from Blockbench, with a texture and one for what glows. */
abstract class PropRenderer<E extends Entity, S extends EntityRenderState> extends EntityRenderer<E, S> {
	/** Puts the parts of the model where they belong; they are at rest before. */
	@FunctionalInterface
	protected interface Pose<S> {
		void set(S state);
	}

	private static final class PropModel<S extends EntityRenderState> extends EntityModel<S> {
		private final Pose<S> pose;
		private final List<ModelPart> effects = new ArrayList<>();
		/** Only light, not a part of the thing: drawn with what glows alone, so that it can be given a colour. */
		private final List<ModelPart> light = new ArrayList<>();

		PropModel(CompanionGeometry geometry, boolean lightApart, Function<CompanionGeometry, Pose<S>> pose) {
			super(geometry.root(), RenderTypes::entityCutout);
			this.pose = pose.apply(geometry);
			for (String name : geometry.partNames()) {
				if (name.startsWith("fx_") && !name.startsWith("fx_glow")) {
					effects.add(geometry.find(name));
				} else if (name.startsWith("fx_glow") && lightApart) {
					light.add(geometry.find(name));
				}
			}
		}

		@Override
		public void setupAnim(S state) {
			super.setupAnim(state);
			for (ModelPart part : effects) { // unless an animation shows them
				part.xScale = part.yScale = part.zScale = 0.0f;
			}
			pose.set(state);
			for (ModelPart part : effects) {
				part.visible = part.xScale > 0.01f && part.yScale > 0.01f && part.zScale > 0.01f;
			}
			for (ModelPart part : light) {
				part.visible = false;
			}
		}
	}

	private final PropModel<S> body;
	private final PropModel<S> glow;
	private final RenderType solid;
	private RenderType shining;

	PropRenderer(EntityRendererProvider.Context context, String name, Function<CompanionGeometry, Pose<S>> pose) {
		this(context, name, false, pose);
	}

	/** @param lightApart whether the parts called fx_glow are drawn only with what glows, in the colour of {@link #tint} */
	PropRenderer(EntityRendererProvider.Context context, String name, boolean lightApart, Function<CompanionGeometry, Pose<S>> pose) {
		super(context);
		this.body = new PropModel<>(CompanionGeometry.wildMonster(name, false), lightApart, pose);
		this.glow = new PropModel<>(CompanionGeometry.wildMonster(name, true), false, pose);
		this.solid = RenderTypes.entityCutout(DelversRealm.id("textures/entity/monster/" + name + ".png"));
		this.shining = RenderTypes.entityTranslucentEmissive(DelversRealm.id("textures/entity/monster/" + name + "_glow.png"));
	}

	/** What glows is a fire: as bright from every side, even in the dark. */
	protected void burns(String name) {
		this.shining = RenderTypes.eyes(DelversRealm.id("textures/entity/monster/" + name + "_glow.png"));
	}

	/** From here on the space of models: its feet at 24, upside down. */
	protected static void toModel(PoseStack poses) {
		poses.scale(-1.0f, -1.0f, 1.0f);
		poses.translate(0.0f, -1.501f, 0.0f);
	}

	/** The colour of what glows. */
	protected int tint(S state) {
		return -1;
	}

	protected void draw(S state, PoseStack poses, SubmitNodeCollector collector, boolean shines) {
		collector.submitModel(body, state, poses, solid, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
		if (shines) {
			collector.submitModel(glow, state, poses, shining, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, tint(state), null, state.outlineColor, null);
		}
	}
}
