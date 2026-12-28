package com.budgetelytra;

import java.util.function.Function;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** An item that somebody without hands holds, or that lies about, or the line of a fishing rod. Only ever in a player's own game. */
public final class Thing extends Entity {
	/** Where it is and how it is turned (degrees, in the order in which they are done: yaw, pitch, roll), and how large. */
	public record Pose(Vec3 at, float yaw, float pitch, float roll, float scale) {}

	public ItemStack stack = ItemStack.EMPTY;
	/** At any moment; null while it is not there. */
	public Function<Float, Pose> pose = t -> null;
	/** For a line: where it ends. */
	public Function<Float, Vec3> end;

	public Thing(EntityType<? extends Thing> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {}
}
