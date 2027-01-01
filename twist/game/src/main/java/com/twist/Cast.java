package com.twist;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientMannequin;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.jspecify.annotations.Nullable;

/** Whoever plays in a shot, and the chart. What they do is a function of the time, so that it can be slowed, stopped and seen between two ticks. Nobody else is seen. */
public final class Cast {
	/** Where somebody is: x, y, z and the way the body is turned, all in the shot's own measure. */
	interface Path_ {
		double[] at(double t);
	}

	interface Plays<S> {
		void as(double t, S state);
	}

	/** The place of a shot: he looks along z, and x is to his left. */
	record Ground(Vec3 o, double turn) {
		Vec3 at(double x, double y, double z) {
			double a = Math.toRadians(turn), c = Math.cos(a), s = Math.sin(a);
			return o.add(x * c - z * s, y, x * s + z * c);
		}

		Vec3 at(Vec3 p) {
			return at(p.x, p.y, p.z);
		}
	}

	record Actor(Entity entity, Path_ path, Plays<EntityRenderState> plays) {
	}

	/** centre in the shot's measure, how it is turned, how wide, how strongly it glows and in which colour. */
	record Chart(Vec3 centre, double yaw, double pitch, double roll, double wide, double glow, int colour) {
	}

	/** Light behind something dark. */
	record Glow(Vec3 at, double wide, int colour, double strong) {
	}

	static volatile @Nullable Glow behind;
	static final double HIGH = 1321.0 / 1197;
	private static final int[] FINE = {1197, 900, 680, 510, 380, 285, 215};
	private static final RenderType GLOW = RenderType.create("twist_glow", RenderSetup.builder(RenderPipelines.DEBUG_QUADS).createRenderSetup());
	private static final Map<String, RenderType> SHEETS = new ConcurrentHashMap<>();
	private static final Map<Integer, Actor> ALL = new ConcurrentHashMap<>();
	private static final Map<Object, Consumer<HumanoidModel<?>>> SHAPES = Collections.synchronizedMap(new WeakHashMap<>());
	static volatile boolean on;
	/** The town's own things are seen too: its cars and the words over its shops. */
	static volatile boolean town;
	/** Everybody else and everything that flies is seen too. */
	static volatile boolean life;
	/** How white somebody is, like a creeper before it goes off. */
	private static final Map<Object, Float> WHITE = Collections.synchronizedMap(new WeakHashMap<>());
	static volatile Ground ground;
	static volatile double now;
	static volatile @Nullable Chart chart;

	private Cast() {
	}

	/** The one with the white skin. */
	static final class Hero extends ClientMannequin {
		Hero() {
			super(Minecraft.getInstance().level, Minecraft.getInstance().playerSkinRenderCache());
		}

		@Override
		public PlayerSkin getSkin() {
			return Skins.named("friend");
		}

		@Override
		public @Nullable Component belowNameDisplay() {
			return null;
		}

		@Override
		public boolean shouldShowName() {
			return false;
		}
	}

	/** Anybody; the skin may change while one looks. */
	static final class Someone extends ClientMannequin {
		private final java.util.function.DoubleFunction<String> skin;

		Someone(java.util.function.DoubleFunction<String> skin) {
			super(Minecraft.getInstance().level, Minecraft.getInstance().playerSkinRenderCache());
			this.skin = skin;
		}

		@Override
		public PlayerSkin getSkin() {
			return Skins.named(skin.apply(now));
		}

		@Override
		public @Nullable Component belowNameDisplay() {
			return null;
		}

		@Override
		public boolean shouldShowName() {
			return false;
		}
	}

	@SuppressWarnings("unchecked")
	static <S extends EntityRenderState> void add(Entity entity, Path_ path, Plays<S> plays) {
		entity.setId(910000 + 100 * ALL.size());
		if (entity instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon) {
			for (int i = 0; i < dragon.getSubEntities().length; i++) {
				dragon.getSubEntities()[i].setId(entity.getId() + 1 + i);
			}
		}
		ALL.put(entity.getId(), new Actor(entity, path, (Plays<EntityRenderState>) (Plays<?>) plays));
		move(entity, path.at(now));
		Minecraft.getInstance().level.addEntity(entity);
	}

	static void clear() {
		ALL.values().forEach(a -> a.entity.discard());
		ALL.clear();
		chart = null;
		behind = null;
		on = town = life = false;
	}

	private static void move(Entity e, double[] p) {
		Vec3 at = ground.at(p[0], p[1], p[2]);
		e.setPos(at);
		e.xOld = e.xo = at.x;
		e.yOld = e.yo = at.y;
		e.zOld = e.zo = at.z;
	}

	/** Before each picture. */
	static void at(double t) {
		now = t;
		ALL.values().forEach(a -> move(a.entity, a.path.at(t)));
	}

	public static boolean plays(Entity e) {
		return ALL.containsKey(e.getId()) || life || town && e instanceof net.minecraft.world.entity.Display;
	}

	/** Only those whose every move is given. */
	static boolean acts(Entity e) {
		return ALL.containsKey(e.getId()) || on && !life && plays(e);
	}

	static void white(Object state, double much) {
		WHITE.put(state, (float) much);
	}

	public static float white(Object state) {
		return WHITE.getOrDefault(state, 0f);
	}

	public static boolean on() {
		return on;
	}

	/** What the game thinks of him is overwritten with what he shall do. */
	public static void pose(Entity e, EntityRenderState state) {
		Actor a = ALL.get(e.getId());
		if (a == null) {
			return;
		}
		double t = now;
		state.ageInTicks = (float) (1000 + t * 20);
		state.isInvisible = false;
		if (state instanceof LivingEntityRenderState s) {
			s.bodyRot = (float) (a.path.at(t)[3] + ground.turn);
			s.yRot = s.xRot = 0;
			s.deathTime = 0;
			s.hasRedOverlay = false;
			double pos = 0, speed = 0, step = 1 / 40.0; // legs go as fast as he does
			double[] was = a.path.at(Math.max(-1, t - 3));
			for (double q = Math.max(-1, t - 3); q < t; q += step) {
				double[] is = a.path.at(q);
				double v = Math.hypot(is[0] - was[0], is[2] - was[2]) / step / 20;
				speed += (Math.min(v * 4, 1) - speed) * (1 - Math.pow(0.6, step * 20));
				pos += speed * step * 20;
				was = is;
			}
			s.walkAnimationPos = (float) pos;
			s.walkAnimationSpeed = (float) speed;
		}
		if (state instanceof HumanoidRenderState s) {
			s.swingAnimation = 0;
			s.currentSwing = null;
			s.isCrouching = false;
		}
		a.plays.as(t, state);
	}

	static void shape(Object state, Consumer<HumanoidModel<?>> how) {
		SHAPES.put(state, how);
	}

	public static void shaped(Object state, HumanoidModel<?> model) {
		Consumer<HumanoidModel<?>> how = SHAPES.get(state);
		if (how != null) {
			how.accept(model);
		}
	}

	/** Its corners in the world: upper left, upper right, lower right, lower left as one reads it. */
	static Vec3[] corners(Chart c, double more) {
		Vec3 front = Vec3.directionFromRotation((float) c.pitch, (float) (c.yaw + ground.turn)), way = front.scale(-1);
		Vec3 right = way.cross(new Vec3(0, 1, 0)).normalize(), up = right.cross(way);
		double r = Math.toRadians(c.roll);
		Vec3 x = right.scale(Math.cos(r)).add(up.scale(Math.sin(r))).scale(c.wide / 2 + more), y = up.scale(Math.cos(r)).add(right.scale(-Math.sin(r))).scale(c.wide * HIGH / 2 + more);
		Vec3 m = ground.at(c.centre);
		return new Vec3[] {m.subtract(x).add(y), m.add(x).add(y), m.add(x).subtract(y), m.subtract(x).subtract(y), front};
	}

	/** Where a point of the world is in the picture: 0 to 1 from the left and from the top; and how far. */
	static double[] seen(Vec3 p, Eye eye) {
		Vec3 way = Vec3.directionFromRotation(eye.pitch(), eye.yaw()), right = way.cross(new Vec3(0, 1, 0)).normalize(), up = right.cross(way), d = p.subtract(eye.at());
		double r = Math.toRadians(eye.roll()), x = d.dot(right), y = d.dot(up), z = d.dot(way), f = 0.5 / Math.tan(Math.toRadians(eye.lens() / 2));
		double u = x * Math.cos(r) - y * Math.sin(r), v = x * Math.sin(r) + y * Math.cos(r);
		double wide = (double) Minecraft.getInstance().getWindow().getWidth() / Minecraft.getInstance().getWindow().getHeight();
		return new double[] {0.5 + f * u / z / wide, 0.5 - f * v / z, z};
	}

	private static RenderType sheet(String name) {
		return SHEETS.computeIfAbsent(name, k -> {
			Identifier id = Identifier.fromNamespaceAndPath("twist", "sheets/" + name);
			try (var in = Files.newInputStream(Path.of(Twist.word("TWIST_CHART", "."), name + ".png"))) {
				NativeImage image = NativeImage.read(in);
				Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> name, image));
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
			return RenderType.create("twist_sheet", RenderSetup.builder(RenderPipelines.TEXT).withTexture("Sampler0", id, () -> RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)).useLightmap().createRenderSetup());
		});
	}

	static void draw(SubmitCustomGeometryEvent event) {
		Glow g = behind;
		if (on && g != null && Eye.now != null) {
			Vec3 m = g.at.subtract(event.getLevelRenderState().cameraRenderState.pos), way = m.normalize(), right = way.cross(new Vec3(0, 1, 0)).normalize(), up = right.cross(way);
			event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), GLOW, (at, to) -> {
				double[] ring = {0, 0.25, 0.5, 0.75, 1};
				for (int i = 0; i < 24; i++) {
					double p = Math.PI * i / 12, q = Math.PI * (i + 1) / 12;
					for (int k = 0; k < 4; k++) {
						int in = (int) (255 * g.strong * Math.pow(1 - ring[k], 2)) << 24 | g.colour, rim = (int) (255 * g.strong * Math.pow(1 - ring[k + 1], 2)) << 24 | g.colour;
						double[][] c = {{p, ring[k]}, {p, ring[k + 1]}, {q, ring[k + 1]}, {q, ring[k]}};
						for (int j = 0; j < 4; j++) {
							Vec3 v = m.add(right.scale(Math.cos(c[j][0]) * c[j][1] * g.wide)).add(up.scale(Math.sin(c[j][0]) * c[j][1] * g.wide));
							to.addVertex(at, (float) v.x, (float) v.y, (float) v.z).setColor(j == 1 || j == 2 ? rim : in);
						}
					}
				}
			});
		}
		Chart c = chart;
		if (!on || c == null || Eye.now == null) {
			return;
		}
		Vec3 eye = event.getLevelRenderState().cameraRenderState.pos;
		Vec3[] p = corners(c, 0);
		Vec3 thick = p[4].scale(-0.035);
		List<Vec3> f = new ArrayList<>(), b = new ArrayList<>();
		for (int i = 0; i < 4; i++) {
			f.add(p[i].subtract(eye));
			b.add(p[i].add(thick).subtract(eye));
		}
		double[] l = seen(p[0], Eye.now), r = seen(p[1], Eye.now);
		double wide = Math.hypot((l[0] - r[0]) * Minecraft.getInstance().getWindow().getWidth(), (l[1] - r[1]) * Minecraft.getInstance().getWindow().getHeight());
		int fine = FINE[0];
		for (int k : FINE) {
			fine = k > wide * 0.95 ? k : fine;
		}
		PoseStack pose = event.getPoseStack();
		var out = event.getSubmitNodeCollector();
		if (c.glow > 0) { // light around it
			Vec3[] far = corners(c, 0.42 * Math.sqrt(c.glow)), near = corners(c, 0.07);
			out.submitCustomGeometry(pose, GLOW, (at, to) -> {
				Vec3 back = p[4].scale(-0.05).subtract(eye);
				for (int i = 0; i < 4; i++) {
					int k = (i + 1) % 4, in = (int) (Math.min(1, c.glow) * 0xB0) << 24 | c.colour;
					Vec3[] q = {p[i], p[k], near[k], near[i], near[i], near[k], far[k], far[i]};
					int[] how = {0xFF000000 | 0xFFFFFF, 0xFF000000 | 0xFFFFFF, in, in, in, in, c.colour, c.colour};
					for (int j = 0; j < 8; j++) {
						Vec3 v = q[j].add(back);
						to.addVertex(at, (float) v.x, (float) v.y, (float) v.z).setColor(how[j]);
					}
				}
			});
		}
		out.submitCustomGeometry(pose, sheet("chart_" + fine), (at, to) -> {
			float[][] uv = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
			int[] order = {0, 3, 2, 1};
			for (int i = 0; i < 4; i++) {
				put(at, to, f.get(order[i]), uv[i][0], uv[i][1], 0xFFFFFFFF);
			}
		});
		out.submitCustomGeometry(pose, sheet("back"), (at, to) -> {
			int[] order = {0, 1, 2, 3};
			float[][] uv = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
			for (int i = 0; i < 4; i++) {
				put(at, to, b.get(order[i]), uv[i][0], uv[i][1], 0xFFFFFFFF);
			}
			for (int i = 0; i < 4; i++) {
				int k = (i + 1) % 4;
				for (Vec3 v : new Vec3[] {f.get(i), f.get(k), b.get(k), b.get(i), b.get(i), b.get(k), f.get(k), f.get(i)}) {
					put(at, to, v, 0.02f, 0.02f, 0xFFFFFFFF);
				}
			}
		});
	}

	private static void put(PoseStack.Pose at, VertexConsumer out, Vec3 p, float u, float v, int colour) {
		out.addVertex(at, (float) p.x, (float) p.y, (float) p.z).setColor(colour).setUv(u, v).setLight(15728880);
	}
}
