package com.laserdodge.client;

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
	/** What the camera sees. own: through the player's eyes; without an eye it stays where those are. */
	public record Shot(Vec3 eye, float yaw, float pitch, float roll, float fov, boolean own) {
		private static Shot of(Square square, double x, double y, double z, double atX, double atY, double atZ, float fov) {
			Vec3 eye = square.at(x, y, z);
			Vec3 to = square.at(atX, atY, atZ).subtract(eye);
			return new Shot(eye, (float) Math.toDegrees(Math.atan2(-to.x, to.z)), (float) -Math.toDegrees(Math.atan2(to.y, Math.hypot(to.x, to.z))), 0.0f, fov, false);
		}

		private Shot towards(Shot other, float part) {
			return new Shot(eye.lerp(other.eye, part), yaw + Mth.wrapDegrees(other.yaw - yaw) * part, Mth.lerp(part, pitch, other.pitch), 0.0f, Mth.lerp(part, fov, other.fov), false);
		}
	}

	/** Ages of the last wave at which something happens. */
	private static final float TAKES_OVER = 3.0f;
	static final float FIRST_LOOK = 6.0f;
	static final float LOOKS_AWAY = 18.0f;
	static final float SECOND_LOOK = 29.0f;
	static final float FACE = 46.0f;
	static final float TOO_LATE = 63.0f;
	/** Through the player's own eyes the second look lasts until the laser has passed Steve. */
	static final float TOO_LATE_FIRST = 66.0f;
	/** The stage ends behind this. */
	private static final double WALL = -7.5;

	/** Where the player was when it was over; the camera does not follow them through the air. */
	private static Vec3 fell;
	private static float shake;
	private static float shakeBefore;
	/** How far off straight ahead the player looked when the finale took over. */
	private static float lookedYaw;
	private static float lookedPitch;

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

	static float tooLate() {
		return LaserDodgeClient.mode.first() ? TOO_LATE_FIRST : TOO_LATE;
	}

	/** How much the player has turned to Steve, from 0 to 1. */
	private static float looks(float a) {
		float first = Steve.smooth(FIRST_LOOK, FIRST_LOOK + 5, a) - Steve.smooth(LOOKS_AWAY - 1, LOOKS_AWAY + 3, a);
		float tooLate = tooLate();
		float second = Steve.smooth(SECOND_LOOK - 1, SECOND_LOOK + 1.5f, a) - Steve.smooth(tooLate - 1, tooLate + 2, a);
		return Math.max(first, second);
	}

	static void tick(LocalPlayer player) {
		shakeBefore = shake;
		shake = shake < 0.05f ? 0.0f : shake * 0.82f;
		if (LaserDodgeClient.mode.directed() && LaserDodgeClient.playing()) {
			float a = finale(1.0f);
			if (LaserDodgeClient.mode.first()) {
				if (a <= TAKES_OVER) {
					lookedYaw = Mth.wrapDegrees(player.getYRot() - LaserDodgeClient.square.facing().toYRot());
					lookedPitch = player.getXRot();
				} else {
					Shot shot = eyes(player, a, 1.0f);
					player.setYRot(shot.yaw);
					player.setXRot(shot.pitch);
				}
			} else if (a >= 0.0f) {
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
		return LaserDodgeClient.down(0.0f) > 0.0f || LaserDodgeClient.mode.directed() && LaserDodgeClient.playing() && finale(1.0f) > TAKES_OVER;
	}

	public static boolean holdsMouse() {
		return LaserDodgeClient.down(0.0f) > 0.0f || LaserDodgeClient.mode.directed() && LaserDodgeClient.playing() && (!LaserDodgeClient.mode.first() || finale(1.0f) > TAKES_OVER);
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
		if (player == null || !LaserDodgeClient.mode.sketch() || !LaserDodgeClient.playing() && !LaserDodgeClient.looksOn()) {
			return null;
		}
		if (LaserDodgeClient.mode.first()) {
			if (!LaserDodgeClient.playing()) {
				return LaserDodgeClient.how == Payloads.End.HIT ? floor(player, partialTick) : null;
			}
			float a = finale(partialTick);
			return LaserDodgeClient.mode.directed() && a > TAKES_OVER ? eyes(player, a, partialTick) : null;
		}
		if (!LaserDodgeClient.mode.directed()) {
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

	/** Where Steve is, as seen from there: to the right of straight ahead and down, in degrees. */
	private static float[] steve(Vec3 eye, float high) {
		double x = Skit.STEVE - eye.x;
		double z = Skit.ahead(LaserDodgeClient.mode) - eye.z;
		return new float[] {(float) Math.toDegrees(Math.atan2(x, z)), (float) Math.toDegrees(Math.atan2(eye.y - high, Math.hypot(x, z)))};
	}

	private static float fov() {
		return Minecraft.getInstance().options.fov().get();
	}

	/** The double take through the player's own eyes. They follow Steve down as he shrinks. */
	private static Shot eyes(LocalPlayer player, float a, float partialTick) {
		float looks = looks(a);
		boolean again = a > SECOND_LOOK - 2;
		float reaches = Skit.lastReaches(LaserDodgeClient.mode);
		float[] steve = steve(LaserDodgeClient.square.inside(player.getEyePosition(partialTick)), again ? 1.4f - 0.8f * Steve.smooth(reaches - 9, reaches - 5, a) : 1.1f);
		float free = 1.0f - Steve.smooth(TAKES_OVER, FIRST_LOOK + 3, a);
		float yaw = lookedYaw * free + steve[0] * looks;
		float pitch = lookedPitch * free + Mth.lerp(looks, 5.0f * (1.0f - free), steve[1]);
		return new Shot(null, LaserDodgeClient.square.facing().toYRot() + yaw, pitch, 0.0f, again ? Mth.lerp(looks, fov(), 42.0f - 0.12f * (a - SECOND_LOOK)) : fov(), true);
	}

	/** Down on the floor, the head on its side, and Steve is still there. */
	private static Shot floor(LocalPlayer player, float partialTick) {
		float t = LaserDodgeClient.since(partialTick);
		float down = Steve.smooth(0, 9, t);
		Vec3 stands = player.getEyePosition(partialTick);
		Vec3 eye = new Vec3(stands.x, Mth.lerp(down, stands.y, player.getPosition(partialTick).y + 0.4), stands.z);
		float[] steve = steve(LaserDodgeClient.square.inside(eye), 0.95f);
		float turns = Steve.smooth(4, 16, t);
		float yaw = Mth.wrapDegrees(player.getYRot() - LaserDodgeClient.square.facing().toYRot());
		return new Shot(eye, LaserDodgeClient.square.facing().toYRot() + Mth.lerp(turns, yaw, steve[0]), Mth.lerp(turns, player.getXRot(), steve[1]), 0.01f + 48.0f * down, Mth.lerp(turns, fov(), 55.0f), true);
	}

	private static Shot both(Square square, Vec3 me) {
		return framed(square, me, 2.7, Double.NaN, 1.15, 66.0f);
	}

	/** From behind, so far away that both are in the part of the picture that is left when it is cut to 9:16. */
	private static Shot framed(Square square, Vec3 me, double y, double z, double atY, float fov) {
		double middle = (me.x + Skit.STEVE) / 2.0;
		double far = (Math.max(2.2, Math.abs(Skit.STEVE - me.x)) / 2.0 + 0.75) / (Math.tan(Math.toRadians(fov / 2.0)) * 9.0 / 16.0);
		return Shot.of(square, middle, y, Double.isNaN(z) ? Math.max(WALL, me.z - far) : z, middle, atY, me.z + 0.6, fov);
	}
}
