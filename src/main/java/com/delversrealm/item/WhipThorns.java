package com.delversrealm.item;

import com.delversrealm.DelversRealm;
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
 * The thorns of the verdant whip: a blow on the ground, and around that spot they grow for a while. They hurt whoever is
 * or comes in there and hold them; those too big for that are only slowed. The start follows the motion "bind".
 */
public final class WhipThorns {
	/** Ticks after the start: when they come out of the ground, and when the motion is over. */
	public static final int BLOW = 9;
	public static final int LENGTH = 18;
	/** How long they stay. */
	public static final int LASTS = 70;
	public static final double RADIUS = 3.5;
	private static final double HEIGHT = 2.0;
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

	private static final class Ring {
		final ServerPlayer player;
		final ServerLevel level;
		final Vec3 centre;
		final long end;
		final float damage;
		final Map<Integer, Caught> caught = new HashMap<>();

		Ring(ServerPlayer player, Vec3 centre) {
			this.player = player;
			this.level = player.level();
			this.centre = centre;
			this.end = level.getGameTime() + LASTS;
			this.damage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
		}
	}

	/** Blows on their way down: when they land. */
	private static final Map<UUID, Long> BLOWS = new HashMap<>();
	private static final List<Ring> RINGS = new ArrayList<>();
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
			RINGS.removeIf(ring -> ring.player.isRemoved() || !ring.player.isAlive() || ring.player.level() != ring.level || !tick(ring));
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			BLOWS.clear();
			RINGS.clear();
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
		Ring ring = new Ring(player, ScytheReap.clip(player, above, above.add(0.0, -3.5, 0.0)));
		RINGS.add(ring);
		WeaponSwings.send(player, new WhipPayload(player.getId(), WhipPayload.THORNS, ring.centre), true);
		WeaponSwings.sound(player, SoundEvents.ROOTED_DIRT_BREAK, 1.2f, 0.7f);
		WeaponSwings.sound(player, SoundEvents.PLAYER_ATTACK_STRONG, 0.8f, 0.7f);
		if (tick(ring) && !ring.caught.isEmpty()) {
			player.getMainHandItem().hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
		}
	}

	/** False when they wither. */
	private static boolean tick(Ring ring) {
		if (ring.level.getGameTime() >= ring.end) {
			return false;
		}
		AABB area = new AABB(ring.centre, ring.centre).inflate(RADIUS + 2.0, HEIGHT, RADIUS + 2.0);
		for (LivingEntity enemy : ring.level.getEntitiesOfClass(LivingEntity.class, area, e -> !ring.caught.containsKey(e.getId()) && Targets.mayHit(ring.player, e))) {
			Vec3 from = ring.centre.add(0.0, 0.6, 0.0);
			Vec3 to = new Vec3(enemy.getX(), from.y, enemy.getZ());
			if (within(ring, enemy) && ScytheReap.clip(ring.player, from, to).distanceToSqr(to) < 0.01) { // not through walls
				ring.caught.put(enemy.getId(), new Caught(enemy));
			}
		}
		ring.caught.values().forEach(caught -> hold(ring, caught));
		return true;
	}

	private static boolean within(Ring ring, LivingEntity enemy) {
		return WeaponSwings.flat(enemy.position().subtract(ring.centre)).length() <= RADIUS + enemy.getBbWidth() / 2.0;
	}

	private static void hold(Ring ring, Caught caught) {
		LivingEntity enemy = caught.enemy;
		if (!enemy.isAlive() || enemy.level() != ring.level || !within(ring, enemy)) {
			return; // big ones may walk out, others vanish
		}
		if (caught.ticks % 20 == 0) {
			enemy.invulnerableTime = 0;
			enemy.hurtServer(ring.level, ring.level.damageSources().playerAttack(ring.player), ring.damage * (caught.ticks == 0 ? CATCH_SHARE : PRICK_SHARE));
			enemy.invulnerableTime = 0; // takes nothing from the blows that follow
			ring.level.sendParticles(ParticleTypes.HAPPY_VILLAGER, enemy.getX(), enemy.getY(0.4), enemy.getZ(), 6, enemy.getBbWidth() * 0.5, 0.3, enemy.getBbWidth() * 0.5, 0.0);
		}
		if (caught.ticks++ % 5 == 0) {
			enemy.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 10, caught.heavy ? 2 : 6), ring.player);
		}
		if (!caught.heavy) {
			// also against leaps and pushes
			if (WeaponSwings.flat(enemy.position().subtract(caught.at)).lengthSqr() > 1.0E-4) {
				enemy.setPos(caught.at.x, enemy.getY(), caught.at.z);
			}
			enemy.setDeltaMovement(0.0, Math.min(0.0, enemy.getDeltaMovement().y), 0.0);
		}
	}
}
