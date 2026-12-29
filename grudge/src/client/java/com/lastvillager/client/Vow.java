package com.lastvillager.client;

import com.lastvillager.Terrain;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The village burns down, the villager swears revenge and makes a fighter of themselves. */
final class Vow extends Scene {
	static final float END = 49;
	/** The village burns down while the day passes. */
	private static final float BURNS = 22.7f;
	private static final float BURNT = 24.5f;
	private static final float FREED = 27.3f;
	private static final float PICKS = 28.8f;
	private static final float MINES = 31.8f;
	private static final float SMELTS = 34.3f;
	private static final float DRESSES = 35.6f;
	private static final float RAINS = 38.4f;
	private static final float RUNS = 40.4f;
	private static final float FIGHTS = 42.2f;
	private static final float DRILLS = 45;
	private static final float LEAVES = 46.8f;
	private static final BlockPos ORE = new BlockPos(-1316, 58, 2347);
	private static final BlockPos FURNACE = new BlockPos(-1320, 58, 2351);
	private static final BlockPos DUMMY = new BlockPos(-1315, 79, 2376);
	private static final float[] PICKAXE = {32.12f, 32.54f, 32.96f, 33.36f, 33.78f};
	private static final float[] BLOWS = {42.62f, 42.98f, 43.34f, 44.3f};

	private record Ash(double when, BlockPos pos, BlockState to) {}

	private final List<Ash> ashes = new ArrayList<>();
	private int burnt;
	private Fumes fumes;

	Vow() {
		super(0, Raid.END, END);
		cut(22, at(-1310.5, 83.0, 2362.7, -1310.8, 82.8, 2361.6, -1312.6, 82.1, 2340, -1312.6, 82.4, 2340, 60), 70);
		cut(24.7, at(-1313.7, 80.42, 2338.9, -1314.1, 80.4, 2338.7, -1316.8, 80.45, 2337.1, -1316.8, 80.75, 2337.2, 50), 62);
		cut(26, at(-1319.0, 81.3, 2339.0, -1318.3, 81.35, 2338.7, -1315.8, 81.25, 2337.8, -1315.8, 81.3, 2337.8, 42), 52);
		cut(28.15, at(-1318.6, 80.7, 2340.0, -1318.3, 80.7, 2339.8, -1316.2, 80.8, 2337.7, -1316.1, 81.1, 2337.7, 50), 58);
		cut(29.5, at(-1313.3, 80.45, 2339.7, -1313.7, 80.45, 2339.5, -1316.1, 81.6, 2337.9, -1316.1, 81.95, 2337.8, 54), 66);
		cut(31, at(-1317.7, 81.55, 2338.5, -1317.5, 81.55, 2338.4, -1315.9, 81.6, 2338.1, -1315.9, 81.6, 2338.1, 34), 46);
		// what is needed
		cut(MINES, at(-1313.2, 58.4, 2350.7, -1313.5, 58.4, 2350.5, -1316, 58.2, 2348.4, -1316, 58.2, 2348.4, 60), 72);
		cut(33.05, at(-1317.0, 58.95, 2348.15, -1316.85, 58.8, 2348.15, -1315.6, 58.5, 2349.35, -1315.6, 58.45, 2349.3, 56), 66);
		cut(SMELTS, at(-1318.9, 58.15, 2352.95, -1318.8, 58.2, 2352.75, -1318.05, 58.3, 2351.5, -1318.05, 58.35, 2351.5, 54), 76);
		cut(DRESSES, at(-1315.5, 58.75, 2353.3, -1315.55, 58.75, 2353.1, -1316, 58.9, 2351.3, -1316, 58.75, 2351.3, 40), 48);
		cut(36.2, at(-1316.7, 58.1, 2353.5, -1316.6, 58.1, 2353.3, -1316, 58.1, 2351.3, -1316, 58.1, 2351.3, 44), 54);
		cut(36.8, at(-1315.2, 57.25, 2353.0, -1315.3, 57.25, 2352.9, -1316, 57.4, 2351.3, -1316, 57.4, 2351.3, 50), 58);
		cut(37.3, at(-1316.4, 57.35, 2354.3, -1316.3, 57.35, 2353.9, -1316, 58.2, 2351.3, -1316, 58.5, 2351.3, 56), 66);
		// and what is hard
		cut(RAINS, at(-1316.6, 79.4, 2377.2, -1316.3, 79.4, 2376.9, -1314.2, 79.5, 2374.4, -1314.2, 79.5, 2374.4, 44), 60);
		cut(RUNS, at(-1311.1, 78.5, 2402.4, -1311.1, 78.4, 2391.6, -1306.6, 79.35, 2403.6, -1306.6, 79.35, 2392.8, 50), 66);
		cut(FIGHTS, at(-1310.6, 80.4, 2379.4, -1311.2, 80.4, 2379.0, -1314, 80.3, 2376.5, -1314, 80.4, 2376.5, 52), 64);
		cut(43.75, at(-1317.7, 79.7, 2378.2, -1317.9, 79.7, 2378.3, -1314.2, 80.9, 2376.4, -1314.2, 80.7, 2376.4, 62), 72);
		cut(DRILLS, at(-1316.9, 78.35, 2384.6, -1317.2, 78.35, 2384.9, -1321, 79.5, 2386, -1321, 79.6, 2386, 50), 62);
		cut(LEAVES, at(-1310.4, 82.1, 2357.7, -1310.5, 82.1, 2357.3, -1311.3, 82.3, 2353.4, -1311.3, 82.35, 2353.8, 42), 50);
	}

	@Override
	long day(float t) {
		if (t < 24.7) {
			return (long) (Shot.smooth(22.4f, 24.6f, t) * (24000 + 12300 - 23540)) + 23540;
		}
		if (t < RAINS) {
			return 12300 + (long) ((t - 24.7) * 35);
		}
		if (t < RUNS) {
			return 9000;
		}
		if (t < FIGHTS) {
			return 23420 + (long) ((t - RUNS) * 60);
		}
		if (t < DRILLS) {
			return 2600;
		}
		if (t < LEAVES) { // one day after another
			return 12100 + (long) ((t - DRILLS) / (LEAVES - DRILLS) * 49300);
		}
		return 12450 + (long) ((t - LEAVES) * 40);
	}

	@Override
	void play(List<Role> cast) {
		fumes = new Fumes();
		burnt = 0;
		ashes.clear();
		for (Map.Entry<BlockPos, BlockState> change : Terrain.later().entrySet()) {
			ashes.add(new Ash(BURNS + (BURNT - BURNS) * (0.7 * random.nextDouble() + 0.3 * Math.min(1, Math.max(0, change.getKey().getY() - 78) / 12.0)), change.getKey(), change.getValue()));
		}
		ashes.sort(Comparator.comparingDouble(Ash::when));
		cue(BURNT + 0.02, Vow::goesOut);
		cue(22.05, () -> {
			mow(new BlockPos(-1316, 80, 2337), 5);
			Minecraft.getInstance().particleEngine.clearParticles();
			for (int[] house : Fumes.HOUSES) {
				fumes.stand(house[0] + 0.5, house[1], house[2] + 0.5);
			}
		});
		cue(RAINS + 0.5, () -> {
			for (int z = 2388; z < 2409; z += 5) {
				mow(new BlockPos(-1309, 78, z), 3);
			}
		});
		cue(FIGHTS + 0.5, () -> {
			mow(new BlockPos(-1320, 78, 2385), 7);
			mow(new BlockPos(-1311, 80, 2355), 4);
		});
		cue(24.75, this::cave);

		oath(cast);
		gear(cast);
		trains(cast);
	}

	/** What still burns, but would not be there later. */
	private static void goesOut() {
		ClientLevel level = Minecraft.getInstance().level;
		Set<BlockPos> fires = new HashSet<>();
		for (BlockPos pos : Changes.touched()) {
			if (level.getBlockState(pos).is(Blocks.FIRE) && !(Terrain.later().get(pos) instanceof BlockState later && later.is(Blocks.FIRE))) {
				fires.add(pos);
			}
		}
		for (BlockPos pos : fires) {
			Changes.set(pos, Blocks.AIR.defaultBlockState(), false);
		}
	}

	/** No grass before the camera. */
	private static void mow(BlockPos at, int wide) {
		ClientLevel level = Minecraft.getInstance().level;
		for (BlockPos pos : BlockPos.betweenClosed(at.offset(-wide, -2, -wide), at.offset(wide, 3, wide))) {
			BlockState state = level.getBlockState(pos);
			if (state.canBeReplaced() && !state.isAir() && state.getFluidState().isEmpty() && !state.is(Blocks.FIRE) || state.getBlock() instanceof BushBlock || state.is(Blocks.DANDELION) || state.is(Blocks.OXEYE_DAISY) || state.is(Blocks.POPPY)) {
				Changes.set(pos.immutable(), Blocks.AIR.defaultBlockState(), false);
			}
		}
	}

	/** A hole in the rock with iron in it. */
	private void cave() {
		BlockState[] rocks = {Blocks.STONE.defaultBlockState(), Blocks.STONE.defaultBlockState(), Blocks.STONE.defaultBlockState(), Blocks.STONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(), Blocks.ANDESITE.defaultBlockState(), Blocks.COAL_ORE.defaultBlockState(), Blocks.GRAVEL.defaultBlockState()};
		for (BlockPos pos : BlockPos.betweenClosed(-1322, 55, 2345, -1310, 63, 2357)) {
			double x = (pos.getX() + 0.5 + 1315.7) / 4.3;
			double y = (pos.getY() + 0.5 - 57.4) / 3.7;
			double z = (pos.getZ() + 0.5 - 2351.6) / 4.2;
			boolean hollow = pos.getY() >= 57 && x * x + y * y + z * z < 1 + 0.16 * Math.sin(pos.getX() * 2.1 + pos.getZ() * 1.7 + pos.getY());
			hollow |= pos.getY() >= 57 && pos.getY() < 60 && Math.abs(x) < 0.42 && pos.getZ() >= 2348 && pos.getZ() < 2354;
			hollow |= pos.getY() >= 57 && pos.getY() < 60 && pos.getZ() >= 2350 && pos.getZ() < 2353 && pos.getX() >= -1319 && pos.getX() < -1314;
			Changes.set(pos.immutable(), hollow ? Blocks.AIR.defaultBlockState() : rocks[random.nextInt(rocks.length)], false);
		}
		for (BlockPos ore : new BlockPos[] {ORE, ORE.offset(1, 1, 0), ORE.offset(-1, 1, 0), ORE.offset(1, 0, 0), ORE.offset(-2, 0, 0), new BlockPos(-1312, 58, 2350), new BlockPos(-1320, 59, 2353)}) {
			Changes.set(ore, Blocks.IRON_ORE.defaultBlockState(), false);
		}
		for (int i = -1; i < 2; i++) {
			Changes.set(new BlockPos(-1316 + i, 57, 2347), Blocks.STONE.defaultBlockState(), false);
			Changes.set(FURNACE.offset(0, -1, i), Blocks.STONE.defaultBlockState(), false);
		}
		Changes.set(FURNACE, Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.EAST).setValue(FurnaceBlock.LIT, true), false);
		Changes.set(FURNACE.above(), Blocks.STONE.defaultBlockState(), false);
		Changes.set(new BlockPos(-1318, 57, 2348), Blocks.CRAFTING_TABLE.defaultBlockState(), false);
		Changes.set(new BlockPos(-1314, 59, 2347), Blocks.STONE.defaultBlockState(), false);
		Changes.set(new BlockPos(-1314, 59, 2348), Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.SOUTH), false);
		Changes.set(new BlockPos(-1319, 59, 2354), Blocks.TORCH.defaultBlockState(), false);
		Changes.set(new BlockPos(-1319, 58, 2354), Blocks.STONE.defaultBlockState(), false);
	}

	private static Person hero(Function<Float, Pose> poses, Function<Float, Identifier> skin) {
		return new Person(true, poses, skin).armour("iron", false);
	}

	private static Function<Float, Pose> wearing(Function<Float, Pose> poses, int what) {
		return t -> {
			Pose pose = poses.apply(t);
			if (pose != null) {
				pose.wears = what;
			}
			return pose;
		};
	}

	private void oath(List<Role> cast) {
		Identifier sad = Skins.villager("nitwit", Skins.Face.SAD);
		Identifier wide = Skins.villager("nitwit", Skins.Face.WIDE);
		Identifier angry = Skins.villager("nitwit", Skins.Face.ANGRY);
		Track out = new Track(22, 24.7f, 0, -1311.2, 80, 2359.4).go(22.9, -1311.5, 2355.4).stay(24.7).look(t -> v(-1312.5, 81.4 + 1.2 * Shot.smooth(23, 24.5f, t), 2340));
		Human walks = new Human(out, 9).free();
		cast.add(new Person(true, t -> {
			Pose pose = walks.pose(t);
			return pose == null ? null : pose.folded();
		}, t -> sad));

		// to where the golem was
		Track comes = new Track(24.7f, MINES, 0, -1312.6, 80, 2340.4).go(25.75, -1315.6, 2338.1).go(25.95, -1315.8, 2337.95).stay(MINES).facing(120)
				.look(t -> t < 27.55 ? v(-1317, 80.1, 2337.3) : t < 27.95 ? v(-1316.55, 81.2, 2338.2) : t < 28.25 ? v(-1316.55, 81.2, 2337.5) : t < 29.05 ? v(-1317, 80, 2337.4) : t < 29.4 ? v(-1316.6, 81.0, 2337.4) : v(-1330, 82.4 + 2 * Shot.smooth(29.6f, 30.2f, t), 2340.6));
		Human stands = new Human(comes, 9).free().act(Human.Act.PICK, PICKS);
		Keys spread = Keys.line(FREED - 0.05, 0, FREED + 0.06, 1, FREED + 0.25, 1, FREED + 0.5, 0);
		Keys looks = Keys.line(FREED + 0.2, 0, FREED + 0.45, 1, 28.2, 1, 28.45, 0);
		Keys swears = Keys.line(29.55, 0, 29.95, 1, 30.05, 1.06, 30.2, 1, MINES, 1);
		Person hero = new Person(true, t -> {
			Pose pose = stands.pose(t);
			if (pose == null) {
				return null;
			}
			if (t < FREED) { // the arms have never been apart
				double strain = Shot.smooth(26.15f, 27.2f, t);
				double jolt = Math.max(0, Math.sin((t - 26.2) * 9)) * strain;
				double shiver = Math.sin(t * 70) * strain;
				return pose.chest(6 + 22 * jolt - 8 * (1 - strain), 2.2 * shiver, 1.5 * shiver).head(-24 + 34 * jolt * strain, 3 * shiver, 0).folded();
			}
			double open = spread.get(t);
			double look = looks.get(t);
			double swear = swears.get(t);
			if (open > 0) {
				pose = Pose.between(pose, pose.moved(pose.where()).chest(-20, 0, 0).head(16, 0, 0).right(52, 88, 0, 14).left(52, 88, 0, 14), open);
			}
			if (look > 0) {
				double turn = 6 * Math.sin(t * 13);
				pose = Pose.between(pose, pose.moved(pose.where()).chest(6, 0, 0).right(46 + turn, 6, 0, 84).left(46 - turn, 6, 0, 84), look);
			}
			if (swear > 0) {
				double tight = Math.sin(t * 60) * 1.2 * Shot.smooth(29.9f, 30.2f, t);
				pose = Pose.between(pose, pose.moved(pose.where()).chest(-6, 14, 0).right(166 + tight, -30, 0, 14 + tight).left(44, -8, 26, 104).wrist(0), swear);
			}
			return pose;
		}, t -> t < 26.2 ? sad : t < 28.9 ? wide : angry);
		cast.add(hero.holds(t -> t < PICKS ? ItemStack.EMPTY : new ItemStack(Items.IRON_INGOT)).holdsLeft(t -> t < PICKS ? ItemStack.EMPTY : new ItemStack(Items.POPPY)));
		cue(FREED, () -> {
			burst(ParticleTypes.CRIT, 16, v(-1316.2, 81.2, 2337.9), 0.2, 0.3);
		});
		shake(FREED, 0.05);
		double[][] lie = {{-1317.0, 2337.4}, {-1316.6, 2338.3}, {-1317.3, 2338.0}, {-1316.5, 2336.9}, {-1317.1, 2336.8}};
		for (int i = 0; i < lie.length; i++) {
			cast.add(new Drop(new ItemStack(i == 0 ? Items.POPPY : Items.IRON_INGOT), 22 + i * 0.37f, PICKS + 0.02f * i, v(lie[i][0], 80, lie[i][1]), 0, 0, 0).taken(v(-1316.0, 80.9, 2337.9)));
		}
	}

	private void gear(List<Role> cast) {
		Identifier angry = Skins.villager("nitwit", Skins.Face.ANGRY);
		ItemStack pickaxe = new ItemStack(Items.STONE_PICKAXE);
		Track digs = new Track(MINES, SMELTS, 0, -1315.6, 57, 2349.35).stay(SMELTS).facing(180).look(t -> v(-1315.5, 58.5, 2347.9));
		digs.flat(57);
		Human miner = new Human(digs, 11);
		for (int i = 0; i < PICKAXE.length; i++) {
			int crack = i * 2 + 1;
			boolean last = i == PICKAXE.length - 1;
			miner.act(Human.Act.MINE, PICKAXE[i], 0.95);
			cue(PICKAXE[i], () -> {
				ClientLevel level = Minecraft.getInstance().level;
				for (int k = 0; k < 7; k++) {
					level.addBreakingBlockEffect(ORE, Direction.SOUTH);
				}
				burst(ParticleTypes.CRIT, 5, v(-1315.5, 58.5, 2348.05), 0.08, 0.15);
				level.destroyBlockProgress(-77, ORE, last ? -1 : crack);
				if (last) {
					Changes.set(ORE, Blocks.AIR.defaultBlockState(), true);
				}
			});
			shake(PICKAXE[i], 0.02);
		}
		cast.add(hero(miner::pose, t -> angry).holds(t -> pickaxe));
		cast.add(new Drop(new ItemStack(Items.RAW_IRON), PICKAXE[4], PICKAXE[4] + 0.42f, v(-1315.5, 58.4, 2347.8), 0, 0.12, 0.05).floor(57).taken(v(-1315.6, 58, 2349.2)));

		// the face in the light of the furnace
		Track waits = new Track(SMELTS, DRESSES, 0, -1317.75, 57, 2351.5).stay(DRESSES).facing(90).look(t -> v(-1319.4, 58.35 + 0.1 * Math.sin(t * 3), 2351.5));
		waits.flat(57);
		Human smith = new Human(waits, 12).free().low(SMELTS - 1, 36, 0.12);
		Keys takes = Keys.line(34.75, 0, 34.95, 1, 35.05, 1, 35.25, 0.35, 35.6, 0.3);
		cast.add(hero(t -> {
			Pose pose = smith.pose(t);
			return pose == null ? null : Pose.between(pose, pose.moved(pose.where()).chest(14, 12, 0).right(78, 4, 0, 6), takes.get(t));
		}, t -> angry).holds(t -> t < 35 ? ItemStack.EMPTY : new ItemStack(Items.IRON_INGOT)));
		cue(35.0, () -> burst(ParticleTypes.FLAME, 14, v(-1318.95, 58.4, 2351.5), 0.12, 0.04));

		// one piece after the other
		Track dressing = new Track(DRESSES, RAINS, 0, -1316, 57, 2351.3).stay(RAINS).facing(0).look(t -> v(-1316, 58.9, 2356));
		dressing.flat(57);
		Human dresses = new Human(dressing, 13).act(Human.Act.THUMP, 36.42).act(Human.Act.SLASH, 37.75, 1.1);
		Keys helmet = Keys.line(DRESSES, 7, 35.72, 6, 35.86, 0, 36.2, 0);
		Keys hands = Keys.line(DRESSES, 1, 35.9, 1, 36.1, 0);
		Keys stamps = Keys.line(36.8, 0, 36.9, 1, 36.98, 0, 37.05, 0, 37.13, -1, 37.21, 0);
		Keys points = Keys.line(37.85, 0, 38.05, 1, RAINS, 1);
		ItemStack sword = new ItemStack(Items.IRON_SWORD);
		cast.add(hero(t -> {
			Pose pose = dresses.pose(t);
			if (pose == null) {
				return null;
			}
			double hand = hands.get(t);
			if (hand > 0 && t < 36.2) {
				double up = helmet.get(t);
				pose = Pose.between(pose, pose.moved(pose.where()).head(-6, 0, 0).right(148 + up * 2, 16, 0, 42 - up * 3).left(148 + up * 2, 16, 0, 42 - up * 3), hand);
			}
			double stamp = stamps.get(t);
			if (t >= 36.8 && t < 37.3 && stamp != 0) {
				pose = stamp > 0 ? pose.legs(52 * stamp, 0, 66 * stamp, 0, 0, 0) : pose.legs(0, 0, 0, -52 * stamp, 0, -66 * stamp);
				pose = pose.onFloor(57);
			}
			double point = points.get(t);
			if (point > 0) {
				pose = Pose.between(pose, pose.moved(pose.where()).chest(4, 30, 0).head(-2, -30, 0).right(86, 14, 0, 4).left(10, 18, 0, 40).wrist(88), point);
			}
			pose.wears = t < 36.2 ? 1 : t < 36.42 ? 1 : t < 36.8 ? 3 : t < 36.98 ? 7 : 15;
			pose.lift = t < 36.2 ? (float) helmet.get(t) : 0;
			return pose;
		}, t -> angry).holds(t -> t < 37.3 ? ItemStack.EMPTY : sword));
		cue(35.86, () -> burst(ParticleTypes.CRIT, 10, v(-1316, 59.0, 2351.4), 0.2, 0.2));
		cue(36.42, () -> burst(ParticleTypes.CRIT, 12, v(-1316, 58.2, 2351.6), 0.12, 0.25));
		cue(36.98, () -> burst(ParticleTypes.POOF, 8, v(-1316.1, 57.05, 2351.4), 0.2, 0.03));
		cue(37.21, () -> burst(ParticleTypes.POOF, 8, v(-1315.9, 57.05, 2351.4), 0.2, 0.03));
		shake(35.86, 0.015);
		shake(36.42, 0.03);
		shake(36.98, 0.03);
		shake(37.21, 0.03);
	}

	/** Arms and legs of somebody who does push-ups; the shoulders are that high over the ground. */
	private static Pose pushes(double x, double floor, double z, double yaw, double high) {
		double tilt = Math.asin((high - 0.14) / 1.29);
		double upper = 0.234;
		double fore = 0.352;
		double reach = Math.min(0.585, high - 0.02);
		double elbow = Math.acos(Math.clamp((reach * reach - upper * upper - fore * fore) / (2 * upper * fore), -1, 1));
		double before = Math.atan2(fore * Math.sin(elbow), upper + fore * Math.cos(elbow));
		double straight = 90 - Math.toDegrees(tilt);
		double arm = straight - Math.toDegrees(before);
		double hips = 0.14 + 0.7 * Math.sin(tilt);
		return Pose.at(x, floor + hips - Pose.HIPS, z, yaw).lean(90 - Math.toDegrees(tilt), 0, 0).head(34, 0, 0).right(arm, 8, 0, Math.toDegrees(elbow)).left(arm, 8, 0, Math.toDegrees(elbow)).legs(0, 2, 0, 0, 2, 0);
	}

	private void trains(List<Role> cast) {
		Identifier angry = Skins.villager("nitwit", Skins.Face.ANGRY);
		Identifier wide = Skins.villager("nitwit", Skins.Face.WIDE);
		ItemStack sword = new ItemStack(Items.IRON_SWORD);
		// in the rain
		cue(RAINS - 2, () -> mow(new BlockPos(-1315, 79, 2376), 5));
		cue(RAINS - 0.05, () -> Minecraft.getInstance().level.setRainLevel(1));
		cue(RUNS - 0.05, () -> Minecraft.getInstance().level.setRainLevel(0));
		double lawn = Terrain.floor(-1313.6, 2374.4, 79);
		Keys presses = Keys.line(RAINS, 0.6, 38.62, 0.27, 38.95, 0.6, 39.2, 0.27, 39.55, 0.6, 39.82, 0.27, 40.2, 0.6, RUNS, 0.5);
		cast.add(hero(wearing(t -> t < RAINS || t >= RUNS ? null : pushes(-1313.6, lawn, 2374.4, 62, presses.get(t)), 15), t -> angry));

		// along the ridge
		Track ridge = new Track(RUNS, FIGHTS, 0, -1306.5, 78, 2404.6).go(FIGHTS, -1306.5, 2392.8);
		Human runner = new Human(ridge, 15).free();
		cast.add(hero(wearing(t -> {
			Pose pose = runner.pose(t);
			return pose == null ? null : pose.right(172, 14, 0, 20).left(172, 14, 0, 20);
		}, 15), t -> angry).carries(t -> new ItemStack(Items.HAY_BLOCK)));

		// against somebody who looks familiar
		cue(RUNS + 0.5, () -> {
			Changes.set(DUMMY, Blocks.OAK_FENCE.defaultBlockState(), false);
			Changes.set(DUMMY.above(), Blocks.HAY_BLOCK.defaultBlockState(), false);
			Changes.set(DUMMY.above(2), Blocks.PLAYER_HEAD.defaultBlockState().setValue(net.minecraft.world.level.block.SkullBlock.ROTATION, 12), false);
		});
		Track fights = new Track(FIGHTS, DRILLS, 0, -1312.6, 79, 2376.4).go(42.55, -1313.25, 2376.45).go(43.4, -1313.2, 2376.5).go(43.75, -1312.2, 2376.3).stay(43.88).go(44.28, -1313.15, 2376.5).stay(DRILLS).jump(43.9).facing(90).look(t -> v(-1314.5, 80.7 - 0.6 * Shot.smooth(44.3f, 44.4f, t), 2376.5));
		Human fighter = new Human(fights, 16).act(Human.Act.SLASH, BLOWS[0], 0.9).act(Human.Act.BACK, BLOWS[1], 0.85).act(Human.Act.SLASH, BLOWS[2], 0.9).act(Human.Act.CHOP, BLOWS[3], 1.05).low(44.35, 44.9, 0.35);
		cast.add(hero(wearing(fighter::pose, 15), t -> angry).holds(t -> sword));
		for (int i = 0; i < 3; i++) {
			cue(BLOWS[i], () -> {
				for (int k = 0; k < 10; k++) {
					Minecraft.getInstance().level.addBreakingBlockEffect(DUMMY.above(), k % 2 == 0 ? Direction.EAST : Direction.SOUTH);
				}
				burst(ParticleTypes.CRIT, 6, v(-1313.9, 80.6, 2376.5), 0.15, 0.2);
			});
			shake(BLOWS[i], 0.02);
		}
		cue(BLOWS[3], () -> {
			for (int i = 2; i >= 0; i--) {
				Changes.set(DUMMY.above(i), Blocks.AIR.defaultBlockState(), i < 2);
			}
			add(ParticleTypes.SWEEP_ATTACK, v(-1314.1, 80.5, 2376.5), 0, 0, 0);
			burst(ParticleTypes.CRIT, 14, v(-1314.5, 80.5, 2376.5), 0.2, 0.3);
		});
		shake(BLOWS[3], 0.06);
		cast.add(new Drop(new ItemStack(Items.PLAYER_HEAD), BLOWS[3], DRILLS, v(-1314.5, 81, 2376.5), -0.11, 0.3, 0.07).scale(2));

		// day after day
		Track high = new Track(DRILLS, LEAVES, 0, -1321, 78, 2386).stay(LEAVES).facing(90).look(t -> v(-1340, 80, 2386));
		Human drills = new Human(high, 17);
		for (double t = 45.3; t < LEAVES; t += 0.42) {
			drills.act(Human.Act.CHOP, t, 0.62);
		}
		cast.add(hero(wearing(drills::pose, 15), t -> angry).holds(t -> sword));

		// it is time
		Track goes = new Track(LEAVES, END, 0, -1311.3, 81, 2353.3).stay(48).go(48.3, -1311.35, 2354).go(49.02, -1311.9, 2357).facing(0).look(t -> t < 47.55 ? v(-1311.05, 81.9, 2354) : v(-1310.7, 82.5, 2359));
		Human leaves = new Human(goes, 18);
		Keys holds = Keys.line(LEAVES, 1, 47.5, 1, 47.8, 0);
		cast.add(hero(wearing(t -> {
			Pose pose = leaves.pose(t);
			return pose == null ? null : Pose.between(pose, pose.moved(pose.where()).left(52, -6, 10, 88), holds.get(t));
		}, 15), t -> t < 47.5 ? Skins.villager("nitwit", Skins.Face.SAD) : angry).holds(t -> sword).holdsLeft(t -> t < 47.72 ? new ItemStack(Items.POPPY) : ItemStack.EMPTY));
	}

	@Override
	void tick(float t) {
		super.tick(t);
		int some = 0;
		for (; burnt < ashes.size() && ashes.get(burnt).when <= t; burnt++) {
			Ash ash = ashes.get(burnt);
			Changes.set(ash.pos, ash.to, some++ % 24 == 0);
		}
		if (t < RAINS || t >= FIGHTS) {
			for (int[] house : Fumes.HOUSES) {
				fumes.rise(house[0] + 0.5, house[1], house[2] + 0.5, t < BURNT ? 1 : 3);
			}
		}
		boolean below = t >= MINES && t < RAINS;
		if (!below) {
			ashes(t, t < MINES || t >= LEAVES ? 2 : 0);
		}
	}
}
