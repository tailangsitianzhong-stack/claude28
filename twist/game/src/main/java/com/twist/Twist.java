package com.twist;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = "twist", dist = Dist.CLIENT)
public final class Twist {
	public Twist() {
		if (System.getenv("TWIST") != null) {
			new Stage(stage -> new Script(stage));
			NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent.class, Rays::draw);
			NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent.class, Cast::draw);
			NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.EntityTickEvent.Pre.class, event -> {
				if (event.getEntity().level().isClientSide() && Cast.plays(event.getEntity())) {
					event.setCanceled(true);
				}
			});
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
