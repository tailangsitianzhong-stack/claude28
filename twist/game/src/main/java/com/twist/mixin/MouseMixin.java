package com.twist.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MouseHandler.class)
public interface MouseMixin {
	@Accessor("xpos")
	void twist$x(double x);

	@Accessor("ypos")
	void twist$y(double y);
}
