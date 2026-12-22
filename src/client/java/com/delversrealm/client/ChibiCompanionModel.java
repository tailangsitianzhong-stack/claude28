package com.delversrealm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;

/** The chibi companion: a short humanoid with hair, skirts and job gear that sway as she moves. */
public class ChibiCompanionModel extends ChibiHumanoidModel {
	/** Held items are drawn smaller and at the end of the short arms. */
	private static final float ITEM_SCALE = 0.7f;
	private static final float HAND_LENGTH = 5.0f;

	private final ModelPart tailRight;
	private final ModelPart tailLeft;
	private final ModelPart skirt;
	private final ModelPart backHair;
	private final ModelPart headgear;
	private final ModelPart shield;

	public ChibiCompanionModel(CompanionGeometry geometry) {
		super(geometry.root());
		this.tailRight = geometry.find("twintail_r");
		this.tailLeft = geometry.find("twintail_l");
		this.skirt = geometry.find("skirt");
		this.backHair = geometry.find("back_hair");
		this.headgear = geometry.find("headgear");
		this.shield = geometry.find("shield");
	}

	@Override
	public void setupAnim(CompanionRenderState state) {
		super.setupAnim(state);
		float walk = state.walkAnimationPos * 0.6662f;
		float amount = Math.min(state.walkAnimationSpeed, 1.0f);
		float idle = Mth.sin(state.ageInTicks * 0.08f) * 0.03f;
		if (tailRight != null && tailLeft != null) {
			float swing = Mth.cos(walk * 2.0f) * 0.12f * amount;
			tailRight.zRot = 0.06f + idle + swing;
			tailLeft.zRot = -0.06f - idle - swing;
			float back = 0.1f * amount + Math.max(0.0f, -this.head.xRot) * 0.6f;
			tailRight.xRot = back;
			tailLeft.xRot = back;
		}
		if (skirt != null) {
			skirt.xRot = Mth.cos(walk) * 0.06f * amount;
		}
		if (backHair != null) {
			backHair.xRot = 0.05f * amount + idle;
		}
		if (headgear != null) {
			headgear.visible = !CompanionRenderer.SHOW_ARMOR || !HumanoidArmorLayer.shouldRender(state.headEquipment, EquipmentSlot.HEAD);
		}
		if (shield != null) {
			shield.visible = state.showShield;
		}
	}

	@Override
	public void translateToHand(HumanoidRenderState state, HumanoidArm arm, PoseStack poseStack) {
		super.translateToHand(state, arm, poseStack);
		// vanilla puts the item 10 px down the arm; ours ends after 5 px
		poseStack.translate(0.0f, (HAND_LENGTH - 10.0f * ITEM_SCALE) / 16.0f, 0.0f);
		poseStack.scale(ITEM_SCALE, ITEM_SCALE, ITEM_SCALE);
	}
}
