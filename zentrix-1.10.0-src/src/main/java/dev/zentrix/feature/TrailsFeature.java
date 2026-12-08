package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import dev.zentrix.ui.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class TrailsFeature {
   private static final int CAP = 128;
   private static final double[] PX = new double[128];
   private static final double[] PY = new double[128];
   private static final double[] PZ = new double[128];
   private static final long[] TS = new long[128];
   private static final float[] RGB_A = new float[3];
   private static final float[] RGB_B = new float[3];
   private static int head = 0;
   private static int count = 0;
   private static double lastX = Double.NaN;
   private static double lastY;
   private static double lastZ;

   private TrailsFeature() {
   }

   public static boolean hasActive() {
      return Modules.TRAILS.on();
   }

   public static void emit(MinecraftClient mc, Vec3d cam, float pt) {
      if (Modules.TRAILS.on() && mc.player != null && mc.world != null) {
         boolean firstPerson = !mc.gameRenderer.getCamera().isThirdPerson();
         long now = System.nanoTime();
         long lifeNs = Math.max(150000000L, (long)(Modules.TRL_LENGTH.value * 1.0E9F));
         double px = MathHelper.lerp(pt, mc.player.lastX, mc.player.getX());
         double py = MathHelper.lerp(pt, mc.player.lastY, mc.player.getY()) + 0.06;
         double pz = MathHelper.lerp(pt, mc.player.lastZ, mc.player.getZ());
         if (!Double.isNaN(lastX)) {
            double dx = px - lastX;
            double dy = py - lastY;
            double dz = pz - lastZ;
            double dSq = dx * dx + dy * dy + dz * dz;
            if (dSq > 36.0) {
               count = 0;
               head = 0;
               push(px, py, pz, now);
            } else if (dSq > 0.0025) {
               push(px, py, pz, now);
            }
         } else {
            push(px, py, pz, now);
         }

         while (count > 0) {
            int tail = head - count + 128 & 127;
            if (now - TS[tail] <= lifeNs) {
               break;
            }

            count--;
         }

         if (count >= 2) {
            if (!firstPerson || Modules.TRL_FIRST_PERSON.value) {
               float ribbonH = Modules.TRL_HEIGHT.value;
               WorldDraw3d.themeRgb(Theme.ACCENT_A, RGB_A);
               WorldDraw3d.themeRgb(Theme.ACCENT_B, RGB_B);
               int tail = head - count + 128 & 127;
               float invLife = 1.0F / (float)lifeNs;
               int i0 = tail;
               float x0 = (float)(PX[i0] - cam.x);
               float y0 = (float)(PY[i0] - cam.y);
               float z0 = (float)(PZ[i0] - cam.z);
               float age0 = MathHelper.clamp(1.0F - (float)(now - TS[i0]) * invLife, 0.0F, 1.0F);
               float r0 = MathHelper.lerp(age0, RGB_B[0], RGB_A[0]);
               float g0 = MathHelper.lerp(age0, RGB_B[1], RGB_A[1]);
               float b0 = MathHelper.lerp(age0, RGB_B[2], RGB_A[2]);

               for (int s = 1; s < count; s++) {
                  int i1 = tail + s & 127;
                  float x1 = (float)(PX[i1] - cam.x);
                  float y1 = (float)(PY[i1] - cam.y);
                  float z1 = (float)(PZ[i1] - cam.z);
                  float age1 = MathHelper.clamp(1.0F - (float)(now - TS[i1]) * invLife, 0.0F, 1.0F);
                  float r1 = MathHelper.lerp(age1, RGB_B[0], RGB_A[0]);
                  float g1 = MathHelper.lerp(age1, RGB_B[1], RGB_A[1]);
                  float b1 = MathHelper.lerp(age1, RGB_B[2], RGB_A[2]);
                  float aBot0 = age0 * age0 * 0.44F;
                  float aBot1 = age1 * age1 * 0.44F;
                  float aTop0 = age0 * age0 * 0.04F;
                  float aTop1 = age1 * age1 * 0.04F;
                  WorldDraw3d.quad(
                     x0,
                     y0,
                     z0,
                     r0,
                     g0,
                     b0,
                     aBot0,
                     x1,
                     y1,
                     z1,
                     r1,
                     g1,
                     b1,
                     aBot1,
                     x1,
                     y1 + ribbonH,
                     z1,
                     r1,
                     g1,
                     b1,
                     aTop1,
                     x0,
                     y0 + ribbonH,
                     z0,
                     r0,
                     g0,
                     b0,
                     aTop0
                  );
                  float coreH = Math.min(0.06F, ribbonH * 0.14F);
                  WorldDraw3d.quad(
                     x0,
                     y0,
                     z0,
                     r0,
                     g0,
                     b0,
                     age0 * 0.88F,
                     x1,
                     y1,
                     z1,
                     r1,
                     g1,
                     b1,
                     age1 * 0.88F,
                     x1,
                     y1 + coreH,
                     z1,
                     r1,
                     g1,
                     b1,
                     age1 * 0.15F,
                     x0,
                     y0 + coreH,
                     z0,
                     r0,
                     g0,
                     b0,
                     age0 * 0.15F
                  );
                  x0 = x1;
                  y0 = y1;
                  z0 = z1;
                  age0 = age1;
                  r0 = r1;
                  g0 = g1;
                  b0 = b1;
               }
            }
         }
      } else {
         count = 0;
         lastX = Double.NaN;
      }
   }

   private static void push(double x, double y, double z, long now) {
      PX[head] = x;
      PY[head] = y;
      PZ[head] = z;
      TS[head] = now;
      head = head + 1 & 127;
      if (count < 128) {
         count++;
      }

      lastX = x;
      lastY = y;
      lastZ = z;
   }
}
