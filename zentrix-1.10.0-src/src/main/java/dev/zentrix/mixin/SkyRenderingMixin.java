package dev.zentrix.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zentrix.feature.AmbienceFeature;
import net.minecraft.client.render.SkyRendering;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeInterpolator;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.MoonPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRendering.class)
public abstract class SkyRenderingMixin {
   @ModifyVariable(method = "renderTopSky", at = @At("HEAD"), argsOnly = true, ordinal = 0)
   private int zentrix$ambienceSky(int color) {
      return AmbienceFeature.tintSkyColor(color);
   }

   @ModifyVariable(method = "renderGlowingSky", at = @At("HEAD"), argsOnly = true, ordinal = 0)
   private int zentrix$ambienceSunset(int color) {
      return AmbienceFeature.tintSunsetColor(color);
   }

   @Redirect(
      method = "updateRenderState",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/attribute/EnvironmentAttributeInterpolator;get(Lnet/minecraft/world/attribute/EnvironmentAttribute;F)Ljava/lang/Object;"
      )
   )
   private Object zentrix$ambienceStarBrightness(EnvironmentAttributeInterpolator interpolator, EnvironmentAttribute<?> attribute, float progress) {
      Object value = interpolator.get(attribute, progress);
      if (attribute == EnvironmentAttributes.STAR_BRIGHTNESS_VISUAL && value instanceof Float f) {
         return AmbienceFeature.starBrightness(f);
      }

      return value;
   }

   @Inject(
      method = "renderSun",
      at = @At(value = "INVOKE", target = "Lorg/joml/Matrix4fStack;scale(FFF)Lorg/joml/Matrix4f;", shift = At.Shift.AFTER)
   )
   private void zentrix$ambienceSunScale(float rainGradient, MatrixStack matrices, CallbackInfo ci) {
      float s = AmbienceFeature.celestialScale();
      if (s != 1.0F) {
         RenderSystem.getModelViewStack().scale(s, 1.0F, s);
      }
   }

   @Inject(
      method = "renderMoon",
      at = @At(value = "INVOKE", target = "Lorg/joml/Matrix4fStack;scale(FFF)Lorg/joml/Matrix4f;", shift = At.Shift.AFTER)
   )
   private void zentrix$ambienceMoonScale(MoonPhase phase, float rainGradient, MatrixStack matrices, CallbackInfo ci) {
      float s = AmbienceFeature.celestialScale();
      if (s != 1.0F) {
         RenderSystem.getModelViewStack().scale(s, 1.0F, s);
      }
   }
}
