package com.delversrealm.dungeon;

import com.delversrealm.enemy.ModEnemies;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** A flame from a holy brazier over the head of whoever carries it, see {@link HolyFires}. Both sides keep it there themselves. */
public class HolyFlame extends Entity {
	/** How far over their head. */
	private static final double ABOVE = 0.35;
	private static final int FADES = 8;
	private static final EntityDataAccessor<Integer> CARRIER = SynchedEntityData.defineId(HolyFlame.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> FADING = SynchedEntityData.defineId(HolyFlame.class, EntityDataSerializers.BOOLEAN);

	private int left;
	/** The tick at which it began to fade. */
	private int fadesAt;

	public HolyFlame(EntityType<? extends HolyFlame> type, Level level) {
		super(type, level);
		this.setNoGravity(true);
		this.noPhysics = true;
	}

	static HolyFlame over(ServerLevel level, Entity carrier, int lasts) {
		HolyFlame flame = new HolyFlame(ModEnemies.HOLY_FLAME, level);
		flame.left = lasts;
		flame.entityData.set(CARRIER, carrier.getId());
		flame.follow(carrier);
		level.addFreshEntity(flame);
		return flame;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(CARRIER, -1);
		builder.define(FADING, false);
	}

	public Entity carrier() {
		return this.level().getEntity(this.entityData.get(CARRIER));
	}

	public boolean isFading() {
		return this.entityData.get(FADING);
	}

	public float fadingTicks(float partialTick) {
		return this.tickCount - fadesAt + partialTick;
	}

	/** Ticks until it goes out by itself. */
	public int left() {
		return left;
	}

	void fade() {
		if (!isFading()) {
			this.entityData.set(FADING, true);
			left = FADES;
		}
	}

	/** Where it is over somebody who is there. */
	public static Vec3 over(Vec3 feet, Entity carrier) {
		return feet.add(0.0, carrier.getBbHeight() + ABOVE, 0.0);
	}

	private void follow(Entity carrier) {
		this.setPos(over(carrier.position(), carrier));
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (FADING.equals(accessor)) {
			fadesAt = this.tickCount;
		}
	}

	@Override
	public void tick() {
		super.tick();
		Entity carrier = carrier();
		if (carrier != null) {
			follow(carrier);
		}
		if (this.level().isClientSide()) {
			if (!isFading() && this.random.nextInt(3) == 0) {
				this.level().addParticle(ParticleTypes.SMALL_FLAME, this.getRandomX(0.4), this.getY() + 0.3, this.getRandomZ(0.4), 0.0, 0.01, 0.0);
			}
			return;
		}
		left--;
		if (isFading() || carrier == null || !carrier.isAlive() || carrier.isSpectator()) {
			if (left <= 0 || !isFading()) {
				this.discard();
			}
			return;
		}
		if (carrier instanceof ServerPlayer player && left > 0 && left % 20 == 0) {
			HolyFires.tell(player, "carries", left <= 100 ? ChatFormatting.RED : ChatFormatting.GOLD, left / 20);
		}
		if (left <= 0) {
			fade();
			if (carrier instanceof ServerPlayer player) {
				HolyFires.tell(player, "burnt_out", ChatFormatting.RED);
			}
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 64.0 * 64.0;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {}
}
