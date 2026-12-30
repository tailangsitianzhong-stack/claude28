package com.eyecontact.client;

import com.eyecontact.Mine;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Where the tunnels come together: he looks the enderman in the eye, and does not stop, whatever his friend does. */
final class Bro extends Scene {
	private static final Vec3 O = Vec3.atBottomCenterOf(Mine.HUB);
	private static final Vec3 STEVE = O.add(-1.25, 0, 0);
	private final Gamer steve;
	private final Gamer friend;
	private final Ender ender;

	Bro(float from) {
		super(0, from, from + 6.2f);
		steve = new Gamer(from - 1, to, STEVE.x, STEVE.y, STEVE.z, -90, 0, 1);
		ender = new Ender(O.add(1.25, 0, 0), 90, t -> STEVE.add(0, 1.62, 0), t -> t > from + 0.5);
		steve.look(from - 0.9, 0.3, ender.eyes());
		friend = new Gamer(from - 2, to + 1, STEVE.x - 1.1, STEVE.y, STEVE.z + 0.9, -140, 5, 8).round(from - 1.9, to + 1, STEVE.x, STEVE.y + 1.4, STEVE.z, 1.35)
				.jump(from + 1.3, from + 3.4, from + 3.95).spam(from + 1.9, from + 2.4, 5).spam(from + 4.4, from + 5.2, 5);
		cut(from, from(-0.3, 1.75, 5.4, -0.3, 1.75, 4.7, -0.25, 1.65, 0, -0.2, 1.7, 0, 45), from(-0.1, 1.75, 5.5, -0.1, 1.75, 5.1, -0.05, 1.75, 0, -0.05, 1.8, 0, 69));
		cut(from + 2.4, from(2.5, 2.75, 1.35, 2.35, 2.7, 1.25, -1.0, 1.65, -0.2, -1.05, 1.65, -0.2, 42), from(2.5, 2.75, 1.35, 2.35, 2.7, 1.25, -0.65, 1.75, 0, -0.7, 1.75, 0, 63));
		cut(from + 3.7, from(0.35, 1.8, 0.3, 0.42, 1.85, 0.26, 1.25, 2.5, 0, 1.25, 2.55, 0, 60), from(0.3, 1.75, 0.3, 0.38, 1.8, 0.26, 1.25, 2.4, 0, 1.25, 2.45, 0, 76));
		cut(from + 4.6, from(0, 2.05, 3.9, 0, 2.1, 2.9, 0, 2.02, 0, 0, 2.12, 0, 42), from(0, 2.05, 5.1, 0, 2.1, 4.5, 0, 1.9, 0, 0, 2, 0, 66));
	}

	private static double[] from(double... numbers) {
		double[] now = numbers.clone();
		for (int i = 0; i < 12; i++) {
			now[i] += i % 3 == 0 ? O.x : i % 3 == 1 ? O.y : O.z;
		}
		return now;
	}

	@Override
	void play(List<Role> cast) {
		ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
		ItemStack torch = new ItemStack(Items.TORCH);
		cast.add(ender);
		cast.add(new Friend(Friend.STEVE, steve, t -> pickaxe));
		cast.add(new Friend(Friend.MINER, friend, t -> torch));
	}

	@Override
	void tick(float t) {
		super.tick(t);
		portal(ender.at);
	}

	@Override
	long day(float t) {
		return 18000;
	}
}
