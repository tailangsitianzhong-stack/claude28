package com.overbuilt.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.function.Function;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** One of the robots in the film. */
final class Robot implements Role {
	/** Where its feet are and where to it looks, in degrees; how it stands; how far its wheels are; how much of it is there; how hot it is. */
	record Now(Vec3 at, float yaw, Rig.Stance stance, float spins, float built, float red) {}

	private final Rig rig;
	/** Null while it is not there. */
	private final Function<Float, Now> plays;
	private final Function<Float, Vec3> eye;

	Robot(Rig rig, Function<Float, Vec3> eye, Function<Float, Now> plays) {
		this.rig = rig;
		this.eye = eye;
		this.plays = plays;
	}

	/** Where a point of one of its parts is in the world; the point is told by the blocks it is made of. */
	Vec3 point(float t, String part, double x, double y, double z) {
		Now now = plays.apply(t);
		Vector3f p = rig.where(now.stance, part, x, y, z).sub(0.5f, 0, 0.5f).rotateY((float) Math.toRadians(-now.yaw));
		return now.at.add(p.x, p.y, p.z);
	}

	/** As big as they are they would not be drawn if just their feet were out of sight, so they are where the eye is. */
	@Override
	public Vec3 at(float t) {
		return plays.apply(t) == null ? null : eye.apply(t);
	}

	@Override
	public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
		Now now = plays.apply(t);
		if (now == null) {
			return;
		}
		Vec3 off = now.at.subtract(eye.apply(t));
		poses.pushPose();
		poses.translate(off.x, off.y, off.z);
		poses.mulPose(Axis.YP.rotationDegrees(-now.yaw));
		poses.translate(-0.5, 0, -0.5); // its middle is that of a block
		Vector3f from = new Vector3f((float) -off.x, (float) -off.y, (float) -off.z).rotateY((float) Math.toRadians(now.yaw)).add(0.5f, 0, 0.5f);
		rig.draw(now.stance, now.spins, now.built, now.red, from, poses, nodes);
		poses.popPose();
	}
}
