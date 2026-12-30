package com.overbuilt.client;

import com.overbuilt.Terrain;
import com.overbuilt.client.Robot.Now;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** All of it, through the eyes of the one who does not say a word, but builds a bigger one. */
final class Play extends Scene {
	static final float END = 24.4f;
	private static final double Y = Terrain.GROUND;
	private static final float TALL = 86;

	// ---- the first round
	private static final Vec3 FIRST = new Vec3(11.8, Y, -5.2);
	private static final double[] HOPS = {0.27, 0.82};
	// ---- the second
	private static final Vec3 SECOND = new Vec3(11.5, Y, 5.5);
	private static final double[] CLICKS = {3.1, 3.36, 3.58, 3.76, 3.9, 4.02};
	private static final float STANDS = 5.9f;
	// ---- the third comes from there to there
	private static final Keys COMES = Keys.line(9.0, -42, 9.35, -38, 10.9, -12.5, 11.05, -12);
	private static final float THIRD = 9;
	// ---- the fourth, and the lift beside it
	private static final Vec3 FOURTH = new Vec3(27, Y, 12.5);
	private static final Vec3 LIFT = new Vec3(19.5, Y, -1.5);
	private static final Keys UP = Keys.line(13.25, 0, 13.7, 2.2, 15.35, 33.5, 15.7, 35, 16.7, 35, 18.4, 0);
	private static final Keys GROWS = Keys.line(12.95, 0, 13.3, 0.01, 13.8, 0.12, 15.3, 0.93, 15.55, 1);
	private static final float PEARL = 16;
	private static final float SHOULDER = 16.32f;
	// ---- the fifth
	private static final Vec3 FIFTH = new Vec3(-68, Y - 15, -4);
	private static final float RISES = 18.75f;
	private static final Keys RISE = Keys.line(RISES, 0, 19.3, 0.16, 20.9, 0.97, 21.2, 1);
	private static final float STAMPS = 21.75f;
	private static final float LOOKS = 22.2f;
	private static final float LOOKED = 23.45f;

	/** When they go down and up again, how often, and how long one takes. */
	private static final double[] DOWN1 = {0.98, 7, 0.27};
	private static final double[] DOWN2 = {6.3, 3, 0.52};
	private static final double[] DOWN2B = {8.2, 2, 0.45};
	private static final double[] DOWN3 = {11.15, 3, 0.5};
	private static final double[] DOWN4 = {16.8, 3, 0.55};
	private static final double[] DOWN5 = {23.6, 9, 0.75};

	private static final Keys DAY = Keys.line(0, 2200, 4, 2400, 5.9, 4700, 9, 5000, 13, 5400, 15.5, 11350, 18.5, 11900, 24.4, 12500);

	private final Gamer me;
	private final Gamer steve;
	private final Gamer rider;
	private final Gamer little;
	private final List<double[]> jolts = new ArrayList<>();
	private Robot first;
	private Robot second;
	private Robot third;
	private Robot fourth;
	private Robot fifth;
	private Robot lift;
	private Rig huge;
	private double[] ground;

	Play() {
		super(0, 0, END);
		me = new Gamer(-0.5, END, 20.5, Y, 1.2, 150, 14, 4)
				.look(0.3, 0.3, 11.8, Y + 3, -4.8).look(1.15, 0.3, 13, Y + 1.6, -2).look(1.95, 0.3, 12.3, Y + 2, -3.8)
				// so that is how it is
				.slot(2.45, 1).run(2.45, 15.7, 1, false).look(2.5, 0.35, 12.4, Y + 0.2, 4)
				.look(3.3, 0.14, 11.3, Y + 0.3, 5).look(3.52, 0.13, 12.6, Y + 0.3, 3.6).look(3.72, 0.13, 11.6, Y + 0.4, 6).look(4, 0.25, 11.6, Y + 1.5, 5.2)
				.look(4.45, 0.45, 11.6, Y + 5, 5.2).look(5, 0.5, 11.5, Y + 9.5, 5.5).run(4.2, 21.6, -1.6, false).spam(4.12, 5.8, 9)
				.look(5.95, 0.3, 11.5, Y + 8, 5).look(7, 0.32, 13, Y + 1.4, -1.6).look(8, 0.4, 11.5, Y + 9, 4)
				// what was that
				.look(9.12, 0.32, -10, Y + 6, 0).look(9.6, 0.4, -14, Y + 13, 2).look(10.3, 0.5, 0, Y + 15, 2).look(10.95, 0.35, 4, Y + 16.5, 2)
				// and again
				.slot(12.5, 2).run(12.45, LIFT.x, LIFT.z, false).look(12.5, 0.35, 21, Y + 0.6, 7).look(12.95, 0.2, 21.5, Y + 0.5, 11).spam(12.9, 15.5, 8)
				.fidget(0, 3).fidget(6, 9).fidget(10.8, 12.5).fidget(16.6, 18.6).fidget(21.2, END);
		for (double t = 13.2; t < 15.4; t += 0.14) {
			if (t < 14.15 || t > 14.75) {
				Vec3 at = v(23, Y + Math.min(38, 1 + GROWS.get(t + 0.1) * 40 - UP.get(t + 0.15)), 10.5);
				me.look(t, 0.22, at);
			}
		}
		me.look(14.2, 0.24, 2.5, Y + 16.5 - UP.get(14.45), 2) // passing by
				.look(15.42, 0.28, 24.5, Y + 37 - UP.get(15.7), 11.5).slot(15.62, 3).look(15.76, 0.2, 26, Y + 40.5 - UP.get(16), 3).spam(PEARL, PEARL + 0.02, 1)
				.slot(16.5, 0).turn(16.36, 0.42, 88, 41).turn(18.32, 0.34, 28, -6).turn(18.86, 0.3, 92, 12);
		for (double t = 19.2; t < 21.2; t += 0.2) {
			me.turn(t, 0.32, 92 + 2 * Math.sin(t * 3), 10 - 38 * RISE.get(t + 0.25));
		}
		me.turn(21.8, 0.2, 90, -22).slot(21.9, 4);
		for (double[] down : new double[][] {DOWN2, DOWN2B, DOWN4}) {
			dips(me, down);
		}
		steve = new Gamer(-0.5, 9.3, 13.2, Y, -1.8, -70, 0, 5)
				.look(2, 0.25, 11.8, Y + 3, -5).spam(2.2, 2.7, 5).look(2.75, 0.3, 20, Y + 1.6, 1).look(3.6, 0.35, 12, Y + 1, 5).look(4.6, 0.4, 11.6, Y + 5, 5.4).look(5.3, 0.5, 11.6, Y + 9.5, 5.4)
				// he has seen enough
				.look(7.65, 0.25, 11.5, Y + 2.5, -5).run(7.85, -20, -4, true).look(7.95, 0.3, -20, Y + 1.5, -4);
		dips(steve, DOWN1);
		rider = new Gamer(8.9, 18.8, 0, Y, 0, -90, 18, 6).turn(13.3, 0.4, -60, 8);
		dips(rider, DOWN3);
		for (double t = 13.8; t < 15.9; t += 0.25) {
			rider.turn(t, 0.25, -92, 20 - 2.4 * (UP.get(t + 0.2) - 6));
		}
		rider.turn(16.3, 0.35, -90, -42);
		little = new Gamer(18.6, END, 0, Y, 0, -90, 28, 7).fidget(19, END);
		for (double t = 21.9; t < 23.5; t += 0.27) {
			little.sneak(t, t + 0.14);
		}
		dips(little, DOWN5);
	}

	private static void dips(Gamer who, double[] down) {
		for (int i = 0; i < down[1]; i++) {
			who.sneak(down[0] + i * down[2] + 0.02, down[0] + (i + 0.55) * down[2]);
		}
	}

	/** How far down they are by then. */
	private static double low(float t, double[] down) {
		double u = (t - down[0]) / down[2];
		if (u < 0 || u >= down[1]) {
			return 0;
		}
		u -= Math.floor(u);
		// down at once, up a little slower
		return u < 0.38 ? 0.5 - 0.5 * Math.cos(u / 0.38 * Math.PI) : 0.5 + 0.5 * Math.cos((u - 0.38) / 0.62 * Math.PI);
	}

	private void jolt(double when, double much) {
		jolts.add(new double[] {when, much});
	}

	private static ItemStack item(String what, int many) {
		return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(what)), many);
	}

	private List<ItemStack> hotbar;

	private List<ItemStack> hotbar() {
		if (hotbar == null) {
			hotbar = List.of(ItemStack.EMPTY, item("create:cogwheel", 64), item("create:brass_casing", 64), new ItemStack(Items.ENDER_PEARL, 3), new ItemStack(Items.SPYGLASS), item("create:wrench", 1),
					item("create:shaft", 64), item("create:andesite_casing", 31), new ItemStack(Items.BREAD, 9));
		}
		return hotbar;
	}

	private static boolean zoomed(float t) {
		return t >= LOOKS && t < LOOKED;
	}

	/** Where they really stand: on the ground, on the lift, or on a shoulder. */
	private Vec3 feet(float t) {
		if (t >= SHOULDER) {
			return fourth.point(t, "armr", -10.6, 35, 0.4);
		}
		Vec3 at = me.at(t).at();
		return t < 13.25 ? at : at.add(0, UP.get(t) + Math.min(1, (t - 13.25) * 4), 0);
	}

	@Override
	Gamer.Now eyes(float t) {
		return zoomed(t) ? null : me.at(t);
	}

	@Override
	ItemStack holds(float t) {
		return hotbar().get(me.at(t).shown());
	}

	@Override
	void screen(float t, GuiGraphicsExtractor graphics) {
		if (zoomed(t)) {
			int wide = graphics.guiWidth();
			int high = graphics.guiHeight();
			int size = (int) (Math.min(wide, high) * 1.125f * Shot.smooth(LOOKS - 0.12f, LOOKS + 0.1f, t));
			int left = (wide - size) / 2;
			int top = (high - size) / 2;
			graphics.blit(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("textures/misc/spyglass_scope.png"), left, top, 0, 0, size, size, size, size);
			graphics.fill(0, 0, wide, top, 0xff000000);
			graphics.fill(0, top + size, wide, high, 0xff000000);
			graphics.fill(0, top, left, top + size, 0xff000000);
			graphics.fill(left + size, top, wide, top + size, 0xff000000);
		}
		Hud.draw(graphics, hotbar(), me.at(t).slot(), 0, 20, 18, 0.4, !zoomed(t));
	}

	@Override
	Shot shot(float t, boolean upright) {
		Gamer.Now now = me.at(t);
		double jolt = 0;
		for (double[] one : jolts) {
			double ago = t - one[0];
			jolt += ago < 0 || ago > 1.4 ? 0 : one[1] * Math.exp(-ago * 5);
		}
		Vec3 eye = feet(t).add(0, now.eye(), 0);
		float yaw = now.yaw();
		float pitch = now.pitch();
		float fov = (upright ? TALL : 70) * now.lens();
		if (zoomed(t)) {
			Vec3 at = little(t).add(0, 1.15, 0);
			yaw = Shot.yaw(eye, at) + (float) (Math.sin(t * 2.6) * 0.35 + Math.sin(t * 6.3) * 0.12);
			pitch = Shot.pitch(eye, at) + (float) (Math.sin(t * 3.1 + 1) * 0.3);
			fov = 9;
			jolt *= 0.15;
		}
		return new Shot(eye, yaw + (float) (Math.sin(t * 71) * jolt), pitch + (float) (Math.sin(t * 83 + 1) * jolt), (float) (Math.sin(t * 65) * jolt * 0.6), fov);
	}

	/** Where he is on the biggest one. */
	private Vec3 little(float t) {
		return fifth.point(t, "head", 0.5, 100, 63.6);
	}

	private void dust(BlockState what, Vec3 at, int many, double wide, double up) {
		for (int i = 0; i < many; i++) {
			double turn = random.nextDouble() * Math.PI * 2;
			Vec3 out = new Vec3(Math.cos(turn), 0, Math.sin(turn));
			add(i % 3 == 0 ? ParticleTypes.CAMPFIRE_COSY_SMOKE : i % 3 == 1 ? ParticleTypes.CLOUD : new BlockParticleOption(ParticleTypes.BLOCK, what), at.add(out.scale(wide * (0.6 + 0.4 * random.nextDouble()))).add(0, 0.2 + random.nextDouble() * 0.6, 0),
					out.x * wide * 0.05, up * random.nextDouble(), out.z * wide * 0.05);
		}
	}

	private void smoke(Vec3 at, double wide, int many) {
		for (int i = 0; i < many; i++) {
			add(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.add(random.nextGaussian() * wide, 0, random.nextGaussian() * wide), random.nextGaussian() * 0.01, 0.07 + random.nextDouble() * 0.05, random.nextGaussian() * 0.01);
		}
	}

	@Override
	void tick(float t) {
		super.tick(t);
		if (t > THIRD && Math.round(t * 20) % 2 == 0) {
			smoke(third.point(t, "body", 0.5, 27, -5.5), 0.5, 1);
		}
		if (t > RISES + 0.5) {
			for (int side = -1; side <= 1; side += 2) {
				smoke(fifth.point(t, "body", 0.5 + side * 8, 123, -7.5), 2, 2);
			}
			smoke(fifth.point(t, "body", 0.5, 127, -24.5), 2, 1);
		}
		if (t > RISES && t < 21.2) { // water and leaves run off it
			for (int i = 0; i < 16; i++) {
				Vec3 at = fifth.point(t, "body", random.nextDouble() * 36 - 18, 74, random.nextDouble() * 64 - 32);
				add(i % 2 == 0 ? ParticleTypes.FALLING_WATER : new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BIRCH_LEAVES.defaultBlockState()), at, 0, -0.1, 0);
			}
		}
	}

	/** Its feet are on the ground, and that is not level. */
	private Rig.Stance fifth(float t) {
		double up = RISE.get(t);
		double low = low(t, DOWN5);
		Rig.Stance now = Moves.four(t, low, 100, 16, 0, 0);
		now.y -= 66 * (1 - up);
		now.nods += 7 * Math.sin(up * Math.PI);
		for (int i = 0; i < 4; i++) {
			now.feet[i][1] += ground[i];
		}
		// one foot comes nearer
		double u = Math.clamp((t - STAMPS + 0.75) / 0.75, 0, 1);
		now.feet[1][2] += 17 * u * u * (3 - 2 * u);
		now.feet[1][1] += 24 * Math.sin(Math.PI * Math.sqrt(u)) + 6 * u;
		now.toes[1] = -20 * Math.sin(Math.PI * u);
		if (t > RISES + 1.6) {
			now.part("head", 14 * Shot.smooth(RISES + 1.8f, RISES + 2.7f, t) - 4 * low, Math.sin(t * 1.1) * 3, 0); // it looks down on them
		}
		return now;
	}

	@Override
	void play(List<Role> cast) {
		jolts.clear();
		Function<Float, Vec3> eye = t -> shot(t, false).eye();

		// four blocks: it hops up to us
		first = new Robot(Robots.first(), eye, t -> {
			double y = 0;
			double back = 0;
			if (t < HOPS[1]) {
				double from = t < HOPS[0] ? HOPS[0] - 0.5 : HOPS[0] + 0.1;
				double to = t < HOPS[0] ? HOPS[0] : HOPS[1];
				double u = Math.clamp((t - from) / (to - from), 0, 1);
				y = 5.2 * u * (1 - u);
				back = t < HOPS[0] ? 1 : 1 - u;
			}
			double low = Math.max(low(t, DOWN1), Math.max(0, 1 - Math.abs(t - HOPS[1] - 0.06) * 9));
			return new Now(FIRST.add(-2.6 * back, y, -1.6 * back), -55, Moves.first(t, low), t * 2.6f, 1, 0);
		});
		for (double hop : HOPS) {
			jolt(hop, 0.7);
			cue(hop, () -> dust(Blocks.GRASS_BLOCK.defaultBlockState(), FIRST, 24, 1.6, 0.06));
		}

		// ten blocks: by hand, and then faster and faster
		Rig two = Robots.second();
		second = new Robot(two, eye, t -> {
			if (t < CLICKS[0]) {
				return null;
			}
			int clicked = 0;
			while (clicked < CLICKS.length && t >= CLICKS[clicked]) {
				clicked++;
			}
			double built = clicked < CLICKS.length ? (clicked + 0.01) / 215.0 : 0.03 + 0.97 * Math.pow(Math.clamp((t - CLICKS[5]) / (STANDS - 0.15 - CLICKS[5]), 0, 1), 1.35);
			double wakes = Shot.smooth(STANDS - 0.1f, STANDS + 0.25f, t);
			double low = Math.max(low(t, DOWN2), low(t, DOWN2B));
			Rig.Stance now = Moves.two(t, low, 11, 0.6);
			now.y -= 0.8 * (1 - wakes);
			double looks = Shot.smooth(9.2f, 9.6f, t);
			now.part("head", 22 * (1 - wakes) - 10 * low - 34 * looks, (t > STANDS ? 14 * Math.sin((t - STANDS) * 2.2) : 0) * (1 - looks) + 60 * looks, 0);
			return new Now(SECOND, -100, now, (float) (Math.max(0, t - STANDS) * 3), (float) built, 0);
		});
		me.spam(CLICKS[0], CLICKS[0] + 0.01, 1);
		for (int i = 1; i < CLICKS.length; i++) {
			me.spam(CLICKS[i], CLICKS[i] + 0.01, 1);
		}
		stamps(DOWN2, 0.75, SECOND, 3.5);
		stamps(DOWN2B, 0.6, SECOND, 3.5);

		// twenty: with him on its head
		third = new Robot(Robots.third(), eye, t -> {
			if (t < THIRD) {
				return null;
			}
			double x = COMES.get(t);
			double goes = (x + 42) * 0.55 / 8.25; // ends with all feet down
			double low = low(t, DOWN3);
			Rig.Stance now = Moves.four(t, low, 18, 4.5, goes, 8.25);
			now.y -= 7 * (1 - Shot.smooth(9.1f, 10.2f, t));
			if (t > 13.4) {
				now.part("head", -2 - 20 * Shot.smooth(13.6f, 15.6f, t), 0, 0); // up, up it looks
			}
			return new Now(v(x, Y, 2), -90, now, t * 2.4f, 1, 0);
		});
		for (int i = 1; i <= 4; i++) {
			double goes = i / 2.0;
			double when = 9;
			while (when < 11.05 && (COMES.get(when) + 42) * 0.55 / 8.25 < goes) {
				when += 0.01;
			}
			double lands = when;
			jolt(lands, 0.5 + 0.35 * i);
			cue(lands, () -> dust(Blocks.GRASS_BLOCK.defaultBlockState(), v(COMES.get(lands) + 10, Y, 2 + (random.nextBoolean() ? 9 : -9)), 40, 4, 0.12));
		}
		jolt(8.98, 0.6);
		stamps(DOWN3, 1.3, v(-3, Y, 2), 8);

		// forty
		fourth = new Robot(Robots.fourth(), eye, t -> {
			if (t < 12.95) {
				return null;
			}
			double wakes = Shot.smooth(15.45f, 15.8f, t);
			double low = low(t, DOWN4);
			Rig.Stance now = Moves.two(t, low, 40, 2);
			now.y -= 1.5 * (1 - wakes);
			double looks = Shot.smooth(18.9f, 20.6f, t);
			now.part("head", 18 * (1 - wakes) - 8 * low - 14 * looks, -wakes * (t < 16.3 ? 48 : 48 * (1 - Shot.smooth(16.3f, 16.7f, t))), 0);
			return new Now(FOURTH, 90, now, (float) (Math.max(0, t - 15.5) * 2.4), (float) GROWS.get(t), 0);
		});
		stamps(DOWN4, 1.7, FOURTH, 9);
		Rig plate = new Rig();
		plate.part("body", null, 0.5, 0, 0.5).box(-1, 0, -1, 1, 0, 1, "create:brass_casing");
		lift = new Robot(plate, eye, t -> t < 13.2 ? null : new Now(LIFT.add(0, UP.get(t) + Math.min(1, Math.max(0, t - 13.25) * 4) - 1, 0), 0, new Rig.Stance(), 0, 1, 0));
		for (int i = 0; i < 35; i++) {
			int up = i;
			double when = 13.25;
			while (when < 15.7 && UP.get(when) < up + 1) {
				when += 0.01;
			}
			cue(when, () -> Changes.set(BlockPos.containing(LIFT.add(0, up, 0)), Rig.state("create:metal_girder[x=false,z=false]"), false));
			double gone = 16.7;
			while (gone < 18.4 && UP.get(gone) > up + 1) {
				gone += 0.01;
			}
			cue(gone, () -> Changes.set(BlockPos.containing(LIFT.add(0, up, 0)), Blocks.AIR.defaultBlockState(), false));
		}
		Vec3 shoulder = fourth.point(SHOULDER, "armr", -10.6, 35, 0.4);
		Vec3 hand = LIFT.add(0, UP.get(PEARL) + 2.4, 0);
		cast.add(new Pearl(PEARL, SHOULDER, hand, shoulder));
		cue(SHOULDER, () -> {
			for (int i = 0; i < 32; i++) {
				add(ParticleTypes.PORTAL, shoulder.add(0, random.nextDouble() * 2, 0), random.nextGaussian(), 0, random.nextGaussian());
			}
		});

		// and no end to it
		huge = Robots.fifth();
		ground = new double[4];
		for (int i = 0; i < 4; i++) {
			double side = (i % 2 == 0 ? 1 : -1) * (26 + 16);
			double along = (i < 2 ? 1 : -1) * (23 + 9.6);
			ground[i] = Terrain.floor(FIFTH.x + along, FIFTH.z - side, FIFTH.y) - FIFTH.y;
		}
		fifth = new Robot(huge, eye, t -> t < RISES ? null : new Now(FIFTH, -90, fifth(t), t * 2, 1, 0));
		jolt(RISES, 1.6);
		for (int i = 0; i < 8; i++) {
			jolt(RISES + 0.3 + i * 0.28, 0.5);
		}
		jolt(STAMPS, 3);
		cue(STAMPS, () -> dust(Blocks.DIRT.defaultBlockState(), v(FIFTH.x + 23 + 9.6 + 17, Y, FIFTH.z + 42), 160, 14, 0.4));
		stamps(DOWN5, 2.6, FIFTH, 40);

		for (Robot one : new Robot[] {first, second, third, fourth, fifth, lift}) {
			cast.add(one);
		}
		Function<Float, ItemStack> empty = t -> ItemStack.EMPTY;
		cast.add(new Friend(Friend.STEVE, steve, empty).there(t -> t < 9));
		cast.add(new Friend(Friend.STEVE, rider, empty).on(t -> third.point(t, "head", 0.5, 21, 14)).there(t -> t >= THIRD && t < 18.7));
		cast.add(new Friend(Friend.STEVE, little, empty).on(this::little).there(t -> t >= RISES));
	}

	/** The ground shakes each time they are down. */
	private void stamps(double[] down, double much, Vec3 at, double wide) {
		for (int i = 0; i < down[1]; i++) {
			double when = down[0] + (i + 0.38) * down[2];
			if (when < END) {
				jolt(when, much);
				cue(when, () -> dust(Blocks.GRASS_BLOCK.defaultBlockState(), at, (int) (14 + wide * 3), wide, 0.03 + wide * 0.008));
			}
		}
	}

	@Override
	long day(float t) {
		return (long) DAY.get(t);
	}
}
