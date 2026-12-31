package com.twist;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.sheep.Sheep;

/** The sheep of the town. It only stands there, and eats. */
final class Woolly extends Sheep {
	private final double x, y, z;
	private final float yaw;
	/** Where it holds its head. */
	volatile float looks, up;
	/** How far along z it goes in a tick. */
	double walks;

	Woolly(double x, double y, double z, float yaw) {
		super(EntityTypes.SHEEP, Minecraft.getInstance().level);
		this.x = x;
		this.y = y;
		this.z = z;
		this.yaw = yaw;
		looks = yaw;
		setNoGravity(true);
		snapTo(x, y, z, yaw, 0);
		yBodyRot = yBodyRotO = yHeadRot = yHeadRotO = yaw;
	}

	@Override
	public void tick() {
		float before = yHeadRot, high = getXRot();
		double from = z + walks * Math.max(0, Folk.now - 1), to = z + walks * Folk.now;
		setPos(x, y, to);
		zo = from;
		super.tick();
		setPos(x, y, to);
		zOld = zo = from;
		setDeltaMovement(0, 0, 0);
		setYRot(yaw);
		yRotO = yaw;
		yBodyRot = yBodyRotO = yaw;
		yHeadRotO = before;
		yHeadRot = before + (looks - before) * 0.35f;
		xRotO = high;
		setXRot(high + (up - high) * 0.35f);
	}
}
