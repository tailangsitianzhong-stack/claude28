package com.delversrealm.client.weapon;

import com.delversrealm.DelversRealm;
import com.delversrealm.item.MistBow;
import com.delversrealm.item.Swimming;
import com.delversrealm.item.Swimming.Shift;
import com.delversrealm.item.WeaponSwings.Style;
import com.delversrealm.network.BowPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/** How the mist longbow looks while it is used: how far it is bent, the ring of mist around it, its arrows and what they bring. */
final class MistBowView {
	/** When the models for a bow drawn further and further take one another's place, in ticks, and at last when the arrow is gone. */
	private static final Map<String, float[]> STAGES = Map.of(
			"draw", new float[] {4.0f, 6.34f, 9.34f, 12.34f, 14.34f, 16.34f},
			"rain", new float[] {4.0f, 5.0f, 6.0f, 6.66f, 8.0f, 9.34f, 13.34f},
			"backstep", new float[] {3.0f, 4.34f, 5.0f, 5.66f, 6.34f, 7.34f, 9.0f},
			"mist_shot", new float[] {3.66f, 5.0f, 6.0f, 7.0f, 8.34f, 10.0f, 14.66f});

	/** What the ring of mist does in the motions of the techniques: from when on it holds still, lets go and spins again, in ticks, and how fast it gathers before that. */
	private record Ring(float speed, float holds, float lets, float spins) {}

	private static final Map<String, Ring> RINGS = Map.of(
			"rain", new Ring(1.7f, 11.76f, 13.2f, 21.6f),
			"backstep", new Ring(2.5f, 8.0f, 8.8f, 17.2f),
			"mist_shot", new Ring(1.7f, 11.76f, 14.4f, 22.8f));
	/** It lets go from here on, in ticks of that motion. */
	private static final float LETTING = 1.6f;

	/** Where an arrow leaves the bow in one of the motions, to the right of, above and ahead of the feet, in pixels, and where the flash of that is. */
	private record Leaves(double right, double up, double ahead, double flashUp, double flashAhead, Shift shift) {}

	private static final Leaves SHOT = new Leaves(5.3, 22.8, 11.6, 22.8, 14.9, Shift.of(Style.BOW));
	private static final Leaves BACKSTEP = new Leaves(5.8, 27.4, 11.0, 26.8, 14.2, Shift.BACKSTEP);
	private static final Leaves MIST = new Leaves(6.3, 18.6, 10.7, 19.1, 13.9, Shift.MIST_SHOT);
	private static final Leaves RAIN = new Leaves(6.7, 25.2, 4.2, 28.1, 5.9, Shift.of(Style.BOW));
	/** The player's eyes are so high in the motions for their own view. */
	private static final double EYES = 25.9;
	private static final float RAIN_PITCH = -60.0f;
	private static final int RAIN_FLIGHT = 9;

	private static final double SPEED = 2.1;
	/** Seen with the own eyes, the flash would cover what is aimed at. */
	private static final float OWN_FLASH = 0.6f;

	private static final class Arrow {
		final int player;
		final int id;
		final Vec3 from;
		final Vec3 to;
		final float ticks;
		final int start;
		boolean over;

		Arrow(int player, int id, Vec3 from, Vec3 to) {
			this.player = player;
			this.id = id;
			this.from = from;
			this.to = to;
			this.ticks = (float) (from.distanceTo(to) / SPEED);
			this.start = WeaponMotions.ticks();
		}

		float yaw() {
			return ThrownTridents.yaw(to.subtract(from));
		}

		float pitch() {
			return ThrownTridents.pitch(to.subtract(from));
		}
	}

	private static final List<Arrow> ARROWS = new ArrayList<>();

	private MistBowView() {}

	/** The bow bent as far as it is so many ticks into that motion, and with the arrow on it. */
	static ItemStack bent(ItemStack bow, String motion, float time) {
		int stage = 0;
		if (motion.equals("draw_hold")) {
			stage = 6;
		} else if (STAGES.containsKey(motion)) {
			for (float from : STAGES.get(motion)) {
				stage += time >= from ? 1 : 0;
			}
			stage = stage > 6 ? 0 : stage;
		}
		ItemStack bent = bow.copy();
		bent.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of((float) stage), List.of(), List.of(), List.of()));
		return bent;
	}

	/** The ring of mist around the bow at that moment; {@code clock} runs on whatever the player does. */
	static HeldWeapon.Attached ring(String motion, float time, float clock) {
		Ring ring = RINGS.get(motion);
		if (ring != null) {
			return time < ring.holds ? ring("gather", time * ring.speed) : time < ring.lets ? ring("hold", time - ring.holds)
					: time < ring.spins ? ring("release", LETTING + time - ring.lets) : ring("spin", time - ring.spins);
		}
		return switch (motion) {
			case "draw" -> ring("gather", time);
			case "draw_hold" -> ring("hold", time);
			case "shoot" -> ring("release", time);
			default -> ring("spin", clock);
		};
	}

	private static HeldWeapon.Attached ring(String motion, float time) {
		return new HeldWeapon.Attached("mist_aura", motion, time, 0.0f, 0.0f, 1.0f);
	}

	static void tick() {
		ARROWS.removeIf(arrow -> {
			if (!arrow.over && WeaponMotions.ticks() - arrow.start >= arrow.ticks) {
				end(arrow, arrow.to);
			}
			return arrow.over;
		});
	}

	static void clear() {
		ARROWS.clear();
	}

	private static void end(Arrow arrow, Vec3 at) {
		arrow.over = true;
		WeaponEffects.add("mist_arrow", "hit", at, arrow.yaw(), arrow.pitch(), 0.0f, 1.0f, 1.0f);
	}

	static void on(Minecraft client, BowPayload payload) {
		switch (payload.what()) {
			case BowPayload.HIT -> ARROWS.stream().filter(arrow -> arrow.player == payload.player() && arrow.id == payload.arrow() && !arrow.over).forEach(arrow -> end(arrow, payload.at()));
			case BowPayload.RAIN -> WeaponEffects.staged("mist_rain", "start", "fall", "end", (time, partialTick) -> payload.at(), 0.0f, 1.0f, 1.0f, payload.arrow(), payload.ticks());
			case BowPayload.MIST -> WeaponEffects.staged("slow_mist", "burst", "drift", "fade", (time, partialTick) -> payload.at().add(0.0, 0.02, 0.0), 0.0f, 1.0f, 1.0f, 0, payload.ticks());
			default -> {
				if (client.level.getEntity(payload.player()) instanceof AbstractClientPlayer player) {
					shot(client, player, payload);
				}
			}
		}
	}

	private static void shot(Minecraft client, AbstractClientPlayer player, BowPayload payload) {
		Leaves leaves = payload.what() == BowPayload.BACKSTEP_SHOT ? BACKSTEP : payload.what() == BowPayload.MIST_SHOT ? MIST : payload.what() == BowPayload.RAIN_SHOT ? RAIN : SHOT;
		boolean own = player == client.player && client.options.getCameraType().isFirstPerson();
		Vec3 from = at(player, leaves, leaves.up, leaves.ahead, own);
		Vec3 flash = at(player, leaves, leaves.flashUp, leaves.flashAhead, own);
		float size = own ? OWN_FLASH : 1.0f;
		if (payload.what() == BowPayload.RAIN_SHOT) {
			// up and out of sight
			float pitch = Math.max(-90.0f, RAIN_PITCH + (own ? player.getXRot() : Swimming.amount(player, 1.0f) * player.getXRot()));
			Vec3 to = from.add(Vec3.directionFromRotation(pitch, player.getYRot()).scale(RAIN_FLIGHT * SPEED));
			WeaponEffects.add("mist_release", "flash", flash, player.getYRot(), pitch, 0.0f, size, 1.0f);
			fly(from, to, player.getYRot(), pitch, RAIN_FLIGHT, null);
			return;
		}
		Arrow arrow = new Arrow(player.getId(), payload.arrow(), from, payload.at());
		// somebody or something right before the bow
		boolean near = payload.at().distanceTo(from) < 0.5 || payload.at().subtract(from).dot(player.getViewVector(1.0f)) <= 0.0;
		WeaponEffects.add("mist_release", "flash", flash, near ? player.getYRot() : arrow.yaw(), near ? player.getXRot() : arrow.pitch(), 0.0f, size, 1.0f);
		if (near) {
			return;
		}
		ARROWS.add(arrow);
		fly(from, payload.at(), arrow.yaw(), arrow.pitch(), arrow.ticks, arrow);
	}

	private static void fly(Vec3 from, Vec3 to, float yaw, float pitch, float ticks, Arrow arrow) {
		WeaponEffects.follow("mist_arrow", "fly", new WeaponEffects.Place() {
			@Override
			public Vec3 after(float time, float partialTick) {
				return arrow != null && arrow.over ? null : from.lerp(to, Math.min(1.0f, time / ticks));
			}

			@Override
			public Vec2 facing(float partialTick) {
				return new Vec2(pitch, yaw);
			}
		}, yaw, 0, Math.max(1.0f, ticks));
	}

	private static Vec3 at(AbstractClientPlayer player, Leaves leaves, double up, double ahead, boolean own) {
		double right = (player.getMainArm() == HumanoidArm.RIGHT ? leaves.right : -leaves.right) / 16.0;
		if (own) {
			float pitch = player.getXRot();
			return player.getEyePosition().add(Vec3.directionFromRotation(pitch, player.getYRot()).scale(ahead / 16.0))
					.add(Vec3.directionFromRotation(pitch - 90.0f, player.getYRot()).scale((up - EYES) / 16.0))
					.add(Vec3.directionFromRotation(0.0f, player.getYRot() + 90.0f).scale(right));
		}
		return Swimming.spot(player.position(), player.getYRot(), player.getXRot(), Swimming.amount(player, 1.0f), ahead / 16.0, right, up / 16.0, leaves.shift);
	}

	/** The mist under the feet of whoever leaps back, once where they leave the ground and once where they come down. */
	static void leap(AbstractClientPlayer player, int age) {
		if ((age == MistBow.LEAP || age == MistBow.LAND) && Swimming.amount(player, 1.0f) < 0.5f && !WeaponMotions.ownView(player)) {
			WeaponEffects.add("mist_puff", "step", player.position(), player.getYRot(), 0.0f, 0.0f, 1.0f, 1.0f);
		}
	}

	/** The line of a swipe: from the right to the left, and with {@code back} the other way. */
	static void sweep(AbstractClientPlayer player, boolean back) {
		boolean right = player.getMainArm() == HumanoidArm.RIGHT;
		Vec3 at = Swimming.spot(player.position(), player.getYRot(), player.getXRot(), Swimming.amount(player, 1.0f), 2.0 / 16.0, 0.0, (back ? 21.0 : 19.0) / 16.0, Shift.of(Style.BOW));
		boolean mirrored = back == right;
		float roll = back ? 6.0f : 8.0f; // both ways the side of the bow is the higher one
		WeaponEffects.wide("mist_sweep", "flash", at, player.getYRot(), Swimming.amount(player, 1.0f) * player.getXRot(), right ? roll : -roll, mirrored ? -1.0f : 1.0f);
	}
}
