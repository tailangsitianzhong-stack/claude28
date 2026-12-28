package com.budgetelytra.client;

import com.budgetelytra.BudgetElytra;
import com.budgetelytra.Highland;
import com.budgetelytra.Person;
import com.budgetelytra.Terrain;
import com.budgetelytra.Thing;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Plays the script in the player's own game: who comes and goes, what is heard, and what the camera sees. */
public final class Scene {
	private static final int BLACK = 10;

	private static Script script;
	private static ClientLevel level;
	private static Person steve;
	private static Person alex;
	private static int clock;
	private static float shake;
	private static float shakeBefore;
	private static CameraType cameraBefore;
	/** Played in this world before, so that one key plays it again. */
	private static boolean known;

	private Scene() {}

	static void begin(int in) {
		stop();
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || client.level.dimension() != Highland.KEY) {
			return;
		}
		level = client.level;
		known = true;
		Skins.make();
		clock = -in;
		shake = shakeBefore = 0;
		script = new Script(level);
		cameraBefore = client.options.getCameraType();
		client.options.setCameraType(CameraType.FIRST_PERSON);
		int id = -7000;
		steve = new Person(BudgetElytra.PERSON, level);
		alex = new Person(BudgetElytra.PERSON, level);
		for (Entity one : new Entity[] {steve, alex}) {
			one.setId(id--);
			one.setPos(script.alex(0).at); // somewhere that is loaded
			level.addEntity(one);
		}
		for (Thing thing : script.things) {
			thing.setId(id--);
			thing.setPos(script.alex(0).at);
			level.addEntity(thing);
		}
	}

	static void stop() {
		if (script == null) {
			return;
		}
		steve.discard();
		alex.discard();
		script.things.forEach(Thing::discard);
		Minecraft.getInstance().options.setCameraType(cameraBefore);
		script = null;
		level = null;
	}

	static void forget() {
		stop();
		known = false;
	}

	public static boolean plays() {
		return script != null;
	}

	static boolean plays(Script which) {
		return script != null && script == which;
	}

	static void again(Minecraft client) {
		if (known && script == null && client.player != null) {
			client.player.connection.sendCommand("budget start");
		}
	}

	/** For the tests: how far it is, and how long it is. */
	public static int clock() {
		return clock;
	}

	public static int length() {
		return Script.END + BLACK;
	}

	/** The moment that is drawn: always from what is being drawn, or they are at another one than the camera. */
	static float time(float partialTick) {
		return Mth.clamp(clock - 1 + partialTick, 0, Script.END);
	}

	/** How they hold themselves now; null while they are not there. */
	static Look look(Entity who, float partialTick) {
		return script == null ? null : who == steve ? script.steve(time(partialTick)) : who == alex ? script.alex(time(partialTick)) : null;
	}

	static boolean steve(Entity who) {
		return who == steve;
	}

	/** For the tests: who has their middle in something solid, and whether the camera has. */
	public static String wrong() {
		StringBuilder wrong = new StringBuilder();
		float t = Mth.clamp(clock, 0, Script.END);
		for (Look look : new Look[] {script.steve(t), script.alex(t)}) {
			if (look != null && Terrain.rock(look.high < 0.5f ? look.at.add(0, look.lean < -45 ? 0.2 : 0.9, 0) : look.at)) {
				wrong.append(look.wings).append(" at ").append(look.at).append(' ');
			}
		}
		if (Terrain.rock(script.shot(t).eye())) {
			wrong.append("the camera at ").append(script.shot(t).eye());
		}
		return wrong.toString();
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
		clock++;
		shakeBefore = shake;
		shake = shake < 0.03f ? 0 : shake * 0.76f;
		if (clock >= Script.END + BLACK) {
			stop();
			client.player.connection.sendCommand("budget stop");
			return;
		}
		place(steve);
		place(alex);
		script.things.forEach(Scene::place);
		script.events.getOrDefault(clock, List.of()).forEach(Runnable::run);
		shake = Math.max(shake, script.shakes.getOrDefault(clock, 0.0f));
	}

	/** Heard the same wherever the camera is. */
	static void near(SoundEvent sound, float volume, float pitch) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
	}

	static void sound(SoundEvent sound, Vec3 at, float volume, float pitch) {
		level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.NEUTRAL, volume, pitch, false);
	}

	static void particles(ParticleOptions what, Vec3 at, int many, double wide) {
		var random = level.getRandom();
		for (int i = 0; i < many; i++) {
			level.addParticle(what, at.x + (random.nextDouble() - 0.5) * 2 * wide, at.y + random.nextDouble() * wide, at.z + (random.nextDouble() - 0.5) * 2 * wide,
					(random.nextDouble() - 0.5) * 0.2, random.nextDouble() * 0.2, (random.nextDouble() - 0.5) * 0.2);
		}
	}

	/** Moves somebody of the scene instead of the game; false for all others. */
	public static boolean ticks(Entity entity) {
		return script != null && (entity == steve || entity == alex || entity instanceof Thing);
	}

	/** Not out of what is loaded, or the game would forget about them; they are drawn where the script says anyway. */
	private static void place(Entity entity) {
		float now = Mth.clamp(clock, 0, Script.END);
		Vec3 at = null;
		if (entity instanceof Thing thing) {
			Thing.Pose pose = thing.pose.apply(now);
			at = pose == null ? null : pose.at();
		} else {
			Look look = entity == steve ? script.steve(now) : script.alex(now);
			at = look == null ? null : look.at;
		}
		if (at != null) {
			Vec3 middle = Minecraft.getInstance().player.position();
			Vec3 off = at.subtract(middle).multiply(1, 0, 1);
			entity.setPos(off.length() < 88 ? at : middle.add(off.normalize().scale(88)).add(0, at.y - middle.y, 0));
		}
		entity.setOldPosAndRot();
	}

	public static Shot shot(float partialTick) {
		if (script == null) {
			return null;
		}
		float t = Mth.clamp(clock - 1 + partialTick, 0, Script.END);
		Shot shot = script.shot(t);
		float shakes = Mth.lerp(partialTick, shakeBefore, shake);
		return shakes == 0 ? shot : new Shot(shot.eye(), shot.yaw() + shakes * wobble(t, 0), shot.pitch() + shakes * wobble(t, 1), shot.fov());
	}

	private static float wobble(float t, int axis) {
		return Mth.sin(t * 1.25f + axis * 1.7f) + 0.35f * Mth.sin(t * 2.1f + axis * 4.1f);
	}

	/** Whether an entity is not to be seen now. */
	public static boolean hides(Entity entity) {
		return script != null && entity == Minecraft.getInstance().player;
	}

	static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		float t = clock - 1 + delta.getGameTimeDeltaPartialTick(false);
		if (script != null && (t < 0 || t >= Script.END)) {
			graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), 0xff000000);
		}
	}
}
