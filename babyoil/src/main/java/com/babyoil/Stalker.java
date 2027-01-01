package com.babyoil;

import java.util.List;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What a turned mob does instead of what its kind does. At night it comes nearer as long as nobody looks at it. */
public final class Stalker {
	private static final double SEES = 64, HEARS = 48, COMES = 0.34;
	/** Half of what he sees to both sides, in a wide picture. */
	private static final double EYES = Math.cos(Math.toRadians(56));

	private Stalker() {
	}

	public enum Does {
		/** What it always did. */
		OWN,
		/** It goes where it is sent. */
		GOES,
		/** Not even its head. */
		NOTHING
	}

	public static Does does(Mob mob, ServerLevel level) {
		Turned its = Turned.of(mob);
		Turned.State state = its.babyoil$state();
		if (!state.turned) {
			return Does.OWN;
		}
		if (its.babyoil$shade() < Turned.FULL) { // it is just turning
			stands(mob);
			return Does.NOTHING;
		}
		if (!(mob instanceof PathfinderMob) || mob.isPassenger() || mob.isVehicle()) {
			return Does.OWN;
		}
		PlagueData data = PlagueData.of(level);
		long now = level.getGameTime();
		if (state.offers > 0 || now < data.staresUntil) {
			ServerPlayer player = nearest(mob, level, 36);
			if (player != null) {
				stands(mob);
				mob.getLookControl().setLookAt(player, 40, 40);
				return Does.GOES;
			}
		}
		if (level.isDarkOutside()) {
			ServerPlayer player = nearest(mob, level, HEARS);
			if (player != null) {
				if (mob.isSleeping()) {
					mob.stopSleeping();
				}
				if (seen(mob, level)) {
					stands(mob);
					return Does.NOTHING;
				}
				comes(mob, level, player, now);
				return Does.GOES;
			}
		}
		if (state.wants != null) {
			if (now > state.gives || !state.wants.isAlive() || Turned.of(state.wants).babyoil$state().turned) {
				state.wants = null;
				mob.getNavigation().stop();
			} else {
				mob.getLookControl().setLookAt(state.wants, 30, 30);
				if (now % 10 == 0) {
					mob.getNavigation().moveTo(state.wants, fast(mob, 0.28));
				}
				return Does.GOES;
			}
		} else if (now >= state.ready && data.speed > 0 && (now + mob.getId()) % 20 == 0 && mob.getRandom().nextBoolean() && !mob.isSleeping()) {
			looksFor(mob, level, state, now);
		}
		return Does.OWN;
	}

	/** The nearest one it can walk to. If there is a fence between them, the oil goes over it. */
	private static void looksFor(Mob mob, ServerLevel level, Turned.State state, long now) {
		List<Mob> others = level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(24, 8, 24), o -> o != mob && Plague.may(o) && !Turned.of(o).babyoil$state().turned && now >= Turned.of(o).babyoil$state().clean);
		others.sort(java.util.Comparator.comparingDouble(mob::distanceToSqr));
		state.fenced = false;
		for (Mob other : others.subList(0, Math.min(4, others.size()))) {
			Path path = mob.getNavigation().createPath(other, 1);
			if (path != null && path.canReach()) {
				state.wants = other;
				state.gives = now + 240;
				return;
			}
		}
		state.fenced = !others.isEmpty();
		if (mob instanceof AbstractVillager && state.fenced && mob.distanceTo(others.getFirst()) < 14 && mob.hasLineOfSight(others.getFirst())) {
			Village.hurls(mob, others.getFirst(), level);
			state.ready = now + 160;
		}
	}

	private static double fast(Mob mob, double blocks) {
		double own = mob.getAttributes().hasAttribute(Attributes.MOVEMENT_SPEED) ? mob.getAttributeValue(Attributes.MOVEMENT_SPEED) : 0;
		return own > 0.01 ? blocks / own : 1;
	}

	private static void stands(Mob mob) {
		mob.getNavigation().stop();
		mob.setSpeed(0);
		mob.setZza(0);
		mob.setXxa(0);
		mob.setJumping(false);
		Vec3 v = mob.getDeltaMovement();
		mob.setDeltaMovement(0, Math.min(v.y, 0), 0);
	}

	private static void comes(Mob mob, ServerLevel level, ServerPlayer player, long now) {
		double far = mob.distanceTo(player), near = 1.1 + mob.getBbWidth() / 2;
		mob.getLookControl().setLookAt(player, 90, 90);
		if (far <= near) {
			stands(mob);
			mob.lookAt(EntityAnchorArgument.Anchor.EYES, player.getEyePosition());
			if (now % 15 == 0 && !player.isCreative() && !player.isSpectator()) {
				mob.swing(InteractionHand.MAIN_HAND);
				if (player.hurtServer(level, level.damageSources().mobAttack(mob), 4)) {
					level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 1, 0.5F);
				}
			}
		} else {
			if (mob instanceof Villager) {
				opens(mob, level);
			}
			if ((now + mob.getId()) % 5 == 0 || mob.getNavigation().isDone()) {
				mob.getNavigation().moveTo(player, fast(mob, COMES));
			}
		}
	}

	/** It has hands. The door stays open. */
	private static void opens(Mob mob, ServerLevel level) {
		Path path = mob.getNavigation().getPath();
		for (BlockPos pos : path == null || path.isDone() ? List.of(mob.blockPosition()) : List.of(mob.blockPosition(), path.getNextNodePos())) {
			BlockState state = level.getBlockState(pos);
			if (DoorBlock.isWoodenDoor(state) && state.getBlock() instanceof DoorBlock door && !door.isOpen(state)) {
				door.setOpen(mob, level, state, pos, true);
			}
		}
	}

	private static @Nullable ServerPlayer nearest(Mob mob, ServerLevel level, double far) {
		ServerPlayer found = null;
		for (ServerPlayer player : level.players()) {
			if (!player.isSpectator() && player.isAlive() && mob.distanceTo(player) < (found == null ? far : mob.distanceTo(found))) {
				found = player;
			}
		}
		return found;
	}

	/** By anybody. */
	static boolean seen(Mob mob, ServerLevel level) {
		for (ServerPlayer player : level.players()) {
			if (!player.isSpectator() && sees(player, mob)) {
				return true;
			}
		}
		return false;
	}

	private static boolean sees(Player player, Mob mob) {
		Vec3 eye = player.getEyePosition(), middle = mob.getBoundingBox().getCenter(), to = middle.subtract(eye);
		double far = to.length();
		if (far > SEES) {
			return false;
		}
		// near to him it is wide
		double aside = Math.atan2(mob.getBbWidth() * 0.7, far), angle = Math.acos(Math.clamp(player.getViewVector(1).dot(to.scale(1 / Math.max(far, 0.01))), -1, 1));
		if (Math.cos(Math.max(0, angle - aside)) < EYES) {
			return false;
		}
		for (Vec3 at : List.of(mob.getEyePosition(), middle, mob.position().add(0, 0.2, 0))) {
			if (player.level().clip(new ClipContext(eye, at, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS) {
				return true;
			}
		}
		return false;
	}
}
