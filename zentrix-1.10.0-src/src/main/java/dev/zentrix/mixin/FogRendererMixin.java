package dev.zentrix.mixin;

import dev.zentrix.core.Modules;
import dev.zentrix.feature.AmbienceFeature;
import dev.zentrix.feature.CustomSkyFeature;
import dev.zentrix.feature.PanicFeature;
import net.minecraft.client.MinecraftClient;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(targets = "net/minecraft/client/render/fog/FogRenderer")
public abstract class FogRendererMixin {
   private static boolean noFogActive() {
      return !PanicFeature.isActive() && Modules.NO_RENDER.on() && Modules.NR_FOG.value;
   }

   @ModifyVariable(method = "applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V", at = @At("HEAD"), ordinal = 0, argsOnly = true)
   private Vector4f zentrix$customSkyFogColor(Vector4f color) {
      Vector4f tinted = CustomSkyFeature.active() ? CustomSkyFeature.tintFogColor(color) : color;
      // дальность до камеры: без неё туман одинаково красил и ближний план, и вид на горизонт
      MinecraftClient mc = MinecraftClient.getInstance();
      float dist = mc != null && mc.gameRenderer != null && mc.gameRenderer.getCamera() != null
         ? (float)mc.gameRenderer.getCamera().getCameraPos().length()
         : 0.0F;
      return AmbienceFeature.tintFog(tinted, dist);
   }

   @ModifyVariable(method = "applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V", at = @At("HEAD"), ordinal = 0, argsOnly = true)
   private float zentrix$environmentalStart(float value) {
      return noFogActive() ? 1.0E8F : value;
   }

   @ModifyVariable(method = "applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V", at = @At("HEAD"), ordinal = 1, argsOnly = true)
   private float zentrix$environmentalEnd(float value) {
      return noFogActive() ? 2.0E8F : value;
   }

   @ModifyVariable(method = "applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V", at = @At("HEAD"), ordinal = 2, argsOnly = true)
   private float zentrix$renderDistanceStart(float value) {
      return noFogActive() ? 1.0E8F : value;
   }

   @ModifyVariable(method = "applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V", at = @At("HEAD"), ordinal = 3, argsOnly = true)
   private float zentrix$renderDistanceEnd(float value) {
      return noFogActive() ? 2.0E8F : value;
   }

   @ModifyVariable(method = "applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V", at = @At("HEAD"), ordinal = 4, argsOnly = true)
   private float zentrix$skyEnd(float value) {
      return noFogActive() ? 2.0E8F : value;
   }

   @ModifyVariable(method = "applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V", at = @At("HEAD"), ordinal = 5, argsOnly = true)
   private float zentrix$cloudEnd(float value) {
      return noFogActive() ? 2.0E8F : value;
   }
}
