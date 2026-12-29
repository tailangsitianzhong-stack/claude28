package com.topfive.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.topfive.Actor;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;

/** Lets each of them draw what it plays. */
final class ActorRenderer extends EntityRenderer<Actor, ActorRenderer.State> {
	static final class State extends EntityRenderState {
		private Role role;
		private float time;
	}

	ActorRenderer(EntityRendererProvider.Context context) {
		super(context);
		Skeleton.model = new BoneModel(false);
		Officer.model = new BoneModel(true);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public boolean shouldRender(Actor entity, Frustum culler, double camX, double camY, double camZ) {
		return true; // the show has decided that already
	}

	@Override
	protected float getShadowRadius(State state) {
		return state.role == null ? 0 : state.role.shadow();
	}

	@Override
	public void extractRenderState(Actor entity, State state, float partialTicks) {
		state.role = Show.role(entity);
		super.extractRenderState(entity, state, partialTicks);
		state.time = Show.time(partialTicks);
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector nodes, CameraRenderState camera) {
		if (state.role != null) {
			state.role.draw(state.time, poses, nodes, state.lightCoords, camera);
		}
		super.submit(state, poses, nodes, camera);
	}
}
