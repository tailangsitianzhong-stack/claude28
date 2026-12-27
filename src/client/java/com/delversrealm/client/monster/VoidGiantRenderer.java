package com.delversrealm.client.monster;

import com.delversrealm.DelversRealm;
import com.delversrealm.client.LightQuads;
import com.delversrealm.client.RealmGeometry;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.VoidGiant;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Draws the Void King in his pit, and the beam from his eye. */
public class VoidGiantRenderer extends MonsterRenderer<VoidGiant> {
	private static final String NAME = "void_giant";
	private static final int LIGHT = 11;
	private static final int VIOLET = 0x9A3DFF;
	private static final int PALE = 0xE6CCFF;
	private static final int WHITE = 0xFFFFFF;

	public VoidGiantRenderer(EntityRendererProvider.Context context) {
		super(context, NAME, model(false), 0.0f, 60.0, VoidGiant.SIZE);
		this.glow(DelversRealm.id("textures/entity/monster/" + NAME + "_glow.png"), model(true), state -> 1.0f);
		this.from(0.0, -VoidGiant.PIT_FLOOR);
	}

	/** Without the wounds that only the next form gets. */
	private static MonsterModel model(boolean glowing) {
		RealmGeometry geometry = RealmGeometry.wildMonster(NAME, glowing);
		for (String part : geometry.partNames()) {
			if (part.startsWith("scar_")) {
				ModelPart scar = geometry.find(part);
				scar.visible = false;
			}
		}
		return new MonsterModel(geometry, "pit_");
	}

	/** He is so large that he is lit by himself: otherwise all of him would be as dark as the hole he stands in. */
	@Override
	protected int getBlockLightLevel(VoidGiant giant, BlockPos pos) {
		return LIGHT;
	}

	@Override
	public void extractRenderState(VoidGiant giant, MonsterRenderState state, float partialTick) {
		super.extractRenderState(giant, state, partialTick);
		state.gaze = state.action == DungeonMonster.Action.PIT_LASER ? giant.gaze(partialTick) : null;
	}

	@Override
	public void submit(MonsterRenderState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submit(state, poses, collector, camera);
		if (state.gaze == null) {
			return;
		}
		Vec3 end = state.gaze;
		Vec3 eye = VoidGiant.eye(end, state.actionTime);
		float fired = state.actionTime - VoidGiant.LASER_FROM;
		collector.submitCustomGeometry(poses, LightQuads.TYPE, (pose, buffer) -> {
			if (fired < 0.0f) { // where it is going to begin
				LightQuads.beam(pose, buffer, eye, end, 0.07, LightQuads.shade(VIOLET, 0.8f), LightQuads.shade(VIOLET, 0.8f));
				return;
			}
			double wide = Math.min(1.0, 0.4 + fired * 0.3) * (1.0 + 0.06 * Math.sin(state.ageInTicks * 2.1));
			LightQuads.beam(pose, buffer, eye, end, 0.5 * wide, LightQuads.shade(WHITE, 1.0f), LightQuads.shade(WHITE, 1.0f));
			LightQuads.beam(pose, buffer, eye, end, 0.9 * wide, LightQuads.shade(PALE, 0.55f), LightQuads.shade(PALE, 0.55f));
			LightQuads.beam(pose, buffer, eye, end, 1.35 * wide, LightQuads.shade(VIOLET, 0.4f), LightQuads.shade(VIOLET, 0.4f));
			LightQuads.ring(pose, buffer, end.add(0.0, 0.12, 0.0), 0.0, 2.2 * wide, LightQuads.shade(PALE, 0.6f));
			LightQuads.ring(pose, buffer, end.add(0.0, 0.10, 0.0), 2.2 * wide, 3.0 * wide, LightQuads.shade(VIOLET, 0.45f));
		});
	}
}
