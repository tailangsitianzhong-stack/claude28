package com.delversrealm.dungeon;

import com.delversrealm.DelversRealm;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.sound.ModSounds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Where the king under the throne is sealed: a chamber with a pit he looks out of, and far below it a cavern in which there is
 * room for all of him. Between them is nothing, so that whoever stands in the chamber when its floor breaks falls into the cavern.
 * <p>All is measured from the middle of the cavern: x to the side, z from the way in (less) to the king (more), y from the ground.
 * It lies in the piece of the world of its dungeon, far away from the rooms.
 */
public final class Hollow {
	public static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME, DelversRealm.id("hollow"));
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_ON_PLACE;

	/** How far from the first room of the dungeon, and how high the ground of the cavern is. */
	private static final int AWAY = 800;
	private static final int GROUND = 24;
	/** Of the cavern, and how high its walls go up before they bend. */
	public static final int RADIUS = 45;
	private static final int WALL = 38;
	private static final int DOME = 30;
	/** The floor of the chamber, above the ground of the cavern, and how high the chamber is. */
	public static final int CHAMBER = 162;
	public static final int HEIGHT = 31;
	/** The chamber reaches so far to either side, and from here to there. */
	public static final int SIDE = 22;
	public static final int BACK = -20;
	public static final int FRONT = 39;
	/** The pit: so far to either side, and from there to the wall; behind the axis of the king, {@link #KING}, from one wall to the other, as he leans back there. */
	public static final int PIT_SIDE = 13;
	public static final int PIT = 12;
	public static final int KING = 17;
	/** Where he stands in the cavern. */
	public static final int TITAN = 22;
	/** Everything lies in whole chunks around the middle, so many to every side. */
	private static final int CHUNKS = 3;
	private static final int EXTENT = 48;
	private static final int COLUMNS = (2 * EXTENT) * (2 * EXTENT);
	private static final int PER_TICK = 320;

	private final ServerLevel level;
	private final BlockPos middle;

	public Hollow(ServerLevel level, BlockPos origin) {
		this.level = level;
		this.middle = middle(origin);
	}

	public static BlockPos middle(BlockPos origin) {
		return origin.offset(0, GROUND, AWAY);
	}

	public BlockPos at(int x, int y, int z) {
		return middle.offset(x, y, z);
	}

	/** That point in the world. */
	public Vec3 point(double x, double y, double z) {
		return Vec3.atBottomCenterOf(middle).add(x, y, z);
	}

	/** Where one comes in. */
	public Vec3 arrival() {
		return point(0.0, CHAMBER, BACK + 3);
	}

	/** All of it. */
	public AABB bounds() {
		return bounds(middle);
	}

	static AABB bounds(BlockPos middle) {
		return new AABB(middle).inflate(EXTENT, 0.0, EXTENT).expandTowards(0.0, CHAMBER + HEIGHT + 2, 0.0).expandTowards(0.0, -GROUND, 0.0);
	}

	/** Whether that place is above the chamber's floor, not below it. */
	public boolean inChamber(Vec3 at) {
		return at.y > middle.getY() + CHAMBER - 1.0;
	}

	/** How high the cavern is at that distance from its middle. */
	static int ceiling(double r) {
		double share = Math.min(r / (RADIUS + 1.5), 1.0);
		return WALL + (int) Math.round(DOME * Math.sqrt(1.0 - share * share));
	}

	/** Whether that column belongs to the open inside of the chamber, and of the shaft below it. */
	static boolean inShaft(int x, int z) {
		return Math.abs(x) <= SIDE && z >= BACK && z <= FRONT;
	}

	public static boolean inPit(int x, int z) {
		return z <= FRONT && (Math.abs(x) <= PIT_SIDE && z >= PIT || Math.abs(x) <= SIDE && z > KING + 2);
	}

	/** Whether the chamber has a floor there. */
	static boolean isFloor(int x, int z) {
		return inShaft(x, z) && !inPit(x, z);
	}

	// ---------------------------------------------------------------- building

	/** Builds one part after the other; {@link #step} says when it is done. */
	public final class Work {
		private int next;

		/** One tick's share of it. */
		public boolean step() {
			if (next == 0) {
				biome();
			}
			for (int i = 0; i < PER_TICK && next < COLUMNS; i++, next++) {
				column(next % (2 * EXTENT) - EXTENT, next / (2 * EXTENT) - EXTENT);
			}
			if (next < COLUMNS) {
				return false;
			}
			ribs();
			return true;
		}
	}

	/** Makes the air clear enough to see from one side of it to the other. */
	private void biome() {
		Holder<Biome> biome = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(BIOME);
		List<ChunkAccess> chunks = new ArrayList<>();
		for (int i = 0; i < chunks(); i++) {
			LevelChunk chunk = chunk(i);
			chunk.fillBiomesFromNoise((x, y, z, sampler) -> biome, level.getChunkSource().randomState().sampler());
			chunk.markUnsaved();
			chunks.add(chunk);
		}
		level.getChunkSource().chunkMap.resendBiomesForChunks(chunks);
	}

	private static int chunks() {
		return 4 * CHUNKS * CHUNKS;
	}

	private LevelChunk chunk(int i) {
		return level.getChunk((middle.getX() >> 4) - CHUNKS + i % (2 * CHUNKS), (middle.getZ() >> 4) - CHUNKS + i / (2 * CHUNKS));
	}

	private RandomSource random(int x, int z) {
		return RandomSource.create(Mth.getSeed(x, middle.getX() >> 8, z));
	}

	private void set(int x, int y, int z, BlockState state) {
		level.setBlock(at(x, y, z), state, FLAGS);
	}

	private void set(int x, int y, int z, Block block) {
		set(x, y, z, block.defaultBlockState());
	}

	private void column(int x, int z) {
		RandomSource random = random(x, z);
		double r = Math.hypot(x, z);
		boolean shaft = inShaft(x, z);
		boolean around = !shaft && Math.abs(x) <= SIDE + 1 && z >= BACK - 1 && z <= FRONT + 1;
		if (r <= RADIUS + 0.5) {
			ground(x, z, r, random);
			if (!shaft) {
				for (int y = ceiling(r); y <= ceiling(Math.max(0.0, r - 1.5)) + 1; y++) {
					set(x, y, z, rock(x, y, z, random));
				}
			}
			lights(x, z);
		} else if (r <= RADIUS + 2.5) {
			for (int y = -3; y <= ceiling(RADIUS - 1) + 2; y++) {
				set(x, y, z, rock(x, y, z, random));
			}
		}
		if (around) { // the wall of the shaft, and higher up of the chamber
			for (int y = ceiling(r); y <= CHAMBER + HEIGHT + 1; y++) {
				set(x, y, z, y < CHAMBER - 3 ? rock(x, y, z, random) : y == CHAMBER || y == CHAMBER + HEIGHT - 1 ? ModBlocks.CHISELED_ABYSS_BRICKS : brick(random));
			}
		} else if (shaft) {
			floor(x, z);
			set(x, CHAMBER + HEIGHT, z, brick(random));
			set(x, CHAMBER + HEIGHT + 1, z, brick(random));
			furnish(x, z, random);
		}
	}

	private static Block brick(RandomSource random) {
		return random.nextInt(6) == 0 ? ModBlocks.CRACKED_ABYSS_BRICKS : ModBlocks.ABYSS_BRICKS;
	}

	/** Rock in broad bands, with black glass in its veins; nothing speckled, or one could not tell how large it all is. */
	private static Block rock(int x, int y, int z, RandomSource random) {
		double n = Math.sin(x * 0.13 + Math.sin(z * 0.09) * 1.7) + Math.sin(y * 0.24 + x * 0.05 + 1.0) + Math.sin(z * 0.12 + y * 0.07) + random.nextDouble() * 0.25;
		if (n < -1.75) {
			return random.nextInt(5) == 0 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN;
		}
		return n > 0.75 ? Blocks.DEEPSLATE : random.nextInt(60) == 0 ? Blocks.SCULK : Blocks.BLACKSTONE;
	}

	/** The ground of the cavern: slabs in rings around an eye as wide as a house, and bare rock at its edge. */
	private void ground(int x, int z, double r, RandomSource random) {
		Block top;
		double lid = 9.0 * (1.0 - (x / 19.0) * (x / 19.0));
		long ring = Math.round(r);
		if (Math.abs(x) <= 19 && Math.abs(z) <= lid + 0.5) {
			top = Math.abs(x) <= 1 && Math.abs(z) <= 6 ? Blocks.CRYING_OBSIDIAN : r <= 7.5 ? Blocks.AMETHYST_BLOCK : Math.abs(z) > lid - 1.2 ? Blocks.BONE_BLOCK : Blocks.POLISHED_BLACKSTONE;
		} else if (r > 41.5 - random.nextInt(3)) {
			top = rock(x, -1, z, random);
		} else if (ring == 21 || ring == 33) {
			top = Math.floorMod(Math.round(Math.toDegrees(Math.atan2(z, x))), 15) < 2 ? ModBlocks.ABYSS_LAMP : ModBlocks.CHISELED_ABYSS_BRICKS;
		} else {
			top = random.nextInt(8) == 0 ? ModBlocks.CRACKED_ABYSS_BRICKS : ModBlocks.ABYSS_TILES;
		}
		set(x, -1, z, top);
		set(x, -2, z, rock(x, -2, z, random));
		set(x, -3, z, rock(x, -3, z, random));
	}

	/** So that nobody has to fight in the dark: light that comes from nowhere. */
	private void lights(int x, int z) {
		if (Math.floorMod(x, 11) == 0 && Math.floorMod(z, 11) == 0) {
			for (int y = 5; y < ceiling(Math.hypot(x, z)) - 2; y += 12) {
				set(x, y, z, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, y == 5 ? 13 : 10));
			}
		}
	}

	/** One block of the chamber's floor as it was before anything broke it. */
	private void floor(int x, int z) {
		if (!isFloor(x, z)) {
			return;
		}
		RandomSource random = random(x, z);
		boolean rim = inPit(x, z + 1) || inPit(x + 1, z) || inPit(x - 1, z) || inPit(x + 1, z + 1) || inPit(x - 1, z + 1);
		boolean path = Math.abs(x) <= 2 && z < PIT;
		boolean lamp = Math.abs(x) == 3 && Math.floorMod(z, 6) == 0;
		set(x, CHAMBER - 1, z, rim ? Blocks.CRYING_OBSIDIAN : lamp ? ModBlocks.ABYSS_LAMP : path || Math.abs(x) == 3 ? ModBlocks.CHISELED_ABYSS_BRICKS
				: random.nextInt(8) == 0 ? ModBlocks.CRACKED_ABYSS_BRICKS : ModBlocks.ABYSS_TILES);
		set(x, CHAMBER - 2, z, brick(random));
	}

	private static boolean isPillar(int x, int z) {
		return Math.abs(x) == SIDE && Math.floorMod(z, 8) <= 1 || (z == BACK || z == FRONT) && Math.abs(x) >= 5 && Math.floorMod(Math.abs(x), 8) <= 1;
	}

	/** Pillars half in the walls, lamps between them, and the chains that held him. */
	private void furnish(int x, int z, RandomSource random) {
		if (isPillar(x, z)) {
			for (int y = CHAMBER; y < CHAMBER + HEIGHT; y++) {
				set(x, y, z, y == CHAMBER || y == CHAMBER + HEIGHT - 1 ? ModBlocks.CHISELED_ABYSS_BRICKS : y == CHAMBER + 5 || y == CHAMBER + 15 ? ModBlocks.ABYSS_LAMP : ModBlocks.ABYSS_BRICKS);
			}
			return;
		}
		int away = Math.max(Math.abs(x) - PIT_SIDE, PIT - z);
		if (away >= -2 && away <= 1 && random.nextInt(5) == 0) {
			int length = 6 + random.nextInt(9);
			for (int y = 1; y <= length; y++) {
				set(x, CHAMBER + HEIGHT - y, z, Blocks.IRON_CHAIN);
			}
		}
		if (Math.floorMod(x, 11) == 0 && Math.floorMod(z, 11) == 0) {
			set(x, CHAMBER + 6, z, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 11));
			set(x, CHAMBER + 17, z, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 9));
		}
	}

	/** The cavern is the inside of something that died long ago. */
	private void ribs() {
		for (int degrees = 0; degrees < 360; degrees += 24) {
			double way = Math.toRadians(degrees + 12.0);
			for (int step = 0; step <= 100; step++) {
				double t = step / 100.0;
				double r = RADIUS - 1.0 - 11.0 * t * t * t;
				int x = (int) Math.round(Math.cos(way) * r);
				int z = (int) Math.round(Math.sin(way) * r);
				int y = (int) Math.round(42.0 * t);
				int thick = t < 0.7 ? 1 : 0;
				for (int dx = 0; dx <= thick; dx++) {
					for (int dz = 0; dz <= thick; dz++) {
						if (!inShaft(x + dx, z + dz) || y < WALL) {
							set(x + dx, y, z + dz, Blocks.BONE_BLOCK);
						}
					}
				}
			}
		}
	}

	// ---------------------------------------------------------------- breaking

	/** The places of the chamber's floor in the order in which they break: from the pit to the way in, not all in a row. */
	private List<BlockPos> breaks;
	private int broken;

	/** Cracks run through so many of its slabs. */
	void crack(int slabs) {
		RandomSource random = level.getRandom();
		for (int i = 0; i < slabs; i++) {
			int x = random.nextInt(2 * SIDE + 1) - SIDE;
			int z = BACK + random.nextInt(FRONT - BACK + 1);
			if (isFloor(x, z)) {
				BlockPos pos = at(x, CHAMBER - 1, z);
				level.setBlock(pos, ModBlocks.CRACKED_ABYSS_BRICKS.defaultBlockState(), FLAGS);
				if (i % 6 == 0) {
					level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ModBlocks.CRACKED_ABYSS_BRICKS.defaultBlockState()), pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 6, 0.4, 0.1, 0.4, 0.1);
				}
			}
		}
	}

	/** Breaks the floor until that share of it is gone. */
	void breakFloor(double share) {
		RandomSource random = level.getRandom();
		if (breaks == null) {
			List<BlockPos> all = new ArrayList<>();
			for (int x = -SIDE; x <= SIDE; x++) {
				for (int z = BACK; z <= FRONT; z++) {
					if (isFloor(x, z)) {
						all.add(at(x, CHAMBER - 1, z));
					}
				}
			}
			BlockPos edge = at(0, CHAMBER - 1, PIT);
			List<Double> when = new ArrayList<>();
			all.forEach(pos -> when.add(Math.sqrt(pos.distSqr(edge)) + random.nextDouble() * 9.0));
			List<Integer> order = new ArrayList<>();
			for (int i = 0; i < all.size(); i++) {
				order.add(i);
			}
			order.sort(Comparator.comparingDouble(when::get));
			breaks = order.stream().map(all::get).toList();
			broken = 0;
		}
		for (int until = (int) (breaks.size() * Math.min(share, 1.0)); broken < until; broken++) {
			BlockPos pos = breaks.get(broken);
			BlockState was = level.getBlockState(pos);
			level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), FLAGS);
			if (broken % 9 == 0 && !was.isAir()) {
				FallingBlockEntity.fall(level, pos, was).disableDrop();
			} else {
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
			}
			if (broken % 14 == 0) {
				level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 2, 0.6, 0.2, 0.6, 0.02);
			}
		}
	}

	/** The floor is whole again, and nothing lies on it. */
	void mend() {
		breaks = null;
		wall(false);
		rocks.clear();
		holes.clear();
		for (int x = -RADIUS; x <= RADIUS; x++) {
			for (int z = -RADIUS; z <= RADIUS; z++) {
				mendGround(x, z);
			}
		}
		for (BlockPos pos : BlockPos.betweenClosed(at(-SIDE, CHAMBER, BACK), at(SIDE, CHAMBER + 5, KING + 2))) {
			if (!level.getBlockState(pos).isAir() && !isPillar(pos.getX() - middle.getX(), pos.getZ() - middle.getZ())) {
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
			}
		}
		for (int x = -SIDE; x <= SIDE; x++) {
			for (int z = BACK; z <= FRONT; z++) {
				floor(x, z);
			}
		}
	}

	// ---------------------------------------------------------------- the dark that closes in

	/** What is left of the cavern in the end, from its middle; around it stands the dark. */
	public static final double NARROW = 20.5;
	private static final int DARK_HIGH = 24;

	/** Whether nobody gets out of the middle of the cavern, or in. */
	public void wall(boolean stands) {
		int r = (int) NARROW + 1;
		for (int x = -r; x <= r; x++) {
			for (int z = -r; z <= r; z++) {
				if (Math.round(Math.hypot(x, z)) != r) {
					continue;
				}
				for (int y = 0; y < DARK_HIGH; y++) {
					BlockState there = level.getBlockState(at(x, y, z));
					if (stands ? there.isAir() : there.is(Blocks.BARRIER)) {
						set(x, y, z, stands ? Blocks.BARRIER : Blocks.AIR);
					}
				}
			}
		}
	}

	/** That place, or the nearest to it that is not further from the middle; on the ground. */
	public Vec3 within(Vec3 at, double most) {
		Vec3 zero = point(0.0, 0.0, 0.0);
		Vec3 way = at.subtract(zero).multiply(1.0, 0.0, 1.0);
		return zero.add(way.length() <= most ? way : way.normalize().scale(most));
	}

	// ---------------------------------------------------------------- holes in the ground of the cavern

	/** Round the cannons, round the feet of the king and at the wall so much of the ground cannot melt. */
	private static final double CANNON_STANDS = 3.2;
	private static final double TITAN_STANDS = 8.0;
	private static final double EDGE = 1.8;

	/** The columns that have melted, or glow at the edge of what has, and when they are whole again. */
	private final Map<Long, Long> holes = new HashMap<>();

	private void mendGround(int x, int z) {
		double r = Math.hypot(x, z);
		if (r <= RADIUS + 0.5) {
			ground(x, z, r, random(x, z));
		}
	}

	/** Nothing is left of the ground as far as that from the line between those two, for so many ticks; and then it comes back bit by bit. */
	public void melt(Vec3 from, Vec3 to, double wide, int ticks) {
		Vec3 zero = point(0.0, 0.0, 0.0);
		Vec3 a = from.subtract(zero);
		Vec3 way = to.subtract(from).multiply(1.0, 0.0, 1.0);
		RandomSource random = level.getRandom();
		long now = level.getGameTime();
		int rim = (int) Math.ceil(wide) + 1;
		for (int x = (int) Math.floor(Math.min(a.x, a.x + way.x)) - rim; x <= Math.max(a.x, a.x + way.x) + rim; x++) {
			for (int z = (int) Math.floor(Math.min(a.z, a.z + way.z)) - rim; z <= Math.max(a.z, a.z + way.z) + rim; z++) {
				Vec3 at = new Vec3(x, 0.0, z);
				double t = way.lengthSqr() < 1.0E-6 ? 0.0 : Mth.clamp(at.subtract(a).multiply(1.0, 0.0, 1.0).dot(way) / way.lengthSqr(), 0.0, 1.0);
				double off = at.subtract(a.add(way.scale(t))).horizontalDistance();
				if (off > wide + 1.0 || Math.hypot(x, z) > RADIUS - EDGE || Math.hypot(x, z - TITAN) < TITAN_STANDS || cannons().stream().anyMatch(c -> c.subtract(zero).subtract(at).horizontalDistance() < CANNON_STANDS)) {
					continue;
				}
				BlockPos pos = at(x, -1, z);
				BlockState was = level.getBlockState(pos);
				if (off > wide) {
					if (!was.isAir() && random.nextInt(3) > 0) {
						level.setBlock(pos, Blocks.CRYING_OBSIDIAN.defaultBlockState(), FLAGS);
						holes.put(pos.asLong(), now + ticks + 40);
					}
					continue;
				}
				holes.put(pos.asLong(), now + ticks + random.nextInt(30));
				if (was.isAir()) {
					continue;
				}
				for (int y = -3; y < -1; y++) {
					set(x, y, z, Blocks.AIR);
				}
				if (random.nextInt(14) == 0) {
					FallingBlockEntity.fall(level, pos, was).disableDrop();
				} else {
					set(x, -1, z, Blocks.AIR);
				}
			}
		}
	}

	/** Every tick: gives back what has been away long enough, if nobody is in the way. */
	public void heal() {
		long now = level.getGameTime();
		holes.entrySet().removeIf(hole -> {
			if (hole.getValue() > now) {
				return false;
			}
			BlockPos pos = BlockPos.of(hole.getKey());
			if (!level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).expandTowards(0.0, -3.0, 0.0), LivingEntity::isPickable).isEmpty()) {
				return false;
			}
			boolean gone = level.getBlockState(pos).isAir();
			mendGround(pos.getX() - middle.getX(), pos.getZ() - middle.getZ());
			if (gone && level.getRandom().nextInt(8) == 0) {
				level.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 4, 0.4, 0.1, 0.4, 0.05);
			}
			return true;
		});
	}

	/** All of it comes back within two seconds. */
	public void healSoon() {
		long now = level.getGameTime();
		holes.replaceAll((pos, when) -> Math.min(when, now + level.getRandom().nextInt(40)));
	}

	public int holes() {
		return holes.size();
	}

	/** Whether one can stand there. */
	public boolean hasGround(int x, int z) {
		return !level.getBlockState(at(x, -1, z)).isAir();
	}

	/** The nearest place to that with ground all around it. */
	public Vec3 footing(Vec3 near) {
		Vec3 zero = point(0.0, 0.0, 0.0);
		Vec3 to = near.subtract(zero);
		Vec3 best = null;
		double nearest = Double.MAX_VALUE;
		int most = RADIUS - 5;
		for (int x = -most; x <= most; x++) {
			for (int z = -most; z <= most; z++) {
				double off = Math.hypot(x - to.x, z - to.z);
				if (off < nearest && Math.hypot(x, z) <= most && Math.hypot(x, z - TITAN) > TITAN_STANDS + 6.0 && isFirm(x, z)) {
					nearest = off;
					best = zero.add(x, 0.0, z);
				}
			}
		}
		return best == null ? zero.add(0.0, 0.0, TITAN - 6.0) : best;
	}

	private boolean isFirm(int x, int z) {
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				if (!hasGround(x + dx, z + dz)) {
					return false;
				}
			}
		}
		return true;
	}

	// ---------------------------------------------------------------- rocks

	/** So many lie there at most. */
	private static final int MOST_ROCKS = 5;

	private record Rock(Vec3 at, List<BlockPos> blocks) {}

	private final List<Rock> rocks = new ArrayList<>();

	/** The nearest place to that where a rock can lie on the floor of the chamber. */
	public Vec3 onFloor(Vec3 at) {
		Vec3 zero = point(0.0, CHAMBER, 0.0);
		return zero.add(Math.clamp(at.x - zero.x, -SIDE + 3.0, SIDE - 3.0), 0.0, Math.clamp(at.z - zero.z, BACK + 3.0, PIT - 3.0));
	}

	/** The same for the ground of the cavern. */
	public Vec3 onGround(Vec3 at) {
		Vec3 middle = point(0.0, 0.0, 0.0);
		Vec3 way = at.subtract(middle).multiply(1.0, 0.0, 1.0);
		double far = way.length();
		return middle.add(far < RADIUS - 4.0 ? way : way.scale((RADIUS - 4.0) / far));
	}

	/** How far it is from there to the wall of the cavern, {@code degrees} to the right of the way to the way in. */
	public double toWall(Vec3 from, double degrees) {
		Vec3 at = from.subtract(point(0.0, 0.0, 0.0));
		double x = Math.sin(Math.toRadians(degrees));
		double z = -Math.cos(Math.toRadians(degrees));
		double along = at.x * x + at.z * z;
		return Math.sqrt(Math.max(0.0, along * along - at.x * at.x - at.z * at.z + (RADIUS - 1.0) * (RADIUS - 1.0))) - along;
	}

	/** Where the cannons stand: far enough from him, and near enough to be with him while he is down. */
	public List<Vec3> cannons() {
		return List.of(point(30.0, 0.0, -2.0), point(-30.0, 0.0, -2.0), point(18.0, 0.0, -14.0), point(-18.0, 0.0, -14.0));
	}

	/** A heap as high as two men that stays where a boulder has come down. */
	public void rock(Vec3 at) {
		BlockPos foot = BlockPos.containing(at);
		RandomSource random = level.getRandom();
		List<BlockPos> blocks = new ArrayList<>();
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				int height = (int) Math.round(4.6 - 1.25 * Math.hypot(x, z) + random.nextDouble() * 0.8);
				for (int y = 0; y < height; y++) {
					BlockPos pos = foot.offset(x, y, z);
					if (level.getBlockState(pos).isAir() && level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty()) {
						level.setBlock(pos, (random.nextInt(4) == 0 ? ModBlocks.CRACKED_ABYSS_BRICKS : random.nextInt(3) == 0 ? Blocks.COBBLED_DEEPSLATE : Blocks.DEEPSLATE).defaultBlockState(), FLAGS);
						blocks.add(pos);
					}
				}
			}
		}
		rocks.add(new Rock(at, blocks));
		if (rocks.size() > MOST_ROCKS) {
			crumble(rocks.removeFirst());
		}
	}

	public int rocks() {
		return rocks.size();
	}

	/** Breaks the rocks within that distance. */
	public void crush(Vec3 at, double radius) {
		rocks.removeIf(rock -> {
			boolean hit = rock.at.subtract(at).horizontalDistance() < radius + 1.5;
			if (hit) {
				crumble(rock);
			}
			return hit;
		});
	}

	private void crumble(Rock rock) {
		for (BlockPos pos : rock.blocks) {
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
		}
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()), rock.at.x, rock.at.y + 1.5, rock.at.z, 80, 1.2, 1.0, 1.2, 0.15);
		level.playSound(null, rock.at.x, rock.at.y, rock.at.z, ModSounds.get("monster.hollow.rock"), SoundSource.HOSTILE, 2.0f, 1.0f);
	}

	// ---------------------------------------------------------------- the way home, and the end

	private static final int HOME = -RADIUS + 8;

	/** Raises the gate home at the edge of the cavern. */
	void openWayHome() {
		DungeonBuilder.gate(level, at(0, 0, HOME), Direction.EAST, ModBlocks.CHISELED_ABYSS_BRICKS);
	}

	void closeWayHome() {
		for (BlockPos pos : BlockPos.betweenClosed(at(-1, 0, HOME), at(2, 3, HOME))) {
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
		}
	}

	/** Takes away one chunk of it; false when there is none with that number. */
	public boolean clear(int number) {
		if (number >= chunks()) {
			return false;
		}
		LevelChunk chunk = chunk(number);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				for (int y = 0; y <= GROUND + CHAMBER + HEIGHT + 1; y++) {
					if (chunk.getSection(chunk.getSectionIndex(y)).hasOnlyAir()) {
						y |= 15;
						continue;
					}
					pos.set(chunk.getPos().getBlockX(x), y, chunk.getPos().getBlockZ(z));
					if (!chunk.getBlockState(pos).isAir()) {
						level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS);
					}
				}
			}
		}
		return true;
	}
}
