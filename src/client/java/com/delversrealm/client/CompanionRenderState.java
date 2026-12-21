package com.delversrealm.client;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

public class CompanionRenderState extends HumanoidRenderState {
	public int skin;
	public int job;
	/** The warrior's shield is shown while her off hand is free. */
	public boolean showShield;
}
