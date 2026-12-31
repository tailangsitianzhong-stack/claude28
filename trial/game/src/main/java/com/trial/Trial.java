package com.trial;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = "trial", dist = Dist.CLIENT)
public final class Trial {
	public Trial() {
		if (System.getenv("TRIAL") != null) {
			new Stage(stage -> new Script(stage));
			// an upright picture: his hand comes in from the side
			NeoForge.EVENT_BUS.addListener(RenderHandEvent.class, event -> event.getPoseStack().translate(-0.27f, 0f, 0));
		}
	}

	static int number(String name, int otherwise) {
		return System.getenv(name) == null ? otherwise : Integer.parseInt(System.getenv(name));
	}

	static String word(String name, String otherwise) {
		return System.getenv(name) == null ? otherwise : System.getenv(name);
	}
}
