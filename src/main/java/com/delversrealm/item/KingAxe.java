package com.delversrealm.item;

import com.delversrealm.DelversRealm;
import com.delversrealm.enemy.Boss;
import com.delversrealm.enemy.Immunity;
import com.delversrealm.network.TechniqueShowPayload;
import com.delversrealm.network.WeaponMotionPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The techniques of the axe of the withered king: spun around for as long as the use key is held, a root that runs ahead
 * and holds whoever is in its way, a blow after which neither shield nor armour helps for a while, and the throw
 * ({@link HammerThrow}). The times follow its motions.
 */
public final class KingAxe {
	/** Until it goes round, one turn (not a whole number, like the motion) and how many there are at most. */
	public static final int SPIN_START = 10;
	public static final float TURN = 12.8f;
	public static final int TURNS = 8;
	/** After it was let go it goes round once more, slower. */
	public static final int SPIN_END = 21;
	private static final int LAST_BLOW = 6;
	public static final double SPIN_RANGE = 3.6;
	public static final float SPIN_FORCE = 0.6f;

	/** The butt on the ground, how long the motion takes, how fast the root runs (blocks a tick) and how far. */
	public static final int ROOT_BLOW = 13;
	public static final int ROOT_TICKS = 32;
	private static final double ROOT_SPEED = 1.0;
	public static final double ROOT_RANGE = 5.5;
	private static final double ROOT_HALF_WIDTH = 1.0;
	/** The root comes out of the ground so far ahead. */
	private static final double ROOT_FROM = 0.5;
	public static final float ROOT_FORCE = 0.8f;
	/** How long roots hold: until they have grown, and once through their motion. */
	public static final int ROOTS_GROW = 9;
	public static final int ROOTS_HOLD = ROOTS_GROW + 48;
	private static final double DEEP = 2.5;

	/** When it bites and shields give way, when it comes through, and how long the motion takes. */
	public static final int BITE = 15;
	public static final int THROUGH = 18;
	public static final int GUARD_TICKS = 34;
	private static final double GUARD_RANGE = 3.8;
	private static final double GUARD_ANGLE = 38.0;
	public static final float GUARD_FORCE = 1.8f;
	/** How long shields cannot be raised, in seconds, and armour is of no use, in ticks; that of bosses still is by half. */
	private static final float SHIELD_SECONDS = 5.0f;
	public static final int BARED = 160;
	private static final double BOSS_BARED = 0.5;

	private static final Identifier BROKEN = DelversRealm.id("guard_broken");
	private static final List<Holder<Attribute>> GUARDS = List.of(Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS);

	private static final class Root {
		final ServerPlayer player;
		final ServerLevel level;
		final ItemStack weapon;
		final Vec3 from;
		final Vec3 way;
		final double length;
		final float damage;
		final long start;
		final Set<Integer> passed = new HashSet<>();

		Root(ServerPlayer player, Vec3 from, Vec3 way, double length) {
			this.player = player;
			this.level = player.level();
			this.weapon = player.getMainHandItem();
			this.from = from;
			this.way = way;
			this.length = length;
			this.damage = Techniques.damage(player) * ROOT_FORCE;
			this.start = level.getGameTime();
		}
	}

	private record Held(ServerPlayer player, LivingEntity enemy, ServerLevel level, Vec3 at, boolean heavy, long start) {}

	private static final List<Root> ROOTS = new ArrayList<>();
	private static final Map<LivingEntity, Held> HELD = new HashMap<>();
	/** Those without the help of their armour, and until when. */
	private static final Map<LivingEntity, Long> BARE = new HashMap<>();

	private KingAxe() {}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			ROOTS.removeIf(root -> root.player.isRemoved() || root.player.level() != root.level || !run(root));
			HELD.values().removeIf(held -> !hold(held));
			for (Iterator<Map.Entry<LivingEntity, Long>> all = BARE.entrySet().iterator(); all.hasNext(); ) {
				Map.Entry<LivingEntity, Long> bare = all.next();
				LivingEntity enemy = bare.getKey();
				long left = bare.getValue() - enemy.level().getGameTime();
				if (left <= 0 || enemy.isRemoved() || !enemy.isAlive()) {
					armour(enemy, 0.0);
					all.remove();
				} else if (left % 10 == 0 && enemy.level() instanceof ServerLevel level) {
					level.sendParticles(ParticleTypes.CRIT, enemy.getX(), enemy.getY(0.7), enemy.getZ(), 3, enemy.getBbWidth() * 0.4, enemy.getBbHeight() * 0.2, enemy.getBbWidth() * 0.4, 0.02);
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			ROOTS.clear();
			HELD.clear();
			BARE.clear();
		});
	}

	static void start(ServerPlayer player, Techniques.Run run) {
		switch (run.technique) {
			case SPIN -> {
				Techniques.occupy(player, SPIN_START + turned(TURNS) + SPIN_END);
				WeaponSwings.show(player, WeaponMotionPayload.SPIN, true);
			}
			case ROOT_BIND -> begin(player, WeaponMotionPayload.ROOT_BIND, ROOT_TICKS);
			case GUARD_BREAK -> begin(player, WeaponMotionPayload.GUARD_BREAK, GUARD_TICKS);
			default -> HammerThrow.launch(player, HammerThrow.Kind.AXE);
		}
	}

	private static void begin(ServerPlayer player, int motion, int ticks) {
		Techniques.occupy(player, ticks);
		WeaponSwings.show(player, motion, true);
		WeaponSwings.sound(player, SoundEvents.SOUL_ESCAPE.value(), 0.8f, 0.6f);
	}

	/** False at the end. */
	static boolean tick(ServerPlayer player, Techniques.Run run) {
		int age = run.age();
		switch (run.technique) {
			case SPIN -> {
				return spin(player, run, age);
			}
			case ROOT_BIND -> {
				if (age == ROOT_BLOW) {
					root(player);
				}
				return age < ROOT_TICKS;
			}
			case GUARD_BREAK -> {
				if (age == BITE) {
					bite(player);
				} else if (age == THROUGH) {
					WeaponSwings.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.4f);
					WeaponSwings.sound(player, SoundEvents.PLAYER_ATTACK_STRONG, 1.0f, 0.5f);
					WeaponSwings.hit(player, WeaponSwings.reached(player, GUARD_RANGE, GUARD_ANGLE, -1), GUARD_FORCE, 1.0f, 0.5);
				}
				return age < GUARD_TICKS;
			}
			default -> {
				return false;
			}
		}
	}

	// ------------------------------------------------------------------ round and round

	/** So many turns take that many ticks. */
	private static int turned(int turns) {
		return Math.round(TURN * turns);
	}

	/** {@code run.step} counts the turns that are done, {@code run.mark} is when it began to slow down. */
	private static boolean spin(ServerPlayer player, Techniques.Run run, int age) {
		if (run.mark > 0) {
			if (age == run.mark + LAST_BLOW) {
				around(player, run);
			}
			return age < run.mark + SPIN_END;
		}
		int turning = age - SPIN_START;
		if (turning == turned(run.step) + Math.round(TURN / 2.0f)) {
			around(player, run);
		}
		if (turning >= turned(run.step + 1)) {
			run.step++;
			if (run.let >= 0 || run.step >= TURNS) {
				run.mark = age;
				Techniques.cool(player, Technique.SPIN);
				Techniques.occupy(player, SPIN_END);
				WeaponSwings.show(player, WeaponMotionPayload.SPIN_END, true);
			}
		}
		return true;
	}

	/** Once around: everybody near, and out of the way a little. */
	private static void around(ServerPlayer player, Techniques.Run run) {
		WeaponSwings.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.5f);
		boolean struck = false;
		for (LivingEntity enemy : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(SPIN_RANGE + 2.0, 1.5, SPIN_RANGE + 2.0), e -> {
			AABB box = e.getBoundingBox();
			return WeaponSwings.flat(e.position().subtract(player.position())).length() <= SPIN_RANGE + e.getBbWidth() / 2.0 && box.maxY >= player.getY() - 0.5
					&& box.minY <= player.getY() + 2.2 && Targets.mayHit(player, e) && player.hasLineOfSight(e);
		})) {
			struck |= Techniques.cut(player, enemy, Techniques.damage(player) * SPIN_FORCE);
		}
		if (struck && run.at == null) {
			run.at = player.position(); // it wears by one, however many turns there are
			run.weapon.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
		}
	}

	// ------------------------------------------------------------------ the root

	private static void root(ServerPlayer player) {
		Vec3 way = Vec3.directionFromRotation(0.0f, player.getYRot());
		Vec3 above = player.position().add(0.0, 0.6, 0.0);
		double length = ScytheReap.clip(player, above, above.add(way.scale(ROOT_RANGE))).distanceTo(above);
		Vec3 ground = ScytheReap.clip(player, above, above.add(0.0, -DEEP, 0.0));
		WeaponSwings.sound(player, SoundEvents.MACE_SMASH_GROUND, 0.7f, 0.8f);
		WeaponSwings.sound(player, SoundEvents.ROOTED_DIRT_BREAK, 1.3f, 0.6f);
		WeaponSwings.sound(player, SoundEvents.CREAKING_ACTIVATE, 0.8f, 0.7f);
		if (above.y - ground.y < DEEP - 0.01 && length > ROOT_FROM) { // it runs through ground: whoever swims high above it has none
			Techniques.show(player, TechniqueShowPayload.ROOT, ground.add(way.scale(ROOT_FROM)), ground.add(way.scale(length)), player.getYRot(), 1.0f, 0);
		}
		ROOTS.add(new Root(player, above, way, length));
	}

	/** False when it has got to its end. */
	private static boolean run(Root root) {
		double reached = Math.min(root.length, (root.level.getGameTime() - root.start) * ROOT_SPEED + 1.0);
		Vec3 end = root.from.add(root.way.scale(reached));
		for (LivingEntity enemy : root.level.getEntitiesOfClass(LivingEntity.class, new AABB(root.from, end).inflate(ROOT_HALF_WIDTH + 1.5, 1.8, ROOT_HALF_WIDTH + 1.5),
				e -> !root.passed.contains(e.getId()) && Targets.mayHit(root.player, e))) {
			Vec3 to = WeaponSwings.flat(enemy.position().subtract(root.from));
			double ahead = to.dot(root.way);
			double half = enemy.getBbWidth() / 2.0;
			Vec3 middle = new Vec3(enemy.getX(), Math.max(enemy.getY(0.5), root.from.y), enemy.getZ());
			if (ahead < -half || ahead > reached + half || to.subtract(root.way.scale(ahead)).length() > ROOT_HALF_WIDTH + half
					|| ScytheReap.clip(root.player, root.from, middle).distanceToSqr(middle) > 0.01) {
				continue;
			}
			root.passed.add(enemy.getId());
			boolean hurt = Techniques.cut(root.player, enemy, root.damage);
			if (hurt && root.passed.size() == 1 && root.player.getMainHandItem() == root.weapon) {
				root.weapon.hurtAndBreak(1, root.player, EquipmentSlot.MAINHAND);
			}
			if (enemy.isAlive() && !Immunity.BINDING.covers(enemy)) {
				HELD.put(enemy, new Held(root.player, enemy, root.level, enemy.position(), WhipPull.isHeavy(enemy), root.level.getGameTime()));
				float size = Mth.clamp(Math.max(enemy.getBbWidth() / 0.6f, enemy.getBbHeight() / 1.9f), 0.6f, 3.0f);
				Techniques.show(root.player, TechniqueShowPayload.ROOTS, enemy.position(), enemy.position(), root.player.getYRot(), size, enemy.getId());
			}
		}
		return reached < root.length;
	}

	/** False when the roots let go. */
	private static boolean hold(Held held) {
		long age = held.level.getGameTime() - held.start;
		if (age >= ROOTS_HOLD || !held.enemy.isAlive() || held.enemy.isRemoved() || held.enemy.level() != held.level || held.player.isRemoved()) {
			return false;
		}
		WhipThorns.pin(held.enemy, held.at, held.heavy, age % 5 == 0, held.player);
		return true;
	}

	// ------------------------------------------------------------------ the blow on whatever guards them

	private static void bite(ServerPlayer player) {
		List<LivingEntity> reached = WeaponSwings.reached(player, GUARD_RANGE, GUARD_ANGLE, -1);
		for (LivingEntity enemy : reached) {
			ItemStack shield = enemy.getItemBlockingWith();
			BlocksAttacks blocks = shield == null ? null : shield.get(DataComponents.BLOCKS_ATTACKS);
			if (blocks != null) {
				blocks.disable(player.level(), enemy, SHIELD_SECONDS, shield);
			}
			armour(enemy, enemy instanceof Boss ? BOSS_BARED : 1.0);
			BARE.put(enemy, player.level().getGameTime() + BARED);
		}
		if (reached.isEmpty()) {
			WeaponSwings.sound(player, SoundEvents.PLAYER_ATTACK_STRONG, 0.8f, 0.4f);
		} else {
			WeaponSwings.sound(player, SoundEvents.SHIELD_BREAK.value(), 1.0f, 0.7f);
			WeaponSwings.sound(player, SoundEvents.ANVIL_LAND, 0.4f, 0.7f);
		}
	}

	/** Takes that share of the armour away from somebody; 0 gives it all back. */
	private static void armour(LivingEntity enemy, double share) {
		for (Holder<Attribute> guard : GUARDS) {
			AttributeInstance value = enemy.getAttribute(guard);
			if (value != null) {
				value.removeModifier(BROKEN);
				if (share > 0.0) {
					value.addTransientModifier(new AttributeModifier(BROKEN, -share, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
				}
			}
		}
	}
}
