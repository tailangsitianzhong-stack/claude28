package com.lastvillager.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Function;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** A player or a villager. */
class Person implements Role {
	private static People[] models;
	private final int kind;
	private final Function<Float, Pose> poses;
	private final Function<Float, Identifier> skin;
	private Function<Float, ItemStack> holds = t -> ItemStack.EMPTY;
	private float[] hurt = {};
	private float dies = Float.MAX_VALUE;

	Person(boolean villager, Function<Float, Pose> poses, Function<Float, Identifier> skin) {
		kind = villager ? 1 : 0;
		this.poses = poses;
		this.skin = skin;
	}

	static void make() {
		models = new People[] {new People(false), new People(true)};
	}

	/** What is in the right hand. */
	Person holds(Function<Float, ItemStack> holds) {
		this.holds = holds;
		return this;
	}

	Person hurt(double... when) {
		hurt = new float[when.length];
		for (int i = 0; i < when.length; i++) {
			hurt[i] = (float) when[i];
		}
		return this;
	}

	Person dies(double when) {
		dies = (float) when;
		return this;
	}

	/** How far over somebody is who died that long ago. */
	static float fallen(float ago) {
		return ago <= 0 ? 0 : 90 * Math.min(1, Mth.sqrt(Math.max(0, (ago * 20 - 1) / 20 * 1.6f)));
	}

	static int red(float t, float dies, float[] hurt) {
		boolean red = t >= dies;
		for (float when : hurt) {
			red |= t >= when && t < when + 0.4f;
		}
		return OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(red));
	}

	@Override
	public Vec3 at(float t) {
		Pose pose = t >= dies + 1 ? null : poses.apply(t);
		return pose == null ? null : pose.where();
	}

	@Override
	public float shadow() {
		return 0.5f;
	}

	@Override
	public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
		Pose pose = this.poses.apply(t);
		People model = models[kind];
		poses.pushPose();
		People.into(pose, fallen(t - dies), poses);
		nodes.submitModel(model, pose, poses, skin.apply(t), light, red(t, dies, hurt), 0, null);
		ItemStack item = holds.apply(t);
		if (!item.isEmpty()) {
			poses.pushPose();
			model.toHand(pose, 0, poses);
			Items.draw(item, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, poses, nodes, light);
			poses.popPose();
		}
		poses.popPose();
	}
}
