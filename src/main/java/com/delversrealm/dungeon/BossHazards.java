package com.delversrealm.dungeon;

import com.delversrealm.block.DungeonTrapBlock;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonLayout.Room;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * The floor of the boss chamber as an enemy: some of it lights up, and a moment later spikes or flames come out of
 * exactly those blocks. The real floor is put back every time.
 */
final class BossHazards {
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_ON_PLACE;
	static final int WARNING = 30;
	private static final int ACTIVE = 20;
	private static final int[] PAUSE = {0, 130, 110, 70};
	private static final double RADIUS = 1.9;

	private final ServerLevel level;
	private final Room room;
	private final BlockPos centre;
	private final DungeonTheme theme;
	/** The floor as it was, for every block that is taken over right now. */
	private final Map<BlockPos, BlockState> floor = new HashMap<>();
	private int timer = 60;
	private boolean struck;
	private boolean lanes;
	private int attacks;

	BossHazards(ServerLevel level, Dungeon dungeon, Room room) {
		this.level = level;
		this.room = room;
		this.centre = dungeon.origin().offset(room.floor());
		this.theme = dungeon.layout().theme;
	}

	void tick(List<ServerPlayer> players, int phase, Entity boss) {
		timer -= DungeonFight.INTERVAL;
		if (timer > 0) {
			return;
		}
		if (floor.isEmpty()) {
			warn(players, phase);
			timer = WARNING;
		} else if (!struck) {
			strike(boss);
			timer = ACTIVE;
		} else {
			stop();
			timer = PAUSE[phase];
		}
	}

	private void warn(List<ServerPlayer> players, int phase) {
		struck = false;
		RandomSource random = level.getRandom();
		lanes = phase >= 3 && !lanes; // every other time in the last phase
		attacks++;
		if (theme == DungeonTheme.ABYSS && phase >= 2 && !lanes && attacks % 2 == 0) {
			// Rings around the middle, with safe rings of the same width between them.
			int shift = random.nextInt(6);
			for (int x = -room.hx(); x <= room.hx(); x++) {
				for (int z = -room.hz(); z <= room.hz(); z++) {
					if (Math.floorMod((int) Math.round(Math.hypot(x, z)) + shift, 6) < 3) {
						take(x, z);
					}
				}
			}
		} else if (lanes) {
			// Strips across the whole room, with safe strips of the same width between them.
			boolean alongX = random.nextBoolean();
			int shift = random.nextInt(6);
			for (int x = -room.hx(); x <= room.hx(); x++) {
				for (int z = -room.hz(); z <= room.hz(); z++) {
					if (Math.floorMod((alongX ? z : x) + shift, 6) < 3) {
						take(x, z);
					}
				}
			}
		} else {
			for (ServerPlayer player : players) {
				BlockPos at = player.blockPosition().subtract(centre);
				disc(at.getX(), at.getZ());
			}
			for (int i = 0; i < phase * 2; i++) {
				disc(random.nextInt(room.hx() * 2 + 1) - room.hx(), random.nextInt(room.hz() * 2 + 1) - room.hz());
			}
		}
		sound(SoundEvents.BELL_RESONATE, 1.4f);
	}

	private void disc(int cx, int cz) {
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				if (Math.hypot(x, z) <= RADIUS) {
					take(cx + x, cz + z);
				}
			}
		}
	}

	private void take(int x, int z) {
		BlockPos pos = centre.offset(x, -1, z);
		BlockState before = level.getBlockState(pos);
		if (!room.contains(x, z) || floor.containsKey(pos) || before.getBlock() instanceof DungeonTrapBlock || !before.isSolidRender()
				|| !level.getBlockState(pos.above()).isAir()) {
			return;
		}
		floor.put(pos, before);
		level.setBlock(pos, trap(theme == DungeonTheme.EMBER ? ModBlocks.FLAME_VENT : ModBlocks.RUNE_PLATE, 1), FLAGS);
	}

	private BlockState trap(Block block, int phase) {
		return block.defaultBlockState().setValue(DungeonTrapBlock.THEME, theme.ordinal()).setValue(DungeonTrapBlock.PHASE, phase);
	}

	private void strike(Entity boss) {
		struck = true;
		boolean fire = theme == DungeonTheme.EMBER;
		for (BlockPos pos : floor.keySet()) {
			// Somebody may have broken, and so disarmed, a block in time.
			if (DungeonTrapBlock.isArmed(level.getBlockState(pos))) {
				level.setBlock(pos, trap(fire ? ModBlocks.FLAME_VENT : ModBlocks.SPIKE_TRAP, 2), FLAGS);
				level.sendParticles(fire ? ParticleTypes.FLAME : theme == DungeonTheme.CRYSTAL ? ParticleTypes.END_ROD : theme == DungeonTheme.ABYSS ? ParticleTypes.SOUL_FIRE_FLAME
						: theme == DungeonTheme.OCEAN ? ParticleTypes.SPLASH : ParticleTypes.CRIT,
						pos.getX() + 0.5, pos.getY() + 1.7, pos.getZ() + 0.5, fire ? 8 : 2, 0.25, 0.6, 0.25, 0.02);
			}
		}
		AABB area = room.inside(centre.subtract(room.floor()));
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, e -> e.isAlive() && e != boss && e.getY() < centre.getY() + 1.2)) {
			BlockPos under = BlockPos.containing(e.getX(), centre.getY() - 1, e.getZ());
			if (!floor.containsKey(under) || !DungeonTrapBlock.isArmed(level.getBlockState(under))) {
				continue;
			}
			switch (theme) {
				case RUINS -> DungeonTrapBlock.hurt(level, e, DungeonTrapBlock.trapDamage(level), 8.0f);
				case CRYSTAL -> {
					DungeonTrapBlock.hurt(level, e, DungeonTrapBlock.trapDamage(level), 6.0f);
					e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 1));
				}
				case EMBER -> {
					DungeonTrapBlock.hurt(level, e, level.damageSources().inFire(), 5.0f);
					if (!e.fireImmune()) {
						e.igniteForSeconds(3.0f);
					}
				}
				case OCEAN -> {
					DungeonTrapBlock.hurt(level, e, DungeonTrapBlock.trapDamage(level), 7.0f);
					e.push(0.0, 0.5, 0.0);
					e.hurtMarked = true;
				}
				case ABYSS -> {
					DungeonTrapBlock.hurt(level, e, DungeonTrapBlock.trapDamage(level), 8.0f);
					e.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
				}
			}
		}
		sound(fire ? SoundEvents.BLAZE_SHOOT : SoundEvents.TRIDENT_HIT_GROUND, 0.7f);
	}

	private void sound(SoundEvent sound, float pitch) {
		level.playSound(null, centre, sound, SoundSource.BLOCKS, 2.0f, pitch);
	}

	/** Puts the real floor back. */
	void stop() {
		floor.forEach((pos, state) -> level.setBlock(pos, state, FLAGS));
		floor.clear();
	}

	/** After a crash in the middle of an attack nobody remembers the old floor; plain floor will do. */
	static void repair(ServerLevel level, Dungeon dungeon, Room room) {
		BlockPos centre = dungeon.origin().offset(room.floor());
		for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-room.hx(), -1, -room.hz()), centre.offset(room.hx(), -1, room.hz()))) {
			if (level.getBlockState(pos).getBlock() instanceof DungeonTrapBlock) {
				level.setBlock(pos, dungeon.layout().theme.floor(level.getRandom()).defaultBlockState(), FLAGS);
			}
		}
	}
}
