package dev.zentrix.mixin;

import dev.zentrix.core.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LightmapTextureManager.class)
public abstract class LightmapTextureManagerMixin {
   @Shadow
   @Final
   private MinecraftClient client;

   // ordinal = 2: в update(F)V три вызова getValue() подряд (HideLightningFlashes,
   // DarknessEffectScale, Gamma). Без ordinal хук цеплялся к первому попавшемуся,
   // и Fullbright мог вернуть Double туда, где ждут Boolean.
   @Redirect(
      method = "update(F)V",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/SimpleOption;getValue()Ljava/lang/Object;", ordinal = 2)
   )
   private Object zentrix$fullbrightGamma(SimpleOption<?> option) {
      return Modules.FULLBRIGHT.on() && option == this.client.options.getGamma() ? (double)Modules.FB_GAMMA.value : option.getValue();
   }

   @Inject(method = "getDarkness(Lnet/minecraft/entity/LivingEntity;FF)F", at = @At("HEAD"), cancellable = true)
   private void zentrix$noDarknessPulse(LivingEntity entity, float factor, float tickProgress, CallbackInfoReturnable<Float> cir) {
      if (Modules.NO_RENDER.on() && Modules.NR_DARKNESS.value) {
         cir.setReturnValue(0.0F);
      }
   }
}
