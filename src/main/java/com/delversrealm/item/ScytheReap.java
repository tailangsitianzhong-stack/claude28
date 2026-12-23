package com.delversrealm.item;

import com.delversrealm.network.ScytheReapPayload;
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
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The cut the umbral scythe sends flying: a full blow, whether it strikes anybody or only the air, releases a crescent
 * that flies ahead through all enemies until a wall or the end of its range. The blow itself is the game's own; the
 * client announces it just before (see {@link ScytheReapPayload}).
 */
public final class ScytheReap {
	/** When the blade sweeps past in front, and how long a sweep takes, in ticks. */
	public static final int RELEASE = 5;
	public static final int LENGTH = 12;
	/** How far the cut flies and how far each tick. */
	public static final double RANGE = 10.0;
	public static final double SPEED = 1.0;
	/** The crescent is three blocks wide; it starts to show this far ahead. */
	private static final double HALF_WIDTH = 1.5;
	private static final double HALF_HEIGHT = 0.6;
	public static final double SHOWN_FROM = 1.6;
	/** Share of the attack damage that those in its way take. */
	public static final float SHARE = 0.6f;

	private static final class Sweep {
		long start;
		int aimed;
		/** The one the blow itself struck: the cut does not hurt that one again. */
		int struck = -1;
		boolean released;
	}

	private static final class Cut {
		ServerPlayer player;
		ServerLevel level;
		Vec3 from;
		Vec3 way;
		double length;
		double travelled;
		float damage;
		ItemStack weapon;
		boolean worn;
		final Set<Integer> passed = new HashSet<>();
	}

	private static final Map<UUID, Sweep> SWEEPS = new HashMap<>();
	private static final List<Cut> CUTS = new ArrayList<>();

	private ScytheReap() {}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(ScytheReapPayload.TYPE, ScytheReapPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ScytheSlashPayload.TYPE, ScytheSlashPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ScytheReapPayload.TYPE,
				(payload, context) -> reap(context.player(), payload.step(), payload.aimed()));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			SWEEPS.entrySet().removeIf(entry -> {
				ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
				return player == null || !player.isAlive() || !tick(player, entry.getValue());
			});
			CUTS.removeIf(cut -> cut.player.isRemoved() || cut.player.level() != cut.level || !fly(cut));
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			SWEEPS.clear();
			CUTS.clear();
		});
	}

	/** Starts a sweep that sends a cut flying; false if the scythe is not ready for one. */
	public static boolean reap(ServerPlayer player, int step, int aimed) {
		if (step < 0 || step > 1 || !player.getMainHandItem().is(ModItems.UMBRAL_SCYTHE) || player.isSpectator() || !player.isAlive() || player.isUsingItem()) {
			return false;
		}
		long now = player.level().getGameTime();
		Sweep last = SWEEPS.get(player.getUUID());
		// a little leeway: client and server do not count the ticks in step
		if (last != null && now - last.start < LENGTH - 3 || player.getAttackStrengthScale(0.5f) < 0.8f) {
			return false;
		}
		Sweep sweep = new Sweep();
		sweep.start = now;
		sweep.aimed = aimed;
		SWEEPS.put(player.getUUID(), sweep);
		WeaponMotionPayload motion = new WeaponMotionPayload(player.getId(), step == 0 ? WeaponMotionPayload.REAP : WeaponMotionPayload.REAP_BACK);
		send(player, motion, false);
		return true;
	}

	/** The blow of a sweep has hit somebody. */
	static void struck(ServerPlayer player, Entity target) {
		Sweep sweep = SWEEPS.get(player.getUUID());
		if (sweep != null && !sweep.released) {
			sweep.struck = target.getId();
		}
	}

	private static boolean tick(ServerPlayer player, Sweep sweep) {
		long age = player.level().getGameTime() - sweep.start;
		if (age >= RELEASE && !sweep.released) {
			sweep.released = true;
			if (player.getMainHandItem().is(ModItems.UMBRAL_SCYTHE)) {
				release(player, sweep);
			}
		}
		return age < LENGTH;
	}

	private static void release(ServerPlayer player, Sweep sweep) {
		Cut cut = new Cut();
		cut.player = player;
		cut.level = player.level();
		cut.from = player.position().add(0.0, 1.0, 0.0);
		cut.way = way(player, cut.from, sweep.aimed);
		cut.weapon = player.getMainHandItem();
		cut.damage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE) * SHARE;
		if (sweep.struck >= 0) {
			cut.passed.add(sweep.struck);
		}
		HitResult wall = cut.level.clip(new ClipContext(cut.from, cut.from.add(cut.way.scale(RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		cut.length = wall.getType() == HitResult.Type.MISS ? RANGE : wall.getLocation().distanceTo(cut.from);
		cut.travelled = 0.0;
		Vec3 shown = cut.from.add(cut.way.scale(Math.min(SHOWN_FROM, cut.length)));
		send(player, new ScytheSlashPayload(shown, cut.from.add(cut.way.scale(cut.length))), true);
		cut.level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0f, 0.5f);
		cut.level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.6f, 1.4f);
		strike(cut, 0.0, Math.min(SHOWN_FROM, cut.length));
		cut.travelled = Math.min(SHOWN_FROM, cut.length);
		if (cut.travelled < cut.length) {
			CUTS.add(cut);
		}
	}

	/** At the enemy aimed at; otherwise where the player looks, but never down into the ground. */
	private static Vec3 way(ServerPlayer player, Vec3 from, int aimed) {
		if (player.level().getEntity(aimed) instanceof LivingEntity target && target.isAlive()
				&& target.getBoundingBox().distanceToSqr(from) <= (RANGE + 2.0) * (RANGE + 2.0) && player.hasLineOfSight(target)) {
			Vec3 to = target.getBoundingBox().getCenter().subtract(from);
			if (to.lengthSqr() > 1.0E-4) {
				return to.normalize();
			}
		}
		Vec3 look = player.getViewVector(1.0f);
		return look.y < 0.0 ? Vec3.directionFromRotation(0.0f, player.getYRot()) : look;
	}

	/** One tick of the flight; false at the end. */
	private static boolean fly(Cut cut) {
		double to = Math.min(cut.length, cut.travelled + SPEED);
		strike(cut, cut.travelled, to);
		cut.travelled = to;
		return to < cut.length;
	}

	/** Hurts the enemies between those two distances along the way. */
	private static void strike(Cut cut, double near, double far) {
		ServerPlayer player = cut.player;
		AABB area = new AABB(cut.from.add(cut.way.scale(near)), cut.from.add(cut.way.scale(far))).inflate(HALF_WIDTH + 1.0, HALF_HEIGHT + 2.0, HALF_WIDTH + 1.0);
		for (LivingEntity enemy : cut.level.getEntitiesOfClass(LivingEntity.class, area, e -> e instanceof Enemy && e.isAlive() && e.isAttackable()
				&& !cut.passed.contains(e.getId()) && !player.isAlliedTo(e) && !(e instanceof NeutralMob neutral && !neutral.isAngry()))) {
			Vec3 to = enemy.getBoundingBox().getCenter().subtract(cut.from);
			double half = enemy.getBbWidth() / 2.0;
			double along = to.dot(cut.way);
			Vec3 aside = to.subtract(cut.way.scale(along));
			if (along < near - half || along > far + half || aside.multiply(1.0, 0.0, 1.0).length() > HALF_WIDTH + half
					|| Math.abs(aside.y) > HALF_HEIGHT + enemy.getBbHeight() / 2.0 || !player.hasLineOfSight(enemy)) {
				continue;
			}
			cut.passed.add(enemy.getId());
			enemy.invulnerableTime = 0;
			if (enemy.hurtServer(cut.level, cut.level.damageSources().playerAttack(player), cut.damage)) {
				enemy.knockback(0.3, -cut.way.x, -cut.way.z);
				// the scythe wears by one for a sweep whose cut hurts anybody
				if (!cut.worn && player.getMainHandItem() == cut.weapon) {
					cut.worn = true;
					cut.weapon.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
				}
			}
		}
	}

	private static void send(ServerPlayer player, CustomPacketPayload payload, boolean own) {
		for (ServerPlayer viewer : PlayerLookup.around(player.level(), player.position(), 64.0)) {
			if ((own || viewer != player) && ServerPlayNetworking.canSend(viewer, payload.type())) {
				ServerPlayNetworking.send(viewer, payload);
			}
		}
	}
}
