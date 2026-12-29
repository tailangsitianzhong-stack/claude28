package com.chaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.phys.Vec3;

/** What is told to the game while a take is filmed. */
public final class Director {
	public static volatile boolean films;
	/** Seconds since the take began. */
	public static volatile float seconds;
	/** How far the head is thrown about: to the side, up, and tilted, in degrees. */
	public static volatile float shakeYaw, shakePitch, shakeRoll;
	/** Wider or narrower than the player set it. */
	public static volatile float lens = 1;
	/** Where a camera is, if it is not the player's eyes. */
	public record Eye(Vec3 at, float yaw, float pitch) {}

	/** Looked through instead of what the game would look through. */
	public static volatile Function<Float, Eye> camera;
	/** How the player's own body moves when it is seen from outside, instead of as the game would have it. */
	public static volatile BiConsumer<HumanoidModel<?>, Float> acts;
	/** How far the player is off the ground, in blocks, and which way the body faces then. */
	public static volatile float lift, faces;
	/** What the game knows of the camera at the moment. */
	static net.minecraft.client.renderer.state.level.CameraRenderState view;
	public static final List<Prop> PROPS = new CopyOnWriteArrayList<>();

	private Director() {}

	static void submit(LevelRenderContext context) {
		if (!films) {
			return;
		}
		view = context.levelState().cameraRenderState;
		Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().position();
		PoseStack poses = context.poseStack();
		for (Prop prop : PROPS) {
			poses.pushPose();
			prop.submit(poses, context.submitNodeCollector(), eye, seconds);
			poses.popPose();
		}
	}
}
