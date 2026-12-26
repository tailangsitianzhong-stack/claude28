package com.delversrealm.dungeon;

import com.delversrealm.dungeon.DungeonData.Altar;
import com.delversrealm.dungeon.RuinAltars.Found;
import com.delversrealm.ruins.AbyssSites;
import com.delversrealm.ruins.GreatRuins;
import com.delversrealm.world.ModDimensions;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * The sealed altars of the Abyssal Kingdom, one beside every seal tower, placed when a player first comes near. Which
 * dungeon one leads to depends on the tower: the four of a cell have all three among them, so none is ever far away.
 */
public final class AbyssAltars {
	private static final int BUILD_DISTANCE = 64;
	/** From the middle of the tower, which reaches 15 blocks far, to the middle of the platform. */
	private static final int NEAREST = 22;
	private static final int FARTHEST = 32;

	private AbyssAltars() {}

	/** Whether that is the altar platform of a castle, which leads to the king. */
	static boolean isCastle(ServerLevel level, BlockPos base) {
		return level.dimension() == ModDimensions.ABYSSAL_KINGDOM && AbyssSites.castle(level, base.getX(), base.getZ()).altar().closerThan(base, 8.0);
	}

	/** What the altar at the tower with that number (0 to 3) of that cell leads to. */
	public static DungeonTheme theme(int cellX, int cellZ, int tower) {
		return DungeonTheme.DEEP.get(Math.floorMod(tower + cellX + cellZ * 2, DungeonTheme.DEEP.size()));
	}

	/** Altars are remembered by their tower: two of them side by side in every cell, and two behind those. */
	public static DungeonTheme theme(Altar altar) {
		return theme(Math.floorDiv(altar.cellX(), 2), Math.floorDiv(altar.cellZ(), 2), Math.floorMod(altar.cellX(), 2) + 2 * Math.floorMod(altar.cellZ(), 2));
	}

	private static Optional<Altar> known(DungeonData data, int x, int z) {
		return data.abyssAltars.stream().filter(a -> a.cellX() == x && a.cellZ() == z).findFirst();
	}

	/** The nearest altar of each dungeon, or the tower beside which it will be, the nearest of all first. */
	public static List<Found> nearest(ServerLevel level, BlockPos from) {
		DungeonData data = DungeonData.get(level.getServer());
		Map<DungeonTheme, Found> best = new EnumMap<>(DungeonTheme.class);
		// this cell and those next to the quarter of it one is in
		int cx = Math.floorDiv(from.getX() - AbyssSites.CELL / 2, AbyssSites.CELL);
		int cz = Math.floorDiv(from.getZ() - AbyssSites.CELL / 2, AbyssSites.CELL);
		for (int x = cx; x <= cx + 1; x++) {
			for (int z = cz; z <= cz + 1; z++) {
				List<AbyssSites.Site> sites = AbyssSites.around(level, x * AbyssSites.CELL, z * AbyssSites.CELL);
				for (int i = 0; i < AbyssSites.TOWERS; i++) {
					Optional<Altar> known = known(data, x * 2 + i % 2, z * 2 + i / 2);
					BlockPos pos = known.isPresent() ? known.get().base().orElse(null) : sites.get(1 + i).centre();
					if (pos != null) {
						best.merge(theme(x, z, i), new Found(pos, theme(x, z, i)), (a, b) ->
								GreatRuins.horizontal(a.pos(), from) <= GreatRuins.horizontal(b.pos(), from) ? a : b);
					}
				}
			}
		}
		List<Found> found = new ArrayList<>(best.values());
		found.sort((a, b) -> Double.compare(GreatRuins.horizontal(a.pos(), from), GreatRuins.horizontal(b.pos(), from)));
		return found;
	}

	/** Builds the altars of the towers a player has come close to. */
	static void tick(ServerLevel kingdom) {
		DungeonData data = DungeonData.get(kingdom.getServer());
		for (ServerPlayer player : kingdom.players()) {
			int cellX = Math.floorDiv(player.getBlockX(), AbyssSites.CELL);
			int cellZ = Math.floorDiv(player.getBlockZ(), AbyssSites.CELL);
			List<AbyssSites.Site> sites = AbyssSites.around(kingdom, player.getBlockX(), player.getBlockZ());
			for (int i = 0; i < AbyssSites.TOWERS; i++) {
				AbyssSites.Site tower = sites.get(1 + i);
				BlockPos c = tower.centre();
				int x = cellX * 2 + i % 2;
				int z = cellZ * 2 + i / 2;
				int around = FARTHEST + 8;
				if (GreatRuins.horizontal(c, player.blockPosition()) < BUILD_DISTANCE && known(data, x, z).isEmpty()
						&& kingdom.hasChunksAt(c.getX() - around, c.getZ() - around, c.getX() + around, c.getZ() + around)) {
					data.abyssAltars.add(RuinAltars.place(kingdom, x, z, c, tower.facing(), theme(cellX, cellZ, i), NEAREST, FARTHEST));
					data.setDirty();
					return; // one at a time
				}
			}
		}
	}
}
