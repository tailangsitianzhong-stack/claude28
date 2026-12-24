package com.delversrealm.item;

import com.delversrealm.item.WeaponSwings.Style;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Where a weapon is on somebody who lies in the water: lower and a little further on than on somebody who stands, and turned up and down with the look. Known to both sides. */
public final class Swimming {
	/** How much lower and further on something is than it is made for somebody who stands, in blocks; measured from the motions. */
	public record Shift(double down, double on) {
		public static final Shift SLAM = new Shift(0.9, 0.0);
		public static final Shift CATCH = new Shift(1.1, 0.3);
		public static final Shift CATCH_TRIDENT = new Shift(1.2, 0.4);
		public static final Shift RUSH = new Shift(1.3, -0.2);
		/** The mist longbow in the middle of a leap back, and when it shoots its mist. */
		public static final Shift BACKSTEP = new Shift(1.6, 0.1);
		public static final Shift MIST_SHOT = new Shift(0.7, 0.1);
		/** The axe of the withered king where it bites and is thrown. */
		public static final Shift AXE_HIGH = new Shift(1.1, 0.2);
		/** The soulfire staff where its ring of fire bursts. */
		public static final Shift FLAME_RING = new Shift(0.9, 0.6);
		public static final Shift SURGE = new Shift(1.6, 0.8);

		public static Shift of(Style style) {
			return switch (style) {
				case THUNDER, TRIDENT -> new Shift(1.2, 0.1);
				case SUN, SCYTHE, HAMMER, TWIN, AXE -> new Shift(0.9, 0.2);
				case WHIP -> new Shift(1.2, 0.2);
				case BOW -> new Shift(1.1, 0.1);
				case STAFF -> new Shift(0.9, 0.3);
			};
		}
	}

	/** The middle of the body above the feet of somebody who stands and of somebody who swims. */
	private static final double STANDING = 1.0;
	private static final double LYING = 0.3;

	private Swimming() {}

	/** From 0, on their feet, to 1, lying in the water; 0 too for somebody who crawls through a gap on land. */
	public static float amount(Player player, float partialTick) {
		return player.isInWater() || !player.isVisuallySwimming() ? player.getSwimAmount(partialTick) : 0.0f;
	}

	/** So far ahead of, to the right of and above {@code feet}, which is where the player is, as things are for somebody who stands. */
	public static Vec3 spot(Vec3 feet, float yaw, float pitch, float amount, double ahead, double right, double up, Shift shift) {
		float tilt = amount * pitch;
		return feet.add(Vec3.directionFromRotation(tilt, yaw).scale(ahead + amount * shift.on))
				.add(Vec3.directionFromRotation(tilt - 90.0f, yaw).scale(up - amount * shift.down))
				.add(Vec3.directionFromRotation(0.0f, yaw + 90.0f).scale(right));
	}

	/** The middle of the body of somebody who is at {@code feet}. */
	public static Vec3 middle(Vec3 feet, float amount) {
		return feet.add(0.0, STANDING + amount * (LYING - STANDING), 0.0);
	}
}
