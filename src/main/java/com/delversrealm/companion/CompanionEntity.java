package com.delversrealm.companion;

import com.delversrealm.storage.PortableStorage;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A recruitable companion. Hand it an item to equip it: weapons raise its attack damage, tools let it mine.
 * Owner interactions (main hand):
 * <ul>
 *   <li>right-click with food (when hurt): feed / heal</li>
 *   <li>right-click with any other item: give it (the previously held item is returned)</li>
 *   <li>hold right-click with empty hand: pet her (modes are changed with the command wheel)</li>
 *   <li>right-click with armour: wear it (a shield goes to the off hand)</li>
 *   <li>sneak + right-click with empty hand: open the equipment / backpack screen</li>
 * </ul>
 */
public class CompanionEntity extends TamableAnimal {
	/** Reserved for colour variants: every companion remembers one of these, but each job has a single look for now. */
	public static final int SKIN_COUNT = 8;
	public static final double BASE_HEALTH = 30.0;
	public static final double BASE_DAMAGE = 2.0;
	/** Slots of the backpack that holds mined loot the owner could not take. */
	public static final int BACKPACK_SIZE = 18;

	private static final EntityDataAccessor<Integer> DATA_MODE =
			SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SKIN =
			SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_LEVEL =
			SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_JOB =
			SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);

	/** Ticks between a priest's heal pulses. */
	public static final int HEAL_INTERVAL = 80;
	public static final double HEAL_RANGE = 10.0;
	/** Entity event: a priest casts her healing. */
	private static final byte EVENT_HEAL = 90;
	/** Entity event: the owner is petting her. */
	private static final byte EVENT_PET = 91;
	/** A held button repeats the click every 4 ticks; petting goes on this long after the last one. */
	private static final int PET_HOLD = 12;
	private static final int HEART_INTERVAL = 8;

	/** Every companion is a girl. */
	public static final String[] NAMES = {
			"リリア", "ミラ", "ユナ", "セナ", "エマ", "リナ", "ルナ", "ノエル", "シエラ", "フィオナ",
			"アイリス", "ティア", "クレア", "ソフィア", "ネル", "サラ", "エルナ", "ミア", "ローザ", "カリン"
	};
	/** Names given by earlier versions that do not suit a girl; companions carrying them are renamed on load. */
	private static final String[] OLD_NAMES = {"アレン", "ガルド", "ソル", "ブラン", "カイ", "ノア", "ルカ"};

	private int xp;
	private int lastNearOwner = -1000;
	private int petTicks;
	private int lastHeart = -1000;
	private CompanionMineGoal mineGoal;
	private final SimpleContainer backpack = new SimpleContainer(BACKPACK_SIZE);
	private final CompanionMotion motion = new CompanionMotion();

	public CompanionEntity(EntityType<? extends CompanionEntity> type, Level level) {
		super(type, level);
		this.setPersistenceRequired();
		guaranteeDrops();
	}

	/** A companion's gear is never lost on death. */
	private void guaranteeDrops() {
		for (EquipmentSlot slot : EquipmentSlot.VALUES) {
			if (slot.isArmor() || slot.getType() == EquipmentSlot.Type.HAND) {
				this.setGuaranteedDrop(slot);
			}
		}
	}

	public SimpleContainer getBackpack() {
		return backpack;
	}

	/** Whether {@code stack} may be placed in the given equipment slot of this companion. */
	public boolean canWear(EquipmentSlot slot, ItemStack stack) {
		if (stack.isEmpty()) {
			return true;
		}
		if (CompanionContracts.isContract(stack)) {
			return false;
		}
		return switch (slot) {
			case MAINHAND -> true;
			case OFFHAND -> true;
			default -> slot.isArmor() && this.getEquipmentSlotForItem(stack) == slot;
		};
	}

	/** Opens the equipment / backpack screen for {@code player}. */
	public void openMenu(ServerPlayer player) {
		player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new CompanionMenu(id, inventory, this), this.getDisplayName()));
	}

	public static AttributeSupplier.Builder createAttributes() {
		return TamableAnimal.createMobAttributes()
				.add(Attributes.MAX_HEALTH, BASE_HEALTH)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.ATTACK_DAMAGE, BASE_DAMAGE)
				.add(Attributes.FOLLOW_RANGE, 24.0);
	}

	// ---------------------------------------------------------------- setup

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_MODE, CompanionMode.FOLLOW.ordinal());
		builder.define(DATA_SKIN, 0);
		builder.define(DATA_LEVEL, 1);
		builder.define(DATA_JOB, CompanionJob.WARRIOR.ordinal());
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(0, new PettedGoal()); // above sitting: she turns to her owner even when waiting
		this.goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
		this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, true));
		this.mineGoal = new CompanionMineGoal(this);
		this.goalSelector.addGoal(3, this.mineGoal);
		this.goalSelector.addGoal(4, new FollowOwnerGoal(this, 1.1, 8.0f, 3.0f));
		this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0f));
		this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));

		this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
		this.targetSelector.addGoal(3, new HurtByTargetGoal(this, CompanionEntity.class).setAlertOthers());
		// Proactively fight monsters (but never creepers: their explosion would hurt the party).
		this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Monster.class, 10, true, false,
				(target, level) -> !(target instanceof Creeper) && getMode() != CompanionMode.STAY));
	}

	/** Gives a freshly recruited companion a random name and look, owned by {@code owner}. */
	public void recruit(Player owner) {
		recruit(owner, CompanionJob.byId(this.getRandom().nextInt(CompanionJob.values().length)));
	}

	public void recruit(Player owner, CompanionJob job) {
		RandomSource random = this.getRandom();
		this.tame(owner);
		this.entityData.set(DATA_SKIN, random.nextInt(SKIN_COUNT));
		this.entityData.set(DATA_JOB, job.ordinal());
		this.setCustomName(nameWithJob(NAMES[random.nextInt(NAMES.length)], job));
		this.setCustomNameVisible(true);
		applyLevelStats();
		this.setHealth(this.getMaxHealth());
		this.setMode(CompanionMode.FOLLOW);
	}

	private static Component nameWithJob(String name, CompanionJob job) {
		return Component.literal(name + " ").append(
				Component.literal("[").append(Component.translatable(job.translationKey())).append("]").withStyle(ChatFormatting.GRAY));
	}

	public CompanionJob getJob() {
		return CompanionJob.byId(this.entityData.get(DATA_JOB));
	}

	// ---------------------------------------------------------------- state

	public CompanionMode getMode() {
		return CompanionMode.byId(this.entityData.get(DATA_MODE));
	}

	public void setMode(CompanionMode mode) {
		this.entityData.set(DATA_MODE, mode.ordinal());
		this.setOrderedToSit(mode == CompanionMode.STAY);
		this.setInSittingPose(mode == CompanionMode.STAY);
		this.getNavigation().stop();
		if (mode == CompanionMode.STAY) {
			this.setTarget(null);
		}
	}

	public int getSkin() {
		return this.entityData.get(DATA_SKIN);
	}

	public int getCompanionLevel() {
		return this.entityData.get(DATA_LEVEL);
	}

	public int getXp() {
		return xp;
	}

	public static int xpToNextLevel(int level) {
		return 10 + 10 * level;
	}

	/** Adds experience; levels up (more health and damage) when enough is gathered. */
	public void gainXp(int amount) {
		xp += amount;
		boolean leveled = false;
		while (xp >= xpToNextLevel(getCompanionLevel())) {
			xp -= xpToNextLevel(getCompanionLevel());
			this.entityData.set(DATA_LEVEL, getCompanionLevel() + 1);
			leveled = true;
		}
		if (leveled) {
			applyLevelStats();
			this.setHealth(this.getMaxHealth());
			if (this.getOwner() instanceof ServerPlayer owner) {
				owner.sendSystemMessage(Component.translatable("companion.delversrealm.level_up", this.getDisplayName(), getCompanionLevel()));
			}
			this.playSound(SoundEvents.PLAYER_LEVELUP, 0.6f, 1.2f);
		}
	}

	/** Max health for a given job and level (also used by tests). */
	public static double maxHealthFor(CompanionJob job, int level) {
		return BASE_HEALTH + job.bonusHealth + 2.0 * (level - 1);
	}

	private void applyLevelStats() {
		CompanionJob job = getJob();
		int bonusLevels = getCompanionLevel() - 1;
		this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(maxHealthFor(job, getCompanionLevel()));
		this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(Math.max(1.0, BASE_DAMAGE + job.bonusAttack + 0.5 * bonusLevels));
		this.getAttribute(Attributes.ARMOR).setBaseValue(job.armor == 0 ? 0 : job.armor + 0.2 * bonusLevels);
		this.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(job.knockbackResistance);
	}

	// ---------------------------------------------------------------- persistence

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("CompanionMode", getMode().ordinal());
		output.putInt("CompanionSkin", getSkin());
		output.putInt("CompanionLevel", getCompanionLevel());
		output.putInt("CompanionJob", getJob().ordinal());
		output.putInt("CompanionXp", xp);
		backpack.storeAsItemList(output.list("CompanionBackpack", ItemStack.OPTIONAL_CODEC));
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.entityData.set(DATA_SKIN, input.getIntOr("CompanionSkin", 0));
		this.entityData.set(DATA_LEVEL, Math.max(1, input.getIntOr("CompanionLevel", 1)));
		this.entityData.set(DATA_JOB, CompanionJob.byId(input.getIntOr("CompanionJob", 0)).ordinal());
		this.xp = input.getIntOr("CompanionXp", 0);
		backpack.fromItemList(input.listOrEmpty("CompanionBackpack", ItemStack.OPTIONAL_CODEC));
		guaranteeDrops(); // the loaded drop chances only cover the slots an older version knew
		applyLevelStats();
		CompanionMode mode = CompanionMode.byId(input.getIntOr("CompanionMode", 0));
		this.entityData.set(DATA_MODE, mode.ordinal());
		this.setOrderedToSit(mode == CompanionMode.STAY);
		renameOldName();
	}

	private void renameOldName() {
		if (this.getCustomName() == null) {
			return;
		}
		String current = this.getCustomName().getString();
		for (String old : OLD_NAMES) {
			if (current.equals(old) || current.startsWith(old + " ")) {
				this.setCustomName(nameWithJob(NAMES[this.getRandom().nextInt(NAMES.length)], getJob()));
				return;
			}
		}
	}

	@Override
	public void remove(RemovalReason reason) {
		if (mineGoal != null) {
			mineGoal.release();
		}
		super.remove(reason);
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return false;
	}

	// ---------------------------------------------------------------- interaction

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (!this.isOwnedBy(player)) {
			return InteractionResult.PASS;
		}
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS; // handle each click once
		}
		if (this.level().isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		ItemStack held = player.getItemInHand(hand);
		ServerPlayer owner = (ServerPlayer) player;

		if (held.is(com.delversrealm.item.ModItems.EMPTY_CONTRACT)) {
			CompanionContracts.seal(owner, this, held);
			return InteractionResult.SUCCESS;
		}
		if (CompanionContracts.isContract(held)) {
			return InteractionResult.PASS; // contracts are never handed over as equipment
		}

		FoodProperties food = held.get(DataComponents.FOOD);
		if (food != null && this.getHealth() < this.getMaxHealth()) {
			this.heal(Math.max(2.0f, food.nutrition() * 2.0f));
			if (!player.getAbilities().instabuild) {
				held.shrink(1);
			}
			this.playSound(SoundEvents.GENERIC_EAT.value(), 0.8f, 1.0f);
			return InteractionResult.SUCCESS;
		}

		if (!held.isEmpty()) {
			EquipmentSlot slot = slotFor(held);
			boolean oneOnly = slot != EquipmentSlot.MAINHAND;
			ItemStack previous = this.getItemBySlot(slot).copy();
			ItemStack given = held.split(oneOnly ? 1 : held.getCount()); // armour one piece, everything else the whole stack
			this.setItemSlot(slot, given);
			if (!previous.isEmpty()) {
				player.getInventory().placeItemBackInInventory(previous);
			}
			owner.sendSystemMessage(Component.translatable("companion.delversrealm.equipped", this.getDisplayName(), given.getHoverName()), true);
			return InteractionResult.SUCCESS;
		}

		if (player.isSecondaryUseActive()) {
			openMenu(owner);
			return InteractionResult.SUCCESS;
		}

		pet(owner);
		return InteractionResult.SUCCESS;
	}

	/** Where a handed-over item goes: armour to its slot, a shield to the off hand, anything else to the main hand. */
	private EquipmentSlot slotFor(ItemStack stack) {
		EquipmentSlot natural = this.getEquipmentSlotForItem(stack);
		if (natural.isArmor()) {
			return natural;
		}
		return stack.is(net.minecraft.world.item.Items.SHIELD) ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND;
	}

	/** Hands every worn and held item back to {@code player} (the backpack stays with the companion). */
	public void returnEquipment(Player player) {
		for (EquipmentSlot slot : CompanionMenu.EQUIPMENT) {
			ItemStack stack = this.getItemBySlot(slot);
			if (!stack.isEmpty()) {
				this.setItemSlot(slot, ItemStack.EMPTY);
				player.getInventory().placeItemBackInInventory(stack);
			}
		}
	}

	// ---------------------------------------------------------------- travelling

	/** Whether the owner was within 32 blocks during the last {@code ticks} ticks. */
	public boolean wasNearOwner(int ticks) {
		return this.tickCount - lastNearOwner <= ticks;
	}

	/** Companions never wander through portals alone; ModDimensions brings them along with their owner. */
	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}

	// ---------------------------------------------------------------- priest

	@Override
	public void aiStep() {
		super.aiStep();
		if (petTicks > 0) {
			petTicks--;
		}
		if (!this.level().isClientSide() && this.isAlive() && this.tickCount % CompanionGear.INTERVAL == 0) {
			CompanionGear.tick(this);
			if (this.getOwner() instanceof Player owner && owner.level() == this.level() && owner.distanceToSqr(this) < 32 * 32) {
				lastNearOwner = this.tickCount;
			}
		}
		if (!this.level().isClientSide() && this.isAlive() && getJob() == CompanionJob.PRIEST
				&& this.tickCount % HEAL_INTERVAL == 0 && getMode() != CompanionMode.MINE) {
			healAllies();
		}
	}

	/** Heals whichever of the owner, the other companions of the party, or itself is hurt the most. */
	private void healAllies() {
		ServerLevel level = (ServerLevel) this.level();
		LivingEntity worst = null;
		float worstRatio = 1.0f;
		List<LivingEntity> candidates = new java.util.ArrayList<>();
		candidates.add(this);
		if (this.getOwner() != null) {
			candidates.add(this.getOwner());
		}
		candidates.addAll(level.getEntitiesOfClass(CompanionEntity.class, this.getBoundingBox().inflate(HEAL_RANGE),
				c -> c != this && c.isAlive() && isPartyMember(c)));
		for (LivingEntity candidate : candidates) {
			if (!candidate.isAlive() || candidate.distanceToSqr(this) > HEAL_RANGE * HEAL_RANGE) {
				continue;
			}
			float ratio = candidate.getHealth() / candidate.getMaxHealth();
			if (ratio < worstRatio) {
				worstRatio = ratio;
				worst = candidate;
			}
		}
		if (worst != null) {
			worst.heal(CompanionJob.healAmount(getCompanionLevel()));
			level.sendParticles(ParticleTypes.HEART, worst.getX(), worst.getY() + worst.getBbHeight() + 0.2, worst.getZ(), 3, 0.3, 0.2, 0.3, 0.0);
			level.broadcastEntityEvent(this, EVENT_HEAL);
		}
	}

	// ---------------------------------------------------------------- petting

	/** One stroke from the owner. Refused while she is fighting or has just been hurt. */
	private void pet(ServerPlayer owner) {
		if (this.getTarget() != null || this.hurtTime > 0) {
			owner.sendSystemMessage(Component.translatable("companion.delversrealm.pet_busy", this.getDisplayName()), true);
			return;
		}
		ServerLevel level = (ServerLevel) this.level();
		petTicks = PET_HOLD;
		level.broadcastEntityEvent(this, EVENT_PET);
		if (this.tickCount - lastHeart >= HEART_INTERVAL) {
			lastHeart = this.tickCount;
			level.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + this.getBbHeight() + 0.2, this.getZ(), 1, 0.25, 0.1, 0.25, 0.0);
		}
	}

	public boolean isBeingPetted() {
		return petTicks > 0;
	}

	/** Holds still and turns to the owner while being petted. */
	private class PettedGoal extends Goal {
		PettedGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return isBeingPetted() && getTarget() == null && getOwner() != null;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			LivingEntity owner = getOwner();
			getNavigation().stop();
			getLookControl().setLookAt(owner, 30.0f, 30.0f);
			float wanted = (float) (Mth.atan2(owner.getZ() - getZ(), owner.getX() - getX()) * Mth.RAD_TO_DEG) - 90.0f;
			setYRot(Mth.approachDegrees(getYRot(), wanted, 20.0f));
			yBodyRot = getYRot();
		}
	}

	// ---------------------------------------------------------------- animation

	/** What the companion is doing right now, for its model; only kept up to date on the client. */
	public CompanionMotion motion() {
		return motion;
	}

	/** The models carry their weapon in the left hand. */
	@Override
	public HumanoidArm getMainArm() {
		return HumanoidArm.LEFT;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			motion.tick(this);
		}
	}

	@Override
	public void swing(InteractionHand hand, boolean sendToSwingingEntity) {
		super.swing(hand, sendToSwingingEntity);
		if (this.level().isClientSide()) {
			motion.swing(getMode() == CompanionMode.MINE && !this.isAggressive());
		}
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_PET) {
			motion.pet();
		} else if (id == EVENT_HEAL) {
			motion.start(CompanionMotion.Move.HEAL);
		} else {
			super.handleEntityEvent(id);
		}
	}

	// ---------------------------------------------------------------- combat

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
		super.dropCustomDeathLoot(level, source, killedByPlayer);
		for (ItemStack stack : backpack.removeAllItems()) {
			this.spawnAtLocation(level, stack);
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		Entity attacker = source.getEntity();
		if (attacker != null && (attacker == this.getOwner() || isPartyMember(attacker))) {
			return false; // no friendly fire from the owner or other companions of the same party
		}
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt) {
			petTicks = 0;
		}
		return hurt;
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		boolean hit = super.doHurtTarget(level, target);
		if (hit) {
			this.getMainHandItem().hurtAndBreak(1, this, EquipmentSlot.MAINHAND);
			if (target instanceof LivingEntity living && !living.isAlive()) {
				gainXp(living instanceof Monster ? 5 : 1);
			}
		}
		return hit;
	}

	@Override
	public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
		if (target == owner || isPartyMember(target)) {
			return false;
		}
		if (target instanceof TamableAnimal tamable && tamable.isOwnedBy(owner)) {
			return false;
		}
		if (target instanceof Player targetPlayer && owner instanceof Player ownerPlayer && !ownerPlayer.canHarmPlayer(targetPlayer)) {
			return false;
		}
		return !(target instanceof Creeper);
	}

	private boolean isPartyMember(Entity entity) {
		return entity instanceof CompanionEntity other && other != this
				&& this.getOwnerReference() != null && this.getOwnerReference().equals(other.getOwnerReference());
	}

	// ---------------------------------------------------------------- loot delivery

	/**
	 * Hands mined loot to the owner when they are nearby (Portable Storage first, then inventory);
	 * otherwise, or if it does not fit, drops it at the companion's feet.
	 */
	public void deliver(ServerLevel level, ItemStack stack) {
		if (this.getOwner() instanceof ServerPlayer owner && owner.level() == level && owner.distanceToSqr(this) < 48 * 48) {
			PortableStorage.depositIntoAny(owner, stack);
			if (!stack.isEmpty()) {
				owner.getInventory().add(stack);
			}
		}
		if (!stack.isEmpty()) {
			stack = backpack.addItem(stack); // the owner's pockets are full: the companion carries it
		}
		if (!stack.isEmpty()) {
			this.spawnAtLocation(level, stack);
		}
	}

	// ---------------------------------------------------------------- Animal plumbing (companions do not breed)

	@Override
	public boolean isFood(ItemStack stack) {
		return false;
	}

	@Override
	public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
		return null;
	}

	@Override
	public boolean canMate(net.minecraft.world.entity.animal.Animal other) {
		return false;
	}
}
