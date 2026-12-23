package com.delversrealm.item;

import com.delversrealm.network.TridentPayload;
import com.delversrealm.network.WeaponMotionPayload;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Throwing Poseidon's trident: it flies straight to where the player aims, bursts into water at the first enemy or wall and
 * comes back by itself. The item never leaves the player, so that it cannot get lost; the client shows the hand empty
 * meanwhile. The times follow the player's motions "throw" and "catch".
 */
public final class TridentThrow {
	/** When it leaves the hand and how long the motion takes, in ticks. */
	public static final int RELEASE = 8;
	public static final int THROW_TICKS = 16;
	/** How far into the motion the hand has it again, and how long that takes. */
	public static final int CATCH_AT = 3;
	public static final int CATCH_TICKS = 9;
	public static final int COOLDOWN = 60;
	public static final double RANGE = 28.0;
	/** Blocks a tick, there and back. */
	public static final double SPEED = 1.6;
	public static final double RETURN_SPEED = 2.0;
	/** Damage to whoever it strikes, and the part of that which those around take, as shares of the attack damage. */
	public static final float FORCE = 1.4f;
	public static final float BURST_SHARE = 0.6f;
	public static final double BURST_RADIUS = 2.6;
	/** An enemy is struck by what passes this close. */
	private static final double GIRTH = 0.35;

	private static final class Thrown {
		final ServerLevel level;
		final ItemStack weapon;
		final long start;
		Vec3 from;
		Vec3 way;
		double length;
		double travelled;
		float damage;
		/** When it is back in the hand; 0 until it turns round. */
		long back;
		boolean caught;

		Thrown(ServerLevel level, ItemStack weapon) {
			this.level = level;
			this.weapon = weapon;
			this.start = level.getGameTime();
		}
	}

	private static final Map<UUID, Thrown> THROWN = new HashMap<>();

	private TridentThrow() {}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(TridentPayload.TYPE, TridentPayload.CODEC);
		ServerTickEvents.END_SERVER_TICK.register(server -> THROWN.entrySet().removeIf(entry -> {
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			return player == null || !player.isAlive() || player.level() != entry.getValue().level || !tick(player, entry.getValue());
		}));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> THROWN.clear());
	}

	/** From raising the trident until it is caught again: nothing else can be done with it. */
	public static boolean isAway(ServerPlayer player) {
		return THROWN.containsKey(player.getUUID());
	}

	/** Raises the trident to throw it; false if it is too soon after the last time. */
	public static boolean start(ServerPlayer player) {
		ItemStack trident = player.getMainHandItem();
		if (!trident.is(ModItems.POSEIDON_TRIDENT) || player.isSpectator() || !player.isAlive() || player.getCooldowns().isOnCooldown(trident)
				|| isAway(player) || TridentRush.isRushing(player)) {
			return false;
		}
		THROWN.put(player.getUUID(), new Thrown(player.level(), trident));
		player.getCooldowns().addCooldown(trident, COOLDOWN);
		WeaponSwings.occupy(player, THROW_TICKS);
		WeaponSwings.show(player, WeaponMotionPayload.THROW, true);
		return true;
	}

	/** False when it is all over. */
	private static boolean tick(ServerPlayer player, Thrown thrown) {
		long now = thrown.level.getGameTime();
		if (thrown.back > 0) {
			if (!thrown.caught && now >= thrown.back) {
				thrown.caught = true;
				WeaponSwings.sound(player, SoundEvents.TRIDENT_RETURN, 1.0f, 1.0f);
			}
			return now < thrown.back + CATCH_TICKS - CATCH_AT;
		}
		if (thrown.from != null) {
			fly(player, thrown, Math.min(thrown.length, thrown.travelled + SPEED));
		} else if (now - thrown.start >= RELEASE) {
			if (player.getMainHandItem() != thrown.weapon) {
				return false; // put away before it was thrown
			}
			release(player, thrown);
		}
		return true;
	}

	private static void release(ServerPlayer player, Thrown thrown) {
		Vec3 eye = player.getEyePosition();
		thrown.from = eye.add(0.0, -0.3, 0.0);
		thrown.way = ScytheReap.way(player, thrown.from, RANGE);
		thrown.length = ScytheReap.clip(player, thrown.from, thrown.from.add(thrown.way.scale(RANGE))).distanceTo(thrown.from);
		thrown.damage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE) * FORCE;
		thrown.travelled = 0.0;
		double shown = Math.min(1.3, thrown.length);
		send(player, TridentPayload.THROWN, thrown.from.add(thrown.way.scale(shown)), thrown.from.add(thrown.way.scale(thrown.length)), 0);
		WeaponSwings.sound(player, SoundEvents.TRIDENT_THROW.value(), 1.0f, 0.9f);
		fly(player, thrown, shown);
	}

	/** On to that distance along its way, unless there is something before. */
	private static void fly(ServerPlayer player, Thrown thrown, double to) {
		Vec3 here = thrown.from.add(thrown.way.scale(thrown.travelled));
		Vec3 there = thrown.from.add(thrown.way.scale(to));
		LivingEntity first = null;
		double nearest = Double.MAX_VALUE;
		for (LivingEntity enemy : thrown.level.getEntitiesOfClass(LivingEntity.class, new AABB(here, there).inflate(1.0), e -> Targets.mayHit(player, e))) {
			AABB box = enemy.getBoundingBox().inflate(GIRTH);
			Optional<Vec3> hit = box.contains(here) ? Optional.of(here) : box.clip(here, there);
			if (hit.isPresent() && hit.get().distanceToSqr(here) < nearest) {
				first = enemy;
				nearest = hit.get().distanceToSqr(here);
			}
		}
		thrown.travelled = first != null ? thrown.travelled + Math.sqrt(nearest) : to;
		Vec3 at = thrown.from.add(thrown.way.scale(thrown.travelled));
		boolean wall = thrown.travelled >= thrown.length && thrown.length < RANGE - 1.0E-3;
		if (first == null && thrown.travelled < thrown.length) {
			return;
		}
		if (first != null || wall) {
			burst(player, thrown, first, at);
		}
		// never back before the motion of the throw is over
		long now = thrown.level.getGameTime();
		int ticks = (int) Math.max(Math.ceil(at.distanceTo(player.getEyePosition()) / RETURN_SPEED), thrown.start + THROW_TICKS + CATCH_AT - now);
		thrown.back = now + ticks;
		WeaponSwings.occupy(player, ticks + CATCH_TICKS - CATCH_AT);
		send(player, first != null || wall ? TridentPayload.STRUCK : TridentPayload.TURNED, at, Vec3.ZERO, ticks);
	}

	private static void burst(ServerPlayer player, Thrown thrown, LivingEntity first, Vec3 at) {
		// a little before the wall, so that what stands in front of it is in sight
		Vec3 centre = first != null ? first.getBoundingBox().getCenter() : at.subtract(thrown.way.scale(0.3));
		List<LivingEntity> struck = around(player, thrown.level, centre, BURST_RADIUS, first);
		thrown.level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.0f, 0.9f);
		splash(thrown.level, at);
		if (struck.isEmpty()) {
			return;
		}
		if (player.getMainHandItem() == thrown.weapon) {
			WeaponSwings.hit(player, struck, FORCE, BURST_SHARE, 0.5);
			return;
		}
		for (int i = 0; i < struck.size(); i++) { // something else in the hand by now: plain damage
			struck.get(i).invulnerableTime = 0;
			struck.get(i).hurtServer(thrown.level, thrown.level.damageSources().playerAttack(player), thrown.damage * (i == 0 ? 1.0f : BURST_SHARE));
		}
	}

	/** Those a burst reaches from there, {@code first} (or else the nearest) first. */
	static List<LivingEntity> around(ServerPlayer player, ServerLevel level, Vec3 centre, double radius, LivingEntity first) {
		return level.getEntitiesOfClass(LivingEntity.class, new AABB(centre, centre).inflate(radius), e -> Targets.mayHit(player, e)
						&& (e == first || e.getBoundingBox().distanceToSqr(centre) <= radius * radius && clear(player, centre, e)))
				.stream().sorted(Comparator.<LivingEntity>comparingInt(e -> e == first ? 0 : 1).thenComparingDouble(e -> e.distanceToSqr(centre))).toList();
	}

	private static boolean clear(ServerPlayer player, Vec3 from, LivingEntity to) {
		Vec3 middle = to.getBoundingBox().getCenter();
		return ScytheReap.clip(player, from, middle).distanceToSqr(middle) < 0.01;
	}

	static void splash(ServerLevel level, Vec3 at) {
		level.sendParticles(net.minecraft.core.particles.ParticleTypes.SPLASH, at.x, at.y, at.z, 40, 0.8, 0.4, 0.8, 0.2);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 0.5f, 1.2f);
	}

	private static void send(ServerPlayer player, int step, Vec3 at, Vec3 to, int ticks) {
		WeaponSwings.send(player, new TridentPayload(player.getId(), step, at, to, ticks), true);
	}
}
