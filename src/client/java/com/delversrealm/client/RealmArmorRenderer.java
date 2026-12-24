package com.delversrealm.client;

import com.delversrealm.DelversRealm;
import com.delversrealm.item.ArmorSet;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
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
	private static final Set<ArmorSet> MODELLED_CHESTS = EnumSet.noneOf(ArmorSet.class);
	/** The shine of enchanted armour as others have it, except that it is not shifted towards the viewer: neither is the armour. */
	private static final RenderType GLINT = RenderType.create("delversrealm_armor_glint", RenderSetup.builder(RenderPipelines.GLINT)
			.withTexture("Sampler0", ItemFeatureRenderer.ENCHANTED_GLINT_ARMOR).setTextureTransform(TextureTransform.ARMOR_ENTITY_GLINT_TEXTURING).createRenderSetup());

	/** The parts that float; the rest gets its pose from the wearer. */
	private static final class PieceModel extends Model<HumanoidRenderState> {
		private final List<ModelPart> floating = new ArrayList<>();
		private final KeyframeAnimation motion;

		PieceModel(CompanionGeometry geometry) {
			super(geometry.root(), RenderTypes::entityCutout);
			for (String bone : geometry.bones(FLOAT)) {
				floating.add(geometry.find(bone));
			}
			this.motion = geometry.animation(FLOAT, (part, channel) -> true);
		}

		/** Called after the pose has been copied, which must stay: so only the floating parts go back to where they rest. */
		@Override
		public void setupAnim(HumanoidRenderState state) {
			floating.forEach(ModelPart::resetPose);
			motion.apply((long) (state.ageInTicks * 50.0f), 1.0f);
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

	/** Whether the model of a piece has been made and imported. */
	public static boolean hasModel(ArmorSet set, ArmorType piece) {
		return RealmArmorRenderer.class.getResource("/assets/delversrealm/armor_models/" + set.id + "_" + piece.getName() + ".json") != null;
	}

	/** Whether what somebody wears on the chest stands out from the back, where a cape would hang through it. */
	public static boolean hidesCape(ItemStack chest) {
		ArmorSet set = ArmorSet.of(chest);
		return set != null && MODELLED_CHESTS.contains(set);
	}

	public static void init() {
		for (ArmorSet set : ArmorSet.values()) {
			for (ArmorType piece : set.pieces()) {
				if (!hasModel(set, piece)) {
					continue; // drawn flat by the game (assets/delversrealm/equipment)
				}
				ArmorRenderer.register(context -> new RealmArmorRenderer(set.id + "_" + piece.getName()), set.get(piece));
				if (piece == ArmorType.CHESTPLATE) {
					MODELLED_CHESTS.add(set);
				}
			}
		}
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
