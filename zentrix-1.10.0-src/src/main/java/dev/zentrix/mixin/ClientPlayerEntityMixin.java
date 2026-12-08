package dev.zentrix.mixin;

import dev.zentrix.core.Modules;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerEntityMixin {
   @Inject(method = "getActiveItemSpeedMultiplier()F", at = @At("RETURN"), cancellable = true)
   private void zentrix$noSlowItemSpeed(CallbackInfoReturnable<Float> cir) {
      if (Modules.NO_SLOW.on()) {
         float mult = Math.max(0.2F, Math.min(1.0F, Modules.NS_SPEED.value * 0.01F));
         if (mult > (Float)cir.getReturnValue()) {
            cir.setReturnValue(mult);
         }
      }
   }
}
