package com.fastest.client;

import com.fastest.Fastest;
import com.fastest.Runner;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Plays the script in the player's own game: who comes and goes, and what the camera sees. */
public final class Scene {
	private static Script script;
	private static Sounds sounds;
	private static ClientLevel level;
	private static Runner steve;
	private static final List<Entity> CAST = new ArrayList<>();
	/** For the film: the part of the tick at which everything is, whatever the game itself thinks; or less than nothing. */
	public static float fixed = -1;
	/** For the tests: stands still, until all of the land is there. */
	public static boolean held;
	private static int clock;
	private static int waits;
	private static int stands;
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
		stands = 0;
		Skins.make();
		script = new Script(level);
		sounds = new Sounds(script, level);
		cameraBefore = client.options.getCameraType();
		client.options.setCameraType(CameraType.FIRST_PERSON);
		steve = new Runner(Fastest.RUNNER, level);
		CAST.add(steve);
		CAST.addAll(script.field.everybody());
		int id = -7000;
		for (Entity one : CAST) {
			one.setId(id--);
			one.setPos(client.player.position()); // somewhere that is loaded
			one.setOldPosAndRot();
			level.addEntity(one);
		}
	}

	static void stop() {
		if (script == null) {
			return;
		}
		CAST.forEach(Entity::discard);
		CAST.clear();
		Minecraft.getInstance().options.setCameraType(cameraBefore);
		script = null;
		sounds = null;
		level = null;
		if (Minecraft.getInstance().player != null) {
			Minecraft.getInstance().player.setNoGravity(false);
		}
	}

	public static boolean plays() {
		return script != null;
	}

	public static Sounds sounds() {
		return sounds;
	}

	/** For the film: where one hears from at that moment. */
	public static Shot ear(float t) {
		return script.shot(t);
	}

	static Script script() {
		return script;
	}

	/** For the tests: how far it is, how long it is, and what is wrong now. */
	public static int clock() {
		return clock;
	}

	public static int length() {
		return Script.END;
	}

	public static String wrong() {
		return script.wrong(time(1));
	}

	/** For the tests: whether all is there that has been asked for last. */
	public static boolean loaded() {
		int x = (int) Script.STANDS[stands][1] >> 4;
		for (int i = -11; i <= 11; i++) {
			for (int k = -9; k <= 4; k++) {
				if (i * i + k * k <= 121 && !level.getChunkSource().hasChunk(x + i, k)) {
					return false;
				}
			}
		}
		return true;
	}

	public static int stands() {
		return stands;
	}

	/** For the tests: whether the land around the camera and what it looks at is there. */
	public static boolean near(float partialTick) {
		Shot shot = script.shot(time(partialTick));
		var drawn = Minecraft.getInstance().levelRenderer;
		if (!drawn.isSectionCompiledAndVisible(BlockPos.containing(shot.eye()))) {
			return false;
		}
		Vec3 ahead = Vec3.directionFromRotation(0, shot.yaw());
		for (int far = 0; far <= 96; far += 16) {
			Vec3 at = shot.eye().add(ahead.scale(far));
			if (!level.getChunkSource().hasChunk(Mth.floor(at.x) >> 4, Mth.floor(at.z) >> 4)) {
				return false;
			}
		}
		return true;
	}

	/** The moment that is drawn: always from what is being drawn, or they are at another one than the camera. */
	public static float time(float partialTick) {
		return Mth.clamp(clock - 1 + (fixed < 0 ? partialTick : fixed), 0, Script.END);
	}

	private static Pose held(Entity who, float t) {
		if (who == steve) {
			return script.steve(t);
		}
		for (Field.Who one : new Field.Who[] {Field.Who.WALKER, Field.Who.JUMPER, Field.Who.FLYER}) {
			if (script.field.entities[one.ordinal()] == who) {
				return script.field.person(one, t);
			}
		}
		return null;
	}

	/** How somebody is now; null while they are not there. */
	static Pose pose(Entity who, float partialTick) {
		return script == null ? null : held(who, time(partialTick));
	}

	static boolean isSteve(Entity who) {
		return who == steve;
	}

	static Identifier skin(Entity who, Pose pose) {
		return script != null && who == script.field.entities[Field.Who.JUMPER.ordinal()] ? Skins.ALEX
				: script != null && who == script.field.entities[Field.Who.FLYER.ordinal()] ? Skins.MAKENA : pose.rests ? Skins.REST : Skins.RUNS;
	}

	/** Has the player brought to where the land is that is seen at that moment, never before the cut. */
	public static void stand(float partialTick) {
		while (script != null && stands + 1 < Script.STANDS.length && time(partialTick) >= Script.STANDS[stands + 1][0]) {
			stands++;
			ClientPlayNetworking.send(new Fastest.Stand((int) Script.STANDS[stands][1]));
		}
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
		if (held) {
			return;
		}
		if (clock < 0 && (client.screen != null || waits < 400 && !client.levelRenderer.isSectionCompiledAndVisible(BlockPos.containing(script.shot(0).eye())))) {
			waits++;
			return; // the game is still loading the place
		}
		clock++;
		if (clock >= Script.END) {
			stop();
			client.player.connection.sendCommand("race stop");
			return;
		}
		stand(0);
		float now = Mth.clamp(clock, 0, Script.END);
		for (Entity one : CAST) {
			place(one, at(one, now));
		}
		dust(now);
		if (clock > 0) {
			sounds.play(clock - 1, clock);
		}
		// or whoever watches falls into the sea and hears it
		client.player.setDeltaMovement(Vec3.ZERO);
		client.player.setNoGravity(true);
	}

	private static Vec3 at(Entity one, float t) {
		Pose pose = held(one, t);
		if (pose != null || one instanceof Runner) {
			return pose == null ? null : pose.at;
		}
		Field.Who who = one == script.field.pig ? Field.Who.CART : one == script.field.villager ? Field.Who.BOAT : null;
		for (Field.Who each : Field.ALL) {
			who = script.field.entities[each.ordinal()] == one ? each : who;
		}
		Field.Being being = script.field.being(who, t);
		return being == null ? null : being.at();
	}

	/** What the feet and the rockets leave in the air. */
	private static void dust(float now) {
		if (now < Field.HUSH - 4) {
			ParticleOptions earth = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT_PATH.defaultBlockState());
			for (Field.Who who : new Field.Who[] {Field.Who.JUMPER, Field.Who.CAT, Field.Who.HORSE}) {
				Field.Being being = script.field.being(who, now);
				if (being.at().y < Field.GROUND + 0.1) {
					particle(earth, being.at().add(-0.3, 0.05, 0), who == Field.Who.HORSE ? 3 : 1, 0.25, new Vec3(-0.05, 0.1, 0));
				}
			}
			Field.Being flyer = script.field.being(Field.Who.FLYER, now);
			particle(ParticleTypes.FIREWORK, flyer.at().add(-1.1, 0.1, 0), 3, 0.12, new Vec3(0.5, 0, 0));
			Field.Being boat = script.field.being(Field.Who.BOAT, now);
			particle(ParticleTypes.SNOWFLAKE, boat.at().add(-0.8, 0.1, 0), 5, 0.4, new Vec3(0.3, 0.06, 0));
		} else if (now >= Field.BANG && now < Field.BANG + 2) {
			particle(ParticleTypes.EXPLOSION, new Vec3(208, Field.GROUND + 1, 0), 3, 4, Vec3.ZERO);
			particle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT_PATH.defaultBlockState()), new Vec3(208, Field.GROUND + 0.2, 0), 90, 5, new Vec3(0.3, 0.6, 0));
		} else if (now >= Field.AGAIN && now < Script.OFF) {
			Field.Being boat = script.field.being(Field.Who.BOAT, now);
			particle(ParticleTypes.SNOWFLAKE, boat.at().add(0, 0.1, 0), 9, 0.8, new Vec3(0, 0.12, 0));
		}
	}

	private static void particle(ParticleOptions what, Vec3 at, int many, double wide, Vec3 moves) {
		var random = level.getRandom();
		for (int i = 0; i < many; i++) {
			level.addParticle(what, true, true, at.x + (random.nextDouble() - 0.5) * 2 * wide, at.y + random.nextDouble() * wide * 0.4, at.z + (random.nextDouble() - 0.5) * 2 * Math.min(wide, 2.5),
					moves.x + (random.nextDouble() - 0.5) * 0.15, moves.y * (0.6 + 0.8 * random.nextDouble()), moves.z + (random.nextDouble() - 0.5) * 0.15);
		}
	}

	/** Moves somebody of the scene instead of the game; false for all others. */
	public static boolean ticks(Entity entity) {
		return script != null && CAST.contains(entity);
	}

	/** Not out of what is loaded, or the game would forget about them; they are drawn where the script says anyway. */
	private static void place(Entity entity, Vec3 at) {
		if (at == null) {
			return;
		}
		Vec3 middle = Minecraft.getInstance().player.position();
		Vec3 off = at.subtract(middle).multiply(1, 0, 1);
		boolean near = off.length() < 88 && Minecraft.getInstance().levelRenderer.isSectionCompiledAndVisible(BlockPos.containing(at));
		// far over the world the game does not ask whether the land around them has been drawn
		entity.setPos(near ? at : new Vec3(Mth.lerp(Math.min(1, 88 / Math.max(1, off.length())), middle.x, at.x), 400, Mth.lerp(Math.min(1, 88 / Math.max(1, off.length())), middle.z, at.z)));
		entity.setOldPosAndRot();
	}

	/** Null for whoever is not of the scene. */
	public static Boolean seen(Entity entity) {
		if (script == null) {
			return null;
		}
		if (entity == Minecraft.getInstance().player) {
			return false;
		}
		return CAST.contains(entity) ? clock >= 0 && at(entity, time(1)) != null && at(entity, time(0)) != null : null;
	}

	public static void dress(Entity entity, EntityRenderState state, float partialTick) {
		if (script != null && CAST.contains(entity)) {
			script.field.dress(entity, state, time(partialTick));
			Vec3 at = at(entity, time(partialTick));
			if (at != null) {
				state.lightCoords = LevelRenderer.getLightCoords(level, BlockPos.containing(at.add(0, 1.2, 0)));
			}
		}
	}

	public static Shot shot(float partialTick) {
		if (script == null) {
			return null;
		}
		float t = time(partialTick);
		Shot shot = script.shot(t);
		float shakes = Script.shakes(t);
		return shakes < 0.02f ? shot : new Shot(shot.eye(), shot.yaw() + shakes * wobble(t, 0), shot.pitch() + shakes * wobble(t, 1), shot.fov());
	}

	private static float wobble(float t, int axis) {
		return 0.7f * Mth.sin(t * 1.25f + axis * 1.7f) + 0.25f * Mth.sin(t * 2.1f + axis * 4.1f);
	}

	static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		if (script == null) {
			return;
		}
		if (clock < 1) {
			graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), 0xff000000);
			return;
		}
		float t = time(delta.getGameTimeDeltaPartialTick(false));
		int white = (int) (255 * Script.white(t));
		if (white > 0) {
			graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), white << 24 | 0xffffff);
		}
		Labels.draw(graphics, t);
	}
}
