package com.overbuilt.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.overbuilt.Overbuilt;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The other player, as one sees other players in the game: drawn by the game itself. */
final class Friend implements Role {
	static final PlayerSkin STEVE = skin(Identifier.withDefaultNamespace("entity/player/wide/steve"));
	/** White all over, and a face that says nothing. */
	static final PlayerSkin MINER = skin(Overbuilt.id("entity/miner"));
	private final PlayerSkin skin;
	private Function<Float, ItemStack> helmet = t -> ItemStack.EMPTY;
	private Function<Float, HumanoidModel.ArmPose> pose = t -> HumanoidModel.ArmPose.ITEM;
	private Predicate<Float> there = t -> true;
	private Function<Float, Vec3> place;
	private Function<Float, Gamer> who;
	private final Function<Float, ItemStack> holds;

	private static PlayerSkin skin(Identifier picture) {
		return new PlayerSkin(new ClientAsset.ResourceTexture(picture), null, null, PlayerModelType.WIDE, true);
	}

	Friend(PlayerSkin skin, Gamer gamer, Function<Float, ItemStack> holds) {
		this.skin = skin;
		this.who = t -> gamer;
		this.holds = holds;
	}

	Friend helmet(Function<Float, ItemStack> helmet) {
		this.helmet = helmet;
		return this;
	}

	/** Not always moves by the same script. */
	Friend who(Function<Float, Gamer> who) {
		this.who = who;
		return this;
	}

	/** How they hold what they hold. */
	Friend pose(Function<Float, HumanoidModel.ArmPose> pose) {
		this.pose = pose;
		return this;
	}

	private Function<Float, float[]> turns;

	/** Has no ground: is turned around the middle by so many degrees around x, y and z, and is seen in the dark as well. */
	Friend turns(Function<Float, float[]> turns) {
		this.turns = turns;
		return this;
	}

	/** Stands there, whatever the ground is. */
	Friend on(Function<Float, Vec3> place) {
		this.place = place;
		return this;
	}

	/** Only then one sees them. */
	Friend there(Predicate<Float> there) {
		this.there = there;
		return this;
	}

	@Override
	public Vec3 at(float t) {
		return !there.test(t) ? null : place == null ? who.apply(t).at(t).at() : place.apply(t);
	}

	@Override
	public float shadow() {
		return place == null ? 0.5f : 0;
	}

	@Override
	public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
		Gamer.Now now = who.apply(t).at(t);
		AvatarRenderState state = new AvatarRenderState();
		state.entityType = EntityType.PLAYER;
		state.skin = skin;
		state.showCape = false;
		state.lightCoords = turns == null ? light : 0xf000f0;
		state.ageInTicks = t * 20 + 300;
		state.bodyRot = now.body();
		state.yRot = Mth.wrapDegrees(now.yaw() - now.body());
		state.xRot = now.pitch();
		state.walkAnimationPos = now.legs();
		state.walkAnimationSpeed = now.brisk();
		state.attackTime = now.swing();
		state.isCrouching = now.low();
		Minecraft client = Minecraft.getInstance();
		ItemStack worn = helmet.apply(t);
		if (!worn.isEmpty()) {
			client.getItemModelResolver().updateForTopItem(state.headItem, worn, ItemDisplayContext.HEAD, client.level, null, 0);
		}
		ItemStack item = holds.apply(t);
		if (!item.isEmpty()) {
			state.rightArmPose = pose.apply(t);
			state.rightHandItemStack = item;
			client.getItemModelResolver().updateForTopItem(state.rightHandItemState, item, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, client.level, null, 0);
		}
		poses.pushPose();
		if (turns != null) {
			float[] by = turns.apply(t);
			poses.translate(0, 1, 0);
			poses.mulPose(Axis.YP.rotationDegrees(by[1]));
			poses.mulPose(Axis.XP.rotationDegrees(by[0]));
			poses.mulPose(Axis.ZP.rotationDegrees(by[2]));
			poses.translate(0, -1, 0);
		}
		if (state.isCrouching) {
			poses.translate(0, -0.125f, 0);
		}
		Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(state).submit(state, poses, nodes, camera);
		poses.popPose();
	}
}
