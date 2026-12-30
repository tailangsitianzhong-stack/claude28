package com.fight;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

@Mod(value = "fight", dist = Dist.CLIENT)
public final class Fight {
	public Fight() {
		if (System.getenv("FIGHT") != null) {
			new Stage(stage -> new Script(stage));
		}
	}

	static int number(String name, int otherwise) {
		return System.getenv(name) == null ? otherwise : Integer.parseInt(System.getenv(name));
	}

	static String word(String name, String otherwise) {
		return System.getenv(name) == null ? otherwise : System.getenv(name);
	}
}
