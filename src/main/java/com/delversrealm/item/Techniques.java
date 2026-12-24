package com.delversrealm.item;

import com.delversrealm.DelversRealm;
import com.delversrealm.dungeon.Courses;
import com.delversrealm.item.WeaponSwings.Style;
import com.delversrealm.network.TechniquePayload;
import com.delversrealm.network.TechniqueShowPayload;
import com.delversrealm.network.WeaponMotionPayload;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Starts and goes on with the {@link Technique}s, one at a time for each player; what they do is in the class of each weapon. */
public final class Techniques {
	/** A key held any longer than this counts as let go. */
	public static final int LONGEST = 200;
	/** One asked for a little too early, because the server lags behind, starts by itself within so many ticks. */
	private static final int EARLY = 8;

	/** A technique under way. */
	static final class Run {
		final Technique technique;
		final ItemStack weapon;
		final ServerLevel level;
		final long start;
		/** When the key was let go, in ticks after the start; -1 until then. */
		int let = -1;
		/** Whatever the technique has to remember. */
		int step;
		long mark;
		Vec3 at;
		float yaw;
		LivingEntity target;

		Run(Technique technique, ServerPlayer player) {
			this.technique = technique;
			this.weapon = player.getMainHandItem();
			this.level = player.level();
			this.start = level.getGameTime();
		}

		int age() {
			return (int) (level.getGameTime() - start);
		}
	}

	private static final class Asked {
		final int key;
		final long until;
		boolean let;

		Asked(int key, long until) {
			this.key = key;
			this.until = until;
		}
	}

	private static final Identifier BUSY = DelversRealm.id("technique/busy");
	private static final Identifier SURGING = DelversRealm.id("technique/surging");
	private static ItemStack busy;
	private static ItemStack surging;

	private static final Map<UUID, Run> RUNS = new HashMap<>();
	private static final Map<UUID, Asked> ASKED = new HashMap<>();

	private Techniques() {}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(TechniquePayload.TYPE, TechniquePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(TechniqueShowPayload.TYPE, TechniqueShowPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(TechniquePayload.TYPE, (payload, context) -> {
			if (payload.down()) {
				press(context.player(), payload.key());
			} else {
				letGo(context.player());
			}
		});
		ThunderStorm.init();
		SunBreak.init();
		GreatCut.init();
		SandDance.init();
		MistBow.init();
		KingAxe.init();
		SoulFire.init();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			RUNS.entrySet().removeIf(entry -> {
				ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
				return player == null || !tick(player, entry.getValue());
			});
			// a technique that starts now may do its first step in the next tick only
			for (UUID id : List.copyOf(ASKED.keySet())) {
				ServerPlayer player = server.getPlayerList().getPlayer(id);
				Asked asked = ASKED.get(id);
				if (player == null || player.level().getGameTime() > asked.until) {
					ASKED.remove(id);
				} else if (isFree(player)) {
					ASKED.remove(id);
					if (press(player, asked.key) && asked.let) {
						letGo(player);
					}
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			RUNS.clear();
			ASKED.clear();
		});
	}

	// ------------------------------------------------------------------ known to both sides

	/** Whether the player is in the middle of a technique, so that the weapon does nothing else. */
	public static boolean isBusy(Player player) {
		if (busy == null) {
			busy = Technique.timer(BUSY);
		}
		return player.getCooldowns().isOnCooldown(busy);
	}

	/** How much is left of the time in which the thunder sword blinks, from 1 to 0. */
	public static float surging(Player player, float partialTick) {
		if (surging == null) {
			surging = Technique.timer(SURGING);
		}
		return player.getCooldowns().getCooldownPercent(surging, partialTick);
	}

	/** How much force has been gathered after holding the key for {@code held} ticks: from 0 when the weapon is up to 1. */
	public static float power(int held, int raise, int full) {
		return Math.clamp((held - raise / 2.0f) / (full - raise / 2.0f), 0.0f, 1.0f);
	}

	// ------------------------------------------------------------------ on the server

	static Run running(ServerPlayer player) {
		return RUNS.get(player.getUUID());
	}

	private static boolean isFree(ServerPlayer player) {
		return !RUNS.containsKey(player.getUUID()) && WeaponSwings.isFree(player);
	}

	/** The key was pressed; false if nothing starts now. */
	public static boolean press(ServerPlayer player, int key) {
		Style style = Style.of(player.getMainHandItem());
		Technique technique = style == null ? null : Technique.of(style, key);
		if (technique == null || player.isSpectator() || !player.isAlive() || player.isUsingItem() || player.isSleeping() || player.isFallFlying() || player.isPassenger()
				|| ThunderDash.isDashing(player) || HammerThrow.isAway(player) || !technique.ready(player)) {
			return false;
		}
		if (technique.travels() && Courses.refuses(player)) {
			return false;
		}
		if (!isFree(player)) {
			ASKED.put(player.getUUID(), new Asked(key, player.level().getGameTime() + EARLY));
			return false;
		}
		Run run = new Run(technique, player);
		if (style == Style.TWIN && !SandDance.start(player, run)) {
			return false;
		}
		RUNS.put(player.getUUID(), run);
		if (technique == Technique.SURGE && surging(player, 0.0f) > 0.0f) {
			run.step = ThunderStorm.BLINKS;
		} else if (!technique.held || technique == Technique.WHIRL || technique == Technique.SPIN) {
			cool(player, technique);
		}
		switch (technique) {
			case STORM, SURGE -> ThunderStorm.start(player, run);
			case FISSURE, SUN_BREAK -> SunBreak.start(player, run);
			case WHIRL, GREAT_REAP -> UmbralStorm.start(player, run);
			case ARROW_RAIN, BACKSTEP, MIST -> MistBow.start(player, run);
			case SPIN, ROOT_BIND, GUARD_BREAK, AXE_THROW -> KingAxe.start(player, run);
			case PILLAR, HEAL, EMPOWER, FLAME_RING -> SoulFire.start(player, run);
			case VANISH, FRENZY, SANDSTORM, BLADES -> {
			}
		}
		return true;
	}

	/** The key was let go. */
	public static void letGo(ServerPlayer player) {
		Asked asked = ASKED.get(player.getUUID());
		if (asked != null) {
			asked.let = true;
		}
		Run run = RUNS.get(player.getUUID());
		if (run != null && run.let < 0) {
			run.let = run.age();
		}
	}

	private static boolean tick(ServerPlayer player, Run run) {
		if (!player.isAlive() || player.level() != run.level || player.getMainHandItem() != run.weapon) {
			player.getCooldowns().removeCooldown(BUSY);
			WeaponSwings.occupy(player, 0);
			WeaponSwings.show(player, WeaponMotionPayload.STOP, true);
			return false;
		}
		if (run.let < 0 && run.age() >= LONGEST) {
			run.let = run.age();
		}
		boolean on = switch (run.technique) {
			case STORM, SURGE -> ThunderStorm.tick(player, run);
			case FISSURE, SUN_BREAK -> SunBreak.tick(player, run);
			case WHIRL, GREAT_REAP -> UmbralStorm.tick(player, run);
			case VANISH, FRENZY, SANDSTORM, BLADES -> SandDance.tick(player, run);
			case ARROW_RAIN, BACKSTEP, MIST -> MistBow.tick(player, run);
			case SPIN, ROOT_BIND, GUARD_BREAK, AXE_THROW -> KingAxe.tick(player, run);
			case PILLAR, HEAL, EMPOWER, FLAME_RING -> SoulFire.tick(player, run);
		};
		if (!on) {
			player.getCooldowns().removeCooldown(BUSY);
		}
		return on;
	}

	/** Nothing else can be done with the weapon for so many ticks. */
	static void occupy(ServerPlayer player, int ticks) {
		WeaponSwings.occupy(player, ticks);
		player.getCooldowns().addCooldown(BUSY, ticks);
	}

	static void cool(ServerPlayer player, Technique technique) {
		player.getCooldowns().addCooldown(technique.id, ArmorEffects.wait(player, technique));
	}

	static void surge(ServerPlayer player, int ticks) {
		player.getCooldowns().addCooldown(SURGING, ticks);
	}

	static void show(ServerPlayer player, int what, Vec3 at, Vec3 to, float turn, float size, int ticks) {
		WeaponSwings.send(player, new TechniqueShowPayload(player.getId(), what, at, to, turn, size, ticks), true);
	}

	static float damage(ServerPlayer player) {
		return (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
	}

	/** Hurts somebody whatever has hurt them just before, and without pushing them out of the way of what follows; false if it did not. */
	static boolean cut(ServerPlayer player, LivingEntity enemy, float damage) {
		Vec3 moving = enemy.getDeltaMovement();
		enemy.invulnerableTime = 0;
		boolean hurt = enemy.hurtServer(player.level(), player.level().damageSources().playerAttack(player), damage);
		if (hurt && !(enemy instanceof Player)) {
			enemy.setDeltaMovement(moving);
		}
		return hurt;
	}
}
