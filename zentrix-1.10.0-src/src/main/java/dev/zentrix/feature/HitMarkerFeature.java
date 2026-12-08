package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import dev.zentrix.ui.Colors;
import dev.zentrix.ui.Draw;
import dev.zentrix.ui.Ease;
import dev.zentrix.ui.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/**
 * Crisp diagonal 2D crosshair hitmarker on confirmed combat hits.
 */
public final class HitMarkerFeature {
   private static long lastHitNs = 0L;
   private static boolean lastCrit = false;

   private HitMarkerFeature() {
   }

   public static void onHit(boolean critical) {
      if (PanicFeature.isActive() || !Modules.HIT_MARKER.on()) {
         return;
      }

      lastHitNs = System.nanoTime();
      lastCrit = critical;
   }

   public static void render(DrawContext ctx, int sw, int sh) {
      if (PanicFeature.isActive() || !Modules.HIT_MARKER.on() || lastHitNs == 0L) {
         return;
      }

      long durNs = (long)(Math.max(0.1F, Modules.HM_DURATION.value) * 1.0E9F);
      long elapsed = System.nanoTime() - lastHitNs;
      if (elapsed < 0L || elapsed >= durNs) {
         lastHitNs = 0L;
         return;
      }

      float t = (float)elapsed / (float)durNs;
      float alpha = 1.0F - (t * t * t);
      float pop = 1.0F + (1.0F - Ease.outExpo(Math.min(1.0F, t * 2.8F))) * 0.45F;
      float len = Modules.HM_SIZE.value * pop;
      float gap = 2.6F + t * 2.2F;
      float cx = sw * 0.5F;
      float cy = sh * 0.5F;

      int baseCol = lastCrit ? Theme.ACCENT_A : 0xFFFFFFFF;
      int col = Colors.withAlpha(baseCol, Math.round(alpha * 235.0F));
      int shadow = Colors.withAlpha(0xFF000000, Math.round(alpha * 130.0F));

      float prevS = Draw.S;
      Draw.setScale(1.0F);
      // Draw 4 crisp diagonal ticks (top-left, top-right, bottom-left, bottom-right)
      drawDiag(cx, cy, -1.0F, -1.0F, gap, len, shadow, col);
      drawDiag(cx, cy, 1.0F, -1.0F, gap, len, shadow, col);
      drawDiag(cx, cy, -1.0F, 1.0F, gap, len, shadow, col);
      drawDiag(cx, cy, 1.0F, 1.0F, gap, len, shadow, col);
      Draw.setScale(prevS);
   }

   private static void drawDiag(float cx, float cy, float dx, float dy, float gap, float len, int shadow, int col) {
      int steps = Math.max(3, Math.round(len * 1.6F));
      for (int i = 0; i <= steps; i++) {
         float d = gap + (len * i) / steps;
         float px = cx + dx * d;
         float py = cy + dy * d;
         Draw.fill(px - 0.85F, py - 0.85F, 2.2F, 2.2F, shadow);
         Draw.fill(px - 0.55F, py - 0.55F, 1.4F, 1.4F, col);
      }
   }
}
