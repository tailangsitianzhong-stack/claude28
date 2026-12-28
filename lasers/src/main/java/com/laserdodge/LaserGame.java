package com.laserdodge;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** One player's game: waves, faster and closer together with each level, until one of them hits. */
public final class LaserGame {
	/** So many have to be dodged for the next level. */
	public static final int PER_LEVEL = 5;
	private static final int COUNTDOWN = 60;
	/** Ticks that a hit may take to arrive before a wave counts as dodged. */
	private static final int GRACE = 5;

	private final ServerLevel level;
	private final Square square;
	/** Only one wave of a kind, to try it; a hit ends nothing. */
	private final boolean practice;
	/** Ticks that are left to each wave until it is dodged. */
	private final Map<Integer, Integer> coming = new HashMap<>();
	private int ids;
	private int ticks;
	private int next = COUNTDOWN;
	private int dodged;
	/** The one that comes next, chosen ahead as some have to wait for room. */
	private Wave.Kind chosen;
	private Wave.Kind last;
	/** New kinds are shown as soon as their level is reached. */
	private final java.util.Deque<Wave.Kind> fresh = new java.util.ArrayDeque<>();
	private int boom = -1;

	private LaserGame(ServerPlayer player, boolean practice) {
		this.level = player.level();
		this.practice = practice;
		// that of the stage one stands on, or else the middle of the block, looking straight along one of the four ways
		this.square = Arena.find(player).map(Arena.Stage::square)
				.orElseGet(() -> new Square(new Vec3(Math.floor(player.getX()) + 0.5, player.getY(), Math.floor(player.getZ()) + 0.5), player.getDirection()));
	}

	private static final Map<java.util.UUID, LaserGame> GAMES = new HashMap<>();

	public static LaserGame of(ServerPlayer player) {
		return GAMES.get(player.getUUID());
	}

	static void clear() {
		GAMES.clear();
	}

	public static LaserGame start(ServerPlayer player) {
		return begin(player, false);
	}

	/** Sends a single one at the player. */
	public static LaserGame practice(ServerPlayer player, Wave.Kind kind) {
		LaserGame game = begin(player, true);
		// a late level for those that only then are what they are
		game.launch(player, kind, kind == Wave.Kind.NET ? 5 : Math.max(1, kind.level));
		return game;
	}

	private static LaserGame begin(ServerPlayer player, boolean practice) {
		LaserGame game = new LaserGame(player, practice);
		GAMES.put(player.getUUID(), game);
		Vec3 middle = game.square.middle();
		player.teleportTo(game.level, middle.x, middle.y, middle.z, java.util.Set.of(), game.square.facing().toYRot(), 10.0f, true);
		ServerPlayNetworking.send(player, new Payloads.Game(Optional.of(game.square)));
		return game;
	}

	/** False if there was none. */
	public static boolean stop(ServerPlayer player) {
		if (GAMES.remove(player.getUUID()) == null) {
			return false;
		}
		ServerPlayNetworking.send(player, new Payloads.Game(Optional.empty()));
		return true;
	}

	static void tickAll(net.minecraft.server.MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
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

	public int dodged() {
		return dodged;
	}

	public int level() {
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
		if (!practice && !square.holds(player.position())) {
			out(player, Component.translatable("laserdodge.left"));
			return;
		}
		if (!practice && ticks <= COUNTDOWN && ticks % 20 == 1) {
			title(player, Component.literal(String.valueOf(3 - ticks / 20)).withStyle(ChatFormatting.YELLOW), null, 18);
			sound(player, SoundEvents.UI_BUTTON_CLICK.value(), 1.0f);
		}
		if (!practice && ticks == COUNTDOWN) {
			title(player, Component.translatable("laserdodge.go").withStyle(ChatFormatting.GREEN), null, 14);
			sound(player, SoundEvents.PLAYER_LEVELUP, 1.4f);
		}
		if (!practice && ticks >= next) {
			send(player);
		}
		if (ticks == boom) {
			sound(player, SoundEvents.WARDEN_SONIC_BOOM, 1.2f);
		}
		int before = level();
		for (Iterator<Map.Entry<Integer, Integer>> i = coming.entrySet().iterator(); i.hasNext(); ) {
			Map.Entry<Integer, Integer> wave = i.next();
			wave.setValue(wave.getValue() - 1);
			if (wave.getValue() <= 0) {
				i.remove();
				dodged++;
				sound(player, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f + 0.1f * (dodged % PER_LEVEL));
			}
		}
		if (practice) {
			if (coming.isEmpty()) {
				player.sendSystemMessage(Component.translatable("laserdodge.safe").withStyle(ChatFormatting.GREEN), true);
				stop(player);
			}
			return;
		}
		if (level() > before) {
			Component news = Component.translatable("laserdodge.level", level()).withStyle(ChatFormatting.AQUA);
			for (Wave.Kind kind : Wave.Kind.values()) {
				if (kind.level == level()) {
					fresh.add(kind);
					news = Component.translatable("laserdodge.new", level(), Component.translatable("laserdodge.kind." + kind.name().toLowerCase(java.util.Locale.ROOT))).withStyle(ChatFormatting.LIGHT_PURPLE);
				}
			}
			title(player, null, news, 24);
			sound(player, SoundEvents.PLAYER_LEVELUP, 1.0f);
		}
		player.sendSystemMessage(Component.translatable("laserdodge.count", level(), dodged), true);
	}

	/** Chooses the next one, and sends it off when there is room for it. */
	private void send(ServerPlayer player) {
		if (chosen == null) {
			if (!fresh.isEmpty()) {
				chosen = fresh.poll();
			} else {
				java.util.List<Wave.Kind> known = java.util.Arrays.stream(Wave.Kind.values()).filter(k -> k.level <= level()).toList();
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
		Wave wave = launch(player, chosen, level());
		next = ticks + (chosen.alone() ? wave.passes() + 8 : chosen == Wave.Kind.NET ? gap(level()) + 12 : gap(level()));
		last = chosen;
		chosen = null;
	}

	private Wave launch(ServerPlayer player, Wave.Kind kind, int of) {
		Wave wave = Wave.of(ids++, kind, of, square.inside(player.position()).x, level.getRandom());
		coming.put(wave.id(), wave.passes() + GRACE);
		ServerPlayNetworking.send(player, new Payloads.Launch(wave));
		switch (kind) {
			case SPIN -> sound(player, SoundEvents.BEACON_ACTIVATE, 1.8f);
			case BIG -> {
				sound(player, SoundEvents.WARDEN_SONIC_CHARGE, 1.3f);
				boom = ticks + wave.warn();
			}
			case NET -> sound(player, SoundEvents.BEACON_POWER_SELECT, 0.6f);
			default -> sound(player, SoundEvents.BEACON_POWER_SELECT, kind == Wave.Kind.LOW ? 0.8f : kind == Wave.Kind.HIGH ? 1.6f : 1.2f);
		}
		return wave;
	}

	static void hit(ServerPlayer player, int wave) {
		LaserGame game = of(player);
		if (game == null || !game.coming.containsKey(wave)) {
			return; // of a game that is over
		}
		if (game.practice) {
			player.sendSystemMessage(Component.translatable("laserdodge.hit").withStyle(ChatFormatting.RED), true);
			game.sound(player, SoundEvents.PLAYER_HURT, 1.0f);
			stop(player);
			return;
		}
		game.out(player, Component.translatable("laserdodge.score", game.level(), game.dodged));
	}

	private void out(ServerPlayer player, Component why) {
		title(player, Component.translatable("laserdodge.out").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), why, 50);
		sound(player, SoundEvents.PLAYER_HURT, 1.0f);
		sound(player, SoundEvents.BEACON_DEACTIVATE, 0.8f);
		stop(player);
	}

	private void sound(ServerPlayer player, SoundEvent sound, float pitch) {
		level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(), sound, SoundSource.PLAYERS, 0.8f, pitch);
	}

	private static void title(ServerPlayer player, Component title, Component below, int ticks) {
		player.connection.send(new ClientboundSetTitlesAnimationPacket(0, ticks, 5));
		player.connection.send(new ClientboundSetSubtitleTextPacket(below == null ? Component.empty() : below));
		player.connection.send(new ClientboundSetTitleTextPacket(title == null ? Component.empty() : title));
	}
}
