package com.delversrealm.client;

import com.delversrealm.DelversRealm;
import com.delversrealm.item.ArmorSet;
import com.delversrealm.item.Infusion;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

/**
 * Draws a piece of an {@link ArmorSet} with its own model, which hangs on the bones of whoever wears it: they take the
 * pose of the wearer's model, whatever that is doing. Parts of it float about by an animation. The models are not made
 * for the proportions of children, who wear it unseen.
 */
public final class RealmArmorRenderer implements ArmorRenderer {
	private static final String FLOAT = "float";
	/**
	 * Cloth that the legs push up, and by how much of their angle: what hangs behind them when one swings back (more than
	 * nothing), what hangs before them when one swings forward (less than nothing). The makers of the models say which.
	 */
	private static final Map<String, Float> LIFTS = Map.of("cape", 0.8f, "rear", 0.8f, "apron_b", 0.8f,
			"tabard", -0.9f, "apron", -0.9f, "sash", -0.9f, "lamp_r", -0.9f, "lamp_l", -0.9f);
	/** Where one piece has it otherwise. */
	private static final Map<String, Float> OTHER_LIFTS = Map.of("mist_chestplate/cape", 0.5f, "sunlit_mist_chestplate/cape", 0.5f);
	/** The shine of enchanted armour as others have it, except that it is not shifted towards the viewer: neither is the armour. */
	private static final RenderType GLINT = RenderType.create("delversrealm_armor_glint", RenderSetup.builder(RenderPipelines.GLINT)
			.withTexture("Sampler0", ItemFeatureRenderer.ENCHANTED_GLINT_ARMOR).setTextureTransform(TextureTransform.ARMOR_ENTITY_GLINT_TEXTURING).createRenderSetup());

	/** The parts that float; the rest gets its pose from the wearer. */
	private static final class PieceModel extends Model<HumanoidRenderState> {
		private final List<ModelPart> floating = new ArrayList<>();
		private final KeyframeAnimation motion;
		private final ModelPart rightLeg;
		private final ModelPart leftLeg;
		private final Map<ModelPart, Float> cloth = new HashMap<>();

		PieceModel(String name, RealmGeometry geometry) {
			super(geometry.root(), RenderTypes::entityCutout);
			for (String bone : geometry.bones(FLOAT)) {
				ModelPart part = geometry.find(bone);
				floating.add(part);
				Float lift = OTHER_LIFTS.getOrDefault(name + "/" + bone, LIFTS.get(bone));
				if (lift != null) {
					cloth.put(part, lift);
				}
			}
			this.motion = geometry.animation(FLOAT, (part, channel) -> true);
			this.rightLeg = geometry.find("right_leg");
			this.leftLeg = geometry.find("left_leg");
		}

		/** Called after the pose has been copied, which must stay: so only the floating parts go back to where they rest. */
		@Override
		public void setupAnim(HumanoidRenderState state) {
			floating.forEach(ModelPart::resetPose);
			motion.apply((long) (state.ageInTicks * 50.0f), 1.0f);
			float back = Math.max(0.0f, Math.max(rightLeg.xRot, leftLeg.xRot));
			float forward = Math.min(0.0f, Math.min(rightLeg.xRot, leftLeg.xRot));
			cloth.forEach((part, lift) -> part.xRot += lift > 0.0f ? lift * back : -lift * forward);
		}
	}

	private final PieceModel model;
	private final PieceModel glowing;
	private final RenderType solid;
	private final RenderType glow;
	/** Draws the piece once it is full of sun power, where sun shards are anything to it; else null. */
	/** Draws it once it is full of what it takes ({@link Infusion}), if it looks different then. */
	private final RealmArmorRenderer infused;

	private RealmArmorRenderer(String name, RealmArmorRenderer infused) {
		this.infused = infused;
		this.model = new PieceModel(name, RealmGeometry.armor(name, false));
		this.glowing = new PieceModel(name, RealmGeometry.armor(name, true));
		Identifier texture = DelversRealm.id("textures/entity/armor/" + name + ".png");
		// rings and leaves are thin: both of their sides have to be drawn, as these two do
		this.solid = RenderTypes.entityCutout(texture);
		this.glow = RenderTypes.entityTranslucentEmissive(DelversRealm.id("textures/entity/armor/" + name + "_glow.png"));
	}

	public static void init() {
		for (ArmorSet set : ArmorSet.values()) {
			for (ArmorType piece : set.pieces()) {
				String name = set.id + "_" + piece.getName();
				String infused = Arrays.stream(Infusion.values()).filter(infusion -> infusion.fits(set)).map(infusion -> infusion.id + "_" + name).filter(RealmGeometry::hasArmor).findFirst().orElse(null);
				ArmorRenderer.register(context -> new RealmArmorRenderer(name, infused == null ? null : new RealmArmorRenderer(infused, null)), set.get(piece));
			}
		}
	}

	@Override
	public void render(PoseStack pose, SubmitNodeCollector collector, ItemStack stack, HumanoidRenderState state, EquipmentSlot slot, int light,
			HumanoidModel<HumanoidRenderState> wearer) {
		if (state.isBaby) {
			return;
		}
		if (infused != null && Infusion.isFull(stack)) {
			infused.render(pose, collector, stack, state, slot, light, wearer);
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
