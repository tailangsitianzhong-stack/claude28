package com.topfive.client;

import com.mojang.blaze3d.platform.Window;
import com.topfive.Actor;
import com.topfive.Sets;
import com.topfive.TopFive;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Plays the whole countdown in the player's own game. */
public final class Show {
	private static final int END = (int) Math.ceil(Reel.END * 20);

	private record Part(Clip clip, Role role) {}

	private static ClientLevel level;
	private static final Map<Actor, Part> CAST = new LinkedHashMap<>();
	/** For the film: the part of the tick at which everything is, whatever the game itself thinks; or less than nothing. */
	public static float fixed = -1;
	/** For the film: stands still, until all of the place is there. */
	public static boolean held;
	/** At which part of a tick the picture is that is being drawn. */
	private static float drawn;
	private static int clock;
	private static int waits;
	private static int stands;
	private static CameraType cameraBefore;

	private Show() {}

	static void begin(int in) {
		stop();
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || client.level.dimension() != TopFive.STAGE) {
			return;
		}
		level = client.level;
		clock = -in;
		waits = 0;
		stands = 0;
		Bones.make();
		Boxes.make();
		cameraBefore = client.options.getCameraType();
		client.options.setCameraType(CameraType.FIRST_PERSON);
		int id = -7000;
		for (Clip clip : Reel.CLIPS) {
			for (Role role : clip.cast()) {
				Actor actor = new Actor(TopFive.ACTOR, level);
				actor.setId(id--);
				actor.setPos(client.player.position()); // somewhere that is loaded
				actor.setOldPosAndRot();
				CAST.put(actor, new Part(clip, role));
				level.addEntity(actor);
			}
		}
	}

	static void stop() {
		if (level == null) {
			return;
		}
		CAST.keySet().forEach(Entity::discard);
		CAST.clear();
		Minecraft client = Minecraft.getInstance();
		client.options.setCameraType(cameraBefore);
		level = null;
		if (client.player != null) {
			client.player.setNoGravity(false);
		}
	}

	public static boolean plays() {
		return level != null;
	}

	/** How many ticks it has played. */
	public static int clock() {
		return clock;
	}

	/** The moment that is drawn, in seconds. */
	public static float time(float partialTick) {
		return Mth.clamp((clock - 1 + (fixed < 0 ? partialTick : fixed)) / 20, 0, Reel.END);
	}

	static Role role(Actor actor) {
		Part part = CAST.get(actor);
		return part == null ? null : part.role;
	}

	/** Which place is on, or comes next. */
	public static int stands() {
		return stands;
	}

	/** For the film: whether the place that is on has come from the server, as far as one can see. */
	public static boolean loaded() {
		int x = Sets.x(stands) >> 4;
		for (int i = -9; i <= 9; i++) {
			for (int k = -9; k <= 9; k++) {
				if (i * i + k * k <= 81 && !level.getChunkSource().hasChunk(x + i, k)) {
					return false;
				}
			}
		}
		return true;
	}

	private static boolean ready() {
		return loaded() && Minecraft.getInstance().levelRenderer.isSectionCompiledAndVisible(BlockPos.containing(shot(1).eye()));
	}

	/** Has the player brought to the place that is on next. */
	private static void stand() {
		int set = Reel.next(time(1)).set;
		if (set != stands) {
			stands = set;
			waits = 0;
			ClientPlayNetworking.send(new TopFive.Stand(set));
		}
	}

	/** Before everything else moves. */
	static void tick(Minecraft client) {
		if (level == null || client.isPaused()) {
			return;
		}
		if (client.level != level || client.player == null || !client.player.isAlive()) {
			stop();
			return;
		}
		// or whoever watches falls out of the place
		client.player.setDeltaMovement(Vec3.ZERO);
		client.player.setNoGravity(true);
		if (held) {
			return;
		}
		boolean cut = clock < 0 || Reel.clip(time(1)) == null && Reel.clip(time(2)) != null;
		if (cut && (client.screen != null || waits < 400 && !ready())) {
			waits++;
			return; // the game is still loading the place
		}
		clock++;
		if (clock >= END) {
			stop();
			client.player.connection.sendCommand("top5 stop");
			return;
		}
		stand();
		Clip clip = Reel.clip(time(1));
		if (clip != null) {
			clip.tick(time(1));
		}
	}

	/** Moves somebody of the show instead of the game; false for all others. */
	public static boolean ticks(Entity entity) {
		return entity instanceof Actor actor && CAST.containsKey(actor);
	}

	/** Null for whoever is not of the show. Puts them to where they are at this very moment, shadow and all. */
	public static Boolean seen(Entity entity) {
		if (level == null) {
			return null;
		}
		Part part = entity instanceof Actor actor ? CAST.get(actor) : null;
		if (part == null) {
			return entity == Minecraft.getInstance().player ? false : null;
		}
		float t = time(drawn);
		Vec3 at = clock < 1 || Reel.clip(t) != part.clip ? null : part.role.at(t);
		if (at == null) {
			return false;
		}
		entity.setPos(at);
		entity.setOldPosAndRot();
		return true;
	}

	public static Shot shot(float partialTick) {
		if (level == null) {
			return null;
		}
		drawn = partialTick;
		float t = time(partialTick);
		Clip clip = Reel.next(t);
		Shot shot = clip.shot(Math.max(t, clip.from));
		Window window = Minecraft.getInstance().getWindow();
		float band = band(clip, window.getWidth(), window.getHeight());
		if (band == 1) {
			return shot;
		}
		// so much more of the place above and below that all of the width still fits; black hides it
		float fov = (float) Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(shot.fov()) / 2) / band));
		return new Shot(shot.eye(), shot.yaw(), shot.pitch(), shot.roll(), fov);
	}

	/** How much of the height of a screen the clip has: all of it, unless the screen is narrower than the clip. */
	private static float band(Clip clip, float wide, float high) {
		float band = wide * 720 / (clip.wide * high);
		return band < 0.999f ? band : 1;
	}

	static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		if (level == null) {
			return;
		}
		int wide = graphics.guiWidth();
		int high = graphics.guiHeight();
		float t = time(delta.getGameTimeDeltaPartialTick(false));
		Clip clip = Reel.clip(t);
		float unit = Math.min(wide / 1280f, high / 720f);
		if (clip == null || clock < 1) {
			boolean upright = high > wide; // there the card keeps to the middle, black above and below
			graphics.fill(0, 0, wide, high, upright ? 0xff000000 : 0xff00ffff);
			graphics.pose().pushMatrix();
			graphics.pose().translate((wide - 1280 * unit) / 2, (high - 720 * unit) / 2);
			graphics.pose().scale(unit, unit);
			if (upright) {
				graphics.fill(0, 0, 1280, 720, 0xff00ffff);
			}
			graphics.enableScissor(0, 0, 1280, 720); // what comes in from outside stays outside on a higher screen too
			Cards.draw(graphics, t * Cards.FPS - 0.5f); // each of its pictures is seen for a while, and this is the middle of it
			graphics.disableScissor();
			graphics.pose().popMatrix();
			if (upright) { // to the very pixel: the scissor lets a row of what comes in from outside through
				graphics.pose().pushMatrix();
				graphics.pose().scale(1 / 16f, 1 / 16f);
				int over = Math.round((high - wide * 9 / 16f) / 2 * 16);
				graphics.fill(0, 0, wide * 16, over, 0xff000000);
				graphics.fill(0, high * 16 - over, wide * 16, high * 16, 0xff000000);
				graphics.pose().popMatrix();
			}
			return;
		}
		// black on both sides, to the very pixel
		graphics.pose().pushMatrix();
		graphics.pose().scale(1 / 16f, 1 / 16f);
		float band = band(clip, wide, high);
		int side = Math.round((wide - clip.wide(t) * high * band / 720f) / 2 * 16);
		if (side > 0) {
			graphics.fill(0, 0, side, high * 16, 0xff000000);
			graphics.fill(wide * 16 - side, 0, wide * 16, high * 16, 0xff000000);
		}
		int over = Math.round((1 - band) * high / 2 * 16);
		if (over > 0) {
			graphics.fill(0, 0, wide * 16, over, 0xff000000);
			graphics.fill(0, high * 16 - over, wide * 16, high * 16, 0xff000000);
		}
		graphics.pose().popMatrix();
	}
}
