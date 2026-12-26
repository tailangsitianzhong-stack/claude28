package com.delversrealm.enemy;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.sound.ModSounds;
import java.util.Set;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * How a boss comes and goes: the sounds, sparks and shoves that go with its animations "spawn" and "death", which
 * tools/gen_boss_animations.py makes. The ticks here are the moments there (20 to a second).
 *
 * @param spawnTicks how long it takes to appear; nothing can hurt it until then
 * @param deathTicks how long it lies in state before it is gone
 */
public record BossScene(int spawnTicks, int deathTicks, Cue spawn, Cue death) {
	/** What happens at a tick of an animation, the first being 1. */
	@FunctionalInterface
	public interface Cue {
		void at(Stage stage, int tick);
	}

	/** His sword falls from above and breaks open the floor; out of it he rises on one knee, his eyes light up and he strikes. */
	static final BossScene KING = new BossScene(104, 108, (stage, t) -> {
		if (t == 1) {
			stage.sound("monster.ruin_knight_lord.descend", 1.0f);
		}
		if (t < 48 && t % 3 == 1) {
			DungeonMonster.ring(stage.level, ParticleTypes.SOUL_FIRE_FLAME, stage.at(0, 0, 0), 3.0);
		}
		switch (t) {
			case 15 -> {
				stage.sound("monster.ruin_knight_lord.sword", 1.0f);
				stage.shake(3.0, ParticleTypes.SOUL_FIRE_FLAME);
				stage.shove(5.0, 0.9);
			}
			case 49 -> stage.sound("monster.ruin_knight_lord.eyes", 1.0f);
			case 60 -> stage.sound("monster.ruin_knight_lord.roar", 1.0f);
			case 80 -> {
				stage.sound("monster.ruin_knight_lord.slam.blow", 1.0f);
				stage.shake(5.0, ParticleTypes.SOUL_FIRE_FLAME);
				stage.shove(6.0, 1.1);
			}
			default -> {
				if (t > 18 && t < 42) {
					stage.rubble(1.4, 12);
					if (t == 19) {
						stage.sound("monster.ruin_knight_lord.rise", 1.0f);
					}
				}
			}
		}
	}, (stage, t) -> {
		switch (t) {
			case 21 -> {
				stage.sound("monster.ruin_knight_lord.kneel", 1.0f);
				stage.dust(1.8, 20);
			}
			case 41 -> stage.sound("monster.ruin_knight_lord.fade", 1.0f); // it goes out after eight ticks
			case 58, 61, 63, 66, 70 -> {
				stage.sound("monster.ruin_knight_lord.part", 0.9f + t % 5 * 0.05f);
				stage.dust(2.2, 10);
			}
			default -> {
				if (t > 82 && t % 2 == 0) {
					stage.sparks(ParticleTypes.SOUL, 0.3, 1.6, 0.5, 4, 0.05);
					stage.sparks(ParticleTypes.SOUL_FIRE_FLAME, 0.2, 2.0, 0.2, 5, 0.03);
				}
				if (t == 84) {
					stage.sound("monster.boss.passing", 1.0f);
				}
			}
		}
	});

	/** When its pieces find their place: legs, hips, chest, arms, axe and head. */
	private static final Set<Integer> JOINTS = Set.of(25, 28, 31, 34, 39, 41, 45, 48);
	/** The last beats of its heart, faster and faster. */
	private static final Set<Integer> BEATS = Set.of(1, 12, 20, 27, 33, 38, 43, 46);

	/** Boulders circle around a growing crystal and put themselves together; its heart lights up. In the end the heart bursts. */
	static final BossScene COLOSSUS = new BossScene(102, 104, (stage, t) -> {
		if (t == 1) {
			stage.sound("monster.mausoleum_crystal_golem.whirl", 1.0f);
			stage.rubble(1.5, 40);
		}
		if (t < 48) {
			if (t % 3 == 0) {
				DungeonMonster.ring(stage.level, ParticleTypes.WITCH, stage.at(0, 0, 0), 3.6);
			}
			if (t % 10 == 5) {
				stage.sound("monster.mausoleum_crystal_golem.chime", 0.75f + t * 0.012f);
			}
		}
		if (JOINTS.contains(t)) {
			stage.sound("monster.mausoleum_crystal_golem.joint", 0.8f + t * 0.007f);
			stage.sparks(ParticleTypes.CRIT, 0.5 + t * 0.09, 0.8, 0.4, 14, 0.3);
		}
		if (t == 54) {
			stage.sound("monster.mausoleum_crystal_golem.heart", 1.0f);
			stage.sparks(ParticleTypes.END_ROD, 3.2, 0.6, 0.6, 40, 0.25);
			stage.shove(5.0, 0.9);
		}
		if (t == 74) {
			stage.sound("monster.mausoleum_crystal_golem.slam.blow", 1.0f);
			stage.sound("monster.mausoleum_crystal_golem.roar", 1.0f);
			stage.shake(4.0, ParticleTypes.END_ROD);
			stage.shove(6.0, 1.0);
		}
	}, (stage, t) -> {
		if (BEATS.contains(t)) {
			stage.sound("monster.mausoleum_crystal_golem.beat", 0.85f + t * 0.012f);
			stage.sparks(ParticleTypes.WITCH, 3.0, 0.8, 0.8, 6 + t / 3, 0.2);
		}
		if (t == 50) {
			stage.sound("monster.mausoleum_crystal_golem.burst", 1.0f);
			stage.sparks(ParticleTypes.EXPLOSION, 3.0, 0.8, 0.8, 4, 0.0);
			stage.sparks(ParticleTypes.END_ROD, 3.0, 1.0, 1.2, 90, 0.45);
			stage.sparks(ParticleTypes.WITCH, 3.0, 1.5, 1.5, 60, 0.5);
			stage.shove(6.0, 1.1);
		}
		if (t == 63 || t == 68 || t == 73) {
			stage.sound("monster.mausoleum_crystal_golem.joint", 0.7f + (t - 63) * 0.02f);
			stage.dust(3.2, 14);
		}
		if (t > 82) {
			stage.sparks(t % 2 == 0 ? ParticleTypes.END_ROD : ParticleTypes.WITCH, 0.4, 2.8, 0.3, 5, 0.04);
			if (t % 7 == 0) {
				stage.sound("monster.mausoleum_crystal_golem.chime", 1.6f - (t - 82) * 0.04f);
			}
		}
	});

	/** He climbs out of the fire and lights his crown with a blow of his hammer. In the end all his fires go out and he falls on his face. */
	static final BossScene FORGE = new BossScene(74, 104, (stage, t) -> {
		if (t == 1) {
			stage.sound("monster.ember_forge_master.kindle", 1.0f);
		}
		if (t < 38) {
			stage.sparks(ParticleTypes.FLAME, 0.5, 1.6, 0.4, 8, 0.06);
			if (t % 3 == 0) {
				stage.sparks(ParticleTypes.LAVA, 0.3, 1.4, 0.1, 4, 0.0);
			}
		}
		if (t == 21) {
			stage.sound("monster.ember_forge_master.climb", 1.0f);
			stage.rubble(2.0, 40);
		}
		if (t == 48) {
			stage.sound("monster.ember_forge_master.ignite", 1.0f);
			stage.sound("monster.ember_forge_master.roar", 1.0f);
			stage.shake(4.0, ParticleTypes.LAVA);
			stage.sparks(ParticleTypes.FLAME, 5.5, 0.6, 0.6, 40, 0.15);
			stage.shove(6.5, 1.1);
		}
	}, (stage, t) -> {
		switch (t) {
			case 2 -> stage.sparks(ParticleTypes.LAVA, 4.0, 1.0, 1.0, 20, 0.0);
			case 23 -> {
				stage.sound("monster.ember_forge_master.kneel", 1.0f);
				stage.dust(2.0, 20);
			}
			case 33 -> stage.sound("monster.ember_forge_master.hammer", 1.0f);
			case 38, 41, 52 -> {
				stage.sound("monster.ember_forge_master.quench", t == 52 ? 0.8f : 1.0f);
				stage.sparks(ParticleTypes.LARGE_SMOKE, t == 52 ? 4.6 : 2.6, 0.5, 0.4, 16, 0.02);
			}
			case 69 -> {
				stage.sound("monster.ember_forge_master.collapse", 1.0f);
				stage.dust(3.0, 40);
				stage.shove(4.0, 0.5);
			}
			case 74 -> stage.sound("monster.ember_forge_master.burn", 1.0f);
			default -> {
				if (t > 52 && t < 69 && t % 3 == 0) {
					stage.sparks(ParticleTypes.LARGE_SMOKE, 4.0, 0.5, 0.5, 4, 0.01);
				}
				if (t > 76) {
					stage.sparks(ParticleTypes.FLAME, 0.4, 1.6, 0.3, 5, 0.03);
					if (t % 4 == 0) {
						stage.sparks(ParticleTypes.LAVA, 0.4, 1.5, 0.1, 3, 0.0);
					}
				}
			}
		}
	});

	/** The floor turns into a pool, out of which it bursts and roars. In the end it goes limp and the water takes it back. */
	static final BossScene LEVIATHAN = new BossScene(86, 104, (stage, t) -> {
		if (t == 1) {
			stage.sound("monster.ocean_leviathan.pool", 1.0f);
		}
		if (t < 20) {
			if (t % 3 == 0) {
				DungeonMonster.ring(stage.level, ParticleTypes.GLOW, stage.at(0, 0, 0), 3.4);
			}
			stage.sparks(ParticleTypes.SPLASH, 0.2, 1.4, 0.1, 6 + t, 0.1);
		}
		if (t == 21) {
			stage.sound("monster.ocean_leviathan.burst", 1.0f);
			stage.sparks(ParticleTypes.SPLASH, 1.0, 1.5, 1.5, 200, 0.5);
			stage.sparks(ParticleTypes.POOF, 0.4, 1.5, 0.3, 30, 0.08);
			stage.shove(5.0, 0.9);
		}
		if (t > 21 && t < 48) {
			stage.sparks(ParticleTypes.FALLING_WATER, 4.0, 1.6, 1.8, 14, 0.0);
		}
		if (t == 49) { // both hands come down
			stage.sound("monster.ocean_leviathan.hands", 1.0f);
			stage.shake(4.0, ParticleTypes.SPLASH);
			stage.shove(6.5, 1.1);
		}
		if (t == 57) {
			stage.sound("monster.ocean_leviathan.roar", 1.0f);
		}
	}, (stage, t) -> {
		switch (t) {
			case 34 -> {
				stage.sound("monster.ocean_leviathan.slump", 1.0f);
				stage.dust(2.5, 16);
			}
			case 50 -> stage.sound("monster.ocean_leviathan.sink", 1.0f);
			default -> {}
		}
		if (t > 48 && t < 94) {
			stage.sparks(ParticleTypes.SPLASH, 0.3, 1.8, 0.2, 26, 0.2);
		}
	});

	/** Lightning strikes all around, and with the last of it he falls from the sky. In the end it breaks out of him and carries him off. */
	static final BossScene STORM_LORD = new BossScene(108, 100, (stage, t) -> {
		switch (t) {
			case 1 -> stage.sound("monster.storm_swordmaster.gather", 1.0f);
			case 3 -> stage.crackle(2.5, 0.6);
			case 7 -> stage.crackle(-2.6, 0.3);
			case 11 -> stage.crackle(1.4, 2.8);
			case 15 -> stage.crackle(-0.9, -0.4);
			case 19 -> {
				stage.lightning();
				stage.sound("monster.storm_swordmaster.land", 1.0f);
				stage.shake(4.5, ParticleTypes.ELECTRIC_SPARK);
				stage.shove(6.5, 1.1);
			}
			case 62 -> stage.sound("monster.storm_swordmaster.charge", 1.0f);
			case 77 -> {
				stage.lightning();
				stage.sound("monster.storm_swordmaster.bolt", 1.0f);
				stage.sound("monster.storm_swordmaster.roar", 1.0f);
				stage.shove(6.0, 1.0);
			}
			default -> {
				if (t < 19 && t % 3 == 0) {
					DungeonMonster.ring(stage.level, ParticleTypes.ELECTRIC_SPARK, stage.at(0, 0, 0), 4.0);
				}
			}
		}
	}, (stage, t) -> {
		switch (t) {
			case 23 -> {
				stage.sound("monster.storm_swordmaster.kneel", 1.0f);
				stage.dust(2.2, 24);
			}
			case 42 -> stage.sound("monster.storm_swordmaster.fade", 1.0f); // gone after eleven ticks
			case 57 -> stage.crackle(1.5, 0.9);
			case 65 -> stage.crackle(-1.9, 0.3);
			case 72 -> stage.crackle(1.8, -0.5);
			case 78 -> stage.crackle(-1.6, 1.0);
			case 85 -> {
				stage.lightning();
				stage.sound("monster.storm_swordmaster.burst", 1.0f);
				stage.sparks(ParticleTypes.ELECTRIC_SPARK, 2.0, 1.2, 1.8, 120, 0.6);
				stage.sparks(Sparks.VIOLET, 2.0, 1.0, 2.0, 60, 0.1);
			}
			default -> {}
		}
	});

	/** When the crystals around him break out of the floor, and when his own on his back beat. */
	private static final Set<Integer> GROWS = Set.of(3, 5, 7, 9, 11, 13);
	private static final Set<Integer> THROBS = Set.of(30, 40, 48, 55, 61, 66, 70);

	/** Crystals break out of the floor, he comes up among them, they burst, he cleaves the ground. In the end his own crystals swallow him. */
	static final BossScene REAPER = new BossScene(88, 96, (stage, t) -> {
		if (t < 42 && t % 3 == 1) {
			DungeonMonster.ring(stage.level, Blood.RED, stage.at(0, 0, 0), 3.4);
		}
		if (GROWS.contains(t)) {
			stage.sound("monster.blood_reaper.grow", 0.85f + t * 0.02f);
			stage.sparks(Blood.splinters(), 0.4, 1.6, 0.3, 14, 0.15);
		}
		if (t > 17 && t < 38) {
			stage.rubble(1.8, 14);
			if (t == 18) {
				stage.sound("monster.blood_reaper.rise", 1.0f);
			}
		}
		switch (t) {
			case 1 -> stage.sound("monster.blood_reaper.beat", 0.8f);
			case 41 -> stage.sound("monster.blood_reaper.roar", 1.0f);
			case 44 -> {
				stage.sound("monster.blood_reaper.burst", 1.0f);
				stage.sparks(Blood.splinters(), 2.0, 1.8, 1.4, 160, 0.4);
				stage.shove(5.5, 1.0);
			}
			case 64 -> {
				stage.sound("monster.blood_reaper.slash.blow", 1.0f);
				stage.shove(6.5, 1.0);
			}
			case 66, 68 -> stage.sound("monster.blood_reaper.spike", 1.0f);
			default -> {}
		}
	}, (stage, t) -> {
		if (THROBS.contains(t)) {
			stage.sound("monster.blood_reaper.beat", 0.7f + t * 0.01f);
			stage.sparks(Blood.RED, 3.5, 1.0, 1.0, 10 + t / 3, 0.0);
		}
		switch (t) {
			case 22 -> {
				stage.sound("monster.blood_reaper.kneel", 1.0f); // and the chain comes down with him
				stage.dust(2.2, 20);
			}
			case 40, 45, 50, 54, 58, 62 -> stage.sound("monster.blood_reaper.grow", 0.5f + t * 0.01f);
			case 74 -> {
				stage.sound("monster.blood_reaper.burst", 0.9f);
				stage.sparks(ParticleTypes.EXPLOSION, 2.0, 1.0, 1.0, 5, 0.0);
				stage.sparks(Blood.splinters(), 2.0, 1.4, 1.8, 220, 0.5);
				stage.sparks(Blood.RED, 2.0, 2.0, 1.6, 90, 0.0);
				stage.shove(5.0, 0.8);
			}
			case 78 -> stage.sound("monster.boss.passing", 0.85f);
			default -> {}
		}
	});

	/** He comes up leaning on his sword, his crown catches fire and his heart sends out a wave. In the end he leans on it again and burns away. */
	static final BossScene ABYSS_KING = new BossScene(96, 110, (stage, t) -> {
		if (t < 56 && t % 3 == 1) {
			DungeonMonster.ring(stage.level, ParticleTypes.SOUL_FIRE_FLAME, stage.at(0, 0, 0), 3.4);
		}
		if (t > 6 && t < 42) {
			stage.rubble(1.8, 10);
			stage.sparks(ParticleTypes.SOUL, 0.3, 1.2, 0.2, 2, 0.05);
		}
		switch (t) {
			case 1 -> stage.sound("monster.abyss_king.rise", 1.0f);
			case 20, 34, 46 -> stage.sound("monster.abyss_king.beat", 1.0f);
			case 56 -> {
				stage.sound("monster.abyss_king.crown", 1.0f);
				stage.sparks(ParticleTypes.SOUL_FIRE_FLAME, 5.4, 0.9, 0.6, 60, 0.12);
			}
			case 73 -> {
				stage.sound("monster.abyss_king.wave.blow", 1.0f);
				stage.sound("monster.abyss_king.roar", 1.0f);
				stage.shake(4.5, ParticleTypes.SOUL_FIRE_FLAME);
				stage.shove(7.0, 1.1);
			}
			default -> {
				if (t > 73 && t < 92) {
					SoulFire.ring(stage.level, stage.at(0, 0, 0), 1.5 + (t - 73) * 0.6, 0.6);
				}
			}
		}
	}, (stage, t) -> {
		switch (t) {
			case 20 -> {
				stage.sound("monster.abyss_king.kneel", 1.0f);
				stage.dust(2.4, 24);
			}
			case 36 -> stage.sound("monster.abyss_king.fade", 1.0f); // the crown goes out after eighteen ticks
			case 54 -> stage.sparks(ParticleTypes.LARGE_SMOKE, 5.0, 0.6, 0.4, 20, 0.02);
			case 60, 68, 76, 84 -> stage.sound("monster.abyss_king.soul", 0.75f + (t - 60) * 0.012f);
			case 97 -> {
				stage.sound("monster.boss.passing", 0.75f);
				stage.sparks(ParticleTypes.SOUL, 3.8, 0.5, 0.5, 30, 0.12);
			}
			default -> {}
		}
		if (t > 58 && t < 104) { // from the feet up
			double up = 0.6 + (t - 58) * 0.075;
			stage.sparks(ParticleTypes.SOUL_FIRE_FLAME, up, 0.9, 0.5, 8, 0.03);
			if (t % 3 == 0) {
				stage.sparks(ParticleTypes.SOUL, up, 0.8, 0.5, 4, 0.06);
			}
		}
	});

	/** The dial on his back races as he comes down from the dark, lands on his knees, and it strikes when he is up. In the end it runs backwards, stands still, and he falls to pieces. */
	static final BossScene REGENT = new BossScene(100, 108, (stage, t) -> {
		if (t < 38) {
			if (t % 3 == 1) {
				DungeonMonster.ring(stage.level, ParticleTypes.WAX_ON, stage.at(0, 0, 0), 3.0);
			}
			if (t % 4 == 1) { // ticking, faster than any clock
				stage.sound("monster.clockwork_regent.tick", 0.8f + t * 0.012f);
			}
		}
		switch (t) {
			case 1 -> stage.sound("monster.clockwork_regent.descend", 1.0f);
			case 39 -> {
				stage.sound("monster.clockwork_regent.land", 1.0f);
				stage.shake(4.0, ParticleTypes.WAX_ON);
				stage.shove(6.0, 1.0);
			}
			case 56 -> stage.sound("monster.clockwork_regent.unfold", 1.0f);
			case 84 -> {
				stage.sound("monster.clockwork_regent.toll", 1.0f);
				stage.sound("monster.clockwork_regent.roar", 1.0f);
				stage.sparks(ParticleTypes.WAX_ON, 5.4, 1.2, 0.9, 50, 4.0);
				stage.shove(6.0, 0.8);
			}
			default -> {
				if (t > 40 && t < 84 && t % 8 == 0) { // and slower now
					stage.sound("monster.clockwork_regent.tick", 0.8f);
				}
			}
		}
	}, (stage, t) -> {
		switch (t) {
			case 18 -> {
				stage.sound("monster.clockwork_regent.part", 0.7f);
				stage.dust(2.2, 20);
			}
			case 20, 27, 34 -> {
				stage.sound("monster.clockwork_regent.snap", 1.0f);
				stage.sparks(ParticleTypes.CRIT, 3.0, 0.6, 0.5, 20, 0.4);
			}
			case 44 -> stage.sound("monster.clockwork_regent.halt", 1.0f); // the last tick falls after six
			case 57, 61 -> stage.sound("monster.clockwork_regent.part", 1.0f);
			case 70 -> {
				stage.sound("monster.clockwork_regent.collapse", 1.0f);
				stage.dust(2.6, 24);
			}
			case 100 -> {
				stage.sound("monster.boss.passing", 1.0f);
				stage.sparks(ParticleTypes.WAX_ON, 1.4, 0.8, 0.8, 60, 5.0);
			}
			default -> {
				if (t < 44 && t % (3 + t / 8) == 0) {
					stage.sound("monster.clockwork_regent.tick", 1.25f - t * 0.01f);
				}
				if (t > 70 && t % 2 == 0) {
					stage.sparks(ParticleTypes.WHITE_ASH, 1.4, 1.2, 0.8, 8, 0.02);
					stage.sparks(ParticleTypes.WAX_ON, 1.2, 1.0, 0.7, 3, 1.0);
				}
			}
		}
	});

	/** He rises out of the sand on his knees, stands, and spreads his wings. In the end the tablets fall from around him and he crumbles to sand. */
	static final BossScene PHARAOH = new BossScene(100, 108, (stage, t) -> {
		if (t < 36) {
			if (t % 2 == 0) {
				stage.dust(2.0, 8);
				DungeonMonster.ring(stage.level, ParticleTypes.WAX_ON, stage.at(0, 0, 0), 3.0);
			}
		}
		switch (t) {
			case 1 -> stage.sound("monster.trial_pharaoh.emerge", 1.0f);
			case 36 -> {
				stage.sound("monster.trial_pharaoh.stand", 1.0f);
				stage.shake(3.0, ParticleTypes.POOF);
			}
			case 54 -> stage.sound("monster.trial_pharaoh.wings", 1.0f);
			case 66 -> {
				stage.sound("monster.trial_pharaoh.gong", 1.0f);
				stage.sound("monster.trial_pharaoh.roar", 1.0f);
			}
			case 80 -> {
				stage.sparks(ParticleTypes.WAX_ON, 4.5, 2.0, 1.0, 60, 4.0);
				stage.shove(6.0, 0.8);
			}
			default -> {
			}
		}
	}, (stage, t) -> {
		switch (t) {
			case 18, 24, 30, 36 -> stage.sound("monster.trial_pharaoh.tablet", 1.1f - t * 0.008f);
			case 50, 54 -> stage.sound("monster.trial_pharaoh.regalia", 1.0f);
			case 60 -> stage.sound("monster.trial_pharaoh.crumble", 1.0f);
			case 100 -> {
				stage.sound("monster.boss.passing", 1.0f);
				stage.sparks(ParticleTypes.WAX_ON, 1.4, 0.8, 0.8, 60, 5.0);
			}
			default -> {
				if (t > 62 && t % 2 == 0) {
					stage.dust(2.2, 10);
					stage.sparks(ParticleTypes.WHITE_ASH, 1.4, 1.2, 0.8, 8, 0.02);
				}
			}
		}
	});

	/** He falls out of the dark at the ceiling, straightens up and beats the floor with the butt of his hammer. In the end he sinks, his fire leaves him and the iron falls. */
	static final BossScene GAOLER = new BossScene(100, 100, (stage, t) -> {
		if (t < 26 && t % 3 == 1) {
			DungeonMonster.ring(stage.level, ParticleTypes.SOUL_FIRE_FLAME, stage.at(0, 0, 0), 3.0);
		}
		switch (t) {
			case 1 -> stage.sound("monster.abyss_king.rise", 0.8f);
			case 26 -> {
				stage.sound("monster.abyss_king.slam.blow", 0.8f);
				stage.shake(4.0, ParticleTypes.SOUL_FIRE_FLAME);
				stage.shove(6.0, 1.0);
			}
			case 80 -> {
				stage.sound("monster.abyss_king.wave.blow", 0.9f);
				stage.sound("monster.abyss_king.roar", 0.85f);
				stage.shake(5.0, ParticleTypes.SOUL_FIRE_FLAME);
				stage.shove(7.0, 1.0);
			}
			default -> {}
		}
	}, (stage, t) -> {
		switch (t) {
			case 22 -> {
				stage.sound("monster.abyss_king.kneel", 0.9f);
				stage.dust(2.4, 24);
			}
			case 40 -> stage.sound("monster.abyss_king.fade", 0.9f);
			case 96 -> {
				stage.sound("monster.boss.passing", 0.8f);
				stage.sparks(ParticleTypes.SOUL, 1.4, 0.8, 0.8, 40, 0.12);
			}
			default -> {
				if (t > 50 && t % 2 == 0) {
					stage.sparks(ParticleTypes.SOUL_FIRE_FLAME, 0.6 + (t - 50) * 0.06, 0.8, 0.5, 6, 0.03);
				}
			}
		}
	});

	/** The end of him as a giant: his eyes go out, the mask breaks and his chin sinks on the edge of the hole. He came long ago. */
	static final BossScene GAOLER_HEAD = new BossScene(0, 90, (stage, t) -> {}, (stage, t) -> {
		switch (t) {
			case 1 -> stage.sound("monster.abyss_king.roar", 0.55f);
			case 17 -> stage.sound("monster.abyss_king.fade", 0.7f); // his eyes
			case 30 -> stage.sound("monster.abyss_king.cracks", 0.7f);
			case 44 -> {
				stage.sound("monster.abyss_king.kneel", 0.6f);
				stage.sparks(ParticleTypes.LARGE_SMOKE, 0.4, 3.0, 0.4, 40, 0.03);
			}
			case 84 -> {
				stage.sound("monster.boss.passing", 0.6f);
				stage.sparks(ParticleTypes.EXPLOSION, 3.0, 3.0, 2.5, 20, 0.0);
				stage.sparks(ParticleTypes.SOUL, 3.0, 3.0, 2.5, 160, 0.2);
				stage.sparks(ParticleTypes.LARGE_SMOKE, 3.0, 3.0, 2.5, 120, 0.06);
			}
			default -> {
				if (t > 17 && t % 2 == 0) { // what he had shut away gets free
					stage.sparks(ParticleTypes.SOUL, 4.0, 2.4, 1.5, 6, 0.08);
				}
			}
		}
	});

	/** He rises out of a pool of darkness and swallows the last light of the hall. In the end all he ate bursts out of him, and his mouth swallows him. */
	static final BossScene LIGHT_EATER = new BossScene(100, 108, (stage, t) -> {
		if (t < 40 && t % 4 == 1) {
			DungeonMonster.ring(stage.level, ParticleTypes.SOUL_FIRE_FLAME, stage.at(0, 0, 0), 3.0 - t * 0.03);
			stage.sparks(ParticleTypes.LARGE_SMOKE, 0.1, 1.4, 0.05, 12, 0.01);
		}
		if (t > 68 && t < 92 && t % 2 == 0) { // from everywhere into his mouth
			for (int i = 0; i < 8; i++) {
				double angle = Math.PI * 2.0 * (i + t * 0.13) / 8.0;
				stage.level.sendParticles(ParticleTypes.FLAME, stage.at(0, 2.0, 0).x + Math.cos(angle) * 6.0, stage.at(0, 2.0, 0).y + Math.sin(i * 2.0), stage.at(0, 2.0, 0).z + Math.sin(angle) * 6.0,
						0, -Math.cos(angle), 0.0, -Math.sin(angle), 0.35);
			}
		}
		switch (t) {
			case 1 -> stage.sound("monster.abyss_king.fade", 0.6f);
			case 32 -> stage.sound("monster.abyss_king.rise", 0.7f);
			case 46 -> {
				stage.sound("monster.abyss_king.slam.blow", 0.8f);
				stage.sparks(ParticleTypes.LARGE_SMOKE, 0.3, 1.7, 0.4, 60, 0.05);
				stage.rubble(3.5, 60);
				stage.shove(6.0, 0.9);
			}
			case 66 -> stage.sound("monster.abyss_king.wave.tell", 0.6f);
			case 92 -> {
				stage.sound("monster.abyss_king.wave.blow", 0.7f);
				stage.sound("monster.abyss_king.roar", 0.6f);
				stage.shove(7.0, 0.8);
			}
			default -> {}
		}
	}, (stage, t) -> {
		if (t > 28 && t < 62 && t % 2 == 0) { // the lights he ate fly home
			for (int i = 0; i < 6; i++) {
				double angle = t * 0.7 + i * Math.PI / 3.0;
				stage.level.sendParticles(i % 2 == 0 ? ParticleTypes.END_ROD : ParticleTypes.FLAME, stage.at(0, 2.0, 0.6).x, stage.at(0, 2.0, 0.6).y, stage.at(0, 2.0, 0.6).z,
						0, Math.cos(angle), 0.5 + 0.2 * i, Math.sin(angle), 0.4);
			}
		}
		switch (t) {
			case 1 -> stage.sound("monster.abyss_king.cracks", 0.8f);
			case 12, 20 -> stage.sound("monster.abyss_king.beat", 0.8f + t * 0.01f);
			case 28 -> {
				stage.sound("monster.abyss_king.wave.blow", 1.2f);
				stage.sound("monster.abyss_king.roar", 0.6f);
				stage.sparks(ParticleTypes.FLAME, 2.0, 0.8, 0.8, 70, 0.3);
			}
			case 62 -> stage.sound("monster.abyss_king.wave.tell", 0.9f);
			case 80 -> stage.sound("monster.abyss_king.crown", 0.9f);
			case 98 -> {
				stage.sound("monster.boss.passing", 0.9f);
				stage.sparks(ParticleTypes.END_ROD, 0.4, 0.6, 0.3, 30, 0.06);
			}
			default -> {}
		}
	});

	/** He comes down from the height of the nave and beats the floor with his crosier. In the end his wings break one by one and his robes fall in. */
	static final BossScene ARCHBISHOP = new BossScene(100, 108, (stage, t) -> {
		if (t < 54 && t % 3 == 1) {
			DungeonMonster.ring(stage.level, ParticleTypes.END_ROD, stage.at(0, 0, 0), 3.0);
		}
		switch (t) {
			case 1 -> stage.sound("monster.mist_sovereign.form", 0.7f);
			case 14, 22, 30, 38 -> stage.sound("monster.mist_sovereign.light", 0.7f + t * 0.015f);
			case 56 -> stage.sound("monster.clockwork_regent.land", 0.8f);
			case 86 -> {
				stage.sound("monster.mist_sovereign.toll", 0.8f);
				stage.sound("monster.abyss_king.wave.blow", 1.1f);
				stage.shake(4.5, ParticleTypes.END_ROD);
				stage.shove(7.0, 0.9);
			}
			default -> {}
		}
	}, (stage, t) -> {
		switch (t) {
			case 13, 21, 29, 37 -> {
				stage.sound("monster.mist_sovereign.glass", 0.9f + t * 0.01f);
				stage.sparks(new net.minecraft.core.particles.DustParticleOptions(Judgment.Hue.values()[new int[] {0, 3, 2, 1}[(t - 13) / 8]].colour, 1.8f), 3.0, 1.4, 0.8, 50, 0.0);
				stage.sparks(ParticleTypes.END_ROD, 3.0, 1.2, 0.8, 14, 0.12);
			}
			case 54 -> stage.sound("monster.clockwork_regent.part", 0.8f);
			case 70 -> {
				stage.sound("monster.abyss_king.kneel", 1.1f);
				stage.dust(2.2, 24);
			}
			case 82 -> stage.sound("monster.mist_sovereign.lantern", 0.9f);
			case 100 -> {
				stage.sound("monster.boss.passing", 1.0f);
				stage.sparks(ParticleTypes.END_ROD, 0.8, 0.8, 0.6, 50, 0.1);
			}
			default -> {}
		}
	});

	/** Four lights circle where nothing is; it forms out of the mist between them and raises its lantern. In the end it goes back to mist. */
	static final BossScene SOVEREIGN = new BossScene(100, 108, (stage, t) -> {
		if (t < 52 && t % 3 == 0) {
			stage.sparks(ParticleTypes.CLOUD, 1.0, 2.4, 1.4, 10, 0.02);
		}
		switch (t) {
			case 1 -> stage.sound("monster.mist_sovereign.mist", 1.0f);
			case 5, 10, 15, 20 -> stage.sound("monster.mist_sovereign.light", 0.8f + t * 0.025f);
			case 36 -> stage.sound("monster.mist_sovereign.form", 1.0f);
			case 76 -> {
				stage.sound("monster.mist_sovereign.toll", 1.0f);
				stage.sparks(ParticleTypes.FLAME, 4.6, 1.0, 0.6, 50, 0.12);
				stage.shove(6.0, 0.8);
			}
			default -> {
			}
		}
	}, (stage, t) -> {
		switch (t) {
			case 28, 33, 38, 43 -> stage.sound("monster.mist_sovereign.out", 1.15f - (t - 28) * 0.02f);
			case 58 -> stage.sound("monster.mist_sovereign.glass", 1.0f);
			case 82 -> stage.sound("monster.mist_sovereign.lantern", 1.0f);
			case 100 -> {
				stage.sound("monster.boss.passing", 1.1f);
				stage.sparks(ParticleTypes.CLOUD, 1.0, 1.6, 1.0, 60, 0.05);
			}
			default -> {
				if (t > 40 && t % 3 == 0) {
					stage.sparks(ParticleTypes.CLOUD, 1.2, 1.2, 1.0, 8, 0.02);
				}
			}
		}
	});

	/** Where it plays: around a boss. */
	record Stage(ServerLevel level, Boss boss) {
		Vec3 at(double side, double up, double ahead) {
			return boss.before(ahead, side).add(0.0, up, 0.0);
		}

		void sound(String own, float pitch) {
			level.playSound(null, boss.getX(), boss.getY() + 1.0, boss.getZ(), ModSounds.get(own), boss.getSoundSource(), 2.5f, pitch);
		}

		/** Particles around the point {@code up} blocks above its feet, spread {@code wide} to the sides and {@code high} up and down. */
		void sparks(ParticleOptions particle, double up, double wide, double high, int count, double speed) {
			level.sendParticles(particle, boss.getX(), boss.getY() + up, boss.getZ(), count, wide, high, wide, speed);
		}

		void lightning() {
			Sparks.bolt(level, boss.position().add(0.0, 11.0, 0.0), boss.position());
		}

		/** A small stroke of lightning beside him: the model shows it, here it is heard. */
		void crackle(double side, double ahead) {
			sound("monster.storm_swordmaster.spark", 0.9f + boss.getRandom().nextFloat() * 0.2f);
			Sparks.strike(level, at(side, 0.0, ahead));
		}

		void dust(double wide, int count) {
			sparks(ParticleTypes.POOF, 0.2, wide / 2.0, 0.1, count, 0.03);
		}

		/** Bits of the floor it stands on. */
		void rubble(double wide, int count) {
			BlockState floor = level.getBlockState(boss.getOnPos());
			if (floor.isAir() || floor.is(Blocks.BARRIER)) {
				floor = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
			}
			sparks(new BlockParticleOption(ParticleTypes.BLOCK, floor), 0.2, wide / 2.0, 0.2, count, 0.15);
		}

		void shake(double radius, ParticleOptions particle) {
			sparks(ParticleTypes.EXPLOSION, 0.3, radius / 2.0, 0.1, 10, 0.0);
			sparks(particle, 0.3, radius / 2.0, 0.4, 40, 0.05);
			rubble(radius, 60);
		}

		/** Pushes players and companions away without hurting them, so that nobody stands inside of it. */
		void shove(double radius, double strength) {
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(boss.position(), boss.position()).inflate(radius, 3.0, radius),
					e -> e.isAlive() && (e instanceof CompanionEntity || e instanceof Player p && !p.isSpectator() && !p.getAbilities().flying))) {
				Vec3 way = e.position().subtract(boss.position()).multiply(1.0, 0.0, 1.0);
				double distance = way.length();
				if (distance <= radius) {
					Vec3 push = (distance < 0.1 ? Vec3.directionFromRotation(0.0f, boss.getYRot()) : way.scale(1.0 / distance)).scale(strength * (1.25 - 0.5 * distance / radius));
					e.push(push.x, 0.35, push.z);
					e.hurtMarked = true;
				}
			}
		}
	}
}
