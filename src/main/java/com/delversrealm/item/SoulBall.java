package com.delversrealm.item;

import com.delversrealm.enemy.Immunity;
import com.delversrealm.network.SoulBallPayload;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A ball of fire from the soulfire staff on its way: it bends a little towards whoever it was thrown at, until it meets somebody or a wall. */
public final class SoulBall {
	/** Blocks a tick, for how many ticks at most, and by how much it can turn in one, in radians. */
	public static final double SPEED = 0.95;
	public static final int LASTS = 26;
	private static final double BEND = Math.toRadians(4.75);
	/** It seeks those at most so far, and so far to the side of the crosshair (the cosine), if nobody is under it. */
	private static final double SEEKS = 24.0;
	private static final double ASIDE = Math.cos(Math.toRadians(15.0));
	/** So much wider than they are everybody is for a ball. */
	private static final double MARGIN = 0.3;
	private static final double PUSH = 0.3;
	private static final float BURNS = 3.0f;

	private static final List<SoulBall> BALLS = new ArrayList<>();
	private static int last;

	private final ServerPlayer player;
	private final ServerLevel level;
	private final ItemStack staff;
	private final int id;
	private final float damage;
	private final LivingEntity target;
	private Vec3 at;
	private Vec3 way;
	private int age;

	private SoulBall(ServerPlayer player) {
		this.player = player;
		this.level = player.level();
		this.staff = player.getMainHandItem();
		this.id = ++last;
		this.damage = Techniques.damage(player);
		this.target = target(player);
		this.at = player.getEyePosition();
		this.way = player.getViewVector(1.0f);
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (SoulBall ball : List.copyOf(BALLS)) {
				if (ball.player.isRemoved() || ball.player.level() != ball.level || !ball.fly()) {
					BALLS.remove(ball);
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> BALLS.clear());
	}

	/** The staff lets one go, thrown from the right or, the second, from the left. */
	static void leaves(ServerPlayer player, boolean second) {
		SoulBall ball = new SoulBall(player);
		WeaponSwings.send(player, new SoulBallPayload(player.getId(), second ? SoulBallPayload.BOLT2 : SoulBallPayload.BOLT1, ball.id, ball.at, ball.way,
				ball.target == null ? -1 : ball.target.getId()), true);
		WeaponSwings.sound(player, SoundEvents.BLAZE_SHOOT, 0.5f, 1.4f);
		WeaponSwings.sound(player, SoundEvents.SOUL_ESCAPE.value(), 1.0f, 1.2f);
		if (ball.fly()) {
			BALLS.add(ball);
		}
	}

	/** Whom it is thrown at: whoever is under the crosshair, or else the one nearest to it; null for nobody. */
	static LivingEntity target(ServerPlayer player) {
		LivingEntity aimed = Targets.aimedAt(player, SEEKS);
		if (aimed != null) {
			return aimed;
		}
		Vec3 eye = player.getEyePosition();
		Vec3 view = player.getViewVector(1.0f);
		return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(SEEKS), e -> Targets.mayHit(player, e) && e.distanceTo(player) <= SEEKS
						&& middle(e).subtract(eye).normalize().dot(view) >= ASIDE && player.hasLineOfSight(e))
				.stream().max(Comparator.comparingDouble(e -> middle(e).subtract(eye).normalize().dot(view))).orElse(null);
	}

	/** What it bends to. */
	public static Vec3 middle(Entity entity) {
		return entity.position().add(0.0, entity.getBbHeight() * 0.55, 0.0);
	}

	/** The way it goes on after a tick, bent towards {@code goal} unless that is behind it already. Known to both sides. */
	public static Vec3 bend(Vec3 at, Vec3 way, Vec3 goal) {
		Vec3 to = goal.subtract(at).normalize();
		double angle = Math.acos(Mth.clamp(way.dot(to), -1.0, 1.0));
		if (angle < 1.0E-4 || angle > Math.PI / 2.0) {
			return way;
		}
		if (angle <= BEND) {
			return to;
		}
		return way.scale(Math.sin(angle - BEND)).add(to.scale(Math.sin(BEND))).normalize();
	}

	/** One tick of its way; false at the end. */
	private boolean fly() {
		if (target != null && target.isAlive() && target.level() == level) {
			way = bend(at, way, middle(target));
		}
		Vec3 end = at.add(way.scale(SPEED));
		Vec3 next = ScytheReap.clip(player, at, end);
		Vec3 now = at;
		LivingEntity enemy = level.getEntitiesOfClass(LivingEntity.class, new AABB(now, next).inflate(1.0), e -> Targets.mayHit(player, e) && away(e, now, next) < Double.MAX_VALUE)
				.stream().min(Comparator.comparingDouble(e -> away(e, now, next))).orElse(null);
		if (enemy != null) {
			Vec3 where = now.add(way.scale(away(enemy, now, next)));
			strike(enemy);
			burst(where);
			return false;
		}
		at = next;
		if (next.distanceToSqr(end) > 1.0E-6 || ++age >= LASTS) {
			burst(next);
			return false;
		}
		return true;
	}

	/** How far on that piece of its way it meets somebody. */
	private static double away(LivingEntity enemy, Vec3 now, Vec3 next) {
		AABB box = enemy.getBoundingBox().inflate(MARGIN);
		return box.contains(now) ? 0.0 : box.clip(now, next).map(hit -> hit.distanceTo(now)).orElse(Double.MAX_VALUE);
	}

	private void burst(Vec3 where) {
		WeaponSwings.send(player, new SoulBallPayload(player.getId(), SoulBallPayload.HIT, id, where, way, -1), true);
		level.playSound(null, where.x, where.y, where.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.4f, 1.5f);
	}

	/** It takes the place of a blow with the staff, so what the staff is enchanted with works. */
	private void strike(LivingEntity enemy) {
		DamageSource source = level.damageSources().playerAttack(player);
		Vec3 moving = enemy.getDeltaMovement();
		enemy.invulnerableTime = 0;
		if (!enemy.hurtServer(level, source, EnchantmentHelper.modifyDamage(level, staff, enemy, source, damage))) {
			return;
		}
		if (!(enemy instanceof Player)) {
			enemy.setDeltaMovement(moving);
		}
		enemy.knockback(EnchantmentHelper.modifyKnockback(level, staff, enemy, source, 0.0f) * 0.5 + PUSH, -way.x, -way.z);
		if (!Immunity.BURNING.covers(enemy)) {
			enemy.igniteForSeconds(BURNS);
		}
		EnchantmentHelper.doPostAttackEffectsWithItemSource(level, enemy, source, staff);
		if (player.getMainHandItem() == staff) {
			staff.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
		}
	}
}
