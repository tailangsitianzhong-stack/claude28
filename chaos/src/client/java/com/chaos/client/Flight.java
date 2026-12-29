package com.chaos.client;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Random;
import java.util.function.Function;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** What there is around somebody who flies too fast: wind, the edge of space, the world from above, and fire. */
public final class Flight {
	private Flight() {}

	/** TNT that is about to go: as white and as often as the game does it, all at once. */
	public static Prop lit(Vec3 from, Vec3 to, float starts, float goes) {
		return (poses, nodes, eye, seconds) -> {
			if (seconds < starts || seconds >= goes) {
				return;
			}
			double part = (seconds - starts) / (goes - starts);
			boolean on = goes - seconds < 0.12 || (int) ((seconds - starts) / 0.125) % 2 == 0;
			if (on) {
				double more = 0.02 + 0.004 * to.subtract(from).length() + 0.02 * to.subtract(from).length() * Math.pow(part, 6);
				Vec3 out = new Vec3(more, more, more);
				nodes.submitCustomGeometry(poses, RenderTypes.debugQuads(), (pose, buffer) -> Paint.box(pose, buffer, from.subtract(out).subtract(eye), to.add(out).subtract(eye), Paint.color(1, 1, 1, 0.45 + 0.5 * Math.pow(part, 4)), 0.03));
			}
		};
	}

	/** Lines of wind that go by; the way they go, and how fast, in blocks a second. */
	public static Prop wind(int many, Function<Float, Vec3> middle, Vec3 way, double fast, double strong) {
		Vec3 along = way.normalize();
		Vec3 side = along.cross(Math.abs(along.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
		Vec3 up = side.cross(along);
		return (poses, nodes, eye, seconds) -> {
			Vec3 at = middle.apply(seconds).subtract(eye);
			nodes.submitCustomGeometry(poses, RenderTypes.debugQuads(), (pose, buffer) -> {
				Random random = new Random(5);
				for (int i = 0; i < many; i++) {
					double turned = random.nextDouble() * Math.PI * 2;
					double far = 1.8 + 9 * random.nextDouble();
					double is = 40 - (random.nextDouble() * 80 + seconds * fast * (0.8 + 0.4 * random.nextDouble())) % 80;
					double lasts = 3 + 7 * random.nextDouble();
					Vec3 a = at.add(side.scale(Math.cos(turned) * far)).add(up.scale(Math.sin(turned) * far)).add(along.scale(is));
					if (a.subtract(along.scale(Math.clamp(a.dot(along), -lasts, 0))).length() < 3.2) { // it would be a beam
						continue;
					}
					Paint.line(pose, buffer, a, a.add(along.scale(lasts)), 0.035 + 0.03 * random.nextDouble(), Paint.color(1, 1, 1, 0), Paint.color(1, 1, 1, strong * (0.4 + 0.6 * random.nextDouble())));
				}
			});
		};
	}

	/** Pieces thrown up where something comes down: of these colours, so far to the sides and so high. */
	public static Prop splash(float from, Vec3 at, double wide, double high, int many, double big, int... colors) {
		return (poses, nodes, eye, seconds) -> {
			float t = seconds - from;
			if (t < 0) {
				return;
			}
			nodes.submitCustomGeometry(poses, RenderTypes.debugQuads(), (pose, buffer) -> {
				Random random = new Random(9);
				for (int i = 0; i < many; i++) {
					double turned = random.nextDouble() * Math.PI * 2;
					double out = Math.sqrt(random.nextDouble());
					double fall = 14 + high;
					double up = Math.sqrt(2 * fall * high) * (1.1 - 0.75 * out) * (0.5 + 0.5 * random.nextDouble());
					double size = big * (0.35 + 0.65 * random.nextDouble());
					double y = up * t - fall * t * t / 2;
					int color = colors[random.nextInt(colors.length)];
					double shade = 0.75 + 0.25 * random.nextDouble();
					if (y < -0.5 && t > 0.1) {
						continue;
					}
					Vec3 place = at.add(Math.cos(turned) * out * wide * (0.15 + t), y, Math.sin(turned) * out * wide * (0.15 + t)).subtract(eye);
					Paint.cube(pose, buffer, place, size, 0xff000000 | Paint.mix(0, color, shade));
				}
			});
		};
	}

	/** How high somebody is: 0 where it is still blue, 1 where it is black; the world is a ball below, h of its own size away. */
	public record High(double dark, double h) {}

	/** Seen from up there instead of everything the game would show. */
	public static Prop space(Function<Float, High> how) {
		int[] map = new int[180 * 180];
		try (var in = Flight.class.getResourceAsStream("/assets/chaos/maps/land.png"); NativeImage land = NativeImage.read(in)) {
			for (int j = 0; j < 180; j++) {
				for (int i = 0; i < 180; i++) {
					map[j * 180 + i] = land.getPixel(i * land.getWidth() / 180, j * land.getHeight() / 180);
				}
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		Random noise = new Random(4);
		double[] waves = noise.doubles(24, 0, 6.28).toArray();
		return (poses, nodes, eye, seconds) -> {
			High high = how.apply(seconds);
			double far = 150;
			int above = Paint.mix(0xff4d86e8, 0xff02030a, high.dark);
			int below = Paint.mix(0xffb4d2ff, 0xff0a1a3c, high.dark);
			nodes.submitCustomGeometry(poses, RenderTypes.debugQuads(), (pose, buffer) -> {
				for (int i = 0; i < 32; i++) {
					for (int j = 0; j < 32; j++) {
						for (int[] c : new int[][] {{0, 0}, {1, 0}, {1, 1}, {0, 1}}) {
							double turned = (i + c[0]) * Math.PI / 16;
							double up = ((j + c[1]) / 32.0 - 0.5) * Math.PI;
							Paint.dot(pose, buffer, new Vec3(Math.cos(turned) * Math.cos(up), Math.sin(up), Math.sin(turned) * Math.cos(up)).scale(far), Paint.mix(below, above, Math.pow(Mth.clamp((Math.sin(up) + 0.35) / 0.9, 0, 1), 0.6)));
						}
					}
				}
				Random random = new Random(8);
				for (int i = 0; i < 700; i++) {
					Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
					double shines = (0.35 + 0.65 * random.nextDouble()) * Mth.clamp(high.dark * 1.8 - 0.8, 0, 1);
					double size = 0.16 + 0.32 * random.nextDouble() * random.nextDouble();
					Vec3 side = way.cross(new Vec3(0, 1, 0.01)).normalize().scale(size);
					Vec3 up = way.cross(side).normalize().scale(size);
					Vec3 at = way.scale(far - 4);
					if (shines > 0.02) {
						Paint.quad(pose, buffer, at.add(side).add(up), at.add(side).subtract(up), at.subtract(side).subtract(up), at.subtract(side).add(up), Paint.color(1, 1, 1, shines));
					}
				}
			});
			double d = 1 + high.h;
			double r = 118 / Math.sqrt(d * d - 1);
			Vec3 middle = new Vec3(0, -d * r, 0);
			double sees = Math.acos(1 / d);
			nodes.submitCustomGeometry(poses, RenderTypes.debugQuads(), (pose, buffer) -> {
				double reach = Math.min(1.4, Math.tan(Math.min(1.2, sees)) * 1.25);
				int cells = 150;
				for (int j = 0; j < cells; j++) {
					for (int i = 0; i < cells; i++) {
						double x = ((i + 0.5) / cells * 2 - 1) * reach;
						double z = ((j + 0.5) / cells * 2 - 1) * reach;
						double angle = Math.atan(Math.hypot(x, z));
						if (angle > sees * 1.06) {
							continue;
						}
						int mx = (int) Math.floor(90 + x * 210);
						int mz = (int) Math.floor(90 + z * 210);
						int color = mx < 0 || mz < 0 || mx >= 180 || mz >= 180 ? 0xff18388c : map[mz * 180 + mx];
						double cloud = 0;
						for (int k = 0; k < 8; k++) {
							cloud += Math.sin(Math.floor(x * 70) / 70 * (6 + k * 5) + waves[k * 3]) * Math.sin(Math.floor(z * 70) / 70 * (5 + k * 6) + waves[k * 3 + 1] + Math.floor(x * 70) / 35);
						}
						color = Paint.mix(color, 0xffffffff, cloud > 1.7 ? 0.8 : 0.06);
						color = Paint.mix(color, 0xff86b4ff, 0.10 + 0.65 * Math.pow(angle / sees, 5)); // the air there is between
						double s = reach / cells * 1.02;
						Vec3[] c = new Vec3[4];
						for (int k = 0; k < 4; k++) {
							c[k] = middle.add(new Vec3(x + (k == 0 || k == 3 ? -s : s), 1, z + (k < 2 ? -s : s)).normalize().scale(r));
						}
						Paint.quad(pose, buffer, c[0], c[1], c[2], c[3], 0xff000000 | color);
					}
				}
				Vec3 rim = new Vec3(0, -Math.sin(sees), 0).scale(118);
				double wide = Math.cos(sees) * 118;
				for (int i = 0; i < 96; i++) {
					double a = i * Math.PI / 48;
					double b = (i + 1) * Math.PI / 48;
					Vec3 p = new Vec3(Math.cos(a), 0, Math.sin(a));
					Vec3 q = new Vec3(Math.cos(b), 0, Math.sin(b));
					double[][] rings = {{0, 0.95}, {0.02, 0.5}, {0.09, 0}};
					for (int k = 0; k < 2; k++) {
						Vec3 lift0 = new Vec3(0, rings[k][0] * 118, 0);
						Vec3 lift1 = new Vec3(0, rings[k + 1][0] * 118, 0);
						int c0 = Paint.color(0.62, 0.82, 1, rings[k][1]);
						int c1 = Paint.color(0.35, 0.6, 1, rings[k + 1][1]);
						Paint.dot(pose, buffer, rim.add(p.scale(wide)).add(lift0), c0);
						Paint.dot(pose, buffer, rim.add(q.scale(wide)).add(lift0), c0);
						Paint.dot(pose, buffer, rim.add(q.scale(wide)).add(lift1), c1);
						Paint.dot(pose, buffer, rim.add(p.scale(wide)).add(lift1), c1);
					}
				}
			});
		};
	}

	/** Air that burns: from where somebody is, away from where they go; how hot it is, 0 to 1. */
	public static Prop burning(Function<Float, Vec3> who, Vec3 way, Function<Float, Float> hot) {
		Vec3 along = way.normalize();
		Vec3 side = along.cross(new Vec3(0.3, 0.2, 1)).normalize();
		Vec3 up = side.cross(along);
		return (poses, nodes, eye, seconds) -> {
			float strong = hot.apply(seconds);
			if (strong <= 0.01f) {
				return;
			}
			Vec3 at = who.apply(seconds).subtract(eye);
			nodes.submitCustomGeometry(poses, RenderTypes.debugQuads(), (pose, buffer) -> {
				Random random = new Random(21);
				int many = (int) (760 * strong);
				for (int i = 0; i < many; i++) {
					double turned = random.nextDouble() * Math.PI * 2;
					double out = Math.sqrt(random.nextDouble());
					double lasts = 0.22 + 0.42 * random.nextDouble();
					double age = (seconds + random.nextDouble() * 9) % lasts / lasts;
					double back = -1.45 + 0.85 * out * out + age * age * (4 + 11 * strong) + age * 1.6;
					double wide = (0.75 * out + 0.12) * (1 + 0.35 * Math.sin(Math.min(1, age * 3) * Math.PI / 2)) * (1 - 0.75 * age * age) * (0.75 + 0.45 * strong);
					double shakes = 0.12 * Math.sin(seconds * 40 + i);
					Vec3 place = at.subtract(along.scale(back)).add(side.scale(Math.cos(turned) * wide + shakes * age)).add(up.scale(Math.sin(turned) * wide));
					double size = (0.07 + 0.19 * random.nextDouble()) * (0.55 + 0.45 * Math.min(1, age * 4)) * (1 - age) * (0.7 + 0.5 * strong) + 0.03;
					Paint.cube(pose, buffer, place, size, Paint.heat((1 - age) * (0.55 + 0.45 * strong) + 0.12, 0.85 - 0.55 * age));
				}
			});
		};
	}

	/** Light around a place, of that colour, r, g and b, as wide as that. */
	public static Prop glow(Function<Float, Vec3> where, double[] rgb, Function<Float, float[]> how) {
		return (poses, nodes, eye, seconds) -> {
			float[] h = how.apply(seconds);
			if (h[1] <= 0.01f) {
				return;
			}
			Vec3 at = where.apply(seconds).subtract(eye);
			poses.translate(at.x, at.y, at.z);
			poses.mulPose(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
			int color = Paint.color(rgb[0], rgb[1], rgb[2], h[1]);
			nodes.submitCustomGeometry(poses, RenderTypes.eyes(ChaosClient.id("textures/entity/glow.png")), (pose, buffer) -> {
				float w = h[0];
				Box.dot(pose, buffer, -w, w, 0, 0, 0, color, net.minecraft.util.LightCoordsUtil.FULL_BRIGHT, 0, 1, 0);
				Box.dot(pose, buffer, -w, -w, 0, 0, 1, color, net.minecraft.util.LightCoordsUtil.FULL_BRIGHT, 0, 1, 0);
				Box.dot(pose, buffer, w, -w, 0, 1, 1, color, net.minecraft.util.LightCoordsUtil.FULL_BRIGHT, 0, 1, 0);
				Box.dot(pose, buffer, w, w, 0, 1, 0, color, net.minecraft.util.LightCoordsUtil.FULL_BRIGHT, 0, 1, 0);
			});
		};
	}

	/** x, y, z from and to, in pixels of the model, as a villager is built. */
	private static final int[][] BUILT = {{-4, 24, -4, 4, 34, 4}, {-1, 23, 4, 1, 27, 6}, {-4, 6, -3, 4, 24, 3}, {-4, 0, -2, 0, 6, 2}, {0, 0, -2, 4, 6, 2}, {-6, 15, 2, 6, 19, 6}, {-8, 15, -2, -4, 22, 3}, {4, 15, -2, 8, 22, 3}};

	/** All that is left of a villager: embers in his shape, which the wind takes, from the head on. */
	public static Prop embers(Function<Float, Puppet.Now> who, Vec3 way, float from, float goes, float lasts) {
		Vec3 along = way.normalize();
		return (poses, nodes, eye, seconds) -> {
			if (seconds < from) {
				return;
			}
			Puppet.Now n = who.apply(seconds);
			var turn = new org.joml.Quaternionf().rotateY((float) Math.toRadians(-n.yaw())).rotateX((float) Math.toRadians(n.tip())).rotateZ((float) Math.toRadians(n.roll()));
			nodes.submitCustomGeometry(poses, RenderTypes.debugQuads(), (pose, buffer) -> {
				Random random = new Random(3);
				for (int[] b : BUILT) {
					for (int x = b[0]; x < b[3]; x += 2) {
						for (int y = b[1]; y < b[4]; y += 2) {
							for (int z = b[2]; z < b[5]; z += 2) {
								double chance = random.nextDouble();
								double sx = random.nextGaussian();
								double sy = random.nextGaussian();
								double sz = random.nextGaussian();
								if (x > b[0] && x < b[3] - 2 && y > b[1] && y < b[4] - 2 && z > b[2] && z < b[5] - 2) {
									continue;
								}
								var v = turn.transform(new org.joml.Vector3f((x + 1) * 0.0586f, (y + 1) * 0.0586f - 1, (z + 1) * 0.0586f));
								double leaves = goes + lasts * (0.75 * (1 - y / 34.0) + 0.25 * chance);
								double t = Math.max(0, seconds - leaves);
								if (t > 1.1) {
									continue;
								}
								Vec3 place = n.at().add(v.x, v.y + 1, v.z).subtract(along.scale(9 * t * t + 1.2 * t)).add(sx * 0.55 * t, sy * 0.55 * t, sz * 0.55 * t).subtract(eye);
								double flickers = (chance > 0.78 ? 0.12 : 0.02) * Math.sin(seconds * 31 + chance * 400);
								double cools = Mth.clamp((seconds - from) / (goes - from + 0.2), 0, 1);
								double hot = Mth.lerp(cools, 1.0, chance > 0.78 ? 0.50 : 0.10 + 0.10 * chance) + flickers + (t > 0 ? 0.35 * Math.exp(-t * 6) : 0);
								Paint.cube(pose, buffer, place, 0.119 * (1 - t / 1.1), Paint.heat(Math.max(0.03, hot * (1 - 0.6 * t)), 1));
							}
						}
					}
				}
			});
		};
	}
}
