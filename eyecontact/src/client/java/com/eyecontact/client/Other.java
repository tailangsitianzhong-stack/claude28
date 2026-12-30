package com.eyecontact.client;

import com.eyecontact.Mine;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Somebody who sees an enderman, and at once would rather look at anything else. */
abstract class Other extends Scene {
	/** How long each of them has: two beats. */
	static final float LASTS = 2 * Reel.BEAT;
	/** The second beat, from the beginning of theirs. */
	private static final double TWO = Reel.BEAT;
	private static final double END = LASTS;
	private final long day;
	protected Ender ender;
	protected Gamer gamer;
	/** Where the eyes are on their skin. */
	private final double up;
	private final double side;

	Other(int number, long day, double up, double side) {
		super(0, number * LASTS, (number + 1) * LASTS);
		this.day = day;
		this.up = up;
		this.side = side;
	}

	@Override
	long day(float t) {
		return day;
	}

	@Override
	void tick(float t) {
		super.tick(t);
		if (ender != null) {
			portal(ender.at);
		}
	}

	/** How far away the thing is that they look at, if it is in their own hands. */
	double reach(float t) {
		return 7;
	}

	/** Whether what is between does not matter. */
	boolean through() {
		return false;
	}

	@Override
	List<Gaze> gazes(float t) {
		Gaze his = Gaze.of(ender, t);
		Gaze gaze = Gaze.of(gamer.at(t), up, side);
		return List.of(meet(gaze, his, reach(t), !through()), his.to(gaze.middle(), false));
	}

	protected Ender ender(double x, double y, double z, double body, Gamer whom) {
		gamer = whom;
		ender = new Ender(v(x, y, z), body, t -> whom.at(t).eyes());
		return ender;
	}

	private static Function<Float, ItemStack> always(net.minecraft.world.item.Item what) {
		ItemStack stack = new ItemStack(what);
		return t -> stack;
	}

	/** In the village, at noon: past him, with the eyes on what is in the hand. The camera goes backwards before them, close to the ground. */
	static final class Phones extends Other {
		Phones(int number) {
			super(number, 4500, 3.5, 2);
			fly(new double[][] {at(0, -1303.6, 80.55, 2355.4, -1305.0, 81.45, 2352.7, -7, 64), at(TWO, -1301.0, 80.45, 2355.0, -1303.2, 81.5, 2352.7, 0, 70), at(END, -1298.9, 80.6, 2353.9, -1301.7, 81.75, 2352.5, 8, 66)},
					new double[][] {at(0, -1302.4, 80.6, 2356.0, -1304.4, 81.7, 2352.7, -5, 80), at(TWO, -1300.4, 80.5, 2355.2, -1302.6, 81.8, 2352.6, 0, 84), at(END, -1298.4, 80.7, 2353.5, -1301.6, 81.9, 2352.5, 6, 76)});
		}

		@Override
		void play(List<Role> cast) {
			Gamer phones = new Gamer(from - 1, to + 0.2, -1306.2, 80, 2353, -90, 4, 3).go(from - 0.2, to + 0.2, 1, 0);
			cast.add(ender(-1301.3, 80, 2352.1, 90, phones));
			phones.look(from + 0.05, 0.2, ender.at.add(0, 2.55, 0)).turn(from + TWO - 0.12, 0.12, -80, 66).fidget(from + TWO + 0.1, to);
			cast.add(new Friend(Friend.PHONES, phones, always(Items.COMPASS)));
			kick(from + TWO, 0.1);
		}

		@Override
		double reach(float t) {
			return t > from + TWO - 0.05 ? 0.95 : 7;
		}
	}

	/** Under the ground: what a ceiling. The camera goes round them. */
	static final class Frog extends Other {
		private static final Vec3 O = Vec3.atBottomCenterOf(Mine.END);

		private static double[] from(double when, double x, double y, double z, double ax, double ay, double az, double roll, double fov) {
			return at(when, O.x + x, O.y + y, O.z + z, O.x + ax, O.y + ay, O.z + az, roll, fov);
		}

		Frog(int number) {
			super(number, 18000, 6.3, 2.5);
			fly(new double[][] {from(0, 1.6, 0.5, 2.0, 0.7, 1.5, 0, 10, 72), from(TWO, 2.3, 0.45, 2.9, 2.2, 1.75, 0, 0, 72), from(END, 2.9, 0.5, 2.6, 1.9, 1.8, 0, -9, 74)},
					new double[][] {from(0, 1.6, 0.6, 2.4, 0.9, 1.6, 0, 8, 84), from(TWO, 3.0, 0.5, 3.9, 2.1, 1.8, 0, 0, 82), from(END, 5.0, 0.7, 2.8, 2.1, 1.8, 0, -7, 76)});
		}

		@Override
		void play(List<Role> cast) {
			Gamer frog = new Gamer(from - 1, to + 0.2, O.x + 0.9, O.y, O.z, 70, 20, 4).spam(from - 1, from + 0.1, 4.2);
			cast.add(ender(O.x + 3.4, O.y, O.z - 0.3, 90, frog));
			frog.look(from + 0.1, 0.2, ender.at.add(0, 2.55, 0)).turn(from + TWO - 0.1, 0.12, -64, -72).turn(from + 0.78, 0.14, -34, -62).turn(from + 0.96, 0.14, -70, -70);
			cast.add(new Friend(Friend.FROG, frog, always(Items.IRON_PICKAXE)));
			kick(from + TWO, 0.1);
			for (double t = from - 0.05; t < from + 0.12; t += 0.05) {
				cue(t, () -> burst(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState()), 5, O.add(0.1, 1.4, 0.1), 0.15, 0.1));
			}
		}
	}

	/** At sunset, in full armour: about turn, and home. The camera falls to the ground, and they come at it. */
	static final class Knight extends Other {
		Knight(int number) {
			super(number, 13150, 3.5, 2);
			fly(new double[][] {at(0, -1261.7, 78.3, 2521.3, -1266.5, 77.6, 2519.7, 6, 52), at(TWO, -1260.6, 76.7, 2520.6, -1265.6, 77.6, 2519.5, -3, 62), at(END, -1260.7, 76.35, 2520.0, -1263.8, 77.7, 2519.2, -9, 78)},
					new double[][] {at(0, -1261.2, 78.4, 2521.5, -1266.6, 77.8, 2519.8, 4, 68), at(TWO, -1260.2, 76.7, 2520.7, -1265.8, 77.9, 2519.6, -2, 76), at(END, -1259.9, 76.35, 2519.9, -1263.6, 77.75, 2519.3, -7, 92)});
		}

		@Override
		void play(List<Role> cast) {
			Gamer knight = new Gamer(from - 1, to + 0.4, -1263.9, 76, 2519.4, 90, 6, 5).go(from - 0.3, from + 0.28, 1, 0).go(from + TWO - 0.1, to + 0.4, 1, 0).sprint(from + TWO - 0.1, to + 0.4).jump(from + TWO + 0.22);
			cast.add(ender(-1268.6, 76, 2520.6, -80, knight));
			knight.look(from + 0.03, 0.18, ender.at.add(0, 2.55, 0)).turn(from + TWO - 0.18, 0.18, -96, 10).fidget(from + 0.75, to);
			cast.add(new Friend(Friend.KNIGHT, knight, always(Items.IRON_SWORD)));
			kick(from + TWO, 0.1);
		}
	}

	/** At home: a good book. The camera goes back and looks closer all the time, and what is outside grows. */
	static final class Suit extends Other {
		Suit(int number) {
			super(number, 11600, 3.5, 2);
			fly(new double[][] {at(0, -1275.7, 77.35, 2512.1, -1273.75, 77.65, 2509.8, -5, 86), at(TWO, -1276.4, 77.55, 2513.0, -1273.75, 77.8, 2509.8, 0, 62), at(END, -1277.1, 77.75, 2513.9, -1273.75, 77.85, 2509.9, 3, 44)},
					new double[][] {at(0, -1275.4, 77.3, 2512.4, -1273.6, 77.7, 2509.8, -4, 96), at(TWO, -1275.9, 77.5, 2513.4, -1273.6, 77.85, 2509.8, 0, 76), at(END, -1276.4, 77.7, 2514.5, -1273.65, 77.9, 2509.9, 3, 58)});
		}

		@Override
		void play(List<Role> cast) {
			Gamer suit = new Gamer(from - 1, to + 0.2, -1274.0, 76, 2510.9, 120, 34, 6);
			cast.add(ender(-1272.8, 76, 2507.35, 20, suit));
			suit.look(from + 0.05, 0.2, ender.at.add(0, 2.55, 0)).turn(from + TWO - 0.13, 0.14, 50, 24).fidget(from + 0.8, to);
			cast.add(new Friend(Friend.SUIT, suit, always(Items.BOOK)).pose(t -> t > from + TWO - 0.04 ? ArmPose.TOOT_HORN : ArmPose.ITEM));
			kick(from + TWO, 0.1);
		}

		@Override
		double reach(float t) {
			return t > from + TWO - 0.07 || t < from + 0.12 ? 0.5 : 7;
		}

		@Override
		boolean through() {
			return true;
		}
	}

	/** In the fields: with a pumpkin on the head one may look. */
	static final class Hen extends Other {
		Hen(int number) {
			super(number, 12200, 5, 2.6);
			fly(new double[][] {at(0, -1269.0, 77.15, 2505.7, -1269.25, 77.45, 2504, 6, 62), at(TWO - 0.1, -1268.7, 76.9, 2506.3, -1269.0, 77.5, 2504, 3, 62), at(TWO + 0.12, -1268.0, 76.5, 2507.2, -1268.15, 77.6, 2504, -3, 62), at(END, -1267.7, 76.45, 2507.0, -1268.2, 77.7, 2504, -6, 58)},
					new double[][] {at(0, -1268.9, 77.2, 2506.1, -1269.1, 77.5, 2504, 5, 70), at(TWO - 0.1, -1268.7, 76.9, 2506.6, -1269.0, 77.6, 2504, 3, 72), at(TWO + 0.12, -1267.9, 76.5, 2508.2, -1268.2, 77.8, 2504, -2, 74), at(END, -1267.6, 76.45, 2507.8, -1268.25, 77.9, 2504, -4, 70)});
		}

		@Override
		void play(List<Role> cast) {
			double on = from + TWO - 0.03;
			ItemStack pumpkin = new ItemStack(Items.CARVED_PUMPKIN);
			Gamer hen = new Gamer(from - 1, to + 0.2, -1269.4, 76, 2504, -20, 12, 7);
			cast.add(ender(-1267.1, 76, 2504, 90, hen));
			hen.look(from + 0.08, 0.16, ender.at.add(0, 1.9, 0)).turn(from + 0.3, 0.12, -24, 26).spam(on - 0.1, on - 0.06, 1).look(on + 0.12, 0.16, ender.eyes());
			cast.add(new Friend(Friend.HEN, hen, t -> t < on ? pumpkin : ItemStack.EMPTY).helmet(t -> t < on ? ItemStack.EMPTY : pumpkin));
			kick(from + TWO, 0.1);
		}
	}
}
