package com.twist;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = "twist", dist = Dist.CLIENT)
public final class Twist {
	public Twist(IEventBus mod) {
		Oil.register(mod);
		if (System.getenv("TWIST") != null) {
			new Stage(stage -> new Script(stage));
			NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent.class, Rays::draw);
			NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent.class, Cast::draw);
			NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent.class, Bits::draw);
			NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent.class, Match::draw);
			NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.EntityTickEvent.Pre.class, event -> {
				if (event.getEntity().level().isClientSide() && Cast.acts(event.getEntity())) {
					event.setCanceled(true);
				}
			});
			if (word("TWIST", "").startsWith("d_")) { // his hand, but nothing of the game's own signs
				NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RenderGuiEvent.Pre.class, event -> event.setCanceled(true));
			}
			// an upright picture: his hand comes in from the side
			NeoForge.EVENT_BUS.addListener(RenderHandEvent.class, event -> event.getPoseStack().translate(word("TWIST", "").startsWith("d_") ? -0.17f : -0.27f, 0f, 0));
		}
	}

	static int number(String name, int otherwise) {
		return System.getenv(name) == null ? otherwise : Integer.parseInt(System.getenv(name));
	}

	static String word(String name, String otherwise) {
		return System.getenv(name) == null ? otherwise : System.getenv(name);
	}
}
