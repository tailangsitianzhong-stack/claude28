package com.delversrealm.companion;

import net.minecraft.util.Mth;

/**
 * Which animations a companion is playing, tracked on the client only. Every move has a weight that fades in and
 * out, so one motion flows into the next, and its own clock. The model (CompanionModel) turns this into a pose.
 */
public final class CompanionMotion {
	public enum Move {
		WALK(0, 0.25f), RUN(0, 0.25f), JUMP(15, 0.35f),
		ATTACK(14, 0.5f), HEAL(20, 0.3f), MINE(0, 0.4f), PETTED(0, 0.25f), SIT(0, 0.2f);

		/** Ticks a one-off move lasts; 0 for moves that loop for as long as their cause does. */
		final int length;
		/** How much of the weight changes per tick. */
		final float fade;

		Move(int length, float fade) {
			this.length = length;
			this.fade = fade;
		}
	}

	private static final int MOVES = Move.values().length;
	/** Horizontal speeds (blocks per tick): where walking starts, and where it turns into running and back. */
	private static final float MOVING = 0.02f;
	private static final float RUN_FROM = 0.2f;
	private static final float RUN_UNTIL = 0.17f;
	/** Moving further than this in one tick is not running but teleporting to the owner. */
	private static final float TELEPORT = 1.5f;
	/** Skips the slowest part of the wind-up: the damage is dealt at the start of the swing. */
	private static final int ATTACK_START = 2;
	/** A mining companion swings every 5 ticks; the motion goes on a little longer than that. */
	private static final int MINE_HOLD = 9;
	/** Petting is repeated while the button is held; the motion goes on a little longer than that. */
	private static final int PET_HOLD = 12;

	private final float[] weight = new float[MOVES];
	private final float[] weightOld = new float[MOVES];
	private final float[] time = new float[MOVES];
	private final float[] timeOld = new float[MOVES];
	private final boolean[] active = new boolean[MOVES];
	private float speed;
	private int mineTicks;
	private int petTicks;

	public float weight(Move move, float partialTick) {
		return Mth.lerp(partialTick, weightOld[move.ordinal()], weight[move.ordinal()]);
	}

	/** Ticks since the move began. */
	public float time(Move move, float partialTick) {
		return Mth.lerp(partialTick, timeOld[move.ordinal()], time[move.ordinal()]);
	}

	/** Horizontal speed in blocks per tick, smoothed. */
	public float speed() {
		return speed;
	}

	/** Plays a move from its beginning. */
	public void start(Move move) {
		int i = move.ordinal();
		active[i] = true;
		time[i] = timeOld[i] = move == Move.ATTACK ? ATTACK_START : 0;
	}

	/** The companion swung its arm: a stroke of the pickaxe, or an attack. */
	void swing(boolean mining) {
		if (mining) {
			mineTicks = MINE_HOLD;
		} else {
			start(Move.ATTACK);
		}
	}

	/** Being petted; call again at least every {@value #PET_HOLD} ticks to go on. */
	public void pet() {
		petTicks = PET_HOLD;
	}

	void tick(CompanionEntity c) {
		double dx = c.getX() - c.xo;
		double dz = c.getZ() - c.zo;
		float distance = (float) Math.sqrt(dx * dx + dz * dz);
		if (distance < TELEPORT) {
			speed += (distance - speed) * 0.4f;
		}
		boolean moving = speed > MOVING && !c.isPassenger();
		boolean running = moving && speed > (active[Move.RUN.ordinal()] ? RUN_UNTIL : RUN_FROM);

		if (!c.onGround() && c.getY() - c.yo > 0.1 && !active[Move.JUMP.ordinal()] && !c.isInWater() && !c.isPassenger()) {
			start(Move.JUMP);
		} else if (c.onGround() && time[Move.JUMP.ordinal()] > 3) {
			active[Move.JUMP.ordinal()] = false;
		}
		keep(Move.RUN, running);
		keep(Move.WALK, moving && !running);
		keep(Move.MINE, mineTicks > 0);
		keep(Move.PETTED, petTicks > 0);
		keep(Move.SIT, c.getMode() == CompanionMode.STAY && !moving && c.onGround() && !c.isDowned());
		mineTicks--;
		petTicks--;

		for (Move move : Move.values()) {
			int i = move.ordinal();
			timeOld[i] = time[i];
			weightOld[i] = weight[i];
			time[i] += switch (move) {
				case WALK -> Mth.clamp(speed / 0.12f, 0.6f, 1.5f);
				case RUN -> Mth.clamp(speed / 0.25f, 0.8f, 1.4f);
				default -> 1.0f;
			};
			// a one-off move fades out over its last ticks
			if (move.length > 0 && time[i] >= move.length - 1 / move.fade) {
				active[i] = false;
			}
			weight[i] = Mth.approach(weight[i], active[i] ? 1.0f : 0.0f, move.fade);
		}
	}

	private void keep(Move move, boolean wanted) {
		int i = move.ordinal();
		if (wanted && !active[i] && weight[i] == 0) {
			time[i] = timeOld[i] = 0;
		}
		active[i] = wanted;
	}
}
