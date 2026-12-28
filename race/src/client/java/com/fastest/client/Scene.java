package com.fastest.client;

import com.fastest.Fastest;
import com.fastest.Runner;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Plays the script in the player's own game: who comes and goes, and what the camera sees. */
public final class Scene {
	private static Script script;
	private static ClientLevel level;
	private static Runner steve;
	private static int clock;
	private static int waits;
	private static CameraType cameraBefore;

	private Scene() {}

	static void begin(int in) {
		stop();
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || client.level.dimension() != Fastest.COURSE) {
			return;
		}
		level = client.level;
		clock = -in;
		waits = 0;
		Skins.make();
		script = new Script();
		cameraBefore = client.options.getCameraType();
		client.options.setCameraType(CameraType.FIRST_PERSON);
		steve = new Runner(Fastest.RUNNER, level);
		steve.setId(-7000);
		steve.setPos(client.player.position());
		level.addEntity(steve);
	}

	static void stop() {
		if (script == null) {
			return;
		}
		steve.discard();
		Minecraft.getInstance().options.setCameraType(cameraBefore);
		script = null;
		level = null;
	}

	public static boolean plays() {
		return script != null;
	}

	static Script script() {
		return script;
	}

	/** For the tests: how far it is, and how long it is. */
	public static int clock() {
		return clock;
	}

	public static int length() {
		return Script.END;
	}

	/** The moment that is drawn: always from what is being drawn, or they are at another one than the camera. */
	static float time(float partialTick) {
		return Mth.clamp(clock - 1 + partialTick, 0, Script.END);
	}

	/** How Steve is now; null while they are not there. */
	static Pose steve(Entity who, float partialTick) {
		return script == null || who != steve ? null : script.steve(time(partialTick));
	}

	/** Before everything else moves. */
	static void tick(Minecraft client) {
		if (script == null || client.isPaused()) {
			return;
		}
		if (client.level != level || client.player == null || !client.player.isAlive()) {
			stop();
			return;
		}
		if (clock < 0 && (client.screen != null || waits < 400 && !client.levelRenderer.isSectionCompiledAndVisible(BlockPos.containing(script.steve(0).at)))) {
			waits++;
			return; // the game is still loading the place
		}
		clock++;
		if (clock >= Script.END) {
			stop();
			client.player.connection.sendCommand("race stop");
			return;
		}
		Pose pose = script.steve(Mth.clamp(clock, 0, Script.END));
		if (pose != null) {
			place(steve, pose.at);
		}
	}

	/** Moves somebody of the scene instead of the game; false for all others. */
	public static boolean ticks(Entity entity) {
		return script != null && entity == steve;
	}

	/** Not out of what is loaded, or the game would forget about them; they are drawn where the script says anyway. */
	private static void place(Entity entity, Vec3 at) {
		Vec3 middle = Minecraft.getInstance().player.position();
		Vec3 off = at.subtract(middle).multiply(1, 0, 1);
		entity.setPos(off.length() < 88 ? at : middle.add(off.normalize().scale(88)).add(0, at.y - middle.y, 0));
		entity.setOldPosAndRot();
	}

	public static Shot shot(float partialTick) {
		return script == null ? null : script.shot(time(partialTick));
	}

	/** Whether an entity is not to be seen now. */
	public static boolean hides(Entity entity) {
		return script != null && entity == Minecraft.getInstance().player;
	}
}
