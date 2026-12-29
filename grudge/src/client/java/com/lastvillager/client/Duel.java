package com.lastvillager.client;

import java.util.List;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The villager comes for revenge. It does not take long. */
final class Duel extends Scene {
	static final float END = 67;
	private static final float POINTS = 52.3f;
	private static final float YELLS = 53.35f;
	private static final float HEARS = 54.2f;
	private static final float OPENS = 55.6f;
	private static final float CHARGES = 58.1f;
	private static final float LEAPS = 60.75f;
	private static final float SMASH = 61.95f;
	private static final float GONE = SMASH + 1;
	private static final float EATS = 63.7f;
	private static final float SHUTS = 66.45f;
	private static final BlockPos DOOR = new BlockPos(-1273, 76, 2512);
	/** Where it ends for one of them. */
	private static final Vec3 SPOT = new Vec3(-1269.55, 75.94, 2512.4);
	private static final Vec3 STOOD = new Vec3(-1271, 75.94, 2512.5);

	Duel() {
		super(1, Vow.END, END);
		cut(49, at(-1248.9, 83.1, 2514.4, -1249.6, 82.9, 2514.1, -1268, 81.4, 2512, -1268, 81.0, 2512, 56),
				at(-1247.9, 83.7, 2513.3, -1248.5, 83.5, 2513.2, -1268, 80.6, 2511.6, -1268, 80.2, 2511.6, 64));
		cut(51.4, at(-1258.9, 79.5, 2510.6, -1258.6, 79.5, 2510.8, -1255.7, 80.5, 2512.3, -1255.7, 80.6, 2512.3, 50), 62);
		cut(53.0, at(-1257.35, 80.45, 2512.0, -1257.05, 80.5, 2512.05, -1255.6, 80.6, 2512.4, -1255.6, 80.65, 2512.4, 40),
				at(-1257.5, 80.45, 2512.3, -1257.25, 80.5, 2512.35, -1255.6, 80.55, 2512.6, -1255.6, 80.6, 2512.85, 54));
		cut(HEARS, at(-1277.0, 77.75, 2512.7, -1277.2, 77.75, 2512.5, -1280.6, 77.25, 2510.4, -1280.6, 77.3, 2510.4, 46), 54);
		cut(55.4, at(-1253.7, 80.75, 2513.6, -1253.85, 80.75, 2513.5, -1271, 77.3, 2512.0, -1271, 77.3, 2512.0, 36),
				at(-1252.4, 81.35, 2513.1, -1252.55, 81.35, 2513.05, -1271, 77.9, 2511.7, -1271, 77.9, 2511.7, 52));
		cut(57.2, at(-1268.9, 77.5, 2512.0, -1269.1, 77.5, 2512.05, -1271, 77.45, 2512.45, -1271, 77.45, 2512.45, 36), 44);
		cut(58, at(-1259.2, 78.75, 2513.5, -1264.3, 76.9, 2513.5, -1255.5, 80.4, 2512.4, -1260.6, 78.3, 2512.4, 54), 64);
		cut(59.2, at(-1260.6, 76.8, 2517.4, -1266.2, 76.7, 2517.2, -1261.0, 78.3, 2512.4, -1266.9, 77.4, 2512.4, 52), 62);
		cut(60.35, at(-1267.9, 76.75, 2506.9, -1267.9, 76.75, 2506.9, -1270.0, 77.3, 2512.4, -1270.4, 79.9, 2512.4, 66), 78);
		cut(61.4, at(-1270.5, 81.7, 2512.5, -1270.45, 78.9, 2512.5, -1269.62, 77.3, 2512.42, -1269.62, 77.3, 2512.42, 56), 62);
		cut(SMASH, at(-1266.9, 76.7, 2507.4, -1266.9, 76.75, 2507.6, -1270.2, 77.0, 2512.4, -1270.2, 76.9, 2512.4, 54), 64);
		cut(63.2, at(-1266.6, 76.32, 2511.35, -1266.6, 76.32, 2511.35, -1271, 77.05, 2512.35, -1271, 77.05, 2512.35, 54), 64);
	}

	@Override
	long day(float t) {
		return 22350 + (long) ((t - from) * 6); // the full moon is over the house
	}

	private static void light(int x, int y, int z, int level) {
		Changes.set(new BlockPos(x, y, z), Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, level), false);
	}

	private static void door(boolean open) {
		ClientLevel level = Minecraft.getInstance().level;
		for (BlockPos half : new BlockPos[] {DOOR, DOOR.above()}) {
			BlockState state = level.getBlockState(half);
			if (state.getBlock() instanceof DoorBlock) {
				Changes.set(half, state.setValue(DoorBlock.OPEN, open), false);
			}
		}
	}

	private static Function<Float, Pose> armoured(Function<Float, Pose> poses) {
		return t -> {
			Pose pose = poses.apply(t);
			if (pose != null) {
				pose.wears = 15;
			}
			return pose;
		};
	}

	@Override
	void play(List<Role> cast) {
		cue(from, () -> {
			Changes.set(new BlockPos(-1270, 76, 2509), Blocks.AIR.defaultBlockState(), false);
			light(-1252, 83, 2512, 6);
			light(-1258, 81, 2512, 12);
			light(-1263, 79, 2513, 11);
			for (BlockPos pos : BlockPos.betweenClosed(-1272, 76, 2505, -1256, 79, 2518)) {
				BlockState state = Minecraft.getInstance().level.getBlockState(pos);
				if (state.is(Blocks.SHORT_GRASS)) {
					Changes.set(pos.immutable(), Blocks.AIR.defaultBlockState(), false);
				}
			}
		});
		villager(cast);
		steve(cast);
	}

	private void villager(List<Role> cast) {
		Identifier angry = Skins.villager("nitwit", Skins.Face.ANGRY);
		Identifier yell = Skins.villager("nitwit", Skins.Face.YELL);
		Identifier wide = Skins.villager("nitwit", Skins.Face.WIDE);
		ItemStack sword = new ItemStack(Items.IRON_SWORD);
		Track comes = new Track(from, 51.4f, 0, -1248.6, 81, 2512.1).go(50.5, -1252.7, 2512.3).stay(51.4).look(t -> v(-1271, 77.5, 2512));
		Human walks = new Human(comes, 21);
		cast.add(new Person(true, armoured(walks::pose), t -> angry).armour("iron", false).holds(t -> sword));

		Track charge = new Track(51.4f, GONE, 0, -1254.7, 80, 2512.4).go(51.85, -1255.6, 2512.4).stay(CHARGES).go(58.5, -1256.9, 2512.4).go(61.0, -1269.2, 2512.4).go(61.12, SPOT.x, SPOT.z).stay(GONE).facing(90)
				.look(t -> t < 61.28 ? v(-1271, 77.5, 2512.5) : v(STOOD.x + 0.35, height(t) + 1, STOOD.z));
		Human fights = new Human(charge, 22).act(Human.Act.CHOP, 61.06, 0.9);
		Keys points = Keys.line(POINTS - 0.25, 0, POINTS, 1, 54, 1, 57.9, 1, CHARGES + 0.15, 0);
		Keys yells = Keys.line(YELLS - 0.2, 0, YELLS - 0.05, -0.5, YELLS + 0.08, 1, YELLS + 0.7, 1, YELLS + 0.85, 0);
		Keys raised = Keys.line(CHARGES + 0.1, 0, CHARGES + 0.4, 1, 60.7, 1, 60.9, 0);
		Keys cowers = Keys.line(61.42, 0, 61.62, 1, GONE, 1);
		cast.add(new Person(true, armoured(t -> {
			Pose pose = fights.pose(t);
			if (pose == null) {
				return null;
			}
			double point = points.get(t);
			if (point > 0) {
				pose = Pose.between(pose, pose.moved(pose.where()).chest(4, 30, 0).head(0, -30, 0).right(88, 14, 0, 4).left(-14, 20, 0, 34).wrist(88).legs(24, 6, 22, -18, 6, 8), point).onFloor(79);
			}
			double yelling = yells.get(t);
			if (yelling != 0) {
				double shiver = yelling > 0.5 ? Math.sin(t * 75) * 1.6 : 0;
				pose = Pose.between(pose, pose.moved(pose.where()).chest(20 + shiver, 30, 0).head(12 + shiver, -30 + shiver, 0), yelling);
			}
			double raise = raised.get(t);
			if (raise > 0) {
				double bob = 7 * Math.sin(t * 13);
				Pose up = pose.moved(pose.where()).right(158 + bob, 14, 0, 34).wrist(40);
				pose = Pose.between(pose, up, raise);
			}
			double cower = cowers.get(t);
			if (cower > 0) { // now it is clear how this ends
				pose = Pose.between(pose, pose.moved(pose.where()).chest(-12, 0, 0).head(56, 0, 0).right(22, 24, 0, 30).left(26, 26, 0, 36), cower);
			}
			return pose;
		}), t -> t >= YELLS && t < YELLS + 0.75 || t >= 58.3f && t < 61.15f ? yell : t >= 61.28f ? wide : angry).armour("iron", false).holds(t -> t < SMASH ? sword : ItemStack.EMPTY).dies(SMASH));

		cue(GONE, () -> burst(ParticleTypes.POOF, 9, SPOT.add(0, 0.4, 0), 0.3, 0.02));
		Vec3 out = SPOT.add(0, 0.7, 0);
		drop(cast, Items.POPPY, out, 0.085, 0.2, -0.026);
		drop(cast, Items.IRON_SWORD, out, 0.05, 0.22, 0.06);
		drop(cast, Items.IRON_HELMET, out, 0.02, 0.2, -0.07);
		drop(cast, Items.IRON_CHESTPLATE, out, -0.02, 0.24, 0.085);
		drop(cast, Items.IRON_BOOTS, out, 0.03, 0.18, 0.11);
	}

	private static void drop(List<Role> cast, net.minecraft.world.item.Item item, Vec3 at, double x, double up, double z) {
		cast.add(new Drop(new ItemStack(item), GONE, END + 1, at, x, up, z));
	}

	/** How high the player is, whom the wind throws up and who comes down again. */
	private static double height(float t) {
		if (t <= LEAPS || t >= SMASH) {
			return STOOD.y;
		}
		double part = (t - LEAPS) / (SMASH - LEAPS);
		return STOOD.y + 6.2 * 4 * part * (1 - part);
	}

	private void steve(List<Role> cast) {
		ItemStack bread = new ItemStack(Items.BREAD);
		ItemStack wind = new ItemStack(Items.WIND_CHARGE);
		ItemStack mace = new ItemStack(Items.MACE);
		// at home, and there was something outside
		Track bakes = new Track(HEARS, 55.4f, 0, -1280.5, 76, 2510.55).stay(55.4).facing(180).look(t -> t < 54.75 ? v(-1280.5, 76.9, 2509.4) : v(-1273.5, 77.7, 2512.4));
		Human baker = new Human(bakes, 23).free();
		cast.add(new Person(false, armoured(baker::pose), t -> Skins.STEVE).armour("netherite", false).holds(t -> bread));

		Track home = new Track(55.4f, END, 0, -1274.6, 76, 2512.5).stay(55.7).go(56.6, STOOD.x, STOOD.z).stay(65.15).go(66.3, -1274.6, 2512.5).stay(END).facing(-90)
				.look(t -> t < 56.3 ? null : t < 61 ? v(-1258, 79.4 - 1.8 * Shot.smooth(58.3f, 60.4f, t), 2512.4) : t < 63.4 ? v(SPOT.x, 76.2, SPOT.z) : t < 65.15 ? v(-1262, 77.3 + 0.2 * Math.sin(t * 2), 2511.4) : null);
		Human stands = new Human(home, 24).free();
		Pose.Moves leaps = new Pose.Moves()
				.then(60.35, body().chest(2, 0, 0).right(6, 8, 0, 16).left(4, 8, 0, 14).legs(3, 4, 5, -4, 4, 3))
				.then(60.55, body().chest(-6, -16, 0).head(-10, 8, 0).right(128, 18, 0, 60).left(20, 14, 0, 26).legs(8, 4, 14, -6, 4, 10))
				.then(60.72, body().chest(30, 14, 0).head(-24, 0, 0).right(34, -4, 0, 8).left(-20, 20, 0, 20).legs(44, 5, 66, 34, 5, 66).wrist(40))
				.then(60.86, body().chest(-4, 0, 0).head(10, 0, 0).right(40, 24, 0, 20).left(40, 30, 0, 20).legs(4, 4, 6, -8, 4, 10).wrist(40))
				.then(61.1, body().chest(-6, -10, 0).head(-20, 0, 0).right(120, 14, 0, 50).left(110, 2, 0, 60).legs(50, 4, 78, 18, 6, 44).wrist(50))
				.then(61.4, body().chest(-20, -8, 0).head(-24, 0, 0).right(176, 6, 0, 66).left(172, 0, 0, 72).legs(26, 6, 76, 4, 8, 60).wrist(30))
				.then(61.82, body().chest(-24, -6, 0).head(-26, 0, 0).right(184, 4, 0, 74).left(180, -2, 0, 78).legs(10, 8, 70, -8, 8, 56).wrist(30))
				.then(SMASH, body().chest(46, 6, 0).head(20, 0, 0).right(60, -8, 0, 6).left(62, -14, 0, 10).legs(84, 8, 100, 62, 8, 108).wrist(70))
				.then(62.2, body().chest(48, 6, 0).head(16, 0, 0).right(56, -8, 0, 8).left(58, -14, 0, 12).legs(80, 8, 98, 60, 8, 106).wrist(70))
				.then(62.65, body().chest(8, 0, 0).head(-14, 0, 0).right(20, 8, 0, 16).left(8, 8, 0, 16).legs(6, 4, 10, -4, 4, 6).wrist(20))
				.then(62.9, body().chest(2, 0, 0).head(-20, 0, 0).right(8, 8, 0, 16).left(4, 8, 0, 14).legs(3, 4, 5, -4, 4, 3).wrist(12));
		Keys own = Keys.line(60.35, 0, 60.5, 1, 62.65, 1, 63.0, 0);
		Keys eats = Keys.line(EATS - 0.3, 0, EATS, 1, 65.0, 1, 65.25, 0);
		cast.add(new Person(false, armoured(t -> {
			Pose pose = stands.pose(t);
			if (pose == null) {
				return null;
			}
			double much = own.get(t);
			if (much > 0) {
				pose = Pose.between(pose, leaps.get(t), much);
				double high = height(t);
				pose = high > STOOD.y ? pose.moved(v(STOOD.x + 0.25 * (t - LEAPS) / (SMASH - LEAPS), high, STOOD.z)) : pose.onFloor(STOOD.y);
			}
			double eat = eats.get(t);
			if (eat > 0) {
				double chews = Math.sin(t * 28);
				pose = Pose.between(pose, pose.moved(pose.where()).right(84 + 5 * chews, -10, 32, 104 + 4 * chews).wrist(30), eat);
			}
			return pose;
		}), t -> Skins.STEVE).armour("netherite", false).holds(t -> t < 60.3f ? ItemStack.EMPTY : t < 60.72f ? wind : t < 60.85f ? ItemStack.EMPTY : t < 63.05f ? mace : t < 65.0f ? bread : ItemStack.EMPTY));

		cue(OPENS, () -> door(true));
		cue(SHUTS, () -> door(false));
		cue(LEAPS, () -> {
			add(ParticleTypes.GUST_EMITTER_SMALL, STOOD.add(0, 0.3, 0), 0, 0, 0);
			add(ParticleTypes.GUST, STOOD.add(0, 0.6, 0), 0, 0, 0);
			dust(STOOD, 26, 0.9);
		});
		cue(SMASH, () -> {
			dust(SPOT, 150, 2.6);
			burst(ParticleTypes.CRIT, 24, SPOT.add(0, 0.8, 0), 0.3, 0.5);
		});
		shake(LEAPS, 0.04);
		shake(SMASH, 0.3);
		for (double bite = EATS; bite < 65; bite += 0.2) {
			cue(bite, () -> {
				for (int i = 0; i < 4; i++) {
					add(new ItemParticleOption(ParticleTypes.ITEM, Items.BREAD), v(STOOD.x + 0.36, 77.35, STOOD.z + 0.05).add(random.nextGaussian() * 0.06, 0, random.nextGaussian() * 0.06), 0.03 + random.nextGaussian() * 0.03, 0.08, random.nextGaussian() * 0.03);
				}
			});
		}
	}

	private static Pose body() {
		return Pose.at(STOOD.x, STOOD.y, STOOD.z, -90);
	}

	/** What a mace throws up from the ground, in a ring. */
	private void dust(Vec3 at, int many, double wide) {
		BlockParticleOption path = new BlockParticleOption(ParticleTypes.DUST_PILLAR, Blocks.DIRT_PATH.defaultBlockState());
		for (int i = 0; i < many; i++) {
			double turn = random.nextDouble() * Math.PI * 2;
			double far = wide * Math.sqrt(random.nextDouble());
			add(path, at.add(Math.cos(turn) * far, 0.1, Math.sin(turn) * far), random.nextGaussian() * 0.05, 0.12 + random.nextDouble() * 0.35, random.nextGaussian() * 0.05);
		}
	}
}
