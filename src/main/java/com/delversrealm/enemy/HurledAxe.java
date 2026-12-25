package com.delversrealm.enemy;

import com.delversrealm.sound.ModSounds;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** The great axe of the jackal executioner, turning end over end. It goes through whoever it meets and stops at walls. */
public class HurledAxe extends MonsterMissile {
	private static final double SPEED = 0.9;
	private static final int LASTS = 24;

	private final Set<UUID> hit = new HashSet<>();

	public HurledAxe(EntityType<? extends HurledAxe> type, Level level) {
		super(type, level);
		this.setNoGravity(true);
	}

	static HurledAxe hurl(ServerLevel level, DungeonMonster owner, Vec3 from, Vec3 at) {
		HurledAxe axe = new HurledAxe(ModEnemies.HURLED_AXE, level);
		axe.setOwner(owner);
		axe.snapTo(from);
		axe.setDeltaMovement(at.subtract(from).normalize().scale(SPEED));
		return axe;
	}

	@Override
	protected Item getDefaultItem() {
		return Items.NETHERITE_AXE;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.0;
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return super.canHitEntity(entity) && !hit.contains(entity.getUUID());
	}

	@Override
	public void tick() {
		super.tick();
		if (!this.level().isClientSide() && this.tickCount >= LASTS) {
			vanish();
		}
	}

	private void vanish() {
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY(), this.getZ(), 12, 0.3, 0.3, 0.3, 0.02);
			this.discard();
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		if (this.level() instanceof ServerLevel level && this.getOwner() instanceof DungeonMonster owner && result.getEntity() instanceof LivingEntity e && hit.add(e.getUUID())) {
			owner.strike(level, e, 1.0f, 0.9);
		}
	}

	@Override
	protected void onHitBlock(BlockHitResult result) {
		if (this.level() instanceof ServerLevel level) {
			level.playSound(null, this.blockPosition(), ModSounds.get("monster.hurled_axe.hit"), this.getSoundSource(), 1.0f, 1.0f);
			vanish();
		}
	}
}
