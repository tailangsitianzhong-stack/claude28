package com.doubletake.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.SheepRenderState;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.client.renderer.entity.state.ZombieVillagerRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerType;
import net.minecraft.world.phys.Vec3;

/** One of the game's own creatures, and the game itself draws it. */
final class Mob implements Role {
	private final Way way;
	private final Supplier<LivingEntityRenderState> kind;
	private final float from;
	private final float to;
	/** When it is hit. */
	private final double[] hurt;
	private final float age;

	private Mob(Way way, Supplier<LivingEntityRenderState> kind, double from, double to, float age, double... hurt) {
		this.way = way;
		this.kind = kind;
		this.from = (float) from;
		this.to = (float) to;
		this.hurt = hurt;
		this.age = age;
	}

	private static VillagerData data(ResourceKey<VillagerProfession> job) {
		return new VillagerData(BuiltInRegistries.VILLAGER_TYPE.getOrThrow(VillagerType.PLAINS), BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(job), 1);
	}

	static Mob villager(Way way, ResourceKey<VillagerProfession> job, double to, double... hurt) {
		return new Mob(way, () -> {
			VillagerRenderState state = new VillagerRenderState();
			state.entityType = EntityType.VILLAGER;
			state.villagerData = data(job);
			return state;
		}, 0, to, 0, hurt);
	}

	static Mob sheep(Way way) {
		return new Mob(way, () -> {
			SheepRenderState state = new SheepRenderState();
			state.entityType = EntityType.SHEEP;
			return state;
		}, 0, 99, 0);
	}

	static Mob zombie(Way way, float age) {
		return new Mob(way, () -> {
			ZombieRenderState state = new ZombieRenderState();
			state.entityType = EntityType.ZOMBIE;
			return state;
		}, 0, 99, age);
	}

	/** What becomes of a villager. */
	static Mob turned(Way way, ResourceKey<VillagerProfession> job, double from) {
		return new Mob(way, () -> {
			ZombieVillagerRenderState state = new ZombieVillagerRenderState();
			state.entityType = EntityType.ZOMBIE_VILLAGER;
			state.villagerData = data(job);
			return state;
		}, from, 99, 40);
	}

	@Override
	public Vec3 at(float t) {
		return t < from || t >= to ? null : way.at(t).at();
	}

	@Override
	public float shadow() {
		return 0.5f;
	}

	@Override
	public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
		Way.Now now = way.at(t);
		LivingEntityRenderState state = kind.get();
		state.lightCoords = light;
		state.ageInTicks = t * 20 + 300 + age;
		state.bodyRot = now.body();
		state.yRot = Mth.wrapDegrees(now.head() - now.body());
		state.xRot = now.pitch();
		state.walkAnimationPos = now.legs();
		state.walkAnimationSpeed = now.brisk();
		for (double when : hurt) {
			state.hasRedOverlay |= t >= when && t < when + 0.5;
		}
		Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(state).submit(state, poses, nodes, camera);
	}
}
