package com.delversrealm.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;

/** A humanoid model with narrow chibi shoulders. */
public class ChibiHumanoidModel extends HumanoidModel<CompanionRenderState> {
	/** Distance from the body's centre to a shoulder joint (vanilla: 5). */
	public static final float SHOULDER = 3.75f;

	public ChibiHumanoidModel(ModelPart root) {
		super(root);
	}

	@Override
	public void setupAnim(CompanionRenderState state) {
		super.setupAnim(state);
		if (state.attackTime > 0.0f) {
			// the vanilla swing moves the arms around a 5-pixel radius; keep them on our shoulders
			float k = SHOULDER / 5.0f;
			rightArm.x *= k;
			rightArm.z *= k;
			leftArm.x *= k;
			leftArm.z *= k;
		}
	}
}
