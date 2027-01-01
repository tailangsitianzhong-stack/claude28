package com.babyoil;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

/** It goes from one mob to the next, and the world with it. The young are left alone. */
public final class Plague {
	private static final int[] STAGES = {1, 6, 14};
	/** So many cured, and the golem comes. */
	private static final int ENOUGH = 10;
	private static final int BEGINS = 12000, CLEAN = 1200;

	private Plague() {
	}

	// ---- one being

	public static boolean may(LivingEntity one) {
		return one.isAlive() && one instanceof Mob && !one.isBaby() && !(one instanceof EnderDragon || one instanceof WitherBoss || one instanceof OilGolem);
	}

	public static boolean turn(LivingEntity one) {
		Turned.State state = Turned.of(one).babyoil$state();
		if (!(one.level() instanceof ServerLevel level) || state.turned || level.getGameTime() < state.clean || !may(one)) {
			return false;
		}
		state.turned = true;
		state.ready = level.getGameTime() + 60;
		if (one instanceof Mob mob) {
			mob.setTarget(null);
		}
		level.playSound(null, one.getX(), one.getY(), one.getZ(), SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 1, 0.6F);
		Oil.drops(level, one.position().add(0, one.getBbHeight() * 0.6, 0), 20, one.getBbWidth() * 0.3);
		PlagueData data = PlagueData.of(level);
		if (!data.on) {
			data.on = true;
			data.over = false;
			data.stage = Math.max(1, data.stage);
			data.setDirty();
		}
		return true;
	}

	public static boolean cure(LivingEntity one) {
		Turned.State state = Turned.of(one).babyoil$state();
		if (!(one.level() instanceof ServerLevel level) || !state.turned) {
			return false;
		}
		state.turned = false;
		state.clean = level.getGameTime() + CLEAN;
		state.wants = null;
		state.sells = null;
		if (one instanceof net.minecraft.world.entity.npc.villager.AbstractVillager villager && villager.getTradingPlayer() instanceof ServerPlayer customer) {
			customer.closeContainer();
		}
		level.playSound(null, one.getX(), one.getY(), one.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.5F, 1.2F);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, one.getX(), one.getY() + one.getBbHeight() * 0.7, one.getZ(), 12, one.getBbWidth() * 0.5, one.getBbHeight() * 0.3, one.getBbWidth() * 0.5, 0);
		if (one instanceof Mob) {
			PlagueData data = PlagueData.of(level);
			data.cured++;
			data.setDirty();
		}
		return true;
	}

	/** In every tick of its life, on the server. */
	public static void live(LivingEntity one, ServerLevel level) {
		Turned its = Turned.of(one);
		Turned.State state = its.babyoil$state();
		int shade = its.babyoil$shade();
		if (one.tickCount % 2 == 0 && shade != (state.turned ? Turned.FULL : 0)) {
			News.shade(level, one, shade + (state.turned ? 1 : -1));
			if (shade + 1 == 10 && state.turned) { // the skull is there
				level.playSound(null, one.getX(), one.getY(), one.getZ(), SoundEvents.SKELETON_AMBIENT, SoundSource.HOSTILE, 0.8F, 0.6F);
			}
		}
		if (!state.turned || shade < Turned.FULL || !(one instanceof Mob mob) || mob.isNoAi()) {
			return;
		}
		PlagueData data = PlagueData.of(level);
		long now = level.getGameTime();
		if ((now + one.getId()) % 10 == 0 && now >= state.ready && data.speed > 0) {
			double wide = state.fenced ? 4.5 : 0.7;
			for (Mob other : level.getEntitiesOfClass(Mob.class, one.getBoundingBox().inflate(wide, 0.3, wide))) {
				if (turn(other)) {
					if (other.distanceTo(one) > 2) { // one sees where it came from
						Vec3 to = other.position().subtract(one.position());
						for (double way = 0.1; way < 1; way += 0.12) {
							Oil.drops(level, one.position().add(to.scale(way)).add(0, 0.8 + 1.2 * way * (1 - way) * 4, 0), 3, 0.05);
						}
					}
					state.ready = now + (long) ((80 + one.getRandom().nextInt(120)) / data.speed);
					state.wants = null;
					break;
				}
			}
		}
		Village.live(mob, level, data, state);
	}

	// ---- the world

	public static void tick(ServerLevel level) {
		PlagueData data = PlagueData.of(level);
		List<ServerPlayer> players = level.players();
		boolean first = level == level.getServer().overworld();
		if (first && data.wave != null && data.wave.tick()) {
			data.wave = null;
		}
		if (first && data.last != null && --data.lastIn <= 0) { // nothing tells him
			ServerPlayer winner = level.getServer().getPlayerList().getPlayer(data.last);
			data.last = null;
			if (winner != null) {
				Turned.of(winner).babyoil$state().turned = true;
			}
		}
		if (level.getGameTime() % 20 == 0) {
			for (ServerPlayer player : players) {
				News.stage(player, data.stage);
			}
		}
		if (players.isEmpty() || data.speed <= 0) {
			return;
		}
		RandomSource random = level.getRandom();
		if (!data.on) {
			if (first && data.natural && !data.over && level.getGameTime() > BEGINS && level.getGameTime() % 100 == 0) {
				begin(level, players.get(random.nextInt(players.size())), true);
			}
			return;
		}
		if (first && level.getGameTime() % 40 == 0) {
			int all = count(level);
			while (data.stage < STAGES.length && all >= STAGES[data.stage]) {
				data.stage++;
				data.setDirty();
			}
		}
		if (first) {
			stares(level, data, players, random);
			golem(level, data, players, random);
		}
		if (data.stage >= 3 && level.dimensionType().hasSkyLight()) {
			weather(level, data, random);
			for (ServerPlayer player : players) {
				if (!player.isSpectator()) {
					outside(level, player, random);
				}
			}
		}
	}

	/** The first one: a cow, somewhere near him, where he does not look. */
	static boolean begin(ServerLevel level, ServerPlayer player, boolean hidden) {
		List<Animal> near = level.getEntitiesOfClass(Animal.class, player.getBoundingBox().inflate(56, 24, 56), a -> may(a) && !(hidden && Stalker.seen(a, level)));
		if (near.isEmpty()) {
			return false;
		}
		near.sort(java.util.Comparator.comparingDouble(a -> (a instanceof Cow ? 0 : 10000) + Math.abs(a.distanceTo(player) - 14)));
		return turn(near.getFirst());
	}

	private static int count(ServerLevel level) {
		int all = 0;
		for (Entity one : level.getAllEntities()) {
			if (one instanceof Mob mob && Turned.of(mob).babyoil$state().turned) {
				all++;
			}
		}
		return all;
	}

	/** Once in a while, by day, all of them stop and look at him. */
	private static void stares(ServerLevel level, PlagueData data, List<ServerPlayer> players, RandomSource random) {
		long now = level.getGameTime();
		if (data.stage < 2 || now % 20 != 0 || now < data.staresNext || level.isDarkOutside()) {
			return;
		}
		for (ServerPlayer player : players) {
			if (!player.isSpectator() && turnedNear(level, player, 20).size() >= 5) {
				stare(level, data, player, 80);
				data.staresNext = now + 1200 + random.nextInt(1200);
				return;
			}
		}
	}

	static void stare(ServerLevel level, PlagueData data, ServerPlayer player, int ticks) {
		data.staresUntil = level.getGameTime() + ticks;
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDERMAN_STARE, SoundSource.HOSTILE, 0.35F, 0.5F);
	}

	static List<Mob> turnedNear(ServerLevel level, Entity where, double far) {
		return level.getEntitiesOfClass(Mob.class, where.getBoundingBox().inflate(far, 12, far), m -> Turned.of(m).babyoil$state().turned);
	}

	private static void weather(ServerLevel level, PlagueData data, RandomSource random) {
		long now = level.getGameTime();
		if (data.rains == 0) {
			data.rains = now + 600 + random.nextInt(1200);
		} else if (now > data.rains) {
			data.rains = now + 9000 + random.nextInt(9000);
			if (!level.isRaining()) {
				level.getServer().setWeatherParameters(0, 2400, true, false);
			}
		}
	}

	/** Around him: what falls stays on the floor, and the water turns from where it has begun. */
	private static void outside(ServerLevel level, ServerPlayer player, RandomSource random) {
		for (int i = 0; i < 7; i++) {
			int x = player.getBlockX() + random.nextInt(49) - 24, z = player.getBlockZ() + random.nextInt(49) - 24;
			if (!level.hasChunk(x >> 4, z >> 4)) {
				continue;
			}
			BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z));
			BlockState below = level.getBlockState(top.below());
			if (below.getFluidState().isSourceOfType(Fluids.WATER) && below.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) {
				boolean beside = false;
				for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
					beside |= level.getBlockState(top.below().relative(side)).is(BabyOil.POOL);
				}
				if (beside || random.nextInt(90) == 0) {
					level.setBlock(top.below(), BabyOil.POOL.defaultBlockState(), Block.UPDATE_ALL);
				}
			} else if (i == 0 && level.isRaining() && level.getBiome(top).value().getPrecipitationAt(top, level.getSeaLevel()) == Biome.Precipitation.RAIN) {
				PuddleBlock.pour(level, top);
			}
		}
	}

	private static void golem(ServerLevel level, PlagueData data, List<ServerPlayer> players, RandomSource random) {
		if (data.boss || data.over) {
			return;
		}
		if (data.bossComes < 0) {
			if (data.stage >= 3 && data.cured >= ENOUGH) {
				data.bossComes = 100;
			}
		} else if (--data.bossComes <= 0) {
			data.bossComes = golem(level, players.get(random.nextInt(players.size()))) ? -1 : 60;
		}
	}

	/** It comes up out of the floor, ten to sixteen blocks from him. */
	static boolean golem(ServerLevel level, ServerPlayer player) {
		RandomSource random = level.getRandom();
		for (int i = 0; i < 40; i++) {
			// before him first, later anywhere
			double way = Math.toRadians(player.getYRot() + 90 + (random.nextDouble() - 0.5) * (40 + 10 * i)), far = 10 + 6 * random.nextDouble();
			BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(player.getX() + Math.cos(way) * far, 0, player.getZ() + Math.sin(way) * far));
			if (Math.abs(at.getY() - player.getY()) > 6 || !level.getBlockState(at.below()).getFluidState().isEmpty() || !level.noCollision(BabyOil.GOLEM.getSpawnAABB(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5))) {
				continue;
			}
			OilGolem golem = BabyOil.GOLEM.create(level, EntitySpawnReason.EVENT);
			golem.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, (float) Math.toDegrees(Math.atan2(player.getZ() - at.getZ(), player.getX() - at.getX())) - 90, 0);
			golem.setYHeadRot(golem.getYRot());
			golem.setYBodyRot(golem.getYRot());
			golem.setPersistenceRequired();
			level.addFreshEntity(golem);
			return true;
		}
		return false;
	}

	/** The golem is dead: from there the colours come back. */
	static void ends(ServerLevel level, Vec3 from, @org.jspecify.annotations.Nullable Player winner) {
		PlagueData data = PlagueData.of(level);
		data.on = data.boss = false;
		data.over = true;
		data.stage = data.cured = 0;
		data.bossComes = -1;
		data.rains = 0;
		data.staresUntil = 0;
		data.wave = new Wave(level, from, 96);
		if (winner != null) {
			data.last = winner.getUUID();
			data.lastIn = 300;
		}
		level.getServer().setWeatherParameters(12000, 0, false, false);
		data.setDirty();
	}

	/** For Wave. */
	static List<LivingEntity> between(ServerLevel level, Vec3 from, double far) {
		List<LivingEntity> all = new ArrayList<>();
		for (Entity one : level.getAllEntities()) {
			if (one instanceof LivingEntity living && Turned.of(living).babyoil$state().turned) {
				double d = Math.hypot(one.getX() - from.x, one.getZ() - from.z);
				if (d < far) {
					all.add(living);
				}
			}
		}
		return all;
	}
}
