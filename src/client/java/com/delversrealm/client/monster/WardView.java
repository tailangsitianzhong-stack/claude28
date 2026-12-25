package com.delversrealm.client.monster;

import com.delversrealm.DelversRealm;
import com.delversrealm.enemy.WardedBoss;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/** The barrier around a {@link WardedBoss}: a globe of light that turns slowly, closes when it strikes its pose and bursts in the end. */
final class WardView {
	private static final int AROUND = 24;
	private static final int UP = 12;
	/** Ticks of the pose after which it starts to close. */
	private static final float CLOSES = 8.0f;
	private static final float BURSTS = 10.0f;
	private static final RenderType LOOK = RenderTypes.entityTranslucentEmissive(DelversRealm.id("textures/entity/ward.png"));

	private WardView() {}

	/** What of it is to be seen at this moment: how large it is (1: as always) and how clearly. */
	static void extract(WardedBoss boss, MonsterRenderState state) {
		state.wardSize = 1.0f;
		state.ward = 0.0f;
		state.wardColour = boss.wardColour();
		if (state.action == null || state.deathTime > 0 || state.dyingTime >= 0 || boss.isInvisible()) { // unseen, it has none that could be seen
			return;
		}
		float t = state.actionTime;
		switch (state.action) {
			case POSE -> {
				float closed = Mth.clamp((t - CLOSES) / (WardedBoss.POSE - CLOSES), 0.0f, 1.0f);
				state.ward = closed;
				state.wardSize = 0.6f + 0.4f * closed * (2.0f - closed);
			}
			case GUARD -> state.ward = 1.0f;
			case UNLEASH -> {
				if (t < WardedBoss.UNLEASHED) {
					state.ward = 1.0f;
					state.wardSize = 1.0f - 0.15f * t / WardedBoss.UNLEASHED + (t % 4.0f < 2.0f ? 0.02f : 0.0f);
				} else {
					burst(state, t - WardedBoss.UNLEASHED, 2.6f);
				}
			}
			case STAGGER -> burst(state, t, 0.35f);
			default -> {}
		}
	}

	private static void burst(MonsterRenderState state, float t, float grows) {
		if (t < BURSTS) {
			state.ward = 1.0f - t / BURSTS;
			state.wardSize = 1.0f + grows * t / BURSTS;
		}
	}

	static void submit(MonsterRenderState state, PoseStack poses, SubmitNodeCollector collector) {
		poses.pushPose();
		poses.translate(0.0, WardedBoss.WARD_UP, 0.0);
		float radius = (float) WardedBoss.WARD * state.wardSize;
		float turn = state.ageInTicks * 0.004f;
		int colour = ARGB.color((int) (state.ward * 190.0f), state.wardColour);
		collector.submitCustomGeometry(poses, LOOK, (pose, buffer) -> {
			for (int i = 0; i < AROUND; i++) {
				for (int j = 0; j < UP; j++) {
					corner(pose, buffer, radius, turn, i, j, colour);
					corner(pose, buffer, radius, turn, i, j + 1, colour);
					corner(pose, buffer, radius, turn, i + 1, j + 1, colour);
					corner(pose, buffer, radius, turn, i + 1, j, colour);
				}
			}
		});
		poses.popPose();
	}

	private static void corner(PoseStack.Pose pose, VertexConsumer buffer, float radius, float turn, int i, int j, int colour) {
		double around = Math.PI * 2.0 * i / AROUND + turn * Math.PI * 2.0;
		double up = Math.PI * j / UP - Math.PI / 2.0;
		float x = (float) (Math.cos(up) * Math.cos(around));
		float y = (float) Math.sin(up);
		float z = (float) (Math.cos(up) * Math.sin(around));
		buffer.addVertex(pose, x * radius, y * radius, z * radius).setColor(colour).setUv(i * 8.0f / AROUND, j * 4.0f / UP).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0.0f, 1.0f, 0.0f);
	}
}
