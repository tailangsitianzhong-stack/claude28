package com.delversrealm.companion;

import com.delversrealm.item.AbyssCrown;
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
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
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
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A recruitable companion. Each job has its own weapon built in; the owner can dress her and give her things to carry.
 * Owner interactions (main hand):
 * <ul>
 *   <li>right-click with food (when hurt): feed / heal</li>
 *   <li>right-click with any other item: it goes into her bag (weapons and tools are refused)</li>
 *   <li>hold right-click with empty hand: pet her (modes are changed with the command wheel)</li>
 *   <li>right-click with armour: wear it (a shield goes to the off hand)</li>
 *   <li>sneak + right-click with empty hand: open the equipment / backpack screen</li>
 * </ul>
 * Instead of dying she is knocked out (see {@link #die}): a Revival Feather brings her back, waiting too long loses her.
 */
public class CompanionEntity extends TamableAnimal {
	/** Reserved for colour variants: every companion remembers one of these, but each job has a single look for now. */
	public static final int SKIN_COUNT = 8;
	public static final double BASE_HEALTH = 30.0;
	public static final double BASE_DAMAGE = 2.0;
	/** Slots of the backpack that holds mined loot the owner could not take. */
	public static final int BACKPACK_SIZE = 9;

	private static final EntityDataAccessor<Integer> DATA_MODE =
			SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SKIN =
			SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_LEVEL =
			SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_JOB =
			SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_XP =
			SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);

	public static final double HEAL_RANGE = 10.0;
	/** Entity event: a priest casts her healing. */
	private static final byte EVENT_HEAL = 90;
	/** Entity event: the owner is petting her. */
	private static final byte EVENT_PET = 91;
	/** A held button repeats the click every 4 ticks; petting goes on this long after the last one. */
	private static final int PET_HOLD = 12;
	private static final int HEART_INTERVAL = 8;
	/** How long a knocked out companion can still be revived. Counts only while loaded and her owner is online. */
	public static final int DOWNED_TICKS = 20 * 60 * 5;
	/** After being revived nothing can hurt her for this long, so that she can get away. */
	public static final int REVIVE_GRACE = 60;
	/** Share of the maximum health she gets back. */
	public static final float REVIVE_HEALTH = 0.5f;
	/** Seconds of the time left to revive her; 0 while she is on her feet. */
	private static final EntityDataAccessor<Integer> DATA_DOWNED =
			SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
	/** Seconds until her level 20 effect works again, for those that need a rest. */
	private static final EntityDataAccessor<Integer> DATA_PERK_REST =
			SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
	private static final EntityDimensions DOWNED_SIZE = EntityDimensions.scalable(0.7f, 0.45f).withEyeHeight(0.3f);

	/** Every companion is a girl. */
	public static final String[] NAMES = {
			"リリア", "ミラ", "ユナ", "セナ", "エマ", "リナ", "ルナ", "ノエル", "シエラ", "フィオナ",
			"アイリス", "ティア", "クレア", "ソフィア", "ネル", "サラ", "エルナ", "ミア", "ローザ", "カリン"
	};
	/** Names given by earlier versions that do not suit a girl; companions carrying them are renamed on load. */
	private static final String[] OLD_NAMES = {"アレン", "ガルド", "ソル", "ブラン", "カイ", "ノア", "ルカ"};

	private int lastNearOwner = -1000;
	private int petTicks;
	private int lastHeart = -1000;
	private CompanionMineGoal mineGoal;
	private final SimpleContainer backpack = new SimpleContainer(BACKPACK_SIZE);
	private final CompanionMotion motion = new CompanionMotion();
	/** Things from older versions she can no longer keep, waiting to go back to the owner. */
	private final List<ItemStack> owed = new ArrayList<>();
	private ItemStack tool;
	private int downedTicks;
	private int graceTicks;
	private int perkRest;
	private int blessingRest;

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
			case MAINHAND -> false; // her job's weapon is part of her
			case OFFHAND -> !CompanionGear.isWeaponOrTool(stack);
			default -> slot.isArmor() && this.getEquipmentSlotForItem(stack) == slot;
		};
	}

	/** What she mines with: the miner's pickaxe, nothing for the other jobs. */
	public ItemStack tool() {
		if (getJob() != CompanionJob.MINER) {
			return ItemStack.EMPTY;
		}
		if (tool == null) {
			tool = CompanionJob.MINER.weapon();
		}
		return tool;
	}

	/** Gives the owner whatever is in a hand that may not hold it, and what no longer fits in the bag. */
	void handBack() {
		for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
			ItemStack stack = this.getItemBySlot(slot);
			if (!canWear(slot, stack)) {
				this.setItemSlot(slot, ItemStack.EMPTY);
				owed.add(stack);
			}
		}
		if (!owed.isEmpty() && this.getOwner() instanceof ServerPlayer owner && owner.isAlive()) {
			owed.forEach(owner.getInventory()::placeItemBackInInventory);
			owed.clear();
			owner.sendSystemMessage(Component.translatable("companion.delversrealm.items_returned", this.getDisplayName()));
		}
	}

	/** Opens the equipment / backpack screen for {@code player}. */
	public void openMenu(ServerPlayer player) {
		player.openMenu(new ExtendedMenuProvider<Integer>() {
			@Override
			public Integer getScreenOpeningData(ServerPlayer p) {
				return CompanionEntity.this.getId();
			}

			@Override
			public Component getDisplayName() {
				return CompanionEntity.this.getDisplayName();
			}

			@Override
			public AbstractContainerMenu createMenu(int id, Inventory inventory, Player p) {
				return new CompanionMenu(id, inventory, CompanionEntity.this);
			}
		});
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
		builder.define(DATA_XP, 0);
		builder.define(DATA_DOWNED, 0);
		builder.define(DATA_PERK_REST, 0);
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
		if (mode == CompanionMode.MINE && getJob() != CompanionJob.MINER) {
			mode = CompanionMode.FOLLOW; // only the miner has a pickaxe
		}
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

	/** Experience gathered towards the next level. */
	public int getXp() {
		return this.entityData.get(DATA_XP);
	}

	public static int xpToNextLevel(int level) {
		return 10 + 10 * level;
	}

	/** Adds experience; levels up (better stats) when enough is gathered, up to {@link CompanionJob#MAX_LEVEL}. */
	public void gainXp(int amount) {
		int before = getCompanionLevel();
		int xp = getXp() + amount;
		boolean leveled = false;
		while (getCompanionLevel() < CompanionJob.MAX_LEVEL && xp >= xpToNextLevel(getCompanionLevel())) {
			xp -= xpToNextLevel(getCompanionLevel());
			this.entityData.set(DATA_LEVEL, getCompanionLevel() + 1);
			leveled = true;
		}
		this.entityData.set(DATA_XP, getCompanionLevel() >= CompanionJob.MAX_LEVEL ? 0 : xp);
		if (leveled) {
			applyLevelStats();
			this.setHealth(this.getMaxHealth());
			if (this.getOwner() instanceof ServerPlayer owner) {
				owner.sendSystemMessage(Component.translatable("companion.delversrealm.level_up", this.getDisplayName(), getCompanionLevel()));
				for (CompanionPerk perk : CompanionPerk.of(getJob())) {
					if (perk.level > before && perk.level <= getCompanionLevel()) {
						owner.sendSystemMessage(Component.translatable("companion.delversrealm.perk_learned", this.getDisplayName(),
								Component.translatable(perk.translationKey()), Component.translatable(perk.translationKey() + ".desc"))
								.withStyle(ChatFormatting.GOLD));
					}
				}
			}
			this.playSound(SoundEvents.PLAYER_LEVELUP, 0.6f, 1.2f);
		}
	}

	/** Max health for a given job and level (also used by tests). */
	public static double maxHealthFor(CompanionJob job, int level) {
		return job.health(level);
	}

	/** Whether she has learned {@code perk}. */
	public boolean has(CompanionPerk perk) {
		return perk.job == getJob() && getCompanionLevel() >= perk.level;
	}

	/** Seconds until her level 20 effect works again, or 0. */
	public int perkRestSeconds() {
		return this.entityData.get(DATA_PERK_REST);
	}

	/** Makes her level 20 effect wait (server side). */
	public void restPerk(int ticks) {
		perkRest = Math.max(0, ticks);
		this.entityData.set(DATA_PERK_REST, (perkRest + 19) / 20);
	}

	private void applyLevelStats() {
		CompanionJob job = getJob();
		int level = getCompanionLevel();
		this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(maxHealthFor(job, level));
		this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(job.attack(level));
		this.getAttribute(Attributes.ARMOR).setBaseValue(job.armor(level));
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
		output.putInt("CompanionXp", getXp());
		backpack.storeAsItemList(output.list("CompanionBackpack", ItemStack.OPTIONAL_CODEC));
		ValueOutput.TypedOutputList<ItemStack> waiting = output.list("CompanionOwed", ItemStack.OPTIONAL_CODEC);
		owed.forEach(waiting::add);
		output.putInt("CompanionDowned", downedTicks);
		output.putInt("CompanionPerkRest", perkRest);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.entityData.set(DATA_SKIN, input.getIntOr("CompanionSkin", 0));
		// there was no highest level before 0.20.0
		int level = Math.clamp(input.getIntOr("CompanionLevel", 1), 1, CompanionJob.MAX_LEVEL);
		this.entityData.set(DATA_LEVEL, level);
		this.entityData.set(DATA_JOB, CompanionJob.byId(input.getIntOr("CompanionJob", 0)).ordinal());
		this.entityData.set(DATA_XP, level >= CompanionJob.MAX_LEVEL ? 0 : input.getIntOr("CompanionXp", 0));
		backpack.clearContent();
		owed.clear();
		for (ItemStack stack : input.listOrEmpty("CompanionBackpack", ItemStack.OPTIONAL_CODEC)) {
			ItemStack rest = backpack.addItem(stack); // the bag was larger before 0.17.0
			if (!rest.isEmpty()) {
				owed.add(rest);
			}
		}
		for (ItemStack stack : input.listOrEmpty("CompanionOwed", ItemStack.OPTIONAL_CODEC)) {
			if (!stack.isEmpty()) {
				owed.add(stack);
			}
		}
		tool = null;
		guaranteeDrops(); // the loaded drop chances only cover the slots an older version knew
		applyLevelStats();
		this.setHealth(Math.min(this.getHealth(), this.getMaxHealth()));
		CompanionMode mode = CompanionMode.byId(input.getIntOr("CompanionMode", 0));
		if (mode == CompanionMode.MINE && getJob() != CompanionJob.MINER) {
			mode = CompanionMode.FOLLOW;
		}
		this.entityData.set(DATA_MODE, mode.ordinal());
		this.setOrderedToSit(mode == CompanionMode.STAY);
		setDownedTicks(input.getIntOr("CompanionDowned", 0));
		restPerk(input.getIntOr("CompanionPerkRest", 0));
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
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS; // handle each click once
		}
		// Anybody may revive her, not only her owner.
		if (isDowned() && player.getItemInHand(hand).is(com.delversrealm.item.ModItems.REVIVAL_FEATHER)) {
			if (!this.level().isClientSide()) {
				player.getItemInHand(hand).consume(1, player);
				revive();
			}
			return InteractionResult.SUCCESS;
		}
		if (!this.isOwnedBy(player)) {
			return InteractionResult.PASS;
		}
		if (isDowned() && !this.level().isClientSide()) {
			((ServerPlayer) player).sendSystemMessage(Component.translatable("companion.delversrealm.downed_hint",
					this.getDisplayName(), clock(downedSeconds())), true);
		}
		if (this.level().isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		ItemStack held = player.getItemInHand(hand);
		ServerPlayer owner = (ServerPlayer) player;
		if (isDowned()) {
			return InteractionResult.SUCCESS; // revived above; nothing else can be done with her
		}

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
			give(owner, held);
			return InteractionResult.SUCCESS;
		}

		if (player.isSecondaryUseActive()) {
			openMenu(owner);
			return InteractionResult.SUCCESS;
		}

		pet(owner);
		return InteractionResult.SUCCESS;
	}

	/** Armour and shields are put on; other things go into her bag. */
	private void give(ServerPlayer owner, ItemStack held) {
		if (CompanionGear.isWeaponOrTool(held)) {
			owner.sendSystemMessage(Component.translatable("companion.delversrealm.own_weapon", this.getDisplayName()), true);
			return;
		}
		EquipmentSlot slot = this.getEquipmentSlotForItem(held);
		Component name = held.getHoverName();
		if (slot.isArmor() || held.is(Items.SHIELD)) {
			slot = slot.isArmor() ? slot : EquipmentSlot.OFFHAND;
			ItemStack previous = this.getItemBySlot(slot).copy();
			this.setItemSlot(slot, held.split(1));
			this.setGuaranteedDrop(slot);
			if (!previous.isEmpty()) {
				owner.getInventory().placeItemBackInInventory(previous);
			}
			owner.sendSystemMessage(Component.translatable("companion.delversrealm.equipped", this.getDisplayName(), name), true);
			return;
		}
		int before = held.getCount();
		held.setCount(backpack.addItem(held.copy()).getCount());
		owner.sendSystemMessage(Component.translatable(held.getCount() < before
				? "companion.delversrealm.given" : "companion.delversrealm.bag_full", this.getDisplayName(), name), true);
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

	// ---------------------------------------------------------------- knocked out

	public boolean isDowned() {
		return this.entityData.get(DATA_DOWNED) > 0;
	}

	/** Seconds left to revive her, or 0. */
	public int downedSeconds() {
		return this.entityData.get(DATA_DOWNED);
	}

	public static String clock(int seconds) {
		return String.format(java.util.Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
	}

	/** Sets how long she can still be revived; 0 or less puts her on her feet (server side). */
	public void setDownedTicks(int ticks) {
		downedTicks = Math.max(0, ticks);
		this.entityData.set(DATA_DOWNED, (downedTicks + 19) / 20);
		if (downedTicks > 0) {
			this.setInSittingPose(false);
		}
	}

	/**
	 * A companion with an owner is knocked out instead of dying. The void and /kill still end her at once, and so does
	 * the end of the time she can be revived in.
	 */
	@Override
	public void die(DamageSource source) {
		if (this.level() instanceof ServerLevel && !isDowned() && this.getOwnerReference() != null
				&& !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			knockOut();
			return;
		}
		super.die(source);
	}

	private void knockOut() {
		this.setHealth(1.0f);
		this.removeAllEffects();
		this.clearFire();
		this.stopRiding();
		this.ejectPassengers();
		this.getNavigation().stop();
		this.setTarget(null);
		petTicks = 0;
		if (mineGoal != null) {
			mineGoal.release();
		}
		setDownedTicks(DOWNED_TICKS);
		this.setGlowingTag(true); // so that she is found, also behind walls
		tellOwner(Component.translatable("companion.delversrealm.downed", this.getDisplayName(), DOWNED_TICKS / 1200,
				this.getBlockX() + ", " + this.getBlockY() + ", " + this.getBlockZ()).withStyle(ChatFormatting.RED));
	}

	public void revive() {
		setDownedTicks(0);
		this.setGlowingTag(false);
		this.setHealth(this.getMaxHealth() * REVIVE_HEALTH);
		this.clearFire();
		graceTicks = REVIVE_GRACE;
		setMode(getMode()); // sit down again if she was waiting
		if (this.level() instanceof ServerLevel level) {
			level.playSound(null, this.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.4f, 1.4f);
			level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, this.getX(), this.getY() + 0.5, this.getZ(), 30, 0.4, 0.5, 0.4, 0.2);
		}
		tellOwner(Component.translatable("companion.delversrealm.revived", this.getDisplayName()));
	}

	private ServerPlayer onlineOwner() {
		if (this.getOwnerReference() == null || !(this.level() instanceof ServerLevel level)) {
			return null;
		}
		return level.getServer().getPlayerList().getPlayer(this.getOwnerReference().getUUID());
	}

	private void tellOwner(Component message) {
		ServerPlayer owner = onlineOwner();
		if (owner != null) {
			owner.sendSystemMessage(message);
		}
	}

	/** One tick of lying there, waiting for help. */
	private void waitForHelp(ServerLevel level) {
		this.clearFire(); // a burning arrow may have set her alight after she fell
		if (onlineOwner() == null) {
			return; // nobody is lost while their owner is away from the game
		}
		setDownedTicks(downedTicks - 1);
		if (downedTicks == 20 * 60 || downedTicks == 20 * 10) {
			tellOwner(Component.translatable("companion.delversrealm.downed_soon", this.getDisplayName(), downedTicks / 20)
					.withStyle(ChatFormatting.RED));
		} else if (downedTicks == 0) {
			tellOwner(Component.translatable("companion.delversrealm.downed_lost", this.getDisplayName()).withStyle(ChatFormatting.DARK_RED));
			this.kill(level);
		}
	}

	@Override
	protected boolean isImmobile() {
		return isDowned() || super.isImmobile();
	}

	@Override
	public boolean canBeSeenAsEnemy() {
		return !isDowned() && super.canBeSeenAsEnemy();
	}

	@Override
	public boolean isPushable() {
		return !isDowned() && super.isPushable();
	}

	@Override
	public boolean canBeAffected(MobEffectInstance effect) {
		return !isDowned() && super.canBeAffected(effect);
	}

	@Override
	public void heal(float amount) {
		if (!isDowned()) {
			super.heal(amount);
		}
	}

	@Override
	protected EntityDimensions getDefaultDimensions(Pose pose) {
		return isDowned() ? DOWNED_SIZE : super.getDefaultDimensions(pose);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		if (DATA_DOWNED.equals(accessor)) {
			this.refreshDimensions();
		}
		super.onSyncedDataUpdated(accessor);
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
		if (graceTicks > 0) {
			graceTicks--;
		}
		if (this.level() instanceof ServerLevel level && this.isAlive() && isDowned()) {
			waitForHelp(level);
		}
		if (this.level() instanceof ServerLevel level && this.isAlive()) {
			tickPerks(level);
		}
		if (!this.level().isClientSide() && this.isAlive() && !isDowned()) {
			AbyssCrown.encourage(this);
		}
		if (petTicks > 0) {
			petTicks--;
		}
		if (!this.level().isClientSide() && this.isAlive() && this.tickCount % CompanionGear.INTERVAL == 0) {
			if (!isDowned()) {
				CompanionGear.tick(this);
			}
			if (this.getOwner() instanceof Player owner && owner.level() == this.level() && owner.distanceToSqr(this) < 32 * 32) {
				lastNearOwner = this.tickCount;
			}
		}
		if (!this.level().isClientSide() && this.isAlive() && !isDowned() && getJob() == CompanionJob.PRIEST
				&& this.tickCount % getJob().healInterval(getCompanionLevel()) == 0 && getMode() != CompanionMode.MINE) {
			healAllies();
		}
	}

	private void tickPerks(ServerLevel level) {
		if (perkRest > 0) {
			restPerk(perkRest - 1);
		}
		if (blessingRest > 0) {
			blessingRest--;
		}
		if (isDowned()) {
			return;
		}
		if (this.tickCount % CompanionPerks.TAUNT_INTERVAL == 0 && has(CompanionPerk.TAUNT) && getMode() != CompanionMode.STAY) {
			CompanionPerks.taunt(this, level);
		}
		if (this.tickCount % 20 == 0 && has(CompanionPerk.RESURRECTION)) {
			CompanionPerks.resurrect(this, level);
		}
	}

	/**
	 * Heals whichever of the owner, the other companions of the party, or itself is hurt the most; what she has learned
	 * lets her do more for everyone in reach.
	 */
	private void healAllies() {
		ServerLevel level = (ServerLevel) this.level();
		LivingEntity worst = null;
		float worstRatio = 1.0f;
		List<LivingEntity> reached = new ArrayList<>();
		List<LivingEntity> candidates = new ArrayList<>();
		candidates.add(this);
		if (this.getOwner() != null) {
			candidates.add(this.getOwner());
		}
		candidates.addAll(level.getEntitiesOfClass(CompanionEntity.class, this.getBoundingBox().inflate(HEAL_RANGE),
				c -> c != this && c.isAlive() && isPartyMember(c)));
		for (LivingEntity candidate : candidates) {
			if (!candidate.isAlive() || candidate.distanceToSqr(this) > HEAL_RANGE * HEAL_RANGE
					|| candidate instanceof CompanionEntity other && other.isDowned()) {
				continue;
			}
			reached.add(candidate);
			float ratio = candidate.getHealth() / candidate.getMaxHealth();
			if (ratio < worstRatio) {
				worstRatio = ratio;
				worst = candidate;
			}
		}
		boolean helped = false;
		if (has(CompanionPerk.PURIFY)) {
			for (LivingEntity ally : reached) {
				helped |= CompanionPerks.purify(ally);
			}
		}
		float amount = getJob().healAmount(getCompanionLevel());
		boolean blessing = has(CompanionPerk.BLESSING) && blessingRest == 0;
		boolean healed = false;
		for (LivingEntity ally : reached) {
			if (ally != worst && (worst == null || !has(CompanionPerk.CIRCLE))) {
				continue;
			}
			float before = ally.getHealth();
			ally.heal(ally == worst ? amount : amount * CompanionPerks.CIRCLE_SHARE);
			if (ally.getHealth() <= before) {
				continue; // unhurt, or a dungeon's limit on healing is used up
			}
			healed = true;
			level.sendParticles(ParticleTypes.HEART, ally.getX(), ally.getY() + ally.getBbHeight() + 0.2, ally.getZ(), 3, 0.3, 0.2, 0.3, 0.0);
			if (blessing) {
				CompanionPerks.bless(ally);
				blessingRest = CompanionPerks.BLESSING_INTERVAL;
			}
		}
		if (healed) {
			gainXp(1);
		}
		if (healed || helped) {
			showHealing(level);
		}
	}

	void showHealing(ServerLevel level) {
		level.broadcastEntityEvent(this, EVENT_HEAL);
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
		owed.forEach(stack -> this.spawnAtLocation(level, stack));
		owed.clear();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		Entity attacker = source.getEntity();
		if (attacker != null && (attacker == this.getOwner() || isPartyMember(attacker))) {
			return false; // no friendly fire from the owner or other companions of the same party
		}
		if ((isDowned() || graceTicks > 0) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;
		}
		boolean hurt = super.hurtServer(level, source, CompanionPerks.toughen(this, source, amount));
		if (hurt) {
			petTicks = 0;
		}
		return hurt;
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		boolean hit = super.doHurtTarget(level, target);
		if (hit && target instanceof LivingEntity living && has(CompanionPerk.SWEEP)) {
			CompanionPerks.sweep(this, level, living);
		}
		// monsters are counted by CompanionExperience, whoever strikes them down
		if (hit && target instanceof LivingEntity living && !living.isAlive() && !(living instanceof Enemy)) {
			gainXp(1);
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

	boolean isPartyMember(Entity entity) {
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
