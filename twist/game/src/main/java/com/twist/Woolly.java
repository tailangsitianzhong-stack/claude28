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
		super.tick();
		setPos(x, y, z);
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
