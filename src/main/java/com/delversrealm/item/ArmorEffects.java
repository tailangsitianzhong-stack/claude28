package com.delversrealm.item;

import com.delversrealm.DelversRealm;
import com.delversrealm.dungeon.DungeonRun;
import com.delversrealm.enemy.Blood;
import com.delversrealm.enemy.Immunity;
import com.delversrealm.enemy.Sparks;
import com.delversrealm.network.SnarePayload;
import java.util.ArrayList;
import java.util.Comparator;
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
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What two and four pieces of an {@link ArmorSet} do for the player who wears them. Companions get the protection alone. */
public final class ArmorEffects {
	/** How many pieces wake the first and the second effect of a set. */
	public static final int HALF = 2;
	public static final int FULL = 4;

	/** Verdant king, two pieces: what is left of the damage of a trap. */
	public static final float TRAP_SHARE = 0.25f;
	/** Marks arrows that come out of a trap. */
	public static final String TRAP_ARROW = "delversrealm_trap";

	/** Verdant king, four pieces: how long thorns hold whoever strikes the wearer, how long until they grow again, and what they do. */
	public static final int SNARE = 80;
	public static final int SNARE_COOLDOWN = 100;
	private static final float SNARE_DAMAGE = 6.0f;
	/** Farther away than this it was no blow but magic. */
	private static final double ARM = 3.5;

	/** Sun iron, two pieces: no fire and no lava harms. Four: how long those burn who strike the wearer, and how much harder the wearer hits who burns. */
	public static final float BURN_SECONDS = 8.0f;
	public static final float SEAR = 0.25f;

	/** Prism, two pieces: resistance to being knocked back. Four: what crystal leaves of a blow, how heavy that has to be, and how long until it grows again. */
	public static final double STEADY = 1.0;
	public static final float CRYSTAL_SHARE = 0.1f;
	public static final float CRYSTAL_FROM = 4.0f;
	public static final int CRYSTAL_COOLDOWN = 120;

	/** Sea king, two pieces: what is left of the push of water; breath never ends besides. Four: more damage, and much more in water. */
	public static final double DRIFT = 0.0;
	public static final double LAND_FORCE = 0.15;
	public static final double WATER_FORCE = 0.5;

	/** Thunder, two pieces: more speed. Four: ticks of running that wake the lightning, how long it waits for a blow, what it does, and to whom else. */
	public static final double SWIFT = 0.25;
	public static final int RUN = 20;
	public static final int CHARGED = 60;
	public static final float BOLT_DAMAGE = 14.0f;
	public static final float SPARK_DAMAGE = 7.0f;
	private static final int SPARKS = 4;
	private static final double SPARK_RANGE = 4.0;

	/** Umbral, two pieces: what is left of what leech crystals drink; nothing withers besides. Four: the part of the damage dealt that heals. */
	public static final float LEECH_SHARE = 0.0f;
	public static final float THIRST = 0.2f;

	private record Snare(ServerPlayer player, LivingEntity enemy, ServerLevel level, Vec3 at, boolean heavy, long end) {}

	private record Bolt(ServerPlayer player, LivingEntity enemy, ServerLevel level) {}

	/** What the sets remember about a player; the times are game times. */
	private static final class State {
		/** From when on thorns may grow and crystal may break again. */
		long thorns;
		long crystal;
		boolean crystalGone;
		/** Ticks of running without a pause, and until when the next blow brings lightning. */
		int running;
		long charged;
	}

	private static final List<Snare> SNARES = new ArrayList<>();
	private static final List<Bolt> BOLTS = new ArrayList<>();
	private static final Map<UUID, State> STATES = new HashMap<>();

	private ArmorEffects() {}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(SnarePayload.TYPE, SnarePayload.CODEC);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(source.is(DamageTypeTags.IS_FIRE) && entity instanceof ServerPlayer && has(entity, ArmorSet.SUN_IRON, HALF)));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, dealt, taken, blocked) -> {
			if (entity instanceof ServerPlayer player) {
				struck(player, source);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			SNARES.removeIf(snare -> !tick(snare));
			List<Bolt> bolts = List.copyOf(BOLTS);
			BOLTS.clear();
			bolts.forEach(ArmorEffects::strike);
			server.getPlayerList().getPlayers().forEach(ArmorEffects::tick);
			STATES.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			SNARES.clear();
			BOLTS.clear();
			STATES.clear();
		});
	}

	/** How many pieces of a set somebody wears; known to both sides. */
	public static int worn(Player player, ArmorSet set) {
		int worn = 0;
		for (ArmorType piece : set.pieces()) {
			if (player.getItemBySlot(piece.getSlot()).is(set.get(piece))) {
				worn++;
			}
		}
		return worn;
	}

	private static boolean has(Entity entity, ArmorSet set, int pieces) {
		return entity instanceof Player player && worn(player, set) >= pieces;
	}

	private static State state(ServerPlayer player) {
		return STATES.computeIfAbsent(player.getUUID(), id -> new State());
	}

	// ---------------------------------------------------------------- what others do to the wearer

	/** What is left of the damage a trap does to somebody. What bosses do with the floor is no trap. */
	public static float trapShare(Entity entity) {
		return has(entity, ArmorSet.VERDANT_KING, HALF) ? TRAP_SHARE : 1.0f;
	}

	/** What is left of what a leech crystal drinks from somebody. */
	public static float leechShare(Entity entity) {
		return has(entity, ArmorSet.UMBRAL, HALF) ? LEECH_SHARE : 1.0f;
	}

	/** What is left of the push of running water. */
	public static double drift(Entity entity) {
		return has(entity, ArmorSet.SEA_KING, HALF) ? DRIFT : 1.0;
	}

	/** Whether a set keeps this effect off somebody. */
	public static boolean proof(LivingEntity entity, Holder<MobEffect> effect) {
		return effect.equals(MobEffects.POISON) && has(entity, ArmorSet.VERDANT_KING, HALF)
				|| effect.equals(MobEffects.WITHER) && has(entity, ArmorSet.UMBRAL, HALF);
	}

	/** What really arrives of damage of any kind that is about to hurt somebody: more from some wearers, less to others. */
	public static float soften(LivingEntity entity, DamageSource source, float amount) {
		if (source.getEntity() instanceof ServerPlayer attacker && attacker != entity && entity.isOnFire() && has(attacker, ArmorSet.SUN_IRON, FULL)) {
			amount *= 1.0f + SEAR;
		}
		if (!(entity instanceof ServerPlayer player)) {
			return amount;
		}
		if (source.getDirectEntity() != null && source.getDirectEntity().entityTags().contains(TRAP_ARROW)) {
			amount *= trapShare(player);
		}
		return amount >= CRYSTAL_FROM && breaks(player, source) ? amount * CRYSTAL_SHARE : amount;
	}

	/** Whether crystal takes this blow, and is gone then. It is not wasted on blows that would do nothing anyway. */
	private static boolean breaks(ServerPlayer player, DamageSource source) {
		ServerLevel level = player.level();
		if (!has(player, ArmorSet.PRISM, FULL) || source.is(DamageTypeTags.BYPASSES_RESISTANCE) || player.isDeadOrDying() || player.isBlocking()
				|| player.isInvulnerableTo(level, source) || source.is(DamageTypeTags.IS_FIRE) && player.hasEffect(MobEffects.FIRE_RESISTANCE)
				|| player.invulnerableTime > 10 && !source.is(DamageTypeTags.BYPASSES_COOLDOWN)) {
			return false;
		}
		State state = state(player);
		if (state.crystal > level.getGameTime()) {
			return false;
		}
		state.crystal = level.getGameTime() + CRYSTAL_COOLDOWN;
		state.crystalGone = true;
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AMETHYST_BLOCK.defaultBlockState()), player.getX(), player.getY(0.6), player.getZ(), 40, 0.45, 0.6, 0.45, 0.1);
		level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY(0.6), player.getZ(), 10, 0.5, 0.6, 0.5, 0.05);
		WeaponSwings.sound(player, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.4f, 0.7f);
		return true;
	}

	/** After somebody has struck the wearer. */
	private static void struck(ServerPlayer player, DamageSource source) {
		if (!source.isDirect() || !(source.getEntity() instanceof LivingEntity enemy) || !Targets.mayHit(player, enemy)
				|| !enemy.getBoundingBox().inflate(ARM).intersects(player.getBoundingBox())) {
			return;
		}
		if (has(player, ArmorSet.VERDANT_KING, FULL)) {
			snare(player, enemy);
		}
		if (has(player, ArmorSet.SUN_IRON, FULL) && !enemy.fireImmune()) {
			if (!enemy.isOnFire()) {
				WeaponSwings.sound(player, SoundEvents.FIRECHARGE_USE, 0.6f, 1.2f);
			}
			enemy.igniteForSeconds(BURN_SECONDS);
			player.level().sendParticles(ParticleTypes.FLAME, enemy.getX(), enemy.getY(0.5), enemy.getZ(), 12, enemy.getBbWidth() * 0.4, enemy.getBbHeight() * 0.25, enemy.getBbWidth() * 0.4, 0.03);
		}
	}

	private static void snare(ServerPlayer player, LivingEntity enemy) {
		ServerLevel level = player.level();
		long now = level.getGameTime();
		State state = state(player);
		if (state.thorns > now) {
			return;
		}
		state.thorns = now + SNARE_COOLDOWN;
		enemy.hurtServer(level, level.damageSources().playerAttack(player), SNARE_DAMAGE);
		enemy.invulnerableTime = 0; // takes nothing from the answer of the player
		if (Immunity.BINDING.covers(enemy)) {
			return; // pricked, but nothing holds it
		}
		SNARES.add(new Snare(player, enemy, level, enemy.position(), WhipPull.isHeavy(enemy), now + SNARE));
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

	// ---------------------------------------------------------------- what the wearer does

	/** After {@code enemy}, who may be dead by now, has lost so much health by that blow. */
	public static void dealt(LivingEntity enemy, DamageSource source, float lost) {
		if (lost <= 0.0f || !(source.getEntity() instanceof ServerPlayer player) || source.getDirectEntity() != player || enemy == player || !player.isAlive()) {
			return;
		}
		if (player.getHealth() < player.getMaxHealth() && has(player, ArmorSet.UMBRAL, FULL) && DungeonRun.healingLeft(player) > 0.0f) {
			player.heal(lost * THIRST);
			player.level().sendParticles(Blood.RED, enemy.getX(), enemy.getY(0.6), enemy.getZ(), 5, 0.3, 0.3, 0.3, 0.0);
		}
		State state = STATES.get(player.getUUID());
		if (state != null && state.charged > player.level().getGameTime() && has(player, ArmorSet.THUNDER, FULL)
				&& !Immunity.LIGHTNING.covers(enemy)) { // the charge waits for somebody it can hurt
			state.charged = 0;
			state.running = 0;
			BOLTS.add(new Bolt(player, enemy, player.level())); // not now, in the middle of a blow
		}
	}

	private static void strike(Bolt bolt) {
		LivingEntity enemy = bolt.enemy;
		ServerLevel level = bolt.level;
		Vec3 heart = enemy.position().add(0.0, enemy.getBbHeight() * 0.6, 0.0);
		Sparks.bolt(level, heart.add(0.0, 5.0, 0.0), enemy.position());
		level.playSound(null, enemy.blockPosition(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.7f, 1.4f);
		hurt(bolt, enemy, BOLT_DAMAGE);
		level.getEntitiesOfClass(LivingEntity.class, enemy.getBoundingBox().inflate(SPARK_RANGE),
						e -> e != enemy && !Immunity.LIGHTNING.covers(e) && Targets.mayHit(bolt.player, e) && e.distanceTo(enemy) <= SPARK_RANGE
								&& e.hasLineOfSight(enemy)).stream()
				.sorted(Comparator.comparingDouble(e -> e.distanceToSqr(enemy))).limit(SPARKS).forEach(other -> {
					Sparks.bolt(level, heart, other.position().add(0.0, other.getBbHeight() * 0.6, 0.0));
					hurt(bolt, other, SPARK_DAMAGE);
				});
	}

	private static void hurt(Bolt bolt, LivingEntity enemy, float damage) {
		if (enemy.isAlive()) {
			enemy.invulnerableTime = 0;
			enemy.hurtServer(bolt.level, bolt.level.damageSources().playerAttack(bolt.player), damage);
			enemy.invulnerableTime = 0; // takes nothing from the next blow
		}
	}

	// ---------------------------------------------------------------- what lasts as long as it is worn

	private static void tick(ServerPlayer player) {
		change(player, Attributes.BURNING_TIME, "sun_iron", -1.0, Operation.ADD_MULTIPLIED_BASE, has(player, ArmorSet.SUN_IRON, HALF));
		change(player, Attributes.KNOCKBACK_RESISTANCE, "prism", STEADY, Operation.ADD_VALUE, has(player, ArmorSet.PRISM, HALF));
		change(player, Attributes.MOVEMENT_SPEED, "thunder", SWIFT, Operation.ADD_MULTIPLIED_BASE, has(player, ArmorSet.THUNDER, HALF));
		int sea = worn(player, ArmorSet.SEA_KING);
		if (sea >= HALF) {
			player.setAirSupply(player.getMaxAirSupply());
		}
		change(player, Attributes.WATER_MOVEMENT_EFFICIENCY, "sea_king", 1.0, Operation.ADD_VALUE, sea >= FULL);
		change(player, Attributes.ATTACK_DAMAGE, "sea_king_water", WATER_FORCE, Operation.ADD_MULTIPLIED_TOTAL, sea >= FULL && player.isInWater());
		change(player, Attributes.ATTACK_DAMAGE, "sea_king_land", LAND_FORCE, Operation.ADD_MULTIPLIED_TOTAL, sea >= FULL && !player.isInWater());
		if (has(player, ArmorSet.VERDANT_KING, HALF)) {
			player.removeEffect(MobEffects.POISON);
		}
		if (has(player, ArmorSet.UMBRAL, HALF)) {
			player.removeEffect(MobEffects.WITHER);
		}

		State state = state(player);
		long now = player.level().getGameTime();
		if (state.crystalGone && now >= state.crystal) {
			state.crystalGone = false;
			if (has(player, ArmorSet.PRISM, FULL)) {
				player.level().sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY(0.5), player.getZ(), 8, 0.5, 0.7, 0.5, 0.01);
				WeaponSwings.sound(player, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 1.2f);
			}
		}
		if (!player.isSprinting() || !has(player, ArmorSet.THUNDER, FULL)) {
			state.running = 0;
		} else if (++state.running >= RUN) {
			if (state.charged <= now) {
				WeaponSwings.sound(player, SoundEvents.TRIDENT_RETURN, 0.5f, 1.8f);
			}
			state.charged = now + CHARGED;
		}
		if (state.charged > now && now % 3 == 0) {
			player.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY(0.3), player.getZ(), 2, 0.3, 0.4, 0.3, 0.05);
		}
	}

	private static void change(ServerPlayer player, Holder<Attribute> attribute, String name, double amount, Operation operation, boolean on) {
		var instance = player.getAttribute(attribute);
		Identifier id = DelversRealm.id("set_" + name);
		if (on && !instance.hasModifier(id)) {
			instance.addTransientModifier(new AttributeModifier(id, amount, operation));
		} else if (!on && instance.hasModifier(id)) {
			instance.removeModifier(id);
		}
	}
}
