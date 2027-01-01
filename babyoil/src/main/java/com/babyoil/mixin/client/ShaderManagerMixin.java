package com.babyoil.mixin.client;

import com.babyoil.client.Grey;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.shaders.ShaderType;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The shader that draws mobs, and the blocks that grow on some of them, learns to draw in grey. */
@Mixin(ShaderManager.class)
public abstract class ShaderManagerMixin {
	@ModifyExpressionValue(method = "loadShader", at = @At(value = "INVOKE", target = "Ljava/lang/String;join(Ljava/lang/CharSequence;Ljava/lang/Iterable;)Ljava/lang/String;"))
	private static String babyoil$entity(String source, @Local(argsOnly = true) Identifier location, @Local(argsOnly = true) ShaderType type) {
		if (!location.toString().startsWith("minecraft:shaders/core/entity.")) {
			return source;
		}
		return type == ShaderType.VERTEX ? Grey.vertex(source) : Grey.fragment(source);
	}
}
