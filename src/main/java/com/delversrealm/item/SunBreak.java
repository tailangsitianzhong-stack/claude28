package com.delversrealm.item;

import com.delversrealm.network.TechniqueShowPayload;
import com.delversrealm.network.WeaponMotionPayload;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The two techniques of the sun greatsword. The fissure: a leap and a blow from which a crack full of lava runs ahead
 * along the floor, erupts under whoever stands there and goes on burning for a while. The breaking sun: a huge cut that
 * flies where the player aims, the stronger, larger and farther the longer the key was held. The times follow the motions
 * "fissure", "charge" and "sun_break".
 */
public final class SunBreak {
	/** The fissure: its length, the blow, and when its first piece breaks open and how much later each of the others. */
	public static final int FISSURE_TICKS = 30;
	public static final int FISSURE_BLOW = 12;
	private static final double FISSURE_AHEAD = 2.9;
	private static final double FISSURE_RADIUS = 2.2;
	public static final float PIECE_DELAY = 3.2f;
	/** Each piece is so long and starts so far ahead; there are more while the sword burns. */
	public static final double PIECE = 3.0;
	private static final double FIRST = 2.1;
	public static final int PIECES = 4;
	public static final int FLAME_PIECES = 6;
	private static final double HALF_WIDTH = 1.1;
	/** What the eruption does, and what standing in it does every {@link #SCORCH_EVERY} ticks; how long a piece is there. */
	public static final float ERUPT_FORCE = 0.9f;
	public static final float SCORCH_FORCE = 0.15f;
	private static final int SCORCH_EVERY = 10;
	public static final int CRACK_LASTS = 88;
	/** From here on it only closes. */
	private static final int CLOSES = 12;

	/** The breaking sun: raising the sword, all there is to gather, the blow and its length. */
	public static final int RAISE = 16;
	public static final int FULL = 40;
	public static final int BREAK_BLOW = 6;
	public static final int BREAK_TICKS = 26;
	public static final double RANGE = 10.0;
	public static final double FULL_RANGE = 20.0;
	public static final double SPEED = 1.1;
	/** Its size at least, and its width when it is all there. */
	private static final float SMALLEST = 0.5f;
	private static final double WIDTH = 9.0;
	public static final float FORCE = 1.0f;
	public static final float FULL_FORCE = 2.5f;
	private static final double HEIGHT = 2.0;
	private static final double SHOWN_FROM = 3.0;
	/** Like the blow it comes from: the side of the weapon up. */
	private static final float TILT = 38.0f;

	private static final class Crack {
		final ServerPlayer player;
		final ServerLevel level;
		final Vec3 at;
		final Vec3 ahead;
		final double length;
		final long opens;
		final float damage;

		Crack(ServerPlayer player, Vec3 at, Vec3 ahead, double length, long opens, float damage) {
			this.player = player;
			this.level = player.level();
			this.at = at;
			this.ahead = ahead;
			this.length = length;
			this.opens = opens;
			this.damage = damage;
		}
	}

	private static final List<Crack> CRACKS = new ArrayList<>();

	private SunBreak() {}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> CRACKS.removeIf(crack -> crack.player.isRemoved() || crack.player.level() != crack.level || !burn(crack)));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> CRACKS.clear());
	}

	static void start(ServerPlayer player, Techniques.Run run) {
		if (run.technique == Technique.FISSURE) {
			Techniques.occupy(player, FISSURE_TICKS);
			WeaponSwings.show(player, WeaponMotionPayload.FISSURE, true);
			WeaponSwings.sound(player, SoundEvents.BLAZE_SHOOT, 0.5f, 0.6f);
		} else {
			Techniques.occupy(player, Techniques.LONGEST + RAISE + BREAK_TICKS);
			WeaponSwings.show(player, WeaponMotionPayload.SUN_GATHER, true);
		}
	}

	static boolean tick(ServerPlayer player, Techniques.Run run) {
		int age = run.age();
		if (run.technique == Technique.FISSURE) {
			if (age == FISSURE_BLOW) {
				fissure(player, run);
			}
			return age < FISSURE_TICKS;
		}
		if (run.mark == 0) {
			if (age == FULL) {
				WeaponSwings.sound(player, SoundEvents.FIRECHARGE_USE, 0.8f, 0.6f); // as strong as it gets
				WeaponSwings.sound(player, SoundEvents.ANVIL_LAND, 0.25f, 1.8f);
			} else if (age < FULL && age % 8 == 4) {
				WeaponSwings.sound(player, SoundEvents.FIRE_AMBIENT, 1.0f, 0.6f + 0.8f * age / FULL);
			}
			if (run.let >= 0 && age >= RAISE) {
				run.mark = age;
				Techniques.cool(player, Technique.SUN_BREAK);
				Techniques.occupy(player, BREAK_TICKS);
				WeaponSwings.show(player, WeaponMotionPayload.SUN_BREAK, true);
			}
			return true;
		}
		if (age == run.mark + BREAK_BLOW) {
			send(player, run, Techniques.power(run.let, RAISE, FULL));
		}
		return age < run.mark + BREAK_TICKS;
	}

	// ------------------------------------------------------------------ the fissure

	private static void fissure(ServerPlayer player, Techniques.Run run) {
		boolean flaming = SunCombo.flaming(run.weapon, run.level.getGameTime());
		WeaponSwings.sound(player, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 0.7f);
		WeaponSwings.sound(player, SoundEvents.MACE_SMASH_GROUND, 0.9f, 0.7f);
		SunCombo.landed(player, run.weapon, WeaponSwings.hit(player, SunCombo.slammed(player, FISSURE_AHEAD, FISSURE_RADIUS), 1.0f, 1.0f, 0.4));
		Vec3 ahead = Vec3.directionFromRotation(0.0f, player.getYRot());
		Vec3 at = floor(player, player.position());
		if (at == null) {
			return; // in the air
		}
		at = step(player, at, ahead, FIRST);
		for (int i = 0; at != null && i < (flaming ? FLAME_PIECES : PIECES); i++) {
			double room = ScytheReap.clip(player, at.add(0.0, 1.2, 0.0), at.add(ahead.scale(PIECE)).add(0.0, 1.2, 0.0)).distanceTo(at.add(0.0, 1.2, 0.0));
			if (room < 0.5) {
				return;
			}
			CRACKS.add(new Crack(player, at, ahead, room, run.level.getGameTime() + 1 + Math.round(i * PIECE_DELAY), Techniques.damage(player)));
			Techniques.show(player, TechniqueShowPayload.CRACK, at, at, player.getYRot(), (float) (room / PIECE), i);
			at = room < PIECE - 0.01 ? null : step(player, at, ahead, PIECE);
		}
	}

	/** So far ahead on the floor there, null if there is a wall between or no floor. */
	private static Vec3 step(ServerPlayer player, Vec3 at, Vec3 ahead, double far) {
		Vec3 low = at.add(0.0, 1.2, 0.0);
		Vec3 to = low.add(ahead.scale(far));
		return ScytheReap.clip(player, low, to).distanceToSqr(to) > 0.01 ? null : floor(player, to.add(0.0, -1.2, 0.0));
	}

	private static Vec3 floor(ServerPlayer player, Vec3 at) {
		var hit = player.level().clip(new ClipContext(at.add(0.0, 1.2, 0.0), at.add(0.0, -2.5, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : null;
	}

	/** One tick of a piece of the crack; false when it has closed. */
	private static boolean burn(Crack crack) {
		int age = (int) (crack.level.getGameTime() - crack.opens);
		if (age < 0) {
			return true;
		}
		Vec3 middle = crack.at.add(crack.ahead.scale(crack.length / 2.0));
		if (age == 3) {
			crack.level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.LAVA_EXTINGUISH, SoundSource.PLAYERS, 0.5f, 0.6f);
			crack.level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.35f, 1.2f);
			crack.level.sendParticles(ParticleTypes.LAVA, middle.x, middle.y + 0.2, middle.z, 8, 0.6, 0.1, 0.6, 0.0);
			for (LivingEntity enemy : on(crack, 2.2)) {
				if (Techniques.cut(crack.player, enemy, crack.damage * ERUPT_FORCE)) {
					enemy.igniteForSeconds(RealmWeapons.BURN_SECONDS);
					HammerWave.throwUp(enemy, 0.42);
				}
			}
		} else if (age > 3 && age < CRACK_LASTS - CLOSES && age % SCORCH_EVERY == 0) {
			for (LivingEntity enemy : on(crack, 0.6)) {
				Techniques.cut(crack.player, enemy, crack.damage * SCORCH_FORCE);
				enemy.igniteForSeconds(RealmWeapons.BURN_SECONDS);
			}
		}
		return age < CRACK_LASTS;
	}

	private static List<LivingEntity> on(Crack crack, double high) {
		return crack.level.getEntitiesOfClass(LivingEntity.class, new AABB(crack.at, crack.at.add(crack.ahead.scale(crack.length))).inflate(3.0, 3.0, 3.0), e -> {
			Vec3 to = WeaponSwings.flat(e.position().subtract(crack.at));
			double half = e.getBbWidth() / 2.0;
			double along = to.dot(crack.ahead);
			return along >= -half * 0.5 && along <= crack.length + half * 0.5 && to.subtract(crack.ahead.scale(along)).length() <= HALF_WIDTH + half
					&& e.getY() <= crack.at.y + high && e.getBoundingBox().maxY >= crack.at.y - 0.6 && Targets.mayHit(crack.player, e);
		});
	}

	// ------------------------------------------------------------------ the breaking sun

	private static void send(ServerPlayer player, Techniques.Run run, float power) {
		float size = Mth.lerp(power, SMALLEST, 1.0f);
		Vec3 from = player.position().add(0.0, HEIGHT - Swimming.amount(player, 1.0f) * Swimming.Shift.of(WeaponSwings.Style.SUN).down(), 0.0);
		Vec3 way = GreatCut.aim(player, from, Mth.lerp(power, RANGE, FULL_RANGE));
		boolean[] landed = new boolean[1];
		GreatCut cut = new GreatCut(player, from, way, GreatCut.right(player), Mth.lerp(power, RANGE, FULL_RANGE), new GreatCut.Shape(WIDTH * size, 2.2, 2.6 * size, SPEED),
				Techniques.damage(player) * Mth.lerp(power, FORCE, FULL_FORCE), new HashSet<>())
				.wearing(run.weapon)
				.onStruck(enemy -> {
					enemy.igniteForSeconds(RealmWeapons.BURN_SECONDS + 2.0f);
					if (!landed[0]) {
						landed[0] = true;
						SunCombo.landed(player, run.weapon, List.of(enemy)); // the gauge fills by one for each cut
					}
				});
		Techniques.show(player, TechniqueShowPayload.SUN_CUT, cut.at(SHOWN_FROM), cut.at(cut.length), player.getMainArm() == HumanoidArm.RIGHT ? TILT : -TILT, size, 0);
		WeaponSwings.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.4f);
		WeaponSwings.sound(player, SoundEvents.FIRECHARGE_USE, 1.0f, 0.5f);
		WeaponSwings.sound(player, SoundEvents.GENERIC_EXPLODE.value(), 0.3f + 0.5f * power, 1.2f - 0.5f * power);
		cut.send(SHOWN_FROM);
	}
}
