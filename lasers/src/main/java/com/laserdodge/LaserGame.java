package com.laserdodge;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** One player's game: which waves come and when, until one of them hits. What it looks and sounds like is the client's. */
public final class LaserGame {
	/** So many have to be dodged for the next level. */
	public static final int PER_LEVEL = 5;
	/** The level of the very last one. */
	public static final int TOP = 10;
	public static final int COUNTDOWN = 60;
	/** Once more: one knows already what is coming. */
	public static final int AGAIN = 25;
	/** Ticks that a hit may take to arrive before a wave counts as dodged. */
	private static final int GRACE = 5;
	/** After a hit the world goes on at so many ticks a second, and that for so many ticks. */
	private static final float SLOW = 5.0f;
	private static final int SLOW_FOR = 6;
	/** Where one may be to begin once more: on the stage or close to where one has played. */
	private static final double NEAR = 48.0;

	private record Played(ServerLevel level, Square square, Mode mode, Wave.Kind kind) {}

	private static final Map<UUID, LaserGame> GAMES = new HashMap<>();
	private static final Map<UUID, Played> LAST = new HashMap<>();
	/** Ticks until the world is as fast again as before; 0 if it is. */
	private static int slow;

	private final ServerLevel level;
	private final Square square;
	private final Mode mode;
	/** Ticks that are left to each wave until it is dodged. */
	private final Map<Integer, Integer> coming = new HashMap<>();
	private int ids;
	private int ticks;
	private int next;
	private int dodged;
	/** The one that comes next, chosen ahead as some have to wait for room. */
	private Wave.Kind chosen;
	private Wave.Kind last;
	/** New kinds are shown as soon as their level is reached. */
	private final Deque<Wave.Kind> fresh = new ArrayDeque<>();
	private boolean lastSent;

	private LaserGame(ServerLevel level, Square square, Mode mode, int countdown) {
		this.level = level;
		this.square = square;
		this.mode = mode;
		this.next = countdown;
	}

	public static LaserGame of(ServerPlayer player) {
		return GAMES.get(player.getUUID());
	}

	static void clear() {
		GAMES.clear();
		LAST.clear();
		slow = 0;
	}

	static void gone(ServerPlayer player) {
		GAMES.remove(player.getUUID());
		LAST.remove(player.getUUID());
	}

	/** That of the stage one stands on, or else the middle of the block, looking straight along one of the four ways. */
	private static Square here(ServerPlayer player) {
		return Arena.find(player).map(Arena.Stage::square)
				.orElseGet(() -> new Square(new Vec3(Math.floor(player.getX()) + 0.5, player.getY(), Math.floor(player.getZ()) + 0.5), player.getDirection()));
	}

	public static LaserGame start(ServerPlayer player, Mode mode) {
		return begin(player, new Played(player.level(), here(player), mode, null), COUNTDOWN);
	}

	/** Sends a single one at the player. */
	public static LaserGame practice(ServerPlayer player, Wave.Kind kind) {
		return begin(player, new Played(player.level(), here(player), Mode.PRACTICE, kind), 0);
	}

	/** What was played last, from the start. */
	static void again(ServerPlayer player) {
		Played played = LAST.get(player.getUUID());
		if (played != null && of(player) == null && player.isAlive() && played.level == player.level() && player.position().distanceTo(played.square.middle()) < NEAR) {
			begin(player, played, played.mode == Mode.PRACTICE ? 0 : AGAIN);
		}
	}

	private static LaserGame begin(ServerPlayer player, Played played, int countdown) {
		faster(player.level().getServer());
		LaserGame game = new LaserGame(played.level, played.square, played.mode, countdown);
		GAMES.put(player.getUUID(), game);
		LAST.put(player.getUUID(), played);
		Vec3 at = played.square.at(played.mode.sketch() ? Skit.player(played.mode) : 0.0, 0.0, 0.0);
		player.teleportTo(played.level, at.x, at.y, at.z, java.util.Set.of(), played.square.facing().toYRot(), 10.0f, true);
		ServerPlayNetworking.send(player, new Payloads.Begin(played.square, played.mode, countdown));
		if (played.kind != null) {
			// a late level for those that only then are what they are
			game.launch(player, Wave.of(game.ids++, played.kind, played.kind == Wave.Kind.NET ? 5 : Math.max(1, played.kind.level), 0.0, played.level.getRandom()));
		}
		return game;
	}

	/** False if there was none. */
	public static boolean stop(ServerPlayer player) {
		return over(player, Payloads.End.STOPPED);
	}

	private static boolean over(ServerPlayer player, Payloads.End how) {
		if (GAMES.remove(player.getUUID()) == null) {
			return false;
		}
		ServerPlayNetworking.send(player, new Payloads.Over(how));
		return true;
	}

	static void tickAll(MinecraftServer server) {
		if (slow > 0 && --slow == 0) {
			slow = 1;
			faster(server);
		}
		for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
			LaserGame game = of(player);
			if (game == null) {
				continue;
			}
			if (player.level() != game.level || !player.isAlive()) {
				stop(player);
			} else {
				game.tick(player);
			}
		}
	}

	/** Slow motion, as the game itself does it. Only for one who plays alone: it is the whole world that slows down. */
	private static void slower(MinecraftServer server) {
		if (slow == 0 && server.isSingleplayer() && server.getPlayerCount() == 1 && server.tickRateManager().runsNormally() && server.tickRateManager().tickrate() == 20.0f) {
			server.tickRateManager().setTickRate(SLOW);
			slow = SLOW_FOR;
		}
	}

	private static void faster(MinecraftServer server) {
		if (slow > 0) {
			slow = 0;
			if (server.tickRateManager().tickrate() == SLOW) {
				server.tickRateManager().setTickRate(20.0f);
			}
		}
	}

	public int dodged() {
		return dodged;
	}

	public Mode mode() {
		return mode;
	}

	public int level() {
		return level(dodged);
	}

	public static int level(int dodged) {
		return 1 + dodged / PER_LEVEL;
	}

	/** Blocks a tick. */
	public static float speed(int level) {
		return Math.min(0.95f, 0.45f + 0.05f * (level - 1));
	}

	/** Ticks from one to the next: never less than a jump and a moment to think. */
	public static int gap(int level) {
		return Math.max(17, 34 - 3 * (level - 1));
	}

	private void tick(ServerPlayer player) {
		ticks++;
		if (mode != Mode.PRACTICE && !square.holds(player.position())) {
			over(player, Payloads.End.LEFT);
			return;
		}
		if (mode != Mode.PRACTICE && ticks >= next) {
			send(player);
		}
		int before = dodged;
		coming.replaceAll((id, left) -> left - 1);
		if (coming.values().removeIf(left -> left <= 0)) {
			dodged = ids - coming.size();
		}
		if (dodged == before) {
			return;
		}
		if (mode == Mode.PRACTICE || lastSent || mode.sketch() && dodged == Skit.size()) {
			over(player, Payloads.End.CLEAR);
			return;
		}
		ServerPlayNetworking.send(player, new Payloads.Score(dodged));
		if (mode.counts() && level() > level(before)) {
			for (Wave.Kind kind : Wave.Kind.values()) {
				if (kind.level == level()) {
					fresh.add(kind);
				}
			}
			if (last(level())) {
				next = ticks + 45; // for the news to sink in
			}
		}
	}

	private boolean last(int level) {
		return mode == Mode.GAME && level >= TOP;
	}

	/** Chooses the next one, and sends it off when there is room for it. */
	private void send(ServerPlayer player) {
		double x = square.inside(player.position()).x;
		if (mode.sketch()) {
			if (ids < Skit.size()) {
				next = ticks + Skit.gap(ids);
				launch(player, Skit.wave(ids++, x));
			}
			return;
		}
		// what is still on its way when the last level comes counts for it already
		if (last(level(ids))) {
			if (coming.isEmpty() && !lastSent) {
				lastSent = true;
				launch(player, Wave.of(ids++, Wave.Kind.LAST, TOP, x, level.getRandom()));
			}
			return;
		}
		if (chosen == null) {
			if (!fresh.isEmpty()) {
				chosen = fresh.poll();
			} else {
				List<Wave.Kind> known = Arrays.stream(Wave.Kind.values()).filter(k -> k.level <= level()).toList();
				do {
					chosen = known.get(level.getRandom().nextInt(known.size()));
				} while (chosen.alone() && chosen == last);
			}
			if (chosen == Wave.Kind.NET && last == Wave.Kind.SIDE) {
				next = ticks + 8; // time to stand again
				return;
			}
		}
		if (chosen.alone() && !coming.isEmpty()) {
			return;
		}
		Wave wave = Wave.of(ids++, chosen, level(), x, level.getRandom());
		launch(player, wave);
		next = ticks + (chosen.alone() ? wave.passes() + 8 : chosen == Wave.Kind.NET ? gap(level()) + 12 : gap(level()));
		last = chosen;
		chosen = null;
	}

	private void launch(ServerPlayer player, Wave wave) {
		coming.put(wave.id(), wave.passes() + GRACE);
		ServerPlayNetworking.send(player, new Payloads.Launch(wave));
	}

	static void hit(ServerPlayer player, int wave) {
		LaserGame game = of(player);
		if (game != null && game.coming.containsKey(wave)) { // and not of a game that is over
			over(player, Payloads.End.HIT);
			slower(player.level().getServer());
		}
	}
}
