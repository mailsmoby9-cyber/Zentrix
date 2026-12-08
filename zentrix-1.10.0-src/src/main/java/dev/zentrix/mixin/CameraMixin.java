package dev.zentrix.mixin;

import dev.zentrix.core.Modules;
import dev.zentrix.feature.FreeCamFeature;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin {
   @Shadow
   protected abstract void setPos(double var1, double var3, double var5);

   @Shadow
   protected abstract void setRotation(float var1, float var2);

   @Inject(method = "update(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;ZZF)V", at = @At("TAIL"))
   private void zentrix$applyFreeCam(World area, Entity focusedEntity, boolean thirdPerson, boolean inverseView, float tickProgress, CallbackInfo ci) {
      if (FreeCamFeature.isActive()) {
         this.setRotation(FreeCamFeature.yaw(), FreeCamFeature.pitch());
         this.setPos(FreeCamFeature.lerpedX(tickProgress), FreeCamFeature.lerpedY(tickProgress), FreeCamFeature.lerpedZ(tickProgress));
      }
   }

   @Inject(method = "clipToSpace(F)F", at = @At("HEAD"), cancellable = true)
   private void zentrix$cameraClip(float desiredCameraDistance, CallbackInfoReturnable<Float> cir) {
      if (Modules.CAMERA_CLIP.on()) {
         if (Modules.CC_NO_CLIP.value) {
            cir.setReturnValue(Modules.CC_DIST.value);
         }
      }
   }
}
