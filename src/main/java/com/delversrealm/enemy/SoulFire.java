package com.delversrealm.enemy;

import com.delversrealm.sound.ModSounds;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** The blue fire of the Abyssal Kingdom: it burns, and whom it burns withers for a while. */
final class SoulFire {
	/** Marks the floor where it will come. */
	static final ParticleOptions BLUE = new DustParticleOptions(0x5FD8FF, 1.2f);
	/** Gone almost at once: for what moves, so that one sees where it is and not where it was. */
	static final ParticleOptions FLEETING = new DustParticleOptions(0x9BEBFF, 0.6f);
	private static final int WITHERED = 50;

	private SoulFire() {}

	static void wither(LivingEntity target, DungeonMonster by) {
		target.addEffect(new MobEffectInstance(MobEffects.WITHER, WITHERED), by);
	}

	/** A pillar of it breaks out of the floor and hits everybody in its circle. */
	static void pillar(ServerLevel level, DungeonMonster by, Vec3 at, double radius, float strength) {
		for (LivingEntity e : by.foesAround(level, at, radius)) {
			if (by.strike(level, e, strength, 0.0)) {
				wither(e, by);
				e.push(0.0, 0.35, 0.0);
				e.hurtMarked = true;
			}
		}
		for (int i = 0; i < 7; i++) {
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 0.2 + i * 0.5, at.z, 9, radius * 0.35, 0.2, radius * 0.35, 0.03);
		}
		level.sendParticles(ParticleTypes.SOUL, at.x, at.y + 0.5, at.z, 6, radius * 0.4, 0.3, radius * 0.4, 0.06);
		level.playSound(null, at.x, at.y, at.z, ModSounds.get("monster.soul_fire.pillar"), by.getSoundSource(), 1.2f, 1.0f);
	}

	/** The ring of a wave as wide as it is now. */
	static void ring(ServerLevel level, Vec3 centre, double radius, double speed) {
		DungeonMonster.ring(level, FLEETING, centre, radius);
		int flames = (int) Math.round(radius * 3.0);
		for (int i = 0; i < flames; i++) {
			double angle = Math.PI * 2.0 * i / flames;
			double x = Math.cos(angle);
			double z = Math.sin(angle);
			// a count of 0 makes the offsets its speed: the flames run along with the ring
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, centre.x + x * radius, centre.y + 0.25, centre.z + z * radius, 0, x, 0.05, z, speed);
		}
	}
}
