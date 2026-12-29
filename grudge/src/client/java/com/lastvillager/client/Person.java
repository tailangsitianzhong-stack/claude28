package com.lastvillager.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Function;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** A player or a villager. */
class Person implements Role {
	private static People[] models;
	private static People[][] armours;
	private final int kind;
	private final Function<Float, Pose> poses;
	private final Function<Float, Identifier> skin;
	private Function<Float, ItemStack> holds = t -> ItemStack.EMPTY;
	private Function<Float, ItemStack> holdsLeft = t -> ItemStack.EMPTY;
	private Function<Float, ItemStack> carries;
	private Identifier[] armour;
	private boolean glint;
	private float[] hurt = {};
	private float dies = Float.MAX_VALUE;

	Person(boolean villager, Function<Float, Pose> poses, Function<Float, Identifier> skin) {
		kind = villager ? 1 : 0;
		this.poses = poses;
		this.skin = skin;
	}

	static void make() {
		models = new People[] {new People(false), new People(true)};
		armours = new People[][] {{People.armour(false, false), People.armour(false, true)}, {People.armour(true, false), People.armour(true, true)}};
	}

	/** What is in the right hand. */
	Person holds(Function<Float, ItemStack> holds) {
		this.holds = holds;
		return this;
	}

	Person holdsLeft(Function<Float, ItemStack> holds) {
		holdsLeft = holds;
		return this;
	}

	/** Above the head, in both hands. */
	Person carries(Function<Float, ItemStack> carries) {
		this.carries = carries;
		return this;
	}

	/** Of what the armour is; which of it is on is up to the pose. */
	Person armour(String of, boolean glint) {
		armour = new Identifier[] {Identifier.withDefaultNamespace("textures/entity/equipment/humanoid/" + of + ".png"), Identifier.withDefaultNamespace("textures/entity/equipment/humanoid_leggings/" + of + ".png")};
		this.glint = glint;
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
		if (armour != null && pose.wears != 0) {
			for (int i = 0; i < 2; i++) {
				nodes.order(1 + 2 * i).submitModel(armours[kind][i], pose, poses, RenderTypes.armorCutoutNoCull(armour[i]), light, red(t, dies, hurt), -1, null, 0, null);
				if (glint) {
					nodes.order(2 + 2 * i).submitModel(armours[kind][i], pose, poses, RenderTypes.armorEntityGlint(), light, OverlayTexture.NO_OVERLAY, -1, null, 0, null);
				}
			}
		}
		for (int side = 0; side < 2; side++) {
			ItemStack item = (side == 0 ? holds : holdsLeft).apply(t);
			if (!item.isEmpty()) {
				poses.pushPose();
				model.toHand(pose, side, poses);
				Items.draw(item, side == 0 ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND, poses, nodes, light);
				poses.popPose();
			}
		}
		if (carries != null && !carries.apply(t).isEmpty()) {
			poses.pushPose();
			model.toHead(pose, poses);
			poses.translate(0, -1.32f, 0);
			poses.scale(1, -1, -1);
			Items.draw(carries.apply(t), ItemDisplayContext.NONE, poses, nodes, light);
			poses.popPose();
		}
		poses.popPose();
	}
}
