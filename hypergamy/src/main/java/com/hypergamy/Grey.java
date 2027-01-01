package com.hypergamy;

import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EnderDragonRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/**
 * How grey whatever is drawn now will be. It travels to the shader inside the coordinates of the red of a hit: those need four bits, the next four are free.
 * So no texture has to be changed, and every mob may have its own shade between colour and grey.
 */
public final class Grey {
	/** 0: in colour; 15: black and white. */
	private static int now;

	private Grey() {
	}

	public static int of(EntityRenderState state) {
		boolean mob = state instanceof LivingEntityRenderState && !(state instanceof AvatarRenderState) && !(state instanceof ArmorStandRenderState) || state instanceof EnderDragonRenderState;
		return mob ? 15 : 0;
	}

	/** Gives back what it was before. */
	public static int set(int grey) {
		int before = now;
		now = grey;
		return before;
	}

	public static int into(int overlayCoords) {
		return now == 0 ? overlayCoords : overlayCoords | now << 20;
	}

	public static String vertex(String source) {
		int main = source.indexOf("void main() {");
		if (main < 0 || !source.contains("in ivec2 UV1;")) {
			return source;
		}
		String body = source.substring(main).replace("void main() {", "void main() {\n    mobGrey = float((UV1.y >> 4) & 15) / 15.0;").replace("texelFetch(Sampler1, UV1, 0)", "texelFetch(Sampler1, UV1 & 15, 0)");
		return source.substring(0, main) + "flat out float mobGrey;\n\n" + body;
	}

	/** Its own colours and the light on it turn grey; the red of a hit stays. */
	public static String fragment(String source) {
		String colour = "color *= faceVertexColor * ColorModulator;", light = "color *= lightMapColor;";
		int main = source.indexOf("void main() {");
		if (main < 0 || !source.contains(colour)) {
			return source;
		}
		String body = source.substring(main).replace(colour, colour + "\n    color.rgb = mob_grey(color.rgb);").replace(light, "color *= vec4(mob_grey(lightMapColor.rgb), lightMapColor.a);");
		return source.substring(0, main) + "flat in float mobGrey;\n\nvec3 mob_grey(vec3 c) {\n    return mix(c, vec3(dot(c, vec3(0.299, 0.587, 0.114))), mobGrey);\n}\n\n" + body;
	}
}
