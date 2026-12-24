package com.delversrealm.item;

import com.delversrealm.network.SnarePayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.phys.Vec3;

/** What two and four pieces of an {@link ArmorSet} do for the player who wears them. Companions get the protection alone. */
public final class ArmorEffects {
	/** How many pieces wake the first and the second effect of a set. */
	public static final int HALF = 2;
	public static final int FULL = 4;

	/** Verdant king, two pieces: what is left of the damage of a trap. */
	public static final float TRAP_SHARE = 0.5f;
	/** Marks arrows that come out of a trap. */
	public static final String TRAP_ARROW = "delversrealm_trap";

	/** Verdant king, four pieces: how long thorns hold whoever strikes the wearer, how long until they grow again, and what they do. */
	public static final int SNARE = 50;
	public static final int SNARE_COOLDOWN = 160;
	private static final float SNARE_DAMAGE = 2.0f;
	/** Farther away than this it was no blow but magic. */
	private static final double ARM = 3.5;

	private record Snare(ServerPlayer player, LivingEntity enemy, ServerLevel level, Vec3 at, boolean heavy, long end) {}

	private static final List<Snare> SNARES = new ArrayList<>();
	/** When thorns may grow again for a player. */
	private static final Map<UUID, Long> READY = new HashMap<>();

	private ArmorEffects() {}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(SnarePayload.TYPE, SnarePayload.CODEC);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, dealt, taken, blocked) -> {
			if (entity instanceof ServerPlayer player) {
				struck(player, source);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> SNARES.removeIf(snare -> !tick(snare)));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			SNARES.clear();
			READY.clear();
		});
	}

	/** How many pieces of a set somebody wears. */
	public static int worn(Player player, ArmorSet set) {
		int worn = 0;
		for (ArmorType piece : set.pieces()) {
			if (player.getItemBySlot(piece.getSlot()).is(set.get(piece))) {
				worn++;
			}
		}
		return worn;
	}

	/** What is left of the damage a trap does to somebody. What bosses do with the floor is no trap. */
	public static float trapShare(Entity entity) {
		return entity instanceof Player player && worn(player, ArmorSet.VERDANT_KING) >= HALF ? TRAP_SHARE : 1.0f;
	}

	/** The same for damage of any kind: traps that shoot. */
	public static float share(LivingEntity entity, DamageSource source) {
		return source.getDirectEntity() != null && source.getDirectEntity().entityTags().contains(TRAP_ARROW) ? trapShare(entity) : 1.0f;
	}

	private static void struck(ServerPlayer player, DamageSource source) {
		if (!source.isDirect() || !(source.getEntity() instanceof LivingEntity enemy) || !Targets.mayHit(player, enemy)
				|| !enemy.getBoundingBox().inflate(ARM).intersects(player.getBoundingBox()) || worn(player, ArmorSet.VERDANT_KING) < FULL) {
			return;
		}
		ServerLevel level = player.level();
		long now = level.getGameTime();
		if (READY.getOrDefault(player.getUUID(), 0L) > now) {
			return;
		}
		READY.put(player.getUUID(), now + SNARE_COOLDOWN);
		SNARES.add(new Snare(player, enemy, level, enemy.position(), WhipPull.isHeavy(enemy), now + SNARE));
		enemy.hurtServer(level, level.damageSources().playerAttack(player), SNARE_DAMAGE);
		enemy.invulnerableTime = 0; // takes nothing from the answer of the player
		SnarePayload payload = new SnarePayload(enemy.position(), enemy.getBbWidth(), SNARE);
		for (ServerPlayer viewer : PlayerLookup.tracking(enemy)) {
			if (ServerPlayNetworking.canSend(viewer, SnarePayload.TYPE)) {
				ServerPlayNetworking.send(viewer, payload);
			}
		}
		WeaponSwings.sound(player, SoundEvents.ROOTED_DIRT_BREAK, 1.0f, 0.9f);
	}

	/** False when they wither. */
	private static boolean tick(Snare snare) {
		LivingEntity enemy = snare.enemy;
		long left = snare.end - snare.level.getGameTime();
		if (left <= 0 || !enemy.isAlive() || enemy.level() != snare.level || snare.player.isRemoved()) {
			return false;
		}
		WhipThorns.pin(enemy, snare.at, snare.heavy, left % 5 == 0, snare.player);
		return true;
	}
}
