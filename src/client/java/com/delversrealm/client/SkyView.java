package com.delversrealm.client;

import com.delversrealm.dungeon.Hollow;
import com.delversrealm.enemy.Judgment;
import com.delversrealm.enemy.VoidTitan;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec3;

/**
 * Two attacks are seen from somewhere else than the player's eyes, and there the keys for walking mean the directions on the screen.
 * <p>While the {@link VoidTitan} stares, the player is seen from behind and he is always in the middle; walking to the side leads around him.
 * <p>While the archbishop passes {@link Judgment} the player sees the whole floor from below the roof of the nave, always from the same place
 * and with the pulpit at the top. Then the keys for walking mean the directions on the screen, the mouse turns nothing, and nobody attacks.
 */
public final class SkyView {
	/** Where the eye is: so high above the middle of the floor and so far back towards the door; how steeply it looks down, and how wide. */
	private static final double HEIGHT = 25.0;
	private static final double BACK = 6.5;
	private static final float PITCH = 70.0f;
	private static final float FOV = 78.0f;
	/** Ticks on the way up, and down again. */
	private static final float TAKES = 14.0f;

	/** The height of the slots and of the experience below the hearts. */
	private static final float LOWER = 28.0f;

	/** Behind the player as seen from the king: how far at most and at least, and how high above the ground there. */
	private static final double BEHIND = 16.0;
	private static final double CLOSE = 3.5;
	private static final double ABOVE = 2.6;
	private static final double SLOPE = 0.42;
	/** How far from the middle of the cavern the eye can be. */
	private static final double WALL = Hollow.RADIUS - 3.0;
	/** What of him is in the middle, if the player can be seen as well: so many degrees they are below it at most. */
	private static final double CHEST = 19.0;
	private static final double BELOW = 33.0;
	private static final float TITAN_FOV = 84.0f;

	private static Judgment judgment;
	private static VoidTitan titan;
	/** Where the player is, more or less: the eye follows them softly. */
	private static Vec3 focus;
	private static Vec3 focusBefore;
	private static boolean stares;
	private static float raised;
	private static float raisedBefore;

	private SkyView() {}

	static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(SkyView::tick);
		ClientPreAttackCallback.EVENT.register((client, player, clicks) -> isUp());
		// nothing is held up there, and what is left of the hearts goes to the edge, so that the whole floor can be seen
		for (Identifier hidden : List.of(VanillaHudElements.CROSSHAIR, VanillaHudElements.HOTBAR, VanillaHudElements.INFO_BAR, VanillaHudElements.EXPERIENCE_LEVEL,
				VanillaHudElements.HELD_ITEM_TOOLTIP)) {
			HudElementRegistry.replaceElement(hidden, element -> (graphics, delta) -> {
				if (!isUp()) {
					element.extractRenderState(graphics, delta);
				}
			});
		}
		for (Identifier lowered : List.of(VanillaHudElements.HEALTH_BAR, VanillaHudElements.ARMOR_BAR, VanillaHudElements.FOOD_BAR, VanillaHudElements.AIR_BAR)) {
			HudElementRegistry.replaceElement(lowered, element -> (graphics, delta) -> {
				graphics.pose().pushMatrix();
				graphics.pose().translate(0.0f, isUp() ? LOWER : 0.0f);
				element.extractRenderState(graphics, delta);
				graphics.pose().popMatrix();
			});
		}
	}

	private static void tick(Minecraft client) {
		raisedBefore = raised;
		LocalPlayer player = client.player;
		if (client.level == null || player == null || !player.isAlive() || player.isSpectator()) {
			judgment = null;
			titan = null;
			raised = raisedBefore = 0.0f;
			return;
		}
		if (judgment == null || judgment.isRemoved()) {
			judgment = null;
			for (Entity e : client.level.entitiesForRendering()) {
				if (e instanceof Judgment found && !found.isOver() && found.covers(player.position())) {
					judgment = found;
				} else if (e instanceof VoidTitan found && found.isStaring() && found.sees(player.position()) && titan == null) {
					titan = found;
					focus = null;
				}
			}
		}
		if (judgment != null || titan != null && titan.isRemoved()) {
			titan = null;
		}
		boolean stared = titan != null && titan.isStaring() && titan.sees(player.position());
		if (titan != null) {
			Vec3 at = new Vec3(player.getX(), Math.max(player.getY(), titan.getY()), player.getZ()); // it does not follow them into a hole
			focusBefore = focus == null ? at : focus;
			focus = focusBefore.lerp(at, 0.5);
			if (stares && !stared) { // they look at him when they see with their own eyes again
				player.setYRot(player.getYRot() + Mth.wrapDegrees(yaw(1.0f) - player.getYRot()));
				player.setXRot(-20.0f);
			}
		}
		stares = stared;
		boolean up = stared || judgment != null && !judgment.isOver() && judgment.covers(player.position());
		raised = Mth.clamp(raised + (up ? 1.0f : -1.0f) / TAKES, 0.0f, 1.0f);
		if (titan != null && !stared && raised <= 0.0f && raisedBefore <= 0.0f) {
			titan = null;
		}
		if (judgment == null && titan == null) {
			raised = 0.0f;
		}
	}

	/** Whether the player sees the room from above, or is just about to. */
	public static boolean isUp() {
		return (stares || judgment != null && !judgment.isOver()) && raised > 0.0f;
	}

	/** Whether the eye is not where the player's eyes are. */
	public static boolean isAway() {
		return (judgment != null || titan != null) && (raised > 0.0f || raisedBefore > 0.0f);
	}

	/** How far the eye has come, from 0 to 1. */
	public static float share(float partialTick) {
		float t = Mth.lerp(partialTick, raisedBefore, raised);
		return isAway() ? t * t * (3.0f - 2.0f * t) : 0.0f;
	}

	/** From the king to the player on the floor; whoever stands beside him or behind him is seen as if they stood before him. */
	private static Vec3 away(Vec3 at) {
		Vec3 way = at.subtract(titan.position());
		return new Vec3(way.x, 0.0, Math.min(way.z, -4.0)).normalize();
	}

	/** How far behind the player there is room. */
	private static double behind(Vec3 at, Vec3 away) {
		Vec3 from = at.subtract(titan.middle()).multiply(1.0, 0.0, 1.0);
		double along = from.dot(away);
		double room = along * along - from.lengthSqr() + WALL * WALL;
		return Mth.clamp(room <= 0.0 ? 0.0 : Math.sqrt(room) - along, CLOSE, BEHIND);
	}

	private static Vec3 behindPlayer(float partialTick) {
		Vec3 at = focusBefore.lerp(focus, partialTick);
		Vec3 away = away(at);
		double back = behind(at, away);
		return at.add(away.scale(back)).add(0.0, ABOVE + SLOPE * back, 0.0);
	}

	public static Vec3 position(float partialTick) {
		if (titan != null) {
			return behindPlayer(partialTick);
		}
		Direction f = judgment.forward();
		return judgment.position().add(-f.getStepX() * BACK, HEIGHT, -f.getStepZ() * BACK);
	}

	public static float yaw(float partialTick) {
		if (titan != null) {
			Vec3 away = away(focusBefore.lerp(focus, partialTick));
			return (float) Math.toDegrees(Math.atan2(away.x, -away.z));
		}
		return judgment.forward().toYRot();
	}

	public static float pitch(float partialTick) {
		if (titan != null) {
			Vec3 at = focusBefore.lerp(focus, partialTick);
			Vec3 eye = behindPlayer(partialTick);
			double king = Math.toDegrees(Math.atan2(titan.getY() + CHEST - eye.y, titan.position().subtract(eye).horizontalDistance()));
			double player = Math.toDegrees(Math.atan2(at.y + 0.9 - eye.y, at.subtract(eye).horizontalDistance()));
			return (float) -Math.min(king, player + BELOW);
		}
		return PITCH;
	}

	public static float fov() {
		return titan != null ? TITAN_FOV : FOV;
	}

	/** Which way the player walks, in degrees from the top of the screen to the right, or NaN if they stand still. */
	private static float way(Input keys) {
		int up = (keys.forward() ? 1 : 0) - (keys.backward() ? 1 : 0);
		int right = (keys.right() ? 1 : 0) - (keys.left() ? 1 : 0);
		return up == 0 && right == 0 ? Float.NaN : (float) Math.toDegrees(Math.atan2(right, up));
	}

	/** Turns the player where the keys point on the screen, so that they only ever walk straight ahead; null: as the game does it. */
	public static Input steer(Input keys) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (!isUp() || player == null) {
			return null;
		}
		float way = way(keys);
		if (Float.isNaN(way)) {
			return new Input(false, false, false, false, keys.jump(), keys.shift(), false);
		}
		player.setYRot(player.getYRot() + Mth.wrapDegrees(yaw(1.0f) + way - player.getYRot()));
		player.setXRot(0.0f);
		return new Input(true, false, false, false, keys.jump(), keys.shift(), keys.sprint());
	}
}
