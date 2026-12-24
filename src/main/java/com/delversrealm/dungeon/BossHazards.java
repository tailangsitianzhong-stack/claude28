package com.delversrealm.dungeon;

import com.delversrealm.block.DungeonTrapBlock;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.enemy.Blood;
import com.delversrealm.item.ArmorEffects;
import com.delversrealm.enemy.Sparks;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The floor of the boss chamber as an enemy: some of it lights up, and a moment later spikes or flames come out of
 * exactly those blocks. The real floor is put back every time.
 */
final class BossHazards {
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_ON_PLACE;
	static final int WARNING = 30;
	/** The same when the boss gives the word: when he closes his hand it comes. */
	private static final int COMMANDED = 25;
	private static final int ACTIVE = 20;
	private static final int ANSWER = 25;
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
	/** In the storm: which squares of the floor were struck first; the others follow at once. */
	private int squares;
	private boolean answered;
	/** A great wave on its way across the room, or null. */
	private Wave wave;
	/** Crystals the boss let grow; they drain life until they are broken. */
	private final Set<BlockPos> leeches = new HashSet<>();

	BossHazards(ServerLevel level, Dungeon dungeon, Room room) {
		this.level = level;
		this.room = room;
		this.centre = dungeon.origin().offset(room.floor());
		this.theme = dungeon.layout().theme;
	}

	void tick(List<ServerPlayer> players, int phase, Entity boss) {
		boolean commanded = boss instanceof DungeonBoss lord && lord.commandsFloor();
		timer -= DungeonFight.INTERVAL;
		if (timer > 0) {
			return;
		}
		if (wave != null) {
			if (!wave.roll(boss)) {
				stop();
				timer = PAUSE[phase];
			}
		} else if (floor.isEmpty()) {
			boolean waveNext = (theme == DungeonTheme.OCEAN || theme == DungeonTheme.STORM) && phase >= 3 && !lanes;
			if (waveNext && boss instanceof DungeonBoss special && !special.leavesRoomForWave()) {
				return; // asks again in a moment
			}
			if (commanded && !((DungeonBoss) boss).raisesFloor()) {
				return;
			}
			warn(players, phase);
			timer = commanded ? COMMANDED : WARNING;
		} else if (!struck) {
			strike(boss);
			timer = ACTIVE;
		} else if (theme == DungeonTheme.STORM && lanes && !answered) {
			stop();
			answered = true;
			struck = false;
			checkers(squares + 1);
			sound(SoundEvents.BELL_RESONATE, 1.8f);
			timer = ANSWER;
		} else {
			stop();
			timer = commanded ? 0 : PAUSE[phase];
		}
	}

	/** Lets crystals grow when the boss asks for them, one for each phase, and clears away the broken ones. */
	void crystals(List<ServerPlayer> players, int phase, Entity boss) {
		leeches.removeIf(pos -> {
			BlockState state = level.getBlockState(pos);
			if (DungeonTrapBlock.isArmed(state)) {
				return false;
			}
			if (state.is(ModBlocks.LEECH_CRYSTAL)) {
				remove(pos);
			}
			return true;
		});
		if (!(boss instanceof DungeonBoss special) || !special.growsCrystals()) {
			return;
		}
		RandomSource random = level.getRandom();
		for (int tries = 0; tries < 60 && leeches.size() < phase; tries++) {
			int x = random.nextInt(room.hx() * 2 + 1) - room.hx();
			int z = random.nextInt(room.hz() * 2 + 1) - room.hz();
			BlockPos pos = centre.offset(x, 0, z);
			Vec3 at = Vec3.atBottomCenterOf(pos);
			if (!room.contains(x, z) || !level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir() || floor.containsKey(pos.below())
					|| !level.getBlockState(pos.below()).isSolidRender() || boss.distanceToSqr(at) < 16.0
					|| leeches.stream().anyMatch(other -> other.distSqr(pos) < 25.0) || players.stream().anyMatch(p -> p.distanceToSqr(at) < 6.0)
					|| !level.noCollision(new AABB(pos))) {
				continue;
			}
			level.setBlock(pos, ModBlocks.LEECH_CRYSTAL.defaultBlockState().setValue(DungeonTrapBlock.THEME, theme.ordinal()), Block.UPDATE_ALL);
			leeches.add(pos);
			splinter(pos);
		}
	}

	private void remove(BlockPos pos) {
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		splinter(pos);
	}

	private void splinter(BlockPos pos) {
		level.sendParticles(Blood.splinters(), pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 30, 0.3, 0.4, 0.3, 0.1);
		level.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 1.5f, 0.6f);
	}

	/** Every other square of three by three. */
	private void checkers(int which) {
		squares = which;
		for (int x = -room.hx(); x <= room.hx(); x++) {
			for (int z = -room.hz(); z <= room.hz(); z++) {
				if (Math.floorMod(Math.floorDiv(x + 1, 3) + Math.floorDiv(z + 1, 3) + which, 2) == 0) {
					take(x, z);
				}
			}
		}
	}

	/** Whether a great wave, or lightning on all of the floor, is announced or on its way. */
	boolean hasWave() {
		return wave != null || theme == DungeonTheme.STORM && lanes && !floor.isEmpty();
	}

	private void warn(List<ServerPlayer> players, int phase) {
		struck = false;
		RandomSource random = level.getRandom();
		lanes = phase >= 3 && !lanes; // every other time in the last phase
		attacks++;
		if ((theme == DungeonTheme.ABYSS || theme == DungeonTheme.BLOOD) && phase >= 2 && !lanes && attacks % 2 == 0) {
			// Rings around the middle, with safe rings of the same width between them.
			int shift = random.nextInt(6);
			for (int x = -room.hx(); x <= room.hx(); x++) {
				for (int z = -room.hz(); z <= room.hz(); z++) {
					if (Math.floorMod((int) Math.round(Math.hypot(x, z)) + shift, 6) < 3) {
						take(x, z);
					}
				}
			}
		} else if (lanes && theme == DungeonTheme.OCEAN) {
			wave = new Wave(random);
		} else if (lanes && theme == DungeonTheme.STORM) {
			answered = false;
			checkers(random.nextInt(2));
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
		level.setBlock(pos, trap(theme == DungeonTheme.EMBER ? ModBlocks.FLAME_VENT : theme == DungeonTheme.STORM ? ModBlocks.BOLT_PLATE
				: theme == DungeonTheme.BLOOD ? ModBlocks.BLOOD_SPIKES : ModBlocks.RUNE_PLATE, 1), FLAGS);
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
				level.setBlock(pos, trap(fire ? ModBlocks.FLAME_VENT : theme == DungeonTheme.OCEAN ? ModBlocks.GEYSER_VENT : theme == DungeonTheme.STORM ? ModBlocks.BOLT_PLATE
						: theme == DungeonTheme.BLOOD ? ModBlocks.BLOOD_SPIKES : ModBlocks.SPIKE_TRAP, 2), FLAGS);
				if (theme == DungeonTheme.STORM) {
					if (level.getRandom().nextInt(6) == 0) {
						Sparks.strike(level, Vec3.upFromBottomCenterOf(pos, 1.0));
					}
					continue;
				}
				if (theme == DungeonTheme.OCEAN) {
					DungeonTrapBlock.Geyser.column(level, Vec3.upFromBottomCenterOf(pos, 1.0));
					continue;
				}
				level.sendParticles(fire ? ParticleTypes.FLAME : theme == DungeonTheme.CRYSTAL ? ParticleTypes.END_ROD : theme == DungeonTheme.ABYSS ? ParticleTypes.SOUL_FIRE_FLAME
						: theme == DungeonTheme.BLOOD ? Blood.RED
						: ParticleTypes.CRIT,
						pos.getX() + 0.5, pos.getY() + 1.7, pos.getZ() + 0.5, fire ? 8 : 2, 0.25, 0.6, 0.25, 0.02);
			}
		}
		for (LivingEntity e : standing(boss, 1.2)) {
			BlockPos under = under(e);
			if (!floor.containsKey(under) || !DungeonTrapBlock.isArmed(level.getBlockState(under))) {
				continue;
			}
			switch (theme) {
				case CRYSTAL -> {
					DungeonTrapBlock.strike(level, e, DungeonTrapBlock.trapDamage(level), 6.0f);
					e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 1));
				}
				case EMBER -> {
					DungeonTrapBlock.strike(level, e, level.damageSources().inFire(), 5.0f);
					if (!e.fireImmune()) {
						e.igniteForSeconds(3.0f);
					}
				}
				case OCEAN -> {
					DungeonTrapBlock.strike(level, e, DungeonTrapBlock.trapDamage(level), 7.0f);
					DungeonTrapBlock.Geyser.lift(e, 0.8);
				}
				case ABYSS -> {
					DungeonTrapBlock.strike(level, e, DungeonTrapBlock.trapDamage(level), 8.0f);
					e.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
				}
				default -> DungeonTrapBlock.strike(level, e, DungeonTrapBlock.trapDamage(level), 8.0f);
			}
		}
		sound(fire ? SoundEvents.BLAZE_SHOOT : theme == DungeonTheme.OCEAN ? SoundEvents.PLAYER_SPLASH_HIGH_SPEED : theme == DungeonTheme.STORM ? SoundEvents.LIGHTNING_BOLT_IMPACT
				: theme == DungeonTheme.BLOOD ? SoundEvents.AMETHYST_CLUSTER_BREAK : SoundEvents.TRIDENT_HIT_GROUND, 0.7f);
	}

	/** Everybody but the boss who is less than {@code height} blocks above the floor. */
	private List<LivingEntity> standing(Entity boss, double height) {
		return level.getEntitiesOfClass(LivingEntity.class, room.inside(centre.subtract(room.floor())), e -> e.isAlive() && e != boss && !DungeonTrapBlock.spares(e) && e.getY() < centre.getY() + height);
	}

	private BlockPos under(Entity e) {
		return BlockPos.containing(e.getX(), centre.getY() - 1, e.getZ());
	}

	/** Rolls from one wall to the other, except along two lanes that stay calm. All it will pass over glows beforehand. */
	private final class Wave {
		private static final int GAP = 4;
		private static final int THICK = 2;
		/** It passes below whoever is this high up: most of a jump. */
		private static final double JUMPED = 0.4;
		private final Direction to;
		private final int reach;
		private int row;

		Wave(RandomSource random) {
			to = Direction.from2DDataValue(random.nextInt(4));
			reach = room.reach(to);
			int width = room.reach(to.getClockWise());
			int first = random.nextInt(width - GAP) - width; // one lane in each half
			int second = random.nextInt(width - GAP) + 1;
			for (int x = -room.hx(); x <= room.hx(); x++) {
				for (int z = -room.hz(); z <= room.hz(); z++) {
					int across = to.getAxis() == Direction.Axis.X ? z : x;
					if ((across < first || across >= first + GAP) && (across < second || across >= second + GAP)) {
						take(x, z);
					}
				}
			}
		}

		/** Rows from the wall it comes from. */
		private int row(BlockPos pos) {
			return (pos.getX() - centre.getX()) * to.getStepX() + (pos.getZ() - centre.getZ()) * to.getStepZ() + reach;
		}

		/** The next step; false when it has arrived. */
		boolean roll(Entity boss) {
			struck = true;
			if (row == 0) {
				sound(SoundEvents.TRIDENT_RIPTIDE_3.value(), 0.5f);
			} else if (row % 6 == 0) {
				sound(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.6f);
			}
			floor.entrySet().removeIf(e -> {
				boolean over = row(e.getKey()) < row;
				if (over) {
					level.setBlock(e.getKey(), e.getValue(), FLAGS);
				}
				return over;
			});
			for (BlockPos pos : floor.keySet()) {
				if (row(pos) < row + THICK && DungeonTrapBlock.isArmed(level.getBlockState(pos))) {
					level.setBlock(pos, trap(ModBlocks.GEYSER_VENT, 2), FLAGS);
					DungeonTrapBlock.Geyser.column(level, Vec3.upFromBottomCenterOf(pos, 1.0));
				}
			}
			for (LivingEntity e : standing(boss, JUMPED)) {
				BlockPos under = under(e);
				if (floor.containsKey(under) && row(under) < row + THICK && DungeonTrapBlock.isArmed(level.getBlockState(under))) {
					DungeonTrapBlock.strike(level, e, DungeonTrapBlock.trapDamage(level), 8.0f);
					DungeonTrapBlock.Geyser.lift(e, 0.5);
					double push = 0.9 * (1.0 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)) * ArmorEffects.drift(e);
					e.push(to.getStepX() * push, 0.0, to.getStepZ() * push);
				}
			}
			row += THICK;
			return row <= reach * 2 + THICK;
		}
	}

	private void sound(SoundEvent sound, float pitch) {
		level.playSound(null, centre, sound, SoundSource.BLOCKS, 2.0f, pitch);
	}

	/** Puts the real floor back. */
	void stop() {
		floor.forEach((pos, state) -> level.setBlock(pos, state, FLAGS));
		floor.clear();
		wave = null;
	}

	/** When the fight is over, whoever won. */
	void end() {
		stop();
		leeches.stream().filter(pos -> level.getBlockState(pos).is(ModBlocks.LEECH_CRYSTAL)).forEach(this::remove);
		leeches.clear();
	}

	/** After a crash in the middle of an attack nobody remembers the old floor; plain floor will do. */
	static void repair(ServerLevel level, Dungeon dungeon, Room room) {
		BlockPos centre = dungeon.origin().offset(room.floor());
		for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-room.hx(), -1, -room.hz()), centre.offset(room.hx(), -1, room.hz()))) {
			if (level.getBlockState(pos).getBlock() instanceof DungeonTrapBlock) {
				level.setBlock(pos, dungeon.layout().theme.floor(level.getRandom()).defaultBlockState(), FLAGS);
			}
			if (level.getBlockState(pos.above()).is(ModBlocks.LEECH_CRYSTAL)) {
				level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), FLAGS);
			}
		}
	}
}
