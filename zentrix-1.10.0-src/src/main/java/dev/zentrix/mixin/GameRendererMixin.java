package dev.zentrix.mixin;

import dev.zentrix.core.Modules;
import dev.zentrix.feature.ZoomFeature;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
   @Unique
   private ClientPlayerEntity zentrix$nauseaPlayer;
   @Unique
   private float zentrix$savedNauseaIntensity;
   @Unique
   private float zentrix$savedLastNauseaIntensity;

   @Shadow
   public abstract float getFarPlaneDistance();

   @Inject(method = "getBasicProjectionMatrix(F)Lorg/joml/Matrix4f;", at = @At("HEAD"), cancellable = true)
   private void zentrix$aspectRatio(float fovDegrees, CallbackInfoReturnable<Matrix4f> cir) {
      if (Modules.ASPECT_RATIO.on()) {
         float aspect = Math.max(0.5F, Math.min(3.0F, Modules.AR_RATIO.value));
         Matrix4f mat = new Matrix4f().perspective(fovDegrees * (float) (Math.PI / 180.0), aspect, 0.05F, this.getFarPlaneDistance());
         cir.setReturnValue(mat);
      }
   }

   @Inject(method = "tiltViewWhenHurt(Lnet/minecraft/client/util/math/MatrixStack;F)V", at = @At("HEAD"), cancellable = true)
   private void zentrix$skipHurtTilt(MatrixStack matrices, float tickProgress, CallbackInfo ci) {
      if (Modules.NO_RENDER.on() && Modules.NR_HURT_CAM.value) {
         ci.cancel();
      }
   }

   @Inject(method = "bobView(Lnet/minecraft/client/util/math/MatrixStack;F)V", at = @At("HEAD"), cancellable = true)
   private void zentrix$skipViewBobbing(MatrixStack matrices, float tickProgress, CallbackInfo ci) {
      if (Modules.NO_RENDER.on() && Modules.NR_VIEW_BOB.value) {
         ci.cancel();
      }
   }

   @Inject(method = "getFov(Lnet/minecraft/client/render/Camera;FZ)F", at = @At("RETURN"), cancellable = true)
   private void zentrix$applyZoomFov(Camera camera, float tickProgress, boolean changingFov, CallbackInfoReturnable<Float> cir) {
      if (changingFov) {
         float out = ZoomFeature.applyFov(MinecraftClient.getInstance(), (Float)cir.getReturnValue());
         if (out != (Float)cir.getReturnValue()) {
            cir.setReturnValue(out);
         }
      }
   }

   @Inject(method = "render(Lnet/minecraft/client/render/RenderTickCounter;Z)V", at = @At("HEAD"))
   private void zentrix$zeroNauseaBegin(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
      if (Modules.NO_RENDER.on() && Modules.NR_NAUSEA.value) {
         ClientPlayerEntity player = MinecraftClient.getInstance().player;
         if (player != null) {
            this.zentrix$nauseaPlayer = player;
            this.zentrix$savedNauseaIntensity = player.nauseaIntensity;
            this.zentrix$savedLastNauseaIntensity = player.lastNauseaIntensity;
            player.nauseaIntensity = 0.0F;
            player.lastNauseaIntensity = 0.0F;
         }
      }
   }

   @Inject(method = "render(Lnet/minecraft/client/render/RenderTickCounter;Z)V", at = @At("RETURN"))
   private void zentrix$restoreNauseaEnd(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
      ClientPlayerEntity player = this.zentrix$nauseaPlayer;
      if (player != null) {
         player.nauseaIntensity = this.zentrix$savedNauseaIntensity;
         player.lastNauseaIntensity = this.zentrix$savedLastNauseaIntensity;
         this.zentrix$nauseaPlayer = null;
      }
   }
}
