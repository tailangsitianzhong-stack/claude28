package com.twist.mixin;

import com.hypergamy.Grey;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** As in the mod; here every way out of a shader has a number. */
@Mixin(ShaderManager.class)
public abstract class GreyShaderMixin {
	@ModifyExpressionValue(method = "loadShader", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/resources/Resource;readAllAsString()Ljava/lang/String;"))
	private static String twist$entity(String source, @Local(argsOnly = true) Identifier location, @Local(argsOnly = true) ShaderType type) {
		if (!location.toString().startsWith("minecraft:shaders/core/entity.")) {
			return source;
		}
		return type == ShaderType.VERTEX ? Grey.vertex(source).replace("flat out float mobGrey;", "layout(location = 8) flat out float mobGrey;")
				: Grey.fragment(source.replace("color *= lightMapColor;", "color *= vec4(mix(lightMapColor.rgb, vec3(dot(lightMapColor.rgb, vec3(0.299, 0.587, 0.114))), mobGrey), lightMapColor.a);"))
				.replace("flat in float mobGrey;", "").replace("#ifndef OIT_ALPHA_ONLY\nlayout(location = 0) out", "layout(location = 8) flat in float mobGrey;\n\n#ifndef OIT_ALPHA_ONLY\nlayout(location = 0) out");
	}
}
