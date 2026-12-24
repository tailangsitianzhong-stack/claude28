package com.delversrealm.item;

import com.delversrealm.enemy.Immunity;
import com.delversrealm.network.BowPayload;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** An arrow of mist on its way: straight to what is under the crosshair, until it strikes somebody or a wall. */
final class MistArrow {
	/** Blocks a tick, and how far at most. */
	static final double SPEED = 2.1;
	static final double RANGE = 48.0;
	/** So much wider than they are everybody is for an arrow. */
	private static final double MARGIN = 0.3;
	/** What a level of Power adds to the damage (and the first a level more), of Punch to the push, and how long Flame burns, in seconds. */
	private static final float POWER = 0.08f;
	private static final double PUNCH = 0.4;
	private static final float FLAME = 5.0f;

	private static final List<MistArrow> ARROWS = new ArrayList<>();
	private static int last;

	private final ServerPlayer player;
	private final ServerLevel level;
	private final int id;
	private final Vec3 from;
	private final Vec3 way;
	private final double length;
	private final float damage;
	private final double push;
	private final boolean burns;
	/** What happens where it ends. */
	private final Consumer<Vec3> ended;
	private double travelled;

	private MistArrow(ServerPlayer player, float force, Consumer<Vec3> ended) {
		ItemStack bow = player.getMainHandItem();
		this.player = player;
		this.level = player.level();
		this.id = ++last;
		this.from = player.getEyePosition();
		this.way = player.getViewVector(1.0f);
		this.length = ScytheReap.clip(player, from, from.add(way.scale(RANGE))).distanceTo(from);
		this.damage = damage(player, force);
		this.push = 0.3 + PUNCH * enchanted(player, Enchantments.PUNCH);
		this.burns = enchanted(player, Enchantments.FLAME) > 0;
		this.ended = ended;
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (MistArrow arrow : List.copyOf(ARROWS)) {
				if (arrow.player.isRemoved() || arrow.player.level() != arrow.level || !arrow.fly()) {
					ARROWS.remove(arrow);
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> ARROWS.clear());
	}

	/** Lets one go; {@code what} says to the clients how it was shot. */
	static void shoot(ServerPlayer player, int what, float force, Consumer<Vec3> ended) {
		MistArrow arrow = new MistArrow(player, force, ended);
		leaves(player, what, arrow.id, arrow.from.add(arrow.way.scale(arrow.length)));
		if (arrow.fly()) {
			ARROWS.add(arrow);
		}
	}

	/** Any arrow leaves the bow: how that looks and sounds, and what it costs the bow. */
	static void leaves(ServerPlayer player, int what, int id, Vec3 to) {
		WeaponSwings.send(player, new BowPayload(player.getId(), what, id, to, 0), true);
		WeaponSwings.sound(player, SoundEvents.ARROW_SHOOT, 0.9f, 1.3f);
		WeaponSwings.sound(player, SoundEvents.BREEZE_SHOOT, 0.35f, 1.6f);
		player.getMainHandItem().hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
	}

	/** So many times the attack damage, more with Power. */
	static float damage(ServerPlayer player, float force) {
		int power = enchanted(player, Enchantments.POWER);
		return Techniques.damage(player) * force * (power > 0 ? 1.0f + POWER * (power + 1) : 1.0f);
	}

	private static int enchanted(ServerPlayer player, ResourceKey<Enchantment> enchantment) {
		return EnchantmentHelper.getItemEnchantmentLevel(player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment), player.getMainHandItem());
	}

	/** One tick of its way; false at the end. */
	private boolean fly() {
		Vec3 now = from.add(way.scale(travelled));
		travelled = Math.min(length, travelled + SPEED);
		Vec3 next = from.add(way.scale(travelled));
		LivingEntity enemy = level.getEntitiesOfClass(LivingEntity.class, new AABB(now, next).inflate(1.0), e -> Targets.mayHit(player, e) && away(e, now, next) < Double.MAX_VALUE)
				.stream().min(Comparator.comparingDouble(e -> away(e, now, next))).orElse(null);
		if (enemy != null) {
			strike(enemy, now.add(way.scale(away(enemy, now, next))));
			return false;
		}
		if (travelled < length) {
			return true;
		}
		level.playSound(null, next.x, next.y, next.z, SoundEvents.ARROW_HIT, SoundSource.PLAYERS, 0.5f, 1.5f);
		ended.accept(next.subtract(way.scale(Math.min(0.2, length)))); // not right in the wall
		return false;
	}

	/** How far on that piece of its way it meets somebody. */
	private static double away(LivingEntity enemy, Vec3 now, Vec3 next) {
		AABB box = enemy.getBoundingBox().inflate(MARGIN);
		return box.contains(now) ? 0.0 : box.clip(now, next).map(hit -> hit.distanceTo(now)).orElse(Double.MAX_VALUE);
	}

	private void strike(LivingEntity enemy, Vec3 at) {
		WeaponSwings.send(player, new BowPayload(player.getId(), BowPayload.HIT, id, at, 0), true);
		if (Techniques.cut(player, enemy, damage)) {
			enemy.knockback(push, -way.x, -way.z);
			if (burns && !Immunity.BURNING.covers(enemy)) {
				enemy.igniteForSeconds(FLAME);
			}
			WeaponSwings.sound(player, SoundEvents.ARROW_HIT_PLAYER, 0.4f, 1.4f);
		}
		level.playSound(null, at.x, at.y, at.z, SoundEvents.ARROW_HIT, SoundSource.PLAYERS, 0.8f, 1.3f);
		ended.accept(new Vec3(enemy.getX(), at.y, enemy.getZ()));
	}
}
