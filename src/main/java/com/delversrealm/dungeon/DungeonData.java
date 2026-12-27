package com.delversrealm.dungeon;

import com.delversrealm.DelversRealm;
import com.delversrealm.ruins.AbyssSites;
import com.delversrealm.world.ModDimensions;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Everything about altars and dungeons that survives a restart. */
public final class DungeonData extends SavedData {
	/**
	 * The altar of one grid cell of the Crystal Caverns.
	 *
	 * @param base centre of its platform at walking height; empty when the cell had no room for one
	 */
	public record Altar(int cellX, int cellZ, Optional<BlockPos> base, Direction facing) {
		static final Codec<Altar> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.fieldOf("x").forGetter(Altar::cellX),
				Codec.INT.fieldOf("z").forGetter(Altar::cellZ),
				BlockPos.CODEC.optionalFieldOf("base").forGetter(Altar::base),
				Direction.CODEC.optionalFieldOf("facing", Direction.SOUTH).forGetter(Altar::facing)
		).apply(i, Altar::new));
	}

	public enum Phase { BUILDING, OPEN, CLOSING }

	/** One dungeon. The plan itself is not stored; it follows from the seed. */
	public static final class Dungeon {
		public static final int WAITING = 0;
		public static final int FIGHTING = 1;
		public static final int CLEARED = 2;

		static final Codec<Dungeon> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.fieldOf("id").forGetter(d -> d.id),
				Codec.LONG.fieldOf("seed").forGetter(d -> d.seed),
				Codec.INT.fieldOf("version").forGetter(d -> d.version),
				BlockPos.CODEC.fieldOf("altar").forGetter(d -> d.altar),
				Direction.CODEC.fieldOf("facing").forGetter(d -> d.facing),
				Codec.INT.xmap(n -> Phase.values()[Math.clamp(n, 0, 2)], Phase::ordinal).fieldOf("phase").forGetter(d -> d.phase),
				Codec.INT.fieldOf("progress").forGetter(d -> d.progress),
				Codec.INT.listOf().fieldOf("rooms").forGetter(d -> d.states),
				UUIDUtil.CODEC.listOf().fieldOf("players").forGetter(d -> List.copyOf(d.players)),
				Codec.LONG.fieldOf("empty_since").forGetter(d -> d.emptySince),
				Codec.BOOL.fieldOf("completed").forGetter(d -> d.completed),
				Codec.BOOL.optionalFieldOf("castle", false).forGetter(d -> d.castle),
				Codec.STRING.optionalFieldOf("forgotten").forGetter(d -> Optional.ofNullable(d.fixed).map(theme -> theme.id)),
				Codec.BOOL.optionalFieldOf("sunlit", false).forGetter(d -> d.infused),
				Codec.BOOL.optionalFieldOf("direct", false).forGetter(d -> d.direct),
				Codec.INT.optionalFieldOf("hollow", SealedThrone.SHUT).forGetter(d -> d.hollow)
		).apply(i, Dungeon::new));

		final int id;
		final long seed;
		final int version;
		/** Base of the altar platform it was opened from. */
		final BlockPos altar;
		final Direction facing;
		Phase phase;
		/** Rooms built so far, or rooms still to be removed. */
		int progress;
		final List<Integer> states;
		/** Players inside, including those who logged out there. */
		final Set<UUID> players;
		/** Overworld time since which nobody has been inside. */
		long emptySince;
		boolean completed;
		/** Opened from a castle of the Abyssal Kingdom instead of an altar in the Crystal Caverns. */
		final boolean castle;
		/** What it is if the place of its altar says so: at a great ruin of the Forgotten Ruins or a seal tower of the Abyssal Kingdom. */
		@Nullable
		final DungeonTheme fixed;
		/** Opened with a sunlit or an abyssal key. */
		final boolean infused;
		/** Opened with the Key of the Sealed Throne: there is nothing but the way to what lies under that. */
		final boolean direct;
		/** What has become of the place under the throne (see {@link SealedThrone}). */
		int hollow;
		private DungeonLayout layout;

		private Dungeon(int id, long seed, int version, BlockPos altar, Direction facing, Phase phase, int progress, List<Integer> states,
				List<UUID> players, long emptySince, boolean completed, boolean castle, Optional<String> fixed, boolean infused, boolean direct, int hollow) {
			this.id = id;
			this.seed = seed;
			this.version = version;
			this.altar = altar;
			this.facing = facing;
			this.phase = phase;
			this.progress = progress;
			this.states = new ArrayList<>(states);
			this.players = new HashSet<>(players);
			this.emptySince = emptySince;
			this.completed = completed;
			this.castle = castle;
			this.fixed = fixed.flatMap(DungeonTheme::byId).filter(theme -> theme.isForgotten() || theme.isDeep()).orElse(null);
			this.infused = infused && this.fixed != null;
			this.direct = direct;
			this.hollow = hollow;
		}

		public int id() {
			return id;
		}

		public Phase phase() {
			return phase;
		}

		public boolean completed() {
			return completed;
		}

		public DungeonLayout layout() {
			if (layout == null) {
				layout = fixed != null ? fixed.isDeep() ? DungeonLayout.deep(seed, fixed, infused) : DungeonLayout.forgotten(seed, fixed, infused) : direct ? DungeonLayout.antechamber(seed) : castle ? DungeonLayout.castle(seed) : DungeonLayout.generate(seed);
			}
			return layout;
		}

		/** Where its altar stands. */
		public ResourceKey<Level> realm() {
			return fixed != null && fixed.isForgotten() ? ModDimensions.FORGOTTEN_RUINS : fixed != null || castle ? ModDimensions.ABYSSAL_KINGDOM : ModDimensions.CRYSTAL_CAVERNS;
		}

		public BlockPos origin() {
			return new BlockPos(id % PER_ROW * SPACING, 0, id / PER_ROW * SPACING);
		}

		public int state(int room) {
			return room < states.size() ? states.get(room) : WAITING;
		}

		public boolean cleared(int room) {
			return state(room) == CLEARED;
		}

		void setState(int room, int state) {
			while (states.size() <= room) {
				states.add(WAITING);
			}
			states.set(room, state);
		}
	}

	/** Dungeons lie this far apart; every one gets a fresh place. */
	static final int SPACING = 2048;
	static final int PER_ROW = 1000;

	private static final Codec<DungeonData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("next_id", 0).forGetter(d -> d.nextId),
			Altar.CODEC.listOf().optionalFieldOf("altars", List.of()).forGetter(d -> d.altars),
			Dungeon.CODEC.listOf().optionalFieldOf("dungeons", List.of()).forGetter(d -> d.dungeons),
			Altar.CODEC.listOf().optionalFieldOf("ruin_altars", List.of()).forGetter(d -> d.ruinAltars),
			Altar.CODEC.listOf().optionalFieldOf("abyss_altars", List.of()).forGetter(d -> d.abyssAltars)
	).apply(i, DungeonData::new));
	/** The data fixer type is only a formality: nothing in vanilla ever changes this data. */
	private static final SavedDataType<DungeonData> TYPE = new SavedDataType<>(DelversRealm.id("dungeons"), DungeonData::new, CODEC,
			DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private int nextId;
	final List<Altar> altars;
	final List<Dungeon> dungeons;
	/** Those beside the great ruins, by the cell of their ruin (see {@link RuinAltars}). */
	final List<Altar> ruinAltars;
	/** Those beside the seal towers, by the tower (see {@link AbyssAltars}). */
	final List<Altar> abyssAltars;

	private DungeonData() {
		this(0, List.of(), List.of(), List.of(), List.of());
	}

	private DungeonData(int nextId, List<Altar> altars, List<Dungeon> dungeons, List<Altar> ruinAltars, List<Altar> abyssAltars) {
		this.nextId = nextId;
		this.altars = new ArrayList<>(altars);
		this.dungeons = new ArrayList<>(dungeons);
		this.ruinAltars = new ArrayList<>(ruinAltars);
		this.abyssAltars = new ArrayList<>(abyssAltars);
	}

	public static DungeonData get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public List<Dungeon> dungeons() {
		return List.copyOf(dungeons);
	}

	public List<Altar> ruinAltars() {
		return List.copyOf(ruinAltars);
	}

	public List<Altar> abyssAltars() {
		return List.copyOf(abyssAltars);
	}

	public List<Altar> altars() {
		return List.copyOf(altars);
	}

	Dungeon create(long seed, BlockPos altar, Direction facing, long now, boolean castle, @Nullable DungeonTheme fixed, boolean infused, boolean direct) {
		Dungeon d = new Dungeon(nextId++, seed, DungeonLayout.VERSION, altar, facing, Phase.BUILDING, 0, List.of(), List.of(), now, false, castle,
				Optional.ofNullable(fixed).map(theme -> theme.id), infused, direct, direct ? SealedThrone.BUILDING : SealedThrone.SHUT);
		dungeons.add(d);
		setDirty();
		return d;
	}

	/** The dungeon whose area contains {@code pos} (a position in the dungeon dimension). */
	public Optional<Dungeon> at(BlockPos pos) {
		int column = Math.floorDiv(pos.getX() + SPACING / 2, SPACING);
		int row = Math.floorDiv(pos.getZ() + SPACING / 2, SPACING);
		return dungeons.stream().filter(d -> d.id % PER_ROW == column && d.id / PER_ROW == row).findFirst();
	}

	/** The dungeon opened from the altar platform {@code base} of {@code realm}. */
	public Optional<Dungeon> fromAltar(ResourceKey<Level> realm, BlockPos base) {
		return dungeons.stream().filter(d -> d.realm() == realm && d.altar.equals(base)).findFirst();
	}

	Optional<Altar> altar(int cellX, int cellZ) {
		return altars.stream().filter(a -> a.cellX() == cellX && a.cellZ() == cellZ).findFirst();
	}

	/** The altar platform that {@code pos} belongs to. */
	public Optional<Altar> altarNear(ServerLevel level, BlockPos pos) {
		if (level.dimension() == ModDimensions.ABYSSAL_KINGDOM) {
			// Castles are where the world seed puts them; there is nothing to remember.
			AbyssSites.Site castle = AbyssSites.castle(level, pos.getX(), pos.getZ());
			if (castle.altar().closerThan(pos, 8.0)) {
				return Optional.of(new Altar(0, 0, Optional.of(castle.altar()), castle.facing()));
			}
		}
		List<Altar> here = level.dimension() == ModDimensions.CRYSTAL_CAVERNS ? altars : level.dimension() == ModDimensions.FORGOTTEN_RUINS ? ruinAltars
				: level.dimension() == ModDimensions.ABYSSAL_KINGDOM ? abyssAltars : List.of();
		return here.stream().filter(a -> a.base().isPresent() && a.base().get().closerThan(pos, 8.0)).findFirst();
	}
}
