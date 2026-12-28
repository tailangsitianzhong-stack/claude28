package com.threehours.client;

import com.threehours.Being;
import com.threehours.Terrain;
import com.threehours.Thing;
import com.threehours.ThreeHours;
import com.threehours.client.Actor.Tilt;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.PigSoundVariants;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Who is where, looks where and does what, tick by tick, on the way south through the village: hands of iron, Steve as a golem, wheat that
 * harvests villagers, sheep after a wolf, a pig that rides Steve, a fish that fishes, ore that mines, and what is behind one's back.
 */
final class Script {
	/** One's own hands; the other golem; off to the field. */
	private static final int HANDS = 8;
	private static final int MEETS = 92;
	private static final int OFF = 136;
	/** The first and the second are pulled out. */
	private static final int PULL = 244;
	private static final int PULL2 = 284;
	private static final int MEADOW = 308;
	private static final int RIDER = 408;
	private static final int BITES = 470;
	private static final int YANK = 478;
	private static final int SPLASH = 492;
	private static final int ON = 512;
	/** Steve is mined. */
	private static final int MINED = 588;
	private static final int FLEES = 628;
	/** The camera sees the golem from in front, and is in it again. */
	static final int CUT = 646;
	static final int BACK = 707;
	private static final int HISS = 725;
	static final int BOOM = 755;
	static final int END = BOOM + 3;

	private static final double EYE = 2.32;
	private static final Vec3 COMPOSTER = new Vec3(37.5, 69.0, 676.5);

	private record Gaze(int from, float in, Function<Float, float[]> at) {}

	final List<Actor> all = new ArrayList<>();
	final List<Thing> things = new ArrayList<>();
	/** What happens once, at that moment. */
	final TreeMap<Integer, List<Runnable>> events = new TreeMap<>();
	final Actor me;
	private final List<Gaze> gazes = new ArrayList<>();
	private final double[] gone = new double[END + 40];
	private final ClientLevel level;

	Script(ClientLevel level) {
		this.level = level;
		me = golem("me", 44.5, 655.5);
		me.headless = t -> !outside(t);
		me.arms = t -> Shot.smooth(HANDS + 4, HANDS + 14, t) * (1 - Shot.smooth(HANDS + 40, HANDS + 50, t));
		me.looks(0, t -> {
			float[] way = gaze(t);
			return me.face(t).add(Vec3.directionFromRotation(way[1], way[0]).scale(12));
		});
		hands();
		field();
		chase();
		rider();
		fountain();
		mine();
		behind();
		double sum = 0;
		for (int t = 1; t < gone.length; t++) {
			sum += me.place(t).subtract(me.place(t - 1)).horizontalDistance();
			gone[t] = sum;
		}
	}

	static boolean outside(float t) {
		return t >= CUT && t < BACK;
	}

	// ---------------------------------------------------------------- the parts of it

	private void hands() {
		gaze(0, 1, at(44.5, 68.0, 690));
		gaze(HANDS, 12, t -> new float[] {2 + 3 * Mth.sin(t * 0.16f), 27});
		sound(HANDS + 6, SoundEvents.IRON_GOLEM_REPAIR, () -> me.place(0), 0.35f, 0.7f);
		sound(HANDS + 26, SoundEvents.IRON_GOLEM_STEP, () -> me.place(0), 0.6f, 1.4f);
		Actor steve = golem("steve golem", 53.5, 666).skin(Skins.GOLEM);
		int there = steve.walks(HANDS + 24, 0.2, 48, 661.5, 45.0, 658.9);
		steve.looks(HANDS + 40, me).looks(OFF + 2, (Function<Float, Vec3>) null);
		steve.walks(OFF, 0.2, 48.5, 656.5, 51, 650, 52, 640);
		at(there + 2, () -> steve.body.handleEntityEvent((byte) 11));
		at(OFF + 6, () -> steve.body.handleEntityEvent((byte) 34));
		sound(there, SoundEvents.VILLAGER_AMBIENT, () -> steve.face(there), 1.0f, 0.55f);
		gaze(HANDS + 44, 9, of(steve, 0));
		gaze(MEETS + 6, 9, of(steve, -1.5));
		gaze(MEETS + 30, 8, of(steve, 0));
	}

	private void field() {
		me.walks(OFF, 0.25, 44.4, 666, 43.9, 678.3);
		gaze(OFF + 4, 14, at(44.0, 67.6, 690));
		// what grows: how far each one is out of the ground
		plant(41.5, 677.5, 0.42);
		plant(41.5, 681.5, 0.75);
		plant(40.5, 676.5, 0.85);
		plant(40.5, 682.5, 0.8);
		plant(38.5, 676.6, 0.8);
		plant(38.5, 677.5, 0.45);
		plant(38.5, 681.8, 0.85);
		plant(37.5, 678.5, 0.85);
		plant(37.5, 680.5, 0.5);
		plant(37.5, 682.5, 0.8);
		Actor small = plant(41.5, 679.5, 0.34);
		int grows = PULL + 32;
		small.flies(0, 9999, t -> new Vec3(41.5, 67.94 - 1.95 + 0.34 + 0.5 * springs((t - grows) / 7), 679.5));
		at(grows, () -> {
			particles(ParticleTypes.HAPPY_VILLAGER, new Vec3(41.5, 68.6, 679.5), 14, 0.5);
			sound(SoundEvents.BONE_MEAL_USE, new Vec3(41.5, 68, 679.5), 1.0f, 1.0f);
			sound(SoundEvents.VILLAGER_AMBIENT, new Vec3(41.5, 68, 679.5), 0.9f, 1.4f);
		});

		Actor one = plant(40.5, 678.5, 0.85);
		Actor two = plant(38.5, 679.5, 0.85);
		Actor farmer = being("farmer", Being.Kind.WHEAT, 40.5, 679.9, 1.55, Items.IRON_HOE);
		Actor other = being("other farmer", Being.Kind.WHEAT, 38.6, 680.9, 1.55, Items.IRON_HOE);
		Actor third = being("third farmer", Being.Kind.WHEAT, 34.2, 681.5, 1.55, Items.IRON_HOE);
		third.walks(OFF + 30, 0.09, 33.5, 676, 33.0, 672);
		harvests(farmer, one, PULL, t -> COMPOSTER.add(0, -0.7, 0), true);
		harvests(other, two, PULL2, t -> new Vec3(34.6, Terrain.floor(34.6, 679.4, 67) + 0.55, 679.4), false);
		// those of before
		for (int i = 0; i < 4; i++) {
			int n = i;
			Vec3 at = new Vec3(34.4 + 0.3 * (i % 2), 0, 677.0 + i * 0.75);
			Actor heap = villager("heap " + i, at.x, at.z);
			heap.flies(0, 9999, t -> new Vec3(at.x, Terrain.floor(at.x, at.z, 67) + (n == 3 ? 0.45 : 0), at.z));
			heap.tilt = t -> new Tilt(-86, n * 20 - 30, 0.25f);
			Vec3 up = new Vec3(at.x + 3, 72, at.z);
			heap.looks(0, up);
		}
		farmer.looks(0, one).looks(PULL + 16, x -> COMPOSTER).looks(PULL + 40, me);
		other.looks(0, two).looks(PULL2 + 24, me);
		for (int t = OFF + 40; t < PULL - 4; t += 13) {
			hoes(farmer, t, new Vec3(40.5, 67.95, 679.1));
			hoes(other, t + 6, new Vec3(38.5, 67.95, 680.1));
		}
		hoes(other, PULL + 10, new Vec3(38.5, 67.95, 680.1));
		hoes(other, PULL + 26, new Vec3(38.5, 67.95, 680.1));
		gaze(OFF + 46, 14, of(farmer, 0));
		gaze(PULL - 12, 8, of(one, -0.8));
		gaze(PULL + 25, 11, at(39.5, 68.7, 679.0));
		gaze(PULL2 - 4, 9, of(two, -0.8));
	}

	/** Pulls it out, holds it up and throws it there. */
	private void harvests(Actor who, Actor what, int t, Function<Float, Vec3> there, boolean in) {
		Vec3 from = what.place(0);
		Vec3 over = who.place(t).add(0, 1.95, 0);
		what.flies(t - 6, t, x -> from.add(0.05 * Mth.sin(x * 4), 0.06 * (x - t + 6) / 6, 0));
		what.flies(t, t + 7, x -> from.lerp(over, Shot.smooth(t, t + 7, x)).add(0, 0.5 * Mth.sin(Mth.PI * (x - t) / 7), 0));
		what.flies(t + 7, t + 15, x -> over.add(0, 0.05 * Mth.sin(x * 2.6f), 0));
		what.flies(t + 15, t + 28, x -> {
			float part = (x - t - 15) / 13;
			return over.lerp(there.apply(x), part).add(0, 3.2 * part * (1 - part), 0);
		});
		what.flies(t + 28, 9999, x -> there.apply(x));
		what.tilt = x -> {
			float held = 90 * Shot.smooth(t + 2, t + 8, x);
			float thrown = Mth.clamp((x - t - 15) / 13, 0, 1);
			float kicks = in && x > t + 28 ? 7 * Mth.sin(x * 1.3f) * (x < t + 60 ? 1 : 0.3f) : 0;
			return new Tilt(held + (in ? 90 : 176) * thrown + kicks, kicks, in ? 0.95f * thrown : 0.25f * thrown);
		};
		who.arms = x -> Shot.smooth(t + 1, t + 6, x) * (1 - Shot.smooth(t + 15, t + 19, x)) + 0.25f * Shot.smooth(t - 8, t - 5, x) * (1 - Shot.smooth(t - 1, t + 1, x));
		at(t, () -> {
			particles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.FARMLAND.defaultBlockState()), from.add(0, 1.95, 0), 26, 0.35);
			sound(SoundEvents.CROP_BREAK, from.add(0, 2, 0), 1.0f, 0.8f);
			sound(SoundEvents.CHICKEN_EGG, from.add(0, 2, 0), 1.0f, in ? 0.55f : 0.62f);
			sound(SoundEvents.VILLAGER_HURT, from.add(0, 2, 0), 1.0f, 1.1f);
		});
		sound(t + 15, SoundEvents.VILLAGER_NO, () -> over, 1.0f, 1.25f);
		at(t + 28, () -> {
			sound(in ? SoundEvents.COMPOSTER_FILL_SUCCESS : SoundEvents.CROP_PLANTED, there.apply(0f), 1.0f, 0.9f);
			if (in) {
				particles(ParticleTypes.COMPOSTER, there.apply(0f), 10, 0.4);
			}
		});
	}

	private void hoes(Actor who, int t, Vec3 where) {
		at(t - 3, () -> who.body.swing(InteractionHand.MAIN_HAND));
		at(t, () -> {
			sound(SoundEvents.HOE_TILL, where, 0.6f, 1.0f);
			particles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.FARMLAND.defaultBlockState()), where, 5, 0.2);
		});
	}

	private Actor plant(double x, double z, double out) {
		Actor who = villager("plant " + all.size(), x, z);
		who.flies(0, 9999, t -> new Vec3(x, 67.94 - 1.95 + out, z));
		int off = all.size() * 17;
		who.looks(0, t -> new Vec3(x + 5 * Mth.sin((Mth.floor((t + off) / 34) * 2.4f)), 69, z + 5 * Mth.cos(Mth.floor((t + off) / 34) * 2.4f)));
		who.looks(OFF + 62 + off % 40, me);
		for (int t = OFF + 30 + off % 50; t < MEADOW; t += 66) {
			sound(t, SoundEvents.VILLAGER_AMBIENT, () -> new Vec3(x, 68, z), 0.45f, 1.0f + off % 7 * 0.05f);
		}
		return who;
	}

	private void chase() {
		me.walks(MEADOW, 0.25, 44.5, 684.9);
		Actor wolf = actor("wolf", make(EntityType.WOLF), 22, 672);
		wolf.walks(MEADOW - 27, 0.42, 31, 684.5, 39, 687.9, 47, 688.0, 57, 684, 61, 672);
		wolf.looks(0, (Function<Float, Vec3>) null);
		for (int t = MEADOW + 8; t < RIDER - 30; t += 15) {
			int now = t;
			sound(t, SoundEvents.SHEEP_AMBIENT, () -> wolf.place(now), 1.0f, 1.55f); // it is the wolf that says so
		}
		List<Actor> flock = new ArrayList<>();
		double[][] lanes = {{0, 0}, {0.9, -0.9}, {-0.6, 1.0}, {1.2, 0.6}, {-0.2, -0.5}};
		for (int i = 0; i < lanes.length; i++) {
			double side = lanes[i][1];
			double x = lanes[i][0];
			Actor sheep = actor("sheep " + i, make(EntityType.SHEEP), 21 + x, 671 + side).skin(Skins.SHEEP);
			int from = MEADOW - 19 + i * 5;
			if (i < lanes.length - 1) {
				sheep.walks(from, 0.42, 31 + side * 0.5, 684.8 + side, 39, 687.9 + side * 0.8, 47, 688.0 + side * 0.8, 57 + x, 684 + side, 61 + x, 672);
				sheep.looks(0, wolf);
			} else {
				// the last one has seen us
				int stops = sheep.walks(from, 0.42, 31, 684.4, 39, 687.4, 44.2, 687.8);
				sheep.looks(0, wolf).looks(stops - 3, me).looks(stops + 24, (Function<Float, Vec3>) null);
				sheep.walks(stops + 26, 0.42, 48, 688.0, 57, 684, 61, 672);
				gaze(MEADOW + 63, 7, of(sheep, 0));
				sound(stops + 6, SoundEvents.RAVAGER_AMBIENT, () -> sheep.place(stops), 0.7f, 1.5f);
			}
			flock.add(sheep);
			int off = i * 9;
			for (int t = MEADOW + 12 + off; t < RIDER - 36; t += 31) {
				int now = t;
				sound(t, SoundEvents.RAVAGER_AMBIENT, () -> sheep.place(now), 0.6f, 1.6f + off * 0.01f);
			}
		}
		gaze(MEADOW + 8, 10, of(wolf, 0));
		gaze(MEADOW + 49, 7, of(flock.get(1), 0));
	}

	private void rider() {
		Actor steve = actor("steve pig", make(EntityType.PIG), 66, 689.6).skin(Skins.PIG);
		steve.body.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
		scale(steve, 1.25);
		steve.walks(RIDER - 60, 0.21, 56, 688.8, 47, 687.9, 38, 688.0, 30, 691.8, 14, 692);
		Actor pig = actor("pig", make(EntityType.PIG), 66, 689.6);
		scale(pig, 0.85);
		pig.steps = 9999;
		Function<Float, Vec3> way = t -> {
			Vec3 goes = steve.place(t + 2).subtract(steve.place(t - 2)).multiply(1, 0, 1);
			return goes.length() < 0.01 ? new Vec3(-1, 0, 0) : goes.normalize();
		};
		pig.flies(0, 9999, t -> steve.place(t).subtract(way.apply(t).scale(0.14)).add(0, 1.02 + 0.05 * Math.abs(Mth.sin(t * 0.7f)), 0));
		pig.upright = true;
		pig.tilt = t -> new Tilt(-84 + 3 * Mth.sin(t * 0.7f), 0, 0.53f);
		pig.looks(0, (Function<Float, Vec3>) null).looks(RIDER + 10, me).looks(RIDER + 46, (Function<Float, Vec3>) null);
		thing(Items.CARROT_ON_A_STICK, t -> {
			Vec3 goes = way.apply(t);
			return new Thing.Pose(steve.place(t).add(goes.scale(0.86)).add(-goes.z * 0.14, 2.2 + 0.05 * Mth.sin(t * 0.7f), goes.x * 0.14), Shot.yaw(Vec3.ZERO, goes) + 90, 0, -12, 1.2f);
		});
		for (int t = RIDER - 30; t < RIDER + 70; t += 29) {
			int now = t;
			sound(t, SoundEvents.PLAYER_BREATH, () -> steve.place(now), 0.5f, 0.8f);
			sound(t + 14, SoundEvents.PIG_SOUNDS.get(PigSoundVariants.SoundSet.CLASSIC).adultSounds().ambientSound().value(), () -> pig.place(now + 14), 1.0f, 0.95f);
		}
		gaze(RIDER, 11, of(steve, 0.7));
	}

	private void fountain() {
		me.walks(BITES - 14, 0.2, 44.7, 686.7);
		Vec3 pond = new Vec3(45.5, 67.0, 690.6); // on the rim of it
		Actor salmon = actor("salmon", make(EntityType.SALMON), pond.x, pond.z);
		salmon.steps = 9999;
		scale(salmon, 1.9);
		salmon.flies(0, 9999, t -> {
			float in = Shot.smooth(SPLASH + 16, SPLASH + 25, t); // and with that it is gone
			return pond.add(-0.2 * in, 0.03 * Mth.sin(t * 0.12f) + 4.4 * in * (1 - in) - 1.8 * in, 0.95 * in);
		});
		salmon.tilt = t -> new Tilt(-78 + 5 * Mth.sin(t * 0.13f) - 16 * Shot.smooth(YANK - 2, YANK + 3, t) + 14 * Shot.smooth(YANK + 5, YANK + 14, t), 0, 0.2f);
		Actor who = villager("fished", 50.6, 689.6);
		salmon.looks(0, new Vec3(54, 67, 689.5));
		who.looks(0, new Vec3(58, 68, 686)).looks(BITES + 1, salmon);
		Vec3 stands = who.place(0);
		Vec3 lands = new Vec3(43.45, 66.25, 691.5);
		who.flies(YANK, SPLASH, t -> {
			float part = (t - YANK) / (SPLASH - YANK);
			return stands.lerp(lands, part).add(0, 11 * part * (1 - part), 0);
		});
		who.flies(SPLASH, 9999, t -> lands.add(0, 0.05 * Mth.sin(t * 0.4f), 0));
		who.tilt = t -> t < YANK ? new Tilt(0, 0, 1)
				: new Tilt(-180 * Mth.clamp((t - YANK) / 13, 0, 1) + (t > SPLASH ? 9 * Mth.sin(t * 1.5f) : 0), t > SPLASH ? 6 * Mth.sin(t * 1.1f) : 0, 0.95f);
		Function<Float, Float> back = t -> Shot.smooth(YANK - 2, YANK + 4, t);
		Function<Float, Vec3> rod = t -> pond.add(0.75 - 0.35 * back.apply(t), 1.65 + 0.2 * back.apply(t), -0.25);
		thing(Items.FISHING_ROD, t -> t > SPLASH + 18 ? null : new Thing.Pose(rod.apply(t), 0, 0, 10 + 40 * back.apply(t), 1.35f));
		Function<Float, Vec3> hook = t -> {
			Vec3 to = t < YANK ? stands.add(-0.25, 1.25, 0) : who.place(t).add(0, 0.95, 0);
			float part = Mth.clamp((t - BITES + 12) / 10, 0, 1);
			return rod.apply(t).add(0.7, 0.4, 0).lerp(to, part).add(0, 5 * part * (1 - part), 0);
		};
		Thing line = thing(Items.STRING, t -> t < BITES - 12 || t > SPLASH ? null : new Thing.Pose(rod.apply(t).add(0.62 - 0.35 * back.apply(t), 0.52, 0), 0, 0, 0, t < YANK ? 0.12f : 0));
		line.end = hook;
		sound(BITES - 12, SoundEvents.FISHING_BOBBER_THROW, () -> pond, 0.9f, 0.6f);
		at(BITES, () -> {
			sound(SoundEvents.VILLAGER_AMBIENT, stands, 1.0f, 1.2f);
			who.body.hurtTime = who.body.hurtDuration = 6;
		});
		sound(YANK, SoundEvents.FISHING_BOBBER_RETRIEVE, () -> pond, 1.0f, 0.7f);
		sound(YANK + 2, SoundEvents.VILLAGER_HURT, () -> stands, 1.0f, 1.3f);
		at(SPLASH, () -> {
			sound(SoundEvents.GENERIC_SPLASH, lands, 1.0f, 0.8f);
			particles(ParticleTypes.SPLASH, new Vec3(43.45, 67.0, 691.5), 60, 0.6);
			particles(ParticleTypes.BUBBLE_POP, new Vec3(43.45, 67.2, 691.5), 14, 0.5);
		});
		sound(SPLASH + 16, SoundEvents.PLAYER_LEVELUP, () -> pond, 0.35f, 1.6f);
		gaze(BITES - 16, 9, of(salmon, 1.0));
		gaze(BITES - 3, 7, at(49.0, 68.6, 690.0));
		gaze(YANK + 3, 9, at(44.3, 67.7, 691.2));
	}

	private void mine() {
		me.walks(ON, 0.25, 48.4, 687.8, 48.5, 695.0, 46.6, 698.0);
		double x = 48.4;
		double z = 702.0;
		Vec3 stuck = new Vec3(x, Terrain.floor(x, z, 67) - 0.85, z);
		Actor steve = being("mined", Being.Kind.STEVE, x, z, 1, null);
		steve.flies(0, 9999, t -> stuck);
		steve.away(MINED, 9999);
		steve.arms = t -> 0.8f + 0.2f * Mth.sin(t * 0.7f);
		steve.looks(0, me);
		Actor left = being("ore", Being.Kind.ORE, x - 1.25, z - 0.5, 1.05, Items.IRON_PICKAXE);
		Actor right = being("other ore", Being.Kind.ORE, x + 1.3, z - 0.2, 1.05, Items.IRON_PICKAXE);
		for (Actor ore : new Actor[] {left, right}) {
			int off = ore == left ? 0 : 7;
			ore.looks(0, steve).looks(MINED + 23 + off / 2, me);
			for (int t = MINED - 14 * 9 + off; t <= MINED - (ore == left ? 0 : 6); t += 14) {
				int now = t;
				at(t - 3, () -> ore.body.swing(InteractionHand.MAIN_HAND));
				at(t, () -> {
					sound(SoundEvents.STONE_HIT, stuck.add(0, 1.4, 0), 1.0f, 0.8f);
					particles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), stuck.add(0, 1.5, -0.2), 7, 0.25);
					if (ore == left) {
						steve.body.hurtTime = steve.body.hurtDuration = 4;
					}
					if (now % 4 == 0) {
						sound(SoundEvents.PLAYER_HURT, stuck.add(0, 1.4, 0), 0.6f, 1.1f);
					}
				});
			}
			// now they have seen a whole block of iron
			ore.walks(MINED + 32 + off / 2, 0.07, ore == left ? x - 1.5 : x + 0.6, z - 2.6);
			ore.arms = t -> 0.75f * Shot.smooth(MINED + 28, MINED + 34, t);
			sound(MINED + 26 + off, SoundEvents.ANVIL_PLACE, () -> ore.place(MINED), 0.25f, 1.7f);
		}
		at(MINED, () -> {
			sound(SoundEvents.STONE_BREAK, stuck.add(0, 1.2, 0), 1.0f, 0.9f);
			particles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), stuck.add(0, 1.2, 0), 40, 0.4);
		});
		thing(Items.PLAYER_HEAD, t -> {
			if (t < MINED || t > MINED + 22) {
				return null;
			}
			Vec3 at = stuck.add(0, 1.0 + 1.4 * Mth.sin(Mth.HALF_PI * Math.min(1.35f, (t - MINED) / 9)), -0.5).lerp(left.face(t), Shot.smooth(MINED + 14, MINED + 22, t));
			return new Thing.Pose(at, 180 + 30 * Mth.sin((t - MINED) * 0.25f), 0, 0, 1.0f);
		});
		sound(MINED + 22, SoundEvents.ITEM_PICKUP, () -> stuck, 0.6f, 1.2f);
		gaze(ON, 12, at(48.6, 67.8, 697));
		gaze(ON + 34, 12, of(steve, 0.1));
		gaze(MINED + 22, 7, of(left, 0));
	}

	private void behind() {
		int stops = me.walks(FLEES, 0.3, 42.5, 695.6, 34, 692.4);
		me.walks(stops + 14, 0.25, 25, 692.4);
		gaze(FLEES, 9, at(30, 68, 691));
		gaze(stops + 1, 6, t -> new float[] {35, 4});
		gaze(stops + 8, 7, t -> new float[] {140, 2});
		gaze(stops + 16, 8, at(8, 68.4, 692.4));
		Actor creeper = actor("creeper", make(EntityType.CREEPER), 47.5, 688.5).skin(Skins.CREEPER);
		scale(creeper, 1.25);
		creeper.away(0, FLEES + 10);
		creeper.looks(0, me);
		creeper.walks(CUT - 16, 0.26, 40.2, 689.9);
		creeper.walks(stops + 2, 0.001, 40.19, 689.9); // as if it had not moved at all
		creeper.walks(stops + 17, 0.36, 35, 690.1, 29.5, 690.8, 27.1, 692.5);
		at(HISS, () -> {
			((Creeper) creeper.body).setSwellDir(1);
			sound(SoundEvents.CREEPER_PRIMED, creeper.place(HISS), 1.0f, 0.5f);
		});
		gaze(HISS + 5, 6, of(creeper, 0));
	}

	// ---------------------------------------------------------------- the camera

	private void gaze(int from, float in, Function<Float, float[]> at) {
		gazes.add(new Gaze(from, in, at));
	}

	private Function<Float, float[]> at(double x, double y, double z) {
		Vec3 to = new Vec3(x, y, z);
		return t -> new float[] {Shot.yaw(head(t), to), Shot.pitch(head(t), to)};
	}

	/** At somebody's face, or so much over it. */
	private Function<Float, float[]> of(Actor who, double over) {
		return t -> {
			Vec3 to = who.face(t - 2.5f).add(0, over, 0); // one is always a little late
			return new float[] {Shot.yaw(head(t), to), Shot.pitch(head(t), to)};
		};
	}

	private Vec3 head(float t) {
		return me.place(t).add(0, EYE, 0);
	}

	/** Where the player looks: from one thing to the next as a hand moves a mouse, a little too far, and never quite still. */
	float[] gaze(float t) {
		gazes.sort((a, b) -> a.from - b.from);
		float yaw = 0;
		float pitch = 0;
		boolean first = true;
		for (Gaze gaze : gazes) {
			if (t < gaze.from && !first) {
				break;
			}
			float[] to = gaze.at.apply(t);
			float part = first ? 1 : swings((t - gaze.from) / gaze.in);
			yaw += Mth.wrapDegrees(to[0] - yaw) * part;
			pitch += (to[1] - pitch) * part;
			first = false;
		}
		return new float[] {yaw + 0.9f * Mth.sin(t * 0.053f) + 0.45f * Mth.sin(t * 0.139f + 1), pitch + 0.6f * Mth.sin(t * 0.047f + 2) + 0.3f * Mth.sin(t * 0.121f)};
	}

	private static float swings(float x) {
		if (x >= 2.2f) {
			return 1;
		}
		float there = x >= 1 ? 1 : x * x * x * (10 - 15 * x + 6 * x * x);
		return there + (x > 0.6f ? 0.045f * Mth.sin((x - 0.6f) * Mth.PI / 0.8f) * (float) Math.exp(-(x - 0.6f) * 1.6f) * (1 - Shot.smooth(1.6f, 2.2f, x)) : 0);
	}

	/** Jumps out too far and settles. */
	private static float springs(float x) {
		return x <= 0 ? 0 : 1 - (float) Math.exp(-3.2f * x) * Mth.cos(x * 7);
	}

	Shot shot(float t) {
		if (outside(t)) {
			float part = (t - CUT) / (BACK - CUT);
			Vec3 eye = new Vec3(27.2 - 0.9 * part + 0.04 * Mth.sin(t * 0.05f), 68.5 + 0.03 * Mth.sin(t * 0.07f), 691.5);
			Vec3 to = me.place(t).add(1.5, 1.7, -0.9);
			return Shot.of(eye, to, 46);
		}
		float[] way = gaze(t);
		float along = (float) Mth.lerp(t - Mth.floor(t), gone[Math.max(0, Mth.floor(t))], gone[Math.max(0, Mth.floor(t)) + 1]);
		float goes = Mth.clamp((float) (me.place(t + 1).subtract(me.place(t - 1)).horizontalDistance() / 0.4), 0, 1);
		float bob = 0.07f * goes * Math.abs(Mth.sin(along * 1.9f));
		float sway = 0.05f * goes * Mth.sin(along * 1.9f);
		Vec3 ahead = Vec3.directionFromRotation(0, way[0]);
		Vec3 eye = head(t).add(ahead.scale(0.42)).add(-ahead.z * sway, bob, ahead.x * sway);
		return new Shot(eye, way[0], way[1] + 0.5f * goes * Mth.sin(along * 3.8f), 74);
	}

	// ---------------------------------------------------------------- how it is said

	private <T extends LivingEntity> T make(EntityType<T> type) {
		return type.create(level, EntitySpawnReason.LOAD);
	}

	private Actor actor(String name, LivingEntity body, double x, double z) {
		Actor actor = new Actor(name, body, x, z);
		all.add(actor);
		return actor;
	}

	private Actor golem(String name, double x, double z) {
		return actor(name, make(EntityType.IRON_GOLEM), x, z);
	}

	private Actor villager(String name, double x, double z) {
		Actor who = actor(name, make(EntityType.VILLAGER), x, z);
		who.steps = 9999;
		return who;
	}

	private Actor being(String name, Being.Kind kind, double x, double z, double scale, Item holds) {
		Being body = make(ThreeHours.BEING);
		body.kind = kind;
		if (holds != null) {
			body.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(holds));
		}
		Actor who = actor(name, body, x, z);
		who.whole = kind != Being.Kind.STEVE;
		who.nods = who.whole ? 14 : 60;
		scale(who, scale);
		return who;
	}

	private static void scale(Actor who, double scale) {
		who.body.getAttribute(Attributes.SCALE).setBaseValue(scale);
		who.body.refreshDimensions();
	}

	private Thing thing(Item item, Function<Float, Thing.Pose> pose) {
		Thing thing = new Thing(ThreeHours.THING, level);
		thing.stack = new ItemStack(item);
		thing.pose = pose;
		things.add(thing);
		return thing;
	}

	private void at(int t, Runnable does) {
		events.computeIfAbsent(t, x -> new ArrayList<>()).add(does);
	}

	private void sound(int t, net.minecraft.sounds.SoundEvent sound, java.util.function.Supplier<Vec3> where, float volume, float pitch) {
		at(t, () -> sound(sound, where.get(), volume, pitch));
	}

	private static void sound(net.minecraft.sounds.SoundEvent sound, Vec3 where, float volume, float pitch) {
		Scene.sound(sound, where, volume, pitch);
	}

	private static void particles(net.minecraft.core.particles.ParticleOptions what, Vec3 at, int many, double wide) {
		Scene.particles(what, at, many, wide);
	}
}
