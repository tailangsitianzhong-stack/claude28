package com.eyecontact.client;

import com.eyecontact.Mine;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Somebody who sees an enderman, and at once would rather look at anything else. */
abstract class Other extends Scene {
	/** How long each of them has. */
	static final float LASTS = 1.25f;
	private final long day;
	protected Ender ender;

	Other(int number, long day) {
		this(number * LASTS, (number + 1) * LASTS, day);
	}

	private Other(float from, float to, long day) {
		super(0, from, to);
		this.day = day;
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

	protected Ender ender(double x, double y, double z, double body, Gamer whom) {
		ender = new Ender(v(x, y, z), body, t -> whom.at(t).eyes());
		return ender;
	}

	private static Function<Float, ItemStack> always(net.minecraft.world.item.Item what) {
		ItemStack stack = new ItemStack(what);
		return t -> stack;
	}

	/** In the village, at noon: past him, with the eyes on what is in the hand. */
	static final class Phones extends Other {
		Phones(int number) {
			super(number, 4500);
			cut(from, at(-1304.4, 81.6, 2358.4, -1304.2, 81.6, 2358.0, -1304.3, 81.35, 2353, -1304.1, 81.35, 2353, 50), at(-1299, 81.9, 2356.2, -1299.1, 81.9, 2356.1, -1303.5, 81.4, 2352.3, -1303.3, 81.4, 2352.3, 72));
		}

		@Override
		void play(List<Role> cast) {
			Gamer phones = new Gamer(from - 1, to, -1306.6, 80, 2353, -90, 4, 3).go(from - 0.1, to, 1, 0);
			cast.add(ender(-1301.3, 80, 2352.2, 90, phones));
			phones.look(from + 0.08, 0.24, ender.at.add(0, 2.2, 0)).turn(from + 0.42, 0.13, -84, 74).turn(from + 0.75, 0.2, -97, 70).fidget(from + 0.95, to);
			cast.add(new Friend(Friend.PHONES, phones, always(Items.COMPASS)));
		}
	}

	/** Under the ground: what a ceiling. */
	static final class Frog extends Other {
		Frog(int number) {
			super(number, 18000);
			Vec3 o = Vec3.atBottomCenterOf(Mine.END);
			cut(from, at(o.x + 2.3, o.y + 1.5, o.z + 3.3, o.x + 2.3, o.y + 1.45, o.z + 3.1, o.x + 2.3, o.y + 1.5, o.z, o.x + 2.3, o.y + 1.55, o.z, 62), at(o.x + 2.1, o.y + 1.5, o.z + 4.6, o.x + 2.1, o.y + 1.5, o.z + 4.4, o.x + 2.1, o.y + 1.5, o.z, o.x + 2.1, o.y + 1.55, o.z, 72));
		}

		@Override
		void play(List<Role> cast) {
			Vec3 o = Vec3.atBottomCenterOf(Mine.END);
			Gamer frog = new Gamer(from - 1, to, o.x + 0.9, o.y, o.z, 70, 20, 4).spam(from - 1, from + 0.1, 4.2);
			cast.add(ender(o.x + 3.5, o.y, o.z - 0.2, 90, frog));
			frog.look(from + 0.12, 0.25, ender.at.add(0, 2.1, 0)).turn(from + 0.47, 0.14, -88, -82).turn(from + 0.78, 0.16, -38, -66).turn(from + 1.0, 0.16, -112, -74);
			cast.add(new Friend(Friend.FROG, frog, always(Items.IRON_PICKAXE)));
		}
	}

	/** At sunset, in full armour: about turn, and home. */
	static final class Knight extends Other {
		Knight(int number) {
			super(number, 13150);
			cut(from, at(-1259.2, 77.7, 2521.6, -1259, 77.7, 2521.7, -1267, 77.6, 2519.3, -1266.8, 77.6, 2519.3, 50), at(-1259.2, 77.7, 2521.6, -1259, 77.7, 2521.7, -1267, 77.9, 2519.2, -1266.8, 77.9, 2519.2, 68));
		}

		@Override
		void play(List<Role> cast) {
			Gamer knight = new Gamer(from - 1, to + 0.4, -1262.6, 76, 2519.3, 90, 6, 5).go(from - 0.3, from + 0.38, 1, 0).go(from + 0.5, to + 0.4, 1, 0).sprint(from + 0.5, to + 0.4);
			cast.add(ender(-1268.6, 76, 2520.6, -80, knight));
			knight.look(from + 0.05, 0.2, ender.at.add(0, 2.2, 0)).turn(from + 0.4, 0.2, -99, 12).fidget(from + 0.7, to);
			cast.add(new Friend(Friend.KNIGHT, knight, always(Items.IRON_SWORD)));
		}
	}

	/** At home: a good book. */
	static final class Suit extends Other {
		Suit(int number) {
			super(number, 11600);
			cut(from, at(-1277.7, 77.7, 2511.9, -1277.6, 77.7, 2511.7, -1274.4, 77.75, 2509.2, -1274.4, 77.75, 2509.2, 56), at(-1277, 77.8, 2514.2, -1276.9, 77.8, 2514, -1273.6, 77.7, 2509.3, -1273.6, 77.7, 2509.3, 64));
		}

		@Override
		void play(List<Role> cast) {
			Gamer suit = new Gamer(from - 1, to, -1274.0, 76, 2510.9, 150, 30, 6);
			cast.add(ender(-1272.8, 76, 2507.35, 20, suit));
			suit.look(from + 0.1, 0.24, ender.at.add(0, 2.35, 0)).turn(from + 0.45, 0.16, 62, 26).fidget(from + 0.8, to);
			cast.add(new Friend(Friend.SUIT, suit, always(Items.BOOK)).pose(t -> t > from + 0.55 ? ArmPose.TOOT_HORN : ArmPose.ITEM));
		}
	}

	/** In the fields: with a pumpkin on the head one may look. */
	static final class Hen extends Other {
		Hen(int number) {
			super(number, 12200);
			cut(from, at(-1268.2, 77.7, 2509.0, -1268.2, 77.65, 2508.6, -1268.2, 77.5, 2504, -1268.2, 77.6, 2504, 46), at(-1268.2, 77.7, 2509.4, -1268.2, 77.65, 2509.1, -1268.2, 77.7, 2504, -1268.2, 77.75, 2504, 68));
		}

		@Override
		void play(List<Role> cast) {
			float on = from + 0.42f;
			ItemStack pumpkin = new ItemStack(Items.CARVED_PUMPKIN);
			Gamer hen = new Gamer(from - 1, to, -1269.4, 76, 2504, -28, 14, 7);
			cast.add(ender(-1267.1, 76, 2504, 90, hen));
			hen.look(from + 0.1, 0.16, ender.at.add(0, 1.5, 0)).turn(from + 0.27, 0.12, -40, 30).spam(on - 0.12, on - 0.08, 1).look(on + 0.15, 0.3, ender.eyes());
			cast.add(new Friend(Friend.HEN, hen, t -> t < on ? pumpkin : ItemStack.EMPTY).helmet(t -> t < on ? ItemStack.EMPTY : pumpkin));
		}
	}
}
