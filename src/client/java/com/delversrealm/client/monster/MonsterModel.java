package com.delversrealm.client.monster;

import com.delversrealm.client.RealmGeometry;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.VoidGiant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;

/**
 * A monster's model, posed by its own animations: "idle", "walk" or "move", "hurt" and one for each of its actions.
 * Scaling is what shows and hides the effects built into a model, so it is taken from one animation alone, never
 * blended.
 */
public class MonsterModel extends EntityModel<MonsterRenderState> {
	private static final float BLEND_DEATH = 4.0f;
	private static final String SPAWN = DungeonMonster.Action.SPAWN.animation();
	private static final String DEATH = "death";

	/** Which parts are drawn: the effects built into a model shine even while the monster itself does not. */
	public enum Show { ALL, MONSTER, EFFECTS }

	/** An animation: how it poses the parts, which it scales, and how brightly the monster shines meanwhile. */
	public record Motion(KeyframeAnimation pose, KeyframeAnimation scale, float lengthInTicks, float[][] glow, boolean loops) {
		float glowAt(float ticks) {
			float t = ticks / 20.0f;
			for (int i = 0; i < glow.length; i++) {
				if (t < glow[i][0]) {
					return i == 0 ? glow[0][1] : Mth.map(t, glow[i - 1][0], glow[i][0], glow[i - 1][1], glow[i][1]);
				}
			}
			return glow.length == 0 ? 1.0f : glow[glow.length - 1][1];
		}

		void play(float ticks, float weight) {
			if (weight > 0) {
				pose.apply((long) (ticks * 50.0f), weight);
			}
		}
	}

	/** What only those of the harder form do, and what they are seen doing until they have a model with that motion: the first of these that there is. */
	private static final Map<String, List<String>> INSTEAD = Map.of("lattice", List.of("roar", "slam"), "cross", List.of("rays"), "grasp", List.of("snuff"));

	private final Map<String, Motion> motions = new HashMap<>();
	private final Motion idle;
	private final Motion hurt;
	private final Motion walk;
	private final ModelPart head;
	/** Of an eye without a head: it turns, whatever else it does. */
	private final ModelPart eyeball;
	private final List<ModelPart> effects = new ArrayList<>();
	private final Show show;

	public MonsterModel(RealmGeometry geometry) {
		this(geometry, Show.ALL);
	}

	public MonsterModel(RealmGeometry geometry, Show show) {
		this(geometry, show, "");
	}

	/** @param form what the names of the animations of this form begin with */
	MonsterModel(RealmGeometry geometry, String form) {
		this(geometry, Show.ALL, form);
	}

	private MonsterModel(RealmGeometry geometry, Show show, String form) {
		super(geometry.root(), geometry.isTranslucent() ? RenderTypes::entityTranslucent : RenderTypes::entityCutout);
		this.show = show;
		for (String name : geometry.animations()) {
			motions.put(name, new Motion(geometry.animation(name, (part, channel) -> !channel.equals("scale")),
					geometry.animation(name, (part, channel) -> channel.equals("scale")), geometry.length(name) * 20.0f, geometry.glow(name), geometry.loops(name)));
		}
		INSTEAD.forEach((name, others) -> others.stream().filter(motions::containsKey).findFirst().ifPresent(other -> motions.putIfAbsent(name, motions.get(other))));
		this.hurt = motions.get(form + "hurt");
		this.idle = motions.containsKey(form + "idle") ? motions.get(form + "idle") : motions.get("rest");
		Motion moves = motions.containsKey("walk") ? motions.get("walk") : motions.containsKey("move") ? motions.get("move") : motions.get("run");
		this.walk = moves == null ? idle : moves; // what never leaves its place
		this.head = geometry.find("head");
		this.eyeball = geometry.find("eyeball");
		for (String name : geometry.partNames()) {
			if (name.startsWith("fx_")) {
				effects.add(geometry.find(name));
			}
			if (show == Show.EFFECTS && (!name.startsWith("fx_") || name.startsWith("fx_glow"))) {
				geometry.find(name).skipDraw = true;
			}
			if (show == Show.MONSTER && name.startsWith("fx_") && !name.startsWith("fx_glow")) {
				geometry.find(name).skipDraw = true;
			}
		}
	}

	public Motion motion(String name) {
		return motions.get(name);
	}

	/** Whether it dies in its own way instead of falling over like any other mob. */
	public boolean hasDeath() {
		return motions.containsKey(DEATH);
	}

	/** Whether its animations say how brightly it shines. */
	public boolean glowChanges() {
		return motions.values().stream().anyMatch(m -> m.glow().length > 0);
	}

	/** Sets how brightly the monster shines and what shadow it throws in the state it is in. */
	void light(MonsterRenderState state) {
		state.glow = 1;
		state.shadow = 1;
		if (state.dyingTime >= 0) {
			Motion death = motions.get(DEATH);
			state.glow = death.glowAt(state.dyingTime);
			state.shadow = Mth.clamp((death.lengthInTicks() - state.dyingTime) / 20.0f, 0.0f, 1.0f);
		} else if (state.action == DungeonMonster.Action.SPAWN && motions.containsKey(SPAWN) && state.actionTime < motions.get(SPAWN).lengthInTicks()) {
			state.glow = motions.get(SPAWN).glowAt(state.actionTime);
			state.shadow = Mth.clamp(state.actionTime / 40.0f, 0.0f, 1.0f);
		}
	}

	@Override
	public void setupAnim(MonsterRenderState state) {
		super.setupAnim(state); // back to the resting pose
		Motion action = state.action == null ? null : motions.get(state.action.animation());
		float acting = 0;
		// a pose is held until something else follows it
		boolean stays = action != null && (action.loops() || state.action.holds());
		if (action != null && (stays || state.actionTime < action.lengthInTicks()) && state.deathTime <= 0) {
			// what is only just appearing was not standing there before
			float in = state.action == DungeonMonster.Action.SPAWN || state.action.goesOn() ? 1.0f : state.actionTime / state.blendIn;
			acting = Mth.clamp(stays ? in : Math.min(in, (action.lengthInTicks() - state.actionTime) / state.blendOut), 0.0f, 1.0f);
		}
		if (state.dyingTime >= 0) {
			die(state, action, acting);
			return;
		}
		float walking = Mth.clamp(state.walkAnimationSpeed * 3.0f, 0.0f, 1.0f) * (1 - acting);
		float resting = 1 - acting - walking;
		idle.play(state.ageInTicks, resting);
		walk.play(state.ageInTicks, walking);
		if (acting > 0) {
			action.play(state.actionTime, acting);
		}
		if (hurt != null && acting == 0 && state.hurtTime >= 0 && state.hurtTime < hurt.lengthInTicks()) {
			hurt.play(state.hurtTime, 1.0f);
		}

		Motion shown = acting > 0 ? action : walking > resting ? walk : idle;
		scale(shown, shown == action ? state.actionTime : state.ageInTicks);

		if (eyeball != null) {
			eyeball.yRot += state.yRot * Mth.DEG_TO_RAD;
			eyeball.xRot += state.xRot * Mth.DEG_TO_RAD;
		}
		if (head != null && acting == 0) {
			head.yRot += Mth.clamp(state.yRot, -45, 45) * Mth.DEG_TO_RAD;
			head.xRot += Mth.clamp(state.xRot, -20, 20) * Mth.DEG_TO_RAD;
		} else if (head != null && state.gaze != null) {
			head.yRot += VoidGiant.gazeTurn(state.gaze) * Mth.DEG_TO_RAD * acting;
		}
	}

	/** From whatever it was doing into its last animation, at whose end it stays. */
	private void die(MonsterRenderState state, Motion action, float acting) {
		Motion death = motions.get(DEATH);
		float time = Math.min(state.dyingTime, death.lengthInTicks());
		float weight = Mth.clamp(time / BLEND_DEATH, 0.0f, 1.0f);
		if (acting > 0) {
			action.play(state.actionTime, acting * (1 - weight));
		}
		idle.play(state.ageInTicks, (1 - acting) * (1 - weight));
		death.play(time, weight);
		scale(death, time);
	}

	private void scale(Motion shown, float ticks) {
		shown.scale().apply((long) (ticks * 50.0f), 1.0f);
		for (ModelPart part : effects) {
			part.visible = part.xScale > 0.01f && part.yScale > 0.01f && part.zScale > 0.01f;
		}
	}
}
