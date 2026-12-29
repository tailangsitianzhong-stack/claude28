package com.dreamhouse.client;

import com.dreamhouse.Terrain;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** All of it, through the eyes of the one who goes to dig. */
final class Play extends Scene {
	/** How wide an upright picture is from top to bottom; from side to side it is far less than on a wide one. */
	private static final float TALL = 86;
	static final float DARK = 8.5f;
	static final float END = 34.6f;
	/** The pickaxe falls out of the hand. */
	private static final float DROPS = 12;
	/** The chicken is down, and flaps; and once more. */
	private static final float LANDS = 21;
	private static final float AGAIN = 30.4f;
	/** The house creaks, falls, and lies. */
	private static final float CREAKS = 21.95f;
	private static final float FALLS = 22.95f;
	private static final float[] TILT = new float[60];
	private static final float LIES;
	/** One presses the key to see oneself: from behind, from before. */
	private static final float BEHIND = 32.85f;
	private static final float BEFORE = 33;
	private static final double Y = Terrain.GROUND;

	static {
		double tilt = Math.toRadians(5);
		double fast = Math.toRadians(5);
		int i = 0;
		for (; i < TILT.length && tilt < Math.PI / 2; i++) {
			TILT[i] = (float) Math.toDegrees(tilt);
			for (int k = 0; k < 50; k++) {
				fast += 3.1 * Math.sin(tilt) * 0.001;
				tilt += fast * 0.001;
			}
		}
		LIES = FALLS + (i - 1) * 0.05f + 0.02f;
		for (; i < TILT.length; i++) {
			TILT[i] = 90;
		}
	}

	private final Gamer me;
	private final Gamer friend;
	private final Gamer back;
	private final Gamer host;
	private final Chicken chicken;
	private final List<double[]> jolts = new ArrayList<>();

	Play() {
		super(0, 0, END);
		// out at the field, face to face; both hit the button as fast as they can
		me = new Gamer(-0.5, DARK, 27.6, -2.1, 91, 4, 21).slot(-1, 4)
				.spam(-0.22, 2.1, 5.8).sneak(0.92, 1.1, 1.26, 1.43, 1.6, 1.78)
				// takes the pickaxe and off to the cave
				.slot(2.24, 0).look(2.34, 0.3, 32, 104.2, 3.5).look(2.56, 0.32, 36, 104.4, -5.1)
				.go(2.46, 3.62, 1, 0)
				// one more time
				.look(3.5, 0.42, 25.9, 104.1, -2.7).spam(3.94, 5.06, 5.4).sneak(4.46, 4.64, 4.8, 4.97)
				.look(5.16, 0.27, 33, 104, -9).look(5.38, 0.28, 37, 104.3, -5)
				.go(5.3, DARK, 1, 0).sprint(5.45, DARK)
				.look(6.12, 0.35, 39.8, 104.3, -2.4).look(6.62, 0.38, 41, 104.2, 1.5).look(7.15, 0.4, 42, 104, 7).look(7.8, 0.4, 43.4, 103.9, 11)
				.watch(0.15, 2.2, 24.1, 104.4, -1.9).watch(4.2, 5.05, 25.9, 104.1, -2.7)
				.fidget(0, DARK);
		friend = new Gamer(-0.5, DARK, 24.1, -1.9, -92, 0, 5)
				.spam(-0.4, 2.3, 5.4).sneak(0.42, 0.6, 0.76, 0.92, 1.8, 1.97, 2.12, 2.28)
				.go(2.7, 3.2, 1, 0).jump(3.3, 3.95, 4.7).spam(2.8, 3.3, 5).spam(3.7, 5.5, 5.2)
				.look(6, 0.35, 15, 104, 3).go(6.2, DARK, 1, 0).sprint(6.4, DARK);
		friend.watch(0.1, 5.8, me);

		// down from the roof, right to the feet of the two; at the crash up on what has fallen
		chicken = new Chicken(
				new double[] {18.1, 4.6, Y + 13.4, 1.6, -80, 1, 0}, new double[] {19, 6.6, Y + 9.6, 1.5, -70, 1, 5}, new double[] {20, 8.9, Y + 4.6, 0.3, -110, 1, 8},
				new double[] {20.75, 10.3, Y + 0.9, 0.45, -95, 1, 5}, new double[] {LANDS, 10.55, Y, 0.5, -90, 0.7, 0}, new double[] {LANDS + 0.18, 10.55, Y, 0.5, -90, 0, 0},
				new double[] {LANDS + 0.4, 10.55, Y, 0.5, -90, 0, 20}, new double[] {LANDS + 0.5, 10.55, Y, 0.5, -90, 1, -20}, new double[] {LANDS + 0.65, 10.55, Y + 0.16, 0.5, -90, 1, -25},
				new double[] {LANDS + 0.85, 10.55, Y, 0.5, -90, 1, -20}, new double[] {LANDS + 0.97, 10.55, Y, 0.5, -90, 0, 0}, new double[] {LIES, 10.55, Y, 0.5, -90, 0, 0},
				new double[] {LIES + 0.1, 10.5, Y + 0.3, 0.55, -90, 1, 0}, new double[] {LIES + 0.4, 9.5, Y + 1.8, 1.3, 60, 1, 0}, new double[] {LIES + 0.75, 8.5, Y + 1, 1.75, 40, 1, 0},
				new double[] {LIES + 0.9, 8.4, Y + 1, 1.8, 20, 0, 0}, new double[] {LIES + 2.2, 8.4, Y + 1, 1.8, -20, 0, 0}, new double[] {LIES + 2.5, 8.4, Y + 1, 1.8, -20, 0, 50}, new double[] {LIES + 3.1, 8.4, Y + 1, 1.8, -20, 0, 50},
				new double[] {LIES + 3.3, 8.4, Y + 1, 1.8, -35, 0, 0}, new double[] {AGAIN - 0.1, 8.4, Y + 1, 1.8, -60, 0, 0}, new double[] {AGAIN, 8.4, Y + 1, 1.8, -60, 1, -20},
				new double[] {AGAIN + 0.18, 8.4, Y + 1.16, 1.8, -60, 1, -25}, new double[] {AGAIN + 0.4, 8.4, Y + 1, 1.8, -60, 1, -20}, new double[] {AGAIN + 0.52, 8.4, Y + 1, 1.8, -60, 0, 0});

		// out of the dark again, much later
		back = new Gamer(DARK, END, 41.6, 3, 172, 3, 33)
				.run(8.6, 40.1, -2.5, false).run(8.6, 35.3, -5.25, false)
				.look(8.75, 0.35, 39.4, 104.5, -4).look(9.35, 0.42, 25, 105, -4.6).look(9.95, 0.42, 1, 107, 0.5)
				// all the way up
				.look(10.95, 1.0, 1, 129, 0.5).slot(DROPS, 16).spam(DROPS, DROPS + 0.04, 1).look(12.35, 0.45, 2, 111, 0.5)
				.jump(12.55, 13.05).look(12.95, 0.35, 5.5, 104.8, 0.5)
				.run(13.3, 24, -3.2, true).run(13.3, 11.5, 1.1, true).look(13.55, 0.5, 1, 113, 0.5).look(14.6, 0.5, 1, 108, 0.5)
				.look(15.9, 0.4, 11.5, 104.35, -0.1).look(16.4, 0.26, 11.5, 104.35, -0.1).watch(16.7, 17.55, 11.5, 104.35, -0.1).sneak(16.95, 17.1, 17.24, 17.4, 17.52, 17.68)
				.look(17.72, 0.45, 0, 118, 0.5).track(18.3, LANDS + 0.75, chicken::where)
				.look(LANDS + 1.15, 0.32, 0, 121, 0.5).track(FALLS + 0.3, LIES - 0.25, Play::window).sneak(LIES - 0.85, LIES + 1)
				// where are we; what is that
				.look(LIES + 0.22, 0.42, 8.6, 103.9, 1.3).look(LIES + 0.95, 0.4, 10.2, 103.6, -0.6).look(LIES + 1.4, 0.5, -10, 104.7, 0.1)
				// and who has built that
				.look(28.1, 0.95, 11.5, 104.45, -0.1).look(29.75, 0.42, -10, 104.2, 0.75).look(32.4, 0.38, -4, 108, 0.9);
		back.fidget(8.6, 26.6).fidget(29.7, END);
		host = new Gamer(DARK, END, 6.2, 0.6, -90, 0, 12)
				.spam(10.3, 13.5, 5.2).jump(10.9, 11.5, 12.6, 13.1).sneak(12, 12.15, 12.28, 12.42).run(13.9, 11.5, -0.1, false)
				.watch(13.5, 17.5, back).sneak(16.55, 16.7, 16.83, 17, 17.13, 17.3)
				.look(17.85, 0.4, 0, 117, -0.1).track(18.5, LANDS + 0.5, chicken::where)
				.look(LANDS + 1.3, 0.35, 0, 121, 0).track(FALLS + 0.5, LIES - 0.3, Play::window).sneak(LIES - 0.75, LIES + 1.3)
				.look(LIES + 0.8, 0.4, 5, 104, -0.6).look(LIES + 2.2, 0.4, -10, 104.6, 0)
				// caught; looks away, slowly
				.look(28.75, 0.3, back).look(29.3, 0.35, 4, 104.9, -5).look(30.6, 0.3, chicken.where(AGAIN).x, 104.4, 1.8).look(31.3, 0.3, -10, 104, 0)
				.look(33.5, 0.35, back).sneak(33.85, 34.02, 34.16, END);
	}

	/** How far over the front of the house is, in degrees. */
	private static float tilt(float t) {
		if (t < FALLS) {
			// it gives way, holds, gives way, holds
			float shiver = t < CREAKS ? 0 : (float) (Math.sin(t * 47) * 0.12 * Math.exp(-((t - CREAKS) % 0.5) * 7));
			return 1.4f * Shot.smooth(CREAKS, CREAKS + 0.14f, t) + 1.6f * Shot.smooth(CREAKS + 0.5f, CREAKS + 0.66f, t) + 2 * Shot.smooth(CREAKS + 0.72f, FALLS + 0.02f, t) + shiver;
		}
		float at = (t - FALLS) * 20;
		int i = Math.min((int) at, TILT.length - 2);
		return TILT[i] + (TILT[i + 1] - TILT[i]) * Math.min(1, at - i);
	}

	/** Where the window is by then that will save them. */
	private static Vec3 window(float t) {
		double over = Math.toRadians(tilt(t));
		return new Vec3(11.5 * Math.sin(over), Y + 11.5 * Math.cos(over), 1.05);
	}

	private void jolt(double when, double much) {
		jolts.add(new double[] {when, much});
	}

	private static ItemStack of(ItemLike what, int many) {
		return new ItemStack(what.asItem(), many);
	}

	private static List<ItemStack> hotbar(ItemStack... what) {
		List<ItemStack> all = new ArrayList<>(List.of(what));
		while (all.size() < 9) {
			all.add(ItemStack.EMPTY);
		}
		return all;
	}

	private List<ItemStack> out;
	private List<ItemStack> home;

	private Gamer.Now now(float t) {
		return (t < DARK ? me : back).at(t);
	}

	/** What one carries. */
	private List<ItemStack> hotbar(float t) {
		if (out == null) {
			out = hotbar(of(Items.IRON_PICKAXE, 1), of(Items.STONE_SHOVEL, 1), of(Items.TORCH, 24), of(Items.BREAD, 6));
			home = hotbar(of(Items.IRON_PICKAXE, 1), of(Items.STONE_SHOVEL, 1), of(Items.TORCH, 3), of(Items.BREAD, 1), of(Items.COBBLESTONE, 64), of(Items.COAL, 41), of(Items.RAW_IRON, 29), of(Items.DIAMOND, 5));
		}
		if (t < DARK) {
			return out;
		}
		if (t < DROPS) {
			return home;
		}
		List<ItemStack> left = new ArrayList<>(home);
		left.set(0, ItemStack.EMPTY);
		return left;
	}

	@Override
	Gamer.Now eyes(float t) {
		return t < BEHIND ? now(t) : null;
	}

	@Override
	ItemStack holds(float t) {
		Gamer.Now now = now(t);
		return now.shown() >= 16 ? ItemStack.EMPTY : (t < DARK ? hotbar(t) : home).get(now.shown());
	}

	@Override
	void screen(float t, GuiGraphicsExtractor graphics) {
		int black = (int) (255 * Math.min(Shot.smooth(DARK - 0.5f, DARK - 0.12f, t), 1 - Shot.smooth(DARK + 0.12f, DARK + 0.5f, t)));
		if (black > 0) {
			graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), black << 24);
		}
		boolean later = t >= DARK;
		Hud.draw(graphics, hotbar(t), now(t).slot() % 16, 2, 20, later ? 15 : 19, later ? 0.82 : 0.36, t < BEHIND);
	}

	/** Some have a key with which they look closer. */
	private static float closer(float t, boolean upright) {
		return 1 - 0.42f * (Shot.smooth(LIES + 2, LIES + 2.2f, t) - Shot.smooth(27.85f, 28, t)) - (upright ? 0.36f : 0.5f) * (Shot.smooth(AGAIN + 0.45f, AGAIN + 0.62f, t) - Shot.smooth(32.3f, 32.45f, t));
	}

	@Override
	Shot shot(float t, boolean upright) {
		Gamer.Now now = now(t);
		double jolt = 0;
		for (double[] one : jolts) {
			double ago = t - one[0];
			jolt += ago < 0 || ago > 1.2 ? 0 : one[1] * Math.exp(-ago * 5);
		}
		float yaw = now.yaw() + (float) (Math.sin(t * 71) * jolt);
		float pitch = now.pitch() + (float) (Math.sin(t * 83 + 1) * jolt);
		float fov = (upright ? TALL : 70) * now.lens() * closer(t, upright);
		Vec3 eye = now.eyes();
		if (t >= BEHIND) {
			Vec3 looks = Vec3.directionFromRotation(pitch, yaw);
			// not into the boards
			double far = looks.y > 0.05 ? Math.min(4, (eye.y - Y - 1.2) / looks.y) : 4;
			return t < BEFORE ? new Shot(eye.subtract(looks.scale(far)), yaw, pitch, 0, fov) : new Shot(eye.add(looks.scale(4)), yaw + 180, -pitch, 0, fov);
		}
		return new Shot(eye, yaw, pitch, (float) (Math.sin(t * 65) * jolt * 0.6), fov);
	}

	private static void blocks(BlockState what, Vec3 at, int many, double wide, double up, java.util.Random random) {
		for (int i = 0; i < many; i++) {
			add(new BlockParticleOption(ParticleTypes.BLOCK, what), at.add(random.nextGaussian() * wide, random.nextGaussian() * wide * 0.5, random.nextGaussian() * wide), random.nextGaussian() * 0.1, up * random.nextDouble(), random.nextGaussian() * 0.1);
		}
	}

	private void feathers(double x, double y, double z, double aside) {
		for (int i = 0; i < 7; i++) {
			add(new ItemParticleOption(ParticleTypes.ITEM, Items.FEATHER), v(x + random.nextGaussian() * 0.25, y + 0.4, z + random.nextGaussian() * 0.25), random.nextGaussian() * 0.09, 0.12 + random.nextDouble() * 0.08, aside + random.nextGaussian() * (aside > 0 ? 0.04 : 0.09));
		}
		for (int i = 0; i < 5; i++) {
			add(ParticleTypes.POOF, v(x, y + 0.2, z), random.nextGaussian() * 0.06, 0.01, aside + random.nextGaussian() * (aside > 0 ? 0.03 : 0.06));
		}
	}

	@Override
	void play(List<Role> cast) {
		jolts.clear();
		cue(0, () -> {
			// what grows right in the way into the cave would fill the picture
			for (BlockPos pos : BlockPos.betweenClosed(36, Terrain.GROUND, -5, 41, Terrain.GROUND + 1, 1)) {
				if (Terrain.state(pos.getX(), pos.getY(), pos.getZ()).getBlock() instanceof VegetationBlock) {
					Changes.set(pos.immutable(), Blocks.AIR.defaultBlockState(), false);
				}
			}
		});
		ItemStack planks = of(Items.OAK_PLANKS, 40);
		cast.add(new Friend(Friend.STEVE, friend, t -> planks).there(t -> t < DARK));
		cast.add(new Friend(Friend.STEVE, host, t -> ItemStack.EMPTY).there(t -> t >= DARK));
		cast.add(new Friend(Friend.MINER, back, t -> ItemStack.EMPTY).helmet(of(Items.IRON_HELMET, 1)).there(t -> t >= BEHIND));
		cast.add(chicken);
		Gamer.Now lets = back.at(DROPS);
		cast.add(new Thrown(of(Items.IRON_PICKAXE, 1), DROPS, lets.eyes().add(0, -0.3, 0), Vec3.directionFromRotation(lets.pitch(), lets.yaw()).scale(0.22).add(0, 0.06, 0)));

		// while it is dark
		cue(DARK - 0.1, () -> {
			for (String part : new String[] {"after", "garden", "props", "hut", "front"}) {
				Terrain.built(part).forEach((pos, state) -> Changes.set(pos, state, false));
			}
		});

		// the house
		Function<Float, Vec3> eye = t -> shot(t, false).eye();
		BiConsumer<Float, PoseStack> over = (t, poses) -> {
			poses.translate(0, 0.02 * Shot.smooth(LIES - 0.1f, LIES, t), 0);
			poses.mulPose(Axis.ZP.rotationDegrees(-tilt(t)));
		};
		Vec3 foot = v(0, Y, 0);
		Slab front = new Slab(foot, eye, over);
		Slab panes = new Slab(foot, eye, over).until(LIES - 0.09);
		cast.add(front);
		cast.add(panes);
		cue(CREAKS - 0.1, () -> {
			List<BlockPos> walls = new ArrayList<>();
			List<BlockPos> glass = new ArrayList<>();
			for (BlockPos pos : Terrain.built("front").keySet()) {
				(pos.getY() >= Y + 10 && pos.getY() <= Y + 12 && Math.abs(pos.getZ()) <= 1 && pos.getX() == 0 ? glass : walls).add(pos);
			}
			front.take(walls);
			panes.take(glass);
		});
		cue(CREAKS - 0.05, () -> Terrain.built("front").keySet().forEach(pos -> Changes.set(pos, Blocks.AIR.defaultBlockState(), false)));
		for (double when : new double[] {CREAKS, CREAKS + 0.5, CREAKS + 0.75}) {
			jolt(when, 0.35);
			cue(when, () -> {
				for (int i = 0; i < 26; i++) {
					blocks(i % 2 == 0 ? Blocks.OAK_PLANKS.defaultBlockState() : Blocks.QUARTZ_BLOCK.defaultBlockState(), v(1.6 + random.nextDouble(), Y + 4 + random.nextDouble() * 20, random.nextDouble() * 32 - 16), 4, 0.3, 0, random);
				}
			});
		}
		feather(LANDS + 0.5, 10.55, Y, 0.5, 0);
		// to the side, so that one sees what happens behind
		feather(AGAIN, 8.4, Y + 1, 1.8, 0.14);

		// the glass breaks over their heads
		cue(LIES - 0.1, () -> blocks(Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState(), v(11.5, Y + 2, 0.5), 110, 0.8, 0.12, random));
		jolt(LIES, 2.6);
		cue(LIES, () -> {
			// flat is flat
			for (BlockPos pos : BlockPos.betweenClosed(0, Terrain.GROUND, -18, 28, Terrain.GROUND + 4, 18)) {
				if (pos.getX() < 10 || pos.getX() > 12 || Math.abs(pos.getZ()) > 1) {
					Changes.set(pos.immutable(), Blocks.AIR.defaultBlockState(), false);
				}
			}
			for (int i = 0; i < 260; i++) {
				// out from under all of its edges
				boolean side = i % 2 == 0;
				double x = side ? random.nextDouble() * 28 : 28;
				double z = side ? (i % 4 == 0 ? 18.5 : -17.5) : random.nextDouble() * 36 - 18;
				add(i % 3 == 0 ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.CLOUD, v(x, Y + 0.3 + random.nextDouble(), z), side ? random.nextGaussian() * 0.05 : 0.2 + random.nextDouble() * 0.3, 0.02 + random.nextDouble() * 0.05, side ? Math.signum(z) * (0.15 + random.nextDouble() * 0.3) : random.nextGaussian() * 0.05);
			}
			for (int i = 0; i < 330; i++) {
				// and up around the two
				double turn = random.nextDouble() * Math.PI * 2;
				double far = 1.6 + random.nextDouble() * 3.4;
				add(i % 5 == 0 ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.CLOUD, v(11.5 + Math.cos(turn) * far, Y + 0.9 + random.nextDouble() * 1.4, 0.5 + Math.sin(turn) * far), random.nextGaussian() * 0.08, 0.02 + random.nextDouble() * 0.22, random.nextGaussian() * 0.06);
			}
			for (int i = 0; i < 30; i++) {
				blocks(i % 3 == 0 ? Blocks.QUARTZ_BLOCK.defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState(), v(random.nextDouble() * 27, Y + 1.1, random.nextDouble() * 34 - 17), 5, 0.6, 0.3, random);
			}
		});

		hut(cast, eye);
	}

	private void feather(double when, double x, double y, double z, double aside) {
		cue(when, () -> feathers(x, y, z, aside));
		cue(when + 0.15, () -> feathers(x, y, z, aside));
	}

	/** It is not even a house of dirt: four walls that lean on each other, and a lid. */
	private void hut(List<Role> cast, Function<Float, Vec3> eye) {
		double falls = AGAIN + 0.75;
		Slab[] parts = new Slab[5];
		for (int i = 0; i < 5; i++) {
			int side = i;
			double late = falls + new double[] {0, 0.16, 0.1, 0.24, 0.3}[i];
			// each around its own foot: to us, away, to the left, to the right
			Vec3 foot = i == 0 ? v(-7, Y, 0) : i == 1 ? v(-12, Y, 0) : i == 2 ? v(0, Y, 3) : i == 3 ? v(0, Y, -2) : v(0, Y + 3, 0);
			parts[i] = new Slab(foot, eye, (t, poses) -> {
				double ago = Math.max(0, t - late);
				if (side == 4) {
					poses.translate(0, -Math.min(2.98, 9 * ago * ago), 0);
					return;
				}
				float over = (float) Math.min(90, 4 * Math.min(1, ago * 12) + 170 * ago * ago * (1 + ago));
				poses.translate(0, over >= 90 ? 0.02 : 0, 0);
				poses.mulPose(side < 2 ? Axis.ZP.rotationDegrees(side == 0 ? -over : over) : Axis.XP.rotationDegrees(side == 2 ? over : -over));
			});
			cast.add(parts[i]);
			double lies = late + (i == 4 ? 0.57 : 0.6);
			jolt(lies, 0.12);
			cue(lies, () -> {
				for (int k = 0; k < 16; k++) {
					Vec3 at = side == 4 ? v(-10 + random.nextGaussian() * 2, Y + 0.6, 0.5 + random.nextGaussian() * 2) : foot.add(side == 0 ? 3 : side == 1 ? -3 : -10 + random.nextGaussian() * 2, 0.3, side == 2 ? 3 : side == 3 ? -3 : random.nextGaussian() * 2);
					add(ParticleTypes.POOF, at, random.nextGaussian() * 0.05, 0.03, random.nextGaussian() * 0.05);
				}
				blocks(Blocks.DIRT.defaultBlockState(), side < 2 ? foot.add(side == 0 ? 2 : -2, 0.6, 0.5) : side == 4 ? v(-9.5, Y + 0.8, 0.5) : foot.add(-9.5, 0.6, side == 2 ? 2 : -2), 30, 1, 0.2, random);
			});
		}
		cue(falls - 0.1, () -> {
			List<List<BlockPos>> lists = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
			for (BlockPos pos : Terrain.built("hut").keySet()) {
				int side = pos.getY() >= Y + 3 ? 4 : pos.getX() >= -8 ? 0 : pos.getX() == -12 ? 1 : pos.getZ() == 2 ? 2 : 3;
				lists.get(side).add(pos);
			}
			for (int i = 0; i < 5; i++) {
				parts[i].take(lists.get(i));
			}
		});
		cue(falls - 0.05, () -> Terrain.built("hut").keySet().forEach(pos -> Changes.set(pos, Blocks.AIR.defaultBlockState(), false)));
	}

	@Override
	long day(float t) {
		return t < DARK ? 1500 : 12000 + (long) ((t - DARK) * 8);
	}
}
