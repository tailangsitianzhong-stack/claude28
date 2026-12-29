package com.lastvillager.client;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Vector3f;

/**
 * Boxes that hang together at the hips and bend like a back does, bit by bit and without a gap: at the hips they never turn, and further
 * away as much as they are told to. Upward it is what somebody wears around the body, downward the skirt of a robe.
 */
final class Spine {
	/** Every how many pixels it can bend. */
	private static final float RING = 1;

	private record Piece(ModelPart.Cube cube, ModelPart.Polygon[] rest) {}

	private final List<Piece> pieces = new ArrayList<>();
	/** So many pixels from the hips on it goes straight again. */
	private final float bends;
	private final int way;
	private final Matrix3f turned = new Matrix3f();
	final ModelPart part;

	/** A box each: where in the picture, how wide, high and deep, how much around it (sideways, up and down, to the front). */
	Spine(boolean up, float bends, int high, float[]... boxes) {
		this.bends = bends;
		way = up ? -1 : 1;
		List<ModelPart.Cube> cubes = new ArrayList<>();
		for (float[] box : boxes) {
			ModelPart.Cube whole = new ModelPart.Cube((int) box[0], (int) box[1], -box[2] / 2, up ? -box[3] : 0, -box[4] / 2, box[2], box[3], box[4], box[5], box[6], box[7], false, 64, high, EnumSet.allOf(Direction.class));
			int many = Math.round((whole.maxY - whole.minY) / RING);
			float from = Float.MAX_VALUE;
			float to = -Float.MAX_VALUE;
			for (ModelPart.Polygon side : whole.polygons) {
				for (ModelPart.Vertex corner : side.vertices()) {
					from = Math.min(from, corner.y());
					to = Math.max(to, corner.y());
				}
			}
			for (int i = 0; i < many; i++) {
				ModelPart.Cube ring = new ModelPart.Cube(0, 0, 0, 0, 0, 1, 1, 1, 0, 0, 0, false, 64, high, EnumSet.allOf(Direction.class));
				ModelPart.Polygon[] rest = new ModelPart.Polygon[whole.polygons.length];
				for (int k = 0; k < rest.length; k++) {
					rest[k] = cut(whole.polygons[k], from, to, i / (float) many, (i + 1) / (float) many);
				}
				pieces.add(new Piece(ring, rest));
				cubes.add(ring);
			}
		}
		part = new ModelPart(cubes, Map.of());
		part.setInitialPose(PartPose.offset(0, 12, 0));
		part.resetPose();
	}

	/** What there is of a side between here and there; of the lid and the bottom all or nothing. */
	private static ModelPart.Polygon cut(ModelPart.Polygon side, float from, float to, float above, float below) {
		ModelPart.Vertex[] now = side.vertices().clone();
		if (Math.abs(side.normal().y()) > 0.5f) {
			boolean lid = now[0].y() < (from + to) / 2;
			if (lid ? above > 0 : below < 1) {
				return null;
			}
			return side;
		}
		for (int i = 0; i < now.length; i++) {
			ModelPart.Vertex corner = now[i];
			// the other end of the same edge
			ModelPart.Vertex other = null;
			for (ModelPart.Vertex one : side.vertices()) {
				if (one != corner && one.x() == corner.x() && one.z() == corner.z()) {
					other = one;
				}
			}
			ModelPart.Vertex top = corner.y() < other.y() ? corner : other;
			ModelPart.Vertex bottom = top == corner ? other : corner;
			float part = corner == top ? above : below;
			now[i] = new ModelPart.Vertex(corner.x(), Mth.lerp(part, top.y(), bottom.y()), corner.z(), Mth.lerp(part, top.u(), bottom.u()), Mth.lerp(part, top.v(), bottom.v()));
		}
		return new ModelPart.Polygon(now, side.normal());
	}

	private Matrix3f turned(float far, float x, float y, float z) {
		float much = Mth.clamp(far / bends, 0, 1);
		return turned.rotationZYX(z * much, y * much, x * much);
	}

	/** Where the middle of it is, so far from the hips. */
	private Vector3f middle(float far, float x, float y, float z) {
		Vector3f at = new Vector3f(0, Math.min(far, 0) * way, 0);
		for (float done = 0; done < far; ) {
			float step = Math.min(0.5f, far - done);
			at.add(turned(done + step / 2, x, y, z).transform(new Vector3f(0, step * way, 0)));
			done += step;
		}
		return at;
	}

	/** Bends it, by angles as a part of a model has them. */
	void bend(float x, float y, float z) {
		for (Piece piece : pieces) {
			for (int i = 0; i < piece.rest.length; i++) {
				ModelPart.Polygon rest = piece.rest[i];
				ModelPart.Vertex[] now = new ModelPart.Vertex[4];
				Vector3f normal = new Vector3f(0, 1, 0);
				if (rest == null) {
					java.util.Arrays.fill(now, new ModelPart.Vertex(0, 0, 0, 0, 0));
				} else {
					float mean = 0;
					for (int k = 0; k < 4; k++) {
						ModelPart.Vertex corner = rest.vertices()[k];
						float far = corner.y() * way;
						mean += far / 4;
						Vector3f at = turned(far, x, y, z).transform(new Vector3f(corner.x(), 0, corner.z())).add(middle(far, x, y, z));
						now[k] = new ModelPart.Vertex(at.x, at.y, at.z, corner.u(), corner.v());
					}
					turned(mean, x, y, z).transform(rest.normal(), normal);
				}
				piece.cube.polygons[i] = new ModelPart.Polygon(now, normal);
			}
		}
	}

	/** Puts something there that turns as the far end does and is made as if it turned around the hips. */
	void carry(ModelPart what, float far, float x, float y, float z) {
		Vector3f at = middle(far, x, y, z).sub(turned(far, x, y, z).transform(new Vector3f(0, far * way, 0)));
		what.x += at.x;
		what.y += at.y;
		what.z += at.z;
	}
}
