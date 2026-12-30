package com.housecat.client;

import com.housecat.House;
import com.housecat.Terrain;
import com.housecat.client.Cat.Stance;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** All of it in one shot, through the eyes of the one who only wanted to put a chest in order. */
class Play extends Scene {
	static final float END = 8;
	private static final double Y = Terrain.GROUND;
	private static final double RUG = Y + 0.0625;
	private static final float TALL = 86;

	private static final float OPENS = 0.4f;
	private static final float CREAK = 1.1f;
	private static final float SHUTS = 1.26f;
	private static final float FUSE = 2.05f;
	/** Then nothing is heard any more. */
	private static final float HUSH = 2.8f;
	/** Each time something cracks, and it is longer. */
	static final float[] CRACKS = {2.95f, 3.3f, 3.65f, 4.02f};
	private static final float TILT = 4.36f;
	private static final float[] STEPS = {4.55f, 4.82f};
	private static final float GRAB = 5.16f;
	private static final float CATCH = 5.46f;
	private static final float TURNS = 5.55f;
	private static final float RIP = 6.5f;

	private static final Vec3 SITS = new Vec3(22.5, Y + 1, 1.5);
	private static final Vec3 CAT = new Vec3(18.9, RUG, -0.9);
	private static final Vec3 THERE = new Vec3(17.95, RUG, -0.82);
	private static final Vec3 FUSED = new Vec3(16.7, RUG, -0.7);
	private static final Vec3 BACK = new Vec3(16.95, RUG, -0.74);
	private static final float LOOKS = 85;
	private static final float FACES = -28;

	final Gamer gamer;
	private Sorting sorting;
	private final Keys lens = Keys.line(0, 1, 2.8, 0.98, 4.4, 0.88, 6.4, 0.75, 6.5, 0.75, 6.58, 0.81, 8, 0.74);
	private final Keys lensTall = Keys.line(0, 1, 2.8, 1, 4.4, 0.97, 6.4, 0.88, 6.5, 0.88, 6.58, 0.93, 8, 0.88);

	Play() {
		super(0, 0, END);
		gamer = new Gamer(-1, END + 0.5, 20.3, Y, 2.5, -90 - 14, 21, 5);
		gamer.look(0.2, 0.2, 22.4, Y + 0.7, 2.2).spam(0.34, 0.36, 4);
		gamer.look(SHUTS + 0.03, 0.34, 15.2, Y + 1.15, -0.8).look(1.78, 0.25, 17.7, Y + 0.95, -0.85);
		gamer.go(FUSE + 0.12, FUSE + 0.34, -1, 0).look(2.45, 0.3, 17.95, Y + 0.85, -0.85);
		gamer.fidget(2.85, 6.3);
		gamer.look(3.02, 0.2, 18.5, Y + 0.8, -0.85).look(3.36, 0.22, 18.4, Y + 1.2, -0.85).look(3.72, 0.24, 18.3, Y + 1.7, -0.85).look(4.1, 0.3, 18.1, Y + 2.05, -0.85);
		gamer.look(4.75, 0.35, 17.7, Y + 1.9, -0.8).look(5.3, 0.3, 17.7, Y + 1.85, -0.8).look(5.7, 0.35, 18.05, Y + 2.0, -0.5);
		gamer.go(5.75, 5.93, -1, 0).go(RIP + 0.06, RIP + 0.2, -1, 0);
	}

	/** Items cannot be made before there is a world. */
	private static Sorting sorting() {
		Sorting sorting = new Sorting();
		sorting.put(1, new ItemStack(Items.COBBLESTONE, 64));
		sorting.put(2, new ItemStack(Items.IRON_INGOT, 14));
		sorting.put(4, new ItemStack(Items.OAK_LOG, 32));
		sorting.put(6, new ItemStack(Items.COD, 9));
		sorting.put(8, new ItemStack(Items.STRING, 5));
		sorting.put(10, new ItemStack(Items.COD, 7));
		sorting.put(12, new ItemStack(Items.WHEAT_SEEDS, 21));
		sorting.put(15, new ItemStack(Items.IRON_INGOT, 6));
		sorting.put(17, new ItemStack(Items.TORCH, 40));
		sorting.put(19, new ItemStack(Items.OAK_LOG, 11));
		sorting.put(22, new ItemStack(Items.COD, 12));
		sorting.put(24, new ItemStack(Items.WHITE_WOOL, 3));
		sorting.put(30, new ItemStack(Items.DIRT, 27));
		sorting.put(38, new ItemStack(Items.SPRUCE_PLANKS, 48));
		sorting.put(43, new ItemStack(Items.APPLE, 4));
		for (int i = 0; i < 9; i++) {
			sorting.put(54 + i, hotbar().get(i));
		}
		sorting.click(0.56, 10);
		sorting.click(0.7, 6);
		sorting.click(0.84, 22);
		sorting.click(0.99, 6);
		return sorting;
	}

	private static List<ItemStack> hotbar() {
		List<ItemStack> all = new ArrayList<>(java.util.Collections.nCopies(9, ItemStack.EMPTY));
		all.set(1, new ItemStack(Items.IRON_PICKAXE));
		all.set(2, new ItemStack(Items.IRON_AXE));
		all.set(3, new ItemStack(Items.TORCH, 18));
		all.set(7, new ItemStack(Items.COD, 5));
		all.set(8, new ItemStack(Items.BREAD, 9));
		return all;
	}

	private static boolean open(float t) {
		return t >= OPENS && t < SHUTS;
	}

	/** Comes quickly, a little too far, and settles; 0 to 1. */
	private static double snap(double t, double when, double lasts) {
		double u = (t - when) / lasts;
		return u <= 0 ? 0 : 1 - Math.exp(-5 * u) * Math.cos(5.5 * u);
	}

	private static double soft(double t, double from, double to) {
		return Shot.smooth((float) from, (float) to, (float) t);
	}

	// ------------------------------------------------------------ the cat

	private static Cat.Small small(float t) {
		if (t < 1) {
			// it looks up at them, and then to where something creaks
			return new Cat.Small(SITS, 62, true, (float) (-4 + Math.sin(t * 2) * 3), (float) (-18 - 7 * Math.exp(-Math.pow((t - 0.16) / 0.09, 2))), 0, 0);
		}
		if (t < 1.76f) {
			float u = (t - 1) / 0.76f;
			double high = u < 0.3 ? 1 - (u / 0.3) * (u / 0.3) : 0;
			Vec3 at = SITS.lerp(CAT, u);
			return new Cat.Small(new Vec3(at.x, RUG + high, at.z), Shot.yaw(SITS, CAT), false, 0, 0, t * 26, 1);
		}
		float hiss = (float) Math.exp(-Math.pow((t - 2.3) / 0.12, 2));
		return new Cat.Small(CAT, LOOKS, true, 0, -6 + 10 * hiss, 0, 0);
	}

	private static Stance stance(double... n) {
		Stance s = new Stance();
		s.size = n[0];
		s.hipUp = n[1];
		s.hipAhead = n[2];
		s.neckUp = n[3];
		s.neckAhead = n[4];
		s.hipLeans = n[5];
		s.neckLeans = n[6];
		s.legUp = n[7];
		s.legAhead = n[8];
		s.ankle = n[9];
		s.leg = n[10];
		s.arm = n[11];
		s.thin = n[12];
		s.nod = n[13];
		s.tail = n[14];
		s.tailUp = n[15];
		s.thigh = 1 + 0.5 * n[12];
		return s;
	}

	private static Stance hands(Stance s, double aside, double up, double ahead) {
		s.hands = new double[][] {{aside, up, ahead}, {-aside, up, ahead}};
		return s;
	}

	private static Stance feet(Stance s, double aside, double ahead) {
		s.feet = new double[][] {{aside, 1, ahead}, {-aside, 1, ahead}};
		return s;
	}

	/** As it sits; its neck comes out; it lifts its arms; it unfolds its legs; all of it. Then bent over somebody, and with somebody in its hands; pulling; and when it has given way. */
	private static final Stance SIT = stance(1, -1, -4.9, 10.3, 6.4, 45, 45, 2, 3.9, 1, 1.6, 4.2, 0, -6, 8, 20);
	private static final Stance NECK = hands(stance(1.05, -0.5, -4.5, 19, 5, 35, 8, 1.5, 3.5, 1, 1.6, 5, 0.3, 14, 8, 25), 1.4, 6, 8);
	private static final Stance ARMS = feet(hands(stance(1.18, 3.5, -3, 28, 1, 5, 14, 0, 0.6, 1.5, 3.6, 7.5, 0.7, 22, 10, 30), 3.2, 12, 6), 1.8, 0);
	private static final Stance LEGS = feet(hands(stance(1.34, 9, -3, 33.5, 5, -12, 50, -0.5, 0, 3, 6, 10, 0.9, 5, 12, 35), 4.4, 13, 9), 2.4, -0.5);
	private static final Stance ALL = feet(hands(stance(1.52, 15, -1, 41, 3.5, -14, 50, -0.5, 0, 3.5, 7.4, 12, 1, 26, 14, 40), 5, 17, 5), 2.6, -1);
	private static final Stance BENT = feet(hands(stance(1.52, 14, -2.5, 36, 10, 5, 80, -0.5, 0, 3.5, 7.4, 12, 1, 38, 14, 55), 6, 20, 12), 2.8, -1);
	private static final Stance HOLDS = feet(hands(stance(1.52, 14.6, -1.5, 40, 3.5, -12, 48, -0.5, 0, 3.5, 7.4, 12, 1, 30, 14, 45), 6, 24, 8), 3.2, -1);
	private static final Stance PULLS = feet(hands(stance(1.52, 13.4, -1, 38, 5.5, -16, 62, -0.5, 0, 3.5, 7.4, 12, 1, 36, 14, 60), 6, 24, 8), 3.4, -1);
	private static final Stance GAVE = feet(hands(stance(1.52, 14.8, -1.5, 41.5, 1.5, -10, 34, -0.5, 0, 3.5, 7.4, 12, 1, 14, 14, 50), 6, 24, 8), 3.4, -1);

	private static double goes(double t) {
		return soft(t, STEPS[0], STEPS[1] + 0.26);
	}

	private static float turned(float t) {
		return (float) (LOOKS + (FACES - LOOKS) * soft(t, TURNS, TURNS + 0.42));
	}

	/** Which way is ahead. */
	private static Vec3 ahead(float yaw) {
		return new Vec3(-Mth.sin(yaw * Mth.DEG_TO_RAD), 0, Mth.cos(yaw * Mth.DEG_TO_RAD));
	}

	private Cat.Tall tall(float t) {
		Stance s = Stance.mix(SIT, NECK, snap(t, CRACKS[0], 0.17));
		s = Stance.mix(s, ARMS, snap(t, CRACKS[1], 0.17));
		s = Stance.mix(s, LEGS, snap(t, CRACKS[2], 0.18));
		s = Stance.mix(s, ALL, snap(t, CRACKS[3], 0.2));
		s = Stance.mix(s, BENT, soft(t, GRAB - 0.16, GRAB));
		s = Stance.mix(s, HOLDS, soft(t, CATCH, TURNS + 0.3));
		s = Stance.mix(s, PULLS, soft(t, 6, RIP - 0.04));
		s = Stance.mix(s, GAVE, snap(t, RIP - 0.01, 0.16));
		s.fingers = Math.max(0, snap(t, CRACKS[3] + 0.06, 0.2));
		// it looks at what it will take, with its head on one side
		s.tilt = 38 * snap(t, TILT, 0.13) * (1 - soft(t, GRAB - 0.1, GRAB + 0.2)) - 20 * soft(t, RIP + 0.45, END - 0.25);
		s.nod -= 8 * soft(t, RIP + 0.4, END - 0.3);
		// nothing of it is ever quite still
		double nerves = 0.10 + 0.5 * soft(t, 6, RIP) * (t < RIP ? 1 : 0);
		s.neckAside = nerves * (Math.sin(t * 61) + Math.sin(t * 47 + 1)) * 0.5;
		s.neckUp += nerves * Math.sin(t * 53 + 2) * 0.6 + 0.25 * Math.sin(t * 3.1);

		// its feet stay where they are until it lifts them
		Vec3 at = CAT.lerp(THERE, goes(t));
		double pixel = 0.05 * s.size;
		double way = CAT.distanceTo(THERE);
		for (int i = 0; i < 2; i++) {
			double from = STEPS[1 - i];
			double u = soft(t, from, from + 0.24);
			s.feet[i][2] += way * (u - goes(t)) / pixel;
			s.feet[i][1] += 6 * Math.sin(Math.PI * u);
			double turn = soft(t, TURNS + 0.2 * (1 - i), TURNS + 0.2 * (1 - i) + 0.2);
			s.feet[i][1] += 3.5 * Math.sin(Math.PI * turn);
		}
		s.neckAside += 1.6 * (Math.sin(Math.PI * soft(t, STEPS[0], STEPS[0] + 0.26)) - Math.sin(Math.PI * soft(t, STEPS[1], STEPS[1] + 0.26)));

		// the right hand on its head, the left one around its feet
		Creeper.Now creeper = creeper(t);
		Cat.Hand[] grips = {null, null};
		if (t > GRAB - 0.2) {
			Vector3f up = creeper.turned().transform(new Vector3f(0, 1, 0));
			Vector3f side = creeper.turned().transform(new Vector3f(1, 0, 0));
			Vec3 axis = new Vec3(up.x, up.y, up.z);
			Vec3 across = new Vec3(side.x, side.y, side.z);
			grips[1] = new Cat.Hand(Creeper.point(creeper, Creeper.HALF + 0.12, true), axis.scale(-1), across, 0.29, 0.29, 4.6);
			grips[0] = new Cat.Hand(Creeper.point(creeper, -Creeper.HALF - 0.12, false), axis, across, 0.29, 0.41, 4.2);
		}
		double[] grip = {soft(t, CATCH - 0.16, CATCH), soft(t, GRAB - 0.13, GRAB)};
		return new Cat.Tall(at, turned(t), s, grips, grip);
	}

	// ------------------------------------------------------------ the creeper

	private static final Keys COMES = Keys.line(CREAK - 0.1, 12.6, CREAK + 0.15, 13.0, 1.75, 14.9, 2.2, 16.5, 2.35, 16.7);

	private static Vec3 stands(float t) {
		if (t < CREAK - 0.1) {
			return null;
		}
		double x = COMES.get(t);
		Vec3 at = new Vec3(x, x < 15.9 ? Y : RUG, -0.5 - 0.2 * soft(x, 13, 16.5));
		at = at.add((BACK.x - FUSED.x) * -1.1 * soft(t, 4.62, 4.95), 0, 0);
		return at;
	}

	private static Creeper.Now creeper(float t) {
		Vec3 stands = stands(t);
		Vec3 before = stands(Math.max(t - 0.05f, 1.01f));
		float fast = (float) stands.distanceTo(before) * 4;
		double swells = 0.86 * soft(t, FUSE - 0.4, HUSH + 0.45) * (t < HUSH ? 1 : 0);
		if (t >= HUSH) {
			// as if it had thought better of it
			swells = 0.68 * (1 - soft(t, HUSH + 0.15, CRACKS[1]));
		}
		swells = t < FUSE ? 0 : swells;
		float yaw = (float) (-90 + 38 * soft(t, 1.6, 2.1) - 34 * soft(t, CRACKS[0], CRACKS[0] + 0.3));
		double fear = soft(t, CRACKS[0] + 0.05, 4.2);
		float look = (float) (8 * Math.sin(t * 2.2) * (1 - fear));
		float nod = (float) (-6 - 46 * fear + 22 * soft(t, 4.6, 5) + 24 * soft(t, GRAB, GRAB + 0.1));
		// it shivers
		double shiver = 0.012 * soft(t, CRACKS[1], CRACKS[3]) * (t < GRAB ? 1 : 0);

		float turned = turned(t);
		Vec3 ahead = ahead(turned);
		Vec3 right = new Vec3(-ahead.z, 0, ahead.x);
		Vec3 cat = CAT.lerp(THERE, goes(t));
		Vec3 middle = stands.add(shiver * Math.sin(t * 97), Creeper.HALF, shiver * Math.sin(t * 83));
		// up by its head, then flat in front of the cat
		double up = soft(t, GRAB + 0.03, CATCH);
		double flat = soft(t, TURNS - 0.03, TURNS + 0.42);
		Vec3 hangs = cat.add(ahead(LOOKS).scale(0.92)).add(0, 1.12 + Creeper.HALF, 0);
		Vec3 lies = cat.add(ahead.scale(0.74)).add(0, 1.98 + 0.06 * soft(t, 6, RIP) + 0.12 * snap(t, RIP, 0.2), 0);
		middle = middle.lerp(hangs, up).lerp(lies, flat);
		double strain = 0.018 * soft(t, 5.95, RIP) * (t < RIP ? 1 : 0);
		middle = middle.add(strain * Math.sin(t * 91), strain * Math.sin(t * 79 + 1), strain * Math.sin(t * 87 + 2));

		Quaternionf first = new Quaternionf().rotateY(-yaw * Mth.DEG_TO_RAD);
		double sway = 14 * up * (1 - flat);
		first.rotateX((float) Math.toRadians(sway * Math.sin((t - GRAB) * 13)));
		Quaternionf last = new Quaternionf().setFromNormalized(new Matrix3f(new Vector3f(0, 1, 0), right.toVector3f(), ahead.toVector3f()));
		Quaternionf both = first.slerp(last, (float) flat);

		// and then it is two
		double gives = 0.035 * soft(t, 5.98, RIP);
		double away = t < RIP ? gives : gives + 0.5 * snap(t, RIP, 0.17);
		double kicks = soft(t, GRAB + 0.05, GRAB + 0.2) * (t < RIP ? 34 + 18 * soft(t, 5.9, RIP) : 60 * Math.exp(-(t - RIP) * 5));
		double falls = t < RIP ? 0 : (t - RIP) / 0.2;
		double hangsBy = t < RIP ? 0 : 34 * (1 - Math.exp(-1.1 * falls) * Math.cos(2.1 * falls));
		double tips = t < RIP ? 5 * soft(t, 5.98, RIP) * Math.sin(t * 40) : -13 * (1 - Math.exp(-1.2 * falls) * Math.cos(2.6 * falls));
		return new Creeper.Now(middle, both, (float) swells, t < HUSH, (float) (t * 20), Math.min(fast, 0.55f) * (float) (1 - up), (float) kicks, nod * (float) (1 - flat), look, (float) away, (float) away, (float) hangsBy, (float) tips);
	}

	// ------------------------------------------------------------ what one sees

	@Override
	Gamer.Now eyes(float t) {
		return gamer.at(t);
	}

	@Override
	ItemStack holds(float t) {
		return ItemStack.EMPTY;
	}

	@Override
	void screen(float t, GuiGraphicsExtractor graphics) {
		// it gets darker around the edges, as the game does it where it is dark
		int dark = (int) (255 * (0.35 + 0.5 * soft(t, HUSH, CRACKS[3])));
		graphics.blit(RenderPipelines.VIGNETTE, Identifier.withDefaultNamespace("textures/misc/vignette.png"), 0, 0, 0, 0, graphics.guiWidth(), graphics.guiHeight(), graphics.guiWidth(), graphics.guiHeight(), 0xff000000 | dark << 16 | dark << 8 | dark);
		Hud.draw(graphics, hotbar(), 0, 0, 20, 18, 0.35, true);
		if (open(t)) {
			sorting.draw(graphics, t, OPENS);
		}
	}

	/** How much everything trembles, when something heavy happens. */
	static double jolt(float t) {
		double jolt = 0;
		for (double[] one : new double[][] {{CRACKS[0], 0.25}, {CRACKS[1], 0.35}, {CRACKS[2], 0.4}, {CRACKS[3], 0.5}, {STEPS[0] + 0.22, 0.5}, {STEPS[1] + 0.22, 0.6}, {GRAB, 1}, {RIP, 2.4}}) {
			double ago = t - one[0];
			jolt += ago < 0 || ago > 1.4 ? 0 : one[1] * Math.exp(-ago * 7);
		}
		return jolt;
	}

	@Override
	Shot shot(float t, boolean upright) {
		Gamer.Now now = gamer.at(t);
		double jolt = jolt(t);
		return new Shot(now.eyes(), now.yaw() + (float) (Math.sin(t * 71) * jolt), now.pitch() + (float) (Math.sin(t * 83 + 1) * jolt), (float) (Math.sin(t * 65) * jolt * 0.6), (upright ? TALL : 70) * now.lens() * (float) (upright ? lensTall : lens).get(t));
	}

	@Override
	long day(float t) {
		return 18000;
	}

	// ------------------------------------------------------------ what happens

	private static void lid(int many) {
		Minecraft.getInstance().level.getBlockEntity(House.CHEST).triggerEvent(1, many);
	}

	private static void door() {
		for (int i = 0; i < 2; i++) {
			BlockPos pos = House.DOOR.above(i);
			Changes.set(pos, Minecraft.getInstance().level.getBlockState(pos).setValue(DoorBlock.OPEN, true), false);
		}
	}

	@Override
	void play(List<Role> cast) {
		sorting = sorting();
		cast.add(new Cat(Play::small, CRACKS[0], this::tall));
		cast.add(new Creeper(Play::creeper, Play::stands));
		cue(OPENS - 0.02, () -> lid(1));
		cue(SHUTS, () -> lid(0));
		cue(CREAK, Play::door);
		ItemParticleOption powder = new ItemParticleOption(ParticleTypes.ITEM, Items.GUNPOWDER);
		cue(RIP, () -> {
			Vec3 neck = Creeper.point(creeper(RIP), 0.31, false);
			burst(powder, 46, neck, 0.1, 0.16);
			burst(ParticleTypes.SMOKE, 22, neck, 0.12, 0.05);
		});
		// what it is full of runs out
		for (double t = RIP + 0.1; t < END; t += 0.05) {
			float when = (float) t;
			cue(t, () -> {
				Creeper.Now now = creeper(when);
				double hangs = Math.toRadians(now.hangs());
				Vector3f at = new Vector3f((float) (-Math.sin(hangs) * 1.125), (float) (Math.cos(hangs) * 1.125 - Creeper.HALF - now.rest()), 0);
				now.turned().transform(at);
				add(powder, now.middle().add(at.x, at.y, at.z), random.nextGaussian() * 0.02, -0.05, random.nextGaussian() * 0.02);
				if (random.nextInt(3) == 0) {
					add(ParticleTypes.SMOKE, Creeper.point(now, 0.31, true), 0, 0.01, 0);
				}
			});
		}
		Vec3 neck = Creeper.point(creeper(RIP), 0.31, false);
		for (int i = 0; i < 3; i++) {
			cast.add(new Thrown(new ItemStack(Items.GUNPOWDER), RIP + 0.03 * i, neck, new Vec3(random.nextGaussian() * 0.06, 0.12 + 0.05 * i, 0.05 + random.nextGaussian() * 0.05)));
		}
	}
}
