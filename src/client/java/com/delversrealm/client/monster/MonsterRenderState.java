package com.delversrealm.client.monster;

import com.delversrealm.enemy.DungeonMonster;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class MonsterRenderState extends LivingEntityRenderState {
	/** The action last started (null: none) and the ticks since. */
	public DungeonMonster.Action action;
	public float actionTime;
	/** Ticks since the last hit taken; negative when there is none to show. */
	public float hurtTime = -1;
}
