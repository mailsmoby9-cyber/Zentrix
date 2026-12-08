package dev.zentrix.mixin;

import dev.zentrix.core.Modules;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net/minecraft/client/gui/hud/InGameHud$HeartType")
public abstract class HeartTypeMixin {
   @Inject(
      method = "fromPlayerState(Lnet/minecraft/entity/player/PlayerEntity;)Lnet/minecraft/client/gui/hud/InGameHud$HeartType;",
      at = @At("RETURN"),
      cancellable = true
   )
   private static void zentrix$noWitherHearts(PlayerEntity player, CallbackInfoReturnable cir) {
      if (Modules.NO_RENDER.on() && Modules.NR_WITHER_HEARTS.value) {
         if (cir.getReturnValue() instanceof Enum<?> e && "WITHERED".equals(e.name())) {
            cir.setReturnValue(Enum.valueOf(e.getDeclaringClass(), "NORMAL"));
         }
      }
   }
}
