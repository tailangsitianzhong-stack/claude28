package com.eyecontact.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

/** An enderman, drawn by the game itself. He stands there and looks at one. */
final class Ender implements Role {
	/** How high his eyes are. */
	static final double EYES = 2.55;
	final Vec3 at;
	private final float body;
	private final Function<Float, Vec3> looks;

	Ender(Vec3 at, double body, Function<Float, Vec3> looks) {
		this.at = at;
		this.body = (float) body;
		this.looks = looks;
	}

	Vec3 eyes() {
		return at.add(0, EYES, 0);
	}

	float yaw(float t) {
		return body + Mth.clamp(Mth.wrapDegrees(Shot.yaw(eyes(), looks.apply(t - 0.12f)) - body), -75, 75);
	}

	float pitch(float t) {
		return Mth.clamp(Shot.pitch(eyes(), looks.apply(t - 0.12f)), -40, 40);
	}

	@Override
	public Vec3 at(float t) {
		return at;
	}

	@Override
	public float shadow() {
		return 0.5f;
	}

	@Override
	public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
		EndermanRenderState state = new EndermanRenderState();
		state.entityType = EntityType.ENDERMAN;
		state.lightCoords = light;
		state.ageInTicks = t * 20 + 300;
		// the head comes after with a little delay
		state.bodyRot = body;
		state.yRot = yaw(t) - body;
		state.xRot = pitch(t);
		poses.pushPose();
		Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(state).submit(state, poses, nodes, camera);
		poses.popPose();
	}
}
