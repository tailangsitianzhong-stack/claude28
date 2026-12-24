package com.delversrealm.item;

import com.delversrealm.dungeon.Courses;
import com.delversrealm.enemy.Immunity;
import com.delversrealm.network.WhipPayload;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The vine of the verdant whip: it winds round whoever the player aims at and pulls them close. Those too big or heavy
 * for that stay where they are, and the player flies to them instead; the player's own client does that moving. The
 * times follow the motion "lash".
 */
public final class WhipPull {
	/** Ticks after the start: the vine is round the target, the tug, over. */
	public static final int GRIP = 7;
	public static final int TUG = 10;
	public static final int LENGTH = 17;
	/** How long a pulled one is on its way, and the player at most. */
	private static final int DRAGGED = 6;
	public static final int FLIGHT = 14;
	/** Blocks a tick of the player's flight. */
	public static final double SPEED = 0.95;
	public static final double RANGE = 10.0;
	public static final int COOLDOWN = 60;
	/** Room left between the two in the end. */
	private static final double GAP = 1.5;
	public static final float SHARE = 0.6f;

	private static final class Pull {
		final ServerLevel level;
		final long start;
		final LivingEntity target;
		final boolean heavy;

		Pull(ServerPlayer player, LivingEntity target) {
			this.level = player.level();
			this.start = level.getGameTime();
			this.target = target;
			this.heavy = isHeavy(target);
		}
	}

	private static final Map<UUID, Pull> PULLS = new HashMap<>();

	private WhipPull() {}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(WhipPayload.TYPE, WhipPayload.CODEC);
		ServerTickEvents.END_SERVER_TICK.register(server -> PULLS.entrySet().removeIf(entry -> {
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			return player == null || !player.isAlive() || player.level() != entry.getValue().level || !tick(player, entry.getValue());
		}));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> PULLS.clear());
	}

	/** Whether vines and thorns cannot move or hold it: golems, guardians and bosses. Other players decide themselves where they are. */
	static boolean isHeavy(LivingEntity target) {
		return Immunity.BINDING.covers(target) || !(target instanceof Mob) || target.getBbWidth() > 1.4f || target.getBbHeight() > 3.2f || target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 0.8;
	}

	static boolean isPulling(ServerPlayer player) {
		return PULLS.containsKey(player.getUUID());
	}

	public static boolean start(ServerPlayer player, LivingEntity target) {
		ItemStack whip = player.getMainHandItem();
		if (!whip.is(ModItems.VERDANT_WHIP) || player.isSpectator() || !player.isAlive() || player.isUsingItem() || player.isPassenger() || player.isSleeping()
				|| player.isFallFlying() || isPulling(player) || WhipThorns.isStriking(player) || player.getCooldowns().isOnCooldown(whip)
				|| !Targets.mayHit(player, target) || Courses.refuses(player)) {
			return false;
		}
		PULLS.put(player.getUUID(), new Pull(player, target));
		player.getCooldowns().addCooldown(whip, COOLDOWN);
		WeaponSwings.occupy(player, LENGTH);
		WeaponSwings.send(player, new WhipPayload(player.getId(), WhipPayload.PULL, target.position().add(0.0, target.getBbHeight() * 0.6, 0.0)), true);
		WeaponSwings.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 1.7f);
		return true;
	}

	/** False when it is over. */
	private static boolean tick(ServerPlayer player, Pull pull) {
		int age = (int) (pull.level.getGameTime() - pull.start);
		LivingEntity target = pull.target;
		if (age < GRIP) {
			return true;
		}
		if (!target.isAlive() || target.level() != pull.level || age <= TUG && !player.getMainHandItem().is(ModItems.VERDANT_WHIP)) {
			return false;
		}
		if (age == GRIP) {
			if (target.distanceTo(player) > RANGE + 3.0 || !player.hasLineOfSight(target)) {
				return false; // got away
			}
			pull.level.sendParticles(ParticleTypes.HAPPY_VILLAGER, target.getX(), target.getY(0.6), target.getZ(), 12, target.getBbWidth() * 0.5, 0.3, target.getBbWidth() * 0.5, 0.0);
			pull.level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.VINE_PLACE, player.getSoundSource(), 1.2f, 0.8f);
		}
		if (age == TUG) {
			target.invulnerableTime = 0;
			if (target.hurtServer(pull.level, pull.level.damageSources().playerAttack(player), (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE) * SHARE)) {
				player.getMainHandItem().hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
			}
			WeaponSwings.sound(player, SoundEvents.FISHING_BOBBER_RETRIEVE, 1.0f, 0.7f);
			if (pull.heavy) {
				WeaponSwings.send(player, new WhipPayload(player.getId(), WhipPayload.FLY, landing(player, target)), true);
			}
		}
		if (age >= TUG) {
			if (pull.heavy) {
				player.fallDistance = 0.0;
				return age < TUG + FLIGHT;
			}
			drag(player, target, age - TUG);
			return age < TUG + DRAGGED;
		}
		return true;
	}

	/** Where a flight to {@code target} ends: beside it, but no further off than there is ground to stand on. */
	private static Vec3 landing(ServerPlayer player, LivingEntity target) {
		for (double gap = GAP; gap > 0.0; gap -= 0.35) {
			Vec3 at = beside(target.position(), player.position(), target, player, gap);
			if (!player.level().noBlockCollision(player, player.getBoundingBox().deflate(0.2, 0.0, 0.2).move(at.subtract(player.position())).move(0.0, -0.6, 0.0))) {
				return at;
			}
		}
		return beside(target.position(), player.position(), target, player, GAP);
	}

	/** Next to {@code stays}, on the side where {@code comes} is. */
	private static Vec3 beside(Vec3 stays, Vec3 comes, LivingEntity one, LivingEntity other, double gap) {
		Vec3 way = WeaponSwings.flat(comes.subtract(stays));
		double room = Math.min(way.length(), gap + (one.getBbWidth() + other.getBbWidth()) / 2.0);
		return stays.add(way.normalize().scale(room));
	}

	private static void drag(ServerPlayer player, LivingEntity target, int done) {
		if (done == DRAGGED) {
			target.setDeltaMovement(Vec3.ZERO);
			target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 25, 3), player);
			return;
		}
		Vec3 way = beside(player.position(), target.position(), player, target, GAP).subtract(target.position()).scale(1.0 / (DRAGGED - done));
		// lifted over slabs and edges, and put down at the end
		double lift = player.getY() + (done < DRAGGED - 2 ? 0.7 : 0.0) - target.getY();
		target.move(MoverType.SELF, new Vec3(way.x, done < DRAGGED - 2 ? Mth.clamp(lift, -0.7, 0.7) : lift / (DRAGGED - done), way.z));
		target.setDeltaMovement(Vec3.ZERO);
		target.fallDistance = 0.0;
		target.hurtMarked = true;
	}
}
