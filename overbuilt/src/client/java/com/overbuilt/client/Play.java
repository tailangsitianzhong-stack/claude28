package com.overbuilt.client;

import com.overbuilt.Terrain;
import com.overbuilt.client.Robot.Now;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** All of it, through the eyes of the one who does not say a word, but builds a bigger one. */
final class Play extends Scene {
	static final float END = 27.9f;
	private static final double Y = Terrain.GROUND;
	private static final float TALL = 86;

	// ---- the first round
	private static final Vec3 FIRST = new Vec3(11.8, Y, -5.2);
	private static final double[] HOPS = {0.27, 0.82};
	// ---- the second: how it is built, and when it stands
	private static final Vec3 SECOND = new Vec3(11.5, Y, 5.5);
	private static final float TURN2 = -100;
	private static final float PLAN2 = 2.5f;
	private static final double[] CLICKS = {3.24, 3.42, 3.57, 3.69};
	private static final double ARM2 = 5.78;
	private static final double HEAD2 = 6.5;
	private static final double SMACK2 = 6.74;
	private static final float STANDS = 7.35f;
	// ---- the third comes from there to there
	private static final Keys COMES = Keys.line(10.3, -42, 10.65, -38, 12.2, -12.5, 12.35, -12);
	private static final float THIRD = 10.3f;
	// ---- the fourth
	private static final Vec3 FOURTH = new Vec3(27, Y, 12.5);
	private static final float TURN4 = 90;
	private static final float PLAN4 = 13.75f;
	private static final double CHEST4 = 16.75;
	private static final double[] ARMS4 = {17.36, 17.66};
	private static final double HEAD4 = 18.12;
	private static final double SMACK4 = 18.5;
	private static final float BURST4 = 19.2f;
	private static final double HIGH4 = 35;
	private static final float PEARL = 19.5f;
	private static final float SHOULDER = 19.84f;
	// ---- the fifth
	private static final Vec3 FIFTH = new Vec3(-68, Y - 15, -4);
	private static final float RISES = 22.25f;
	private static final Keys RISE = Keys.line(RISES, 0, 22.8, 0.16, 24.4, 0.97, 24.7, 1);
	private static final float STAMPS = 25.25f;
	private static final float LOOKS = 25.7f;
	private static final float LOOKED = 26.95f;

	/** When they go down and up again, how often, and how long one takes. */
	private static final double[] DOWN1 = {0.98, 7, 0.27};
	private static final double[] DOWN2 = {7.75, 3, 0.5};
	private static final double[] DOWN2B = {9.5, 2, 0.45};
	private static final double[] DOWN3 = {12.45, 3, 0.5};
	private static final double[] DOWN4 = {20.3, 3, 0.55};
	private static final double[] DOWN5 = {27.1, 9, 0.75};

	/** While they build a day goes by, each time. */
	private static final Keys DAY = Keys.line(0, 2200, 3.1, 2500, 3.4, 3000, 5.1, 12900, 5.55, 23100, 6.8, 26300, 7.1, 26700, 10.3, 29000, 14.3, 29400, 14.6, 30000, 16, 36800, 16.75, 46900, 18.7, 58600, 19.1, 59000, 22, 59900, 27.9, 60500);

	/** From when on one is where, through whose eyes, that high above the ground. */
	private record View(double from, Gamer who, double lift) {}

	private final List<View> views = new ArrayList<>();
	private final Gamer steve;
	private final Gamer rider;
	private final Gamer little;
	private final List<double[]> jolts = new ArrayList<>();
	private Robot first;
	private Robot second;
	private Robot third;
	private Robot fourth;
	private Robot fifth;
	private Rig huge;
	private double[] ground;

	Play() {
		super(0, 0, END);
		view(-0.5, 3.12, 20.5, 1.2, 0, 150, 14)
				.look(0.3, 0.3, 11.8, Y + 3, -4.8).look(1.15, 0.3, 13, Y + 1.6, -2).look(1.95, 0.3, 12.3, Y + 2, -3.8)
				// so that is how it is
				.look(2.4, 0.35, 12.4, Y + 1, 4).fidget(0, 3);
		// feet, legs, the rest, arms, a head: each time from where one sees it best
		Gamer one = view(3.12, 4.1, 17, 7.6, 0, 0, 0).face(12, 1.2, 5.6).slot(3, 1).look(3.72, 0.2, 11.6, Y + 2, 5.4);
		for (double click : CLICKS) {
			one.spam(click - 0.04, click - 0.03, 1);
		}
		one.spam(3.74, 4.1, 9);
		view(4.1, 4.86, 18.6, 2.6, 0, 0, 0).face(11.5, 4.4, 5.5).slot(4, 2).spam(4.1, 4.86, 9).look(4.4, 0.3, 11.5, Y + 6, 5.5);
		view(4.86, 5.62, 19.2, 7.4, 5, 0, 0).face(11.7, 7.2, 5.5).slot(4.8, 2).spam(4.86, 5.25, 9).slot(5.2, 5).spam(5.36, 5.37, 1).spam(5.52, 5.53, 1);
		view(5.62, 6.28, 21.4, 5.6, 0, 0, 0).face(11.5, 5.6, 5.5).slot(5.5, 5);
		view(6.28, 7.05, 18.3, 3.4, 8.6, 0, 0).face(11.5, 10, 5.5).slot(6, 5).spam(SMACK2 - 0.1, SMACK2 - 0.09, 1);
		dips(view(7.05, PLAN4 + 0.72, 21.6, -1.6, 0, 0, 0).face(11.6, 7, 5.2).slot(7, 5)
				.look(8.3, 0.32, 13, Y + 1.4, -1.6).look(9.3, 0.4, 11.5, Y + 9, 4)
				// what was that
				.look(10.42, 0.32, -10, Y + 6, 0).look(10.9, 0.4, -14, Y + 13, 2).look(11.6, 0.5, 0, Y + 15, 2).look(12.25, 0.35, 4, Y + 16.5, 2)
				// and again
				.look(13.7, 0.35, 21, Y + 1.5, 7).fidget(7.3, 10.3).fidget(12.1, 13.8), DOWN2, DOWN2B);
		double at = PLAN4 + 0.72;
		view(at, 15.4, 13.2, 18, 0, 0, 0).face(25.5, 3, 12.5).slot(at - 1, 1).spam(at, 15.4, 9).look(14.85, 0.35, 26, Y + 8.5, 12.5);
		view(15.4, 16.1, 12.5, 15.5, 12, 0, 0).face(27, 16, 12.5).slot(15, 2).spam(15.4, 15.9, 9);
		view(16.1, 17.05, 9.5, 8, 25, 0, 0).face(27, 30, 12.5).slot(16, 5).spam(16.86, 16.87, 1);
		view(17.05, 17.85, 3, -13, 10, 0, 0).face(26, 24, 11).slot(17, 5);
		view(17.85, 18.95, 15.3, 10.4, 34.5, 0, 0).face(27, 38, 12.5).slot(17, 5).spam(SMACK4 - 0.1, SMACK4 - 0.09, 1);
		Gamer last = view(18.95, END, 19.5, -1.5, HIGH4, 0, 0).face(26, 38.5, 11.5).slot(18, 3)
				.look(19.24, 0.2, 26, Y + 42, 3).spam(PEARL, PEARL + 0.02, 1).slot(20, 0)
				.turn(19.88, 0.42, 88, 41).turn(21.82, 0.34, 28, -6).turn(22.36, 0.3, 92, 12).fidget(20.1, 22.1).fidget(24.7, END);
		for (double t = 22.7; t < 24.7; t += 0.2) {
			last.turn(t, 0.32, 92 + 2 * Math.sin(t * 3), 10 - 38 * RISE.get(t + 0.25));
		}
		last.turn(25.3, 0.2, 90, -22).slot(25.4, 4);
		dips(last, DOWN4);
		steve = new Gamer(-0.5, 10.6, 13.2, Y, -1.8, -70, 0, 5)
				.look(2, 0.25, 11.8, Y + 3, -5).spam(2.2, 2.7, 5).look(2.75, 0.3, 20, Y + 1.6, 1).look(3.6, 0.35, 12, Y + 1, 5).look(6, 0.5, 11.6, Y + 9.5, 5.4)
				// he has seen enough
				.look(8.95, 0.25, 11.5, Y + 2.5, -5).run(9.15, -20, -4, true).look(9.25, 0.3, -20, Y + 1.5, -4);
		dips(steve, DOWN1);
		rider = new Gamer(10.2, 22.3, 0, Y, 0, -90, 18, 6).turn(14.6, 0.4, -60, 8);
		dips(rider, DOWN3);
		for (double t = 15.5; t < 19.4; t += 0.5) {
			rider.turn(t, 0.4, -92, 8 - 9 * (t - 15.5));
		}
		rider.turn(19.8, 0.35, -90, -42);
		little = new Gamer(22.1, END, 0, Y, 0, -90, 28, 7).fidget(22.5, END);
		for (double t = 25.4; t < 27; t += 0.27) {
			little.sneak(t, t + 0.14);
		}
		dips(little, DOWN5);
	}

	/** One is there from then on; what one looks at first has to be told next. */
	private Gamer view(double from, double to, double x, double z, double lift, double yaw, double pitch) {
		Gamer who = new Gamer(from - 0.5, to + 0.2, x, Y, z, yaw, pitch, 4 + views.size()).lift(lift);
		views.add(new View(from, who, lift));
		return who;
	}

	private View view(float t) {
		int i = views.size() - 1;
		while (i > 0 && views.get(i).from > t) {
			i--;
		}
		return views.get(i);
	}

	private Gamer.Now me(float t) {
		return view(t).who.at(t);
	}

	private static void dips(Gamer who, double[]... all) {
		for (double[] down : all) {
			for (int i = 0; i < down[1]; i++) {
				who.sneak(down[0] + i * down[2] + 0.02, down[0] + (i + 0.55) * down[2]);
			}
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

	/** What is on the plans. */
	private Rig[] planned;

	private static boolean zoomed(float t) {
		return t >= LOOKS && t < LOOKED;
	}

	/** Where they really stand: on the ground, on some planks, or on a shoulder. */
	private Vec3 feet(float t) {
		if (t >= SHOULDER) {
			return fourth.point(t, "armr", -10.6, 35, 0.4);
		}
		double falls = Math.max(0, t - BURST4 - 0.05);
		return me(t).at().add(0, view(t).lift - 16 * falls * falls, 0);
	}

	@Override
	Gamer.Now eyes(float t) {
		return zoomed(t) ? null : me(t);
	}

	@Override
	ItemStack holds(float t) {
		return hotbar().get(me(t).shown());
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
		Hud.draw(graphics, hotbar(), me(t).slot(), 0, 20, 18, 0.4, !zoomed(t));
		if (planned == null) {
			planned = new Rig[] {Robots.second(), Robots.fourth()};
		}
		Blueprint.draw(graphics, planned[0], t - PLAN2, 0.68f, 10, null);
		Blueprint.draw(graphics, planned[1], t - PLAN4, 0.78f, 40, "x4");
	}

	@Override
	Shot shot(float t, boolean upright) {
		Gamer.Now now = me(t);
		double jolt = 0;
		for (double[] one : jolts) {
			double ago = t - one[0];
			jolt += ago < 0 || ago > 1.4 ? 0 : one[1] * Math.exp(-ago * 5);
		}
		Vec3 eye = feet(t).add(0, now.eye(), 0);
		float yaw = now.yaw();
		float pitch = now.pitch();
		float fov = (upright ? TALL : 70) * now.lens();
		if (t > 3 && t < 19) { // each time one is somewhere else it jumps at one a little
			fov *= 1 - 0.07f * (float) Math.exp(-(t - view(t).from) * 9);
		}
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
		for (int side = 0; side < 2; side++) { // what drives the arms on
			double u = 1 - (ARMS4[side] - t) / 0.24;
			if (u > 0 && u < 1) {
				for (int i = 0; i < 14; i++) {
					double back = (1 - Math.pow(Math.max(0, u - i * 0.012), 2)) * (side == 0 ? 1 : -1);
					Vec3 at = Robot.out(FOURTH, TURN4, (side == 0 ? 14 : -13) + 46 * back, 28 - 14 * Math.abs(back), 0);
					add(i % 2 == 0 ? ParticleTypes.FLAME : ParticleTypes.CLOUD, at.add(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()), 0, 0, 0);
				}
			}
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
		// what is left of another film
		cue(0, () -> {
			for (BlockPos pos : BlockPos.betweenClosed(16, (int) Y, 3, 19, (int) Y + 3, 7)) {
				BlockState state = Minecraft.getInstance().level.getBlockState(pos);
				if (state.is(BlockTags.PLANKS) || state.is(Blocks.OAK_LOG)) {
					Changes.set(pos.immutable(), Blocks.AIR.defaultBlockState(), false);
				}
			}
		});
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
			return new Now(FIRST.add(-2.6 * back, y, -1.6 * back), -55, Moves.first(t, low), t * 2.6f, 0);
		});
		for (double hop : HOPS) {
			jolt(hop, 0.7);
			cue(hop, () -> dust(Blocks.GRASS_BLOCK.defaultBlockState(), FIRST, 24, 1.6, 0.06));
		}

		// ten blocks: out of the hand, one after another, and then the big parts
		Vector3f chin = new Vector3f(0.5f, 9, 1);
		Vector3f shoulder1 = new Vector3f(4, 8, 1);
		Vector3f shoulder2 = new Vector3f(-3, 8, 1);
		Vector3f up = new Vector3f(0, 1, 0);
		Vector3f aside = new Vector3f(1, 0, 0);
		Works works2 = new Works().hand(t -> Robot.in(SECOND, TURN2, hand(t)))
				.thrown(CLICKS[0], 0.42, "footl", "footr").thrown(3.72, 0.22, "shinl", "shinr").thrown(4.12, 0.2, "thighl", "thighr").thrown(4.36, 0.66, "body")
				.comes(ARM2 - 0.2, 0.2, 0.09, shoulder1, aside, Works.flies(17, 5, 0, 1.5, shoulder1), "arml", "handl")
				.comes(ARM2 + 0.1, 0.2, 0.09, shoulder2, aside, Works.flies(-17, 5, 0, -1.5, shoulder2), "armr", "handr")
				.comes(HEAD2 - 0.2, 0.2, 0.13, chin, up, Works.falls(14, chin), "head")
				.hit(4.05, 0.05).hit(5.34, 0.07).hit(5.46, 0.05).hit(SMACK2, 0.05).hit(STANDS - 0.28, 0.24).hit(STANDS, -0.2);
		second = new Robot(Robots.second(), eye, t -> {
			if (t < CLICKS[0]) {
				return null;
			}
			double wakes = Shot.smooth(STANDS - 0.05f, STANDS + 0.2f, t);
			double low = Math.max(low(t, DOWN2), low(t, DOWN2B));
			Rig.Stance now = Moves.two(t, low, 11, 0.6);
			double looks = Shot.smooth(10.5f, 10.9f, t);
			now.part("head", -10 * low - 34 * looks, (t > STANDS ? 14 * Math.sin((t - STANDS) * 2.2) : 0) * (1 - looks) + 60 * looks, 0);
			// it was put on the wrong way round
			double ago = t - SMACK2;
			Rig.Stance straight = new Rig.Stance().part("head", 0, ago < 0 ? 180 : 540 * Math.exp(-ago * 7) * (ago < 0.35 ? 1 : Math.cos((ago - 0.35) * 20)), 0);
			return new Now(SECOND, TURN2, straight.to(now, wakes), (float) (Math.max(0, t - 5.1) * 3), 0);
		}).works(works2);
		for (double click : CLICKS) {
			jolt(click + 0.26, 0.12);
		}
		for (double hit : new double[] {ARM2, ARM2 + 0.3}) {
			lands(hit, 0.6, Robot.out(SECOND, TURN2, hit == ARM2 ? 4 : -3, 8, 1), 1);
		}
		lands(HEAD2, 0.6, Robot.out(SECOND, TURN2, 0.5, 9, 1), 1);
		lands(SMACK2, 0.4, Robot.out(SECOND, TURN2, 0.5, 10, 2.5), 0.4);
		lands(5.34, 0.4, Robot.out(SECOND, TURN2, 0.5, 7.5, 4), 0.4);
		scaffold(cast, eye, SECOND, TURN2, Robots.scaffold(7, -3, 1, 12, 6), 4.0, 1.9, STANDS - 0.1, 0.7);
		stands(cast, eye, 5);
		stands(cast, eye, 8.6);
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
			now.y -= 7 * (1 - Shot.smooth(10.4f, 11.5f, t));
			if (t > 14.7) {
				now.part("head", -2 - 20 * Shot.smooth(15.5f, 19.1f, t), 0, 0); // up, up it looks
			}
			return new Now(v(x, Y, 2), -90, now, t * 2.4f, 0);
		});
		for (int i = 1; i <= 4; i++) {
			double goes = i / 2.0;
			double when = 10.3;
			while (when < 12.35 && (COMES.get(when) + 42) * 0.55 / 8.25 < goes) {
				when += 0.01;
			}
			double lands = when;
			jolt(lands, 0.5 + 0.35 * i);
			cue(lands, () -> dust(Blocks.GRASS_BLOCK.defaultBlockState(), v(COMES.get(lands) + 10, Y, 2 + (random.nextBoolean() ? 9 : -9)), 40, 4, 0.12));
		}
		jolt(10.28, 0.6);
		stamps(DOWN3, 1.3, v(-3, Y, 2), 8);

		// forty: the same, but with everything there is
		Vector3f chin4 = new Vector3f(0.5f, 34.5f, 0.5f);
		Vector3f waist = new Vector3f(0.5f, 21.5f, 0.5f);
		Vector3f hips = new Vector3f(0.5f, 18, 0.5f);
		Vector3f left = new Vector3f(9, 31, 0.5f);
		Vector3f right = new Vector3f(-8, 31, 0.5f);
		Vector3f knee1 = new Vector3f(8, 11.5f, 0.5f);
		Vector3f knee2 = new Vector3f(-7, 11.5f, 0.5f);
		Works.Way hangs = Works.hangs(19, 80);
		Works works4 = new Works().hand(t -> Robot.in(FOURTH, TURN4, hand(t)))
				.thrown(at4(0), 0.3, "footl", "footr").thrown(at4(0.3), 0.34, "shinl", "shinr")
				.comes(15.13, 0.14, 0.03, knee1, aside, Works.flies(14, -7, 6, 1, new Vector3f(8.5f, 11.5f, 0.5f)), "kneel")
				.comes(15.23, 0.14, 0.03, knee2, aside, Works.flies(-14, -7, 6, 1, new Vector3f(-7.5f, 11.5f, 0.5f)), "kneer")
				.thrown(15.38, 0.24, "thighl", "thighr").comes(15.72, 0.18, 0.07, hips, up, Works.falls(16, hips), "body")
				.comes(CHEST4 - 0.62, 0.62, 0.1, waist, up, hangs, "chest", "back").comes(16.88, 0.12, 0.03, new Vector3f(0.5f, 29.5f, 8), new Vector3f(0, 0, 1), Works.flies(0, 0, 16, 0, waist), "ring")
				.comes(ARMS4[0] - 0.24, 0.24, 0.07, left, aside, Works.flies(46, -14, 0, 2, left), "arml", "handl", "shoulderl")
				.comes(ARMS4[1] - 0.24, 0.24, 0.07, right, aside, Works.flies(-46, -14, 0, -2, right), "armr", "handr", "shoulderr")
				.comes(HEAD4 - 0.24, 0.24, 0.08, chin4, up, Works.falls(26, chin4), "head").hit(SMACK4, 0.04).hit(BURST4 - 0.02, 0.13).hit(BURST4 + 0.2, -0.12);
		fourth = new Robot(Robots.fourth(), eye, t -> {
			if (t < PLAN4) {
				return null;
			}
			double wakes = Shot.smooth(BURST4 + 0.1f, BURST4 + 0.42f, t);
			double low = low(t, DOWN4);
			Rig.Stance now = Moves.two(t, low, 40, 2);
			double looks = Shot.smooth(22.4f, 24.1f, t);
			now.part("head", -8 * low - 14 * looks, -48 * (1 - Shot.smooth(19.8f, 20.2f, t)), 0);
			// askew, until somebody hits it
			double ago = t - SMACK4;
			double askew = ago < 0 ? 27 : -20 * Math.exp(-ago * 8) * Math.sin(ago * 26);
			return new Now(FOURTH, TURN4, new Rig.Stance().part("head", ago < 0 ? 9 : 0, 0, askew).to(now, wakes), (float) (Math.max(0, t - 17) * 2.4), 0);
		}).works(works4);
		cast.add(new Robot(Robots.chain(35, 80), eye, t -> t < CHEST4 - 0.62 || t > CHEST4 + 0.6 ? null
				: new Now(FOURTH.add(0, t < CHEST4 + 0.1 ? 0 : 120 * (t - CHEST4 - 0.1) * (t - CHEST4 - 0.1), 0), TURN4, new Rig.Stance(), 0, 0))
				.works(new Works().comes(CHEST4 - 0.62, 0.62, 0, waist, up, hangs, "body")));
		lands(15.27, 0.5, Robot.out(FOURTH, TURN4, 8, 11, 0), 2);
		lands(15.37, 0.5, Robot.out(FOURTH, TURN4, -7, 11, 0), 2);
		lands(15.9, 1, Robot.out(FOURTH, TURN4, 0.5, 18, 2), 4);
		lands(CHEST4, 1.6, Robot.out(FOURTH, TURN4, 0.5, 23, 4), 6);
		lands(17, 0.5, Robot.out(FOURTH, TURN4, 0.5, 29, 9), 2);
		lands(ARMS4[0], 1.2, Robot.out(FOURTH, TURN4, 9, 31, 2), 3);
		lands(ARMS4[1], 1.2, Robot.out(FOURTH, TURN4, -8, 31, 2), 3);
		lands(HEAD4, 1, Robot.out(FOURTH, TURN4, 0.5, 35, 3), 3);
		lands(SMACK4, 0.6, Robot.out(FOURTH, TURN4, 0.5, 38, 4), 1);
		scaffold(cast, eye, FOURTH, TURN4, Robots.scaffold(19, -10, 2, 44, 11), at4(0), 3.4, BURST4, 1.5);
		for (int high : new int[] {12, 25, 10}) {
			stands(cast, eye, high);
		}
		stands(cast, eye, 34.5);
		stands(cast, eye, HIGH4);
		stamps(DOWN4, 1.7, FOURTH, 9);
		Vec3 shoulder = fourth.point(SHOULDER, "armr", -10.6, 35, 0.4);
		cast.add(new Pearl(PEARL, SHOULDER, feet(PEARL).add(0, 2.4, 0), shoulder));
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
		fifth = new Robot(huge, eye, t -> t < RISES ? null : new Now(FIFTH, -90, fifth(t), t * 2, 0));
		jolt(RISES, 1.6);
		for (int i = 0; i < 8; i++) {
			jolt(RISES + 0.3 + i * 0.28, 0.5);
		}
		jolt(STAMPS, 3);
		cue(STAMPS, () -> dust(Blocks.DIRT.defaultBlockState(), v(FIFTH.x + 23 + 9.6 + 17, Y, FIFTH.z + 42), 160, 14, 0.4));
		stamps(DOWN5, 2.6, FIFTH, 40);

		for (Robot one : new Robot[] {first, second, third, fourth, fifth}) {
			cast.add(one);
		}
		Function<Float, ItemStack> empty = t -> ItemStack.EMPTY;
		cast.add(new Friend(Friend.STEVE, steve, empty).there(t -> t < 3.12 || t >= 7.05 && t < 10.3));
		// each time one looks he is somewhere else
		ItemStack bread = new ItemStack(Items.BREAD);
		cast.add(new Friend(Friend.STEVE, new Gamer(3, 4.2, 7.4, Y, 8.4, -90, 10, 21).look(3.4, 0.2, 11.5, Y + 0.6, 5.5), empty).there(t -> t >= 3.12 && t < 4.1));
		cast.add(new Friend(Friend.STEVE, new Gamer(4, 5, 13.6, Y, 8.6, 180, 0, 22).look(4, 0.2, 11.5, Y + 5, 5.5).sneak(4.3, 4.45, 4.6, 4.75), empty).there(t -> t >= 4.1 && t < 4.86));
		cast.add(new Friend(Friend.STEVE, new Gamer(5.5, 6.4, 14.4, Y, 1.2, 0, 0, 23).look(5.5, 0.2, 11.5, Y + 8, 5.5).spam(5.5, 6.3, 5), t -> bread).there(t -> t >= 5.62 && t < 6.28));
		cast.add(new Friend(Friend.STEVE, rider, empty).on(t -> third.point(t, "head", 0.5, 21, 14)).there(t -> t >= THIRD && t < 22.2));
		cast.add(new Friend(Friend.STEVE, little, empty).on(this::little).there(t -> t >= RISES));
	}

	/** So long after the plan is gone. */
	private static double at4(double later) {
		return PLAN4 + 0.78 + later;
	}

	/** Where one's hand is. */
	private Vec3 hand(float t) {
		Shot now = shot(t, false);
		Vec3 ahead = Vec3.directionFromRotation(now.pitch(), now.yaw());
		Vec3 aside = Vec3.directionFromRotation(0, now.yaw() + 90);
		return now.eye().add(ahead.scale(1.3)).add(aside.scale(0.75)).add(0, -0.6, 0);
	}

	/** Something hits there: it bangs and sparks. */
	private void lands(double when, double much, Vec3 at, double wide) {
		jolt(when, much);
		cue(when, () -> {
			for (int i = 0; i < 10 + wide * 6; i++) {
				Vec3 out = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
				add(i % 3 == 0 ? ParticleTypes.CLOUD : i % 3 == 1 ? ParticleTypes.POOF : ParticleTypes.FIREWORK, at.add(out.scale(wide * 0.7)), out.x * (0.1 + wide * 0.05), out.y * (0.1 + wide * 0.05), out.z * (0.1 + wide * 0.05));
			}
		});
	}

	/** What stands behind it until it is done. */
	private void scaffold(List<Role> cast, Function<Float, Vec3> eye, Vec3 at, float yaw, Rig rig, double from, double lasts, double bursts, double much) {
		cast.add(new Robot(rig, eye, t -> t < from || t > bursts + 1.7 ? null : new Now(at, yaw, new Rig.Stance(), 0, 0))
				.works(new Works().grows(from, lasts, "body").bursts(bursts, new Vector3f(0.5f, 0, 6))));
		jolt(bursts, much);
	}

	/** On that one stands in the views that are so high up. */
	private void stands(List<Role> cast, Function<Float, Vec3> eye, double lift) {
		for (int i = 0; i < views.size(); i++) {
			View one = views.get(i);
			if (one.lift == lift) {
				double until = i + 1 < views.size() ? views.get(i + 1).from : BURST4 + 1.7;
				Vec3 at = one.who.at((float) one.from).at().add(0, lift - Math.ceil(lift), 0);
				Works works = new Works();
				if (i + 1 == views.size()) {
					works.bursts(BURST4, new Vector3f(3, 0, -2));
				}
				cast.add(new Robot(Robots.stand((int) Math.ceil(lift)), eye, t -> t < one.from || t >= until ? null : new Now(at, 0, new Rig.Stance(), 0, 0)).works(works));
			}
		}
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
