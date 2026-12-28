package com.threehours.client;

import com.threehours.Morning;
import com.threehours.Terrain;
import com.threehours.Thing;
import com.threehours.ThreeHours;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.fish.AbstractFish;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Plays the script in the player's own game: who comes and goes, what is heard, and what the camera sees. */
public final class Scene {
	public static final RenderStateDataKey<Identifier> SKIN = RenderStateDataKey.create(() -> "threehours skin");
	/** Forward and sideways in degrees, and around which height. */
	public static final RenderStateDataKey<Vector3f> TILT = RenderStateDataKey.create(() -> "threehours tilt");
	public static final RenderStateDataKey<Float> ARMS = RenderStateDataKey.create(() -> "threehours arms");
	public static final RenderStateDataKey<Boolean> HEADLESS = RenderStateDataKey.create(() -> "threehours headless");
	/** Sits like somebody on two legs. */
	public static final RenderStateDataKey<Boolean> UPRIGHT = RenderStateDataKey.create(() -> "threehours upright");
	private static final int BLACK = 14;

	private static Script script;
	private static ClientLevel level;
	private static final Map<Entity, Actor> ACTORS = new IdentityHashMap<>();
	private static final Map<Actor, Vec3> STEPS = new HashMap<>();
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
		if (client.level == null || client.level.dimension() != Morning.KEY) {
			return;
		}
		level = client.level;
		known = true;
		Skins.make();
		STEPS.clear();
		clock = -in;
		shake = shakeBefore = 0;
		script = new Script(level);
		cameraBefore = client.options.getCameraType();
		client.options.setCameraType(CameraType.FIRST_PERSON);
		int id = -7000;
		for (Actor actor : script.all) {
			ACTORS.put(actor.body, actor);
			actor.body.setId(id--);
			actor.moves(0);
			actor.turns(0, true);
			level.addEntity(actor.body);
		}
		for (Thing thing : script.things) {
			thing.setId(id--);
			thing.setPos(script.me.place(0)); // somewhere that is loaded
			level.addEntity(thing);
		}
	}

	static void stop() {
		if (script == null) {
			return;
		}
		script.all.forEach(actor -> actor.body.discard());
		script.things.forEach(Thing::discard);
		ACTORS.clear();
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

	static void again(Minecraft client) {
		if (known && script == null && client.player != null) {
			client.player.connection.sendCommand("sleepy start");
		}
	}

	/** For the tests: how far it is, and how long it is. */
	public static int clock() {
		return clock;
	}

	public static int length() {
		return Script.END + BLACK;
	}

	/** The moment that is drawn. */
	public static float time() {
		return clock - 1 + Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
	}

	/** For the tests: who has their middle in something solid, and whether the camera has. */
	public static String wrong() {
		StringBuilder wrong = new StringBuilder();
		for (Actor actor : script.all) {
			boolean stuck = actor.name.startsWith("plant") || actor.name.startsWith("heap") || actor.name.equals("mined") || actor.name.equals("fished") || actor.name.equals("salmon");
			if (!stuck && !actor.away(clock) && Terrain.rock(actor.place(clock).add(0, 0.9, 0))) {
				wrong.append(' ').append(actor.name).append(" at ").append(actor.place(clock));
			}
		}
		if (clock >= 1 && clock < Script.END && Terrain.rock(script.shot(clock).eye())) {
			wrong.append(" the camera at ").append(script.shot(clock).eye());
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
		shake = shake < 0.03f ? 0 : shake * 0.8f;
		if (clock >= Script.END + BLACK) {
			stop();
			client.player.connection.sendCommand("sleepy stop");
			return;
		}
		script.events.getOrDefault(clock, List.of()).forEach(Runnable::run);
		if (clock == Script.BOOM) {
			Vec3 at = script.shot(clock).eye().add(Vec3.directionFromRotation(0, script.gaze(clock)[0]).scale(1.6));
			particles(ParticleTypes.EXPLOSION_EMITTER, at, 1, 0);
			sound(SoundEvents.GENERIC_EXPLODE.value(), at, 2.0f, 0.8f);
			shake = 4;
		}
		if (clock > 0) {
			script.all.forEach(Scene::step);
		}
	}

	private static void step(Actor who) {
		Vec3 now = who.place(clock);
		Vec3 last = STEPS.putIfAbsent(who, now);
		if (last == null || last.distanceTo(now) < who.steps) {
			return;
		}
		STEPS.put(who, now);
		if (who.away(clock)) {
			return;
		}
		LivingEntity body = who.body;
		if (body instanceof IronGolem) {
			sound(SoundEvents.IRON_GOLEM_STEP, now, 0.55f, who == script.me ? 1.0f : 0.8f);
			if (who != script.me && now.distanceTo(script.me.place(clock)) < 9) {
				shake = Math.max(shake, 0.55f);
			}
		} else {
			sound(body instanceof Sheep ? SoundEvents.SHEEP_STEP : SoundEvents.GRASS_STEP, now, 0.35f, 1.0f);
		}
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
		Actor actor = ACTORS.get(entity);
		if (actor == null) {
			return script != null && entity instanceof Thing thing && follows(thing);
		}
		int now = Math.max(0, clock);
		entity.setOldPosAndRot();
		entity.tickCount++;
		actor.moves(now);
		entity.tick();
		actor.body.setPos(actor.place(now));
		actor.turns(now, false);
		return true;
	}

	private static boolean follows(Thing thing) {
		Thing.Pose pose = thing.pose.apply((float) clock);
		thing.setOldPosAndRot();
		if (pose != null) {
			thing.setPos(pose.at());
		}
		return true;
	}

	/** What somebody of the scene has on, as it is to be drawn. */
	public static void dresses(LivingEntity entity, LivingEntityRenderState state) {
		Actor actor = script == null ? null : ACTORS.get(entity);
		float t = actor == null ? 0 : Math.max(0, time());
		state.setData(SKIN, actor == null ? null : actor.skin);
		state.setData(ARMS, actor == null || actor.arms == null ? 0.0f : actor.arms.apply(t));
		state.setData(UPRIGHT, actor != null && actor.upright);
		state.setData(HEADLESS, actor != null && actor.headless.apply(t));
		Actor.Tilt tilt = actor == null || actor.tilt == null ? null : actor.tilt.apply(t);
		if (actor != null && entity instanceof AbstractFish) {
			state.isInWater = true; // or it would lie on its side
		}
		state.setData(TILT, tilt == null ? null : new Vector3f(tilt.forward(), tilt.side(), tilt.high()));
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
		return Mth.sin(t * 2.9f + axis * 1.7f) + 0.5f * Mth.sin(t * 5.3f + axis * 4.1f);
	}

	/** Whether an entity is not to be seen now. */
	public static boolean hides(Entity entity) {
		if (script == null) {
			return false;
		}
		Actor actor = ACTORS.get(entity);
		return entity == Minecraft.getInstance().player || actor != null && actor.away(clock);
	}

	static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		if (script == null) {
			return;
		}
		float t = clock - 1 + delta.getGameTimeDeltaPartialTick(false);
		float white = Shot.smooth(Script.BOOM - 0.5f, Script.BOOM + 1.5f, t);
		if (white > 0) {
			graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), (int) (white * 255) << 24 | 0xffffff);
		}
		if (t < 0 || t >= Script.END) {
			graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), 0xff000000);
		}
	}
}
