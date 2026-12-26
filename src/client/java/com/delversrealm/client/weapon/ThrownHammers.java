package com.delversrealm.client.weapon;

import com.delversrealm.item.HammerThrow;
import com.delversrealm.item.HammerThrow.Kind;
import com.delversrealm.item.ModItems;
import com.delversrealm.network.HammerPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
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

/** The great prism hammers, umbral scythes, twin blades and axes that are in the air: they lie flat and spin, the axes end over end, on the way that {@link HammerThrow} gives. */
final class ThrownHammers {
	/** The hammer spins about a point so far from the grip towards the head, in blocks. */
	private static final float CENTRE = 9.0f / 16.0f;
	/** One turn takes about so many ticks; there are only whole ones, so that it comes back as it left. */
	private static final float TURN = 5.6f;
	private static final int FADE = 4;
	/** The same for the blades: they spin faster. */
	private static final float BLADE_TURN = 4.0f;
	/** The axe turns upright, about the middle of its vortex; how far its head is up, in degrees, when it leaves the hand and when it is back. */
	private static final float VORTEX = 15.4f / 16.0f;
	private static final float AXE_TURN = 6.0f;
	private static final float AXE_LEAVES = 39.0f;
	private static final float AXE_CAUGHT = 53.5f;

	/** {@code other} is the one of two blades that left the other hand. */
	private record Flight(Kind kind, boolean other, Vec3 from, Vec3 way, float width, int ticks, int start, float yaw, boolean left, boolean[] caught) {}

	private static final Map<Integer, List<Flight>> FLIGHTS = new HashMap<>();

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
		Kind kind = Kind.of(payload.step());
		if (kind == null) {
			return;
		}
		boolean other = payload.step() == HammerPayload.THROWN_WIND;
		Flight flight = new Flight(kind, other, payload.from(), payload.way(), payload.width(), Math.max(1, payload.ticks()), WeaponMotions.ticks(), yaw(player, 1.0f),
				player.getMainArm() == HumanoidArm.LEFT, new boolean[1]);
		if (!other) {
			FLIGHTS.remove(player.getId());
		}
		FLIGHTS.computeIfAbsent(player.getId(), id -> new ArrayList<>()).add(flight);
		// the ring turns by itself
		if (kind == Kind.AXE) {
			WeaponEffects.follow(WeaponEffects.of(player, "king_whirl"), "fly", (time, partialTick) -> at(player, flight, time, partialTick), flight.yaw, 0, flight.ticks);
			// over the own hand it would hide everything
			WeaponEffects.follow(WeaponEffects.of(player, "king_whirl"), "fade", (time, partialTick) -> WeaponMotions.ownView(player) ? null : at(player, flight, flight.ticks, partialTick), flight.yaw, flight.ticks, FADE);
			return;
		}
		int flying = Math.max(1, flight.ticks - FADE);
		String ring = kind == Kind.SCYTHE ? "umbral_whirl" : kind == Kind.HAMMER ? "hammer_whirl" : other ? "sand_whirl_wind" : "sand_whirl_sun";
		float size = kind == Kind.SCYTHE ? 0.62f : 1.0f;
		WeaponEffects.follow(ring, kind == Kind.SCYTHE ? "spin" : "fly", (time, partialTick) -> at(player, flight, time, partialTick), flight.yaw, size, 0, flying);
		WeaponEffects.follow(ring, "fade", (time, partialTick) -> at(player, flight, flying + time, partialTick), flight.yaw, size, flying, FADE);
	}

	/** After each tick; {@code caught} is told about those that are about to be caught. */
	static void tick(Minecraft client, Consumer<AbstractClientPlayer> caught) {
		int now = WeaponMotions.ticks();
		FLIGHTS.entrySet().removeIf(entry -> {
			Flight flight = entry.getValue().getFirst();
			if (!(client.level.getEntity(entry.getKey()) instanceof AbstractClientPlayer player)) {
				return true;
			}
			if (!flight.caught[0] && now - flight.start >= flight.ticks - flight.kind.catchAt() - 1) {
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
		Vec3 hand = HammerThrow.hand(player, flight.kind, flight.other, yaw(player, partialTick), partialTick);
		return HammerThrow.at(flight.kind, flight.from, flight.way, flight.width, hand, Mth.clamp(time / flight.ticks, 0.0f, 1.0f));
	}

	private static void draw(LevelRenderContext context) {
		if (FLIGHTS.isEmpty()) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 camera = context.levelState().cameraRenderState.pos;
		PoseStack poseStack = context.poseStack();
		FLIGHTS.forEach((id, flights) -> flights.forEach(flight -> {
			if (!(client.level.getEntity(id) instanceof AbstractClientPlayer player)) {
				return;
			}
			float time = Math.max(0.0f, WeaponMotions.now(partialTick) - flight.start);
			Vec3 at = at(player, flight, time, partialTick);
			ItemStack held = player.getMainHandItem();
			ItemStackRenderState item = new ItemStackRenderState();
			Item thrown = flight.kind == Kind.SCYTHE ? ModItems.UMBRAL_SCYTHE : flight.kind == Kind.HAMMER ? ModItems.PRISM_HAMMER
					: flight.kind == Kind.AXE ? ModItems.WITHERED_KING_AXE : ModItems.SAND_KING_TWINBLADES;
			ItemStack shown = held.is(thrown) ? held : new ItemStack(thrown);
			client.getItemModelResolver().updateForLiving(item, WeaponMotions.blade(shown, flight.other), ItemDisplayContext.NONE, player);
			// anticlockwise seen from above, or the other way from a left hand
			boolean left = flight.left != flight.other;
			float turned = Math.max(1, Math.round(flight.ticks / (flight.kind == Kind.BLADES ? BLADE_TURN : TURN))) * 360.0f * Math.min(1.0f, time / flight.ticks);
			poseStack.pushPose();
			poseStack.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
			if (flight.kind == Kind.AXE) {
				float share = Math.min(1.0f, time / flight.ticks);
				float turns = Math.max(1, Math.round(flight.ticks / AXE_TURN)) * 360.0f;
				poseStack.mulPose(Axis.YP.rotationDegrees(180.0f - yaw(player, partialTick)));
				poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(share, AXE_LEAVES, AXE_CAUGHT - turns))); // from the top to the front
				poseStack.mulPose(Axis.ZP.rotationDegrees(180.0f));
				poseStack.translate(0.0f, 0.0f, VORTEX);
			} else {
				poseStack.mulPose(Axis.YP.rotationDegrees(180.0f - yaw(player, partialTick) + (left ? -turned : turned)));
				poseStack.mulPose(Axis.ZP.rotationDegrees(180.0f)); // the models are y down
				poseStack.mulPose(Axis.ZP.rotationDegrees(left ? 90.0f : -90.0f)); // on its side, the striking face ahead of the spin
				poseStack.translate(0.0f, 0.0f, CENTRE);
			}
			WeaponMotions.rig(shown).placeItem(poseStack);
			item.submit(poseStack, context.submitNodeCollector(), LevelRenderer.getLightCoords(client.level, BlockPos.containing(at)), OverlayTexture.NO_OVERLAY, 0);
			poseStack.popPose();
		}));
	}
}
