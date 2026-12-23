package com.delversrealm.item;

import com.delversrealm.mixin.LivingEntityAccessor;
import com.delversrealm.network.DashPayload;
import com.delversrealm.network.ThunderDashPayload;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The dash of the thunder sword: attacking an enemy out of reach blinks the player next to it, strikes and blinks back.
 * The times follow the player's motions "dash_out", "dash_slash" and "dash_return". The server moves the player; the
 * client only asks for it and shows it.
 */
public final class ThunderDash {
	public static final double RANGE = 12.0;
	public static final int COOLDOWN = 80;
	/** Ticks after the start: gone, blow, back, over. */
	public static final int BLINK = 3;
	public static final int BLOW = 5;
	public static final int BACK = 8;
	public static final int END = 11;

	private static final class Dash {
		final ServerLevel level;
		final LivingEntity target;
		/** Counted at the end of each tick, the one it started in being 0. */
		int age = -1;
		/** Where the player left, while away. */
		Vec3 origin;
		double fallDistance;

		Dash(ServerLevel level, LivingEntity target) {
			this.level = level;
			this.target = target;
		}
	}

	private static final Map<UUID, Dash> DASHES = new HashMap<>();

	private ThunderDash() {}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(ThunderDashPayload.TYPE, ThunderDashPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(DashPayload.TYPE, DashPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ThunderDashPayload.TYPE, (payload, context) -> {
			if (context.player().level().getEntity(payload.target()) instanceof LivingEntity target) {
				start(context.player(), target);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (Iterator<Map.Entry<UUID, Dash>> it = DASHES.entrySet().iterator(); it.hasNext();) {
				Map.Entry<UUID, Dash> entry = it.next();
				ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
				if (player == null || !player.isAlive() || player.level() != entry.getValue().level || !tick(player, entry.getValue())) {
					it.remove();
				}
			}
		});
		// Nothing can be done about a blow in these few ticks, so there are none.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(entity instanceof ServerPlayer player && isDashing(player)) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			Dash dash = DASHES.remove(handler.player.getUUID());
			if (dash != null && dash.origin != null && handler.player.level() == dash.level) {
				handler.player.snapTo(dash.origin);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> DASHES.clear());
	}

	public static boolean isDashing(ServerPlayer player) {
		return DASHES.containsKey(player.getUUID());
	}

	/** Whether the player may dash at that entity as far as both sides can tell: an enemy, not too far, in plain sight. */
	public static boolean canDash(Player player, Entity target, double range) {
		ItemStack weapon = player.getMainHandItem();
		return weapon.is(ModItems.THUNDER_SWORD) && !player.getCooldowns().isOnCooldown(weapon) && player.isAlive() && !player.isSpectator()
				&& !player.isPassenger() && !player.isSleeping() && !player.isFallFlying()
				&& target instanceof LivingEntity && target instanceof Enemy && target.isAlive() && target.isAttackable()
				&& !(target instanceof NeutralMob neutral && !neutral.isAngry()) && !player.isAlliedTo(target)
				&& target.getBoundingBox().distanceToSqr(player.getEyePosition()) <= range * range && player.hasLineOfSight(target);
	}

	public static boolean start(ServerPlayer player, LivingEntity target) {
		// a little more than the client allows: the enemy may have moved meanwhile
		if (isDashing(player) || !canDash(player, target, RANGE + 1.0) || landing(player, target) == null) {
			return false;
		}
		player.getCooldowns().addCooldown(player.getMainHandItem(), COOLDOWN);
		DASHES.put(player.getUUID(), new Dash(player.level(), target));
		show(player, DashPayload.START, player.position(), target.position());
		player.level().playSound(null, player.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 0.5f, 1.8f);
		return true;
	}

	/** One tick of a dash; false when it is over. */
	private static boolean tick(ServerPlayer player, Dash dash) {
		dash.age++;
		LivingEntity target = dash.target;
		boolean there = target.isAlive() && !target.isRemoved() && target.level() == dash.level;
		switch (dash.age) {
			case BLINK -> {
				Vec3 spot = there && player.distanceTo(target) < RANGE + 8.0 ? landing(player, target) : null;
				if (spot != null) {
					dash.origin = player.position();
					dash.fallDistance = player.fallDistance;
					blink(player, spot);
				}
			}
			case BLOW -> {
				if (dash.origin != null && there && player.distanceTo(target) < 6.0 + target.getBbWidth() && player.getMainHandItem().is(ModItems.THUNDER_SWORD)) {
					// The blow is always a full one, however short ago the last was, and whoever hit the enemy just before.
					((LivingEntityAccessor) player).delversrealm$setAttackStrengthTicker(100);
					target.invulnerableTime = 0;
					show(player, DashPayload.BLOW, player.position(), target.position());
					player.attack(target);
				}
			}
			case BACK -> {
				if (dash.origin != null) {
					if (dash.level.noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(dash.origin).deflate(1.0E-5))) {
						blink(player, dash.origin);
						player.fallDistance = dash.fallDistance;
					}
					dash.origin = null;
				}
			}
			default -> {
			}
		}
		return dash.age < END;
	}

	private static void blink(ServerPlayer player, Vec3 to) {
		Vec3 from = player.position();
		show(player, DashPayload.BLINK, from, to);
		player.connection.teleport(new PositionMoveRotation(to, Vec3.ZERO, 0.0f, 0.0f), Relative.ROTATION);
		player.level().playSound(null, to.x, to.y, to.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.35f, 1.9f);
	}

	/**
	 * Where to land: before the enemy and to its side, so that it is ahead on the side of the weapon, where the blade passes. If there
	 * is no room, the other side, straight before it, beside or behind it, and a block higher or lower.
	 */
	static Vec3 landing(ServerPlayer player, LivingEntity target) {
		Vec3 ahead = target.position().subtract(player.position()).multiply(1.0, 0.0, 1.0);
		ahead = ahead.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0f, player.getYRot()) : ahead.normalize();
		Vec3 right = new Vec3(-ahead.z, 0.0, ahead.x);
		double half = target.getBbWidth() / 2.0;
		double front = 1.1 + half;
		double side = (0.7 + half * 0.5) * (player.getMainArm() == HumanoidArm.RIGHT ? 1.0 : -1.0);
		double[][] places = {{front, side}, {front, -side}, {front, 0.0}, {0.0, front}, {0.0, -front}, {-front, 0.0}};
		for (double up : new double[] {0.0, 1.0, -1.0}) {
			for (double[] place : places) {
				Vec3 spot = target.position().subtract(ahead.scale(place[0])).subtract(right.scale(place[1])).add(0.0, up, 0.0);
				if (free(player, target, spot)) {
					return spot;
				}
			}
		}
		return null;
	}

	private static boolean free(ServerPlayer player, LivingEntity target, Vec3 spot) {
		AABB box = player.getDimensions(player.getPose()).makeBoundingBox(spot);
		Vec3 eye = spot.add(0.0, player.getEyeHeight(), 0.0);
		return player.level().noCollision(player, box) && !player.level().containsAnyLiquid(box) && player.level().getWorldBorder().isWithinBounds(box)
				&& clear(player, player.getEyePosition(), eye) && clear(player, eye, target.getBoundingBox().getCenter());
	}

	private static boolean clear(ServerPlayer player, Vec3 from, Vec3 to) {
		return player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
	}

	private static void show(ServerPlayer player, int step, Vec3 from, Vec3 to) {
		DashPayload payload = new DashPayload(player.getId(), step, from, to);
		for (ServerPlayer viewer : PlayerLookup.around(player.level(), from, 64.0)) {
			if (ServerPlayNetworking.canSend(viewer, DashPayload.TYPE)) {
				ServerPlayNetworking.send(viewer, payload);
			}
		}
	}
}
