package com.delversrealm.dungeon;

import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.sound.ModSounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The fires in the last hall of the palace. In its corners stand four braziers whose flame the light eater cannot swallow, and around the
 * middle four stands without one. A player takes a flame from a brazier, carries it over their head, and lights a stand with it. The
 * flame does not last, and a blow of the light eater puts it out. While a stand burns it lights the floor around it.
 */
public final class HolyFires {
	/** From the middle: how far the braziers are in both directions, and the stands in one. */
	public static final int CORNER = 9;
	public static final int MIDDLE = 5;
	private static final int BRIGHT = 15;
	private static final int DIM = 11;
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

	private final ServerLevel level;
	private final BlockPos centre;
	private final Room room;
	private final int corner;
	private final int middle;
	private final List<FirePlace> braziers = new ArrayList<>();
	private final List<FirePlace> stands = new ArrayList<>();
	private final Map<UUID, HolyFlame> carried = new HashMap<>();
	/** How far a stand lights the floor, and how many ticks a flame lasts in somebody's hands. */
	private double radius = 5.0;
	private int lasts = 400;
	private boolean over;

	HolyFires(ServerLevel level, BlockPos centre, Room room) {
		this(level, centre, room, CORNER, MIDDLE);
	}

	/** For a room of another size than the hall. */
	public HolyFires(ServerLevel level, BlockPos centre, Room room, int corner, int middle) {
		this.corner = corner;
		this.middle = middle;
		this.level = level;
		this.centre = centre;
		this.room = room;
		level.getEntitiesOfClass(FirePlace.class, inside(), e -> true).forEach(Entity::discard); // of an earlier fight
		for (BlockPos at : corners()) {
			braziers.add(FirePlace.stand(this, ModEnemies.HOLY_BRAZIER, Vec3.atBottomCenterOf(at)));
			shine(at.above(), DIM);
		}
		for (BlockPos at : middles()) {
			stands.add(FirePlace.stand(this, ModEnemies.LIGHT_STAND, Vec3.atBottomCenterOf(at)));
			shine(at.above(), 0);
		}
	}

	private List<BlockPos> corners() {
		return List.of(centre.offset(corner, 0, corner), centre.offset(-corner, 0, corner), centre.offset(-corner, 0, -corner), centre.offset(corner, 0, -corner));
	}

	private List<BlockPos> middles() {
		return Direction.Plane.HORIZONTAL.stream().map(d -> centre.relative(d, middle)).toList();
	}

	/** What burns also lights the blocks around it. */
	private void shine(BlockPos at, int light) {
		if (level.getBlockState(at).isAir() || level.getBlockState(at).is(Blocks.LIGHT)) {
			level.setBlock(at, light == 0 ? Blocks.AIR.defaultBlockState() : Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, light), FLAGS);
		}
	}

	public ServerLevel level() {
		return level;
	}

	public AABB inside() {
		return room.inside(centre.subtract(room.floor()));
	}

	/** Whether that is on the floor of the hall, where somebody could stand. */
	public boolean isFloor(Vec3 at) {
		BlockPos off = BlockPos.containing(at).subtract(centre);
		return room.contains(off.getX(), off.getZ()) && off.getY() == 0;
	}

	public Vec3 middle() {
		return Vec3.atBottomCenterOf(centre);
	}

	public List<LivingEntity> within() {
		return level.getEntitiesOfClass(LivingEntity.class, inside(), LivingEntity::isAlive);
	}

	public List<FirePlace> braziers() {
		return List.copyOf(braziers);
	}

	public List<FirePlace> stands() {
		return List.copyOf(stands);
	}

	/** The stands that burn. */
	public List<FirePlace> lit() {
		return stands.stream().filter(FirePlace::isLit).toList();
	}

	public double radius() {
		return radius;
	}

	/** The darker it gets, the less far they shine and the shorter a flame lasts. */
	public void dim(double radius, int lasts) {
		this.radius = radius;
		this.lasts = lasts;
	}

	/** Whether somebody there stands in the light of a stand. */
	public boolean lights(Vec3 at) {
		return lit().stream().anyMatch(stand -> stand.position().subtract(at).horizontalDistance() <= radius);
	}

	// ---------------------------------------------------------------- what is carried

	/** The flame they carry, or null. */
	public HolyFlame flame(Entity carrier) {
		HolyFlame flame = carried.get(carrier.getUUID());
		return flame == null || flame.isRemoved() || flame.isFading() ? null : flame;
	}

	/** Those who carry one. */
	public List<LivingEntity> carriers() {
		return within().stream().filter(e -> flame(e) != null).toList();
	}

	/** Their flame goes out, if they have one. */
	public boolean putOut(Entity carrier) {
		HolyFlame flame = flame(carrier);
		if (flame == null) {
			return false;
		}
		flame.fade();
		sound("monster.mist_sovereign.out", carrier.position(), 1.0f);
		if (carrier instanceof ServerPlayer player) {
			tell(player, "out", ChatFormatting.RED);
		}
		return true;
	}

	static void tell(ServerPlayer player, String what, ChatFormatting colour, Object... with) {
		player.sendSystemMessage(Component.translatable("dungeon.delversrealm.palace." + what, with).withStyle(colour), true);
	}

	private void sound(String what, Vec3 at, float pitch) {
		level.playSound(null, at.x, at.y, at.z, ModSounds.get(what), SoundSource.BLOCKS, 1.6f, pitch);
	}

	/** A player used or struck one of the things here. */
	void touch(FirePlace place, ServerPlayer player) {
		if (over || !player.isAlive()) {
			return;
		}
		boolean carries = flame(player) != null;
		if (!place.isStand()) {
			if (carries) {
				tell(player, "has", ChatFormatting.YELLOW);
				return;
			}
			carried.put(player.getUUID(), HolyFlame.over(level, player, lasts));
			place.take();
			sound("monster.strayfire.burst.tell", place.position(), 1.3f);
			tell(player, "taken", ChatFormatting.GOLD);
		} else if (place.isLit()) {
			tell(player, "burns", ChatFormatting.YELLOW);
		} else if (!carries) {
			tell(player, "needs", ChatFormatting.YELLOW);
		} else {
			flame(player).fade();
			light(place);
			tell(player, "lit", ChatFormatting.GOLD);
		}
	}

	public void light(FirePlace stand) {
		stand.light(radius);
		shine(stand.blockPosition().above(), BRIGHT);
		sound("monster.strayfire.burst.blow", stand.position(), 1.2f);
		Vec3 at = stand.position();
		level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 2.0, at.z, 30, 0.2, 0.2, 0.2, 0.08);
	}

	public void douse(FirePlace stand) {
		if (!stand.isLit()) {
			return;
		}
		stand.douse();
		shine(stand.blockPosition().above(), 0);
		sound("monster.mist_sovereign.out", stand.position(), 0.8f);
		Vec3 at = stand.position();
		level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 2.0, at.z, 16, 0.2, 0.2, 0.2, 0.03);
	}

	/** Darkness goes through the hall: everything but the braziers goes out. */
	public void douseAll() {
		stands.forEach(this::douse);
		carriers().forEach(this::putOut);
	}

	// ---------------------------------------------------------------- the end

	/** The light eater is no more: everything burns again, and goes on burning. */
	public void won() {
		if (!over) {
			dim(CORNER, 0);
			stands.stream().filter(stand -> !stand.isLit()).forEach(this::light);
			carriers().forEach(e -> flame(e).fade());
			over = true;
		}
	}

	/** The fight is over. If it was not won, all of this is gone until somebody comes again. */
	public void end() {
		if (over) {
			return;
		}
		over = true;
		carried.values().forEach(Entity::discard);
		braziers.forEach(Entity::discard);
		stands.forEach(Entity::discard);
		corners().forEach(at -> shine(at.above(), 0));
		middles().forEach(at -> shine(at.above(), 0));
	}
}
