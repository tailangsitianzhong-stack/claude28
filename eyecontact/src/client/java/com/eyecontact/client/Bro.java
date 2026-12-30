package com.eyecontact.client;

import com.eyecontact.Mine;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Where the tunnels come together, through the eyes of his friend: he looks the enderman in the eye, and does not stop, however often one goes round him. */
final class Bro extends Scene {
	private static final Vec3 O = Vec3.atBottomCenterOf(Mine.HUB);
	private static final Vec3 STEVE = O.add(-1.5, 0, 0);
	private final Gamer steve;
	private final Gamer me;
	private final Ender ender;

	Bro(float from) {
		super(0, from, from + 7.1f);
		steve = new Gamer(from - 1, to, STEVE.x, STEVE.y, STEVE.z, -90, 0, 1);
		ender = new Ender(O.add(1.75, 0, 0), 90, t -> STEVE.add(0, 1.62, 0));
		steve.look(from - 0.9, 0.3, ender.eyes());
		// where one looks: at both; at him; behind oneself, who is that; at him again; and over his head
		Keys looks = new Keys(at(0, 0.1, 1.8, 0), at(0.4, 0.05, 1.75, 0), at(1.25, -1.4, 1.55, 0), at(4.1, -1.5, 1.5, 0), at(4.22, 0.2, 1.6, -1.6), at(4.36, 1.75, 1.9, 0), at(4.56, 1.75, 2.35, 0), at(4.68, 0.2, 1.7, -1.6),
				at(4.82, -1.5, 1.45, 0), at(6.0, -1.4, 1.6, 0), at(6.5, -0.4, 2.0, 0), at(7.2, -0.2, 2.05, 0));
		me = new Gamer(from - 0.3, to, O.x + 0.1, STEVE.y, O.z + 5.2, 180, 4, 8).follow(t -> O.add(looks.get(t - from, 1), looks.get(t - from, 2), looks.get(t - from, 3)))
				.go(from + 0.3, from + 0.95, 1, 0).round(from + 0.95, from + 3.4, STEVE.x, STEVE.z, 1.75)
				.spam(from + 3.45, from + 4.05, 5.5).sneak(from + 3.6, from + 3.75, from + 3.88, from + 4.03)
				.round(from + 4.8, from + 6.36, STEVE.x, STEVE.z, 1.75);
	}

	@Override
	Gamer.Now eyes(float t) {
		return me.at(t);
	}

	@Override
	Shot shot(float t, boolean upright) {
		Gamer.Now now = me.at(t);
		return new Shot(now.eyes(), now.yaw(), now.pitch(), 0, upright ? 88 : 70);
	}

	@Override
	void screen(float t, GuiGraphicsExtractor graphics) {
		List<ItemStack> hotbar = new ArrayList<>(List.of(ItemStack.EMPTY, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.TORCH, 37), new ItemStack(Items.BREAD, 6), new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.RAW_IRON, 11)));
		while (hotbar.size() < 9) {
			hotbar.add(ItemStack.EMPTY);
		}
		Hud.draw(graphics, hotbar, 0, 0, 20, 18, 0.36, true);
	}

	@Override
	void play(List<Role> cast) {
		ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
		cast.add(ender);
		cast.add(new Friend(Friend.STEVE, steve, t -> pickaxe));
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
