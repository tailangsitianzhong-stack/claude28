package com.delversrealm.client.monster;

import com.delversrealm.enemy.DungeonMonster;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.phys.Vec3;

public class MonsterRenderState extends LivingEntityRenderState {
	/** Whether it is one from the harder form of its dungeon that has a look of its own there. */
	public boolean infused;
	/** Whether it is the gaoler king after he has outgrown his room: only his head is drawn. */
	public boolean grown;
	/** Where a line of light or chains end, seen from where they begin; null if there are none. */
	public Vec3 line;
	/** What the void king looks at while a beam comes out of his eye, seen from where he stands; otherwise null. */
	public Vec3 gaze;
	/** For chains: where each of them starts (right, up, behind) and how far to the side of the line it ends. */
	public float[][] chains;
	/** How wide that line is, and how clearly it is seen, from 0 to 1. */
	public float lineWidth;
	public float lineShines;
	/** Which wing of the archbishop shines: 0 to 3, 4 for none, -1 for all; and the way of the light from each of them, or null. */
	public int wing = -1;
	public Vec3[][] rays;
	/** From when to when they burn, in ticks of his action. */
	public float raysFrom;
	public float raysTo;
	/** How much of the shroud of the light eater is there, and how large the light in his belly is, both from 0 to 1. */
	public float shroud = 1;
	public float belly = 1;
	/** Ticks over which it is blended into an action and out of it again. */
	public float blendIn = 2;
	public float blendOut = 3;
	/** The action last started (null: none) and the ticks since. */
	public DungeonMonster.Action action;
	public float actionTime;
	/** Ticks since the last hit taken; negative when there is none to show. */
	public float hurtTime = -1;
	/** Ticks since it died, if it has an animation of its own for that; otherwise negative. */
	public float dyingTime = -1;
	/** How brightly it shines, from 0 to 1. */
	public float glow = 1;
	/** How much of a shadow it throws, from 0 to 1. */
	public float shadow = 1;
	/** How much of the barrier around it is to be seen, from 0 to 1, how large that is and its colour. */
	public float ward;
	public float wardSize = 1;
	public int wardColour;
}
