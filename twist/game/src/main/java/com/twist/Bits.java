package com.twist;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.DoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** Small things made of little boxes: chess men, a knight and a "!!" that circle somebody's head, a cup. Where each of them is is a function of the time. */
final class Bits {
	/** From one corner to the other; colour; whether it shines by itself. */
	record Box(float x0, float y0, float z0, float x1, float y1, float z1, int colour, boolean shines) {
	}

	/** scale 0: it is not there. */
	record Place(Vec3 at, Quaternionf turn, double scale) {
	}

	record Thing(List<Box> boxes, DoubleFunction<@Nullable Place> where) {
	}

	private static @Nullable RenderType plain;
	static final List<Thing> ALL = new CopyOnWriteArrayList<>();

	private Bits() {
	}

	private static RenderType plain() {
		if (plain == null) { // one white point; the colours are those of the corners
			Identifier id = Identifier.fromNamespaceAndPath("twist", "white");
			NativeImage image = new NativeImage(1, 1, false);
			image.setPixel(0, 0, -1);
			Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "white", image));
			plain = RenderType.create("twist_bits", RenderSetup.builder(RenderPipelines.TEXT).withTexture("Sampler0", id).useLightmap().createRenderSetup());
		}
		return plain;
	}

	static void add(List<Box> boxes, DoubleFunction<@Nullable Place> where) {
		ALL.add(new Thing(boxes, where));
	}

	static void draw(SubmitCustomGeometryEvent event) {
		if (ALL.isEmpty() || Eye.now == null) {
			return;
		}
		double t = Cast.now;
		Vec3 eye = event.getLevelRenderState().cameraRenderState.pos;
		var level = Minecraft.getInstance().level;
		record Now(Thing thing, Place place, int light) {
		}
		List<Now> now = new ArrayList<>();
		for (Thing thing : ALL) {
			Place p = thing.where.apply(t);
			if (p != null && p.scale > 0) {
				now.add(new Now(thing, p, light(level, BlockPos.containing(p.at.add(0, 0.25, 0)))));
			}
		}
		PoseStack pose = event.getPoseStack();
		event.getSubmitNodeCollector().submitCustomGeometry(pose, plain(), (at, to) -> {
			for (Now n : now) {
				Vec3 o = n.place.at.subtract(eye);
				for (Box b : n.thing.boxes) {
					box(at, to, b, o, n.place, n.light);
				}
			}
		});
	}

	private static int light(net.minecraft.world.level.Level level, BlockPos at) {
		if (level.getBlockState(at).canOcclude()) { // its tip is in the ceiling
			at = at.below();
		}
		return net.minecraft.util.LightCoordsUtil.pack(level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, at), level.getBrightness(net.minecraft.world.level.LightLayer.SKY, at));
	}

	private static final int[][] SIDES = {{0, 1, 0}, {0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}};
	/** The corners of each side, as one sees them from outside, against the clock. */
	private static final int[][][] CORNERS = {
			{{0, 1, 0}, {0, 1, 1}, {1, 1, 1}, {1, 1, 0}}, {{0, 0, 1}, {0, 0, 0}, {1, 0, 0}, {1, 0, 1}},
			{{1, 0, 0}, {1, 1, 0}, {1, 1, 1}, {1, 0, 1}}, {{0, 0, 1}, {0, 1, 1}, {0, 1, 0}, {0, 0, 0}},
			{{1, 0, 1}, {1, 1, 1}, {0, 1, 1}, {0, 0, 1}}, {{0, 0, 0}, {0, 1, 0}, {1, 1, 0}, {1, 0, 0}}};

	private static void box(PoseStack.Pose at, VertexConsumer to, Box b, Vec3 o, Place p, int light) {
		Vector3f v = new Vector3f();
		for (int s = 0; s < 6; s++) {
			v.set(SIDES[s][0], SIDES[s][1], SIDES[s][2]).rotate(p.turn);
			float bright = b.shines ? 1 : v.x * v.x * 0.64f + v.z * v.z * 0.82f + v.y * v.y * (v.y > 0 ? 1 : 0.52f);
			int c = 0xFF000000 | (int) ((b.colour >> 16 & 255) * bright) << 16 | (int) ((b.colour >> 8 & 255) * bright) << 8 | (int) ((b.colour & 255) * bright);
			for (int[] k : CORNERS[s]) {
				v.set(k[0] == 0 ? b.x0 : b.x1, k[1] == 0 ? b.y0 : b.y1, k[2] == 0 ? b.z0 : b.z1).mul((float) p.scale).rotate(p.turn);
				to.addVertex(at, (float) (o.x + v.x), (float) (o.y + v.y), (float) (o.z + v.z)).setColor(c).setUv(.5f, .5f).setLight(b.shines ? 15728880 : light);
			}
		}
	}

	// ---- what there is

	private static int grain(Random random, int colour, double much) {
		double k = 1 + much * random.nextGaussian();
		int r = (int) Math.clamp((colour >> 16 & 255) * k, 0, 255), g = (int) Math.clamp((colour >> 8 & 255) * k, 0, 255), b = (int) Math.clamp((colour & 255) * k, 0, 255);
		return r << 16 | g << 8 | b;
	}

	static Box box(double x, double y, double z, double wide, double high, double deep, int colour) {
		return new Box((float) (x - wide / 2), (float) y, (float) (z - deep / 2), (float) (x + wide / 2), (float) (y + high), (float) (z + deep / 2), colour, false);
	}

	/** A chess man, about 0.2 to 0.4 high; it stands on y = 0. */
	static List<Box> man(char kind, int colour) {
		List<Box> all = new ArrayList<>();
		Random random = new Random(kind);
		double[][] steps = switch (kind) { // how wide, how high
			case 'p' -> new double[][] {{.11, .03}, {.085, .02}, {.05, .06}, {.075, .015}, {.07, .06}};
			case 'r' -> new double[][] {{.12, .035}, {.095, .02}, {.07, .1}, {.1, .03}};
			case 'b' -> new double[][] {{.12, .035}, {.09, .02}, {.055, .11}, {.085, .015}, {.07, .06}, {.035, .03}};
			case 'n' -> new double[][] {{.12, .035}, {.09, .02}, {.07, .05}};
			case 'q' -> new double[][] {{.13, .035}, {.1, .025}, {.06, .16}, {.1, .02}, {.085, .035}, {.11, .03}, {.04, .03}};
			default -> new double[][] {{.13, .035}, {.1, .025}, {.065, .17}, {.1, .02}, {.085, .06}, {.11, .02}};
		};
		double y = 0;
		for (double[] s : steps) {
			all.add(box(0, y, 0, s[0], s[1], s[0], grain(random, colour, .04)));
			y += s[1];
		}
		if (kind == 'r') {
			for (int i = 0; i < 4; i++) {
				all.add(box(i % 2 * .07 - .035, y, i / 2 * .07 - .035, .034, .03, .034, grain(random, colour, .04)));
			}
		} else if (kind == 'k') {
			all.add(box(0, y, 0, .026, .075, .026, colour));
			all.add(box(0, y + .03, 0, .07, .024, .026, colour));
		} else if (kind == 'n') {
			all.add(box(0, y, .012, .06, .1, .075, grain(random, colour, .04)));
			all.add(box(0, y + .07, -.03, .05, .05, .1, grain(random, colour, .04)));
			all.add(box(0, y + .12, .02, .045, .03, .03, grain(random, colour, .04)));
		}
		return all;
	}

	/** Cut out of a plate, each letter one little cube; the middle is at 0, 0, 0 and it looks towards -z... both sides are the same. */
	private static List<Box> plate(String[] rows, double size, double deep, java.util.function.IntUnaryOperator colours, boolean shines) {
		List<Box> all = new ArrayList<>();
		Random random = new Random(3);
		for (int y = 0; y < rows.length; y++) {
			for (int x = 0; x < rows[y].length(); x++) {
				char c = rows[y].charAt(x);
				if (c == '.') {
					continue;
				}
				double d = c == '#' || c == 'd' ? deep * .8 : deep, a = (x - rows[y].length() / 2.0) * size, b = (rows.length / 2.0 - y - 1) * size;
				all.add(new Box((float) a, (float) b, (float) (-d / 2), (float) (a + size), (float) (b + size), (float) (d / 2), grain(random, colours.applyAsInt(c), .012), shines));
			}
		}
		return all;
	}

	private static final String[] KNIGHT = {
			".....##.##......",
			"....#oo#oo#.....",
			"....#ooooo###...",
			"...#oooooooo##..",
			"..#oooxxooooo#..",
			".#ooooxxoooooo#.",
			"#oooooooooooo##.",
			"#oooooooooooooo#",
			"#oo#ooo##oooooo#",
			".#####ss#ooooo##",
			".....#s#oooooso#",
			"....#so#ooooosso",
			"...#soooooooosso",
			"..#sooooooooosso",
			"..##############",
			".#oooooooooooss#",
			".#oooooooooooss#",
			".###############"};

	static List<Box> knight() {
		return plate(KNIGHT, .036, .15, c -> c == '#' ? 0x4A4C52 : c == 'x' ? 0x2A2B30 : c == 's' ? 0xD6D8DE : 0xFCFCFA, false);
	}

	private static final String[] BRILLIANT = {
			".....ddddd.....",
			"...ddttttddd...",
			"..dttttttttdd..",
			".dttwwttwwttdd.",
			".dttwwttwwtttd.",
			"dtttwwttwwtttdd",
			"dtttwwttwwttttd",
			"dtttwwttwwttttd",
			"dtttwwttwwttttd",
			"dttttttttttttdd",
			".dttwwttwwtttd.",
			".dttwwttwwttdd.",
			"..dttttttttdd..",
			"...ddttttddd...",
			".....ddddd....."};

	static List<Box> brilliant() {
		return plate(BRILLIANT, .036, .1, c -> c == 'd' ? 0x0E9FA0 : c == 'w' ? 0xFFFFFF : 0x1BC4BE, false);
	}

	/** On the head of the green one: two thin stalks, outwards, with a ball on each, and his hair, combed up. 0, 0, 0: the top of his head. */
	static List<Box> feelers() {
		List<Box> all = new ArrayList<>();
		for (int side = -1; side <= 1; side += 2) {
			for (int i = 0; i < 9; i++) {
				all.add(box(side * (.12 + .021 * i), -.03 + .034 * i, 0, .024, .04, .024, i % 2 == 0 ? 0xA98A58 : 0x9A7C4C));
			}
			all.add(box(side * .315, .27, 0, .062, .062, .062, 0xE08A3C));
		}
		Random random = new Random(5);
		double[] up = {.03, .07, .10, .12, .115, .09, .06, .025};
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) { // highest over the brow
				double high = up[x] * (1 - .085 * z) + .02 * random.nextDouble();
				all.add(box((x - 3.5) * .062, 0, (z - 3.5) * .062, .062, high, .062, grain(random, 0x5B402C, .09)));
			}
		}
		return all;
	}

	private static final String[] SMALL = { // seen from before: a great head, black eyes, hardly a neck
			"...ggggggg...",
			"..ggggggggg..",
			".ggghhhhgggg.",
			".gghhhhhhggg.",
			".ggggggggggg.",
			".kkgggggggkk.",
			".kkkkgggkkkk.",
			"..kkkkgkkkk..",
			"..gkkkgkkkg..",
			"...ggggggg...",
			"....gsgsg....",
			"....ggggg....",
			".....mmm.....",
			".....ggg.....",
			".....ggg.....",
			"....ggggg....",
			"..ggggggggg..",
			".ggggggggggg.",
			".gg.ggggg.gg.",
			".gg.ggggg.gg.",
			".gg.ggggg.gg.",
			".gg.ggggg.gg."};

	static List<Box> small() {
		return plate(SMALL, .0285, .2, c -> c == 'k' ? 0x0B0D0A : c == 'h' ? 0xA9B87A : c == 's' ? 0x5E6B3E : c == 'm' ? 0x4A5530 : 0x8C9A62, false);
	}

	/** Of silver, with a dome of glass and lamps around it. */
	static List<Box> saucer() {
		List<Box> all = new ArrayList<>();
		double[][] steps = {{-.10, .34, .05}, {-.05, .62, .05}, {0, .84, .05}, {.05, .58, .05}, {.10, .32, .06}, {.16, .22, .06}};
		int[] colours = {0x7C858F, 0x98A1AB, 0xC4CBD3, 0xAAB3BC, 0x8FD3DC, 0xB4E6EC};
		for (int k = 0; k < steps.length; k++) { // three boxes across each other are round enough
			double w = steps[k][1];
			for (double[] q : new double[][] {{1, .42}, {.92, .7}, {.7, .92}, {.42, 1}}) {
				all.add(box(0, steps[k][0], 0, w * q[0], steps[k][2], w * q[1], colours[k]));
			}
		}
		for (int i = 0; i < 8; i++) {
			double a = i * Math.PI / 4;
			Box b = box(Math.cos(a) * .4, .015, Math.sin(a) * .4, .05, .03, .05, i % 2 == 0 ? 0x7CFF8A : 0xFFF2A0);
			all.add(new Box(b.x0(), b.y0(), b.z0(), b.x1(), b.y1(), b.z1(), b.colour(), true));
		}
		return all;
	}

	/** Of paper, brown, with a lid. */
	static List<Box> cup() {
		List<Box> all = new ArrayList<>();
		all.add(box(0, 0, 0, .085, .05, .085, 0xEDE8DF));
		all.add(box(0, .05, 0, .095, .05, .095, 0x8A5B36));
		all.add(box(0, .1, 0, .1, .035, .1, 0xF2EEE6));
		all.add(box(0, .135, 0, .11, .016, .11, 0xFFFFFF));
		return all;
	}
}
