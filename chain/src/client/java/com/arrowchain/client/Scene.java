package com.arrowchain.client;

import com.arrowchain.Arena;
import com.arrowchain.ArrowChain;
import com.arrowchain.Payloads;
import com.arrowchain.Terrain;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Plays the script in the player's own game: who comes and goes, what flies, what is heard, and what the camera sees. */
public final class Scene {
	private static final int BLACK = 12;

	private static Script script;
	private static Arena.Stage stage;
	private static ClientLevel level;
	private static int clock;
	/** The one in which it has been played; there one key plays it again. */
	private static ClientLevel known;
	private static final Map<Actor, Vec3> STEPS = new HashMap<>();
	/** What the player saw when the camera left them, and where they stood. */
	private static Shot own;
	private static Vec3 stood;
	private static CameraType cameraBefore;
	private static float shake;
	private static float shakeBefore;

	private Scene() {}

	static void begin(Payloads.Start start) {
		stop();
		Minecraft client = Minecraft.getInstance();
		stage = new Arena.Stage(start.middle(), start.facing());
		level = known = client.level;
		STEPS.clear();
		clock = -start.in();
		own = null;
		shake = shakeBefore = 0.0f;
		stood = new Vec3(0, 0, 0);
		script = new Script(Scene::player);
		cameraBefore = client.options.getCameraType();
		client.options.setCameraType(CameraType.FIRST_PERSON);
		int id = -7000;
		for (Actor actor : script.all) {
			actor.body = Props.body(actor, level);
			actor.body.setId(id--);
			Props.snap(actor);
			level.addEntity(actor.body);
		}
		Reaction.ready(script);
		Mood.begin();
	}

	static void stop() {
		if (script == null) {
			return;
		}
		for (Actor actor : script.all) {
			actor.body.discard();
		}
		for (Flight flight : script.flights) {
			if (flight.body != null) {
				flight.body.discard();
			}
		}
		Minecraft.getInstance().options.setCameraType(cameraBefore);
		script = null;
		level = null;
	}

	public static boolean plays() {
		return script != null;
	}

	/** Once more from the beginning. */
	static void again(Minecraft client) {
		if (client.level != null && client.level == known && client.player != null) {
			client.player.connection.sendCommand("chain start");
		}
	}

	/** Whether the camera is on its own. */
	public static boolean directs() {
		return script != null && clock >= Script.PASSES;
	}

	/** For the tests: how far it is, and how long it is. */
	public static int clock() {
		return clock;
	}

	public static int length() {
		return Script.END + BLACK;
	}

	/** The stage it was played on last, if the player is still in that world. */
	static Arena.Stage known() {
		return known != null && Minecraft.getInstance().level == known ? stage : null;
	}

	/** For the tests: which of the four stray arrows would have to go through rock. */
	public static String blocked() {
		String through = "";
		for (Flight flight : new Flight[] {script.first, script.second, script.third, script.last}) {
			through += flight.free() ? "" : " the one at " + flight.from;
		}
		return through;
	}

	static Arena.Stage stage() {
		return stage;
	}

	/** Where the player is on the stage; once the camera has left them, where they were then. */
	private static Vec3 player() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (own == null && player != null) {
			Vec3 off = player.position().subtract(stage.point(0, 0, 0));
			var ahead = stage.facing().getUnitVec3i();
			var right = stage.facing().getClockWise().getUnitVec3i();
			stood = new Vec3(Mth.clamp(off.x * right.getX() + off.z * right.getZ(), -4.5, 4.5), Mth.clamp(off.y, -2.0, 2.5),
					Mth.clamp(off.x * ahead.getX() + off.z * ahead.getZ(), -4.0, 6.5));
		}
		return stood;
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
		shake = shake < 0.04f ? 0.0f : shake * 0.85f;
		if (clock >= Script.END + BLACK) {
			stop();
			return;
		}
		if (clock > 0 && clock < Script.PASSES) {
			script.a.gives(clock, player());
		}
		if (clock == 38) { // the first arrow only frightens them
			Vec3 at = player();
			script.flights.getFirst().aim(new Vec3(at.x + (at.x > 0 ? -0.7 : 0.7), at.y + 0.05, at.z + 2.0));
		}
		if (clock == Script.FIRST.shot()) {
			// close past the head, on the side to which they are not going
			Vec3 at = player();
			Vec3 goes = client.player.getDeltaMovement();
			var right = stage.facing().getClockWise().getUnitVec3i();
			double side = goes.x * right.getX() + goes.z * right.getZ() > 0.02 ? -0.55 : 0.55;
			script.first.past = new Vec3(at.x + side, at.y + 1.45, at.z);
		}
		if (clock == Script.PASSES) {
			LocalPlayer player = client.player;
			player();
			own = new Shot(player.getEyePosition(), player.getYRot(), player.getXRot(), client.options.fov().get());
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		}
		for (Flight flight : script.flights) {
			flies(flight);
		}
		for (Script.Blow blow : script.blows) {
			if (clock == blow.t() - 2) {
				blow.by().body.swing(InteractionHand.MAIN_HAND);
			}
			if (clock == blow.t()) {
				if (blow.at().blocks(clock)) {
					sound(SoundEvents.SHIELD_BLOCK.value(), blow.at().chest(clock), 1.0f, 0.9f);
				} else {
					sound(SoundEvents.PLAYER_ATTACK_STRONG, blow.at().chest(clock), 0.8f, 0.9f);
					hurt(blow.at());
				}
			}
		}
		if (clock == Script.LAST.hits()) {
			sound(SoundEvents.ITEM_BREAK.value(), script.wither.face(clock), 1.0f, 1.5f);
		}
		if (clock == Script.RISES) {
			sound(SoundEvents.WITHER_SPAWN, script.wither.face(clock), 1.6f, 1.0f);
			shake = 1.6f;
		}
		if (clock > Script.FLEE + 6 && clock < Script.END && clock % 8 == 0) {
			// it is not far behind them, nor does it aim well
			Vec3 at = script.wither.place(clock);
			bursts(new Vec3((clock * 5 % 9 - 4) * 0.8, 0, at.z - 3.5));
		}
		boolean leaves = clock == Script.THIRD.hits() - 12 || clock == Script.LAST.hits() - 23;
		if (leaves || clock == Script.OUT + 5 || clock == Script.BACK) {
			sound(SoundEvents.PORTAL_TRAVEL, new Vec3(0, leaves ? Terrain.ABOVE + 1.5 : 1.5, Terrain.GATE), 0.25f, 1.5f);
		}
		if (clock == Script.OUT + 5) {
			sound(SoundEvents.WITHER_SKELETON_AMBIENT, new Vec3(0, 1.5, Terrain.GATE), 1.4f, 0.9f);
		}
		if (clock == Script.RUSH) {
			sound(SoundEvents.WITHER_AMBIENT, script.wither.place(clock), 1.6f, 0.7f);
		}
		if (clock == Script.BACK) {
			// out it comes
			particles(ParticleTypes.EXPLOSION, new Vec3(0, 1.5, Terrain.GATE), 6, 1.6);
			sound(SoundEvents.GENERIC_EXPLODE.value(), new Vec3(0, 1.5, Terrain.GATE), 1.6f, 0.7f);
			sound(SoundEvents.WITHER_SPAWN, new Vec3(0, 3, 16), 1.2f, 1.1f);
			shake = 2.6f;
		}
		if (clock == Script.BACK + 24) {
			sound(SoundEvents.WITHER_AMBIENT, script.wither.place(clock), 1.6f, 0.8f);
		}
		// the arrow that the camera goes with
		for (Flight flight : new Flight[] {script.first, script.second, script.third, script.last}) {
			if (clock == Math.max(flight.from, Script.PASSES) + 1) {
				own("chase", 0.8f, 1.0f);
			}
			if (clock == flight.to) {
				shake = Math.max(shake, 0.8f);
			}
		}
		if (clock == Script.STARE - 4) {
			own("dread", 1.0f, 1.0f);
		}
		for (int i = 0; i < Script.RUNNERS; i++) {
			if (clock == Script.pops(i)) {
				own("pop", 0.7f, 0.8f + 0.07f * i);
			}
		}
		if (clock == Script.END) {
			own("slam", 1.0f, 1.0f);
		}
		for (Actor actor : script.all) {
			step(actor);
		}
		Reaction.tick(script, clock);
		Mood.tick(client);
	}

	/** One of its skulls comes down. */
	private static void bursts(Vec3 where) {
		Vec3 at = new Vec3(where.x, Terrain.floor(where.x, where.z, where.y) + 0.8, where.z);
		particles(ParticleTypes.EXPLOSION, at, 3, 0.8);
		sound(SoundEvents.GENERIC_EXPLODE.value(), at, 1.0f, 0.9f);
		sound(SoundEvents.WITHER_SHOOT, script.wither.face(clock), 1.0f, 1.0f);
		shake = 1.8f;
	}

	/** One of the scene's own sounds, the same wherever the camera is. */
	private static void own(String name, float volume, float pitch) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(ArrowChain.ID, name)), pitch, volume));
	}

	/** Bones on stone, every so many blocks. */
	private static void step(Actor who) {
		if (who.kind == Actor.Kind.WITHER) {
			return;
		}
		Vec3 now = who.place(clock);
		Vec3 last = STEPS.putIfAbsent(who, now);
		if (last == null || last.distanceTo(now) < 1.5) {
			return;
		}
		STEPS.put(who, now);
		if (!script.hidden(who, clock) && last.distanceTo(now) < 3) {
			sound(who.kind == Actor.Kind.WITHER_SKELETON ? SoundEvents.WITHER_SKELETON_STEP : who.kind == Actor.Kind.SKELETON ? SoundEvents.SKELETON_STEP : SoundEvents.STONE_STEP, now, 0.35f, 1.0f);
		}
	}

	/** How round somebody's eyes are, and how far up their arms. */
	public static float eyes(Entity entity, float partialTick) {
		return script != null && entity instanceof Props.Prop prop ? prop.actor().eyes(clock - 1 + partialTick) : 0.0f;
	}

	public static float panic(Entity entity, float partialTick) {
		return script != null && entity instanceof Props.Prop prop ? prop.actor().panic(clock - 1 + partialTick) : 0.0f;
	}

	private static void flies(Flight flight) {
		if (clock == flight.from) {
			flight.body = new Props.Shaft(level, flight);
			flight.body.setId(-7100 - script.flights.indexOf(flight));
			level.addEntity(flight.body);
			sound(SoundEvents.SKELETON_SHOOT, flight.by.chest(clock), 1.0f, 1.0f + (flight.from % 5 - 2) * 0.05f);
		}
		if (clock == flight.to) {
			Vec3 at = flight.real(flight.line(clock));
			sound(SoundEvents.ARROW_HIT, at, 1.0f, 1.1f);
			if (flight.hits != null && flight.hits != script.wither) {
				hurt(flight.hits);
			}
		}
		boolean stays = flight == script.first || flight == script.second || flight == script.third || flight == script.last || flight.hits == null;
		if (flight.body != null && !stays && clock == flight.to + 14 || flight == script.last && flight.body != null && clock == Script.HUSH) {
			flight.body.discard();
		}
	}

	/** By the player's own sword, before the camera leaves them. */
	static void struck(Actor who) {
		if (directs()) {
			return;
		}
		hurt(who);
		boolean falls = !Minecraft.getInstance().player.onGround() && Minecraft.getInstance().player.getDeltaMovement().y < 0;
		sound(falls ? SoundEvents.PLAYER_ATTACK_CRIT : SoundEvents.PLAYER_ATTACK_STRONG, who.chest(clock), 1.0f, 1.0f);
		particles(falls ? ParticleTypes.CRIT : ParticleTypes.DAMAGE_INDICATOR, who.chest(clock).add(0, -0.3, 0), falls ? 12 : 3, 0.4);
		who.shoved(clock, player(), 1.0);
	}

	static void hurt(Actor who) {
		who.body.hurtTime = who.body.hurtDuration = 10;
		sound(who.kind == Actor.Kind.PLAYER ? SoundEvents.PLAYER_HURT : who.kind == Actor.Kind.SKELETON ? SoundEvents.SKELETON_HURT : SoundEvents.WITHER_SKELETON_HURT, who.chest(clock), 1.0f, 0.95f + (clock % 5) * 0.04f);
	}

	private static void sound(SoundEvent sound, Vec3 at, float volume, float pitch) {
		Vec3 world = Flight.world(stage, at);
		level.playLocalSound(world.x, world.y, world.z, sound, SoundSource.HOSTILE, volume, pitch, false);
	}

	private static void particles(ParticleOptions what, Vec3 at, int many, double wide) {
		Vec3 world = Flight.world(stage, at);
		for (int i = 0; i < many; i++) {
			level.addParticle(what, world.x + (level.getRandom().nextDouble() - 0.5) * 2 * wide, world.y + level.getRandom().nextDouble() * wide,
					world.z + (level.getRandom().nextDouble() - 0.5) * 2 * wide, 0, 0, 0);
		}
	}

	public static Shot shot(float partialTick) {
		if (!directs() || own == null) {
			return null;
		}
		float t = Math.max(Script.PASSES, clock - 1 + partialTick);
		Shot shot = script.shot(stage, Math.min(t, Script.END), own);
		float shakes = Mth.lerp(partialTick, shakeBefore, shake);
		return shakes == 0.0f ? shot : new Shot(shot.eye(), shot.yaw() + shakes * wobble(t, 0), shot.pitch() + shakes * wobble(t, 1), shot.fov());
	}

	private static float wobble(float t, int axis) {
		return Mth.sin(t * 2.9f + axis * 1.7f) + 0.5f * Mth.sin(t * 5.3f + axis * 4.1f);
	}

	/** Whether an entity is not to be seen now. */
	public static boolean hides(Entity entity) {
		if (script == null) {
			return false;
		}
		if (entity == Minecraft.getInstance().player) {
			return directs();
		}
		if (entity instanceof Props.Prop prop) {
			return script.hidden(prop.actor(), clock);
		}
		return entity instanceof Props.Shaft shaft && shaft.flight().hits != null && clock > shaft.flight().to && script.hidden(shaft.flight().hits, clock);
	}

	static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		if (script == null) {
			return;
		}
		float t = clock - 1 + delta.getGameTimeDeltaPartialTick(false);
		Reaction.draw(graphics, script, t);
		float black = Mth.clamp((t - Script.END) / 3.0f, 0, 1);
		if (black > 0) {
			graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), (int) (black * 255) << 24);
		}
	}
}
