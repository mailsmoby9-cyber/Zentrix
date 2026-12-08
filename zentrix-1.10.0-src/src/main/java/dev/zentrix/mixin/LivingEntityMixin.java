package dev.zentrix.mixin;

import dev.zentrix.core.Modules;
import dev.zentrix.feature.PanicFeature;
import dev.zentrix.feature.SwingAnimationsFeature;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
   @Shadow
   private int jumpingCooldown;

   @Inject(method = "tickMovement()V", at = @At("HEAD"))
   private void zentrix$noJumpDelay(CallbackInfo ci) {
      if (!PanicFeature.isActive() && Modules.NO_JUMP_DELAY.on()) {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc != null && (Object)this == mc.player) {
            this.jumpingCooldown = 0;
         }
      }
   }

   @Inject(method = "getStepHeight()F", at = @At("RETURN"), cancellable = true)
   private void zentrix$stepHeight(CallbackInfoReturnable<Float> cir) {
      if (!PanicFeature.isActive() && Modules.STEP.on()) {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc != null && (Object)this == mc.player && !mc.player.isSneaking()) {
            float want = Modules.STEP_HEIGHT.value;
            if (want > (Float)cir.getReturnValue()) {
               cir.setReturnValue(want);
            }
         }
      }
   }

   @Inject(method = "getJumpVelocity()F", at = @At("RETURN"), cancellable = true)
   private void zentrix$highJump(CallbackInfoReturnable<Float> cir) {
      if (!PanicFeature.isActive() && Modules.HIGH_JUMP.on()) {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc != null && (Object)this == mc.player) {
            cir.setReturnValue((Float)cir.getReturnValue() * Modules.HJ_MULT.value);
         }
      }
   }

   @Inject(method = "getHandSwingDuration()I", at = @At("RETURN"), cancellable = true)
   private void zentrix$swingSpeed(CallbackInfoReturnable<Integer> cir) {
      if (SwingAnimationsFeature.isActive()) {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc != null && (Object)this == mc.player) {
            cir.setReturnValue(SwingAnimationsFeature.adjustSwingDuration((Integer)cir.getReturnValue()));
         }
      }
   }
}
