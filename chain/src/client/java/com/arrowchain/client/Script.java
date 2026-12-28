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
	/** How far an arrow gets in a tick: as fast as from a player's bow. */
	private static final double SPEED = 3.0;
	static final Hit FIRST = Hit.of(80, 8);
	/** The first arrow goes past the player, and from here on the camera is on its own. */
	static final int PASSES = FIRST.shot + 3;
	static final Hit SECOND = Hit.of(FIRST.to + 20, 14);
	/** The cave is one brawl from here to the third arrow. */
	static final int BRAWL = SECOND.to;
	static final Hit THIRD = Hit.of(BRAWL + 66, 16);
	/** And so is the nether. */
	static final int HELL = THIRD.to;
	static final Hit LAST = Hit.of(HELL + 72, 16);
	/** It turns round to see who that was. */
	static final int RISES = LAST.to;
	/** They look at it, it looks at them, and then one after the other gets round eyes. */
	static final int STARE = RISES + 30;
	static final int WIDE = STARE + 8;
	static final int FLEE = STARE + 40;
	static final int CAVE = FLEE + 34;
	/** The Wither comes after them. */
	static final int BACK = CAVE + 30;
	/** They are still running. */
	static final int END = CAVE + 73;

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
		w2.there(0, 8, 36).away(0, HELL + 6);
		w3.there(0, -6, 33).away(0, HELL + 3);
		// far out over the lava, deep in the fog, with its back to all of this
		wither.put(0, hover(-27, 4.4, 45)).put(LAST.hits, hover(-27, 4.0, 44)).away(0, LAST.shot);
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
		a.stays(FIRST.hits);
		int stands = a.walks(FIRST.hits + 14, new Vec3(0.7, 0, 2.2), 0.13);
		a.looks(stands, b);
		int aside = SECOND.shot + 1;
		a.stays(aside).at(aside + 5, -1.6, 3.4).hops(aside, 0.8f);
		second = fly(b, SECOND.shot, SECOND.hits, c, null, false);
		i = 0;
		for (Actor looker : List.of(a, b, me)) {
			looker.looks(SECOND.hits + 2 + 2 * i++, c);
		}

		// everybody against everybody
		me.ducks(BRAWL + 22, THIRD.to);
		wanders(me, BRAWL + 2, 1.8, 4.6, -2.2, 3.6);
		c.stays(SECOND.hits);
		wanders(a, BRAWL, -3.0, 6.4, -1.0, 8.0, -2.6, 10.6);
		wanders(b, BRAWL, 0.4, -5.0, 2.9, -2.6, 2.6, -1.2);
		// those from the back of the cave come out of the dark to see what is going on
		runs(c, BRAWL, 0.46, -8.5, 20, -6.0, 14, -5.0, 9.4);
		runs(e, BRAWL + 3, 0.42, -6.8, 19, -4.4, 15.4, -3.0, 14.4);
		runs(d, BRAWL + 12, 0.36, -5.6, 23.6, -3.4, 21.0, -1.6, 19.4, 0.3, 17.6);
		brawl(BRAWL + 10, THIRD.shot - 16, 3, cave, cave);
		b.looks(THIRD.shot - 16, d).draws(THIRD.shot - 15, THIRD.shot);
		d.looks(THIRD.shot - 14, b);
		d.stays(THIRD.shot + 1).at(THIRD.shot + 6, 3.2, 17.6).hops(THIRD.shot + 1, 0.8f);
		w1.looks(THIRD.shot + 6, hell(-9, 1.5, 34));
		third = fly(b, THIRD.shot, THIRD.hits, w1, null, true);
		w1.looks(THIRD.hits + 4, hell(0, 1.5, 0));

		// on through the portal, still at it
		double[][] out = {{-4.2, 6.0}, {0.6, 6.8}, {3.0, 4.6}, {4.9, 8.2}, {-2.2, 9.6}, {2.6, 11.2}};
		List<Actor> gang = List.of(me, a, e, b, c, d);
		int[] behind = {0, 6, 9, 17, 21, 24};
		for (i = 0; i < gang.size(); i++) {
			Actor who = gang.get(i);
			int comes = HELL + 4 + behind[i];
			double lane = 0.7 * (i % 3 - 1);
			who.away(THIRD.hits - 2, comes);
			who.stays(THIRD.hits - 2).there(comes - 1, lane, 0.1).there(comes, lane, 0.3).forward(comes - 1);
			int there = who.walks(comes, Actor.hell(out[i][0], out[i][1]), 0.30 + 0.03 * (i * 5 % 4));
			who.looks(there, who == me ? w3 : hell.get(i % 3));
		}
		me.ducks(HELL + 40, LAST.hits + 2);
		// W1 goes for those who come out; W2 has hit W3 by mistake, or not
		int shot = LAST.shot;
		w1.forward(HELL);
		w1.looks(runs(w1, HELL, 0.48, -2.6, 20, -1.4, 13, -0.2, 9.0), a);
		w2.forward(HELL);
		w2.looks(runs(w2, HELL + 6, 0.50, 5.6, 26, 3.0, 17, 2.6, 13.8), w3);
		w3.forward(HELL);
		w3.looks(runs(w3, HELL + 3, 0.47, -3.6, 25, -0.4, 18, 0.7, 14.8), w2);
		for (Actor who : hell) {
			who.fights(HELL + 4, LAST.hits);
		}
		strikes(w2, w3, HELL + 56, HELL + 68);
		strikes(w3, w2, HELL + 62);
		strikes(w1, a, HELL + 46, HELL + 54);
		brawl(HELL + 30, shot - 14, 3, List.of(b, d, c, a), List.of(w1, a, w3, d, w2, b, w1, c));
		e.looks(shot - 18, w1).draws(shot - 16, shot);
		w1.looks(shot - 16, e);
		w1.stays(shot - 5).there(shot, -2.4, 10.2).hops(shot - 5, 0.6f);
		last = fly(e, LAST.shot, LAST.hits, wither, null, false);
		for (Flight followed : List.of(first, second, third, last)) {
			followed.plain = true;
		}

		// nobody moves
		i = 0;
		for (Actor who : all) {
			if (who != wither) {
				who.stays(LAST.hits + 1);
				who.looks(LAST.hits + 3 + i++ * 5 % 13, wither);
			}
		}
		wither.put(RISES, hover(-27, 4.0, 44)).put(STARE + 6, hover(-25, 4.6, 41)).put(CAVE, hover(-2.5, 2.6, 11));
		wither.looks(RISES - 6, me);

		// all of them out of there, those who are nearest first
		List<Actor> order = List.of(e, a, b, me, c, d, w1, w3, w2);
		leader = order.getFirst();
		for (i = 0; i < order.size(); i++) {
			Actor who = order.get(i);
			int pops = pops(i);
			who.hops(pops, 0.35f);
			who.wide.add(new Actor.Span(pops, END + 99));
			double lane = (i % 3 - 1) * 0.75;
			int goes = FLEE + i * 7 % 5 + i / 3 * 2;
			who.forward(goes);
			int gate = who.walks(goes, Actor.hell(lane, 1.6), 0.42);
			int gone = who.walks(gate, Actor.hell(lane, 0.0), 0.42);
			int comes = CAVE + new int[] {2, 6, 8, 13, 15, 19, 22, 27, 29}[i];
			who.away(gone, comes);
			who.stays(gone).at(comes - 1, lane, 21.9).at(comes, lane, 21.6);
			// down the whole cave, each a little differently, and out of the picture before they are anywhere
			double off = new double[] {0.4, -1.8, 2.0, 0.2, -2.6, 2.7, -0.9, 1.4, -2.1}[i];
			double speed = 0.43 + new double[] {0.0, 0.02, 0.01, 0.045, 0.03, 0.02, 0.05, 0.04, 0.06}[i];
			int t = who.walks(comes, new Vec3(lane * 1.4 - 0.4, 0, 17), speed);
			for (double[] by : new double[][] {{-0.6, 11}, {-0.8, 5}, {0.2, -1}, {1.2, -7}, {1.6, -11.5}}) {
				t = who.walks(t, new Vec3(by[0] + off * (0.8 + 0.25 * Math.sin(by[1] + i)), 0, by[1]), speed);
			}
			who.panics.add(new Actor.Span(goes, END + 99));
			if (i % 4 == 1) { // is it still there?
				who.looks(comes + 30, wither).forward(comes + 42);
			}
		}
		wither.put(BACK - 6, new Vec3(0, 0.0, 26)).put(BACK, new Vec3(0, 0.0, 23.5)).put(BACK + 10, new Vec3(0, 0.8, 18)).put(END + 9, new Vec3(-0.4, 1.9, 0.5));
		wither.away(CAVE + 1, BACK);
		wither.looks(BACK - 8, t -> wither.place(t).add(0.3, -0.7, -9));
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

	/** Goes from one place to the next, in even steps up to the next stray arrow, and stops there. */
	private static void wanders(Actor who, int from, double... places) {
		who.stays(from);
		Vec3 base = who.place(from);
		for (int i = 0; i < places.length; i += 2) {
			who.put(from + 14 + i * 7, new Vec3(places[i], Terrain.at(base.y) == Terrain.NETHER ? Terrain.ABOVE : 0, places[i + 1]));
		}
	}

	/** Runs from one place to the next, in the piece they are in; the moment of arrival. */
	private static int runs(Actor who, int from, double speed, double... places) {
		double base = Terrain.at(who.place(from).y) == Terrain.NETHER ? 1 : 0;
		int t = from;
		for (int i = 0; i < places.length; i += 2) {
			t = who.walks(t, new Vec3(places[i], base * Terrain.ABOVE, places[i + 1] + base * Terrain.GATE), speed);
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
			// round with the arrow and after it, out of the player's own eyes
			return own.towards(first.chase(stage, t, 66), smooth(PASSES, PASSES + 3.5f, t));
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
			return see(stage, new Vec3(3.6 - 0.8 * part, 3.2, -5.6 + 1.2 * part), new Vec3(-1.2, 0.7, 8.0), 58);
		}
		if (t < THIRD.hits - 0.5f) {
			return third.chase(stage, t, 70);
		}
		if (t < THIRD.to) {
			return front(stage, w1, third, t, THIRD);
		}
		if (t < LAST.shot - 14) {
			float part = (t - HELL) / (LAST.shot - 14 - HELL);
			return see(stage, hover(8.6 - 0.8 * part, 3.7 - 0.4 * part, 2.8 + 1.0 * part), hover(-2.6, 0.9, 11.5), 62);
		}
		if (t < LAST.hits - 0.5f) {
			return last.chase(stage, t, 68);
		}
		if (t < STARE) {
			// it has its back to them, and then it has not
			float near = smooth(RISES, STARE, t);
			Vec3 at = wither.place(t).add(0, Mth.lerp(near, 3.0, 3.4), 0);
			Vec3 eye = wither.place(t).add(new Vec3(0.61, 0, -0.79).scale(12 - 2.5 * near)).add(0, 3.4 - 1.4 * near, 0);
			return Shot.of(Flight.world(stage, eye), Flight.world(stage, at), 56 - 8 * near);
		}
		if (t < FLEE) {
			// what it sees
			float near = smooth(WIDE, WIDE + 24, t);
			return see(stage, hover(-4.4 + 0.5 * near, 3.0 - 0.4 * near, 18.6 - 1.0 * near), hover(1.0, 1.4, 9.0), 54 - 6 * near);
		}
		if (t < CAVE) {
			return see(stage, hover(3.4, 1.7, 1.2), hover(-1.6, 1.9, 12), 78);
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
			sum += Math.min(18.0, leader.place(Math.max(t + off, CAVE + 2)).z) / 13;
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
