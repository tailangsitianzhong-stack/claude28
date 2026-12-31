package com.doubletake.client;

import com.doubletake.Terrain;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** All of it in one shot, through the eyes of the one who should not have done that. West of the edge it goes down ten blocks. */
final class Play extends Scene {
	static final float END = 9.9f;
	private static final double Y = Terrain.GROUND;
	private static final double LOW = 69;
	private static final double Z = -6372.55;
	private static final double EDGE = -9992;

	/** They hit the villager; turn round and want to go; see it; turn away again; and then, bit by bit, look once more. */
	static final float HIT = 1.2f;
	/** The villager is down. */
	static final float FALLS = 2.4f;
	static final float LEAVES = 2.05f;
	static final float SEES = 2.62f;
	static final float AWAY = 3.02f;
	static final float CREEPS = 4.55f;
	static final float TAP = 7.95f;
	static final float LANDS = TAP + 1.05f;

	private static final Vec3 VICTIM = new Vec3(EDGE + 0.6, Y, Z + 0.15);
	private final Gamer gamer;
	private final List<ItemStack> hotbar = new ArrayList<>();

	Play() {
		super(0, 0, END);
		gamer = new Gamer(-1, END + 0.5, EDGE + 5.2, Y, Z - 0.2, 95, 19, 23);
		// up to the edge, with an eye on what is down there
		gamer.go(-0.4, 0.12, 1, 0).go(0.05, 0.17, 0, 1);
		gamer.look(0.12, 0.3, -10006, LOW + 1, Z + 2.5);
		gamer.look(0.62, 0.24, VICTIM.x, Y + 1.55, VICTIM.z);
		gamer.go(0.96, 1.4, 1, 0).sprint(1.0, 1.36).spam(HIT, HIT + 0.02, 4);
		Way fall = new Way(-1, END, VICTIM.x, VICTIM.z, Y, 90).push(HIT + 0.05, -0.43, 0.38, 0.01);
		gamer.look(1.32, 0.24, fall.at(1.6f).at().add(0, 0.9, 0)).look(1.58, 0.36, fall.at(2.05f).at().add(0, 0.6, 0));
		// done, and off to something else
		gamer.turn(LEAVES, 0.4, 90 + 178, 9);
		gamer.go(LEAVES + 0.27, SEES + 0.14, 1, 0).sprint(LEAVES + 0.38, SEES + 0.14);
		// or not
		gamer.look(SEES + 0.08, 0.2, -9986.6, Y + 2.35, Z);
		gamer.turn(AWAY, 0.36, 90 + 5, 8);
		gamer.still(AWAY + 0.62, CREEPS);
		// a little, and a little more
		gamer.drag(CREEPS, 0.34, 9, -1).drag(CREEPS + 0.42, 0.3, 15, 1.5).drag(CREEPS + 0.64, 0.36, 21, -2);
		gamer.drag(CREEPS + 1.1, 0.3, 17, -1).drag(CREEPS + 1.3, 0.36, 27, 2).drag(CREEPS + 1.54, 0.34, 28, -1);
		gamer.still(CREEPS + 1.86, CREEPS + 2.2);
		gamer.drag(CREEPS + 2.2, 0.3, 14, -3).drag(CREEPS + 2.42, 0.3, 20, -7);
		gamer.look(CREEPS + 2.66, 0.32, -9987.5, Y + 2.3, Z);
		gamer.push(TAP, -0.5, 0.36, 0.015);
		// they see it go, and then the hand flies anywhere
		gamer.look(TAP + 0.2, 0.3, EDGE + 1.5, Y + 2, Z).look(TAP + 0.62, 0.3, EDGE + 1.1, Y + 2.2, Z - 0.1).look(TAP + 0.98, 0.3, EDGE + 1, Y + 2, Z);
		gamer.look(LANDS + 0.14, 0.27, -9999, LOW + 1.7, Z + 0.4);
	}

	private Vec3 head(float t) {
		return gamer.at(t).eyes();
	}

	/** One arm, no higher than it has to be, and not fast either. */
	private static float lifts(float t) {
		return 80 * Shot.smooth(TAP - 0.28f, TAP + 0.03f, t) * (1 - Shot.smooth(TAP + 0.14f, TAP + 0.55f, t));
	}

	@Override
	Gamer.Now eyes(float t) {
		return gamer.at(t);
	}

	/** What somebody has with them who has been here for some days, and an empty hand. */
	private List<ItemStack> hotbar() {
		if (hotbar.isEmpty()) {
			Item[] what = {Items.STONE_SWORD, Items.IRON_PICKAXE, Items.STONE_AXE, Items.STONE_SHOVEL, null, Items.BREAD, Items.COBBLESTONE, Items.OAK_LOG, Items.TORCH};
			int[] many = {1, 1, 1, 1, 0, 7, 43, 19, 26};
			for (int i = 0; i < 9; i++) {
				ItemStack stack = what[i] == null ? ItemStack.EMPTY : new ItemStack(what[i], many[i]);
				if (i < 4) {
					stack.setDamageValue(new int[] {38, 97, 61, 14}[i]);
				}
				hotbar.add(stack);
			}
		}
		return hotbar;
	}

	@Override
	void screen(float t, GuiGraphicsExtractor graphics) {
		Hud.draw(graphics, hotbar(), 4, 5, t < TAP ? 17 : t < LANDS ? 15 : 8, 13, 0.62, 11, true);
	}

	/** The picture tips to the side when one is hurt, as the game does it. */
	private static double hurt(float t, float when) {
		double u = (t - when) * 2;
		return u < 0 || u > 1 ? 0 : -Math.sin(Math.pow(1 - u, 4) * Math.PI) * 14;
	}

	@Override
	Shot shot(float t, boolean upright) {
		Gamer.Now now = gamer.at(t);
		return new Shot(now.eyes(), now.yaw(), now.pitch(), (float) (0.6 * hurt(t, TAP) + hurt(t, LANDS)), (upright ? 84 : 70) * now.lens());
	}

	@Override
	long day(float t) {
		return 12200;
	}

	@Override
	void play(List<Role> cast) {
		Way victim = new Way(-1, END + 1, VICTIM.x, VICTIM.z, Y, 78).look(-1, 8, -10010, Y - 2, Z - 6).look(0.38, 11, this::head);
		victim.push(HIT + 0.05, -0.43, 0.38, 0.01).go(FALLS + 0.3, -9998.5, Z - 2.5, 3.2);
		cast.add(Mob.villager(victim, VillagerProfession.FARMER, 5.5, HIT + 0.05, FALLS, 3.3, 3.9));

		// they wait down there, one here and one there, and then all want the same
		double[][] all = {{-10000.5, -6370, 0}, {-10002, -6375.5, 13}, {-10004, -6372, 29}, {-10007, -6367.5, 47}, {-10008, -6376.5, 61}, {-10010.5, -6371, 83}, {-10013, -6378, 97}, {-10014, -6366, 111}, {-10017, -6373.5, 140}, {-10020, -6369, 160}, {-10019, -6380, 171}};
		for (int i = 0; i < all.length; i++) {
			double[] one = all[i];
			Way way = new Way(-1, END + 1, one[0], one[1], LOW + 1, random.nextInt(360));
			double x = one[0] + random.nextDouble() * 4 - 1;
			double z = one[1] + random.nextDouble() * 5 - 2.5;
			if (i % 4 != 1) {
				way.go(-0.9 + random.nextDouble(), x, z, 0.9 + 0.3 * random.nextDouble());
			}
			way.look(-1, 6, one[0] + random.nextGaussian() * 9, LOW + 2, one[1] + random.nextGaussian() * 9);
			double wakes = HIT + 0.15 + random.nextDouble() * 0.8;
			way.look(wakes, 9, t -> t < 5.5f ? victim.at(t).at().add(0, 1.4, 0) : head(t));
			double round = i * 2.4;
			double wide = 0.8 + 0.27 * i;
			way.go(wakes + 0.1, -9997 + Math.cos(round) * wide, Z - 0.5 + Math.sin(round) * wide, 2.1 + 0.5 * random.nextDouble());
			way.go(3 + random.nextDouble(), -9998.6 + Math.cos(round) * wide, Z - 2 + Math.sin(round) * wide * 1.2, 1.8);
			// and then somebody else falls down there
			way.go(TAP + 0.25 + random.nextDouble() * 0.35, -9997 - 0.42 * i, Z + (i % 2 == 0 ? 1 : -1) * (0.75 + 0.33 * i), 2.3 + 0.3 * random.nextDouble());
			cast.add(Mob.zombie(way, (float) one[2]));
		}
		Way turned = new Way(-1, END + 1, -9999.5, Z - 1.5, LOW, 200).look(-1, 8, -9992, Y, Z).look(TAP, 10, this::head).go(TAP + 0.2, -9996.7, Z + 0.15, 2.4);
		cast.add(Mob.turned(turned, VillagerProfession.FARMER, 5.5));

		// it does what it is there for, and it does not hurry
		Way golem = new Way(-1, END + 1, -9980.5, -6374.5, Y, 80).look(-1, 9, t -> head(t).add(0, -0.7, 0));
		golem.go(-0.5, -9984.4, -6373.6, 1.9).go(1.35, -9986.7, Z + 0.1, 2.4).go(3.75, -9987.5, Z, 1.5).go(TAP + 0.45, EDGE + 0.9, Z, 2.4);
		cast.add(new Golem(golem, Play::lifts));

		// and life goes on as ever
		cast.add(Mob.villager(new Way(-1, END + 1, -9975, -6370.5, Y, 60).go(0, -9979.5, -6368.8, 1.3).look(3.5, 8, this::head), VillagerProfession.SHEPHERD, 99));
		cast.add(Mob.villager(new Way(-1, END + 1, -9972.5, -6361, Y, 120).go(1, -9976, -6360, 1.3), VillagerProfession.LIBRARIAN, 99));
		cast.add(Mob.sheep(new Way(-1, END + 1, -9977, -6375, Y, 30).look(-1, 3, -9985, Y - 1, -6371).go(4, -9978.5, -6376.2, 0.8)));
		cast.add(Mob.sheep(new Way(-1, END + 1, -9973.5, -6377, Y, 170).look(-1, 3, -9974, Y - 2, -6384)));

		BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GRASS_BLOCK.defaultBlockState());
		cue(FALLS, () -> burst(dust, 16, victim.at(FALLS).at().add(0, 0.1, 0), 0.25, 0.08));
		cue(LANDS, () -> burst(dust, 24, gamer.at(LANDS).at().add(0, 0.1, 0), 0.35, 0.1));
	}
}
