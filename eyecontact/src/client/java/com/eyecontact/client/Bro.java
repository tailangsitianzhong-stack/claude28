package com.eyecontact.client;

import com.eyecontact.Mine;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Where the tunnels come together, through the eyes of his friend: he looks the enderman in the eye, and does not stop, however often one goes round him. */
final class Bro extends Scene {
	/** As long as the song is. */
	private static final float LASTS = 4.41f;
	private static final double B = Reel.BEAT;
	private static final Vec3 O = Vec3.atBottomCenterOf(Mine.HUB);
	private static final Vec3 STEVE = O.add(-1.5, 0, 0);
	private final Gamer steve;
	private final Gamer me;
	private final Ender ender;

	Bro(float from) {
		super(0, from, from + LASTS);
		steve = new Gamer(from - 1, to, STEVE.x, STEVE.y, STEVE.z, -90, 0, 1);
		ender = new Ender(O.add(1.75, 0, 0), 90, t -> STEVE.add(0, 1.62, 0));
		steve.look(from - 0.9, 0.3, ender.eyes());
		// where one looks: at both; at him; on the fifth beat into his face; on the sixth behind oneself; at him again; and over his shoulder
		Keys looks = new Keys(at(0, 0.05, 1.9, 0), at(0.2, -0.2, 1.85, 0), at(0.55, -1.3, 1.65, 0), at(4 * B, -1.5, 1.55, 0), at(5 * B - 0.2, -1.5, 1.55, 0), at(5 * B - 0.12, 0.2, 1.7, -1.6), at(5 * B - 0.02, 1.75, 2.1, 0), at(5 * B + 0.2, 1.75, 2.4, 0),
				at(6 * B - 0.18, 1.75, 2.4, 0), at(6 * B - 0.1, 0.2, 1.7, 1.6), at(6 * B, -1.5, 1.6, 0), at(7 * B, -1.3, 1.7, 0), at(7 * B + 0.3, -0.2, 1.95, 0), at(LASTS, -0.1, 2.0, 0));
		me = new Gamer(from - 0.5, to, O.x - 0.6, STEVE.y, O.z + 5.6, 180, 4, 8).follow(t -> O.add(looks.get(t - from, 1), looks.get(t - from, 2), looks.get(t - from, 3)))
				.go(from - 0.35, from + 0.48, 1, 0).sprint(from - 0.35, from + 0.48).round(from + 0.42, from + 4 * B - 0.05, STEVE.x, STEVE.z, 1.5)
				.spam(from + 4 * B - 0.02, from + 5 * B - 0.12, 6.5).round(from + 6 * B - 0.05, from + 7 * B + 0.02, STEVE.x, STEVE.z, 1.6);
	}

	@Override
	Gamer.Now eyes(float t) {
		return me.at(t);
	}

	@Override
	List<Gaze> gazes(float t) {
		Gaze his = Gaze.of(ender, t);
		Gaze steves = Gaze.of(steve.at(t), 3.5, 2);
		return List.of(steves.to(his.middle(), true), his.to(steves.middle(), true));
	}

	@Override
	Shot shot(float t, boolean upright) {
		Gamer.Now now = me.at(t);
		double u = t - from;
		// one leans into the bend
		double lean = 4.5 * (Shot.smooth(0.4f, 0.8f, (float) u) - Shot.smooth((float) (4 * B - 0.3), (float) (4 * B), (float) u)) + 4 * (Shot.smooth((float) (6 * B), (float) (6 * B + 0.3), (float) u) - Shot.smooth((float) (7 * B), (float) (7 * B + 0.4), (float) u));
		double rush = 26 * Math.exp(-u * 5);
		double close = 9 * Shot.smooth((float) (7 * B), LASTS, (float) u);
		return new Shot(now.eyes(), now.yaw(), now.pitch(), (float) lean, (float) ((upright ? 88 : 74) + rush - close) * kicked(t));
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
		for (int i = 1; i <= 8; i++) {
			kick(from + i * B, i == 4 || i == 5 ? 0.13 : 0.06);
		}
		for (int i : new int[] {0, 4, 5}) {
			cue(from + i * B, () -> burst(ParticleTypes.PORTAL, 60, ender.at.add(0, 1.6, 0), 0.5, 0.9));
		}
	}

	@Override
	void tick(float t) {
		super.tick(t);
		portal(ender.at);
		portal(ender.at);
	}

	@Override
	long day(float t) {
		return 18000;
	}
}
