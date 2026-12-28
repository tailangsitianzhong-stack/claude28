package com.arrowchain.client;

import com.arrowchain.Arena;
import com.arrowchain.Terrain;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * What happens, and when, in ticks; the same in every take, but for where the player stands when the first arrow goes past them. Places are
 * the stage's: right, up, ahead; those in the nether are counted from its portal.
 *
 * <p>Whoever a stray arrow hits has not been seen before: they are in the dark or in the fog at the end of its way, and the camera finds them
 * by following it.
 */
final class Script {
	/** One stray arrow: when it is shot and when it hits, and from when to when the one it has hit is seen to take it badly. */
	record Hit(int shot, int hits, int from, int to) {
		private static Hit of(int shot, int flies) {
			int hits = shot + flies;
			return new Hit(shot, hits, hits + 6, hits + 6 + Reaction.TICKS);
		}
	}

	/** How many run, one after the other. */
	static final int RUNNERS = 9;
	/** How far an arrow gets in a tick: slowly enough to follow it with the eyes. */
	private static final double SPEED = 2.2;
	static final Hit FIRST = Hit.of(80, 12);
	/** The first arrow goes past the player, and from here on the camera is on its own. */
	static final int PASSES = FIRST.shot + 4;
	static final Hit SECOND = Hit.of(FIRST.to + 20, 18);
	/** The cave is one brawl from here to the third arrow. */
	static final int BRAWL = SECOND.to;
	static final Hit THIRD = Hit.of(BRAWL + 66, 22);
	/** That one and its friends make for the portal. */
	static final int HELL = THIRD.to;
	/** Out of it they come, into the cave, and at everybody who is there. */
	static final int OUT = HELL + 18;
	static final Hit LAST = Hit.of(OUT + 80, 28);
	/** It turns round to see who that was, and comes. */
	static final int RISES = LAST.to;
	static final int RUSH = RISES + 26;
	/** Back in the cave, nobody moves. */
	static final int HUSH = RUSH + 7;
	/** The Wither comes out of the portal. */
	static final int BACK = HUSH + 18;
	/** They look at it, it looks at them, and then one after the other gets round eyes. */
	static final int STARE = BACK + 18;
	static final int WIDE = STARE + 5;
	static final int FLEE = STARE + 36;
	/** They are still running. */
	static final int END = FLEE + 47;

	/** Somebody hits somebody else with a sword at that moment. */
	record Blow(Actor by, Actor at, int t) {}

	/** How large the Wither is in the nether; smaller, it fits through the portal. */
	static final float BIG = 1.4f;

	final Actor a = new Actor("A", Actor.Kind.SKELETON);
	final Actor b = new Actor("B", Actor.Kind.SKELETON);
	final Actor c = new Actor("C", Actor.Kind.SKELETON);
	final Actor d = new Actor("D", Actor.Kind.SKELETON);
	final Actor e = new Actor("E", Actor.Kind.SKELETON);
	final Actor w1 = new Actor("W1", Actor.Kind.WITHER_SKELETON);
	final Actor w2 = new Actor("W2", Actor.Kind.WITHER_SKELETON);
	final Actor w3 = new Actor("W3", Actor.Kind.WITHER_SKELETON);
	final Actor wither = new Actor("WITHER", Actor.Kind.WITHER);
	final Actor me = new Actor("ME", Actor.Kind.PLAYER);
	final List<Actor> cave = List.of(a, b, c, d, e);
	final List<Actor> hell = List.of(w1, w2, w3);
	final List<Actor> all = List.of(a, b, c, d, e, w1, w2, w3, wither, me);
	final List<Flight> flights = new ArrayList<>();
	final List<Blow> blows = new ArrayList<>();
	final Flight first;
	final Flight second;
	final Flight third;
	final Flight last;
	/** Who is out of the portal first, when they flee. */
	private final Actor leader;

	/** player: where they are, asked at the moment at which an arrow is aimed at them. */
	Script(Supplier<Vec3> player) {
		// the fight: A keeps moving and shoots twice. The others have nothing to do with it and go their own ways
		a.at(0, 1.6, 10.5).at(20, 2.2, 8.0).at(48, -1.2, 6.8).at(74, 1.0, 7.4).looks(0, t -> t < PASSES ? player.get().add(0, 1.5, 0) : new Vec3(0, 1.4, -3));
		a.draws(18, 38).draws(57, FIRST.shot);
		b.at(0, 8.2, -12.6).away(0, 40).looks(0, new Vec3(14, 1, -14)).forward(52);
		b.walks(52, new Vec3(7, 0, -11), 0.10);
		c.at(0, -12, 28).looks(0, new Vec3(-20, 1, 24)).looks(SECOND.shot + 2, new Vec3(-16, 1.5, 33)).away(0, SECOND.shot + 1);
		d.at(0, -8, 26).away(0, SECOND.to + 6);
		e.at(0, -9, 26).away(0, SECOND.to);
		// not before the camera has turned round, and aside, so that the next arrows have a free way
		me.at(0, 4.2, 3.4).away(0, FIRST.hits);
		w1.there(0, -4.4, 30).forward(THIRD.shot - 8);
		w1.walks(THIRD.shot - 8, Actor.hell(-3, 28), 0.12);
		w2.there(0, 1.5, 37).away(0, HELL);
		w3.there(0, -6, 34).away(0, HELL);
		// far out over the lava, deep in the fog, with its back to all of this
		wither.put(0, hover(-24, 8.4, 45)).put(LAST.hits, hover(-24, 8, 44)).away(0, LAST.shot);
		wither.looks(0, hover(-46, 2, 70));

		fly(a, 38, 42, null, null, false); // aimed when it is shot
		first = fly(a, FIRST.shot, FIRST.hits, b, null, false);
		first.passes = PASSES;

		// B has had enough of A, who steps aside
		int i = 0;
		for (Actor looker : List.of(a, me)) {
			looker.looks(FIRST.hits + 2 + 3 * i++, b);
		}
		b.stays(FIRST.hits).looks(FIRST.hits + 4, a).draws(FIRST.to + 2, SECOND.shot);
		me.plays(FIRST.to, SECOND.hits + 4, b, FIRST.to, 3.4, 4.2, FIRST.to + 9, 4.7, 3.0, SECOND.shot + 3, 5.0, 4.6);
		me.blocks(SECOND.shot - 6, SECOND.shot + 7).hops(SECOND.shot + 4, 1.1f);
		a.stays(FIRST.hits);
		int stands = a.walks(FIRST.hits + 14, new Vec3(0.7, 0, 2.2), 0.13);
		a.looks(stands, b);
		int aside = SECOND.shot + 1;
		a.stays(aside).at(aside + 5, -1.6, 3.4).hops(aside, 0.8f);
		second = fly(b, SECOND.shot, SECOND.hits, c, null, false);
		follows(me, second);
		a.looks(aside + 5, second::line);
		i = 0;
		for (Actor looker : List.of(a, b, me)) {
			looker.looks(SECOND.hits + 2 + 2 * i++, c);
		}

		// everybody against everybody
		c.stays(SECOND.hits);
		wanders(a, BRAWL, -3.0, 6.4, -1.0, 8.0, -2.6, 10.6);
		wanders(b, BRAWL, 0.4, -5.0, 2.9, -2.6, 2.6, -1.2);
		// those from the back of the cave come out of the dark to see what is going on
		runs(c, BRAWL, 0.46, -8.5, 20, -6.0, 14, -5.0, 9.4);
		runs(e, BRAWL + 3, 0.42, -6.8, 19, -4.4, 15.4, -3.0, 14.4);
		runs(d, BRAWL + 12, 0.36, -5.6, 23.6, -3.4, 21.0, -1.6, 19.4, 0.3, 17.6);
		// the player goes for A, once with a jump, and has the shield up in between
		me.plays(BRAWL + 2, THIRD.shot, a, BRAWL + 2, 0.6, 5.4, BRAWL + 11, -0.8, 7.0, BRAWL + 25, -1.6, 8.7, BRAWL + 40, -0.7, 8.3, BRAWL + 46, -2.0, 8.9, BRAWL + 55, -1.0, 7.2);
		me.looks(BRAWL + 1, a).blocks(BRAWL + 28, BRAWL + 35).hops(BRAWL + 33, 1.1f);
		strikes(me, a, BRAWL + 24, BRAWL + 39, BRAWL + 52);
		a.sways(BRAWL + 32, THIRD.shot);
		c.sways(BRAWL + 38, THIRD.shot);
		e.sways(BRAWL + 38, THIRD.shot);
		brawl(BRAWL + 10, THIRD.shot - 16, 3, cave, cave);
		b.looks(THIRD.shot - 16, d).draws(THIRD.shot - 15, THIRD.shot);
		d.looks(THIRD.shot - 14, b);
		d.stays(THIRD.shot + 1).at(THIRD.shot + 6, 3.2, 17.6).hops(THIRD.shot + 1, 0.8f);
		w1.looks(THIRD.shot + 6, hell(-9, 1.5, 34));
		third = fly(b, THIRD.shot, THIRD.hits, w1, null, true);
		follows(me, third);
		w1.looks(THIRD.hits + 4, hell(0, 1.5, 0));

		// it is not going to stand for that, nor are its friends: through the portal they come
		int[] comes = {OUT + 5, OUT + 10, OUT + 16};
		double[] lanes = {0.2, -0.7, 0.6};
		List<Actor> gang = List.of(w1, w3, w2);
		for (i = 0; i < gang.size(); i++) {
			Actor who = gang.get(i);
			who.forward(HELL + i);
			who.walks(HELL + i, Actor.hell(lanes[i], 3), 0.56);
			who.away(OUT + 1, comes[i]);
			who.stays(OUT).at(comes[i] - 1, lanes[i], 21.9).at(comes[i], lanes[i], 21.6);
			who.fights(HELL + 4, LAST.hits);
		}
		me.plays(THIRD.hits, OUT, null, THIRD.hits, 1.8, 6.0);
		me.looks(OUT + 4, w1);
		w1.looks(runs(w1, comes[0], 0.46, 1.0, 17.0, 2.6, 11.2), me);
		w3.looks(runs(w3, comes[1], 0.46, -1.0, 17.0, -1.6, 12.0), a);
		w2.looks(runs(w2, comes[2], 0.40, 0.8, 18.8, 2.0, 18.0), d);
		// those in the cave had not reckoned with them
		runs(b, OUT + 4, 0.30, 0.8, 7.8);
		runs(e, OUT + 14, 0.32, -0.4, 13.4, 4.5, 14.0);
		d.stays(OUT + 6).at(OUT + 10, 3.4, 17.0).hops(OUT + 6, 0.8f);
		runs(d, OUT + 50, 0.36, 0.6, 15.2, -0.8, 13.8);
		// round W1, in and out again
		me.plays(OUT + 6, LAST.shot, w1, OUT + 6, 1.6, 8.7, OUT + 30, 1.9, 9.4, OUT + 35, 0.8, 9.2, OUT + 43, 1.7, 8.6, OUT + 47, 2.1, 9.3, OUT + 52, 3.4, 9.2, OUT + 60, 2.3, 8.4,
				OUT + 64, 2.0, 9.3, OUT + 70, 1.2, 8.8);
		me.blocks(OUT + 12, OUT + 24).blocks(OUT + 36, OUT + 44).hops(OUT + 44, 1.1f).hops(OUT + 61, 1.1f);
		for (Actor who : List.of(a, b, c, w1, w3)) {
			who.sways(OUT + 28, LAST.shot);
		}
		strikes(w2, d, OUT + 31, OUT + 43);
		strikes(w3, a, OUT + 34, OUT + 47, OUT + 62);
		strikes(w1, me, OUT + 40, OUT + 58);
		strikes(me, w1, OUT + 33, OUT + 49, OUT + 66);
		int shot = LAST.shot;
		brawl(OUT - 8, OUT + 4, 3, List.of(a, b, c), List.of(c, a, b, e));
		brawl(OUT + 14, shot - 14, 3, List.of(b, c, d, a), List.of(w1, w3, w2, a, w3, c, w1));
		e.looks(shot - 18, w2).draws(shot - 16, shot);
		w2.looks(shot - 16, e);
		w2.stays(shot + 1).at(shot + 6, -0.6, 17.4).hops(shot + 1, 0.8f);
		last = fly(e, LAST.shot, LAST.hits, wither, null, true);
		follows(me, last);
		for (Flight followed : List.of(first, second, third, last)) {
			followed.plain = true;
		}

		// what was that on the other side?
		w2.walks(LAST.hits, new Vec3(-2.2, 0, 15.4), 0.2);
		me.plays(LAST.shot + 2, LAST.hits + 28, null, LAST.shot + 2, 0.6, 11.4);
		i = 0;
		for (Actor who : all) {
			if (who != wither) {
				who.stays(LAST.hits + 30);
				who.looks(HUSH - 4 + i * 5 % 13, new Vec3(0, 1.5, Terrain.GATE)).looks(BACK + 1 + i++ * 3 % 7, wither);
			}
		}
		me.plays(BACK + 3, BACK + 14, wither, BACK + 3, 0.4, 10.2);
		wither.put(RISES, hover(-24, 8, 44)).put(RUSH, hover(-23.4, 7.8, 43)).put(HUSH + 4, hover(-12, 6, 23)).away(HUSH + 1, BACK);
		wither.looks(RISES - 6, hell(0, 4, 0));
		// and out it comes as well
		wither.put(BACK - 6, new Vec3(0, 0, 26)).put(BACK, new Vec3(0, 0, 23.5)).put(BACK + 10, new Vec3(0, 1.0, 19.6)).put(FLEE + 4, new Vec3(0, 1.4, 18.8));
		wither.put(END + 9, new Vec3(-0.4, 1.9, 0.5));
		wither.looks(BACK - 8, t -> wither.place(t).add(0.3, -0.7, -9));

		// all of them out of there, those who are nearest to the way out first
		List<Actor> order = List.of(b, me, c, a, w1, w3, d, e, w2);
		leader = order.getFirst();
		for (i = 0; i < order.size(); i++) {
			Actor who = order.get(i);
			int pops = pops(i * 4 % 9);
			who.hops(pops, 0.35f);
			who.wide.add(new Actor.Span(pops, END + 99));
			int goes = FLEE + i * 7 % 5;
			who.forward(goes);
			// down the whole cave, each a little differently, and out of the picture before they are anywhere
			double off = new double[] {0.4, -1.6, -2.6, -0.6, 2.4, 1.2, 0.0, 2.8, -1.8}[i];
			double speed = new double[] {0.40, 0.43, 0.42, 0.45, 0.44, 0.47, 0.50, 0.49, 0.52}[i];
			int t = goes;
			double from = who.place(goes).z;
			for (double[] by : new double[][] {{-0.6, 11}, {-0.8, 5}, {0.2, -1}, {1.2, -7}, {1.6, -11.5}}) {
				if (by[1] < from - 1.5) {
					t = who.walks(t, new Vec3(by[0] + off * (0.8 + 0.25 * Math.sin(by[1] + i)), 0, by[1]), speed);
				}
			}
			who.panics.add(new Actor.Span(goes, END + 99));
			if (who == me) {
				who.hops(goes + 13, 1.1f).hops(goes + 27, 1.1f);
			}
			if (i % 4 == 1) { // is it still there?
				who.looks(goes + 18, wither).forward(goes + 30);
			}
		}
	}

	/** In the nether, so far above the ground at its portal. */
	private static Vec3 hover(double right, double up, double ahead) {
		return Actor.hell(right, ahead).add(0, up, 0);
	}

	private static Vec3 hell(double right, double up, double ahead) {
		return hover(right, up, ahead);
	}

	private Flight fly(Actor by, int from, int to, Actor hits, Vec3 end, boolean through) {
		Flight flight = new Flight(by, from, to, hits, end, through);
		flights.add(flight);
		return flight;
	}

	/** Follows it with the eyes, and once it has gone into the portal, looks at that. */
	private static void follows(Actor who, Flight arrow) {
		who.looks(arrow.from, t -> arrow.through && arrow.line(t).z > Terrain.GATE ? new Vec3(0, 1.5, Terrain.GATE) : arrow.line(t));
	}

	/** Goes from one place to the next, in even steps up to the next stray arrow, and stops there. */
	private static void wanders(Actor who, int from, double... places) {
		who.stays(from);
		for (int i = 0; i < places.length; i += 2) {
			who.put(from + 14 + i * 7, new Vec3(places[i], 0, places[i + 1]));
		}
	}

	/** Runs from one place to the next; the moment of arrival. */
	private static int runs(Actor who, int from, double speed, double... places) {
		int t = from;
		for (int i = 0; i < places.length; i += 2) {
			t = who.walks(t, new Vec3(places[i], 0, places[i + 1]), speed);
		}
		return t;
	}

	/** When the eyes of the one at that place in the order go round: one by one, faster and faster. */
	static int pops(int i) {
		return WIDE + Math.round(18 * (1 - (float) Math.pow(1 - i / (float) RUNNERS, 1.6)));
	}

	/** Hits somebody with the sword, more than once. */
	private void strikes(Actor by, Actor at, int... when) {
		for (int t : when) {
			blows.add(new Blow(by, at, t));
			if (!at.blocks(t)) {
				at.shoved(t, by.place(t), 0.6);
			}
		}
	}

	/** One after the other shoots at one of those, every few ticks, if nothing is in the way. */
	private void brawl(int from, int to, int every, List<Actor> who, List<Actor> whom) {
		int n = who.size();
		int m = whom.size();
		for (int i = 0, t = from; t <= to; i++, t += every) {
			Actor by = who.get(i % n);
			for (int k = 0; k < m; k++) {
				Actor at = whom.get((i + 1 + i / n % (m - 1) + k) % m);
				if (by == at || by.away(t - 9)) {
					continue;
				}
				int flies = Math.max(2, (int) Math.round(by.place(t).distanceTo(at.place(t)) / SPEED));
				Flight flight = new Flight(by, t, t + flies, at, null, false);
				if (!flight.free()) {
					continue;
				}
				flights.add(flight);
				by.looks(Math.max(from - 10, t - 11), at).draws(Math.max(from - 10, t - 10), t);
				if (i % 3 == 1 && at.kind == Actor.Kind.SKELETON && at != b) {
					at.hops(t + 2, 0.7f);
				}
				break;
			}
		}
	}

	/** What the camera sees at that moment; null while it is the player's. */
	Shot shot(Arena.Stage stage, float t, Shot own) {
		if (t < PASSES) {
			return null;
		}
		if (t < FIRST.hits - 0.3f) {
			// the player's own eyes go round with it, and then after it
			float passes = Shot.of(own.eye(), Flight.world(stage, first.line(PASSES)), 70).yaw();
			Shot sees = Shot.of(own.eye(), Flight.world(stage, first.line(t + 0.6f)), own.fov());
			float turned = Mth.wrapDegrees(passes - own.yaw()) + Mth.wrapDegrees(sees.yaw() - passes);
			float round = smooth(PASSES - 0.5f, PASSES + 3.5f, t);
			Shot looks = new Shot(own.eye(), own.yaw() + turned * round, Mth.lerp(round, own.pitch(), sees.pitch()), own.fov());
			return looks.towards(first.chase(stage, t, 66), smooth(PASSES + 2.5f, FIRST.hits - 1.0f, t));
		}
		if (t < FIRST.to) {
			return front(stage, b, first, t, FIRST);
		}
		if (t < SECOND.hits - 0.5f) {
			return second.chase(stage, t, 68);
		}
		if (t < SECOND.to) {
			return front(stage, c, second, t, SECOND);
		}
		if (t < THIRD.shot - 14) {
			float part = (t - BRAWL) / (THIRD.shot - 14 - BRAWL);
			return see(stage, new Vec3(3.5 + 0.2 * part, 2.7 - 0.4 * part, -1.6 + 3.4 * part), new Vec3(-1.5, 0.8, 9.5), 60);
		}
		if (t < THIRD.hits - 0.5f) {
			return third.chase(stage, t, 70);
		}
		if (t < THIRD.to) {
			return front(stage, w1, third, t, THIRD);
		}
		if (t < OUT) {
			// here they come
			return see(stage, hover(0.2, 1.5, 17.0), hover(-2.9, 1.3, 27), 58);
		}
		if (t < LAST.shot - 14) {
			float part = (t - OUT) / (LAST.shot - 14 - OUT);
			return see(stage, new Vec3(-3.6 + 0.6 * part, 3.0 - 0.3 * part, 4.6 + 1.6 * part), new Vec3(0.9, 0.7, 15.5), 60);
		}
		if (t < LAST.hits - 0.5f) {
			return last.chase(stage, t, 68);
		}
		if (t < HUSH) {
			// it has its back to them, and then it has not; and then it comes, close past the camera
			float near = smooth(RISES, RUSH, t);
			Vec3 from = wither.place(Math.min(t, RUSH - 2));
			Vec3 at = wither.place(Math.min(t, RUSH + 3)).add(0, Mth.lerp(near, 3.0, 3.4), 0);
			Vec3 eye = from.add(new Vec3(0.61, 0, -0.79).scale(12 - 2.5 * near)).add(0, 3.4 - 1.4 * near, 0);
			return Shot.of(Flight.world(stage, eye), Flight.world(stage, at), 56 - 8 * near);
		}
		if (t < STARE) {
			// they, and what they look at
			float near = smooth(HUSH, BACK, t);
			return see(stage, new Vec3(-2.6 + 0.4 * near, 2.5, 4.2 + 1.0 * near), new Vec3(0.2, 1.7, 20), 60 - 6 * near);
		}
		if (t < FLEE) {
			// what it sees
			float near = smooth(WIDE, WIDE + 24, t);
			return see(stage, new Vec3(1.4 - 0.3 * near, 2.5 - 0.3 * near, 18.6 - 0.9 * near), new Vec3(-0.2, 0.7, 10.5), 62 - 6 * near);
		}
		// just before them, all the way
		double runs = Math.max(-10.2, Math.min(13.0, smoothLeader(t) - 4.4));
		double up = ground(runs);
		return see(stage, new Vec3(0.3 + 0.4 * Math.sin(t * 0.05) + 1.1 * smooth(-3, -10, (float) runs), up + 1.75 + 0.05 * Math.sin(t * 0.9), runs), new Vec3(-0.2, up * 0.5 + 1.75, runs + 9), 72);
	}

	/** Where the first of them is, without the bumps. */
	private double smoothLeader(float t) {
		double sum = 0;
		for (int off = -6; off <= 6; off++) {
			sum += Math.min(18.0, leader.place(t + off).z) / 13;
		}
		return sum;
	}

	private static double ground(double ahead) {
		double sum = 0;
		for (int off = -6; off <= 6; off++) {
			sum += Terrain.floor(0.2, ahead + off * 0.5, 0) / 13;
		}
		return sum;
	}

	/** The face of somebody who has just been hit, from beside where the arrow has come from, and slowly closer. */
	private static Shot front(Arena.Stage stage, Actor who, Flight by, float t, Hit hit) {
		Vec3 face = who.place(hit.hits).add(0, 1.35, 0);
		Vec3 back = by.way(hit.hits).multiply(-1, 0, -1).normalize();
		Vec3 eye = null;
		for (int turn : new int[] {24, -24, 40, -40, 8, -8, 60, -60}) {
			eye = face.add(back.yRot((float) Math.toRadians(turn)).scale(2.3)).add(0, 0.45, 0);
			if (Terrain.free(eye, face) && !Terrain.rock(eye.add(back.scale(0.3)))) {
				break;
			}
		}
		return Shot.of(Flight.world(stage, eye), Flight.world(stage, face), 72 - 0.1f * (t - hit.hits));
	}

	private static Shot see(Arena.Stage stage, Vec3 eye, Vec3 at, float fov) {
		return Shot.of(Flight.world(stage, eye), Flight.world(stage, at), fov);
	}

	static float smooth(float from, float to, float at) {
		float part = Mth.clamp((at - from) / (to - from), 0.0f, 1.0f);
		return part * part * (3.0f - 2.0f * part);
	}

	/** Whether somebody is out of the picture: elsewhere, or replaced by how they take it. */
	boolean hidden(Actor who, float t) {
		return who.away(t) || Reaction.shows(this, who, t);
	}
}
