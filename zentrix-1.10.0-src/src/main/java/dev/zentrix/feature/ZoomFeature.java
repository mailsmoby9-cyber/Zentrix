package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import dev.zentrix.ui.Ease;
import net.minecraft.client.MinecraftClient;

public final class ZoomFeature {
   private static float zoomAnim = 0.0F;
   private static long lastNs = 0L;
   private static float lastWorldFov = 70.0F;
   private static boolean prevSmoothCamera = false;
   private static boolean forcingSmooth = false;

   private ZoomFeature() {
   }

   public static float lastWorldFov() {
      return lastWorldFov;
   }

   public static float applyFov(MinecraftClient mc, float vanillaFov) {
      long now = System.nanoTime();
      float dt = lastNs == 0L ? 0.016F : Math.min(0.05F, Math.max(0.001F, (float)(now - lastNs) / 1.0E9F));
      lastNs = now;
      boolean active = Modules.ZOOM.on() && mc != null && mc.currentScreen == null;
      float target = active ? 1.0F : 0.0F;
      zoomAnim = Modules.animsOn() ? Ease.step(zoomAnim, target, dt * (active ? 13.0F : 11.0F)) : target;
      if (mc != null && mc.options != null) {
         boolean wantSmooth = active && Modules.ZM_SMOOTH.value;
         if (wantSmooth && !forcingSmooth) {
            prevSmoothCamera = mc.options.smoothCameraEnabled;
            mc.options.smoothCameraEnabled = true;
            forcingSmooth = true;
         } else if (!wantSmooth && forcingSmooth) {
            mc.options.smoothCameraEnabled = prevSmoothCamera;
            forcingSmooth = false;
         }
      }

      float outFov = vanillaFov;
      if (zoomAnim > 0.004F) {
         float e = Ease.outExpo(zoomAnim);
         float targetFov = Math.min(vanillaFov, Modules.ZM_FOV.value);
         outFov = Ease.lerp(vanillaFov, targetFov, e);
      }

      lastWorldFov = outFov;
      return outFov;
   }
}
