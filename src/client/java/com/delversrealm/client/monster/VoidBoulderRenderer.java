package com.delversrealm.client.monster;

import com.delversrealm.client.LightQuads;
import com.delversrealm.enemy.VoidBoulder;
import com.delversrealm.enemy.VoidGiant;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Draws where a boulder is going to land, and the boulder. */
public class VoidBoulderRenderer extends EntityRenderer<VoidBoulder, VoidBoulderRenderer.State> {
	private static final String NAME = "void_boulder";
	private static final int LIGHT = 11;

	public static class State extends EntityRenderState {
		float ripe;
		Vec3 rock;
		int id;
	}

	private final ModelPart part = ThrownPartRenderer.part(NAME, "base");
	private final RenderType look = ThrownPartRenderer.look(NAME);

	public VoidBoulderRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected int getBlockLightLevel(VoidBoulder rock, BlockPos pos) {
		return LIGHT;
	}

	@Override
	public boolean shouldRender(VoidBoulder rock, Frustum frustum, double x, double y, double z) {
		return true;
	}

	@Override
	public void extractRenderState(VoidBoulder rock, State state, float partialTick) {
		super.extractRenderState(rock, state, partialTick);
		state.ripe = rock.ripe(partialTick);
		state.rock = rock.rock(partialTick);
		state.id = rock.getId();
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		collector.submitCustomGeometry(poses, LightQuads.TYPE, (pose, buffer) -> VoidMarkRenderer.circle(pose, buffer, VoidBoulder.RADIUS, state.ripe, 1.0f));
		if (state.rock != null) {
			poses.pushPose();
			poses.translate(state.rock.x, state.rock.y, state.rock.z);
			poses.mulPose(Axis.YP.rotationDegrees(state.id * 67.0f % 360.0f));
			poses.mulPose(Axis.XP.rotationDegrees(180.0f + state.ageInTicks * 7.0f));
			poses.scale(VoidGiant.SIZE, VoidGiant.SIZE, VoidGiant.SIZE);
			collector.submitModelPart(part, poses, look, state.lightCoords, OverlayTexture.NO_OVERLAY, null);
			poses.popPose();
		}
		super.submit(state, poses, collector, camera);
	}
}
