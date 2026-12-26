package com.delversrealm.client;

import com.delversrealm.enemy.Judgment;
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
 * While the archbishop passes {@link Judgment} the player sees the whole floor from below the roof of the nave, always from the same place
 * and with the pulpit at the top. Then the keys for walking mean the directions on the screen, the mouse turns nothing, and nobody attacks.
 */
public final class SkyView {
	/** Where the eye is: so high above the middle of the floor and so far back towards the door; how steeply it looks down, and how wide. */
	private static final double HEIGHT = 25.0;
	private static final double BACK = 6.5;
	private static final float PITCH = 70.0f;
	public static final float FOV = 78.0f;
	/** Ticks on the way up, and down again. */
	private static final float TAKES = 14.0f;

	/** The height of the slots and of the experience below the hearts. */
	private static final float LOWER = 28.0f;

	private static Judgment judgment;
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
			raised = raisedBefore = 0.0f;
			return;
		}
		if (judgment == null || judgment.isRemoved()) {
			judgment = null;
			for (Entity e : client.level.entitiesForRendering()) {
				if (e instanceof Judgment found && !found.isOver() && found.covers(player.position())) {
					judgment = found;
				}
			}
		}
		boolean up = judgment != null && !judgment.isOver() && judgment.covers(player.position());
		raised = Mth.clamp(raised + (up ? 1.0f : -1.0f) / TAKES, 0.0f, 1.0f);
		if (judgment == null) {
			raised = 0.0f;
		}
	}

	/** Whether the player sees the room from above, or is just about to. */
	public static boolean isUp() {
		return judgment != null && !judgment.isOver() && raised > 0.0f;
	}

	/** Whether the eye is not where the player's eyes are. */
	public static boolean isAway() {
		return judgment != null && (raised > 0.0f || raisedBefore > 0.0f);
	}

	/** How far the eye has come, from 0 to 1. */
	public static float share(float partialTick) {
		float t = Mth.lerp(partialTick, raisedBefore, raised);
		return isAway() ? t * t * (3.0f - 2.0f * t) : 0.0f;
	}

	public static Vec3 position() {
		Direction f = judgment.forward();
		return judgment.position().add(-f.getStepX() * BACK, HEIGHT, -f.getStepZ() * BACK);
	}

	public static float yaw() {
		return judgment.forward().toYRot();
	}

	public static float pitch() {
		return PITCH;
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
		player.setYRot(player.getYRot() + Mth.wrapDegrees(yaw() + way - player.getYRot()));
		player.setXRot(0.0f);
		return new Input(true, false, false, false, keys.jump(), keys.shift(), keys.sprint());
	}
}
