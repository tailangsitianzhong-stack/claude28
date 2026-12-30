package com.eyecontact.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Function;
import java.util.function.Predicate;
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
	private final Predicate<Float> rages;

	/** Rages is when he opens his mouth, and shakes. */
	Ender(Vec3 at, double body, Function<Float, Vec3> looks, Predicate<Float> rages) {
		this.at = at;
		this.body = (float) body;
		this.looks = looks;
		this.rages = rages;
	}

	Vec3 eyes() {
		return at.add(0, EYES, 0);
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
		Vec3 what = looks.apply(t - 0.12f);
		state.bodyRot = body;
		state.yRot = Mth.clamp(Mth.wrapDegrees(Shot.yaw(eyes(), what) - body), -75, 75);
		state.xRot = Mth.clamp(Shot.pitch(eyes(), what), -40, 40);
		state.isCreepy = rages.test(t);
		poses.pushPose();
		Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(state).submit(state, poses, nodes, camera);
		poses.popPose();
	}
}
