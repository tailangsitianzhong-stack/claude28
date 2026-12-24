package com.delversrealm.item;

import com.delversrealm.DelversRealm;
import com.delversrealm.enemy.Immunity;
import com.delversrealm.network.WhipPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.UseCooldown;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The thorns of the verdant whip: a blow on the ground, from which they spread ahead in three rows and stay for a while.
 * They hurt whoever is or comes in there and hold them; those too big for that are only slowed. The start follows the
 * motion "slam".
 */
public final class WhipThorns {
	/** Ticks after the start: when they come out of the ground, and when the motion is over. */
	public static final int BLOW = 10;
	public static final int LENGTH = 22;
	/** How long they stay. */
	public static final int LASTS = 70;
	/** How far they grow, how far to either side (in degrees), and how close to the player that no longer matters. */
	public static final double REACH = 6.5;
	private static final double HALF_ANGLE = 36.0;
	private static final double CLOSE = 1.4;
	/** The angle between two rows. */
	public static final float ROWS = 24.0f;
	private static final double HEIGHT = 2.0;
	/** So far below the player's knees the ground may be. */
	private static final double DEEP = 3.5;
	public static final int COOLDOWN = 200;
	/** Shares of the attack damage: when they catch somebody, and every second after that. */
	public static final float CATCH_SHARE = 0.8f;
	private static final float PRICK_SHARE = 0.25f;

	private static final class Caught {
		final LivingEntity enemy;
		final boolean heavy;
		final Vec3 at;
		int ticks;

		Caught(LivingEntity enemy) {
			this.enemy = enemy;
			this.heavy = WhipPull.isHeavy(enemy);
			this.at = enemy.position();
		}
	}

	private static final class Patch {
		final ServerPlayer player;
		final ServerLevel level;
		final Vec3 from;
		final float yaw;
		final long end;
		final float damage;
		final Map<Integer, Caught> caught = new HashMap<>();

		Patch(ServerPlayer player, Vec3 from) {
			this.player = player;
			this.level = player.level();
			this.from = from;
			this.yaw = player.getYRot();
			this.end = level.getGameTime() + LASTS;
			this.damage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
		}
	}

	/** Blows on their way down: when they land. */
	private static final Map<UUID, Long> BLOWS = new HashMap<>();
	private static final List<Patch> PATCHES = new ArrayList<>();
	/** Only there to ask the game how long the wait still is; it has one for the vine already. */
	private static ItemStack timer;

	private WhipThorns() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			BLOWS.entrySet().removeIf(entry -> {
				ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
				if (player == null || !player.isAlive()) {
					return true;
				}
				if (player.level().getGameTime() < entry.getValue()) {
					return false;
				}
				if (player.getMainHandItem().is(ModItems.VERDANT_WHIP)) {
					grow(player);
				}
				return true;
			});
			PATCHES.removeIf(patch -> patch.player.isRemoved() || !patch.player.isAlive() || patch.player.level() != patch.level || !tick(patch));
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			BLOWS.clear();
			PATCHES.clear();
		});
	}

	static boolean isStriking(ServerPlayer player) {
		return BLOWS.containsKey(player.getUUID());
	}

	private static ItemStack timer() {
		if (timer == null) {
			timer = new ItemStack(Items.VINE);
			timer.set(DataComponents.USE_COOLDOWN, new UseCooldown(COOLDOWN / 20.0f, Optional.of(DelversRealm.id("whip_thorns"))));
		}
		return timer;
	}

	/** The part of the wait that is left, from 1 to 0; known to both sides. */
	public static float waiting(Player player, float partialTick) {
		return player.getCooldowns().getCooldownPercent(timer(), partialTick);
	}

	public static boolean start(ServerPlayer player) {
		if (!player.getMainHandItem().is(ModItems.VERDANT_WHIP) || player.isSpectator() || !player.isAlive() || player.isUsingItem() || player.isSleeping()
				|| player.isFallFlying() || isStriking(player) || WhipPull.isPulling(player) || waiting(player, 0.0f) > 0.0f) {
			return false;
		}
		BLOWS.put(player.getUUID(), player.level().getGameTime() + BLOW);
		player.getCooldowns().addCooldown(timer(), COOLDOWN);
		WeaponSwings.occupy(player, LENGTH);
		WeaponSwings.send(player, new WhipPayload(player.getId(), WhipPayload.BIND, player.position()), true);
		return true;
	}

	private static void grow(ServerPlayer player) {
		Vec3 above = player.position().add(0.0, 0.5, 0.0);
		Patch patch = new Patch(player, ScytheReap.clip(player, above, above.add(0.0, -DEEP, 0.0)));
		PATCHES.add(patch);
		if (above.y - patch.from.y < DEEP - 0.01) { // they need ground to come out of: whoever swims high above it has none
			WeaponSwings.send(player, new WhipPayload(player.getId(), WhipPayload.THORNS, patch.from, patch.yaw), true);
		}
		WeaponSwings.sound(player, SoundEvents.ROOTED_DIRT_BREAK, 1.2f, 0.7f);
		WeaponSwings.sound(player, SoundEvents.PLAYER_ATTACK_STRONG, 0.8f, 0.7f);
		if (tick(patch) && !patch.caught.isEmpty()) {
			player.getMainHandItem().hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
		}
	}

	/** False when they wither. */
	private static boolean tick(Patch patch) {
		if (patch.level.getGameTime() >= patch.end) {
			return false;
		}
		AABB area = new AABB(patch.from, patch.from).inflate(REACH + 2.0, HEIGHT, REACH + 2.0);
		for (LivingEntity enemy : patch.level.getEntitiesOfClass(LivingEntity.class, area, e -> !patch.caught.containsKey(e.getId()) && Targets.mayHit(patch.player, e))) {
			Vec3 from = patch.from.add(0.0, 0.6, 0.0);
			Vec3 to = new Vec3(enemy.getX(), from.y, enemy.getZ());
			if (within(patch, enemy) && ScytheReap.clip(patch.player, from, to).distanceToSqr(to) < 0.01) { // not through walls
				patch.caught.put(enemy.getId(), new Caught(enemy));
			}
		}
		patch.caught.values().forEach(caught -> hold(patch, caught));
		return true;
	}

	private static boolean within(Patch patch, LivingEntity enemy) {
		Vec3 to = WeaponSwings.flat(enemy.position().subtract(patch.from));
		double away = to.length() - enemy.getBbWidth() / 2.0;
		return away <= CLOSE || away <= REACH && to.normalize().dot(Vec3.directionFromRotation(0.0f, patch.yaw)) >= Math.cos(Math.toRadians(HALF_ANGLE));
	}

	private static void hold(Patch patch, Caught caught) {
		LivingEntity enemy = caught.enemy;
		if (!enemy.isAlive() || enemy.level() != patch.level || !within(patch, enemy)) {
			return; // big ones may walk out, others vanish
		}
		if (caught.ticks % 20 == 0) {
			enemy.invulnerableTime = 0;
			enemy.hurtServer(patch.level, patch.level.damageSources().playerAttack(patch.player), patch.damage * (caught.ticks == 0 ? CATCH_SHARE : PRICK_SHARE));
			enemy.invulnerableTime = 0; // takes nothing from the blows that follow
			patch.level.sendParticles(ParticleTypes.HAPPY_VILLAGER, enemy.getX(), enemy.getY(0.4), enemy.getZ(), 6, enemy.getBbWidth() * 0.5, 0.3, enemy.getBbWidth() * 0.5, 0.0);
		}
		pin(enemy, caught.at, caught.heavy, caught.ticks++ % 5 == 0, patch.player);
	}

	/** Keeps somebody in thorns for this tick; to be called every tick, and with {@code renew} at least every tenth. The heavy are only slowed. */
	static void pin(LivingEntity enemy, Vec3 at, boolean heavy, boolean renew, ServerPlayer by) {
		if (Immunity.BINDING.covers(enemy)) {
			return;
		}
		if (renew) {
			enemy.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 10, heavy ? 2 : 6), by);
		}
		if (!heavy) {
			// also against leaps and pushes
			if (WeaponSwings.flat(enemy.position().subtract(at)).lengthSqr() > 1.0E-4) {
				enemy.setPos(at.x, enemy.getY(), at.z);
			}
			enemy.setDeltaMovement(0.0, Math.min(0.0, enemy.getDeltaMovement().y), 0.0);
		}
	}
}
