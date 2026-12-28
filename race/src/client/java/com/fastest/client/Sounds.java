package com.fastest.client;

import java.util.function.DoubleUnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.animal.feline.CatSoundVariants;
import net.minecraft.world.entity.animal.pig.PigSoundVariants;
import net.minecraft.world.phys.Vec3;

/** What is heard, all of it the game's own; under the music, and on its beats. */
public final class Sounds {
	/** For the film: the very moment of the sound that is played now. */
	public static float due;

	private final Script script;
	private final Field field;
	private final ClientLevel level;

	private interface Heard {
		void at(float t);
	}

	/** What does not stop: how loud and how high it is now, and where; null is all around. */
	public record Hum(Vec3 at, float volume, float pitch) {}

	/** The sounds that do not stop. */
	public enum Long {
		CART(SoundEvents.MINECART_RIDING), WINGS(SoundEvents.ELYTRA_FLYING), WIND(SoundEvents.ELYTRA_FLYING);

		public final SoundEvent sound;

		Long(SoundEvent sound) {
			this.sound = sound;
		}
	}

	Sounds(Script script, ClientLevel level) {
		this.script = script;
		this.field = script.field;
		this.level = level;
		for (Long one : Long.values()) {
			Minecraft.getInstance().getSoundManager().play(new Loop(one, this));
		}
	}

	private static final class Loop extends AbstractTickableSoundInstance {
		private final Long what;
		private final Sounds sounds;

		Loop(Long what, Sounds sounds) {
			super(what.sound, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
			this.what = what;
			this.sounds = sounds;
			looping = true;
			delay = 0;
			volume = 0;
			relative = what == Long.WIND;
			attenuation = relative ? Attenuation.NONE : Attenuation.LINEAR;
		}

		@Override
		public boolean canStartSilent() {
			return true;
		}

		@Override
		public void tick() {
			if (Scene.script() != sounds.script) {
				stop();
				return;
			}
			Hum hum = sounds.hum(what, Scene.time(0));
			volume = hum.volume;
			pitch = hum.pitch;
			if (hum.at != null) {
				x = hum.at.x;
				y = hum.at.y;
				z = hum.at.z;
			}
		}
	}

	private void near(float t, SoundEvent sound, double volume, double pitch) {
		due = t;
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, (float) pitch, (float) volume));
	}

	private void there(float t, SoundEvent sound, Vec3 at, double volume, double pitch) {
		due = t;
		level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.NEUTRAL, (float) volume, (float) pitch, false);
	}

	/** Every time that goes past a whole number. */
	private static void each(DoubleUnaryOperator grows, float from, float to, Heard then) {
		for (double next = Math.floor(grows.applyAsDouble(from)) + 1; next <= grows.applyAsDouble(to); next++) {
			float low = from;
			float high = to;
			for (int i = 0; i < 12; i++) {
				float middle = (low + high) / 2;
				if (grows.applyAsDouble(middle) < next) {
					low = middle;
				} else {
					high = middle;
				}
			}
			then.at(high);
		}
	}

	private static void once(float when, float from, float to, Heard then) {
		if (when >= from && when < to) {
			then.at(when);
		}
	}

	private Vec3 where(Field.Who who, float t) {
		return field.being(who, t).at();
	}

	/** All that is heard between those two moments. */
	void play(float from, float to) {
		// never over a cut: his legs begin anew with it
		for (float cut : new float[] {Script.COMES, Script.OFF, Script.WATER, Script.CLIFF, Script.LEAP, Script.SEA, Field.LAP}) {
			if (cut > from && cut < to) {
				play(from, cut - 0.001f);
				play(cut, to);
				return;
			}
		}
		if (to <= Script.COMES) {
			race(from, to);
		} else if (to <= Script.OFF) {
			beside(from, to);
		} else if (to <= Field.LAP) {
			around(from, to);
		} else {
			ends(from, to);
		}
	}

	private void race(float from, float to) {
		each(t -> Field.world(t) < Field.passes(1) - 6 || Field.world(t) > Field.passes(1) + 16 ? Field.hops(Field.world(t)) / 15 : Math.floor(Field.hops(Field.world(t)) / 15), from, to,
				t -> there(t, SoundEvents.RABBIT_JUMP, where(Field.Who.RABBIT, t), 1, 1));
		// a leg is down twice in every swing
		each(t -> field.being(Field.Who.WALKER, (float) t).legs() * 0.6662 / Math.PI + 0.5, from, to, t -> there(t, SoundEvents.GRASS_STEP, where(Field.Who.WALKER, t), 0.5, 1));
		each(t -> (Field.world(t) + 5) / 12, from, to, t -> {
			there(t, SoundEvents.GRASS_FALL, where(Field.Who.JUMPER, t), 0.7, 1.1);
			there(t, SoundEvents.GRASS_STEP, where(Field.Who.JUMPER, t), 0.7, 1.2);
		});
		each(t -> field.being(Field.Who.CAT, (float) t).legs() * 0.6662 / Math.PI, from, to, t -> there(t, SoundEvents.GRASS_STEP, where(Field.Who.CAT, t), 0.35, 1.6));
		each(t -> Field.world(t) / 4.4, from, to, t -> there(t, SoundEvents.HORSE_GALLOP, where(Field.Who.HORSE, t), 0.55, 0.95 + 0.1 * Mth.frac(t * 0.37f)));
		each(t -> Field.world(t) / 7, from, to, t -> there(t, SoundEvents.BOAT_PADDLE_LAND, where(Field.Who.BOAT, t), 1, 1.1));
		for (int i = 1; i < Field.ALL.length; i++) {
			int now = i;
			once(Field.passes(i), from, to, t -> near(t, SoundEvents.ENDER_DRAGON_FLAP, now < 6 ? 0.16 + 0.02 * now : 0.42, 1.15 + 0.08 * now));
		}
		once(Field.passes(6) - 9, from, to, t -> there(t, SoundEvents.FIREWORK_ROCKET_LAUNCH, where(Field.Who.FLYER, t), 1, 1));
		once(Field.passes(7) - 3, from, to, t -> near(t, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.35, 1.3));
		// and everything slows down
		once(Field.HUSH - 9, from, to, t -> near(t, SoundEvents.BEACON_DEACTIVATE, 0.75, 0.8));
	}

	private void beside(float from, float to) {
		each(this::steps, from, to, t -> there(t, SoundEvents.GRASS_STEP, script.steve(t).at, 0.8, 1.1 + 0.1 * Mth.frac(t * 0.61f)));
		if (to < Script.WITH - 4) {
			for (Field.Who who : Field.ALL) {
				if (who != Field.Who.BOAT && script.steve(from).at.x <= field.x(who, from) && script.steve(to).at.x > field.x(who, to)) {
					boolean first = who == Field.Who.RABBIT; // right past the camera
					near(to, SoundEvents.ENDER_DRAGON_FLAP, first ? 0.7 : who == Field.Who.HORSE ? 0.45 : 0.3, first ? 1.3 : 1.6);
					if (first) {
						near(to, SoundEvents.TRIDENT_RIPTIDE_2.value(), 0.45, 1.25);
					}
				}
			}
		}
		once(Beat.at(24.3f), from, to, t -> there(t, SoundEvents.VILLAGER_AMBIENT, where(Field.Who.BOAT, t), 0.9, 0.8));
		once(Field.AGAIN - 1, from, to, t -> {
			near(t, SoundEvents.TRIDENT_RIPTIDE_3.value(), 0.6, 1.15);
			near(t, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.45, 1);
		});
		each(t -> t < Field.AGAIN ? 0 : (t - Field.AGAIN) / 3.5, from, to, t -> there(t, SoundEvents.BOAT_PADDLE_LAND, where(Field.Who.BOAT, t), 1, 1.4));
		once(Field.AGAIN + 7, from, to, t -> there(t, SoundEvents.VILLAGER_NO, where(Field.Who.BOAT, Field.AGAIN + 2), 1, 1.25));
	}

	/** Two for every stride: his feet are down half way between. */
	private double steps(double t) {
		return script.steps((float) t) / Pose.STRIDE * 2 - 0.5;
	}

	private void around(float from, float to) {
		boolean flies = from >= Script.LEAP && to < Script.SEA;
		if (!flies && to < Field.LAP - 5) {
			boolean wet = from >= Script.WATER && to < Script.CLIFF || from >= Script.SEA;
			float loud = from >= Script.CLIFF && to < Script.LEAP ? 0.35f : 1;
			each(this::steps, from, to, t -> {
				if (wet) {
					near(t, SoundEvents.GENERIC_SPLASH, 0.13, 1.5 + 0.3 * Mth.frac(t * 0.61f));
				} else {
					near(t, from >= Script.CLIFF ? SoundEvents.STONE_STEP : SoundEvents.GRASS_STEP, 0.8 * loud, 1.1 + 0.15 * Mth.frac(t * 0.61f));
				}
			});
		}
		once(Script.OFF, from, to, t -> near(t, SoundEvents.TRIDENT_RIPTIDE_2.value(), 0.45, 1.2));
		once(Script.PAST, from, to, t -> near(t, SoundEvents.ENDER_DRAGON_FLAP, 0.4, 1.5));
		once(Script.WATER, from, to, t -> near(t, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.5, 1.2));
		once(Script.CLIFF, from, to, t -> near(t, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.5, 0.95));
		once(Script.LEAP, from, to, t -> near(t, SoundEvents.TRIDENT_RIPTIDE_3.value(), 0.5, 1.1));
		once(Script.SEA, from, to, t -> near(t, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.7, 1));
		once(Script.SEA + 7, from, to, t -> near(t, SoundEvents.TRIDENT_RIPTIDE_3.value(), 0.55, 0.9));
	}

	private void ends(float from, float to) {
		once(Field.BANG - 4, from, to, t -> near(t, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.6, 1.5));
		once(Field.BANG, from, to, t -> {
			near(t, SoundEvents.GENERIC_EXPLODE.value(), 0.8, 0.75);
			near(t, SoundEvents.WARDEN_SONIC_BOOM, 0.65, 1.1);
			near(t, SoundEvents.TRIDENT_RIPTIDE_3.value(), 0.5, 1.2);
		});
		hit(Field.Who.RABBIT, 3, from, to, SoundEvents.RABBIT_HURT, 0.45, 1.2);
		hit(Field.Who.CAT, 5, from, to, SoundEvents.CAT_SOUNDS.get(CatSoundVariants.SoundSet.CLASSIC).adultSounds().hurtSound().value(), 0.4, 1.2);
		hit(Field.Who.CART, 8, from, to, SoundEvents.PIG_SOUNDS.get(PigSoundVariants.SoundSet.CLASSIC).adultSounds().hurtSound().value(), 0.5, 1.15);
		hit(Field.Who.HORSE, 11, from, to, SoundEvents.HORSE_ANGRY, 0.4, 1.1);
		hit(Field.Who.BOAT, 15, from, to, SoundEvents.VILLAGER_NO, 0.6, 1.3);
		hit(Field.Who.FLYER, 21, from, to, SoundEvents.ENDER_DRAGON_FLAP, 0.25, 1.5);
		hit(Field.Who.BOAT, 26, from, to, SoundEvents.VILLAGER_HURT, 0.4, 1.35);
		once(Script.SKY - 3, from, to, t -> near(t, SoundEvents.ENDER_DRAGON_FLAP, 0.3, 0.7));
		once(Script.SKY + 16, from, to, t -> near(t, SoundEvents.AMETHYST_BLOCK_CHIME, 0.35, 0.8));
	}

	private void hit(Field.Who who, float after, float from, float to, SoundEvent sound, double volume, double pitch) {
		once(Field.BANG + after, from, to, t -> near(t, sound, volume, pitch));
	}

	/** How loud and how high the air is, from when on; in between it goes from the one to the other. */
	private static final float[][] AIR = {
		{0, 0, 1}, {Script.COMES, 0, 0.7f}, {Script.COMES + 22, 0.10f, 0.8f}, {Script.COMES + 30, 0.35f, 1}, {Script.COMES + 34, 0.95f, 1.35f}, {Script.COMES + 40, 0.35f, 0.9f},
		{Script.BESIDE, 0.65f, 1.15f}, {Script.WITH - 14, 0.8f, 1.3f}, {Script.WITH - 2, 0.35f, 0.9f}, {Script.WITH + 6, 0.16f, 0.65f}, {Field.AGAIN - 5, 0.16f, 0.65f},
		{Field.AGAIN, 0.9f, 1.4f}, {Field.AGAIN + 14, 0.2f, 0.9f}, {Script.OFF - 0.5f, 0.15f, 0.9f}, {Script.OFF, 0.7f, 1.1f}, {Script.PAST, 0.8f, 1.2f}, {Script.WATER, 0.7f, 1.3f},
		{Script.CLIFF, 0.6f, 1.25f}, {Script.CLIFF + 2, 0.4f, 1}, {Script.LEAP - 1, 0.4f, 1.15f}, {Script.LEAP, 0.85f, 1.1f}, {Script.LEAP + 13, 0.7f, 0.95f}, {Script.SEA, 0.95f, 1.35f},
		{Field.LAP - 5, 1, 2}, {Field.LAP - 2, 0, 2}, {Field.LAP + 4, 0, 0.8f}, {Field.BANG - 1, 0.6f, 1.6f}, {Field.BANG + 2, 0.8f, 1.6f}, {Field.BANG + 12, 0.15f, 0.8f},
		{Script.SKY - 4, 0.12f, 0.7f}, {Script.SKY + 5, 0.3f, 0.6f}, {Script.SKY + 30, 0.18f, 0.5f}, {Script.END, 0.1f, 0.5f},
	};

	public Hum hum(Long what, float t) {
		if (what == Long.WIND) {
			int i = 0;
			while (i + 2 < AIR.length && t >= AIR[i + 1][0]) {
				i++;
			}
			float part = Mth.clamp((t - AIR[i][0]) / (AIR[i + 1][0] - AIR[i][0]), 0, 1);
			return new Hum(null, Mth.lerp(part, AIR[i][1], AIR[i + 1][1]), Mth.lerp(part, AIR[i][2], AIR[i + 1][2]));
		}
		Field.Who who = what == Long.CART ? Field.Who.CART : Field.Who.FLYER;
		Field.Being being = t >= Script.BESIDE ? null : field.being(who, t);
		if (being == null) {
			return new Hum(Vec3.ZERO, 0, 1);
		}
		// slower and lower together with all the rest
		float goes = (float) Mth.clamp((Field.world(t + 0.5) - Field.world(t - 0.5)), 0, 1);
		return new Hum(being.at(), (what == Long.CART ? 0.35f : 0.8f) * Shot.smooth(0.03f, 0.6f, goes) * Shot.smooth(0, 8, t), (what == Long.CART ? 1 : 1.25f) * (0.5f + 0.5f * goes));
	}
}
