package com.checkmate.client;

import com.checkmate.Checkmate;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** One's own hand, held and swung the way the game does it, but it is the hand of whom the film is about. */
final class Hand {
	private static final Identifier SKIN = Checkmate.id("textures/entity/miner.png");
	private static ModelPart arm;

	private Hand() {}

	/** Something that is held like an item and is none. */
	interface Thing {
		void draw(PoseStack poses, SubmitNodeCollector nodes, int light);
	}

	static ItemStackRenderState item(ItemStack stack, ItemDisplayContext how) {
		ItemStackRenderState state = new ItemStackRenderState();
		Minecraft client = Minecraft.getInstance();
		client.getItemModelResolver().updateForTopItem(state, stack, how, client.level, null, 0);
		return state;
	}

	private static float sin(double turns) {
		return (float) Math.sin(turns * Math.PI);
	}

	/** On an upright screen the hand is further in, or nobody would see it. */
	static void draw(Gamer.Now now, ItemStack holds, Thing thing, boolean upright, PoseStack poses, SubmitNodeCollector nodes) {
		int light = LevelRenderer.getLightCoords(Minecraft.getInstance().level, BlockPos.containing(now.eyes()));
		poses.pushPose();
		poses.mulPose(Axis.XP.rotationDegrees((now.pitch() - now.lagPitch()) * 0.1f));
		poses.mulPose(Axis.YP.rotationDegrees((now.yaw() - now.lagYaw()) * 0.1f));
		double hit = now.swing();
		double root = Math.sqrt(hit);
		if (upright) {
			// turned around the eye, so that it looks as it always does
			poses.mulPose(Axis.YP.rotationDegrees(holds.isEmpty() && thing == null ? 15 - 13 * sin(root) : 23 - 12 * sin(root)));
			poses.translate(0, 0.05f, -0.12f);
		}
		float down = (now.hand() - 1) * 0.6f;
		if (holds.isEmpty() && thing == null) {
			arm(hit, root, down, light, poses, nodes);
		} else {
			poses.translate(0.56f, -0.52f + down, -0.72f);
			poses.translate(-0.4f * sin(root), 0.2f * sin(root * 2), -0.2f * sin(hit));
			poses.mulPose(Axis.YP.rotationDegrees(45 - 20 * sin(hit * hit)));
			poses.mulPose(Axis.ZP.rotationDegrees(-20 * sin(root)));
			poses.mulPose(Axis.XP.rotationDegrees(-80 * sin(root)));
			poses.mulPose(Axis.YP.rotationDegrees(-45));
			if (thing != null) {
				thing.draw(poses, nodes, light);
			} else {
				item(holds, ItemDisplayContext.FIRST_PERSON_RIGHT_HAND).submit(poses, nodes, light, OverlayTexture.NO_OVERLAY, 0);
			}
		}
		poses.popPose();
	}

	private static void arm(double hit, double root, float down, int light, PoseStack poses, SubmitNodeCollector nodes) {
		if (arm == null) {
			arm = LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64).bakeRoot().getChild("right_arm");
		}
		poses.translate(0.64f - 0.3f * sin(root), -0.6f + 0.4f * sin(root * 2) + down, -0.72f - 0.4f * sin(hit));
		poses.mulPose(Axis.YP.rotationDegrees(45 + 70 * sin(root)));
		poses.mulPose(Axis.ZP.rotationDegrees(-20 * sin(hit * hit)));
		poses.translate(-1, 3.6f, 3.5f);
		poses.mulPose(Axis.ZP.rotationDegrees(120));
		poses.mulPose(Axis.XP.rotationDegrees(200));
		poses.mulPose(Axis.YP.rotationDegrees(-135));
		poses.translate(5.6f, 0, 0);
		arm.resetPose();
		arm.zRot = 0.1f;
		nodes.submitModelPart(arm, poses, RenderTypes.entityTranslucent(SKIN), light, OverlayTexture.NO_OVERLAY, null);
	}

	/** How everything rocks while one walks; the same for the hand as for all else. */
	static void rock(Gamer.Now now, PoseStack poses) {
		float far = -now.walked() * Mth.PI;
		float much = now.bob();
		poses.translate(Mth.sin(far) * much * 0.5f, -Math.abs(Mth.cos(far) * much), 0);
		poses.mulPose(Axis.ZP.rotationDegrees(Mth.sin(far) * much * 3));
		poses.mulPose(Axis.XP.rotationDegrees(Math.abs(Mth.cos(far - 0.2f) * much) * 5));
	}
}
