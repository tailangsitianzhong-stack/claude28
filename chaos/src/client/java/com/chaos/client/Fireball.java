package com.chaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** A blast out of cubes: white, yellow, red, and at last a black cloud; and the ground it throws about. */
public final class Fireball implements Prop {
	private static final String[] GROUND = {"dirt", "dirt", "grass_block_side", "oak_planks", "cobblestone", "oak_log", "dirt_path_top"};

	private final float from;
	private final Vec3 at;
	private final double wide;
	private final int cubes;
	private final int pieces;
	private final float lasts;
	private final long seed;
	/** How big its cubes are, next to those of a small one. */
	private final float grain;

	/** How far it reaches in blocks, and how many seconds its smoke stays. */
	public Fireball(float from, Vec3 at, double wide, int cubes, int pieces, float lasts, long seed) {
		this(from, at, wide, cubes, pieces, lasts, seed, 1);
	}

	public Fireball(float from, Vec3 at, double wide, int cubes, int pieces, float lasts, long seed, float grain) {
		this.grain = grain;
		this.from = from;
		this.at = at;
		this.wide = wide;
		this.cubes = cubes;
		this.pieces = pieces;
		this.lasts = lasts;
		this.seed = seed;
	}

	/** The colour of what is that old: 0 white hot, 1 smoke as grey as that. */
	static int burns(float age, float grey) {
		float[][] steps = {{1, 1, 0.85f}, {1, 0.85f, 0.3f}, {1, 0.5f, 0.08f}, {0.75f, 0.2f, 0.05f}, {grey * 0.7f, grey * 0.62f, grey * 0.6f}, {grey, grey, grey}};
		float at = Math.clamp(age, 0, 1) * (steps.length - 1);
		int i = Math.min(steps.length - 2, (int) at);
		int color = 0xff;
		for (int c = 0; c < 3; c++) {
			color = color << 8 | (int) (255 * Mth.lerp(at - i, steps[i][c], steps[i + 1][c]));
		}
		return color;
	}

	@Override
	public void submit(PoseStack poses, SubmitNodeCollector nodes, Vec3 eye, float seconds) {
		float age = seconds - from;
		if (age < 0 || age > lasts + 1) {
			return;
		}
		nodes.submitCustomGeometry(poses, RenderTypes.entityCutout(Box.pattern("white_concrete_powder")), (pose, buffer) -> {
			Random random = new Random(11 + seed);
			for (int i = 0; i < cubes; i++) {
				double turned = random.nextDouble() * Math.PI * 2;
				double up = random.nextDouble();
				double far = Math.cbrt(random.nextDouble());
				float life = i % 3 == 0 ? lasts * (0.45f + 0.55f * random.nextFloat()) : 1.0f + 1.1f * random.nextFloat();
				float big = grain * (float) wide * (0.10f + 0.13f * random.nextFloat());
				float grey = 0.16f + 0.26f * random.nextFloat();
				float late = 0.12f * random.nextFloat();
				float t = age - late;
				if (t < 0 || t > life) {
					continue;
				}
				double flat = Math.sqrt(1 - up * up);
				double out = wide * far * (1 - Math.exp(-t * 5.5)) * (1 + 0.05 * t);
				Vec3 place = at.add(Math.cos(turned) * flat * out, up * out * 0.95 + t * 0.9, Math.sin(turned) * flat * out);
				float size = big * Math.min(1, 0.35f + t * 5) * (float) Math.pow(1 - t / life, 0.6);
				float heat = Math.min(1, t / (0.95f + (float) (1 - far) * 1.1f));
				Machine.cube(pose, buffer, place.subtract(eye), size, burns(heat, grey), heat < 0.75f ? LightCoordsUtil.FULL_BRIGHT : LightCoordsUtil.pack(0, 15));
			}
		});
		for (int kind = 0; kind < GROUND.length; kind++) {
			int which = kind;
			nodes.submitCustomGeometry(poses, RenderTypes.entityCutout(Box.pattern(GROUND[kind])), (pose, buffer) -> {
				Random random = new Random(100 + which + seed * 50);
				for (int i = which; i < pieces; i += GROUND.length) {
					double turned = random.nextDouble() * Math.PI * 2;
					double fast = wide * (0.35 + 0.9 * random.nextDouble());
					double up = wide * (0.9 + 0.9 * random.nextDouble());
					float size = 0.18f + 0.55f * random.nextFloat() * random.nextFloat();
					double lands = up / 10;
					double t = Math.min(age, lands);
					Vec3 place = at.add(Math.cos(turned) * fast * t, up * t - 10 * t * t, Math.sin(turned) * fast * t);
					int ground = Minecraft.getInstance().level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(place.x), Mth.floor(place.z));
					if (age > 0.3f && place.y < ground + size / 2 || age >= lands) {
						place = new Vec3(place.x, ground + size / 2, place.z);
					}
					Machine.cube(pose, buffer, place.subtract(eye), size, 0xffd8d8d8, LightCoordsUtil.pack(0, 15));
				}
			});
		}
	}
}
