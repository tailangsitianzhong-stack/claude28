package com.chaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.phys.Vec3;

/** A villager of the game that is wherever the scene says, at sixty pictures a second, and turned any way. */
public final class Puppet implements Prop {
	/** Where the feet are when he stands; which way he faces, how far he is tipped forward and rolled over; the head; and how much he kicks. */
	public record Now(Vec3 at, float yaw, float tip, float roll, float headYaw, float headPitch, float kicks, boolean red, boolean fire, boolean bright) {
		public static Now stands(Vec3 at, float yaw, float headYaw, float headPitch) {
			return new Now(at, yaw, 0, 0, headYaw, headPitch, 0, false, false, false);
		}

		public static Now flies(Vec3 at, float yaw, float tip, float roll) {
			return new Now(at, yaw, tip, roll, 0, 0, 1, false, false, false);
		}

		public Now hurt(boolean red, boolean fire, boolean bright) {
			return new Now(at, yaw, tip, roll, headYaw, headPitch, kicks, red, fire, bright);
		}
	}

	private final Function<Float, Now> now;
	private Villager villager;

	public Puppet(Function<Float, Now> now) {
		this.now = now;
	}

	@Override
	public void submit(PoseStack poses, SubmitNodeCollector nodes, Vec3 eye, float seconds) {
		Now n = now.apply(seconds);
		if (n == null) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		if (villager == null) {
			villager = new Villager(EntityType.VILLAGER, client.level);
		}
		villager.snapTo(n.at.x, n.at.y, n.at.z);
		var dispatcher = client.getEntityRenderDispatcher();
		var state = dispatcher.extractEntity(villager, 1);
		if (state instanceof LivingEntityRenderState living) {
			living.bodyRot = n.yaw;
			living.yRot = n.headYaw;
			living.xRot = n.headPitch;
			living.walkAnimationPos = seconds * 24;
			living.walkAnimationSpeed = n.kicks;
			living.hasRedOverlay = n.red;
		}
		state.displayFireAnimation = n.fire;
		if (n.bright) {
			state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
		}
		if (n.kicks > 0) {
			state.shadowPieces.clear();
		}
		poses.translate(n.at.x - eye.x, n.at.y - eye.y + 1, n.at.z - eye.z);
		poses.mulPose(Axis.YP.rotationDegrees(-n.yaw));
		poses.mulPose(Axis.XP.rotationDegrees(n.tip));
		poses.mulPose(Axis.ZP.rotationDegrees(n.roll));
		poses.mulPose(Axis.YP.rotationDegrees(n.yaw));
		poses.translate(0, -1, 0);
		dispatcher.submit(state, Director.view, 0, 0, 0, poses, nodes);
	}
}
