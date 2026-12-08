package dev.zentrix.mixin;

import dev.zentrix.core.Modules;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(World.class)
public abstract class WorldMixin {
   @Inject(method = "getRainGradient(F)F", at = @At("HEAD"), cancellable = true)
   private void zentrix$weatherRain(float tickProgress, CallbackInfoReturnable<Float> cir) {
      if ((Object)this instanceof ClientWorld) {
         if (Modules.NO_RENDER.on() && Modules.NR_WEATHER.value) {
            cir.setReturnValue(0.0F);
         } else {
            if (Modules.WEATHER_CONTROL.on()) {
               int mode = Modules.WC_MODE.index;
               cir.setReturnValue(mode == 0 ? 0.0F : 1.0F);
            }
         }
      }
   }

   @Inject(method = "getThunderGradient(F)F", at = @At("HEAD"), cancellable = true)
   private void zentrix$weatherThunder(float tickProgress, CallbackInfoReturnable<Float> cir) {
      if ((Object)this instanceof ClientWorld) {
         if (Modules.NO_RENDER.on() && Modules.NR_WEATHER.value) {
            cir.setReturnValue(0.0F);
         } else {
            if (Modules.WEATHER_CONTROL.on()) {
               int mode = Modules.WC_MODE.index;
               cir.setReturnValue(mode == 2 ? 1.0F : 0.0F);
            }
         }
      }
   }
}
