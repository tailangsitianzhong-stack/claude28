package com.delversrealm.enemy;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.sound.ModSounds;
import java.util.Set;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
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
			stage.sound(SoundEvents.BEACON_AMBIENT, 1.5f, 0.5f);
		}
		if (t < 48 && t % 3 == 1) {
			DungeonMonster.ring(stage.level, ParticleTypes.SOUL_FIRE_FLAME, stage.at(0, 0, 0), 3.0);
		}
		switch (t) {
			case 15 -> {
				stage.sound(SoundEvents.ANVIL_LAND, 1.5f, 0.5f);
				stage.quake(3.0, ParticleTypes.SOUL_FIRE_FLAME);
				stage.shove(5.0, 0.9);
			}
			case 49 -> stage.sound(SoundEvents.BEACON_ACTIVATE, 2.0f, 0.6f);
			case 60 -> stage.sound(SoundEvents.RAVAGER_ROAR, 2.0f, 0.5f);
			case 80 -> {
				stage.sound(SoundEvents.ANVIL_LAND, 1.5f, 0.5f);
				stage.quake(5.0, ParticleTypes.SOUL_FIRE_FLAME);
				stage.shove(6.0, 1.1);
			}
			default -> {
				if (t > 18 && t < 42) {
					stage.rubble(1.4, 12);
					if (t % 6 == 0) {
						stage.sound(SoundEvents.DEEPSLATE_BRICKS_BREAK, 1.5f, 0.6f);
					}
				}
			}
		}
	}, (stage, t) -> {
		switch (t) {
			case 21 -> {
				stage.sound(SoundEvents.ANVIL_LAND, 1.2f, 0.5f);
				stage.dust(1.8, 20);
			}
			case 41 -> stage.sound(SoundEvents.BEACON_AMBIENT, 1.5f, 0.5f);
			case 49 -> stage.sound(SoundEvents.BEACON_DEACTIVATE, 2.0f, 0.5f);
			case 58, 61, 63, 66, 70 -> {
				stage.sound(SoundEvents.IRON_GOLEM_DAMAGE, 1.2f, 0.5f + t % 5 * 0.06f);
				stage.dust(2.2, 10);
			}
			default -> {
				if (t > 82 && t % 2 == 0) {
					stage.sparks(ParticleTypes.SOUL, 0.3, 1.6, 0.5, 4, 0.05);
					stage.sparks(ParticleTypes.SOUL_FIRE_FLAME, 0.2, 2.0, 0.2, 5, 0.03);
				}
				if (t == 84) {
					stage.sound(SoundEvents.SOUL_ESCAPE.value(), 3.0f, 0.6f);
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
			stage.sound(SoundEvents.AMETHYST_BLOCK_RESONATE, 2.0f, 0.5f);
			stage.rubble(1.5, 40);
		}
		if (t < 48) {
			if (t % 3 == 0) {
				DungeonMonster.ring(stage.level, ParticleTypes.WITCH, stage.at(0, 0, 0), 3.6);
			}
			if (t % 10 == 5) {
				stage.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 2.0f, 0.5f + t * 0.01f);
			}
		}
		if (JOINTS.contains(t)) {
			stage.sound(SoundEvents.DEEPSLATE_BRICKS_PLACE, 2.0f, 0.5f);
			stage.sparks(ParticleTypes.CRIT, 0.5 + t * 0.09, 0.8, 0.4, 14, 0.3);
		}
		if (t == 54) {
			stage.sound(SoundEvents.BEACON_ACTIVATE, 2.0f, 0.8f);
			stage.sparks(ParticleTypes.END_ROD, 3.2, 0.6, 0.6, 40, 0.25);
			stage.shove(5.0, 0.9);
		}
		if (t == 74) {
			stage.sound(SoundEvents.AMETHYST_CLUSTER_BREAK, 2.0f, 0.5f);
			stage.sound(SoundEvents.RAVAGER_ROAR, 2.0f, 0.4f);
			stage.quake(4.0, ParticleTypes.END_ROD);
			stage.shove(6.0, 1.0);
		}
	}, (stage, t) -> {
		if (BEATS.contains(t)) {
			stage.sound(SoundEvents.WARDEN_HEARTBEAT, 3.0f, 0.8f + t * 0.012f);
			stage.sound(SoundEvents.AMETHYST_CLUSTER_HIT, 1.5f, 0.5f + t * 0.015f);
			stage.sparks(ParticleTypes.WITCH, 3.0, 0.8, 0.8, 6 + t / 3, 0.2);
		}
		if (t == 50) {
			stage.sound(SoundEvents.GENERIC_EXPLODE.value(), 2.0f, 0.7f);
			stage.sound(SoundEvents.AMETHYST_CLUSTER_BREAK, 3.0f, 0.5f);
			stage.sparks(ParticleTypes.EXPLOSION, 3.0, 0.8, 0.8, 4, 0.0);
			stage.sparks(ParticleTypes.END_ROD, 3.0, 1.0, 1.2, 90, 0.45);
			stage.sparks(ParticleTypes.WITCH, 3.0, 1.5, 1.5, 60, 0.5);
			stage.shove(6.0, 1.1);
		}
		if (t == 63 || t == 68 || t == 73) {
			stage.sound(SoundEvents.DEEPSLATE_BRICKS_BREAK, 2.0f, 0.5f);
			stage.dust(3.2, 14);
		}
		if (t > 82) {
			stage.sparks(t % 2 == 0 ? ParticleTypes.END_ROD : ParticleTypes.WITCH, 0.4, 2.8, 0.3, 5, 0.04);
			if (t % 7 == 0) {
				stage.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 2.0f, 1.6f - (t - 82) * 0.04f);
			}
		}
	});

	/** He climbs out of the fire and lights his crown with a blow of his hammer. In the end all his fires go out and he falls on his face. */
	static final BossScene FORGE = new BossScene(74, 104, (stage, t) -> {
		if (t == 1) {
			stage.sound(SoundEvents.FIRECHARGE_USE, 2.0f, 0.5f);
		}
		if (t < 38) {
			stage.sparks(ParticleTypes.FLAME, 0.5, 1.6, 0.4, 8, 0.06);
			if (t % 3 == 0) {
				stage.sparks(ParticleTypes.LAVA, 0.3, 1.4, 0.1, 4, 0.0);
			}
			if (t % 8 == 2) {
				stage.sound(SoundEvents.BLAZE_BURN, 2.0f, 0.5f);
			}
		}
		if (t == 21) {
			stage.sound(SoundEvents.IRON_GOLEM_STEP, 2.0f, 0.4f);
			stage.rubble(2.0, 40);
		}
		if (t == 48) {
			stage.sound(SoundEvents.ANVIL_LAND, 2.0f, 0.5f);
			stage.sound(SoundEvents.RAVAGER_ROAR, 2.0f, 0.5f);
			stage.quake(4.0, ParticleTypes.LAVA);
			stage.sparks(ParticleTypes.FLAME, 5.5, 0.6, 0.6, 40, 0.15);
			stage.shove(6.5, 1.1);
		}
	}, (stage, t) -> {
		switch (t) {
			case 2 -> {
				stage.sound(SoundEvents.FIRECHARGE_USE, 2.0f, 0.6f);
				stage.sparks(ParticleTypes.LAVA, 4.0, 1.0, 1.0, 20, 0.0);
			}
			case 23 -> {
				stage.sound(SoundEvents.IRON_GOLEM_DAMAGE, 1.5f, 0.4f);
				stage.dust(2.0, 20);
			}
			case 33 -> stage.sound(SoundEvents.ANVIL_LAND, 1.5f, 0.6f);
			case 38, 41, 52 -> {
				stage.sound(SoundEvents.FIRE_EXTINGUISH, 1.5f, 0.6f);
				stage.sparks(ParticleTypes.LARGE_SMOKE, t == 52 ? 4.6 : 2.6, 0.5, 0.4, 16, 0.02);
			}
			case 69 -> {
				stage.sound(SoundEvents.ANVIL_LAND, 1.5f, 0.5f);
				stage.sound(SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 0.5f);
				stage.dust(3.0, 40);
				stage.shove(4.0, 0.5);
			}
			case 74 -> stage.sound(SoundEvents.FIRECHARGE_USE, 1.5f, 0.5f);
			default -> {
				if (t > 52 && t < 69 && t % 3 == 0) {
					stage.sparks(ParticleTypes.LARGE_SMOKE, 4.0, 0.5, 0.5, 4, 0.01);
				}
				if (t > 76) {
					stage.sparks(ParticleTypes.FLAME, 0.4, 1.6, 0.3, 5, 0.03);
					if (t % 4 == 0) {
						stage.sparks(ParticleTypes.LAVA, 0.4, 1.5, 0.1, 3, 0.0);
					}
					if (t % 9 == 0) {
						stage.sound(SoundEvents.BLAZE_BURN, 2.0f, 0.5f);
					}
				}
			}
		}
	});

	/** The floor turns into a pool, out of which it bursts and roars. In the end it goes limp and the water takes it back. */
	static final BossScene LEVIATHAN = new BossScene(86, 104, (stage, t) -> {
		if (t == 1) {
			stage.sound(SoundEvents.CONDUIT_ACTIVATE, 2.0f, 0.5f);
		}
		if (t < 20) {
			if (t % 3 == 0) {
				DungeonMonster.ring(stage.level, ParticleTypes.GLOW, stage.at(0, 0, 0), 3.4);
			}
			stage.sparks(ParticleTypes.SPLASH, 0.2, 1.4, 0.1, 6 + t, 0.1);
			if (t % 5 == 2) {
				stage.sound(SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 2.0f, 0.5f + t * 0.02f);
			}
		}
		if (t == 21) {
			stage.sound(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 3.0f, 0.5f);
			stage.sound(SoundEvents.GENERIC_EXPLODE.value(), 1.0f, 0.5f);
			stage.sparks(ParticleTypes.SPLASH, 1.0, 1.5, 1.5, 200, 0.5);
			stage.sparks(ParticleTypes.POOF, 0.4, 1.5, 0.3, 30, 0.08);
			stage.shove(5.0, 0.9);
		}
		if (t > 21 && t < 48) {
			stage.sparks(ParticleTypes.FALLING_WATER, 4.0, 1.6, 1.8, 14, 0.0);
		}
		if (t == 49) { // both hands come down
			stage.sound(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 2.0f, 0.7f);
			stage.quake(4.0, ParticleTypes.SPLASH);
			stage.shove(6.5, 1.1);
		}
		if (t == 57) {
			stage.sound(SoundEvents.ELDER_GUARDIAN_CURSE, 2.0f, 0.6f);
			stage.sound(SoundEvents.RAVAGER_ROAR, 2.0f, 0.5f);
		}
	}, (stage, t) -> {
		switch (t) {
			case 2 -> stage.sound(SoundEvents.RAVAGER_ROAR, 2.0f, 0.4f);
			case 34 -> {
				stage.sound(SoundEvents.IRON_GOLEM_DAMAGE, 1.5f, 0.4f);
				stage.dust(2.5, 16);
			}
			case 50 -> stage.sound(SoundEvents.CONDUIT_DEACTIVATE, 2.0f, 0.5f);
			case 60, 72 -> stage.sound(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 2.0f, 0.5f);
			default -> {}
		}
		if (t > 48 && t < 94) {
			stage.sparks(ParticleTypes.SPLASH, 0.3, 1.8, 0.2, 26, 0.2);
			if (t % 6 == 0) {
				stage.sound(SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, 2.0f, 0.6f);
			}
		}
	});

	/** Lightning strikes all around, and with the last of it he falls from the sky. In the end it breaks out of him and carries him off. */
	static final BossScene STORM_LORD = new BossScene(108, 100, (stage, t) -> {
		switch (t) {
			case 1 -> stage.sound(SoundEvents.BEACON_ACTIVATE, 2.0f, 1.4f);
			case 3 -> stage.crackle(2.5, 0.6);
			case 7 -> stage.crackle(-2.6, 0.3);
			case 11 -> stage.crackle(1.4, 2.8);
			case 15 -> stage.crackle(-0.9, -0.4);
			case 19 -> {
				stage.lightning();
				stage.sound(SoundEvents.ANVIL_LAND, 1.5f, 0.5f);
				stage.quake(4.5, ParticleTypes.ELECTRIC_SPARK);
				stage.shove(6.5, 1.1);
			}
			case 62 -> stage.sound(SoundEvents.BEACON_AMBIENT, 2.0f, 1.4f);
			case 77 -> {
				stage.lightning();
				stage.sound(SoundEvents.RAVAGER_ROAR, 2.0f, 0.6f);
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
			case 2 -> stage.sound(SoundEvents.LIGHTNING_BOLT_IMPACT, 1.0f, 0.6f);
			case 23 -> {
				stage.sound(SoundEvents.ANVIL_LAND, 1.5f, 0.5f);
				stage.dust(2.2, 24);
			}
			case 42 -> stage.sound(SoundEvents.BEACON_AMBIENT, 2.0f, 0.6f);
			case 53 -> stage.sound(SoundEvents.BEACON_DEACTIVATE, 2.0f, 0.6f);
			case 57 -> stage.crackle(1.5, 0.9);
			case 65 -> stage.crackle(-1.9, 0.3);
			case 72 -> stage.crackle(1.8, -0.5);
			case 78 -> stage.crackle(-1.6, 1.0);
			case 85 -> {
				stage.lightning();
				stage.sound(SoundEvents.GENERIC_EXPLODE.value(), 1.5f, 0.8f);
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
			stage.sound(SoundEvents.AMETHYST_CLUSTER_BREAK, 1.8f, 0.4f + t * 0.03f);
			stage.sparks(Blood.splinters(), 0.4, 1.6, 0.3, 14, 0.15);
		}
		if (t > 17 && t < 38) {
			stage.rubble(1.8, 14);
			if (t % 6 == 0) {
				stage.sound(SoundEvents.DEEPSLATE_BRICKS_BREAK, 1.5f, 0.5f);
			}
		}
		switch (t) {
			case 1 -> stage.sound(SoundEvents.AMETHYST_BLOCK_RESONATE, 2.0f, 0.5f);
			case 41 -> stage.sound(SoundEvents.RAVAGER_ROAR, 2.0f, 0.4f);
			case 44 -> {
				stage.sound(SoundEvents.AMETHYST_CLUSTER_BREAK, 3.0f, 0.5f);
				stage.sound(SoundEvents.GENERIC_EXPLODE.value(), 1.2f, 0.8f);
				stage.sparks(Blood.splinters(), 2.0, 1.8, 1.4, 160, 0.4);
				stage.shove(5.5, 1.0);
			}
			case 64 -> {
				stage.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.0f, 0.4f);
				stage.sound(SoundEvents.AMETHYST_CLUSTER_BREAK, 2.0f, 0.4f);
				stage.shove(6.5, 1.0);
			}
			case 66, 68 -> stage.sound(SoundEvents.AMETHYST_CLUSTER_BREAK, 2.0f, 0.5f);
			default -> {}
		}
	}, (stage, t) -> {
		if (THROBS.contains(t)) {
			stage.sound(SoundEvents.WARDEN_HEARTBEAT, 3.0f, 0.6f + t * 0.01f);
			stage.sound(SoundEvents.AMETHYST_CLUSTER_HIT, 2.0f, 0.4f + t * 0.01f);
			stage.sparks(Blood.RED, 3.5, 1.0, 1.0, 10 + t / 3, 0.0);
		}
		switch (t) {
			case 22 -> {
				stage.sound(SoundEvents.ANVIL_LAND, 1.2f, 0.4f);
				stage.dust(2.2, 20);
			}
			case 26 -> stage.sound(SoundEvents.CHAIN_FALL, 2.0f, 0.5f);
			case 40, 45, 50, 54, 58, 62 -> stage.sound(SoundEvents.AMETHYST_BLOCK_PLACE, 2.0f, 0.4f + t * 0.008f);
			case 74 -> {
				stage.sound(SoundEvents.AMETHYST_CLUSTER_BREAK, 3.0f, 0.4f);
				stage.sound(SoundEvents.GENERIC_EXPLODE.value(), 2.0f, 0.7f);
				stage.sparks(ParticleTypes.EXPLOSION, 2.0, 1.0, 1.0, 5, 0.0);
				stage.sparks(Blood.splinters(), 2.0, 1.4, 1.8, 220, 0.5);
				stage.sparks(Blood.RED, 2.0, 2.0, 1.6, 90, 0.0);
				stage.shove(5.0, 0.8);
			}
			case 78 -> stage.sound(SoundEvents.SOUL_ESCAPE.value(), 3.0f, 0.5f);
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
			if (t % 6 == 0) {
				stage.sound(SoundEvents.DEEPSLATE_BRICKS_BREAK, 1.5f, 0.5f);
			}
		}
		switch (t) {
			case 1 -> stage.sound(SoundEvents.BEACON_AMBIENT, 2.0f, 0.5f);
			case 20, 34, 46 -> stage.sound(SoundEvents.WARDEN_HEARTBEAT, 3.0f, 0.5f);
			case 56 -> {
				stage.sound(SoundEvents.FIRECHARGE_USE, 2.5f, 0.5f);
				stage.sound(SoundEvents.BEACON_ACTIVATE, 2.0f, 0.5f);
				stage.sparks(ParticleTypes.SOUL_FIRE_FLAME, 5.4, 0.9, 0.6, 60, 0.12);
			}
			case 73 -> {
				stage.sound(SoundEvents.RAVAGER_ROAR, 2.0f, 0.4f);
				stage.sound(SoundEvents.WITHER_SPAWN, 0.8f, 0.7f);
				stage.quake(4.5, ParticleTypes.SOUL_FIRE_FLAME);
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
			case 2 -> stage.sound(SoundEvents.WITHER_HURT, 2.0f, 0.5f);
			case 20 -> {
				stage.sound(SoundEvents.ANVIL_LAND, 1.5f, 0.5f);
				stage.dust(2.4, 24);
			}
			case 36 -> stage.sound(SoundEvents.BEACON_AMBIENT, 2.0f, 0.5f);
			case 54 -> {
				stage.sound(SoundEvents.BEACON_DEACTIVATE, 2.0f, 0.5f);
				stage.sound(SoundEvents.FIRE_EXTINGUISH, 1.5f, 0.6f);
				stage.sparks(ParticleTypes.LARGE_SMOKE, 5.0, 0.6, 0.4, 20, 0.02);
			}
			case 60, 68, 76, 84 -> stage.sound(SoundEvents.SOUL_ESCAPE.value(), 2.5f, 0.4f + t * 0.006f);
			case 97 -> {
				stage.sound(SoundEvents.BEACON_POWER_SELECT, 2.0f, 0.6f);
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
			if (t % 8 == 1) {
				stage.sound(SoundEvents.SAND_BREAK, 2.0f, 0.5f);
			}
		}
		switch (t) {
			case 1 -> stage.sound(SoundEvents.WARDEN_EMERGE, 1.5f, 0.8f);
			case 36 -> {
				stage.sound(SoundEvents.RAVAGER_ROAR, 1.0f, 0.5f);
				stage.quake(3.0, ParticleTypes.POOF);
			}
			case 54 -> stage.sound(SoundEvents.ENDER_DRAGON_FLAP, 3.0f, 0.5f);
			case 66 -> {
				stage.sound(SoundEvents.BELL_BLOCK, 3.0f, 0.6f);
				stage.sound(SoundEvents.RAVAGER_ROAR, 2.0f, 0.8f);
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
			case 2 -> stage.sound(SoundEvents.RAVAGER_HURT, 2.0f, 0.5f);
			case 18, 24, 30, 36 -> stage.sound(SoundEvents.STONE_BREAK, 2.0f, 0.6f);
			case 50, 54 -> stage.sound(SoundEvents.ANVIL_LAND, 0.8f, 1.2f);
			case 60 -> stage.sound(SoundEvents.SAND_BREAK, 3.0f, 0.4f);
			case 100 -> {
				stage.sound("monster.boss.passing", 1.0f);
				stage.sparks(ParticleTypes.WAX_ON, 1.4, 0.8, 0.8, 60, 5.0);
			}
			default -> {
				if (t > 62 && t % 2 == 0) {
					stage.dust(2.2, 10);
					stage.sparks(ParticleTypes.WHITE_ASH, 1.4, 1.2, 0.8, 8, 0.02);
					if (t % 6 == 0) {
						stage.sound(SoundEvents.SAND_FALL, 2.0f, 0.7f);
					}
				}
			}
		}
	});

	/** Four lights circle where nothing is; it forms out of the mist between them and raises its lantern. In the end it goes back to mist. */
	static final BossScene SOVEREIGN = new BossScene(100, 108, (stage, t) -> {
		if (t < 52 && t % 3 == 0) {
			stage.sparks(ParticleTypes.CLOUD, 1.0, 2.4, 1.4, 10, 0.02);
		}
		switch (t) {
			case 1 -> stage.sound(SoundEvents.AMBIENT_CAVE.value(), 2.0f, 0.7f);
			case 5, 10, 15, 20 -> stage.sound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.5f, 0.6f + t * 0.03f);
			case 36 -> stage.sound(SoundEvents.ILLUSIONER_PREPARE_MIRROR, 3.0f, 0.5f);
			case 56 -> stage.sound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 3.0f, 0.5f);
			case 76 -> {
				stage.sound(SoundEvents.BELL_RESONATE, 3.0f, 0.6f);
				stage.sparks(ParticleTypes.FLAME, 4.6, 1.0, 0.6, 50, 0.12);
				stage.shove(6.0, 0.8);
			}
			default -> {
			}
		}
	}, (stage, t) -> {
		switch (t) {
			case 2 -> stage.sound(SoundEvents.ILLUSIONER_HURT, 2.0f, 0.5f);
			case 28, 33, 38, 43 -> stage.sound(SoundEvents.FIRE_EXTINGUISH, 1.2f, 1.2f);
			case 58 -> stage.sound(SoundEvents.AMETHYST_BLOCK_BREAK, 2.0f, 0.5f);
			case 82 -> stage.sound(SoundEvents.ANVIL_LAND, 0.6f, 1.4f);
			case 100 -> {
				stage.sound(SoundEvents.SOUL_ESCAPE.value(), 3.0f, 0.5f);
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

		void sound(SoundEvent sound, float volume, float pitch) {
			level.playSound(null, boss.getX(), boss.getY() + 1.0, boss.getZ(), sound, boss.getSoundSource(), volume, pitch);
		}

		void sound(String own, float pitch) {
			sound(ModSounds.get(own), 2.5f, pitch);
		}

		/** Particles around the point {@code up} blocks above its feet, spread {@code wide} to the sides and {@code high} up and down. */
		void sparks(ParticleOptions particle, double up, double wide, double high, int count, double speed) {
			level.sendParticles(particle, boss.getX(), boss.getY() + up, boss.getZ(), count, wide, high, wide, speed);
		}

		void lightning() {
			sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 1.5f, 1.2f);
			sound(SoundEvents.LIGHTNING_BOLT_IMPACT, 1.5f, 1.0f);
			Sparks.bolt(level, boss.position().add(0.0, 11.0, 0.0), boss.position());
		}

		/** A small stroke of lightning beside him: the model shows it, here it is heard. */
		void crackle(double side, double ahead) {
			sound(SoundEvents.LIGHTNING_BOLT_IMPACT, 1.0f, 1.5f);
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

		void quake(double radius, ParticleOptions particle) {
			sound(SoundEvents.GENERIC_EXPLODE.value(), 1.2f, 0.6f);
			shake(radius, particle);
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
