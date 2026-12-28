package com.budgetelytra.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.budgetelytra.Thing;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

/** Things are where they are at that very moment, not between two ticks. */
final class ThingRenderer extends EntityRenderer<Thing, ThingRenderer.State> {
	static final class State extends EntityRenderState {
		private final ItemStackRenderState item = new ItemStackRenderState();
		private Thing.Pose pose;
		private Vec3 off = Vec3.ZERO;
		private Vec3 end;
	}

	private final ItemModelResolver items;

	ThingRenderer(EntityRendererProvider.Context context) {
		super(context);
		items = context.getItemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public boolean shouldRender(Thing entity, Frustum culler, double camX, double camY, double camZ) {
		return Scene.plays() && entity.pose.apply(Scene.time(0)) != null;
	}

	@Override
	public void extractRenderState(Thing entity, State state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.pose = entity.pose.apply(Scene.time(partialTicks));
		state.end = null;
		if (state.pose == null) {
			return;
		}
		state.off = state.pose.at().subtract(state.x, state.y, state.z);
		if (entity.end != null) {
			state.end = entity.end.apply(Scene.time(partialTicks));
		}
		items.updateForNonLiving(state.item, entity.stack, ItemDisplayContext.NONE, entity);
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector nodes, CameraRenderState camera) {
		if (state.pose == null) {
			return;
		}
		poses.pushPose();
		poses.translate(state.off.x, state.off.y, state.off.z);
		if (state.end != null) {
			Vec3 to = state.end.subtract(state.pose.at());
			nodes.submitCustomGeometry(poses, RenderTypes.lines(), (pose, buffer) -> {
				int steps = 14;
				for (int i = 0; i < steps; i++) {
					Vec3 a = hangs(to, i / (float) steps, state.pose.scale());
					Vec3 b = hangs(to, (i + 1) / (float) steps, state.pose.scale());
					Vec3 way = b.subtract(a).normalize();
					for (Vec3 at : new Vec3[] {a, b}) {
						buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(0xff1c1c1c).setNormal(pose, (float) way.x, (float) way.y, (float) way.z).setLineWidth(3.0f);
					}
				}
			});
		} else {
			poses.mulPose(Axis.YP.rotationDegrees(-state.pose.yaw()));
			poses.mulPose(Axis.XP.rotationDegrees(state.pose.pitch()));
			poses.mulPose(Axis.ZP.rotationDegrees(state.pose.roll()));
			poses.scale(state.pose.scale(), state.pose.scale(), state.pose.scale());
			state.item.submit(poses, nodes, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		}
		poses.popPose();
		super.submit(state, poses, nodes, camera);
	}

	/** On a line that sags that much. */
	private static Vec3 hangs(Vec3 to, float part, float sags) {
		return to.scale(part).add(0, -4 * sags * part * (1 - part), 0);
	}
}
