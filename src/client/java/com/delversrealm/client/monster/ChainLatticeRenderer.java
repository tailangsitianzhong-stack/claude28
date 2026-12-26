package com.delversrealm.client.monster;

import com.delversrealm.client.LightQuads;
import com.delversrealm.enemy.ChainLattice;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Draws the lines along which chains are going to come out of the floor, and then the chains. */
public class ChainLatticeRenderer extends EntityRenderer<ChainLattice, ChainLatticeRenderer.State> {
	private static final int LIGHT = 0xC07BFF;
	/** The chains above each other on every line; they leave the view free for whoever stands between them. */
	private static final double[] HEIGHTS = {0.3, 0.95};
	private static final double SUNK = 1.4;
	/** Ticks they need to come, and to go. */
	private static final float COMES = 2.0f;
	private static final float GOES = 4.0f;

	public static class State extends EntityRenderState {
		double half;
		double first;
		float ripe;
		float risen;
	}

	public ChainLatticeRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public boolean shouldRender(ChainLattice lattice, Frustum frustum, double x, double y, double z) {
		return true;
	}

	@Override
	public void extractRenderState(ChainLattice lattice, State state, float partialTick) {
		super.extractRenderState(lattice, state, partialTick);
		state.half = lattice.half();
		state.first = lattice.first();
		state.ripe = lattice.ripe(partialTick);
		state.risen = lattice.risen(partialTick);
	}

	/** Both ends of every line, on the floor. */
	private static List<Vec3[]> lines(State state) {
		List<Vec3[]> lines = new ArrayList<>();
		for (double at = state.first; at <= state.half; at += ChainLattice.GAP) {
			lines.add(new Vec3[] {new Vec3(at, 0.0, -state.half), new Vec3(at, 0.0, state.half)});
			lines.add(new Vec3[] {new Vec3(-state.half, 0.0, at), new Vec3(state.half, 0.0, at)});
		}
		return lines;
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		List<Vec3[]> lines = lines(state);
		float shown = state.risen < 0.0f ? 0.5f + 0.45f * state.ripe : 0.8f * Mth.clamp(1.0f - state.risen / ChainLattice.STAYS, 0.0f, 1.0f);
		// it gets as wide as what is going to hit
		double wide = ChainLattice.WIDE * (state.risen < 0.0f ? 0.25 + 0.75 * state.ripe : 1.0);
		collector.submitCustomGeometry(poses, LightQuads.TYPE, (pose, buffer) -> {
			for (int i = 0; i < lines.size(); i++) {
				Vec3 from = lines.get(i)[0].add(0.0, 0.04 + 0.01 * (i % 2), 0.0);
				Vec3 to = lines.get(i)[1].add(0.0, 0.04 + 0.01 * (i % 2), 0.0);
				Vec3 side = to.subtract(from).normalize().yRot(Mth.HALF_PI);
				int faint = LightQuads.shade(LIGHT, 0.45f * shown);
				int edge = LightQuads.shade(LIGHT, shown);
				LightQuads.light(pose, buffer, from.add(side.scale(wide)), to.add(side.scale(wide)), to.subtract(side.scale(wide)), from.subtract(side.scale(wide)), faint, faint);
				for (int sign = -1; sign <= 1; sign += 2) {
					Vec3 out = side.scale(ChainLattice.WIDE * sign).add(0.0, 0.01, 0.0);
					Vec3 in = side.scale((ChainLattice.WIDE - 0.07) * sign).add(0.0, 0.01, 0.0);
					LightQuads.light(pose, buffer, from.add(out), to.add(out), to.add(in), from.add(in), edge, edge);
				}
			}
		});
		if (state.risen >= 0.0f) {
			float up = Math.min(Mth.clamp((state.risen + 1.0f) / COMES, 0.0f, 1.0f), Mth.clamp((ChainLattice.STAYS - state.risen) / GOES, 0.0f, 1.0f));
			int light = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(state.lightCoords), 11), LightCoordsUtil.sky(state.lightCoords));
			collector.submitCustomGeometry(poses, LineView.IRON, (pose, buffer) -> {
				for (Vec3[] line : lines) {
					for (double height : HEIGHTS) {
						Vec3 lift = new Vec3(0.0, height - SUNK * (1.0f - up), 0.0);
						LineView.chain(pose, buffer, line[0].add(lift), line[1].add(lift), light);
					}
				}
			});
		}
		super.submit(state, poses, collector, camera);
	}
}
