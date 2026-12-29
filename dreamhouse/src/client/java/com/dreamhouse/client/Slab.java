package com.dreamhouse.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Many blocks that move as one. They are taken off the world just as they look there, with their light and their shadows, so that nobody
 * sees when the blocks go and this comes.
 */
final class Slab implements Role {
	private record Face(BakedQuad quad, QuadInstance light, float x, float y, float z) {}

	private final Map<ChunkSectionLayer, List<Face>> faces = new EnumMap<>(ChunkSectionLayer.class);
	private final Vec3 hinge;
	private final BiConsumer<Float, PoseStack> moves;
	private final Function<Float, Vec3> eye;
	private float until = Float.MAX_VALUE;

	/** Turns around the hinge as told; the eye is from where it is seen. */
	Slab(Vec3 hinge, Function<Float, Vec3> eye, BiConsumer<Float, PoseStack> moves) {
		this.hinge = hinge;
		this.eye = eye;
		this.moves = moves;
	}

	Slab until(double t) {
		until = (float) t;
		return this;
	}

	/** What they look like now; the blocks themselves stay. */
	void take(Iterable<BlockPos> blocks) {
		Minecraft client = Minecraft.getInstance();
		ClientLevel level = client.level;
		ModelBlockRenderer renderer = new ModelBlockRenderer(true, true, client.getBlockColors());
		for (BlockPos pos : blocks) {
			BlockState state = level.getBlockState(pos);
			if (state.isAir()) {
				continue;
			}
			renderer.tesselateBlock((x, y, z, quad, light) -> {
				QuadInstance copy = new QuadInstance();
				for (int i = 0; i < 4; i++) {
					copy.setColor(i, light.getColor(i));
					copy.setLightCoords(i, light.getLightCoords(i));
				}
				faces.computeIfAbsent(quad.materialInfo().layer(), layer -> new ArrayList<>()).add(new Face(quad, copy, x, y, z));
			}, (float) (pos.getX() - hinge.x), (float) (pos.getY() - hinge.y), (float) (pos.getZ() - hinge.z), level, pos, state, client.getModelManager().getBlockStateModelSet().get(state), state.getSeed(pos));
		}
	}

	/** As big as it is it would not be drawn if just one spot of it were out of sight, so it is where the eye is. */
	@Override
	public Vec3 at(float t) {
		return faces.isEmpty() || t >= until ? null : eye.apply(t);
	}

	@Override
	public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
		Vec3 off = hinge.subtract(eye.apply(t));
		poses.pushPose();
		poses.translate(off.x, off.y, off.z);
		moves.accept(t, poses);
		faces.forEach((layer, all) -> nodes.submitCustomGeometry(poses, switch (layer) {
			case SOLID -> RenderTypes.solidMovingBlock();
			case CUTOUT -> RenderTypes.cutoutMovingBlock();
			case TRANSLUCENT -> RenderTypes.translucentMovingBlock();
		}, (pose, buffer) -> {
			PoseStack each = new PoseStack();
			for (Face face : all) {
				each.pushPose();
				each.mulPose(pose.pose());
				each.translate(face.x, face.y, face.z);
				buffer.putBakedQuad(each.last(), face.quad, face.light);
				each.popPose();
			}
		}));
		poses.popPose();
	}
}
