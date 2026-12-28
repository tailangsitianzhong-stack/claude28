package com.arrowchain.client;

import com.arrowchain.ArrowChain;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * How those who are hit take it: instead of them one sees a cut-out clip, black for wither skeletons, black and with three heads for the
 * Wither. The clip is not part of the source; without it they are only hit. Made by tools/gen_reaction.py.
 */
final class Reaction {
	private static final int PICTURES = 63;
	private static final float PER_TICK = 25.0f / 20.0f;
	static final int TICKS = 50;
	private static final int ACROSS = 8;
	/** Half a pixel, so that nothing of the next picture is seen at the edge. */
	private static final float EDGE_U = 0.5f / 5120, EDGE_V = 0.5f / 2880;

	private Reaction() {}

	private record Now(Script.Hit hit, Actor who) {}

	private static Now now(Script script, float t) {
		return in(Script.FIRST, t) ? new Now(Script.FIRST, script.b) : in(Script.SECOND, t) ? new Now(Script.SECOND, script.c)
				: in(Script.THIRD, t) ? new Now(Script.THIRD, script.w1) : in(Script.LAST, t) ? new Now(Script.LAST, script.wither) : null;
	}

	private static boolean in(Script.Hit hit, float t) {
		return t >= hit.from() && t < hit.to();
	}

	private static String name(Actor who) {
		return who.kind.name().toLowerCase(java.util.Locale.ROOT);
	}

	private static Identifier picture(Actor who) {
		return Identifier.fromNamespaceAndPath(ArrowChain.ID, "textures/reaction/" + name(who) + ".png");
	}

	static boolean there(Actor who) {
		return Minecraft.getInstance().getResourceManager().getResource(picture(who)).isPresent();
	}

	static boolean shows(Script script, Actor who, float t) {
		Now now = now(script, t);
		return now != null && now.who == who && there(who);
	}

	/** Loads them beforehand, or the first would come late. */
	static void ready(Script script) {
		for (Actor who : new Actor[] {script.b, script.w1, script.wither}) {
			if (there(who)) {
				Minecraft.getInstance().getTextureManager().getTexture(picture(who));
			}
		}
	}

	static void tick(Script script, int t) {
		Now now = now(script, t);
		if (now != null && t == now.hit.from() && there(now.who)) {
			Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(
					SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(ArrowChain.ID, "reaction." + name(now.who))), 1.0f, 1.0f));
		}
	}

	/** Fills the picture from side to side, as what is cut off in the clip has to be cut off by the edge of the screen. */
	static void draw(GuiGraphicsExtractor graphics, Script script, float t) {
		Now now = now(script, t);
		if (now == null || !there(now.who)) {
			return;
		}
		float since = t - now.hit.from();
		int i = Math.min(PICTURES - 1, (int) (since * PER_TICK));
		float u = (float) (i % ACROSS) / ACROSS;
		float v = (float) (i / ACROSS) / ACROSS;
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		float wide = Math.max(width, height * 16.0f / 9.0f);
		float high = wide * 9.0f / 16.0f;
		// jumps up from below, a little too far, and settles
		float comes = 1.0f + 0.16f * (float) Math.exp(-since * 0.8f);
		float below = high * 0.35f * (float) Math.exp(-since * 1.6f);
		graphics.pose().pushMatrix();
		graphics.pose().translate(width / 2.0f, height + below);
		graphics.pose().scale(wide * comes / 1000.0f, high * comes / 1000.0f);
		graphics.blit(picture(now.who), -500, -1000, 500, 0, u + EDGE_U, u + 1.0f / ACROSS - EDGE_U, v + EDGE_V, v + 1.0f / ACROSS - EDGE_V);
		graphics.pose().popMatrix();
	}
}
