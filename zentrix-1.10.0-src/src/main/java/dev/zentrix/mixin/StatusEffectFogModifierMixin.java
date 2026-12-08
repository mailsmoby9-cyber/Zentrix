package dev.zentrix.mixin;

import dev.zentrix.core.Modules;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.render.fog.StatusEffectFogModifier;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(StatusEffectFogModifier.class)
public abstract class StatusEffectFogModifierMixin {
   @Inject(method = "shouldApply(Lnet/minecraft/block/enums/CameraSubmersionType;Lnet/minecraft/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
   private void zentrix$noStatusEffectFog(CameraSubmersionType submersionType, Entity cameraEntity, CallbackInfoReturnable<Boolean> cir) {
      if (Modules.NO_RENDER.on() && Modules.NR_FOG.value) {
         cir.setReturnValue(false);
      }
   }
}
