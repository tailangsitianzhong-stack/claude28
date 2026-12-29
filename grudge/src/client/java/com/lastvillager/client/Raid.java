package com.lastvillager.client;

import com.lastvillager.Terrain;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The villager wakes up, and the player is already at it. */
final class Raid extends Scene {
	static final float END = 22;
	private static final float BOOM = 1.1f;
	private static final float BLAST = 7.2f;
	private static final float LAID = 11.2f;
	private static final BlockPos LAMP = new BlockPos(-1301, 82, 2371);
	/** Something burns before the window. */
	private static final BlockPos STACK = new BlockPos(-1298, 80, 2371);
	static final int[] PILLAR = {-1315, 80, 2336};
	private static final float[] BLOWS = {14.9f, 15.34f, 15.95f, 16.38f, 16.95f};

	private final List<Blaze> blazes = new ArrayList<>();
	private Fumes fumes;
	private boolean smokes;

	Raid() {
		super(0, 0, END);
		// from when; where from and to, looking where from and to, how wide; the same for an upright screen
		cut(0, at(-1301.75, 82.05, 2370.95, -1301.5, 81.9, 2370.85, -1300.3, 80.95, 2370.5, -1300.3, 80.95, 2370.5, 38), 52);
		cut(2.1, at(-1302.75, 81.75, 2372.75, -1302.7, 81.8, 2372.7, -1301.2, 81.0, 2370.4, -1301.5, 81.2, 2370.8, 68), 78);
		cut(3.3, at(-1300.35, 81.75, 2371.8, -1302.7, 81.5, 2371.6, -1304, 81.1, 2371.4, -1306.5, 80.7, 2371.0, 62), 74);
		cut(4.4, at(-1308.0, 80.75, 2370.3, -1307.2, 80.75, 2370.7, -1305.2, 80.45, 2371.5, -1305.2, 80.62, 2371.5, 46), 52);
		cut(5.55, at(-1304.7, 81.5, 2371.5, -1304.9, 81.4, 2371.2, -1312, 80.4, 2364.9, -1312.4, 80.6, 2364.5, 48), 60);
		cut(8.2, at(-1310.3, 81.9, 2368.4, -1310.7, 81.75, 2367.9, -1313.9, 81.0, 2365.3, -1314, 80.9, 2365.4, 56), 68);
		cut(10.4, at(-1310.4, 82.0, 2374.6, -1310.0, 82.1, 2375.2, -1305, 79.7, 2380.4, -1304, 80.9, 2382, 60), 74);
		cut(12.9, at(-1310.2, 81.0, 2341, -1311, 81.2, 2340.6, -1315.6, 81.3, 2336.6, -1315.2, 82.0, 2336.5, 58), 68);
		cut(14.7, at(-1318.7, 80.7, 2338.7, -1318.5, 80.8, 2338.5, -1315, 82.4, 2336.6, -1315, 82.6, 2336.6, 68), 78);
		cut(15.95, at(-1312.6, 85.4, 2337.7, -1312.8, 85.3, 2337.6, -1316, 81.8, 2336.4, -1316, 81.8, 2336.4, 60), 70);
		cut(16.8, at(-1312.2, 82.3, 2342.2, -1313.9, 81.9, 2340.0, -1315.6, 82.2, 2336.6, -1316.1, 80.9, 2337.0, 56), 68);
		cut(18.8, at(-1309.2, 81.35, 2359.9, -1309.05, 81.4, 2360.2, -1308.3, 81.6, 2362.5, -1308.3, 81.62, 2362.5, 42), 50);
		cut(20.2, at(-1307.6, 82.5, 2365.2, -1307.7, 82.4, 2364.9, -1310.7, 81.2, 2357, -1310.8, 81.1, 2357, 38), 50);
	}

	@Override
	long day(float t) {
		return 23230 + (long) (t * 14);
	}

	static ItemStack sword() {
		ItemStack sword = new ItemStack(Items.NETHERITE_SWORD);
		sword.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		return sword;
	}

	private static Pose of(Track track, float t) {
		Track.Now now = track.at(t);
		return now == null ? null : Track.villager(now);
	}

	private Person villager(String work, Track track) {
		Identifier skin = Skins.villager(work, Skins.Face.WIDE);
		return new Person(true, t -> of(track, t), t -> skin);
	}

	private Person dead(Person person, Track track, double hit) {
		cue(hit, () -> hit(track.at((float) hit).at()));
		cue(hit + 1, () -> poof(track.at((float) hit + 0.95f).at(), 0.6, 1.9));
		return person.dies(hit);
	}

	/** The player, in the best of armours. */
	private static Person steve(Function<Float, Pose> poses, Function<Float, ItemStack> holds) {
		return new Person(false, t -> {
			Pose pose = poses.apply(t);
			if (pose != null) {
				pose.wears = 15;
			}
			return pose;
		}, t -> Skins.STEVE).holds(holds).armour("netherite", false);
	}

	@Override
	void play(List<Role> cast) {
		blazes.clear();
		shake(BOOM, 0.05);
		shake(BLAST + 0.1, 0.12);
		smokes = false;
		fumes = new Fumes();
		ItemStack sword = sword();
		ItemStack flint = new ItemStack(Items.FLINT_AND_STEEL);
		ItemStack stone = new ItemStack(Items.COBBLESTONE);

		// what is on fire already, and what comes
		blazes.add(new Blaze(-6, 6, v(-1314, 86, 2325), false, -1319, 80, 2322, -1309, 92, 2332));
		blazes.add(new Blaze(-3, 9, v(-1322, 80, 2345), false, -1326, 78, 2339, -1316, 90, 2352));
		blazes.add(new Blaze(-2, 14, v(-1303, 84, 2347), false, -1308, 80, 2340, -1296, 92, 2350));
		blazes.add(new Blaze(-1, BLAST + 3, v(-1321, 80, 2358), false, -1328, 78, 2353, -1318, 82, 2365));
		blazes.add(new Blaze(BLAST, BLAST + 0.5, v(-1322, 82, 2359), true, -1328, 78, 2353, -1318, 90, 2365));
		blazes.add(new Blaze(6, 20, v(-1301, 85, 2323), false, -1306, 80, 2318, -1297, 92, 2327));
		blazes.add(new Blaze(-4, 8, v(-1333, 83, 2338), false, -1338, 79, 2333, -1329, 90, 2342));
		blazes.add(new Blaze(-4, 12, v(-1337, 80, 2350), false, -1342, 75, 2345, -1331, 88, 2355));
		blazes.add(new Blaze(LAID + 0.1, LAID + 2.6, v(-1304, 78, 2380), false, -1306, 78, 2376, -1295, 90, 2391));

		hero(cast);
		field(cast, sword);

		// the houses to the south
		Track lays = new Track(10.3f, 12.95f, 0, -1308.3, 79, 2375.6).go(10.72, -1306.5, 2378.9).go(10.85, -1306.35, 2379.2).stay(11.5).go(11.8, -1307.5, 2378.7).go(12.3, -1308.1, 2378.9).stay(12.45).go(12.7, -1308.4, 2380).go(12.95, -1309.3, 2381.5)
				.look(t -> t < 11.42 ? v(-1304.8, 78.4, 2380.1) : t < 12.1 ? v(-1303.6, 83.4, 2381) : t < 12.4 ? v(-1306.5, 80, 2383.4) : null);
		Human layer = new Human(lays, 3).low(10.78, 11.45, 0.35).act(Human.Act.STRIKE, 10.98, 0.8).act(Human.Act.STRIKE, LAID, 0.8);
		cast.add(steve(layer::pose, t -> flint));
		cue(10.98, () -> burst(ParticleTypes.CRIT, 4, v(-1305.2, 78.4, 2379.9), 0.08, 0.1));
		cue(LAID, () -> {
			burst(ParticleTypes.CRIT, 6, v(-1305.2, 78.4, 2379.9), 0.08, 0.12);
			Changes.fire(new BlockPos(-1305, 78, 2380));
		});
		cue(LAID + 0.25, () -> Changes.fire(new BlockPos(-1305, 78, 2381)));
		cue(11.75, () -> door(new BlockPos(-1304, 79, 2383)));
		Track out = new Track(11.7f, 12.95f, 0, -1302.6, 79, 2383.5).go(12.1, -1305.4, 2383.5).go(12.95, -1310.3, 2380.6);
		cast.add(villager("librarian", out));
		Track out2 = new Track(12f, 12.95f, 0, -1302.4, 79, 2383.6).go(12.5, -1305.4, 2383.5).go(12.95, -1308, 2385.6);
		cast.add(villager("fletcher", out2));

		golem(cast, sword, stone);

		// the last but one
		Track last = new Track(19.6f, 22, 0, -1311.9, 80, 2350).go(20.65, -1311.5, 2357.5).go(21.1, -1311.4, 2358.9).thrown(20.65, 0.3);
		cast.add(dead(villager("cleric", last), last, 20.65));
		Track chases = new Track(19.6f, 22, 0, -1311.8, 80, 2347.6).go(20.6, -1311.3, 2355.4).go(20.82, -1311.25, 2356.0).go(21.0, -1311.2, 2356.1).stay(21.62).go(22.02, -1313.6, 2356.6)
				.look(t -> t < 20.95 ? last.at(t).at().add(0, 1.4, 0) : t < 21.12 ? v(-1311.3, 80.3, 2358.6) : t < 21.6 ? v(-1308.3, 81.3, 2363) : null);
		Human chaser = new Human(chases, 6).act(Human.Act.SLASH, 20.65, 0.9);
		cast.add(steve(chaser::pose, t -> sword));
	}

	private void hero(List<Role> cast) {
		Identifier sleeps = Skins.villager("nitwit", Skins.Face.ASLEEP);
		Identifier wide = Skins.villager("nitwit", Skins.Face.WIDE);
		Identifier sad = Skins.villager("nitwit", Skins.Face.SAD);
		Pose lies = Pose.at(-1301.42, 80.06, 2370.5, 90).lean(-90, 0, 0);
		Pose sits = Pose.at(-1301.35, 79.98, 2370.5, 90).lean(0, 0, 0).legs(84, 6, 0, 84, 6, 0);
		Pose.Moves wakes = new Pose.Moves().folded().then(0, lies).then(1.1, lies).then(1.2, Pose.at(-1301.42, 80.1, 2370.5, 90).lean(-88, 0, 0).head(14, 0, 0)).then(1.45, lies.moved(lies.where()).head(3, 0, 0))
				.then(1.75, Pose.at(-1301.42, 80.06, 2370.5, 90).lean(-90, 0, 0).head(4, 24, 0)).then(2.1, Pose.at(-1301.42, 80.06, 2370.5, 90).lean(-90, 0, 0).head(4, -20, 0))
				.then(2.35, sits.moved(sits.where()).lean(8, 0, 0)).then(2.45, sits).then(2.6, Pose.at(-1301.35, 79.98, 2370.5, 90).legs(84, 6, 0, 84, 6, 0).head(0, -60, 0)).then(2.8, Pose.at(-1301.35, 79.98, 2370.5, 90).legs(84, 6, 0, 84, 6, 0).head(0, 40, 0))
				.then(2.95, Pose.at(-1301.6, 80.05, 2370.6, 80).legs(80, 6, 0, 80, 6, 0).head(0, 30, 0)).then(3.12, Pose.at(-1302.1, 80.35, 2371, 60).legs(20, 0, 0, -5, 0, 0)).then(3.3, Pose.at(-1302.35, 80, 2371.3, 60));
		cast.add(new Person(true, t -> t < 3.3f ? wakes.get(t) : null, t -> t < BOOM + 0.1f ? sleeps : wide));
		Track goes = new Track(3.3f, 10.4f, 0, -1301.5, 80, 2371.3).go(3.6, -1302.5, 2371.5).go(3.75, -1302.8, 2371.5).go(4.15, -1304.3, 2371.5).go(4.4, -1305.0, 2371.5).go(5.4, -1305.1, 2371.5).go(5.85, -1306.15, 2370).stay(10.4).facing(90)
				.look(t -> t < 4.2 ? null : t < 4.75 ? v(-1307.6, 80.8, 2362) : t < 5.1 ? v(-1307.6, 80.2, 2378) : v(-1311.5, 81.2, 2365.5));
		cast.add(new Person(true, t -> of(goes, t), t -> wide));
		cue(0, () -> {
			for (int i = 0; i < 3; i++) {
				Changes.set(STACK.offset(i % 2, 0, i - 1), Blocks.HAY_BLOCK.defaultBlockState(), false);
				Changes.fire(STACK.offset(i % 2, 1, i - 1));
			}
		});
		cue(3.72, () -> door(new BlockPos(-1304, 80, 2371)));
		// behind the hay
		Keys peeps = Keys.line(18.8, -1307.55, 19.0, -1307.7, 19.25, -1308.25, 19.75, -1308.3, 19.95, -1308.1, 20.2, -1308.2, 21.12, -1308.25, 21.3, -1307.5, 21.75, -1307.5, 22, -1307.9);
		Keys ducks = Keys.line(21.08, 0, 21.28, 1, 21.75, 1, 22, 0.6);
		Keys tips = Keys.line(18.8, 0, 19.0, 0, 19.25, 9, 19.75, 9, 19.95, 4, 21.12, 5, 21.3, -4, 21.7, 0, 22, 6);
		cast.add(new Person(true, t -> t < 18.8f ? null : Pose.at(peeps.get(t), 80 - 0.35 * ducks.get(t), 2362.55, t < 20.2 ? 178 : 160).lean(16 * ducks.get(t), -tips.get(t), 0).head(t < 20.2 ? 0 : 2, 12 + 6 * Math.sin(t * 1.3), Math.sin(t * 55) * 0.8).folded(), t -> t < 19.75f ? wide : sad));
	}

	private void field(List<Role> cast, ItemStack sword) {
		Track farmer = new Track(7.6f, 10.55f, 0, -1318.6, 79, 2370.8).go(8.75, -1314.75, 2366.2).stay(9.5).go(9.95, -1315.9, 2367.2).thrown(9.5, 0.34).look(t -> v(-1313.3, 81.6, 2365));
		// through the rows and back, and whatever stands there is cut down
		Track runs = new Track(3.3f, 10.55f, 0, -1313.4, 80, 2361.9).go(3.9, -1313.5, 2362.9).go(4.7, -1310.6, 2363.4).go(5.4, -1310.7, 2362.7).go(5.8, -1310.8, 2363.5).go(6.2, -1310.7, 2364.6).go(6.42, -1310.8, 2364.9)
				.go(7.02, -1313.2, 2366.1).go(7.15, -1313.3, 2366.2).stay(7.85).go(8.15, -1313.4, 2365.6).go(8.5, -1313.35, 2364.9).stay(9.95).go(10.15, -1313.1, 2364.8).go(10.6, -1311.2, 2362.6)
				.jump(4.12, 6.42)
				.look(t -> t < 5.3 ? null : t < 6.3 ? v(-1310.9, 80.2, 2366.5) : t < 7.3 ? v(-1313.6, 79.9, 2367.4) : t < 7.86 ? v(-1321.5, 82.4, 2359.5) : t < 8.95 ? v(-1312.9 - 0.4 * Math.sin(t * 5), 79.9, 2363.4) : t < 9.85 ? farmer.at(t).at().add(0, t < 9.5 ? 1.6 : 0.5, 0) : null);
		Human steve = new Human(runs, 1).act(Human.Act.SLASH, 5.78).act(Human.Act.BACK, 6.12).act(Human.Act.SLASH, 8.32, 0.95).act(Human.Act.BACK, 8.66, 0.95).act(Human.Act.CHOP, 9.5, 1.05).low(9.95, 9.98, 0);
		cast.add(steve(steve::pose, t -> sword));
		double[][] cuts = {{3.4, -1313.5, 2362.4, 1}, {3.9, -1313.5, 2363.4, 1.2}, {4.7, -1310.6, 2363, 1.2}, {5.78, -1310.7, 2364.6, 1.25}, {6.12, -1310.7, 2365.9, 1.25}, {7.02, -1313.3, 2366.3, 1.3}, {8.32, -1313.2, 2364, 1.25}, {8.66, -1313.2, 2363, 1.2}, {10.4, -1311, 2362.6, 1}};
		for (double[] cut : cuts) {
			cue(cut[0], () -> tramples(cut[1], cut[2], cut[3]));
		}
		Identifier angry = Skins.villager("farmer", Skins.Face.ANGRY);
		Identifier wide = Skins.villager("farmer", Skins.Face.WIDE);
		Person farms = new Person(true, t -> {
			Track.Now now = farmer.at(t);
			if (now == null) {
				return null;
			}
			double no = t > 8.72f && t < 9.5f ? 1 : 0;
			return Track.villager(now).head(-now.pitch() - 6 * no, -Mth.wrapDegrees(now.headYaw() - now.yaw()) + no * 26 * Math.sin((t - 8.72) * 17), 0);
		}, t -> t < 9.5f ? angry : wide);
		cast.add(dead(farms, farmer, 9.5));

		// those who run
		Track past = new Track(3.6f, 5.3f, 0, -1307.6, 80, 2362.8).go(4.9, -1307.5, 2374.5).go(5.3, -1306.6, 2378.5);
		cast.add(villager("butcher", past));
		Track second = new Track(4.75f, 7.6f, 0, -1307.6, 80, 2362.8).go(6.8, -1307.5, 2374).go(7.6, -1306.8, 2379);
		cast.add(villager("weaponsmith", second));
		Track third = new Track(5.8f, 8.2f, 0, -1318, 79, 2356.5).go(8.2, -1317.4, 2370.5);
		cast.add(villager("shepherd", third));
	}

	private void golem(List<Role> cast, ItemStack sword, ItemStack stone) {
		double x = PILLAR[0] + 0.5;
		double z = PILLAR[2] + 0.5;
		Track golem = new Track(12.9f, 18.8f, 0, -1322, 79, 2340.6).go(13.95, -1317, 2337.6).go(14.2, -1316.45, 2336.75);
		double[] jumps = {13.2, 13.71, 14.26};
		Track up = new Track(12.9f, 18.8f, 0, x + 1.3, 80, z + 1.6).go(13.12, x, z).stay(18.8);
		up.look(t -> t < 13.1 ? v(-1320, 81.5, 2338) : t < 14.55 ? v(x - 0.12, 78, z + 0.05) : t < 17.1 ? v(-1316.45, 82, 2336.75) : v(-1316.8, 80, 2337.2));
		Human steve = new Human(up, 4);
		for (int i = 0; i < 3; i++) {
			double jump = jumps[i];
			int y = PILLAR[1] + i;
			up.jump(jump).block(jump + 0.2, PILLAR[0], y, PILLAR[2]);
			steve.act(Human.Act.PLACE, jump + 0.2);
			cue(jump + 0.2, () -> Changes.set(new BlockPos(PILLAR[0], y, PILLAR[2]), Blocks.COBBLESTONE.defaultBlockState(), false));
		}
		for (int i = 0; i < BLOWS.length; i++) {
			steve.act(i == 1 || i == 3 ? Human.Act.SLASH : Human.Act.DOWN, BLOWS[i], 0.95);
			cue(BLOWS[i], () -> hit(v(-1316.1, 81.2, 2336.6)));
		}
		steve.low(14.75, 17.15, 0.22);
		// he is pleased with himself
		for (double bob = 17.3; bob < 18.5; bob += 0.27) {
			steve.low(bob, bob + 0.1, 0.75);
		}
		golem.look(t -> v(x, 81.6 + 3 * Shot.smooth(13.2f, 14.4f, t), z));
		cast.add(steve(steve::pose, t -> t < 14.5f ? stone : sword));
		// it goes on walking against the pillar
		cast.add(new Golem(golem, new float[] {14.3f}, BLOWS));
		float gone = BLOWS[BLOWS.length - 1] + 1;
		cue(gone, () -> poof(v(-1316.9, 80, 2336.6), 1.4, 2.0));
		Vec3 from = v(-1316.4, 80.6, 2336.7);
		double[][] pushes = {{-0.03, 0.2, 0.05}, {0.05, 0.2, 0.09}, {-0.07, 0.2, 0.0}, {0.0, 0.2, 0.12}, {-0.09, 0.2, 0.07}};
		for (int i = 0; i < pushes.length; i++) {
			cast.add(new Drop(new ItemStack(i == 4 ? Items.POPPY : Items.IRON_INGOT), gone, 18.8f, from, pushes[i][0], pushes[i][1], pushes[i][2]));
		}
	}

	static void door(BlockPos pos) {
		ClientLevel level = Minecraft.getInstance().level;
		for (BlockPos half : new BlockPos[] {pos, pos.above()}) {
			BlockState state = level.getBlockState(half);
			if (state.getBlock() instanceof DoorBlock) {
				Changes.set(half, state.setValue(DoorBlock.OPEN, true), false);
			}
		}
	}

	/** Those crops are gone that he comes down on. */
	private static void tramples(double x, double z, double wide) {
		for (int bx = Mth.floor(x - wide); bx <= x + wide; bx++) {
			for (int bz = Mth.floor(z - wide); bz <= z + wide; bz++) {
				BlockPos crop = new BlockPos(bx, 80, bz);
				if (Math.hypot(bx + 0.5 - x, bz + 0.5 - z) < wide && Terrain.state(bx, 80, bz).getBlock() instanceof CropBlock) {
					Changes.set(crop, Blocks.AIR.defaultBlockState(), true);
					Changes.set(crop.below(), Blocks.DIRT.defaultBlockState(), false);
				}
			}
		}
	}

	@Override
	void tick(float t) {
		for (Blaze blaze : blazes) {
			blaze.until(t);
		}
		super.tick(t);
		int now = Math.round(t * 20);
		// the fire outside is on the walls of the room
		if (t < 4 && now % 2 == 1) {
			int light = 3 + (int) (5.5 * (1 + Math.sin(t * 9) * 0.5 + Math.sin(t * 23) * 0.5)) + random.nextInt(2);
			Changes.set(LAMP, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, Mth.clamp(light, 0, 15)), false);
		} else if (now == 84) {
			Changes.set(LAMP, Blocks.AIR.defaultBlockState(), false);
		}
		if (now == Math.round(BOOM * 20)) { // dust from the roof
			for (int i = 0; i < 30; i++) {
				add(ParticleTypes.WHITE_ASH, v(-1302.8 + 2.6 * random.nextDouble(), 82.2 + random.nextDouble() * 0.6, 2370.2 + 2.6 * random.nextDouble()), 0, -0.05, 0);
			}
		}
		if (now == Math.round(BLAST * 20)) {
			add(ParticleTypes.EXPLOSION_EMITTER, v(-1321, 81.5, 2359.5), 1, 0, 0);
			add(ParticleTypes.EXPLOSION_EMITTER, v(-1319.5, 80.5, 2361.5), 1, 0, 0);
		}
		if (!smokes) {
			smokes = true;
			fumes.stand(-1314, 86, 2327);
			fumes.stand(-1322, 83, 2346);
			fumes.stand(-1302, 87, 2345);
		}
		fumes.rise(-1314, 86, 2327, 1);
		fumes.rise(-1322, 83, 2346, 1);
		fumes.rise(-1302, 87, 2345, 1);
		fumes.rise(-1322, t < BLAST ? 84 : 81, 2359, 1);
		if (t > LAID + 1) {
			fumes.rise(-1301, 84, 2381, 1);
		}
		// ashes in the air around the camera
		if (t > 4.2) {
			ashes(t, 2);
		}
	}
}
