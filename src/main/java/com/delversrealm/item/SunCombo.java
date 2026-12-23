package com.delversrealm.item;

import com.delversrealm.mixin.LivingEntityAccessor;
import com.delversrealm.network.SunSwingPayload;
import com.delversrealm.network.WeaponMotionPayload;
import com.delversrealm.storage.ModComponents;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The blows of the sun greatsword: a swing, a swing back and a slam, one after the other, each of which strikes all
 * enemies it reaches at the moment the blade gets there. Blows that land fill a gauge; a full one lets the sword be set
 * alight, which makes it longer for a while. The times follow the player's motions; the client asks for each blow.
 */
public final class SunCombo {
	public static final int CHARGE_FULL = 6;
	/** Lengths of the three blows and when each strikes, in ticks. */
	public static final int[] LENGTHS = {18, 18, 22};
	public static final int[] BLOWS = {8, 8, 11};
	/** So long after a blow has ended, the next one still follows on from it. */
	public static final int CHAIN = 10;
	/** Setting alight: how long it takes, when the flames are there, and how long they stay. */
	public static final int IGNITE_TICKS = 16;
	public static final int FLAME_AT = 8;
	public static final int FLAME_TICKS = 160;
	/** A blow may be asked for this much before the last one has ended, as ticks of client and server are not in step. */
	private static final int EARLY = 3;
	/** Reach of the swings, to either side of where the player looks in degrees, and of the slam. */
	public static final double SWING_RANGE = 3.2;
	public static final double FLAME_SWING_RANGE = 4.5;
	private static final double SWING_HALF_ANGLE = 80.0;
	public static final double SLAM_AHEAD = 2.8;
	public static final double FLAME_SLAM_AHEAD = 3.75;
	private static final double SLAM_RADIUS = 2.4;
	private static final double FLAME_SLAM_RADIUS = 3.0;

	/** What a player is doing with the sword: a blow (0 to 2) or setting it alight, since when. */
	private static final class State {
		int motion;
		long start;
		int aimed;
		boolean struck;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private SunCombo() {}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(SunSwingPayload.TYPE, SunSwingPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(WeaponMotionPayload.TYPE, WeaponMotionPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SunSwingPayload.TYPE,
				(payload, context) -> swing(context.player(), payload.step(), payload.aimed()));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (Iterator<Map.Entry<UUID, State>> it = STATES.entrySet().iterator(); it.hasNext();) {
				Map.Entry<UUID, State> entry = it.next();
				ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
				if (player == null || !player.isAlive() || !tick(player, entry.getValue())) {
					it.remove();
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> STATES.clear());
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

	// ------------------------------------------------------------------ on the server

	/** Sets the sword in the player's hand alight. */
	public static void ignite(ServerPlayer player) {
		ItemStack stack = player.getMainHandItem();
		if (!ready(stack, player.level().getGameTime()) || player.isSpectator()) {
			return;
		}
		stack.set(ModComponents.SUN_CHARGE, 0);
		stack.set(ModComponents.SUN_IGNITED, player.level().getGameTime());
		State state = new State();
		state.motion = WeaponMotionPayload.IGNITE;
		state.start = player.level().getGameTime();
		STATES.put(player.getUUID(), state);
		show(player, WeaponMotionPayload.IGNITE, true);
	}

	/** Starts the blow {@code step}; false if it cannot start now. */
	public static boolean swing(ServerPlayer player, int step, int aimed) {
		if (step < 0 || step > 2 || !player.getMainHandItem().is(ModItems.SUN_GREATSWORD) || player.isSpectator() || !player.isAlive()
				|| player.isUsingItem()) {
			return false;
		}
		long now = player.level().getGameTime();
		State last = STATES.get(player.getUUID());
		if (last != null) {
			long age = now - last.start;
			if (age < (last.motion == WeaponMotionPayload.IGNITE ? IGNITE_TICKS : LENGTHS[last.motion]) - EARLY) {
				return false;
			}
			if (step != 0 && (last.motion == WeaponMotionPayload.IGNITE || step != (last.motion + 1) % 3)) {
				return false;
			}
		} else if (step != 0) {
			return false;
		}
		State state = new State();
		state.motion = step;
		state.start = now;
		state.aimed = aimed;
		STATES.put(player.getUUID(), state);
		show(player, step, false);
		return true;
	}

	/** One tick of what the player does; false when there is nothing more to it. */
	private static boolean tick(ServerPlayer player, State state) {
		long age = player.level().getGameTime() - state.start;
		if (state.motion == WeaponMotionPayload.IGNITE) {
			if (age >= FLAME_AT && !state.struck) {
				state.struck = true;
				sound(player, SoundEvents.FIRECHARGE_USE, 1.0f, 0.7f);
				sound(player, SoundEvents.BLAZE_SHOOT, 0.7f, 0.6f);
			}
			return age < IGNITE_TICKS;
		}
		if (age >= BLOWS[state.motion] && !state.struck) {
			state.struck = true;
			if (player.getMainHandItem().is(ModItems.SUN_GREATSWORD)) {
				strike(player, state);
			}
		}
		return age < LENGTHS[state.motion] + CHAIN;
	}

	/** The moment the blade gets there. */
	private static void strike(ServerPlayer player, State state) {
		ServerLevel level = player.level();
		ItemStack weapon = player.getMainHandItem();
		boolean slam = state.motion == 2;
		boolean flaming = flaming(weapon, level.getGameTime());
		sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, slam ? 0.5f : 0.65f);
		if (slam) {
			sound(player, SoundEvents.GENERIC_EXPLODE.value(), flaming ? 0.7f : 0.35f, 1.3f);
		}
		List<LivingEntity> reached = reached(player, state.motion, flaming, state.aimed);
		if (reached.isEmpty()) {
			return;
		}
		float damage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE) * (slam || flaming ? 1.0f : RealmWeapons.CLEAVE_SHARE);
		float burn = flaming ? RealmWeapons.BURN_SECONDS + 2.0f : RealmWeapons.BURN_SECONDS;
		double push = slam ? 0.8 : 0.4;
		boolean landed = false;
		for (int i = 0; i < reached.size(); i++) {
			LivingEntity enemy = reached.get(i);
			float before = enemy.getHealth();
			enemy.invulnerableTime = 0; // the blows are slow enough; nobody is spared for having just been hit
			if (i == 0) {
				// The one aimed at takes a full blow as if struck directly, with everything the sword is enchanted with.
				((LivingEntityAccessor) player).delversrealm$setAttackStrengthTicker(100);
				player.attack(enemy);
			} else if (enemy.hurtServer(level, level.damageSources().playerAttack(player), damage)) {
				enemy.knockback(push, player.getX() - enemy.getX(), player.getZ() - enemy.getZ());
			}
			if (enemy.getHealth() < before || !enemy.isAlive()) {
				landed = true;
				enemy.igniteForSeconds(burn);
			}
		}
		if (landed && !flaming && weapon == player.getMainHandItem() && sinceIgnited(weapon, level.getGameTime()) < 0) {
			int charge = Math.min(CHARGE_FULL, charge(weapon) + 1);
			if (charge == CHARGE_FULL && charge(weapon) < CHARGE_FULL) {
				sound(player, SoundEvents.PLAYER_LEVELUP, 0.6f, 1.6f);
			}
			weapon.set(ModComponents.SUN_CHARGE, charge);
		}
	}

	/** The enemies a blow reaches, the one aimed at (or else the one nearest to the middle of the view) first. */
	static List<LivingEntity> reached(Player player, int motion, boolean flaming, int aimed) {
		Vec3 ahead = Vec3.directionFromRotation(0.0f, player.getYRot());
		double far = flaming ? FLAME_SWING_RANGE + 1.0 : SWING_RANGE + 1.0;
		AABB around = player.getBoundingBox().inflate(far + 2.0, 1.5, far + 2.0);
		return player.level().getEntitiesOfClass(LivingEntity.class, around,
						e -> e instanceof Enemy && e.isAlive() && e.isAttackable() && !player.isAlliedTo(e)
								&& (e.getId() == aimed || !(e instanceof NeutralMob neutral && !neutral.isAngry()))
								&& inReach(player, ahead, e, motion, flaming) && player.hasLineOfSight(e))
				.stream()
				.sorted(Comparator.<LivingEntity>comparingInt(e -> e.getId() == aimed ? 0 : 1)
						.thenComparingDouble(e -> -flat(e.position().subtract(player.position())).normalize().dot(ahead)))
				.toList();
	}

	private static boolean inReach(Player player, Vec3 ahead, LivingEntity enemy, int motion, boolean flaming) {
		AABB box = enemy.getBoundingBox();
		if (box.maxY < player.getY() - 1.0 || box.minY > player.getY() + 2.6) {
			return false;
		}
		Vec3 to = flat(enemy.position().subtract(player.position()));
		double half = enemy.getBbWidth() / 2.0;
		double distance = to.length();
		if (motion == 2) {
			double slamAt = flaming ? FLAME_SLAM_AHEAD : SLAM_AHEAD;
			double radius = (flaming ? FLAME_SLAM_RADIUS : SLAM_RADIUS) + half;
			// around where the blade comes down, or under the blade on its way there
			double along = to.dot(ahead);
			double aside = to.subtract(ahead.scale(along)).length();
			return to.subtract(ahead.scale(slamAt)).length() <= radius || along >= 0.0 && along <= slamAt && aside <= 0.7 + half;
		}
		double range = (flaming ? FLAME_SWING_RANGE : SWING_RANGE) + half;
		return distance <= range && (distance <= 1.2 + half || Math.toDegrees(Math.acos(Math.clamp(to.normalize().dot(ahead), -1.0, 1.0))) <= SWING_HALF_ANGLE);
	}

	private static Vec3 flat(Vec3 v) {
		return v.multiply(1.0, 0.0, 1.0);
	}

	private static void sound(ServerPlayer player, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
	}

	/** Tells the others, and the player too if the client did not start this on its own. */
	private static void show(ServerPlayer player, int motion, boolean own) {
		WeaponMotionPayload payload = new WeaponMotionPayload(player.getId(), motion);
		for (ServerPlayer viewer : PlayerLookup.around(player.level(), player.position(), 64.0)) {
			if ((own || viewer != player) && ServerPlayNetworking.canSend(viewer, WeaponMotionPayload.TYPE)) {
				ServerPlayNetworking.send(viewer, payload);
			}
		}
	}
}
