package com.delversrealm.item;

import com.delversrealm.DelversRealm;
import com.delversrealm.companion.CompanionEntity;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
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

	/** Sand king, two pieces: more speed, and nothing slows. Four: more damage from behind, and so long nobody takes aim after a kill. */
	public static final double SAND_SWIFT = 0.15;
	public static final float FROM_BEHIND = 0.3f;
	public static final int HIDDEN = 60;

	/** Mist, two pieces: no fall harms. Four: from how far a foe counts as far and how much harder it is hit; and the mist a blow from near raises. */
	public static final double FAR = 8.0;
	public static final float FAR_MORE = 0.25f;
	public static final double FOG_RANGE = 4.0;
	public static final int FOG_TICKS = 60;
	public static final int FOG_COOLDOWN = 200;

	/** Withered king, two pieces: more health. Four: for every foe this near, up to so many, more damage dealt and less taken. */
	public static final double KING_HEALTH = 8.0;
	public static final double KING_RANGE = 6.0;
	public static final int KING_FOES = 5;
	public static final double KING_FORCE = 0.1;
	public static final float KING_GUARD = 0.07f;

	/**
	 * Soulfire, two pieces: no poison, no wither, no weakness. Four: this near, the wearer and those on their side are healed
	 * every so often, and the others take less.
	 */
	public static final double SOUL_RANGE = 10.0;
	public static final int SOUL_EVERY = 60;
	public static final float SOUL_HEAL = 2.0f;
	public static final float SOUL_GUARD = 0.3f;

	/** What is left of the wait of a technique for whoever wears the whole set that goes with the weapon. */
	public static final float MATCHED_WAIT = 0.8f;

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
		/** Until when nobody takes aim, from when on the mist can rise again, and the foes around the crown. */
		long hidden;
		long fog;
		int foes;
	}

	private static final List<Snare> SNARES = new ArrayList<>();
	private static final List<Bolt> BOLTS = new ArrayList<>();
	private static final Map<UUID, State> STATES = new HashMap<>();

	private ArmorEffects() {}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(SnarePayload.TYPE, SnarePayload.CODEC);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(source.is(DamageTypeTags.IS_FIRE) && entity instanceof ServerPlayer && has(entity, ArmorSet.SUN_IRON, HALF))
						&& !(source.is(DamageTypeTags.IS_FALL) && entity instanceof ServerPlayer && has(entity, ArmorSet.MIST, HALF)));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof Enemy && source.getEntity() instanceof ServerPlayer player && player.isAlive() && has(player, ArmorSet.SAND_KING, FULL)) {
				hide(player);
			}
		});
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
				|| effect.equals(MobEffects.WITHER) && has(entity, ArmorSet.UMBRAL, HALF)
				|| effect.equals(MobEffects.SLOWNESS) && has(entity, ArmorSet.SAND_KING, HALF)
				|| (effect.equals(MobEffects.POISON) || effect.equals(MobEffects.WITHER) || effect.equals(MobEffects.WEAKNESS)) && has(entity, ArmorSet.SOULFIRE, HALF);
	}

	/** Whether that enemy cannot take aim at the player for now; bosses always can. */
	public static boolean hidden(Mob mob, ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return state != null && state.hidden > player.level().getGameTime() && SandDance.isLosable(mob);
	}

	private static void hide(ServerPlayer player) {
		ServerLevel level = player.level();
		state(player).hidden = level.getGameTime() + HIDDEN;
		level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(32.0), mob -> mob.getTarget() == player && SandDance.isLosable(mob))
				.forEach(SandDance::forget);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, player.getX(), player.getY(0.5), player.getZ(), 14, 0.3, 0.6, 0.3, 0.01);
	}

	/** How long the wait after a technique is for this player: shorter with the whole set that goes with the weapon. */
	static int wait(Player player, Technique technique) {
		ArmorSet set = setOf(technique.style);
		return set != null && has(player, set, FULL) ? Math.round(technique.cooldown * MATCHED_WAIT) : technique.cooldown;
	}

	private static ArmorSet setOf(WeaponSwings.Style style) {
		return switch (style) {
			case TWIN -> ArmorSet.SAND_KING;
			case BOW -> ArmorSet.MIST;
			case AXE -> ArmorSet.WITHERED_KING;
			case STAFF -> ArmorSet.SOULFIRE;
			default -> null;
		};
	}

	/** The weapon that goes with a set, or null. */
	public static Item weaponOf(ArmorSet set) {
		return switch (set) {
			case SAND_KING -> ModItems.SAND_KING_TWINBLADES;
			case MIST -> ModItems.MIST_LONGBOW;
			case WITHERED_KING -> ModItems.WITHERED_KING_AXE;
			case SOULFIRE -> ModItems.SOULFIRE_STAFF;
			default -> null;
		};
	}

	/** What really arrives of damage of any kind that is about to hurt somebody: more from some wearers, less to others. */
	public static float soften(LivingEntity entity, DamageSource source, float amount) {
		if (source.getEntity() instanceof ServerPlayer attacker && attacker != entity) {
			if (entity.isOnFire() && has(attacker, ArmorSet.SUN_IRON, FULL)) {
				amount *= 1.0f + SEAR;
			}
			if (source.getDirectEntity() == attacker && has(attacker, ArmorSet.SAND_KING, FULL) && SandDance.isBehind(attacker, entity)) {
				amount *= 1.0f + FROM_BEHIND;
			}
			if (has(attacker, ArmorSet.MIST, FULL) && attacker.distanceTo(entity) >= FAR) {
				amount *= 1.0f + FAR_MORE;
			}
		}
		if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && guarded(entity)) {
			amount *= 1.0f - SOUL_GUARD;
		}
		if (!(entity instanceof ServerPlayer player)) {
			return amount;
		}
		if (source.getDirectEntity() != null && source.getDirectEntity().entityTags().contains(TRAP_ARROW)) {
			amount *= trapShare(player);
		}
		if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && has(player, ArmorSet.WITHERED_KING, FULL)) {
			amount *= 1.0f - KING_GUARD * state(player).foes;
		}
		return amount >= CRYSTAL_FROM && breaks(player, source) ? amount * CRYSTAL_SHARE : amount;
	}

	/** Whether somebody stands near one who wears all of the soulfire set, on whose side they are. */
	private static boolean guarded(LivingEntity entity) {
		if (!(entity instanceof Player || entity instanceof CompanionEntity) || !(entity.level() instanceof ServerLevel level)) {
			return false;
		}
		for (ServerPlayer wearer : level.players()) {
			if (wearer != entity && wearer.isAlive() && wearer.distanceTo(entity) <= SOUL_RANGE && has(wearer, ArmorSet.SOULFIRE, FULL)) {
				return true;
			}
		}
		return false;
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
		if (has(player, ArmorSet.MIST, FULL)) {
			fog(player, enemy);
		}
		if (has(player, ArmorSet.SUN_IRON, FULL) && !enemy.fireImmune()) {
			if (!enemy.isOnFire()) {
				WeaponSwings.sound(player, SoundEvents.FIRECHARGE_USE, 0.6f, 1.2f);
			}
			enemy.igniteForSeconds(BURN_SECONDS);
			player.level().sendParticles(ParticleTypes.FLAME, enemy.getX(), enemy.getY(0.5), enemy.getZ(), 12, enemy.getBbWidth() * 0.4, enemy.getBbHeight() * 0.25, enemy.getBbWidth() * 0.4, 0.03);
		}
	}

	/** A mist around the player in which the enemies, the one who struck first of all, are slow; bosses and the big less so. */
	private static void fog(ServerPlayer player, LivingEntity striker) {
		ServerLevel level = player.level();
		long now = level.getGameTime();
		State state = state(player);
		if (state.fog > now) {
			return;
		}
		state.fog = now + FOG_COOLDOWN;
		for (LivingEntity enemy : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(FOG_RANGE),
				e -> (e instanceof Enemy || e == striker) && Targets.mayHit(player, e) && e.distanceTo(player) <= FOG_RANGE && !Immunity.BINDING.covers(e))) {
			enemy.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, FOG_TICKS, WhipPull.isHeavy(enemy) ? 1 : 3), player);
		}
		level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.5, player.getZ(), 60, FOG_RANGE * 0.45, 0.4, FOG_RANGE * 0.45, 0.01);
		WeaponSwings.sound(player, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.6f, 0.8f);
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

		change(player, Attributes.MOVEMENT_SPEED, "sand_king", SAND_SWIFT, Operation.ADD_MULTIPLIED_BASE, has(player, ArmorSet.SAND_KING, HALF));
		if (has(player, ArmorSet.SAND_KING, HALF)) {
			player.removeEffect(MobEffects.SLOWNESS);
		}
		if (state.hidden > now && now % 5 == 0) { // some keep their target in their memory, not where setTarget puts it
			player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(32.0), mob -> mob.getTarget() == player && SandDance.isLosable(mob))
					.forEach(SandDance::forget);
		}
		crown(player, state, now);
		soulfire(player, now);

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

	private static void crown(ServerPlayer player, State state, long now) {
		change(player, Attributes.MAX_HEALTH, "withered_king", KING_HEALTH, Operation.ADD_VALUE, has(player, ArmorSet.WITHERED_KING, HALF));
		if (player.getHealth() > player.getMaxHealth()) {
			player.setHealth(player.getMaxHealth());
		}
		if (!has(player, ArmorSet.WITHERED_KING, FULL)) {
			state.foes = 0;
		} else if (now % 5 == 0) {
			state.foes = Math.min(KING_FOES, player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(KING_RANGE),
					e -> e instanceof Enemy && Targets.mayHit(player, e) && e.distanceTo(player) <= KING_RANGE).size());
		}
		// the strength changes with their number, so it is taken off first
		var attack = player.getAttribute(Attributes.ATTACK_DAMAGE);
		Identifier id = DelversRealm.id("set_withered_king_foes");
		AttributeModifier had = attack.getModifier(id);
		double more = KING_FORCE * state.foes;
		if (had != null && had.amount() != more) {
			attack.removeModifier(id);
		}
		change(player, Attributes.ATTACK_DAMAGE, "withered_king_foes", more, Operation.ADD_MULTIPLIED_TOTAL, state.foes > 0);
	}

	private static void soulfire(ServerPlayer player, long now) {
		if (has(player, ArmorSet.SOULFIRE, HALF)) {
			player.removeEffect(MobEffects.POISON);
			player.removeEffect(MobEffects.WITHER);
			player.removeEffect(MobEffects.WEAKNESS);
		}
		if (now % SOUL_EVERY != 0 || !player.isAlive() || player.isSpectator() || !has(player, ArmorSet.SOULFIRE, FULL)) {
			return;
		}
		for (LivingEntity friend : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(SOUL_RANGE),
				e -> (e instanceof Player && !e.isSpectator() || e instanceof CompanionEntity companion && !companion.isDowned())
						&& e.isAlive() && e.distanceTo(player) <= SOUL_RANGE && e.getHealth() < e.getMaxHealth())) {
			float before = friend.getHealth();
			friend.heal(SOUL_HEAL);
			if (friend.getHealth() > before) {
				player.level().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, friend.getX(), friend.getY(0.3), friend.getZ(), 6, 0.3, 0.3, 0.3, 0.01);
			}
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
