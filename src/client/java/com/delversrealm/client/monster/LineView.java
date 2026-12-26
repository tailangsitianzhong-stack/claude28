package com.delversrealm.client.monster;

import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.GaolEye;
import com.delversrealm.enemy.GaolerKing;
import com.delversrealm.enemy.Overseer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** What reaches from the gaoler king through the room: the light of the eyes in the walls, and the chains he throws. */
final class LineView {
	/** Adds to what is behind it, so that it shines where its layers lie over each other. */
	private static final RenderType LIGHT = RenderTypes.lightning();
	private static final RenderType IRON = RenderTypes.entityCutout(Identifier.withDefaultNamespace("textures/block/iron_chain.png"));
	private static final float THIN = 0.03f;
	private static final float WIDE = 0.24f;
	/** When his chains leave his back, and how long they are on their way. */
	private static final float THROWN = 24.0f;
	private static final float FLIES = 3.0f;
	/** Where they hang, to his right, up and behind him, and how far from the middle of the lane each of them ends. */
	private static final float[][] HUNG = {{0.5f, 2.4f, 1.0f, 0.35f}, {-0.5f, 2.4f, 1.0f, -0.35f}, {0.25f, 2.7f, 1.0f, 0.15f}, {-0.25f, 2.7f, 1.0f, -0.15f}};

	/** The one chain of the captain of the gaol, out of his hand, and when it flies. */
	private static final float[][] IN_HAND = {{0.3f, 1.9f, -0.6f, 0.0f}};
	private static final float CAPTAIN_THROWS = 20.0f;

	private LineView() {}

	static void extract(DungeonMonster monster, MonsterRenderState state, float partialTick) {
		state.line = null;
		if (monster.isInvisible()) {
			return;
		}
		if (monster instanceof GaolEye eye) {
			Vec3 line = eye.line(partialTick);
			if (line.lengthSqr() < 0.01) {
				return;
			}
			state.line = line;
			boolean burns = state.action == DungeonMonster.Action.FIRE;
			float t = state.actionTime;
			state.lineWidth = burns ? Mth.lerp(Mth.clamp((t - 1.0f) / 2.0f, 0.0f, 1.0f), THIN, WIDE) * (1.0f + 0.12f * Mth.sin(t * 2.4f)) : THIN;
			state.lineShines = burns ? 1.0f : 0.25f + 0.45f * Mth.clamp(t / 24.0f, 0.0f, 1.0f);
		} else if (monster instanceof GaolerKing king && !king.isGrown() && king.chains() != null) {
			state.line = king.chains();
			state.lineWidth = Mth.clamp((state.actionTime - THROWN) / FLIES, 0.05f, 1.0f); // how much of the way they have flown
			state.lineShines = 0.0f;
			state.chains = HUNG;
		} else if (monster instanceof Overseer captain && captain.chain() != null) {
			state.line = captain.chain();
			state.lineWidth = Mth.clamp((state.actionTime - CAPTAIN_THROWS) / FLIES, 0.05f, 1.0f);
			state.lineShines = 0.0f;
			state.chains = IN_HAND;
		}
	}

	static void submit(MonsterRenderState state, PoseStack poses, SubmitNodeCollector collector) {
		if (state.lineShines > 0.0f) {
			poses.pushPose();
			poses.translate(0.0f, state.boundingBoxHeight / 2.0f, 0.0f);
			Vec3 way = state.line;
			float width = state.lineWidth;
			int shines = (int) (state.lineShines * 255.0f);
			collector.submitCustomGeometry(poses, LIGHT, (pose, buffer) -> {
				beam(pose, buffer, way, width, shines << 24 | 0xE8FBFF);
				if (width > THIN * 2.0f) {
					beam(pose, buffer, way, width * 1.9f, 0x804090FF);
					beam(pose, buffer, way, width * 3.0f, 0x402060FF);
				}
			});
			poses.popPose();
			return;
		}
		float[][] chains = state.chains;
		double yaw = Math.toRadians(state.bodyRot);
		Vec3 facing = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
		Vec3 right = new Vec3(-facing.z, 0.0, facing.x);
		int light = state.lightCoords;
		collector.submitCustomGeometry(poses, IRON, (pose, buffer) -> {
			for (float[] hung : chains) {
				Vec3 from = right.scale(hung[0]).add(0.0, hung[1], 0.0).subtract(facing.scale(hung[2]));
				Vec3 to = state.line.add(right.scale(hung[3]));
				chain(pose, buffer, from, from.lerp(to, state.lineWidth), light);
			}
		});
	}

	/** Two directions at right angles to a line and to each other. */
	private static Vec3[] across(Vec3 way) {
		Vec3 along = way.normalize();
		Vec3 side = along.cross(Math.abs(along.y) > 0.95 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0)).normalize();
		return new Vec3[] {side, along.cross(side)};
	}

	/** A beam with four sides. */
	private static void beam(PoseStack.Pose pose, VertexConsumer buffer, Vec3 way, float width, int colour) {
		Vec3[] across = across(way);
		Vec3 a = across[0].scale(width / 2.0f);
		Vec3 b = across[1].scale(width / 2.0f);
		Vec3[] corners = {a.add(b), b.subtract(a), a.add(b).scale(-1.0), a.subtract(b)};
		for (int i = 0; i < 4; i++) {
			Vec3 one = corners[i];
			Vec3 two = corners[(i + 1) % 4];
			corner(pose, buffer, one, colour, 0.0f, 0.0f, LightCoordsUtil.FULL_BRIGHT);
			corner(pose, buffer, one.add(way), colour, 0.0f, 1.0f, LightCoordsUtil.FULL_BRIGHT);
			corner(pose, buffer, two.add(way), colour, 1.0f, 1.0f, LightCoordsUtil.FULL_BRIGHT);
			corner(pose, buffer, two, colour, 1.0f, 0.0f, LightCoordsUtil.FULL_BRIGHT);
		}
	}

	/** Links one after the other, each turned against the one before, as the chain of the game has them. */
	private static void chain(PoseStack.Pose pose, VertexConsumer buffer, Vec3 from, Vec3 to, int light) {
		Vec3 way = to.subtract(from);
		double length = way.length();
		if (length < 0.05) {
			return;
		}
		Vec3[] across = across(way);
		Vec3 along = way.normalize();
		for (double at = 0.0; at < length; at += 1.0) {
			double end = Math.min(length, at + 1.0);
			for (int i = 0; i < 2; i++) {
				Vec3 side = across[i].scale(0.14);
				Vec3 one = from.add(along.scale(at));
				Vec3 two = from.add(along.scale(end));
				float u = i * 3.0f / 16.0f;
				float v = (float) (end - at);
				for (int face = 0; face < 2; face++) { // both sides of it
					Vec3 s = face == 0 ? side : side.scale(-1.0);
					float u0 = face == 0 ? u : u + 3.0f / 16.0f;
					float u1 = face == 0 ? u + 3.0f / 16.0f : u;
					corner(pose, buffer, one.subtract(s), -1, u0, 0.0f, light);
					corner(pose, buffer, one.add(s), -1, u1, 0.0f, light);
					corner(pose, buffer, two.add(s), -1, u1, v, light);
					corner(pose, buffer, two.subtract(s), -1, u0, v, light);
				}
			}
		}
	}

	private static void corner(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, int colour, float u, float v, int light) {
		buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(colour).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
				.setNormal(pose, 0.0f, 1.0f, 0.0f);
	}
}
