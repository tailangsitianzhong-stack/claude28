package com.delversrealm.dungeon;

import com.delversrealm.enemy.MistMirage;
import com.delversrealm.enemy.MistSovereign;
import com.delversrealm.enemy.ModEnemies;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * In the mist corridor: the sovereign is gone from sight, and behind four of six lanterns a shape of it stands. In one of them it
 * holds its great lantern in the hand the sovereign holds it in, in the others in the wrong one. Lighting the lantern before the
 * true shape keeps it lit, and the shapes move on; lighting one before an empty shape puts all of them out again.
 */
final class MistHunt extends Ordeal {
	private static final int LIMIT = 45 * 20;
	private static final int LANTERNS = 6;
	private static final int SHAPES = 4;
	/** From the middle of the room, inside of the pillars, and behind them. */
	private static final double LANTERN_OUT = 6.5;
	private static final double SHAPE_OUT = 9.0;

	private final List<SpiritLantern> lanterns = new ArrayList<>();
	/** The shape behind each lantern, or null. */
	private final MistMirage[] shapes = new MistMirage[LANTERNS];
	private int real = -1;
	private int lit;
	private int need;

	MistHunt(DungeonFight fight) {
		super(fight);
	}

	@Override
	int limit() {
		return LIMIT;
	}

	@Override
	void begin(List<ServerPlayer> players, int time) {
		clearShapes();
		lanterns.forEach(l -> l.setLit(false));
		lit = 0;
		need = 2 + time;
		if (lanterns.isEmpty()) {
			for (int i = 0; i < LANTERNS; i++) {
				lanterns.add(SpiritLantern.stand(level, spot(i, LANTERN_OUT), yaw(i)));
			}
			sound(SoundEvents.PISTON_EXTEND, 0.5f);
		}
		for (ServerPlayer player : players) {
			player.sendSystemMessage(Component.translatable("dungeon.delversrealm.ordeal.mist.how", need));
		}
		MistSovereign sovereign = sovereign();
		if (sovereign != null) {
			puff(sovereign.position());
			sovereign.vanish();
		}
		shuffle();
	}

	private MistSovereign sovereign() {
		for (Mob mob : fight.monsters()) {
			if (mob instanceof MistSovereign sovereign) {
				return sovereign;
			}
		}
		return null;
	}

	/** Where the {@code i}th lantern, or what stands behind it, is. */
	private Vec3 spot(int i, double out) {
		double angle = Math.PI * 2.0 * i / LANTERNS;
		return Vec3.atBottomCenterOf(centre).add(Math.cos(angle) * out, 0.0, Math.sin(angle) * out);
	}

	/** Looking to the middle. */
	private static float yaw(int i) {
		return (float) (360.0 * i / LANTERNS + 90.0);
	}

	/** New shapes behind lanterns that are dark, one of them the true one. */
	private void shuffle() {
		clearShapes();
		List<Integer> dark = new ArrayList<>();
		for (int i = 0; i < lanterns.size(); i++) {
			if (!lanterns.get(i).isLit()) {
				dark.add(i);
			}
		}
		RandomSource random = level.getRandom();
		List<Integer> chosen = new ArrayList<>();
		while (chosen.size() < SHAPES && !dark.isEmpty()) {
			chosen.add(dark.remove(random.nextInt(dark.size())));
		}
		real = chosen.isEmpty() ? -1 : chosen.get(random.nextInt(chosen.size()));
		for (int i : chosen) {
			MistMirage shape = ModEnemies.MIST_MIRAGE.create(level, EntitySpawnReason.TRIGGERED);
			Vec3 at = spot(i, SHAPE_OUT);
			shape.snapTo(at.x, at.y, at.z, yaw(i), 0.0f);
			shape.yBodyRot = yaw(i);
			shape.yHeadRot = yaw(i);
			shape.show(i == real);
			level.addFreshEntity(shape);
			shapes[i] = shape;
			puff(at);
		}
		sound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.8f);
	}

	@Override
	boolean tick(List<ServerPlayer> players) {
		for (int i = 0; i < lanterns.size(); i++) {
			ServerPlayer asked = lanterns.get(i).takeAsked();
			if (asked == null || shapes[i] == null) {
				continue; // nothing stands behind it: nothing comes of it
			}
			if (i != real) {
				wrong(asked, i);
				return false;
			}
			lanterns.get(i).setLit(true);
			lit++;
			sound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.2f);
			if (lit >= need) {
				found(i);
				return true;
			}
			shuffle();
			return false;
		}
		return false;
	}

	/** It is found for good: it is where the last shape stood. */
	private void found(int i) {
		MistSovereign sovereign = sovereign();
		if (sovereign != null) {
			sovereign.reveal(spot(i, SHAPE_OUT), yaw(i));
			puff(sovereign.position());
		}
		clearShapes();
	}

	private void wrong(ServerPlayer player, int i) {
		MistSovereign sovereign = sovereign();
		if (sovereign != null) {
			sovereign.punish(level, player);
		}
		level.sendParticles(ParticleTypes.EXPLOSION, player.getX(), player.getY() + 1.0, player.getZ(), 3, 0.4, 0.4, 0.4, 0.0);
		sound(SoundEvents.FIRE_EXTINGUISH, 0.6f);
		lanterns.forEach(l -> l.setLit(false));
		lit = 0;
		shuffle();
	}

	@Override
	Component goal() {
		return Component.translatable("dungeon.delversrealm.ordeal.mist.goal", need - lit);
	}

	@Override
	void fail() {
		clearShapes();
		lanterns.forEach(l -> l.setLit(false));
		back();
	}

	@Override
	void end() {
		clearShapes();
		back();
		lanterns.forEach(l -> {
			puff(l.position());
			l.discard();
		});
		lanterns.clear();
	}

	/** If it is still gone, it comes back where it left from. */
	private void back() {
		MistSovereign sovereign = sovereign();
		if (sovereign != null && sovereign.isHidden()) {
			sovereign.reveal(sovereign.position(), sovereign.getYRot());
			puff(sovereign.position());
		}
	}

	private void clearShapes() {
		for (int i = 0; i < shapes.length; i++) {
			if (shapes[i] != null) {
				puff(shapes[i].position());
				shapes[i].discard();
				shapes[i] = null;
			}
		}
		real = -1;
	}

	private void puff(Vec3 at) {
		level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 1.8, at.z, 24, 0.5, 1.2, 0.5, 0.02);
	}

	private void sound(SoundEvent sound, float pitch) {
		level.playSound(null, centre, sound, SoundSource.HOSTILE, 3.0f, pitch);
	}
}
