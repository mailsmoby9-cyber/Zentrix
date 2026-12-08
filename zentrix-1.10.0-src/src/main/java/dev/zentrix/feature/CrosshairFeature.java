package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import dev.zentrix.ui.Colors;
import dev.zentrix.ui.Draw;
import dev.zentrix.ui.Ease;
import dev.zentrix.ui.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.MathHelper;

public final class CrosshairFeature {
   private static float spreadAnim = 0.0F;
   private static float targetAnim = 0.0F;
   private static long lastNs = 0L;

   private CrosshairFeature() {
   }

   public static void render(DrawContext ctx) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player != null && mc.world != null && !mc.options.hudHidden) {
         if (mc.options.getPerspective().isFirstPerson()) {
            long now = System.nanoTime();
            float dt = lastNs == 0L ? 0.016F : Math.min(0.05F, Math.max(0.001F, (float)(now - lastNs) / 1.0E9F));
            lastNs = now;
            boolean onEntity = mc.crosshairTarget instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity liv && liv.isAlive();
            targetAnim = Ease.step(targetAnim, onEntity ? 1.0F : 0.0F, dt * 16.0F);
            float dynTarget = 0.0F;
            if (Modules.XH_DYNAMIC.value) {
               double speed = Math.hypot(mc.player.getVelocity().x, mc.player.getVelocity().z);
               dynTarget = (float)MathHelper.clamp(speed * 11.0, 0.0, 4.5);
               if (!mc.player.isOnGround()) {
                  dynTarget += 2.0F;
               }

               if (mc.player.handSwinging) {
                  dynTarget += 1.8F;
               }
            }

            spreadAnim = Ease.step(spreadAnim, dynTarget, dt * 14.0F);
            Theme.sync();
            float prevS = Draw.S;
            Draw.setScale(1.0F);
            Draw.begin(ctx, mc.textRenderer);
            Draw.origin(0.0F, 0.0F);
            float cx = mc.getWindow().getScaledWidth() * 0.5F;
            float cy = mc.getWindow().getScaledHeight() * 0.5F;
            float size = Modules.XH_SIZE.value;
            float gap = Modules.XH_GAP.value + spreadAnim;
            int col = Colors.lerp(Theme.ACCENT_A, -11870592, targetAnim);
            int bg = -1442050800;
            int style = Modules.XH_STYLE.index;
            if (style == 0) {
               float t = 1.2F;
               drawArm(cx - gap - size, cy - t * 0.5F, size, t, bg, col);
               drawArm(cx + gap, cy - t * 0.5F, size, t, bg, col);
               drawArm(cx - t * 0.5F, cy - gap - size, t, size, bg, col);
               drawArm(cx - t * 0.5F, cy + gap, t, size, bg, col);
               Draw.circle(cx, cy, 1.0F, col);
            } else if (style == 1) {
               float r = Math.max(2.5F, size * 0.65F + spreadAnim * 0.45F);
               Draw.circle(cx, cy, r + 1.1F, bg);
               Draw.circle(cx, cy, r, Colors.withAlpha(col, 85));
               Draw.circle(cx, cy, Math.max(1.2F, r - 1.3F), 0);
               Draw.circle(cx, cy, 1.25F, col);
            } else {
               float r = Math.max(1.4F, size * 0.35F);
               Draw.circle(cx, cy, r + 1.0F, bg);
               Draw.circle(cx, cy, r, col);
            }

            if (Modules.XH_COOLDOWN.value) {
               float cd = mc.player.getAttackCooldownProgress(0.0F);
               if (cd < 0.995F) {
                  float bw = 18.0F;
                  float bh = 2.0F;
                  float bx = cx - bw * 0.5F;
                  float by = cy + gap + size + 5.0F;
                  Draw.rrect(bx - 0.8F, by - 0.8F, bw + 1.6F, bh + 1.6F, 1.2F, bg);
                  Draw.rrect(bx, by, Math.max(2.0F, bw * cd), bh, 1.0F, col);
               }
            }

            Draw.setScale(prevS);
         }
      }
   }

   private static void drawArm(float x, float y, float w, float h, int bg, int fg) {
      Draw.fill(x - 0.7F, y - 0.7F, w + 1.4F, h + 1.4F, bg);
      Draw.fill(x, y, w, h, fg);
   }
}
