package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import dev.zentrix.ui.Ease;
import dev.zentrix.ui.Theme;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class JumpCirclesFeature {
   private static final int MAX_CIRCLES = 24;
   private static final int SEGS = 40;
   private static final int MAX_TRACKED = 64;
   private static final float[] COS = new float[41];
   private static final float[] SIN = new float[41];
   private static final float[] RGB = new float[3];
   private static final float[] RGB_B = new float[3];
   private static final double[] CX;
   private static final double[] CY;
   private static final double[] CZ;
   private static final long[] BIRTH_NS;
   private static int head;
   private static int activeCount;
   private static final int[] TRACK_ID;
   private static final boolean[] TRACK_GROUND;
   private static final int[] TRACK_STAMP;
   private static int trackCount;
   private static int tickStamp;

   private JumpCirclesFeature() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(JumpCirclesFeature::onTick);
   }

   public static boolean hasActive() {
      return activeCount > 0;
   }

   private static void onTick(MinecraftClient mc) {
      if (Modules.JUMP_CIRCLES.on() && mc.world != null && mc.player != null) {
         boolean onlySelf = Modules.JC_ONLY_SELF.value;
         long now = System.nanoTime();
         int stamp = ++tickStamp;
         if (onlySelf) {
            checkPlayer(mc.player, now, stamp);
         } else {
            for (PlayerEntity p : mc.world.getPlayers()) {
               if (p.isAlive() && !p.isSpectator()) {
                  checkPlayer(p, now, stamp);
               }
            }
         }

         for (int i = trackCount - 1; i >= 0; i--) {
            if (TRACK_STAMP[i] != stamp) {
               int last = --trackCount;
               TRACK_ID[i] = TRACK_ID[last];
               TRACK_GROUND[i] = TRACK_GROUND[last];
               TRACK_STAMP[i] = TRACK_STAMP[last];
            }
         }

         long lifeNs = (long)(Modules.JC_DURATION.value * 1.0E9F);
         int live = 0;

         for (int i = 0; i < 24; i++) {
            if (BIRTH_NS[i] != 0L && now - BIRTH_NS[i] < lifeNs) {
               live++;
            }
         }

         activeCount = live;
      } else {
         trackCount = 0;
         activeCount = 0;
      }
   }

   private static void checkPlayer(PlayerEntity p, long now, int stamp) {
      int id = p.getId();
      boolean ground = p.isOnGround();
      int idx = -1;

      for (int i = 0; i < trackCount; i++) {
         if (TRACK_ID[i] == id) {
            idx = i;
            break;
         }
      }

      if (idx >= 0) {
         boolean prev = TRACK_GROUND[idx];
         TRACK_GROUND[idx] = ground;
         TRACK_STAMP[idx] = stamp;
         if (prev && !ground && p.getVelocity().y > 0.12) {
            int slot = head++ % 24;
            CX[slot] = p.getX();
            CY[slot] = p.getY() + 0.025;
            CZ[slot] = p.getZ();
            BIRTH_NS[slot] = now;
         }
      } else if (trackCount < 64) {
         TRACK_ID[trackCount] = id;
         TRACK_GROUND[trackCount] = ground;
         TRACK_STAMP[trackCount] = stamp;
         trackCount++;
      }
   }

   public static void emit(MinecraftClient mc, Vec3d cam) {
      long now = System.nanoTime();
      long lifeNs = Math.max(100000000L, (long)(Modules.JC_DURATION.value * 1.0E9F));
      float invLife = 1.0F / (float)lifeNs;
      float maxRadius = Modules.JC_RADIUS.value;
      int shape = Modules.JC_SHAPE.index; // 0=Circle, 1=Hexagon, 2=Star, 3=DoubleWave
      WorldDraw3d.themeRgb(Theme.ACCENT_A, RGB);
      WorldDraw3d.themeRgb(Theme.ACCENT_B, RGB_B);
      float r = RGB[0];
      float g = RGB[1];
      float b = RGB[2];

      for (int i = 0; i < 24; i++) {
         long born = BIRTH_NS[i];
         if (born != 0L) {
            long age = now - born;
            if (age >= 0L && age < lifeNs) {
               float t = (float)age * invLife;
               float eased = Ease.outExpo(t);
               float rad = 0.15F + maxRadius * eased;
               float alpha = (1.0F - t) * (1.0F - t * 0.45F);
               float cx = (float)(CX[i] - cam.x);
               float cy = (float)(CY[i] - cam.y);
               float cz = (float)(CZ[i] - cam.z);

               if (shape == 1) {
                  // Hexagon with smooth spin
                  float spin = t * 1.4F;
                  drawPolygon(cx, cy, cz, 6, rad, rad + 0.14F, spin, r, g, b, alpha * 0.25F, 0.0F);
                  drawPolygon(cx, cy, cz, 6, Math.max(0.02F, rad - 0.05F), rad + 0.04F, spin, r, g, b, alpha * 0.82F, alpha * 0.82F);
               } else if (shape == 2) {
                  // 5-point glowing Star
                  float spin = t * 1.9F;
                  drawStar(cx, cy, cz, 5, rad, spin, r, g, b, alpha);
               } else if (shape == 3) {
                  // DoubleWave: primary wave + delayed secondary inner ripple
                  drawRing(cx, cy, cz, rad, rad + 0.14F, r, g, b, alpha * 0.24F, 0.0F);
                  drawRing(cx, cy, cz, Math.max(0.02F, rad - 0.04F), rad + 0.04F, r, g, b, alpha * 0.78F, alpha * 0.78F);
                  if (t > 0.18F) {
                     float t2 = MathHelper.clamp((t - 0.18F) / 0.82F, 0.0F, 1.0F);
                     float rad2 = 0.12F + maxRadius * 0.82F * Ease.outExpo(t2);
                     float a2 = (1.0F - t2) * (1.0F - t2 * 0.4F);
                     drawRing(cx, cy + 0.015F, cz, Math.max(0.02F, rad2 - 0.035F), rad2 + 0.035F, RGB_B[0], RGB_B[1], RGB_B[2], a2 * 0.72F, a2 * 0.72F);
                  }
               } else {
                  // Classic Circle
                  drawRing(cx, cy, cz, rad, rad + 0.16F, r, g, b, alpha * 0.24F, 0.0F);
                  drawRing(cx, cy, cz, Math.max(0.02F, rad - 0.045F), rad + 0.045F, r, g, b, alpha * 0.78F, alpha * 0.78F);
                  drawRing(cx, cy, cz, Math.max(0.01F, rad - 0.24F), Math.max(0.02F, rad - 0.045F), r, g, b, 0.0F, alpha * 0.3F);
               }
            }
         }
      }
   }

   private static void drawPolygon(float cx, float cy, float cz, int sides, float rIn, float rOut, float spin, float r, float g, float b, float aIn, float aOut) {
      float step = (float)(Math.PI * 2.0 / sides);
      for (int s = 0; s < sides; s++) {
         float ang0 = spin + s * step;
         float ang1 = spin + (s + 1) * step;
         float c0 = MathHelper.cos(ang0);
         float s0 = MathHelper.sin(ang0);
         float c1 = MathHelper.cos(ang1);
         float s1 = MathHelper.sin(ang1);
         WorldDraw3d.quad(
            cx + c0 * rIn, cy, cz + s0 * rIn, r, g, b, aIn,
            cx + c0 * rOut, cy, cz + s0 * rOut, r, g, b, aOut,
            cx + c1 * rOut, cy, cz + s1 * rOut, r, g, b, aOut,
            cx + c1 * rIn, cy, cz + s1 * rIn, r, g, b, aIn
         );
      }
   }

   private static void drawStar(float cx, float cy, float cz, int points, float rad, float spin, float r, float g, float b, float alpha) {
      int verts = points * 2;
      float step = (float)(Math.PI * 2.0 / verts);
      float innerScale = 0.48F;
      float band = 0.055F;
      for (int i = 0; i < verts; i++) {
         float a0 = spin + i * step;
         float a1 = spin + (i + 1) * step;
         float rad0 = (i & 1) == 0 ? rad : rad * innerScale;
         float rad1 = ((i + 1) & 1) == 0 ? rad : rad * innerScale;
         float x0 = cx + MathHelper.cos(a0) * rad0;
         float z0 = cz + MathHelper.sin(a0) * rad0;
         float x1 = cx + MathHelper.cos(a1) * rad1;
         float z1 = cz + MathHelper.sin(a1) * rad1;
         float ix0 = cx + MathHelper.cos(a0) * Math.max(0.02F, rad0 - band);
         float iz0 = cz + MathHelper.sin(a0) * Math.max(0.02F, rad0 - band);
         float ix1 = cx + MathHelper.cos(a1) * Math.max(0.02F, rad1 - band);
         float iz1 = cz + MathHelper.sin(a1) * Math.max(0.02F, rad1 - band);
         WorldDraw3d.quad(ix0, cy, iz0, r, g, b, alpha * 0.25F, x0, cy, z0, r, g, b, alpha * 0.85F, x1, cy, z1, r, g, b, alpha * 0.85F, ix1, cy, iz1, r, g, b, alpha * 0.25F);
         WorldDraw3d.line(x0, cy + 0.004F, z0, x1, cy + 0.004F, z1, 0.011F, r, g, b, alpha * 0.92F, alpha * 0.92F);
      }
   }

   private static void drawRing(float cx, float cy, float cz, float rIn, float rOut, float r, float g, float b, float aIn, float aOut) {
      for (int s = 0; s < 40; s++) {
         float c0 = COS[s];
         float s0 = SIN[s];
         float c1 = COS[s + 1];
         float s1 = SIN[s + 1];
         WorldDraw3d.quad(
            cx + c0 * rIn, cy, cz + s0 * rIn, r, g, b, aIn,
            cx + c0 * rOut, cy, cz + s0 * rOut, r, g, b, aOut,
            cx + c1 * rOut, cy, cz + s1 * rOut, r, g, b, aOut,
            cx + c1 * rIn, cy, cz + s1 * rIn, r, g, b, aIn
         );
      }
   }

   static {
      for (int i = 0; i <= 40; i++) {
         double ang = i * (Math.PI * 2) / 40.0;
         COS[i] = (float)Math.cos(ang);
         SIN[i] = (float)Math.sin(ang);
      }

      CX = new double[24];
      CY = new double[24];
      CZ = new double[24];
      BIRTH_NS = new long[24];
      head = 0;
      activeCount = 0;
      TRACK_ID = new int[64];
      TRACK_GROUND = new boolean[64];
      TRACK_STAMP = new int[64];
      trackCount = 0;
      tickStamp = 0;
   }
}
