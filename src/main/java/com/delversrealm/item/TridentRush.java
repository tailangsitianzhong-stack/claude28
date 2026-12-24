package com.delversrealm.item;

import com.delversrealm.DelversRealm;
import com.delversrealm.dungeon.Courses;
import com.delversrealm.network.TridentPayload;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.UseCooldown;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The rush with Poseidon's trident: straight ahead through everybody in the way, and a burst of water at the end. The
 * player's own client does the moving, as with any other walking, and walls and ledges stop it as usual; what it strikes
 * is up to the server. The times follow the motions "dash_start", "dash_loop" and "dash_end".
 */
public final class TridentRush {
	/** Ticks after the start: off the ground, the end of the first motion, slowing down, the last blow, over. */
	public static final int LEAP = 3;
	public static final int LOOP = 5;
	public static final int STOP = 11;
	public static final int BLOW = 13;
	public static final int END = 21;
	/** Blocks a tick while it lasts. */
	public static final double SPEED = 0.95;
	public static final int COOLDOWN = 120;
	/** The last blow: how far ahead of the player, how wide and how strong. */
	public static final double AHEAD = 2.9;
	public static final double BURST_RADIUS = 2.6;
	public static final float BURST_FORCE = 1.2f;
	/** How far ahead of the player the prongs are, and how far beside the way somebody is still struck. */
	private static final double PRONGS = 1.8;
	private static final double GIRTH = 0.7;

	private static final class Rush {
		final ServerLevel level;
		final long start;
		final Vec3 way;
		Vec3 last;
		final Set<Integer> passed = new HashSet<>();

		Rush(ServerPlayer player, Vec3 way) {
			this.level = player.level();
			this.start = level.getGameTime();
			this.way = way;
			this.last = player.position();
		}
	}

	private static final Map<UUID, Rush> RUSHES = new HashMap<>();
	/** Only there to ask the game how long the wait still is; it has one for the throw already. */
	private static ItemStack timer;

	private TridentRush() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> RUSHES.entrySet().removeIf(entry -> {
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			return player == null || !player.isAlive() || player.level() != entry.getValue().level || !tick(player, entry.getValue());
		}));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> RUSHES.clear());
	}

	public static boolean isRushing(ServerPlayer player) {
		return RUSHES.containsKey(player.getUUID());
	}

	private static ItemStack timer() {
		if (timer == null) {
			timer = new ItemStack(Items.TRIDENT);
			timer.set(DataComponents.USE_COOLDOWN, new UseCooldown(COOLDOWN / 20.0f, Optional.of(DelversRealm.id("trident_rush"))));
		}
		return timer;
	}

	/** The part of the wait that is left, from 1 to 0; known to both sides. */
	public static float waiting(Player player, float partialTick) {
		return player.getCooldowns().getCooldownPercent(timer(), partialTick);
	}

	public static boolean start(ServerPlayer player) {
		if (!player.getMainHandItem().is(ModItems.POSEIDON_TRIDENT) || player.isSpectator() || !player.isAlive() || player.isUsingItem() || player.isPassenger()
				|| player.isSleeping() || player.isFallFlying() || isRushing(player) || TridentThrow.isAway(player) || waiting(player, 0.0f) > 0.0f || Courses.refuses(player)) {
			return false;
		}
		Vec3 way = Vec3.directionFromRotation(0.0f, player.getYRot());
		RUSHES.put(player.getUUID(), new Rush(player, way));
		player.getCooldowns().addCooldown(timer(), COOLDOWN);
		WeaponSwings.occupy(player, END);
		WeaponSwings.send(player, new TridentPayload(player.getId(), TridentPayload.RUSH, player.position(), way, 0), true);
		WeaponSwings.sound(player, SoundEvents.TRIDENT_RIPTIDE_2.value(), 0.8f, 1.1f);
		return true;
	}

	/** False when it is over. */
	private static boolean tick(ServerPlayer player, Rush rush) {
		long age = rush.level.getGameTime() - rush.start;
		if (player.getMainHandItem().is(ModItems.POSEIDON_TRIDENT)) {
			if (age >= LEAP && age <= BLOW) {
				player.fallDistance = 0.0;
				sweep(player, rush);
			}
			if (age == BLOW) {
				burst(player, rush);
			}
		}
		rush.last = player.position();
		return age < END;
	}

	/** Strikes everybody between where the player was and the prongs now, each of them once. */
	private static void sweep(ServerPlayer player, Rush rush) {
		Vec3 up = new Vec3(0.0, player.getBbHeight() / 2.0, 0.0);
		Vec3 from = rush.last.add(up);
		Vec3 to = player.position().add(up).add(rush.way.scale(PRONGS));
		List<LivingEntity> met = rush.level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(GIRTH + 1.0), e -> {
			AABB box = e.getBoundingBox().inflate(GIRTH, player.getBbHeight() / 2.0, GIRTH);
			return !rush.passed.contains(e.getId()) && Targets.mayHit(player, e) && (box.contains(from) || box.clip(from, to).isPresent()) && player.hasLineOfSight(e);
		});
		for (LivingEntity enemy : met) {
			rush.passed.add(enemy.getId());
			WeaponSwings.hit(player, List.of(enemy), 1.0f, 1.0f, 0.4);
		}
		if (!met.isEmpty()) {
			WeaponSwings.sound(player, SoundEvents.TRIDENT_HIT, 0.8f, 1.2f);
		}
	}

	private static void burst(ServerPlayer player, Rush rush) {
		Vec3 middle = player.position().add(0.0, 0.8, 0.0);
		Vec3 centre = ScytheReap.clip(player, middle, middle.add(rush.way.scale(AHEAD)));
		if (centre.distanceTo(middle) > 0.4) {
			centre = centre.subtract(rush.way.scale(0.3));
		}
		Vec3 ground = ScytheReap.clip(player, centre, centre.add(0.0, -2.5, 0.0));
		TridentThrow.splash(rush.level, ground);
		WeaponSwings.send(player, new TridentPayload(player.getId(), TridentPayload.BURST, ground, rush.way, 0), true);
		List<LivingEntity> struck = TridentThrow.around(player, rush.level, centre, BURST_RADIUS, null);
		if (!struck.isEmpty()) {
			WeaponSwings.hit(player, struck, BURST_FORCE, 1.0f, 0.8);
		}
	}
}
