package com.laserdodge.client;

import com.laserdodge.Mode;
import com.laserdodge.Payloads;
import com.laserdodge.Skit;
import com.laserdodge.Square;
import com.laserdodge.Wave;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The camera of the sketch, and what it makes of the player while the last laser comes: look, look away, look again, too late. */
public final class Director {
	/** What the camera sees. */
	public record Shot(Vec3 eye, float yaw, float pitch, float fov) {
		private static Shot of(Square square, double x, double y, double z, double atX, double atY, double atZ, float fov) {
			Vec3 eye = square.at(x, y, z);
			Vec3 to = square.at(atX, atY, atZ).subtract(eye);
			return new Shot(eye, (float) Math.toDegrees(Math.atan2(-to.x, to.z)), (float) -Math.toDegrees(Math.atan2(to.y, Math.hypot(to.x, to.z))), fov);
		}

		private Shot towards(Shot other, float part) {
			return new Shot(eye.lerp(other.eye, part), yaw + Mth.wrapDegrees(other.yaw - yaw) * part, Mth.lerp(part, pitch, other.pitch), Mth.lerp(part, fov, other.fov));
		}
	}

	/** Ages of the last wave at which something happens. */
	static final float FIRST_LOOK = 6.0f;
	static final float LOOKS_AWAY = 18.0f;
	static final float SECOND_LOOK = 29.0f;
	static final float FACE = 46.0f;
	static final float TOO_LATE = 63.0f;
	/** The stage ends behind this. */
	private static final double WALL = -7.5;

	/** Where the player was when it was over; the camera does not follow them through the air. */
	private static Vec3 fell;
	private static float shake;
	private static float shakeBefore;

	private Director() {}

	static void begin() {
		fell = null;
		shake = shakeBefore = 0.0f;
	}

	static void shake(float much) {
		shake = Math.max(shake, much);
	}

	/** The age of the last wave of the sketch, or -1. */
	static float finale(float partialTick) {
		if (LaserDodgeClient.mode.sketch()) {
			for (LaserDodgeClient.Coming coming : LaserDodgeClient.WAVES) {
				if (coming.wave.kind() == Wave.Kind.LAST) {
					return Math.max(0.0f, coming.age - 1 + partialTick);
				}
			}
		}
		return -1.0f;
	}

	/** How much the player has turned to Steve, from 0 to 1. */
	private static float looks(float a) {
		float first = Steve.smooth(FIRST_LOOK, FIRST_LOOK + 5, a) - Steve.smooth(LOOKS_AWAY - 1, LOOKS_AWAY + 3, a);
		float second = Steve.smooth(SECOND_LOOK - 1, SECOND_LOOK + 1.5f, a) - Steve.smooth(TOO_LATE - 1, TOO_LATE + 2, a);
		return Math.max(first, second);
	}

	static void tick(LocalPlayer player) {
		shakeBefore = shake;
		shake = shake < 0.05f ? 0.0f : shake * 0.82f;
		if (LaserDodgeClient.mode == Mode.STEVE && LaserDodgeClient.playing()) {
			float a = finale(1.0f);
			if (a >= 0.0f) {
				player.setYRot(LaserDodgeClient.square.facing().toYRot() + (a > FACE - 1 ? 112.0f : 85.0f) * looks(a)); // more of the face for the shot of it
				player.setXRot(8.0f);
			}
		}
	}

	static void over() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player != null) {
			fell = LaserDodgeClient.square.inside(player.position());
		}
	}

	public static boolean holdsPlayer() {
		return LaserDodgeClient.down(0.0f) > 0.0f || LaserDodgeClient.mode == Mode.STEVE && LaserDodgeClient.playing() && finale(1.0f) > FIRST_LOOK - 2;
	}

	public static boolean holdsMouse() {
		return LaserDodgeClient.down(0.0f) > 0.0f || LaserDodgeClient.mode == Mode.STEVE && LaserDodgeClient.playing();
	}

	public static float shakes(float partialTick) {
		return Mth.lerp(partialTick, shakeBefore, shake);
	}

	public static float wobble(float partialTick, int axis) {
		float t = LaserDodgeClient.clock + partialTick;
		return Mth.sin(t * 2.9f + axis * 1.7f) + 0.5f * Mth.sin(t * 5.3f + axis * 4.1f);
	}

	public static Shot shot(float partialTick) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || LaserDodgeClient.mode != Mode.STEVE || !LaserDodgeClient.playing() && !LaserDodgeClient.looksOn()) {
			return null;
		}
		Square square = LaserDodgeClient.square;
		Vec3 me = fell != null ? fell : square.inside(player.getPosition(partialTick));
		Shot both = both(square, me);
		if (!LaserDodgeClient.playing()) {
			// closer, to see what Steve has to say about it
			return LaserDodgeClient.how == Payloads.End.HIT ? both.towards(framed(square, me.add(-0.8, 0.0, 0.0), 1.9, WALL, 1.0, 58.0f), Steve.smooth(10, 24, LaserDodgeClient.since(partialTick))) : both;
		}
		float a = finale(partialTick);
		if (a < FIRST_LOOK) {
			return both;
		}
		double steve = Skit.STEVE;
		// past the player's shoulder, with as much of them on the one side as of Steve on the other
		double aims = (Math.atan2(1.5, 2.5) + Math.atan2(steve - me.x + 1.5, 2.5)) / 2.0;
		Shot shoulder = Shot.of(square, me.x - 1.5, 2.1, me.z - 2.5, me.x - 1.5 + 2.5 * Math.tan(aims), 1.25, me.z, 68.0f);
		if (a < SECOND_LOOK) {
			return both.towards(shoulder, Steve.smooth(FIRST_LOOK, FIRST_LOOK + 6, a) - Steve.smooth(LOOKS_AWAY, LOOKS_AWAY + 5, a));
		}
		if (a < FACE) {
			Shot close = Shot.of(square, steve - 1.9, 1.75, me.z - 1.15, steve, 1.15, 0.0, 62.0f - 0.7f * (a - SECOND_LOOK));
			return both.towards(close, Steve.smooth(SECOND_LOOK, SECOND_LOOK + 2.5f, a));
		}
		if (a < TOO_LATE) {
			// the player's face, and behind it what they do not see
			return Shot.of(square, me.x + 1.35, 1.8, me.z - 1.5, me.x + 0.4, 1.5, me.z, 64.0f - 0.4f * (a - FACE));
		}
		return both;
	}

	private static Shot both(Square square, Vec3 me) {
		return framed(square, me, 2.7, Double.NaN, 1.15, 66.0f);
	}

	/** From behind, so far away that both are in the part of the picture that is left when it is cut to 9:16. */
	private static Shot framed(Square square, Vec3 me, double y, double z, double atY, float fov) {
		double middle = (me.x + Skit.STEVE) / 2.0;
		double far = (Math.abs(Skit.STEVE - me.x) / 2.0 + 0.75) / (Math.tan(Math.toRadians(fov / 2.0)) * 9.0 / 16.0);
		return Shot.of(square, middle, y, Double.isNaN(z) ? Math.max(WALL, me.z - far) : z, middle, atY, me.z + 0.6, fov);
	}
}
