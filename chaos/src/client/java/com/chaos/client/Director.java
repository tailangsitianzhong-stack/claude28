package com.chaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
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
	public static final List<Prop> PROPS = new CopyOnWriteArrayList<>();
	/** How far the skeletons put their hands together, 0 to 1, and how far they throw the right one forward. */
	public static volatile float hands, arm;

	private Director() {}

	static void submit(LevelRenderContext context) {
		if (!films) {
			return;
		}
		Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().position();
		PoseStack poses = context.poseStack();
		for (Prop prop : PROPS) {
			poses.pushPose();
			prop.submit(poses, context.submitNodeCollector(), eye, seconds);
			poses.popPose();
		}
	}
}
