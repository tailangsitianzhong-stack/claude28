package com.delversrealm.client.monster;

import com.delversrealm.DelversRealm;
import com.delversrealm.client.RealmGeometry;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.WardedBoss;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/** Draws a monster with the model and texture of its name. */
public class MonsterRenderer<E extends DungeonMonster> extends MobRenderer<E, MonsterRenderState, MonsterModel> {
	/** Those whose ball or censer hangs on a chain from the ground: blended for long, it would be seen to leave the chain. */
	private static final Set<String> CHAINED = Set.of("gaol_brute", "censer_canon");

	private final Identifier texture;
	private final String name;
	/** How far wings, swords and effects reach beyond the hitbox, in blocks. */
	private final double overhang;
	/** How large the model is drawn. */
	private final float size;
	/** Where the origin of the model lies: so far behind the middle of the hitbox and above its bottom. */
	private float back;
	private float up;
	/** Draws it in the harder form of its dungeon, if it looks different there. */
	private MonsterRenderer<E> infused;

	public MonsterRenderer(EntityRendererProvider.Context context, String name, float shadow, double overhang) {
		this(context, name, shadow, overhang, 1.0f);
	}

	public MonsterRenderer(EntityRendererProvider.Context context, String name, float shadow, double overhang, float size) {
		this(context, name, RealmGeometry.monster(name), shadow, overhang, size);
		Identifier glow = DelversRealm.id("textures/entity/monster/" + name + "_glow.png");
		if (Minecraft.getInstance().getResourceManager().getResource(glow).isPresent()) {
			// eyes, crystals and embers that shine in the dark
			if (this.getModel().glowChanges()) {
				glow(glow, new MonsterModel(RealmGeometry.monster(name), MonsterModel.Show.MONSTER), state -> state.glow);
				glow(glow, new MonsterModel(RealmGeometry.monster(name), MonsterModel.Show.EFFECTS), state -> 1.0f);
			} else {
				glow(glow, this.getModel(), state -> 1.0f);
			}
		}
	}

	/** A monster of the open realms or of the castle: many cubes, and many of its kind. */
	public static <E extends DungeonMonster> MonsterRenderer<E> wild(EntityRendererProvider.Context context, String name, float shadow, double overhang, float size) {
		MonsterRenderer<E> renderer = new MonsterRenderer<>(context, name, RealmGeometry.wildMonster(name, false), shadow, overhang, size);
		renderer.glow(DelversRealm.id("textures/entity/monster/" + name + "_glow.png"), new MonsterModel(RealmGeometry.wildMonster(name, true)), state -> 1.0f);
		String infused = RealmGeometry.infused(name);
		if (infused != null) {
			renderer.infused = wild(context, infused, shadow, overhang, size);
		}
		return renderer;
	}

	/** What draws it in the harder form of its dungeon; null if it looks the same there. */
	protected void infused(@Nullable MonsterRenderer<E> renderer) {
		infused = renderer;
	}

	/** Whether another renderer has drawn all of this already. */
	protected boolean isInfused(MonsterRenderState state) {
		return infused != null && state.infused;
	}

	/** For a part of something larger, whose model does not begin in the middle of its hitbox. */
	public MonsterRenderer<E> from(double back, double up) {
		this.back = (float) back;
		this.up = (float) up;
		if (infused != null) {
			infused.from(back, up);
		}
		return this;
	}

	protected MonsterRenderer(EntityRendererProvider.Context context, String name, RealmGeometry geometry, float shadow, double overhang, float size) {
		this(context, name, new MonsterModel(geometry), shadow, overhang, size);
	}

	protected MonsterRenderer(EntityRendererProvider.Context context, String name, MonsterModel model, float shadow, double overhang, float size) {
		super(context, model, shadow);
		this.size = size;
		this.name = RealmGeometry.plain(name);
		this.texture = DelversRealm.id("textures/entity/monster/" + name + ".png");
		this.overhang = overhang;
	}

	protected void glow(Identifier texture, MonsterModel model, ToDoubleFunction<MonsterRenderState> brightness) {
		this.addLayer(new LivingEntityEmissiveLayer<>(this, state -> texture, (state, age) -> state.isInvisible ? 0.0f : (float) brightness.applyAsDouble(state), model,
				RenderTypes::entityTranslucentEmissive, false));
	}

	@Override
	protected void scale(MonsterRenderState state, PoseStack poseStack) {
		poseStack.translate(0.0f, -up, back);
		poseStack.scale(size, size, size);
	}

	@Override
	public MonsterRenderState createRenderState() {
		return new MonsterRenderState();
	}

	@Override
	public void extractRenderState(E entity, MonsterRenderState state, float partialTick) {
		if (infused != null && entity.isInfused()) {
			infused.extractRenderState(entity, state, partialTick);
			state.infused = true;
			return;
		}
		state.infused = false;
		super.extractRenderState(entity, state, partialTick);
		state.action = entity.shownAction();
		state.actionTime = entity.shownActionTicks(partialTick);
		// the marchioness turns all the way around as she cuts: blended, she would turn back again
		boolean spins = state.action == DungeonMonster.Action.SWING && name.equals("mirror_marchioness");
		state.blendIn = spins || CHAINED.contains(name) ? 1.0f : 2.0f;
		state.blendOut = spins || CHAINED.contains(name) ? 1.0f : 3.0f;
		state.hurtTime = entity.hurtTime > 0 ? entity.hurtDuration - entity.hurtTime + partialTick : -1;
		state.dyingTime = -1;
		if (state.deathTime > 0 && this.getModel().hasDeath()) {
			// neither tipped over nor red all the time
			state.dyingTime = state.deathTime;
			state.deathTime = 0;
			state.hasRedOverlay = entity.hurtTime > 0;
		}
		this.getModel().light(state);
		if (entity instanceof WardedBoss boss) {
			WardView.extract(boss, state);
		}
		LineView.extract(entity, state, partialTick);
	}

	@Override
	public void submit(MonsterRenderState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		if (isInfused(state)) {
			infused.submit(state, poses, collector, camera);
			return;
		}
		super.submit(state, poses, collector, camera);
		if (state.ward > 0) {
			WardView.submit(state, poses, collector);
		}
		if (state.line != null) {
			LineView.submit(state, poses, collector);
		}
	}

	/** Where the light goes out, the stone and the armour are dull as well. */
	@Override
	protected int getModelTint(MonsterRenderState state) {
		return state.glow >= 1 ? -1 : ARGB.gray(0.65f + 0.35f * state.glow);
	}

	@Override
	protected float getShadowStrength(MonsterRenderState state) {
		return super.getShadowStrength(state) * state.shadow;
	}

	@Override
	protected AABB getBoundingBoxForCulling(E entity) {
		return super.getBoundingBoxForCulling(entity).inflate(overhang);
	}

	@Override
	public Identifier getTextureLocation(MonsterRenderState state) {
		return texture;
	}
}
