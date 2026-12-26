package com.delversrealm.client.weapon;

import com.delversrealm.item.KingAxe;
import com.delversrealm.item.Swimming.Shift;
import com.delversrealm.item.Techniques;
import com.delversrealm.item.WeaponSwings.Style;
import java.util.function.BooleanSupplier;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/** What glows around the axe of the withered king and comes out of the ground for it. All times are in ticks. */
final class KingAxeView {
	/** The vortex on the axe turns once in so many ticks; for two of the techniques it bursts, from when on after they began and for how long. */
	private static final float VORTEX = 48.0f;
	private static final int ROOT_SURGES = 4;
	private static final int GUARD_SURGES = 6;
	private static final int SURGE = 20;

	/** The ring of the spinning axe: from when on it shows, and when it begins to fade after the key was let go. */
	private static final int RING = 5;
	static final float SLOWS = 3.2f;
	private static final double RING_UP = 14.0 / 16.0;
	private static final double RING_UP_SWIMMING = 17.0 / 16.0;

	/** The root is so long, in blocks. */
	private static final float ROOT = 5.0f;
	private static final int CRUMBLES = 14;
	/** Seen with the own eyes, the breaking guard would cover the enemy. */
	private static final float OWN_SHATTER = 0.6f;

	private KingAxeView() {}

	private static boolean right(AbstractClientPlayer player) {
		return player.getMainArm() == HumanoidArm.RIGHT;
	}

	/** When the vortex is back at its beginning after a technique with a burst. */
	static int settles(boolean root) {
		return (root ? ROOT_SURGES : GUARD_SURGES) + SURGE;
	}

	/** The vortex while nothing special happens, {@code time} after it was at its beginning. */
	static HeldWeapon.Attached vortex(AbstractClientPlayer player, float time) {
		return new HeldWeapon.Attached(WeaponEffects.of(player, "king_aura"), "swirl", time, 0.0f, 0.0f, 1.0f);
	}

	/** The same so long into one of the two techniques with a burst: it is wound up for that first. */
	static HeldWeapon.Attached vortex(AbstractClientPlayer player, boolean root, float acting, float time) {
		int surges = root ? ROOT_SURGES : GUARD_SURGES;
		if (acting < surges) {
			return vortex(player, Mth.lerp(acting / surges, Mth.positiveModulo(time - acting, VORTEX), VORTEX - 0.01f));
		}
		return acting < surges + SURGE ? new HeldWeapon.Attached(WeaponEffects.of(player, "king_aura"), "surge", acting - surges, 0.0f, 0.0f, 1.0f) : vortex(player, acting - surges - SURGE);
	}

	/** One of the two swings: the first comes down from the leading side, the second goes back almost level. */
	static void cleave(AbstractClientPlayer player, boolean back) {
		boolean right = right(player);
		float raised = back ? 3.0f : 20.0f;
		WeaponEffects.wide(WeaponEffects.of(player, "king_cleave"), "flash", WeaponMotions.spot(player, 1.0f, player.getYRot(), 0.0, 0.0, 15.0 / 16.0, Shift.of(Style.AXE)), player.getYRot(),
				WeaponMotions.tilt(player, 1.0f) + (back ? 5.0f : 10.0f), right ? raised : -raised, back == right ? -1.0f : 1.0f);
	}

	/** A ring that goes round with the body, and lies down with it in the water. {@code spun} is how far it is turned on. */
	record Ring(AbstractClientPlayer player, WeaponEffects.Place around, float spun) implements WeaponEffects.Place {
		/** So high up the body of somebody who stands, or who swims. */
		Ring(AbstractClientPlayer player, double standing, double swimming, float spun, BooleanSupplier shown) {
			this(player, new WeaponMotions.Around(player, standing, swimming, shown), spun);
		}

		@Override
		public Vec3 after(float time, float partialTick) {
			return around.after(time, partialTick);
		}

		@Override
		public Vec2 facing(float partialTick) {
			Vec2 lying = around.facing(partialTick);
			return lying != null ? lying : new Vec2(0.0f, WeaponMotions.ownView(player) ? player.getViewYRot(partialTick) : Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot));
		}
	}

	/** The axe begins to go round, and does so for as long as {@code on}. */
	static void spins(AbstractClientPlayer player, BooleanSupplier on) {
		Ring ring = new Ring(player, RING_UP, RING_UP_SWIMMING, 0.0f, on);
		float width = right(player) ? 1.0f : -1.0f;
		WeaponEffects.follow(WeaponEffects.of(player, "king_spin"), "start", ring, 0.0f, 1.0f, width, 1 + RING, KingAxe.SPIN_START - RING);
		WeaponEffects.follow(WeaponEffects.of(player, "king_spin"), "whirl", ring, 0.0f, 1.0f, width, 1 + KingAxe.SPIN_START, Techniques.LONGEST);
	}

	/** Its ring fades after so many ticks of its last turn, from where it is by then. */
	static void slows(AbstractClientPlayer player, float in) {
		float side = right(player) ? 1.0f : -1.0f;
		WeaponEffects.follow(WeaponEffects.of(player, "king_spin"), "fade", new Ring(player, RING_UP, RING_UP_SWIMMING, 90.0f * side, player::isAlive), 0.0f, 1.0f, side, 1 + Mth.ceil(in), 7.0f);
	}

	/** Where the blade bites. */
	static void shatter(AbstractClientPlayer player) {
		WeaponEffects.add(WeaponEffects.of(player, "guard_shatter"), "burst", WeaponMotions.spot(player, 1.0f, player.getYRot(), 37.0 / 16.0, 0.0, 17.0 / 16.0, Shift.AXE_HIGH), player.getYRot(),
				WeaponMotions.tilt(player, 1.0f), 0.0f, WeaponMotions.ownView(player) ? OWN_SHATTER : 1.0f, 1.0f);
	}

	static void root(Entity player, Vec3 from, Vec3 to, float yaw) {
		WeaponEffects.add(WeaponEffects.of(player, "root_run"), "run", from.add(0.0, 0.01, 0.0), yaw, 0.0f, 0.0f, 1.0f, Math.min(1.0f, (float) from.distanceTo(to) / ROOT));
	}

	/** Roots around somebody's feet; the big ones, whom they only slow, take them along. */
	static void roots(Entity player, Entity enemy, Vec3 at, float yaw, float size) {
		WeaponEffects.staged(WeaponEffects.of(player, "king_roots"), "grow", "hold", "crumble", (time, partialTick) -> enemy == null || !enemy.isAlive() ? at : enemy.getPosition(partialTick), yaw, size, 1.0f, 1.0f,
				0, KingAxe.ROOTS_HOLD + CRUMBLES);
	}
}
