package com.delversrealm.item;

import com.delversrealm.network.TechniqueShowPayload;
import com.delversrealm.network.WeaponMotionPayload;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The two techniques of the umbral scythe. The whirl: it is swung around for as long as the key is held (a few turns at
 * most), then thrown, and comes back ({@link HammerThrow}). The great reap: a great cut that flies where the player aims,
 * the stronger the longer the key was held; one at full force breaks into five. The times follow the motions
 * "whirl_start", "whirl", "charge" and "great_reap".
 */
public final class UmbralStorm {
	/** Until it goes round, one turn, and how many there are at most. */
	public static final int WHIRL_START = 6;
	public static final int TURN = 8;
	public static final int TURNS = 5;
	public static final double WHIRL_RANGE = 3.2;
	public static final float WHIRL_FORCE = 0.5f;

	/** Drawing the scythe back, all there is to gather, the blow and its length. */
	public static final int RAISE = 14;
	public static final int FULL = 36;
	public static final int REAP_BLOW = 5;
	public static final int REAP_TICKS = 22;
	/** How far the great cut flies, and what comes out of it. */
	public static final double RANGE = 10.0;
	public static final double SPEED = 1.0;
	private static final double WIDTH = 7.0;
	private static final float SMALLEST = 0.6f;
	public static final float FORCE = 0.9f;
	public static final float FULL_FORCE = 2.0f;
	private static final double SHOWN_FROM = 2.3;
	private static final int[] SHARDS = {-56, -28, 0, 28, 56};
	public static final double SHARD_RANGE = 10.0;
	public static final double SHARD_SPEED = 0.95;
	public static final float SHARD_FORCE = 0.7f;
	/** They leave where the great one breaks after so many ticks, and so far from its middle. */
	public static final int BREAKS = 2;
	private static final double APART = 1.5;

	private UmbralStorm() {}

	static void start(ServerPlayer player, Techniques.Run run) {
		if (run.technique == Technique.WHIRL) {
			Techniques.occupy(player, WHIRL_START + TURN * TURNS + 5);
			WeaponSwings.show(player, WeaponMotionPayload.WHIRL, true);
		} else {
			Techniques.occupy(player, Techniques.LONGEST + RAISE + REAP_TICKS);
			WeaponSwings.show(player, WeaponMotionPayload.UMBRAL_GATHER, true);
		}
	}

	static boolean tick(ServerPlayer player, Techniques.Run run) {
		int age = run.age();
		if (run.technique == Technique.WHIRL) {
			int turning = age - WHIRL_START;
			if (turning >= 0 && turning % TURN == TURN / 2) {
				whirl(player, run);
			}
			if (turning > 0 && turning % TURN == 0 && (run.let >= 0 || turning >= TURN * TURNS)) {
				HammerThrow.launch(player, HammerThrow.Kind.SCYTHE);
				return false;
			}
			return true;
		}
		if (run.mark == 0) {
			if (age == FULL) {
				WeaponSwings.sound(player, SoundEvents.SOUL_ESCAPE.value(), 1.2f, 0.6f); // as strong as it gets
				WeaponSwings.sound(player, SoundEvents.WARDEN_HEARTBEAT, 1.0f, 1.2f);
			} else if (age < FULL && age % 8 == 4) {
				WeaponSwings.sound(player, SoundEvents.WARDEN_HEARTBEAT, 0.8f, 0.7f + 0.6f * age / FULL);
			}
			if (run.let >= 0 && age >= RAISE) {
				run.mark = age;
				Techniques.cool(player, Technique.GREAT_REAP);
				Techniques.occupy(player, REAP_TICKS);
				WeaponSwings.show(player, WeaponMotionPayload.GREAT_REAP, true);
			}
			return true;
		}
		if (age == run.mark + REAP_BLOW) {
			send(player, run, Techniques.power(run.let, RAISE, FULL));
		}
		return age < run.mark + REAP_TICKS;
	}

	/** Once around: everybody near. */
	private static void whirl(ServerPlayer player, Techniques.Run run) {
		WeaponSwings.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.7f);
		for (LivingEntity enemy : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(WHIRL_RANGE + 2.0, 1.5, WHIRL_RANGE + 2.0), e -> {
			AABB box = e.getBoundingBox();
			return WeaponSwings.flat(e.position().subtract(player.position())).length() <= WHIRL_RANGE + e.getBbWidth() / 2.0 && box.maxY >= player.getY() - 0.5
					&& box.minY <= player.getY() + 2.2 && Targets.mayHit(player, e) && player.hasLineOfSight(e);
		})) {
			if (Techniques.cut(player, enemy, Techniques.damage(player) * WHIRL_FORCE) && run.step == 0) {
				run.step = 1; // it wears by one, however many turns there are
				run.weapon.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
			}
		}
	}

	private static void send(ServerPlayer player, Techniques.Run run, float power) {
		boolean full = power >= 1.0f;
		float size = Mth.lerp(power, SMALLEST, 1.0f);
		Vec3 from = player.getEyePosition().add(0.0, -0.45, 0.0);
		Vec3 way = GreatCut.aim(player, from, RANGE);
		float damage = Techniques.damage(player);
		GreatCut cut = new GreatCut(player, from, way, GreatCut.right(player), RANGE, new GreatCut.Shape(WIDTH * size, 1.0, 1.0, SPEED), damage * Mth.lerp(power, FORCE, FULL_FORCE),
				new HashSet<>()).wearing(run.weapon);
		if (full) {
			// not right in the wall it may have come to
			Vec3 at = cut.at(Math.max(0.0, cut.length - 0.3));
			cut.onEnd(() -> split(cut, at, damage * SHARD_FORCE));
		}
		Techniques.show(player, TechniqueShowPayload.UMBRAL_CUT, cut.at(SHOWN_FROM), cut.at(cut.length), 0.0f, size, 0);
		WeaponSwings.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.4f);
		WeaponSwings.sound(player, SoundEvents.SOUL_ESCAPE.value(), 1.0f, 0.8f);
		cut.send(SHOWN_FROM);
	}

	private static void split(GreatCut great, Vec3 at, float damage) {
		great.level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.2f, 0.5f);
		Set<Integer> passed = new HashSet<>(); // each of them strikes once more, whichever of the five gets there first
		for (int angle : SHARDS) {
			double turn = Math.toRadians(angle);
			Vec3 way = great.way.scale(Math.cos(turn)).add(great.side.scale(Math.sin(turn)));
			Vec3 side = great.side.scale(Math.cos(turn)).subtract(great.way.scale(Math.sin(turn)));
			GreatCut shard = new GreatCut(great.player, at, way, side, SHARD_RANGE, new GreatCut.Shape(3.0, 0.8, 0.8, SHARD_SPEED), damage, passed);
			Techniques.show(great.player, TechniqueShowPayload.SHARD, shard.at(APART), shard.at(shard.length), 0.0f, 1.0f, 0);
			shard.send(APART);
		}
	}
}
