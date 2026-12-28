package com.arrowchain.client;

import com.arrowchain.Arena;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * What happens, and when, in ticks; the same in every take, but for where the player stands when the first arrow goes past them. Places are
 * the stage's: right, up, ahead.
 */
final class Script {
	/** One stray arrow: when it is shot and when it hits, and from when to when the one it has hit is seen to take it badly. */
	record Hit(int shot, int hits, int from, int to) {
		private static Hit of(int shot, int flies) {
			int hits = shot + flies;
			return new Hit(shot, hits, hits + 7, hits + 7 + Reaction.TICKS);
		}
	}

	/** How many run, one after the other. */
	static final int RUNNERS = 9;
	static final Hit FIRST = Hit.of(80, 24);
	/** The first arrow goes past the player, and from here on the camera is on its own. */
	static final int PASSES = FIRST.shot + 6;
	static final Hit SECOND = Hit.of(FIRST.to + 18, 20);
	/** The cave is one brawl from here to the third arrow. */
	static final int BRAWL = SECOND.to;
	static final Hit THIRD = Hit.of(BRAWL + 62, 28);
	/** And so is the nether. */
	static final int HELL = THIRD.to;
	static final Hit LAST = Hit.of(HELL + 58, 26);
	static final int RISES = LAST.to;
	/** They look at it, it looks at them, and then one after the other gets round eyes. */
	static final int STARE = RISES + 26;
	static final int FLEE = STARE + 44;
	static final int WIDE = STARE + 9;
	static final int CAVE = FLEE + 38;
	/** They think it is over. */
	static final int RELIEF = CAVE + 54;
	/** The Wither comes after them. */
	static final int BACK = CAVE + 74;
	static final int TURN = BACK + 16;
	/** And at last all their faces. */
	static final int FACES = BACK + 40;
	static final int END = FACES + 42;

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

	/** player: where they are, asked at the moment at which an arrow is aimed at them. */
	Script(Supplier<Vec3> player) {
		// the fight: A keeps moving and shoots twice
		a.at(0, 0.6, 10).at(20, 1.0, 7.2).at(50, -0.9, 6.6).at(74, 0.3, 7.0).looks(0, t -> t < PASSES ? player.get().add(0, 1.5, 0) : new Vec3(0, 1.4, -3));
		a.draws(18, 38).draws(56, FIRST.shot);
		b.at(0, -1.5, -3).looks(0, -2.6, 1.0, -6.0);
		c.at(0, 3.0, 14).looks(0, 3.6, 1.2, 18);
		d.at(0, -4.0, 12.5).looks(0, -5.5, 0.9, 14.5);
		e.at(0, 4.4, 10.5).looks(0, 6.0, 1.0, 11.5);
		// not before the camera has turned round, and aside, so that the next arrows have a free way
		me.at(0, -3.1, 1.6).away(0, FIRST.hits - 5);
		w1.at(0, 0.6, 40.5).looks(0, 0.4, 1.4, 54);
		w2.at(0, -3.4, 44).looks(0, -1.2, 1.6, 54);
		w3.at(0, 3.4, 45).looks(0, 1.4, 1.6, 54);
		wither.at(0, 0, -1.1, 53.6).looks(0, 0, 2.0, 40);

		fly(a, 38, 44, null, null, false); // aimed when it is shot
		first = fly(a, FIRST.shot, FIRST.hits, b, null, false);
		first.passes = PASSES;

		// B has had enough of A, who steps aside
		for (Actor looker : List.of(a, c, d, e, me)) {
			looker.looks(FIRST.hits + 2, b);
		}
		c.looks(FIRST.to - 4, 3.6, 1.2, 18); // it is none of their business
		b.looks(FIRST.to, a).draws(FIRST.to + 2, SECOND.shot);
		int aside = SECOND.shot + 7;
		a.stays(aside).at(aside + 4, -1.3, 7.2).hops(aside);
		second = fly(b, SECOND.shot, SECOND.hits, c, null, false);
		for (Actor looker : List.of(a, b, d, e, me)) {
			looker.looks(SECOND.hits + 2, c);
		}

		// everybody against everybody
		me.ducks(BRAWL + 8, THIRD.to);
		me.stays(BRAWL + 8);
		wanders(a, BRAWL, -1.3, 7.2, -2.8, 10.6, -1.8, 12.4, -3.0, 11.4);
		wanders(b, BRAWL, -1.5, -3, 0.4, 0.4, 0.9, 1.6, -0.7, 2.4);
		wanders(c, BRAWL, 3.0, 14, 2.2, 11.4, 3.6, 9.8, 3.2, 12.0);
		wanders(d, BRAWL, -4.0, 12.5, -4.3, 8.6, -3.4, 6.2, -4.2, 6.8);
		wanders(e, BRAWL, 4.4, 10.5, 3.2, 4.4, 4.4, 3.6, 3.8, 7.0);
		brawl(BRAWL + 12, THIRD.shot - 14, 3, cave, cave);
		b.looks(THIRD.shot - 16, 0, 1.5, 17.5).draws(THIRD.shot - 15, THIRD.shot);
		third = fly(b, THIRD.shot, THIRD.hits, w1, null, true);

		// on through the portal, still at it
		double[][] out = {{-4.0, 37.6}, {-1.1, 36.9}, {2.6, 37.2}, {4.4, 39.2}, {-2.8, 39.8}, {0.4, 35.2}};
		List<Actor> gang = List.of(me, a, b, c, d, e);
		for (int i = 0; i < gang.size(); i++) {
			Actor who = gang.get(i);
			int comes = HELL + 6 + i * 4;
			who.away(THIRD.hits - 4, comes);
			who.stays(THIRD.hits - 4).at(comes - 1, 0, 32.4).at(comes, 0.2 * (i % 3 - 1), 32.6).forward(comes - 1);
			int there = who.walks(comes, out[i][0], out[i][1], 0.36);
			who.looks(there, who == me ? w3 : hell.get(i % 3));
		}
		me.ducks(HELL + 30, LAST.hits + 2);
		for (Actor looker : List.of(w2, w3)) {
			looker.looks(THIRD.hits + 3, w1);
		}
		// W1 goes for A; W2 has hit W3 by mistake, or not
		int shot = LAST.shot;
		w1.looks(HELL, a);
		wanders(w1, HELL + 6, 0.6, 40.5, -0.7, 38.7, 0.4, 38.7);
		wanders(w2, HELL + 2, -3.4, 44, -0.8, 43.8, 1.7, 43.6);
		wanders(w3, HELL + 2, 3.4, 45, 3.9, 43.2, 3.3, 42.8);
		w2.looks(HELL + 2, w3);
		w3.looks(HELL + 2, w2);
		for (Actor who : hell) {
			who.fights(HELL + 4, LAST.hits);
		}
		strikes(w2, w3, HELL + 22, HELL + 42, shot + 2);
		strikes(w3, w2, HELL + 32, HELL + 51);
		strikes(w1, a, HELL + 27, HELL + 35);
		brawl(HELL + 24, shot - 12, 3, List.of(b, d, c, a), List.of(w1, a, w3, d, w2, b, w1, c));
		e.looks(shot - 18, w1).draws(shot - 16, shot);
		w1.looks(shot - 16, e);
		w1.stays(shot).at(shot + 4, -1.3, 38.8).hops(shot);
		last = fly(e, LAST.shot, LAST.hits, wither, null, false);
		for (Flight followed : List.of(first, second, third, last)) {
			followed.plain = true;
		}

		// nobody moves
		for (int i = 0; i < all.size(); i++) {
			Actor who = all.get(i);
			if (who != wither) {
				who.looks(LAST.hits + 1 + i % 4, wither);
			}
		}
		wither.stays(RISES).at(RISES + 24, 0, 0.5, 53.2);
		wither.looks(RISES, 0, 1.2, 38);
		wither.stays(FLEE + 4).at(CAVE, 0, 0.8, 43.0);

		// all of them out of there, those who are nearest first
		List<Actor> order = List.of(e, a, b, me, c, d, w1, w3, w2);
		double[][] rest = {{1.5, 10.6}, {-1.7, 10.4}, {2.7, 9.4}, {-1.3, 8.4}, {3.9, 11.4}, {-3.2, 11.6}, {1.6, 13.0}, {3.0, 13.2}, {-1.9, 13.0}};
		int[] left = {-1, 0, 1};
		for (int i = 0; i < order.size(); i++) {
			Actor who = order.get(i);
			int pops = pops(i);
			who.hops(pops, 0.35f);
			who.wide.add(new Actor.Span(pops, RELIEF + i % 4));
			who.wide.add(new Actor.Span(FACES + 12, END + 99));
			who.hops(FACES + 12, 0.3f);
			double lane = left[i % 3] * 0.8;
			int goes = FLEE + i % 3 * 2 + i / 3 * 2;
			who.forward(goes);
			int gate = who.walks(goes, lane, 34.0, 0.40);
			int gone = who.walks(gate, lane, 32.3, 0.40);
			int comes = CAVE + 2 + i * 4;
			who.away(gone, comes);
			who.stays(gone).at(comes - 1, lane, 17.8).at(comes, lane, 17.6);
			int near = who.walks(comes, lane, 15.6, 0.40);
			int there = who.walks(near, rest[i][0], rest[i][1], 0.38);
			who.panics.add(new Actor.Span(goes, there));
			// out of breath
			double x = rest[i][0] * 0.5, z = rest[i][1] - 3.0, beat = i;
			who.looks(there, t -> new Vec3(x, 0.3 + 0.55 * Math.sin(t * 0.55 + beat), z));
			Actor friend = order.get((i + 4) % order.size());
			who.looks(there + 16 + i % 4 * 3, friend);
			// something is behind them
			who.looks(TURN + i * 5 % 14, t -> new Vec3(0, 3.0, 18));
		}
		wither.stays(BACK - 9).at(BACK - 8, 0, -0.2, 21.4).away(CAVE + 2, BACK).away(FACES, END + 99);
		wither.at(BACK, 0, -0.2, 21.4).at(BACK + 26, 0, -0.2, 16.3);
		wither.looks(BACK - 8, 0, 1.6, 4);
	}

	private Flight fly(Actor by, int from, int to, Actor hits, Vec3 end, boolean through) {
		Flight flight = new Flight(by, from, to, hits, end, through);
		flights.add(flight);
		return flight;
	}

	private void flight(Actor by, Actor at, int t) {
		int flies = Math.max(3, (int) Math.round(by.place(t).distanceTo(at.place(t)) / 1.9));
		fly(by, t, t + flies, at, null, false);
	}

	/** Goes from one place to the next, in even steps up to the next stray arrow, and stops there. */
	private static void wanders(Actor who, int from, double... places) {
		who.stays(from);
		for (int i = 2; i < places.length; i += 2) {
			who.at(from + 8 + i * 6, places[i], places[i + 1]);
		}
	}

	/** When the eyes of the one at that place in the order go round: one by one, faster and faster. */
	static int pops(int i) {
		return WIDE + Math.round(20 * (1 - (float) Math.pow(1 - i / (float) RUNNERS, 1.6)));
	}

	/** Hits somebody with the sword, more than once. */
	private void strikes(Actor by, Actor at, int... when) {
		for (int t : when) {
			blows.add(new Blow(by, at, t));
		}
	}

	/** One after the other shoots at one of those, every few ticks. */
	private void brawl(int from, int to, int every, List<Actor> who, List<Actor> whom) {
		int n = who.size();
		int m = whom.size();
		for (int i = 0, t = from; t <= to; i++, t += every) {
			Actor by = who.get(i % n);
			Actor at = whom.get((i + 1 + i / n % (m - 1)) % m);
			if (by == at) {
				continue;
			}
			by.looks(Math.max(from - 10, t - 11), at).draws(Math.max(from - 10, t - 10), t);
			flight(by, at, t);
			if (i % 3 == 1 && at.kind == Actor.Kind.SKELETON && at != b) {
				at.hops(t + 2);
			}
		}
	}

	/** What the camera sees at that moment; null while it is the player's. */
	Shot shot(Arena.Stage stage, float t, Shot own) {
		if (t < PASSES) {
			return null;
		}
		if (t < FIRST.hits - 1) {
			// round with the arrow, from the player's own eyes
			return own.towards(first.chase(stage, t, 66), smooth(PASSES, PASSES + 6, t));
		}
		if (t < FIRST.to) {
			return front(stage, b, -2.15, 1.75, -5.05, t, FIRST);
		}
		if (t < SECOND.hits - 1) {
			return second.chase(stage, t, 66);
		}
		if (t < SECOND.to) {
			return front(stage, c, 3.4, 1.8, 16.4, t, SECOND);
		}
		if (t < THIRD.shot - 14) {
			float part = (t - BRAWL) / (THIRD.shot - 14 - BRAWL);
			return see(stage, 2.4 - 1.2 * part, 3.2, -2.8 + 1.8 * part, -0.5, 0.6, 6.5, 70);
		}
		if (t < THIRD.hits - 1) {
			return third.chase(stage, t, 68);
		}
		if (t < THIRD.to) {
			return front(stage, w1, 1.15, 1.8, 42.9, t, THIRD);
		}
		if (t < LAST.shot - 14) {
			float part = (t - HELL) / (LAST.shot - 14 - HELL);
			return see(stage, -0.4 - 0.5 * part, 3.1, 48.2 - 1.4 * part, 0.4, 0.6, 38.5, 66);
		}
		if (t < LAST.hits - 1) {
			return last.chase(stage, t, 66);
		}
		if (t < LAST.to) {
			return see(stage, 0.5, 2.2, 47.4 + 0.012 * (t - LAST.hits), 0, 2.5, 53.6, 60 - 0.12f * (t - LAST.hits));
		}
		if (t < STARE) {
			float up = smooth(RISES, RISES + 22, t);
			return see(stage, 1.1, 0.9, 47.2, 0, 2.6 + 1.0 * up, 53.4, 66);
		}
		if (t < FLEE) {
			return see(stage, 0.4, 2.2, 48.4 - 0.03 * (t - STARE), 0.6 * smooth(WIDE, WIDE + 24, t), 1.2, 39.0, 60 - 13 * smooth(WIDE, WIDE + 24, t));
		}
		if (t < CAVE) {
			return see(stage, 2.6, 1.5, 34.2, 0.2, 1.5, 42.0, 74);
		}
		float part = smooth(BACK - 10, BACK + 30, t);
		if (t < FACES) {
			return see(stage, 0.4 - 0.3 * part, 1.9, 4.0 + 0.6 * part, 0, 1.4 + 0.5 * part, 12.0, 62 - 6 * part);
		}
		// what it sees: all their faces
		return see(stage, 0, 2.7, 16.6 - 0.015 * (t - FACES), 0, 1.2, 9.5, 66 - 10 * smooth(FACES + 12, FACES + 15, t));
	}

	/** The face of somebody who has just been hit, and slowly closer. */
	private static Shot front(Arena.Stage stage, Actor who, double right, double up, double ahead, float t, Hit hit) {
		Vec3 eye = new Vec3(right, up, ahead);
		Vec3 at = who.place(hit.hits).add(0, 1.35, 0);
		return Shot.of(Flight.world(stage, eye), Flight.world(stage, at), 72 - 0.1f * (t - hit.hits));
	}

	private static Shot see(Arena.Stage stage, double right, double up, double ahead, double atRight, double atUp, double atAhead, float fov) {
		return Shot.of(stage.point(right, up, ahead), stage.point(atRight, atUp, atAhead), fov);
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
