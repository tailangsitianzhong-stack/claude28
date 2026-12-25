package com.delversrealm.client.monster;

import com.delversrealm.enemy.DungeonMonster;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class MonsterRenderState extends LivingEntityRenderState {
	/** Whether it is one of a sunlit dungeon that has a look of its own there. */
	public boolean sunlit;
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
