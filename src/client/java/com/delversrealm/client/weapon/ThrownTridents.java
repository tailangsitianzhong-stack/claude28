package com.delversrealm.client.weapon;

import com.delversrealm.item.ModItems;
import com.delversrealm.item.Swimming;
import com.delversrealm.item.TridentThrow;
import com.delversrealm.network.TridentPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Tridents on their way from a player's hand and back into it ({@link TridentThrow}), with the water around them. */
final class ThrownTridents {
	/** Without word from the server it is over after so many ticks. */
	private static final int LOST = 120;

	private static final class Flight {
		final Vec3 from;
		final Vec3 way;
		final double length;
		final int start;
		/** Where it turned round and when, and when it is back in the hand; null until then. */
		Vec3 turned;
		int turnedAt;
		int back;
		boolean catching;

		Flight(Vec3 from, Vec3 to) {
			this.from = from;
			this.length = from.distanceTo(to);
			this.way = to.subtract(from).normalize();
			this.start = WeaponMotions.ticks();
		}
	}

	private static final Map<Integer, Flight> FLIGHTS = new HashMap<>();

	private ThrownTridents() {}

	static void init() {
		LevelRenderEvents.COLLECT_SUBMITS.register(ThrownTridents::draw);
	}

	static void clear() {
		FLIGHTS.clear();
	}

	/** Whether that player's trident is in the air, so that the hand is empty. */
	static boolean away(int player) {
		return FLIGHTS.containsKey(player);
	}

	static void on(TridentPayload payload) {
		if (payload.step() == TridentPayload.THROWN) {
			FLIGHTS.put(payload.player(), new Flight(payload.at(), payload.to()));
			return;
		}
		Flight flight = FLIGHTS.get(payload.player());
		if (payload.step() == TridentPayload.STRUCK) {
			WeaponEffects.add("trident_burst", payload.at(), 0.0f, 0.0f, 0.0f, 1.0f);
		}
		if (flight == null) {
			return;
		}
		WeaponEffects.add("trident_flight", "fade", payload.at(), yaw(flight.way), pitch(flight.way), 0.0f, 1.0f, 1.0f);
		flight.turned = payload.at();
		flight.turnedAt = WeaponMotions.ticks();
		flight.back = flight.turnedAt + payload.ticks();
	}

	/** After each tick; {@code caught} is told about those that are about to be caught. */
	static void tick(Minecraft client, java.util.function.Consumer<AbstractClientPlayer> caught) {
		int now = WeaponMotions.ticks();
		FLIGHTS.entrySet().removeIf(entry -> {
			Flight flight = entry.getValue();
			if (!(client.level.getEntity(entry.getKey()) instanceof AbstractClientPlayer player) || now - flight.start > LOST) {
				return true;
			}
			if (flight.turned == null) {
				return false;
			}
			if (!flight.catching && now >= flight.back - TridentThrow.CATCH_AT - 1) {
				flight.catching = true;
				caught.accept(player);
			}
			return now >= flight.back;
		});
	}

	static float yaw(Vec3 way) {
		return (float) Math.toDegrees(Math.atan2(-way.x, way.z));
	}

	static float pitch(Vec3 way) {
		return (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
	}

	/** Where the hand takes it at that moment of the motion "catch". */
	private static Vec3 hand(AbstractClientPlayer player, float partialTick) {
		float yaw = Minecraft.getInstance().player == player ? player.getViewYRot(partialTick) : Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
		double side = player.getMainArm() == HumanoidArm.RIGHT ? 0.44 : -0.44;
		return Swimming.spot(player.getPosition(partialTick), yaw, player.getViewXRot(partialTick), Swimming.amount(player, partialTick), 0.73, side,
				player.isCrouching() ? 1.25 : 1.5, Swimming.Shift.CATCH_TRIDENT);
	}

	private static void draw(LevelRenderContext context) {
		if (FLIGHTS.isEmpty()) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		float now = WeaponMotions.now(partialTick);
		Vec3 camera = context.levelState().cameraRenderState.pos;
		PoseStack poseStack = context.poseStack();
		FLIGHTS.forEach((id, flight) -> {
			if (!(client.level.getEntity(id) instanceof AbstractClientPlayer player)) {
				return;
			}
			Vec3 at;
			Vec3 way = flight.way;
			float time = Math.max(0.0f, now - flight.start);
			if (flight.turned == null) {
				at = flight.from.add(way.scale(Math.min(time * TridentThrow.SPEED, flight.length)));
			} else {
				Vec3 hand = hand(player, partialTick);
				float share = Mth.clamp((now - flight.turnedAt) / Math.max(1, flight.back - flight.turnedAt), 0.0f, 1.0f);
				at = flight.turned.lerp(hand, share);
				// shaft first: the prongs point away from the hand
				Vec3 out = flight.turned.subtract(hand);
				if (out.lengthSqr() > 0.25) {
					way = way.lerp(out.normalize(), Math.min(1.0, share * 3.0)).normalize();
				}
			}
			ItemStackRenderState item = new ItemStackRenderState();
			ItemStack held = player.getMainHandItem();
			client.getItemModelResolver().updateForLiving(item, held.is(ModItems.POSEIDON_TRIDENT) ? held : new ItemStack(ModItems.POSEIDON_TRIDENT),
					ItemDisplayContext.NONE, player);
			poseStack.pushPose();
			poseStack.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
			poseStack.mulPose(Axis.YP.rotationDegrees(180.0f - yaw(way)));
			poseStack.mulPose(Axis.XP.rotationDegrees(-pitch(way)));
			poseStack.mulPose(Axis.ZP.rotationDegrees(180.0f)); // the models are y down
			poseStack.pushPose();
			WeaponMotions.trident().placeItem(poseStack);
			item.submit(poseStack, context.submitNodeCollector(), LevelRenderer.getLightCoords(client.level, BlockPos.containing(at)), OverlayTexture.NO_OVERLAY, 0);
			poseStack.popPose();
			WeaponEffects.submitOnWeapon("trident_flight", "fly", time, poseStack, context.submitNodeCollector());
			poseStack.popPose();
		});
	}
}
