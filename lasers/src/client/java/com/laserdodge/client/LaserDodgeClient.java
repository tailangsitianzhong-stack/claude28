package com.laserdodge.client;

import com.laserdodge.LaserDodge;
import com.laserdodge.LaserGame;
import com.laserdodge.Mode;
import com.laserdodge.Payloads;
import com.laserdodge.Skit;
import com.laserdodge.Square;
import com.laserdodge.Wave;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The player's side: the waves move here, and here it is decided whether they hit, from the very places at which they are drawn. */
public final class LaserDodgeClient implements ClientModInitializer {
	/** A wave and how many ticks old it is. */
	public static final class Coming {
		public final Wave wave;
		public int age;
		private boolean spent;
		private boolean passed;

		private Coming(Wave wave) {
			this.wave = wave;
		}
	}

	public static final KeyMapping AGAIN = new KeyMapping("key.laserdodge.again", InputConstants.KEY_R, KeyMapping.Category.register(LaserDodge.id("main")));

	static final List<Coming> WAVES = new ArrayList<>();
	static Square square;
	static Mode mode = Mode.GAME;
	/** Ticks since it began. */
	static int clock;
	static int countdown;
	static int dodged;
	/** Ticks it has lasted, without the countdown. */
	static int lasted;
	static Payloads.End how = Payloads.End.STOPPED;
	/** The game that is over: what is still on its way flies on and hits nobody. */
	private static boolean over = true;
	/** Ticks since it was over. */
	private static int since = 9999;
	/** Ticks for which one still sees from behind what has happened. */
	private static final int LOOKS_ON = 45;
	private static final int LOOKS_ON_AT_STEVE = 85;
	/** Ticks for which the key for once more is listened to. */
	private static final int WAITS = 300;
	private static CameraType cameraBefore;
	private static AABB before;

	/** How often something has hit, ever; the tests look at it. */
	private static int hits;

	public static int hits() {
		return hits;
	}

	/** How the last game ended, or nothing while one goes on. */
	public static Payloads.End ended() {
		return over ? how : null;
	}

	public static List<Coming> waves() {
		return List.copyOf(WAVES);
	}

	public static Square square() {
		return over ? null : square;
	}

	static boolean playing() {
		return !over;
	}

	static boolean looksOn() {
		return over && since < (mode.sketch() ? LOOKS_ON_AT_STEVE : LOOKS_ON);
	}

	static boolean mayAgain() {
		return over && since < WAITS && square != null;
	}

	static float since(float partialTick) {
		return since + partialTick;
	}

	/** For how long the player has been lying on the floor; 0 if they are not. */
	public static float down(float partialTick) {
		return how == Payloads.End.HIT && looksOn() ? since + partialTick + 0.01f : 0.0f;
	}

	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(Payloads.Begin.TYPE, (payload, context) -> begin(context.client(), payload));
		ClientPlayNetworking.registerGlobalReceiver(Payloads.Over.TYPE, (payload, context) -> end(payload.how()));
		ClientPlayNetworking.registerGlobalReceiver(Payloads.Score.TYPE, (payload, context) -> score(payload.dodged()));
		ClientPlayNetworking.registerGlobalReceiver(Payloads.Launch.TYPE, (payload, context) -> launch(payload.wave()));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
			over = true;
			since = 9999;
			square = null;
			cameraBack(client);
			WAVES.clear();
		}));
		KeyMappingHelper.registerKeyMapping(AGAIN);
		ClientTickEvents.END_CLIENT_TICK.register(LaserDodgeClient::tick);
		LaserView.init();
		LaserHud.init();
		Steve.init();
	}

	private static void begin(Minecraft client, Payloads.Begin game) {
		WAVES.clear();
		square = game.square();
		mode = game.mode();
		countdown = game.countdown();
		clock = dodged = lasted = 0;
		before = null;
		if (cameraBefore == null) {
			cameraBefore = client.options.getCameraType();
		}
		over = false;
		client.options.setCameraType(mode.first() ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
		Director.begin();
		Steve.begin();
		LaserHud.clear();
	}

	private static void end(Payloads.End why) {
		if (over) {
			return;
		}
		over = true;
		since = 0;
		how = why;
		Director.over();
		switch (why) {
			case HIT -> {
				LaserHud.say(Component.translatable("laserdodge.out"), 0xFF3030, 60, 5.0f);
				Sounds.play(Sounds.OUT);
			}
			case LEFT -> {
				LaserHud.say(Component.translatable("laserdodge.out"), 0xFF3030, 45, 5.0f);
				LaserHud.below(Component.translatable("laserdodge.left"), 0xFFFFFF, 45);
				Sounds.play(Sounds.OUT);
			}
			case CLEAR -> {
				if (mode == Mode.PRACTICE) {
					LaserHud.say(Component.translatable("laserdodge.safe"), 0x60FF80, 30, 2.5f);
					Sounds.play(Sounds.DODGE);
				} else {
					LaserHud.say(Component.translatable("laserdodge.clear"), 0xFFE040, 80, 4.0f);
					Sounds.play(Sounds.CLEAR);
				}
			}
			case STOPPED -> {
			}
		}
	}

	private static void score(int now) {
		int was = LaserGame.level(dodged);
		dodged = now;
		if (!mode.counts()) {
			return;
		}
		int level = LaserGame.level(now);
		if (level == was) {
			Sounds.play(Sounds.DODGE, 1.0f + 0.06f * (now % LaserGame.PER_LEVEL), 0.7f);
			return;
		}
		if (mode == Mode.GAME && level >= LaserGame.TOP) {
			LaserHud.say(Component.translatable("laserdodge.last"), 0xFF4040, 45, 3.0f);
			Sounds.play(Sounds.LAST);
			return;
		}
		Component news = Component.translatable("laserdodge.level", level);
		for (Wave.Kind kind : Wave.Kind.values()) {
			if (kind.level == level) {
				LaserHud.below(Component.translatable("laserdodge.new", name(kind)), kind.colour, 32);
			}
		}
		LaserHud.say(news, 0x60E8FF, 26, 3.0f);
		Sounds.play(Sounds.LEVEL);
	}

	private static Component name(Wave.Kind kind) {
		return Component.translatable("laserdodge.kind." + kind.name().toLowerCase(Locale.ROOT));
	}

	private static void launch(Wave wave) {
		WAVES.add(new Coming(wave));
		switch (wave.kind()) {
			case LOW -> Sounds.play(Sounds.LAUNCH, 0.8f, 0.6f);
			case HIGH -> Sounds.play(Sounds.LAUNCH, 1.25f, 0.6f);
			case SIDE -> Sounds.play(Sounds.LAUNCH, 1.0f, 0.6f);
			case NET -> Sounds.play(Sounds.NET, 1.0f, 0.7f);
			case SPIN -> Sounds.play(Sounds.LAUNCH, 0.65f, 0.7f);
			case BIG -> Sounds.play(Sounds.CHARGE, 28.0f / wave.warn(), 0.8f);
			case LAST -> {
				if (mode.sketch()) {
					LaserHud.say(Component.translatable("laserdodge.last"), 0xFF4040, 26, 3.0f);
					Sounds.play(Sounds.LAST, 1.0f, 0.8f);
				} else {
					Sounds.play(Sounds.NET, 0.8f, 1.0f);
				}
			}
		}
	}

	private static void cameraBack(Minecraft client) {
		if (cameraBefore != null) {
			client.options.setCameraType(cameraBefore);
			cameraBefore = null;
		}
	}

	private static void tick(Minecraft client) {
		LocalPlayer player = client.player;
		boolean again = false;
		while (AGAIN.consumeClick()) {
			again = true;
		}
		if (player == null || square == null || client.isPaused()) {
			return;
		}
		if (over) {
			boolean looked = looksOn();
			since++;
			if (looked && !looksOn()) {
				cameraBack(client);
			}
			if (again && mayAgain() && since > 8) {
				since = WAITS; // once is enough
				ClientPlayNetworking.send(new Payloads.Again());
			}
			if (how == Payloads.End.CLEAR && mode != Mode.PRACTICE && since < 50 && since % 5 == 0) {
				cheers(client);
			}
		} else {
			counts();
		}
		// from where the last picture of the last tick showed the player to where that of this one will
		AABB now = square.inside(player.getBoundingBox());
		AABB was = before == null || before.getCenter().distanceTo(now.getCenter()) > 3.0 ? now : before;
		before = now;
		for (Coming coming : WAVES) {
			Wave wave = coming.wave;
			if (!over && !coming.spent && wave.hits(was, now, coming.age)) {
				coming.spent = true;
				hits++;
				struck(player, wave);
			}
			coming.age++;
			hums(coming, now.getCenter().z);
		}
		WAVES.removeIf(coming -> coming.age > coming.wave.lasts());
		Steve.tick();
		Director.tick(player);
		LaserHud.tick();
		clock++;
	}

	private static void counts() {
		if (clock >= countdown) {
			lasted++;
		}
		if (mode == Mode.PRACTICE || clock > countdown) {
			return;
		}
		if (clock == countdown) {
			LaserHud.say(Component.translatable("laserdodge.go"), 0x60FF80, 14, 4.0f);
			Sounds.play(Sounds.GO);
		} else if (countdown >= 60 && clock % 20 == 0) {
			LaserHud.say(Component.literal(String.valueOf((countdown - clock) / 20)), 0xFFE040, 18, 5.0f);
			Sounds.play(Sounds.COUNT);
		} else if (countdown < 60 && clock == 0) {
			LaserHud.say(Component.translatable("laserdodge.ready"), 0xFFE040, countdown, 3.0f);
			Sounds.play(Sounds.COUNT);
		}
	}

	private static void struck(LocalPlayer player, Wave wave) {
		ClientPlayNetworking.send(new Payloads.Hit(wave.id()));
		Sounds.play(Sounds.HIT);
		Director.shake(4.0f);
		LaserHud.flash(wave.kind().colour);
		// thrown back, but not out of the stage
		player.setDeltaMovement(square.facing().getUnitVec3().scale(mode.sketch() ? -0.14 : -0.3).add(0.0, 0.36, 0.0));
		Vec3 at = player.position().add(0.0, 1.0, 0.0);
		for (int i = 0; i < 26; i++) {
			player.level().addParticle(i % 2 == 0 ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.SMOKE, at.x, at.y, at.z, player.getRandom().nextGaussian() * 0.25, player.getRandom().nextGaussian() * 0.25,
					player.getRandom().nextGaussian() * 0.25);
		}
	}

	/** What one hears of it on its way. */
	private static void hums(Coming coming, double z) {
		Wave wave = coming.wave;
		if (coming.passed) {
			return;
		}
		boolean now = switch (wave.kind()) {
			case SPIN, BIG -> coming.age >= wave.warn();
			default -> (wave.ahead(coming.age) - z) / wave.speed() < 3.0;
		};
		if (!now) {
			return;
		}
		coming.passed = true;
		switch (wave.kind()) {
			case SPIN -> Sounds.play(Sounds.SPIN, wave.speed() / 4.0f, 0.7f);
			case BIG -> {
				Sounds.play(Sounds.FIRE);
				Director.shake(1.2f);
			}
			default -> Sounds.play(Sounds.PASS, 0.9f + 0.25f * wave.speed(), 0.8f);
		}
	}

	private static void cheers(Minecraft client) {
		var random = client.player.getRandom();
		Vec3 at = square.at(random.nextDouble() * 7.0 - 3.5, 1.5 + random.nextDouble() * 2.5, 1.0 + random.nextDouble() * 3.0);
		for (int i = 0; i < 40; i++) {
			Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale(0.25);
			client.level.addParticle(i % 3 == 0 ? ParticleTypes.TOTEM_OF_UNDYING : ParticleTypes.FIREWORK, at.x, at.y, at.z, way.x, way.y, way.z);
		}
	}

	/** What Steve does has its number from the wave it is about. */
	static Skit.Act act(Wave wave) {
		return Skit.Act.values()[wave.id()];
	}
}
