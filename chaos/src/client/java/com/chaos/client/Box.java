package com.chaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/** A box with the pattern of a block of the game, sixteen pixels to the block like everything else. */
public record Box(float x0, float y0, float z0, float x1, float y1, float z1, String block, char turns) {
	public static Box of(double x0, double y0, double z0, double x1, double y1, double z1, String block) {
		return new Box((float) x0, (float) y0, (float) z0, (float) x1, (float) y1, (float) z1, block, ' ');
	}

	/** Part of what turns: m round the mast, t like the small one at the tail, p like a propeller. */
	public Box turning(char how) {
		return new Box(x0, y0, z0, x1, y1, z1, block, how);
	}

	public float volume() {
		return (x1 - x0) * (y1 - y0) * (z1 - z0);
	}

	public static Identifier pattern(String block) {
		return Identifier.withDefaultNamespace("textures/block/" + block + ".png");
	}

	public void draw(PoseStack.Pose pose, VertexConsumer buffer, int color, int light) {
		draw(pose, buffer, x0, y0, z0, x1, y1, z1, color, light);
	}

	public static void draw(PoseStack.Pose pose, VertexConsumer buffer, float x0, float y0, float z0, float x1, float y1, float z1, int color, int light) {
		float x = x1 - x0;
		float y = y1 - y0;
		float z = z1 - z0;
		face(pose, buffer, color, light, 0, 1, 0, x, z, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
		face(pose, buffer, color, light, 0, -1, 0, x, z, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1);
		face(pose, buffer, color, light, 0, 0, 1, x, y, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1);
		face(pose, buffer, color, light, 0, 0, -1, x, y, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0);
		face(pose, buffer, color, light, 1, 0, 0, z, y, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0);
		face(pose, buffer, color, light, -1, 0, 0, z, y, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1);
	}

	private static void face(PoseStack.Pose pose, VertexConsumer buffer, int color, int light, int nx, int ny, int nz, float u, float v,
			float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz) {
		dot(pose, buffer, ax, ay, az, 0, 0, color, light, nx, ny, nz);
		dot(pose, buffer, bx, by, bz, 0, v, color, light, nx, ny, nz);
		dot(pose, buffer, cx, cy, cz, u, v, color, light, nx, ny, nz);
		dot(pose, buffer, dx, dy, dz, u, 0, color, light, nx, ny, nz);
	}

	static void dot(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color, int light, float nx, float ny, float nz) {
		buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
	}
}
