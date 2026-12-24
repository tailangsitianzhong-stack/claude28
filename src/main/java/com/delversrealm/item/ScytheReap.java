package com.delversrealm.item;

import com.delversrealm.network.ScytheSlashPayload;
import com.delversrealm.network.WeaponMotionPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The cut the umbral scythe sends flying with the use key: a wide crescent that flies exactly to where the player aims,
 * through everybody in its way, until a wall or the end of its range.
 */
public final class ScytheReap {
	/** When the blade sweeps past in front, how long a sweep takes and when the next cut can be sent, in ticks. */
	public static final int RELEASE = 5;
	public static final int LENGTH = 12;
	public static final int COOLDOWN = 20;
	/** How far the cut flies and how far each tick. */
	public static final double RANGE = 24.0;
	public static final double SPEED = 1.5;
	public static final double WIDTH = 5.0;
	private static final double HALF_HEIGHT = 0.8;
	/** It starts to show this far ahead. */
	private static final double SHOWN_FROM = 1.6;
	/** Share of the attack damage that those in its way take. */
	public static final float SHARE = 0.6f;

	private static final class Cut {
		ServerPlayer player;
		ServerLevel level;
		Vec3 from;
		Vec3 way;
		/** To the right of the way, and up from it. */
		Vec3 side;
		Vec3 up;
		double length;
		double travelled;
		float damage;
		ItemStack weapon;
		boolean worn;
		final Set<Integer> passed = new HashSet<>();
	}

	/** Sweeps that have yet to release their cut: when they do. */
	private static final Map<UUID, Long> SWEEPS = new HashMap<>();
	/** Which way the last sweep of a player went. */
	private static final Map<UUID, Boolean> BACK = new HashMap<>();
	private static final List<Cut> CUTS = new ArrayList<>();

	private ScytheReap() {}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(ScytheSlashPayload.TYPE, ScytheSlashPayload.CODEC);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			SWEEPS.entrySet().removeIf(entry -> {
				ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
				if (player == null || !player.isAlive()) {
					return true;
				}
				if (player.level().getGameTime() < entry.getValue()) {
					return false;
				}
				if (player.getMainHandItem().is(ModItems.UMBRAL_SCYTHE)) {
					release(player);
				}
				return true;
			});
			CUTS.removeIf(cut -> cut.player.isRemoved() || cut.player.level() != cut.level || !fly(cut));
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			SWEEPS.clear();
			BACK.clear();
			CUTS.clear();
		});
	}

	/** Starts a sweep that sends a cut flying; false if it is too soon after the last. */
	public static boolean reap(ServerPlayer player) {
		ItemStack scythe = player.getMainHandItem();
		if (!scythe.is(ModItems.UMBRAL_SCYTHE) || player.isSpectator() || !player.isAlive() || player.getCooldowns().isOnCooldown(scythe)
				|| Techniques.isBusy(player) || HammerThrow.isAway(player)) {
			return false;
		}
		SWEEPS.put(player.getUUID(), player.level().getGameTime() + RELEASE);
		player.getCooldowns().addCooldown(scythe, COOLDOWN);
		WeaponSwings.occupy(player, LENGTH);
		boolean back = BACK.merge(player.getUUID(), false, (last, start) -> !last);
		WeaponSwings.show(player, back ? WeaponMotionPayload.REAP_BACK : WeaponMotionPayload.REAP, true);
		return true;
	}

	private static void release(ServerPlayer player) {
		Cut cut = new Cut();
		cut.player = player;
		cut.level = player.level();
		cut.from = player.getEyePosition().add(0.0, -0.35, 0.0);
		cut.way = way(player, cut.from, RANGE);
		cut.side = Vec3.directionFromRotation(0.0f, player.getYRot() + 90.0f);
		cut.up = cut.side.cross(cut.way);
		cut.weapon = player.getMainHandItem();
		cut.damage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE) * SHARE;
		cut.length = clip(player, cut.from, cut.from.add(cut.way.scale(RANGE))).distanceTo(cut.from);
		Vec3 shown = cut.from.add(cut.way.scale(Math.min(SHOWN_FROM, cut.length)));
		WeaponSwings.send(player, new ScytheSlashPayload(shown, cut.from.add(cut.way.scale(cut.length))), true);
		WeaponSwings.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.5f);
		WeaponSwings.sound(player, SoundEvents.SOUL_ESCAPE.value(), 0.6f, 1.4f);
		cut.travelled = Math.min(SHOWN_FROM, cut.length);
		strike(cut, 0.0, cut.travelled);
		if (cut.travelled < cut.length) {
			CUTS.add(cut);
		}
	}

	/** From there to the spot under the crosshair. */
	static Vec3 way(ServerPlayer player, Vec3 from, double range) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getViewVector(1.0f);
		Vec3 spot = clip(player, eye, eye.add(look.scale(range)));
		return spot.distanceTo(eye) < 2.0 ? look : spot.subtract(from).normalize();
	}

	static Vec3 clip(ServerPlayer player, Vec3 from, Vec3 to) {
		HitResult wall = player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		return wall.getLocation();
	}

	/** One tick of the flight; false at the end. */
	private static boolean fly(Cut cut) {
		double to = Math.min(cut.length, cut.travelled + SPEED);
		strike(cut, cut.travelled, to);
		cut.travelled = to;
		return to < cut.length;
	}

	/** Hurts those between these two distances along the way. */
	private static void strike(Cut cut, double near, double far) {
		ServerPlayer player = cut.player;
		AABB area = new AABB(cut.from.add(cut.way.scale(near)), cut.from.add(cut.way.scale(far))).inflate(WIDTH / 2.0 + 1.0);
		for (LivingEntity enemy : cut.level.getEntitiesOfClass(LivingEntity.class, area, e -> !cut.passed.contains(e.getId()) && Targets.mayHit(player, e))) {
			Vec3 to = enemy.getBoundingBox().getCenter().subtract(cut.from);
			double half = enemy.getBbWidth() / 2.0;
			double along = to.dot(cut.way);
			if (along < near - half || along > far + half || Math.abs(to.dot(cut.side)) > WIDTH / 2.0 + half
					|| Math.abs(to.dot(cut.up)) > HALF_HEIGHT + enemy.getBbHeight() / 2.0 || !player.hasLineOfSight(enemy)) {
				continue;
			}
			cut.passed.add(enemy.getId());
			enemy.invulnerableTime = 0;
			if (enemy.hurtServer(cut.level, cut.level.damageSources().playerAttack(player), cut.damage)) {
				enemy.knockback(0.3, -cut.way.x, -cut.way.z);
				// the scythe wears by one for a cut that hurts anybody
				if (!cut.worn && player.getMainHandItem() == cut.weapon) {
					cut.worn = true;
					cut.weapon.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
				}
			}
		}
	}
}
