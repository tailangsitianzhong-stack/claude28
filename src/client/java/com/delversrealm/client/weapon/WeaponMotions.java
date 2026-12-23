package com.delversrealm.client.weapon;

import com.delversrealm.item.ModItems;
import com.delversrealm.item.ThunderDash;
import com.delversrealm.network.DashPayload;
import com.delversrealm.network.ThunderDashPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Weapons that players hold and swing in their own way, and the dash of the thunder sword as the client sees it. */
public final class WeaponMotions {
	/** The motions of the dash, one after the other, with the ticks they start at. */
	private static final String[] DASH = {"dash_out", "dash_slash", "dash_return"};
	private static final int[] DASH_STARTS = {0, ThunderDash.BLINK, ThunderDash.BACK, ThunderDash.END};
	/** When the blade passes in front of the player in "slash", in ticks. */
	private static final int SLASH_BLOW = 3;
	/** A swing that is this far along gives way to the next one. */
	private static final int SLASH_YIELDS = 5;
	/** The camera takes this long to follow a blink, so that it is a rush and no cut. */
	private static final float GLIDE = 1.6f;

	private enum Act { SLASH, DASH }

	private static final class Motion {
		int heldSince;
		Act act;
		int start;
		boolean arcShown;
	}

	private static Map<Item, WeaponRig> rigs;
	private static final Map<Integer, Motion> MOTIONS = new HashMap<>();
	/** Counts the client's ticks; all times here are measured with it. */
	private static int ticks;

	private static Vec3 glideFrom;
	private static Vec3 glideTo;
	private static int glideStart;
	/** Until when the own player hangs beside the enemy; over earlier with the blink back. */
	private static int awayUntil;

	private WeaponMotions() {}

	public static void init() {
		ClientPreAttackCallback.EVENT.register(WeaponMotions::attack);
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			if (ticks < awayUntil && client.player != null) {
				client.player.setDeltaMovement(Vec3.ZERO); // no falling or running off in the few ticks beside the enemy
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(WeaponMotions::tick);
		ClientPlayNetworking.registerGlobalReceiver(DashPayload.TYPE, (payload, context) -> dash(context.client(), payload));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
			MOTIONS.clear();
			awayUntil = 0;
			glideTo = null;
		}));
	}

	static float now(float partialTick) {
		return ticks + partialTick;
	}

	static int ticks() {
		return ticks;
	}

	private static WeaponRig rig(ItemStack stack) {
		if (rigs == null) {
			rigs = Map.of(ModItems.THUNDER_SWORD, new WeaponRig("thunder_sword", 0.56f, -6.1f));
		}
		return rigs.get(stack.getItem());
	}

	// ------------------------------------------------------------------ what players do

	private static void tick(Minecraft client) {
		if (client.level == null || client.isPaused()) {
			return;
		}
		ticks++;
		MOTIONS.keySet().removeIf(id -> client.level.getEntity(id) == null);
		for (AbstractClientPlayer player : client.level.players()) {
			if (rig(player.getMainHandItem()) == null) {
				MOTIONS.remove(player.getId());
				continue;
			}
			Motion motion = MOTIONS.computeIfAbsent(player.getId(), id -> held());
			int age = ticks - motion.start;
			if (motion.act == Act.DASH && age >= ThunderDash.END) {
				motion.act = null;
				motion.heldSince = ticks;
			}
			boolean swung = player.swinging && player.swingTime == 0 && player.swingingArm == InteractionHand.MAIN_HAND;
			if (swung && (motion.act == null || motion.act == Act.SLASH && age >= SLASH_YIELDS)) {
				motion.act = Act.SLASH;
				motion.start = ticks;
				motion.arcShown = false;
			} else if (motion.act == Act.SLASH && age >= SLASH_BLOW && !motion.arcShown) {
				motion.arcShown = true;
				Vec3 ahead = Vec3.directionFromRotation(0.0f, player.getYRot());
				WeaponEffects.add("thunder_arc", player.position().add(ahead.scale(1.6)).add(0.0, 1.2, 0.0), player.getYRot(), 0.0f,
						player.getMainArm() == HumanoidArm.RIGHT ? 0.0f : 180.0f, 1.0f);
			} else if (motion.act == Act.SLASH && age >= 8) {
				motion.act = null;
				motion.heldSince = ticks;
			}
		}
	}

	private static Motion held() {
		Motion motion = new Motion();
		motion.heldSince = ticks;
		return motion;
	}

	/** Left click with the thunder sword at an enemy out of reach: ask the server for a dash instead of hitting the air. */
	private static boolean attack(Minecraft client, LocalPlayer player, int clicks) {
		if (!player.getMainHandItem().is(ModItems.THUNDER_SWORD)) {
			return false;
		}
		Motion motion = MOTIONS.get(player.getId());
		if (motion != null && motion.act == Act.DASH && ticks - motion.start < ThunderDash.END) {
			return true;
		}
		if (clicks == 0 || client.hitResult instanceof EntityHitResult || !ClientPlayNetworking.canSend(ThunderDashPayload.TYPE)) {
			return false;
		}
		Entity target = aimedAt(player);
		if (target == null) {
			return false;
		}
		ClientPlayNetworking.send(new ThunderDashPayload(target.getId()));
		return true;
	}

	/** The nearest enemy the player may dash at under the crosshair or, the farther away the more, next to it. */
	private static Entity aimedAt(LocalPlayer player) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getViewVector(1.0f);
		Vec3 end = player.level().clip(new ClipContext(eye, eye.add(look.scale(ThunderDash.RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))
				.getLocation();
		Entity best = null;
		double nearest = Double.MAX_VALUE;
		for (LivingEntity entity : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(ThunderDash.RANGE + 2.0),
				e -> ThunderDash.canDash(player, e, ThunderDash.RANGE))) {
			double margin = 0.2 + 0.03 * entity.distanceTo(player);
			var hit = entity.getBoundingBox().inflate(margin).clip(eye, end);
			if (hit.isPresent() && hit.get().distanceToSqr(eye) < nearest) {
				nearest = hit.get().distanceToSqr(eye);
				best = entity;
			}
		}
		return best;
	}

	private static void dash(Minecraft client, DashPayload payload) {
		boolean own = client.player != null && client.player.getId() == payload.player();
		switch (payload.step()) {
			case DashPayload.START -> {
				Motion motion = MOTIONS.computeIfAbsent(payload.player(), id -> held());
				motion.act = Act.DASH;
				motion.start = ticks + 1; // shown from the end of this tick on
			}
			case DashPayload.BLINK -> {
				Vec3 from = payload.from().add(0.0, 1.0, 0.0);
				Vec3 way = payload.to().subtract(payload.from());
				WeaponEffects.add("thunder_burst", from, 0.0f, 0.0f, 0.0f, 1.0f);
				WeaponEffects.add("thunder_burst", from.add(way), 0.0f, 0.0f, 0.0f, 1.0f);
				float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
				float pitch = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
				int pieces = Math.max(1, (int) Math.round(way.length()));
				for (int i = 0; i < pieces; i++) {
					WeaponEffects.add("thunder_trail", from.add(way.scale((double) i / pieces)), yaw, pitch, 0.0f, (float) (way.length() / pieces));
				}
				if (own) {
					awayUntil = ticks < awayUntil ? 0 : ticks + ThunderDash.BACK - ThunderDash.BLINK + 2;
					glideFrom = payload.from();
					glideTo = payload.to();
					glideStart = ticks + 1;
				}
			}
			case DashPayload.BLOW -> {
				// out to the side of the weapon, turned over so that it runs from front to back like the blade
				if (client.level.getEntity(payload.player()) instanceof AbstractClientPlayer player) {
					boolean right = player.getMainArm() == HumanoidArm.RIGHT;
					WeaponEffects.add("thunder_arc", payload.to().add(0.0, 1.1, 0.0), player.getYRot() + (right ? 90.0f : -90.0f), 0.0f, right ? 180.0f : 0.0f, 1.0f);
				}
			}
			default -> {
			}
		}
	}

	/** By how much the camera lags behind the player after a blink. */
	public static Vec3 cameraOffset(Entity entity, float partialTick) {
		float share = glideTo == null ? 1.0f : Mth.clamp((now(partialTick) - glideStart) / GLIDE, 0.0f, 1.0f);
		if (share >= 1.0f || entity != Minecraft.getInstance().player || entity.position().distanceToSqr(glideTo) > entity.position().distanceToSqr(glideFrom)) {
			return Vec3.ZERO;
		}
		return glideFrom.subtract(glideTo).scale(1.0f - share);
	}

	// ------------------------------------------------------------------ how it looks

	private static WeaponRig.Pose pose(WeaponRig rig, AbstractClientPlayer player, float partialTick, String view) {
		Motion motion = MOTIONS.get(player.getId());
		String name = "idle";
		float time = motion == null ? 0.0f : now(partialTick) - motion.heldSince;
		if (motion != null && motion.act != null) {
			float acting = Math.max(0.0f, now(partialTick) - motion.start);
			if (motion.act == Act.SLASH && acting < rig.length("slash")) {
				name = "slash";
				time = acting;
			} else if (motion.act == Act.DASH && acting < ThunderDash.END) {
				int step = acting < DASH_STARTS[1] ? 0 : acting < DASH_STARTS[2] ? 1 : 2;
				name = DASH[step];
				time = acting - DASH_STARTS[step];
			} else {
				time = 0.0f;
			}
		}
		WeaponRig.Pose pose = rig.pose(name + view, time);
		return player.getMainArm() == HumanoidArm.RIGHT ? pose : pose.mirrored();
	}

	/** For the renderer of players: how this one holds its weapon, or null if in the game's own way. */
	public static HeldWeapon held(AbstractClientPlayer player, AvatarRenderState state, float partialTick) {
		ItemStack stack = player.getMainHandItem();
		WeaponRig rig = rig(stack);
		if (rig == null || state.isFallFlying || state.isAutoSpinAttack || state.isUsingItem || state.swimAmount > 0.0f || state.deathTime > 0.0f
				|| player.isSleeping() || state.isSpectator) {
			return null;
		}
		ItemStackRenderState item = new ItemStackRenderState();
		Minecraft.getInstance().getItemModelResolver().updateForLiving(item, stack, ItemDisplayContext.NONE, player);
		return new HeldWeapon(rig, pose(rig, player, partialTick, ""), item);
	}

	/** Draws the main hand in the player's own view; false to leave it to the game. */
	public static boolean drawOwn(ItemInHandRenderer renderer, AbstractClientPlayer player, float partialTick, ItemStack stack, float lowered,
			PoseStack poseStack, SubmitNodeCollector collector, int light) {
		WeaponRig rig = rig(stack);
		if (rig == null || player.isUsingItem()) {
			return false;
		}
		WeaponRig.Pose pose = pose(rig, player, partialTick, "_fp");
		boolean right = player.getMainArm() == HumanoidArm.RIGHT;
		Motion motion = MOTIONS.get(player.getId());
		boolean settled = motion != null && (motion.act != null || now(partialTick) - motion.heldSince > 8.0f) && player.getMainHandItem() == stack;
		poseStack.pushPose();
		// raised and lowered while changing items only, not after each blow
		poseStack.translate(0.0f, settled ? 0.0f : lowered * -0.6f, 0.0f);
		// from the camera's space to that of the player model, whose neck is 1.9 pixels below the eyes
		poseStack.mulPose(Axis.ZP.rotationDegrees(180.0f));
		poseStack.translate(0.0f, 1.9f / 16.0f, 0.0f);
		if (!player.isInvisible()) {
			arm(player, right ? pose.rightArm() : pose.leftArm(), right, poseStack, collector, light);
			if (player.getOffhandItem().isEmpty()) {
				arm(player, right ? pose.leftArm() : pose.rightArm(), !right, poseStack, collector, light);
			}
		}
		poseStack.mulPose(WeaponRig.blocks(right ? pose.rightArm() : pose.leftArm()));
		rig.toWeapon(poseStack, pose);
		renderer.renderItem(player, stack, ItemDisplayContext.NONE, poseStack, collector, light);
		poseStack.popPose();
		return true;
	}

	private static void arm(AbstractClientPlayer player, org.joml.Matrix4f pose, boolean right, PoseStack poseStack, SubmitNodeCollector collector, int light) {
		AvatarRenderer<AbstractClientPlayer> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player);
		Identifier skin = player.getSkin().body().texturePath();
		PartPose rest = (right ? renderer.getModel().rightArm : renderer.getModel().leftArm).getInitialPose();
		poseStack.pushPose();
		poseStack.mulPose(WeaponRig.blocks(pose));
		// undo the pose the renderer gives a bare hand
		poseStack.mulPose(Axis.ZP.rotation(right ? -0.1f : 0.1f));
		poseStack.translate(-rest.x() / 16.0f, -rest.y() / 16.0f, -rest.z() / 16.0f);
		if (right) {
			renderer.renderRightHand(poseStack, collector, light, skin, player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE));
		} else {
			renderer.renderLeftHand(poseStack, collector, light, skin, player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE));
		}
		poseStack.popPose();
	}
}
