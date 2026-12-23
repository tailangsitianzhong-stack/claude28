package com.delversrealm.client.monster;

import com.delversrealm.enemy.CrystalSpike;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;

/** Draws a spike as three blocks of its crystal, one out of the other, each thinner than the last. */
public class CrystalSpikeRenderer extends EntityRenderer<CrystalSpike, CrystalSpikeRenderer.State> {
	private static final BlockDisplayContext CONTEXT = BlockDisplayContext.create();
	/** Where each block starts and ends, in parts of the height, and how wide it is, in parts of the height too. */
	private static final float[][] BLOCKS = {{-0.1f, 0.5f, 0.32f}, {0.4f, 0.8f, 0.21f}, {0.72f, 1.0f, 0.11f}};

	public static class State extends EntityRenderState {
		final BlockModelRenderState block = new BlockModelRenderState();
		float height;
		float risen;
		float yaw;
	}

	private final BlockModelResolver resolver;

	public CrystalSpikeRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.resolver = context.getBlockModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(CrystalSpike spike, State state, float partialTick) {
		super.extractRenderState(spike, state, partialTick);
		state.height = spike.height();
		state.risen = spike.risen(partialTick);
		state.yaw = spike.getYRot();
		resolver.update(state.block, spike.crystal(), CONTEXT);
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.risen > 0.0f && !state.block.isEmpty()) {
			poses.pushPose();
			poses.translate(0.0f, state.height * (state.risen - 1.0f), 0.0f);
			poses.mulPose(Axis.YP.rotationDegrees(state.yaw));
			poses.mulPose(Axis.XP.rotationDegrees(9.0f)); // none grows quite straight
			for (int i = 0; i < BLOCKS.length; i++) {
				float[] block = BLOCKS[i];
				float width = block[2] * state.height;
				poses.pushPose();
				poses.mulPose(Axis.YP.rotationDegrees(i * 31.0f));
				poses.translate(-width / 2.0f, block[0] * state.height, -width / 2.0f);
				poses.scale(width, (block[1] - block[0]) * state.height, width);
				state.block.submit(poses, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, state.outlineColor);
				poses.popPose();
			}
			poses.popPose();
		}
		super.submit(state, poses, collector, camera);
	}
}
