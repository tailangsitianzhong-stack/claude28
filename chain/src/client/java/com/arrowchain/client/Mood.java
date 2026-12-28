package com.arrowchain.client;

import com.arrowchain.Arena;
import com.arrowchain.Terrain;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.phys.Vec3;

/** The air of the two places, for as long as the camera is in one of them: the fog, the light and the sound of the real Nether, and the dark of a cave. */
public final class Mood {
	/** As the_nether and nether_wastes have them, but for the fog, which begins nearer, as the land ends sooner and nobody is to be seen before an arrow gets to them, and a little more light on the faces. */
	private static final Map<EnvironmentAttribute<?>, Object> NETHER = Map.of(
			EnvironmentAttributes.FOG_COLOR, 0xff330808,
			EnvironmentAttributes.SKY_COLOR, 0xff330808,
			EnvironmentAttributes.FOG_START_DISTANCE, 4.0f,
			EnvironmentAttributes.FOG_END_DISTANCE, 50.0f,
			EnvironmentAttributes.SKY_FOG_END_DISTANCE, 50.0f,
			EnvironmentAttributes.AMBIENT_LIGHT_COLOR, 0xff7c6a5d);
	private static final Map<EnvironmentAttribute<?>, Object> CAVE = Map.of(
			EnvironmentAttributes.FOG_COLOR, 0xff07080a,
			EnvironmentAttributes.SKY_COLOR, 0xff07080a,
			EnvironmentAttributes.FOG_START_DISTANCE, 6.0f,
			EnvironmentAttributes.FOG_END_DISTANCE, 34.0f,
			EnvironmentAttributes.SKY_FOG_END_DISTANCE, 34.0f,
			EnvironmentAttributes.AMBIENT_LIGHT_COLOR, 0xff3b3c43);

	private Mood() {}

	/** Which of them the camera is in, or null. */
	private static Terrain where() {
		Minecraft client = Minecraft.getInstance();
		Arena.Stage stage = Scene.known();
		if (stage == null) {
			return null;
		}
		Vec3 eye = client.gameRenderer.getMainCamera().position();
		return Arena.on(stage, eye) ? Terrain.at(stage.place(eye).y) : null;
	}

	@SuppressWarnings("unchecked")
	public static <T> T of(EnvironmentAttribute<T> what) {
		if (!NETHER.containsKey(what)) {
			return null;
		}
		Terrain land = where();
		return land == null ? null : (T) (land == Terrain.NETHER ? NETHER : CAVE).get(what);
	}

	/** What the game does by itself only near the player: lava that spits and fire that smokes, near the camera. */
	static void tick(Minecraft client) {
		if (where() == Terrain.NETHER) {
			Vec3 eye = client.gameRenderer.getMainCamera().position();
			client.level.animateTick(Mth.floor(eye.x), Mth.floor(eye.y), Mth.floor(eye.z));
			for (int i = 0; i < 5; i++) {
				RandomSource random = client.level.getRandom();
				client.level.addParticle(net.minecraft.core.particles.ParticleTypes.CRIMSON_SPORE, eye.x + (random.nextDouble() - 0.5) * 24, eye.y + (random.nextDouble() - 0.4) * 12,
						eye.z + (random.nextDouble() - 0.5) * 24, 0, 0, 0);
			}
		}
	}

	/** Begins with the scene and ends with it. */
	static void begin() {
		Minecraft.getInstance().getSoundManager().play(new Hum(SoundEvents.AMBIENT_NETHER_WASTES_LOOP.value()));
	}

	private static final class Hum extends AbstractTickableSoundInstance {
		private Hum(SoundEvent sound) {
			super(sound, SoundSource.AMBIENT, RandomSource.create());
			looping = true;
			relative = true;
			attenuation = Attenuation.NONE;
			volume = 0.001f;
		}

		@Override
		public boolean canStartSilent() {
			return true;
		}

		@Override
		public void tick() {
			if (!Scene.plays()) {
				stop();
			}
			volume = Mth.approach(volume, where() == Terrain.NETHER ? 0.8f : 0.001f, 0.2f);
		}
	}
}
