package com.babyoil;

/** What the plague knows of one being; every LivingEntity is one of these. */
public interface Turned {
	/** As dark as it gets: then it is black and white, and the skull is there. */
	int FULL = 15;

	State babyoil$state();

	/** 0 to FULL; both sides know it (News). */
	int babyoil$shade();

	void babyoil$shade(int shade);

	static Turned of(net.minecraft.world.entity.LivingEntity one) {
		return (Turned) one;
	}

	/** Only the server has use for it. */
	final class State {
		public boolean turned;
		/** Until then it cannot turn again. */
		long clean;
		/** From then on it can turn another one. */
		long ready;
		/** Whom it goes to, to turn it. */
		net.minecraft.world.entity.@org.jspecify.annotations.Nullable Mob wants;
		long gives;
		/** There are others, but it cannot go to them. */
		boolean fenced;
		/** A golem that holds out a bottle: so many ticks more. */
		int offers;
		/** What a villager sells while it is turned. */
		public net.minecraft.world.item.trading.@org.jspecify.annotations.Nullable MerchantOffers sells;
	}
}
