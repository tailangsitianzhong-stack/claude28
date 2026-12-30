package com.overbuilt.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * A robot: parts of blocks that move against each other. All parts are built in one place, as it stands with straight legs, its feet at
 * height 0, looking to the south, its middle in the block x 0; how it moves is worked out from where its body and its feet are.
 */
final class Rig {
	/** What a block looks like, by its place in a mass and how far that is from its sides. */
	interface Skin {
		BlockState at(int x, int y, int z, int dx, int dy, int dz);
	}

	/** A single block, as big as told on each side and tilted, that may turn around itself, so many times as fast as the others; without an axis it does not. */
	private record Wheel(BlockState state, Vector3f at, Vector3f size, Vector3f tilt, Direction.Axis axis, float speed, float phase) {
		Wheel mirrored() {
			return new Wheel(axis == null ? state.mirror(Mirror.FRONT_BACK) : state, new Vector3f(1 - at.x, at.y, at.z), size, new Vector3f(tilt.x, -tilt.y, -tilt.z), axis, speed, phase);
		}
	}

	/** What goes from one part to another and gets longer and shorter with them: a piston, or a hose that hangs through by so much. */
	private record Link(Part from, Vector3f a, Part to, Vector3f b, float wide, float sag, BlockState outer, BlockState rod) {}

	/** For what there are stairs. */
	private static final Map<String, String> STAIRS = Map.of("minecraft:smooth_quartz", "smooth_quartz_stairs", "minecraft:cut_copper", "cut_copper_stairs", "minecraft:polished_deepslate", "polished_deepslate_stairs",
			"minecraft:polished_blackstone", "polished_blackstone_stairs", "minecraft:deepslate_tiles", "deepslate_tile_stairs", "minecraft:exposed_cut_copper", "exposed_cut_copper_stairs",
			"create:polished_cut_deepslate", "create:polished_cut_deepslate_stairs", "create:polished_cut_andesite", "create:polished_cut_andesite_stairs", "create:polished_cut_calcite", "create:polished_cut_calcite_stairs");

	static final class Part {
		final String name;
		/** Of what it hangs, or null. */
		final Part of;
		final Vector3f pivot;
		/** How it is turned for good, by degrees around x, y and z. */
		final Vector3f tilt = new Vector3f();
		/** How big its blocks are, and where the first of them is. */
		float scale = 1;
		final Vector3f base = new Vector3f();
		final Grid grid = new Grid();
		private final List<Wheel> wheels = new ArrayList<>();
		/** Turns by itself, like a wheel, or null. */
		Direction.Axis axis;
		float speed;
		private Map<ChunkSectionLayer, List<Grid.Face>> faces;
		private Map<ChunkSectionLayer, List<Grid.Face>> loose;

		private Part(String name, Part of, Vector3f pivot) {
			this.name = name;
			this.of = of;
			this.pivot = pivot;
		}

		Part tilt(double x, double y, double z) {
			tilt.set(x, y, z);
			return this;
		}

		/** Its blocks are a little further that way than all others, by their own size. */
		Part shift(double x, double y, double z) {
			base.add((float) x * scale, (float) y * scale, (float) z * scale);
			return this;
		}

		/** From its blocks to where it was built. */
		private Matrix4f cells(Matrix4f m) {
			return m.translate(base).scale(scale);
		}

		void set(int x, int y, int z, String state) {
			grid.set(x, y, z, state == null ? null : state(state));
		}

		/** The same on both sides. */
		void two(int x, int y, int z, String state) {
			set(x, y, z, state);
			grid.set(-x, y, z, state(state).mirror(Mirror.FRONT_BACK));
		}

		void box(int x0, int y0, int z0, int x1, int y1, int z1, String state) {
			mass(x0, y0, z0, x1, y1, z1, 0, (x, y, z, dx, dy, dz) -> state(state));
		}

		/** A box whose edges are cut off by so much. */
		void mass(int x0, int y0, int z0, int x1, int y1, int z1, int cut, Skin skin) {
			for (int x = x0; x <= x1; x++) {
				for (int y = y0; y <= y1; y++) {
					for (int z = z0; z <= z1; z++) {
						int dx = Math.min(x - x0, x1 - x);
						int dy = Math.min(y - y0, y1 - y);
						int dz = Math.min(z - z0, z1 - z);
						if (dx + dy >= cut && dy + dz >= cut && dx + dz >= cut) {
							BlockState state = skin.at(x, y, z, dx, dy, dz);
							if (state != null) {
								grid.set(x, y, z, state);
							}
						}
					}
				}
			}
		}

		/** Round, along an axis from a to b; for the skin dx is how far it is from the rim, dy from the ends. */
		void tube(Direction.Axis axis, double cx, double cy, double cz, double wide, int a, int b, Skin skin) {
			int r = (int) Math.ceil(wide);
			for (int i = -r; i <= r; i++) {
				for (int k = -r; k <= r; k++) {
					double far = Math.hypot(i, k);
					if (far > wide + 0.2) {
						continue;
					}
					for (int s = a; s <= b; s++) {
						int x = axis == Direction.Axis.X ? s : (int) cx + i;
						int y = axis == Direction.Axis.Y ? s : (int) cy + (axis == Direction.Axis.X ? i : k);
						int z = axis == Direction.Axis.Z ? s : (int) cz + k;
						BlockState state = skin.at(x, y, z, (int) (wide + 0.2 - far), Math.min(s - a, b - s), 0);
						if (state != null) {
							grid.set(x, y, z, state);
						}
					}
				}
			}
		}

		/** From one box at a height to another one at another height, each from x0, z0 to x1, z1, its corners cut off by so much. */
		void loft(int y0, double[] a, int y1, double[] b, int cut, Skin skin) {
			loft(false, y0, a, y1, b, cut, skin);
		}

		/** The same along z, each box from x0, y0 to x1, y1. */
		void loftZ(int z0, double[] a, int z1, double[] b, int cut, Skin skin) {
			loft(true, z0, a, z1, b, cut, skin);
		}

		private void loft(boolean along, int s0, double[] a, int s1, double[] b, int cut, Skin skin) {
			for (int s = s0; s <= s1; s++) {
				double u = s1 == s0 ? 0 : (s - s0) / (double) (s1 - s0);
				int[] box = new int[4];
				for (int i = 0; i < 4; i++) {
					double at = a[i] + (b[i] - a[i]) * u;
					box[i] = (int) (at < 0 ? -Math.floor(-at + 0.5) : Math.floor(at + 0.5)); // the same on both sides
				}
				int ends = Math.min(s - s0, s1 - s);
				for (int x = box[0]; x <= box[2]; x++) {
					for (int k = box[1]; k <= box[3]; k++) {
						int dx = Math.min(x - box[0], box[2] - x);
						int dk = Math.min(k - box[1], box[3] - k);
						if (dx + dk < cut) {
							continue;
						}
						BlockState state = along ? skin.at(x, k, s, dx, dk, ends) : skin.at(x, s, k, dx, ends, dk);
						if (state != null) {
							grid.set(x, along ? k : s, along ? s : k, state);
						}
					}
				}
			}
		}

		/** What is there already becomes that. */
		void paint(int x0, int y0, int z0, int x1, int y1, int z1, String state) {
			for (int x = x0; x <= x1; x++) {
				for (int y = y0; y <= y1; y++) {
					for (int z = z0; z <= z1; z++) {
						if (!grid.get(x, y, z).isAir()) {
							set(x, y, z, state);
						}
					}
				}
			}
		}

		void clear(int x0, int y0, int z0, int x1, int y1, int z1) {
			for (int x = x0; x <= x1; x++) {
				for (int y = y0; y <= y1; y++) {
					for (int z = z0; z <= z1; z++) {
						grid.set(x, y, z, null);
					}
				}
			}
		}

		/** Its upper and lower edges are no longer sharp where there are stairs for that. */
		void soften() {
			Map<BlockPos, BlockState> soft = new HashMap<>();
			for (var cell : grid.cells.long2ObjectEntrySet()) {
				BlockPos pos = BlockPos.of(cell.getLongKey());
				String stairs = STAIRS.get(BuiltInRegistries.BLOCK.getKey(cell.getValue().getBlock()).toString());
				boolean up = grid.getBlockState(pos.above()).isAir();
				boolean down = grid.getBlockState(pos.below()).isAir();
				if (stairs == null || up == down) {
					continue;
				}
				List<Direction> open = new ArrayList<>();
				for (Direction side : Direction.Plane.HORIZONTAL) {
					if (grid.getBlockState(pos.relative(side)).isAir()) {
						open.add(side);
					}
				}
				if (open.isEmpty() || open.size() > 2 || open.size() == 2 && open.get(0).getAxis() == open.get(1).getAxis()) {
					continue;
				}
				Direction high = open.get(0).getOpposite();
				String shape = "straight";
				if (open.size() == 2) {
					Direction other = open.get(1).getOpposite();
					shape = "outer_left";
					if (other != high.getCounterClockWise()) {
						high = other;
					}
				}
				soft.put(pos, state(stairs + "[facing=" + high.getSerializedName() + ",half=" + (up ? "bottom" : "top") + ",shape=" + shape + "]"));
			}
			soft.forEach((pos, state) -> grid.set(pos.getX(), pos.getY(), pos.getZ(), state));
		}

		void ball(int cx, int cy, int cz, double wide, Skin skin) {
			int r = (int) Math.ceil(wide);
			for (int x = -r; x <= r; x++) {
				for (int y = -r; y <= r; y++) {
					for (int z = -r; z <= r; z++) {
						if (x * x + y * y + z * z <= (wide + 0.3) * (wide + 0.3)) {
							grid.set(cx + x, cy + y, cz + z, skin.at(cx + x, cy + y, cz + z, 0, 0, 0));
						}
					}
				}
			}
		}

		/** A wheel in the middle of that block. */
		void wheel(String state, double x, double y, double z, double size, Direction.Axis axis, double speed) {
			wheels.add(new Wheel(state(state), new Vector3f((float) x + 0.5f, (float) y + 0.5f, (float) z + 0.5f), new Vector3f((float) size), new Vector3f(), axis, (float) speed, 0));
		}

		/** A single block of any size, around the middle of that block, tilted by degrees around x, y and z. */
		void piece(String state, double x, double y, double z, double wide, double high, double deep, double rx, double ry, double rz) {
			wheels.add(new Wheel(state(state), new Vector3f((float) x + 0.5f, (float) y + 0.5f, (float) z + 0.5f), new Vector3f((float) wide, (float) high, (float) deep), new Vector3f((float) rx, (float) ry, (float) rz), null, 0, 0));
		}

		void piece(String state, double x, double y, double z, double wide, double high, double deep) {
			piece(state, x, y, z, wide, high, deep, 0, 0, 0);
		}

		/** One on each side. */
		void pieces(String state, double x, double y, double z, double wide, double high, double deep, double rx, double ry, double rz) {
			piece(state, x, y, z, wide, high, deep, rx, ry, rz);
			wheels.add(wheels.get(wheels.size() - 1).mirrored());
		}

		void pieces(String state, double x, double y, double z, double wide, double high, double deep) {
			pieces(state, x, y, z, wide, high, deep, 0, 0, 0);
		}

		void wheels(String state, double x, double y, double z, double size, Direction.Axis axis, double speed) {
			wheel(state, x, y, z, size, axis, speed);
			wheel(state, -x, y, z, size, axis, speed);
		}
	}

	/** Two parts and a foot; the way in which its knee goes. */
	record Leg(Part upper, Part lower, Part foot, Vector3d hip, Vector3d knee, Vector3d ankle, Vector3d bends) {}

	/** How it stands at one moment. */
	static final class Stance {
		/** How far the body is from where it was built, and how it is turned: around x (nods), y and z. */
		double x;
		double y;
		double z;
		double nods;
		double turns;
		double leans;
		/** Where the ankles are, from where they were built. */
		final double[][] feet = new double[4][3];
		/** In which way the feet point, up or down. */
		final double[] toes = new double[4];
		/** The other parts, by degrees around x, y and z. */
		final Map<String, double[]> parts = new HashMap<>();

		Stance part(String name, double x, double y, double z) {
			parts.put(name, new double[] {x, y, z});
			return this;
		}

		/** That much of the way to another one. */
		Stance to(Stance other, double part) {
			Stance now = new Stance();
			now.x = x + (other.x - x) * part;
			now.y = y + (other.y - y) * part;
			now.z = z + (other.z - z) * part;
			now.nods = nods + (other.nods - nods) * part;
			now.turns = turns + (other.turns - turns) * part;
			now.leans = leans + (other.leans - leans) * part;
			for (int i = 0; i < 4; i++) {
				now.toes[i] = toes[i] + (other.toes[i] - toes[i]) * part;
				for (int k = 0; k < 3; k++) {
					now.feet[i][k] = feet[i][k] + (other.feet[i][k] - feet[i][k]) * part;
				}
			}
			java.util.Set<String> names = new java.util.HashSet<>(parts.keySet());
			names.addAll(other.parts.keySet());
			for (String name : names) {
				double[] a = parts.getOrDefault(name, new double[3]);
				double[] b = other.parts.getOrDefault(name, new double[3]);
				now.part(name, a[0] + (b[0] - a[0]) * part, a[1] + (b[1] - a[1]) * part, a[2] + (b[2] - a[2]) * part);
			}
			return now;
		}
	}

	private static final Map<String, BlockState> STATES = new HashMap<>();
	private static final QuadInstance LIT = new QuadInstance();
	final Map<String, Part> parts = new LinkedHashMap<>();
	final List<Leg> legs = new ArrayList<>();
	private final List<Link> links = new ArrayList<>();
	/** How big the blocks of the parts that come next are, and where the first of them is. */
	private float scale = 1;
	private final Vector3f base = new Vector3f();

	static BlockState state(String text) {
		return STATES.computeIfAbsent(text, key -> {
			try {
				return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, key, false).blockState();
			} catch (CommandSyntaxException e) {
				throw new IllegalArgumentException(key, e);
			}
		});
	}

	/** It is seen in the dark as well. */
	Rig bright() {
		parts.values().forEach(part -> part.grid.bright = true);
		return this;
	}

	/** From now on all places are told in blocks that are so big; those at x 0 and z 0 have their middle in the middle of the robot, that is at z. */
	Rig fine(double scale, double z) {
		this.scale = (float) scale;
		base.set((float) (0.5 - scale / 2), 0, (float) (z - scale / 2));
		return this;
	}

	float fine() {
		return scale;
	}

	private Vector3f built(double x, double y, double z) {
		return new Vector3f((float) x, (float) y, (float) z).mul(scale).add(base);
	}

	Part part(String name, Part of, double x, double y, double z) {
		Part part = new Part(name, of, built(x, y, z));
		part.scale = scale;
		part.base.set(base);
		parts.put(name, part);
		return part;
	}

	/** The same part on the other side, and all that hangs on it; what is told apart by its name has an r there instead of an l at its end. */
	Part mirror(Part part) {
		return mirror(part, part.of);
	}

	private Part mirror(Part part, Part of) {
		Part other = new Part(part.name.substring(0, part.name.length() - 1) + "r", of, new Vector3f(1 - part.pivot.x, part.pivot.y, part.pivot.z));
		other.scale = part.scale;
		other.base.set(1 - part.scale - part.base.x, part.base.y, part.base.z);
		other.tilt.set(part.tilt.x, -part.tilt.y, -part.tilt.z);
		for (var cell : part.grid.cells.long2ObjectEntrySet()) {
			long at = cell.getLongKey();
			other.grid.set(-BlockPos.getX(at), BlockPos.getY(at), BlockPos.getZ(at), cell.getValue().mirror(Mirror.FRONT_BACK));
		}
		part.wheels.forEach(one -> other.wheels.add(one.mirrored()));
		other.axis = part.axis;
		other.speed = part.speed;
		parts.put(other.name, other);
		for (Part one : List.copyOf(parts.values())) {
			if (one.of == part) {
				mirror(one, other);
			}
		}
		return other;
	}

	/** The same part so much further back, and all that hangs on it; it has a 2 in its name instead of a 1. */
	Part behind(Part part, Part of, double back) {
		Part other = new Part(part.name.replace('1', '2'), of, new Vector3f(part.pivot).sub(0, 0, (float) back * scale));
		other.scale = part.scale;
		other.base.set(part.base).sub(0, 0, (float) back * scale);
		other.tilt.set(part.tilt);
		other.grid.cells.putAll(part.grid.cells);
		other.wheels.addAll(part.wheels);
		other.axis = part.axis;
		other.speed = part.speed;
		parts.put(other.name, other);
		for (Part one : List.copyOf(parts.values())) {
			if (one.of == part) {
				behind(one, other, back);
			}
		}
		return other;
	}

	/** All edges that can be are no longer sharp. */
	Rig soften() {
		parts.values().forEach(Part::soften);
		return this;
	}

	/** A piston from a place of one part to a place of another one; those whose names end with an l have one on the other side as well. */
	void piston(String from, double ax, double ay, double az, String to, double bx, double by, double bz, double wide, String outer, String rod) {
		link(from, ax, ay, az, to, bx, by, bz, wide, 0, outer, rod);
	}

	/** A hose that hangs through. */
	void hose(String from, double ax, double ay, double az, String to, double bx, double by, double bz, double wide, double sag, String state) {
		link(from, ax, ay, az, to, bx, by, bz, wide, sag, state, state);
	}

	private void link(String from, double ax, double ay, double az, String to, double bx, double by, double bz, double wide, double sag, String outer, String rod) {
		Vector3f a = built(ax, ay, az);
		Vector3f b = built(bx, by, bz);
		links.add(new Link(parts.get(from), a, parts.get(to), b, (float) wide * scale, (float) sag * scale, state(outer), state(rod)));
		if (ax != 0.5 || bx != 0.5) {
			links.add(new Link(parts.get(other(from)), new Vector3f(1 - a.x, a.y, a.z), parts.get(other(to)), new Vector3f(1 - b.x, b.y, b.z), (float) wide * scale, (float) sag * scale, state(outer), state(rod)));
		}
	}

	private String other(String name) {
		String other = name.substring(0, name.length() - 1) + "r";
		return name.endsWith("l") && parts.containsKey(other) ? other : name;
	}

	/** A wheel made of blocks, with teeth; without an inside it is only a ring. */
	Part gear(String name, Part of, Direction.Axis axis, int x, int y, int z, double wide, int teeth, int thick, String rim, String inside, String hub, double speed) {
		Part gear = part(name, of, x + 0.5, y + 0.5, z + 0.5);
		gear.axis = axis;
		gear.speed = (float) speed;
		int r = (int) Math.ceil(wide + 2);
		for (int i = -r; i <= r; i++) {
			for (int k = -r; k <= r; k++) {
				double far = Math.hypot(i, k);
				double turn = Math.atan2(k, i) * teeth / Math.PI / 2;
				boolean tooth = Math.abs(turn - Math.round(turn)) < 0.25;
				if (far > wide + (tooth ? 0.3 + Math.max(1, wide / 6) : 0.3)) {
					continue;
				}
				String what = far > wide - Math.max(1, wide / 5) ? rim : far <= Math.max(0.5, wide / 5) ? hub : Math.min(Math.abs(i), Math.abs(k)) < Math.max(0.6, wide / 9) || Math.abs(Math.abs(i) - Math.abs(k)) < wide / 9 ? inside : null;
				if (what == null) {
					continue;
				}
				for (int s = 0; s < thick; s++) {
					gear.set(axis == Direction.Axis.X ? x + s : x + i, axis == Direction.Axis.Y ? y + s : y + (axis == Direction.Axis.X ? i : k), axis == Direction.Axis.Z ? z + s : z + k, what);
				}
			}
		}
		return gear;
	}

	void leg(Part upper, Part lower, Part foot, double bendX, double bendZ) {
		legs.add(new Leg(upper, lower, foot, new Vector3d(upper.pivot), new Vector3d(lower.pivot), new Vector3d(foot.pivot), new Vector3d(bendX, 0, bendZ).normalize()));
	}

	/** Turns what points down and bends that way so that it points along down and bends along bends. */
	private static Matrix4f turn(Vector3d from, Vector3d to, Vector3d down, Vector3d bends0, Vector3d bends) {
		Vector3d u0 = new Vector3d(0, -1, 0);
		Vector3d s0 = new Vector3d(u0).cross(bends0);
		Vector3d f = new Vector3d(bends).sub(new Vector3d(down).mul(bends.dot(down))).normalize();
		Vector3d s = new Vector3d(down).cross(f);
		Matrix3f a = new Matrix3f(new Vector3f(u0), new Vector3f(bends0), new Vector3f(s0));
		Matrix3f b = new Matrix3f(new Vector3f(down), new Vector3f(f), new Vector3f(s));
		return new Matrix4f().translate(new Vector3f(to)).mul(new Matrix4f(b.mul(a.transpose()))).translate(new Vector3f(from).negate());
	}

	/** Where every part is. */
	private Map<Part, Matrix4f> pose(Stance stance, float spins) {
		Map<Part, Matrix4f> at = new HashMap<>();
		for (Part part : parts.values()) {
			if (part.of == null && !part.name.equals("body")) {
				continue; // legs
			}
			if (part.of == null) {
				Matrix4f m = new Matrix4f().translate((float) stance.x, (float) stance.y, (float) stance.z);
				at.put(part, turned(m, part, new double[] {stance.nods, stance.turns, stance.leans}, spins));
			} else if (at.containsKey(part.of)) {
				at.put(part, turned(new Matrix4f(at.get(part.of)), part, stance.parts.getOrDefault(part.name, new double[3]), spins));
			}
		}
		Matrix4f body = at.get(parts.get("body"));
		for (int i = 0; i < legs.size(); i++) {
			Leg leg = legs.get(i);
			Vector3f hip0 = new Vector3f(leg.hip).mulPosition(body);
			Vector3d hip = new Vector3d(hip0);
			Vector3d ankle = new Vector3d(leg.ankle).add(stance.feet[i][0], stance.feet[i][1], stance.feet[i][2]);
			double long0 = leg.hip.distance(leg.knee);
			double long1 = leg.knee.distance(leg.ankle);
			Vector3d way = new Vector3d(ankle).sub(hip);
			double far = Math.min(way.length(), (long0 + long1) * 0.9995);
			way.normalize();
			ankle = new Vector3d(hip).add(new Vector3d(way).mul(far)); // it cannot be longer than it is
			double along = (long0 * long0 - long1 * long1 + far * far) / (2 * far);
			double aside = Math.sqrt(Math.max(0, long0 * long0 - along * along));
			Vector3d bends = new Vector3d(leg.bends).sub(new Vector3d(way).mul(leg.bends.dot(way))).normalize();
			Vector3d knee = new Vector3d(hip).add(new Vector3d(way).mul(along)).add(new Vector3d(bends).mul(aside));
			at.put(leg.upper, turn(leg.hip, hip, new Vector3d(knee).sub(hip).normalize(), leg.bends, leg.bends));
			at.put(leg.lower, turn(leg.knee, knee, new Vector3d(ankle).sub(knee).normalize(), leg.bends, leg.bends));
			at.put(leg.foot, new Matrix4f().translate(new Vector3f(ankle)).rotateX((float) Math.toRadians(stance.toes[i])).translate(new Vector3f(leg.ankle).negate()));
		}
		for (Part part : parts.values()) { // what sits on them
			if (!at.containsKey(part) && at.containsKey(part.of)) {
				at.put(part, turned(new Matrix4f(at.get(part.of)), part, new double[3], spins));
			}
		}
		return at;
	}

	private static Matrix4f turned(Matrix4f m, Part part, double[] turn, float spins) {
		m.translate(part.pivot).rotateY((float) Math.toRadians(part.tilt.y)).rotateZ((float) Math.toRadians(part.tilt.z)).rotateX((float) Math.toRadians(part.tilt.x));
		m.rotateY((float) Math.toRadians(turn[1])).rotateZ((float) Math.toRadians(turn[2])).rotateX((float) Math.toRadians(turn[0]));
		if (part.axis != null) {
			spin(m, part.axis, spins * part.speed);
		}
		return m.translate(-part.pivot.x, -part.pivot.y, -part.pivot.z);
	}

	/** Where the middle of each of its blocks is as it was built, for one after another. */
	void each(java.util.function.Consumer<Vector3f> each) {
		for (Part part : parts.values()) {
			Matrix4f m = new Matrix4f();
			for (Part one = part; one != null; one = one.of) {
				m = turned(new Matrix4f(), one, new double[3], 0).mul(m);
			}
			part.cells(m);
			for (long at : part.grid.cells.keySet()) {
				each.accept(m.transformPosition(new Vector3f(BlockPos.getX(at) + 0.5f, BlockPos.getY(at) + 0.5f, BlockPos.getZ(at) + 0.5f)));
			}
		}
	}

	private static void spin(Matrix4f m, Direction.Axis axis, float by) {
		switch (axis) {
			case X -> m.rotateX(by);
			case Y -> m.rotateY(by);
			case Z -> m.rotateZ(by);
		}
	}

	/** Where a point of a part is at that moment, from the feet of the robot. */
	Vector3f where(Stance stance, String part, double x, double y, double z) {
		return new Vector3f((float) x, (float) y, (float) z).mulPosition(pose(stance, 0).get(parts.get(part)));
	}

	private static double height(BlockPos at) {
		double noise = Math.sin(at.getX() * 12.9898 + at.getY() * 78.233 + at.getZ() * 37.719) * 43758.5453;
		return at.getY() + (noise - Math.floor(noise)) * 1.4;
	}

	/** Works out what it looks like; takes a moment. */
	void bake() {
		for (Part part : parts.values()) {
			part.faces = part.grid.faces(false, pos -> 0);
			part.wheels.replaceAll(one -> one.axis == null ? one : new Wheel(one.state, one.at, one.size, one.tilt, one.axis, one.speed, ((int) Math.floor(one.at.x) + (int) Math.floor(one.at.y) + (int) Math.floor(one.at.z) & 1) * (float) Math.PI / 8));
		}
	}

	/** Its blocks one by one, from below. */
	private static Map<ChunkSectionLayer, List<Grid.Face>> loose(Part part) {
		if (part.loose == null) {
			double[] ranks = part.grid.cells.keySet().longStream().mapToDouble(at -> height(BlockPos.of(at))).sorted().toArray();
			part.loose = part.grid.faces(true, pos -> Math.max(0, java.util.Arrays.binarySearch(ranks, height(pos))) / (double) ranks.length);
		}
		return part.loose;
	}

	private static final Map<BlockState, Map<ChunkSectionLayer, List<Grid.Face>>> WHEELS = new HashMap<>();

	private static Map<ChunkSectionLayer, List<Grid.Face>> wheel(BlockState state) {
		return WHEELS.computeIfAbsent(state, key -> {
			Grid grid = new Grid();
			grid.set(0, 0, 0, key);
			return grid.faces(true, pos -> 0);
		});
	}

	/**
	 * Draws it where the poses are. The eye is from there; spins is how far its wheels have turned; red is how hot it is; works is how it is
	 * put together, or null.
	 */
	void draw(Stance stance, float spins, float red, Works works, float t, Vector3f eye, PoseStack poses, SubmitNodeCollector nodes) {
		if (parts.values().iterator().next().faces == null) {
			bake();
		}
		Map<Part, Matrix4f> at = pose(stance, spins);
		Matrix4f wobble = works == null ? null : works.wobble(t);
		Map<Part, Matrix4f> drawn = new HashMap<>();
		for (Part part : parts.values()) {
			Matrix4f m = at.get(part);
			Works.Step step = null;
			for (Part one = part; works != null && step == null && one != null; one = one.of) {
				step = works.step(one.name); // what nothing is said about comes with that on which it hangs
			}
			boolean loose = works != null && works.loose(step, t);
			if (works != null) {
				Matrix4f place = works.place(step, t);
				if (place == null) {
					continue;
				}
				m = new Matrix4f(wobble).mul(place).mul(m);
			}
			if (!loose && (step == null || t >= step.ends())) {
				drawn.put(part, m);
			}
			m = part.cells(new Matrix4f(m));
			Matrix4f whole = m;
			Works.Step now = step;
			Vector3f from = new Matrix4f(m).invert().transformPosition(new Vector3f(eye));
			poses.pushPose();
			poses.mulPose(m);
			(loose ? loose(part) : part.faces).forEach((layer, faces) -> nodes.submitCustomGeometry(poses, type(layer), (pose, buffer) -> {
				PoseStack each = new PoseStack();
				if (loose) {
					Grid.Face last = null;
					Matrix4f place = null;
					for (Grid.Face face : faces) {
						if (last == null || last.x() != face.x() || last.y() != face.y() || last.z() != face.z()) {
							place = works.block(now, t, face.x(), face.y(), face.z(), face.order(), whole);
							last = face;
						}
						if (place != null) {
							each.pushPose();
							each.mulPose(pose.pose());
							each.mulPose(place);
							put(buffer, each.last(), face, red);
							each.popPose();
						}
					}
					return;
				}
				for (Grid.Face face : faces) {
					if (face.full() != null && behind(face, from)) {
						continue;
					}
					each.pushPose();
					each.mulPose(pose.pose());
					each.translate(face.x(), face.y(), face.z());
					put(buffer, each.last(), face, red);
					each.popPose();
				}
			}));
			for (int i = 0; i < part.wheels.size(); i++) {
				Wheel one = part.wheels.get(i);
				float[] on = works == null ? new float[] {1, 0} : works.wheel(step, t, i, one.axis == null);
				if (on == null) {
					continue;
				}
				poses.pushPose();
				poses.translate(one.at.x, one.at.y, one.at.z);
				Matrix4f turned = new Matrix4f().rotateY((float) Math.toRadians(one.tilt.y)).rotateZ((float) Math.toRadians(one.tilt.z)).rotateX((float) Math.toRadians(one.tilt.x));
				if (one.axis != null) {
					spin(turned, one.axis, one.phase + spins * one.speed * ((one.phase > 0) ? -1 : 1) + on[1]);
				}
				poses.mulPose(turned);
				poses.scale(one.size.x * on[0], one.size.y * on[0], one.size.z * on[0]);
				poses.translate(-0.5f, -0.5f, -0.5f);
				single(one.state, red, poses, nodes);
				poses.popPose();
			}
			poses.popPose();
		}
		for (Link link : links) {
			if (drawn.containsKey(link.from) && drawn.containsKey(link.to)) {
				draw(link, drawn.get(link.from).transformPosition(new Vector3f(link.a)), drawn.get(link.to).transformPosition(new Vector3f(link.b)), red, poses, nodes);
			}
		}
	}

	private static void single(BlockState state, float red, PoseStack poses, SubmitNodeCollector nodes) {
		wheel(state).forEach((layer, faces) -> nodes.submitCustomGeometry(poses, type(layer), (pose, buffer) -> {
			for (Grid.Face face : faces) {
				put(buffer, pose, face, red);
			}
		}));
	}

	private static void draw(Link link, Vector3f a, Vector3f b, float red, PoseStack poses, SubmitNodeCollector nodes) {
		if (link.sag == 0) {
			Vector3f way = new Vector3f(b).sub(a);
			rod(link.outer, a, new Vector3f(way).mul(0.6f).add(a), link.wide, red, poses, nodes);
			rod(link.rod, new Vector3f(way).mul(0.55f).add(a), b, link.wide * 0.55f, red, poses, nodes);
			return;
		}
		Vector3f middle = new Vector3f(a).add(b).mul(0.5f).sub(0, link.sag * 2, 0);
		int many = Math.clamp(Math.round((a.distance(middle) + middle.distance(b)) / link.wide / 1.2f), 4, 24);
		Vector3f last = a;
		for (int i = 1; i <= many; i++) {
			float u = i / (float) many;
			Vector3f next = new Vector3f(a).mul((1 - u) * (1 - u)).add(new Vector3f(middle).mul(2 * u * (1 - u))).add(new Vector3f(b).mul(u * u));
			rod(link.outer, last, next, link.wide * (i % 2 == 0 ? 1 : 0.8f), red, poses, nodes);
			last = next;
		}
	}

	/** Blocks in a row from there to there. */
	private static void rod(BlockState state, Vector3f a, Vector3f b, float wide, float red, PoseStack poses, SubmitNodeCollector nodes) {
		Vector3f way = new Vector3f(b).sub(a);
		float far = way.length();
		int many = Math.max(1, Math.round(far / wide / 1.5f));
		poses.pushPose();
		poses.translate(a.x, a.y, a.z);
		poses.mulPose(new Matrix4f().rotate(new org.joml.Quaternionf().rotationTo(new Vector3f(0, 1, 0), way.div(Math.max(far, 0.001f)))));
		for (int i = 0; i < many; i++) {
			poses.pushPose();
			poses.translate(0, far * i / many, 0);
			poses.scale(wide, far / many, wide);
			poses.translate(-0.5f, 0, -0.5f);
			single(state, red, poses, nodes);
			poses.popPose();
		}
		poses.popPose();
	}

	private static net.minecraft.client.renderer.rendertype.RenderType type(ChunkSectionLayer layer) {
		return switch (layer) {
			case SOLID -> RenderTypes.solidMovingBlock();
			case CUTOUT -> RenderTypes.cutoutMovingBlock();
			case TRANSLUCENT -> RenderTypes.translucentMovingBlock();
		};
	}

	private static boolean behind(Grid.Face face, Vector3f from) {
		Direction side = face.full();
		return (from.x - face.x() - 0.5f) * side.getStepX() + (from.y - face.y() - 0.5f) * side.getStepY() + (from.z - face.z() - 0.5f) * side.getStepZ() < 0.45f;
	}

	private static void put(VertexConsumer buffer, PoseStack.Pose pose, Grid.Face face, float red) {
		QuadInstance light = face.light();
		if (red > 0) {
			for (int i = 0; i < 4; i++) {
				int color = light.getColor(i);
				int g = (int) ((color >> 8 & 255) * (1 - 0.72f * red));
				int b = (int) ((color & 255) * (1 - 0.86f * red));
				LIT.setColor(i, color & 0xffff0000 | g << 8 | b);
				LIT.setLightCoords(i, light.getLightCoords(i) & 0xffff0000 | Math.max(light.getLightCoords(i) & 0xffff, (int) (red * 15) << 4));
			}
			light = LIT;
		}
		buffer.putBakedQuad(pose, face.quad(), light);
	}
}
