package com.delversrealm.client;

import com.delversrealm.dungeon.ClockCannon;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/** Draws the cannons of the clock tower and those of the cavern under the throne: the base stays, the turret and the barrel turn to where the gunner looks. */
public class ClockCannonRenderer extends PropRenderer<ClockCannon, ClockCannonRenderer.State> {
	public static class State extends EntityRenderState {
		float yaw;
		float pitch;
		float shot;
		float risen;
	}

	public ClockCannonRenderer(EntityRendererProvider.Context context, String name) {
		super(context, name, geometry -> {
			KeyframeAnimation fire = geometry.animation("fire", (part, channel) -> true);
			float length = geometry.length("fire") * 20.0f;
			ModelPart turret = geometry.find("turret");
			ModelPart barrel = geometry.find("barrel");
			return state -> {
				if (state.shot < length) {
					for (String effect : new String[] {"fx_flash", "fx_smoke"}) { // animations add to how a part rests
						ModelPart part = geometry.find(effect);
						part.xScale = part.yScale = part.zScale = 1.0f;
					}
					fire.apply((long) (state.shot * 50.0f), 1.0f);
				}
				turret.yRot += (180.0f + state.yaw) * Mth.DEG_TO_RAD;
				barrel.xRot += state.pitch * Mth.DEG_TO_RAD;
			};
		});
		this.shadowRadius = 0.9f;
	}

	@Override
	protected AABB getBoundingBoxForCulling(ClockCannon cannon) {
		return super.getBoundingBoxForCulling(cannon).inflate(1.5);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ClockCannon cannon, State state, float partialTick) {
		super.extractRenderState(cannon, state, partialTick);
		boolean manned = cannon.getFirstPassenger() instanceof Player;
		state.yaw = manned ? cannon.getFirstPassenger().getViewYRot(partialTick) : cannon.getYRot();
		state.pitch = ClockCannon.pitch(manned ? cannon.getFirstPassenger().getViewXRot(partialTick) : cannon.getXRot());
		state.shot = cannon.shotTicks(partialTick);
		state.risen = cannon.risen(partialTick);
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		poses.pushPose();
		float down = 1.0f - state.risen;
		poses.translate(0.0, -ClockCannon.DEPTH * down * down, 0.0);
		toModel(poses);
		draw(state, poses, collector, true);
		poses.popPose();
		super.submit(state, poses, collector, camera);
	}
}
