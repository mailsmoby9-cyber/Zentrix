package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import dev.zentrix.core.UiState;
import dev.zentrix.ui.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class ChinaHatFeature {
   private static final int SEGS = 36;
   private static final float[] COS = new float[37];
   private static final float[] SIN = new float[37];
   private static final float[] RGB_TOP = new float[3];
   private static final float[] RGB_RIM = new float[3];

   private ChinaHatFeature() {
   }

   public static void emit(MinecraftClient mc, Vec3d cam, float pt) {
      if (!PanicFeature.isActive() && Modules.CHINA_HAT.on() && mc.world != null && mc.player != null) {
         float radius = Modules.CH_RADIUS.value;
         float height = Modules.CH_HEIGHT.value;
         if (mc.gameRenderer.getCamera().isThirdPerson()) {
            drawHat(mc.player, cam, pt, radius, height, Theme.ACCENT_A, Theme.ACCENT_B);
         }

         if (Modules.CH_FRIENDS.value && !UiState.friends().isEmpty()) {
            for (PlayerEntity p : mc.world.getPlayers()) {
               if (p != mc.player
                  && p.isAlive()
                  && !p.isSpectator()
                  && UiState.hasFriend(p.getName().getString())
                  && !(mc.player.squaredDistanceTo(p) > 4096.0)) {
                  drawHat(p, cam, pt, radius, height, -11870592, -14498466);
               }
            }
         }
      }
   }

   private static void drawHat(PlayerEntity p, Vec3d cam, float pt, float rad, float h, int colTop, int colRim) {
      double px = MathHelper.lerp(pt, p.lastX, p.getX());
      double py = MathHelper.lerp(pt, p.lastY, p.getY());
      double pz = MathHelper.lerp(pt, p.lastZ, p.getZ());

      // Pivot at player's neck (head rotation center) so hat tilts accurately with head yaw & pitch
      float neckH = p.getHeight() - 0.36F;
      if (p.isSneaking()) {
         neckH -= 0.06F;
      }

      float rimLocalY = 0.38F + (p.getEquippedStack(EquipmentSlot.HEAD).isEmpty() ? 0.0F : 0.06F);
      float apexLocalY = rimLocalY + h;

      // Minecraft yaw convention: forward = (-sin(yaw), 0, +cos(yaw)), right = (-cos(yaw), 0, -sin(yaw))
      // Looking down = +pitch -> top of head tilts forward along (-sin(yaw), 0, +cos(yaw))
      float headYawDeg = MathHelper.lerpAngleDegrees(pt, p.lastHeadYaw, p.headYaw);
      float headPitchDeg = MathHelper.lerp(pt, p.lastPitch, p.getPitch());
      float yawRad = (float)Math.toRadians(headYawDeg);
      float pitchRad = (float)Math.toRadians(headPitchDeg);
      float cosY = MathHelper.cos(yawRad);
      float sinY = MathHelper.sin(yawRad);
      float cosP = MathHelper.cos(pitchRad);
      float sinP = MathHelper.sin(pitchRad);

      float pivotX = (float)(px - cam.x);
      float pivotY = (float)(py + neckH - cam.y);
      float pivotZ = (float)(pz - cam.z);

      // Apex local (0, apexLocalY, 0): after pitch -> (0, apexLocalY * cosP, apexLocalY * sinP)
      float apexY = apexLocalY * cosP;
      float apexFwd = apexLocalY * sinP;
      float ax = pivotX - apexFwd * sinY;
      float ay = pivotY + apexY;
      float az = pivotZ + apexFwd * cosY;

      WorldDraw3d.themeRgb(colTop, RGB_TOP);
      WorldDraw3d.themeRgb(colRim, RGB_RIM);
      float tr = RGB_TOP[0];
      float tg = RGB_TOP[1];
      float tb = RGB_TOP[2];
      float rr = RGB_RIM[0];
      float rg = RGB_RIM[1];
      float rb = RGB_RIM[2];

      for (int s = 0; s < SEGS; s++) {
         float lx0 = COS[s] * rad;
         float lf0 = SIN[s] * rad;
         float lx1 = COS[s + 1] * rad;
         float lf1 = SIN[s + 1] * rad;

         // Pitch around local right axis, then project into world using forward=(-sinY, cosY) & right=(-cosY, -sinY)
         float py0 = rimLocalY * cosP - lf0 * sinP;
         float pf0 = rimLocalY * sinP + lf0 * cosP;
         float x0 = pivotX - lx0 * cosY - pf0 * sinY;
         float y0 = pivotY + py0;
         float z0 = pivotZ - lx0 * sinY + pf0 * cosY;

         float py1 = rimLocalY * cosP - lf1 * sinP;
         float pf1 = rimLocalY * sinP + lf1 * cosP;
         float x1 = pivotX - lx1 * cosY - pf1 * sinY;
         float y1 = pivotY + py1;
         float z1 = pivotZ - lx1 * sinY + pf1 * cosY;

         WorldDraw3d.quad(ax, ay, az, tr, tg, tb, 0.54F, ax, ay, az, tr, tg, tb, 0.54F, x1, y1, z1, rr, rg, rb, 0.25F, x0, y0, z0, rr, rg, rb, 0.25F);
         WorldDraw3d.line(x0, y0, z0, x1, y1, z1, 0.0085F, tr, tg, tb, 0.88F, 0.88F);
      }
   }

   static {
      for (int i = 0; i <= SEGS; i++) {
         double ang = i * (Math.PI * 2) / SEGS;
         COS[i] = (float)Math.cos(ang);
         SIN[i] = (float)Math.sin(ang);
      }
   }
}
