package com.delversrealm.item;

import com.delversrealm.network.WeaponMotionPayload;
import com.delversrealm.network.WeaponSkillPayload;
import com.delversrealm.storage.ModComponents;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What the sun greatsword does besides its swings ({@link WeaponSwings}). The use key raises it for as long as it is held
 * and slams it down when let go, the harder the longer. Blows that land fill a gauge; with a full one another key sets the
 * sword alight, which makes it longer for a while. The times follow the player's motions.
 */
public final class SunCombo {
	public static final int CHARGE_FULL = 6;
	/** The slam: its length, when it strikes, and how far into it the sword is raised and waits, in ticks. */
	public static final int SLAM_TICKS = 22;
	public static final int SLAM_BLOW = 11;
	public static final int SLAM_RAISED = 8;
	/** Holding the key any longer makes it no stronger. */
	public static final int SLAM_FULL = 24;
	/** What holding the key adds to the damage and to the radius at most. */
	private static final float SLAM_FORCE = 0.75f;
	private static final double SLAM_WIDER = 0.8;
	/** Setting alight: how long it takes, when the flames are there, and how long they stay. */
	public static final int IGNITE_TICKS = 16;
	public static final int FLAME_AT = 8;
	public static final int FLAME_TICKS = 160;
	/** Reach of the swings while it burns, and of the slam. */
	public static final double FLAME_SWING_RANGE = 4.5;
	public static final double SLAM_AHEAD = 2.8;
	public static final double FLAME_SLAM_AHEAD = 3.75;
	private static final double SLAM_RADIUS = 2.4;
	private static final double FLAME_SLAM_RADIUS = 3.0;

	/** A slam on its way down, or a sword being set alight (power -1): when it happens. */
	private record Pending(long at, float power) {}

	private static final Map<UUID, Pending> PENDING = new HashMap<>();

	private SunCombo() {}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(WeaponSkillPayload.TYPE, WeaponSkillPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(WeaponSkillPayload.TYPE, (payload, context) -> {
			if (context.player().getMainHandItem().is(ModItems.POSEIDON_TRIDENT)) {
				TridentRush.start(context.player());
			} else if (context.player().getMainHandItem().is(ModItems.VERDANT_WHIP)) {
				WhipThorns.start(context.player());
			} else if (context.player().getMainHandItem().is(ModItems.PRISM_HAMMER)) {
				HammerThrow.start(context.player());
			} else {
				ignite(context.player());
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> PENDING.entrySet().removeIf(entry -> {
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			Pending pending = entry.getValue();
			if (player == null || !player.isAlive()) {
				return true;
			}
			if (player.level().getGameTime() < pending.at) {
				return false;
			}
			if (pending.power < 0.0f) {
				WeaponSwings.sound(player, SoundEvents.FIRECHARGE_USE, 1.0f, 0.7f);
				WeaponSwings.sound(player, SoundEvents.BLAZE_SHOOT, 0.7f, 0.6f);
			} else if (player.getMainHandItem().is(ModItems.SUN_GREATSWORD)) {
				strike(player, pending.power);
			}
			return true;
		}));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> PENDING.clear());
	}

	// ------------------------------------------------------------------ the gauge and the flames, known to both sides

	public static int charge(ItemStack stack) {
		return stack.getOrDefault(ModComponents.SUN_CHARGE, 0);
	}

	/** Ticks since the sword was last set alight, or -1 if that is over. */
	public static long sinceIgnited(ItemStack stack, long gameTime) {
		Long at = stack.get(ModComponents.SUN_IGNITED);
		if (at == null) {
			return -1;
		}
		long since = gameTime - at;
		return since >= 0 && since < FLAME_AT + FLAME_TICKS ? since : -1;
	}

	/** Whether the flames are there, which lengthen the blade. */
	public static boolean flaming(ItemStack stack, long gameTime) {
		return sinceIgnited(stack, gameTime) >= FLAME_AT;
	}

	public static boolean ready(ItemStack stack, long gameTime) {
		return stack.is(ModItems.SUN_GREATSWORD) && charge(stack) >= CHARGE_FULL && sinceIgnited(stack, gameTime) < 0;
	}

	/** How strong a slam gets from holding the key for so many ticks, from 0 to 1. */
	public static float power(float held) {
		return Mth.clamp((held - SLAM_RAISED) / (SLAM_FULL - SLAM_RAISED), 0.0f, 1.0f);
	}

	public static double slamAhead(boolean flaming) {
		return flaming ? FLAME_SLAM_AHEAD : SLAM_AHEAD;
	}

	public static double slamRadius(boolean flaming, float power) {
		return (flaming ? FLAME_SLAM_RADIUS : SLAM_RADIUS) + SLAM_WIDER * power;
	}

	// ------------------------------------------------------------------ on the server

	/** Sets the sword in the player's hand alight; false if the gauge is not full. */
	public static boolean ignite(ServerPlayer player) {
		ItemStack stack = player.getMainHandItem();
		long now = player.level().getGameTime();
		if (!ready(stack, now) || player.isSpectator() || !player.isAlive() || player.isUsingItem() || PENDING.containsKey(player.getUUID()) || Techniques.isBusy(player)) {
			return false;
		}
		stack.set(ModComponents.SUN_CHARGE, 0);
		stack.set(ModComponents.SUN_IGNITED, now);
		PENDING.put(player.getUUID(), new Pending(now + FLAME_AT, -1.0f));
		player.getCooldowns().addCooldown(stack, IGNITE_TICKS);
		WeaponSwings.occupy(player, IGNITE_TICKS);
		WeaponSwings.show(player, WeaponMotionPayload.IGNITE, true);
		return true;
	}

	/** The use key has been let go after so many ticks: down it comes, as soon as it is up. */
	static void slam(ServerPlayer player, int held) {
		int done = Math.min(held, SLAM_RAISED);
		PENDING.put(player.getUUID(), new Pending(player.level().getGameTime() + SLAM_BLOW - done, power(held)));
		player.getCooldowns().addCooldown(player.getMainHandItem(), SLAM_TICKS - done);
		WeaponSwings.occupy(player, SLAM_TICKS - done);
		WeaponSwings.show(player, WeaponMotionPayload.SLAM, true);
	}

	private static void strike(ServerPlayer player, float power) {
		ItemStack weapon = player.getMainHandItem();
		boolean flaming = flaming(weapon, player.level().getGameTime());
		WeaponSwings.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.5f);
		WeaponSwings.sound(player, SoundEvents.GENERIC_EXPLODE.value(), (flaming ? 0.7f : 0.35f) + 0.3f * power, 1.3f - 0.4f * power);
		landed(player, weapon, WeaponSwings.hit(player, slammed(player, slamAhead(flaming), slamRadius(flaming, power)), 1.0f + SLAM_FORCE * power, 1.0f, 0.8 + 0.4 * power));
	}

	/** Those within {@code radius} of where a weapon comes down, {@code at} blocks ahead, or under it on its way there. */
	static List<LivingEntity> slammed(Player player, double at, double radius) {
		Vec3 ahead = Vec3.directionFromRotation(0.0f, player.getYRot());
		return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(at + radius + 2.0, 1.5, at + radius + 2.0), e -> {
			AABB box = e.getBoundingBox();
			Vec3 to = WeaponSwings.flat(e.position().subtract(player.position()));
			double half = e.getBbWidth() / 2.0;
			double along = to.dot(ahead);
			boolean there = to.subtract(ahead.scale(at)).length() <= radius + half || along >= 0.0 && along <= at && to.subtract(ahead.scale(along)).length() <= 0.7 + half;
			return there && box.maxY >= player.getY() - 1.0 && box.minY <= player.getY() + 2.6 && Targets.mayHit(player, e) && player.hasLineOfSight(e);
		}).stream().sorted(WeaponSwings.first(player, ahead, -1)).toList();
	}

	/** After every blow: what it struck burns, and the gauge fills by one if that was anybody. */
	static void landed(ServerPlayer player, ItemStack weapon, List<LivingEntity> struck) {
		long now = player.level().getGameTime();
		boolean flaming = flaming(weapon, now);
		struck.forEach(e -> e.igniteForSeconds(flaming ? RealmWeapons.BURN_SECONDS + 2.0f : RealmWeapons.BURN_SECONDS));
		if (struck.isEmpty() || weapon != player.getMainHandItem() || sinceIgnited(weapon, now) >= 0 || charge(weapon) >= CHARGE_FULL) {
			return;
		}
		int charge = charge(weapon) + 1;
		if (charge == CHARGE_FULL) {
			WeaponSwings.sound(player, SoundEvents.PLAYER_LEVELUP, 0.6f, 1.6f);
		}
		weapon.set(ModComponents.SUN_CHARGE, charge);
	}
}
