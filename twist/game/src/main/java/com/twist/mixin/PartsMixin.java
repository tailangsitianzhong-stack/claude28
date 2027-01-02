package com.twist.mixin;

import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** So that a leg can get a knee. */
@Mixin(ModelPart.class)
public interface PartsMixin {
	@Accessor("children")
	Map<String, ModelPart> twist$children();
}
