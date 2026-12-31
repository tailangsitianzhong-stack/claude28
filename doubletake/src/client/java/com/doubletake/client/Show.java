package com.doubletake.client;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.vertex.PoseStack;
import com.doubletake.Actor;
import com.doubletake.Stage;
import com.doubletake.DoubleTake;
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
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraEntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Plays the whole film in the player's own game. */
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
	/** Before it begins every clip is looked at once in the dark, so that all of it is there when it is cut to. */
	private static int warms;
	private static int warm;
	private static int waits;
	private static int stands;
	/** Until the place that is on next is there. */
	private static boolean waiting;
	private static CameraType cameraBefore;

	private Show() {}

	static void begin(int in) {
		stop();
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || client.level.dimension() != DoubleTake.STAGE) {
			return;
		}
		level = client.level;
		clock = -in;
		waits = 0;
		warms = 0;
		warm = 0;
		stands = 0;
		waiting = true;
		cameraBefore = client.options.getCameraType();
		client.options.setCameraType(CameraType.FIRST_PERSON);
		int id = -7000;
		for (Clip clip : Reel.CLIPS) {
			for (Role role : clip.cast()) {
				Actor actor = new Actor(DoubleTake.ACTOR, level);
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
		if (Minecraft.getInstance().level == level) {
			Changes.undo(level);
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
		return Mth.clamp((waiting ? clock : clock - 1 + (fixed < 0 ? partialTick : fixed)) / 20, 0, Reel.END);
	}

	static Role role(Actor actor) {
		Part part = CAST.get(actor);
		return part == null ? null : part.role;
	}

	/** For the film: which clip is on. */
	public static int clip(float partialTick) {
		return List.of(Reel.CLIPS).indexOf(Reel.clip(time(partialTick)));
	}

	/** Which place is on, or comes next. */
	public static int stands() {
		return stands;
	}

	/** For the film: whether the next place is not there yet, and nothing goes on. */
	public static boolean waits() {
		return level != null && waiting;
	}

	/** For the film: whether the place that is on has come from the server, as far as one can see. */
	public static boolean loaded() {
		int x = (int) Math.floor(Stage.STANDS[stands].x) >> 4;
		int z = (int) Math.floor(Stage.STANDS[stands].z) >> 4;
		for (int i = -9; i <= 9; i++) {
			for (int k = -9; k <= 9; k++) {
				if (i * i + k * k <= 81 && !level.getChunkSource().hasChunk(x + i, z + k)) {
					return false;
				}
			}
		}
		return true;
	}

	private static boolean ready() {
		return loaded() && Minecraft.getInstance().levelRenderer.isSectionCompiledAndVisible(BlockPos.containing(shot(1).eye()));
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
		int next = Reel.clip(Math.max(clock, 0) / 20f).stand;
		if (next != stands) {
			stands = next;
			waits = 0;
			waiting = true;
			ClientPlayNetworking.send(new DoubleTake.Stand(next));
			return;
		}
		if (waiting && (client.screen != null || waits < 400 && !ready())) {
			waits++;
			return; // the game is still loading the place
		}
		if (waiting && warms < Reel.CLIPS.length) {
			warm++;
			if (warm > 5 && client.levelRenderer.hasRenderedAllSections() || warm > 60) {
				warms++;
				warm = 0;
			}
			return;
		}
		waiting = clock < 0;
		clock++;
		if (clock >= END) {
			stop();
			client.player.connection.sendCommand("doubletake stop");
			return;
		}
		Reel.clip(time(1)).tick(time(1));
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
		float t = waiting && warms < Reel.CLIPS.length ? Reel.CLIPS[warms].from : time(partialTick);
		Window window = Minecraft.getInstance().getWindow();
		return Reel.clip(t).shot(t, window.getHeight() > window.getWidth());
	}

	/** For the film: what was seen from where, and who looked where, as JSON. */
	public static String track(float partialTick) {
		float t = time(partialTick);
		Shot shot = shot(partialTick);
		return String.format(java.util.Locale.ROOT, "{\"t\":%.5f,\"eye\":[%.4f,%.4f,%.4f],\"yaw\":%.4f,\"pitch\":%.4f,\"roll\":%.4f,\"fov\":%.4f,\"walked\":%.4f,\"bob\":%.4f}", t, shot.eye().x, shot.eye().y, shot.eye().z, shot.yaw(), shot.pitch(), shot.roll(), shot.fov(), eyes() == null ? 0f : eyes().walked(), eyes() == null ? 0f : eyes().bob());
	}

	/** What time of the day it is while the film is on, otherwise less than nothing. */
	public static long day() {
		return level == null ? -1 : Reel.clip(time(drawn)).day(time(drawn));
	}

	/** Through whose eyes it is seen right now, or null. */
	private static Gamer.Now eyes() {
		return level == null ? null : Reel.clip(time(drawn)).eyes(time(drawn));
	}

	/** Rocks the picture like the game does it with whoever walks. */
	public static void rock(CameraEntityRenderState state) {
		Gamer.Now now = eyes();
		state.bob = now == null ? 0 : now.bob();
		state.backwardsInterpolatedWalkDistance = now == null ? 0 : -now.walked();
	}

	public static void hand(PoseStack poses, SubmitNodeCollector nodes) {
		Gamer.Now now = eyes();
		if (now != null) {
			Window window = Minecraft.getInstance().getWindow();
			Hand.rock(now, poses);
			Hand.draw(now, Reel.clip(time(drawn)).holds(time(drawn)), window.getHeight() > window.getWidth(), Reel.clip(time(drawn)).lit(time(drawn)), poses, nodes);
		}
	}

	static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		if (level == null) {
			return;
		}
		if (waiting || clock < 1) {
			graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), 0xff000000);
		} else {
			Reel.clip(time(drawn)).screen(time(drawn), graphics);
		}
	}
}
