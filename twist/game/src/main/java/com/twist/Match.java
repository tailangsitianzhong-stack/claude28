package com.twist;

import com.twist.mixin.PartsMixin;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.joml.Quaternionf;

/**
 * One against one. Where everybody and every limb is, the ball, the nets, the light and the camera are worked out beforehand by tools/match.py, for each
 * picture; the animals, the meat, the dust and the blocks that fly are the game's own.
 */
final class Match extends Scene {
	/** The middle of the pitch, on the ground. */
	static final int X = Twist.number("TWIST_X", 500), Y = Twist.number("TWIST_Y", 72), Z = Twist.number("TWIST_Z", 2352);
	private static final RenderType LIGHT = RenderType.create("twist_match", RenderSetup.builder(RenderPipelines.DEBUG_QUADS).createRenderSetup());
	private static volatile Plan plan;

	/** Everything of one take; the numbers of each picture one after the other. */
	private static final class Plan {
		int rate, many;
		double[] middle = new double[3];
		final List<Doll> dolls = new ArrayList<>();
		final List<float[]> masks = new ArrayList<>();
		final List<Thing> things = new ArrayList<>();
		float[] camera;
		int[] first;
		float[] corners;
		int[] colours;
		final Map<Integer, List<String>> orders = new TreeMap<>();

		int at(double t) {
			return Math.clamp((int) Math.round(t * rate), 0, many - 1);
		}
	}

	/** x, y, z, which skin (below 0: not there), red, then six limbs with place and turn, and how far elbows and knees are bent. */
	private record Doll(String[] skins, float[] all) {
		static final int WIDE = 5 + 36 + 4;
	}

	private record Thing(List<Bits.Box> boxes, float[] all) {
	}

	Match(Stage stage, Takes takes) {
		super(stage, takes);
	}

	private static Plan read(Path file) {
		ByteBuffer in;
		try {
			in = ByteBuffer.wrap(Files.readAllBytes(file)).order(ByteOrder.LITTLE_ENDIAN);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		Plan p = new Plan();
		p.rate = in.getInt();
		p.many = in.getInt();
		p.middle = new double[] {X + 0.5, Y, Z + 0.5};
		for (int i = in.getInt(); i > 0; i--) {
			String[] skins = word(in).split(",");
			p.dolls.add(new Doll(skins, floats(in, p.many * Doll.WIDE)));
		}
		for (int i = in.getInt(); i > 0; i--) {
			List<Bits.Box> boxes = new ArrayList<>();
			for (int k = in.getInt(); k > 0; k--) {
				float[] f = floats(in, 6);
				boxes.add(new Bits.Box(f[0], f[1], f[2], f[3], f[4], f[5], in.getInt(), in.getInt() == 1));
			}
			p.things.add(new Thing(boxes, floats(in, p.many * 8)));
		}
		p.camera = floats(in, p.many * 7);
		p.first = ints(in, p.many + 1);
		p.corners = floats(in, p.first[p.many] * 12);
		p.colours = ints(in, p.first[p.many] * 4);
		for (int i = in.getInt(); i > 0; i--) {
			int tick = in.getInt();
			p.orders.computeIfAbsent(tick, k -> new ArrayList<>()).add(word(in));
		}
		while (in.hasRemaining()) {
			p.masks.add(floats(in, p.many * 13));
		}
		return p;
	}

	private static String word(ByteBuffer in) {
		byte[] b = new byte[in.getInt()];
		in.get(b);
		return new String(b, StandardCharsets.UTF_8);
	}

	private static float[] floats(ByteBuffer in, int many) {
		float[] f = new float[many];
		in.asFloatBuffer().get(f);
		in.position(in.position() + 4 * many);
		return f;
	}

	private static int[] ints(ByteBuffer in, int many) {
		int[] f = new int[many];
		in.asIntBuffer().get(f);
		in.position(in.position() + 4 * many);
		return f;
	}

	void run(String name) {
		stage.say("gamemode spectator");
		takes.hud(false);
		stage.game(() -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
		for (String rule : List.of("spawn_mobs", "advance_time", "show_advancement_messages", "advance_weather", "random_tick_speed")) {
			stage.say("gamerule minecraft:" + rule + (rule.equals("random_tick_speed") ? " 0" : " false"));
		}
		stage.say("weather clear");
		stage.say("time set " + Twist.word("TWIST_TIME", "3000"));
		stage.say(String.format(Locale.ROOT, "tp @s %d %d %d", X, Y + 30, Z));
		stage.ticks(40);
		if (name.equals("f_build")) {
			takes.land();
			stage.server(player -> {
				build(player.level());
				heights(player.level());
				return null;
			});
			stage.ticks(20);
			stage.server(player -> player.level().getServer().saveEverything(true, true, true));
			stage.ticks(20);
			return;
		}
		stage.server(player -> {
			player.level().getEntitiesOfClass(Entity.class, new AABB(new BlockPos(X, Y, Z)).inflate(160), e -> !(e instanceof ServerPlayer)).forEach(Entity::discard);
			return null;
		});
		Plan p = read(Path.of(Twist.word("TWIST_FOLK", "folk"), name + ".bin"));
		Cast.ground = new Cast.Ground(new Vec3(p.middle[0], p.middle[1], p.middle[2]), 0);
		Cast.life = Cast.on = true;
		stage.game(() -> {
			Cast.now = 0;
			plan = p;
			p.dolls.forEach(d -> add(p, d));
			for (Thing thing : p.things) {
				Bits.add(thing.boxes, t -> {
					int i = p.at(t) * 8;
					float[] a = thing.all;
					return a[i + 7] <= 0 ? null : new Bits.Place(Cast.ground.at(a[i], a[i + 1], a[i + 2]), new Quaternionf(a[i + 3], a[i + 4], a[i + 5], a[i + 6]), a[i + 7]);
				});
			}
			Eye.now = eye(p, 0);
		});
		stage.say(String.format(Locale.ROOT, "tp @s %.1f %.1f %.1f", p.middle[0] + p.camera[0], p.middle[1] + p.camera[1] + 12, p.middle[2] + p.camera[2]));
		stage.ticks(20);
		p.orders.forEach((tick, all) -> { // below 0: before the film
			if (tick < 0) {
				all.forEach(this::order);
			}
		});
		takes.land();
		film = new Film(stage, name);
		film.per = p.rate / 20;
		film.camera = (t, part) -> {
			Cast.at(t);
			return eye(p, t);
		};
		int ticks = p.many * 20 / p.rate;
		roll(Twist.number("TWIST_LONG", 0) > 0 ? Twist.number("TWIST_LONG", 0) / 100.0 : ticks / 20.0, t -> p.orders.getOrDefault((int) Math.round(t * 20), List.of()).forEach(this::order));
		film.end();
		stage.game(() -> {
			plan = null;
			Cast.clear();
			Bits.ALL.clear();
		});
	}

	private static Eye eye(Plan p, double t) {
		int i = p.at(t) * 7;
		float[] c = p.camera;
		return new Eye(Cast.ground.at(c[i], c[i + 1], c[i + 2]), c[i + 3], c[i + 4], c[i + 5], c[i + 6]);
	}

	// ---- who plays

	private static void add(Plan p, Doll d) {
		float[] a = d.all;
		Cast.Someone one = new Cast.Someone(t -> d.skins[Math.max(0, (int) a[p.at(t) * Doll.WIDE + 3])]);
		Cast.<AvatarRenderState>add(one, t -> {
			int i = p.at(t) * Doll.WIDE;
			return new double[] {a[i], a[i + 1], a[i + 2], 180};
		}, (t, s) -> {
			int i = p.at(t) * Doll.WIDE;
			s.walkAnimationSpeed = 0;
			s.hasRedOverlay = a[i + 4] > 0;
			if (a[i + 3] < 0) {
				s.isInvisible = true;
				s.scale = 0.001f;
				s.shadowRadius = 0;
				return;
			}
			Cast.shape(s, m -> limbs(m, a, i + 5));
		});
	}

	private static void limbs(HumanoidModel<?> m, float[] a, int i) {
		ModelPart[] all = {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
		for (int k = 0; k < 6; k++, i += 6) {
			all[k].setPos(a[i], a[i + 1], a[i + 2]);
			all[k].setRotation(a[i + 3], a[i + 4], a[i + 5]);
		}
		joint(m.rightArm, 40, 16, -3, -2, -1, 4).xRot = a[i];
		joint(m.leftArm, 32, 48, -1, -2, 1, 4).xRot = a[i + 1];
		joint(m.rightLeg, 0, 16, -2, 0, 0, 6).xRot = a[i + 2];
		joint(m.leftLeg, 16, 48, -2, 0, 0, 6).xRot = a[i + 3];
	}

	/** Cuts a limb in two; the lower half turns around px, py. */
	private static ModelPart joint(ModelPart limb, int u, int v, int x, int y, int px, int py) {
		Map<String, ModelPart> parts = ((PartsMixin) (Object) limb).twist$children();
		ModelPart low = parts.get("twist_low");
		if (low == null) {
			Set<Direction> sides = EnumSet.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN);
			ModelPart up = new ModelPart(List.of(new ModelPart.Cube(u, v, x, y, -2, 4, 6, 4, 0, 0, 0, false, 64, 64, sides)), Map.of());
			low = new ModelPart(List.of(new ModelPart.Cube(u, v + 4, x - px, -2, -2, 4, 8, 4, 0, 0, 0, false, 64, 64, sides),
					new ModelPart.Cube(u, v, x - px, -2, -2, 4, 8, 4, 0, 0, 0, false, 64, 64, EnumSet.of(Direction.UP))), Map.of());
			low.setPos(px, py, 0);
			parts.values().forEach(c -> c.visible = false); // the second layer has no knee
			parts.put("twist_up", up);
			parts.put("twist_low", low);
			limb.skipDraw = true;
		}
		parts.forEach((k, c) -> c.visible = k.startsWith("twist"));
		return low;
	}

	/** The nets and everything that shines. */
	static void draw(SubmitCustomGeometryEvent event) {
		Plan p = plan;
		if (p == null || Eye.now == null) {
			return;
		}
		int now = p.at(Cast.now), from = p.first[now], to = p.first[now + 1];
		Vec3 o = Cast.ground.at(0, 0, 0).subtract(event.getLevelRenderState().cameraRenderState.pos);
		for (float[] m : p.masks) { // a flat picture: which size of it (below 0: none), then its corners
			int c = now * 13;
			if (m[c] >= 0) {
				event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), Cast.sheet("mask" + (int) m[c]), (at, out) -> {
					for (int i : new int[] {0, 1, 2, 3, 3, 2, 1, 0}) {
						out.addVertex(at, (float) (o.x + m[c + 1 + i * 3]), (float) (o.y + m[c + 2 + i * 3]), (float) (o.z + m[c + 3 + i * 3])).setColor(-1).setUv(i == 1 || i == 2 ? 1 : 0, i > 1 ? 1 : 0).setLight(15728880);
					}
				});
			}
		}
		if (from == to) {
			return;
		}
		event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), LIGHT, (at, out) -> {
			for (int q = from; q < to; q++) {
				for (int k = 0; k < 4; k++) {
					int c = q * 12 + k * 3;
					out.addVertex(at, (float) (o.x + p.corners[c]), (float) (o.y + p.corners[c + 1]), (float) (o.z + p.corners[c + 2])).setColor(p.colours[q * 4 + k]);
				}
			}
		});
	}

	// ---- what the game does

	private void order(String what) {
		stage.soon(player -> {
			ServerLevel level = player.level();
			String[] w = what.split(" ");
			if (!what.startsWith("!")) { // a command; its places are counted from the middle of the pitch
				var source = player.createCommandSourceStack().withPermission(net.minecraft.server.permissions.LevelBasedPermissionSet.OWNER).withSuppressedOutput().withPosition(new Vec3(plan.middle[0], plan.middle[1], plan.middle[2]));
				level.getServer().getCommands().performPrefixedCommand(source, what);
				return;
			}
			double[] n = new double[w.length];
			for (int i = 1; i < w.length; i++) {
				try {
					n[i] = Double.parseDouble(w[i]);
				} catch (NumberFormatException e) {
					n[i] = 0;
				}
			}
			Vec3 o = new Vec3(plan.middle[0] + n[1], plan.middle[1] + n[2], plan.middle[2] + n[3]);
			Random random = new Random(what.hashCode());
			switch (w[0]) {
				case "!mob" -> { // x 0 z yaw kind: stands on the ground there
					Mob mob = (Mob) BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace(w[5])).create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
					BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(o));
					mob.snapTo(o.x, top.getY(), o.z, (float) n[4], 0);
					mob.setYHeadRot((float) n[4]);
					mob.setYBodyRot((float) n[4]);
					mob.setPersistenceRequired();
					mob.setSilent(w.length > 6);
					level.addFreshEntity(mob);
				}
				case "!hit" -> { // x y z radius, then how they fly
					Vec3 way = new Vec3(n[5], n[6], n[7]);
					for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(o, 2 * n[4], 5, 2 * n[4]), e -> e instanceof Mob && e.isAlive())) {
						one.hurtServer(level, level.damageSources().generic(), 1000);
						one.setDeltaMovement(way.add(0.3 * random.nextGaussian(), 0.25 * random.nextDouble(), 0.3 * random.nextGaussian()));
						one.needsSync = true;
						one.setOnGround(false);
					}
				}
				case "!meat" -> { // x y z how-many power, where to, items
					for (int i = 0; i < n[4]; i++) {
						var item = BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(w[9 + i % (w.length - 9)]));
						ItemEntity one = new ItemEntity(level, o.x + 0.25 * random.nextGaussian(), o.y + 0.4 * random.nextGaussian(), o.z + 0.25 * random.nextGaussian(), new ItemStack(item));
						one.setDeltaMovement(n[6] + n[5] * random.nextGaussian(), n[7] + n[5] * Math.abs(random.nextGaussian()), n[8] + n[5] * random.nextGaussian());
						one.setNeverPickUp();
						level.addFreshEntity(one);
					}
				}
				case "!break" -> { // x y z radius power, where to: the blocks there fly
					int r = (int) Math.ceil(n[4]);
					BlockPos m = BlockPos.containing(o);
					List<BlockPos> all = new ArrayList<>();
					for (BlockPos p : BlockPos.betweenClosed(m.offset(-r, -r, -r), m.offset(r, r, r))) {
						if (Vec3.atCenterOf(p).distanceTo(o) < n[4] && !level.getBlockState(p).isAir()) {
							all.add(p.immutable());
						}
					}
					for (BlockPos p : all) {
						BlockState state = level.getBlockState(p);
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
						if (!state.isCollisionShapeFullBlock(level, p) || random.nextDouble() > 0.75) {
							continue;
						}
						FallingBlockEntity one = FallingBlockEntity.fall(level, p, state);
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
						one.dropItem = false;
						one.disableDrop();
						Vec3 way = Vec3.atCenterOf(p).subtract(o).normalize().scale(n[5] * (0.5 + random.nextDouble()));
						one.setDeltaMovement(way.add(n[6], n[7] + 0.25 * random.nextDouble(), n[8]));
					}
				}
				case "!bang" -> level.explode(null, o.x, o.y, o.z, (float) n[4], false, Level.ExplosionInteraction.NONE);
				default -> throw new IllegalArgumentException(what);
			}
		});
	}

	// ---- the pitch

	/** How high the land is, 241 by 241 blocks around the middle, for tools/match.py. */
	private static void heights(ServerLevel level) {
		byte[] all = new byte[241 * 241];
		for (int z = -120; z <= 120; z++) {
			for (int x = -120; x <= 120; x++) {
				level.getChunk(X + x >> 4, Z + z >> 4);
				all[(z + 120) * 241 + x + 120] = (byte) (level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, X + x, Z + z) - Y);
			}
		}
		try {
			Path file = Path.of(Twist.word("TWIST_OUT", "out"), "heights.bin");
			Files.createDirectories(file.getParent());
			Files.write(file, all);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** Somebody made the ground even, laid the lines and put up two goals; the nets are drawn. */
	private static void build(ServerLevel level) {
		int wide = 12, far = 24;
		var air = Blocks.AIR.defaultBlockState();
		for (int x = -wide - 14; x <= wide + 14; x++) {
			for (int z = -far - 14; z <= far + 14; z++) {
				double out = Math.hypot(Math.max(0, Math.abs(x) - wide), Math.max(0, Math.abs(z) - far));
				BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(X + x, 0, Z + z)).below();
				int high = top.getY(), to = Y - 1 + (int) Math.round(Math.signum(high - Y + 1) * Math.max(0, Math.min(Math.abs(high - Y + 1), (out - 1) / 2.2)));
				if (out > 14) {
					continue;
				}
				for (int y = Math.max(high, to) + 6; y > to; y--) {
					level.setBlock(new BlockPos(X + x, y, Z + z), air, 2 | 16);
				}
				for (int y = Math.min(high, to); y < to; y++) {
					level.setBlock(new BlockPos(X + x, y, Z + z), Blocks.DIRT.defaultBlockState(), 2 | 16);
				}
				level.setBlock(new BlockPos(X + x, to, Z + z), Blocks.GRASS_BLOCK.defaultBlockState(), 2 | 16);
				if (out > 1.5 && (x * 31 + z * 17 ^ x * z * 7) % 4 == 0) {
					level.setBlock(new BlockPos(X + x, to + 1, Z + z), Blocks.SHORT_GRASS.defaultBlockState(), 2 | 16);
				}
			}
		}
		var line = Blocks.CONCRETE.white().defaultBlockState();
		for (int x = -10; x <= 10; x++) {
			for (int z = -20; z <= 20; z++) {
				boolean box = Math.abs(x) <= 6 && Math.abs(z) == 14 || Math.abs(x) == 6 && Math.abs(z) >= 14;
				boolean ring = Math.abs(Math.hypot(x, z) - 4) < 0.5;
				if (Math.abs(x) == 10 || Math.abs(z) == 20 || z == 0 || box || ring) {
					level.setBlock(new BlockPos(X + x, Y - 1, Z + z), line, 2);
				}
			}
		}
		goal(level, 20);
		goal(level, -20);
	}

	static void goal(ServerLevel level, int z) {
		var post = Blocks.QUARTZ_BLOCK.defaultBlockState();
		for (int x = -4; x <= 4; x++) {
			for (int y = 0; y < 4; y++) {
				if (Math.abs(x) == 4 || y == 3) {
					level.setBlock(new BlockPos(X + x, Y + y, Z + z), post, 2);
				}
			}
		}
	}
}
