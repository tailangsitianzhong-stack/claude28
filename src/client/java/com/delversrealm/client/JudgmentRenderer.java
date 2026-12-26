package com.delversrealm.client;

import com.delversrealm.enemy.Judgment;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Draws the floor in its four colours, a sigil on either side of the archbishop, which has the colour that is safe, and a mark around the own player. */
public class JudgmentRenderer extends PropRenderer<Judgment, JudgmentRenderer.State> {
	/** How far above the floor the light lies. */
	private static final float ABOVE = 0.04f;
	/** Of the sigils: how much larger than their model, and where they are: towards the pulpit, to either side and up. From the top of the nave that is beside the floor. */
	private static final float SIGIL = 1.5f;
	private static final double SIGIL_AHEAD = 9.0;
	private static final double SIGIL_SIDE = 7.0;
	private static final double SIGIL_UP = 10.0;
	private static final int APPEARS = 10;
	private static final int BURSTS = 12;

	public static class State extends EntityRenderState {
		final int[] hues = new int[(2 * Judgment.REACH + 1) * (2 * Judgment.REACH + 1)];
		float painted;
		float called;
		float burning;
		float ended;
		int hue;
		boolean helps;
		Vec3 ahead = Vec3.ZERO;
		float yaw;
		/** Where the own player stands, or null. */
		Vec3 own;
	}

	public JudgmentRenderer(EntityRendererProvider.Context context) {
		super(context, "judgment_sigil", true, geometry -> {
			KeyframeAnimation appear = geometry.animation("appear", (part, channel) -> true);
			KeyframeAnimation idle = geometry.animation("idle", (part, channel) -> true);
			KeyframeAnimation burst = geometry.animation("burst", (part, channel) -> true);
			return state -> {
				if (state.burning >= 0.0f) {
					burst.apply((long) (Math.min(state.burning, BURSTS - 0.1f) * 50.0f), 1.0f);
				} else if (state.called < APPEARS) {
					appear.apply((long) (Math.max(state.called, 0.0f) * 50.0f), 1.0f);
				} else {
					idle.apply((long) ((state.called - APPEARS) * 50.0f), 1.0f);
				}
			};
		});
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public boolean shouldRender(Judgment judgment, Frustum frustum, double x, double y, double z) {
		return true; // it fills the room
	}

	@Override
	protected int tint(State state) {
		return 0xFF000000 | Judgment.Hue.values()[state.hue].colour;
	}

	@Override
	public void extractRenderState(Judgment judgment, State state, float partialTick) {
		super.extractRenderState(judgment, state, partialTick);
		int i = 0;
		for (int x = -Judgment.REACH; x <= Judgment.REACH; x++) {
			for (int z = -Judgment.REACH; z <= Judgment.REACH; z++) {
				state.hues[i++] = Judgment.isFloor(x, z) ? judgment.hueAt(x, z).ordinal() : -1;
			}
		}
		state.painted = judgment.sincePainted(partialTick);
		state.called = judgment.sinceCalled(partialTick);
		state.burning = judgment.sinceBurning(partialTick);
		state.ended = judgment.sinceEnd(partialTick);
		state.hue = judgment.called() == null ? -1 : judgment.called().ordinal();
		state.helps = judgment.helps();
		state.ahead = Vec3.atLowerCornerOf(judgment.forward().getUnitVec3i());
		state.yaw = judgment.forward().getOpposite().toYRot();
		state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
		var player = Minecraft.getInstance().player;
		state.own = player != null && SkyView.isUp() ? player.getPosition(partialTick).subtract(judgment.position()) : null;
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.painted >= 0.0f && state.ended < 6.0f) {
			collector.submitCustomGeometry(poses, LightQuads.TYPE, (pose, buffer) -> floor(state, pose, buffer));
		}
		if (state.own != null) {
			collector.order(1).submitCustomGeometry(poses, LightQuads.TYPE, (pose, buffer) -> {
				Vec3 at = new Vec3(state.own.x, Math.max(state.own.y, 0.0) + ABOVE * 2.0, state.own.z);
				float beats = 0.06f * Mth.sin(state.ageInTicks * 0.4f);
				LightQuads.ring(pose, buffer, at, 0.62f + beats, 1.0f + beats, 0xFF101018);
				LightQuads.ring(pose, buffer, at.add(0.0, 0.02, 0.0), 0.68f + beats, 0.94f + beats, 0xFFFFFFFF);
			});
		}
		if (state.hue >= 0 && state.burning < BURSTS) {
			for (int side = -1; side <= 1; side += 2) {
				Vec3 at = state.ahead.scale(SIGIL_AHEAD).add(new Vec3(-state.ahead.z, 0.0, state.ahead.x).scale(side * SIGIL_SIDE));
				poses.pushPose();
				poses.translate(at.x, SIGIL_UP - 1.25 * SIGIL, at.z);
				poses.mulPose(Axis.YP.rotationDegrees(180.0f - state.yaw));
				poses.scale(SIGIL, SIGIL, SIGIL);
				toModel(poses);
				draw(state, poses, collector, true);
				poses.popPose();
			}
		}
		super.submit(state, poses, collector, camera);
	}

	private static void floor(State state, PoseStack.Pose pose, VertexConsumer buffer) {
		float leaves = Mth.clamp(Math.max((state.burning - Judgment.BURNING) / 5.0f, state.ended / 5.0f), 0.0f, 1.0f);
		if (leaves >= 1.0f) {
			return;
		}
		int i = 0;
		for (int x = -Judgment.REACH; x <= Judgment.REACH; x++) {
			for (int z = -Judgment.REACH; z <= Judgment.REACH; z++) {
				int hue = state.hues[i++];
				if (hue < 0) {
					continue;
				}
				// it spreads from the middle, one square after the other
				float in = Mth.clamp((state.painted - (float) Math.hypot(x, z) * (Judgment.LIGHTS - 5) / 16.0f) / 5.0f, 0.0f, 1.0f);
				if (in <= 0.0f) {
					continue;
				}
				boolean safe = hue == state.hue;
				float light = 0.94f;
				int colour = -1;
				if (state.hue >= 0) {
					if (state.burning >= 0.0f) {
						if (!safe) { // white hot, then dying embers
							float heat = Mth.clamp(1.0f - state.burning / Judgment.BURNING, 0.0f, 1.0f);
							float flicker = 0.8f + 0.2f * Mth.sin(x * 12.9f + z * 78.2f + state.burning * 2.0f);
							blaze(pose, buffer, x, z, ARGB.color(Mth.lerp(heat, 0.55f, 0.95f) * (1.0f - leaves), ARGB.colorFromFloat(1.0f, 1.0f, Mth.lerp(heat, 0.18f, 0.72f) * flicker, Mth.lerp(heat, 0.03f, 0.25f) * flicker)));
							continue;
						}
						light = 1.0f;
					} else if (safe) {
						light = state.helps ? 0.94f + 0.06f * Mth.sin(state.called * 0.5f) : light;
					} else if (state.helps) {
						light = Mth.lerp(Mth.clamp(state.called / 8.0f, 0.0f, 1.0f), light, 0.32f);
					}
					if (!safe && state.burning > -16.0f && Mth.sin(state.burning * 1.3f) > 0.0f) { // about to burn
						colour = ARGB.colorFromFloat(1.0f, 1.0f, 0.62f, 0.45f);
						light = Math.max(light, 0.7f);
					}
				}
				int shade = ARGB.color((in * (1.0f - leaves)) * 0.96f, ARGB.scaleRGB(colour, light));
				LightQuads.glass(pose, buffer, hue, x, ABOVE, z, 0.5f * in, shade);
			}
		}
	}

	private static void blaze(PoseStack.Pose pose, VertexConsumer buffer, int x, int z, int colour) {
		LightQuads.light(pose, buffer, new Vec3(x - 0.5, ABOVE, z - 0.5), new Vec3(x - 0.5, ABOVE, z + 0.5), new Vec3(x + 0.5, ABOVE, z + 0.5), new Vec3(x + 0.5, ABOVE, z - 0.5), colour, colour);
	}
}
