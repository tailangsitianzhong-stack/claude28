package com.delversrealm.client;

import com.delversrealm.companion.CompanionMotion.Move;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * One job's companion model. Poses come from the model's own animations; the code adds looking around, blinking,
 * and a little breathing while there is no "idle" animation.
 *
 * <p>Animations are found by name: walk, run, jump, attack, petted, and if present heal, mine, idle, sit.
 */
public class CompanionModel extends EntityModel<CompanionRenderState> implements ArmedModel<CompanionRenderState> {
	/** Real items are drawn a little smaller than in a player's hand. */
	private static final float ITEM_SCALE = 0.75f;
	private static final float OFFHAND_SCALE = 0.6f;
	/** From the shoulder to the palm of the empty hand, in pixels. */
	private static final float PALM = 4.6f;
	/** A closed-eyes part further forward than this (pixels) has come out of the face. */
	private static final float EYES_OUT = 0.15f;
	private static final float EYES_FORWARD = 0.33f;

	/** An animation in two halves, so that she can swing a weapon while her legs keep walking. */
	private record Motion(KeyframeAnimation legs, KeyframeAnimation upper, float lengthInTicks) {
		void play(float ticks, float legWeight, float upperWeight) {
			long millis = (long) (ticks * 50.0f);
			if (legWeight > 0) {
				legs.apply(millis, legWeight);
			}
			if (upperWeight > 0) {
				upper.apply(millis, upperWeight);
			}
		}
	}

	private final Map<Move, Motion> motions = new EnumMap<>(Move.class);
	private final Motion idle;
	private final ModelPart base;
	private final ModelPart body;
	private final ModelPart head;
	private final ModelPart weaponArm;
	private final ModelPart otherArm;
	private final ModelPart closedEyes;
	private final ModelPart weapon;
	private final ModelPart[] cloth;
	private final float holdAngle;

	public CompanionModel(CompanionGeometry geometry) {
		super(geometry.root());
		this.base = geometry.find("base");
		this.body = geometry.find("body");
		this.head = geometry.find("head");
		this.weaponArm = geometry.find("right_arm");
		this.otherArm = geometry.find("left_arm");
		this.closedEyes = geometry.find("closed_eyes");
		this.weapon = geometry.weapon();
		this.holdAngle = geometry.holdAngle();
		this.cloth = Stream.of("cape", "veil", "ponytail").map(geometry::find)
				.filter(Objects::nonNull).toArray(ModelPart[]::new);
		for (Move move : Move.values()) {
			String name = move.name().toLowerCase(Locale.ROOT);
			if (geometry.hasAnimation(name)) {
				motions.put(move, motion(geometry, name));
			}
		}
		// only the miner has a mining motion of her own
		motions.putIfAbsent(Move.MINE, motions.get(Move.ATTACK));
		motions.putIfAbsent(Move.HEAL, motions.get(Move.ATTACK));
		this.idle = geometry.hasAnimation("idle") ? motion(geometry, "idle") : null;
	}

	private static Motion motion(CompanionGeometry geometry, String name) {
		// the entity itself already rises when it jumps
		boolean rises = !name.equals("jump");
		return new Motion(
				geometry.animation(name, (part, channel) -> isLower(part) && (rises || !part.equals("base") || !channel.equals("position"))),
				geometry.animation(name, (part, channel) -> !isLower(part)),
				geometry.length(name) * 20.0f);
	}

	private static boolean isLower(String part) {
		return part.equals("base") || part.endsWith("_leg");
	}

	@Override
	public void setupAnim(CompanionRenderState state) {
		super.setupAnim(state); // back to the resting pose

		float walking = Math.max(weight(state, Move.WALK), weight(state, Move.RUN));
		float acting = 0;
		for (Move move : new Move[] {Move.ATTACK, Move.HEAL, Move.MINE, Move.PETTED}) {
			acting += weight(state, move);
		}
		float share = acting > 1 ? 1 / acting : 1; // of two actions blending into each other
		acting = Math.min(acting, 1);
		float jumping = weight(state, Move.JUMP);
		float busy = Math.max(acting, Math.max(walking, jumping));

		for (Map.Entry<Move, Motion> entry : motions.entrySet()) {
			Move move = entry.getKey();
			float weight = weight(state, move);
			if (weight <= 0) {
				continue;
			}
			float legs = weight;
			float upper = weight;
			switch (move) {
				case WALK, RUN -> {
					legs *= 1 - jumping;
					upper *= (1 - acting) * (1 - jumping);
				}
				case JUMP -> upper *= 1 - acting;
				case SIT -> {
					legs *= 1 - busy;
					upper *= 1 - busy;
				}
				default -> {
					legs *= share * (1 - Math.max(walking, jumping));
					upper *= share;
				}
			}
			float time = state.time[move.ordinal()];
			if (move == Move.MINE) {
				time %= entry.getValue().lengthInTicks(); // the attack is no loop, but stands in for mining
			}
			entry.getValue().play(time, legs, upper);
		}

		float resting = 1 - Math.max(busy, motions.containsKey(Move.SIT) ? weight(state, Move.SIT) : 0);
		if (idle != null) {
			idle.play(state.ageInTicks, resting, resting);
		} else {
			breathe(state.ageInTicks, resting);
		}

		float look = 1 - 0.8f * weight(state, Move.PETTED);
		head.yRot += Mth.clamp(state.yRot, -60, 60) * Mth.DEG_TO_RAD * look;
		head.xRot += Mth.clamp(state.xRot * 0.6f, -20, 20) * Mth.DEG_TO_RAD * look; // the big head and long hair allow no more

		if (state.eyesClosed) {
			closedEyes.z = closedEyes.getInitialPose().z() - EYES_FORWARD;
		}
		closedEyes.visible = closedEyes.z < closedEyes.getInitialPose().z() - EYES_OUT;
		weapon.visible = state.getMainHandItemStack().isEmpty();
	}

	private void breathe(float age, float weight) {
		float breath = Mth.sin(age * 0.09f) * weight;
		body.xRot += breath * 0.012f;
		head.xRot -= breath * 0.02f;
		weaponArm.zRot -= (breath + weight) * 0.02f;
		otherArm.zRot += (breath + weight) * 0.02f;
		for (ModelPart part : cloth) {
			part.xRot += Mth.sin(age * 0.09f - 0.8f) * weight * 0.03f;
		}
	}

	private static float weight(CompanionRenderState state, Move move) {
		return state.weight[move.ordinal()];
	}

	/**
	 * The arm with the weapon is called "right_arm" in the models, but it is the girl's own left one, so companions
	 * are left-handed (see CompanionEntity.getMainArm). Main hand: the grip of the built-in weapon, moving with it.
	 * Other hand: the palm.
	 */
	@Override
	public void translateToHand(CompanionRenderState state, HumanoidArm arm, PoseStack poseStack) {
		base.translateAndRotate(poseStack);
		body.translateAndRotate(poseStack);
		// the vanilla layer moves the item to the end of a player's arm; the last translate undoes that
		if (arm == HumanoidArm.LEFT) {
			weaponArm.translateAndRotate(poseStack);
			weapon.translateAndRotate(poseStack);
			poseStack.mulPose(Axis.XP.rotationDegrees(holdAngle - 80.0f));
			poseStack.scale(ITEM_SCALE, ITEM_SCALE, ITEM_SCALE);
			poseStack.translate(-1.0f / 16.0f, -10.0f / 16.0f, 0.0f);
		} else {
			otherArm.translateAndRotate(poseStack);
			poseStack.translate(-0.9f / 16.0f, PALM / 16.0f, 0.0f);
			// a torch points up, a shield stands upright in front of the hand
			poseStack.mulPose(Axis.XP.rotationDegrees(-65.0f));
			poseStack.scale(OFFHAND_SCALE, OFFHAND_SCALE, OFFHAND_SCALE);
			poseStack.translate(1.0f / 16.0f, -10.0f / 16.0f, 0.0f);
		}
	}
}
