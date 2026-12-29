package com.chaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.phys.Vec3;

/** Something the game does not have: drawn as it is at that very moment, so it moves at sixty pictures a second and not at twenty ticks. */
public interface Prop {
	/** The poses begin in the camera; places in the world are drawn less the eye. */
	void submit(PoseStack poses, SubmitNodeCollector nodes, Vec3 eye, float seconds);
}
