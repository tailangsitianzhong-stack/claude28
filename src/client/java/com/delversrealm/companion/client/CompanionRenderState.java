package com.delversrealm.companion.client;

import com.delversrealm.companion.CompanionMotion;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;

public class CompanionRenderState extends ArmedEntityRenderState {
	public int job;
	public boolean eyesClosed;
	/** Knocked out: she lies on her back. */
	public boolean downed;
	/** Weight (0 to 1) and running time in ticks of every {@link CompanionMotion.Move}. */
	public final float[] weight = new float[CompanionMotion.Move.values().length];
	public final float[] time = new float[CompanionMotion.Move.values().length];
}
