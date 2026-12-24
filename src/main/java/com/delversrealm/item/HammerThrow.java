package com.delversrealm.item;

import com.delversrealm.DelversRealm;
import com.delversrealm.network.HammerPayload;
import com.delversrealm.network.WeaponMotionPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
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
 * Throwing the great prism hammer, and in the same way some other weapons: it flies out in a bow to the right and comes back from the left, spinning, and strikes
 * everybody in its way once on the way out and once on the way back. The item never leaves the player; the client shows
 * the hand empty meanwhile. The times follow the motions "throw", "throw_wait" and "catch".
 */
public final class HammerThrow {
	/** What flies: the hammer, or at the end of its whirl the umbral scythe, which goes in a wider bow, the two blades of the sand king, which cross where they turn, or the axe of the withered king, which turns end over end. */
	public enum Kind {
		HAMMER(REACH, BOW, FLIGHT, SHARE, GIRTH, HammerPayload.THROWN, WeaponMotionPayload.HURL),
		SCYTHE(11.0, 3.2, 36, 0.9f, 1.7, HammerPayload.THROWN_SCYTHE, WeaponMotionPayload.WHIRL_THROW),
		BLADES(7.8, 2.5, 24, 0.8f, 1.0, HammerPayload.THROWN_SUN, WeaponMotionPayload.BLADES),
		/** Over the head and end over end, lowest where it turns. */
		AXE(7.5, 1.6, 38, 0.8f, 1.1, HammerPayload.THROWN_AXE, WeaponMotionPayload.AXE_THROW);

		final double reach;
		final double bow;
		final int flight;
		final float share;
		final double girth;
		final int step;
		final int motion;

		Kind(double reach, double bow, int flight, float share, double girth, int step, int motion) {
			this.reach = reach;
			this.bow = bow;
			this.flight = flight;
			this.share = share;
			this.girth = girth;
			this.step = step;
			this.motion = motion;
		}

		/** When it leaves the hand, how long that motion takes, and the one with which it is caught. */
		public int release() {
			return this == BLADES ? 6 : this == AXE ? 9 : RELEASE;
		}

		public int throwTicks() {
			return this == BLADES ? 12 : this == AXE ? 20 : THROW_TICKS;
		}

		public int catchTicks() {
			return this == BLADES ? 10 : this == AXE ? 18 : CATCH_TICKS;
		}

		/** How far into that motion the hand has it again. */
		public int catchAt() {
			return this == AXE ? 3 : CATCH_AT;
		}

		/** So far below the straight way it is halfway, if it goes as far as it can, and so far above and below its middle it strikes. */
		private double dip() {
			return this == AXE ? 0.95 : 0.0;
		}

		private double halfHeight() {
			return this == AXE ? 1.1 : HALF_HEIGHT;
		}

		private Swimming.Shift shift() {
			return this == AXE ? Swimming.Shift.AXE_HIGH : Swimming.Shift.of(WeaponSwings.Style.HAMMER);
		}

		private Vec3 leaves(boolean other) {
			return this == BLADES ? new Vec3(1.66, other ? -0.41 : 0.41, other ? 0.68 : 0.76) : this == AXE ? new Vec3(1.93, -0.06, 1.75) : LEAVES;
		}

		private Vec3 caught(boolean other) {
			return this == BLADES ? new Vec3(1.12, other ? -0.88 : 0.88, 1.3) : this == AXE ? new Vec3(1.45, 0.21, 2.23) : CAUGHT;
		}

		/** What this step of the payload shows, and null for anything that does not come back. */
		public static Kind of(int step) {
			return switch (step) {
				case HammerPayload.THROWN -> HAMMER;
				case HammerPayload.THROWN_SCYTHE -> SCYTHE;
				case HammerPayload.THROWN_SUN, HammerPayload.THROWN_WIND -> BLADES;
				case HammerPayload.THROWN_AXE -> AXE;
				default -> null;
			};
		}
	}

	/** One of the things in the air; only the blades are two, the second of which leaves the other hand and flies the other way round. */
	private static final class Blade {
		final boolean other;
		Vec3 from;
		float width;
		Vec3 at;
		final Set<Integer> out = new HashSet<>();
		final Set<Integer> back = new HashSet<>();

		Blade(boolean other) {
			this.other = other;
		}
	}

	/** When it leaves the hand and how long the motion takes, in ticks. */
	public static final int RELEASE = 7;
	public static final int THROW_TICKS = 16;
	/** How far into the motion the hand has it again, and how long that takes. */
	public static final int CATCH_AT = 2;
	public static final int CATCH_TICKS = 14;
	public static final int COOLDOWN = 120;
	/** The way ahead and to the side if nothing is in the way, and how long that takes. */
	public static final double REACH = 9.4;
	private static final double BOW = 2.1;
	public static final int FLIGHT = 32;
	private static final int SHORTEST = 12;
	/** Share of the attack damage each time, and how close it has to pass. */
	public static final float SHARE = 0.9f;
	private static final double GIRTH = 1.3;
	private static final double HALF_HEIGHT = 0.7;
	/** The middle of the flying hammer when it leaves the hand and when it is caught: ahead of, to the right of and above the feet. */
	private static final Vec3 LEAVES = new Vec3(1.65, 0.0, 0.85);
	private static final Vec3 CAUGHT = new Vec3(1.3, 0.25, 1.7);

	private static final class Thrown {
		final Kind kind;
		final ServerLevel level;
		final ItemStack weapon;
		final long start;
		/** Empty until it has left the hand. */
		final List<Blade> blades = new ArrayList<>();
		Vec3 way;
		int ticks;
		long left;
		float damage;
		boolean worn;
		boolean caught;

		Thrown(Kind kind, ServerLevel level, ItemStack weapon) {
			this.kind = kind;
			this.level = level;
			this.weapon = weapon;
			this.start = level.getGameTime();
		}
	}

	private static final Map<UUID, Thrown> THROWN = new HashMap<>();
	/** Only there to ask the game how long the wait still is; the item's own is for the wave. */
	private static ItemStack timer;

	private HammerThrow() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> THROWN.entrySet().removeIf(entry -> {
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			return player == null || !player.isAlive() || player.level() != entry.getValue().level || !tick(player, entry.getValue());
		}));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> THROWN.clear());
	}

	/** From swinging it to throw until it is caught again: nothing else can be done with it. */
	public static boolean isAway(ServerPlayer player) {
		return THROWN.containsKey(player.getUUID());
	}

	/** Whether weapons of that style can be thrown like that. */
	static boolean throwsIt(WeaponSwings.Style style) {
		return style == WeaponSwings.Style.HAMMER || style == WeaponSwings.Style.SCYTHE || style == WeaponSwings.Style.TWIN || style == WeaponSwings.Style.AXE;
	}

	private static ItemStack timer() {
		if (timer == null) {
			timer = new ItemStack(Items.AMETHYST_SHARD);
			timer.set(DataComponents.USE_COOLDOWN, new UseCooldown(COOLDOWN / 20.0f, Optional.of(DelversRealm.id("hammer_throw"))));
		}
		return timer;
	}

	/** The part of the wait that is left, from 1 to 0; known to both sides. */
	public static float waiting(Player player, float partialTick) {
		return player.getCooldowns().getCooldownPercent(timer(), partialTick);
	}

	public static boolean start(ServerPlayer player) {
		ItemStack hammer = player.getMainHandItem();
		if (!hammer.is(ModItems.PRISM_HAMMER) || player.isSpectator() || !player.isAlive() || player.isUsingItem() || player.isSleeping() || player.isFallFlying()
				|| isAway(player) || HammerWave.isSwinging(player) || waiting(player, 0.0f) > 0.0f) {
			return false;
		}
		player.getCooldowns().addCooldown(timer(), COOLDOWN);
		launch(player, Kind.HAMMER);
		return true;
	}

	/** Swings what is in the player's hand to throw it. */
	static void launch(ServerPlayer player, Kind kind) {
		ItemStack weapon = player.getMainHandItem();
		THROWN.put(player.getUUID(), new Thrown(kind, player.level(), weapon));
		if (kind != Kind.BLADES) {
			player.getCooldowns().addCooldown(weapon, kind.throwTicks()); // both sides know from that that there is nothing to raise
		}
		WeaponSwings.occupy(player, kind.throwTicks());
		WeaponSwings.show(player, kind.motion, true);
	}

	// ------------------------------------------------------------------ the way it flies, the same for both sides

	/** Where its middle is after the share {@code s} of the flight. {@code hand} is where it will be caught, as things are now. */
	public static Vec3 at(Kind kind, Vec3 from, Vec3 way, float width, Vec3 hand, float s) {
		Vec3 right = WeaponSwings.flat(way).normalize();
		right = new Vec3(-right.z, 0.0, right.x);
		return from.lerp(hand, s * s).add(way.scale(Math.sin(Math.PI * s))).add(right.scale(width * Math.sin(2.0 * Math.PI * s)))
				.add(0.0, -kind.dip() * way.length() / kind.reach * Math.sin(Math.PI * s), 0.0);
	}

	/** Where that player will catch it, turned like {@code yaw}. */
	public static Vec3 hand(Player player, Kind kind, boolean other, float yaw, float partialTick) {
		return place(player, yaw, partialTick, kind.caught(other), Swimming.Shift.CATCH);
	}

	private static Vec3 place(Player player, float yaw, float partialTick, Vec3 offset, Swimming.Shift shift) {
		return Swimming.spot(player.getPosition(partialTick), yaw, player.getViewXRot(partialTick), Swimming.amount(player, partialTick),
				offset.x, left(player) ? -offset.y : offset.y, offset.z, shift);
	}

	// ------------------------------------------------------------------ on the server

	/** False when it is all over. */
	private static boolean tick(ServerPlayer player, Thrown thrown) {
		long now = thrown.level.getGameTime();
		if (thrown.blades.isEmpty()) {
			if (now - thrown.start >= thrown.kind.release()) {
				if (player.getMainHandItem() != thrown.weapon) {
					return false; // put away before it was thrown
				}
				release(player, thrown);
			}
			return true;
		}
		long since = now - thrown.left;
		if (since <= thrown.ticks) {
			for (Blade blade : thrown.blades) {
				Vec3 to = at(thrown.kind, blade.from, thrown.way, blade.width, hand(player, thrown.kind, blade.other, player.getYRot(), 1.0f), since / (float) thrown.ticks);
				strike(player, thrown, blade, blade.at, to, since * 2 <= thrown.ticks ? blade.out : blade.back);
				blade.at = to;
				if (since % 4 == 0 && !blade.other) {
					thrown.level.playSound(null, to.x, to.y, to.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.5f, thrown.kind == Kind.BLADES ? 1.5f : 0.6f);
				}
			}
			if (since == thrown.ticks && !thrown.caught) {
				thrown.caught = true;
				WeaponSwings.sound(player, thrown.kind == Kind.HAMMER ? SoundEvents.AMETHYST_BLOCK_HIT : SoundEvents.TRIDENT_RETURN, 1.2f, 0.6f);
				WeaponSwings.sound(player, SoundEvents.PLAYER_ATTACK_STRONG, 0.6f, thrown.kind == Kind.BLADES ? 1.3f : 0.6f);
			}
		}
		return since < thrown.ticks + thrown.kind.catchTicks() - thrown.kind.catchAt();
	}

	private static boolean left(Player player) {
		return player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT;
	}

	private static void release(ServerPlayer player, Thrown thrown) {
		float swims = Swimming.amount(player, 1.0f);
		Vec3 start = swims > 0.0f ? Swimming.middle(player.position(), swims) : player.position().add(0.0, LEAVES.z, 0.0);
		// not through a wall right in front
		Blade first = new Blade(false);
		first.from = ScytheReap.clip(player, start, place(player, player.getYRot(), 1.0f, thrown.kind.leaves(false), thrown.kind.shift()));
		thrown.blades.add(first);
		Vec3 way = aim(player, first.from, thrown.kind.reach);
		double ahead = room(player, first.from, way, thrown.kind.reach);
		thrown.way = way.scale(ahead);
		double bow = thrown.kind.bow * ahead / thrown.kind.reach;
		Vec3 flat = WeaponSwings.flat(way).normalize();
		Vec3 right = new Vec3(-flat.z, 0.0, flat.x);
		// it is farthest to either side about halfway
		Vec3 middle = first.from.add(thrown.way.scale(0.7));
		bow = Math.min(bow, Math.min(room(player, middle, right, bow), room(player, middle, right.scale(-1.0), bow)));
		first.width = (float) (left(player) ? -bow : bow);
		if (thrown.kind == Kind.BLADES) {
			Blade second = new Blade(true);
			second.from = ScytheReap.clip(player, start, place(player, player.getYRot(), 1.0f, thrown.kind.leaves(true), Swimming.Shift.of(WeaponSwings.Style.TWIN)));
			second.width = -first.width;
			thrown.blades.add(second);
		}
		thrown.ticks = Math.max(SHORTEST, (int) Math.round(thrown.kind.flight * ahead / thrown.kind.reach));
		thrown.left = thrown.level.getGameTime();
		thrown.damage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE) * thrown.kind.share;
		int busy = thrown.ticks + thrown.kind.catchTicks() - thrown.kind.catchAt();
		WeaponSwings.occupy(player, busy);
		if (thrown.kind != Kind.BLADES) {
			player.getCooldowns().addCooldown(thrown.weapon, busy);
		}
		WeaponSwings.sound(player, SoundEvents.TRIDENT_THROW.value(), 1.0f, thrown.kind == Kind.BLADES ? 1.2f : 0.5f);
		for (Blade blade : thrown.blades) {
			blade.at = blade.from;
			WeaponSwings.send(player, new HammerPayload(player.getId(), blade.other ? HammerPayload.THROWN_WIND : thrown.kind.step, blade.from, thrown.way, blade.width, thrown.ticks), true);
			strike(player, thrown, blade, start, blade.from, blade.out);
		}
	}

	/** Level, unless the player aims higher or at something that is lower. */
	private static Vec3 aim(ServerPlayer player, Vec3 from, double reach) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getViewVector(1.0f);
		LivingEntity target = Targets.aimedAt(player, reach + 3.0);
		Vec3 spot = target != null ? target.getBoundingBox().getCenter() : ScytheReap.clip(player, eye, eye.add(look.scale(reach + 2.0)));
		Vec3 to = spot.subtract(from);
		float pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
		boolean higher = pitch < -8.0f && to.horizontalDistance() > 1.0;
		boolean lower = spot.y < player.getY() - 0.7;
		return Vec3.directionFromRotation(higher || lower ? Mth.clamp(pitch, -60.0f, 60.0f) : 0.0f, player.getYRot());
	}

	/** So far it can go that way without its head in a wall. */
	private static double room(ServerPlayer player, Vec3 from, Vec3 way, double range) {
		double free = ScytheReap.clip(player, from, from.add(way.scale(range + 1.0))).distanceTo(from);
		return Mth.clamp(free - 1.0, 0.0, range);
	}

	private static void strike(ServerPlayer player, Thrown thrown, Blade blade, Vec3 a, Vec3 b, Set<Integer> passed) {
		double girth = thrown.kind.girth;
		for (LivingEntity enemy : thrown.level.getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(girth + 1.0, 2.0, girth + 1.0),
				e -> !passed.contains(e.getId()) && Targets.mayHit(player, e))) {
			AABB box = enemy.getBoundingBox().inflate(girth, thrown.kind.halfHeight(), girth);
			if (!box.contains(a) && !box.contains(b) && box.clip(a, b).isEmpty()) {
				continue;
			}
			Vec3 middle = enemy.getBoundingBox().getCenter();
			if (ScytheReap.clip(player, b, middle).distanceToSqr(middle) > 0.01) {
				continue; // behind a wall
			}
			passed.add(enemy.getId());
			enemy.invulnerableTime = 0;
			// blades that come back into somebody's back strike it like any other cut from behind
			Vec3 way = b.subtract(a);
			boolean behind = thrown.kind == Kind.BLADES && Vec3.directionFromRotation(0.0f, enemy.yBodyRot).dot(WeaponSwings.flat(way).normalize()) > 0.4;
			if (enemy.hurtServer(thrown.level, thrown.level.damageSources().playerAttack(player), behind ? thrown.damage * SandDance.BEHIND_FORCE : thrown.damage)) {
				if (behind) {
					SandDance.stabbed(player, enemy);
				}
				enemy.knockback(thrown.kind == Kind.BLADES ? 0.15 : 0.4, -way.x, -way.z);
				if (thrown.kind == Kind.HAMMER) {
					HammerWave.splinters(thrown.level, middle, 10, 0.3);
					thrown.level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1.0f, 0.6f);
				}
				if (!thrown.worn && player.getMainHandItem() == thrown.weapon) {
					thrown.worn = true;
					thrown.weapon.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
				}
			}
		}
	}
}
