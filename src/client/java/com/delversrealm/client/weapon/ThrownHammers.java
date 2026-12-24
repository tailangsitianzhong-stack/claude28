package com.delversrealm.client.weapon;

import com.delversrealm.item.HammerThrow;
import com.delversrealm.item.ModItems;
import com.delversrealm.network.HammerPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The great prism hammers and umbral scythes that are in the air: they lie flat and spin, on the way that {@link HammerThrow} gives. */
final class ThrownHammers {
	/** The hammer spins about a point so far from the grip towards the head, in blocks. */
	private static final float CENTRE = 9.0f / 16.0f;
	/** One turn takes about so many ticks; there are only whole ones, so that it comes back as it left. */
	private static final float TURN = 5.6f;
	private static final int FADE = 4;

	private record Flight(boolean scythe, Vec3 from, Vec3 way, float width, int ticks, int start, float yaw, boolean left, boolean[] caught) {}

	private static final Map<Integer, Flight> FLIGHTS = new HashMap<>();

	private ThrownHammers() {}

	static void init() {
		LevelRenderEvents.COLLECT_SUBMITS.register(ThrownHammers::draw);
	}

	static void clear() {
		FLIGHTS.clear();
	}

	/** Whether that player's hammer is in the air, so that the hands are empty. */
	static boolean away(int player) {
		return FLIGHTS.containsKey(player);
	}

	static void start(AbstractClientPlayer player, HammerPayload payload) {
		Flight flight = new Flight(payload.step() == HammerPayload.THROWN_SCYTHE, payload.from(), payload.way(), payload.width(), Math.max(1, payload.ticks()), WeaponMotions.ticks(), yaw(player, 1.0f),
				player.getMainArm() == HumanoidArm.LEFT, new boolean[1]);
		FLIGHTS.put(player.getId(), flight);
		// the ring turns by itself
		int flying = Math.max(1, flight.ticks - FADE);
		String ring = flight.scythe ? "umbral_whirl" : "hammer_whirl";
		float size = flight.scythe ? 0.62f : 1.0f;
		WeaponEffects.follow(ring, flight.scythe ? "spin" : "fly", (time, partialTick) -> at(player, flight, time, partialTick), flight.yaw, size, 0, flying);
		WeaponEffects.follow(ring, "fade", (time, partialTick) -> at(player, flight, flying + time, partialTick), flight.yaw, size, flying, FADE);
	}

	/** After each tick; {@code caught} is told about those that are about to be caught. */
	static void tick(Minecraft client, Consumer<AbstractClientPlayer> caught) {
		int now = WeaponMotions.ticks();
		FLIGHTS.entrySet().removeIf(entry -> {
			Flight flight = entry.getValue();
			if (!(client.level.getEntity(entry.getKey()) instanceof AbstractClientPlayer player)) {
				return true;
			}
			if (!flight.caught[0] && now - flight.start >= flight.ticks - HammerThrow.CATCH_AT - 1) {
				flight.caught[0] = true;
				caught.accept(player);
			}
			return now - flight.start >= flight.ticks;
		});
	}

	private static float yaw(AbstractClientPlayer player, float partialTick) {
		return Minecraft.getInstance().player == player ? player.getViewYRot(partialTick) : Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
	}

	private static Vec3 at(AbstractClientPlayer player, Flight flight, float time, float partialTick) {
		Vec3 hand = HammerThrow.hand(player.getPosition(partialTick), yaw(player, partialTick), flight.left);
		return HammerThrow.at(flight.from, flight.way, flight.width, hand, Mth.clamp(time / flight.ticks, 0.0f, 1.0f));
	}

	private static void draw(LevelRenderContext context) {
		if (FLIGHTS.isEmpty()) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 camera = context.levelState().cameraRenderState.pos;
		PoseStack poseStack = context.poseStack();
		FLIGHTS.forEach((id, flight) -> {
			if (!(client.level.getEntity(id) instanceof AbstractClientPlayer player)) {
				return;
			}
			float time = Math.max(0.0f, WeaponMotions.now(partialTick) - flight.start);
			Vec3 at = at(player, flight, time, partialTick);
			ItemStack held = player.getMainHandItem();
			ItemStackRenderState item = new ItemStackRenderState();
			Item thrown = flight.scythe ? ModItems.UMBRAL_SCYTHE : ModItems.PRISM_HAMMER;
			client.getItemModelResolver().updateForLiving(item, held.is(thrown) ? held : new ItemStack(thrown), ItemDisplayContext.NONE, player);
			// anticlockwise seen from above, or the other way from a left hand
			float turned = Math.max(1, Math.round(flight.ticks / TURN)) * 360.0f * Math.min(1.0f, time / flight.ticks);
			poseStack.pushPose();
			poseStack.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
			poseStack.mulPose(Axis.YP.rotationDegrees(180.0f - yaw(player, partialTick) + (flight.left ? -turned : turned)));
			poseStack.mulPose(Axis.ZP.rotationDegrees(180.0f)); // the models are y down
			poseStack.mulPose(Axis.ZP.rotationDegrees(flight.left ? 90.0f : -90.0f)); // on its side, the striking face ahead of the spin
			poseStack.translate(0.0f, 0.0f, CENTRE);
			(flight.scythe ? WeaponMotions.scythe() : WeaponMotions.hammer()).placeItem(poseStack);
			item.submit(poseStack, context.submitNodeCollector(), LevelRenderer.getLightCoords(client.level, BlockPos.containing(at)), OverlayTexture.NO_OVERLAY, 0);
			poseStack.popPose();
		});
	}
}
