package com.delversrealm.client.monster;

import com.delversrealm.client.CompanionGeometry;
import com.delversrealm.enemy.DungeonMonster;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * A monster's model, posed by its own animations: "idle", "walk" or "move", "hurt" and one for each of its actions.
 * Scaling is what shows and hides the effects built into a model, so it is taken from one animation alone, never
 * blended.
 */
public class MonsterModel extends EntityModel<MonsterRenderState> {
	private static final float BLEND_IN = 2.0f;
	private static final float BLEND_OUT = 3.0f;

	/** An animation: how it poses the parts, and which it scales. */
	public record Motion(KeyframeAnimation pose, KeyframeAnimation scale, float lengthInTicks) {
		void play(float ticks, float weight) {
			if (weight > 0) {
				pose.apply((long) (ticks * 50.0f), weight);
			}
		}
	}

	private final Map<String, Motion> motions = new HashMap<>();
	private final Motion idle;
	private final Motion walk;
	private final ModelPart head;
	private final List<ModelPart> effects = new ArrayList<>();

	public MonsterModel(CompanionGeometry geometry) {
		super(geometry.root());
		for (String name : geometry.animations()) {
			motions.put(name, new Motion(geometry.animation(name, (part, channel) -> !channel.equals("scale")),
					geometry.animation(name, (part, channel) -> channel.equals("scale")), geometry.length(name) * 20.0f));
		}
		this.idle = motions.get("idle");
		this.walk = motions.containsKey("walk") ? motions.get("walk") : motions.get("move");
		this.head = geometry.find("head");
		for (String name : geometry.partNames()) {
			if (name.startsWith("fx_")) {
				effects.add(geometry.find(name));
			}
		}
	}

	public Motion motion(String name) {
		return motions.get(name);
	}

	@Override
	public void setupAnim(MonsterRenderState state) {
		super.setupAnim(state); // back to the resting pose
		Motion action = state.action == null ? null : motions.get(state.action.animation());
		float acting = 0;
		if (action != null && state.actionTime < action.lengthInTicks() && state.deathTime <= 0) {
			acting = Mth.clamp(Math.min(state.actionTime / BLEND_IN, (action.lengthInTicks() - state.actionTime) / BLEND_OUT), 0.0f, 1.0f);
		}
		float walking = Mth.clamp(state.walkAnimationSpeed * 3.0f, 0.0f, 1.0f) * (1 - acting);
		float resting = 1 - acting - walking;
		idle.play(state.ageInTicks, resting);
		walk.play(state.ageInTicks, walking);
		if (acting > 0) {
			action.play(state.actionTime, acting);
		}
		Motion hurt = motions.get("hurt");
		if (acting == 0 && state.hurtTime >= 0 && state.hurtTime < hurt.lengthInTicks()) {
			hurt.play(state.hurtTime, 1.0f);
		}

		Motion shown = acting > 0 ? action : walking > resting ? walk : idle;
		shown.scale().apply((long) ((shown == action ? state.actionTime : state.ageInTicks) * 50.0f), 1.0f);
		for (ModelPart part : effects) {
			part.visible = part.xScale > 0.01f && part.yScale > 0.01f && part.zScale > 0.01f;
		}

		if (head != null && acting == 0) {
			head.yRot += Mth.clamp(state.yRot, -45, 45) * Mth.DEG_TO_RAD;
			head.xRot += Mth.clamp(state.xRot, -20, 20) * Mth.DEG_TO_RAD;
		}
	}
}
