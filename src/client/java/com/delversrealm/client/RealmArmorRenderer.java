package com.delversrealm.client;

import com.delversrealm.DelversRealm;
import com.delversrealm.item.ArmorSet;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorType;
import org.jspecify.annotations.Nullable;

/**
 * Draws a piece of an {@link ArmorSet} with its own model, which hangs on the bones of whoever wears it: they take the
 * pose of the wearer's model, whatever that is doing. Parts of it float about by an animation. The models are not made
 * for the proportions of children, who wear it unseen.
 */
public final class RealmArmorRenderer implements ArmorRenderer {
	private static final String FLOAT = "float";
	/** Cloth that the legs push up: behind them when one swings back, before them when one swings forward. By how much of their angle. */
	private static final String CAPE = "cape";
	private static final float CAPE_LIFT = 0.8f;
	private static final String TABARD = "tabard";
	private static final float TABARD_LIFT = 0.9f;
	/** The shine of enchanted armour as others have it, except that it is not shifted towards the viewer: neither is the armour. */
	private static final RenderType GLINT = RenderType.create("delversrealm_armor_glint", RenderSetup.builder(RenderPipelines.GLINT)
			.withTexture("Sampler0", ItemFeatureRenderer.ENCHANTED_GLINT_ARMOR).setTextureTransform(TextureTransform.ARMOR_ENTITY_GLINT_TEXTURING).createRenderSetup());

	/** The parts that float; the rest gets its pose from the wearer. */
	private static final class PieceModel extends Model<HumanoidRenderState> {
		private final List<ModelPart> floating = new ArrayList<>();
		private final KeyframeAnimation motion;
		private final ModelPart rightLeg;
		private final ModelPart leftLeg;
		/** Null where there is none. */
		private final @Nullable ModelPart cape;
		private final @Nullable ModelPart tabard;

		PieceModel(CompanionGeometry geometry) {
			super(geometry.root(), RenderTypes::entityCutout);
			ModelPart behind = null;
			ModelPart before = null;
			for (String bone : geometry.bones(FLOAT)) {
				ModelPart part = geometry.find(bone);
				floating.add(part);
				if (bone.equals(CAPE)) {
					behind = part;
				} else if (bone.equals(TABARD)) {
					before = part;
				}
			}
			this.motion = geometry.animation(FLOAT, (part, channel) -> true);
			this.rightLeg = geometry.find("right_leg");
			this.leftLeg = geometry.find("left_leg");
			this.cape = behind;
			this.tabard = before;
		}

		/** Called after the pose has been copied, which must stay: so only the floating parts go back to where they rest. */
		@Override
		public void setupAnim(HumanoidRenderState state) {
			floating.forEach(ModelPart::resetPose);
			motion.apply((long) (state.ageInTicks * 50.0f), 1.0f);
			if (cape != null) {
				cape.xRot += CAPE_LIFT * Math.max(0.0f, Math.max(rightLeg.xRot, leftLeg.xRot));
			}
			if (tabard != null) {
				tabard.xRot += TABARD_LIFT * Math.min(0.0f, Math.min(rightLeg.xRot, leftLeg.xRot));
			}
		}
	}

	private final PieceModel model;
	private final PieceModel glowing;
	private final RenderType solid;
	private final RenderType glow;

	private RealmArmorRenderer(String name) {
		this.model = new PieceModel(CompanionGeometry.armor(name, false));
		this.glowing = new PieceModel(CompanionGeometry.armor(name, true));
		Identifier texture = DelversRealm.id("textures/entity/armor/" + name + ".png");
		// rings and leaves are thin: both of their sides have to be drawn, as these two do
		this.solid = RenderTypes.entityCutout(texture);
		this.glow = RenderTypes.entityTranslucentEmissive(DelversRealm.id("textures/entity/armor/" + name + "_glow.png"));
	}

	public static void init() {
		for (ArmorSet set : ArmorSet.values()) {
			for (ArmorType piece : set.pieces()) {
				if (hasModel(set)) {
					ArmorRenderer.register(context -> new RealmArmorRenderer(set.id + "_" + piece.getName()), set.get(piece));
				}
			}
		}
	}

	/** Those whose models have not arrived yet are worn unseen. */
	public static boolean hasModel(ArmorSet set) {
		return RealmArmorRenderer.class.getResource("/assets/delversrealm/armor_models/" + set.id + "_helmet.json") != null;
	}

	@Override
	public void render(PoseStack pose, SubmitNodeCollector collector, ItemStack stack, HumanoidRenderState state, EquipmentSlot slot, int light,
			HumanoidModel<HumanoidRenderState> wearer) {
		if (state.isBaby) {
			return;
		}
		submit(wearer, state, model, collector, 1, pose, solid, light, state.outlineColor);
		if (stack.hasFoil()) {
			submit(wearer, state, model, collector, 2, pose, GLINT, light, 0);
		}
		submit(wearer, state, glowing, collector, 3, pose, glow, LightCoordsUtil.FULL_BRIGHT, 0);
	}

	private static void submit(HumanoidModel<HumanoidRenderState> wearer, HumanoidRenderState state, PieceModel model, SubmitNodeCollector collector, int order,
			PoseStack pose, RenderType type, int light, int outline) {
		ArmorRenderer.submitTransformCopyingModel(wearer, state, model, state, true, collector.order(order), pose, type, light, OverlayTexture.NO_OVERLAY, outline, null);
	}
}
