package com.twist;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/** What everybody looks at, as light: a ray out of each eye, as far as the first wall or the first body. */
final class Rays {
	/** How far the tick has gone; NaN: no rays. */
	static volatile float part = Float.NaN;
	private static final double FAR = 48;
	/** Like the game's own debug_quads, but drawn in the order in which they come: sorted piece by piece, rays which cross look patchy. */
	private static final RenderType LIGHT = RenderType.create("twist_light", RenderSetup.builder(RenderPipelines.DEBUG_QUADS).createRenderSetup());

	private record Band(Vec3 from, Vec3 to, double wide, int middle, int edge, boolean always, int layer) {
	}

	private record Look(Folk who, LivingEntity seen, Vec3 point, double yaw, double pitch, Vec3 neck, Vec3 from, Vec3 way, double reach) {
	}

	/** How strongly it glows where they end. */
	static volatile double strong = 1;
	/** How strong the rays are of those whom it is not about. */
	static volatile double others = 1;
	/** Whoever looks near this looks exactly there, and nobody stands in the way; null: no such place. */
	static volatile Vec3 there;
	/** How near to the lens a ray is gone. */
	static volatile double gone = 1.8;

	private Rays() {
	}

	/** One point in the model of somebody: right and up are pixels of the skin, seen from the neck; ahead too. */
	private static Vec3 point(Vec3 neck, double yaw, double pitch, double right, double up, double ahead) {
		double s = 0.9375 / 16;
		double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
		Vec3 front = new Vec3(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
		Vec3 side = new Vec3(-Math.cos(y), 0, -Math.sin(y));
		Vec3 top = side.cross(front);
		return neck.add(side.scale(right * s)).add(top.scale(up * s)).add(front.scale(ahead * s));
	}

	static void draw(SubmitCustomGeometryEvent event) {
		Minecraft game = Minecraft.getInstance();
		if (Float.isNaN(part) || game.level == null || Eye.now == null) {
			return;
		}
		Vec3 eye = event.getLevelRenderState().cameraRenderState.pos;
		List<LivingEntity> all = new ArrayList<>();
		for (Entity e : game.level.entitiesForRendering()) {
			if (e instanceof Folk || e instanceof Woolly) {
				all.add((LivingEntity) e);
			}
		}
		List<Band> bands = new ArrayList<>();
		List<Look> looks = new ArrayList<>();
		for (LivingEntity e : all) {
			if (!(e instanceof Folk folk)) {
				continue;
			}
			double yaw = Mth.rotLerp(part, e.yHeadRotO, e.yHeadRot);
			double pitch = Mth.lerp(part, e.xRotO, e.getXRot());
			Vec3 neck = e.getPosition(part).add(0, 24 * 0.9375 / 16, 0);
			double up = folk.track.eyes();
			double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
			Vec3 way = new Vec3(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
			Vec3 from = point(neck, yaw, pitch, 0, up, 4.1);
			Vec3 end = game.level.clip(new ClipContext(from, from.add(way.scale(FAR)), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, e)).getLocation();
			LivingEntity seen = null;
			for (LivingEntity other : all) {
				if (other != e) {
					Vec3 shift = other.getPosition(part).subtract(other.position());
					var box = other instanceof Folk f && f.sits() ? other.getBoundingBox().inflate(-0.04, 0, -0.04) : other.getBoundingBox().inflate(-0.04, 0, -0.04);
					var hit = box.move(shift).clip(from, end);
					if (hit.isPresent()) {
						end = hit.get();
						seen = other;
					}
				}
			}
			if (folk.sits() && way.y < 0) { // the desks are only pictures: the look ends on the paper all the same
				double down = (folk.getY() + 1.13 - from.y) / way.y;
				if (down > 0 && down < end.distanceTo(from)) {
					end = from.add(way.scale(down));
				}
			}
			Vec3 point = folk.target(part);
			if (point == null && there != null) {
				double on = there.subtract(from).dot(way);
				if (on > 0 && from.add(way.scale(on)).distanceTo(there) < 0.6) {
					point = there;
				}
			}
			if (point != null) {
				end = point;
				seen = null;
			}
			looks.add(new Look(folk, seen, point, yaw, pitch, neck, from, way, end.subtract(from).length()));
		}
		looks.sort(java.util.Comparator.comparingDouble(l -> -l.from.distanceTo(eye)));
		for (Look look : looks) {
			double reach = look.reach;
			boolean meets = false;
			for (Look other : looks) {
				if (look.seen == other.who && other.seen == look.who && look.who.track.leads() && other.who.track.leads()) { // two looks meet halfway
					reach = look.from.distanceTo(other.from) / 2;
					meets = true;
				}
			}
			double up = look.who.track.eyes(), faint = strong;
			int colour = look.who.colour();
			boolean always = look.who.track.leads();
			double plain = always ? 1 : others;
			if (plain == 0) {
				continue;
			}
			Vec3 target = look.point;
			for (int s = -1; s <= 1; s += 2) {
				Vec3 a = point(look.neck, look.yaw, look.pitch, s * 1.5, up, 4.1);
				Vec3 b = target == null ? a.add(look.way.scale(reach)) : target.add(a.subtract(look.from).scale(0.25));
				bands.add(new Band(a, b, 0.12, colour, (int) (0x58 * plain), always, 0));
				bands.add(new Band(a, b, 0.026, colour, (int) (0xE8 * plain), always, 0));
				bands.add(new Band(a, b, 0.010, 0xFFFFFF, (int) (0xF0 * plain), always, 0));
				Vec3 dot = b.subtract(b.subtract(a).normalize().scale(0.03));
				bands.add(new Band(dot, null, (meets ? 0.42 : 0.24) * faint, colour, (int) (0x90 * faint * plain), true, 3));
				bands.add(new Band(dot, null, (meets ? 0.13 : 0.055) * Math.sqrt(faint), 0xFFFFFF, (int) (0xF0 * plain), true, 3));
			}
		}
		bands.sort(java.util.Comparator.comparingInt(Band::layer));
		PoseStack pose = event.getPoseStack();
		Vec3 look = Vec3.directionFromRotation(Eye.now.pitch(), Eye.now.yaw());
		event.getSubmitNodeCollector().submitCustomGeometry(pose, LIGHT, (at, out) -> bands.forEach(b -> band(at, out, b, eye, look)));
	}

	private static void band(PoseStack.Pose at, VertexConsumer out, Band b, Vec3 eye, Vec3 look) {
		int in = b.edge << 24 | b.middle, rim = b.middle;
		Vec3 from = b.from.subtract(eye);
		if (b.to == null) { // a dot: a soft round one, turned to the camera
			Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize(), up = right.cross(look);
			double wide = Math.max(b.wide, from.length() * 0.0028 * b.wide / 0.055);
			Vec3 near = from.subtract(from.normalize().scale(Math.min(0.3, from.length() * 0.15)));
			for (int i = 0; i < 12; i++) {
				double p = Math.PI * i / 6, q = Math.PI * (i + 1) / 6, m = (p + q) / 2;
				put(at, out, near, in);
				put(at, out, near.add(right.scale(Math.cos(p) * wide)).add(up.scale(Math.sin(p) * wide)), rim);
				put(at, out, near.add(right.scale(Math.cos(m) * wide)).add(up.scale(Math.sin(m) * wide)), rim);
				put(at, out, near.add(right.scale(Math.cos(q) * wide)).add(up.scale(Math.sin(q) * wide)), rim);
			}
			return;
		}
		Vec3 way = b.to.subtract(b.from);
		boolean soft = b.wide > 0.1;
		double long_ = way.length();
		int steps = Math.max(1, (int) Math.ceil(long_ / 0.8)); // it turns to the camera along its way; counted from its end, so that rays which end together lie in the same order all along
		int[] in_ = new int[steps + 1], rim_ = new int[steps + 1];
		Vec3[] side = new Vec3[steps + 1], middle = new Vec3[steps + 1];
		for (int i = 0; i <= steps; i++) {
			middle[i] = from.add(way.scale(Math.max(0, 1 - (steps - i) * 0.8 / Math.max(long_, 0.001))));
			side[i] = way.cross(middle[i]).normalize().scale(Math.max(b.wide, middle[i].length() * 0.0012 * b.wide / 0.026)); // and never gets thinner than one can see
			double there = b.always ? 1 : Math.clamp((middle[i].length() - gone) / (gone + 0.4), 0, 1); // right before the lens it would hide everything
			in_[i] = (int) (b.edge * there) << 24 | b.middle;
			rim_[i] = soft ? rim : in_[i];
		}
		for (int i = 0; i < steps; i++) {
			for (int s = -1; s <= 1; s += 2) {
				put(at, out, middle[i], in_[i]);
				put(at, out, middle[i].add(side[i].scale(s)), rim_[i]);
				put(at, out, middle[i + 1].add(side[i + 1].scale(s)), rim_[i + 1]);
				put(at, out, middle[i + 1], in_[i + 1]);
			}
		}
	}

	private static void put(PoseStack.Pose at, VertexConsumer out, Vec3 p, int colour) {
		out.addVertex(at, (float) p.x, (float) p.y, (float) p.z).setColor(colour);
	}
}
