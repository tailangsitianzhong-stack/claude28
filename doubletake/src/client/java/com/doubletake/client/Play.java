package com.doubletake.client;

import com.doubletake.Stage;
import com.doubletake.Terrain;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** All of it in one shot, through the eyes of the one who should not have done that. */
final class Play extends Scene {
	static final float END = 10.4f;
	private static final double Y = Terrain.GROUND;
	private static final double LOW = Y - Stage.DEEP;
	private static final double Z = Stage.Z;
	private static final double EDGE = Stage.EDGE;

	/** They hit the villager; look down after them; turn around; turn away again; look once more, slowly. */
	private static final float HIT = 1.1f;
	private static final float TURNS = 3.2f;
	private static final float AWAY = 4.0f;
	private static final float AGAIN = 4.75f;
	private static final float SEEN = 6.55f;
	/** The arm of the golem touches them. */
	private static final float TAP = 7.2f;
	private static final float LANDS = 8.2f;
	private static final float ASIDE = 8.85f;

	private static final Vec3 VICTIM = new Vec3(EDGE - 0.75, Y, Z + 0.1);
	private static final Vec3 GOLEM = new Vec3(EDGE - 2.45, Y, Z + 0.05);
	/** Where it goes to see what has become of them. */
	private static final double RIM = EDGE - 0.75;
	private static final Vec3 TURNED = new Vec3(EDGE + 1.9, LOW, Z - 1.75);

	private final Gamer gamer;

	Play() {
		super(0, 0, END);
		gamer = new Gamer(-1, END + 0.5, EDGE - 3.3, Y, Z, -92, 15, 11);
		gamer.look(0.3, 0.5, VICTIM.x, Y + 1.25, VICTIM.z).spam(HIT, HIT + 0.02, 4);
		// after them, and down there
		gamer.look(HIT + 0.12, 0.3, EDGE + 1.8, Y + 0.6, Z).go(1.25, 2.02, 1, 0).look(1.62, 0.4, EDGE + 2.2, LOW + 0.8, Z + 0.1);
		gamer.sneak(1.9, 2.12, 2.24, 2.36, 2.48, 2.6, 2.72, 2.84, 2.95, 3.05);
		gamer.fidget(2.1, 3.1);
		// all is well
		gamer.turn(TURNS, 0.42, 91, 4);
		// or not
		gamer.jump(AWAY - 0.12).turn(AWAY, 0.2, -90, 3);
		gamer.fidget(4.3, 4.55);
		gamer.turn(AGAIN, SEEN - AGAIN, 90, -16);
		gamer.push(TAP, 0.36, 0.34, 0.01);
		for (double t = TAP + 0.1; t < LANDS - 0.1; t += 0.12) {
			gamer.look(t, 0.2, Math.min(RIM, GOLEM.x + (t - TAP) * 1.7), Y + 2.2, GOLEM.z);
		}
		gamer.look(LANDS + 0.02, 0.2, RIM, Y + 1.7, GOLEM.z);
		gamer.look(ASIDE, 0.38, TURNED.x, LOW + 1.62, TURNED.z).fidget(ASIDE + 0.5, END);
	}

	private Vec3 head(float t) {
		return gamer.at(t).eyes();
	}

	private static double soft(double t, double from, double to) {
		return Shot.smooth((float) from, (float) to, (float) t);
	}

	/** One arm, no higher than it has to be, and not fast either. */
	private static float lifts(float t) {
		return (float) (78 * soft(t, TAP - 0.3, TAP + 0.03) * (1 - soft(t, TAP + 0.16, TAP + 0.6)));
	}

	@Override
	Gamer.Now eyes(float t) {
		return gamer.at(t);
	}

	@Override
	void screen(float t, GuiGraphicsExtractor graphics) {
		Hud.draw(graphics, Collections.nCopies(9, ItemStack.EMPTY), 0, 0, t < TAP ? 20 : t < LANDS ? 19 : 14, 20, 0.35, true);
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
		return 12250;
	}

	@Override
	void play(List<Role> cast) {
		Way victim = new Way(-1, END + 1, VICTIM.x, VICTIM.z, Y, -82).look(-1, 8, EDGE + 20, Y - 1, Z + 4).look(0.12, 15, this::head);
		victim.push(HIT + 0.05, 0.4, 0.36, 0).go(2.25, EDGE + 4.6, Z + 0.9, 3).look(2.3, 14, EDGE + 9, LOW + 1.6, Z + 1);
		cast.add(Mob.villager(victim, VillagerProfession.FARMER, 4.5, HIT + 0.05, 2.5, 3.0));

		// down there somebody waits already
		double[][] all = {{5.6, -2.2, 3.7, -0.7, 0}, {7.5, 1.6, 4.3, 2.1, 13}, {15.5, -4.6, 5.7, 0.1, 29}, {16.5, 3.9, 5.5, 1.9, 47}, {14.5, 7, 3.6, 2.9, 61}, {18.5, -1.9, 6.6, -0.9, 83}, {20, 6, 6.4, 3.4, 111}, {19, -7.5, 5, -2.6, 140}, {4.2, 4.6, 2.9, 1.9, 97}};
		for (int i = 0; i < all.length; i++) {
			double[] one = all[i];
			Way way = new Way(-1, END + 1, EDGE + one[0], Z + one[1], LOW, 90 + 12 * (i % 3 - 1)).look(-1, 10, t -> t < 2.2f || t > 4.6f ? t < 1.2f ? victim.at(t).at().add(0, 1.5, 0) : t < 2.2f ? victim.at(t).at().add(0, 1, 0) : head(t) : victim.at(t).at().add(0, 1.2, 0));
			way.go(-0.5 + 0.13 * i, EDGE + one[0] - 1.6, Z + one[1] * 0.8, 1.1);
			way.go(1.9 + 0.07 * i, EDGE + one[2], Z + one[3], 2.6);
			way.go(5, EDGE + 1.6 + one[2] * 0.72, Z + one[3] * 1.35 + 0.5, 0.9);
			cast.add(Mob.zombie(way, (float) one[4]));
		}
		for (int i = 0; i < 2; i++) { // these two only when it is too late
			Way way = new Way(-1, END + 1, EDGE + 2.6 + 2.3 * i, Z - 11 + 2 * i, LOW, 0).look(-1, 10, this::head).go(8, EDGE + 2.4 + 1.6 * i, Z - 4.6 - 0.8 * i, 1.9);
			cast.add(Mob.zombie(way, 120 + 31 * i));
		}
		Way turned = new Way(-1, END + 1, TURNED.x, TURNED.z, LOW, 62).look(-1, 8, GOLEM.x, Y + 2, GOLEM.z).look(ASIDE + 0.42, 7, this::head);
		cast.add(Mob.turned(turned, VillagerProfession.FARMER, 4.5));

		// it has come while nobody looked
		Way golem = new Way(-1, END + 1, EDGE - 9.5, Z - 1.5, Y, -90).go(HIT + 0.3, GOLEM.x, GOLEM.z, 4.6).go(TAP + 0.35, RIM, GOLEM.z, 3).look(-1, 9, t -> head(t).add(0, -0.9, 0));
		cast.add(new Golem(golem, Play::lifts));

		// and the village goes on as ever
		cast.add(Mob.villager(new Way(-1, END + 1, EDGE - 13, Z + 5.5, Y, -60).look(-1, 8, this::head), VillagerProfession.LIBRARIAN, 99));
		cast.add(Mob.villager(new Way(-1, END + 1, EDGE - 16, Z - 6, Y, -100).go(2.5, EDGE - 13.5, Z - 4.5, 1.2).look(3, 8, this::head), VillagerProfession.FLETCHER, 99));

		BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GRASS_BLOCK.defaultBlockState());
		cue(HIT + 1.05, () -> burst(dust, 14, victim.at(HIT + 1.05f).at().add(0, 0.1, 0), 0.25, 0.08));
		cue(LANDS, () -> burst(dust, 20, gamer.at(LANDS).at().add(0, 0.1, 0), 0.35, 0.1));
	}
}
