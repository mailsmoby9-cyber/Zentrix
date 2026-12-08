package dev.zentrix.ui;

import dev.zentrix.core.Modules;
import dev.zentrix.core.UiState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public final class MenuThemeRenderer {
   private static final Dust DUST = new Dust(56, 5914231L, 960.0F, 540.0F);
   private static long lastNs = 0L;
   private static float animTime = 0.0F;
   private static float parallaxX = 0.0F;
   private static float parallaxY = 0.0F;

   private MenuThemeRenderer() {
   }

   public static float stepTime() {
      long now = System.nanoTime();
      float dt = lastNs == 0L ? 0.016F : Math.min(0.05F, Math.max(0.001F, (float)(now - lastNs) / 1.0E9F));
      lastNs = now;
      if (Modules.animsOn()) {
         animTime += dt;
      }

      return dt;
   }

   public static float animTime() {
      return animTime;
   }

   public static void renderBackdrop(DrawContext ctx, int sw, int sh, boolean inWorld) {
      renderBackdrop(ctx, sw, sh, inWorld, sw * 0.5F, sh * 0.5F);
   }

   public static void renderBackdrop(DrawContext ctx, int sw, int sh, boolean inWorld, float mouseX, float mouseY) {
      MinecraftClient mc = MinecraftClient.getInstance();
      float dt = stepTime();
      Theme.sync();
      float targetPx = sw > 0 ? (mouseX / sw - 0.5F) * 28.0F : 0.0F;
      float targetPy = sh > 0 ? (mouseY / sh - 0.5F) * 20.0F : 0.0F;
      if (Modules.animsOn()) {
         parallaxX = Ease.step(parallaxX, targetPx, dt * 5.0F);
         parallaxY = Ease.step(parallaxY, targetPy, dt * 5.0F);
      } else {
         parallaxX = 0.0F;
         parallaxY = 0.0F;
      }

      float prevS = Draw.S;
      Draw.setScale(1.0F);
      Draw.begin(ctx, mc.textRenderer);
      Draw.origin(0.0F, 0.0F);
      Draw.lowFx(!Modules.animsOn());
      boolean light = UiState.light;
      if (inWorld) {
         int top = light ? -1662456846 : -1207301362;
         int bot = light ? -1260592916 : -737210090;
         ctx.fillGradient(0, 0, sw, sh, top, bot);
      } else {
         int top = light ? -1512718 : -16119026;
         int bot = light ? -2564888 : -15526628;
         ctx.fillGradient(0, 0, sw, sh, top, bot);
         int gridCol = Colors.withAlpha(Theme.ACCENT_A, light ? 16 : 11);
         int step = 36;
         float ox = -parallaxX * 0.35F % step;
         float oy = -parallaxY * 0.35F % step;

         for (float gx = ox; gx < sw; gx += step) {
            if (gx >= 0.0F) {
               Draw.fill(gx, 0.0F, 1.0F, sh, gridCol);
            }
         }

         for (float gy = oy; gy < sh; gy += step) {
            if (gy >= 0.0F) {
               Draw.fill(0.0F, gy, sw, 1.0F, gridCol);
            }
         }

         float t = animTime;
         float gx1 = sw * (0.26F + 0.06F * (float)Math.sin(t * 0.34F)) - parallaxX * 0.8F;
         float gy1 = sh * (0.25F + 0.05F * (float)Math.cos(t * 0.26F)) - parallaxY * 0.8F;
         float gx2 = sw * (0.75F + 0.05F * (float)Math.cos(t * 0.3F)) + parallaxX * 0.6F;
         float gy2 = sh * (0.74F + 0.05F * (float)Math.sin(t * 0.22F)) + parallaxY * 0.6F;
         float r1 = Math.max(sw, sh) * 0.36F;
         float r2 = Math.max(sw, sh) * 0.3F;
         int glowA = Colors.withAlpha(Theme.ACCENT_A, light ? 26 : 22);
         int glowB = Colors.withAlpha(Theme.ACCENT_B, light ? 20 : 18);
         Draw.ellipsePx(gx1, gy1, r1, r1 * 0.72F, glowA);
         Draw.ellipsePx(gx2, gy2, r2, r2 * 0.75F, glowB);
         if (Modules.animsOn()) {
            DUST.step(dt, t, sw, sh);
            int baseDust = Theme.ACCENT_A;

            for (int i = 0; i < DUST.n; i++) {
               float a = DUST.alpha(i, sh) * (light ? 0.2F : 0.26F);
               if (!(a < 0.02F)) {
                  float sz = DUST.size(i);
                  int col = Colors.withAlpha(baseDust, Math.round(a * 255.0F));
                  Draw.fill(DUST.x(i) - parallaxX * 0.22F, DUST.y(i) - parallaxY * 0.22F, sz, sz, col);
               }
            }
         }
      }

      Draw.hGrad(0.0F, 0.0F, sw, 1.8F, Colors.withAlpha(Theme.ACCENT_B, light ? 24 : 22), Colors.withAlpha(Theme.ACCENT_A, light ? 68 : 60));
      Draw.setScale(prevS);
   }

   public static void drawVanillaButton(DrawContext ctx, int x, int y, int w, int h, boolean active, float hover, float alpha) {
      MinecraftClient mc = MinecraftClient.getInstance();
      Theme.sync();
      float prevS = Draw.S;
      Draw.setScale(1.0F);
      Draw.begin(ctx, mc.textRenderer);
      Draw.origin(0.0F, 0.0F);
      float prevA = Draw.alpha(alpha * (active ? 1.0F : 0.55F));
      float r = Math.min(4.5F, h * 0.25F);
      int bg = active ? Colors.lerp(Theme.CARD, Theme.CARD_HOVER, hover) : Theme.TRACK;
      int border = active ? Colors.lerp(Theme.CARD_BORDER, Theme.ACCENT_A, hover * 0.72F) : Colors.withAlpha(Theme.CARD_BORDER, 128);
      Theme.box(x, y, w, h, r, 1.25F, border, bg);
      if (active && hover > 0.02F) {
         Draw.fill(x + r, y + 1.2F, Math.max(0.0F, w - r * 2.0F), 0.9F, Colors.withAlpha(Theme.ACCENT_A, Math.round(hover * (UiState.light ? 60 : 82))));
         float barH = (h - 6.0F) * hover;
         Draw.rrect(x + 2.2F, y + (h - barH) * 0.5F, 2.1F, barH, 1.0F, Colors.withAlpha(Theme.ACCENT_A, Math.round(hover * 235.0F)));
      }

      Draw.restore(prevA);
      Draw.setScale(prevS);
   }

   public static void drawVanillaSlider(DrawContext ctx, int x, int y, int w, int h, double value, boolean active, float hover, float alpha, String label) {
      MinecraftClient mc = MinecraftClient.getInstance();
      Theme.sync();
      float prevS = Draw.S;
      Draw.setScale(1.0F);
      Draw.begin(ctx, mc.textRenderer);
      Draw.origin(0.0F, 0.0F);
      float prevA = Draw.alpha(alpha * (active ? 1.0F : 0.55F));
      float r = Math.min(4.5F, h * 0.25F);
      int border = Colors.lerp(Theme.CARD_BORDER, Theme.ACCENT_A, hover * 0.65F);
      Theme.box(x, y, w, h, r, 1.25F, border, Theme.TRACK);
      float frac = Ease.clamp((float)value, 0.0F, 1.0F);
      float innerW = Math.max(0.0F, w - 3.0F);
      float fillW = innerW * frac;
      if (fillW > 2.0F) {
         int fillCol = Colors.withAlpha(Theme.ACCENT_A, UiState.light ? 46 : 42);
         Draw.rrect(x + 1.5F, y + 1.5F, fillW, h - 3.0F, Math.max(2.0F, r - 1.0F), fillCol);
      }

      float knobW = 4.5F;
      float knobH = Math.max(8.0F, h - 5.0F);
      float kx = x + 2.5F + Math.max(0.0F, w - 5.0F - knobW) * frac;
      float ky = y + (h - knobH) * 0.5F;
      Draw.rrect(kx, ky, knobW, knobH, 2.0F, Colors.lerp(Theme.ACCENT_B, Theme.ACCENT_A, 0.55F + hover * 0.45F));
      if (label != null && !label.isEmpty()) {
         String fitted = Draw.fit(label, Math.max(24.0F, w - 14.0F), false);
         int txtCol = active ? Colors.lerp(Theme.TEXT_DIM, Theme.TEXT, hover) : Theme.OFF_TEXT;
         Draw.textCentered(fitted, x + w * 0.5F, y + (h - 9.0F) * 0.5F, txtCol, false);
      }

      Draw.restore(prevA);
      Draw.setScale(prevS);
   }

   public static void drawVanillaTextField(DrawContext ctx, int x, int y, int w, int h, boolean focused, float focusAnim, float alpha) {
      MinecraftClient mc = MinecraftClient.getInstance();
      Theme.sync();
      float prevS = Draw.S;
      Draw.setScale(1.0F);
      Draw.begin(ctx, mc.textRenderer);
      Draw.origin(0.0F, 0.0F);
      float prevA = Draw.alpha(alpha);
      float r = Math.min(4.5F, h * 0.25F);
      int bg = Colors.lerp(Theme.TRACK, Theme.CARD, focusAnim * 0.7F);
      int border = Colors.lerp(Theme.CARD_BORDER, Theme.ACCENT_A, focusAnim * 0.85F);
      Theme.box(x, y, w, h, r, 1.3F, border, bg);
      if (focused && focusAnim > 0.05F) {
         float barW = Math.max(0.0F, (w - r * 2.0F) * focusAnim);
         Draw.fill(x + (w - barW) * 0.5F, y + h - 1.6F, barW, 1.4F, Colors.withAlpha(Theme.ACCENT_A, Math.round(focusAnim * 210.0F)));
      }

      Draw.restore(prevA);
      Draw.setScale(prevS);
   }
}
