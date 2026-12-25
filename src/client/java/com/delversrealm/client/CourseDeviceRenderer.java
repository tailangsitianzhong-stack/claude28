package com.delversrealm.client;

import com.delversrealm.dungeon.CourseDevice;
import com.delversrealm.dungeon.CourseWork;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Draws what moves over a chasm, put together from blocks of any size, just where {@link CourseWork} says it is at this moment. */
public class CourseDeviceRenderer extends EntityRenderer<CourseDevice, CourseDeviceRenderer.State> {
	private static final BlockDisplayContext CONTEXT = BlockDisplayContext.create();
	private static final int LIGHT = LightCoordsUtil.pack(12, 0);

	public static class State extends EntityRenderState {
		CourseWork work;
		double time;
		final BlockModelRenderState body = new BlockModelRenderState();
		final BlockModelRenderState metal = new BlockModelRenderState();
		final BlockModelRenderState trim = new BlockModelRenderState();
	}

	private final BlockModelResolver resolver;

	public CourseDeviceRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.resolver = context.getBlockModelResolver();
	}

	/** It reaches far beyond its own place, and there are only a few. */
	@Override
	public boolean shouldRender(CourseDevice device, Frustum frustum, double x, double y, double z) {
		return true;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(CourseDevice device, State state, float partialTick) {
		super.extractRenderState(device, state, partialTick);
		state.work = device.work();
		state.time = Math.floorMod(device.level().getGameTime(), 1_000_000L * CourseWork.ALL_CYCLES) + partialTick;
		BlockState body = switch (state.work.kind()) {
			case BOULDER -> Blocks.RED_SANDSTONE.defaultBlockState();
			case SPEARS -> Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState();
			default -> device.stone();
		};
		resolver.update(state.body, body, CONTEXT);
		resolver.update(state.metal, Blocks.IRON_BLOCK.defaultBlockState(), CONTEXT);
		resolver.update(state.trim, (state.work.kind() == CourseWork.Kind.BOULDER ? Blocks.CUT_RED_SANDSTONE : Blocks.GOLD_BLOCK).defaultBlockState(), CONTEXT);
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.work != null) {
			poses.pushPose();
			switch (state.work.kind()) {
				case RAM -> ram(state, poses, collector);
				case SPEARS -> spears(state, poses, collector);
				case PENDULUM -> pendulum(state, poses, collector);
				case BOULDER -> boulder(state, poses, collector);
				default -> {
				}
			}
			poses.popPose();
		}
		super.submit(state, poses, collector, camera);
	}

	/** A block pulled to that size around its middle. */
	private static void box(BlockModelRenderState block, PoseStack poses, SubmitNodeCollector collector, double x, double y, double z, double wide, double high, double deep) {
		poses.pushPose();
		poses.translate(x - wide / 2.0, y - high / 2.0, z - deep / 2.0);
		poses.scale((float) wide, (float) high, (float) deep);
		block.submit(poses, collector, LIGHT, OverlayTexture.NO_OVERLAY, 0);
		poses.popPose();
	}

	/** From here on it comes out towards positive z. */
	private static void face(State state, PoseStack poses) {
		poses.mulPose(Axis.YP.rotationDegrees(-state.work.facing().toYRot()));
	}

	private static void ram(State state, PoseStack poses, SubmitNodeCollector collector) {
		CourseWork work = state.work;
		double out = work.out(state.time) * work.length();
		face(state, poses);
		double wide = work.width() - 0.06;
		box(state.body, poses, collector, 0.0, 0.92, out - 0.12, wide, 1.7, 0.3);
		box(state.trim, poses, collector, 0.0, 1.72, out - 0.1, wide + 0.04, 0.12, 0.3);
		box(state.trim, poses, collector, 0.0, 0.12, out - 0.1, wide + 0.04, 0.12, 0.3);
		if (out > 0.2) {
			for (double y : new double[] {0.55, 1.3}) {
				box(state.metal, poses, collector, 0.0, y, out / 2.0 - 0.1, 0.24, 0.24, out);
			}
		}
	}

	private static void spears(State state, PoseStack poses, SubmitNodeCollector collector) {
		CourseWork work = state.work;
		double out = work.out(state.time) * work.length() - 0.05;
		face(state, poses);
		int columns = (int) Math.round(work.width() * 2.0);
		for (int column = 0; column < columns; column++) {
			for (int row = 0; row < 3; row++) {
				double x = (column + 0.5) / columns * work.width() - work.width() / 2.0;
				double y = 0.35 + row * 0.55 + (column % 2) * 0.14;
				// the holes they come out of can always be seen
				box(state.metal, poses, collector, x, y, 0.0, 0.22, 0.22, 0.04);
				box(state.body, poses, collector, x, y, out / 2.0 - 0.3, 0.08, 0.08, out);
				box(state.metal, poses, collector, x, y, out - 0.2, 0.15, 0.15, 0.2);
				box(state.metal, poses, collector, x, y, out - 0.05, 0.08, 0.08, 0.2);
			}
		}
	}

	private static void pendulum(State state, PoseStack poses, SubmitNodeCollector collector) {
		CourseWork work = state.work;
		double length = work.length();
		// x runs across the way, to where the blade swings
		Vec3 across = work.across();
		poses.mulPose(Axis.YP.rotation((float) Math.atan2(-across.z, across.x)));
		box(state.body, poses, collector, 0.0, -0.2, 0.0, 0.9, 0.5, 0.9);
		poses.mulPose(Axis.ZP.rotation((float) work.angle(state.time)));
		box(state.trim, poses, collector, 0.0, -0.3, 0.0, 0.5, 0.5, 1.0);
		box(state.metal, poses, collector, 0.0, -length / 2.0, 0.0, 0.12, length, 0.12);
		// a half moon, thinner at its edge
		double r = CourseWork.BLADE;
		int slices = 8;
		for (int i = 0; i < slices; i++) {
			double y = (i + 0.5) / slices * r * 1.35 - r;
			double half = Math.sqrt(Math.max(0.0, r * r - y * y));
			box(state.metal, poses, collector, 0.0, -length + y, 0.0, half * 2.0, r * 1.35 / slices + 0.005, 0.1);
			box(state.metal, poses, collector, 0.0, -length + y, 0.0, half * 2.0 - 0.25, r * 1.35 / slices + 0.003, 0.2);
		}
		box(state.trim, poses, collector, 0.0, -length + r * 0.4, 0.0, 1.1, 0.16, 0.26);
	}

	private static void boulder(State state, PoseStack poses, SubmitNodeCollector collector) {
		CourseWork work = state.work;
		Vec3 middle = work.boulder(state.time);
		if (middle == null) {
			return;
		}
		Vec3 from = middle.subtract(work.place());
		poses.translate(from.x, from.y, from.z);
		face(state, poses);
		poses.mulPose(Axis.XP.rotation((float) work.rolled(state.time)));
		double r = CourseWork.BOULDER_SIZE * 0.97;
		// boxes whose corners all lie on the ball
		double[][] boxes = {{1.8, 0.62, 0.62}, {1.55, 0.9, 0.9}, {1.16, 1.16, 1.16}, {1.4, 1.4, 0.3}};
		for (double[] b : boxes) {
			for (int turn = 0; turn < 3; turn++) {
				double x = b[turn] * r;
				double y = b[(turn + 1) % 3] * r;
				double z = b[(turn + 2) % 3] * r;
				box(b[0] < 1.45 && b[2] < 0.5 ? state.trim : state.body, poses, collector, 0.0, 0.0, 0.0, x, y, z);
			}
		}
	}
}
