package dev.zentrix.mixin;

import dev.zentrix.feature.FreeCamFeature;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends Input {
   @Inject(method = "tick()V", at = @At("TAIL"))
   private void zentrix$lockInputOnFreeCam(CallbackInfo ci) {
      if (FreeCamFeature.isActive()) {
         this.playerInput = PlayerInput.DEFAULT;
         this.movementVector = Vec2f.ZERO;
      }
   }
}
